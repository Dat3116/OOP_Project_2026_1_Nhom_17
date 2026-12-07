package ui;

import entities.TowerType;
import java.awt.AlphaComposite;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

/** Run with the packaged game to verify its directional tower sprites. */
public final class TowerArtResourceCheck {
    public static void main(String[] args) {
        for(String obsolete:List.of("/resources/models/reviewed/models/barracks.png",
                "/resources/models/reviewed/models/defender.png",
                "/resources/models/reviewed/models/defender-guard.png",
                "/resources/ui/tower/barracks.png","/resources/ui/tower/barracks-roster.png",
                "/resources/resources/map.png")) {
            assert TowerArtResourceCheck.class.getResource(obsolete)==null:obsolete;
        }
        var types = List.of(TowerType.MORTAR_82, TowerType.ARTILLERY_105, TowerType.RADAR, TowerType.MACHINE_GUN);
        var image = new BufferedImage(256,256,BufferedImage.TYPE_INT_ARGB);
        var g = image.createGraphics();
        try {
            for (TowerType type : types) {
                var art = ReviewedArt.tower(type.name());
                assert art.hasGroundFrames() : type;
                assert ReviewedArt.tower(type.name()) == art : "Expected cached art for " + type;
                var uniqueFrames=new HashSet<Integer>();
                for (int index = 0; index < 16; index++) {
                    double yaw=index*Math.PI/8;
                    double heading=BattlefieldArt.aimAngle(Math.cos(yaw),TowerGroundArt.MAP_DEPTH*Math.sin(yaw));
                    g.setComposite(AlphaComposite.Clear);
                    g.fillRect(0,0,image.getWidth(),image.getHeight());
                    g.setComposite(AlphaComposite.SrcOver);
                    BattlefieldArt.tower(g,type,0,128,145,heading,0);
                    var muzzle = BattlefieldArt.muzzle(type,heading);
                    assert muzzle.y < 0 : "Muzzle at ground level for " + type + " direction " + index;
                    assert (image.getRGB(128+muzzle.x,145+muzzle.y)>>>24)>=100
                        : "Muzzle outside the reprojected sprite for "+type+" direction "+index;
                    int[] frame=image.getRGB(60,60,136,114,null,0,136);
                    assert uniqueFrames.add(Arrays.hashCode(frame)) : "Repeated frame for "+type+" direction "+index;
                }
                BattlefieldArt.portrait(g,type,128,145);
            }
        } finally {
            g.dispose();
        }
        System.out.println("All 16 tower directions, muzzle offsets and menu portraits rendered.");
    }
}
