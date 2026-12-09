package map;

import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.HashMap;
import java.util.Map;
import javax.imageio.ImageIO;

public final class MapRenderer {
    private BufferedImage image;
    private boolean restoredBackground;
    private static final double FADE_IN_SECONDS=0.15;
    private static final double FADE_OUT_SECONDS=0.19;
    private static final double STYLE_SECONDS=0.18;
    private static final Color GOLD_FILL=new Color(234,205,125);
    private static final double RIM_GAP=4.5;
    private static final float HOVER_WIDTH=1.65f;
    private static final float SELECTED_WIDTH=2.8f;
    private static final Color GOLD_EDGE=new Color(255,232,164);
    private static final int STYLE_STEPS=12;
    private static final Point[] SOIL_SAMPLES={
        new Point(316,263),new Point(446,263),new Point(118,280),new Point(241,740)
    };

    private final Map<GameMap,PreparedMap> preparedMaps=new HashMap<>();
    private Map<TowerSlot,SlotEffect> effects=new HashMap<>();

    private record PaintedRim(double left,double top,double right,double bottom) {}
    private record GroundPatch(BufferedImage image,AffineTransform placement) {}
    private record PreparedMap(BufferedImage image,boolean restored,Map<TowerSlot,SlotEffect> effects) {}

    // Bounds of the painted rims in the original 1672×941 map, excluding each twig.
    private static final Map<String,PaintedRim> DIEN_BIEN_RIMS=Map.ofEntries(
        Map.entry("A",new PaintedRim(829,255,922,304)),
        Map.entry("B",new PaintedRim(896,398.5,990.5,447.5)),
        Map.entry("C",new PaintedRim(741,809,839,862)),
        Map.entry("D",new PaintedRim(1489,698.5,1590.5,751.5)),
        Map.entry("T01",new PaintedRim(554,337.5,648.5,387)),
        Map.entry("T02",new PaintedRim(1127.5,288.5,1223,337.5)),
        Map.entry("T03",new PaintedRim(1334,397.5,1430.5,446.5)),
        Map.entry("T04",new PaintedRim(1420,488.5,1517.5,537.5)),
        Map.entry("T05",new PaintedRim(1033,559,1130,609)),
        Map.entry("T06",new PaintedRim(620.5,511.5,716.5,562.5)),
        Map.entry("T07",new PaintedRim(391,540.5,486,592.5)),
        Map.entry("T08",new PaintedRim(164,657,265,710.5)),
        Map.entry("T09",new PaintedRim(528,687.5,628.5,740)));

    private static final class SlotEffect {
        private final Shape[] ornaments=new Shape[STYLE_STEPS+1];
        private final double centerX,centerY;
        private final GroundPatch ground;
        private final Shape[] diamonds;
        private final Point2D.Double[] points,normals;
        private final int pointsPerArc;
        private double visibility,selection;

        private SlotEffect(Shape[] diamonds,Point2D.Double[] points,Point2D.Double[] normals,
                           double centerX,double centerY,GroundPatch ground) {
            this.diamonds=diamonds;
            this.points=points;
            this.normals=normals;
            pointsPerArc=points.length/diamonds.length;
            this.centerX=centerX;
            this.centerY=centerY;
            this.ground=ground;
            ornaments[0]=makeBands(HOVER_WIDTH);
            for(int i=1;i<=STYLE_STEPS;i++) ornaments[i]=makeOrnament(i/(float)STYLE_STEPS);
        }

        private Shape makeBands(float width) {
            Path2D bands=new Path2D.Double();
            for(int arc=0;arc<diamonds.length;arc++) {
                int start=arc*pointsPerArc;
                for(int i=0;i<pointsPerArc;i++) addBandPoint(bands,start,i,1,width);
                for(int i=pointsPerArc-1;i>=0;i--) addBandPoint(bands,start,i,-1,width);
                bands.closePath();
            }

            return bands;
        }

        private Shape makeOrnament(float selection) {
            float width=HOVER_WIDTH+(SELECTED_WIDTH-HOVER_WIDTH)*selection;
            Area ornament=new Area(makeBands(width));
            for(Shape diamond:diamonds) {
                ornament.add(new Area(scaleAboutCenter(diamond,selection)));
            }
            float opening=Math.max(0,(selection-0.40f)/0.60f);
            if(opening>0) {
                for(Shape diamond:diamonds)
                    ornament.subtract(new Area(scaleAboutCenter(diamond,0.47*opening)));
            }
            return ornament;
        }

