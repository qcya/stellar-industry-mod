package cn.fractalblock.compat;

import cn.fractalblock.client.Ton618NativePass;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(GameRenderer.class)
abstract class Ton618WorldRenderMixin {
    @WrapMethod(method = "renderLevel")
    private void stellarIndustry$withTon618NativePass(DeltaTracker ticks, Operation<Void> original) {
        Ton618NativePass.renderWorld(() -> original.call(ticks));
    }
}
