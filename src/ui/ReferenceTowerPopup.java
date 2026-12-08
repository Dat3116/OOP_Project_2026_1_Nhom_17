package ui;

import entities.Tower;
import entities.TowerType;
import java.awt.*;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import javax.imageio.ImageIO;
import render.BattlefieldArt;

/** Shared upgrade panel with cached battlefield portraits and live tower stats. */
final class ReferenceTowerPopup {
    static final int WIDTH=316,HEIGHT=281;
    private static final double SCALE=.54;
    private static final Color GOLD=new Color(251,224,159);
    private static final Color INK=new Color(57,37,20);
    private static final Color DISABLED=new Color(29,27,23,142);
    private static final Color HIGHLIGHT=new Color(255,221,100);
    private static final Font VALUE=new Font(Font.SERIF,Font.BOLD,18);
    private static final BasicStroke EDGE=new BasicStroke(2);
    private static final ConcurrentHashMap<TowerType,BufferedImage> PORTRAITS=new ConcurrentHashMap<>();

    private static final class StandardPanel {
        static final BufferedImage IMAGE=loadPanel(false);
    }

    private static final class ScoutPanel {
        static final BufferedImage IMAGE=loadPanel(true);
    }

    private ReferenceTowerPopup() {}

    static void prepare() { prepare(List.of(TowerType.values())); }

    static void prepare(List<TowerType> towers) {
        for(TowerType type:towers) {
            panel(type);
            portrait(type);
        }
    }

    static Rectangle bounds(Rectangle panel,int x,int y,int w,int h) {
        return new Rectangle(panel.x+scale(x),panel.y+scale(y),scale(w),scale(h));
    }

    static void draw(Graphics2D g,Rectangle panel,Tower tower) {
        TowerType type=tower.getType();
        g.drawImage(panel(type),panel.x,panel.y,null);
        BufferedImage portrait=portrait(type);
        int x=panel.x+scale(160)-portrait.getWidth()/2;
        int y=panel.y+scale(293)-portrait.getHeight();
        g.drawImage(portrait,x,y,null);
    }

    static void stats(Graphics2D g,Rectangle p,Tower tower) {
        String range=Integer.toString((int)tower.getRange());
        TowerType type=tower.getType();
        if(type.isScoutRadar()) {
            TowerType.Level stats=type.stats(tower.getLevel());
            value(g,p,UiPaint.seconds(stats.interval()),434,141);
            value(g,p,range,434,182);
            value(g,p,UiPaint.seconds(stats.detectionMemorySeconds()),434,223);
        } else {
            value(g,p,Integer.toString(tower.getDamage()),434,150);
            value(g,p,range,434,211);
        }
        value(g,p,tower.getHp()+"/"+tower.getMaxHp(),443,270);
        health(g,p,375,283,139,tower.getHp()/(double)tower.getMaxHp());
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

    private static void value(Graphics2D g,String text,int x,int y) {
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

    private static BufferedImage loadPanel(boolean scout) {
        BufferedImage image=read("/resources/ui/towers/tower.png");
        if(scout) {
            Graphics2D g=image.createGraphics();
            g.drawImage(read("/resources/ui/towers/scout-stats.png"),282,107,null);
            g.dispose();
        }
        return resize(image,WIDTH,HEIGHT);
    }

    private static BufferedImage panel(TowerType type) {
        return type.isScoutRadar()?ScoutPanel.IMAGE:StandardPanel.IMAGE;
    }

    private static BufferedImage portrait(TowerType type) {
        return PORTRAITS.computeIfAbsent(type,key->BattlefieldArt.popupPortrait(key,111,101));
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
