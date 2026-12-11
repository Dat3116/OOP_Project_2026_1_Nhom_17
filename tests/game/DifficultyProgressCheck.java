package game;

import java.util.prefs.Preferences;
import javax.swing.SwingUtilities;
import map.MapManager;
import ui.BattlefieldArt;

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
                game.finishGame(GameState.VICTORY,8,12);
                assert game.getState()==GameState.VICTORY;
                assert game.getLastEarnedCups()==2 && game.getTotalCups()==2;
                game.finishGame(GameState.VICTORY,12,12);
                assert game.getLastEarnedCups()==2 && game.getTotalCups()==2;
                game.startGame(Difficulty.EASY);
                assert game.getLastEarnedCups()==0;
                game.finishGame(GameState.VICTORY,4,12);
                assert game.getLastEarnedCups()==1;
                assert new DifficultyProgress(preferences).getBestCups(Difficulty.EASY)==2;
                assert DifficultyProgress.calculateCups(3,12)==0;
                assert DifficultyProgress.calculateCups(12,12)==3;
                assert !game.isDifficultyUnlocked(Difficulty.HARD);

                game.getTreasureVault().grantPrize(TreasureVault.WheelPrize.GEM_1);
                assert !game.isDifficultyUnlocked(Difficulty.HARD);
                game.getTreasureVault().grantPrize(TreasureVault.WheelPrize.GEM_1);
                assert game.isDifficultyUnlocked(Difficulty.HARD);
                game.startGame(Difficulty.HARD);
                assert game.getState()==GameState.PLAYING;
                assert new TreasureVault().isWinterMapUnlocked();
                game.getTreasureVault().grantPrize(TreasureVault.WheelPrize.GEM_1);
                assert game.getTreasureVault().unlockSkinWithGems(SkinTheme.CHRISTMAS);
                assert new TreasureVault().getEquippedSkin()==SkinTheme.CHRISTMAS;
                game.startGame(Difficulty.HARD);
                assert BattlefieldArt.getActiveSkin()==SkinTheme.WINTER;
                assert BattlefieldArt.effectiveAllySkin()==SkinTheme.CHRISTMAS;
                game.showMainMenu();
                assert BattlefieldArt.getActiveSkin()==SkinTheme.DEFAULT;
            });
        } finally {
            preferences.removeNode();
            Preferences.userRoot().flush();
        }
        System.out.println("Difficulty, Winter unlock, trophy records, seasonal skin persistence and replay passed.");
    }
}
