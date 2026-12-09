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
    private final BufferedImage settingsTitle=PaintedSkin.wood(350,70);
    private final BufferedImage confirmTitle=PaintedSkin.wood(380,64);
    private final BufferedImage difficultyPanel=PaintedSkin.panel(980,524);
    private final BufferedImage wheelPanelBg=PaintedSkin.panel(980,490);
    private final TreasureWheelPanel wheelPanel=new TreasureWheelPanel();
    private final Rectangle[] commanderCards={
        new Rectangle(180,432,296,82),
        new Rectangle(492,432,296,82),
        new Rectangle(804,432,296,82)
    };
    private final BufferedImage settingsPanel=PaintedSkin.panel(580,446);
    private final BufferedImage pausePanel=PaintedSkin.panel(620,440);
    private final BufferedImage confirmPanel=PaintedSkin.panel(580,300);
    private final VolumeSlider musicSlider,effectsSlider;
    private final AudioSettings audio;
    private final EnumMap<Game.Confirmation,List<MenuButton>> confirmationButtons=new EnumMap<>(Game.Confirmation.class);
    private final MenuButton mute,unmute;
    private List<MenuButton> settingsAudible,settingsMuted;
    private final EnumMap<GameState,Shape> titles=new EnumMap<>(GameState.class);
    private final Shape mainTitleTop=UiPaint.displayShape("CHIẾN HÀO 81",MAIN_CENTER_X,186,60);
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
    private final Rectangle mapLoadStatus=new Rectangle(460,598,360,38);

    public EngineUI(AudioSettings audio) {
        this.audio=audio;
        musicSlider=new VolumeSlider("Nhạc nền",570,266,244,audio,true);
        effectsSlider=new VolumeSlider("Hiệu ứng",570,347,244,audio,false);
        mute=new MenuButton("Tắt tiếng",UiIcon.MUTE,518,408,244,48,()->audio.setMuted(true));
        unmute=new MenuButton("Bật tiếng",UiIcon.SOUND,518,408,244,48,()->audio.setMuted(false));
        titles.put(GameState.LEVEL_SELECT,UiPaint.displayShape("CHỌN ĐỘ KHÓ",640,118,32));
        titles.put(GameState.TREASURE_WHEEL,UiPaint.displayShape("VÒNG QUAY KHO BÁU",640,143,30));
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
                new MenuButton("Bắt đầu",UiIcon.PLAY,MAIN_BUTTON_X,298,MAIN_BUTTON_WIDTH,68,game::showLevelSelect),
                new MenuButton("Kho báu",UiIcon.TREASURE,MAIN_BUTTON_X,382,MAIN_BUTTON_WIDTH,68,game::showTreasureWheel),
                new MenuButton("Cài đặt",UiIcon.SETTINGS,MAIN_BUTTON_X,466,MAIN_BUTTON_WIDTH,68,game::showSettings),
                new MenuButton("Thoát",UiIcon.POWER,MAIN_BUTTON_X,550,MAIN_BUTTON_WIDTH,68,game::exit));
            case LEVEL_SELECT -> List.of(
                new MenuButton("Dễ",null,194,168,208,236,()->game.selectBattle(Difficulty.EASY),true),
                new MenuButton("Thường",null,422,168,208,236,()->game.selectBattle(Difficulty.NORMAL),true),
                new MenuButton("Khó",null,650,168,208,236,()->game.selectBattle(Difficulty.HARD),true),
                new MenuButton("Đấu trường định mệnh",null,878,168,208,236,()->game.selectBattle(Difficulty.CUSTOM),true),
                new MenuButton("Quay lại",UiIcon.BACK,505,534,270,56,game::showMainMenu));
            case TREASURE_WHEEL -> List.of(
                new MenuButton("Quay x1 (1 vé)",UiIcon.TREASURE,670,486,204,54,()->wheelPanel.startSpin(game,1)),
                new MenuButton("Quay x5 (5 vé)",UiIcon.TREASURE,886,486,204,54,()->wheelPanel.startSpin(game,5)),
                new MenuButton("Quay lại",UiIcon.BACK,790,548,180,48,game::showMainMenu));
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
                result.get(i).setEnabled(!game.isLoadingMap()&&game.isDifficultyUnlocked(difficulties[i]));
        }
        if(game.getState()==GameState.TREASURE_WHEEL) {
            int tickets=game.getTreasureVault().getTickets();
            boolean busy=wheelPanel.isSpinning()||wheelPanel.isResultModalOpen();
            result.get(0).setEnabled(!busy&&tickets>=1);
            result.get(1).setEnabled(!busy&&tickets>=5);
            result.get(2).setEnabled(!busy);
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
            if(lastState==GameState.TREASURE_WHEEL) wheelPanel.resetView();
            for(MenuButton button:buttons(game)) button.reset();
        }
    }

    public void update(double seconds,Game game) {
        syncState(game);
        screenAge+=seconds;
        confirmationAge+=seconds;
        menuTime+=seconds;
        if(game.getState()==GameState.TREASURE_WHEEL) wheelPanel.update(seconds,game);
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
        if(game.getState()==GameState.LEVEL_SELECT&&!game.isConfirming()&&pointer!=null) {
            for(Rectangle r:commanderCards) if(r.contains(pointer)) hovered=true;
        }
        if(game.getState()==GameState.TREASURE_WHEEL&&!game.isConfirming()) {
            hovered|=wheelPanel.isHoveringSkinChip(pointer,game);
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
        if(game.getState()==GameState.TREASURE_WHEEL&&wheelPanel.isResultModalOpen()) {
            wheelPanel.clickSkinChip(point,game);
            return true;
        }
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
        if(game.getState()==GameState.LEVEL_SELECT&&point!=null) {
            Commander[] all=Commander.values();
            for(int i=0;i<commanderCards.length&&i<all.length;i++) {
                if(commanderCards[i].contains(point)) {
                    game.setCommander(all[i]);
                    audio.getPlayback().play(Cue.CLICK);
                    return true;
                }
            }
        }
        if(game.getState()==GameState.TREASURE_WHEEL&&wheelPanel.clickSkinChip(point,game)) {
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
        // 1. Pulsing warm golden lantern glows on the stylized Tower Defense fortress
        double[][] lanterns={{348,176},{458,176},{602,256},{508,366},{578,366}};
        for(int i=0;i<lanterns.length;i++) {
            float pulse=(float)(0.75+0.25*Math.sin(menuTime*(4.2+i*.7)+i*1.9));
            float r=26f+5f*pulse;
            float lx=(float)lanterns[i][0],ly=(float)lanterns[i][1];
            fx.setPaint(new RadialGradientPaint(lx,ly,r,
                new float[]{0f,.45f,1f},
                new Color[]{new Color(255,232,126,(int)(165*pulse)),new Color(255,158,48,(int)(72*pulse)),new Color(255,120,24,0)}));
            fx.fillOval((int)(lx-r),(int)(ly-r),(int)(r*2),(int)(r*2));
        }
        // 2. Drifting animated valley mist & sunlit clouds
        for(int i=0;i<5;i++) {
            double speed=15+i*5;
            int mx=(int)((menuTime*speed+i*350)%1760)-400;
            int my=335+i*54+(int)(Math.sin(menuTime*.55+i)*8);
            int mw=440+i*60,mh=52+i*10;
            fx.setPaint(new RadialGradientPaint(mx+mw/2f,my+mh/2f,mw/2f,
                new float[]{0f,1f},new Color[]{new Color(216,232,248,30),new Color(216,232,248,0)}));
            fx.fillOval(mx,my,mw,mh);
        }
        // 3. Animated gliding birds across the sunlit valley sky
        fx.setColor(new Color(44,52,72,175));
        fx.setStroke(new BasicStroke(2.0f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        for(int i=0;i<5;i++) {
            double bx=((menuTime*(34+i*7)+i*260)%1460)-90;
            double by=72+i*24+Math.sin(menuTime*1.8+i)*10;
            double flap=Math.sin(menuTime*7.5+i*1.6)*4.5;
            fx.drawLine((int)bx,(int)by,(int)(bx-8),(int)(by-3+flap));
            fx.drawLine((int)bx,(int)by,(int)(bx+8),(int)(by-3+flap));
        }
        // 4. Sparkling river reflections near the stone arch bridge
        for(int i=0;i<10;i++) {
            double wave=Math.sin(menuTime*2.4+i*1.2);
            int rx=400+(i%4)*58+(int)(wave*10)+(i>5?380:0);
            int ry=(i>5?495+(i-6)*24:635+(i%3)*22);
            int rw=32+(i%3)*14;
            int a=(int)((.18+.14*Math.abs(wave))*255);
            fx.setColor(new Color(214,248,255,a));
            fx.fillRoundRect(rx,ry,rw,3,3,3);
        }
        // 5. Floating warm golden fireflies / enchanted motes
        for(int i=0;i<32;i++) {
            double seed=i*39.3;
            double life=(menuTime*(22+(i%5)*7)+seed*11)%760;
            int ex=(int)((seed*31+Math.sin(menuTime*(.85+(i%3)*.32)+i)*34)%1280);
            if(ex<0) ex+=1280;
            int ey=(int)(740-life);
            float alpha=(float)(Math.sin(Math.min(1,life/760.0)*Math.PI)*(.64+(i%3)*.11));
            int size=2+(i%3);
            fx.setColor(i%3==0?new Color(180,236,255,(int)(alpha*240))
                :new Color(255,228,126,(int)(alpha*255)));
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

        // Stylized animated cartoon title plaque for "TOWER DEFENSE" (no subtitle)
        int pw=588,ph=132,px=cx-pw/2,py=104;
        java.awt.geom.RoundRectangle2D.Double outer=new java.awt.geom.RoundRectangle2D.Double(px,py,pw,ph,28,28);
        java.awt.geom.RoundRectangle2D.Double inner=new java.awt.geom.RoundRectangle2D.Double(px+7,py+7,pw-14,ph-14,22,22);
        b.setColor(new Color(8,12,24,148));
        b.fillRoundRect(px+5,py+9,pw,ph,30,30);
        // Thick cartoon outline
        b.setColor(new Color(34,22,14));
        b.fillRoundRect(px-3,py-3,pw+6,ph+6,30,30);
        // Vibrant sky-to-royal-navy glossy body matching the animated lobby
        b.setPaint(new GradientPaint(0,py,new Color(48,96,158,245),0,py+ph,new Color(22,46,84,250)));
        b.fill(outer);
        // Cartoon top glossy highlight bar
        b.setPaint(new GradientPaint(0,py+4,new Color(255,255,255,78),0,py+ph*0.48f,new Color(255,255,255,0)));
        b.fillRoundRect(px+12,py+5,pw-24,ph/2-6,20,20);
        b.setStroke(new BasicStroke(3.6f));
        b.setPaint(new GradientPaint(0,py,new Color(255,232,136),0,py+ph,new Color(188,124,36)));
        b.draw(outer);
        b.setStroke(new BasicStroke(1.5f));
        b.setColor(new Color(255,238,168,155));
        b.draw(inner);

        // Decorative brass corner rivets
        int[][] corners={{px+18,py+18},{px+pw-18,py+18},{px+18,py+ph-18},{px+pw-18,py+ph-18}};
        for(int[] c:corners) {
            b.setColor(new Color(72,42,16));
            b.fillOval(c[0]-5,c[1]-5,10,10);
            b.setColor(new Color(255,228,128));
            b.fillOval(c[0]-3,c[1]-3,6,6);
        }

        // Crowning stylized golden fortress-shield crest at top center of plaque
        b.setColor(new Color(34,22,14));
        b.fillOval(cx-26,py-24,52,48);
        b.setPaint(new GradientPaint(cx,py-22,new Color(62,124,196),cx,py+22,new Color(28,58,104)));
        b.fillOval(cx-23,py-21,46,42);
        b.setColor(new Color(255,226,118));
        b.setStroke(new BasicStroke(2.6f));
        b.drawOval(cx-23,py-21,46,42);
        UiIcon.SHIELD.draw(b,cx,py,24,new Color(255,232,120));

        // 3D extruded shadow + glossy cartoon gold "TOWER DEFENSE"
        Graphics2D shadow=(Graphics2D)b.create();
        shadow.translate(0,5);
        shadow.setColor(new Color(18,10,6,215));
        shadow.fill(mainTitleTop);
        shadow.dispose();
        UiPaint.paintBanner(b,mainTitleTop,new Color(255,184,48,125),new Color(52,22,8),
            new Color(255,254,224),new Color(255,216,64),new Color(218,118,14));

        // Animated light sheen sweeping across "TOWER DEFENSE"
        Graphics2D sheen=(Graphics2D)b.create();
        sheen.setClip(mainTitleTop);
        int sweepX=px-180+(int)((menuTime*210)%(pw+360));
        sheen.setPaint(new LinearGradientPaint(sweepX-55,py,sweepX+55,py+80,
            new float[]{0f,.5f,1f},
            new Color[]{new Color(255,255,255,0),new Color(255,252,230,155),new Color(255,255,255,0)}));
        sheen.fillRect(sweepX-80,py,160,120);
        sheen.dispose();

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
                    g.drawImage(difficultyPanel,150,100,null);
                    g.drawImage(titlePlate,420,68,null);
                    drawCommanderSelector(g,game);
                }
                case TREASURE_WHEEL -> {
                    veil(g,VEIL);
                    g.drawImage(wheelPanelBg,150,120,null);
                    g.drawImage(titlePlate,420,93,null);
                    wheelPanel.draw(g,game);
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
                    if(victory) {
                        int earned=game.getLastEarnedCups();
                        int best=game.getBestCups(game.getDifficulty());
                        drawTrophy(g,578,308,1.18,earned>=1);
                        drawTrophy(g,640,298,1.34,earned>=2);
                        drawTrophy(g,702,308,1.18,earned>=3);
                        String cupMsg=switch(earned) {
                            case 3 -> "Hoàn hảo! Nguyên máu nhà chính · 3/3 Cúp";
                            case 2 -> "Xuất sắc! Giữ ít nhất 2/3 máu nhà chính · 2/3 Cúp";
                            case 1 -> "Chiến thắng! Giữ ít nhất 1/3 máu nhà chính · 1/3 Cúp";
                            default -> "Chiến thắng sát nút! Giữ >= 1/3 máu để nhận cúp";
                        };
                        UiPaint.centered(g,cupMsg,640,368,MODAL_BODY,INK);
                        UiPaint.centered(g,"Kỷ lục màn này: "+best+"/3 Cúp  ·  Tổng cúp: "+game.getTotalCups()+"/12",
                            640,393,new Font("SansSerif",Font.BOLD,14),new Color(128,76,22));
                    } else {
                        UiIcon.FLAG.draw(g,640,316,68,new Color(120,56,41));
                        UiPaint.centered(g,"Căn cứ đã thất thủ.",640,379,MODAL_BODY,INK);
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
        if(state==GameState.TREASURE_WHEEL&&!game.isConfirming()) {
            wheelPanel.drawResultModal(g,game);
        }
        if(state==GameState.LEVEL_SELECT&&!game.isConfirming()&&screenAge>0) {
            drawLevelSelectTrophies(g,game);
        }
        if(state==GameState.MAIN_MENU&&!game.isConfirming()) {
            int tickets=game.getTreasureVault().getTickets();
            if(tickets>0) {
                int bx=MAIN_BUTTON_X+MAIN_BUTTON_WIDTH-68,by=382+19;
                g.setColor(new Color(172,34,26,238));
                g.fillRoundRect(bx,by,56,28,14,14);
                g.setColor(new Color(255,222,102));
                g.setStroke(new BasicStroke(1.8f));
                g.drawRoundRect(bx,by,56,28,14,14);
                UiPaint.centered(g,tickets+" vé",bx+28,by+19,UiPaint.BODY.deriveFont(Font.BOLD,13f),new Color(255,248,216));
            }
        }
        if(state==GameState.LEVEL_SELECT) {
            // Dedicated Winter badge on Hard difficulty card (x=650, w=208), perched above card title
            int bx=650+46,by=152;
            g.setColor(new Color(22,62,92,238));
            g.fillRoundRect(bx,by,116,22,10,10);
            g.setColor(new Color(162,232,255));
            g.setStroke(new BasicStroke(1.5f));
            g.drawRoundRect(bx,by,116,22,10,10);
            UiPaint.centered(g,"❄ MÙA ĐÔNG",bx+58,by+15,UiPaint.BODY.deriveFont(Font.BOLD,11.5f),new Color(224,248,255));
            drawLockedDifficultyHints(g,game);
            if(game.isLoadingMap()) UiPaint.tooltip(g,"Đang tải chiến trường…",mapLoadStatus);
            else if(game.mapLoadFailed()) UiPaint.tooltip(g,"Không tải được bản đồ. Hãy thử lại.",mapLoadStatus);
        }
        g.dispose();
    }

    private void drawLevelSelectTrophies(Graphics2D g,Game game) {
        Graphics2D tg=(Graphics2D)g.create();
        tg.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        // Total trophies record badge at top-right of Level Select panel
        int bx=952,by=114,bw=148,bh=32;
        tg.setColor(new Color(44,28,16,220));
        tg.fillRoundRect(bx,by,bw,bh,16,16);
        tg.setColor(new Color(246,204,88));
        tg.setStroke(new BasicStroke(2.0f));
        tg.drawRoundRect(bx,by,bw,bh,16,16);
        drawTrophy(tg,bx+22,by+16,0.58,true);
        tg.setFont(new Font("SansSerif",Font.BOLD,14));
        tg.setColor(new Color(255,238,162));
        tg.drawString("Kỷ lục: "+game.getTotalCups()+"/12",bx+38,by+21);

        // Saved 1-3 trophy row on each of the 4 map cards
        Difficulty[] diffs={Difficulty.EASY,Difficulty.NORMAL,Difficulty.HARD,Difficulty.CUSTOM};
        int[] cardXs={194,422,650,878};
        for(int i=0;i<diffs.length;i++) {
            int cups=game.getBestCups(diffs[i]);
            int cx=cardXs[i]+104,cy=330;
            tg.setColor(new Color(32,22,14,195));
            tg.fillRoundRect(cx-52,cy-15,104,30,14,14);
            tg.setColor(cups>0?new Color(242,196,76,220):new Color(140,126,104,135));
            tg.setStroke(new BasicStroke(1.5f));
            tg.drawRoundRect(cx-52,cy-15,104,30,14,14);
            drawTrophy(tg,cx-28,cy+1,0.62,cups>=1);
            drawTrophy(tg,cx,cy-1,0.68,cups>=2);
            drawTrophy(tg,cx+28,cy+1,0.62,cups>=3);
        }
        tg.dispose();
    }

    private static void drawTrophy(Graphics2D graphics,int cx,int cy,double scale,boolean earned) {
        Graphics2D g=(Graphics2D)graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.translate(cx,cy);
        g.scale(scale,scale);
        if(earned) {
            // Soft golden victory glow behind earned trophy
            g.setPaint(new RadialGradientPaint(0,-2,24f,new float[]{0f,1f},
                new Color[]{new Color(255,232,96,135),new Color(255,186,32,0)}));
            g.fillOval(-24,-26,48,48);
        }
        Color outline=earned?new Color(74,40,10):new Color(44,38,32,190);
        Color cupTop=earned?new Color(255,236,112):new Color(118,110,98,165);
        Color cupBot=earned?new Color(216,142,22):new Color(76,70,62,165);
        // Handles
        g.setStroke(new BasicStroke(3.2f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        g.setColor(outline);
        g.drawArc(-17,-13,10,12,90,180);
        g.drawArc(7,-13,10,12,270,180);
        g.setStroke(new BasicStroke(1.8f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        g.setColor(cupTop);
        g.drawArc(-17,-13,10,12,90,180);
        g.drawArc(7,-13,10,12,270,180);
        // Cup chalice body
        Polygon chalice=new Polygon(new int[]{-12,12,9,5,-5,-9},new int[]{-16,-16,-4,4,4,-4},6);
        g.setPaint(new GradientPaint(0,-16,cupTop,0,4,cupBot));
        g.fillPolygon(chalice);
        g.setColor(outline);
        g.setStroke(new BasicStroke(1.8f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        g.drawPolygon(chalice);
        if(earned) {
            // Glossy vertical specular highlight
            g.setColor(new Color(255,254,220,210));
            g.fillRoundRect(-7,-13,3,10,2,2);
        }
        // Stem & pedestal base
        g.setColor(cupBot);
        g.fillRect(-3,4,6,6);
        g.setColor(outline);
        g.drawRect(-3,4,6,6);
        g.setColor(earned?new Color(128,74,26):new Color(58,52,46,185));
        g.fillRoundRect(-10,10,20,6,3,3);
        g.setColor(outline);
        g.drawRoundRect(-10,10,20,6,3,3);
        if(earned) {
            g.setColor(new Color(255,232,126));
            g.fillRect(-5,12,10,2);
        }
        g.dispose();
    }

    private void drawCommanderSelector(Graphics2D g,Game game) {
        UiPaint.centered(g,"CHỌN CHỈ HUY ĐẦU TRẬN (Áp dụng cho mọi bản đồ)",640,424,
            UiPaint.BODY.deriveFont(Font.BOLD,13.5f),new Color(92,58,24));
        Commander active=game.getCommander();
        Commander[] all=Commander.values();
        Point2D pointer=game.getPointer();
        UiIcon[] icons={UiIcon.TREASURE,UiIcon.ARTILLERY,UiIcon.WRENCH};
        for(int i=0;i<all.length;i++) {
            Commander c=all[i];
            Rectangle r=commanderCards[i];
            boolean selected=c==active;
            boolean over=pointer!=null&&r.contains(pointer);
            Color accent=c.getAccent();
            Color top=selected?accent:(over?accent.darker():new Color(62,74,88));
            Color bot=selected?accent.darker().darker():new Color(34,42,54);

            // Cartoon rounded commander card
            g.setColor(new Color(38,24,14));
            g.fillRoundRect(r.x-2,r.y-2,r.width+4,r.height+5,18,18);
            g.setPaint(new GradientPaint(0,r.y,top,0,r.y+r.height,bot));
            g.fillRoundRect(r.x,r.y,r.width,r.height,16,16);
            g.setPaint(new GradientPaint(0,r.y+2,new Color(255,255,255,selected?78:42),
                0,r.y+r.height*0.48f,new Color(255,255,255,0)));
            g.fillRoundRect(r.x+6,r.y+3,r.width-12,r.height/2-4,12,12);
            g.setColor(selected?new Color(255,244,158):(over?new Color(238,224,178):new Color(172,184,198,145)));
            g.setStroke(new BasicStroke(selected?2.6f:1.6f));
            g.drawRoundRect(r.x,r.y,r.width,r.height,16,16);

            // Icon medallion
            g.setColor(new Color(22,30,42,200));
            g.fillOval(r.x+12,r.y+19,44,44);
            g.setColor(selected?new Color(255,232,126):accent);
            g.setStroke(new BasicStroke(1.8f));
            g.drawOval(r.x+12,r.y+19,44,44);
            icons[i].draw(g,r.x+34,r.y+41,24,selected?new Color(255,244,178):new Color(238,242,248));

            // Name & passive perk
            g.setFont(UiPaint.BODY.deriveFont(Font.BOLD,14.5f));
            g.setColor(new Color(255,250,232));
            g.drawString(c.getDisplayName(),r.x+66,r.y+34);
            g.setFont(UiPaint.BODY.deriveFont(Font.PLAIN,12f));
            g.setColor(selected?new Color(255,248,208):new Color(210,224,238));
            g.drawString(c.getPerkSummary(),r.x+66,r.y+54);
            if(selected) {
                g.setFont(UiPaint.BODY.deriveFont(Font.BOLD,11f));
                g.setColor(new Color(255,246,168));
                g.drawString("✓ Đang chọn",r.x+66,r.y+72);
            }
        }
    }

    private static void drawLockedDifficultyHints(Graphics2D g,Game game) {
        Difficulty[] difficulties={Difficulty.EASY,Difficulty.NORMAL,Difficulty.HARD,Difficulty.CUSTOM};
        int[] centers={298,526,754,982};
        for(int i=0;i<difficulties.length;i++) {
            if(game.isDifficultyUnlocked(difficulties[i])) continue;
            String req=difficulties[i]==Difficulty.HARD
                ?"Cần 2 Đá quý ("+game.getTreasureVault().getGems()+"/2)"
                :(difficulties[i]==Difficulty.NORMAL?"Thắng Dễ để mở":"Thắng màn trước để mở");
            g.setColor(new Color(14,24,36,226));
            g.fillRoundRect(centers[i]-94,302,188,54,12,12);
            g.setColor(new Color(142,218,255,195));
            g.setStroke(new BasicStroke(1.6f));
            g.drawRoundRect(centers[i]-94,302,188,54,12,12);
            UiPaint.centered(g,"ĐÃ KHÓA",centers[i],324,UiPaint.BODY.deriveFont(Font.BOLD,14f),new Color(255,232,128));
            UiPaint.centered(g,req,centers[i],345,UiPaint.BODY.deriveFont(Font.BOLD,12.5f),new Color(194,236,255));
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
