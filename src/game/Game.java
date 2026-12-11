package game;

import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import map.AmbientEffects;
import map.GameMap;
import map.MapManager;
import map.MapRenderer;
import map.TowerSlot;
import ui.BattlefieldArt;
import ui.EngineUI;
import unit.DebugTools;
import unit.SquadController;

public final class Game {
    public static final String ROUTE_BUILD="V33";
    private final MapManager mapManager;
    private final DifficultyProgress difficultyProgress;
    private final MapRenderer mapRenderer=new MapRenderer();
    private final AmbientEffects ambient=new AmbientEffects();
    private final AudioSettings audioSettings=new AudioSettings();
    private final TreasureVault treasureVault=new TreasureVault();
    private final EngineUI ui=new EngineUI(audioSettings);
    private int lastEarnedCups;
    private GameState settingsReturnState=GameState.MAIN_MENU;
    public enum Confirmation { NONE,RETURN_MENU,EXIT }
    private Confirmation confirmation=Confirmation.NONE;
    private GameState confirmationReturnState;
    public Confirmation getConfirmation() { return confirmation; }
    public boolean isConfirming() { return confirmation!=Confirmation.NONE; }
    public void requestMainMenu() {
        requireEdt();
        if(currentMap==null) { showMainMenu();return; }
        requestConfirmation(Confirmation.RETURN_MENU);
    }
    private void requestConfirmation(Confirmation value) {
        if(isConfirming()) return;
        confirmationReturnState=currentMap!=null&&state!=GameState.SETTINGS?GameState.PAUSED:state;
        pause();
        confirmation=value;
    }
    public void cancelConfirmation() {
        requireEdt();
        if(!isConfirming()) return;
        confirmation=Confirmation.NONE;
        state=confirmationReturnState;
    }
    public void confirmAction() {
        requireEdt();
        Confirmation action=confirmation;
        confirmation=Confirmation.NONE;
        if(action==Confirmation.RETURN_MENU) showMainMenu();
        else if(action==Confirmation.EXIT&&window!=null) window.dispose();
    }
    private final List<GameModule> modules=new ArrayList<>();
    private GameState state=GameState.MAIN_MENU;
    private GameMap currentMap;
    private TowerSlot hoveredSlot,selectedSlot;
    private Point2D.Double pointer;
    private boolean debug;
    private Difficulty difficulty=Difficulty.NORMAL;
    private Commander commander=Commander.LOGISTICS;
    private SquadController squads;
    private JFrame window;
    private GamePanel panel;
    private SwingWorker<Void,Void> pendingMapLoad;
    private boolean mapLoadFailed;

    public Game(MapManager mapManager) {
        this(mapManager,new DifficultyProgress());
    }

    Game(MapManager mapManager,DifficultyProgress difficultyProgress) {
        this.mapManager=mapManager;
        this.difficultyProgress=java.util.Objects.requireNonNull(difficultyProgress);
        BattlefieldArt.setActiveSkin(SkinTheme.DEFAULT);
        BattlefieldArt.setAllyWeaponSkin(treasureVault.getEquippedSkin());
        modules.add(new DebugTools(this));
    }

