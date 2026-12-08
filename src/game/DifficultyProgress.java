package game;

import java.util.Objects;
import java.util.prefs.Preferences;

final class DifficultyProgress {
    private static final String HIGHEST_UNLOCKED_KEY="highest-unlocked-difficulty";
    private static final String HIGHEST_CUSTOM_RISK_KEY="highest-custom-risk";
    private final Preferences preferences;

    DifficultyProgress() {
        this(Preferences.userNodeForPackage(Game.class));
    }

    DifficultyProgress(Preferences preferences) {
        this.preferences=Objects.requireNonNull(preferences);
    }

    boolean isUnlocked(Difficulty difficulty) {
        int highestUnlocked=preferences.getInt(HIGHEST_UNLOCKED_KEY,Difficulty.EASY.ordinal());
        highestUnlocked=Math.max(Difficulty.EASY.ordinal(),
            Math.min(Difficulty.CUSTOM.ordinal(),highestUnlocked));
        return difficulty.ordinal()<=highestUnlocked;
    }

    int getHighestCustomRisk() {
        return preferences.getInt(HIGHEST_CUSTOM_RISK_KEY,-1);
    }

    void recordVictory(Difficulty difficulty) {
        recordVictory(difficulty,0);
    }

    boolean recordVictory(Difficulty difficulty,int riskScore) {
        int nextUnlock=difficulty.ordinal()+1;
        if(nextUnlock<=Difficulty.CUSTOM.ordinal()
            &&!isUnlocked(Difficulty.values()[nextUnlock]))
            preferences.putInt(HIGHEST_UNLOCKED_KEY,nextUnlock);
        if(difficulty==Difficulty.CUSTOM) {
            int sanitized=Math.max(0,riskScore);
            int previous=getHighestCustomRisk();
            if(sanitized>previous) {
                preferences.putInt(HIGHEST_CUSTOM_RISK_KEY,sanitized);
                return true;
            }
        }
        return false;
    }
}
