package game;

import audio.AudioSettings;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.EnumSet;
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
import ui.EngineUI;
import ui.BattleHud;
import render.NightLighting;
import render.SpriteAssets;
import ui.TutorialPanel;

public final class Game {
    public static final String ROUTE_BUILD="V33";
    private final MapManager mapManager;
    private final MapRenderer mapRenderer=new MapRenderer();
    private final AmbientEffects ambient=new AmbientEffects();
    private final AudioSettings audioSettings=new AudioSettings();
    private final RecordStore records;
    private final Tutorial tutorial=new Tutorial();
    private final TutorialPanel tutorialPanel=new TutorialPanel();
    private boolean tutorialPointerCaptured;
    private final EngineUI ui=new EngineUI(audioSettings);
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
        beginPreparedBattle();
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
    private BattleConfiguration battle=new BattleConfiguration(Difficulty.NORMAL,RiskConfiguration.NONE);
    private JFrame window;
    private GamePanel panel;
    private SwingWorker<Void,String> battleLoader;
    private BattleConfiguration pendingBattle;
    private final EnumSet<Difficulty> preparedModes=EnumSet.noneOf(Difficulty.class);
    private String loadingText="";
    private boolean loadingFailed;

    public Game(MapManager mapManager) {
        this(mapManager,new RecordStore());
    }

    Game(MapManager mapManager,RecordStore records) {
        this.mapManager=mapManager;
        this.records=records;
        modules.add(new DebugTools(this));
        ui.prepareDifficulty(this);
    }

    public void showWindow() {
        requireEdt();
        if(window!=null) return;
        window=new JFrame("Thủ Thành | TD-OOP "+ROUTE_BUILD);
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
    }

    public int getEnemyCount() {
        if(currentMap==null) return 0;
        int count=0;
        for(GameModule module:modules) count+=Math.max(0,module.getEnemyCount());
        return count;
    }

    public AudioSettings getAudioSettings() { return audioSettings; }
    public RecordStore getRecords() { return records; }
    Tutorial getTutorial() { return tutorial; }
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
    public MapRenderer getMapRenderer() { return mapRenderer; }
    void clearSlotSelection() { selectedSlot=null; }
    public TowerSlot getHoveredSlot() { return hoveredSlot; }
    public boolean isDebug() { return debug; }
    public Difficulty getDifficulty() { return battle.difficulty(); }
    public BattleConfiguration getBattle() { return battle; }
    public String getLoadingText() { return loadingText; }
    public boolean hasLoadingFailed() { return loadingFailed; }
    public Point2D.Double getPointer() { return pointer==null?null:new Point2D.Double(pointer.x,pointer.y); }

    public void addModule(GameModule module) {
        requireEdt();
        if(module==null||modules.contains(module)) throw new IllegalArgumentException("Invalid module");
        if(currentMap!=null) throw new IllegalStateException("Register modules before starting a map");
        modules.add(module);
    }

    public void startGame(Difficulty difficulty) {
        startGame(new BattleConfiguration(difficulty,RiskConfiguration.NONE));
    }

    public void startGame(BattleConfiguration configuration) {
        requireEdt();
        GameMap map=mapManager.forDifficulty(configuration.difficulty());
        endSession();
        mapRenderer.prepare(map);
        ambient.start(map);
        this.battle=configuration;
        currentMap=map;
        map.resetSlots();
        debug=false;
        records.clearLastRun();
        state=GameState.PLAYING;
        for(GameModule module:modules) module.onMapStarted(map);
        tutorial.startMatch(getDifficulty());
    }

    public void requestStartGame(Difficulty difficulty) {
        requestStartGame(new BattleConfiguration(difficulty,RiskConfiguration.NONE));
    }

    public void requestStartGame(BattleConfiguration configuration) {
        requireEdt();
        java.util.Objects.requireNonNull(configuration);
        if(state==GameState.LOADING&&pendingBattle!=null&&!loadingFailed) return;
        if(preparedModes.contains(configuration.difficulty())) {
            startGame(configuration);
            return;
        }
        endSession();
        pendingBattle=configuration;
        loadingFailed=false;
        loadingText="Đang tải bản đồ…";
        state=GameState.LOADING;
        preparePendingBattle();
    }

