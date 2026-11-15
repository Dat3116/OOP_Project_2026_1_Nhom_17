package game;

public final class AudioSettings {
    private int musicVolume=70;
    private int effectsVolume=70;

    public int getMusicVolume() { return musicVolume; }
    public int getEffectsVolume() { return effectsVolume; }
    public void setMusicVolume(int value) { musicVolume=clamp(value); }
    public void setEffectsVolume(int value) { effectsVolume=clamp(value); }

    private int clamp(int value) { return Math.max(0,Math.min(100,value)); }
}
