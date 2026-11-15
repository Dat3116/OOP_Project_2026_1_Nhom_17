package game;

import java.awt.Graphics2D;
import java.awt.geom.Point2D;
import map.GameMap;

public final class Viewport {
    private final double scale,offsetX,offsetY;
    public Viewport(int width,int height) {
        scale=Math.min(Math.max(1,width)/(double)GameMap.WIDTH,Math.max(1,height)/(double)GameMap.HEIGHT);
        offsetX=(width-GameMap.WIDTH*scale)/2;
        offsetY=(height-GameMap.HEIGHT*scale)/2;
    }
    public double getScale() { return scale; }
    public Point2D.Double toGame(double screenX,double screenY) {
        double x=(screenX-offsetX)/scale,y=(screenY-offsetY)/scale;
        if(x<0||y<0||x>=GameMap.WIDTH||y>=GameMap.HEIGHT) return null;
        return new Point2D.Double(x,y);
    }
    public Point2D.Double toScreen(double x,double y) {
        return new Point2D.Double(offsetX+x*scale,offsetY+y*scale);
    }
    public void apply(Graphics2D g) {
        g.translate(offsetX,offsetY);
        g.scale(scale,scale);
        g.clipRect(0,0,GameMap.WIDTH,GameMap.HEIGHT);
    }
}
