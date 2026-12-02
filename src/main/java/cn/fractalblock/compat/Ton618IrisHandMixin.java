package cn.fractalblock.compat;

import cn.fractalblock.client.Ton618NativePass;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "cyou.rimuru.ton618.mc1211.client.item.a", remap = false)
public abstract class Ton618IrisHandMixin {
    private static final String RENDER_ITEM = "a(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V";

    @Shadow @Final private static RenderType e;

    @WrapOperation(method = RENDER_ITEM, at = @At(value = "INVOKE", target =
        "Lnet/minecraft/client/renderer/MultiBufferSource;getBuffer(Lnet/minecraft/client/renderer/RenderType;)Lcom/mojang/blaze3d/vertex/VertexConsumer;"), require = 1)
    private VertexConsumer stellarIndustry$selectNativePass(MultiBufferSource buffers, RenderType type,
            Operation<VertexConsumer> original) {
        // The quad invocation below supplies its own consumer for the post-composite pass.
        return Ton618NativePass.isCapturing() ? null : original.call(buffers, type);
    }

    @WrapOperation(method = RENDER_ITEM, at = @At(value = "INVOKE", target =
        "Lcyou/rimuru/ton618/mc1211/client/item/a;a(Lcom/mojang/blaze3d/vertex/PoseStack$Pose;Lcom/mojang/blaze3d/vertex/VertexConsumer;FFZZ)V"), require = 1)
    private void stellarIndustry$queueNativeBlackHole(PoseStack.Pose pose, VertexConsumer vertices, float time,
            float wake, boolean firstPerson, boolean fixed, Operation<Void> original) {
        if (!Ton618NativePass.isCapturing()) {
            original.call(pose, vertices, time, wake, firstPerson, fixed);
            return;
        }
        if (!Ton618NativePass.isShadowPass()) {
            PoseStack.Pose savedPose = pose.copy();
            Ton618NativePass.enqueue(e, output -> original.call(savedPose, output, time, wake, firstPerson, fixed));
        }
    }
}
