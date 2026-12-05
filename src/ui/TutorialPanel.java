package ui;

import java.awt.*;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;
import map.GameMap;

/** Draws the beginner tip card and the quick reference sheet, and reports which button was hit. */
public final class TutorialPanel {
    public enum Click { NONE, PANEL, NEXT, SKIP }

    private static final int CARD_WIDTH=784;
    private static final int SHEET_WIDTH=820,SHEET_HEIGHT=440;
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
    private static final Font TITLE=UiPaint.LABEL.deriveFont(17f);
    private static final Font HEAD=UiPaint.LABEL.deriveFont(15f);
    private static final Font COPY=UiPaint.BODY.deriveFont(13f);
    private static final Font SMALL=UiPaint.BODY.deriveFont(12f);
    private static final Font TIP_TITLE=UiPaint.LABEL.deriveFont(30f);
    private static final Font TIP_BUTTON=UiPaint.LABEL.deriveFont(22f);
    private static final Font TIP_COPY=UiPaint.BODY.deriveFont(22f);
    private static final Font TIP_SMALL=UiPaint.BODY.deriveFont(18f);

    private static final String[][] TOWERS={
        {"1  Trại lính","Chỉ xây sát chiến hào. 4 lính ra hào bắn bộ binh."},
        {"2  Trung liên","Bắn nhanh, diệt bộ binh. Yếu với Jeep, vô hại với xe tăng."},
        {"3  Cối 82 mm","Nổ lan, ưu tiên Jeep. Có vùng mù gần (vòng đỏ)."},
        {"4  Pháo 105 mm","Tầm xa, sát thương lớn. Khắc chế xe tăng và Jeep."},
        {"5  Cao xạ 37 mm","Chỉ bắn máy bay địch trên không."}
    };
    private static final String[][] ENEMIES={
        {"Bộ binh / Trinh sát","Đông, trinh sát chạy nhanh. Bắn lính trong hào."},
        {"Tinh nhuệ","Máu dày hơn bộ binh thường."},
        {"Xe Jeep","Nhanh, bắn liên thanh vào lính trong hào."},
        {"Xe tăng","Rất trâu, bắn phá tháp. Cần Pháo 105 mm."},
        {"Máy bay","Thả bom vào tháp và lính. Cần Cao xạ 37 mm."}
    };
    private static final String[] CONTROLS={
        "Chuột trái vào bệ trống: xây tháp  ·  Chuột trái vào tháp: nâng cấp (U), sửa, bán (X)",
        "Chuột phải vào bệ: bán / hủy xây nhanh  ·  ESC: tạm dừng  ·  H: mở / đóng bảng này"
    };

    private final Rectangle card=new Rectangle();
    private final Rectangle next=new Rectangle();
    private final Rectangle skip=new Rectangle();

    public void tip(Graphics2D g,String title,List<String> lines,boolean holding,Point2D pointer) {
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
        UiPaint.text(g,holding?"Đồng hồ đợt tiếp theo đang tạm dừng.":"Trận đấu đang tạm dừng trong lúc đọc hướng dẫn.",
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

    public void reference(Graphics2D g) {
        g.setColor(SHADE);
        g.fillRect(0,0,GameMap.WIDTH,GameMap.HEIGHT);
        int x=(GameMap.WIDTH-SHEET_WIDTH)/2,y=(GameMap.HEIGHT-SHEET_HEIGHT)/2;
        frame(g,x,y,SHEET_WIDTH,SHEET_HEIGHT,INK);
        UiPaint.centered(g,"Hướng dẫn nhanh",x+SHEET_WIDTH/2,y+38,UiPaint.LABEL.deriveFont(22f),LIGHT);
        UiPaint.centered(g,"Chặn địch trước khi chúng đi hết đường — mỗi tên lọt qua trừ 1 máu căn cứ. Sống sót qua 8 đợt để thắng.",
            x+SHEET_WIDTH/2,y+62,COPY,DIM);

        int column=(SHEET_WIDTH-60)/2;
        section(g,"Tháp phòng thủ",TOWERS,x+24,y+96,column);
        section(g,"Kẻ địch",ENEMIES,x+36+column,y+96,column);

        int footer=y+SHEET_HEIGHT-92;
        g.setColor(LINE);
        g.drawLine(x+24,footer-14,x+SHEET_WIDTH-24,footer-14);
        UiPaint.text(g,"Điều khiển",x+24,footer+4,HEAD,WHEAT);
        for(int i=0;i<CONTROLS.length;i++) UiPaint.text(g,CONTROLS[i],x+24,footer+26+i*19,COPY,LIGHT);
        UiPaint.centered(g,"Bấm chuột, H hoặc ESC để đóng",x+SHEET_WIDTH/2,y+SHEET_HEIGHT-12,SMALL,DIM);
    }

    private static void section(Graphics2D g,String heading,String[][] rows,int x,int y,int width) {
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

    private static List<String> wrap(Graphics2D g,String text,Font font,int width) {
        FontMetrics metrics=g.getFontMetrics(font);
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
