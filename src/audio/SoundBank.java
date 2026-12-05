package audio;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.EnumMap;
import java.util.Random;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.UnsupportedAudioFileException;

/** Original plucked-string motifs, wind and short cues synthesized once per playback session. */
final class SoundBank {
    static final int RATE = 24000;
    private static final double TAU = 2 * Math.PI;
    private static final float MENU_GAIN = 0.55f;
    private static final float BATTLE_GAIN = 0.42f;
    final float[] menu = loadTrack("/resources/audio/menu.wav", MENU_GAIN,
        () -> score(0.54,
            new int[]{62, 69, 74, 76, 74, 69, 65, -1, 60, 67, 72, 74, 72, 67, 62, -1},
            new int[]{38, 41, 36, 38}));
    final float[][] battle = {
        loadTrack("/resources/audio/battle-early.wav", BATTLE_GAIN, SoundBank::fallbackBattle),
        loadTrack("/resources/audio/battle-mid.wav", BATTLE_GAIN, SoundBank::fallbackBattle),
        loadTrack("/resources/audio/battle-late.wav", BATTLE_GAIN, SoundBank::fallbackBattle)
    };
    final float[] wind = breeze();
    private final EnumMap<GameAudio.Cue, float[]> effects = new EnumMap<>(GameAudio.Cue.class);

    SoundBank() {
        effects.put(GameAudio.Cue.CLICK, chime(0.035, 0.12, 0.12, 76, 81));
        effects.put(GameAudio.Cue.BUILD, chime(0.08, 0.28, 0.22, 45, 52, 57));
        effects.put(GameAudio.Cue.UPGRADE, chime(0.07, 0.28, 0.18, 57, 62, 69));
        effects.put(GameAudio.Cue.WAVE, chime(0.19, 0.66, 0.23, 45, 50, 57));
        effects.put(GameAudio.Cue.VICTORY, chime(0.17, 0.9, 0.24, 62, 65, 69, 74));
        effects.put(GameAudio.Cue.DEFEAT, chime(0.25, 0.85, 0.24, 62, 57, 53, 50));
        effects.put(GameAudio.Cue.IMPACT_POST, impact(.12,145,48,.34,.33,23));
        effects.put(GameAudio.Cue.IMPACT_MACHINE_GUN, impact(.078,410,180,.68,.25,14));
        effects.put(GameAudio.Cue.IMPACT_MORTAR, explosion(.43,62,.40,31));
        effects.put(GameAudio.Cue.IMPACT_ARTILLERY, explosion(.72,44,.51,19));
        effects.put(GameAudio.Cue.FIRE_MORTAR, impact(.17,185,65,.63,.35,15));
        effects.put(GameAudio.Cue.FIRE_ARTILLERY, explosion(.34,72,.36,53));
        effects.put(GameAudio.Cue.FIRE_RADAR, impact(.23,450,135,.8,.30,13));
        effects.put(GameAudio.Cue.IMPACT_RADAR, explosion(.33,105,.35,57));
        effects.put(GameAudio.Cue.FIRE_TANK, explosion(.31,82,.30,32));
        effects.put(GameAudio.Cue.IMPACT_TANK, explosion(.43,54,.25,41));
        effects.put(GameAudio.Cue.FIRE_JEEP, impact(.11,345,108,.79,.31,29));
    }

    float[] effect(GameAudio.Cue cue) {
        return effects.get(cue);
    }

    private static float[] fallbackBattle() {
        return score(0.38,
            new int[]{50, -1, 57, 62, 55, -1, 57, -1, 48, -1, 55, 60, 53, -1, 50, -1},
            new int[]{38, 43, 36, 41});
    }

    private static float[] loadTrack(String resource, float scale, java.util.function.Supplier<float[]> fallback) {
        InputStream raw = SoundBank.class.getResourceAsStream(resource);
        if (raw == null) return fallback.get();
        try (AudioInputStream stream = AudioSystem.getAudioInputStream(new BufferedInputStream(raw))) {
            AudioFormat format = stream.getFormat();
            if (format.getEncoding() != AudioFormat.Encoding.PCM_SIGNED
                || format.getSampleSizeInBits() != 16
                || format.getChannels() != 1
                || format.isBigEndian()) {
                return fallback.get();
            }
            byte[] bytes = stream.readAllBytes();
            int frames = bytes.length / 2;
            if (frames == 0) return fallback.get();
            float[] samples = new float[frames];
            for (int i = 0; i < frames; i++) {
                int lo = bytes[i * 2] & 0xFF;
                int hi = bytes[i * 2 + 1];
                samples[i] = ((hi << 8) | lo) / 32768f * scale;
            }
            return samples;
        } catch (UnsupportedAudioFileException | IOException ignored) {
            return fallback.get();
        }
    }

