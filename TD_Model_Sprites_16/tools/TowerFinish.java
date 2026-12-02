package tdreview;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import static tdreview.TowerMesh.*;

/** Material detail is sampled in model space, so brush marks follow the assembly through every view. */
final class TowerFinish {
    enum Surface {
        LEGACY, PAINTED_STEEL, RUBBED_STEEL, OILED_STEEL, BRASS, CLOTH, LEATHER, SKIN, RUBBER,
        DISH,FABRIC_WEBBING
    }

    private record PaintRamp(int shade,int pigment,int light) {}
    private static final PaintRamp STEEL=new PaintRamp(0x1d2218,0x616348,0xd5c294);
    private static final PaintRamp POLISHED=new PaintRamp(0x4a3b25,0xc1a978,0xf2d8a2);
    private static final PaintRamp OILED=new PaintRamp(0x191915,0x424533,0xa29872);
    private static final PaintRamp DISH_PAINT=new PaintRamp(0x292f23,0x575b40,0xaa9865);
    private static final PaintRamp GOLD=new PaintRamp(0x613617,0xe6a43a,0xffe08e);
    private static final PaintRamp UNIFORM=new PaintRamp(0x3c2e1b,0x9c8450,0xdcc08a);
    private static final PaintRamp WEBBING=new PaintRamp(0x422818,0xb48a4e,0xeac085);
    private static final PaintRamp BOOT=new PaintRamp(0x281914,0x805337,0xb98c5d);
    private static final PaintRamp FACE=new PaintRamp(0x683e2b,0xd5a471,0xffcc96);
    private static final PaintRamp RUBBER_PAINT=new PaintRamp(0x221e20,0x625451,0xaa9081);

    private static final V SKY=v(-.23,.45,.86).unit();
    private static final V SHEEN=v(-.55,.27,.79).unit();
    private static final V VIEW=v(0,UP,GROUND);
    private static final int TILE=192,COLUMNS=3,ROWS=2;
    private final BufferedImage atlas;
    private final int[] texels;
    private final int[] materialColors;

    TowerFinish(Path texture) throws IOException {
        atlas=ImageIO.read(texture.toFile());
        if(atlas==null||atlas.getWidth()!=TILE*COLUMNS||atlas.getHeight()!=TILE*ROWS) {
            throw new IOException("Expected a 576 × 384 tower texture atlas: "+texture);
        }
        texels=atlas.getRGB(0,0,atlas.getWidth(),atlas.getHeight(),null,0,atlas.getWidth());
        materialColors=averageColors();
    }

    int shade(Material material,V normal,V localNormal,V point,V light,double shadow) {
        Surface surface=material.surface();
        double brushed=pigment(material,localNormal,point)+detail(surface,point.x(),point.y(),point.z());
        double diffuse=Math.max(0,normal.dot(light));
        double sky=Math.max(0,normal.dot(SKY));
        boolean metal=metal(surface);
        double key=.22+.65*ease(diffuse)*(1-.67*shadow)+.12*sky+.067*Math.max(0,normal.y());
        double grazing=Math.pow(1-clamp(normal.dot(VIEW)),2);
        double sheen=material.gleam()*Math.pow(Math.max(0,normal.dot(SHEEN)),metal?7:3);
        double worn=metal?(grazing*.17*diffuse+Math.max(0,brushed-7)*.0047):0;
        double tone=clamp(key+sheen*.34+worn+brushed*.0034-.067*shadow);
        int paint=paintColor(material,tone);
        if(surface!=Surface.LEGACY) {
            int texture=surfaceColor(surface,localNormal,point);
            double exposure=.72+.61*tone;
            int average=materialColors[tile(surface)];
            double contrast=surface==Surface.SKIN?1:surface==Surface.CLOTH?1.55:2.15;
            int visibleTexture=mixColor(average,texture,contrast);
            int litTexture=color((visibleTexture>>16&255)*exposure,(visibleTexture>>8&255)*exposure,
                (visibleTexture&255)*exposure);
            double blend=surface==Surface.SKIN?.36:surface==Surface.RUBBED_STEEL?.39:.64;
            paint=mixColor(paint,litTexture,blend);
        }
        double chipped=metal?chip(point)*(1-.6*shadow)*(.30+.69*diffuse):0;
        return 0xff000000|mixColor(paint,0xe4cca0,chipped);
    }

    private int surfaceColor(Surface surface,V normal,V p) {
        int tile=tile(surface);
        double size=surface==Surface.SKIN?18:surface==Surface.CLOTH||surface==Surface.FABRIC_WEBBING?22:42;
        double x=.26+p.x()/size,y=.58+p.y()/size,z=.40-p.z()/size;
        double wx=normal.x()*normal.x(),wy=normal.y()*normal.y(),wz=normal.z()*normal.z();
        double amount=wx+wy;
        double u=fold(x),v=fold(y),w=fold(z);
        int xy=sample(tilePoint(tile,u,v));
        if(amount<1e-8) return xy;
        int yz=sample(tilePoint(tile,v,w));
        int xz=sample(tilePoint(tile,u,w));
        return mixColor(mixColor(yz,xz,wy/amount),xy,wz);
    }

