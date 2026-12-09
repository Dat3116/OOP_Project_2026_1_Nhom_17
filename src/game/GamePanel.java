package game;

import java.awt.*;
import java.awt.image.BufferedImage;
import javax.swing.JPanel;
import javax.swing.Timer;
import audio.GameAudio;
import input.InputHandler;
import map.GameMap;
import ui.BattlefieldArt;

public final class GamePanel extends JPanel {
    private static final long serialVersionUID=1L;
    public static final int TARGET_FPS=60;
    private final transient Game game;
    private final transient InputHandler inputHandler;
    private final Timer timer;
    private final transient GameAudio audio;
    private long previousTime,fpsStarted;
    private int paintedFrames,measuredFps;
    private BufferedImage background;
    private GameState backgroundState;
    private GameMap backgroundMap;
    private SkinTheme backgroundSkin;
    private Viewport viewport;
    private int cachedWidth=-1,cachedHeight=-1;
    private boolean cursorOverControl;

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
        }
        return viewport;
    }

    public int getMeasuredFps() { return measuredFps; }

    private void tick() {
        long now=System.nanoTime();
        double elapsed=Math.min((now-previousTime)/1_000_000_000.0,0.1);
        previousTime=now;
        game.update(elapsed);
        game.updatePresentation(elapsed);
        audio.showScene(game.getState(),game.getCurrentMap()!=null);
        boolean hovered=game.isUiHovered();
        if(hovered!=cursorOverControl) {
            cursorOverControl=hovered;
            setCursor(Cursor.getPredefinedCursor(hovered?Cursor.HAND_CURSOR:Cursor.DEFAULT_CURSOR));
        }
        repaint();
    }

    private void prepareBackground() {
        getViewport();
        GameState state=game.getCurrentMap()!=null?GameState.PLAYING
            :game.getState()==GameState.MAIN_MENU?GameState.MAIN_MENU:GameState.LEVEL_SELECT;
        GameMap current=game.getCurrentMap();
        SkinTheme skin=BattlefieldArt.getActiveSkin();
        if(background!=null&&backgroundState==state&&backgroundMap==current&&backgroundSkin==skin) return;
        backgroundState=state;
        backgroundMap=current;
        backgroundSkin=skin;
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
        graphics.drawImage(background,0,0,null);
        Graphics2D layer=(Graphics2D)graphics.create();
        configure(layer);
        getViewport().apply(layer);
        game.renderForeground(layer);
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
}
