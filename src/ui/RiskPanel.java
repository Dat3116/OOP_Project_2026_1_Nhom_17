package ui;

import entities.TowerType;
import game.RecordStore;
import game.RiskConfiguration;
import game.RiskConfiguration.Condition;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;

final class RiskPanel {
    private static final Condition[] CONDITIONS=Condition.values();
    private static final String[] TOWERS={"Không cấm","Trung liên","Cối 82 mm","Pháo 105 mm","Radar trinh sát"};
    private static final int FIRST_ROW_Y=164,ROW_HEIGHT=47,CHOICE_X=512,CHOICE_STEP=82,CHOICE_WIDTH=73;
    private static final int BAN_X=175,BAN_Y=534,BAN_STEP=146,BAN_WIDTH=136;
    private static final Color INK=new Color(57,39,24),SUBTLE=new Color(93,67,42),GOLD=new Color(255,218,140);
    private static final Font LABEL=UiPaint.BODY.deriveFont(Font.BOLD,17f);
    private static final Font DETAIL=UiPaint.BODY.deriveFont(14f);
    private static final Font CHOICE=UiPaint.BODY.deriveFont(Font.BOLD,14f);
    private static final Font SMALL=UiPaint.BODY.deriveFont(13f);
    private final BufferedImage frame=PaintedSkin.panel(1080,594);
    private final BufferedImage plate=PaintedSkin.wood(432,64);
    private final BufferedImage option=PaintedSkin.button(CHOICE_WIDTH,30,false);
    private final BufferedImage on=PaintedSkin.button(CHOICE_WIDTH,30,true);
    private final BufferedImage ban=PaintedSkin.button(BAN_WIDTH,34,false);
    private final BufferedImage banOn=PaintedSkin.button(BAN_WIDTH,34,true);
    private final UiPaint.Banner title=UiPaint.banner("THỬ THÁCH TÙY CHỈNH",640,114,28);
    private final Rectangle choice=new Rectangle();
    private RiskConfiguration value=RiskConfiguration.NONE;
    private int focus=-1;

    RiskConfiguration value() { return value; }
    void reset() { value=RiskConfiguration.NONE; }
    void clearFocus() { focus=-1; }

    private int banIndex() {
        return value.bannedTower()==null?0:1+RiskConfiguration.BANNABLE.indexOf(value.bannedTower());
    }

    private void setBan(int index) {
        TowerType type=index==0?null:RiskConfiguration.BANNABLE.get(index-1);
        value=value.banning(type);
    }

    boolean select(Point2D point) {
        if(point==null) return false;
        for(Condition condition:CONDITIONS) {
            int index=condition.ordinal(),y=FIRST_ROW_Y+index*ROW_HEIGHT;
            for(int level=0;level<=condition.maxLevel();level++) {
                choice.setBounds(CHOICE_X+level*CHOICE_STEP,y,CHOICE_WIDTH,30);
                if(choice.contains(point)) {
                    focus=index;
                    value=value.with(condition,level);
                    return true;
                }
            }
        }
        for(int i=0;i<TOWERS.length;i++) {
            choice.setBounds(BAN_X+i*BAN_STEP,BAN_Y,BAN_WIDTH,34);
            if(choice.contains(point)) {
                setBan(i);
                focus=CONDITIONS.length;
                return true;
            }
        }
        return false;
    }

    boolean key(int key) {
        if(key==KeyEvent.VK_R) {
            reset();
            return true;
        }
        if(key==KeyEvent.VK_UP||key==KeyEvent.VK_DOWN) {
            focus=focus<0?0:Math.floorMod(focus+(key==KeyEvent.VK_UP?-1:1),CONDITIONS.length+1);
            return true;
        }
        if(key!=KeyEvent.VK_LEFT&&key!=KeyEvent.VK_RIGHT) return false;
        if(focus<0) focus=0;
        int step=key==KeyEvent.VK_LEFT?-1:1;
        if(focus==CONDITIONS.length) setBan(Math.floorMod(banIndex()+step,TOWERS.length));
        else {
            Condition condition=CONDITIONS[focus];
            value=value.with(condition,Math.floorMod(value.level(condition)+step,condition.maxLevel()+1));
        }
        return true;
    }

    void drawBackdrop(Graphics2D g) {
        g.drawImage(frame,100,66,null);
        g.drawImage(plate,424,75,null);
        title.draw(g);
    }

    void draw(Graphics2D g,Point2D pointer,RecordStore records) {
        for(Condition condition:CONDITIONS) {
            int index=condition.ordinal(),y=FIRST_ROW_Y+index*ROW_HEIGHT;
            UiPaint.text(g,condition.label(),175,y+12,LABEL,INK);
            UiPaint.text(g,condition.description(),175,y+30,DETAIL,SUBTLE);
            for(int level=0;level<=condition.maxLevel();level++) {
                int percent=condition.percent(level);
                String label=level==0?"Tắt":(percent>0?"+":"")+percent+"%";
                drawChoice(g,pointer,CHOICE_X+level*CHOICE_STEP,y,CHOICE_WIDTH,30,label,
                    value.level(condition)==level,focus==index,option,on);
            }
        }
        UiPaint.text(g,"Cấm xây một loại tháp  ·  +2 Risk",175,509,LABEL,INK);
        UiPaint.text(g,"Radar phòng không luôn sẵn sàng để chống máy bay.",550,509,SMALL,SUBTLE);
        for(int i=0;i<TOWERS.length;i++)
            drawChoice(g,pointer,BAN_X+i*BAN_STEP,BAN_Y,BAN_WIDTH,34,TOWERS[i],
                banIndex()==i,focus==CONDITIONS.length,ban,banOn);

        g.setColor(new Color(100,66,35,90));
        g.drawLine(855,164,855,474);
        UiPaint.centered(g,"RISK "+value.score()+" / "+RiskConfiguration.MAX_SCORE,1003,203,
            UiPaint.LABEL.deriveFont(26f),INK);
        UiPaint.centered(g,value.label(),1003,231,LABEL,SUBTLE);
        UiPaint.centered(g,"Thành tích chiến thắng",1003,289,LABEL,INK);
        var entries=records.getCustomVictories();
        if(entries.isEmpty()) UiPaint.centered(g,"Chưa có lượt thắng",1003,320,DETAIL,SUBTLE);
        for(int i=0;i<Math.min(4,entries.size());i++) {
            var run=entries.get(i);
            UiPaint.centered(g,(i+1)+".  Risk "+run.risk().score()+"  ·  "+RecordStore.formatScore(run.score())+" điểm",
                1003,320+i*25,DETAIL,SUBTLE);
        }
        UiPaint.centered(g,"↑ ↓ Chọn dòng  ·  ← → Đổi mức",1003,451,SMALL,SUBTLE);
        UiPaint.centered(g,"R Đặt lại  ·  Enter Vào trận",1003,470,SMALL,SUBTLE);
    }

    private void drawChoice(Graphics2D g,Point2D pointer,int x,int y,int w,int h,String label,
                            boolean selected,boolean focused,BufferedImage off,BufferedImage active) {
        choice.setBounds(x,y,w,h);
        g.drawImage(selected||pointer!=null&&choice.contains(pointer)?active:off,x,y,null);
        if(selected) {
            g.setColor(GOLD);
            g.drawRoundRect(x+2,y+2,w-5,h-5,10,10);
        }
        UiPaint.centered(g,label,x+w/2,y+h/2+5,CHOICE,selected?GOLD:new Color(238,222,175));
        if(selected&&focused) {
            g.setColor(INK);
            g.drawRoundRect(x,y,w-1,h-1,12,12);
        }
    }
}
