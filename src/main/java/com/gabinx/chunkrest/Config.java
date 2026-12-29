package com.gabinx.chunkrest;

import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.ModConfigSpec;

final class Config {
    static final ModConfigSpec SPEC;
    static final ModConfigSpec.DoubleValue HOURS;
    static final ModConfigSpec.IntValue AFK_MINUTES;
    static final ModConfigSpec.IntValue DISTANCE;
    static final ModConfigSpec.BooleanValue TEAMMATES;
    static final ModConfigSpec.BooleanValue FORCELOAD;
    static final ModConfigSpec.ConfigValue<List<? extends String>> SHARED_MODS;
    static final ModConfigSpec.ConfigValue<List<? extends String>> IGNORED_MODS;
    static final ModConfigSpec.ConfigValue<List<? extends String>> IGNORED_DIMENSIONS;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        HOURS = b.comment("A chunk loader rests after this many real hours without its owner online and without a player near its chunks.")
                .defineInRange("hours", 8.0, 0.001, 8760.0);
        AFK_MINUTES = b.comment("A connected player who does nothing for this many minutes counts as away.")
                .defineInRange("afkMinutes", 10, 1, 1440);
        DISTANCE = b.comment("A player this many chunks or less from a loaded chunk counts as a visit.")
                .defineInRange("distance", 4, 0, 32);
        TEAMMATES = b.comment("With FTB Teams: a teammate of the owner who plays anywhere counts as the owner.",
                        "The chunks of FTB Chunks belong to the whole team, and those of Open Parties and Claims to the whole party, whatever this says.")
                .define("teammates", false);
        FORCELOAD = b.comment("The chunks that a player forces with /forceload follow the rule too.",
                        "Those forced by the console, a function, a command block or a script never rest.")
                .define("forceload", false);
        SHARED_MODS = b.comment("Mods that put the loaders of all players under one name: any player who plays counts as the owner.")
                .defineListAllowEmpty("sharedMods", List.of("chunkloaders"), () -> "", o -> o instanceof String);
        IGNORED_MODS = b.comment("Mods whose loaders never rest. Ars Nouveau only forces chunks for a camera in use or to copy a small dimension.")
                .defineListAllowEmpty("ignoredMods", List.of("ars_nouveau"), () -> "", o -> o instanceof String);
        IGNORED_DIMENSIONS = b.comment("Dimensions where loaders never rest, for example \"minecraft:the_end\".")
                .defineListAllowEmpty("ignoredDimensions", List.of(), () -> "", o -> o instanceof String s && ResourceLocation.tryParse(s) != null);
        SPEC = b.build();
    }

    static long limitMillis() { return (long) (HOURS.get() * 3_600_000L); }

    static boolean ignored(Loader.Key key) {
        if (key.mod().equals(Doors.COMMAND) && !FORCELOAD.get()) return true;
        return IGNORED_MODS.get().contains(key.mod().getNamespace()) || IGNORED_DIMENSIONS.get().contains(key.dimension().location().toString());
    }

    static boolean shared(Loader.Key key) { return SHARED_MODS.get().contains(key.mod().getNamespace()); }

    private Config() {}
}
