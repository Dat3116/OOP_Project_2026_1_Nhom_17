package ui;

import entities.Tower;
import entities.TowerType;
import game.Difficulty;
import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.util.List;
import java.util.function.Function;
import map.GameMap;

/** Renders the HUD and provides hit regions for the currently displayed tower panel. */
public final class BattleHud {
    public enum Action { NONE, CLOSE, UPGRADE, SELL, CANCEL_BUILD, RELOCATE, RECALL, REPAIR }
    public record TroopRow(int hp,int maxHp,int damage,double reinforcement) {}

    private static final TowerType[] TYPES=TowerType.values();
    private static final int PANEL_WIDTH=ReferenceTowerPopup.WIDTH,PANEL_HEIGHT=ReferenceTowerPopup.HEIGHT;
    private static final int ROSTER_WIDTH=ReferenceTowerPopup.ROSTER_WIDTH;
    private static final Color INK=new Color(27,34,27,246);
    private static final Color DARK=new Color(20,26,21,231);
    private static final Color LINE=new Color(132,108,64);
    private static final Color WHEAT=new Color(240,204,125);
    private static final Color DIM=new Color(181,188,151);
    private static final Color LIGHT=new Color(248,234,198);
    private static final Color MOSS=new Color(151,180,97);
    private static final Color RUST=new Color(211,126,88);
    private static final Color TILE=new Color(56,68,49);
    private static final Color TILE_OVER=new Color(78,93,57);
    private static final Color TILE_DISABLED=new Color(42,47,38);
    private static final Color LEATHER=new Color(86,64,41,245);
    private static final Color BRASS=new Color(201,161,92);
    private static final Color DARK_BRASS=new Color(92,70,44);
    private static final Color PAPER_INK=new Color(63,43,26);
    private static final Font TITLE=UiPaint.LABEL.deriveFont(19f);
    private static final Font HEAD=UiPaint.LABEL.deriveFont(17f);
    private static final Font COPY=UiPaint.BODY.deriveFont(13f);
    private static final Font SMALL=UiPaint.BODY.deriveFont(12f);
    private static final Font VALUE=UiPaint.LABEL.deriveFont(20f);
    private final Rectangle panel=new Rectangle(0,0,PANEL_WIDTH,PANEL_HEIGHT);
    private final Rectangle roster=new Rectangle(0,0,ROSTER_WIDTH,ReferenceTowerPopup.ROSTER_HEIGHT);
    private final Rectangle close=new Rectangle(0,0,28,28);
    private final Rectangle left=new Rectangle(0,0,121,65);
    private final Rectangle right=new Rectangle(0,0,150,37);
    private final Rectangle sell=new Rectangle(0,0,121,65);
    private final Rectangle relocate=new Rectangle(0,0,179,32);
    private final Rectangle recall=new Rectangle(0,0,179,32);
    private final Rectangle repair=new Rectangle(0,0,121,65);
    private Action pressed=Action.NONE;
    private long pressedUntil;
    private final java.awt.image.BufferedImage parchment=PaintedSkin.panel(PANEL_WIDTH,PANEL_HEIGHT);
    private final Ellipse2D.Double[] cards={new Ellipse2D.Double(),new Ellipse2D.Double(),
        new Ellipse2D.Double(),new Ellipse2D.Double(),new Ellipse2D.Double()};
    private final Ellipse2D.Double wheelClose=new Ellipse2D.Double(0,0,35,35);
    private final Rectangle caption=new Rectangle(0,0,328,51);
    private int wheelX,wheelY,slotX,slotY;

    public void anchor(Point2D point) {
        anchor(point,false);
    }

