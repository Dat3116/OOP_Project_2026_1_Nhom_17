package ui;

import entities.TowerType;
import game.BattleConfiguration;
import game.Difficulty;
import java.awt.*;
import java.awt.geom.Point2D;
import java.awt.font.FontRenderContext;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import map.GameMap;

/** Draws the beginner tip card and the quick reference sheet, and reports which button was hit. */
public final class TutorialPanel {
    public enum Click { NONE, PANEL, NEXT, SKIP }

    private static final int CARD_WIDTH=784;
    private static final int SHEET_WIDTH=820,SHEET_HEIGHT=517;
    private static final Color INK=new Color(27,34,27,246);
    private static final Color SHADE=new Color(10,12,9,150);
    private static final Color TIP_SHADE=new Color(10,12,9,115);
    private static final Color LINE=new Color(132,108,64);
    private static final Color WHEAT=new Color(240,204,125);
    private static final Color DIM=new Color(181,188,151);
    private static final Color LIGHT=new Color(248,234,198);
    private static final Color MOSS=new Color(151,180,97);
    private static final Color TILE=new Color(56,68,49);
    private static final Color TILE_OVER=new Color(78,93,57);
    private static final Color BUTTON_TEXT=new Color(48,34,18);
    private static final Font HEAD=UiPaint.LABEL.deriveFont(15f);
    private static final Font COPY=UiPaint.BODY.deriveFont(13f);
    private static final Font SMALL=UiPaint.BODY.deriveFont(12f);
    private static final Font TIP_TITLE=UiPaint.LABEL.deriveFont(30f);
    private static final Font TIP_BUTTON=UiPaint.LABEL.deriveFont(22f);
    private static final Font TIP_COPY=UiPaint.BODY.deriveFont(22f);
    private static final Font TIP_SMALL=UiPaint.BODY.deriveFont(18f);

    private static final String[][] TOWERS={
        {"1  Trung liên","Bắn nhanh, diệt bộ binh. Yếu với Jeep và vô hại với xe tăng."},
        {"2  Cối 82 mm","Nổ lan rộng, sóng xung kích đánh bộ binh. Ưu tiên Jeep. Vòng đỏ là vùng mù."},
        {"3  Pháo 105 mm","Bắn xa, khắc chế xe tăng. Vụ nổ lan hẹp hơn cối."},
        {"4  Radar phòng không","Bắn máy bay với toàn bộ tầm bắn cả ngày lẫn đêm."},
        {"5  Radar trinh sát","Quét "+TowerType.SCOUT_SCAN_DEGREES+"°. Quét lại để gia hạn dấu, nâng cấp để giữ dấu lâu hơn."}
    };
    private static final String[][] ENEMIES={
        {"Bộ binh / Trinh sát","Bộ binh đi theo đường. Trinh sát di chuyển nhanh."},
        {"Tinh nhuệ","Nhiều máu hơn bộ binh thường."},
        {"Xe Jeep","Di chuyển nhanh và tăng áp lực lên các tuyến phòng thủ."},
        {"Xe tăng","Bắn phá công trình. Dùng Pháo 105 mm."},
        {"Máy bay","Thả bom theo đường bay. Dùng Radar phòng không."}
    };
    private static final String[] CONTROLS={
        "Chuột trái vào bệ trống: xây tháp  ·  Chuột trái vào tháp: nâng cấp (U), sửa, bán (X)",
        "Chuột phải vào bệ: bán / hủy xây nhanh  ·  ESC: tạm dừng  ·  H: mở / đóng bảng này"
    };

    private final Rectangle card=new Rectangle();
    private final Rectangle next=new Rectangle();
    private final Rectangle skip=new Rectangle();
    private record TextLayout(String text,Font font,int width) {}
    private final Map<TextLayout,List<String>> wrappedText=new HashMap<>();
    private FontRenderContext textContext;

