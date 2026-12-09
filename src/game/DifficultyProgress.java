package game;

import java.util.Objects;
import java.util.prefs.Preferences;

final class DifficultyProgress {
    private static final boolean UNLOCK_ALL_FOR_TESTING=true;
    private static final String HIGHEST_UNLOCKED_KEY="highest-unlocked-difficulty";
    private static final String BEST_CUPS_PREFIX="best-cups-";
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

    static int calculateCups(int remainingHealth, int maxHealth) {
        if(maxHealth<=0||remainingHealth<=0) return 0;
        if(remainingHealth>=maxHealth) return 3;
        if(remainingHealth*3>=maxHealth*2) return 2;
        if(remainingHealth*3>=maxHealth) return 1;
        return 0;
    }

    int getBestCups(Difficulty difficulty) {
        if(difficulty==null) return 0;
        int saved=preferences.getInt(BEST_CUPS_PREFIX+difficulty.name(),0);
        return Math.max(0,Math.min(3,saved));
    }

    int getTotalCups() {
        int total=0;
        for(Difficulty d:Difficulty.values()) total+=getBestCups(d);
        return total;
    }

    int recordVictory(Difficulty difficulty, int remainingHealth, int maxHealth) {
        int nextUnlock=difficulty.ordinal()+1;
        if(nextUnlock<=Difficulty.CUSTOM.ordinal()
            &&!isUnlocked(Difficulty.values()[nextUnlock]))
            preferences.putInt(HIGHEST_UNLOCKED_KEY,nextUnlock);
        int earned=calculateCups(remainingHealth,maxHealth);
        if(earned>getBestCups(difficulty)) {
            preferences.putInt(BEST_CUPS_PREFIX+difficulty.name(),earned);
        }
        return earned;
    }
}
