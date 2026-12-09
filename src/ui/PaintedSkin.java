package ui;

import java.awt.*;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.awt.image.RescaleOp;
import java.io.*;
import javax.imageio.ImageIO;

final class PaintedSkin {
    private static final BufferedImage BUTTON=load("button-painted.png",true);
    private static final BufferedImage LOGO=load("logo.png",true);
    private static final BufferedImage BACKGROUND=load("menu-background.jpg",false);
    private static final BufferedImage ART=load("difficulty-art.jpg",false);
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
    static BufferedImage panel(int w,int h) { return cartoonPanel(w,h); }
    static BufferedImage wood(int w,int h) { return cartoonRibbon(w,h); }

    private static BufferedImage cartoonPanel(int w,int h) {
        BufferedImage img=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=img.createGraphics();
        UiPaint.quality(g);
        // Drop shadow
        g.setColor(new Color(10,16,28,125));
        g.fillRoundRect(5,8,w-10,h-10,28,28);
        // Dark cartoon wood outline
        g.setColor(new Color(44,26,14));
        g.fillRoundRect(2,2,w-4,h-6,26,26);
        // Rich warm oak wood frame
        g.setPaint(new GradientPaint(0,4,new Color(168,108,52),0,h-6,new Color(104,60,26)));
        g.fillRoundRect(6,6,w-12,h-14,22,22);
        // Glossy wood top highlight
        g.setColor(new Color(232,184,104,135));
        g.setStroke(new BasicStroke(2f));
        g.drawRoundRect(8,8,w-16,h-18,20,20);
        // Cream warm storybook parchment interior
        g.setPaint(new GradientPaint(0,18,new Color(252,243,218),0,h-20,new Color(234,218,182)));
        g.fillRoundRect(18,18,w-36,h-38,16,16);
        g.setColor(new Color(156,112,58,180));
        g.setStroke(new BasicStroke(2f));
        g.drawRoundRect(18,18,w-36,h-38,16,16);
        // Cute cartoon golden brass corner bolts
        int[][] bolts={{14,14},{w-14,14},{14,h-16},{w-14,h-16}};
        for(int[] b:bolts) {
            g.setColor(new Color(52,30,14));
            g.fillOval(b[0]-8,b[1]-8,16,16);
            g.setPaint(new GradientPaint(b[0]-6,b[1]-6,new Color(255,236,142),b[0]+6,b[1]+6,new Color(196,132,36)));
            g.fillOval(b[0]-6,b[1]-6,12,12);
            g.setColor(new Color(255,252,224));
            g.fillOval(b[0]-3,b[1]-4,4,3);
        }
        g.dispose();
        return img;
    }

