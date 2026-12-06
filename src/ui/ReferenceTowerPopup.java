package ui;

import entities.Tower;
import entities.TowerType;
import java.awt.*;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import javax.imageio.ImageIO;

/** The artwork is supplied by the popup reference. Only live values and interaction states are drawn. */
final class ReferenceTowerPopup {
    static final int WIDTH=316,HEIGHT=281;
    static final int ROSTER_WIDTH=204,ROSTER_HEIGHT=268;
    private static final double SCALE=.54;
    private static final Color GOLD=new Color(251,224,159);
    private static final Color INK=new Color(57,37,20);
    private static final Color DISABLED=new Color(29,27,23,142);
    private static final Color HIGHLIGHT=new Color(255,221,100);
    private static final Font VALUE=new Font(Font.SERIF,Font.BOLD,18);
    private static final BasicStroke EDGE=new BasicStroke(2);
    private static final BufferedImage GUN=load("machine-gun");
    private static final BufferedImage STANDARD=load("tower");
    private static final BufferedImage BARRACKS=load("barracks");
    private static final BufferedImage ROSTER=resize(read("/resources/ui/tower/barracks-roster.png"),
        ROSTER_WIDTH,ROSTER_HEIGHT);
    private static final BufferedImage MORTAR=loadArt("mortar");
    private static final BufferedImage ARTILLERY=loadArt("artillery");
    private static final BufferedImage RADAR=loadArt("radar_anti_air");

    private ReferenceTowerPopup() {}

    // Calling this on the loader thread initializes the popup images before the first click.
    static void prepare() {}

    static Rectangle bounds(Rectangle panel,int x,int y,int w,int h) {
        return new Rectangle(panel.x+scale(x),panel.y+scale(y),scale(w),scale(h));
    }

    static void draw(Graphics2D g,Rectangle panel,Tower tower) {
        TowerType type=tower.getType();
        g.drawImage(type.isBarracks()?BARRACKS:type==TowerType.MACHINE_GUN?GUN:STANDARD,panel.x,panel.y,null);
        BufferedImage portrait=switch(type) {
            case MORTAR_82 -> MORTAR;
            case ARTILLERY_105 -> ARTILLERY;
            case RADAR -> RADAR;
            default -> null;
        };
        if(portrait!=null) {
            int x=panel.x+scale(160)-portrait.getWidth()/2;
            int y=panel.y+scale(293)-portrait.getHeight();
            g.drawImage(portrait,x,y,null);
        }
    }

    static void stats(Graphics2D g,Rectangle p,Tower tower) {
        value(g,p,Integer.toString(tower.getDamage()),434,150);
        value(g,p,Integer.toString((int)tower.getRange()),434,211);
        value(g,p,tower.getHp()+"/"+tower.getMaxHp(),443,270);
        health(g,p,375,283,139,tower.getHp()/(double)tower.getMaxHp());
    }

    static void troops(Graphics2D g,Rectangle p,Tower tower,int alive,int squadSize) {
        value(g,p,alive+"/"+squadSize,444,145);
        value(g,p,tower.getHp()+"/"+tower.getMaxHp(),444,201);
        health(g,p,375,211,141,tower.getHp()/(double)tower.getMaxHp());
    }

    static void roster(Graphics2D g,Rectangle panel) {
        g.drawImage(ROSTER,panel.x,panel.y,null);
    }

    static void price(Graphics2D g,Rectangle p,String value,int index) {
        value(g,p,value,160+index*158,424);
    }

    static void response(Graphics2D g,Rectangle bounds,Point2D pointer,boolean enabled,boolean pressed) {
        boolean hover=pointer!=null&&bounds.contains(pointer);
        if(enabled&&!hover) return;
        int x=bounds.x,y=bounds.y,w=bounds.width,h=bounds.height;
        int cut=Math.min(w,h)/7;
        Polygon clipped=new Polygon(new int[]{x+cut,x+w-cut,x+w,x+w,x+w-cut,x+cut,x,x},
            new int[]{y,y,y+cut,y+h-cut,y+h,y+h,y+h-cut,y+cut},8);
        g.setColor(enabled?new Color(255,214,83,pressed?123:45):DISABLED);
        g.fill(clipped);
        if(enabled) {
            Stroke previous=g.getStroke();
            g.setStroke(EDGE);
            g.setColor(HIGHLIGHT);
            g.draw(clipped);
            g.setStroke(previous);
        }
    }

    private static void value(Graphics2D g,Rectangle p,String text,int x,int y) {
        value(g,text,p.x+scale(x),p.y+scale(y));
    }

    static void value(Graphics2D g,String text,int x,int y) {
        UiPaint.centered(g,text,x+1,y+1,VALUE,INK);
        UiPaint.centered(g,text,x,y,VALUE,GOLD);
    }

    private static void health(Graphics2D g,Rectangle p,int x,int y,int width,double amount) {
        int px=p.x+scale(x),py=p.y+scale(y),w=scale(width),h=scale(13);
        g.setColor(new Color(35,26,15));g.fillRoundRect(px,py,w,h,h,h);
        int fill=(int)Math.round((w-2)*amount);
        if(fill>0) {
            g.setPaint(new GradientPaint(0,py,new Color(199,215,117),0,py+h,new Color(111,137,50)));
            g.fillRoundRect(px+1,py+1,fill,h-2,h-2,h-2);
        }
    }

    private static int scale(int value) { return (int)Math.round(value*SCALE); }

    private static BufferedImage load(String name) {
        return resize(read("/resources/ui/tower/"+name+".png"),WIDTH,HEIGHT);
    }

    private static BufferedImage loadArt(String name) {
        BufferedImage source=read("/resources/models/"+name+".png");
        double scale=Math.min(111.0/source.getWidth(),101.0/source.getHeight());
        return resize(source,(int)Math.round(source.getWidth()*scale),(int)Math.round(source.getHeight()*scale));
    }

    private static BufferedImage read(String path) {
        try(var stream=ReferenceTowerPopup.class.getResourceAsStream(path)) {
            if(stream==null) throw new IOException(path);
            return ImageIO.read(stream);
        } catch(IOException e) {
            throw new IllegalStateException("Missing tower popup artwork",e);
        }
    }

    private static BufferedImage resize(BufferedImage source,int width,int height) {
        BufferedImage result=new BufferedImage(width,height,BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g=result.createGraphics();
        UiPaint.quality(g);
        g.drawImage(source,0,0,width,height,null);
        g.dispose();
        return result;
    }
}