    public void anchor(Point2D point,boolean hasRoster) {
        int px=(int)Math.round(point.getX()),py=(int)Math.round(point.getY());
        int gap=55;
        int group=PANEL_WIDTH+(hasRoster?ROSTER_WIDTH+6:0);
        int x=px+group+gap+12<=GameMap.WIDTH?px+gap:px-group-gap;
        int y=Math.max(94,Math.min(GameMap.HEIGHT-PANEL_HEIGHT-35,py-PANEL_HEIGHT/2));
        panel.setLocation(x,y);
        roster.setLocation(x+PANEL_WIDTH+6,y+3);
        close.setBounds(ReferenceTowerPopup.bounds(panel,484,40,74,77));
        left.setBounds(ReferenceTowerPopup.bounds(panel,62,322,148,123));
        repair.setBounds(ReferenceTowerPopup.bounds(panel,222,322,144,123));
        sell.setBounds(ReferenceTowerPopup.bounds(panel,379,322,147,123));
        relocate.setBounds(ReferenceTowerPopup.bounds(panel,303,243,94,64));
        recall.setBounds(ReferenceTowerPopup.bounds(panel,422,243,94,64));
        right.setLocation(x+(PANEL_WIDTH-right.width)/2,y+PANEL_HEIGHT-67);
        slotX=px;
        slotY=py;
        int center=px<960?px+172:px-172;
        wheelX=Math.max(206,Math.min(GameMap.WIDTH-206,center));
        wheelY=Math.max(210,Math.min(GameMap.HEIGHT-192,py-13));
        caption.setLocation(wheelX-164,wheelY+136);
        wheelClose.setFrame(wheelX-17.5,wheelY-17.5,35,35);
        int[] cx={-82,82,-96,96,0};
        int[] cy={-74,-74,24,24,92};
        for(int i=0;i<cards.length;i++) {
            cards[i].setFrame(wheelX+cx[i]-33,wheelY+cy[i]-33,66,66);
        }
    }

    public boolean contains(Point2D pointer,boolean choosing) {
        if(pointer==null) return false;
        return choosing?wheelClose.contains(pointer)||caption.contains(pointer)||towerAt(pointer)!=null
            :panel.contains(pointer);
    }

    public TowerType towerAt(Point2D pointer) {
        if(pointer==null) return null;
        for(int i=0;i<cards.length;i++) {
            Ellipse2D card=cards[i];
            double dx=pointer.getX()-card.getCenterX(),dy=pointer.getY()-card.getCenterY();
            if(card.contains(pointer)||Math.abs(dx)<=46&&dy>=-52&&dy<=38) return TYPES[i];
        }
        return null;
    }

    public Action actionAt(Point2D pointer,Tower tower,boolean constructing) {
        if(pointer==null) return Action.NONE;
        if(tower==null&&!constructing) return wheelClose.contains(pointer)?Action.CLOSE:Action.NONE;
        if(close.contains(pointer)) return Action.CLOSE;
        if(tower!=null&&tower.getType().isBarracks()&&relocate.contains(pointer)) return Action.RELOCATE;
        if(tower!=null&&tower.getType().isBarracks()&&recall.contains(pointer)) return Action.RECALL;
        if(tower!=null&&left.contains(pointer)) return Action.UPGRADE;
        if(tower!=null&&sell.contains(pointer)) return Action.SELL;
        if(tower!=null&&repair.contains(pointer)) return Action.REPAIR;
        if(constructing&&right.contains(pointer)) return Action.CANCEL_BUILD;
        return Action.NONE;
    }

    public void press(Action action) {
        pressed=action;
        pressedUntil=System.nanoTime()+150_000_000;
    }

