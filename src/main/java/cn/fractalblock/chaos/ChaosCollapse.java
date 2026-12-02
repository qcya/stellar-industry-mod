package cn.fractalblock.chaos;

import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkType;
import net.minecraft.world.level.chunk.storage.ChunkSerializer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

final class ChaosCollapse {
    static final int RADIUS = 300;
    private static final int READ_AHEAD = 8;
    private static final long RESUME_COUNTDOWN = -1;
    private static final AtomicLong NEXT_TICKET = new AtomicLong();
    private static final TicketType<Long> TICKET = TicketType.create("chaos_crystal_implosion", Long::compare);
    private static final int REMOVE_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    private final long ticketKey = NEXT_TICKET.getAndIncrement();
    private final BlockPos center;
    private final List<ChaosIslandLayout.ChunkOffset> chunks;
    private final int radius;
    private final boolean island;
    private final boolean legacyScope;
    private final boolean ringOrder;
    private final Set<ChunkPos> repairs = new LinkedHashSet<>();
    private final Map<ChunkPos, CompletableFuture<Boolean>> existingChunks = new HashMap<>();
    private long detonatesAt;
    private boolean detonated;
    private boolean legacyDetonation;
    private int next;
    private int ring;
    private int ringColumn;
    private int ringPrefetch;
    private int ringY = Integer.MAX_VALUE;
    private int ringBottom;
    private final BlockPos.MutableBlockPos ringCursor = new BlockPos.MutableBlockPos();
    private ChunkPos ticket;
    private Work work;

    private ChaosCollapse(BlockPos center, long detonatesAt, List<ChaosIslandLayout.ChunkOffset> chunks, int radius,
                          boolean island, boolean legacyScope, boolean ringOrder) {
        this.center = center.immutable();
        this.detonatesAt = detonatesAt;
        this.chunks = chunks;
        this.radius = radius;
        this.island = island;
        this.legacyScope = legacyScope;
        this.ringOrder = ringOrder;
    }

    static ChaosCollapse start(BlockPos center, long deadline, boolean island) {
        return new ChaosCollapse(center, deadline, collapseChunks(center), RADIUS, island, false, true);
    }

    static ChaosCollapse load(BlockPos center, CompoundTag tag, boolean island, boolean originalTerrain) {
        boolean oldSave = !tag.contains("legacy_scope");
        boolean legacyScope = oldSave || tag.getBoolean("legacy_scope");
        boolean detonated = tag.getBoolean("detonated");
        long deadline = oldSave && !detonated ? RESUME_COUNTDOWN : tag.getLong("at");
        var collapse = legacyScope ? new ChaosCollapse(center, deadline,
            originalTerrain ? ChaosIslandLayout.ORIGINAL_COLLAPSE_CHUNKS : ChaosIslandLayout.COLLAPSE_CHUNKS,
            originalTerrain ? ChaosIslandLayout.ORIGINAL_COLLAPSE_RADIUS : ChaosIslandLayout.RADIUS, island, true, false)
            : new ChaosCollapse(center, deadline, collapseChunks(center), RADIUS, island, false, tag.getBoolean("ring_order"));
        collapse.detonated = detonated;
        collapse.legacyDetonation = (oldSave && detonated) || tag.getBoolean("legacy_detonation");
        collapse.next = Math.clamp(tag.getInt("next"), 0, collapse.chunks.size());
        if (collapse.ringOrder) {
            collapse.ring = Math.clamp(tag.getInt("ring"), 0, RADIUS);
            if (collapse.ring < RADIUS) {
                collapse.ringColumn = Math.clamp(tag.getInt("ring_column"), 0, Rings.COLUMNS[collapse.ring].length);
                collapse.next = 0;
            } else {
                collapse.next = collapse.chunks.size();
            }
        }
        return collapse;
    }

    int radius() {
        return radius;
    }

    BlockPos center() {
        return center;
    }

    long detonatesAt() {
        return detonatesAt;
    }

    CompoundTag save() {
        var tag = new CompoundTag();
        tag.putLong("at", detonatesAt);
        tag.putBoolean("detonated", detonated);
        tag.putBoolean("legacy_scope", legacyScope);
        if (legacyDetonation) tag.putBoolean("legacy_detonation", true);
        tag.putInt("next", next);
        if (ringOrder) {
            tag.putBoolean("ring_order", true);
            tag.putInt("ring", ring);
            tag.putInt("ring_column", ringColumn);
        }
        return tag;
    }

    boolean finished(long now) {
        return detonated && next >= chunks.size() && repairs.isEmpty()
            && (legacyDetonation || now - detonatesAt > ChaosImplosionEffects.VISUAL_TICKS);
    }

