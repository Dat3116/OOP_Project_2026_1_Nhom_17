package tdreview;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import javax.imageio.ImageIO;

/** Remaps the approved transparent paintings into projectile sprites and animated impact sheets. */
final class RenderEffects {
    private static final int ROUND_WIDTH = 192, ROUND_HEIGHT = 96, NOSE_X = 157, NOSE_Y = 48;
    private static final int CELL = 192, COLUMNS = 6, FRAMES = 18;
    private static final int WARM = 0xffd169;

    private record Effect(String id, String name, double bearing, double tipX, double tipY,
                          double contactX, double contactY, double initial, double expansion, double drift) {}

    // Nose and contact points are normalized coordinates in the approved source PNGs.
    private static final Effect[] EFFECTS = {
        new Effect("jeep","Súng máy",-.195,.943,.345,.50,.51,.46,1.70,0),
        new Effect("tank","Pháo xe tăng",-.215,.974,.302,.303,.855,.52,1.23,5),
        new Effect("radar","Tên lửa phòng không",-.398,.966,.091,.480,.544,.48,1.17,9),
        new Effect("mortar","Cối 82",1.034,.887,.921,.495,.849,.46,1.18,13),
        new Effect("artillery","Pháo 105",1.016,.904,.925,.500,.823,.48,1.17,8)
    };