    public void status(Graphics2D g,int gold,int hp,int maxHp,int wave,int total,Difficulty difficulty,
                       int spawned,int goal,int active,int kills,boolean night) {
        frame(g,18,17,888,62,DARK);
        g.setColor(WHEAT);
        g.fillOval(31,39,18,18);
        g.setColor(new Color(134,93,46));
        g.drawOval(34,42,12,12);
        text(g,"Vàng",58,39,SMALL,DIM);
        text(g,Integer.toString(gold),58,61,VALUE,WHEAT);
        separator(g,144);

        text(g,"Căn cứ",161,39,SMALL,DIM);
        text(g,hp+"/"+maxHp,244,39,COPY,LIGHT);
        bar(g,161,50,124,10,hp/(double)maxHp,hp*3<=maxHp?RUST:MOSS);
        separator(g,303);

        text(g,"Đợt "+wave+" / "+total,320,39,HEAD,LIGHT);
        String mode=switch(difficulty) { case EASY -> "Dễ"; case NORMAL -> "Thường"; case HARD -> "Khó"; };
        text(g,mode,435,39,COPY,DIM);
        bar(g,320,50,109,8,spawned/(double)goal,WHEAT);
        text(g,spawned+" / "+goal,437,58,SMALL,DIM);
        separator(g,505);

        statistic(g,"Trên đường",active,525);
        statistic(g,"Đã hạ",kills,655);
        separator(g,746);

        if(night) {
            g.setColor(new Color(164,198,255));
            g.fillOval(766,38,16,16);
            g.setColor(DARK);
            g.fillOval(772,36,14,14);
            text(g,"Ban đêm",790,51,HEAD,new Color(178,208,255));
        } else {
            g.setColor(WHEAT);
            g.fillOval(766,38,16,16);
            text(g,"Ban ngày",790,51,HEAD,WHEAT);
        }
    }

    public void waveNotice(Graphics2D g,String heading,String detail,double progress,boolean urgent) {
        int x=455,y=92,w=370,h=66;
        frame(g,x,y,w,h,INK);
        g.setColor(urgent?RUST:WHEAT);
        g.fillRoundRect(x+1,y+12,4,h-24,4,4);
        UiIcon.FLAG.draw(g,x+29,y+31,22,urgent?RUST:WHEAT);
        text(g,heading,x+51,y+26,HEAD,LIGHT);
        text(g,detail,x+51,y+46,COPY,DIM);
        bar(g,x+51,y+53,w-69,4,progress,urgent?RUST:WHEAT);
    }

    public void message(Graphics2D g,String value) {
        if(value.isEmpty()) return;
        g.setFont(COPY);
        int width=Math.min(720,g.getFontMetrics().stringWidth(value)+29);
        frame(g,18,670,width,34,DARK);
        text(g,value,32,692,COPY,LIGHT);
    }

