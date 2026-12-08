package render;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import map.GroundRange;

/** Ground dust and shock front, drawn beneath units using the shot's damage radii. */
public final class ShellImpactEffects {
    private static final Color MORTAR_DUST=new Color(181,150,104,43);
    private static final Color CANNON_DUST=new Color(148,111,72,50);
    private static final Color MORTAR_WAVE=new Color(201,175,124,98);
    private static final Color CANNON_WAVE=new Color(191,150,106,91);
    private static final BasicStroke WAVE_STROKE=new BasicStroke(1.5f);
    private static final int FADE_STEPS=16;
    private static final AlphaComposite[] FADE=new AlphaComposite[FADE_STEPS+1];

    static {
        for(int i=0;i<=FADE_STEPS;i++) FADE[i]=AlphaComposite.SrcOver.derive(i/(float)FADE_STEPS);
    }

    private final Ellipse2D.Double footprint=new Ellipse2D.Double();

    public void draw(Graphics2D g,double x,double y,double blastRadius,double shockRadius,double progress,boolean mortar) {
        if(progress<0||progress>=1) return;
        var composite=g.getComposite();
        var stroke=g.getStroke();
        var paint=g.getPaint();

        g.setComposite(fade(1-progress));
        g.setColor(mortar?MORTAR_DUST:CANNON_DUST);
        frame(x,y,blastRadius*Math.min(1,.27+progress*1.8));
        g.fill(footprint);

        if(shockRadius>0) {
            g.setComposite(fade(Math.min(1,2*(1-progress))));
            g.setColor(mortar?MORTAR_WAVE:CANNON_WAVE);
            g.setStroke(WAVE_STROKE);
            frame(x,y,shockRadius*Math.min(1,.18+progress*1.13));
            g.draw(footprint);
        }

        g.setPaint(paint);
        g.setStroke(stroke);
        g.setComposite(composite);
    }

    private void frame(double x,double y,double radius) {
        double depth=radius*GroundRange.ASPECT;
        footprint.setFrame(x-radius,y-depth,2*radius,2*depth);
    }

    private static AlphaComposite fade(double opacity) {
        return FADE[(int)Math.round(opacity*FADE_STEPS)];
    }
}
