package cn.fractalblock.compat;

import cn.fractalblock.curse.client.CursedMusicBoxPlayback;
import java.util.Map;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.ChannelAccess;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.sounds.SoundSource;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SoundEngine.class)
abstract class CursedMusicBoxSoundEngineMixin {
    @Shadow @Final private Map<SoundInstance, ChannelAccess.ChannelHandle> instanceToChannel;
    @Shadow private boolean loaded;
    @Unique private float stellar$appliedMusicGain = 1f;

    @Shadow
    private float calculateVolume(SoundInstance sound) {
        throw new AssertionError();
    }

    @Inject(method = "calculateVolume(FLnet/minecraft/sounds/SoundSource;)F",
        at = @At("RETURN"), cancellable = true, require = 1)
    private void stellar$fadeMusic(float volume, SoundSource source, CallbackInfoReturnable<Float> callback) {
        if (stellar$isMusic(source)) {
            callback.setReturnValue(callback.getReturnValueF() * CursedMusicBoxPlayback.backgroundMusicGain());
        }
    }

    @Inject(method = "tick", at = @At("HEAD"), require = 1)
    private void stellar$refreshMusicChannels(boolean paused, CallbackInfo callback) {
        float musicGain = CursedMusicBoxPlayback.backgroundMusicGain();
        if (!loaded || musicGain == stellar$appliedMusicGain) return;
        stellar$appliedMusicGain = musicGain;
        instanceToChannel.forEach((sound, handle) -> {
            if (stellar$isMusic(sound.getSource())) {
                float gain = calculateVolume(sound);
                handle.execute(channel -> channel.setVolume(gain));
            }
        });
    }

    @Unique
    private static boolean stellar$isMusic(SoundSource source) {
        return source == SoundSource.MUSIC || source == SoundSource.RECORDS;
    }
}