    private static float[] explosion(double duration,double pitch,double strength,int seed) {
        float[] wave=new float[frames(duration)];
        Random random=new Random(seed);
        double rumble=0,body=0,phase=0;
        for(int i=0;i<wave.length;i++) {
            double t=i/(double)RATE;
            double noise=2*random.nextDouble()-1;
            rumble+=.025*(noise-rumble);
            body+=.18*(noise-body);
            phase+=TAU*pitch*(.56+.44*Math.exp(-19*t))/RATE;
            double crack=.54*noise*Math.exp(-100*t);
            double tail=(1.45*rumble+.64*body+.29*Math.sin(phase))*Math.exp(-5.8*t/duration);
            double echo=t>.055?.12*body*Math.exp(-20*(t-.055)):0;
            wave[i]=(float)(strength*(crack+tail+echo)*Math.min(1,t*680)*Math.min(1,(duration-t)*25));
        }
        return wave;
    }

    private static float[] impact(double duration,double high,double low,
                                  double grit,double amplitude,double decay) {
        float[] audio=new float[frames(duration)];
        Random noise=new Random(Double.doubleToLongBits(high));
        double phase=0,filtered=0;
        for(int i=0;i<audio.length;i++) {
            double t=i/(double)RATE;
            double random=noise.nextDouble()*2-1;
            filtered=.84*filtered+.16*random;
            phase+=TAU*(low+(high-low)*Math.exp(-45*t))/RATE;
            double body=Math.sin(phase)+.24*Math.sin(phase*1.69);
            double envelope=Math.min(1,t*420)*Math.exp(-decay*t)
                *Math.min(1,(duration-t)*40);
            audio[i]=(float)(amplitude*envelope*(body*(1-grit)+
                grit*(.33*random+.67*filtered)*1.7));
        }
        return audio;
    }

    private static float[] score(double beat, int[] melody, int[] roots) {
        float[] audio = new float[frames(beat * melody.length)];
        for (int i = 0; i < melody.length; i++) {
            double start = i * beat;
            if (melody[i] >= 0) note(audio, start, beat * 1.8, melody[i], 0.26, false);
            if (i % 4 == 0) {
                int root = roots[i / 4];
                note(audio, start, beat * 3.9, root, 0.19, true);
                note(audio, start + beat * 2, beat * 1.8, root + 7, 0.095, true);
            }
        }
        return audio;
    }

    private static float[] chime(double beat, double tail, double amplitude, int... pitches) {
        float[] audio = new float[frames(beat * (pitches.length - 1) + tail)];
        for (int i = 0; i < pitches.length; i++) {
            note(audio, i * beat, tail, pitches[i], amplitude, pitches[i] < 53);
        }
        return audio;
    }

    private static void note(float[] audio, double start, double length, int pitch,
                             double amplitude, boolean soft) {
        int offset = frames(start);
        int size = frames(length);
        double step = TAU * 440 * Math.pow(2, (pitch - 69) / 12.0) / RATE;
        for (int i = 0; i < size; i++) {
            double progress = i / (double) size;
            double envelope = Math.min(1, i / (RATE * 0.013)) * Math.exp(-4.5 * progress)
                * Math.min(1, (1 - progress) * 7);
            double phase = step * i;
            double tone = Math.sin(phase) + Math.sin(phase * 2.01) * (soft ? 0.16 : 0.33)
                + Math.sin(phase * 3.02) * (soft ? 0.04 : 0.12);
            audio[(offset + i) % audio.length] += (float) (tone * envelope * amplitude);
        }
    }

    private static float[] breeze() {
        float[] audio = new float[RATE * 8];
        Random noise = new Random(1954);
        double filtered = 0;
        for (int i = 0; i < audio.length; i++) {
            double phase = TAU * i / audio.length;
            double gust = 0.22 + 0.1 * Math.sin(phase) + 0.07 * Math.sin(3 * phase);
            filtered = 0.97 * filtered + 0.03 * (2 * noise.nextDouble() - 1);
            double edge = Math.min(1, Math.min(i, audio.length - 1 - i) / 480.0);
            audio[i] = (float) (filtered * gust * edge);
        }
        return audio;
    }

    private static int frames(double seconds) {
        return (int) (seconds * RATE);
    }
}
