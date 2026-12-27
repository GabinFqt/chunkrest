package com.gabinx.chunkrest;

import net.neoforged.neoforge.common.ModConfigSpec;

final class Config {
    static final ModConfigSpec SPEC;
    static final ModConfigSpec.DoubleValue HOURS;
    static final ModConfigSpec.IntValue AFK_MINUTES;
    static final ModConfigSpec.IntValue DISTANCE;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        HOURS = b.comment("A chunk loader rests after this many real hours without its owner online and without a player near its chunks.")
                .defineInRange("hours", 8.0, 0.001, 8760.0);
        AFK_MINUTES = b.comment("A connected player who does nothing for this many minutes counts as away.")
                .defineInRange("afkMinutes", 10, 1, 1440);
        DISTANCE = b.comment("A player this many chunks or less from a loaded chunk counts as a visit.")
                .defineInRange("distance", 4, 0, 32);
        SPEC = b.build();
    }

    static long limitMillis() { return (long) (HOURS.get() * 3_600_000L); }

    private Config() {}
}
