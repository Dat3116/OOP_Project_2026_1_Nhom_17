package game;

import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.concurrent.TimeUnit;
import javax.swing.SwingUtilities;
import map.GameMap;
import map.MapManager;
import render.SpriteAssets;

public final class IntegrationSystemsCheck {
    public static void main(String[] args) throws Exception {
        checkRecords();
        SpriteAssets.prepareBattlefield();
        SwingUtilities.invokeAndWait(IntegrationSystemsCheck::checkGame);
        System.out.println("Integration: persistent per-difficulty records, one result per run, tutorial/input/clock, day/night, pause/settings and replay passed.");
    }

    private static void checkRecords() throws Exception {
        Path folder=Files.createTempDirectory("thuthanh-records-check-");
        Path path=folder.resolve("records.properties");
        try {
            RecordStore store=new RecordStore(path);
            var first=store.record(Difficulty.NORMAL,false,4,8,16,2,200);
            assert first.score()==640;
            assert store.record(Difficulty.NORMAL,true,8,8,100,10,400).equals(first);
            store.pendingIO().get(5,TimeUnit.SECONDS);
            byte[] saved=Files.readAllBytes(path);
            store.clearLastRun();
            store.record(Difficulty.NORMAL,false,2,8,0,0,1);
            store.pendingIO().get(5,TimeUnit.SECONDS);
            assert Arrays.equals(saved,Files.readAllBytes(path));

            RecordStore replay=new RecordStore(path);
            replay.record(Difficulty.NORMAL,true,8,8,0,0,0);
            replay.clearLastRun();
            replay.record(Difficulty.HARD,false,5,8,4,0,140);
            replay.pendingIO().get(5,TimeUnit.SECONDS);
            assert replay.getLastRun().difficulty()==Difficulty.HARD;
            RecordStore reopened=new RecordStore(path);
            reopened.pendingIO().get(5,TimeUnit.SECONDS);
            assert reopened.getBest(Difficulty.NORMAL).equals(new RecordStore.Best(640,8,true));
            assert reopened.getBest(Difficulty.HARD).equals(new RecordStore.Best(200,5,false));
            assert reopened.getBest(Difficulty.EASY).equals(RecordStore.Best.EMPTY);
        } finally {
            Files.deleteIfExists(path);
            Files.delete(folder);
        }
    }

    private static void checkGame() {
        var game=new Game(new MapManager(),new RecordStore(null));
        var combat=new CombatModule(game);
        game.addModule(combat);
        game.startGame(Difficulty.NORMAL);
        var tutorial=game.getTutorial();
        var slot=game.getCurrentMap().getTowerSlots().get(0);
        assert tutorial.active()==Tutorial.Tip.WELCOME;
        double first=read(combat,"firstWaveCountdown");
        game.update(.5);
        assert read(combat,"firstWaveCountdown")==first;
        tap(game,slot.getPosition());
        tap(game,new Point2D.Double(1230,45));
        game.keyPressed(KeyEvent.VK_1);
        assert !slot.isOccupied()&&game.getState()==GameState.PLAYING;
        game.keyPressed(KeyEvent.VK_H);
        assert tutorial.isReferenceOpen();
        game.keyPressed(KeyEvent.VK_ESCAPE);
        assert !tutorial.isReferenceOpen()&&tutorial.active()==Tutorial.Tip.WELCOME;
        game.keyPressed(KeyEvent.VK_ENTER);
        assert !tutorial.isOpen();
        game.update(.5);
        assert read(combat,"firstWaveCountdown")<first;
        write(combat,"spawnedThisWave",CombatBalance.wave(1).spawns().size());
        game.update(0);
        assert tutorial.active()==Tutorial.Tip.WAVE_2;
        game.update(10);
        assert read(combat,"intermissionTimer")==0&&read(combat,"wave")==1;
        assert CombatModule.nextNightFactor(0,2,4)==1;
        assert CombatModule.nextNightFactor(1,3,4)==0;

        var image=new BufferedImage(GameMap.WIDTH,GameMap.HEIGHT,BufferedImage.TYPE_INT_RGB);
        var g=image.createGraphics();
        try {
            game.render(g);
            tap(game,skipButton(game));
            assert !tutorial.isOpen();
            tutorial.trigger(Tutorial.Tip.WAVE_3);
            assert !tutorial.isOpen();
            game.render(g);
            int day=image.getRGB(431,574);
            write(combat,"wave",2);
            write(combat,"spawnedThisWave",0);
            game.update(3);
            game.render(g);
            assert read(combat,"nightFactor")==1;
            assert brightness(image.getRGB(431,574))<brightness(day);
            game.keyPressed(KeyEvent.VK_H);
            game.update(4);
            assert read(combat,"nightFactor")==1;
            game.keyPressed(KeyEvent.VK_H);
            game.keyPressed(KeyEvent.VK_ESCAPE);
            assert game.getState()==GameState.PAUSED;
            game.showSettings();
            game.getAudioSettings().setMuted(true);
            game.closeSettings();
            assert game.getState()==GameState.PAUSED;
            game.resume();
            game.finishGame(GameState.GAME_OVER);
            var result=game.getRecords().getLastRun();
            assert result.wave()==2&&!result.victory();
            game.finishGame(GameState.VICTORY);
            assert game.getRecords().getLastRun()==result;
            game.startGame(Difficulty.NORMAL);
            assert game.getRecords().getLastRun()==null&&game.getRecords().getBest(Difficulty.NORMAL).wave()==2;
            assert game.getAudioSettings().isMuted()&&!tutorial.isOpen()&&read(combat,"nightFactor")==0;
        } finally { g.dispose(); }
    }

    private static Point2D.Double skipButton(Game game) {
        try {
            Field panel=Game.class.getDeclaredField("tutorialPanel");
            panel.setAccessible(true);
            Field skip=ui.TutorialPanel.class.getDeclaredField("skip");
            skip.setAccessible(true);
            var button=(java.awt.Rectangle)skip.get(panel.get(game));
            return new Point2D.Double(button.getCenterX(),button.getCenterY());
        } catch(ReflectiveOperationException error) { throw new AssertionError(error); }
    }

    private static void tap(Game game,Point2D.Double point) {
        game.click(point,MouseEvent.BUTTON1);
        game.releasePointer(point,MouseEvent.BUTTON1);
    }

    private static Field field(String name) throws ReflectiveOperationException {
        Field field=CombatModule.class.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static double read(CombatModule combat,String name) {
        try { return field(name).getDouble(combat); }
        catch(ReflectiveOperationException error) { throw new AssertionError(error); }
    }

    private static void write(CombatModule combat,String name,int value) {
        try { field(name).setInt(combat,value); }
        catch(ReflectiveOperationException error) { throw new AssertionError(error); }
    }

    private static int brightness(int rgb) { return (rgb>>>16&255)+(rgb>>>8&255)+(rgb&255); }
}
