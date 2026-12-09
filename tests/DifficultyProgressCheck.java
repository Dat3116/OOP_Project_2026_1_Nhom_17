package game;

import java.util.prefs.Preferences;
import javax.swing.SwingUtilities;
import map.MapManager;

public final class DifficultyProgressCheck {
    public static void main(String[] args) throws Exception {
        MemoryPreferences.install();
        Preferences preferences=Preferences.userRoot().node("oop-project-tests/"
            +java.util.UUID.randomUUID());
        try {
            DifficultyProgress progress=new DifficultyProgress(preferences);
            Game game=new Game(new MapManager(),progress);
            SwingUtilities.invokeAndWait(()->{
                assert game.isDifficultyUnlocked(Difficulty.EASY);
                assert game.isDifficultyUnlocked(Difficulty.NORMAL);
                assert game.isDifficultyUnlocked(Difficulty.CUSTOM);
                assert !game.isDifficultyUnlocked(Difficulty.HARD);
                try {
                    game.startGame(Difficulty.HARD);
                    throw new AssertionError("Winter should be locked");
                } catch(IllegalStateException expected) {}

                game.startGame(Difficulty.EASY);
                game.finishGame(GameState.GAME_OVER);
                assert game.getState()==GameState.GAME_OVER;

                game.startGame(Difficulty.EASY);
                game.finishGame(GameState.VICTORY);
                assert game.getState()==GameState.VICTORY;
                assert !game.isDifficultyUnlocked(Difficulty.HARD);

                game.getTreasureVault().grantPrize(TreasureVault.WheelPrize.GEM_1);
                assert !game.isDifficultyUnlocked(Difficulty.HARD);
                game.getTreasureVault().grantPrize(TreasureVault.WheelPrize.GEM_1);
                assert game.isDifficultyUnlocked(Difficulty.HARD);
                game.startGame(Difficulty.HARD);
                assert game.getState()==GameState.PLAYING;
                assert new TreasureVault().isWinterMapUnlocked();
            });
        } finally {
            preferences.removeNode();
            Preferences.userRoot().flush();
        }
        System.out.println("Difficulty availability, Winter unlock persistence, victory, defeat and replay passed.");
    }
}
