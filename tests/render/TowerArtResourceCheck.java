package render;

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
                "/resources/resources/map.png","/resources/map.png",
                "/resources/models/reviewed/assets.properties",
                "/resources/models/scout-radar/frame_00.png","/resources/models/artillery.png",
                "/resources/ui/towers/machine-gun.png","/resources/ui/towers/portraits/artillery.png",
                "/resources/ui/towers/portraits/mortar.png","/resources/ui/towers/portraits/anti-air-radar.png")) {
            assert TowerArtResourceCheck.class.getResource(obsolete)==null:obsolete;
        }
        assert TowerArtResourceCheck.class.getResource("/resources/maps/map.png")!=null;
        assert TowerArtResourceCheck.class.getResource("/resources/ui/towers/scout-stats.png")!=null;
        var popupFrames=new HashSet<Integer>();
        for(TowerType type:TowerType.values()) {
            var source=type.isScoutRadar()?ScoutRadarArt.popupImage(Math.toRadians(66))
                :SpriteAssets.tower(type.name()).popupImage();
            var portrait=BattlefieldArt.popupPortrait(type,111,101);
            int width=portrait.getWidth(),height=portrait.getHeight();
            assert width<=111&&height<=101&&(width==111||height==101):type;
            assert source.getWidth()>width&&source.getHeight()>height:"Expected native-resolution popup art for "+type;
            int[] pixels=portrait.getRGB(0,0,width,height,null,0,width);
            assert Arrays.stream(pixels).anyMatch(pixel->(pixel>>>24)>=128):type;
            assert popupFrames.add(Arrays.hashCode(pixels)):type;
        }
        for(int frame=0;frame<32;frame++) {
            String path=String.format(java.util.Locale.ROOT,"/resources/models/towers/scout-radar/frame_%02d.png",frame);
            assert TowerArtResourceCheck.class.getResource(path)!=null:path;
        }
        var types = List.of(TowerType.MORTAR_82, TowerType.ARTILLERY_105, TowerType.RADAR, TowerType.MACHINE_GUN);
        var image = new BufferedImage(256,256,BufferedImage.TYPE_INT_ARGB);
        var g = image.createGraphics();
        try {
            for (TowerType type : types) {
                var art = SpriteAssets.tower(type.name());
                assert art.hasGroundFrames() : type;
                assert SpriteAssets.tower(type.name()) == art : "Expected cached art for " + type;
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
        System.out.println("All 16 tower directions, muzzle offsets, menu portraits and native-resolution popup previews rendered.");
    }
}
