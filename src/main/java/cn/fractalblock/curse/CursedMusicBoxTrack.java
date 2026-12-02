package cn.fractalblock.curse;

public final class CursedMusicBoxTrack {
    public static final int SAMPLE_RATE = 48_000;
    public static final int SAMPLES_PER_PASS = 5_268_515;
    public static final int PASSES = 10;
    public static final int TOTAL_SAMPLES = SAMPLES_PER_PASS * PASSES;
    public static final int TOTAL_TICKS = (TOTAL_SAMPLES * 20 + SAMPLE_RATE - 1) / SAMPLE_RATE;

    public static int elapsedSamples(int remainingTicks) {
        int elapsedTicks = Math.clamp(TOTAL_TICKS - remainingTicks, 0, TOTAL_TICKS);
        return Math.min(TOTAL_SAMPLES, elapsedTicks * SAMPLE_RATE / 20);
    }

    private CursedMusicBoxTrack() {}
}
