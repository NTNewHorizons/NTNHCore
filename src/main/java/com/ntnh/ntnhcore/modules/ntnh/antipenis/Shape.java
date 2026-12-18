package com.ntnh.ntnhcore.modules.ntnh.antipenis;

import java.util.function.Predicate;

import net.minecraft.world.ChunkPosition;

/** Coordinates are relative to the middle of the three-block base. */
final class Shape {

    static final int[] WIDTH = { 0, -1, 1, 0, 0 };
    static final int[] HEIGHT = { 0, 0, 0, 1, 2 };
    final ChunkPosition base;
    final boolean alongZ;

    Shape(ChunkPosition base, boolean alongZ) {
        this.base = base;
        this.alongZ = alongZ;
    }

    ChunkPosition at(int width, int height, int depth) {
        return new ChunkPosition(
            base.chunkPosX + (alongZ ? depth : width),
            base.chunkPosY + height,
            base.chunkPosZ + (alongZ ? width : depth));
    }

    ChunkPosition block(int i) {
        return at(WIDTH[i], HEIGHT[i], 0);
    }

    // The last placement can be any of the five blocks, in either orientation.
    static Shape find(ChunkPosition last, Predicate<ChunkPosition> placed, Predicate<ChunkPosition> clear) {
        for (int axis = 0; axis < 2; axis++) {
            Shape origin = new Shape(last, axis == 1);
            for (int i = 0; i < WIDTH.length; i++) {
                ChunkPosition base = origin.at(-WIDTH[i], -HEIGHT[i], 0);
                if (!placed.test(base)) continue;
                Shape shape = new Shape(base, origin.alongZ);
                if (shape.matches(placed, clear)) return shape;
            }
        }
        return null;
    }

    private boolean matches(Predicate<ChunkPosition> placed, Predicate<ChunkPosition> clear) {
        for (int i = 1; i < WIDTH.length; i++) {
            if (!placed.test(block(i))) return false;
        }
        // Keep a full border around the silhouette, including diagonals and the space above it.
        for (int w = -2; w <= 2; w++) {
            for (int h = 0; h <= 3; h++) {
                for (int d = -1; d <= 1; d++) {
                    if (d == 0 && (h == 0 && Math.abs(w) <= 1 || w == 0 && h <= 2)) continue;
                    if (!clear.test(at(w, h, d))) return false;
                }
            }
        }
        return true;
    }
}