    public void buildMenu(Graphics2D g,Point2D pointer,Function<TowerType,String> problem,
                          Function<TowerType,String> quota,String capacity) {
        TowerType hovered=towerAt(pointer);
        String detail=capacity.isEmpty()?"Chọn bằng chuột hoặc phím 1–5.":capacity;
        String heading="Xây công trình";
        g.setStroke(new BasicStroke(2f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND,10,new float[]{3,5},0));
        g.setColor(BRASS);
        int fromX=slotX+(int)(Math.signum(wheelX-slotX)*34);
        g.drawLine(fromX,slotY,wheelX,wheelY);
        g.setStroke(new BasicStroke(1f));
        g.setColor(new Color(36,31,22,215));
        g.fillOval(wheelX-122,wheelY-92,244,184);
        g.setColor(DARK_BRASS);
        g.drawOval(wheelX-122,wheelY-92,244,184);
        for(int i=0;i<cards.length;i++) {
            TowerType type=TYPES[i];
            var b=cards[i];
            int x=(int)b.getCenterX(),y=(int)b.getCenterY();
            String reason=problem.apply(type);
            boolean hot=hovered==type;
            disc(g,x,y,33,hot,reason==null);
            BattlefieldArt.portrait(g,type,x,y+9);
            if(reason!=null) {
                g.setColor(new Color(25,27,22,104));
                g.fillOval(x-28,y-28,56,56);
            }
            String label=type.getDisplayName();
            g.setFont(SMALL);
            int labelW=Math.max(66,g.getFontMetrics().stringWidth(label)+14);
            int labelY=y-51;
            g.setColor(hot?new Color(62,52,32,245):DARK);
            g.fillRoundRect(x-labelW/2,labelY,labelW,17,10,10);
            g.setColor(hot?WHEAT:LINE);
            g.drawRoundRect(x-labelW/2,labelY,labelW,17,10,10);
            UiPaint.centered(g,label,x,labelY+13,SMALL,reason==null?(hot?WHEAT:LIGHT):DIM);
            g.setColor(LEATHER);
            g.fillRoundRect(x-24,y+20,48,18,13,13);
            g.setColor(hot?WHEAT:DARK_BRASS);
            g.drawRoundRect(x-24,y+20,48,18,13,13);
            g.setColor(reason==null?WHEAT:RUST);
            g.fillOval(x+12,y+25,6,6);
            UiPaint.centered(g,Integer.toString(type.getCost()),x-4,y+33,SMALL,reason==null?WHEAT:RUST);
            disc(g,x-24,y-23,10,false,true);
            UiPaint.centered(g,Integer.toString(i+1),x-24,y-19,SMALL,LIGHT);
            if(hovered==type) {
                String limit=quota.apply(type);
                heading=type.getDisplayName()+(limit.isEmpty()?"":"  ·  "+limit);
                if(reason!=null) detail=reason;
                else if(type.isBarracks()) detail="4 lính xuống hào  ·  Xây "+type.getBuildSeconds()+" giây";
                else if(type.targetsAir()) detail="Phòng không bắn máy bay  ·  Tầm "+(int)type.getRange();
                else detail="Sát thương "+type.getDamage()+"  ·  Tầm "+(int)type.getRange()+"  ·  Xây "+type.getBuildSeconds()+" giây";
            }
        }
        disc(g,wheelX,wheelY,17,pointer!=null&&wheelClose.contains(pointer),true);
        UiIcon.CLOSE.draw(g,wheelX,wheelY,18,LIGHT);
        g.setColor(LEATHER);
        g.fillRoundRect(caption.x,caption.y,caption.width,caption.height,24,24);
        g.setColor(BRASS);
        g.drawRoundRect(caption.x,caption.y,caption.width,caption.height,24,24);
        UiPaint.centered(g,heading,wheelX,caption.y+21,HEAD,LIGHT);
        UiPaint.centered(g,detail,wheelX,caption.y+39,SMALL,WHEAT);
    }

    private static void disc(Graphics2D g,int x,int y,int r,boolean hot,boolean enabled) {
        Color face=enabled?(hot?TILE_OVER:TILE):TILE_DISABLED;
        g.setColor(new Color(26,25,18,204));
        g.fillOval(x-r-2,y-r+1,2*r+4,2*r+4);
        g.setPaint(new GradientPaint(0,y-r,face.brighter(),0,y+r,face.darker()));
        g.fillOval(x-r,y-r,2*r,2*r);
        g.setColor(hot?WHEAT:BRASS);
        g.drawOval(x-r,y-r,2*r,2*r);
        g.setColor(DARK_BRASS);
        g.drawOval(x-r+3,y-r+3,2*r-6,2*r-6);
    }

    public void trenchOrder(Graphics2D g) {
        int x=410,y=635,w=460,h=45;
        frame(g,x,y,w,h,LEATHER);
        UiPaint.centered(g,"Bấm đoạn hào có đánh dấu để điều quân  ·  Esc để hủy",640,y+28,COPY,LIGHT);
    }

    public void barracksMenu(Graphics2D g,Tower tower,Point2D pointer,int gold,boolean canMove,
                             boolean canRecall,int alive,List<TroopRow> troops) {
        ReferenceTowerPopup.draw(g,panel,tower);
        ReferenceTowerPopup.troops(g,panel,tower,alive,troops.size());
        buttonState(g,relocate,pointer,Action.RELOCATE,canMove,"Chọn hào");
        buttonState(g,recall,pointer,Action.RECALL,canRecall,"Thu quân");
        towerActions(g,tower,pointer,gold);
        drawRoster(g,troops);
    }

