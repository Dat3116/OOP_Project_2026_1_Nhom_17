package ui;

import java.awt.*;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;

/** Short presentation effects recorded only after a tower action succeeds. */
public final class TowerActionEffects {
    private static final double LIFE=.72;
    private static final Color GOLD=new Color(255,211,95);
    private static final Color GREEN=new Color(201,239,112);
    private static final Color DUST=new Color(185,126,82);
    private static final Stroke RING=new BasicStroke(2);
    private final List<Burst> bursts=new ArrayList<>();
    private record Burst(BattleHud.Action action,int x,int y,double started) {}

    public void clear() { bursts.clear(); }

    public void add(BattleHud.Action action,Point2D center,double time) {
        bursts.removeIf(burst->time-burst.started>=LIFE);
        bursts.add(new Burst(action,(int)Math.round(center.getX()),(int)Math.round(center.getY()),time));
    }

    public void draw(Graphics2D graphics,double time) {
        if(bursts.isEmpty()) return;
        Graphics2D g=(Graphics2D)graphics.create();
        for(Burst burst:bursts) {
            double age=(time-burst.started)/LIFE;
            if(age<0||age>=1) continue;
            boolean repair=burst.action==BattleHud.Action.REPAIR,sell=burst.action==BattleHud.Action.SELL;
            Color color=repair?GREEN:sell?DUST:GOLD;
            int x=burst.x,y=burst.y;
            int radius=27+(int)(19*age);
            g.setComposite(AlphaComposite.SrcOver.derive((float)(1-age)));
            g.setColor(color);g.setStroke(RING);
            g.drawOval(x-radius,y-radius/2,radius*2,radius);
            for(int i=0;i<7;i++) {
                double direction=i*Math.PI*2/7;
                int px=x+(int)(Math.cos(direction)*radius);
                int py=y+(int)(Math.sin(direction)*radius*.43-17*age);
                int size=sell?5+(int)(11*age):3;
                g.fillOval(px-size/2,py-size/2,size,size);
            }
            int iconY=y-35-(int)(24*age);
            if(repair) {
                g.drawLine(x-6,iconY,x+6,iconY);g.drawLine(x,iconY-6,x,iconY+6);
            } else {
                (sell?UiIcon.SELL:UiIcon.UPGRADE).draw(g,x,iconY,22,GOLD);
            }
        }
        g.dispose();
    }
}
