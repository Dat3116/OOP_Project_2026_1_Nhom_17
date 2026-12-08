package render;

import entities.EnemyType;
import entities.TowerType;
import java.awt.AlphaComposite;
import java.awt.image.BufferedImage;
import java.util.ArrayList;

public final class NightLightAlignmentCheck {
    private static final int X=100,Y=100;

    public static void main(String[] args) {
        SpriteAssets.prepareBattlefield();
        var image=new BufferedImage(200,200,BufferedImage.TYPE_INT_ARGB);
        var g=image.createGraphics();
        var failures=new ArrayList<String>();
        try {
            for(var type:new EnemyType[]{EnemyType.JEEP,EnemyType.TANK}) {
                int count=type==EnemyType.JEEP?24:16;
                for(int i=0;i<count;i++) {
                    double angle=i*Math.PI*2/count;
                    g.setComposite(AlphaComposite.Clear);g.fillRect(0,0,200,200);g.setComposite(AlphaComposite.SrcOver);
                    BattlefieldArt.enemyBody(g,type,X,Y,2,angle,angle+Math.PI,false);
                    int[] lamps=ModelLights.headlamps(type,angle);
                    for(int k=0;k<lamps.length;k+=2)
                        verify(image,lamps[k],lamps[k+1],type+" "+i,failures);
                }
            }
            for(var type:TowerType.values()) for(int i=0;i<16;i++) {
                double bearing=i*Math.PI/8;
                double yaw=BattlefieldArt.aimAngle(Math.cos(bearing),TowerGroundArt.MAP_DEPTH*Math.sin(bearing));
                g.setComposite(AlphaComposite.Clear);g.fillRect(0,0,200,200);g.setComposite(AlphaComposite.SrcOver);
                BattlefieldArt.tower(g,type,0,X,Y,yaw,0);
                int socket=ModelLights.towerSocket(type,yaw);
                verify(image,ModelLights.towerX(type,socket),ModelLights.towerY(type,socket),type+" "+i,failures);
            }
        } finally { g.dispose(); }
        assert failures.isEmpty():failures;
        System.out.println("Night lights: vehicle lenses remain on their hulls with turrets reversed and all tower sockets remain on the prepared models.");
    }

    private static void verify(BufferedImage image,int x,int y,String frame,ArrayList<String> failures) {
        if((image.getRGB(X+x,Y+y)>>>24)<105)
            failures.add(frame+" at ("+x+","+y+")");
    }
}
