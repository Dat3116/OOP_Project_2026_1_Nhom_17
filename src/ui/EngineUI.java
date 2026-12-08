package ui;

import audio.GameAudio.Cue;
import game.*;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.EnumMap;
import java.util.List;

public final class EngineUI {
    private static final int MAIN_CENTER_X=930;
    private static final int MAIN_BUTTON_WIDTH=360;
    private static final int MAIN_BUTTON_X=MAIN_CENTER_X-MAIN_BUTTON_WIDTH/2;
    private static final Color INK=new Color(58,43,25);
    private static final Color VEIL=new Color(12,22,17,132);
    private static final Color MODAL_VEIL=new Color(10,17,13,183);
    private static final Font MODAL_BODY=UiPaint.BODY.deriveFont(Font.BOLD,17f);
    private final EnumMap<GameState,List<MenuButton>> screens=new EnumMap<>(GameState.class);
    private final BufferedImage backdrop=PaintedSkin.background();
    private final BufferedImage titlePlate=PaintedSkin.wood(440,76);
    private final BufferedImage pauseTitle=PaintedSkin.wood(360,70);
    private final BufferedImage settingsTitle=PaintedSkin.button(350,70,false);
    private final BufferedImage confirmTitle=PaintedSkin.wood(380,64);
    private final BufferedImage difficultyPanel=PaintedSkin.panel(980,460);
    private final BufferedImage settingsPanel=PaintedSkin.panel(580,446);
    private final BufferedImage pausePanel=PaintedSkin.panel(620,440);
    private final BufferedImage confirmPanel=PaintedSkin.panel(580,300);
    private final VolumeSlider musicSlider,effectsSlider;
    private final ContractMenu contractMenu=new ContractMenu();
    private final AudioSettings audio;
    private final EnumMap<Game.Confirmation,List<MenuButton>> confirmationButtons=new EnumMap<>(Game.Confirmation.class);
    private final MenuButton mute,unmute;
    private List<MenuButton> settingsAudible,settingsMuted;
    private final EnumMap<GameState,Shape> titles=new EnumMap<>(GameState.class);
    private final Shape mainTitleTop=UiPaint.displayShape("QUẢNG TRỊ",MAIN_CENTER_X,162,68);
    private final Shape mainTitleSub=UiPaint.displayShape("81 NGÀY ĐÊM",MAIN_CENTER_X,228,30);
    private final Shape returnTitle=UiPaint.displayShape("VỀ SẢNH?",640,239,28);
    private final Shape exitTitle=UiPaint.displayShape("THOÁT GAME?",640,239,28);
    private MenuButton pressed;
    private VolumeSlider focusedSlider,draggingSlider;
    private GameState lastState;
    private Game.Confirmation lastConfirmation=Game.Confirmation.NONE;
    private boolean hovered;
    private double screenAge=1;
    private double confirmationAge;
    private double menuTime;
    private final Rectangle pauseTip=new Rectangle(1069,74,189,34);

