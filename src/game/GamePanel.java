package game;

import java.awt.*;
import java.awt.image.BufferedImage;
import javax.swing.JPanel;
import javax.swing.Timer;
import audio.GameAudio;
import input.InputHandler;
import map.GameMap;

public final class GamePanel extends JPanel {
    private static final long serialVersionUID=1L;
    public static final int TARGET_FPS=60;
    private final transient Game game;
    private final transient InputHandler inputHandler;
    private final Timer timer;
    private final transient GameAudio audio;
    private long previousTime,fpsStarted;
    private int paintedFrames,measuredFps;
    private transient BufferedImage background;
    private transient BufferedImage frozenScene;
    private transient BufferedImage menuScene;
    private GameState backgroundState;
    private GameMap backgroundMap;
    private GameState frozenState;
    private GameState cachedMenuState;
    private Game.Confirmation cachedMenuConfirmation;
    private transient Viewport viewport;
    private int cachedWidth=-1,cachedHeight=-1;
    private boolean cursorOverControl;
    private GameState presentedState;
    private boolean presentedFrozen;
    private Game.Confirmation presentedConfirmation=Game.Confirmation.NONE;

    public GamePanel(Game game) {
        this.game=game;
        audio=game.getAudioSettings().getPlayback();
        setPreferredSize(new Dimension(GameMap.WIDTH,GameMap.HEIGHT));
        setBackground(new Color(19,29,25));
        setDoubleBuffered(true);
        inputHandler=new InputHandler(game,this);
        timer=new Timer(1000/TARGET_FPS,event->tick());
        timer.setCoalesce(true);
    }

    public void startLoop() {
        if(timer.isRunning()) return;
        previousTime=System.nanoTime();
        fpsStarted=previousTime;
        paintedFrames=0;
        audio.showScene(game.getState(),game.getCurrentMap()!=null);
        audio.start();
        timer.start();
    }

    public void stopLoop() {
        timer.stop();
        audio.stop();
    }
    public void bindKey(int keyCode) { inputHandler.bindKey(keyCode); }
    public Viewport getViewport() {
        if(viewport==null||cachedWidth!=getWidth()||cachedHeight!=getHeight()) {
            cachedWidth=getWidth();
            cachedHeight=getHeight();
            viewport=new Viewport(cachedWidth,cachedHeight);
            background=null;
            frozenScene=null;
            frozenState=null;
            menuScene=null;
            cachedMenuState=null;
        }
        return viewport;
    }

    public int getMeasuredFps() { return measuredFps; }

    private void tick() {
        long now=System.nanoTime();
        double elapsed=Math.min((now-previousTime)/1_000_000_000.0,0.1);
        previousTime=now;
        game.update(elapsed);
        boolean uiChanged=game.updatePresentation(elapsed);
        audio.showScene(game.getState(),game.getCurrentMap()!=null);
        refreshCursor();
        var state=game.getState();
        var confirmation=game.getConfirmation();
        boolean frozen=game.isSceneFrozen();
        if(uiChanged||state!=presentedState||confirmation!=presentedConfirmation
            ||frozen!=presentedFrozen||(state==GameState.PLAYING&&!frozen)) repaint();
        presentedState=state;
        presentedConfirmation=confirmation;
        presentedFrozen=frozen;
    }

    public void uiInputChanged() {
        if(game.getState()!=GameState.PLAYING||game.isSceneFrozen()) {
            refreshCursor();
            repaint();
        }
    }

    private void refreshCursor() {
        boolean hovered=game.isUiHovered();
        if(hovered!=cursorOverControl) {
            cursorOverControl=hovered;
            setCursor(Cursor.getPredefinedCursor(hovered?Cursor.HAND_CURSOR:Cursor.DEFAULT_CURSOR));
        }
    }

    private void prepareBackground() {
        getViewport();
        GameState state=game.getCurrentMap()!=null?GameState.PLAYING
            :game.getState()==GameState.MAIN_MENU?GameState.MAIN_MENU:GameState.LEVEL_SELECT;
        GameMap currentMap=game.getCurrentMap();
        if(background!=null&&backgroundState==state&&backgroundMap==currentMap) return;
        backgroundState=state;
        backgroundMap=currentMap;
        frozenState=null;
        cachedMenuState=null;
        background=new BufferedImage(Math.max(1,getWidth()),Math.max(1,getHeight()),BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics=background.createGraphics();
        graphics.setColor(getBackground());
        graphics.fillRect(0,0,background.getWidth(),background.getHeight());
        configure(graphics);
        getViewport().apply(graphics);
        game.renderBackground(graphics);
        graphics.dispose();
    }

    private void configure(Graphics2D graphics) {
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
    }

    @Override protected void paintComponent(Graphics graphics) {
        // The opaque cached background already covers the entire panel, including letterboxing.
        prepareBackground();
        boolean frozen=game.isSceneFrozen();
        BufferedImage scene=background;
        if(frozen) {
            if(frozenScene==null) frozenScene=new BufferedImage(background.getWidth(),background.getHeight(),BufferedImage.TYPE_INT_RGB);
            if(frozenState!=game.getState()) {
                Graphics2D snapshot=frozenScene.createGraphics();
                snapshot.drawImage(background,0,0,null);
                configure(snapshot);
                getViewport().apply(snapshot);
                game.renderScene(snapshot);
                snapshot.dispose();
                frozenState=game.getState();
            }
            scene=frozenScene;
        } else {
            frozenState=null;
            if(game.getCurrentMap()==null) frozenScene=null;
        }
        boolean staticMenu=game.hasStableMenuBackdrop();
        if(staticMenu) scene=menuBackdrop(scene);
        else cachedMenuState=null;
        graphics.drawImage(scene,0,0,null);
        Graphics2D layer=(Graphics2D)graphics.create();
        configure(layer);
        getViewport().apply(layer);
        if(!frozen) game.renderScene(layer);
        game.renderInterface(layer,!staticMenu);
        if(game.isDebug()) {
            layer.setFont(new Font(Font.SANS_SERIF,Font.BOLD,12));
            layer.setColor(new Color(19,28,23,225));
            layer.fillRoundRect(1188,74,74,24,8,8);
            layer.setColor(new Color(240,218,161));
            layer.drawString(measuredFps+" FPS",1197,91);
        }
        layer.dispose();
        paintedFrames++;
        long now=System.nanoTime();
        if(fpsStarted==0) fpsStarted=now;
        double seconds=(now-fpsStarted)/1_000_000_000.0;
        if(seconds>=1) {
            measuredFps=(int)Math.round(paintedFrames/seconds);
            paintedFrames=0;
            fpsStarted=now;
        }
    }

    private BufferedImage menuBackdrop(BufferedImage scene) {
        GameState state=game.getState();
        var confirmation=game.getConfirmation();
        if(menuScene==null) menuScene=new BufferedImage(scene.getWidth(),scene.getHeight(),BufferedImage.TYPE_INT_RGB);
        if(cachedMenuState!=state||cachedMenuConfirmation!=confirmation) {
            Graphics2D canvas=menuScene.createGraphics();
            canvas.drawImage(scene,0,0,null);
            configure(canvas);
            getViewport().apply(canvas);
            game.renderMenuBackdrop(canvas);
            canvas.dispose();
            cachedMenuState=state;
            cachedMenuConfirmation=confirmation;
        }
        return menuScene;
    }
}
