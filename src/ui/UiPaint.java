package ui;

import java.awt.*;

final class UiPaint {
    static final Color TEXT=new Color(247,230,190);
    static final Color MUTED=new Color(162,177,159);
    static final Color ACCENT=new Color(153,190,135);
    static final Font BODY=new Font(Font.SANS_SERIF,Font.PLAIN,15);
    static final Font LABEL=new Font(Font.SANS_SERIF,Font.BOLD,17);

    private static final Font DISPLAY=loadDisplay();
    private static final Color TOOLTIP_BACKGROUND=new Color(30,36,25,241);
    private static final Color TOOLTIP_EDGE=new Color(163,131,77);
    private UiPaint() {}

    static String seconds(double value) {
        int tenths=(int)Math.round(value*10);
        return tenths/10+","+tenths%10+" s";
    }
    private static Font loadDisplay() {
        String path="/resources/fonts/ui-bold.ttf";
        try {
            try(java.io.InputStream stream=UiPaint.class.getResourceAsStream(path)) {
                if(stream==null) throw new java.io.IOException("Missing "+path);
                return Font.createFont(Font.TRUETYPE_FONT,stream);
            }
        } catch(Exception e) { throw new IllegalStateException("Cannot load UI font",e); }
    }

    static void quality(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
    }

    static void text(Graphics2D g,String text,int x,int y,Font font,Color color) {
        g.setFont(font);g.setColor(color);g.drawString(text,x,y);
    }

    static void display(Graphics2D g,String text,int x,int baseline,int size) {
        paintDisplay(g,displayShape(text,x,baseline,size));
    }
    static Shape displayShape(String text,int x,int baseline,int size) {
        Font font=DISPLAY.deriveFont((float)size).deriveFont(java.awt.geom.AffineTransform.getScaleInstance(.90,1));
        java.awt.font.FontRenderContext context=new java.awt.font.FontRenderContext(null,true,true);
        java.awt.font.TextLayout layout=new java.awt.font.TextLayout(text,font,context);
        return layout.getOutline(java.awt.geom.AffineTransform.getTranslateInstance(x-layout.getAdvance()/2,baseline));
    }
    static void paintDisplay(Graphics2D g,Shape outline) {
        g.setColor(new Color(37,24,12));
        g.setStroke(new BasicStroke(4f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));g.draw(outline);
        g.setColor(new Color(255,233,179));g.fill(outline);
    }

    record Banner(Shape outline,Paint gilding) {
        void draw(Graphics2D g) {
            paintDisplay(g,outline);
            g.setPaint(gilding);
            g.fill(outline);
        }
    }

    static Banner banner(String text,int x,int baseline,int size) {
        Shape outline=displayShape(text,x,baseline,size);
        Rectangle bounds=outline.getBounds();
        return new Banner(outline,new GradientPaint(0,bounds.y,new Color(255,242,197),
            0,bounds.y+bounds.height,new Color(222,169,85)));
    }

    static void centered(Graphics2D g,String text,int x,int y,Font font,Color color) {
        g.setFont(font);g.setColor(color);
        g.drawString(text,x-g.getFontMetrics().stringWidth(text)/2,y);
    }

    static void tooltip(Graphics2D g,String text,Rectangle bounds) {
        g.setColor(TOOLTIP_BACKGROUND);
        g.fillRoundRect(bounds.x,bounds.y,bounds.width,bounds.height,10,10);
        g.setColor(TOOLTIP_EDGE);
        g.drawRoundRect(bounds.x,bounds.y,bounds.width,bounds.height,10,10);
        centered(g,text,bounds.x+bounds.width/2,bounds.y+22,BODY,TEXT);
    }
}
