package com.gabinx.chunkrest;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/** One chunk loader (block, train, station, drone) in one dimension. */
final class Loader {
    /** source: BlockPos or UUID, as the mod gave it to NeoForge. */
    record Key(ResourceKey<Level> dimension, ResourceLocation mod, Comparable<?> source) {}

    final Key key;
    @Nullable UUID player;
    String playerName = "?";
    long lastSeen;
    boolean resting;
    long lastChunk;
    /** An operator said that it never rests. */
    boolean kept;
    /** Chunks around the one it asks for, when one ticket covers them all. */
    int radius;
    /** Chunks it should have and that we keep back: all of them while it rests, the ones still to load just after. */
    final LongOpenHashSet held = new LongOpenHashSet();
    final LongOpenHashSet heldTicking = new LongOpenHashSet();

    /** Its own block or entity unloaded during the rest, and it has not asked for anything since. */
    boolean silent;
    boolean wasEntity;
    /** Server tick at which a loader that stays silent after its wake-up has to prove that it still wants its chunks. 0: no check. */
    long proofBy;

    Loader(Key key) { this.key = key; }

    LongOpenHashSet held(boolean ticking) { return ticking ? heldTicking : held; }

    boolean holds() { return !held.isEmpty() || !heldTicking.isEmpty(); }

    int heldCount() { return area(held.size() + heldTicking.size()); }

    int area(int tickets) { return tickets * (2 * radius + 1) * (2 * radius + 1); }

    CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putString("dimension", key.dimension.location().toString());
        t.putString("mod", key.mod.toString());
        if (key.source instanceof BlockPos pos) t.putLong("pos", pos.asLong());
        else t.putUUID("uuid", (UUID) key.source);
        if (player != null) t.putUUID("player", player);
        t.putString("name", playerName);
        t.putLong("seen", lastSeen);
        t.putLong("chunk", lastChunk);
        t.putBoolean("resting", resting);
        t.putBoolean("kept", kept);
        t.putInt("radius", radius);
        t.putBoolean("silent", silent);
        t.putBoolean("entity", wasEntity);
        t.putLongArray("held", held.toLongArray());
        t.putLongArray("heldTicking", heldTicking.toLongArray());
        return t;
    }

    static Loader load(CompoundTag t) {
        Comparable<?> source = t.contains("pos") ? BlockPos.of(t.getLong("pos")) : t.getUUID("uuid");
        Loader l = new Loader(new Key(ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, ResourceLocation.parse(t.getString("dimension"))),
                ResourceLocation.parse(t.getString("mod")), source));
        if (t.hasUUID("player")) l.player = t.getUUID("player");
        l.playerName = t.getString("name");
        l.lastSeen = t.getLong("seen");
        l.lastChunk = t.getLong("chunk");
        l.resting = t.getBoolean("resting");
        l.kept = t.getBoolean("kept");
        l.radius = t.getInt("radius");
        l.silent = t.getBoolean("silent");
        l.wasEntity = t.getBoolean("entity");
        if (l.key.mod.equals(Doors.CLAIMS)) return l; // Open Parties and Claims asks for all its chunks when the world starts
        for (long c : t.getLongArray("held")) l.held.add(c);
        for (long c : t.getLongArray("heldTicking")) l.heldTicking.add(c);
        return l;
    }
}
