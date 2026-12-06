package ui;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

/** Filter transparent artwork before minification, including pixels skipped by single-pass sampling. */
final class SpriteScale {
    private SpriteScale() {}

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
