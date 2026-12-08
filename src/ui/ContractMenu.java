package ui;

import game.Game;
import game.Risk;
import java.awt.*;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class ContractMenu {
    private static final int PANEL_X=110,PANEL_Y=88,PANEL_W=1060,PANEL_H=560;
    private static final int COL_W=472,ROW_H=58,ROW_GAP=10;
    private static final int BTN_W=42,BTN_H=34,BTN_GAP=6;
    private static final Color CARD_BG=new Color(22,28,22,215);
    private static final Color CARD_ACTIVE=new Color(44,36,24,232);
    private static final Color CARD_EDGE=new Color(108,95,64);
    private static final Color CARD_EDGE_ACTIVE=new Color(214,173,94);
    private static final Color RISK_1=new Color(88,128,79);
    private static final Color RISK_2=new Color(184,132,56);
    private static final Color RISK_3=new Color(168,66,52);
    private static final Color IDLE_BTN=new Color(38,44,36);
    private static final Font GROUP_FONT=new Font(Font.SANS_SERIF,Font.BOLD,15);
    private static final Font SUB_FONT=new Font(Font.SANS_SERIF,Font.PLAIN,12);
    private static final Font TIER_FONT=new Font(Font.SANS_SERIF,Font.BOLD,14);

    private record TierChip(Risk risk,Rectangle bounds) {}

    private final BufferedImage panel=PaintedSkin.panel(PANEL_W,PANEL_H);
    private final Map<Risk.Group,List<Risk>> grouped=new EnumMap<>(Risk.Group.class);
    private final List<TierChip> chips=new ArrayList<>();
    private final Rectangle resetBounds=new Rectangle(PANEL_X+PANEL_W-162,126,124,34);
    private Risk hoveredRisk;
    private boolean resetHovered;

    ContractMenu() {
        for(Risk.Group group:Risk.Group.values()) grouped.put(group,new ArrayList<>());
        for(Risk risk:Risk.values()) grouped.get(risk.getGroup()).add(risk);
        Risk.Group[] groups=Risk.Group.values();
        for(int i=0;i<groups.length;i++) {
            int col=i/5,row=i%5;
            int cardX=col==0?148:660;
            int cardY=176+row*(ROW_H+ROW_GAP);
            List<Risk> tiers=grouped.get(groups[i]);
            int rightEdge=cardX+COL_W-14;
            int btnY=cardY+(ROW_H-BTN_H)/2;
            for(int t=tiers.size()-1;t>=0;t--) {
                int bx=rightEdge-(tiers.size()-t)*BTN_W-(tiers.size()-1-t)*BTN_GAP;
                chips.add(new TierChip(tiers.get(t),new Rectangle(bx,btnY,BTN_W,BTN_H)));
            }
        }
    }

    boolean updateHover(Point2D point) {
        hoveredRisk=null;
        resetHovered=point!=null&&resetBounds.contains(point);
        if(point!=null) {
            for(TierChip chip:chips) {
                if(chip.bounds().contains(point)) {
                    hoveredRisk=chip.risk();
                    break;
                }
            }
        }
        return hoveredRisk!=null||resetHovered;
    }

    boolean click(Game game,Point2D point) {
        if(point==null) return false;
        if(resetBounds.contains(point)) {
            if(game.getSelectedRiskScore()>0) {
                game.clearRisks();
                return true;
            }
            return false;
        }
        for(TierChip chip:chips) {
            if(chip.bounds().contains(point)) {
                game.toggleRisk(chip.risk());
                return true;
            }
        }
        return false;
    }

    void draw(Graphics2D g,Game game) {
        g.drawImage(panel,PANEL_X,PANEL_Y,null);
        Set<Risk> selected=game.getSelectedRisks();
        int total=game.getSelectedRiskScore();
        int best=game.getHighestCustomRisk();

        drawHeader(g,total,best,selected.isEmpty());
        drawCards(g,selected);
        drawFooter(g);
    }

    private void drawHeader(Graphics2D g,int total,int best,boolean empty) {
        UiPaint.text(g,"Tổng Risk:",155,155,UiPaint.LABEL,UiPaint.MUTED);
        Color scoreColor=total>=18?new Color(242,126,92):UiPaint.TEXT;
        UiPaint.text(g,Integer.toString(total),248,155,new Font(Font.SANS_SERIF,Font.BOLD,22),scoreColor);

        UiPaint.text(g,"Kỷ lục Màn cuối:",335,155,UiPaint.LABEL,UiPaint.MUTED);
        String bestText=best<0?"Chưa vượt":"Risk "+best;
        UiPaint.text(g,bestText,482,155,new Font(Font.SANS_SERIF,Font.BOLD,18),
            best>=18?new Color(242,194,96):UiPaint.ACCENT);

        g.setColor(empty?new Color(38,42,36,150):(resetHovered?new Color(122,62,48):new Color(88,48,38)));
        g.fillRoundRect(resetBounds.x,resetBounds.y,resetBounds.width,resetBounds.height,10,10);
        g.setColor(empty?new Color(88,88,78):new Color(204,160,96));
        g.drawRoundRect(resetBounds.x,resetBounds.y,resetBounds.width,resetBounds.height,10,10);
        UiPaint.centered(g,"Xóa hết",(int)resetBounds.getCenterX(),resetBounds.y+22,UiPaint.BODY,
            empty?UiPaint.MUTED:UiPaint.TEXT);
    }

    private void drawCards(Graphics2D g,Set<Risk> selected) {
        Risk.Group[] groups=Risk.Group.values();
        for(int i=0;i<groups.length;i++) {
            Risk.Group group=groups[i];
            int col=i/5,row=i%5;
            int x=col==0?148:660;
            int y=176+row*(ROW_H+ROW_GAP);
            Risk active=Risk.selectedInGroup(selected,group);

            g.setColor(active!=null?CARD_ACTIVE:CARD_BG);
            g.fillRoundRect(x,y,COL_W,ROW_H,12,12);
            g.setColor(active!=null?CARD_EDGE_ACTIVE:CARD_EDGE);
            g.drawRoundRect(x,y,COL_W,ROW_H,12,12);

            UiPaint.text(g,group.getDisplayName(),x+14,y+24,GROUP_FONT,
                active!=null?UiPaint.TEXT:new Color(220,214,195));
            String sub=active!=null?active.getDescription():"Chưa kích hoạt";
            UiPaint.text(g,sub,x+14,y+44,SUB_FONT,active!=null?UiPaint.ACCENT:UiPaint.MUTED);
        }

        for(TierChip chip:chips) {
            Risk r=chip.risk();
            Rectangle b=chip.bounds();
            boolean isSelected=selected.contains(r);
            boolean isHot=hoveredRisk==r;
            Color fill=isSelected?tierColor(r.getPoints()):(isHot?new Color(64,72,58):IDLE_BTN);
            g.setColor(fill);
            g.fillRoundRect(b.x,b.y,b.width,b.height,8,8);
            g.setColor(isSelected||isHot?new Color(245,212,135):new Color(102,96,72));
            g.drawRoundRect(b.x,b.y,b.width,b.height,8,8);
            UiPaint.centered(g,r.getTierLabel(),(int)b.getCenterX(),b.y+22,TIER_FONT,
                isSelected?Color.WHITE:UiPaint.TEXT);
        }
    }

    private void drawFooter(Graphics2D g) {
        int fx=148,fy=524,fw=984,fh=36;
        g.setColor(new Color(18,22,18,225));
        g.fillRoundRect(fx,fy,fw,fh,10,10);
        g.setColor(new Color(110,98,68));
        g.drawRoundRect(fx,fy,fw,fh,10,10);
        String msg=hoveredRisk!=null
            ?hoveredRisk.getTitle()+" (+"+hoveredRisk.getPoints()+" Risk): "+hoveredRisk.getDescription()
            :"Chọn rủi ro để tăng thử thách cho Màn cuối. Mỗi nhóm chỉ chọn tối đa 1 cấp.";
        UiPaint.centered(g,msg,640,fy+23,UiPaint.BODY,hoveredRisk!=null?UiPaint.TEXT:UiPaint.MUTED);
    }

    private static Color tierColor(int points) {
        return switch(points) {
            case 1 -> RISK_1;
            case 2 -> RISK_2;
            default -> RISK_3;
        };
    }
}
