package game;

public final class AudioSettings {
    private volatile int musicVolume=70;
    private volatile int effectsVolume=70;
    private volatile boolean muted;
    private final audio.GameAudio playback=new audio.GameAudio(this);

    public int getMusicVolume() { return musicVolume; }
    public int getEffectsVolume() { return effectsVolume; }
    public void setMusicVolume(int value) { musicVolume=clamp(value); }
    public void setEffectsVolume(int value) { effectsVolume=clamp(value); }
    public boolean isMuted() { return muted; }
    public void setMuted(boolean value) { muted=value; }
    public audio.GameAudio getPlayback() { return playback; }

    private int clamp(int value) { return Math.max(0,Math.min(100,value)); }
}
