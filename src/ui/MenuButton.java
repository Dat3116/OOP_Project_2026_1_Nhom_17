package ui;

import java.awt.*;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;

final class MenuButton {
    private final Rectangle bounds;
    private final Runnable action;
    private final String label;
    private final UiIcon icon;
    private final boolean card;
    private final BufferedImage normalImage,hoverImage,disabledImage;
    private final Shape labelShape;
    private double hover;
    private boolean held,enabled=true;

    MenuButton(String label,UiIcon icon,int x,int y,int width,int height,Runnable action) {
        this(label,icon,x,y,width,height,action,false);
    }

    MenuButton(String label,UiIcon icon,int x,int y,int width,int height,Runnable action,boolean card) {
        bounds=new Rectangle(x,y,width,height);
        this.label=label;this.icon=icon;this.card=card;this.action=action;
        normalImage=PaintedSkin.face(label,width,height,card,false);
        hoverImage=PaintedSkin.face(label,width,height,card,true);
        disabledImage=new java.awt.image.ColorConvertOp(java.awt.color.ColorSpace.getInstance(java.awt.color.ColorSpace.CS_GRAY),null).filter(normalImage,null);
        int size=card?24:bounds.width>300?30:bounds.width>250?24:19;
        labelShape=label.isEmpty()?null:UiPaint.displayShape(label.toUpperCase(java.util.Locale.ROOT),
            bounds.width/2+(card||icon==null?0:12),card?44:bounds.height/2+8,size);
    }

    boolean contains(Point2D point) { return point!=null&&bounds.contains(point); }
    boolean isEnabled() { return enabled; }
    void setEnabled(boolean value) { enabled=value; }
    void setHeld(boolean value) { held=value&&enabled; }
    void reset() { held=false;hover=0; }
    void activate() { if(enabled) action.run(); }

    void update(double seconds,boolean over) {
        double target=over&&enabled?1:0;
        hover+=(target-hover)*(1-Math.exp(-16*seconds));
        if(Math.abs(target-hover)<0.001) hover=target;
    }

    void draw(Graphics2D graphics) {
        Graphics2D g=(Graphics2D)graphics.create();
        g.translate(bounds.x,bounds.y+(held?2:-hover*1.5));
        if(!enabled) {
            float alpha=((AlphaComposite)g.getComposite()).getAlpha();
            g.setComposite(AlphaComposite.SrcOver.derive(alpha*.38f));
        }
        g.drawImage(enabled?normalImage:disabledImage,0,0,bounds.width,bounds.height,null);
        if(hover>0.001) {
            Graphics2D blend=(Graphics2D)g.create();
            float alpha=((AlphaComposite)blend.getComposite()).getAlpha();
            blend.setComposite(AlphaComposite.SrcOver.derive(alpha*(float)hover));
            blend.drawImage(hoverImage,0,0,bounds.width,bounds.height,null);
            blend.dispose();
        }
        if(!card&&icon!=null) icon.draw(g,label.isEmpty()?bounds.width/2:35,bounds.height/2,label.isEmpty()?24:28,UiPaint.TEXT);
        if(labelShape!=null) UiPaint.paintDisplay(g,labelShape);
        g.dispose();
    }
}
