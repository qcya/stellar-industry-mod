package cn.fractalblock.compat;

import cn.fractalblock.curse.client.CursedMusicBoxPlayback;
import java.util.Arrays;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Pseudo
@Mixin(targets = "com.muoniumplayer.core.ncm.music.LiveStreamPlayer", remap = false)
abstract class CursedMusicBoxMuoniumStreamMixin {
    @ModifyArg(method = "runLoop", at = @At(value = "INVOKE",
        target = "Ljavax/sound/sampled/SourceDataLine;write([BII)I"), index = 0, require = 1)
    private byte[] stellar$muteMuoniumStream(byte[] samples) {
        float gain = CursedMusicBoxPlayback.backgroundMusicGain();
        if (gain == 0f) {
            Arrays.fill(samples, (byte) 0);
        } else if (gain < 1f) {
            for (int index = 0; index + 1 < samples.length; index += 2) {
                short sample = (short) ((samples[index] & 0xFF) | (samples[index + 1] << 8));
                int faded = Math.round(sample * gain);
                samples[index] = (byte) faded;
                samples[index + 1] = (byte) (faded >> 8);
            }
        }
        return samples;
    }
}
