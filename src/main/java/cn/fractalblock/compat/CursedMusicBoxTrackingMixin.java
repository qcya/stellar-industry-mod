package cn.fractalblock.compat;

import cn.fractalblock.curse.CursedMusicBoxCurse;
import cn.fractalblock.curse.CursedMusicBoxNetwork;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.bundle.PacketAndPayloadAcceptor;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerEntity.class)
abstract class CursedMusicBoxTrackingMixin {
    @Shadow @Final private Entity entity;

    @Inject(method = "sendPairingData", at = @At("HEAD"), require = 1)
    private void stellar$syncRecoveryBeforePairing(ServerPlayer watcher, PacketAndPayloadAcceptor<ClientGamePacketListener> pairing,
                                                    CallbackInfo callback) {
        if (entity instanceof ServerPlayer target && CursedMusicBoxCurse.recoveryTicks(target) > 0) {
            CursedMusicBoxNetwork.beforeTracking(watcher, target);
        }
    }
}
