package cn.fractalblock.compat;

import cn.fractalblock.FractalMod;
import cn.fractalblock.FractalRenderer;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets={"tschipp.carryon.client.render.CarriedObjectRender"}, remap=false)
public abstract class CarryOnFirstPersonMixin {
    @WrapOperation(method={"drawFirstPersonBlock"}, remap=false, require=0, at={@At(value="INVOKE", remap=false, target="Ltschipp/carryon/client/render/CarryRenderHelper;renderBakedModel(Lnet/minecraft/world/item/ItemStack;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/resources/model/BakedModel;)V")})
    private static void xinghai$carriedVolume(ItemStack stack, PoseStack pose, MultiBufferSource buffers, int light, BakedModel model, Operation<Void> original) {
        if (!stack.is((Item)FractalMod.ITEM.get())) {
            original.call(new Object[]{stack, pose, buffers, light, model});
            return;
        }
        pose.pushPose();
        pose.scale(0.38f, 0.38f, 0.38f);
        FractalRenderer.renderVolume(pose, buffers);
        pose.popPose();
    }
}