    void recheck(ChunkPos chunk) {
        if (ringOrder) {
            int nearest = ChaosIslandLayout.chunkDistance(chunk.getMinBlockX() - center.getX(),
                chunk.getMinBlockZ() - center.getZ());
            if (nearest < ring && !chunk.equals(ticket)) repairs.add(chunk);
            return;
        }
        for (int i = 0; i < next; i++) {
            if (chunks.get(i).at(center).equals(chunk)) {
                repairs.add(chunk);
                return;
            }
        }
    }

    void tick(ServerLevel level, ChaosIslands data, Budget budget) {
        long now = level.getGameTime();
        if (finished(now)) return;
        if (detonatesAt == RESUME_COUNTDOWN) {
            detonatesAt = now + ChaosImplosionEffects.PRELUDE_TICKS;
            data.setDirty();
        }
        long elapsed = now - detonatesAt;
        if (!legacyDetonation && elapsed <= ChaosImplosionEffects.VISUAL_TICKS) {
            ChaosImplosionEffects.tick(level, center, -elapsed, radius, detonatesAt);
        }
        if (elapsed < 0) return;
        if (!detonated) {
            detonated = true;
            data.setDirty();
            LogUtils.getLogger().info("{} began at {}", name(), center);
        }

        if (ringOrder) {
            // The upstream process advances the horizontal boundary by one block on each tick.
            if (elapsed > 0 && elapsed <= radius) damageWave(level, (int) elapsed - 1);
            int reached = (int) Math.min(radius, elapsed);
            if (ring < radius) prefetchRings(level.getChunkSource(), Math.min(radius, reached + 32));
            while (ring < reached && budget.available()) {
                if (!advanceRing(level, data, budget)) return;
            }
            if (ring < radius) return;
            if (next < chunks.size()) {
                next = chunks.size();
                existingChunks.clear();
                data.setDirty();
                LogUtils.getLogger().info("{} finished all {} terrain rings at {}", name(), ring, center);
            }
            while (!repairs.isEmpty() && budget.available()) {
                if (!advance(level, data, budget, radius)) return;
            }
            return;
        }
        if (!legacyDetonation && elapsed < radius) damageWave(level, (int) elapsed);
        int reached = (int) Math.min(radius, legacyScope ? 16 + elapsed * 4 : elapsed + 1);
        prefetch(level, reached);
        while (budget.available()) {
            if (!advance(level, data, budget, reached)) return;
        }
    }

