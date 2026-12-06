package ui;

import entities.EnemyType;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

/** Soft footprints in map space. The painted steel and canvas are lit from the upper left. */
final class GroundShadows {
    private static final Footprint TANK=new Footprint(16,48,29,146,4,2);
    private static final Footprint JEEP=new Footprint(24,40,22,136,3,2);
    private static final Footprint BOOTS=new Footprint(1,8,5,122,1,1);
    private static final Footprint TENT=new Footprint(1,43,30,130,4,2);
    private static final Footprint FALLBACK=new Footprint(1,33,23,125,3,2);
    // At altitude only the broad, faint cast shadow reaches the ground.
    private static final Footprint AIR=new Footprint(16,34,27,37,20,9);

    private GroundShadows() {}

    static void enemy(Graphics2D g,EnemyType type,int x,int y,double heading) {
        Footprint shape=switch(type) {
            case TANK -> TANK;
            case JEEP -> JEEP;
            case AIRCRAFT -> AIR;
            default -> BOOTS;
        };
        shape.draw(g,x,y,heading);
    }

    static void tower(Graphics2D g,boolean tent,int x,int y) {
        (tent?TENT:FALLBACK).draw(g,x,y,0);
    }

    private static final class Footprint {
        private final BufferedImage[] frames;
        private final int cx,cy,dx,dy;

        Footprint(int count,double length,double width,int opacity,int dx,int dy) {
            this.dx=dx;
            this.dy=dy;
            cx=(int)Math.ceil(length)+1;
            cy=(int)Math.ceil(length*TowerGroundArt.MAP_DEPTH)+1;
            frames=new BufferedImage[count];
            for(int frame=0;frame<count;frame++) {
                double angle=frame*2*Math.PI/count;
                // The movement atlases are indexed by screen bearing, the ellipse lives on the ground plane.
                double yaw=Math.atan2(Math.sin(angle)/TowerGroundArt.MAP_DEPTH,Math.cos(angle));
                double c=Math.cos(yaw),s=Math.sin(yaw);
                var image=new BufferedImage(2*cx+1,2*cy+1,BufferedImage.TYPE_INT_ARGB_PRE);
                for(int y=-cy;y<=cy;y++) for(int x=-cx;x<=cx;x++) {
                    double depth=y/TowerGroundArt.MAP_DEPTH;
                    double u=(x*c+depth*s)/length,v=(depth*c-x*s)/width;
                    double weight=Math.max(0,1-u*u-v*v);
                    int alpha=(int)Math.round(opacity*weight*weight);
                    if(alpha>0) image.setRGB(cx+x,cy+y,alpha<<24|0x302419);
                }
                frames[frame]=image;
            }
        }

        void draw(Graphics2D g,int x,int y,double heading) {
            int i=Math.floorMod((int)Math.round(heading*frames.length/(2*Math.PI)),frames.length);
            g.drawImage(frames[i],x+dx-cx,y+dy-cy,null);
        }
    }
}
