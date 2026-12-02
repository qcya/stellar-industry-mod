package cn.fractalblock.compat;

import cn.fractalblock.FractalMod;
import cn.fractalblock.FractalRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets={"tschipp.carryon.client.render.CarryRenderHelper"}, remap=false)
public abstract class CarryOnVolumeMixin {
    @Inject(method={"renderBakedModel"}, at={@At(value="HEAD")}, cancellable=true, remap=false, require=0)
    private static void xinghai$renderCarriedVolume(ItemStack stack, PoseStack pose, MultiBufferSource buffers, int light, BakedModel model, CallbackInfo ci) {
        if (stack.is((Item)FractalMod.ITEM.get())) {
            FractalRenderer.renderVolume(pose, buffers);
            ci.cancel();
        }
    }
}

