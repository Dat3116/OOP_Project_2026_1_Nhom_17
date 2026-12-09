package ui;

import entities.TowerType;
import java.awt.AlphaComposite;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

/** Run with the packaged game or with the optional tower images removed from the classpath. */
public final class TowerArtResourceCheck {
    public static void main(String[] args) {
        boolean expectGroundedArt = args.length == 0;
        var types = List.of(TowerType.MORTAR_82, TowerType.ARTILLERY_105, TowerType.RADAR, TowerType.MACHINE_GUN);
        var image = new BufferedImage(256,256,BufferedImage.TYPE_INT_ARGB);
        var g = image.createGraphics();
        try {
            for (TowerType type : types) {
                var art = ReviewedArt.tower(type.name());
                boolean projected = expectGroundedArt || type == TowerType.MACHINE_GUN;
                assert art.hasGroundFrames() == projected : type;
                assert ReviewedArt.tower(type.name()) == art : "Expected cached art for " + type;
                var uniqueFrames=new HashSet<Integer>();
                for (int index = 0; index < 16; index++) {
                    double yaw=index*Math.PI/8;
                    double aspect=projected?TowerGroundArt.MAP_DEPTH:1;
                    double heading=BattlefieldArt.aimAngle(Math.cos(yaw),aspect*Math.sin(yaw));
                    g.setComposite(AlphaComposite.Clear);
                    g.fillRect(0,0,image.getWidth(),image.getHeight());
                    g.setComposite(AlphaComposite.SrcOver);
                    BattlefieldArt.tower(g,type,0,128,145,heading,0);
                    var muzzle = BattlefieldArt.muzzle(type,heading);
                    assert muzzle.y < 0 : "Muzzle at ground level for " + type + " direction " + index;
                    if(projected) {
                        assert (image.getRGB(128+muzzle.x,145+muzzle.y)>>>24)>=100
                            : "Muzzle outside the reprojected sprite for "+type+" direction "+index;
                        int[] frame=image.getRGB(60,60,136,114,null,0,136);
                        assert uniqueFrames.add(Arrays.hashCode(frame)) : "Repeated frame for "+type+" direction "+index;
                        if(type==TowerType.ARTILLERY_105) {
                            assert BattlefieldArt.firingMuzzle(type,heading).equals(muzzle);
                            int tipColor=image.getRGB(128+muzzle.x,145+muzzle.y);
                            BattlefieldArt.tower(g,type,0,128,145,heading,1);
                            assert image.getRGB(128+muzzle.x,145+muzzle.y)!=tipColor : "Flash missed the barrel";
                            g.setComposite(AlphaComposite.Clear);
                            g.fillRect(0,0,image.getWidth(),image.getHeight());
                            g.setComposite(AlphaComposite.SrcOver);
                            BattlefieldArt.towerShadow(g,type,128,145,heading);
                            assert Arrays.stream(image.getRGB(45,120,166,69,null,0,166))
                                .anyMatch(pixel->(pixel>>>24)>0) : "Missing ground shadow";
                        }
                    }
                }
                BattlefieldArt.portrait(g,type,128,145);
            }
        } finally {
            g.dispose();
        }
        System.out.println("All 16 tower directions, muzzle offsets and menu portraits rendered for "
            + (expectGroundedArt ? "the packaged assets" : "the original fallback assets") + ".");
    }
}
