package com.gabinx.chunkrest;

import com.gabinx.chunkrest.mixin.TicketOwnerAccessor;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ForcedChunksSavedData;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.world.chunk.TicketController;
import org.jetbrains.annotations.Nullable;

/**
 * The rule: a loader works while its owner plays or while somebody comes by, then for some more hours, then it rests.
 * To rest, its chunks are given back to the game and kept here. The loader itself is never told, so nothing breaks in its mod.
 */
public final class Rest {
    private static final int CHECK_TICKS = 100;
    /** A server that has just started leaves the players some time to come back before it puts anything to rest. */
    private static final int START_TICKS = 600;
    private static final int PROOF_TICKS = 3600;
    private static final double NEAREST = 96 * 96;
    private static final long FORGET_MILLIS = 30L * 24 * 3_600_000;

    /** Chunks that the game really keeps loaded for one loader. */
    static final class Real {
        final LongSet plain = new LongOpenHashSet(), ticking = new LongOpenHashSet();
        int count() { return plain.size() + ticking.size(); }
    }

    private static final class Look { float yaw, pitch; long time; }

    private static final Map<UUID, Look> LOOKS = new HashMap<>();
    /** Who placed what lately, to know the owner of a loader when it first turns on. */
    private static final Map<Object, UUID> PLACED = new LinkedHashMap<>() {
        @Override protected boolean removeEldestEntry(Map.Entry<Object, UUID> eldest) { return size() > 4096; }
    };
    private static boolean own;       // the call comes from this class
    private static boolean unloading; // a chunk is dropping its blocks
    private static boolean stopping;
    private static int ticks;

    private record Spot(ResourceKey<Level> dimension, BlockPos pos) {}

    // ---- Called by the mixins

    /** null: let NeoForge do it. Otherwise the answer for the mod that asked. */
    @Nullable
    public static Boolean onForce(ServerLevel level, ResourceLocation mod, Comparable<?> source, int x, int z, boolean add, boolean ticking) {
        MinecraftServer server = level.getServer();
        // Ars Nouveau only forces chunks for a camera in use or to copy a small dimension.
        if (own || stopping || mod.getNamespace().equals("ars_nouveau") || !server.isSameThread() || server.overworld() == null) return null;
        RestData data = RestData.get(server);
        Loader.Key key = new Loader.Key(level.dimension(), mod, source instanceof BlockPos p ? p.immutable() : source);
        Loader l = data.loaders.get(key);
        long chunk = ChunkPos.asLong(x, z);
        if (l == null) {
            if (!add) return null;
            l = create(data, level, key, x, z);
        }
        if (!unloading) { l.silent = false; l.proofBy = 0; }
        data.setDirty();
        if (add) {
            l.lastChunk = chunk;
            if (l.player == null) named(l, level, Owners.of(level, source));
            // A train that comes back to a station days later must not wake it for a few seconds each time.
            if (!l.resting && expired(l, System.currentTimeMillis()) && ticks > START_TICKS) l.resting = true;
            if (l.resting) return l.held(ticking).add(chunk);
            l.held(ticking).remove(chunk);
            return null;
        }
        if (l.resting) return unloading || l.held(ticking).remove(chunk);
        return l.held(ticking).remove(chunk) ? Boolean.TRUE : null;
    }

    public static void beforeUnload(ServerLevel level, ChunkPos chunk) {
        unloading = true;
        if (stopping || level.getServer().overworld() == null) return;
        RestData data = RestData.get(level.getServer());
        for (Loader l : data.loaders.values()) {
            if (l.resting && l.key.dimension() == level.dimension() && l.key.source() instanceof BlockPos pos
                    && pos.getX() >> 4 == chunk.x && pos.getZ() >> 4 == chunk.z) l.silent = true;
        }
    }

    public static void afterUnload() { unloading = false; }

    // ---- Called by the events

    static void started() { stopping = false; unloading = false; ticks = 0; LOOKS.clear(); PLACED.clear(); }

    static void stopping() { stopping = true; }

    static void placed(ServerLevel level, BlockPos pos, UUID player) {
        PLACED.remove(new Spot(level.dimension(), pos));
        PLACED.put(new Spot(level.dimension(), pos.immutable()), player);
        // Another loader in the place of an old one starts with a new owner.
        RestData data = RestData.get(level.getServer());
        if (data.loaders.values().removeIf(l -> l.key.dimension() == level.dimension() && pos.equals(l.key.source()) && !l.holds()
                && real(level.getServer()).get(l.key) == null)) data.setDirty();
    }

    static void left(ServerPlayer player) {
        RestData data = RestData.get(player.server);
        data.players.put(player.getUUID(), lastAction(player));
        data.setDirty();
        LOOKS.remove(player.getUUID());
    }

    static void tick(MinecraftServer server) {
        unloading = false;
        ticks++;
        RestData data = RestData.get(server);
        giveOneChunk(server, data);
        if (ticks % CHECK_TICKS == 0) check(server, data);
    }

    // ---- The rule

