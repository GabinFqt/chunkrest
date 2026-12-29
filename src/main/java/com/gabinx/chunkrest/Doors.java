package com.gabinx.chunkrest;

import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.Util;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * The two ways to load a chunk that do not go through NeoForge: the forced chunks of the game, that /forceload uses,
 * and the tickets that a mod gives to the game itself. Of these tickets, only those of the mods named here are touched.
 */
public final class Doors {
    /** One loader for each player and dimension: the chunks this player forced with the command. */
    static final ResourceLocation COMMAND = ResourceLocation.withDefaultNamespace("forceload");
    /** One loader for each player and dimension: the claims of Open Parties and Claims. */
    static final ResourceLocation CLAIMS = ResourceLocation.fromNamespaceAndPath("openpartiesandclaims", "forced");
    /** One loader for each machine of Custom Machinery. It forces its own chunk and adds a ticket for the chunks around. */
    static final ResourceLocation MACHINE = ResourceLocation.fromNamespaceAndPath("custommachinery", "custom_machine");

    private static final String CLAIMS_TICKET = "openpartiesandclaims:forced", MACHINE_TICKET = "custom_machine", MACHINE_CLASS = "fr.frinn.custommachinery.";
    private static final int CLAIMS_DISTANCE = 2;

    /** The tickets that the game has now. The mods ask for them again when a world starts, so they are not saved. */
    private static final Map<Loader.Key, Long> MACHINES = new HashMap<>();
    private static final Map<ResourceKey<Level>, LongSet> CLAIMED = new HashMap<>();
    @Nullable private static TicketType<ChunkPos> claimsType;
    @Nullable private static TicketType<BlockPos> machineType;

    private static boolean own; // the next call comes from this class
    @Nullable private static UUID typing; // the player who typed the command that runs now

    static void clear() { MACHINES.clear(); CLAIMED.clear(); own = false; typing = null; }

    static boolean handles(ResourceLocation mod) { return mod.equals(COMMAND) || mod.equals(CLAIMS) || mod.equals(MACHINE); }

    /** The source of the key is the player. */
    static boolean ofPlayer(ResourceLocation mod) { return mod.equals(COMMAND) || mod.equals(CLAIMS); }

    // ---- Called by the mixins

    /** Only what a player types counts. The console, a function, a command block or a script decides for the server. */
    public static void typing(@Nullable CommandSourceStack source) {
        typing = source != null && source.source instanceof ServerPlayer p && p == source.getEntity() && !source.isSilent() ? p.getUUID() : null;
    }

    /** null: let the game do it. Otherwise the answer. */
    @Nullable
    public static Boolean onForced(ServerLevel level, int x, int z, boolean add) {
        if (own) { own = false; return null; }
        MinecraftServer server = level.getServer();
        if (!Rest.listens(server)) return null;
        RestData data = RestData.get(server);
        long chunk = ChunkPos.asLong(x, z);
        if (StackWalker.getInstance().walk(s -> s.limit(16).anyMatch(f -> f.getClassName().startsWith(MACHINE_CLASS))))
            return !add && othersWant(data, level, chunk) ? Boolean.FALSE : null; // a machine that stops must not undo the command

        Map<Long, UUID> forced = data.forced.computeIfAbsent(level.dimension(), d -> new HashMap<>());
        boolean held = false;
        for (Loader l : data.loaders.values()) if (l.key.mod().equals(COMMAND) && l.key.dimension() == level.dimension()) held |= l.held.remove(chunk);
        if (add) {
            UUID player = typing == null ? Util.NIL_UUID : typing;
            if (player.equals(Util.NIL_UUID)) forced.put(chunk, player);
            else forced.putIfAbsent(chunk, player);
        } else forced.remove(chunk);
        data.setDirty();
        return !add && held && !level.getForcedChunks().contains(chunk) ? Boolean.TRUE : null;
    }

    /** /forceload remove all: also what rests. */
    public static void forgetAll(ServerLevel level) {
        RestData data = RestData.get(level.getServer());
        data.forced.remove(level.dimension());
        for (Loader l : data.loaders.values()) if (l.key.mod().equals(COMMAND) && l.key.dimension() == level.dimension()) l.held.clear();
        data.setDirty();
    }

    /** true: the game does not see this ticket. */
    @SuppressWarnings("unchecked")
    public static boolean onTicket(ServerLevel level, TicketType<?> type, ChunkPos at, int distance, Object value, boolean add) {
        boolean claims = type.toString().equals(CLAIMS_TICKET);
        if (!claims && !type.toString().equals(MACHINE_TICKET)) return false;
        if (own) { own = false; return false; }
        if (!level.getServer().isSameThread()) return false;
        if (claims) {
            claimsType = (TicketType<ChunkPos>) type;
            return onClaim(level, at, add);
        }
        if (!(value instanceof BlockPos pos)) return false;
        machineType = (TicketType<BlockPos>) type;
        Loader.Key key = new Loader.Key(level.dimension(), MACHINE, pos.immutable());
        if (!add) MACHINES.remove(key);
        Boolean answer = Rest.onForce(level, MACHINE, pos, at.x, at.z, add, false);
        if (add && Rest.listens(level.getServer())) {
            Loader l = RestData.get(level.getServer()).loaders.get(key);
            if (l != null) l.radius = Math.max(0, distance - 1);
            if (answer == null) MACHINES.put(key, at.toLong());
            else unforce(level, at.toLong()); // it has just forced its own chunk
        }
        return answer != null;
    }

