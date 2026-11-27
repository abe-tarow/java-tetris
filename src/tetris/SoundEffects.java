package tetris;

import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.SourceDataLine;

/**
 * Pure Java Sound API (javax.sound.sampled) retro arcade sound synthesizer.
 * Pre-renders 16-bit PCM waveforms in memory and plays them asynchronously with zero external assets.
 */
public class SoundEffects {
    public enum SoundType {
        START,
        MOVE,
        ROTATE,
        SOFT_DROP,
        HARD_DROP,
        HOLD,
        LOCK,
        LINE_CLEAR,
        TETRIS,
        STAGE_CLEAR,
        ALL_CLEAR,
        GAME_OVER
    }

    private enum Waveform {
        SINE,
        TRIANGLE,
        SQUARE_SOFT
    }

    private static final float SAMPLE_RATE = 44100f;
    private static final AudioFormat FORMAT = new AudioFormat(SAMPLE_RATE, 16, 1, true, false);

    private final Map<SoundType, byte[]> buffers;
    private final ExecutorService audioPool;
    private volatile boolean muted;
    private volatile boolean audioAvailable;

    public SoundEffects() {
        this.buffers = new EnumMap<>(SoundType.class);
        this.muted = false;
        this.audioAvailable = checkAudioAvailable();
        this.audioPool = Executors.newFixedThreadPool(4, runnable -> {
            Thread t = new Thread(runnable, "tetris-sfx");
            t.setDaemon(true);
            return t;
        });
        preloadSounds();
    }

