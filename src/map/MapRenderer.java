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

    private final Map<TowerSlot,SlotEffect> effects=new HashMap<>();

    private record PaintedRim(double left,double top,double right,double bottom) {}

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
        private final Shape hoverShape,selectedShape;
        private final Shape[] diamonds;
        private final Point2D.Double[] points,normals;
        private final int pointsPerArc;
        private double visibility,selection;

        private SlotEffect(Shape[] diamonds,Point2D.Double[] points,Point2D.Double[] normals) {
            this.diamonds=diamonds;
            this.points=points;
            this.normals=normals;
            pointsPerArc=points.length/diamonds.length;
            hoverShape=makeBands(HOVER_WIDTH);
            selectedShape=makeOrnament(1);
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

    public void prepare(GameMap map) {
        String resource=map.getBackgroundResource();
        try(InputStream stream=open(resource)) {
            image=ImageIO.read(stream);
            if(image==null) throw new IOException("Invalid PNG");
            restoredBackground=false;
            if(AmbientEffects.ENABLE_AMBIENT_EFFECTS&&map.getId().equals("dien-bien"))
                restoreSmokeRegion();
            for(TowerSlot slot:map.getTowerSlots())
                effects.computeIfAbsent(slot,key->makeEffect(map,key));
        } catch(IOException e) {
            throw new IllegalStateException("Không mở được ảnh bản đồ "+resource,e);
        }
    }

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

    private InputStream open(String resource) throws IOException {
        InputStream stream=getClass().getResourceAsStream(resource);
        if(stream!=null) return stream;
        return new FileInputStream("src"+resource);
    }

    public void drawPreview(Graphics2D g,GameMap map,int x,int y,int w,int h) {
        double scale=Math.min(w/(double)image.getWidth(),h/(double)image.getHeight());
        AffineTransform transform=AffineTransform.getTranslateInstance(
            x+(w-image.getWidth()*scale)/2,y+(h-image.getHeight()*scale)/2);
        transform.scale(scale,scale);
        g.drawImage(image,transform,null);
    }

    public void draw(Graphics2D g,GameMap map,TowerSlot hovered,TowerSlot selected,boolean debug) {
        drawPreview(g,map,0,0,GameMap.WIDTH,GameMap.HEIGHT);
        drawOverlay(g,map,hovered,selected,debug);
    }

    public void drawOverlay(Graphics2D g,GameMap map,TowerSlot hovered,TowerSlot selected,boolean debug) {
        if(debug) {
            for(Path path:map.getPaths()) drawPath(g,path,new Color(255,213,103),true);
            for(TowerSlot slot:map.getTowerSlots()) {
                mark(g,slot.getPosition(),slot.canBuildBarracks()?Color.ORANGE:Color.WHITE,4);
                label(g,slot.getId(),slot.getPosition(),Color.WHITE);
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
            double scale=Math.min(GameMap.WIDTH/(double)image.getWidth(),GameMap.HEIGHT/(double)image.getHeight());
            double x=(GameMap.WIDTH-image.getWidth()*scale)/2;
            double y=(GameMap.HEIGHT-image.getHeight()*scale)/2;
            center.setLocation(x+(rim.left+rim.right)*scale/2,y+(rim.top+rim.bottom)*scale/2);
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
        return new SlotEffect(diamonds,points,normals);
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
        Shape ornament=effect.hoverShape;
        if(selection>=1) ornament=effect.selectedShape;
        else if(selection>0) ornament=effect.makeOrnament(selection);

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
