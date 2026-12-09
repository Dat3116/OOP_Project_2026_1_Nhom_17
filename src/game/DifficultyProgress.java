package game;

import java.util.Objects;
import java.util.prefs.Preferences;

final class DifficultyProgress {
    private static final boolean UNLOCK_ALL_FOR_TESTING=true;
    private static final String HIGHEST_UNLOCKED_KEY="highest-unlocked-difficulty";
    private final Preferences preferences;

    DifficultyProgress() {
        this(Preferences.userNodeForPackage(Game.class));
    }

    DifficultyProgress(Preferences preferences) {
        this.preferences=Objects.requireNonNull(preferences);
    }

    boolean isUnlocked(Difficulty difficulty) {
        if(UNLOCK_ALL_FOR_TESTING) return true;
        int highestUnlocked=preferences.getInt(HIGHEST_UNLOCKED_KEY,Difficulty.EASY.ordinal());
        highestUnlocked=Math.max(Difficulty.EASY.ordinal(),
            Math.min(Difficulty.CUSTOM.ordinal(),highestUnlocked));
        return difficulty.ordinal()<=highestUnlocked;
    }

    void recordVictory(Difficulty difficulty) {
        int nextUnlock=difficulty.ordinal()+1;
        if(nextUnlock<=Difficulty.CUSTOM.ordinal()
            &&!isUnlocked(Difficulty.values()[nextUnlock]))
            preferences.putInt(HIGHEST_UNLOCKED_KEY,nextUnlock);
    }
}
