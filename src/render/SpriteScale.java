package render;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

/** Filter transparent artwork before minification, including pixels skipped by single-pass sampling. */
final class SpriteScale {
    private SpriteScale() {}

    record Frame(BufferedImage image,int left,int top) {
        void draw(Graphics2D g,int x,int y) { g.drawImage(image,x+left,y+top,null); }
    }

    static Frame trim(BufferedImage image,int left,int top) {
        int minX=image.getWidth(),minY=image.getHeight(),maxX=-1,maxY=-1;
        for(int y=0;y<image.getHeight();y++) for(int x=0;x<image.getWidth();x++) {
            if((image.getRGB(x,y)>>>24)==0) continue;
            minX=Math.min(minX,x);minY=Math.min(minY,y);maxX=Math.max(maxX,x);maxY=Math.max(maxY,y);
        }
        if(maxX<minX) return new Frame(image.getSubimage(0,0,1,1),left,top);
        minX=Math.max(0,minX-2);minY=Math.max(0,minY-2);
        maxX=Math.min(image.getWidth()-1,maxX+2);maxY=Math.min(image.getHeight()-1,maxY+2);
        return new Frame(image.getSubimage(minX,minY,maxX-minX+1,maxY-minY+1),left+minX,top+minY);
    }

    static BufferedImage resize(BufferedImage source,int width,int height) {
        BufferedImage current=source;
        while(current.getWidth()>=2*width && current.getHeight()>=2*height) {
            current=pass(current,(current.getWidth()+1)/2,(current.getHeight()+1)/2,
                RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        }
        if(current.getWidth()==width && current.getHeight()==height) return current;
        return pass(current,width,height,RenderingHints.VALUE_INTERPOLATION_BICUBIC);
    }

    private static BufferedImage pass(BufferedImage source,int w,int h,Object filter) {
        var image=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g=image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,filter);
        g.drawImage(source,0,0,w,h,null);
        g.dispose();
        return image;
    }
}
