package ui;

import game.*;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.EnumMap;
import java.util.List;

public final class EngineUI {
    private static final int MAIN_CENTER_X=820;
    private static final int MAIN_BUTTON_WIDTH=360;
    private static final int MAIN_BUTTON_X=MAIN_CENTER_X-MAIN_BUTTON_WIDTH/2;
    private static final int LOGO_WIDTH=640;
    private final EnumMap<GameState,List<MenuButton>> screens=new EnumMap<>(GameState.class);
    private final BufferedImage backdrop=PaintedSkin.background();
    private final BufferedImage logo=PaintedSkin.logo(LOGO_WIDTH,182);
    private final BufferedImage titlePlate=PaintedSkin.wood(440,76);
    private final BufferedImage pauseTitle=PaintedSkin.wood(360,70);
    private final BufferedImage settingsTitle=PaintedSkin.button(350,70,false);
    private final BufferedImage confirmTitle=PaintedSkin.wood(380,64);
    private final BufferedImage difficultyPanel=PaintedSkin.panel(840,460);
    private final BufferedImage settingsPanel=PaintedSkin.panel(580,430);
    private final BufferedImage pausePanel=PaintedSkin.panel(500,440);
    private final BufferedImage confirmPanel=PaintedSkin.panel(580,300);
    private final VolumeSlider musicSlider,effectsSlider;
    private List<MenuButton> confirmationButtons;
    private MenuButton pressed;
    private VolumeSlider focusedSlider,draggingSlider;
    private GameState lastState;
    private Game.Confirmation lastConfirmation=Game.Confirmation.NONE;
    private boolean hovered;
    private double screenAge=1;

    public EngineUI(AudioSettings audio) {
        musicSlider=new VolumeSlider("Nhạc nền",580,300,245,audio,true);
        effectsSlider=new VolumeSlider("Hiệu ứng",580,399,245,audio,false);
    }

    private List<MenuButton> buttons(Game game) {
        if(game.isConfirming()) {
            if(confirmationButtons==null) confirmationButtons=List.of(
                new MenuButton("Hủy",null,425,414,200,66,game::cancelConfirmation),
                new MenuButton("Đồng ý",null,655,414,200,66,game::confirmAction));
            return confirmationButtons;
        }
        return screens.computeIfAbsent(game.getState(),state->switch(state) {
            case MAIN_MENU -> List.of(
                new MenuButton("Bắt đầu",UiIcon.PLAY,MAIN_BUTTON_X,310,MAIN_BUTTON_WIDTH,74,game::showLevelSelect),
                new MenuButton("Cài đặt",UiIcon.SETTINGS,MAIN_BUTTON_X,408,MAIN_BUTTON_WIDTH,74,game::showSettings),
                new MenuButton("Thoát",UiIcon.POWER,MAIN_BUTTON_X,506,MAIN_BUTTON_WIDTH,74,game::exit));
            case LEVEL_SELECT -> List.of(
                new MenuButton("Dễ",null,270,215,230,270,()->game.startGame(Difficulty.EASY),true),
                new MenuButton("Thường",null,525,215,230,270,()->game.startGame(Difficulty.NORMAL),true),
                new MenuButton("Khó",null,780,215,230,270,()->game.startGame(Difficulty.HARD),true),
                new MenuButton("Quay lại",UiIcon.BACK,505,525,270,56,game::showMainMenu));
            case SETTINGS -> List.of(
                new MenuButton("Quay lại",UiIcon.BACK,495,492,290,60,game::closeSettings));
            case PLAYING -> List.of(
                new MenuButton("",UiIcon.MENU,1202,20,56,48,game::pause));
            case PAUSED -> List.of(
                new MenuButton("Tiếp tục",UiIcon.PLAY,460,235,360,70,game::resume),
                new MenuButton("Cài đặt",UiIcon.SETTINGS,460,335,360,70,game::showSettings),
                new MenuButton("Về sảnh",UiIcon.HOME,460,435,360,70,game::requestMainMenu));
            case VICTORY,GAME_OVER -> List.of(
                new MenuButton("Chơi lại",UiIcon.PLAY,420,420,205,64,
                    ()->game.startGame(game.getDifficulty())),
                new MenuButton("Về sảnh",UiIcon.HOME,655,420,205,64,game::showMainMenu));
        });
    }

    private void syncState(Game game) {
        if(lastState==game.getState()&&lastConfirmation==game.getConfirmation()) return;
        if(pressed!=null) pressed.setHeld(false);
        pressed=null;
        draggingSlider=null;
        focusedSlider=null;

        boolean changedScreen=lastState!=game.getState();
        lastState=game.getState();
        lastConfirmation=game.getConfirmation();
        if(changedScreen) {
            screenAge=0;
            for(MenuButton button:buttons(game)) button.reset();
        }
    }

    public void update(double seconds,Game game) {
        syncState(game);
        screenAge+=seconds;
        Point2D pointer=game.getPointer();
        hovered=false;
        for(MenuButton button:buttons(game)) {
            boolean over=button.contains(pointer);
            hovered|=over&&button.isEnabled();
            button.update(seconds,over);
            button.setHeld(button==pressed&&over);
        }
        if(game.getState()==GameState.SETTINGS) {
            musicSlider.updateHover(pointer);
            effectsSlider.updateHover(pointer);
            hovered|=musicSlider.contains(pointer)||effectsSlider.contains(pointer);
        }
        if(game.getState()==GameState.PLAYING)
            hovered|=game.getHoveredSlot()!=null;
    }