    private static BufferedImage cartoonRibbon(int w,int h) {
        BufferedImage img=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=img.createGraphics();
        UiPaint.quality(g);
        g.setColor(new Color(12,18,32,120));
        g.fillRoundRect(4,6,w-8,h-6,22,22);
        g.setColor(new Color(38,24,14));
        g.fillRoundRect(2,2,w-4,h-6,20,20);
        g.setPaint(new GradientPaint(0,4,new Color(62,118,184),0,h-8,new Color(32,68,118)));
        g.fillRoundRect(5,5,w-10,h-12,17,17);
        g.setPaint(new GradientPaint(0,6,new Color(255,255,255,85),0,h/2f,new Color(255,255,255,0)));
        g.fillRoundRect(10,6,w-20,h/2-6,12,12);
        g.setColor(new Color(255,222,112));
        g.setStroke(new BasicStroke(2.6f));
        g.drawRoundRect(5,5,w-10,h-12,17,17);
        g.dispose();
        return img;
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
            return cartoonButton(label,w,h,hover);
        }
        BufferedImage result=new BufferedImage(w*2,h*2,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=result.createGraphics();UiPaint.quality(g);g.scale(2,2);
        int index=label.equals("Dễ")?0:label.equals("Thường")?1:label.equals("Khó")?2:3;
        int artIdx=Math.min(2,index);
        int part=ART.getWidth()/3,artHeight=Math.min(ART.getHeight(),(int)(part*(h-20.0)/(w-20)));
        int top=(ART.getHeight()-artHeight)/2;
        g.drawImage(ART,9,9,w-9,h-9,artIdx*part,top,(artIdx+1)*part,top+artHeight,null);
        // Cleanly paint over the tiny red banner in card 2 ("Thường") so no national flag appears
        if(index==1) {
            g.setColor(new Color(148,156,144));
            g.fillOval(w-46,66,34,26);
        }
        if(index==2) {
            // Cool frosted blue tint on Hard (Winter) card preview
            g.setColor(new Color(140,208,255,68));
            g.fillRect(9,9,w-18,h-18);
        } else if(index==3) {
            g.setColor(new Color(88,26,22,64));
            g.fillRect(9,9,w-18,h-18);
        }
        g.setPaint(new GradientPaint(0,10,new Color(26,44,68,232),0,h*.52f,new Color(26,44,68,0)));
        g.fillRect(9,9,w-18,h-18);
        g.setPaint(new GradientPaint(0,h-88,new Color(20,34,54,0),0,h-22,new Color(20,34,54,238)));
        g.fillRect(9,h-88,w-18,79);
        // Stylized cartoon wooden-gold card frame
        g.setColor(new Color(52,30,14));
        g.setStroke(new BasicStroke(7f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        g.drawRoundRect(5,5,w-10,h-10,20,20);
        g.setPaint(new GradientPaint(0,4,new Color(246,196,86),0,h-4,new Color(176,112,34)));
        g.setStroke(new BasicStroke(4.2f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        g.drawRoundRect(6,6,w-12,h-12,18,18);
        g.setColor(new Color(255,238,168,180));
        g.setStroke(new BasicStroke(1.3f));
        g.drawRoundRect(9,9,w-18,h-18,15,15);
        for(int i=0;i<=index;i++) star(g,w/2+(i-index/2.0)*(index==3?21:24),64);
        String[] notes=index==0?new String[]{"Địch xuất hiện thưa","Xây tháp tự do"}:
            index==1?new String[]{"Nhịp địch tiêu chuẩn","Giới hạn theo loại tháp"}:
            index==2?new String[]{"Bão tuyết · Trạm sưởi","Giới hạn 10 tháp"}:
                new String[]{"Độ khó: Khó","Đột biến · Boss · Thẻ bài"};
        UiPaint.display(g,notes[0],w/2,h-41,13);UiPaint.display(g,notes[1],w/2,h-23,13);
        g.dispose();
        if(hover) new RescaleOp(new float[]{1.10f,1.10f,1.06f,1},new float[]{1,1,0,0},null).filter(result,result);
        return result;
    }

    /** Draws a crisp, glossy 2D animated/cartoon beveled button matching the stylized Tower Defense lobby. */
    private static BufferedImage cartoonButton(String label,int w,int h,boolean hover) {
        BufferedImage img=new BufferedImage(w*2,h*2,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=img.createGraphics();
        UiPaint.quality(g);
        g.scale(2,2);

        // Choose vibrant cartoon palette by button role
        Color top,bot,lip,rim;
        if(label.equals("Bắt đầu")||label.equals("Tiếp tục")||label.equals("Chơi lại")||label.startsWith("Quay x1")) {
            top=hover?new Color(108,218,86):new Color(84,196,68);
            bot=hover?new Color(48,150,46):new Color(38,132,40);
            lip=new Color(24,88,28);
            rim=new Color(248,228,128);
        } else if(label.equals("Kho báu")||label.startsWith("Quay x5")) {
            top=hover?new Color(255,204,76):new Color(246,182,48);
            bot=hover?new Color(218,122,22):new Color(196,102,16);
            lip=new Color(132,62,10);
            rim=new Color(255,244,172);
        } else if(label.equals("Thoát")||label.equals("Thoát game")||label.equals("Về sảnh")) {
            top=hover?new Color(242,104,88):new Color(224,82,68);
            bot=hover?new Color(178,44,38):new Color(156,34,30);
            lip=new Color(102,20,18);
            rim=new Color(255,202,148);
        } else {
            // Settings, Back, Cancel, Pause icon -> vibrant cartoon sky-slate blue
            top=hover?new Color(86,178,242):new Color(62,154,222);
            bot=hover?new Color(38,112,178):new Color(30,94,156);
            lip=new Color(18,58,104);
            rim=new Color(214,242,255);
        }

        int arc=Math.min(22,h/2+4);
        // Thick dark cartoon ink outline
        g.setColor(new Color(34,22,14));
        g.fillRoundRect(1,2,w-2,h-2,arc+2,arc+2);
        // 3D cartoon bottom thickness lip
        g.setColor(lip);
        g.fillRoundRect(3,4,w-6,h-6,arc,arc);
        // Vibrant main glossy body
        g.setPaint(new GradientPaint(0,3,top,0,h-7,bot));
        g.fillRoundRect(3,3,w-6,h-10,arc,arc);
        // Inner warm rim highlight
        g.setColor(new Color(rim.getRed(),rim.getGreen(),rim.getBlue(),hover?225:165));
        g.setStroke(new BasicStroke(1.8f));
        g.drawRoundRect(4,4,w-8,h-12,arc-2,arc-2);
        // Juicy cartoon specular gloss pill on upper half
        g.setPaint(new GradientPaint(0,5,new Color(255,255,255,hover?125:92),0,h*0.44f,new Color(255,255,255,8)));
        g.fillRoundRect(8,5,w-16,Math.max(8,(int)(h*0.38)),arc-4,arc-4);
        // Cute tiny cartoon specular sparkle dot top-left
        g.setColor(new Color(255,255,255,hover?185:135));
        g.fillOval(12,7,8,4);

        g.dispose();
        return img;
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
