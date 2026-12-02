package cn.fractalblock.chaos;

import com.mojang.logging.LogUtils;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

public final class ChaosIslands extends SavedData {
    private static final Factory<ChaosIslands> FACTORY = new Factory<>(ChaosIslands::new, ChaosIslands::load);
    private static final Map<ServerLevel, Set<Long>> SUPPRESSED = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<ServerLevel, Set<Long>> LEGACY_TERRAIN = Collections.synchronizedMap(new WeakHashMap<>());
    private static final int CRYSTAL_MASK = (1 << ChaosIslandLayout.CRYSTAL_COUNT) - 1;
    private final Map<Long, Arena> arenas = new HashMap<>();
    private final List<ChaosCollapse> placedCollapses = new ArrayList<>();

    private static ChaosIslands get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, "fractalblock_chaos_islands");
    }

    static boolean suppressed(ServerLevel level, BlockPos center) {
        var sites = SUPPRESSED.get(level);
        return sites != null && sites.contains(center.asLong());
    }

    static boolean legacyTerrain(ServerLevel level, BlockPos center) {
        var sites = LEGACY_TERRAIN.get(level);
        return sites != null && sites.contains(center.asLong());
    }

    static void onLevelLoad(LevelEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !level.dimension().equals(Level.END)) return;
        var suppressed = ConcurrentHashMap.<Long>newKeySet();
        var legacy = ConcurrentHashMap.<Long>newKeySet();
        for (var arena : get(level).arenas.values()) {
            if (arena.collapse != null) suppressed.add(arena.center.asLong());
            if (!arena.originalTerrain) legacy.add(arena.center.asLong());
        }
        SUPPRESSED.put(level, suppressed);
        LEGACY_TERRAIN.put(level, legacy);
    }

    static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            SUPPRESSED.remove(level);
            LEGACY_TERRAIN.remove(level);
        }
    }

    static void onChunkLoad(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !level.dimension().equals(Level.END)
                || !(event.getChunk() instanceof LevelChunk chunk)) return;
        ChunkPos pos = chunk.getPos();
        BlockPos center = ChaosIslandLayout.closestCenter(pos.getMinBlockX(), pos.getMinBlockZ());
        if (!ChaosIslandLayout.isIslandCenter(center)) return;
        if (ChaosIslandLayout.chunkDistance(pos.getMinBlockX() - center.getX(), pos.getMinBlockZ() - center.getZ())
                > ChaosCollapse.RADIUS + 15) return;
        BlockState coreState = pos.equals(new ChunkPos(center)) ? chunk.getBlockState(center) : null;
        boolean core = coreState != null && ChaosCoreBlock.isNatural(coreState, center);
        if (!core && !suppressed(level, center)) return;
        boolean originalTerrain = core && coreState.getValue(ChaosCoreBlock.ORIGINAL_TERRAIN);
        if (core && !originalTerrain) {
            LEGACY_TERRAIN.computeIfAbsent(level, ignored -> ConcurrentHashMap.newKeySet()).add(center.asLong());
        }
        // This is a notification only. Placement and spawning use the level tick.
        level.getServer().execute(() -> {
            var islands = get(level);
            Arena arena = islands.arenas.get(center.asLong());
            if (arena == null && core) {
                arena = new Arena(center, originalTerrain);
                islands.arenas.put(center.asLong(), arena);
                islands.setDirty();
            }
            if (arena != null && arena.collapse != null && !chunk.getData(ChaosContent.CLEARED.get())) {
                arena.collapse.recheck(pos);
            }
        });
    }

    static void onEntityJoin(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !level.dimension().equals(Level.END)) return;
        Entity entity = event.getEntity();
        if (entity instanceof ChaosGuardian guardian && guardian.arena() != null) {
            Arena arena = get(level).arenas.get(guardian.arena().asLong());
            if (arena != null && (arena.collapse != null || (arena.defeated && guardian.isAlive()))) {
                event.setCanceled(true);
            }
        } else if (entity instanceof ChaosGuardCrystal crystal && crystal.arena() != null) {
            Arena arena = get(level).arenas.get(crystal.arena().asLong());
            if (arena != null && (arena.defeated || arena.collapse != null || !arena.crystalIntact(crystal.index()))) {
                event.setCanceled(true);
            }
        }
    }

    static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var islands = get(level);
        boolean spawnTick = level.getGameTime() % 20 == 0;
        var budget = new ChaosCollapse.Budget();
        for (var arena : List.copyOf(islands.arenas.values())) {
            if (arena.collapse != null) {
                arena.collapse.tick(level, islands, budget);
            } else if (spawnTick) {
                arena.maintain(level);
            }
        }
        for (var collapse : List.copyOf(islands.placedCollapses)) {
            collapse.tick(level, islands, budget);
            if (collapse.finished(level.getGameTime())) {
                islands.placedCollapses.remove(collapse);
                islands.setDirty();
            }
        }
    }

    static int remainingCrystals(ServerLevel level, BlockPos center) {
        Arena arena = get(level).arenas.get(center.asLong());
        return arena == null ? ChaosIslandLayout.CRYSTAL_COUNT : Integer.bitCount(CRYSTAL_MASK & ~arena.brokenCrystals);
    }

    static boolean crystalIntact(ServerLevel level, BlockPos center, int index) {
        Arena arena = get(level).arenas.get(center.asLong());
        return arena != null && !arena.defeated && arena.collapse == null && arena.crystalIntact(index);
    }

    static void destroyCrystal(ServerLevel level, BlockPos center, int index) {
        var islands = get(level);
        Arena arena = islands.arenas.get(center.asLong());
        if (arena != null && arena.crystalIntact(index)) {
            arena.brokenCrystals |= 1 << index;
            islands.setDirty();
        }
    }

    static void rememberGuardian(ServerLevel level, ChaosGuardian guardian) {
        if (guardian.arena() == null) return;
        var islands = get(level);
        Arena arena = islands.arenas.get(guardian.arena().asLong());
        if (arena == null || arena.defeated) return;
        BlockPos position = guardian.blockPosition();
        if (arena.health != guardian.getHealth() || !new ChunkPos(position).equals(new ChunkPos(arena.guardianPosition))) {
            arena.health = guardian.getHealth();
            arena.guardianPosition = position;
            islands.setDirty();
        }
    }

    static void win(ServerLevel level, BlockPos center) {
        var islands = get(level);
        Arena arena = islands.arenas.get(center.asLong());
        if (arena == null || arena.defeated || arena.brokenCrystals != CRYSTAL_MASK) return;
        arena.defeated = true;
        arena.health = 0;
        arena.unseal(level);
        islands.setDirty();
        LogUtils.getLogger().info("Chaos guardian defeated at {}", center);
    }

    static boolean claimable(ServerLevel level, BlockPos pos, BlockState state) {
        if (!level.dimension().equals(Level.END) || !ChaosCoreBlock.isNatural(state, pos)) return false;
        Arena arena = get(level).arenas.get(pos.asLong());
        return arena != null && arena.defeated && arena.collapse == null;
    }

    static void coreRemoved(ServerLevel level, BlockPos pos, BlockState state) {
        var islands = get(level);
        long deadline = level.getGameTime() + ChaosImplosionEffects.PRELUDE_TICKS;
        if (!level.dimension().equals(Level.END) || !ChaosCoreBlock.isNatural(state, pos)) {
            for (var collapse : islands.placedCollapses) {
                if (collapse.center().equals(pos)) deadline = Math.max(deadline, collapse.detonatesAt() + 1);
            }
            islands.placedCollapses.add(ChaosCollapse.start(pos, deadline, false));
            islands.setDirty();
            ChaosImplosionEffects.begin(level, pos, deadline, ChaosCollapse.RADIUS);
            LogUtils.getLogger().info("Chaos crystal implosion armed at {} in {}", pos, level.dimension().location());
            return;
        }
        Arena arena = islands.arenas.computeIfAbsent(pos.asLong(),
            ignored -> new Arena(pos.immutable(), state.getValue(ChaosCoreBlock.ORIGINAL_TERRAIN)));
        if (arena.collapse != null) return;
        for (var collapse : islands.placedCollapses) {
            if (collapse.center().equals(pos)) deadline = Math.max(deadline, collapse.detonatesAt() + 1);
        }
        arena.collapse = ChaosCollapse.start(arena.center, deadline, true);
        SUPPRESSED.computeIfAbsent(level, ignored -> ConcurrentHashMap.newKeySet()).add(pos.asLong());
        islands.setDirty();

        int radius = arena.collapse.radius();
        ChaosImplosionEffects.begin(level, pos, deadline, radius);
        var bounds = new AABB(pos).inflate(radius + 16, 256, radius + 16);
        for (var guardian : level.getEntitiesOfClass(ChaosGuardian.class, bounds, mob -> pos.equals(mob.arena()))) {
            guardian.discard();
        }
        for (var crystal : level.getEntitiesOfClass(ChaosGuardCrystal.class, bounds, entity -> pos.equals(entity.arena()))) {
            crystal.discard();
        }
        LogUtils.getLogger().info("Chaos island collapse armed at {}", pos);
    }

    private static ChaosIslands load(CompoundTag tag, HolderLookup.Provider registries) {
        var result = new ChaosIslands();
        for (Tag value : tag.getList("islands", Tag.TAG_COMPOUND)) {
            var entry = (CompoundTag) value;
            BlockPos center = BlockPos.of(entry.getLong("center"));
            if (!ChaosIslandLayout.isIslandCenter(center)) continue;
            var arena = new Arena(center, entry.getBoolean("original_terrain"));
            arena.brokenCrystals = entry.getInt("broken") & CRYSTAL_MASK;
            arena.defeated = entry.getBoolean("defeated");
            if (entry.contains("guardian_health")) arena.health = entry.getFloat("guardian_health");
            if (entry.contains("guardian_position")) arena.guardianPosition = BlockPos.of(entry.getLong("guardian_position"));
            if (entry.contains("collapse")) {
                arena.collapse = ChaosCollapse.load(center, entry.getCompound("collapse"), true, arena.originalTerrain);
            }
            result.arenas.put(center.asLong(), arena);
        }
        for (Tag value : tag.getList("placed_collapses", Tag.TAG_COMPOUND)) {
            var entry = (CompoundTag) value;
            result.placedCollapses.add(ChaosCollapse.load(BlockPos.of(entry.getLong("center")), entry, false, false));
        }
        return result;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        var records = new ListTag();
        for (var arena : arenas.values()) {
            var entry = new CompoundTag();
            entry.putLong("center", arena.center.asLong());
            if (arena.originalTerrain) entry.putBoolean("original_terrain", true);
            entry.putInt("broken", arena.brokenCrystals);
            entry.putBoolean("defeated", arena.defeated);
            entry.putFloat("guardian_health", arena.health);
            entry.putLong("guardian_position", arena.guardianPosition.asLong());
            if (arena.collapse != null) entry.put("collapse", arena.collapse.save());
            records.add(entry);
        }
        tag.put("islands", records);
        var placed = new ListTag();
        for (var collapse : placedCollapses) {
            var entry = collapse.save();
            entry.putLong("center", collapse.center().asLong());
            placed.add(entry);
        }
        tag.put("placed_collapses", placed);
        return tag;
    }

    private static final class Arena {
        private final BlockPos center;
        private final boolean originalTerrain;
        private final UUID guardianId;
        private final UUID[] crystalIds = new UUID[ChaosIslandLayout.CRYSTAL_COUNT];
        private int brokenCrystals;
        private boolean defeated;
        private float health = ChaosGuardian.MAX_HEALTH;
        private BlockPos guardianPosition;
        private ChaosCollapse collapse;

        private Arena(BlockPos center, boolean originalTerrain) {
            this.center = center;
            this.originalTerrain = originalTerrain;
            guardianPosition = center.above(62);
            guardianId = entityId(center, "guardian");
            for (int i = 0; i < crystalIds.length; i++) crystalIds[i] = entityId(center, "crystal_" + i);
        }

        private boolean crystalIntact(int index) {
            return index >= 0 && index < crystalIds.length && (brokenCrystals & 1 << index) == 0;
        }

        private boolean loaded(ServerLevel level, BlockPos pos) {
            var chunk = new ChunkPos(pos);
            return level.getChunkSource().getChunkNow(chunk.x, chunk.z) != null && level.areEntitiesLoaded(chunk.toLong());
        }

        private void maintain(ServerLevel level) {
            if (!loaded(level, center) || !ChaosCoreBlock.isNatural(level.getBlockState(center), center)) return;
            if (defeated) {
                unseal(level);
                return;
            }
            if (level.getEntity(guardianId) == null && loaded(level, guardianPosition)) {
                var guardian = ChaosContent.GUARDIAN.get().create(level);
                if (guardian != null) {
                    guardian.prepare(center, guardianId, guardianPosition, health);
                    level.addFreshEntity(guardian);
                }
            }
            for (int i = 0; i < crystalIds.length; i++) {
                if (!crystalIntact(i) || level.getEntity(crystalIds[i]) != null) continue;
                BlockPos pos = ChaosIslandLayout.crystalPosition(center, i);
                if (!loaded(level, pos)) continue;
                var crystal = ChaosContent.GUARD_CRYSTAL.get().create(level);
                if (crystal != null) {
                    crystal.prepare(center, i, crystalIds[i], pos);
                    level.addFreshEntity(crystal);
                }
            }
        }

        private void unseal(ServerLevel level) {
            if (!level.hasChunkAt(center)) return;
            BlockState state = level.getBlockState(center);
            if (ChaosCoreBlock.isNatural(state, center) && state.getValue(ChaosCoreBlock.SEALED)) {
                level.setBlock(center, state.setValue(ChaosCoreBlock.SEALED, false), Block.UPDATE_CLIENTS);
            }
        }

        private static UUID entityId(BlockPos center, String name) {
            return UUID.nameUUIDFromBytes(("fractalblock/chaos/" + center.asLong() + "/" + name).getBytes(StandardCharsets.UTF_8));
        }
    }
}
