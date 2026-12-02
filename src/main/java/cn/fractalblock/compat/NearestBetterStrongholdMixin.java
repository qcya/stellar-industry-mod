package cn.fractalblock.compat;

import com.chaosthedude.explorerscompass.worker.StructureSearchWorker;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.chaosthedude.explorerscompass.worker.RandomSpreadSearchWorker", remap = false)
abstract class NearestBetterStrongholdMixin extends StructureSearchWorker<RandomSpreadStructurePlacement> {
    @Unique private static final ResourceLocation stellar$placementId = ResourceLocation.parse("betterstrongholds:stronghold");
    @Unique private PriorityQueue<ChunkPos> stellar$regions;
    @Unique private PriorityQueue<ChunkPos> stellar$candidates;
    @Unique private final Set<ChunkPos> stellar$seenRegions = new HashSet<>();

    protected NearestBetterStrongholdMixin(ServerLevel level, Player player, ItemStack stack, BlockPos origin,
            List<BlockPos> previous, RandomSpreadStructurePlacement placement, List<Structure> structures,
            ResourceLocation key, boolean group, String managerId) {
        super(level, player, stack, origin, previous, placement, structures, key, group, managerId);
    }

    @Inject(method = "doWork", at = @At("HEAD"), cancellable = true, require = 1)
    private void stellar$searchNearestStronghold(CallbackInfoReturnable<Boolean> callback) {
        if (!stellar$placementId.equals(BuiltInRegistries.STRUCTURE_PLACEMENT.getKey(placement.type()))) {
            return;
        }
        super.doWork();
        if (!hasWork()) {
            if (!finished) {
                fail();
            }
            callback.setReturnValue(false);
            return;
        }
        int spacing = placement.spacing();
        if (stellar$regions == null) {
            stellar$regions = new PriorityQueue<>(Comparator.comparingLong(this::stellar$regionDistance));
            stellar$candidates = new PriorityQueue<>(Comparator.comparingLong(this::stellar$candidateDistance));
            stellar$addRegion(Math.floorDiv(startPos.getX(), spacing * 16), Math.floorDiv(startPos.getZ(), spacing * 16));
        }
        // Expand every region that could still beat the nearest candidate, then check one structure start.
        while (stellar$candidates.isEmpty()
                || stellar$regionDistance(stellar$regions.element()) <= stellar$candidateDistance(stellar$candidates.element())) {
            ChunkPos region = stellar$regions.remove();
            stellar$candidates.add(placement.getPotentialStructureChunk(level.getSeed(), region.x * spacing, region.z * spacing));
            stellar$addRegion(region.x - 1, region.z);
            stellar$addRegion(region.x + 1, region.z);
            stellar$addRegion(region.x, region.z - 1);
            stellar$addRegion(region.x, region.z + 1);
        }
        ChunkPos candidate = stellar$candidates.remove();
        currentPos = placement.getLocatePos(candidate);
        if (hasWork()) {
            samples++;
            if (!shouldIgnore(currentPos)) {
                var result = getStructureGeneratingAt(candidate);
                if (result != null && !shouldIgnore(result.getFirst())) {
                    prevPos.add(result.getFirst());
                    succeed(result.getFirst(), result.getSecond());
                    callback.setReturnValue(false);
                    return;
                }
            }
            callback.setReturnValue(true);
            return;
        }
        fail();
        callback.setReturnValue(false);
    }

    @Unique
    private void stellar$addRegion(int x, int z) {
        ChunkPos region = new ChunkPos(x, z);
        if (stellar$seenRegions.add(region)) {
            stellar$regions.add(region);
        }
    }

    @Unique
    private long stellar$regionDistance(ChunkPos region) {
        int width = placement.spacing() * 16;
        BlockPos offset = placement.getLocatePos(new ChunkPos(0, 0));
        long x = (long) region.x * width + offset.getX();
        long z = (long) region.z * width + offset.getZ();
        long dx = Math.max(0, Math.max(x - startPos.getX(), startPos.getX() - (x + width - 1)));
        long dz = Math.max(0, Math.max(z - startPos.getZ(), startPos.getZ() - (z + width - 1)));
        return dx * dx + dz * dz;
    }

    @Unique
    private long stellar$candidateDistance(ChunkPos candidate) {
        BlockPos pos = placement.getLocatePos(candidate);
        long dx = (long) pos.getX() - startPos.getX();
        long dz = (long) pos.getZ() - startPos.getZ();
        return dx * dx + dz * dz;
    }
}
