package cn.fractalblock.chaos;

/** The 2D simplex field used by Draconic Evolution's Chaos Island generator. */
final class ChaosIslandNoise {
    // Stefan Gustavson's simplex noise, with the gradients and permutation used by Brandon's Core.
    private static final double SKEW = (Math.sqrt(3) - 1) / 2;
    private static final double UNSKEW = (3 - Math.sqrt(3)) / 6;
    private static final int[][] GRADIENTS = {
        {1, 1}, {-1, 1}, {1, -1}, {-1, -1}, {1, 0}, {-1, 0},
        {1, 0}, {-1, 0}, {0, 1}, {0, -1}, {0, 1}, {0, -1}
    };
    private static final int[] PERMUTATION = {
        151, 160, 137, 91, 90, 15, 131, 13, 201, 95, 96, 53, 194, 233, 7, 225,
        140, 36, 103, 30, 69, 142, 8, 99, 37, 240, 21, 10, 23, 190, 6, 148,
        247, 120, 234, 75, 0, 26, 197, 62, 94, 252, 219, 203, 117, 35, 11, 32,
        57, 177, 33, 88, 237, 149, 56, 87, 174, 20, 125, 136, 171, 168, 68, 175,
        74, 165, 71, 134, 139, 48, 27, 166, 77, 146, 158, 231, 83, 111, 229, 122,
        60, 211, 133, 230, 220, 105, 92, 41, 55, 46, 245, 40, 244, 102, 143, 54,
        65, 25, 63, 161, 1, 216, 80, 73, 209, 76, 132, 187, 208, 89, 18, 169,
        200, 196, 135, 130, 116, 188, 159, 86, 164, 100, 109, 198, 173, 186, 3, 64,
        52, 217, 226, 250, 124, 123, 5, 202, 38, 147, 118, 126, 255, 82, 85, 212,
        207, 206, 59, 227, 47, 16, 58, 17, 182, 189, 28, 42, 223, 183, 170, 213,
        119, 248, 152, 2, 44, 154, 163, 70, 221, 153, 101, 155, 167, 43, 172, 9,
        129, 22, 39, 253, 19, 98, 108, 110, 79, 113, 224, 232, 178, 185, 112, 104,
        218, 246, 97, 228, 251, 34, 242, 193, 238, 210, 144, 12, 191, 179, 162, 241,
        81, 51, 145, 235, 249, 14, 239, 107, 49, 192, 214, 31, 181, 199, 106, 157,
        184, 84, 204, 176, 115, 121, 50, 45, 127, 4, 150, 254, 138, 236, 205, 93,
        222, 114, 67, 29, 24, 72, 243, 141, 128, 195, 78, 66, 215, 61, 156, 180
    };

    static double sample(double x, double z) {
        double skew = (x + z) * SKEW;
        int i = floor(x + skew);
        int j = floor(z + skew);
        double offset = (i + j) * UNSKEW;
        double dx = x - (i - offset);
        double dz = z - (j - offset);
        int stepX = dx > dz ? 1 : 0;
        int stepZ = 1 - stepX;
        return 70 * (corner(i, j, dx, dz)
            + corner(i + stepX, j + stepZ, dx - stepX + UNSKEW, dz - stepZ + UNSKEW)
            + corner(i + 1, j + 1, dx + (2 * UNSKEW - 1), dz + (2 * UNSKEW - 1)));
    }

    private static int floor(double value) {
        // Match the upstream result at negative integer boundaries as well.
        return value >= 0 ? (int) value : (int) value - 1;
    }

    private static double corner(int i, int j, double x, double z) {
        double influence = .5 - x * x - z * z;
        if (influence <= 0) return 0;
        int[] gradient = GRADIENTS[PERMUTATION[(i + PERMUTATION[j & 255]) & 255] % GRADIENTS.length];
        influence *= influence;
        return influence * influence * (gradient[0] * x + gradient[1] * z);
    }

    private ChaosIslandNoise() { }
}
