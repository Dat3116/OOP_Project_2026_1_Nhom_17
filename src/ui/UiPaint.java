package ui;

import java.awt.*;
import java.awt.image.BufferedImage;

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
    private static Font loadDisplay() {
        String path="/resources/fonts/ui-bold.ttf";
        try {
            java.io.InputStream resource=UiPaint.class.getResourceAsStream(path);
            try(java.io.InputStream stream=resource!=null?resource:new java.io.FileInputStream("src"+path)) {
                return Font.createFont(Font.TRUETYPE_FONT,stream);
            }
        } catch(Exception e) { throw new IllegalStateException("Cannot load UI font",e); }
    }

    static BufferedImage surface(int width,int height,boolean light) {
        return height>220?PaintedSkin.panel(width,height):PaintedSkin.button(width,height,light);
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

    static void paintBanner(Graphics2D g,Shape outline,Color glow,Color border,Color top,Color mid,Color bottom) {
        Rectangle bounds=outline.getBounds();
        g.setColor(glow);
        g.setStroke(new BasicStroke(8f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        g.draw(outline);
        g.setColor(border);
        g.setStroke(new BasicStroke(4.5f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        g.draw(outline);
        Paint previous=g.getPaint();
        g.setPaint(new LinearGradientPaint(0,bounds.y,0,bounds.y+Math.max(1,bounds.height),
            new float[]{0f,.5f,1f},new Color[]{top,mid,bottom}));
        g.fill(outline);
        g.setPaint(previous);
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