    private boolean advanceRing(ServerLevel level, ChaosIslands data, Budget budget) {
        // At expansion 300 the original trace power reaches zero.
        if (ring == RADIUS - 1) {
            ring++;
            ringColumn = 0;
            data.setDirty();
            return true;
        }
        var columns = Rings.COLUMNS[ring];
        if (ringColumn == columns.length) {
            ring++;
            ringColumn = 0;
            data.setDirty();
            return true;
        }
        int packed = columns[ringColumn];
        int x = center.getX() + (packed >> 16);
        int z = center.getZ() + (short) packed;
        var pos = new ChunkPos(x >> 4, z >> 4);
        var source = level.getChunkSource();
        var chunk = source.getChunkNow(pos.x, pos.z);
        if (chunk == null) {
            var probe = probeExisting(source, pos);
            if (!probe.isDone()) return false;
            if (!probe.getNow(false)) {
                budget.scans--;
                ringColumn++;
                ringY = Integer.MAX_VALUE;
                data.setDirty();
                return true;
            }
            if (ticket == null) {
                source.addRegionTicket(TICKET, pos, 0, ticketKey);
                ticket = pos;
                budget.chunks--;
            }
            return false;
        }
        if (pos.equals(ticket)) {
            source.removeRegionTicket(TICKET, pos, 0, ticketKey);
            ticket = null;
        }
        if (ringY == Integer.MAX_VALUE) {
            budget.scans--;
            float power = columnPower(x, z);
            ringY = Math.min(chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15),
                center.getY() + 1 + verticalDepth(power * 20));
            ringBottom = Math.max(level.getMinBuildHeight(), center.getY() - verticalDepth(power * 10));
        }
        while (ringY >= ringBottom && budget.available()) {
            clearBlock(level, chunk, ringCursor.set(x, ringY--, z), budget);
        }
        if (ringY >= ringBottom) return false;
        ringColumn++;
        ringY = Integer.MAX_VALUE;
        data.setDirty();
        return true;
    }

    private void prefetchRings(ServerChunkCache source, int reached) {
        for (int i = 0; i < READ_AHEAD && ringPrefetch < chunks.size(); i++) {
            var offset = chunks.get(ringPrefetch);
            if (offset.distance() > reached) break;
            ringPrefetch++;
            var pos = offset.at(center);
            if (source.getChunkNow(pos.x, pos.z) == null) probeExisting(source, pos);
        }
    }

    private void prefetch(ServerLevel level, int reached) {
        var source = level.getChunkSource();
        for (int i = next; i < Math.min(next + READ_AHEAD, chunks.size()); i++) {
            var offset = chunks.get(i);
            if (offset.distance() > reached) break;
            var pos = offset.at(center);
            if (source.getChunkNow(pos.x, pos.z) == null) {
                probeExisting(source, pos);
            }
        }
    }

    private CompletableFuture<Boolean> probeExisting(ServerChunkCache source, ChunkPos pos) {
        return existingChunks.computeIfAbsent(pos, chunk -> source.chunkMap.read(chunk).handle((tag, error) -> {
            if (error != null) {
                LogUtils.getLogger().warn("Could not inspect existing chunk {} for a chaos implosion", chunk, error);
                return false;
            }
            return tag.isPresent() && ChunkSerializer.getChunkTypeFromTag(tag.get()) == ChunkType.LEVELCHUNK;
        }));
    }

    private boolean advance(ServerLevel level, ChaosIslands data, Budget budget, int reached) {
        boolean repair = next >= chunks.size();
        ChunkPos pos;
        if (repair) {
            if (repairs.isEmpty()) return false;
            pos = repairs.iterator().next();
        } else {
            var offset = chunks.get(next);
            if (offset.distance() > reached) return false;
            pos = offset.at(center);
        }

        var source = level.getChunkSource();
        var chunk = source.getChunkNow(pos.x, pos.z);
        if (chunk == null) {
            if (repair) {
                repairs.remove(pos);
                work = null;
                return true;
            }
            var probe = existingChunks.get(pos);
            if (probe == null || !probe.isDone()) return false;
            if (!probe.getNow(false)) {
                finishChunk(level, data, budget, pos, false);
                return true;
            }
            if (ticket == null) {
                source.addRegionTicket(TICKET, pos, 0, ticketKey);
                ticket = pos;
            }
            return false;
        }
        if (!island || !chunk.getData(ChaosContent.CLEARED.get())) {
            if (work == null || !work.chunk.equals(pos)) work = new Work(pos);
            if (!work.clear(level, chunk, budget)) return false;
            if (island) {
                chunk.setData(ChaosContent.CLEARED.get(), true);
                chunk.setUnsaved(true);
            }
        }
        finishChunk(level, data, budget, pos, repair);
        return true;
    }

    private void finishChunk(ServerLevel level, ChaosIslands data, Budget budget, ChunkPos pos, boolean repair) {
        if (ticket != null) {
            level.getChunkSource().removeRegionTicket(TICKET, ticket, 0, ticketKey);
            ticket = null;
        }
        work = null;
        existingChunks.remove(pos);
        repairs.remove(pos);
        if (!repair) {
            next++;
            data.setDirty();
            if (next == chunks.size()) LogUtils.getLogger().info("{} finished terrain pass at {} ({} chunk positions)",
                name(), center, next);
        }
        budget.chunks--;
    }

    private String name() {
        return island ? "Chaos island collapse" : "Chaos crystal implosion";
    }

    private void damageWave(ServerLevel level, int elapsed) {
        Vec3 origin = Vec3.atCenterOf(center);
        int reach = elapsed + 1;
        var bounds = new AABB(origin.x - reach, center.getY() - verticalDepth(330), origin.z - reach,
            origin.x + reach, center.getY() + 2 + verticalDepth(660), origin.z + reach);
        var type = level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(ChaosContent.IMPLOSION_DAMAGE);
        var source = new DamageSource(type, origin);
        for (var entity : level.getEntitiesOfClass(Entity.class, bounds, Entity::isAlive)) {
            double distance = ringOrder ? Math.hypot(entity.getBlockX() - center.getX(), entity.getBlockZ() - center.getZ())
                : Math.hypot(entity.getX() - origin.x, entity.getZ() - origin.z);
            if (distance < elapsed || distance >= reach) continue;
            float power = columnPower(entity.getBlockX(), entity.getBlockZ());
            if (power > 0 && entity.getBoundingBox().maxY > center.getY() - verticalDepth(power * 10)
                    && entity.getY() < center.getY() + 2 + verticalDepth(power * 20)) {
                entity.hurt(source, power * 100);
            }
        }
    }

    private float columnPower(int x, int z) {
        double distance = Math.hypot(x - center.getX(), z - center.getZ());
        if (distance >= radius) return 0;
        double expansion = ringOrder ? Math.floor(distance) + 1 : distance;
        // Deterministic variation keeps upstream's 10% column-to-column variation stable across reloads.
        long seed = Mth.getSeed(x, center.getY(), z);
        return (float) (30 - expansion / 10) * (.9f + (seed & 255) * (.2f / 255));
    }

    private static int verticalDepth(float budget) {
        // At depth n, the legacy trace has spent 0.5*n + 0.05*n*(n-1) units of its energy.
        return Math.max(0, (int) Math.ceil((Math.sqrt(.2025 + .2 * budget) - .45) / .1) - 1);
    }

    private static List<ChaosIslandLayout.ChunkOffset> collapseChunks(BlockPos center) {
        int span = (RADIUS + 15) / 16 + 1;
        var result = new ArrayList<ChaosIslandLayout.ChunkOffset>();
        for (int x = -span; x <= span; x++) {
            for (int z = -span; z <= span; z++) {
                int distance = ChaosIslandLayout.chunkDistance(x * 16 - (center.getX() & 15), z * 16 - (center.getZ() & 15));
                if (distance <= RADIUS) result.add(new ChaosIslandLayout.ChunkOffset(x, z, distance));
            }
        }
        result.sort(Comparator.comparingInt(ChaosIslandLayout.ChunkOffset::distance));
        return List.copyOf(result);
    }

    private static final class Rings {
        static final int[][] COLUMNS = columns();

        private static int[][] columns() {
            int[] counts = new int[RADIUS];
            for (int x = 1 - RADIUS; x < RADIUS; x++) {
                for (int z = 1 - RADIUS; z < RADIUS; z++) {
                    int distance = (int) Math.sqrt(x * x + z * z);
                    if (distance < RADIUS) counts[distance]++;
                }
            }
            int[][] result = new int[RADIUS][];
            for (int i = 0; i < RADIUS; i++) result[i] = new int[counts[i]];
            for (int x = 1 - RADIUS; x < RADIUS; x++) {
                for (int z = 1 - RADIUS; z < RADIUS; z++) {
                    int distance = (int) Math.sqrt(x * x + z * z);
                    if (distance < RADIUS) result[distance][--counts[distance]] = (x << 16) | (z & 0xffff);
                }
            }
            return result;
        }
    }

    private static void clearBlock(ServerLevel level, LevelChunk chunk, BlockPos cursor, Budget budget) {
        budget.scans--;
        var state = chunk.getBlockState(cursor);
        if (!state.isAir() && state.getDestroySpeed(level, cursor) >= 0
                && !(state.hasBlockEntity() && ModList.get().isLoaded("mekanism") && ChaosCardboard.keepOriginalBox(level, cursor))) {
            level.setBlock(cursor, Blocks.AIR.defaultBlockState(), REMOVE_FLAGS);
            budget.blocks--;
        }
    }

    static final class Budget {
        private int blocks = 3_300;
        private int scans = 38_000;
        private int chunks = 8;

        private boolean available() {
            return blocks > 0 && scans > 0 && chunks > 0;
        }
    }

    private final class Work {
        private final ChunkPos chunk;
        private int column;
        private int y = Integer.MAX_VALUE;
        private int bottom;

        private Work(ChunkPos chunk) {
            this.chunk = chunk;
        }

        private boolean clear(ServerLevel level, LevelChunk target, Budget budget) {
            var cursor = new BlockPos.MutableBlockPos();
            while (column < 256 && budget.available()) {
                int localX = column % 16;
                int localZ = column / 16;
                int x = chunk.getMinBlockX() + localX;
                int z = chunk.getMinBlockZ() + localZ;
                if (y == Integer.MAX_VALUE) {
                    if (!ChaosIslandLayout.inside(x - center.getX(), z - center.getZ(), radius)) {
                        column++;
                        continue;
                    }
                    y = target.getHeight(Heightmap.Types.WORLD_SURFACE, localX, localZ);
                    bottom = level.getMinBuildHeight();
                    if (!legacyScope) {
                        float power = columnPower(x, z);
                        if (power <= 0) {
                            column++;
                            y = Integer.MAX_VALUE;
                            continue;
                        }
                        y = Math.min(y, center.getY() + 1 + verticalDepth(power * 20));
                        bottom = Math.max(bottom, center.getY() - verticalDepth(power * 10));
                    }
                }
                if (y < bottom) {
                    column++;
                    y = Integer.MAX_VALUE;
                    continue;
                }
                clearBlock(level, target, cursor.set(x, y--, z), budget);
            }
            return column == 256;
        }
    }
}
