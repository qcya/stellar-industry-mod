package cn.fractalblock.compat;

import net.minecraft.client.gui.components.EditBox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = {
    "com.chaosthedude.explorerscompass.gui.TransparentTextField",
    "com.chaosthedude.naturescompass.gui.TransparentTextField"
}, remap = false)
abstract class CompassSearchFieldMixin {
    @Inject(method = "<init>", at = @At("RETURN"), require = 1)
    private void stellarindustry$allowFullRegistryIds(CallbackInfo callback) {
        ((EditBox) (Object) this).setMaxLength(256);
    }
}
