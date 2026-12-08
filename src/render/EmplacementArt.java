package render;

import java.awt.Color;
import java.awt.Graphics2D;

final class EmplacementArt {
    static final double SLOPE=map.GroundRange.ASPECT;
    static final double REST=-2.55;
    private static final Color[] FLASH={new Color(233,148,62,95),new Color(255,200,102,183),
        new Color(255,236,172)};

    private EmplacementArt() {}

    static double angle(double dx,double dy) {
        return Math.atan2(dy/SLOPE,dx);
    }

    static void flash(Graphics2D g,int x,int y,int size) {
        for(int i=0;i<FLASH.length;i++) {
            int r=Math.max(1,size-i*size/3);
            g.setColor(FLASH[i]);
            g.fillOval(x-r,y-r/2,r*2,r);
        }
    }
}
