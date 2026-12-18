package com.ntnh.ntnhcore.modules.ntnh.antipenis;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

import net.minecraft.world.ChunkPosition;

/** Per-world placement history. Only the last placement before a pause can complete a standalone build. */
final class BuildHistory {

    private static final int PAUSE = 3 * 20;
    private static final int BUILD_WINDOW = 10 * 20;
    private static final int HISTORY = 30 * 20;

    static final class Placement {

        final ChunkPosition pos;
        final int owner;
        final int state;
        final long time;

        Placement(ChunkPosition pos, int owner, int state, long time) {
            this.pos = pos;
            this.owner = owner;
            this.state = state;
            this.time = time;
        }
    }

    private final Map<ChunkPosition, Placement> recent = new LinkedHashMap<>();
    private final Map<Integer, Placement> pending = new HashMap<>();

    void place(ChunkPosition pos, int owner, int state, long time) {
        Placement placement = new Placement(pos, owner, state, time);
        recent.remove(pos);
        recent.put(pos, placement);
        pending.put(owner, placement);
    }

    void remove(ChunkPosition pos) {
        recent.remove(pos);
    }

    /**
     * Forget placements whose block no longer matches what was placed. Pistons, explosions and other mods change the
     * world without a place or break event, so a later identical block at the same spot is not this builder's.
     */
    void verify(ToIntFunction<ChunkPosition> stateAt) {
        recent.values()
            .removeIf(part -> part.state >= 0 && stateAt.applyAsInt(part.pos) != part.state);
    }

    List<Placement> ready(long now) {
        var oldest = recent.values()
            .iterator();
        while (oldest.hasNext() && oldest.next().time < now - HISTORY) oldest.remove();

        List<Placement> ready = new ArrayList<>();
        var iterator = pending.values()
            .iterator();
        while (iterator.hasNext()) {
            Placement last = iterator.next();
            if (now - last.time < PAUSE) continue;
            iterator.remove();
            if (last.state >= 0 && recent.get(last.pos) == last) ready.add(last);
        }
        return ready;
    }

    Shape match(Placement last, ToIntFunction<ChunkPosition> stateAt, Predicate<ChunkPosition> clear) {
        Shape shape = Shape.find(last.pos, pos -> {
            Placement part = recent.get(pos);
            return part != null && part.owner == last.owner
                && part.state == last.state
                && last.time - part.time <= BUILD_WINDOW
                && stateAt.applyAsInt(pos) == last.state;
        }, clear);
        if (shape == null) return null;

        // A new floor, scaffold or neighbouring wall by this builder is evidence of a larger project.
        int nearby = 0;
        for (Placement part : recent.values()) {
            if (part.owner == last.owner && Math.abs(part.pos.chunkPosX - shape.base.chunkPosX) <= 4
                && Math.abs(part.pos.chunkPosZ - shape.base.chunkPosZ) <= 4
                && Math.abs(part.pos.chunkPosY - shape.base.chunkPosY) <= 4) {
                if (++nearby > Shape.WIDTH.length) return null;
            }
        }
        return shape;
    }
}
