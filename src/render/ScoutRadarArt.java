package render;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.Locale;
import javax.imageio.ImageIO;

final class ScoutRadarArt {
    private static final int FRAME_COUNT=32;
    private static final double FRAME_ZERO_ANGLE=Math.PI/2;
    // The concave side opens right in frame 07 and left in frame 23. Near the front,
    // frames 30 and 31 turn past frame 00. The illustrated poses are unevenly spaced.
    private static final int[] FRAME_ORDER={
        0,1,30,31,2,3,4,5,6,7,8,9,10,11,12,13,
        14,15,16,17,18,19,20,21,22,23,24,25,26,27,28,29
    };
    private static final int[] POSE_DEGREES={
        0,4,8,13,24,40,56,70,82,90,101,113,132,149,165,176,
        185,200,210,218,227,239,250,259,265,270,279,293,311,326,344,356
    };
    private static final double SCALE=.36;
    private static final int PIVOT_X=176,PIVOT_Y=284;
    private static final Art ART=load();

    private ScoutRadarArt() {}

    private record Art(SpriteScale.Frame[] frames,SpriteScale.Frame icon) {}

    static void prepare() {}

    static void draw(Graphics2D g,int x,int y,double angle) {
        ART.frames()[frameIndex(angle)].draw(g,x,y);
    }

    static int frameIndex(double angle) {
        double turns=(FRAME_ZERO_ANGLE-angle)/(2*Math.PI);
        double degrees=(turns-Math.floor(turns))*360;
        for(int i=0;i<FRAME_COUNT-1;i++) {
            if(degrees<(POSE_DEGREES[i]+POSE_DEGREES[i+1])*.5) return i;
        }
        return degrees<(POSE_DEGREES[FRAME_COUNT-1]+360)*.5?FRAME_COUNT-1:0;
    }

    static void portrait(Graphics2D g,int x,int y) {
        ART.icon().draw(g,x,y);
    }

    static BufferedImage popupImage(double angle) {
        return SpriteScale.trim(read(FRAME_ORDER[frameIndex(angle)]),0,0).image();
    }

    private static Art load() {
        BufferedImage first=read(0);
        var frames=new SpriteScale.Frame[FRAME_COUNT];
        for(int i=0;i<frames.length;i++) frames[i]=prepare(i==0?first:read(FRAME_ORDER[i]),SCALE);
        return new Art(frames,prepare(first,.20));
    }

    private static SpriteScale.Frame prepare(BufferedImage src,double scale) {
        int width=(int)Math.round(src.getWidth()*scale),height=(int)Math.round(src.getHeight()*scale);
        return SpriteScale.trim(SpriteScale.resize(src,width,height),
            -(int)Math.round(PIVOT_X*scale),-(int)Math.round(PIVOT_Y*scale));
    }

    private static BufferedImage read(int frame) {
        String path=String.format(Locale.ROOT,"/resources/models/towers/scout-radar/frame_%02d.png",frame);
        try(var input=ScoutRadarArt.class.getResourceAsStream(path)) {
            BufferedImage image=input==null?null:ImageIO.read(input);
            if(image==null||image.getWidth()!=352||image.getHeight()!=320||!image.getColorModel().hasAlpha())
                throw new IOException(path);
            return image;
        } catch(IOException e) {
            throw new IllegalStateException("Invalid scout radar frame "+frame,e);
        }
    }
}
