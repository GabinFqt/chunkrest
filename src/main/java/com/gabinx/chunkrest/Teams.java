package com.gabinx.chunkrest;

import java.lang.reflect.Method;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.jetbrains.annotations.Nullable;

/** The teams of FTB Teams. By name, so the mod is not required. */
final class Teams {
    @Nullable private static final Methods M = Methods.find();

    private record Methods(Method api, Method loaded, Method manager, Method ofPlayer, Method byId, Method members) {
        @Nullable
        static Methods find() {
            try {
                Class<?> entry = Class.forName("dev.ftb.mods.ftbteams.api.FTBTeamsAPI"), api = Class.forName("dev.ftb.mods.ftbteams.api.FTBTeamsAPI$API");
                Class<?> manager = Class.forName("dev.ftb.mods.ftbteams.api.TeamManager"), team = Class.forName("dev.ftb.mods.ftbteams.api.Team");
                return new Methods(entry.getMethod("api"), api.getMethod("isManagerLoaded"), api.getMethod("getManager"),
                        manager.getMethod("getTeamForPlayerID", UUID.class), manager.getMethod("getTeamByID", UUID.class), team.getMethod("getMembers"));
            } catch (ReflectiveOperationException | LinkageError e) {
                return null;
            }
        }
    }

    /** The members of the team with this id. Empty: no such team. */
    static Set<UUID> byId(UUID team) { return M == null ? Set.of() : members(M.byId, team); }

    /** The player and the teammates. Empty: no team. */
    static Set<UUID> ofPlayer(UUID player) { return M == null ? Set.of() : members(M.ofPlayer, player); }

    private static Set<UUID> members(Method search, UUID id) {
        try {
            Object api = M.api.invoke(null);
            if (api == null || !(boolean) M.loaded.invoke(api)) return Set.of();
            Optional<?> team = (Optional<?>) search.invoke(M.manager.invoke(api), id);
            if (team.isEmpty()) return Set.of();
            @SuppressWarnings("unchecked") Set<UUID> members = (Set<UUID>) M.members.invoke(team.get());
            return members;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return Set.of();
        }
    }

    private Teams() {}
}
