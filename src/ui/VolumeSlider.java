package ui;

import audio.AudioSettings;
import java.awt.*;
import java.awt.geom.Point2D;

final class VolumeSlider {
    private final String label;
    private final int x,y,width;
    private final AudioSettings audio;
    private final boolean music;
    private final java.awt.image.BufferedImage track,fill,knob,litKnob,iconPlate;
    private static final int KNOB_RADIUS=15;
    private static final int KNOB_HOVER_RADIUS=19;
    private static final Color INK=new Color(54,42,20);
    private static final Color FOCUS=new Color(115,87,44);
    private boolean hovered;

    VolumeSlider(String label,int x,int y,int width,AudioSettings audio,boolean music) {
        this.label=label;this.x=x;this.y=y;this.width=width;this.audio=audio;this.music=music;
        track=PaintedSkin.track(width+20,20,false);fill=PaintedSkin.track(width+20,20,true);
        knob=PaintedSkin.knob(30);
        litKnob=new java.awt.image.RescaleOp(
            new float[]{1.18f,1.16f,1.08f,1},new float[]{8,6,0,0},null).filter(knob,null);
        iconPlate=PaintedSkin.button(44,44,false);
    }

    boolean contains(Point2D point) {
        return point!=null&&point.getX()>=x-12&&point.getX()<=x+width+12&&Math.abs(point.getY()-y)<=17;
    }

    void updateHover(Point2D point) {
        hovered=point!=null&&point.distanceSq(knobX(),y)<=KNOB_HOVER_RADIUS*KNOB_HOVER_RADIUS;
    }

    private int knobX() {
        return x+(int)Math.round(width*value()/100.0);
    }

    int value() { return music?audio.getMusicVolume():audio.getEffectsVolume(); }

    void change(int amount) { setValue(value()+amount); }

    void dragTo(Point2D point) {
        if(point!=null) setValue((int)Math.round((point.getX()-x)*100.0/width));
        updateHover(point);
    }

    private void setValue(int value) {
        if(music) audio.setMusicVolume(value);else audio.setEffectsVolume(value);
    }

    void draw(Graphics2D g,boolean focused) {
        if(focused) {
            g.setColor(FOCUS);
            g.drawRoundRect(x-13,y-18,width+26,36,15,15);
        }
        UiPaint.text(g,label,x-128,y+5,UiPaint.LABEL,INK);
        g.drawImage(iconPlate,x-178,y-22,null);
        if(music) UiIcon.MUSIC.draw(g,x-156,y+1,24,UiPaint.TEXT);
        else UiIcon.SOUND.draw(g,x-159.5,y,24,UiPaint.TEXT);
        UiPaint.text(g,value()+"%",x+width+20,y+5,UiPaint.LABEL,INK);
        g.drawImage(track,x-10,y-10,null);
        int knobX=knobX();
        if(value()>0) {
            Graphics2D layer=(Graphics2D)g.create();
            layer.clipRect(x-10,y-10,knobX-x+10,20);layer.drawImage(fill,x-10,y-10,null);layer.dispose();
        }
        g.drawImage(hovered?litKnob:knob,knobX-KNOB_RADIUS,y-KNOB_RADIUS,null);
    }
}
