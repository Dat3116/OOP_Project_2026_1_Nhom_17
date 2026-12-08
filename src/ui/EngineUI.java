package ui;

import audio.AudioSettings;
import audio.GameAudio.Cue;
import game.*;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.EnumMap;
import java.util.List;
import map.GameMap;

public final class EngineUI {
    private static final int MAIN_CENTER_X=820;
    private static final int MAIN_BUTTON_WIDTH=360;
    private static final int MAIN_BUTTON_X=MAIN_CENTER_X-MAIN_BUTTON_WIDTH/2;
    private static final int LOGO_WIDTH=640;
    private static final int LEVEL_PANEL_WIDTH=1134;
    private static final int LEVEL_CARD_WIDTH=230,LEVEL_CARD_GAP=38;
    private static final int LEVEL_CARD_STEP=LEVEL_CARD_WIDTH+LEVEL_CARD_GAP;
    private static final int FIRST_LEVEL_CARD_X=(GameMap.WIDTH-4*LEVEL_CARD_WIDTH-3*LEVEL_CARD_GAP)/2;
    private static final Color INK=new Color(58,43,25);
    private static final Color VEIL=new Color(12,22,17,132);
    private static final Color MODAL_VEIL=new Color(10,17,13,183);
    private static final Font MODAL_BODY=UiPaint.BODY.deriveFont(Font.BOLD,17f);
    private static final Font RECORD_TEXT=UiPaint.BODY.deriveFont(Font.BOLD,14f);
    private static final Color RECORD_INK=new Color(100,62,27);
    private static final Shape LOADING_MARK=new Polygon(new int[]{0,5,0,-5},new int[]{-5,0,5,0},4);
    private final EnumMap<GameState,List<MenuButton>> screens=new EnumMap<>(GameState.class);
    private final BufferedImage backdrop=PaintedSkin.background();
    private final BufferedImage logo=PaintedSkin.logo();
    private final BufferedImage titlePlate=PaintedSkin.wood(440,76);
    private final BufferedImage pauseTitle=PaintedSkin.wood(360,70);
    private final BufferedImage settingsTitle=PaintedSkin.button(350,70,false);
    private final BufferedImage confirmTitle=PaintedSkin.wood(380,64);
    private final BufferedImage difficultyPanel=PaintedSkin.panel(LEVEL_PANEL_WIDTH,460);
    private final BufferedImage settingsPanel=PaintedSkin.panel(580,446);
    private final BufferedImage pausePanel=PaintedSkin.panel(620,440);
    private final BufferedImage confirmPanel=PaintedSkin.panel(580,300);
    private final VolumeSlider musicSlider,effectsSlider;
    private final AudioSettings audio;
    private final EnumMap<Game.Confirmation,List<MenuButton>> confirmationButtons=new EnumMap<>(Game.Confirmation.class);
    private final MenuButton mute,unmute;
    private List<MenuButton> settingsAudible,settingsMuted;
    private final EnumMap<GameState,UiPaint.Banner> titles=new EnumMap<>(GameState.class);
    private final Shape returnTitle=UiPaint.displayShape("VỀ SẢNH?",640,239,28);
    private final Shape exitTitle=UiPaint.displayShape("THOÁT GAME?",640,239,28);
    private MenuButton pressed;
    private MenuButton pointerButton;
    private VolumeSlider focusedSlider,draggingSlider;
    private GameState lastState;
    private Game.Confirmation lastConfirmation=Game.Confirmation.NONE;
    private boolean hovered;
    private double screenAge=1;
    private double confirmationAge;
    private final RecordStore.Best[] visibleRecords=new RecordStore.Best[Difficulty.values().length];
    private RiskPanel riskPanel;
    private List<RecordStore.CustomRun> visibleVictories=List.of();
    private int modeFocus=-1;
    private RecordStore.RunResult visibleResult;
    private final Rectangle pauseTip=new Rectangle(1069,74,189,34);

