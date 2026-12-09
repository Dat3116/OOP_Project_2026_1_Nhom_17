package map;

import game.SkinTheme;
import java.util.List;

/** Ambient presets paired with the paintings for which their positions were measured. */
public enum AmbientScene {
    NORMAL("/resources/map.png",SkinTheme.DEFAULT,
        new Restoration("/resources/ambient/smoke-restoration.png",264,0)),
    EASY("/resources/maps/easy.png",SkinTheme.DEFAULT,restoration("easy-wreck",200,608),
        fire(253,831,25,24,194,82),fire(336,844,29,48,0,0)),
    HARD("/resources/maps/hard.png",SkinTheme.DEFAULT,restoration("hard-horizon",0,0),
        fire(411,81,74,37,118,111),fire(765,81,44,22,77,89),fire(1163,85,78,41,132,109),
        fire(1477,84,53,28,107,101),fire(367,82,30,11,0,0),fire(1114,85,35,13,0,0)),
    WINTER("/resources/maps/hard.png",SkinTheme.WINTER,restoration("hard-horizon",0,0)),
    CUSTOM("/resources/maps/custom.png",SkinTheme.DEFAULT,restoration("custom-horizon",0,0),
        fire(291,88,53,31,115,103),fire(508,84,23,17,65,78),fire(991,89,45,35,119,104),
        fire(1276,89,39,25,102,108),fire(256,86,24,10,0,0),fire(961,89,23,12,0,0));

    record Restoration(String resource,int x,int y) {}
    record Fire(double x,double y,double width,double height,double rise,double drift) {}

    private final String backgroundResource;
    private final SkinTheme skin;
    final Restoration restoration;
    final List<Fire> fires;

    AmbientScene(String backgroundResource,SkinTheme skin,Restoration restoration,Fire... fires) {
        this.backgroundResource=backgroundResource;
        this.skin=skin;
        this.restoration=restoration;
        this.fires=List.of(fires);
    }

    public String getBackgroundResource() { return backgroundResource; }
    public SkinTheme getSkin() { return skin; }

    private static Restoration restoration(String name,int x,int y) {
        return new Restoration("/resources/effects/ambient/"+name+".png",x,y);
    }

    private static Fire fire(int x,int y,int w,int h,int rise,int drift) {
        double scale=GameMap.HEIGHT/941.0;
        double left=(GameMap.WIDTH-1672*scale)/2;
        return new Fire(left+x*scale,y*scale,w*scale,h*scale,rise*scale,drift*scale);
    }
}
