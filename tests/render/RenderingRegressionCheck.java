package render;

import entities.EnemyType;
import entities.TowerType;
import java.awt.AlphaComposite;
import java.awt.Point;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.Map;
import java.util.Properties;
import java.util.Arrays;

public final class RenderingRegressionCheck {
    private static Object field(Class<?> type,Object object,String name) throws Exception {
        var field=type.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(object);
    }

    public static void main(String[] args) throws Exception {
        SpriteAssets.prepareBattlefield();
        checkTrim();
        var data=(Properties)field(SpriteAssets.class,null,"DATA");
        for(var entry:Map.of("perspective-artillery",.20,"perspective-mortar",.30,
                "perspective-radar",.30,"machine-gun",1.0).entrySet()) {
            assert Double.parseDouble(data.getProperty("sprite."+entry.getKey()+".projectionStrength"))==entry.getValue();
        }
        var image=new BufferedImage(320,320,BufferedImage.TYPE_INT_ARGB);
        var g=image.createGraphics();
        try {
            for(var type:TowerType.values()) {
                if(type.isScoutRadar()) continue;
                var sprite=SpriteAssets.tower(type.name());
                for(int i=0;i<16;i++) {
                    double yaw=i*Math.PI/8;
                    double heading=BattlefieldArt.aimAngle(Math.cos(yaw),TowerGroundArt.MAP_DEPTH*Math.sin(yaw));
                    g.setComposite(AlphaComposite.Clear);g.fillRect(0,0,320,320);
                    g.setComposite(AlphaComposite.SrcOver);
                    BattlefieldArt.towerShadow(g,type,160,210,heading);
                    BattlefieldArt.tower(g,type,2,160,210,heading,1);
                    Point tip=BattlefieldArt.muzzle(type,heading);
                    assert tip.equals(BattlefieldArt.firingMuzzle(type,heading));
                    assert tip.equals(BattlefieldArt.muzzle(type,heading+2*Math.PI));
                    assert (image.getRGB(160+tip.x,210+tip.y)>>>24)>=100:type+" muzzle "+i;
                }
                if(type==TowerType.ARTILLERY_105) {
                    var frames=(TowerGroundArt.Frame[])field(SpriteAssets.Sprite.class,sprite,"groundFrames");
                    assert frames[4].muzzle().y<=-49:"Cannon barrel was crushed again";
                    assert opaqueHeight(frames[4].sprite())>=58:"Cannon silhouette lost its height";
                }
            }
            for(var type:EnemyType.values()) {
                int directions=type==EnemyType.JEEP?24:16;
                for(int i=0;i<directions;i++) for(int phase=0;phase<24;phase++) {
                    double heading=i*2*Math.PI/directions;
                    BattlefieldArt.enemy(g,type,160,240,phase*1.37,heading,heading+Math.PI/4,40,100,true);
                    if(type==EnemyType.TANK||type==EnemyType.JEEP)
                        BattlefieldArt.vehicleFlash(g,type,160,240,heading,heading+Math.PI/4,.8);
                }
            }
            for(var effect:SpriteAssets.Effect.values()) for(int i=0;i<18;i++) {
                SpriteAssets.projectile(g,effect,160,150,i*Math.PI/9,15);
                SpriteAssets.impact(g,effect,160,150,i/18.0);
            }
            assert SpriteAssets.rig("tank")==SpriteAssets.rig("tank");
            assert SpriteAssets.rig("jeep")==SpriteAssets.rig("jeep");
            var cache=(Map<?,?>)field(SpriteAssets.class,null,"SPRITES");
            int cached=cache.size();
            SpriteAssets.prepareBattlefield();
            assert cache.size()==cached;
            for(double invalid:new double[]{-.1,1.1,Double.NaN,Double.POSITIVE_INFINITY}) {
                try {
                    new TowerGroundArt.Camera(.32,107,14,0,0,invalid);
                    throw new AssertionError("Invalid correction accepted");
                } catch(IllegalArgumentException expected) {}
            }
            var source=new BufferedImage(32,32,BufferedImage.TYPE_INT_ARGB);
            var paint=source.createGraphics();paint.setColor(java.awt.Color.WHITE);paint.fillRect(8,8,16,16);paint.dispose();
            var identity=TowerGroundArt.prepare(source,new TowerGroundArt.Camera(.32,10,3,0,0,0),1,0,
                new Point2D.Double(16,24),new Point2D.Double(16,8),
                new Point2D.Double[]{new Point2D.Double(16,24)},null,new TowerGroundArt.Finish(1,0),null);
            assert identity.muzzle().equals(new Point(0,-16));
        } finally { g.dispose(); }
        System.out.println("Rendering: all directions, motion phases, rigs, effects, muzzle alignment and perspective limits passed.");
    }

    private static int opaqueHeight(BufferedImage image) {
        int top=image.getHeight(),bottom=-1;
        for(int y=0;y<image.getHeight();y++) for(int x=0;x<image.getWidth();x++)
            if((image.getRGB(x,y)>>>24)>=128) { top=Math.min(top,y);bottom=Math.max(bottom,y); }
        return bottom-top+1;
    }

    private static void checkTrim() {
        var source=new BufferedImage(80,80,BufferedImage.TYPE_INT_ARGB_PRE);
        for(int y=17;y<54;y++) for(int x=21;x<59;x++) source.setRGB(x,y,
            ((x*7+y*3)%255+1)<<24|0x9b7342);
        var frame=SpriteScale.trim(source,-40,-60);
        assert frame.image().getWidth()<source.getWidth()&&frame.image().getHeight()<source.getHeight();
        for(double scale:new double[]{1,1.25,1.5,2}) {
            var before=new BufferedImage(240,240,BufferedImage.TYPE_INT_ARGB_PRE);
            var after=new BufferedImage(240,240,BufferedImage.TYPE_INT_ARGB_PRE);
            var a=before.createGraphics();var b=after.createGraphics();
            try {
                a.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                b.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                a.scale(scale,scale);b.scale(scale,scale);
                a.drawImage(source,40,40,null);frame.draw(b,80,100);
            } finally { a.dispose();b.dispose(); }
            assert Arrays.equals(before.getRGB(0,0,240,240,null,0,240),after.getRGB(0,0,240,240,null,0,240))
                :"Trimming changed sprite pixels at scale "+scale;
        }
    }
}