    public boolean rosterContains(Point2D point) { return point!=null&&roster.contains(point); }

    private void drawRoster(Graphics2D g,List<TroopRow> troops) {
        int x=roster.x,y=roster.y;
        ReferenceTowerPopup.roster(g,roster);
        if(!troops.isEmpty()) {
            TroopRow soldier=troops.get(0);
            ReferenceTowerPopup.value(g,Integer.toString(soldier.maxHp()),x+155,y+73);
            ReferenceTowerPopup.value(g,Integer.toString(soldier.damage()),x+155,y+101);
        }
        for(int i=0;i<troops.size();i++) {
            TroopRow row=troops.get(i);
            boolean alive=row.hp()>0;
            double fill=alive?row.hp()/(double)row.maxHp():row.reinforcement();
            rosterBar(g,x+67,y+134+i*31,113,11,fill,!alive);
        }
    }

    private static void rosterBar(Graphics2D g,int x,int y,int width,int height,double value,boolean reinforcement) {
        g.setColor(new Color(21,23,12));
        g.fillRoundRect(x,y,width,height,height,height);
        int fill=(int)Math.round((width-4)*Math.max(0,Math.min(1,value)));
        if(fill<=0) return;
        Color light=reinforcement?new Color(246,210,125):new Color(174,227,81);
        Color dark=reinforcement?new Color(155,111,48):new Color(82,143,31);
        g.setPaint(new GradientPaint(0,y+1,light,0,y+height-1,dark));
        int inset=height>5?2:1;
        g.fillRoundRect(x+2,y+inset,fill,height-2*inset,height,height);
    }

    public void towerMenu(Graphics2D g,Tower tower,Point2D pointer,int gold) {
        ReferenceTowerPopup.draw(g,panel,tower);
        ReferenceTowerPopup.stats(g,panel,tower);
        towerActions(g,tower,pointer,gold);
    }

    private void towerActions(Graphics2D g,Tower tower,Point2D pointer,int gold) {
        int upgrade=tower.getUpgradeCost(),cost=tower.getRepairCost();
        boolean max=tower.isMaxLevel();
        buttonState(g,left,pointer,Action.UPGRADE,!max&&gold>=upgrade,max?"Cấp tối đa":"Nâng cấp");
        buttonState(g,repair,pointer,Action.REPAIR,cost>0&&gold>=cost,cost==0?"Độ bền đầy":"Sửa tháp");
        buttonState(g,sell,pointer,Action.SELL,true,"Bán");
        ReferenceTowerPopup.price(g,panel,max?"—":Integer.toString(upgrade),0);
        ReferenceTowerPopup.price(g,panel,Integer.toString(cost),1);
        ReferenceTowerPopup.price(g,panel,Integer.toString(tower.getSellValue()),2);
    }

    private void buttonState(Graphics2D g,Rectangle bounds,Point2D pointer,Action action,boolean enabled,String tooltip) {
        boolean down=pressed==action&&System.nanoTime()<pressedUntil;
        ReferenceTowerPopup.response(g,bounds,pointer,enabled,down);
        if(pointer!=null&&bounds.contains(pointer)) {
            UiPaint.centered(g,tooltip,(int)bounds.getCenterX(),bounds.y-5,SMALL,PAPER_INK);
        }
    }
    public void constructionMenu(Graphics2D g,Tower tower,double remaining,double total,Point2D pointer) {
        panelHeading(g,"Đang xây "+tower.getType().getDisplayName(),pointer);
        BattlefieldArt.portrait(g,tower.getType(),panel.x+57,panel.y+101);
        text(g,"Còn "+(int)Math.ceil(remaining)+" giây",panel.x+108,panel.y+85,HEAD,PAPER_INK);
        bar(g,panel.x+108,panel.y+98,panel.width-145,10,1-remaining/total,WHEAT);
        text(g,"Hoàn "+tower.getType().getCost()+" vàng khi hủy xây.",panel.x+38,panel.y+156,COPY,PAPER_INK);
        action(g,right,pointer,"Hủy xây",true,true);
    }

