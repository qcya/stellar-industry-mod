package cn.fractalblock.chaos;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;

public final class ChaosIslandLayout {
    public static final int SPACING = 10_000;
    public static final int CORE_Y = 80;
    public static final int RADIUS = 160;
    static final int ORIGINAL_COLLAPSE_RADIUS = 240;
    static final int MOAT_RADIUS = 224;
    static final int OUTER_COUNT = 14;
    static final int CRYSTAL_COUNT = OUTER_COUNT + 7;

    private static final List<BlockPos> CRYSTALS = crystalOffsets();
    static final List<ChunkOffset> COLLAPSE_CHUNKS = collapseChunks(RADIUS);
    static final List<ChunkOffset> ORIGINAL_COLLAPSE_CHUNKS = collapseChunks(ORIGINAL_COLLAPSE_RADIUS);

    public static BlockPos closestCenter(int x, int z) {
        return new BlockPos(grid(x), CORE_Y, grid(z));
    }

    private static int grid(int coordinate) {
        return Math.floorDiv(coordinate + SPACING / 2, SPACING) * SPACING;
    }

    public static boolean isIslandCenter(BlockPos center) {
        return center.getY() == CORE_Y && (center.getX() != 0 || center.getZ() != 0)
            && center.getX() % SPACING == 0 && center.getZ() % SPACING == 0;
    }

    public static BlockPos crystalPosition(BlockPos center, int index) {
        return center.offset(CRYSTALS.get(index));
    }

    static List<BlockPos> crystalOffsetsList() {
        return CRYSTALS;
    }

    static boolean inside(int x, int z, int radius) {
        return x * x + z * z <= radius * radius;
    }

    static int chunkDistance(int dx, int dz) {
        int x = Math.max(dx, -dx - 15);
        int z = Math.max(dz, -dz - 15);
        return (int) Math.ceil(Math.hypot(x, z));
    }

    private static List<BlockPos> crystalOffsets() {
        var positions = new ArrayList<BlockPos>(CRYSTAL_COUNT);
        for (int i = 0; i < OUTER_COUNT; i++) {
            double angle = i * .45;
            positions.add(new BlockPos((int) (90 * Math.sin(angle)), 40, (int) (90 * Math.cos(angle))));
        }
        for (int i = 0; i < CRYSTAL_COUNT - OUTER_COUNT; i++) {
            double angle = (i + .5) * Math.PI * 2 / 7;
            positions.add(new BlockPos((int) Math.round(48 * Math.sin(angle)), 36,
                (int) Math.round(48 * Math.cos(angle))));
        }
        return List.copyOf(positions);
    }

    private static List<ChunkOffset> collapseChunks(int radius) {
        int span = radius / 16;
        var offsets = new ArrayList<ChunkOffset>();
        for (int x = -span; x <= span; x++) {
            for (int z = -span; z <= span; z++) {
                int distance = chunkDistance(x * 16, z * 16);
                if (distance <= radius) offsets.add(new ChunkOffset(x, z, distance));
            }
        }
        offsets.sort(Comparator.comparingInt(ChunkOffset::distance));
        return List.copyOf(offsets);
    }

    record ChunkOffset(int x, int z, int distance) {
        ChunkPos at(BlockPos center) {
            var origin = new ChunkPos(center);
            return new ChunkPos(origin.x + x, origin.z + z);
        }
    }

    private ChaosIslandLayout() {}
}
