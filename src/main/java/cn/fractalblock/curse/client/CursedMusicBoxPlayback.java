package cn.fractalblock.curse.client;

import cn.fractalblock.curse.CursedMusicBoxContent;
import cn.fractalblock.curse.CursedMusicBoxCurse;
import cn.fractalblock.curse.CursedMusicBoxNetwork;
import cn.fractalblock.curse.CursedMusicBoxTrack;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.concurrent.CompletableFuture;
import javax.sound.sampled.AudioFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.common.NeoForge;

@EventBusSubscriber(modid = "fractalblock", bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class CursedMusicBoxPlayback {
    private static final long MUSIC_FADE_NANOS = 1_000_000_000L;
    private static final int THEME_FADE_TICKS = 20;
    private static volatile int remainingTicks;
    private static volatile MusicFade background = new MusicFade(1f, 1f, 0L);
    private static int recoveryTicks;
    private static int retryIn;
    private static Theme theme;
    private static Ringing ringing;

    @SubscribeEvent
    public static void connect(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            CursedMusicBoxNetwork.onClientState(CursedMusicBoxPlayback::accept);
            NeoForge.EVENT_BUS.addListener(CursedMusicBoxPlayback::tick);
            NeoForge.EVENT_BUS.addListener(CursedMusicBoxPlayback::disconnect);
            NeoForge.EVENT_BUS.addListener(CursedMusicBoxPlayback::renderDeathTint);
        });
    }

    public static boolean musicIsolated() {
        return remainingTicks > 0;
    }

    public static float backgroundMusicGain() {
        return background.gain(System.nanoTime());
    }

    private static void accept(CursedMusicBoxNetwork.State state) {
        boolean wasActive = remainingTicks > 0;
        remainingTicks = Math.clamp(state.remainingTicks(), 0, CursedMusicBoxTrack.TOTAL_TICKS);
        recoveryTicks = Math.clamp(state.recoveryTicks(), 0, CursedMusicBoxCurse.RECOVERY_TICKS);
        if (musicIsolated() != wasActive) {
            long now = System.nanoTime();
            background = new MusicFade(background.gain(now), musicIsolated() ? 0f : 1f, now);
        }
        if (remainingTicks == 0) {
            stopPlayback();
        } else if (!wasActive) {
            retryIn = 0;
        }
    }

    private static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (remainingTicks == 0 || minecraft.player == null || minecraft.level == null) return;
        var sounds = minecraft.getSoundManager();
        if (retryIn > 0) retryIn--;
        if (remainingTicks > 1 && retryIn == 0 && (theme == null || !sounds.isActive(theme))) {
            theme = new Theme(CursedMusicBoxTrack.elapsedSamples(remainingTicks));
            sounds.play(theme);
            retryIn = 20;
        }
        if (recoveryTicks > 0 && (ringing == null || !sounds.isActive(ringing))) {
            ringing = new Ringing();
            sounds.play(ringing);
        } else if (recoveryTicks == 0 && ringing != null) {
            sounds.stop(ringing);
            ringing = null;
        }
        // The server's end packet handles expiry. Keep one tick during lag instead of stopping and restarting the song.
        remainingTicks = Math.max(1, remainingTicks - 1);
        if (recoveryTicks > 0) recoveryTicks--;
    }

    private static void disconnect(ClientPlayerNetworkEvent.LoggingOut event) {
        remainingTicks = 0;
        background = new MusicFade(1f, 1f, 0L);
        stopPlayback();
        CursedMusicBoxNetwork.clearClientRecovery();
    }

    private static void stopPlayback() {
        var sounds = Minecraft.getInstance().getSoundManager();
        if (theme != null) sounds.stop(theme);
        if (ringing != null) sounds.stop(ringing);
        theme = null;
        ringing = null;
        recoveryTicks = 0;
        retryIn = 0;
    }

    private static float emphasis() {
        float fade = Mth.clamp(recoveryTicks / (float) CursedMusicBoxCurse.FULL_EFFECT_TICKS, 0f, 1f);
        return smooth(fade);
    }

    private static float smooth(float progress) {
        return progress * progress * (3 - 2 * progress);
    }

    private record MusicFade(float from, float to, long startedAt) {
        float gain(long now) {
            if (from == to) return to;
            float progress = Mth.clamp((now - startedAt) / (float) MUSIC_FADE_NANOS, 0f, 1f);
            return Mth.lerp(smooth(progress), from, to);
        }
    }

    private static void renderDeathTint(RenderGuiEvent.Post event) {
        var player = Minecraft.getInstance().player;
        if (recoveryTicks == 0 || player == null || player.getHealth() > 0 || !CursedMusicBoxCurse.isRecovering(player)) return;
        var graphics = event.getGuiGraphics();
        float fade = emphasis();
        graphics.fillGradient(0, 0, graphics.guiWidth(), graphics.guiHeight(),
            tint(0x60500000, fade), tint(0xA0803030, fade));
    }

    private static int tint(int color, float opacity) {
        return (color & 0xFFFFFF) | (Math.round((color >>> 24) * opacity) << 24);
    }

    private static final class Theme extends AbstractTickableSoundInstance {
        private final int elapsedSamples;

        Theme(int elapsedSamples) {
            super(CursedMusicBoxContent.TRACK.get(), SoundSource.MASTER, RandomSource.create());
            this.elapsedSamples = elapsedSamples;
            looping = true;
            attenuation = Attenuation.LINEAR;
            tick();
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
            var eye = camera.getPosition();
            var view = camera.getLookVector();
            x = eye.x - view.x() * 2.25;
            y = eye.y - view.y() * 2.25;
            z = eye.z - view.z() * 2.25;
            int distanceFromEnd = Math.min(remainingTicks, CursedMusicBoxTrack.TOTAL_TICKS - remainingTicks);
            float fade = Mth.clamp(distanceFromEnd / (float) THEME_FADE_TICKS, 0f, 1f);
            volume = Mth.lerp(emphasis(), .48f, .96f) * smooth(fade);
        }

        @Override
        public CompletableFuture<AudioStream> getStream(SoundBufferLibrary library, Sound sound, boolean looping) {
            return library.getStream(sound.getPath(), true).thenApply(stream -> new RemainingTrack(stream, elapsedSamples));
        }
    }

    private static final class Ringing extends AbstractTickableSoundInstance {
        Ringing() {
            super(CursedMusicBoxContent.RINGING.get(), SoundSource.MASTER, RandomSource.create());
            relative = true;
            looping = true;
            attenuation = Attenuation.NONE;
            tick();
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            volume = .28f * emphasis();
        }
    }

    private static final class RemainingTrack implements AudioStream {
        private final AudioStream stream;
        private final int frameBytes;
        private int skipBytes;
        private int remainingBytes;
        private ByteBuffer buffered;

        RemainingTrack(AudioStream stream, int elapsedSamples) {
            this.stream = stream;
            frameBytes = stream.getFormat().getFrameSize();
            skipBytes = (elapsedSamples % CursedMusicBoxTrack.SAMPLES_PER_PASS) * frameBytes;
            remainingBytes = (CursedMusicBoxTrack.TOTAL_SAMPLES - elapsedSamples) * frameBytes;
        }

        @Override
        public AudioFormat getFormat() {
            return stream.getFormat();
        }

        @Override
        public ByteBuffer read(int bytes) throws IOException {
            while (skipBytes > 0) {
                if (buffered == null || !buffered.hasRemaining()) buffered = stream.read(Math.min(skipBytes, 65_536));
                int discarded = Math.min(skipBytes, buffered.remaining());
                if (discarded == 0) throw new IOException("The curse track ended during a seek");
                buffered.position(buffered.position() + discarded);
                skipBytes -= discarded;
            }
            int requested = Math.min(bytes, remainingBytes);
            requested -= requested % frameBytes;
            if (requested == 0) return ByteBuffer.allocateDirect(0);
            if (buffered == null || !buffered.hasRemaining()) buffered = stream.read(requested);
            int count = Math.min(requested, buffered.remaining());
            ByteBuffer output = buffered.slice(buffered.position(), count);
            buffered.position(buffered.position() + count);
            remainingBytes -= count;
            return output;
        }

        @Override
        public void close() throws IOException {
            stream.close();
        }
    }

    private CursedMusicBoxPlayback() {}
}
