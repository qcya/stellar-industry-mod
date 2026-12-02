package cn.fractalblock.compat;

import cn.stellarindustry.compass.CompassNames;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = {
    "com.chaosthedude.explorerscompass.util.StructureUtils",
    "com.chaosthedude.naturescompass.util.BiomeUtils"
}, remap = false)
abstract class CompassDimensionLabelMixin {
    @Inject(method = "dimensionKeysToString", at = @At("HEAD"), cancellable = true, require = 1)
    private static void stellar$compactDimensionNames(List<ResourceLocation> dimensions,
                                                       CallbackInfoReturnable<String> result) {
        result.setReturnValue(CompassNames.dimensionSummary(dimensions));
    }
}
