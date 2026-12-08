package ui;

import java.awt.*;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.awt.image.RescaleOp;
import java.io.*;
import javax.imageio.ImageIO;

final class PaintedSkin {
    private static final BufferedImage PANEL=load("popup.png",true);
    private static final BufferedImage BUTTON=load("button-painted.png",true);
    private static final BufferedImage WOOD=load("header.png",true);
    private static final BufferedImage LOGO=load("logo.png",true);
    private static final BufferedImage BACKGROUND=load("menu-background.jpg",false);
    private static final BufferedImage ART=load("difficulty-art.jpg",false);
    private static final BufferedImage CARD=load("card-frame.png",true);
    private static final BufferedImage KNOB=load("slider-knob.png",true);
    private PaintedSkin() {}

    private static BufferedImage load(String name,boolean trim) {
        String path="/resources/ui/"+name;
        try {
            InputStream resource=PaintedSkin.class.getResourceAsStream(path);
            try(InputStream stream=resource!=null?resource:new FileInputStream("src"+path)) {
                BufferedImage image=ImageIO.read(stream);
                if(image==null) throw new IOException("Invalid UI image");
                if(!trim) return image;
                int left=image.getWidth(),top=image.getHeight(),right=-1,bottom=-1;
                for(int y=0;y<image.getHeight();y++) for(int x=0;x<image.getWidth();x++) {
                    if((image.getRGB(x,y)>>>24)<16) continue;
                    left=Math.min(left,x);right=Math.max(right,x);
                    top=Math.min(top,y);bottom=Math.max(bottom,y);
                }
                if(right<left) throw new IOException("Empty UI image");
                return image.getSubimage(left,top,right-left+1,bottom-top+1);
            }
        } catch(IOException e) { throw new IllegalStateException("Cannot load "+path,e); }
    }

    static BufferedImage background() { return BACKGROUND; }
    static BufferedImage logo(int w,int h) { return LOGO; }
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
    static BufferedImage face(String label,int w,int h,boolean card,boolean hover) {
        if(!card) {
            BufferedImage face=buttonAtScale(w,h,hover,2);
            if(label.equals("Thoát game")) new RescaleOp(new float[]{1.28f,.74f,.75f,1},new float[]{4,0,0,0},null).filter(face,face);
            if(label.equals("Bắt đầu")) new RescaleOp(new float[]{1.17f,1.07f,.85f,1},new float[]{3,1,0,0},null).filter(face,face);
            return face;
        }
        BufferedImage result=new BufferedImage(w*2,h*2,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=result.createGraphics();UiPaint.quality(g);g.scale(2,2);
        int index=label.equals("Dễ")?0:label.equals("Thường")?1:label.equals("Khó")?2:3;
        int artIdx=Math.min(2,index);
        int part=ART.getWidth()/3,artHeight=Math.min(ART.getHeight(),(int)(part*(h-20.0)/(w-20)));
        int top=(ART.getHeight()-artHeight)/2;
        g.drawImage(ART,9,9,w-9,h-9,artIdx*part,top,(artIdx+1)*part,top+artHeight,null);
        if(index==3) {
            g.setColor(new Color(88,26,22,78));
            g.fillRect(9,9,w-18,h-18);
        }
        g.setPaint(new GradientPaint(0,10,new Color(38,57,22,245),0,h*.55f,new Color(38,57,22,0)));
        g.fillRect(9,9,w-18,h-18);
        g.setPaint(new GradientPaint(0,h-88,new Color(30,45,18,0),0,h-22,new Color(30,45,18,245)));
        g.fillRect(9,h-88,w-18,79);
        g.drawImage(CARD,0,0,w,h,null);
        for(int i=0;i<=index;i++) star(g,w/2+(i-index/2.0)*(index==3?21:24),64);
        String[] notes=index==0?new String[]{"Địch xuất hiện thưa","Xây tháp tự do"}:
            index==1?new String[]{"Nhịp địch tiêu chuẩn","Giới hạn theo loại tháp"}:
            index==2?new String[]{"Địch 3 nhánh dồn dập","Giới hạn 10 tháp"}:
                new String[]{"Bản đồ trận cuối","Giới hạn theo loại tháp"};
        UiPaint.display(g,notes[0],w/2,h-41,13);UiPaint.display(g,notes[1],w/2,h-23,13);
        g.dispose();
        if(hover) new RescaleOp(new float[]{1.10f,1.10f,1.06f,1},new float[]{1,1,0,0},null).filter(result,result);
        return result;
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
    private static void star(Graphics2D g,double x,double y) {
        Path2D shape=new Path2D.Double();
        for(int i=0;i<10;i++) {
            double angle=-Math.PI/2+i*Math.PI/5,r=i%2==0?10:4.5;
            double px=x+Math.cos(angle)*r,py=y+Math.sin(angle)*r;
            if(i==0) shape.moveTo(px,py);else shape.lineTo(px,py);
        }
        shape.closePath();g.setColor(new Color(52,33,12));g.setStroke(new BasicStroke(2));g.draw(shape);
        g.setColor(new Color(247,212,120));g.fill(shape);
    }
    private static BufferedImage resize(BufferedImage source,int w,int h) {
        BufferedImage image=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);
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
