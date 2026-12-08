package ui;

import java.awt.*;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.awt.image.BaseMultiResolutionImage;

final class MenuButton {
    private final Rectangle bounds;
    private final Runnable action;
    private final Image normalImage,hoverImage;
    private double hover;
    private boolean held,enabled=true;

    MenuButton(String label,UiIcon icon,int x,int y,int width,int height,Runnable action) {
        bounds=new Rectangle(x,y,width,height);
        this.action=action;
        BufferedImage face=PaintedSkin.face(label,width,height);
        BufferedImage highlight=PaintedSkin.highlight(face);
        int size=width>300?30:width>250?24:19;
        var shape=label.isEmpty()?null:UiPaint.displayShape(label.toUpperCase(java.util.Locale.ROOT),
            width/2+(icon==null?0:12),height/2+8,size);
        decorate(face,shape,icon,width,height,label.isEmpty());
        decorate(highlight,shape,icon,width,height,label.isEmpty());
        normalImage=variants(face,width,height);
        hoverImage=variants(highlight,width,height);
    }

    MenuButton(int cardIndex,int x,int y,int width,int height,Runnable action) {
        bounds=new Rectangle(x,y,width,height);
        this.action=action;
        normalImage=variants(PaintedSkin.difficultyCard(cardIndex,width,height,false),width,height);
        hoverImage=variants(PaintedSkin.difficultyCard(cardIndex,width,height,true),width,height);
    }

    private static void decorate(BufferedImage image,Shape label,UiIcon icon,int width,int height,boolean iconOnly) {
        Graphics2D g=image.createGraphics();
        UiPaint.quality(g);g.scale(2,2);
        if(icon!=null) icon.draw(g,iconOnly?width/2:35,height/2,iconOnly?24:28,UiPaint.TEXT);
        if(label!=null) UiPaint.paintDisplay(g,label);
        g.dispose();
    }

    private static Image variants(BufferedImage large,int width,int height) {
        return new BaseMultiResolutionImage(PaintedSkin.resize(large,width,height),large);
    }

    boolean contains(Point2D point) { return point!=null&&bounds.contains(point); }
    boolean isEnabled() { return enabled; }
    void setEnabled(boolean value) { enabled=value; }
    void setHeld(boolean value) { held=value&&enabled; }
    void enter() { if(enabled&&hover<.18) hover=.18; }
    void reset() { held=false;hover=0; }
    void activate() { if(enabled) action.run(); }

    boolean update(double seconds,boolean over) {
        double previous=hover;
        double target=over&&enabled?1:0;
        hover+=(target-hover)*(1-Math.exp(-16*seconds));
        if(Math.abs(target-hover)<0.001) hover=target;
        return previous!=hover;
    }

    void draw(Graphics2D graphics) {
        Graphics2D g=(Graphics2D)graphics.create();
        int dy=held?2:-(int)Math.round(hover*1.5);
        g.translate(bounds.x,bounds.y+dy);
        var composite=(AlphaComposite)g.getComposite();
        if(!enabled) g.setComposite(composite.derive(composite.getAlpha()*.38f));
        g.drawImage(hover>=.999?hoverImage:normalImage,0,0,bounds.width,bounds.height,null);
        if(hover>.001&&hover<.999&&enabled) {
            g.setComposite(composite.derive(composite.getAlpha()*(float)hover));
            g.drawImage(hoverImage,0,0,bounds.width,bounds.height,null);
        }
        g.dispose();
    }
}
