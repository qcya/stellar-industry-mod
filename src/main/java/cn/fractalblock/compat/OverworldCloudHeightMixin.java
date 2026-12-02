package cn.fractalblock.compat;

import net.minecraft.client.renderer.DimensionSpecialEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(DimensionSpecialEffects.OverworldEffects.class)
abstract class OverworldCloudHeightMixin {
    @ModifyConstant(method = "<init>", constant = @Constant(floatValue = 192.0f), require = 1)
    private static float stellar$cloudHeight(float original) {
        return 512.0f;
    }
}