        private void addBandPoint(Path2D path,int start,int i,int side,float width) {
            double progress=i/(double)(pointsPerArc-1);
            double taper=Math.pow(Math.sin(Math.PI*progress),0.85);
            double offset=side*width*taper/2;
            Point2D.Double point=points[start+i],normal=normals[start+i];
            double x=point.x+normal.x*offset,y=point.y+normal.y*offset;
            if(i==0&&side==1) path.moveTo(x,y);
            else path.lineTo(x,y);
        }
    }

    private static Shape scaleAboutCenter(Shape shape,double scale) {
        var bounds=shape.getBounds2D();
        AffineTransform transform=AffineTransform.getTranslateInstance(
            bounds.getCenterX()*(1-scale),bounds.getCenterY()*(1-scale));
        transform.scale(scale,scale);
        return transform.createTransformedShape(shape);
    }

    public void updateEffects(double seconds,TowerSlot hovered,TowerSlot selected) {
        for(var entry:effects.entrySet()) {
            TowerSlot slot=entry.getKey();
            SlotEffect effect=entry.getValue();
            boolean isSelected=slot==selected;
            boolean active=isSelected||slot==hovered;
            if(active) {
                if(effect.visibility==0) effect.selection=isSelected?1:0;
                effect.visibility=Math.min(1,effect.visibility+seconds/FADE_IN_SECONDS);
                double change=seconds/STYLE_SECONDS;
                effect.selection=isSelected?Math.min(1,effect.selection+change)
                    :Math.max(0,effect.selection-change);
            } else {
                effect.visibility=Math.max(0,effect.visibility-seconds/FADE_OUT_SECONDS);
            }
        }
    }

    public void resetEffects() {
        for(SlotEffect effect:effects.values()) {
            effect.visibility=0;
            effect.selection=0;
        }
    }

    public boolean hasRestoredBackground() { return restoredBackground; }

    /** Center of the painted platform, in the same coordinates as the viewport. */
    public Point2D.Double getPaintedCenter(TowerSlot slot) {
        SlotEffect effect=effects.get(slot);
        return effect==null?slot.getPosition():new Point2D.Double(effect.centerX,effect.centerY);
    }

    public void activate(GameMap map) {
        PreparedMap ready=preparedMaps.get(map);
        if(ready==null) {
            prepare(map);
            ready=preparedMaps.get(map);
        }
        if(ready!=null) {
            image=ready.image;
            restoredBackground=ready.restored;
            effects=ready.effects;
        }
    }

    public void prepare(GameMap map) {
        if(preparedMaps.containsKey(map)) {
            activate(map);
            return;
        }
        String resource=map.getBackgroundResource();
        try(InputStream stream=open(resource)) {
            image=ImageIO.read(stream);
            if(image==null) throw new IOException("Invalid PNG");
            restoredBackground=false;
            if(map.getId().equals("dien-bien")&&AmbientEffects.ENABLE_AMBIENT_EFFECTS) {
                restoreSmokeRegion();
                restoreFlagRegions(map.getId());
            } else if(!map.getId().equals("dien-bien")) {
                if(AmbientEffects.ENABLE_AMBIENT_EFFECTS) {
                    restoreFlagRegions(map.getId());
                    if(map.getId().equals("easy")) restoreEasyJeepSmoke();
                }
                paintPlatformRings(map);
            }
            Map<TowerSlot,SlotEffect> mapEffects=new HashMap<>();
            for(TowerSlot slot:map.getTowerSlots())
                mapEffects.put(slot,makeEffect(map,slot));
            effects=mapEffects;
            preparedMaps.put(map,new PreparedMap(image,restoredBackground,mapEffects));
        } catch(IOException e) {
            throw new IllegalStateException("Không mở được ảnh bản đồ "+resource,e);
        }
    }

    public void drawBuiltTowerGround(Graphics2D g,TowerSlot slot) {
        SlotEffect effect=effects.get(slot);
        if(effect!=null&&effect.ground!=null) {
            GroundPatch ground=effect.ground;
            g.drawImage(ground.image,ground.placement,null);
        }
    }