    public void tip(Graphics2D g,String title,List<String> lines,Point2D pointer) {
        g.setColor(TIP_SHADE);
        g.fillRect(0,0,GameMap.WIDTH,GameMap.HEIGHT);

        int textWidth=CARD_WIDTH-116;
        List<List<String>> wrapped=new ArrayList<>(lines.size());
        int rows=0;
        for(String line:lines) {
            List<String> parts=wrap(g,line,TIP_COPY,textWidth);
            wrapped.add(parts);
            rows+=parts.size();
        }
        int height=122+rows*32+(lines.size()-1)*12+34+84;
        int x=(GameMap.WIDTH-CARD_WIDTH)/2;
        int y=(GameMap.HEIGHT-height)/2;
        card.setBounds(x,y,CARD_WIDTH,height);
        frame(g,card.x,card.y,card.width,card.height,INK);
        g.setColor(WHEAT);
        g.fillRoundRect(card.x+2,card.y+20,7,card.height-40,6,6);

        UiIcon.MEDAL.draw(g,card.x+50,card.y+50,36,WHEAT);
        UiPaint.text(g,"HƯỚNG DẪN TÂN THỦ",card.x+86,card.y+42,TIP_SMALL,DIM);
        UiPaint.text(g,title,card.x+86,card.y+78,TIP_TITLE,LIGHT);

        int lineY=card.y+122;
        for(List<String> parts:wrapped) {
            g.setColor(MOSS);
            g.fillOval(card.x+58,lineY-13,9,9);
            for(String part:parts) {
                UiPaint.text(g,part,card.x+86,lineY,TIP_COPY,LIGHT);
                lineY+=32;
            }
            lineY+=12;
        }
        UiPaint.text(g,"Trận đấu đang tạm dừng trong lúc đọc hướng dẫn.",
            card.x+86,lineY+6,TIP_SMALL,WHEAT);

        next.setBounds(card.x+card.width-224,card.y+card.height-74,190,48);
        skip.setBounds(card.x+78,card.y+card.height-74,230,48);
        boolean overNext=pointer!=null&&next.contains(pointer);
        boolean overSkip=pointer!=null&&skip.contains(pointer);
        g.setColor(overNext?LIGHT:WHEAT);
        g.fillRoundRect(next.x,next.y,next.width,next.height,14,14);
        UiPaint.centered(g,"Đã hiểu",next.x+next.width/2,next.y+32,TIP_BUTTON,BUTTON_TEXT);
        g.setColor(overSkip?TILE_OVER:TILE);
        g.fillRoundRect(skip.x,skip.y,skip.width,skip.height,14,14);
        g.setColor(LINE);
        g.drawRoundRect(skip.x,skip.y,skip.width,skip.height,14,14);
        UiPaint.centered(g,"Tắt hướng dẫn",skip.x+skip.width/2,skip.y+32,TIP_COPY,overSkip?LIGHT:DIM);
        UiPaint.centered(g,"Phím H: tra cứu",(skip.x+skip.width+next.x)/2,next.y+31,TIP_SMALL,DIM);
    }

    public Click tipAt(Point2D pointer) {
        if(pointer==null||!card.contains(pointer)) return Click.NONE;
        if(next.contains(pointer)) return Click.NEXT;
        if(skip.contains(pointer)) return Click.SKIP;
        return Click.PANEL;
    }