    private void preparePendingBattle() {
        if(state!=GameState.LOADING||pendingBattle==null||battleLoader!=null) return;
        if(beginPreparedBattle()) return;
        if(preparedModes.contains(pendingBattle.difficulty())) return;
        BattleConfiguration request=pendingBattle;
        battleLoader=new SwingWorker<>() {
            @Override protected Void doInBackground() {
                GameMap map=mapManager.forDifficulty(request.difficulty());
                publish("Đang chuẩn bị trận địa…");
                mapRenderer.preload(map);
                publish("Đang chuẩn bị lực lượng…");
                boolean easy=request.difficulty()==Difficulty.EASY;
                if(easy) SpriteAssets.prepareEasyBattlefield();
                else SpriteAssets.prepareBattlefield();
                publish("Đang chuẩn bị hiệu ứng…");
                if(!easy) NightLighting.prepare();
                if(easy) BattleHud.prepareArtwork(request.availableTowers());
                else BattleHud.prepareArtwork();
                AmbientEffects.prepare(map);
                return null;
            }

            @Override protected void process(List<String> stages) {
                if(pendingBattle==request&&!loadingFailed) loadingText=stages.get(stages.size()-1);
            }

            @Override protected void done() {
                battleLoader=null;
                if(window!=null&&!window.isDisplayable()) return;
                try {
                    get();
                    preparedModes.add(request.difficulty());
                } catch(InterruptedException error) {
                    Thread.currentThread().interrupt();
                    return;
                } catch(ExecutionException error) {
                    System.err.println("Không tải được tài nguyên trận đấu: "+error.getCause());
                    if(pendingBattle==request) {
                        loadingFailed=true;
                        loadingText="Không thể tải trận địa. Hãy kiểm tra lại tệp game.";
                        return;
                    }
                }
                preparePendingBattle();
            }
        };
        battleLoader.execute();
    }

    private boolean beginPreparedBattle() {
        if(state!=GameState.LOADING||isConfirming()||pendingBattle==null
            ||!preparedModes.contains(pendingBattle.difficulty())) return false;
        startGame(pendingBattle);
        return true;
    }

    public void cancelLoading() {
        requireEdt();
        if(state!=GameState.LOADING) return;
        if(pendingBattle!=null&&pendingBattle.difficulty()==Difficulty.CUSTOM) showRiskSelect();
        else showLevelSelect();
    }

    public void finishGame(GameState result) {
        requireEdt();
        if(result!=GameState.VICTORY&&result!=GameState.GAME_OVER)
            throw new IllegalArgumentException("Invalid end-game state");
        if(state==GameState.PLAYING) {
            state=result;
            hoveredSlot=null;
            tutorial.clearOverlay();
            for(GameModule module:modules) module.onMatchFinished(result);
        }
    }

    public void showLevelSelect() {
        requireEdt();
        endSession();
        state=GameState.LEVEL_SELECT;
    }