    private GroundPatch paintBareSoil(PaintedRim rim,int seed) {
        double cx=(rim.left+rim.right)/2,cy=(rim.top+rim.bottom)/2;
        double rx=(rim.right-rim.left)/2,ry=(rim.bottom-rim.top)/2;
        int left=Math.max(0,(int)Math.floor(cx-rx-12)),top=Math.max(0,(int)Math.floor(cy-43));
        int right=Math.min(image.getWidth(),(int)Math.floor(cx+rx+12)+1);
        int bottom=Math.min(image.getHeight(),(int)Math.floor(cy+ry+9)+1);
        var patch=new BufferedImage(right-left,bottom-top,BufferedImage.TYPE_INT_ARGB_PRE);
        Point sample=SOIL_SAMPLES[Math.floorMod(seed,SOIL_SAMPLES.length)];
        for(int y=top;y<bottom;y++) {
            for(int x=left;x<right;x++) {
                double dx=x-cx,dy=y-cy;
                int original=image.getRGB(x,y),under=original;
                // Pull the nearby grass over the former wooden marker above the soil.
                if(dy<0&&dy>=-42&&Math.abs(dx)<15) {
                    double stemWidth=dy<-27?11:7;
                    double marker=clamp((stemWidth-Math.abs(dx))/4)*clamp((dy+42)/5);
                    int grassLeft=image.getRGB((int)cx-16,y),grassRight=image.getRGB((int)cx+16,y);
                    under=blend(under,blend(grassLeft,grassRight,(dx+15)/30),marker);
                }
                double edge=Math.hypot(dx/(rx+3),dy/(ry+2));
                double noise=.041*Math.sin(x*.56+y*.39)+.034*Math.cos(x*.17-y*.57)
                    +.054*Math.sin(x*.11+y*.27);
                double alpha=Math.max(clamp((1.17-edge-noise)/.19),clamp((1.069-edge)/.061));
                if(alpha>0) {
                    double burl=.12*x+.23*y;
                    int u=sample.x+(int)(110*clamp((dx+rx+11)/(2*rx+22)));
                    int v=sample.y+(int)(39*clamp((dy+ry+7+7*Math.sin(burl))/(2*ry+14)));
                    int mottled=image.getRGB(u,v);
                    int cross=image.getRGB(sample.x+110-(u-sample.x),sample.y+41-(v-sample.y));
                    int dirt=blend(mottled,cross,.42+.13*Math.cos(burl));
                    under=blend(under,packedSoil(dirt,dx/rx,dy/ry,x,y),alpha);
                }
                if(under!=original) patch.setRGB(x-left,y-top,under);
            }
        }
        AffineTransform placement=imageTransform(0,0,GameMap.WIDTH,GameMap.HEIGHT);
        placement.translate(left,top);
        return new GroundPatch(patch,placement);
    }

    private static int packedSoil(int rgb,double across,double depth,int x,int y) {
        double light=.99-.04*depth-.018*across;
        double grain=3*Math.sin(.48*x-.63*y)+3*Math.cos(.16*x+.31*y);
        int r=(int)((.66*(rgb>>16&255)+34+grain)*light);
        int g=(int)((.68*(rgb>>8&255)+25+grain)*light);
        int b=(int)((.64*(rgb&255)+16+grain)*light);
        return 0xff000000|(r<<16)|(g<<8)|b;
    }

    private static int blend(int bottom,int top,double weight) {
        double rest=1-weight;
        int r=(int)Math.round((bottom>>16&255)*rest+(top>>16&255)*weight);
        int g=(int)Math.round((bottom>>8&255)*rest+(top>>8&255)*weight);
        int b=(int)Math.round((bottom&255)*rest+(top&255)*weight);
        return 0xff000000|(r<<16)|(g<<8)|b;
    }

    private static double clamp(double value) { return Math.max(0,Math.min(1,value)); }

    private void restoreSmokeRegion() {
        try(InputStream stream=open("/resources/ambient/smoke-restoration.png")) {
            BufferedImage patch=ImageIO.read(stream);
            if(patch==null||patch.getWidth()!=294||patch.getHeight()!=163) return;
            Graphics2D g=image.createGraphics();
            try {
                g.drawImage(patch,264,0,null);
            } finally {
                g.dispose();
            }
            restoredBackground=true;
        } catch(IOException e) {
            System.err.println("Không tải được vùng xóa khói: "+e.getMessage());
        }
    }

