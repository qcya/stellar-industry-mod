package cn.fractalblock.compat;

import cn.fractalblock.curse.CursedMusicBoxCurse;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class CursedMusicBoxRespawnMixin {
    @Redirect(method = "handleClientCommand", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/level/ServerPlayer;getHealth()F"), require = 1)
    private float stellar$denyRecoveryRespawnRequest(ServerPlayer player) {
        return CursedMusicBoxCurse.isRecovering(player) ? 1 : player.getHealth();
    }
}
