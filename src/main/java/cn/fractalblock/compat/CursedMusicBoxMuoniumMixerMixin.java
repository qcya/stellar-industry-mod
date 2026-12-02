package cn.fractalblock.compat;

import cn.fractalblock.curse.client.CursedMusicBoxPlayback;
import java.util.Arrays;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Pseudo
@Mixin(targets = "repackage.com.jsyn.engine.SynthesisEngine$EngineThread", remap = false)
abstract class CursedMusicBoxMuoniumMixerMixin {
    @ModifyArg(method = "run", at = @At(value = "INVOKE",
        target = "Lrepackage/com/jsyn/devices/AudioDeviceOutputStream;write([D)V"), index = 0, require = 1)
    private double[] stellar$muteMuoniumOutput(double[] samples) {
        float gain = CursedMusicBoxPlayback.backgroundMusicGain();
        if (gain == 0f) {
            Arrays.fill(samples, 0d);
        } else if (gain < 1f) {
            for (int index = 0; index < samples.length; index++) samples[index] *= gain;
        }
        return samples;
    }
}
