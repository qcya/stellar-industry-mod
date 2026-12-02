package cn.fractalblock.compat;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Pseudo
@Mixin(targets = "net.irisshaders.iris.gui.element.ShaderPackSelectionList$ShaderPackEntry", remap = false)
abstract class IrisShaderPackLabelMixin {
    // Change the row label before width measurement. Iris still uses the filename for selection and settings.
    @ModifyVariable(
            method = "render(Lnet/minecraft/client/gui/GuiGraphics;IIIIIIIZF)V",
            at = @At(value = "STORE", ordinal = 0),
            ordinal = 0,
            remap = false
    )
    private static String stellar$showShaderPackLabel(String filename) {
        return switch (filename) {
            case "StellarIndustry-MakeUp-低配.zip" -> "MakeUp 高配";
            case "StellarIndustry-Photon-高配.zip" -> "Photon 高配";
            default -> filename;
        };
    }
}
