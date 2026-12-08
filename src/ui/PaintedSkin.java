package ui;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.awt.image.RescaleOp;
import java.io.*;
import javax.imageio.ImageIO;

final class PaintedSkin {
    private static final BufferedImage PANEL=load("components/popup.png",true);
    private static final BufferedImage BUTTON=load("components/button-painted.png",true);
    private static final BufferedImage WOOD=load("components/header.png",true);
    private static final BufferedImage LOGO=load("icons/logo.png",true);
    private static final BufferedImage BACKGROUND=load("backgrounds/menu-background.jpg",false);
    private static final BufferedImage KNOB=load("components/slider-knob.png",true);
    private PaintedSkin() {}

    private static BufferedImage load(String name,boolean trim) {
        String path="/resources/ui/"+name;
        try {
            try(InputStream stream=PaintedSkin.class.getResourceAsStream(path)) {
                if(stream==null) throw new IOException("Missing "+path);
                BufferedImage image=ImageIO.read(stream);
                if(image==null) throw new IOException("Invalid UI image");
                if(!trim) return image;
                int left=image.getWidth(),top=image.getHeight(),right=-1,bottom=-1;
                int[] row=new int[image.getWidth()];
                for(int y=0;y<image.getHeight();y++) {
                    image.getRGB(0,y,row.length,1,row,0,row.length);
                    for(int x=0;x<row.length;x++) if((row[x]>>>24)>=16) {
                        left=Math.min(left,x);right=Math.max(right,x);
                        top=Math.min(top,y);bottom=Math.max(bottom,y);
                    }
                }
                if(right<left) throw new IOException("Empty UI image");
                return image.getSubimage(left,top,right-left+1,bottom-top+1);
            }
        } catch(IOException e) { throw new IllegalStateException("Cannot load "+path,e); }
    }

    static BufferedImage background() { return BACKGROUND; }
    static BufferedImage logo() { return LOGO; }
    static BufferedImage panel(int w,int h) { return resize(PANEL,w,h); }
    static BufferedImage wood(int w,int h) {
        return slice(WOOD,w,h,WOOD.getWidth()/8,WOOD.getHeight()/5,30,12);
    }
    static BufferedImage button(int w,int h,boolean hover) { return buttonAtScale(w,h,hover,1); }
    private static BufferedImage buttonAtScale(int w,int h,boolean hover,int scale) {
        BufferedImage result=slice(BUTTON,w*scale,h*scale,BUTTON.getWidth()/8,BUTTON.getHeight()/4,
            Math.min(24,w/6)*scale,Math.min(13,h/4)*scale);
        if(hover) new RescaleOp(new float[]{1.16f,1.16f,1.10f,1},new float[]{2,2,0,0},null).filter(result,result);
        return result;
    }
    private static final class DifficultyArt {
        private static final BufferedImage ATLAS=load("previews/difficulty-cards.png",false);
    }

    static BufferedImage difficultyCard(int index,int w,int h,boolean hover) {
        return DifficultyArt.ATLAS.getSubimage(index*w*2,hover?h*2:0,w*2,h*2);
    }

    static BufferedImage face(String label,int w,int h) {
        BufferedImage face=buttonAtScale(w,h,false,2);
        if(label.equals("Thoát game")) new RescaleOp(new float[]{1.28f,.74f,.75f,1},new float[]{4,0,0,0},null).filter(face,face);
        if(label.equals("Bắt đầu")) new RescaleOp(new float[]{1.17f,1.07f,.85f,1},new float[]{3,1,0,0},null).filter(face,face);
        return face;
    }

    static BufferedImage highlight(BufferedImage face) {
        return new RescaleOp(new float[]{1.16f,1.16f,1.10f,1},new float[]{2,2,0,0},null).filter(face,null);
    }

    static BufferedImage knob(int size) { return resize(KNOB,size,size); }
    static BufferedImage track(int w,int h,boolean filled) {
        BufferedImage result=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=result.createGraphics();UiPaint.quality(g);
        g.setColor(new Color(41,25,10));g.fillRoundRect(0,0,w,h,h,h);
        g.setPaint(new GradientPaint(0,0,new Color(236,201,132),0,h,new Color(116,76,31)));
        g.fillRoundRect(1,1,w-2,h-2,h-2,h-2);
        g.setColor(new Color(49,30,13));g.fillRoundRect(4,4,w-8,h-8,h-8,h-8);
        if(filled) {
            g.setClip(new java.awt.geom.RoundRectangle2D.Double(4,4,w-8,h-8,h-8,h-8));
            g.drawImage(BUTTON,4,4,w-4,h-4,BUTTON.getWidth()/4,BUTTON.getHeight()/3,
                BUTTON.getWidth()*3/4,BUTTON.getHeight()*2/3,null);
        }
        g.dispose();return result;
    }
    static BufferedImage resize(BufferedImage source,int w,int h) {
        BufferedImage image=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g=image.createGraphics();UiPaint.quality(g);g.drawImage(source,0,0,w,h,null);g.dispose();return image;
    }
    private static BufferedImage slice(BufferedImage source,int w,int h,int sx,int sy,int dx,int dy) {
        BufferedImage result=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=result.createGraphics();UiPaint.quality(g);
        int[] fromX={0,sx,source.getWidth()-sx,source.getWidth()};
        int[] fromY={0,sy,source.getHeight()-sy,source.getHeight()};
        int[] toX={0,dx,w-dx,w},toY={0,dy,h-dy,h};
        for(int y=0;y<3;y++) for(int x=0;x<3;x++)
            g.drawImage(source,toX[x],toY[y],toX[x+1],toY[y+1],
                fromX[x],fromY[y],fromX[x+1],fromY[y+1],null);
        g.dispose();return result;
    }
}
