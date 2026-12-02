package cn.fractalblock.compat;

import cn.fractalblock.curse.CursedMusicBoxCurse;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
abstract class CursedMusicBoxHealthMixin {
    @ModifyVariable(method = "setHealth", at = @At("HEAD"), argsOnly = true, index = 1, require = 1)
    private float stellar$keepRecoveryHealth(float health) {
        if ((Object) this instanceof ServerPlayer player) {
            return CursedMusicBoxCurse.healthDuringRecovery(player, health);
        }
        return health;
    }

    @Inject(method = "isAlive", at = @At("HEAD"), cancellable = true, require = 1)
    private void stellar$keepRecoveringPlayerAlive(CallbackInfoReturnable<Boolean> callback) {
        if ((Object) this instanceof Player player && CursedMusicBoxCurse.isRecovering(player)) callback.setReturnValue(true);
    }

    @Inject(method = "isDeadOrDying", at = @At("HEAD"), cancellable = true, require = 1)
    private void stellar$skipDyingDuringRecovery(CallbackInfoReturnable<Boolean> callback) {
        if ((Object) this instanceof Player player && CursedMusicBoxCurse.isRecovering(player)) callback.setReturnValue(false);
    }

    @Inject(method = {"isPickable", "isPushable"}, at = @At("HEAD"), cancellable = true, require = 2)
    private void stellar$disableContactAtZeroHealth(CallbackInfoReturnable<Boolean> callback) {
        if ((Object) this instanceof Player player && CursedMusicBoxCurse.isRecovering(player)) callback.setReturnValue(false);
    }

    @Inject(method = "pushEntities", at = @At("HEAD"), cancellable = true, require = 1)
    private void stellar$skipPushingAtZeroHealth(CallbackInfo callback) {
        if ((Object) this instanceof Player player && CursedMusicBoxCurse.isRecovering(player)) callback.cancel();
    }

    @Inject(method = "handleEntityEvent", at = @At("HEAD"), cancellable = true, require = 1)
    private void stellar$skipDeathAnimationDuringRecovery(byte event, CallbackInfo callback) {
        if (event == 3 && (Object) this instanceof Player player && CursedMusicBoxCurse.isRecovering(player)) callback.cancel();
    }
}