    public EngineUI(AudioSettings audio) {
        this.audio=audio;
        musicSlider=new VolumeSlider("Nhạc nền",570,266,244,audio,true);
        effectsSlider=new VolumeSlider("Hiệu ứng",570,347,244,audio,false);
        mute=new MenuButton("Tắt tiếng",UiIcon.MUTE,518,408,244,48,()->audio.setMuted(true));
        unmute=new MenuButton("Bật tiếng",UiIcon.SOUND,518,408,244,48,()->audio.setMuted(false));
        titles.put(GameState.LEVEL_SELECT,UiPaint.displayShape("CHỌN ĐỘ KHÓ",640,143,32));
        titles.put(GameState.CONTRACT_SELECT,UiPaint.displayShape("THỬ THÁCH TUỲ CHỈNH",640,102,28));
        titles.put(GameState.SETTINGS,UiPaint.displayShape("CÀI ĐẶT",640,157,32));
        titles.put(GameState.PAUSED,UiPaint.displayShape("TẠM DỪNG",640,158,32));
        titles.put(GameState.VICTORY,UiPaint.displayShape("CHIẾN THẮNG",640,239,28));
        titles.put(GameState.GAME_OVER,UiPaint.displayShape("THẤT BẠI",640,239,28));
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
        List<MenuButton> result=screens.computeIfAbsent(game.getState(),state->switch(state) {
            case MAIN_MENU -> List.of(
                new MenuButton("Bắt đầu",UiIcon.PLAY,MAIN_BUTTON_X,318,MAIN_BUTTON_WIDTH,74,game::showLevelSelect),
                new MenuButton("Cài đặt",UiIcon.SETTINGS,MAIN_BUTTON_X,416,MAIN_BUTTON_WIDTH,74,game::showSettings),
                new MenuButton("Thoát",UiIcon.POWER,MAIN_BUTTON_X,514,MAIN_BUTTON_WIDTH,74,game::exit));
            case LEVEL_SELECT -> List.of(
                new MenuButton("Dễ",null,194,215,208,270,()->game.startGame(Difficulty.EASY),true),
                new MenuButton("Thường",null,422,215,208,270,()->game.startGame(Difficulty.NORMAL),true),
                new MenuButton("Khó",null,650,215,208,270,()->game.startGame(Difficulty.HARD),true),
                new MenuButton("Màn cuối",null,878,215,208,270,game::showContractSelect,true),
                new MenuButton("Quay lại",UiIcon.BACK,505,525,270,56,game::showMainMenu));
            case CONTRACT_SELECT -> List.of(
                new MenuButton("Quay lại",UiIcon.BACK,355,574,250,54,game::showLevelSelect),
                new MenuButton("Xuất kích",UiIcon.PLAY,675,574,250,54,()->game.startGame(Difficulty.CUSTOM)));
            case SETTINGS -> throw new IllegalStateException("Settings buttons are dynamic");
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
        if(game.getState()==GameState.LEVEL_SELECT) {
            Difficulty[] difficulties={Difficulty.EASY,Difficulty.NORMAL,Difficulty.HARD,Difficulty.CUSTOM};
            for(int i=0;i<difficulties.length;i++)
                result.get(i).setEnabled(game.isDifficultyUnlocked(difficulties[i]));
        }
        return result;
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
            for(MenuButton button:buttons(game)) button.reset();
        }
    }

    public void update(double seconds,Game game) {
        syncState(game);
        screenAge+=seconds;
        confirmationAge+=seconds;
        menuTime+=seconds;
        Point2D pointer=game.getPointer();
        hovered=false;
        for(MenuButton button:buttons(game)) {
            boolean over=button.contains(pointer);
            hovered|=over&&button.isEnabled();
            button.update(seconds,over);
            button.setHeld(button==pressed&&over);
        }
        if(game.getState()==GameState.SETTINGS&&!game.isConfirming()) {
            musicSlider.updateHover(pointer);
            effectsSlider.updateHover(pointer);
            hovered|=musicSlider.contains(pointer)||effectsSlider.contains(pointer);
        }
        if(game.getState()==GameState.CONTRACT_SELECT&&!game.isConfirming()) {
            hovered|=contractMenu.updateHover(pointer);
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
        if(game.getState()==GameState.CONTRACT_SELECT) {
            if(contractMenu.click(game,point)) audio.getPlayback().play(Cue.CLICK);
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
    }

    private void drawMenuAtmosphere(Graphics2D g) {
        Graphics2D fx=(Graphics2D)g.create();
        fx.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        // 1. Live waving Vietnamese flag atop the Quang Tri Citadel wall!
        map.AmbientEffects.drawFlag(fx,562,229,51,35,menuTime,0.4);

        // 2. Drifting battle smoke & river mist over the Thach Han river
        for(int i=0;i<5;i++) {
            double speed=16+i*6;
            double span=1760;
            int mx=(int)((menuTime*speed+i*350)%span)-400;
            int my=320+i*68+(int)(Math.sin(menuTime*.55+i)*9);
            int mw=460+i*65,mh=58+i*12;
            fx.setPaint(new RadialGradientPaint(mx+mw/2f,my+mh/2f,mw/2f,
                new float[]{0f,1f},new Color[]{new Color(216,222,232,34),new Color(216,222,232,0)}));
            fx.fillOval(mx,my,mw,mh);
        }
        // 3. Shimmering amber firelight reflections on the Thach Han river surface
        for(int i=0;i<9;i++) {
            double wave=Math.sin(menuTime*2.1+i*1.3);
            int rx=615+(i%3)*72+(int)(wave*12);
            int ry=430+i*28;
            int rw=48+(i%4)*18;
            float alpha=(float)(.14+.09*Math.abs(wave));
            fx.setColor(new Color(255,190,96,(int)(alpha*255)));
            fx.fillRoundRect(rx,ry,rw,3,3,3);
        }
        // 4. Rising glowing fire embers from the citadel & battlefield
        for(int i=0;i<38;i++) {
            double seed=i*37.7;
            double life=(menuTime*(28+(i%5)*9)+seed*11)%760;
            int ex=(int)((seed*31+Math.sin(menuTime*(.95+(i%3)*.35)+i)*32)%1280);
            if(ex<0) ex+=1280;
            int ey=(int)(740-life);
            float alpha=(float)(Math.sin(Math.min(1,life/760.0)*Math.PI)*(.68+(i%3)*.10));
            int size=2+(i%3);
            Color ember=i%3==0?new Color(255,136,52,(int)(alpha*255))
                :new Color(255,214,112,(int)(alpha*255));
            fx.setColor(ember);
            fx.fillOval(ex,ey,size,size);
        }
        fx.dispose();
    }

    private void drawHeroicTitle(Graphics2D g) {
        int bob=(int)Math.round(Math.sin(menuTime*1.9)*4.0);
        Graphics2D b=(Graphics2D)g.create();
        b.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        b.translate(0,bob);

        int cx=MAIN_CENTER_X;
        // Radiant fiery-gold & crimson backdrop aura
        float pulse=(float)(.34+.10*Math.sin(menuTime*2.5));
        Graphics2D glow=(Graphics2D)b.create();
        glow.setComposite(AlphaComposite.SrcOver.derive(pulse));
        glow.setPaint(new RadialGradientPaint(cx,162,330,
            new float[]{0f,.48f,1f},
            new Color[]{new Color(255,196,68),new Color(188,48,24,140),new Color(20,14,10,0)}));
        glow.fillOval(cx-330,32,660,260);
        glow.dispose();

        // Ornate dark-crimson & obsidian heroic crest plaque with beveled double gold border
        int pw=580,ph=186,px=cx-pw/2,py=74;
        java.awt.geom.RoundRectangle2D.Double outer=new java.awt.geom.RoundRectangle2D.Double(px,py,pw,ph,26,26);
        java.awt.geom.RoundRectangle2D.Double inner=new java.awt.geom.RoundRectangle2D.Double(px+7,py+7,pw-14,ph-14,20,20);
        b.setColor(new Color(8,8,12,155));
        b.fillRoundRect(px+4,py+8,pw,ph,28,28);
        b.setPaint(new GradientPaint(0,py,new Color(52,22,18,238),0,py+ph,new Color(22,15,16,244)));
        b.fill(outer);
        b.setStroke(new BasicStroke(3.2f));
        b.setPaint(new GradientPaint(0,py,new Color(255,226,138),0,py+ph,new Color(168,112,34)));
        b.draw(outer);
        b.setStroke(new BasicStroke(1.3f));
        b.setColor(new Color(214,168,78,155));
        b.draw(inner);

        // Decorative brass corner rivets
        int[][] corners={{px+18,py+18},{px+pw-18,py+18},{px+18,py+ph-18},{px+pw-18,py+ph-18}};
        for(int[] c:corners) {
            b.setColor(new Color(92,54,18));
            b.fillOval(c[0]-5,c[1]-5,10,10);
            b.setColor(new Color(250,214,122));
            b.fillOval(c[0]-3,c[1]-3,6,6);
        }

        // Crowning crimson-and-gold star medallion at top center of crest
        b.setColor(new Color(148,26,24));
        b.fillOval(cx-24,py-20,48,40);
        b.setColor(new Color(252,216,112));
        b.setStroke(new BasicStroke(2.2f));
        b.drawOval(cx-24,py-20,48,40);
        java.awt.geom.Path2D.Double star=new java.awt.geom.Path2D.Double();
        for(int k=0;k<10;k++) {
            double a=-Math.PI/2+k*Math.PI/5;
            double r=k%2==0?13:5.5;
            double sx=cx+Math.cos(a)*r,sy=py+Math.sin(a)*r;
            if(k==0) star.moveTo(sx,sy); else star.lineTo(sx,sy);
        }
        star.closePath();
        b.setColor(new Color(255,232,92));
        b.fill(star);

        // 3D extruded shadow + fiery gold "QUẢNG TRỊ"
        Graphics2D shadow=(Graphics2D)b.create();
        shadow.translate(0,5);
        shadow.setColor(new Color(20,8,4,220));
        shadow.fill(mainTitleTop);
        shadow.dispose();
        UiPaint.paintBanner(b,mainTitleTop,new Color(255,168,36,115),new Color(54,20,6),
            new Color(255,252,214),new Color(255,208,52),new Color(208,108,10));

        // Animated light sheen sweeping across "QUẢNG TRỊ"
        Graphics2D sheen=(Graphics2D)b.create();
        sheen.setClip(mainTitleTop);
        int sweepX=px-180+(int)((menuTime*210)%(pw+360));
        sheen.setPaint(new LinearGradientPaint(sweepX-55,py,sweepX+55,py+80,
            new float[]{0f,.5f,1f},
            new Color[]{new Color(255,255,255,0),new Color(255,252,230,150),new Color(255,255,255,0)}));
        sheen.fillRect(sweepX-80,py,160,120);
        sheen.dispose();

        // Ornamental divider & crimson ribbon for "81 NGÀY ĐÊM"
        int ry=196,rw=336,rh=44;
        b.setPaint(new GradientPaint(cx-240,0,new Color(214,168,78,0),cx,0,new Color(248,208,112,210),true));
        b.fillRect(cx-240,183,480,2);
        b.setPaint(new GradientPaint(0,ry,new Color(152,26,24),0,ry+rh,new Color(92,14,14)));
        b.fillRoundRect(cx-rw/2,ry,rw,rh,14,14);
        b.setColor(new Color(244,200,104));
        b.setStroke(new BasicStroke(1.8f));
        b.drawRoundRect(cx-rw/2,ry,rw,rh,14,14);
        UiPaint.paintBanner(b,mainTitleSub,new Color(255,200,64,70),new Color(44,14,8),
            new Color(255,250,224),new Color(255,226,132),new Color(230,174,64));

        b.dispose();
    }

    public void draw(Graphics2D graphics,Game game) {
        syncState(game);
        Graphics2D g=(Graphics2D)graphics.create();
        GameState state=game.getState();
        if(game.getCurrentMap()==null) {
            drawMenuAtmosphere(g);
            if(state==GameState.MAIN_MENU) drawHeroicTitle(g);
        }
        if(game.isConfirming()) {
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
        } else {
            if(state!=GameState.PLAYING) g.setComposite(AlphaComposite.SrcOver.derive(fade(screenAge)));
            switch(state) {
                case LEVEL_SELECT -> {
                    veil(g,VEIL);
                    g.drawImage(difficultyPanel,150,130,null);
                    g.drawImage(titlePlate,420,93,null);
                }
                case CONTRACT_SELECT -> {
                    veil(g,VEIL);
                    contractMenu.draw(g,game);
                    g.drawImage(titlePlate,420,52,null);
                }
                case SETTINGS -> {
                    veil(g,VEIL);
                    g.drawImage(settingsPanel,350,140,null);
                    g.drawImage(settingsTitle,465,110,null);
                    musicSlider.draw(g,focusedSlider==musicSlider);
                    effectsSlider.draw(g,focusedSlider==effectsSlider);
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
                    boolean victory=state==GameState.VICTORY;
                    (victory?UiIcon.MEDAL:UiIcon.FLAG).draw(g,640,316,68,
                        victory?new Color(129,83,28):new Color(120,56,41));
                    UiPaint.centered(g,victory?"Bạn đã bảo vệ căn cứ thành công.":"Căn cứ đã thất thủ.",
                        640,379,MODAL_BODY,INK);
                    if(game.getDifficulty()==Difficulty.CUSTOM) {
                        String riskText="Màn cuối · Risk "+game.getActiveRiskScore()
                            +(victory&&game.isNewRiskRecord()?" (Kỷ lục mới!)":"");
                        UiPaint.centered(g,riskText,640,404,UiPaint.BODY,
                            victory&&game.isNewRiskRecord()?new Color(146,84,22):INK);
                    }
                }
                case PLAYING -> {
                    if(buttons(game).get(0).contains(game.getPointer())) {
                        UiPaint.tooltip(g,"Tạm dừng  ·  Esc",pauseTip);
                    }
                }
                default -> {}
            }
            Shape title=titles.get(state);
            if(title!=null) UiPaint.paintDisplay(g,title);
        }
        for(MenuButton button:buttons(game)) button.draw(g);
        if(state==GameState.LEVEL_SELECT) {
            drawLockedDifficultyHints(g,game);
            drawCustomRiskRecord(g,game);
        }
        g.dispose();
    }

    private static void drawCustomRiskRecord(Graphics2D g,Game game) {
        if(!game.isDifficultyUnlocked(Difficulty.CUSTOM)) return;
        int best=game.getHighestCustomRisk();
        String label=best<0?"Kỷ lục: Chưa vượt":"Kỷ lục: Risk "+best;
        int cx=982;
        g.setColor(new Color(14,22,16,210));
        g.fillRoundRect(cx-86,495,172,30,10,10);
        g.setColor(best>=18?new Color(224,166,78):new Color(128,142,102));
        g.drawRoundRect(cx-86,495,172,30,10,10);
        UiPaint.centered(g,label,cx,515,UiPaint.BODY,best>=0?UiPaint.TEXT:UiPaint.MUTED);
    }

    private static void drawLockedDifficultyHints(Graphics2D g,Game game) {
        Difficulty[] difficulties={Difficulty.NORMAL,Difficulty.HARD,Difficulty.CUSTOM};
        String[] requirements={"Thắng Dễ để mở","Thắng Thường để mở","Thắng Khó để mở"};
        int[] centers={526,754,982};
        for(int i=0;i<difficulties.length;i++) {
            if(game.isDifficultyUnlocked(difficulties[i])) continue;
            g.setColor(new Color(10,17,13,218));
            g.fillRoundRect(centers[i]-96,371,192,50,12,12);
            UiPaint.centered(g,"ĐÃ KHÓA",centers[i],392,UiPaint.BODY,UiPaint.TEXT);
            UiPaint.centered(g,requirements[i],centers[i],411,UiPaint.BODY,UiPaint.MUTED);
        }
    }

    private static float fade(double age) {
        float t=(float)Math.min(1,age/.18);
        return t*t*(3-2*t);
    }

    private static void veil(Graphics2D g,Color color) {
        g.setColor(color);
        g.fillRect(0,0,1280,720);
    }
}