    public EngineUI(AudioSettings audio) {
        this.audio=audio;
        musicSlider=new VolumeSlider("Nhạc nền",570,266,244,audio,true);
        effectsSlider=new VolumeSlider("Hiệu ứng",570,347,244,audio,false);
        mute=new MenuButton("Tắt tiếng",UiIcon.MUTE,518,408,244,48,()->audio.setMuted(true));
        unmute=new MenuButton("Bật tiếng",UiIcon.SOUND,518,408,244,48,()->audio.setMuted(false));
        titles.put(GameState.LEVEL_SELECT,UiPaint.banner("CHỌN ĐỘ KHÓ",640,143,32));
        titles.put(GameState.LOADING,UiPaint.banner("CHUẨN BỊ TRẬN ĐỊA",640,258,27));
        titles.put(GameState.SETTINGS,UiPaint.banner("CÀI ĐẶT",640,157,32));
        titles.put(GameState.PAUSED,UiPaint.banner("TẠM DỪNG",640,158,32));
        titles.put(GameState.VICTORY,UiPaint.banner("CHIẾN THẮNG",640,239,28));
        titles.put(GameState.GAME_OVER,UiPaint.banner("THẤT BẠI",640,239,28));
    }

    private List<MenuButton> buttons(Game game) {
        if(game.isConfirming()) {
            return confirmationButtons.computeIfAbsent(game.getConfirmation(),action->List.of(
                new MenuButton("Hủy",UiIcon.BACK,418,414,213,62,game::cancelConfirmation),
                new MenuButton(action==Game.Confirmation.EXIT?"Thoát game":"Về sảnh",
                    action==Game.Confirmation.EXIT?UiIcon.POWER:UiIcon.HOME,
                    649,414,213,62,game::confirmAction)));
        }
        if(game.getState()==GameState.SETTINGS) return settingsButtons(game);
        return screens.computeIfAbsent(game.getState(),state->switch(state) {
            case MAIN_MENU -> List.of(
                new MenuButton("Bắt đầu",UiIcon.PLAY,MAIN_BUTTON_X,310,MAIN_BUTTON_WIDTH,74,game::showLevelSelect),
                new MenuButton("Cài đặt",UiIcon.SETTINGS,MAIN_BUTTON_X,408,MAIN_BUTTON_WIDTH,74,game::showSettings),
                new MenuButton("Thoát",UiIcon.POWER,MAIN_BUTTON_X,506,MAIN_BUTTON_WIDTH,74,game::exit));
            case LEVEL_SELECT -> throw new IllegalStateException("Difficulty artwork is prepared at startup");
            case RISK_SELECT -> List.of(
                new MenuButton("Quay lại",UiIcon.BACK,264,592,202,48,game::showLevelSelect),
                new MenuButton("Đặt lại",null,539,592,202,48,riskPanel()::reset),
                new MenuButton("Vào trận",UiIcon.PLAY,814,592,202,48,()->startCustom(game)));
            case LOADING -> throw new IllegalStateException("Loading artwork is prepared at startup");
            case SETTINGS -> throw new IllegalStateException("Settings buttons are dynamic");
            case PLAYING -> List.of(
                new MenuButton("",UiIcon.MENU,1202,20,56,48,game::pause));
            case PAUSED -> List.of(
                new MenuButton("Tiếp tục",UiIcon.PLAY,460,235,360,70,game::resume),
                new MenuButton("Cài đặt",UiIcon.SETTINGS,460,335,360,70,game::showSettings),
                new MenuButton("Về sảnh",UiIcon.HOME,460,435,360,70,game::requestMainMenu));
            case VICTORY,GAME_OVER -> List.of(
                new MenuButton("Chơi lại",UiIcon.PLAY,420,420,205,64,
                    ()->game.requestStartGame(game.getBattle())),
                new MenuButton("Về sảnh",UiIcon.HOME,655,420,205,64,game::showMainMenu));
        });
    }

    public void prepareDifficulty(Game game) {
        screens.put(GameState.LEVEL_SELECT,List.of(
            levelCard(Difficulty.EASY,()->game.requestStartGame(Difficulty.EASY)),
            levelCard(Difficulty.NORMAL,()->game.requestStartGame(Difficulty.NORMAL)),
            levelCard(Difficulty.HARD,()->game.requestStartGame(Difficulty.HARD)),
            levelCard(Difficulty.CUSTOM,game::showRiskSelect),
            new MenuButton("Quay lại",UiIcon.BACK,505,525,270,56,game::showMainMenu)));
        screens.put(GameState.LOADING,List.of(
            new MenuButton("Quay lại",UiIcon.BACK,505,417,270,56,game::cancelLoading)));
    }

    private static MenuButton levelCard(Difficulty difficulty,Runnable action) {
        return new MenuButton(difficulty.ordinal(),levelCardX(difficulty),215,LEVEL_CARD_WIDTH,270,action);
    }

