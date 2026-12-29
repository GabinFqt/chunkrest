package com.gabinx.chunkrest;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.logging.LogUtils;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

@net.neoforged.fml.common.Mod("chunkrest")
public final class Mod {
    static final Logger LOG = LogUtils.getLogger();

    public Mod(ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, Config.SPEC);
        NeoForge.EVENT_BUS.register(Mod.class);
    }

    @SubscribeEvent
    static void start(ServerAboutToStartEvent event) { Rest.started(); }

    @SubscribeEvent
    static void stop(ServerStoppingEvent event) { Rest.stopping(); }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) { Rest.tick(event.getServer()); }

    @SubscribeEvent
    static void left(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) Rest.left(p);
    }

    @SubscribeEvent
    static void placed(BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && !(p instanceof FakePlayer) && event.getLevel() instanceof ServerLevel level
                && event.getPlacedBlock().hasBlockEntity()) Rest.placed(level, event.getPos(), p.getUUID());
    }

    @SubscribeEvent
    static void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("chunkrest")
                .executes(c -> list(c, c.getSource().getPlayerOrException().getUUID()))
                .then(Commands.literal("all").requires(s -> s.hasPermission(2)).executes(c -> list(c, null)))
                .then(Commands.literal("keep").requires(s -> s.hasPermission(2)).then(Commands.argument("pos", BlockPosArgument.blockPos())
                        .executes(c -> keep(c, true))))
                .then(Commands.literal("unkeep").requires(s -> s.hasPermission(2)).then(Commands.argument("pos", BlockPosArgument.blockPos())
                        .executes(c -> keep(c, false)))));
    }

    /** Loaders that never rest: the one at this position, or else those that keep its chunk awake. */
    private static int keep(CommandContext<CommandSourceStack> c, boolean kept) {
        var server = c.getSource().getServer();
        var dimension = c.getSource().getLevel().dimension();
        BlockPos pos = BlockPosArgument.getBlockPos(c, "pos");
        long chunk = ChunkPos.asLong(pos);
        Map<Loader.Key, Rest.Real> real = Rest.real(server);
        RestData data = RestData.get(server);
        List<Loader> here = data.loaders.values().stream().filter(l -> l.key.dimension() == dimension && (l.holds() || real.containsKey(l.key))).toList();
        List<Loader> found = here.stream().filter(l -> pos.equals(l.key.source())).toList();
        if (found.isEmpty()) found = here.stream().filter(l -> {
            Rest.Real r = real.get(l.key);
            return l.held.contains(chunk) || l.heldTicking.contains(chunk) || r != null && (r.plain.contains(chunk) || r.ticking.contains(chunk));
        }).toList();
        for (Loader l : found) {
            l.kept = kept;
            c.getSource().sendSuccess(() -> Component.literal(Rest.name(l) + (kept ? " never rests." : " follows the rule again.")), true);
        }
        data.setDirty();
        if (found.isEmpty()) c.getSource().sendFailure(Component.literal("No chunk loader here."));
        return found.size();
    }

    /** The loaders of a player, or all of them. */
    private static int list(CommandContext<CommandSourceStack> c, UUID player) {
        var server = c.getSource().getServer();
        Map<Loader.Key, Rest.Real> real = Rest.real(server);
        long now = System.currentTimeMillis();
        int n = 0;
        for (Loader l : RestData.get(server).loaders.values()) {
            Rest.Real r = real.get(l.key);
            int chunks = l.heldCount() + (r == null ? 0 : l.area(r.count()));
            if (chunks == 0 || player != null && !Rest.owners(server, l).contains(player)) continue;
            n++;
            long minutes = Math.max(0, (Config.limitMillis() - (now - l.lastSeen)) / 60_000);
            String state = l.kept ? "never rests" : l.resting ? "resting" : "working, " + minutes / 60 + " h " + minutes % 60 + " min left";
            c.getSource().sendSuccess(() -> Component.literal(Rest.name(l) + ", " + chunks + " chunks, " + l.playerName + ": " + state), false);
        }
        if (n == 0) c.getSource().sendSuccess(() -> Component.literal("No chunk loader."), false);
        return n;
    }
}
