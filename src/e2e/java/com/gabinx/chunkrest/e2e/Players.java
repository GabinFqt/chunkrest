package com.gabinx.chunkrest.e2e;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.arguments.StringArgumentType;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

/** Players without a client, in the list of the server like real ones. */
@Mod("chunkrest_e2e")
public final class Players {
    private static final java.util.Map<BlockPos, net.minecraft.server.level.ServerLevel> CHARGED = new java.util.HashMap<>();

    /** Like the World Spike of Railcraft: asks when it is placed, never again, and keeps its chunks as long as its block is there. */
    private static final net.neoforged.neoforge.common.world.chunk.TicketController ONCE = new net.neoforged.neoforge.common.world.chunk.TicketController(
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("chunkrest_e2e", "once"), (level, tickets) -> tickets.getBlockTickets().keySet().forEach(pos -> {
                if (!level.getBlockState(pos).is(net.minecraft.world.level.block.Blocks.CHEST)) tickets.removeAllTickets(pos);
            }));

    public Players(net.neoforged.bus.api.IEventBus bus) {
        bus.addListener((net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent e) -> e.register(ONCE));
        NeoForge.EVENT_BUS.addListener(Players::commands);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.tick.ServerTickEvent.Pre e) -> CHARGED.forEach((pos, level) -> {
            if (!level.shouldTickBlocksAt(net.minecraft.world.level.ChunkPos.asLong(pos))) return;
            for (net.minecraft.core.Direction side : net.minecraft.core.Direction.values()) {
                var energy = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.BLOCK, pos, side);
                if (energy != null) energy.receiveEnergy(1_000_000, false);
            }
        }));
    }

    private static final java.util.Map<BlockPos, Object> STATIONS = new java.util.HashMap<>();

    private static String train(net.minecraft.server.MinecraftServer server, net.minecraft.server.level.ServerLevel level, BlockPos pos, String what, java.util.UUID owner) throws ReflectiveOperationException {
        if (what.equals("assemble")) {
            Object be = level.getBlockEntity(pos);
            Object station = be.getClass().getMethod("getStation").invoke(be);
            if (station == null) return "no station on the track yet";
            STATIONS.put(pos, station);
            be.getClass().getMethod("enterAssemblyMode", ServerPlayer.class).invoke(be, (Object) null);
            be.getClass().getMethod("assemble", java.util.UUID.class).invoke(be, owner);
            var error = be.getClass().getDeclaredField("lastException");
            error.setAccessible(true);
            Object problem = error.get(be);
            be.getClass().getMethod("exitAssemblyMode").invoke(be);
            if (problem != null) return "not assembled: " + ((Component) problem.getClass().getField("component").get(problem)).getString();
        }
        Object station = STATIONS.get(pos);
        Object railways = Class.forName("com.simibubi.create.Create").getField("RAILWAYS").get(null);
        for (Object train : ((java.util.Map<?, ?>) railways.getClass().getField("trains").get(railways)).values()) {
            if (!owner.equals(train.getClass().getField("owner").get(train))) continue;
            if (what.equals("leave")) train.getClass().getMethod("leaveStation").invoke(train);
            if (what.equals("arrive")) {
                train.getClass().getMethod("setCurrentStation", station.getClass()).invoke(train, station);
                station.getClass().getMethod("reserveFor", train.getClass()).invoke(station, train);
            }
        }
        Object present = station.getClass().getMethod("getPresentTrain").invoke(station);
        return present == null ? "station empty" : "one at the station";
    }

    private static void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("bot").requires(s -> s.hasPermission(2))
                .then(Commands.literal("join").then(Commands.argument("name", StringArgumentType.word()).executes(c -> {
                    var server = c.getSource().getServer();
                    String name = StringArgumentType.getString(c, "name");
                    var cookie = CommonListenerCookie.createInitial(new GameProfile(UUIDUtil.createOfflinePlayerUUID(name), name), false);
                    ServerPlayer p = new ServerPlayer(server, server.overworld(), cookie.gameProfile(), cookie.clientInformation());
                    server.getPlayerList().op(cookie.gameProfile());
                    Connection connection = new Connection(PacketFlow.SERVERBOUND);
                    new EmbeddedChannel(connection);
                    NetworkRegistry.configureMockConnection(connection);
                    server.getPlayerList().placeNewPlayer(connection, p, cookie);
                    c.getSource().sendSuccess(() -> Component.literal(name + " is here"), false);
                    return 1;
                })))
                .then(Commands.literal("leave").then(Commands.argument("name", StringArgumentType.word()).executes(c -> {
                    var list = c.getSource().getServer().getPlayerList();
                    list.remove(list.getPlayerByName(StringArgumentType.getString(c, "name")));
                    return 1;
                })))
                // The chunks follow a player when the client answers a teleport. A bot has no client.
                .then(Commands.literal("tp").then(Commands.argument("name", StringArgumentType.word())
                        .then(Commands.argument("pos", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos()).executes(c -> {
                            ServerPlayer p = c.getSource().getServer().getPlayerList().getPlayerByName(StringArgumentType.getString(c, "name"));
                            BlockPos to = net.minecraft.commands.arguments.coordinates.BlockPosArgument.getBlockPos(c, "pos");
                            p.teleportTo(c.getSource().getLevel(), to.getX() + 0.5, to.getY(), to.getZ() + 0.5, p.getYRot() + 10, 0);
                            c.getSource().getLevel().getChunkSource().move(p);
                            return 1;
                        }))))
                // A train of Create: assembled at a station, then sent away or brought back without waiting for the trip.
                .then(Commands.literal("train").then(Commands.argument("pos", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                        .then(Commands.argument("what", StringArgumentType.word()).then(Commands.argument("name", StringArgumentType.word()).executes(c -> {
                            String said;
                            try {
                                said = train(c.getSource().getServer(), c.getSource().getLevel(), net.minecraft.commands.arguments.coordinates.BlockPosArgument.getBlockPos(c, "pos").immutable(),
                                        StringArgumentType.getString(c, "what"), UUIDUtil.createOfflinePlayerUUID(StringArgumentType.getString(c, "name")));
                            } catch (ReflectiveOperationException e) {
                                said = "failed: " + e + " " + e.getCause();
                            }
                            String text = said;
                            c.getSource().sendSuccess(() -> Component.literal("train: " + text), false);
                            return 1;
                        })))))
                // Turns the head: the only sign of life of a bot.
                .then(Commands.literal("look").then(Commands.argument("name", StringArgumentType.word()).executes(c -> {
                    ServerPlayer p = c.getSource().getServer().getPlayerList().getPlayerByName(StringArgumentType.getString(c, "name"));
                    p.setYRot(p.getYRot() + 10);
                    return 1;
                })))
                // Fills a machine with energy each tick, as long as its chunk is awake.
                .then(Commands.literal("charge").then(Commands.argument("pos", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos()).executes(c -> {
                    CHARGED.put(net.minecraft.commands.arguments.coordinates.BlockPosArgument.getBlockPos(c, "pos").immutable(), c.getSource().getLevel());
                    return 1;
                })))
                // A command typed by a bot: some mods look at who types before they accept it, and "execute as" is not enough.
                .then(Commands.literal("type").then(Commands.argument("name", StringArgumentType.word()).then(Commands.argument("command", StringArgumentType.greedyString()).executes(c -> {
                    var server = c.getSource().getServer();
                    ServerPlayer p = server.getPlayerList().getPlayerByName(StringArgumentType.getString(c, "name"));
                    server.getCommands().performPrefixedCommand(p.createCommandSourceStack(), StringArgumentType.getString(c, "command"));
                    return 1;
                }))))
                .then(Commands.literal("uncharge").executes(c -> { CHARGED.clear(); return 1; }))
                // A loader that asks once for the chunk of its block.
                .then(Commands.literal("once").then(Commands.argument("pos", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos()).executes(c -> {
                    BlockPos pos = net.minecraft.commands.arguments.coordinates.BlockPosArgument.getBlockPos(c, "pos").immutable();
                    ONCE.forceChunk(c.getSource().getLevel(), pos, pos.getX() >> 4, pos.getZ() >> 4, true, true);
                    return 1;
                })))
                .then(Commands.literal("ticks").then(Commands.argument("pos", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos()).executes(c -> {
                    BlockPos pos = net.minecraft.commands.arguments.coordinates.BlockPosArgument.getBlockPos(c, "pos");
                    boolean on = c.getSource().getLevel().shouldTickBlocksAt(net.minecraft.world.level.ChunkPos.asLong(pos));
                    c.getSource().sendSuccess(() -> Component.literal(on ? "awake" : "asleep"), false);
                    return on ? 1 : 0;
                }))));
    }
}
