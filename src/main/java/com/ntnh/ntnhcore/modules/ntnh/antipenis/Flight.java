package com.ntnh.ntnhcore.modules.ntnh.antipenis;

/** Run the same short pursuit on both sides. Only the server spawns projectiles and resolves the strike. */
final class Flight {

    static final int AIM = 12;
    static final int STOP = 26;
    static final int STRIKE = STOP + 4;

    double x, y, z;
    double prevX, prevY, prevZ;
    int age;

    Flight(Shape shape) {
        prevX = x = shape.base.chunkPosX + 0.5;
        prevY = y = shape.base.chunkPosY + 0.5;
        prevZ = z = shape.base.chunkPosZ + 0.5;
    }

    void tick(double targetX, double targetY, double targetZ) {
        age++;
        prevX = x;
        prevY = y;
        prevZ = z;
        double dx = targetX - x, dz = targetZ - z;
        double distance = Math.sqrt(dx * dx + dz * dz);
        // Keep the tip clear of the builder, even if they run underneath the base.
        if (distance > 4) {
            double step = (distance - 4) * 0.45 / distance;
            x += dx * step;
            z += dz * step;
        }
        y += (targetY + 3.5 - y) * 0.28;
    }

    boolean firing() {
        return age >= AIM && age < STOP;
    }
}