    private static int levelCardX(Difficulty difficulty) {
        return FIRST_LEVEL_CARD_X+difficulty.ordinal()*LEVEL_CARD_STEP;
    }

    private RiskPanel riskPanel() {
        if(riskPanel==null) riskPanel=new RiskPanel();
        return riskPanel;
    }

    private void startCustom(Game game) {
        game.requestStartGame(new BattleConfiguration(Difficulty.CUSTOM,riskPanel().value()));
    }

    private List<MenuButton> settingsButtons(Game game) {
        if(settingsAudible==null) {
            MenuButton back=new MenuButton("Quay lại",UiIcon.BACK,495,490,290,58,game::closeSettings);
            settingsAudible=List.of(mute,back);
            settingsMuted=List.of(unmute,back);
        }
        return audio.isMuted()?settingsMuted:settingsAudible;
    }

    private void syncState(Game game) {
        if(lastState==game.getState()&&lastConfirmation==game.getConfirmation()) return;
        if(pressed!=null) pressed.setHeld(false);
        pressed=null;
        pointerButton=null;
        draggingSlider=null;
        focusedSlider=null;

        boolean changedScreen=lastState!=game.getState();
        boolean changedConfirmation=lastConfirmation!=game.getConfirmation();
        lastState=game.getState();
        lastConfirmation=game.getConfirmation();
        if(changedScreen&&lastState==GameState.VICTORY) audio.getPlayback().play(Cue.VICTORY);
        if(changedScreen&&lastState==GameState.GAME_OVER) audio.getPlayback().play(Cue.DEFEAT);
        if(changedConfirmation) confirmationAge=0;
        if(changedScreen) {
            screenAge=0;
            modeFocus=-1;
            if(riskPanel!=null) riskPanel.clearFocus();
            for(MenuButton button:buttons(game)) button.reset();
        }
    }

    public boolean update(double seconds,Game game) {
        syncState(game);
        boolean dirty=game.isConfirming()?confirmationAge<.18:screenAge<.18||game.getState()==GameState.LOADING;
        screenAge+=seconds;
        confirmationAge+=seconds;
        Point2D pointer=game.getPointer();
        hovered=false;
        List<MenuButton> buttons=buttons(game);
        for(int i=0;i<buttons.size();i++) {
            MenuButton button=buttons.get(i);
            boolean over=button.contains(pointer);
            hovered|=over&&button.isEnabled();
            dirty|=button.update(seconds,over||!game.isConfirming()&&game.getState()==GameState.LEVEL_SELECT&&i==modeFocus);
            button.setHeld(button==pressed&&over);
        }
        if(game.getState()==GameState.SETTINGS&&!game.isConfirming()) {
            musicSlider.updateHover(pointer);
            effectsSlider.updateHover(pointer);
            hovered|=musicSlider.contains(pointer)||effectsSlider.contains(pointer);
        }
        if(game.getState()==GameState.PLAYING)
            hovered|=game.getHoveredSlot()!=null;
        if(game.getState()==GameState.LEVEL_SELECT) {
            dirty|=updateBest(game,Difficulty.EASY);
            dirty|=updateBest(game,Difficulty.NORMAL);
            dirty|=updateBest(game,Difficulty.HARD);
            dirty|=updateBest(game,Difficulty.CUSTOM);
        } else if(game.getState()==GameState.RISK_SELECT) {
            var current=game.getRecords().getCustomVictories();
            dirty|=!current.equals(visibleVictories);
            visibleVictories=current;
        } else if(game.getState()==GameState.VICTORY||game.getState()==GameState.GAME_OVER) {
            var result=game.getRecords().getLastRun();
            dirty|=result!=visibleResult;
            visibleResult=result;
        }
        return dirty;
    }

    private boolean updateBest(Game game,Difficulty difficulty) {
        var current=game.getRecords().getBest(difficulty);
        boolean changed=current!=visibleRecords[difficulty.ordinal()];
        visibleRecords[difficulty.ordinal()]=current;
        return changed;
    }

    public boolean isHovered() { return hovered; }

