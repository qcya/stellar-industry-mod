package cn.fractalblock.compat;

import cn.stellarindustry.compass.CompassAvailability;
import cn.stellarindustry.compass.CompassStructureReplacement;
import com.google.common.collect.ListMultimap;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.chaosthedude.explorerscompass.util.StructureUtils", remap = false)
abstract class CompassStructureDimensionsMixin {
    @Inject(method = "structureIsHidden", at = @At("HEAD"), cancellable = true, require = 1)
    private static void stellar$hideReplacedStructures(ServerLevel current, Structure structure,
                                                        CallbackInfoReturnable<Boolean> result) {
        if (CompassStructureReplacement.isDisabled(structure)) result.setReturnValue(true);
    }

    @Inject(method = "getTypeKeysToStructureKeys", at = @At("RETURN"), require = 1)
    private static void stellar$skipReplacedGroupMembers(ServerLevel current,
            CallbackInfoReturnable<ListMultimap<ResourceLocation, ResourceLocation>> result) {
        var registry = current.registryAccess().registryOrThrow(Registries.STRUCTURE);
        result.getReturnValue().values().removeIf(key -> CompassStructureReplacement.isDisabled(registry.get(key)));
    }

    @Inject(method = "getGeneratingDimensionKeys", at = @At("HEAD"), cancellable = true, require = 1)
    private static void stellar$useActualStructureSets(ServerLevel current, Structure structure,
                                                        CallbackInfoReturnable<List<ResourceLocation>> result) {
        var dimensions = new ArrayList<ResourceLocation>();
        for (ServerLevel level : current.getServer().getAllLevels()) {
            ResourceLocation key = level.dimension().location();
            if (!CompassAvailability.isListed(key)) continue;
            var chunks = level.getChunkSource();
            var biomes = chunks.getGenerator().getBiomeSource().possibleBiomes();
            if (structure.biomes().stream().noneMatch(biomes::contains)) continue;
            boolean present = chunks.getGeneratorState().possibleStructureSets().stream()
                    .flatMap(set -> set.value().structures().stream())
                    .anyMatch(entry -> entry.structure().value() == structure);
            if (present) dimensions.add(key);
        }
        result.setReturnValue(dimensions);
    }
}
