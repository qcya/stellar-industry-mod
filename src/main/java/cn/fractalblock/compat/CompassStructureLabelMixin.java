package cn.fractalblock.compat;

import cn.stellarindustry.compass.CompassNames;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.chaosthedude.explorerscompass.util.StructureUtils", remap = false)
abstract class CompassStructureLabelMixin {
    @Inject(method = "getPrettyStructureSource", at = @At("HEAD"), cancellable = true, require = 1)
    private static void stellar$translateSource(ResourceLocation id, CallbackInfoReturnable<String> result) {
        if (id == null) return;
        String label = CompassNames.sourceName(id);
        if (label != null) result.setReturnValue(label);
    }

    @Inject(method = "getPrettyStructureName", at = @At("HEAD"), cancellable = true, require = 1)
    private static void stellar$translateNoGroup(ResourceLocation id, CallbackInfoReturnable<String> result) {
        if (id == null || id.equals(ResourceLocation.fromNamespaceAndPath("explorerscompass", "none"))) {
            result.setReturnValue(I18n.get("label.stellar_compass.no_group"));
        }
    }
}
