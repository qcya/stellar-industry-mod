package cn.fractalblock.compat;

import cn.fractalblock.curse.CursedMusicBoxCurse;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.CommonHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
abstract class CursedMusicBoxPlayerMixin {
    @Inject(method = "die", at = @At("HEAD"), cancellable = true, require = 1)
    private void stellar$blockEarlyDeath(DamageSource source, CallbackInfo callback) {
        if (CursedMusicBoxCurse.preventsDeath((ServerPlayer) (Object) this, source)) callback.cancel();
    }

    @Redirect(method = "die", at = @At(value = "INVOKE", remap = false,
        target = "Lnet/neoforged/neoforge/common/CommonHooks;onLivingDeath(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;)Z"), require = 1)
    private boolean stellar$finishCursedDeath(LivingEntity entity, DamageSource source) {
        boolean canceled = CommonHooks.onLivingDeath(entity, source);
        if (!CursedMusicBoxCurse.isCompletion(entity, source)) return canceled;
        // Keep standard death event observers while making optional revival ineffective for this completion.
        entity.setHealth(0);
        return false;
    }
}