    public void showWindow() {
        requireEdt();
        if(window!=null) return;
        window=new JFrame("Tower Defense");
        panel=new GamePanel(this);
        window.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        window.setContentPane(panel);
        window.pack();
        window.setMinimumSize(new Dimension(800,500));
        window.setLocationRelativeTo(null);
        window.addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent event) { exit(); }
            @Override public void windowClosed(WindowEvent event) {
                panel.stopLoop();
                endSession();
            }
        });
        window.addWindowFocusListener(new WindowAdapter() {
            @Override public void windowLostFocus(WindowEvent event) { pause(); }
        });
        window.setVisible(true);
        panel.startLoop();
        Thread mapPreparation=new Thread(()->{
            for(GameMap map:mapManager.getMaps()) mapRenderer.prepare(map);
        },"map-preparation");
        mapPreparation.setDaemon(true);
        mapPreparation.start();
    }

    public int getEnemyCount() {
        if(currentMap==null) return 0;
        int count=0;
        for(GameModule module:modules) count+=Math.max(0,module.getEnemyCount());
        return count;
    }

    public AudioSettings getAudioSettings() { return audioSettings; }
    public TreasureVault getTreasureVault() { return treasureVault; }
    public void showTreasureWheel() {
        requireEdt();
        endSession();
        state=GameState.TREASURE_WHEEL;
    }
    public void showSettings() {
        requireEdt();
        if(state==GameState.SETTINGS) return;
        if(state==GameState.PLAYING) pause();
        settingsReturnState=state==GameState.PAUSED?GameState.PAUSED:GameState.MAIN_MENU;
        hoveredSlot=null;
        state=GameState.SETTINGS;
    }

    public void closeSettings() {
        requireEdt();
        if(state==GameState.SETTINGS) state=settingsReturnState;
    }

    public GameState getState() { return state; }
    public GameMap getCurrentMap() { return currentMap; }
    public MapManager getMapManager() { return mapManager; }
    public MapRenderer getMapRenderer() { return mapRenderer; }
    public TowerSlot getSelectedSlot() { return selectedSlot; }
    void clearSlotSelection() { selectedSlot=null; }
    public TowerSlot getHoveredSlot() { return hoveredSlot; }
    public boolean isDebug() { return debug; }
    public Difficulty getDifficulty() { return difficulty; }
    public int getLastEarnedCups() { return lastEarnedCups; }
    public int getBestCups(Difficulty difficulty) { return difficultyProgress.getBestCups(difficulty); }
    public int getTotalCups() { return difficultyProgress.getTotalCups(); }
    public Commander getCommander() { return commander; }
    public void setCommander(Commander value) {
        requireEdt();
        if(value!=null) commander=value;
    }
    public boolean isDifficultyUnlocked(Difficulty difficulty) {
        java.util.Objects.requireNonNull(difficulty);
        if(difficulty==Difficulty.HARD) return treasureVault.isWinterMapUnlocked();
        return difficultyProgress.isUnlocked(difficulty);
    }
    public SquadController getSquads() { return squads; }
    public Point2D.Double getPointer() { return pointer==null?null:new Point2D.Double(pointer.x,pointer.y); }

    public void addModule(GameModule module) {
        requireEdt();
        if(module==null||modules.contains(module)) throw new IllegalArgumentException("Invalid module");
        if(currentMap!=null) throw new IllegalStateException("Register modules before starting a map");
        modules.add(module);
    }

    public boolean isLoadingMap() { return pendingMapLoad!=null; }
    public boolean mapLoadFailed() { return mapLoadFailed; }

    public void selectBattle(Difficulty selected) {
        requireEdt();
        if(state!=GameState.LEVEL_SELECT||isLoadingMap()||!isDifficultyUnlocked(selected)) return;
        GameMap map=mapManager.forDifficulty(selected);
        if(mapRenderer.isPrepared(map)) {
            startGame(selected);
            return;
        }
        mapLoadFailed=false;
        pendingMapLoad=new SwingWorker<>() {
            @Override protected Void doInBackground() {
                mapRenderer.prepare(map);
                return null;
            }

            @Override protected void done() {
                if(pendingMapLoad!=this) return;
                pendingMapLoad=null;
                try {
                    get();
                    startGame(selected);
                } catch(InterruptedException error) {
                    Thread.currentThread().interrupt();
                    mapLoadFailed=true;
                } catch(ExecutionException error) {
                    System.err.println(error.getCause());
                    mapLoadFailed=true;
                }
            }
        };
        pendingMapLoad.execute();
    }

    public void startGame(Difficulty difficulty) {
        requireEdt();
        java.util.Objects.requireNonNull(difficulty);
        if(!isDifficultyUnlocked(difficulty))
            throw new IllegalStateException("Difficulty is locked: "+difficulty);
        GameMap map=mapManager.forDifficulty(difficulty);
        mapRenderer.prepare(map);
        endSession();
        this.difficulty=difficulty;
        lastEarnedCups=0;
        BattlefieldArt.setActiveSkin(map.getAmbientScene().getSkin());
        BattlefieldArt.setAllyWeaponSkin(treasureVault.getEquippedSkin());
        currentMap=map;
        mapRenderer.activate(map);
        ambient.start(map);
        map.resetSlots();
        squads=new SquadController(map);
        debug=false;
        state=GameState.PLAYING;
        for(GameModule module:modules) module.onMapStarted(map);
    }

    public void finishGame(GameState result) {
        finishGame(result,0,0);
    }

    public void finishGame(GameState result,int remainingHealth,int maxHealth) {
        requireEdt();
        if(result!=GameState.VICTORY&&result!=GameState.GAME_OVER)
            throw new IllegalArgumentException("Invalid end-game state");
        if(state==GameState.PLAYING) {
            state=result;
            lastEarnedCups=result==GameState.VICTORY
                ?difficultyProgress.recordVictory(difficulty,remainingHealth,maxHealth)
                :0;
            hoveredSlot=null;
        }
    }

    public void showLevelSelect() {
        requireEdt();
        endSession();
        state=GameState.LEVEL_SELECT;
    }

    public void showMainMenu() {
        requireEdt();
        endSession();
        state=GameState.MAIN_MENU;
    }

    public void pause() {
        requireEdt();
        if(state==GameState.PLAYING) {
            state=GameState.PAUSED;
            hoveredSlot=null;
            audioSettings.getPlayback().showScene(state,true);
        }
    }
    public void resume() {
        requireEdt();
        if(state==GameState.PAUSED) state=GameState.PLAYING;
    }
    public void exit() {
        requireEdt();
        requestConfirmation(Confirmation.EXIT);
    }
    public void bindKey(int keyCode) {
        requireEdt();
        if(panel==null) throw new IllegalStateException("Open the window first");
        panel.bindKey(keyCode);
    }

    public void updatePresentation(double seconds) {
        if(AmbientEffects.ENABLE_AMBIENT_EFFECTS&&state==GameState.PLAYING&&currentMap!=null)
            ambient.update(seconds);
        mapRenderer.updateEffects(seconds,hoveredSlot,selectedSlot);
        ui.update(seconds,this);
    }

    public boolean isUiHovered() { return ui.isHovered(); }

    public void releasePointer(Point2D.Double point,int button) {
        requireEdt();
        movePointer(point);
        if(button==MouseEvent.BUTTON1) ui.release(this,point);
    }

    public void renderBackground(Graphics2D graphics) {
        if(currentMap!=null) mapRenderer.drawPreview(graphics,currentMap,0,0,GameMap.WIDTH,GameMap.HEIGHT);
        else ui.drawBackground(graphics,this);
    }

    public void update(double deltaSeconds) {
        requireEdt();
        if(!Double.isFinite(deltaSeconds)||deltaSeconds<0) throw new IllegalArgumentException("Invalid time");
        if(state!=GameState.PLAYING) return;
        squads.update(deltaSeconds);
        for(GameModule module:modules) {
            if(state!=GameState.PLAYING) break;
            module.update(deltaSeconds);
        }
    }

    public void render(Graphics2D g) {
        renderBackground(g);
        renderForeground(g);
    }

    public void renderForeground(Graphics2D g) {
        if(currentMap!=null) {
            for(GameModule module:modules) {
                Graphics2D layer=(Graphics2D)g.create();
                module.renderGround(layer);
                layer.dispose();
            }
            ambient.draw(g,mapRenderer);
            mapRenderer.drawOverlay(g,currentMap,debug);
            for(GameModule module:modules) {
                Graphics2D layer=(Graphics2D)g.create();
                module.renderWorld(layer);
                layer.dispose();
            }
            for(GameModule module:modules) {
                Graphics2D layer=(Graphics2D)g.create();
                module.renderOverlay(layer);
                layer.dispose();
            }
        }
        ui.draw(g,this);
    }

    public void movePointer(Point2D.Double point) {
        requireEdt();
        pointer=point==null?null:new Point2D.Double(point.x,point.y);
        hoveredSlot=state==GameState.PLAYING?currentMap.findSlot(point):null;
        ui.movePointer(point);
    }

    public void click(Point2D.Double point,int button) {
        requireEdt();
        movePointer(point);
        if(point==null) return;
        if(button==MouseEvent.BUTTON1&&ui.press(this,point)) return;
        if(state!=GameState.PLAYING||isConfirming()) return;
        for(int i=modules.size()-1;i>=0;i--)
            if(modules.get(i).onPointerPressed(new Point2D.Double(point.x,point.y),button)) return;
        if(button==MouseEvent.BUTTON1) {
            selectedSlot=currentMap.findSlot(point);
            for(GameModule module:modules) module.onSlotSelected(selectedSlot);

        }
    }

    public void keyPressed(int keyCode) {
        requireEdt();
        if(isConfirming()) {
            if(keyCode==KeyEvent.VK_ESCAPE) cancelConfirmation();
            return;
        }
        if(ui.onKeyPressed(this,keyCode)) return;
        if(keyCode==KeyEvent.VK_ESCAPE) {
            if(state==GameState.PLAYING) {
                for(int i=modules.size()-1;i>=0;i--) if(modules.get(i).onKeyPressed(keyCode)) return;
            }
            if(state==GameState.PLAYING) pause();
            else if(state==GameState.PAUSED) resume();
            else if(state==GameState.LEVEL_SELECT||state==GameState.TREASURE_WHEEL) showMainMenu();
            else if(state==GameState.SETTINGS) closeSettings();
            return;
        }
        if(state!=GameState.PLAYING) return;
        if(keyCode==KeyEvent.VK_F3) { debug=!debug; return; }
        for(int i=modules.size()-1;i>=0;i--) if(modules.get(i).onKeyPressed(keyCode)) return;
    }

    private void endSession() {
        pendingMapLoad=null;
        mapLoadFailed=false;
        if(currentMap!=null) {
            for(GameModule module:modules) module.onSessionEnded();
            currentMap.resetSlots();
        }
        if(squads!=null) squads.clear();
        squads=null;
        currentMap=null;
        selectedSlot=null;
        mapRenderer.deactivate();
        ambient.start(null);
        hoveredSlot=null;
        pointer=null;
        BattlefieldArt.setActiveSkin(SkinTheme.DEFAULT);
    }
    private void requireEdt() {
        if(!SwingUtilities.isEventDispatchThread()) throw new IllegalStateException("Use the Swing EDT");
    }
}
