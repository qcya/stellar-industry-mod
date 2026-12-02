package cn.fractalblock.compat;

import cn.stellarindustry.voice.PersistentVoiceRooms;
import de.maxhenkel.voicechat.voice.server.Group;
import de.maxhenkel.voicechat.voice.server.Server;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "de.maxhenkel.voicechat.voice.server.ServerGroupManager", remap = false)
abstract class PersistentVoiceRoomMixin {
    @Shadow @Final private Server server;
    @Shadow @Final private Map<UUID, Group> groups;

    @Inject(method = "<init>", at = @At("RETURN"), require = 1)
    private void stellar$restoreRooms(Server voiceServer, CallbackInfo callback) {
        for (Group group : PersistentVoiceRooms.get(voiceServer.getServer()).groups()) {
            groups.put(group.getId(), group);
        }
    }

    @ModifyArg(method = "lambda$new$1", at = @At(value = "INVOKE", target =
            "Lde/maxhenkel/voicechat/voice/server/ServerGroupManager;addGroup(Lde/maxhenkel/voicechat/voice/server/Group;Lnet/minecraft/server/level/ServerPlayer;)V"),
            index = 0, require = 1)
    private Group stellar$keepRoomWhenEmpty(Group group) {
        return PersistentVoiceRooms.keepEmpty(group);
    }

    @Inject(method = "addGroup", at = @At(value = "INVOKE", target =
            "Lde/maxhenkel/voicechat/voice/server/ServerGroupManager;broadcastAddGroup(Lde/maxhenkel/voicechat/voice/server/Group;)V"),
            require = 1)
    private void stellar$rememberAcceptedRoom(Group group, ServerPlayer creator, CallbackInfo callback) {
        if (creator != null && group.isPersistent()) {
            PersistentVoiceRooms.get(server.getServer()).remember(group);
        }
    }

    @Inject(method = "removeGroup", at = @At("RETURN"), require = 1)
    private void stellar$forgetRemovedRoom(UUID id, CallbackInfoReturnable<Boolean> callback) {
        if (callback.getReturnValueZ()) {
            PersistentVoiceRooms.get(server.getServer()).forget(id);
        }
    }
}