    public boolean isHovered() { return hovered; }

    public void movePointer(Point2D point) {
        if(draggingSlider!=null) draggingSlider.dragTo(point);
        musicSlider.updateHover(point);
        effectsSlider.updateHover(point);
    }

    public boolean press(Game game,Point2D point) {
        syncState(game);
        if(pressed!=null) pressed.setHeld(false);
        pressed=null;
        for(MenuButton button:buttons(game)) {
            if(button.contains(point)) {
                pressed=button;
                button.setHeld(true);
                return true;
            }
        }
        if(game.isConfirming()) return true;
        if(game.getState()==GameState.SETTINGS) {
            VolumeSlider hit=musicSlider.contains(point)?musicSlider:
                effectsSlider.contains(point)?effectsSlider:null;
            if(hit!=null) {
                focusedSlider=hit;
                draggingSlider=hit;
                hit.dragTo(point);
            }
            return true;
        }
        return game.getState()!=GameState.PLAYING;
    }

    public void release(Game game,Point2D point) {
        if(draggingSlider!=null) {
            draggingSlider.dragTo(point);
            draggingSlider=null;
        }

        MenuButton button=pressed;
        pressed=null;
        if(button==null) return;
        button.setHeld(false);
        if(buttons(game).contains(button)&&button.contains(point)) {
            button.activate();
            syncState(game);
        }
    }

    public boolean onKeyPressed(Game game,int key) {
        syncState(game);
        if(game.getState()!=GameState.SETTINGS||focusedSlider==null) return false;
        switch(key) {
            case KeyEvent.VK_LEFT -> focusedSlider.change(-2);
            case KeyEvent.VK_RIGHT -> focusedSlider.change(2);
            case KeyEvent.VK_HOME -> focusedSlider.change(-100);
            case KeyEvent.VK_END -> focusedSlider.change(100);
            default -> { return false; }
        }
        return true;
    }

    public void drawBackground(Graphics2D g,Game game) {
        g.drawImage(backdrop,0,0,1280,720,null);
        if(game.getState()==GameState.MAIN_MENU) g.drawImage(logo,MAIN_CENTER_X-LOGO_WIDTH/2,88,LOGO_WIDTH,182,null);
    }

    public void draw(Graphics2D graphics,Game game) {
        syncState(game);
        Graphics2D g=(Graphics2D)graphics.create();
        GameState state=game.getState();
        if(state==GameState.LEVEL_SELECT||state==GameState.SETTINGS||state==GameState.PAUSED) {
            float fade=(float)Math.min(1,screenAge/.16);
            fade=fade*fade*(3-2*fade);
            g.setColor(new Color(8,20,13,(int)(135*fade)));
            g.fillRect(0,0,1280,720);
            g.setComposite(AlphaComposite.SrcOver.derive(fade));
            switch(state) {
                case LEVEL_SELECT -> {
                    g.drawImage(difficultyPanel,220,130,null);
                    g.drawImage(titlePlate,420,93,null);
                    UiPaint.display(g,"CHỌN ĐỘ KHÓ",640,143,32);

                }
                case SETTINGS -> {
                    g.drawImage(settingsPanel,350,140,null);
                    g.drawImage(settingsTitle,465,110,null);
                    UiPaint.display(g,"CÀI ĐẶT",640,157,32);
                    UiIcon.SETTINGS.draw(g,505,145,27,UiPaint.TEXT);

                    musicSlider.draw(g);effectsSlider.draw(g);
                }
                case PAUSED -> {
                    g.drawImage(pausePanel,390,150,null);
                    g.drawImage(pauseTitle,460,112,null);
                    UiPaint.display(g,"TẠM DỪNG",640,158,32);

                }
                default -> {}
            }
        }
        if(game.isConfirming()) {
            for(MenuButton button:screens.getOrDefault(state,List.of())) button.draw(g);
            g.setComposite(AlphaComposite.SrcOver);
            g.setColor(new Color(8,14,8,185));g.fillRect(0,0,1280,720);
            g.drawImage(confirmPanel,350,220,null);
            g.drawImage(confirmTitle,450,195,null);
            String title=game.getConfirmation()==Game.Confirmation.EXIT?"THOÁT GAME?":"VỀ SẢNH?";
            UiPaint.display(g,title,640,239,27);
            UiPaint.centered(g,game.getConfirmation()==Game.Confirmation.EXIT?"Bạn muốn đóng trò chơi?":"Bạn muốn kết thúc trận và về sảnh?",
                640,350,UiPaint.BODY.deriveFont(Font.BOLD,17f),new Color(72,58,37));
        }
        if(state==GameState.VICTORY||state==GameState.GAME_OVER) {
            g.setColor(new Color(8,14,8,190));
            g.fillRect(0,0,1280,720);
            g.drawImage(confirmPanel,350,220,null);
            g.drawImage(confirmTitle,450,195,null);
            boolean victory=state==GameState.VICTORY;
            UiPaint.display(g,victory?"CHIẾN THẮNG!":"THẤT BẠI!",640,239,27);
            UiPaint.centered(g,victory?"Bạn đã bảo vệ căn cứ thành công."
                :"Căn cứ đã thất thủ.",
                640,350,UiPaint.BODY.deriveFont(Font.BOLD,17f),new Color(72,58,37));
        }
        for(MenuButton button:buttons(game)) button.draw(g);
        g.dispose();
    }

}
