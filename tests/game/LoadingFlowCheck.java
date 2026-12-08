package game;

import entities.TowerType;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import javax.swing.SwingUtilities;
import map.GameMap;
import map.MapManager;

public final class LoadingFlowCheck {
    public static void main(String[] args) throws Exception {
        Game game=new Game(new MapManager(),new RecordStore(null));
        List<Difficulty> started=new ArrayList<>();
        var custom=new BattleConfiguration(Difficulty.CUSTOM,
            RiskConfiguration.NONE.banning(TowerType.MORTAR_82));
        SwingUtilities.invokeAndWait(()->{
            game.getTutorial().disable();
            game.addModule(new GameModule() {
                @Override public void onMapStarted(GameMap map) {
                    assert SwingUtilities.isEventDispatchThread();
                    assert game.getCurrentMap()==map;
                    started.add(game.getDifficulty());
                }
            });
            game.showLevelSelect();
            game.requestStartGame(Difficulty.EASY);
            assert game.getState()==GameState.LOADING&&game.getCurrentMap()==null;
            assert !game.getLoadingText().isBlank();
            game.requestStartGame(Difficulty.NORMAL);
        });
        awaitMode(game,Difficulty.EASY);

        SwingUtilities.invokeAndWait(()->{
            game.showLevelSelect();
            game.requestStartGame(Difficulty.HARD);
            game.keyPressed(KeyEvent.VK_ESCAPE);
            assert game.getState()==GameState.LEVEL_SELECT;
            game.showRiskSelect();
            game.requestStartGame(custom);
            game.cancelLoading();
            assert game.getState()==GameState.RISK_SELECT;
            game.requestStartGame(custom);
        });
        awaitMode(game,Difficulty.CUSTOM);

        SwingUtilities.invokeAndWait(()->{
            assert game.getBattle().equals(custom);
            game.finishGame(GameState.GAME_OVER);
            game.requestStartGame(game.getBattle());
            assert game.getState()==GameState.PLAYING&&game.getBattle().equals(custom);
            game.showMainMenu();
            game.showLevelSelect();
            game.requestStartGame(Difficulty.NORMAL);
            game.exit();
            assert game.isConfirming()&&game.getState()==GameState.LOADING;
            game.cancelConfirmation();
        });
        awaitMode(game,Difficulty.NORMAL);
        SwingUtilities.invokeAndWait(()->{
            game.showLevelSelect();
            game.requestStartGame(Difficulty.HARD);
        });
        awaitMode(game,Difficulty.HARD);
        SwingUtilities.invokeAndWait(()->{
            assert started.equals(List.of(Difficulty.EASY,Difficulty.CUSTOM,Difficulty.CUSTOM,
                Difficulty.NORMAL,Difficulty.HARD)):started;
            game.showMainMenu();
            assert game.getCurrentMap()==null;
        });
        System.out.println("Loading: four modes, duplicate clicks, cancellation, Risk replay and mode switching passed.");
    }

    private static void awaitMode(Game game,Difficulty expected) throws Exception {
        long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(30);
        var ready=new boolean[1];
        do {
            SwingUtilities.invokeAndWait(()->ready[0]=
                game.getState()==GameState.PLAYING&&game.getDifficulty()==expected);
            if(ready[0]) return;
            Thread.sleep(10);
        } while(System.nanoTime()<deadline);
        throw new AssertionError("Could not enter "+expected);
    }
}
