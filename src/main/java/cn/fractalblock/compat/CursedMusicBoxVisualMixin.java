package cn.fractalblock.compat;

import cn.fractalblock.curse.CursedMusicBoxCurse;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntityRenderer.class)
abstract class CursedMusicBoxVisualMixin {
    @Inject(method = "setupRotations", at = @At("RETURN"), require = 1)
    private void stellar$tiltDuringCurseRecovery(LivingEntity entity, PoseStack pose, float ageInTicks,
            float bodyYaw, float partialTick, float scale, CallbackInfo callback) {
        if (entity instanceof Player player && CursedMusicBoxCurse.isRecovering(player)) {
            float tilt = 45f + 2.5f * Mth.sin(ageInTicks * 2.4f);
            float strength = Mth.clamp(1f - player.getHealth(), 0f, 1f);
            pose.mulPose(Axis.ZP.rotationDegrees(tilt * strength));
        }
    }

    @Inject(method = "getOverlayCoords", at = @At("HEAD"), cancellable = true, require = 1)
    private static void stellar$keepRecoveryTint(LivingEntity entity, float whiteOverlayProgress,
            CallbackInfoReturnable<Integer> callback) {
        if (entity instanceof Player player && CursedMusicBoxCurse.isRecovering(player)) {
            callback.setReturnValue(OverlayTexture.pack(whiteOverlayProgress, true));
        }
    }
}
