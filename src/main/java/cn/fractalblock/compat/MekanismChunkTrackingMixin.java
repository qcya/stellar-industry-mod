package cn.fractalblock.compat;

import mekanism.common.network.to_client.PacketUpdateTile;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.network.PacketDistributor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import qouteall.imm_ptl.core.network.PacketRedirection;

@Mixin(targets = "mekanism.common.network.PacketUtils", remap = false)
abstract class MekanismChunkTrackingMixin {
    @Inject(method = "hasPlayersTracking", at = @At("HEAD"), cancellable = true, require = 1)
    private static void stellar$checkActualChunkWatchers(ServerLevel level, BlockPos pos,
                                                        CallbackInfoReturnable<Boolean> callback) {
        // Immersive Portals replaces getPlayers, while the vanilla playerMap no longer lists the watchers.
        callback.setReturnValue(!level.getChunkSource().chunkMap.getPlayers(new ChunkPos(pos), false).isEmpty());
    }

    @Inject(method = "sendToAllTracking(Lnet/minecraft/network/protocol/common/custom/CustomPacketPayload;Lnet/minecraft/world/level/block/entity/BlockEntity;)V",
            at = @At("HEAD"), cancellable = true, require = 1)
    private static void stellar$routeMachineUpdate(CustomPacketPayload payload, BlockEntity receiver, CallbackInfo callback) {
        if (!(payload instanceof PacketUpdateTile update) || !(receiver.getLevel() instanceof ServerLevel level)) return;
        ClientboundBlockEntityDataPacket redirected = null;
        for (var player : level.getChunkSource().chunkMap.getPlayers(new ChunkPos(receiver.getBlockPos()), false)) {
            if (player.serverLevel() == level) {
                PacketDistributor.sendToPlayer(player, payload);
            } else if (update.pos().equals(receiver.getBlockPos())) {
                // A remote observer needs the dimension. Mekanism also handles vanilla block entity updates.
                if (redirected == null) {
                    redirected = ClientboundBlockEntityDataPacket.create(receiver, (tile, registries) -> update.updateTag());
                }
                PacketRedirection.sendRedirectedMessage(player, level.dimension(), redirected);
            }
        }
        callback.cancel();
    }
}
