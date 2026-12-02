package cn.fractalblock.compat;

import com.mojang.blaze3d.platform.InputConstants;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Slice;

@Mixin(targets = "mekanism.client.key.MekanismKeyHandler", remap = false)
abstract class MekanismTooltipDefaultKeyMixin {
    @ModifyArg(method = "<clinit>", at = @At(value = "INVOKE",
            target = "Lmekanism/client/key/MekKeyBindingBuilder;keyCode(I)Lmekanism/client/key/MekKeyBindingBuilder;"),
            slice = @Slice(from = @At(value = "FIELD",
                    target = "Lmekanism/common/MekanismLang;KEY_DETAILS_MODE:Lmekanism/common/MekanismLang;"),
                    to = @At(value = "FIELD",
                            target = "Lmekanism/client/key/MekanismKeyHandler;detailsKey:Lnet/minecraft/client/KeyMapping;")),
            require = 1)
    private static int stellar$useControlForDetails(int original) {
        return InputConstants.getKey("key.keyboard.left.control").getValue();
    }
}
