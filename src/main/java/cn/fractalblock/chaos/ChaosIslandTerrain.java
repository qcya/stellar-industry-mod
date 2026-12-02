package cn.fractalblock.chaos;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/** Draconic Evolution 3.1.4.633 density, chamber, debris rings and obelisk profiles. */
final class ChaosIslandTerrain {
    static final int VOID_RADIUS = 768;
    private static final int SIZE = ChaosIslandLayout.RADIUS;
    private static final int CORE_Y = ChaosIslandLayout.CORE_Y;
    private static final int CORE_WIDTH = 20;
    private static final int CORE_HEIGHT = 10;
    private static final int PILLAR_DEPTH = 25;
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    private static final BlockState CAVE_AIR = Blocks.CAVE_AIR.defaultBlockState();
    private static final BlockState OBSIDIAN = Blocks.OBSIDIAN.defaultBlockState();
    private static final BlockState END_STONE = Blocks.END_STONE.defaultBlockState();

    static void place(WorldGenLevel level, RandomSource random, BlockPos center, int startX, int startZ, boolean collapsed) {
        var chunk = level.getChunk(startX >> 4, startZ >> 4);
        var cursor = new BlockPos.MutableBlockPos();
        for (int localX = 0; localX < 16; localX++) {
            for (int localZ = 0; localZ < 16; localZ++) {
                int worldX = startX + localX;
                int worldZ = startZ + localZ;
                int x = worldX - center.getX();
                int z = worldZ - center.getZ();
                int distance = x * x + z * z;
                if (distance >= VOID_RADIUS * VOID_RADIUS) continue;

                int top = chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG, localX, localZ) + 1;
                boolean island = !collapsed && distance <= ChaosIslandLayout.ORIGINAL_COLLAPSE_RADIUS
                    * ChaosIslandLayout.ORIGINAL_COLLAPSE_RADIUS;
                Column column = island ? columnAt(center, x, z, distance) : null;
                int debris = debrisHeight(random, x, distance);
                if (column != null) top = Math.max(top, column.top());
                top = Math.min(Math.max(top, debris), level.getMaxBuildHeight() - 1);
                for (int y = level.getMinBuildHeight(); y <= top; y++) {
                    BlockState state = column != null ? column.block(y, random) : AIR;
                    if (y == debris) state = END_STONE;
                    cursor.set(worldX, y, worldZ);
                    if (state != chunk.getBlockState(cursor)) level.setBlock(cursor, state, Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    private static int debrisHeight(RandomSource random, int x, int distance) {
        for (int outer = SIZE * 4; outer > SIZE * 4 - 160; outer -= 40) {
            int inner = outer - 20;
            if (distance < inner * inner || distance >= outer * outer) continue;
            int y = CORE_Y + 10 + (int) (-x * .1) + random.nextInt(10) - 5;
            if (random.nextFloat() < .1f) return y;
            break;
        }
        return Integer.MIN_VALUE;
    }

    private static Column columnAt(BlockPos center, int x, int z, int distance) {
        double weightedNoise = 0;
        double drag = 0;
        for (int octave = 1; octave <= 4; octave++) {
            double noise = (ChaosIslandNoise.sample(center.getX() + (double) x / SIZE * octave,
                center.getZ() + (double) z / SIZE * octave) + 1) * .005;
            weightedNoise += noise * octave * 10;
            drag += noise * .001;
        }

        Obelisk obelisk = null;
        for (BlockPos offset : ChaosIslandLayout.crystalOffsetsList()) {
            int dx = x - offset.getX();
            int dz = z - offset.getZ();
            if (dx * dx + dz * dz <= 12) {
                obelisk = new Obelisk(CORE_Y + offset.getY() - 1, dx, dz);
                break;
            }
        }
        return new Column(x, z, distance, weightedNoise, drag, obelisk);
    }

    private record Column(int x, int z, int distance, double noise, double drag, Obelisk obelisk) {
        int top() {
            return obelisk != null ? Math.max(CORE_Y + 15, obelisk.y + 4) : CORE_Y + 15;
        }

        BlockState block(int y, RandomSource random) {
            if (obelisk != null && y >= obelisk.y - PILLAR_DEPTH && y <= obelisk.y + 4) {
                BlockState pillar = obelisk.block(y - obelisk.y, random);
                if (pillar != null) return pillar;
            }
            int dy = y - CORE_Y;
            if (Math.abs(dy) >= 16) return AIR;
            int radius3d = distance + dy * dy;
            int height = Math.abs(dy);
            if (height <= CORE_HEIGHT && distance <= CORE_WIDTH * CORE_WIDTH) {
                BlockState chamber = chamber(height, radius3d, random);
                if (chamber != null) return chamber;
            }

            double scaledDistance = Math.sqrt(radius3d) * 80 / SIZE;
            double plateau = Math.min(1, (.5 - height / 32.0) * 2.5);
            double density = (Math.max(0, noise - drag * scaledDistance) + (.5 - height / 32.0) * .15)
                * plateau * 20 / scaledDistance;
            if (density <= .1) return AIR;
            return scaledDistance < 60 && scaledDistance <= random.nextInt(60) ? OBSIDIAN : END_STONE;
        }

        private BlockState chamber(int height, int radius3d, RandomSource random) {
            int wall = (CORE_HEIGHT - height) * CORE_WIDTH / CORE_HEIGHT;
            wall -= wall * wall / 100;
            if (Math.abs(x) > wall || Math.abs(z) > wall) return null;
            double limit = CORE_WIDTH - 3 - height * height / 10.0;
            double outside = radius3d - limit * limit;
            if (outside > 0 && random.nextDouble() * 3 < outside) return null;

            int inner = height - 3;
            if (inner >= 0 && distance <= inner * inner) {
                return radius3d < 81 ? ChaosContent.INFUSED_OBSIDIAN.get().defaultBlockState() : OBSIDIAN;
            }
            return distance >= (wall - 1) * (wall - 1) ? OBSIDIAN : CAVE_AIR;
        }
    }

    private record Obelisk(int y, int x, int z) {
        BlockState block(int height, RandomSource random) {
            int edge = Math.max(Math.abs(x), Math.abs(z));
            if (height == 4 && edge <= 2) return Blocks.NETHER_BRICK_SLAB.defaultBlockState();
            if (height >= 0 && height < 4 && edge == 2) return cage();
            if (height == 0 && x == 0 && z == 0) return ChaosContent.INFUSED_OBSIDIAN.get().defaultBlockState();
            if (height >= 0 || random.nextDouble() >= 1 + (double) height / PILLAR_DEPTH) return null;
            float material = random.nextFloat();
            if (material < .1f) return ChaosContent.INFUSED_OBSIDIAN.get().defaultBlockState();
            return material < .4f ? Blocks.NETHER_BRICKS.defaultBlockState() : OBSIDIAN;
        }

        private BlockState cage() {
            // Chunk-local writes set the rail connections even when a cage straddles a chunk boundary.
            return Blocks.IRON_BARS.defaultBlockState()
                .setValue(IronBarsBlock.NORTH, Math.abs(x) == 2 && z > -2)
                .setValue(IronBarsBlock.SOUTH, Math.abs(x) == 2 && z < 2)
                .setValue(IronBarsBlock.EAST, Math.abs(z) == 2 && x < 2)
                .setValue(IronBarsBlock.WEST, Math.abs(z) == 2 && x > -2);
        }
    }

    private ChaosIslandTerrain() { }
}