    private void panelHeading(Graphics2D g,String title,Point2D pointer) {
        g.drawImage(parchment,panel.x,panel.y,null);
        int x=panel.x+19,y=panel.y+15;
        Path2D banner=new Path2D.Double();
        int tail=PANEL_WIDTH-57;
        banner.moveTo(x,y);banner.lineTo(x+tail-18,y+1);banner.lineTo(x+tail,y+12);
        banner.lineTo(x+tail-16,y+22);banner.lineTo(x+tail,y+38);
        banner.lineTo(x+15,y+43);banner.lineTo(x,y+37);banner.closePath();
        g.setPaint(new GradientPaint(0,y,new Color(153,66,42),0,y+43,new Color(87,43,29)));
        g.fill(banner);
        g.setColor(DARK_BRASS);g.draw(banner);
        text(g,"★",x+9,y+29,TITLE,WHEAT);
        Font heading=TITLE;
        while(g.getFontMetrics(heading).stringWidth(title)>tail-39&&heading.getSize()>12) {
            heading=heading.deriveFont(heading.getSize2D()-1);
        }
        text(g,title,x+31,y+29,heading,LIGHT);
        disc(g,(int)close.getCenterX(),(int)close.getCenterY(),13,pointer!=null&&close.contains(pointer),true);
        UiIcon.CLOSE.draw(g,close.getCenterX(),close.getCenterY(),17,DIM);
    }

    private static void statistic(Graphics2D g,String title,int count,int x) {
        text(g,title,x,39,SMALL,DIM);
        text(g,Integer.toString(count),x,61,VALUE,LIGHT);
    }

    private static void separator(Graphics2D g,int x) {
        g.setColor(LINE);
        g.drawLine(x,29,x,67);
    }

    private static void action(Graphics2D g,Rectangle bounds,Point2D pointer,String label,boolean enabled,boolean warn) {
        int x=bounds.x,y=bounds.y,w=bounds.width,h=bounds.height;
        boolean over=enabled&&pointer!=null&&bounds.contains(pointer);
        Color color=enabled?(warn?LEATHER:over?TILE_OVER:TILE):TILE_DISABLED;
        g.setPaint(new GradientPaint(0,y,color.brighter(),0,y+h,color.darker()));
        g.fillRoundRect(x,y,w,h,h,h);
        g.setColor(over?WHEAT:LINE);
        g.drawRoundRect(x,y,w,h,h,h);
        g.setColor(BRASS);
        g.drawRoundRect(x+2,y+2,w-4,h-4,h-4,h-4);
        UiPaint.centered(g,label,bounds.x+bounds.width/2,bounds.y+bounds.height/2+5,HEAD,
            enabled?(warn?RUST:LIGHT):DIM);
    }

    private static void bar(Graphics2D g,int x,int y,int w,int h,double progress,Color tone) {
        g.setColor(DARK);
        g.fillRoundRect(x,y,w,h,h,h);
        g.setColor(tone);
        g.fillRoundRect(x,y,(int)Math.round(w*Math.max(0,Math.min(1,progress))),h,h,h);
        g.setColor(LINE);
        g.drawRoundRect(x,y,w,h,h,h);
    }

    private static void frame(Graphics2D g,int x,int y,int w,int h,Color surface) {
        g.setColor(new Color(18,21,16,145));
        g.fillRoundRect(x+2,y+3,w,h,15,15);
        g.setColor(surface);
        g.fillRoundRect(x,y,w,h,15,15);
        g.setColor(LINE);
        g.drawRoundRect(x,y,w,h,15,15);
    }

    private static void text(Graphics2D g,String value,int x,int y,Font font,Color color) {
        UiPaint.text(g,value,x,y,font,color);
    }
}
