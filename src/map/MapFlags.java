package map;

import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;

/** Cached cloth ripple derived from the flags already painted onto the Điện Biên Phủ map. */
final class MapFlags {
    // Flag cloth rectangles in the 1672×941 original, excluding the poles.
    private static final int[][] BOUNDS={{1398,53,50,38},{1271,193,33,32},{1439,275,40,34},
        {1618,207,34,35},{1371,777,40,34}};
    private static final int FRAMES=32;
    private final BufferedImage[][] cloth=new BufferedImage[BOUNDS.length][FRAMES];
    private final AffineTransform mapTransform;

    MapFlags(BufferedImage map,AffineTransform mapTransform) {
        this.mapTransform=mapTransform;
        for(int i=0;i<BOUNDS.length;i++) {
            int[] bounds=BOUNDS[i];
            int w=bounds[2],h=bounds[3];
            int[] source=map.getRGB(bounds[0],bounds[1],w,h,null,0,w);
            boolean[] mask=new boolean[source.length];
            for(int y=0;y<h;y++) {
                int left=w,right=-1;
                for(int x=0;x<w;x++) if(isCloth(source[y*w+x])) {
                    left=Math.min(left,x);
                    right=x;
                }
                for(int x=left;x<=right;x++) mask[y*w+x]=true;
            }
            for(int frame=0;frame<FRAMES;frame++) {
                double time=2*Math.PI*frame/FRAMES;
                BufferedImage image=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB_PRE);
                for(int y=1;y<h-1;y++) for(int x=1;x<w-1;x++) {
                    int p=y*w+x;
                    if(!mask[p]||!mask[p-1]||!mask[p+1]) continue;
                    double wave=Math.sin(time+x*.20);
                    int sample=Math.max(0,Math.min(h-1,y+(int)Math.round(wave*Math.min(2.0,x*.12))));
                    int color=mask[sample*w+x]?source[sample*w+x]:source[p];
                    image.setRGB(x,y,shade(color,(int)Math.round(wave*8)));
                }
                cloth[i][frame]=image;
            }
        }
    }

    private static boolean isCloth(int color) {
        int r=(color>>>16)&255,g=(color>>>8)&255,b=color&255;
        return r>75&&r>1.45*g+16&&r>1.5*b+12;
    }

    private static int shade(int color,int amount) {
        int r=Math.max(0,Math.min(255,((color>>>16)&255)+amount));
        int g=Math.max(0,Math.min(255,((color>>>8)&255)+amount));
        int b=Math.max(0,Math.min(255,(color&255)+amount));
        return 0xff000000|(r<<16)|(g<<8)|b;
    }

    void draw(Graphics2D graphics,double seconds) {
        Graphics2D g=(Graphics2D)graphics.create();
        g.transform(mapTransform);
        int frame=(int)(seconds*16)%FRAMES;
        for(int i=0;i<cloth.length;i++)
            g.drawImage(cloth[i][(frame+i*7)%FRAMES],BOUNDS[i][0],BOUNDS[i][1],null);
        g.dispose();
    }
}
