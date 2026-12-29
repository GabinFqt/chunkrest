package com.gabinx.chunkrest;

import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import org.jetbrains.annotations.Nullable;

/** The claims and parties of Open Parties and Claims. By name, so the mod is not required. */
final class Claims {
    @Nullable private static final Methods M = Methods.find();

    private record Methods(Method api, Method claims, Method parties, Method claimAt, Method owner, Method partyOf, Method members, Method id) {
        @Nullable
        static Methods find() {
            try {
                Class<?> api = Class.forName("xaero.pac.common.server.api.OpenPACServerAPI");
                Class<?> claims = Class.forName("xaero.pac.common.claims.api.IClaimsManagerAPI"), claim = Class.forName("xaero.pac.common.claims.player.api.IPlayerChunkClaimAPI");
                Class<?> parties = Class.forName("xaero.pac.common.server.parties.party.api.IPartyManagerAPI");
                Class<?> party = Class.forName("xaero.pac.common.server.parties.party.api.IServerPartyAPI"), member = Class.forName("xaero.pac.common.parties.party.member.api.IPartyMemberAPI");
                return new Methods(api.getMethod("get", MinecraftServer.class), api.getMethod("getServerClaimsManager"), api.getMethod("getPartyManager"),
                        claims.getMethod("get", ResourceLocation.class, int.class, int.class), claim.getMethod("getPlayerId"),
                        parties.getMethod("getPartyByMember", UUID.class), party.getMethod("getMemberInfoStream"), member.getMethod("getUUID"));
            } catch (ReflectiveOperationException | LinkageError e) {
                return null;
            }
        }
    }

    /** The player who claimed this chunk. null: nobody, or not a player: the claims of the server (0) and those that expired (1). */
    @Nullable
    static UUID owner(ServerLevel level, long chunk) {
        if (M == null) return null;
        try {
            Object claim = M.claimAt.invoke(M.claims.invoke(M.api.invoke(null, level.getServer())), level.dimension().location(), ChunkPos.getX(chunk), ChunkPos.getZ(chunk));
            return claim != null && M.owner.invoke(claim) instanceof UUID id && id.getMostSignificantBits() != 0 ? id : null;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    /** The player and the members of the party. Empty: no party. */
    static Set<UUID> party(MinecraftServer server, UUID player) {
        if (M == null) return Set.of();
        try {
            Object party = M.partyOf.invoke(M.parties.invoke(M.api.invoke(null, server)), player);
            if (party == null) return Set.of();
            Set<UUID> all = new HashSet<>();
            for (Object member : ((Stream<?>) M.members.invoke(party)).toList()) all.add((UUID) M.id.invoke(member));
            return all;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return Set.of();
        }
    }

    private Claims() {}
}
