package audio;

import game.AudioSettings;
import game.GameState;
import java.util.ArrayList;
import java.util.concurrent.ArrayBlockingQueue;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.SourceDataLine;

/** Mixes two volume channels and sends short PCM blocks to Java Sound on a worker. */
public final class GameAudio {
    public enum Cue { CLICK, BUILD, UPGRADE, WAVE, VICTORY, DEFEAT,
        IMPACT_MACHINE_GUN, IMPACT_MORTAR, IMPACT_ARTILLERY, FIRE_MORTAR, FIRE_ARTILLERY,
        FIRE_RADAR, IMPACT_RADAR, FIRE_TANK, IMPACT_TANK, FIRE_JEEP }

    private static final int BLOCK_SAMPLES = 480;
    private static final int MAX_VOICES = 4;
    private static final AudioFormat FORMAT = new AudioFormat(SoundBank.RATE, 16, 1, true, false);
    private final AudioSettings settings;
    private final ArrayBlockingQueue<Cue> pending = new ArrayBlockingQueue<>(12);
    private volatile Scene scene = Scene.MENU;
    private volatile BattleMusic battleMusic=new BattleMusic(0,0);
    private volatile boolean running;
    private Thread worker;

    private enum Scene { MENU, BATTLE, SILENT, RESULT }
    private record BattleMusic(int phase,long match) {}

    public GameAudio(AudioSettings settings) {
        this.settings = settings;
    }

    public synchronized void start() {
        if (worker != null && worker.isAlive()) return;
        pending.clear();
        running = true;
        worker = new Thread(this::playAudio, "Thủ Thành audio");
        worker.setDaemon(true);
        worker.start();
    }

    public void stop() {
        running = false;
    }

    public void showScene(GameState state, boolean hasMap) {
        scene = switch (state) {
            case PLAYING -> Scene.BATTLE;
            case VICTORY, GAME_OVER -> Scene.RESULT;
            case PAUSED -> Scene.SILENT;
            case SETTINGS -> hasMap ? Scene.SILENT : Scene.MENU;
            default -> Scene.MENU;
        };
        if(scene==Scene.SILENT) pending.clear();
    }

    public void setBattleWave(int wave) {
        int phase=phaseForWave(wave);
        if(phase!=battleMusic.phase()) battleMusic=new BattleMusic(phase,battleMusic.match());
    }

    public void startBattleMusic() { battleMusic=new BattleMusic(0,battleMusic.match()+1); }

    static int phaseForWave(int wave) { return wave<=2?0:wave<=5?1:2; }

    public void play(Cue cue) {
        if (running && scene!=Scene.SILENT && !settings.isMuted()) pending.offer(cue);
    }

    private void playAudio() {
        try (SourceDataLine output = AudioSystem.getSourceDataLine(FORMAT)) {
            output.open(FORMAT, BLOCK_SAMPLES * 2 * 4);
            SoundBank sounds = new SoundBank();
            Mixer mixer = new Mixer(sounds);
            byte[] block = new byte[BLOCK_SAMPLES * 2];
            output.start();
            Scene previousScene=scene;
            while (running) {
                Scene current=scene;
                if(current==Scene.SILENT&&previousScene!=Scene.SILENT) output.flush();
                previousScene=current;
                Cue cue;
                while ((cue = pending.poll()) != null) mixer.add(cue);
                double music = settings.isMuted() ? 0 : gain(settings.getMusicVolume());
                double effects = settings.isMuted() ? 0 : gain(settings.getEffectsVolume());
                mixer.fill(block, current, battleMusic, music, effects);
                output.write(block, 0, block.length);
            }
        } catch (LineUnavailableException | IllegalArgumentException | SecurityException ignored) {
            // A machine without a compatible sound device can still run the game.
        } finally {
            pending.clear();
            running = false;
        }
    }

    private static double gain(int volume) {
        double ratio = volume / 100.0;
        return ratio * ratio;
    }

    private static final class Mixer {
        private final SoundBank sounds;
        private final ArrayList<Voice> voices = new ArrayList<>(MAX_VOICES);
        private int menuFrame, windFrame;
        private final int[] battleFrame = new int[3];
        private double menuGain, windGain, effectsGain;
        private final double[] battleGain = new double[3];
        private long match;

        private Mixer(SoundBank sounds) {
            this.sounds = sounds;
        }

        private void add(Cue cue) {
            for (Voice voice : voices) if (voice.cue == cue) return;
            if (voices.size() == MAX_VOICES) {
                if (cue != Cue.VICTORY && cue != Cue.DEFEAT) return;
                voices.clear();
            }
            voices.add(new Voice(cue, sounds.effect(cue)));
        }

        private void fill(byte[] block, Scene scene, BattleMusic battle, double music, double effects) {
            if(match!=battle.match()) {
                match=battle.match();
                java.util.Arrays.fill(battleFrame,0);
                java.util.Arrays.fill(battleGain,0);
            }
            if(scene==Scene.SILENT) {
                voices.clear();
                menuGain=windGain=effectsGain=0;
                java.util.Arrays.fill(battleGain,0);
                java.util.Arrays.fill(block,(byte)0);
                return;
            }
            double targetMenu = scene == Scene.MENU ? music : 0;
            double targetWind = scene == Scene.BATTLE ? effects : 0;
            for (int i = 0; i < block.length; i += 2) {
                menuGain += (targetMenu - menuGain) * 0.0006;
                windGain += (targetWind - windGain) * 0.0006;
                effectsGain += (effects - effectsGain) * 0.006;

                double sample = sounds.menu[menuFrame] * (menuGain * SoundBank.MENU_GAIN)
                    + sounds.wind[windFrame] * windGain;
                if (menuGain > 0.0001 || targetMenu > 0) menuFrame = (menuFrame + 1) % sounds.menu.length;
                if (windGain > 0.0001 || targetWind > 0) windFrame = (windFrame + 1) % sounds.wind.length;
                for (int p = 0; p < sounds.battle.length; p++) {
                    double target = scene == Scene.BATTLE && p == battle.phase() ? music : 0;
                    battleGain[p] += (target - battleGain[p]) * 0.0006;
                    if (battleGain[p] > 0.0001 || target > 0) {
                        sample += sounds.battle[p][battleFrame[p]] * (battleGain[p] * SoundBank.BATTLE_GAIN);
                        battleFrame[p] = (battleFrame[p] + 1) % sounds.battle[p].length;
                    }
                }

                for (int j = voices.size() - 1; j >= 0; j--) {
                    Voice voice = voices.get(j);
                    sample += voice.samples[voice.frame++] * effectsGain;
                    if (voice.frame == voice.samples.length) voices.remove(j);
                }
                int pcm = (int) (32767 * Math.max(-0.95, Math.min(0.95, sample)));
                block[i] = (byte) pcm;
                block[i + 1] = (byte) (pcm >> 8);
            }
        }
    }

    private static final class Voice {
        private final Cue cue;
        private final float[] samples;
        private int frame;

        private Voice(Cue cue, float[] samples) {
            this.cue = cue;
            this.samples = samples;
        }
    }
}