    private static boolean onClaim(ServerLevel level, ChunkPos at, boolean add) {
        LongSet placed = CLAIMED.computeIfAbsent(level.dimension(), d -> new LongOpenHashSet());
        long chunk = at.toLong();
        if (!Rest.listens(level.getServer())) {
            if (add) placed.add(chunk); else placed.remove(chunk);
            return false;
        }
        if (add) {
            UUID owner = Claims.owner(level, chunk);
            // An unknown owner: the next check puts the chunk in the right loader.
            if (owner != null && Rest.onForce(level, CLAIMS, owner, at.x, at.z, true, true) != null) return true;
            placed.add(chunk);
            return false;
        }
        // The claim may already be gone, or belong to somebody else.
        RestData data = RestData.get(level.getServer());
        boolean held = false;
        for (Loader l : data.loaders.values()) if (l.key.mod().equals(CLAIMS) && l.key.dimension() == level.dimension()) held |= l.heldTicking.remove(chunk);
        if (held) data.setDirty();
        return !placed.remove(chunk) && held;
    }

    // ---- For the rule

    /** What the game keeps loaded for these loaders. */
    static void read(Map<Loader.Key, Rest.Real> all, ServerLevel level, RestData data) {
        ResourceKey<Level> dimension = level.dimension();
        MACHINES.forEach((key, chunk) -> { if (key.dimension() == dimension) all.computeIfAbsent(key, k -> new Rest.Real()).plain.add((long) chunk); });
        LongSet claimed = CLAIMED.get(dimension);
        if (claimed != null) for (LongIterator i = claimed.iterator(); i.hasNext();) {
            long chunk = i.nextLong();
            UUID owner = Claims.owner(level, chunk);
            if (owner != null) all.computeIfAbsent(new Loader.Key(dimension, CLAIMS, owner), k -> new Rest.Real()).ticking.add(chunk);
        }
        Map<Long, UUID> forced = data.forced.get(dimension);
        if (forced != null && Config.FORCELOAD.get()) forced.forEach((chunk, player) -> {
            if (player.equals(Util.NIL_UUID) || !level.getForcedChunks().contains((long) chunk)) return;
            Loader.Key key = new Loader.Key(dimension, COMMAND, player);
            Loader l = data.loaders.get(key);
            if (l == null || !l.held.contains((long) chunk)) all.computeIfAbsent(key, k -> new Rest.Real()).plain.add((long) chunk);
        });
    }

    static void force(ServerLevel level, Loader l, long chunk, boolean add) {
        ChunkPos at = new ChunkPos(chunk);
        if (l.key.mod().equals(CLAIMS)) {
            if (claimsType == null) return;
            LongSet placed = CLAIMED.computeIfAbsent(level.dimension(), d -> new LongOpenHashSet());
            if (add) placed.add(chunk); else placed.remove(chunk);
            own = true;
            if (add) level.getChunkSource().addRegionTicket(claimsType, at, CLAIMS_DISTANCE, at, true);
            else level.getChunkSource().removeRegionTicket(claimsType, at, CLAIMS_DISTANCE, at, true);
        } else if (l.key.mod().equals(MACHINE)) {
            BlockPos pos = (BlockPos) l.key.source();
            if (add) MACHINES.put(l.key, chunk); else MACHINES.remove(l.key);
            // After a restart the type is not known yet: the forced chunk is enough, the machine asks for the rest when it loads.
            if (machineType != null) {
                own = true;
                if (add) level.getChunkSource().addRegionTicket(machineType, at, l.radius + 1, pos);
                else level.getChunkSource().removeRegionTicket(machineType, at, l.radius + 1, pos);
            }
            if (add) setForced(level, chunk, true); else unforce(level, chunk);
        } else if (add || !MACHINES.entrySet().stream().anyMatch(e -> e.getKey().dimension() == level.dimension() && e.getValue() == chunk)) {
            setForced(level, chunk, add);
        }
        own = false;
    }

    /** Takes a chunk out of the forced ones, unless the command or an awake machine still wants it there. */
    private static void unforce(ServerLevel level, long chunk) {
        boolean machine = MACHINES.entrySet().stream().anyMatch(e -> e.getKey().dimension() == level.dimension() && e.getValue() == chunk);
        if (!machine && !othersWant(RestData.get(level.getServer()), level, chunk)) setForced(level, chunk, false);
    }

    private static void setForced(ServerLevel level, long chunk, boolean add) {
        own = true;
        level.setChunkForced(ChunkPos.getX(chunk), ChunkPos.getZ(chunk), add);
        own = false;
    }

    /** The command, or a mod we do not know, wants this forced chunk, and it does not rest. */
    private static boolean othersWant(RestData data, ServerLevel level, long chunk) {
        Map<Long, UUID> forced = data.forced.get(level.dimension());
        UUID player = forced == null ? null : forced.get(chunk);
        if (player == null) return false;
        Loader l = data.loaders.get(new Loader.Key(level.dimension(), COMMAND, player));
        return l == null || !l.held.contains(chunk);
    }

    private Doors() {}
}