    public static void main(String[] args) throws IOException {
        Path pack = Path.of(args[0]), data=Path.of(args[1]), output=pack.resolve("effects");
        Files.createDirectories(output);
        BufferedImage sheet=new BufferedImage(1320,945,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=graphics(sheet);
        g.setPaint(new GradientPaint(0,0,new Color(55,51,38),0,sheet.getHeight(),new Color(30,34,24)));
        g.fillRect(0,0,sheet.getWidth(),sheet.getHeight());
        g.setFont(new Font("Serif",Font.BOLD,39));g.setColor(new Color(246,226,183));
        g.drawString("Thủ Thành · Đạn và hiệu ứng va chạm",37,62);
        g.setFont(new Font("SansSerif",Font.PLAIN,17));g.setColor(new Color(206,189,149));
        g.drawString("Năm loại đạn từ mẫu gốc và ba thời điểm của mỗi hiệu ứng.",40,96);
        StringBuilder metadata=new StringBuilder("{\n");
        for(int i=0;i<EFFECTS.length;i++) {
            Effect spec=EFFECTS[i];
            BufferedImage round=levelRound(read(pack.resolve("art/round-"+spec.id+".png")),spec);
            BufferedImage stock=i==0?null:read(pack.resolve("art/impact-"+spec.id+".png"));
            int impactY=spec.id.equals("radar")?97:spec.id.equals("jeep")?96:162;
            BufferedImage[] frames=new BufferedImage[FRAMES];
            for(int f=0;f<FRAMES;f++) {
                double phase=f/(FRAMES-1.0);
                frames[f]=stock==null?sparks(phase):blast(stock,spec,phase,impactY);
            }
            BufferedImage atlas=atlas(frames);
            String roundFile="round-"+spec.id+".png", impactFile="impact-"+spec.id+".png";
            ImageIO.write(round,"png",output.resolve(roundFile).toFile());
            ImageIO.write(atlas,"png",output.resolve(impactFile).toFile());
            if(i>0) metadata.append(",\n");
            metadata.append("  \"").append(spec.id).append("\": { \"round\": { \"file\": \"effects/")
                .append(roundFile).append("\", \"nose\": [").append(NOSE_X).append(", ").append(NOSE_Y)
                .append("] }, \"impact\": { \"file\": \"effects/").append(impactFile)
                .append("\", \"frames\": ").append(FRAMES).append(", \"columns\": ").append(COLUMNS)
                .append(", \"cell\": ").append(CELL).append(", \"anchor\": [96, ").append(impactY).append("] } }");
            row(g,spec,round,frames,i);
            System.out.printf(Locale.ROOT,"%s: normalized right-facing art and %d transparent impact frames%n",spec.id,FRAMES);
        }
        g.dispose();
        ImageIO.write(sheet,"png",pack.resolve("07-dan-va-hieu-ung.png").toFile());
        Files.writeString(data,metadata.append("\n}\n").toString());
    }

    private static BufferedImage read(Path file) throws IOException {
        BufferedImage image=ImageIO.read(file.toFile());
        if(image==null||!image.getColorModel().hasAlpha()) throw new IOException("Expected transparent artwork: "+file);
        return image;
    }

    private static BufferedImage levelRound(BufferedImage original,Effect spec) throws IOException {
        double noseX=spec.tipX*original.getWidth(),noseY=spec.tipY*original.getHeight();
        double cos=Math.cos(-spec.bearing),sin=Math.sin(-spec.bearing);
        double fit=Double.MAX_VALUE;
        for(int y=0;y<original.getHeight();y++) for(int x=0;x<original.getWidth();x++) {
            if((original.getRGB(x,y)>>>24)<12) continue;
            double dx=x-noseX,dy=y-noseY,a=dx*cos-dy*sin,b=dx*sin+dy*cos;
            if(a<-.01) fit=Math.min(fit,(NOSE_X-4)/-a);
            if(a>.01) fit=Math.min(fit,(ROUND_WIDTH-5-NOSE_X)/a);
            if(b<-.01) fit=Math.min(fit,(NOSE_Y-4)/-b);
            if(b>.01) fit=Math.min(fit,(ROUND_HEIGHT-5-NOSE_Y)/b);
        }
        if(fit==Double.MAX_VALUE) throw new IOException("Invalid projectile silhouette "+spec.id);
        BufferedImage output=new BufferedImage(ROUND_WIDTH,ROUND_HEIGHT,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=graphics(output);
        g.translate(NOSE_X,NOSE_Y);
        g.rotate(-spec.bearing);
        g.scale(fit,fit);
        g.translate(-noseX,-noseY);
        g.drawImage(original,0,0,null);
        g.dispose();
        if((output.getRGB(NOSE_X-2,NOSE_Y)>>>24)<36) {
            System.out.println("Inspect round tip "+spec.id);
        }
        return output;
    }

    private static BufferedImage blast(BufferedImage source,Effect e,double t,int contactY) {
        BufferedImage frame=new BufferedImage(CELL,CELL,BufferedImage.TYPE_INT_ARGB);
        double sx=e.contactX*source.getWidth(),sy=e.contactY*source.getHeight();
        boolean air=e.id.equals("radar");
        double fit=fitBlast(source,sx,sy,contactY,e.expansion,e.drift);
        double growth=smooth(0,.49,t),life=1-smooth(.38,.99,t);
        double scale=fit*(e.initial+(e.expansion-e.initial)*growth);
        double glow=1-smooth(.28,.72,t),rise=smooth(.24,.99,t);
        for(int y=2;y<CELL-2;y++) for(int x=2;x<CELL-2;x++) {
            boolean under=y>contactY;
            double height=Math.max(0,Math.min(1,(contactY-y)/(75.0*scale/fit)));
            double wind=(air?0:6)*rise*height;
            double u=sx+(x-96-wind)/scale;
            double v=sy+(y-contactY+(under?0:e.drift*rise*height))/scale;
            int original=sample(source,u,v);
            int r=original>>16&255,b=original&255,g=original>>8&255;
            double heightMask=air?1-smooth(15,39,Math.hypot(x-96,y-contactY))
                :1-smooth(5,33,Math.hypot((x-96)*.66,y-contactY));
            double saturation=smooth(38,126,r-b);
            double fire=smooth(102,235,r)*Math.max(saturation,heightMask*smooth(167,221,g));
            double fade=(1-.98*fire*(1-glow))*life;
            if(!air && under) fade*=1-smooth(.42,.91,t)*.49;
            int a=channel((original>>>24)*fade);
            if(a==0) continue;
            double heat=fire*glow,smoke=fire*(1-glow);
            int red=channel(r*(1-smoke*.56)+heat*15);
            int green=channel(g*(1-smoke*.39)+heat*12);
            int blue=channel(b*(1-smoke*.10)+heat*17);
            frame.setRGB(x,y,a<<24|red<<16|green<<8|blue);
        }
        if(t<.21) {
            Graphics2D g=graphics(frame);
            glow(g,96,contactY-1,(float)(7+26*t),(float)((1-t/.21)*.53),WARM);
            g.dispose();
        }
        return frame;
    }

    private static double fitBlast(BufferedImage image,double sx,double sy,int y,double growth,double drift) {
        double padding=6,roomLeft=96-padding,roomRight=CELL-96-padding-drift,
            roomAbove=y-padding-drift,roomBelow=CELL-y-padding;
        return Math.min(Math.min(roomLeft/Math.max(1,sx),roomRight/Math.max(1,image.getWidth()-sx)),
            Math.min(roomAbove/Math.max(1,sy),roomBelow/Math.max(1,image.getHeight()-sy)))/growth;
    }

    private static int sample(BufferedImage image,double x,double y) {
        int x0=(int)Math.floor(x),y0=(int)Math.floor(y);
        if(x0 < -1 || y0 < -1 || x0 >= image.getWidth() || y0 >= image.getHeight()) return 0;
        double fracX=x-x0,fracY=y-y0;
        double a=0,r=0,g=0,b=0;
        for(int dy=0;dy<2;dy++) for(int dx=0;dx<2;dx++) {
            int px=x0+dx, py=y0+dy;
            if(px<0||py<0||px>=image.getWidth()||py>=image.getHeight()) continue;
            int pixel=image.getRGB(px,py);
            double weight=(dx==0?1-fracX:fracX)*(dy==0?1-fracY:fracY)*(pixel>>>24);
            a+=weight; r+=(pixel>>16&255)*weight; g+=(pixel>>8&255)*weight; b+=(pixel&255)*weight;
        }
        if(a<.5) return 0;
        return channel(a)<<24|channel(r/a)<<16|channel(g/a)<<8|channel(b/a);
    }

    private static BufferedImage sparks(double phase) {
        BufferedImage frame=new BufferedImage(CELL,CELL,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=graphics(frame);
        double[] bearing={-2.55,-.99,.23,2.47}, length={22,31,27,14};
        double intensity=1-smooth(.16,1,phase);
        glow(g,96,96,8+(float)phase*13,(float)(.69*intensity),0xffc063);
        g.setStroke(new BasicStroke((float)(3.1-phase*2.3),BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        for(int i=0;i<bearing.length;i++) {
            double direction=bearing[i],c=Math.cos(direction),s=Math.sin(direction);
            double start=6+length[i]*Math.pow(phase,.8),end=start+(7+length[i]*.17)*(1-phase*.7);
            g.setColor(new Color(255,193,93,channel(232*intensity*(i==3?.58:1))));
            g.draw(new Line2D.Double(96+c*start,96+s*start,96+c*end,96+s*end));
        }
        g.setColor(new Color(255,221,145,channel(250*intensity)));
        g.fillOval(92,92,8,8);
        g.dispose();
        return frame;
    }

    private static void glow(Graphics2D g,int x,int y,float radius,float opacity,int color) {
        if(opacity<=0) return;
        Color bright=new Color(color>>16&255,color>>8&255,color&255,channel(opacity*255));
        Color clear=new Color(bright.getRed(),bright.getGreen(),bright.getBlue(),0);
        g.setPaint(new RadialGradientPaint(new Point2D.Float(x,y),radius,new float[]{0,1},new Color[]{bright,clear}));
        g.fillOval((int)(x-radius),(int)(y-radius),(int)(2*radius+1),(int)(2*radius+1));
    }

    private static BufferedImage atlas(BufferedImage[] frames) throws IOException {
        BufferedImage image=new BufferedImage(CELL*COLUMNS,CELL*(frames.length/COLUMNS),BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=graphics(image);
        Set<Integer> fingerprints=new HashSet<>();
        for(int i=0;i<frames.length;i++) {
            BufferedImage frame=frames[i];
            int[] pixels=frame.getRGB(0,0,CELL,CELL,null,0,CELL);
            if(!fingerprints.add(Arrays.hashCode(pixels))) throw new IOException("Repeated effect frame "+i);
            for(int pixel=0;pixel<CELL;pixel++) {
                if((frame.getRGB(pixel,0)>>>24)!=0||(frame.getRGB(pixel,CELL-1)>>>24)!=0||
                    (frame.getRGB(0,pixel)>>>24)!=0||(frame.getRGB(CELL-1,pixel)>>>24)!=0) {
                    throw new IOException("Impact frame clips: "+i);
                }
            }
            g.drawImage(frame,i%COLUMNS*CELL,i/COLUMNS*CELL,null);
        }
        g.dispose();
        return image;
    }

    private static void row(Graphics2D g,Effect spec,BufferedImage round,BufferedImage[] frames,int row) {
        int y=142+row*151;
        String[] labels={"Đạn bay","Tia chớp","Va chạm","Khói tan"};
        int[] xs={325,600,848,1096};
        if(row==0) {
            g.setFont(new Font("SansSerif",Font.BOLD,15));
            g.setColor(new Color(205,188,152));
            for(int i=0;i<labels.length;i++) g.drawString(labels[i],xs[i],126);
        }
        g.setColor(new Color(68,61,43));g.fillRoundRect(34,y,1250,137,15,15);
        g.setColor(new Color(115,96,61));g.drawRoundRect(34,y,1250,137,15,15);
        g.setColor(new Color(244,222,178));g.setFont(new Font("SansSerif",Font.BOLD,19));
        g.drawString(spec.name,55,y+74);
        if(spec.id.equals("mortar")||spec.id.equals("artillery")||spec.id.equals("radar")) {
            Graphics2D tilted=(Graphics2D)g.create();
            tilted.rotate(spec.bearing,371,y+70);
            tilted.drawImage(round,278,y+24,186,93,null);
            tilted.dispose();
        } else {
            g.drawImage(round,267,y+19,215,107,null);
        }
        int[] stages={2,5,12};
        for(int i=0;i<stages.length;i++) g.drawImage(frames[stages[i]],xs[i+1]-42,y+2,135,135,null);
    }

    private static Graphics2D graphics(BufferedImage image) {
        Graphics2D g=image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        return g;
    }

    private static double smooth(double a,double b,double x) {
        double t=Math.max(0,Math.min(1,(x-a)/(b-a)));
        return t*t*(3-2*t);
    }

    private static int channel(double x) { return (int)Math.round(Math.max(0,Math.min(255,x))); }
}