    private int[] averageColors() {
        int[] shades=new int[COLUMNS*ROWS];
        for(int tile=0;tile<shades.length;tile++) {
            int red=0,green=0,blue=0,count=0;
            for(int y=4;y<TILE-4;y++) {
                for(int x=4;x<TILE-4;x++) {
                    int pixel=texels[(tile/COLUMNS*TILE+y)*atlas.getWidth()+tile%COLUMNS*TILE+x];
                    red+=pixel>>16&255;
                    green+=pixel>>8&255;
                    blue+=pixel&255;
                    count++;
                }
            }
            shades[tile]=color(red/(double)count,green/(double)count,blue/(double)count);
        }
        return shades;
    }

    private static double fold(double value) {
        double cell=value-Math.floor(value/2)*2;
        return Math.min(cell,2-cell);
    }

    private int sample(Mark uv) {
        int width=atlas.getWidth();
        double x=uv.x()*width-.5,y=uv.y()*atlas.getHeight()-.5;
        int startX=(int)x,startY=(int)y,offset=startY*width+startX;
        int top=mixColor(texels[offset],texels[offset+1],x-startX);
        int bottom=mixColor(texels[offset+width],texels[offset+width+1],x-startX);
        return mixColor(top,bottom,y-startY);
    }

    private static double chip(V p) {
        double wornArea=noise(p.x()*.26-7,p.y()*.28,p.z()*.29);
        if(wornArea<.14) return 0;
        double streak=noise(p.x()*.81+2,p.y()*1.26+p.x()*.17,p.z()*2.8);
        return clamp((streak-.48)*3.2)*clamp((wornArea-.14)*2.3);
    }

    private static double pigment(Material material,V normal,V point) {
        if(material.paintPatch()==null) return 0;
        Patch swatch=material.paintPatch();
        double wx=normal.x()*normal.x(),wy=normal.y()*normal.y(),wz=normal.z()*normal.z();
        double x=point.x()*2.4,y=point.y()*2.4,z=point.z()*2.7;
        double brush=swatch.sample(y+7,z-6)*wx+swatch.sample(x-9,z+3)*wy+swatch.sample(x+5,y-5)*wz;
        return Math.max(-17,Math.min(17,brush*.82));
    }

    private static double detail(Surface surface,double x,double y,double z) {
        double broad=noise(x*.29,y*.29,z*.29);
        double grain=noise(x*1.58+7,y*1.58-2,z*1.58);
        return switch(surface) {
            case PAINTED_STEEL,RUBBED_STEEL,OILED_STEEL,BRASS,DISH -> {
                double pit=noise(x*2.7,y*2.7,z*2.7);
                double rubbed=noise(x*.18+y*.28+3,y*1.92,z*1.66);
                double wear=Math.max(0,rubbed-.39)*52;
                double flecks=Math.max(0,grain-.63)*29-Math.max(0,-pit-.55)*23;
                double brush=noise(x*.53+4,y*.49,z*.39-2);
                double patina=broad*(surface==Surface.BRASS?9:18)+brush*10;
                double polish=surface==Surface.DISH?dishBrush(y,z):0;
                yield patina+grain*2+flecks+wear+polish;
            }
            case CLOTH,FABRIC_WEBBING -> {
                double crease=noise(x*.89+z*.31,y*.96-z*.33,z*.69+7);
                double fold=crease*21-Math.max(0,-crease-.17)*32;
                double weave=noise(x*3.4,y*3.4,z*2.1)*5;
                yield broad*12+fold+weave;
            }
            case LEATHER -> broad*14+grain*6+Math.max(0,-grain-.42)*-19;
            case RUBBER -> broad*14+grain*6+Math.min(0,grain+.43)*15+rubberWear(x,z);
            case SKIN -> broad*6+grain*1.8;
            case LEGACY -> broad*4;
        };
    }

    private static double dishBrush(double y,double z) {
        double radial=Math.hypot((y+7.8)/14.6,(z-37.3)/16.2);
        double sweep=noise(y*.27,radial*19,z*.14);
        return 13*sweep+6*Math.max(0,radial-.7)/.3;
    }

    private static double rubberWear(double x,double z) {
        double radial=Math.hypot(x+7,z-11.4);
        return 14*Math.exp(-Math.pow((radial-9.8)/.47,2));
    }

    private static boolean metal(Surface surface) {
        return switch(surface) {
            case PAINTED_STEEL,RUBBED_STEEL,OILED_STEEL,BRASS -> true;
            default -> false;
        };
    }