    public void reference(Graphics2D g,BattleConfiguration battle) {
        g.setColor(SHADE);
        g.fillRect(0,0,GameMap.WIDTH,GameMap.HEIGHT);
        int x=(GameMap.WIDTH-SHEET_WIDTH)/2,y=(GameMap.HEIGHT-SHEET_HEIGHT)/2;
        frame(g,x,y,SHEET_WIDTH,SHEET_HEIGHT,INK);
        UiPaint.centered(g,"Hướng dẫn nhanh",x+SHEET_WIDTH/2,y+38,UiPaint.LABEL.deriveFont(22f),LIGHT);
        UiPaint.centered(g,"Chặn địch trước khi chúng đi hết đường — mỗi tên lọt qua trừ 1 máu căn cứ. Sống sót qua 8 đợt để thắng.",
            x+SHEET_WIDTH/2,y+62,COPY,DIM);

        int column=(SHEET_WIDTH-60)/2;
        Difficulty difficulty=battle.difficulty();
        boolean easy=difficulty==Difficulty.EASY;
        var towers=battle.availableTowers().stream().map(type->TOWERS[type.ordinal()]).toArray(String[][]::new);
        section(g,"Tháp phòng thủ",towers,x+24,y+96,column);
        section(g,"Kẻ địch",easy?Arrays.copyOf(ENEMIES,3):ENEMIES,x+36+column,y+96,column);
        String mode=switch(difficulty) {
            case EASY -> "Dễ: 1 lối vào, chỉ ban ngày. Trung liên đánh bộ binh, Cối 82 mm chặn cụm địch và Jeep.";
            case NORMAL -> "Thường: 2 lối vào. Ban đêm, tháp mặt đất cần dấu radar để bắn ngoài vùng nhìn gần.";
            case HARD -> "Khó: 3 lối vào. Ưu tiên điểm hội tụ và bố trí radar quét các tuyến có nhiều địch.";
            case CUSTOM -> "Tùy chỉnh: 2 lối vào. Risk "+battle.risk().score()+" · Các điều kiện đã chọn áp dụng cả trận.";
        };
        UiPaint.text(g,mode,x+24,y+354,COPY,LIGHT);
        String detail=easy?"Tháp giữ toàn bộ tầm bắn trong mọi đợt. Không có xe tăng hay máy bay.":
            difficulty==Difficulty.CUSTOM?"Risk có thể đổi máu, sát thương, tốc độ, kháng nổ lan của địch, kinh tế, HP căn cứ và tháp được xây.":
                "Radar phòng không vẫn hoạt động đủ tầm ban đêm. Radar trinh sát đánh dấu địch tạm thời.";
        UiPaint.text(g,detail,x+24,y+375,COPY,DIM);
        UiPaint.text(g,"Các chế độ: Dễ 1 lối · Thường 2 lối · Khó 3 lối · Tùy chỉnh 2 lối và chọn Risk.",
            x+24,y+397,COPY,DIM);

        int footer=y+SHEET_HEIGHT-92;
        g.setColor(LINE);
        g.drawLine(x+24,footer-14,x+SHEET_WIDTH-24,footer-14);
        UiPaint.text(g,"Điều khiển",x+24,footer+4,HEAD,WHEAT);
        for(int i=0;i<CONTROLS.length;i++) UiPaint.text(g,CONTROLS[i],x+24,footer+26+i*19,COPY,LIGHT);
        UiPaint.centered(g,"Bấm chuột, H hoặc ESC để đóng",x+SHEET_WIDTH/2,y+SHEET_HEIGHT-12,SMALL,DIM);
    }

    private void section(Graphics2D g,String heading,String[][] rows,int x,int y,int width) {
        UiPaint.text(g,heading,x,y,HEAD,WHEAT);
        int line=y+26;
        for(String[] row:rows) {
            UiPaint.text(g,row[0],x,line,HEAD,LIGHT);
            line+=18;
            for(String part:wrap(g,row[1],COPY,width)) {
                UiPaint.text(g,part,x+12,line,COPY,DIM);
                line+=17;
            }
            line+=8;
        }
    }

    private List<String> wrap(Graphics2D g,String text,Font font,int width) {
        var context=g.getFontRenderContext();
        if(!context.equals(textContext)) {
            textContext=context;
            wrappedText.clear();
        }
        return wrappedText.computeIfAbsent(new TextLayout(text,font,width),unused->wrapText(g.getFontMetrics(font),text,width));
    }

    private static List<String> wrapText(FontMetrics metrics,String text,int width) {
        List<String> lines=new ArrayList<>();
        StringBuilder current=new StringBuilder();
        for(String word:text.split(" ")) {
            String candidate=current.length()==0?word:current+" "+word;
            if(current.length()>0&&metrics.stringWidth(candidate)>width) {
                lines.add(current.toString());
                current.setLength(0);
                current.append(word);
            } else {
                current.setLength(0);
                current.append(candidate);
            }
        }
        if(current.length()>0) lines.add(current.toString());
        return lines;
    }

    private static void frame(Graphics2D g,int x,int y,int w,int h,Color surface) {
        g.setColor(new Color(18,21,16,145));
        g.fillRoundRect(x+2,y+3,w,h,15,15);
        g.setColor(surface);
        g.fillRoundRect(x,y,w,h,15,15);
        g.setColor(LINE);
        g.drawRoundRect(x,y,w,h,15,15);
    }
}