    private boolean checkAudioAvailable() {
        try {
            DataLine.Info info = new DataLine.Info(SourceDataLine.class, FORMAT);
            return AudioSystem.isLineSupported(info);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private void preloadSounds() {
        buffers.put(SoundType.START, concat(
            tone(523.25, 523.25, 65, 0.24, Waveform.TRIANGLE),
            tone(659.25, 659.25, 65, 0.24, Waveform.TRIANGLE),
            tone(783.99, 783.99, 110, 0.26, Waveform.TRIANGLE)
        ));
        buffers.put(SoundType.MOVE, tone(270.0, 320.0, 26, 0.14, Waveform.TRIANGLE));
        buffers.put(SoundType.ROTATE, tone(420.0, 620.0, 44, 0.18, Waveform.TRIANGLE));
        buffers.put(SoundType.SOFT_DROP, tone(185.0, 155.0, 20, 0.10, Waveform.SINE));
        buffers.put(SoundType.HARD_DROP, tone(180.0, 62.0, 75, 0.30, Waveform.SQUARE_SOFT));
        buffers.put(SoundType.HOLD, concat(
            tone(440.0, 440.0, 35, 0.18, Waveform.TRIANGLE),
            tone(587.33, 587.33, 55, 0.20, Waveform.TRIANGLE)
        ));
        buffers.put(SoundType.LOCK, tone(145.0, 95.0, 40, 0.16, Waveform.SINE));
        buffers.put(SoundType.LINE_CLEAR, concat(
            tone(523.25, 523.25, 60, 0.25, Waveform.TRIANGLE),
            tone(659.25, 659.25, 60, 0.25, Waveform.TRIANGLE),
            tone(783.99, 880.0, 110, 0.28, Waveform.TRIANGLE)
        ));
        buffers.put(SoundType.TETRIS, concat(
            tone(523.25, 523.25, 65, 0.28, Waveform.SQUARE_SOFT),
            tone(659.25, 659.25, 65, 0.28, Waveform.SQUARE_SOFT),
            tone(783.99, 783.99, 70, 0.30, Waveform.SQUARE_SOFT),
            tone(1046.50, 1046.50, 180, 0.32, Waveform.TRIANGLE)
        ));
        buffers.put(SoundType.STAGE_CLEAR, concat(
            tone(523.25, 523.25, 80, 0.26, Waveform.TRIANGLE),
            tone(659.25, 659.25, 80, 0.26, Waveform.TRIANGLE),
            tone(783.99, 783.99, 80, 0.28, Waveform.TRIANGLE),
            tone(880.00, 880.00, 85, 0.28, Waveform.TRIANGLE),
            tone(1046.50, 1046.50, 220, 0.30, Waveform.TRIANGLE)
        ));
        buffers.put(SoundType.ALL_CLEAR, concat(
            tone(523.25, 523.25, 85, 0.28, Waveform.TRIANGLE),
            tone(659.25, 659.25, 85, 0.28, Waveform.TRIANGLE),
            tone(783.99, 783.99, 85, 0.28, Waveform.TRIANGLE),
            tone(1046.50, 1046.50, 110, 0.30, Waveform.TRIANGLE),
            tone(1318.51, 1318.51, 110, 0.30, Waveform.TRIANGLE),
            tone(1567.98, 1567.98, 280, 0.32, Waveform.TRIANGLE)
        ));
        buffers.put(SoundType.GAME_OVER, concat(
            tone(392.00, 370.00, 115, 0.25, Waveform.SQUARE_SOFT),
            tone(349.23, 329.63, 115, 0.24, Waveform.SQUARE_SOFT),
            tone(293.66, 261.63, 130, 0.23, Waveform.SQUARE_SOFT),
            tone(220.00, 174.61, 220, 0.24, Waveform.SINE)
        ));
    }

    public void play(SoundType type) {
        if (muted || !audioAvailable || type == null) {
            return;
        }
        byte[] data = buffers.get(type);
        if (data == null || data.length == 0) {
            return;
        }
        audioPool.execute(() -> playPcm(data));
    }

    private void playPcm(byte[] pcm) {
        try (SourceDataLine line = AudioSystem.getSourceDataLine(FORMAT)) {
            line.open(FORMAT, Math.min(pcm.length, 4096));
            line.start();
            line.write(pcm, 0, pcm.length);
            line.drain();
        } catch (Throwable ignored) {
            // Gracefully ignore audio errors on systems without an active audio device
        }
    }

    public boolean isMuted() {
        return muted;
    }

    public void setMuted(boolean muted) {
        this.muted = muted;
    }

    public boolean toggleMute() {
        this.muted = !this.muted;
        return this.muted;
    }

    byte[] getBufferForTest(SoundType type) {
        return buffers.get(type);
    }

    private static byte[] tone(double startFreq, double endFreq, int durationMs, double volume, Waveform waveform) {
        int sampleCount = Math.max(1, (int) (SAMPLE_RATE * durationMs / 1000.0));
        byte[] pcm = new byte[sampleCount * 2];
        int attackSamples = Math.max(1, (int) (SAMPLE_RATE * 0.004));
        int releaseSamples = Math.max(1, (int) (SAMPLE_RATE * 0.014));
        double phase = 0.0;

        for (int i = 0; i < sampleCount; i++) {
            double progress = (double) i / sampleCount;
            double freq = startFreq + (endFreq - startFreq) * progress;
            phase += (2.0 * Math.PI * freq) / SAMPLE_RATE;

            double raw;
            switch (waveform) {
                case TRIANGLE:
                    raw = (2.0 / Math.PI) * Math.asin(Math.sin(phase));
                    break;
                case SQUARE_SOFT:
                    raw = 0.72 * Math.signum(Math.sin(phase)) + 0.28 * Math.sin(phase);
                    break;
                case SINE:
                default:
                    raw = Math.sin(phase);
                    break;
            }

            double env = 1.0;
            if (i < attackSamples) {
                env = (double) i / attackSamples;
            } else if (i > sampleCount - releaseSamples) {
                env = (double) (sampleCount - i) / releaseSamples;
            }

            short sample = (short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, raw * env * volume * 32767.0));
            pcm[i * 2] = (byte) (sample & 0xFF);
            pcm[i * 2 + 1] = (byte) ((sample >> 8) & 0xFF);
        }
        return pcm;
    }

    private static byte[] concat(byte[]... parts) {
        int totalLength = 0;
        for (byte[] part : parts) {
            totalLength += part.length;
        }
        byte[] combined = new byte[totalLength];
        int offset = 0;
        for (byte[] part : parts) {
            System.arraycopy(part, 0, combined, offset, part.length);
            offset += part.length;
        }
        return combined;
    }
}