    static int contour(int[] paint,float[] depth,int[] groups,int index,int width,boolean edge,double step) {
        int pixel=paint[index];
        if(edge) return ink(pixel,.82);
        boolean silhouette=paint[index-2]==0||paint[index+2]==0
            ||paint[index-2*width]==0||paint[index+2*width]==0;
        if(silhouette) return ink(pixel,.76);
        boolean softSilhouette=paint[index-3]==0||paint[index+3]==0
            ||paint[index-3*width]==0||paint[index+3*width]==0;
        double here=depth[index];
        double nearby=crease(depth[index-2]-here)+crease(depth[index+2]-here)
            +crease(depth[index-2*width]-here)+crease(depth[index+2*width]-here);
        double strength=Math.max(.12*nearby,softSilhouette?.34:0);
        if(step>1.8) strength=Math.max(strength,.54);
        if(crewContact(depth,groups,index,index-1)||crewContact(depth,groups,index,index+1)
            ||crewContact(depth,groups,index,index-width)||crewContact(depth,groups,index,index+width)) {
            strength=Math.max(strength,.54);
        }
        return ink(pixel,strength);
    }

    private static boolean crewContact(float[] depth,int[] groups,int pixel,int neighbor) {
        return groups[pixel]!=groups[neighbor]&&depth[pixel]-depth[neighbor]>1.0;
    }

    private static double crease(double depth) {
        return depth>1.05&&depth<14?clamp((depth-1.05)*.60):0;
    }

    static int albedo(Material material) {
        return switch(material.surface()) {
            case LEGACY -> paintColor(material,.76);
            case OILED_STEEL,DISH -> 0xdad9cc;
            case FABRIC_WEBBING,LEATHER -> 0xffe8cd;
            default -> 0xffffff;
        };
    }

    private static int paintColor(Material material,double tone) {
        PaintRamp colors=switch(material.surface()) {
            case PAINTED_STEEL -> STEEL;
            case RUBBED_STEEL -> POLISHED;
            case OILED_STEEL -> OILED;
            case DISH -> DISH_PAINT;
            case CLOTH -> UNIFORM;
            case FABRIC_WEBBING -> WEBBING;
            case LEATHER -> BOOT;
            case SKIN -> FACE;
            case RUBBER -> RUBBER_PAINT;
            case BRASS -> GOLD;
            case LEGACY -> null;
        };
        if(colors==null) return mixColor(0x13110e,material.rgb(),clamp(tone+.22));
        int rgb=tone<.60?mixColor(colors.shade,colors.pigment,tone/.60)
            :mixColor(colors.pigment,colors.light,(tone-.60)/.40);
        return mixColor(rgb,material.rgb(),.075);
    }

    private static int tile(Surface surface) {
        return switch(surface) {
            case BRASS,RUBBED_STEEL -> 1;
            case CLOTH,FABRIC_WEBBING -> 2;
            case LEATHER -> 3;
            case SKIN -> 4;
            case RUBBER -> 5;
            default -> 0;
        };
    }

    static Mark textureCoordinates(Surface surface,V point) {
        if(surface==Surface.LEGACY) return new Mark(1.5/(COLUMNS*TILE),1.5/(ROWS*TILE));
        double u=clamp(.5+(point.x()-point.y()*.55)/118);
        double v=clamp(.81+(point.y()*.54-point.z())/105);
        return tilePoint(tile(surface),u,v);
    }

    private static Mark tilePoint(int tile,double u,double v) {
        return new Mark((tile%COLUMNS*TILE+4+u*(TILE-8))/(COLUMNS*TILE),
            (tile/COLUMNS*TILE+4+v*(TILE-8))/(ROWS*TILE));
    }

    BufferedImage textureAtlas() { return atlas; }

    private static int ink(int pixel,double strength) {
        return 0xff000000|mixColor(pixel,0x201a12,strength);
    }

    private static int mixColor(int a,int b,double fraction) {
        return color(mix(a>>16&255,b>>16&255,fraction),mix(a>>8&255,b>>8&255,fraction),
            mix(a&255,b&255,fraction));
    }

    private static int color(double r,double g,double b) {
        return channel(r)<<16|channel(g)<<8|channel(b);
    }

    private static int channel(double value) { return (int)Math.round(Math.max(0,Math.min(255,value))); }
    private static double clamp(double value) { return Math.max(0,Math.min(1,value)); }

    private static double noise(double x,double y,double z) {
        int i=(int)Math.floor(x),j=(int)Math.floor(y),k=(int)Math.floor(z);
        double u=ease(x-i),w=ease(y-j),h=ease(z-k);
        double a=mix(lattice(i,j,k),lattice(i+1,j,k),u);
        double b=mix(lattice(i,j+1,k),lattice(i+1,j+1,k),u);
        double c=mix(lattice(i,j,k+1),lattice(i+1,j,k+1),u);
        double d=mix(lattice(i,j+1,k+1),lattice(i+1,j+1,k+1),u);
        return mix(mix(a,b,w),mix(c,d,w),h);
    }

    private static double lattice(int x,int y,int z) {
        int n=x*0x4f1bbcdc ^ y*0x632be59b ^ z*0x9e3779b9;
        n=(n^(n>>>16))*0x7feb352d;
        n=(n^(n>>>15))*0x846ca68b;
        return ((n^(n>>>16))>>>8)/8388607.5-1;
    }

    private static double ease(double t) { return t*t*(3-2*t); }
    private static double mix(double a,double b,double t) { return a+(b-a)*t; }
}
