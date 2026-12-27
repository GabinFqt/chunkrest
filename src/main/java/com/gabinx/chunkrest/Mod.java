package com.gabinx.chunkrest;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.logging.LogUtils;
import java.util.Map;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
                .then(Commands.literal("all").requires(s -> s.hasPermission(2)).executes(c -> list(c, null))));
    }

    /** The loaders of a player, or all of them. */
    private static int list(CommandContext<CommandSourceStack> c, UUID player) {
        var server = c.getSource().getServer();
        Map<Loader.Key, Rest.Real> real = Rest.real(server);
        long now = System.currentTimeMillis();
        int n = 0;
        for (Loader l : RestData.get(server).loaders.values()) {
            Rest.Real r = real.get(l.key);
            int chunks = l.heldCount() + (r == null ? 0 : r.count());
            if (chunks == 0 || player != null && !player.equals(l.player)) continue;
            n++;
            long minutes = Math.max(0, (Config.limitMillis() - (now - l.lastSeen)) / 60_000);
            String state = l.resting ? "resting" : "working, " + minutes / 60 + " h " + minutes % 60 + " min left";
            c.getSource().sendSuccess(() -> Component.literal(Rest.name(l) + ", " + chunks + " chunks, " + l.playerName + ": " + state), false);
        }
        if (n == 0) c.getSource().sendSuccess(() -> Component.literal("No chunk loader."), false);
        return n;
    }
}