    public void movePointer(Game game,Point2D point) {
        if(draggingSlider!=null) draggingSlider.dragTo(point);
        if(game.getState()==GameState.SETTINGS&&!game.isConfirming()) {
            musicSlider.updateHover(point);
            effectsSlider.updateHover(point);
        }
        if(point==null) {
            pointerButton=null;
            hovered=false;
            return;
        }
        MenuButton hit=null;
        for(MenuButton button:buttons(game)) if(button.contains(point)&&button.isEnabled()) { hit=button;break; }
        if(hit!=pointerButton&&hit!=null) hit.enter();
        pointerButton=hit;
        if(pressed!=null) pressed.setHeld(pressed==hit);
        hovered=hit!=null||(game.getState()==GameState.SETTINGS&&!game.isConfirming()
            &&(musicSlider.contains(point)||effectsSlider.contains(point)))
            ||(game.getState()==GameState.PLAYING&&game.getHoveredSlot()!=null);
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
        if(game.getState()==GameState.RISK_SELECT) {
            if(riskPanel().select(point)) audio.getPlayback().play(Cue.CLICK);
            return true;
        }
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
            audio.getPlayback().play(Cue.CLICK);
        }

        MenuButton button=pressed;
        pressed=null;
        if(button==null) return;
        button.setHeld(false);
        if(buttons(game).contains(button)&&button.contains(point)&&button.isEnabled()) {
            if(button!=unmute) audio.getPlayback().play(Cue.CLICK);
            button.activate();
            if(button==unmute) audio.getPlayback().play(Cue.CLICK);
            syncState(game);
        }
    }

    public boolean onKeyPressed(Game game,int key) {
        syncState(game);
        if(game.getState()==GameState.LEVEL_SELECT) {
            if(key==KeyEvent.VK_LEFT||key==KeyEvent.VK_RIGHT) {
                int step=key==KeyEvent.VK_LEFT?-1:1;
                modeFocus=modeFocus<0?0:Math.floorMod(modeFocus+step,buttons(game).size());
                return true;
            }
            if((key==KeyEvent.VK_ENTER||key==KeyEvent.VK_SPACE)&&modeFocus>=0) {
                buttons(game).get(modeFocus).activate();
                return true;
            }
        }
        if(game.getState()==GameState.RISK_SELECT) {
            if(key==KeyEvent.VK_ENTER) {
                startCustom(game);
                return true;
            }
            return riskPanel().key(key);
        }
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

    public boolean hasStableBackdrop(Game game) {
        return lastState==game.getState()&&lastConfirmation==game.getConfirmation()
            &&(game.isConfirming()?confirmationAge>=.18:screenAge>=.18);
    }

    public void draw(Graphics2D graphics,Game game,boolean backdrop,boolean controls) {
        syncState(game);
        Graphics2D g=(Graphics2D)graphics.create();
        GameState state=game.getState();
        if(backdrop&&game.isConfirming()) {
            g.setComposite(AlphaComposite.SrcOver.derive(fade(confirmationAge)));
            veil(g,MODAL_VEIL);
            g.drawImage(confirmPanel,350,220,null);
            g.drawImage(confirmTitle,450,195,null);
            boolean exit=game.getConfirmation()==Game.Confirmation.EXIT;
            UiPaint.paintDisplay(g,exit?exitTitle:returnTitle);
            UiIcon icon=exit?UiIcon.POWER:UiIcon.HOME;
            icon.draw(g,640,305,37,INK);
            UiPaint.centered(g,exit?"Bạn muốn đóng trò chơi?":"Bạn muốn kết thúc trận và về sảnh?",
                640,367,MODAL_BODY,INK);
        } else if(backdrop&&!game.isConfirming()) {
            if(state!=GameState.PLAYING) g.setComposite(AlphaComposite.SrcOver.derive(fade(screenAge)));
            switch(state) {
                case LOADING -> {
                    veil(g,VEIL);
                    g.drawImage(confirmPanel,350,220,null);
                    g.drawImage(titlePlate,420,210,null);
                }
                case LEVEL_SELECT -> {
                    veil(g,VEIL);
                    g.drawImage(difficultyPanel,(GameMap.WIDTH-LEVEL_PANEL_WIDTH)/2,130,null);
                    g.drawImage(titlePlate,420,93,null);
                }
                case RISK_SELECT -> {
                    veil(g,VEIL);
                    riskPanel().drawBackdrop(g);
                }
                case SETTINGS -> {
                    veil(g,VEIL);
                    g.drawImage(settingsPanel,350,140,null);
                    g.drawImage(settingsTitle,465,110,null);
                }
                case PAUSED -> {
                    veil(g,VEIL);
                    g.drawImage(pausePanel,330,150,null);
                    g.drawImage(pauseTitle,460,112,null);
                }
                case VICTORY,GAME_OVER -> {
                    veil(g,MODAL_VEIL);
                    g.drawImage(confirmPanel,350,220,null);
                    g.drawImage(confirmTitle,450,195,null);
                }
                default -> {}
            }
            UiPaint.Banner title=titles.get(state);
            if(title!=null) title.draw(g);
        }
        if(controls) {
            if(game.isConfirming()) g.setComposite(AlphaComposite.SrcOver.derive(fade(confirmationAge)));
            else {
                if(state!=GameState.PLAYING) g.setComposite(AlphaComposite.SrcOver.derive(fade(screenAge)));
                switch(state) {
                    case LEVEL_SELECT -> drawDifficultyRecords(g,game.getRecords());
                    case LOADING -> drawLoading(g,game);
                    case RISK_SELECT -> riskPanel().draw(g,game.getPointer(),game.getRecords());
                    case SETTINGS -> {
                        musicSlider.draw(g,focusedSlider==musicSlider);
                        effectsSlider.draw(g,focusedSlider==effectsSlider);
                    }
                    case VICTORY,GAME_OVER -> drawMatchResult(g,state==GameState.VICTORY,game.getRecords().getLastRun());
                    case PLAYING -> {
                        if(buttons(game).get(0).contains(game.getPointer())) UiPaint.tooltip(g,"Tạm dừng  ·  Esc",pauseTip);
                    }
                    default -> {}
                }
            }
            for(MenuButton button:buttons(game)) button.draw(g);
        }
        g.dispose();
    }

    private void drawLoading(Graphics2D g,Game game) {
        UiPaint.centered(g,game.getLoadingText(),640,331,MODAL_BODY,INK);
        if(game.hasLoadingFailed()) return;
        g.translate(602,364);
        for(int i=-2;i<=2;i++) {
            double pulse=.5+.5*Math.cos(screenAge*6-i*.98);
            int alpha=80+(int)(175*pulse);
            g.setColor(new Color(126,79,33,alpha));
            g.fill(LOADING_MARK);
            g.translate(19,0);
        }
        g.translate(-697,-364);
    }

    private static void drawDifficultyRecords(Graphics2D g,RecordStore records) {
        for(Difficulty difficulty:Difficulty.values()) {
            RecordStore.Best best=records.getBest(difficulty);
            String label=best.hasRecord()?RecordStore.formatScore(best.score())+" điểm · Đợt "+best.wave()
                +(best.cleared()?" · Đã thắng":""):"Chưa có kỷ lục";
            if(difficulty==Difficulty.CUSTOM) {
                var custom=records.getCustomVictories();
                if(!custom.isEmpty()) label="Risk "+custom.get(0).risk().score()+"  ·  "+RecordStore.formatScore(best.score())+" điểm";
            }
            UiPaint.centered(g,label,levelCardX(difficulty)+LEVEL_CARD_WIDTH/2,508,RECORD_TEXT,RECORD_INK);
        }
    }

    private static void drawMatchResult(Graphics2D g,boolean victory,RecordStore.RunResult result) {
        (victory?UiIcon.MEDAL:UiIcon.FLAG).draw(g,640,result==null?316:295,result==null?68:49,RECORD_INK);
        UiPaint.centered(g,victory?"Bạn đã bảo vệ căn cứ thành công.":"Căn cứ đã thất thủ.",
            640,result==null?379:338,MODAL_BODY,INK);
        if(result==null) return;
        UiPaint.centered(g,"Điểm: "+RecordStore.formatScore(result.score())
            +"   ·   Kỷ lục: "+RecordStore.formatScore(result.best().score()),640,365,MODAL_BODY,RECORD_INK);
        UiPaint.centered(g,"Đợt đạt được: "+result.wave()+" / "+result.totalWaves()
            +(result.difficulty()==Difficulty.CUSTOM?"   ·   Risk "+result.risk().score():"")
            +(result.newRecord()?"   ·   Kỷ lục mới":""),640,391,RECORD_TEXT,INK);
    }

    private static float fade(double age) {
        float t=(float)Math.min(1,age/.18);
        return .26f+.74f*t*t*(3-2*t);
    }

    private static void veil(Graphics2D g,Color color) {
        g.setColor(color);
        g.fillRect(0,0,1280,720);
    }
}