    public void showRiskSelect() {
        requireEdt();
        endSession();
        state=GameState.RISK_SELECT;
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

    public boolean updatePresentation(double seconds) {
        if(AmbientEffects.ENABLE_AMBIENT_EFFECTS&&state==GameState.PLAYING&&currentMap!=null&&!tutorial.isOpen())
            ambient.update(seconds);
        mapRenderer.updateEffects(seconds,hoveredSlot,selectedSlot);
        return ui.update(seconds,this);
    }

    void setAmbientNight(double darkness) { ambient.setNight(darkness); }

    public boolean isUiHovered() {
        if(!tutorialVisible()) return ui.isHovered();
        var action=tutorialPanel.tipAt(pointer);
        return pointer!=null&&(tutorial.isReferenceOpen()||action==TutorialPanel.Click.NEXT||action==TutorialPanel.Click.SKIP);
    }

    public void releasePointer(Point2D.Double point,int button) {
        requireEdt();
        movePointer(point);
        if(button==MouseEvent.BUTTON1) {
            if(!tutorialPointerCaptured&&!tutorialVisible()) ui.release(this,point);
            tutorialPointerCaptured=false;
        }
    }

    public void renderBackground(Graphics2D graphics) {
        if(currentMap!=null) mapRenderer.drawPreview(graphics,0,0,GameMap.WIDTH,GameMap.HEIGHT);
        else ui.drawBackground(graphics,this);
    }

    public void update(double deltaSeconds) {
        requireEdt();
        if(!Double.isFinite(deltaSeconds)||deltaSeconds<0) throw new IllegalArgumentException("Invalid time");
        if(state!=GameState.PLAYING||tutorial.isOpen()) return;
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
        renderScene(g);
        renderInterface(g,true);
    }

    boolean isSceneFrozen() { return currentMap!=null&&(state!=GameState.PLAYING||tutorialVisible()); }

    void renderScene(Graphics2D g) {
        if(currentMap!=null) {
            ambient.draw(g,mapRenderer);
            for(GameModule module:modules) {
                Graphics2D layer=(Graphics2D)g.create();
                module.renderGround(layer);
                layer.dispose();
            }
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
    }

    boolean hasStableMenuBackdrop() {
        return (isConfirming()||state!=GameState.PLAYING&&state!=GameState.MAIN_MENU)&&ui.hasStableBackdrop(this);
    }

    void renderMenuBackdrop(Graphics2D g) { ui.draw(g,this,true,false); }

    void renderInterface(Graphics2D g,boolean backdrop) {
        ui.draw(g,this,backdrop,true);
        if(tutorialVisible()) {
            if(tutorial.isReferenceOpen()) tutorialPanel.reference(g,battle);
            else {
                Tutorial.Tip tip=tutorial.active();
                tutorialPanel.tip(g,tip.title(),tip.lines(),pointer);
            }
        }
    }

    public void movePointer(Point2D.Double point) {
        requireEdt();
        pointer=point==null?null:new Point2D.Double(point.x,point.y);
        hoveredSlot=state==GameState.PLAYING&&!tutorial.isOpen()?currentMap.findSlot(point):null;
        ui.movePointer(this,tutorialVisible()?null:point);
    }

    public void click(Point2D.Double point,int button) {
        requireEdt();
        movePointer(point);
        if(tutorialVisible()) {
            if(button==MouseEvent.BUTTON1) {
                tutorialPointerCaptured=true;
                if(tutorial.isReferenceOpen()) tutorial.closeReference();
                else switch(tutorialPanel.tipAt(point)) {
                    case NEXT -> tutorial.dismiss();
                    case SKIP -> tutorial.disable();
                    default -> {}
                }
            }
            return;
        }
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
        if(state==GameState.PLAYING&&keyCode==KeyEvent.VK_H) {
            tutorial.toggleReference();
            movePointer(pointer);
            return;
        }
        if(tutorialVisible()) {
            if(keyCode==KeyEvent.VK_ESCAPE||keyCode==KeyEvent.VK_ENTER||keyCode==KeyEvent.VK_SPACE) {
                if(tutorial.isReferenceOpen()) tutorial.closeReference();
                else tutorial.dismiss();
                movePointer(pointer);
            }
            return;
        }
        if(ui.onKeyPressed(this,keyCode)) return;
        if(keyCode==KeyEvent.VK_ESCAPE) {
            if(state==GameState.PLAYING) {
                for(int i=modules.size()-1;i>=0;i--) if(modules.get(i).onKeyPressed(keyCode)) return;
            }
            if(state==GameState.PLAYING) pause();
            else if(state==GameState.PAUSED) resume();
            else if(state==GameState.LEVEL_SELECT) showMainMenu();
            else if(state==GameState.RISK_SELECT) showLevelSelect();
            else if(state==GameState.LOADING) cancelLoading();
            else if(state==GameState.SETTINGS) closeSettings();
            return;
        }
        if(state!=GameState.PLAYING) return;
        if(keyCode==KeyEvent.VK_F3) { debug=!debug; return; }
        for(int i=modules.size()-1;i>=0;i--) if(modules.get(i).onKeyPressed(keyCode)) return;
    }

    private boolean tutorialVisible() { return state==GameState.PLAYING&&!isConfirming()&&tutorial.isOpen(); }

    private void endSession() {
        pendingBattle=null;
        tutorial.clearOverlay();
        tutorialPointerCaptured=false;
        if(currentMap!=null) {
            for(GameModule module:modules) module.onSessionEnded();
            currentMap.resetSlots();
        }
        currentMap=null;
        selectedSlot=null;
        mapRenderer.resetEffects();
        ambient.start(null);
        hoveredSlot=null;
        pointer=null;
    }
    private void requireEdt() {
        if(!SwingUtilities.isEventDispatchThread()) throw new IllegalStateException("Use the Swing EDT");
    }
}
