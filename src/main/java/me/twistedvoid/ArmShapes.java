package me.twistedvoid;

import java.util.Random;

/**
 * Terrain maths for the Twisted Void: a smooth, endless web of thick tendrils and arches.
 *
 * Two 3D noise fields A and B are both zero along winding curves. Everything close to those
 * curves is solid, which gives thick, round, fully connected tubes that never end. The
 * function depends only on the seed and the block position, so chunks always line up.
 */
public final class ArmShapes {
    public static final int SPAWN_Y = 96;
    public enum Kind { FLESH, BONE_DARK, ROT, CLAW }

    @FunctionalInterface
    public interface Sink { void set(int x, int y, int z, Kind kind); }

    private static final int STEP = 4;               // field is sampled every 4 blocks, then blended
    private static final double SCALE_XZ = 95.0;     // bigger = longer, lazier tendrils
    private static final double SCALE_Y = 62.0;
    private static final double Y_LOW = 18, Y_HIGH = 240, Y_FADE = 42;

    private final Perlin noiseA, noiseB, noiseThick;
    private final double thickness;

    /** density 0..1 controls how thick the tendrils are (0.75 is the default). */
    public ArmShapes(long seed, double density) {
        Random r = new Random(seed ^ 0x5DEECE66DL);
        noiseA = new Perlin(r.nextLong());
        noiseB = new Perlin(r.nextLong());
        noiseThick = new Perlin(r.nextLong());
        thickness = 0.105 + 0.10 * Math.max(0, Math.min(1, density));
    }

    /** Writes every solid block inside this chunk. Safe to call from any thread. */
    public void generate(int chunkX, int chunkZ, int minY, int maxY, Sink sink) {
        int x0 = chunkX << 4, z0 = chunkZ << 4;
        int ny = (maxY - minY) / STEP + 2;
        int nx = 16 / STEP + 1;
        double[][][] f = new double[nx][nx][ny];
        for (int i = 0; i < nx; i++)
            for (int k = 0; k < nx; k++)
                for (int j = 0; j < ny; j++)
                    f[i][k][j] = field(x0 + i * STEP, minY + j * STEP, z0 + k * STEP);

        for (int bx = 0; bx < 16; bx++) {
            int i = bx / STEP; double fx = (bx % STEP) / (double) STEP;
            for (int bz = 0; bz < 16; bz++) {
                int k = bz / STEP; double fz = (bz % STEP) / (double) STEP;
                for (int y = minY; y < maxY; y++) {
                    int j = (y - minY) / STEP; double fy = ((y - minY) % STEP) / (double) STEP;
                    double v = lerp(fy,
                            lerp(fz, lerp(fx, f[i][k][j], f[i + 1][k][j]), lerp(fx, f[i][k + 1][j], f[i + 1][k + 1][j])),
                            lerp(fz, lerp(fx, f[i][k][j + 1], f[i + 1][k][j + 1]), lerp(fx, f[i][k + 1][j + 1], f[i + 1][k + 1][j + 1])));
                    if (v < 0 && !(y >= SPAWN_Y && inSpawnShaft(x0 + bx, z0 + bz))) sink.set(x0 + bx, y, z0 + bz, Kind.FLESH);
                }
            }
        }
        spawnPlatform(x0, z0, minY, maxY, sink);
    }

    /** Negative inside the tendrils. */
    private double field(double x, double y, double z) {
        double px = x / SCALE_XZ, py = y / SCALE_Y, pz = z / SCALE_XZ;
        double a = noiseA.get(px, py, pz) + 0.22 * noiseA.get(px * 2.7 + 9, py * 2.7, pz * 2.7);
        double b = noiseB.get(px + 41, py, pz - 17) + 0.22 * noiseB.get(px * 2.7, py * 2.7 + 5, pz * 2.7);
        double distance = Math.sqrt(a * a + b * b);

        double fat = 0.78 + 0.55 * (noiseThick.get(x / 150.0, y / 110.0, z / 150.0) * 0.5 + 0.5);
        double edge = smooth((y - Y_LOW) / Y_FADE) * smooth((Y_HIGH - y) / Y_FADE);
        return distance - thickness * fat * edge;
    }

    /** A rounded stone disc to stand on, with a clear shaft above it. */
    private void spawnPlatform(int x0, int z0, int minY, int maxY, Sink sink) {
        if (x0 > 24 || x0 + 15 < -24 || z0 > 24 || z0 + 15 < -24) return;
        for (int bx = 0; bx < 16; bx++) {
            for (int bz = 0; bz < 16; bz++) {
                int wx = x0 + bx, wz = z0 + bz;
                double d = Math.sqrt((double) wx * wx + (double) wz * wz);
                if (d <= 12.5) {
                    int depth = (int) Math.round(5 * Math.sqrt(Math.max(0, 1 - (d / 12.5) * (d / 12.5)))) + 1;
                    for (int y = SPAWN_Y - depth; y < SPAWN_Y; y++) {
                        if (y >= minY && y < maxY) sink.set(wx, y, wz, Kind.FLESH);
                    }
                }
            }
        }
    }

    /** True when (x,z) is inside the shaft kept clear above the spawn platform. */
    public static boolean inSpawnShaft(int x, int z) { return x * x + z * z <= 16; }

    private static double smooth(double t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }

    private static double lerp(double t, double a, double b) { return a + (b - a) * t; }

    /** Classic improved Perlin noise, roughly -1 to 1. */
    private static final class Perlin {
        private final int[] p = new int[512];

        Perlin(long seed) {
            Random r = new Random(seed);
            int[] base = new int[256];
            for (int i = 0; i < 256; i++) base[i] = i;
            for (int i = 255; i > 0; i--) { int j = r.nextInt(i + 1); int t = base[i]; base[i] = base[j]; base[j] = t; }
            for (int i = 0; i < 512; i++) p[i] = base[i & 255];
        }

        double get(double x, double y, double z) {
            int xi = (int) Math.floor(x), yi = (int) Math.floor(y), zi = (int) Math.floor(z);
            double xf = x - xi, yf = y - yi, zf = z - zi;
            int X = xi & 255, Y = yi & 255, Z = zi & 255;
            double u = fade(xf), v = fade(yf), w = fade(zf);
            int a = p[X] + Y, aa = p[a] + Z, ab = p[a + 1] + Z;
            int b = p[X + 1] + Y, ba = p[b] + Z, bb = p[b + 1] + Z;
            return lerp(w,
                    lerp(v, lerp(u, grad(p[aa], xf, yf, zf), grad(p[ba], xf - 1, yf, zf)),
                            lerp(u, grad(p[ab], xf, yf - 1, zf), grad(p[bb], xf - 1, yf - 1, zf))),
                    lerp(v, lerp(u, grad(p[aa + 1], xf, yf, zf - 1), grad(p[ba + 1], xf - 1, yf, zf - 1)),
                            lerp(u, grad(p[ab + 1], xf, yf - 1, zf - 1), grad(p[bb + 1], xf - 1, yf - 1, zf - 1))));
        }

        private static double fade(double t) { return t * t * t * (t * (t * 6 - 15) + 10); }

        private static double grad(int hash, double x, double y, double z) {
            int h = hash & 15;
            double u = h < 8 ? x : y;
            double v = h < 4 ? y : (h == 12 || h == 14 ? x : z);
            return ((h & 1) == 0 ? u : -u) + ((h & 2) == 0 ? v : -v);
        }
    }
}
