package cn.fractalblock.chaos;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

final class ChaosIslandFeature extends Feature<NoneFeatureConfiguration> {
    ChaosIslandFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        if (!level.getLevel().dimension().equals(Level.END)) return false;

        ChunkPos chunkPos = new ChunkPos(context.origin());
        int startX = chunkPos.getMinBlockX();
        int startZ = chunkPos.getMinBlockZ();
        BlockPos center = ChaosIslandLayout.closestCenter(startX, startZ);
        int fromX = startX - center.getX();
        int fromZ = startZ - center.getZ();
        if (!ChaosIslandLayout.isIslandCenter(center)) return false;
        int distance = ChaosIslandLayout.chunkDistance(fromX, fromZ);
        if (distance > ChaosIslandTerrain.VOID_RADIUS) return false;
        boolean legacy = ChaosIslands.legacyTerrain(level.getLevel(), center);
        boolean collapsed = ChaosIslands.suppressed(level.getLevel(), center);
        if (legacy) {
            if (distance > ChaosIslandLayout.MOAT_RADIUS || collapsed) return false;
            placeLegacy(level, startX, startZ, fromX, fromZ);
        } else {
            ChaosIslandTerrain.place(level, context.random(), center, startX, startZ, collapsed);
        }
        if (!collapsed && chunkPos.equals(new ChunkPos(center))) {
            level.setBlock(center, ChaosContent.CORE.get().defaultBlockState()
                .setValue(ChaosCoreBlock.NATURAL, true).setValue(ChaosCoreBlock.SEALED, true)
                .setValue(ChaosCoreBlock.ORIGINAL_TERRAIN, !legacy), Block.UPDATE_CLIENTS);
        }
        return true;
    }

    private static void placeLegacy(WorldGenLevel level, int startX, int startZ, int fromX, int fromZ) {
        var chunk = level.getChunk(startX >> 4, startZ >> 4);
        var cursor = new BlockPos.MutableBlockPos();
        double seedPhase = Math.floorMod(level.getSeed(), 113L) * .189;
        for (int localX = 0; localX < 16; localX++) {
            for (int localZ = 0; localZ < 16; localZ++) {
                int x = fromX + localX;
                int z = fromZ + localZ;
                if (!ChaosIslandLayout.inside(x, z, ChaosIslandLayout.MOAT_RADIUS)) continue;
                var column = columnAt(x, z, seedPhase);
                int nativeTop = chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG, localX, localZ) + 1;
                int top = Math.max(nativeTop, Math.max(column.surface, column.pylonTip));
                for (int y = level.getMinBuildHeight(); y <= top; y++) {
                    cursor.set(startX + localX, y, startZ + localZ);
                    BlockState state = column.blockAt(y);
                    if (chunk.getBlockState(cursor) != state) level.setBlock(cursor, state, Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    private static Column columnAt(int x, int z, double seedPhase) {
        double distance = Math.hypot(x, z);
        double arc = Math.atan2(x, z);
        double ridges = Math.sin(arc * 4 + seedPhase) * 12 + Math.sin(arc * 9 - seedPhase) * 6;
        double edge = 130 + ridges;
        double surfaceNoise = Math.sin(x * .105 + seedPhase) * Math.cos(z * .084) * 5
            + Math.sin((x - z) * .238) * 2;
        double mass = Math.max(0, 1 - distance / edge);
        int surface = 0;
        int underside = 1;
        if (distance < edge) {
            surface = (int) (58 + 32 * Math.pow(mass, .58) + surfaceNoise);
            underside = (int) (58 - 34 * Math.pow(mass, .65) + surfaceNoise * .3);
        } else if (distance < ChaosIslandLayout.RADIUS - 1
                && Math.sin(arc * 11 + seedPhase) * Math.cos(distance * .22) > .62) {
            surface = (int) (58 + surfaceNoise);
            underside = surface - 3;
        }
        if (distance < 15) {
            surface = Math.max(surface, 94 - (int) (distance * .2));
            underside = Math.min(underside, 54);
        }
        int pylonTip = 0;
        for (BlockPos offset : ChaosIslandLayout.crystalOffsetsList()) {
            int dx = x - offset.getX();
            int dz = z - offset.getZ();
            if (dx * dx + dz * dz > 17) continue;
            pylonTip = ChaosIslandLayout.CORE_Y + offset.getY() - 1;
            if (Math.abs(dx) + Math.abs(dz) > 3) pylonTip -= 5 + Math.abs(dx + dz);
            break;
        }
        return new Column(x, z, distance, underside, surface, pylonTip);
    }

    private record Column(int x, int z, double distance, int underside, int surface, int pylonTip) {
        private BlockState blockAt(int y) {
            if (pylonTip > 0 && y > surface - 3 && y <= pylonTip) {
                return ChaosContent.INFUSED_OBSIDIAN.get().defaultBlockState();
            }
            if (y < underside || y > surface) return Blocks.AIR.defaultBlockState();
            if (Math.abs(x) <= 2 && z >= 10 && z <= 42 && y >= 79 && y < 84) return Blocks.AIR.defaultBlockState();
            if (distance < 13) {
                double cavity = distance * distance / 169 + (y - 83) * (y - 83) / 121.0;
                if (cavity < 1) {
                    if (distance < 2.7 && y <= 79) return ChaosContent.INFUSED_OBSIDIAN.get().defaultBlockState();
                    return Blocks.AIR.defaultBlockState();
                }
                if (cavity < 1.3) return ChaosContent.INFUSED_OBSIDIAN.get().defaultBlockState();
            }
            int chips = x * 734287 + y * 108919 + z * 1299709;
            if ((chips ^ (chips >>> 13)) % 19 == 0 && y > surface - 10 && distance < 120) {
                return Blocks.OBSIDIAN.defaultBlockState();
            }
            return Blocks.END_STONE.defaultBlockState();
        }
    }
}