    private static final Map<String,int[][]> STATIC_FLAGS=Map.of(
        "dien-bien",new int[][]{{1399,58,1440,85},{1273,199,1298,219},{1622,213,1644,232},{1445,282,1473,302},{1376,786,1406,806}},
        "easy",new int[][]{{1395,54,1440,89},{115,722,127,739}},
        "hard",new int[][]{{1483,246,1531,293}},
        "custom",new int[][]{{1507,62,1539,87}}
    );

    private void paintPlatformRings(GameMap map) {
        Graphics2D g=image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        double scaleX=image.getWidth()/(double)GameMap.WIDTH;
        double scaleY=image.getHeight()/(double)GameMap.HEIGHT;
        for(TowerSlot slot:map.getTowerSlots()) {
            double cx=slot.getPosition().getX()*scaleX;
            double cy=slot.getPosition().getY()*scaleY;
            double rx=slot.getRadius()*scaleX*.88;
            double ry=rx*.54;
            g.setColor(new Color(42,32,20,105));
            g.fillOval((int)(cx-rx-2),(int)(cy-ry+2),(int)(rx*2+4),(int)(ry*2+2));
            g.setColor(new Color(188,162,114,225));
            g.fillOval((int)(cx-rx),(int)(cy-ry),(int)(rx*2),(int)(ry*2));
            g.setColor(new Color(148,118,74,215));
            g.fillOval((int)(cx-rx*.82),(int)(cy-ry*.82),(int)(rx*1.64),(int)(ry*1.64));
            g.setColor(new Color(64,46,26,225));
            g.setStroke(new BasicStroke(2.2f));
            g.drawOval((int)(cx-rx),(int)(cy-ry),(int)(rx*2),(int)(ry*2));
            // Small wooden build marker peg in the center
            g.setColor(new Color(86,58,30));
            g.setStroke(new BasicStroke(2.6f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
            g.drawLine((int)cx,(int)cy,(int)cx,(int)(cy-12));
            g.drawLine((int)cx,(int)(cy-7),(int)(cx-5),(int)(cy-13));
            g.drawLine((int)cx,(int)(cy-7),(int)(cx+5),(int)(cy-13));
        }
        g.dispose();
    }

    private void restoreEasyJeepSmoke() {
        int w=image.getWidth(),h=image.getHeight();
        int yTop=600,yBot=816;
        if(w<450||h<820) return;
        for(int y=yTop;y<=yBot;y++) {
            double rise=yBot-y;
            double cx=278+rise*0.33;
            double hw=38+rise*0.24;
            int left=Math.max(12,(int)Math.floor(cx-hw));
            int right=Math.min(w-13,(int)Math.ceil(cx+hw));
            int sampleL=averagePatch(left-10,y,3,6);
            int sampleR=averagePatch(right+10,y,3,6);
            int span=Math.max(1,right-left);
            for(int x=left;x<=right;x++) {
                int orig=image.getRGB(x,y);
                int r=(orig>>16)&255,g=(orig>>8)&255,b=orig&255;
                int bg=blend(sampleL,sampleR,(x-left)/(double)span);
                int br=(bg>>16)&255,bgc=(bg>>8)&255,bb=bg&255;
                int lum=(r+g+b)/3,bgLum=(br+bgc+bb)/3;
                int sat=Math.max(r,Math.max(g,b))-Math.min(r,Math.min(g,b));
                double darkness=clamp((bgLum-lum+10)/38.0);
                double grayness=clamp((36-sat)/26.0);
                double edgeDist=1.0-Math.abs((x-cx)/hw);
                double mask=clamp(edgeDist*2.6)*clamp(Math.max(darkness,darkness*0.6+grayness*0.55));
                if(mask>0.04) {
                    int grain=(int)(4.0*Math.sin(x*0.43+y*0.61)+3.0*Math.cos(x*0.21-y*0.37));
                    int nr=Math.max(0,Math.min(255,br+grain));
                    int ng=Math.max(0,Math.min(255,bgc+grain));
                    int nb=Math.max(0,Math.min(255,bb+grain));
                    int textured=0xff000000|(nr<<16)|(ng<<8)|nb;
                    image.setRGB(x,y,blend(orig,textured,mask));
                }
            }
        }
        restoredBackground=true;
    }

    private int averagePatch(int cx,int cy,int rx,int ry) {
        int w=image.getWidth(),h=image.getHeight();
        int r=0,g=0,b=0,n=0;
        for(int y=Math.max(0,cy-ry);y<=Math.min(h-1,cy+ry);y++) {
            for(int x=Math.max(0,cx-rx);x<=Math.min(w-1,cx+rx);x++) {
                int c=image.getRGB(x,y);
                r+=(c>>16)&255; g+=(c>>8)&255; b+=c&255; n++;
            }
        }
        if(n==0) return image.getRGB(Math.max(0,Math.min(w-1,cx)),Math.max(0,Math.min(h-1,cy)));
        return 0xff000000|((r/n)<<16)|((g/n)<<8)|(b/n);
    }

    private void restoreFlagRegions(String mapId) {
        int[][] boxes=STATIC_FLAGS.get(mapId);
        if(boxes==null) return;
        int w=image.getWidth(),h=image.getHeight();
        for(int[] box:boxes) {
            // 1. Erase static flag cloth
            int x1=Math.max(0,box[0]-5),y1=Math.max(2,box[1]-6);
            int x2=Math.min(w-1,box[2]+5),y2=Math.min(h-3,box[3]+5);
            int span=Math.max(1,y2-y1);
            for(int x=x1;x<=x2;x++) {
                int top=image.getRGB(x,Math.max(0,y1-4));
                int bot=image.getRGB(x,Math.min(h-1,y2+4));
                for(int y=y1;y<=y2;y++) {
                    image.setRGB(x,y,blend(top,bot,(y-y1)/(double)span));
                }
            }
            // 2. Erase the vertical flagpole shaft (cán cờ) below the flag using horizontal blend
            int flagH=box[3]-box[1];
            int poleExtra=flagH>=22?76:46;
            int px1=Math.max(4,box[0]-7),px2=Math.min(w-5,box[0]+7);
            int py1=Math.max(0,box[1]-10),py2=Math.min(h-1,box[3]+poleExtra);
            int pSpan=Math.max(1,px2-px1);
            for(int y=py1;y<=py2;y++) {
                int leftRgb=image.getRGB(Math.max(0,px1-3),y);
                int rightRgb=image.getRGB(Math.min(w-1,px2+3),y);
                for(int x=px1;x<=px2;x++) {
                    image.setRGB(x,y,blend(leftRgb,rightRgb,(x-px1)/(double)pSpan));
                }
            }
        }
    }

    private InputStream open(String resource) throws IOException {
        InputStream stream=getClass().getResourceAsStream(resource);
        if(stream!=null) return stream;
        return new FileInputStream("src"+resource);
    }

    public void drawPreview(Graphics2D g,GameMap map,int x,int y,int w,int h) {
        activate(map);
        BufferedImage themed=ui.SkinTint.themeMap(image,map.getId(),ui.BattlefieldArt.getActiveSkin());
        g.drawImage(themed,imageTransform(x,y,w,h),null);
    }

    private AffineTransform imageTransform(int x,int y,int w,int h) {
        double scale=Math.min(w/(double)image.getWidth(),h/(double)image.getHeight());
        AffineTransform transform=AffineTransform.getTranslateInstance(
            x+(w-image.getWidth()*scale)/2,y+(h-image.getHeight()*scale)/2);
        transform.scale(scale,scale);
        return transform;
    }

    public void draw(Graphics2D g,GameMap map,TowerSlot hovered,TowerSlot selected,boolean debug) {
        drawPreview(g,map,0,0,GameMap.WIDTH,GameMap.HEIGHT);
        drawOverlay(g,map,debug);
    }

    public void drawOverlay(Graphics2D g,GameMap map,boolean debug) {
        if(debug) {
            for(Path path:map.getPaths()) drawPath(g,path,new Color(255,213,103),true);
            for(TowerSlot slot:map.getTowerSlots()) {
                mark(g,slot.getPosition(),slot.canBuildBarracks()?Color.ORANGE:Color.WHITE,4);
            }
        }
        Graphics2D layer=null;
        for(TowerSlot slot:map.getTowerSlots()) {
            SlotEffect effect=effects.get(slot);
            if(effect==null||effect.visibility==0) continue;
            if(layer==null) layer=(Graphics2D)g.create();
            highlight(layer,effect);
        }
        if(layer!=null) layer.dispose();
    }

    private SlotEffect makeEffect(GameMap map,TowerSlot slot) {
        Point2D.Double center=slot.getPosition();
        double rx=slot.getRadius();
        double ry=rx*0.53;
        PaintedRim rim=map.getId().equals("dien-bien")?DIEN_BIEN_RIMS.get(slot.getId()):null;
        if(rim!=null) {
            var transform=imageTransform(0,0,GameMap.WIDTH,GameMap.HEIGHT);
            double scale=transform.getScaleX();
            center.setLocation((rim.left+rim.right)/2,(rim.top+rim.bottom)/2);
            transform.transform(center,center);
            rx=(rim.right-rim.left)*scale/2;
            ry=(rim.bottom-rim.top)*scale/2;
        }

        Shape[] diamonds=new Shape[4];
        Point2D.Double[] points=new Point2D.Double[4*25];
        Point2D.Double[] normals=new Point2D.Double[points.length];
        int index=0;
        for(int quadrant=0;quadrant<360;quadrant+=90) {
            for(int degree=quadrant+21;degree<=quadrant+69;degree+=2) {
                double angle=Math.toRadians(degree);
                double c=Math.cos(angle),s=Math.sin(angle);
                double nx=c/rx,ny=s/ry,length=Math.hypot(nx,ny);
                Point2D.Double normal=new Point2D.Double(nx/length,ny/length);
                Point2D.Double point=new Point2D.Double(center.x+rx*c+RIM_GAP*normal.x,
                    center.y+ry*s+RIM_GAP*normal.y);
                points[index]=point;
                normals[index++]=normal;
                if(degree==quadrant+45) diamonds[quadrant/90]=makeDiamond(point,angle,ry/rx);
            }
        }
        GroundPatch ground=rim==null?null:paintBareSoil(rim,slot.getId().hashCode());
        return new SlotEffect(diamonds,points,normals,center.x,center.y,ground);
    }

    private static Shape makeDiamond(Point2D.Double p,double angle,double squash) {
        Path2D shape=new Path2D.Double();
        double tx=-Math.sin(angle)*5.6,ty=Math.cos(angle)*5.6*squash;
        double nx=Math.cos(angle)*6.0,ny=Math.sin(angle)*6.0*squash;
        shape.moveTo(p.x+tx,p.y+ty);
        shape.lineTo(p.x+nx,p.y+ny);
        shape.lineTo(p.x-tx,p.y-ty);
        shape.lineTo(p.x-nx,p.y-ny);
        shape.closePath();
        return shape;
    }

    private static BasicStroke roundStroke(float width) {
        return new BasicStroke(width,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND);
    }

    private static void highlight(Graphics2D g,SlotEffect effect) {
        float alpha=ease(effect.visibility);
        float selection=ease(effect.selection);
        Shape ornament=effect.ornaments[Math.round(selection*STYLE_STEPS)];

        g.setComposite(AlphaComposite.SrcOver.derive(alpha));
        g.setColor(GOLD_FILL);
        g.fill(ornament);

        g.setComposite(AlphaComposite.SrcOver.derive(alpha*(0.5f+0.3f*selection)));
        g.setStroke(roundStroke(0.35f+0.30f*selection));
        g.setColor(GOLD_EDGE);
        g.draw(ornament);
    }

    private static float ease(double value) {
        return (float)(value*value*(3-2*value));
    }

    public static void drawPath(Graphics2D g,Path path,Color color,boolean waypoints) {
        g.setColor(color);
        g.setStroke(new BasicStroke(2));
        path.draw(g);
        if(waypoints)
            for(Point2D.Double p:path.getWaypoints()) mark(g,p,color,3);
    }

    private static final Font LABEL_FONT=new Font(Font.SANS_SERIF,Font.BOLD,12);

    public static void mark(Graphics2D g,Point2D.Double p,Color color,int r) {
        g.setColor(color);
        g.fillOval((int)p.x-r,(int)p.y-r,2*r,2*r);
    }

    public static void label(Graphics2D g,String text,Point2D.Double p,Color color) {
        g.setFont(LABEL_FONT);
        g.setColor(new Color(24,27,17,220));
        g.fillRoundRect((int)p.x+5,(int)p.y-17,g.getFontMetrics().stringWidth(text)+8,17,6,6);
        g.setColor(color);
        g.drawString(text,(int)p.x+9,(int)p.y-4);
    }
}
