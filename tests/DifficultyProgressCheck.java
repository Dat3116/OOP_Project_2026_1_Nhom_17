package game;

import java.util.prefs.Preferences;
import javax.swing.SwingUtilities;
import map.MapManager;

public final class DifficultyProgressCheck {
    public static void main(String[] args) throws Exception {
        Preferences preferences=Preferences.userRoot().node("oop-project-tests/"
            +java.util.UUID.randomUUID());
        try {
            DifficultyProgress progress=new DifficultyProgress(preferences);
            Game game=new Game(new MapManager(),progress);
            SwingUtilities.invokeAndWait(()->{
                assert game.isDifficultyUnlocked(Difficulty.EASY);
                assert !game.isDifficultyUnlocked(Difficulty.NORMAL);
                assert !game.isDifficultyUnlocked(Difficulty.HARD);
                try {
                    game.startGame(Difficulty.NORMAL);
                    throw new AssertionError("Normal should be locked");
                } catch(IllegalStateException expected) {}

                game.startGame(Difficulty.EASY);
                game.finishGame(GameState.GAME_OVER);
                assert !game.isDifficultyUnlocked(Difficulty.NORMAL);

                game.startGame(Difficulty.EASY);
                game.finishGame(GameState.VICTORY);
                assert game.isDifficultyUnlocked(Difficulty.NORMAL);
                assert !game.isDifficultyUnlocked(Difficulty.HARD);

                game.startGame(Difficulty.NORMAL);
                game.finishGame(GameState.VICTORY);
                assert game.isDifficultyUnlocked(Difficulty.HARD);
                assert !game.isDifficultyUnlocked(Difficulty.CUSTOM);

                game.startGame(Difficulty.HARD);
                game.finishGame(GameState.VICTORY);
                assert game.isDifficultyUnlocked(Difficulty.CUSTOM);

                DifficultyProgress reloadedProgress=new DifficultyProgress(preferences);
                assert reloadedProgress.isUnlocked(Difficulty.NORMAL);
                assert reloadedProgress.isUnlocked(Difficulty.HARD);
                assert reloadedProgress.isUnlocked(Difficulty.CUSTOM);
            });
        } finally {
            preferences.removeNode();
            Preferences.userRoot().flush();
        }
        System.out.println("Difficulty progression and locked-start checks passed.");
    }
}