    private static void check(MinecraftServer server, RestData data) {
        long now = System.currentTimeMillis();
        Map<UUID, ServerPlayer> active = new HashMap<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            long action = lastAction(p);
            data.players.put(p.getUUID(), action);
            if (now - action < Config.AFK_MINUTES.get() * 60_000L) active.put(p.getUUID(), p);
        }
        Map<Loader.Key, Real> real = real(server);
        for (Loader.Key key : real.keySet()) { // loaders older than this mod
            if (data.loaders.containsKey(key)) continue;
            ServerLevel level = server.getLevel(key.dimension());
            Real r = real.get(key);
            ChunkPos c = new ChunkPos((r.ticking.isEmpty() ? r.plain : r.ticking).iterator().nextLong());
            if (level != null) create(data, level, key, c.x, c.z).lastChunk = c.toLong();
        }
        Map<ServerPlayer, Integer> back = new HashMap<>();
        for (Loader l : data.loaders.values()) {
            Real r = real.get(l.key);
            ServerPlayer owner = l.player == null ? null : active.get(l.player);
            if (owner != null || visited(l, r, active)) {
                l.lastSeen = now;
                if (l.resting) {
                    l.resting = false;
                    if (owner != null && l.holds()) back.merge(owner, 1, Integer::sum);
                    Mod.LOG.info("{} works again: {} is back", name(l), owner != null ? l.playerName : "somebody");
                }
            } else if (!l.resting && ticks > START_TICKS && expired(l, now) && (r != null || l.holds())) {
                rest(server, l, r);
            }
            if (l.key.source() instanceof UUID id && l.resting && l.wasEntity) {
                ServerLevel level = server.getLevel(l.key.dimension());
                if (level != null && level.getEntity(id) == null) l.silent = true;
            }
            // Its chunks are back, but the loader is gone or no longer runs: nobody would ever give them back.
            if (!l.resting && l.silent && !l.holds()) {
                if (l.proofBy == 0) l.proofBy = ticks + PROOF_TICKS;
                else if (ticks >= l.proofBy) {
                    Mod.LOG.info("{} did not start again: its chunks are given back", name(l));
                    if (r != null) release(server, l, r);
                    l.silent = false;
                    l.proofBy = 0;
                }
            }
        }
        back.forEach((p, n) -> p.sendSystemMessage(Component.literal(n == 1
                ? "One of your chunk loaders was resting. It works again."
                : n + " of your chunk loaders were resting. They work again.")));
        data.loaders.values().removeIf(l -> !l.holds() && !real.containsKey(l.key) && now - l.lastSeen > FORGET_MILLIS);
        data.setDirty();
    }

    private static boolean expired(Loader l, long now) { return now - l.lastSeen > Config.limitMillis(); }

    private static void rest(MinecraftServer server, Loader l, @Nullable Real r) {
        if (r != null) {
            release(server, l, r);
            l.held.addAll(r.plain);
            l.heldTicking.addAll(r.ticking);
        }
        l.resting = true;
        l.silent = false;
        l.proofBy = 0;
        ServerLevel level = server.getLevel(l.key.dimension());
        if (level != null) {
            if (l.key.source() instanceof UUID id) l.wasEntity = level.getEntity(id) != null;
            else if (l.key.source() instanceof BlockPos pos && !level.hasChunkAt(pos)) l.silent = true;
        }
        Mod.LOG.info("{} rests: nobody came for {} h, {} chunks", name(l), Config.HOURS.get(), l.heldCount());
    }

    private static void release(MinecraftServer server, Loader l, Real r) {
        for (LongIterator i = r.plain.iterator(); i.hasNext();) force(server, l, i.nextLong(), false, false);
        for (LongIterator i = r.ticking.iterator(); i.hasNext();) force(server, l, i.nextLong(), false, true);
    }

    /** After a rest the chunks come back one per tick, so a big base does not freeze the server. */
    private static void giveOneChunk(MinecraftServer server, RestData data) {
        for (Loader l : data.loaders.values()) {
            if (l.resting || !l.holds()) continue;
            boolean ticking = !l.heldTicking.isEmpty();
            LongOpenHashSet set = l.held(ticking);
            long chunk = set.iterator().nextLong();
            set.remove(chunk);
            data.setDirty();
            force(server, l, chunk, true, ticking);
            return;
        }
    }

    private static void force(MinecraftServer server, Loader l, long chunk, boolean add, boolean ticking) {
        ServerLevel level = server.getLevel(l.key.dimension());
        if (level == null) return;
        TicketController controller = new TicketController(l.key.mod());
        own = true;
        try {
            if (l.key.source() instanceof BlockPos pos) controller.forceChunk(level, pos, ChunkPos.getX(chunk), ChunkPos.getZ(chunk), add, ticking);
            else controller.forceChunk(level, (UUID) l.key.source(), ChunkPos.getX(chunk), ChunkPos.getZ(chunk), add, ticking);
        } catch (IllegalArgumentException gone) {
            Mod.LOG.warn("{}: its mod is no longer there", name(l));
        } finally {
            own = false;
        }
    }

    // ---- Who and where

    private static Loader create(RestData data, ServerLevel level, Loader.Key key, int x, int z) {
        long now = System.currentTimeMillis();
        Loader l = new Loader(key);
        l.lastChunk = ChunkPos.asLong(x, z);
        l.player = Owners.of(level, key.source());
        if (l.player == null && key.source() instanceof BlockPos pos) l.player = PLACED.get(new Spot(level.dimension(), pos));
        ServerPlayer nearest = null;
        double best = NEAREST;
        for (ServerPlayer p : level.players()) {
            double dx = p.getX() - (x * 16 + 8), dz = p.getZ() - (z * 16 + 8), d = dx * dx + dz * dz;
            if (d < best && now - lastAction(p) < Config.AFK_MINUTES.get() * 60_000L) { best = d; nearest = p; }
        }
        Loader sibling = data.loaders.values().stream().filter(o -> o.key.mod().equals(key.mod()) && o.key.source().equals(key.source())).findFirst().orElse(null);
        if (l.player == null && sibling != null) l.player = sibling.player;
        if (l.player == null && nearest != null) l.player = nearest.getUUID();
        // Nobody is there: a train that turns a loader on far away does not win new hours.
        if (nearest != null) l.lastSeen = now;
        else if (l.player != null && data.players.containsKey(l.player)) l.lastSeen = data.players.get(l.player);
        else if (sibling != null) l.lastSeen = sibling.lastSeen;
        else l.lastSeen = data.players.values().stream().max(Long::compare).orElse(now);
        named(l, level, l.player);
        data.loaders.put(key, l);
        data.setDirty();
        Mod.LOG.info("{} is watched, owner: {}", name(l), l.playerName);
        return l;
    }

    private static void named(Loader l, ServerLevel level, @Nullable UUID player) {
        if (player == null) return;
        l.player = player;
        var profiles = level.getServer().getProfileCache();
        ServerPlayer online = level.getServer().getPlayerList().getPlayer(player);
        l.playerName = online != null ? online.getGameProfile().getName()
                : profiles == null ? "?" : profiles.get(player).map(p -> p.getName()).orElse("?");
    }

    private static boolean visited(Loader l, @Nullable Real r, Map<UUID, ServerPlayer> active) {
        for (ServerPlayer p : active.values()) {
            if (p.level().dimension() != l.key.dimension()) continue;
            ChunkPos at = p.chunkPosition();
            if (near(at, l.lastChunk) || near(at, l.held) || near(at, l.heldTicking) || r != null && (near(at, r.plain) || near(at, r.ticking))) return true;
        }
        return false;
    }

    private static boolean near(ChunkPos at, long chunk) {
        int d = Config.DISTANCE.get();
        return Math.abs(at.x - ChunkPos.getX(chunk)) <= d && Math.abs(at.z - ChunkPos.getZ(chunk)) <= d;
    }

    private static boolean near(ChunkPos at, LongSet chunks) {
        for (LongIterator i = chunks.iterator(); i.hasNext();) if (near(at, i.nextLong())) return true;
        return false;
    }

    /** Real time of the last thing a player did. The game counts clicks and keys, not a turn of the head or a walk. */
    private static long lastAction(ServerPlayer p) {
        long now = System.currentTimeMillis();
        Look look = LOOKS.computeIfAbsent(p.getUUID(), id -> new Look());
        if (look.time == 0 || look.yaw != p.getYRot() || look.pitch != p.getXRot()) {
            look.yaw = p.getYRot();
            look.pitch = p.getXRot();
            look.time = now;
        }
        return Math.max(look.time, now - (Util.getMillis() - p.getLastActionTime()));
    }

    static Map<Loader.Key, Real> real(MinecraftServer server) {
        Map<Loader.Key, Real> all = new LinkedHashMap<>();
        for (ServerLevel level : server.getAllLevels()) {
            ForcedChunksSavedData saved = level.getDataStorage().get(ForcedChunksSavedData.factory(), "chunks");
            if (saved == null) continue;
            read(all, level, saved.getBlockForcedChunks().getChunks(), false);
            read(all, level, saved.getBlockForcedChunks().getTickingChunks(), true);
            read(all, level, saved.getEntityForcedChunks().getChunks(), false);
            read(all, level, saved.getEntityForcedChunks().getTickingChunks(), true);
        }
        return all;
    }

    private static void read(Map<Loader.Key, Real> all, ServerLevel level, Map<?, LongSet> tickets, boolean ticking) {
        tickets.forEach((owner, chunks) -> {
            TicketOwnerAccessor o = (TicketOwnerAccessor) owner;
            if (chunks.isEmpty() || o.chunkrest$id().getNamespace().equals("ars_nouveau")) return;
            Real r = all.computeIfAbsent(new Loader.Key(level.dimension(), o.chunkrest$id(), o.chunkrest$owner()), k -> new Real());
            (ticking ? r.ticking : r.plain).addAll(chunks);
        });
    }

    static String name(Loader l) {
        String where = l.key.source() instanceof BlockPos pos ? pos.toShortString()
                : "moving, near " + new ChunkPos(l.lastChunk).getMiddleBlockPosition(0).toShortString();
        return l.key.mod().getNamespace() + " loader (" + l.key.dimension().location() + " " + where + ")";
    }

    private Rest() {}
}
