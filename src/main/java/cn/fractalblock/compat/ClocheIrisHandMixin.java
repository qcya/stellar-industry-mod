package cn.fractalblock.compat;

import cn.fractalblock.cloche.ClocheContent;
import cn.fractalblock.cloche.client.ClocheHandModels;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "net.irisshaders.iris.pathways.HandRenderer", remap = false)
abstract class ClocheIrisHandMixin {
    @Inject(method = "renderSolid", at = @At("HEAD"), require = 1)
    private void stellar$beginClocheHardwarePass(CallbackInfo info) {
        ClocheHandModels.usePass(ClocheHandModels.Pass.HARDWARE);
    }

    @Inject(method = "renderTranslucent", at = @At("HEAD"), require = 1)
    private void stellar$beginClocheGlassPass(CallbackInfo info) {
        ClocheHandModels.usePass(ClocheHandModels.Pass.GLASS);
    }

    @Inject(method = {"renderSolid", "renderTranslucent"}, at = @At("RETURN"), require = 2)
    private void stellar$restoreOriginalClocheModel(CallbackInfo info) {
        ClocheHandModels.usePass(ClocheHandModels.Pass.ORIGINAL);
    }

    // Iris classifies each held item as a whole. The cloche supplies a model for each pass.
    @Inject(method = "isHandTranslucent(Lnet/minecraft/world/item/ItemStack;)Z",
            at = @At("HEAD"), cancellable = true, require = 1)
    private void stellar$selectClocheHandPass(ItemStack stack, CallbackInfoReturnable<Boolean> result) {
        if (stack.is(ClocheContent.ITEM.get())) result.setReturnValue(!ClocheHandModels.drawsHardware());
    }
}
