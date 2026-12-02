package tdreview;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.StringJoiner;
import javax.imageio.ImageIO;
import static tdreview.TowerMesh.*;

final class RenderJeep {
    private static final double SCALE=.4138, PIXELS=2.93;
    // Where the two front seat backs meet the floor, measured in each painted chassis cell.
    private static final int[][] FLOOR={
        {94,123},{76,99},{76,96},{92,96},{121,91},{173,94},{191,101},{187,116},
        {157,132},{139,116},{130,112},{119,111},{126,112},{139,112},{145,109},{111,113}
    };
    // Helmet and face from the painted Jeep gunner sheet, in body-angle order.
    private static final int[][] HEAD={
        {69,10,114,61},{69,10,113,59},{77,11,124,59},{90,8,130,54},
        {104,4,150,52},{120,10,164,53},{133,13,179,55},{141,14,191,58},
        {141,14,189,62},{131,16,177,62},{134,17,180,59},{114,21,166,62},
        {104,31,151,72},{78,32,126,72},{63,27,107,69},{56,23,104,69}
    };
    // Clothing swatches avoid the original weapon and its painted pedestal.
    private static final int[][] JACKET={
        {74,59,102,104},{75,62,102,107},{77,62,104,107},{87,62,115,106},
        {99,60,116,96},{151,61,169,104},{154,67,177,108},{161,63,190,106},
        {156,65,187,110},{144,65,175,109},{142,62,178,107},{127,66,166,109},
        {105,73,151,116},{80,72,117,115},{65,68,98,113},{62,67,92,111}
    };

    public static void main(String[] args) throws IOException {
        Path pack=Path.of(args[0]), models=pack.resolve("models");
        BufferedImage hull=ImageIO.read(models.resolve("jeep-hull.png").toFile());
        BufferedImage painted=ImageIO.read(models.resolve("jeep-gunner.png").toFile());
        BufferedImage rearReference=ImageIO.read(pack.resolve("art/jeep-rear-reference.png").toFile());
        BufferedImage occupied=new BufferedImage(4*CELL,4*CELL,BufferedImage.TYPE_INT_ARGB);
        BufferedImage station=new BufferedImage(4*CELL,4*CELL,BufferedImage.TYPE_INT_ARGB);
        BufferedImage combined=new BufferedImage(4*CELL,4*CELL,BufferedImage.TYPE_INT_ARGB);
        Graphics2D atlas=station.createGraphics(), full=combined.createGraphics(), body=occupied.createGraphics();
        body.drawImage(hull,0,0,null);
        body.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        Mesh crew=TowerDesigns.jeepCrew(pack.resolve("art"),painted), gun=TowerDesigns.jeepGun(pack.resolve("art"));
        Mesh passengerSeat=TowerDesigns.jeepSeat(rearReference);
        StringJoiner mounts=new StringJoiner(",","[","]"), tips=new StringJoiner(",","[","]");
        for(int i=0;i<FLOOR.length;i++) {
            double heading=i*Math.PI/8;
            int x=i%4*CELL,y=i/4*CELL,mx=FLOOR[i][0],my=FLOOR[i][1];
            if((hull.getRGB(x+mx,y+my)>>>24)<240) throw new IOException("Jeep floor outside hull: "+i);
            BufferedImage fixed=TowerMesh.render(crew,heading,PIXELS).pixels();
            BufferedImage rotating=TowerMesh.render(gun,heading,PIXELS).pixels();
            if((fixed.getRGB(ANCHOR_X,ANCHOR_Y-16)>>>24)<200) throw new IOException("Disconnected mount: "+i);
            if((rotating.getRGB(ANCHOR_X,ANCHOR_Y-54)>>>24)<80) throw new IOException("Disconnected gun: "+i);
            atlas.drawImage(rotating,x,y,null);
            // The painted foreground wall hides the bottom of the boots and the base of the post.
            int crewFloor=my+(int)Math.round(mark(TowerDesigns.jeepCrewPosition(),heading,PIXELS).y());
            body.setClip(x,y,CELL,Math.max(my,crewFloor)-3);
            // Paint the exposed passenger seat. At the other headings it is hidden by the
            // driver, the windshield or the near side of the painted chassis.
            if(i>=9||(i>=1&&i<=3)) {
                Mark seat=mark(v(3.0,7.2,-1.2),heading,PIXELS);
                BufferedImage cushion=TowerMesh.render(passengerSeat,heading,PIXELS).pixels();
                body.drawImage(cushion,x+mx-ANCHOR_X+(int)Math.round(seat.x()),
                    y+my-ANCHOR_Y+(int)Math.round(seat.y()),null);
            }
            body.drawImage(sharpen(fixed),x+mx-ANCHOR_X,y+my-ANCHOR_Y,null);
            paintHead(body,painted,x,y,mx,my,heading,HEAD[i]);
            paintJacket(body,painted,x,y,mx,my,heading,HEAD[i],JACKET[i]);
            full.drawImage(occupied.getSubimage(x,y,CELL,CELL),x,y,null);
            full.drawImage(rotating,x+mx-ANCHOR_X,y+my-ANCHOR_Y,null);
            mounts.add(point(mx-ANCHOR_X,my-ANCHOR_Y));
            Mark tip=mark(TowerDesigns.jeepMuzzle(),heading,PIXELS);
            tips.add(point(tip.x(),tip.y()));
        }
        atlas.dispose();
        full.dispose();
        body.dispose();
        ImageIO.write(combined,"png",models.resolve("jeep.png").toFile());
        ImageIO.write(occupied,"png",models.resolve("jeep-crewed.png").toFile());
        ImageIO.write(station,"png",models.resolve("jeep-gun.png").toFile());
        Files.writeString(Path.of(args[1]),"{\"rig\":{\"base\":\"jeep-crewed\",\"upper\":\"jeep-gun\"},"
            +"\"base\":{\"name\":\"Thân xe, tài xế và xạ thủ\",\"file\":\"models/jeep-crewed.png\",\"scale\":"+SCALE
            +",\"mounts\":"+mounts+"},\"upper\":{\"name\":\"Súng xoay\",\"file\":\"models/jeep-gun.png\",\"scale\":"
            +SCALE+",\"muzzles\":"+tips+"}}");
    }

    private static void paintJacket(Graphics2D body,BufferedImage source,int x,int y,int mx,int my,double heading,
                                   int[] head,int[] coat) {
        int w=coat[2]-coat[0],h=coat[3]-coat[1];
        BufferedImage swatch=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);
        for(int dy=0;dy<h;dy++) for(int dx=0;dx<w;dx++) {
            int pixel=source.getRGB(x+coat[0]+dx,y+coat[1]+dy);
            int edge=Math.min(Math.min(dx,w-1-dx),Math.min(dy,h-1-dy));
            int alpha=(int)Math.round((pixel>>>24)*.86*Math.min(1,edge/5.0));
            swatch.setRGB(dx,dy,(alpha<<24)|(pixel&0xffffff));
        }
        Mark at=mark(TowerDesigns.jeepCrewHead(),heading,PIXELS);
        double center=(head[0]+head[2])*.5,mid=(head[1]+head[3])*.5;
        int left=(int)Math.round(x+mx+at.x()+(coat[0]-center)*.52);
        int top=(int)Math.round(y+my+at.y()+(coat[1]-mid)*.54);
        body.drawImage(swatch,left,top,(int)Math.round(w*.52),(int)Math.round(h*.54),null);
    }

    private static void paintHead(Graphics2D body,BufferedImage painted,int x,int y,int mx,int my,double heading,int[] cut) {
        Mark at=mark(TowerDesigns.jeepCrewHead(),heading,PIXELS);
        int width=(int)Math.round((cut[2]-cut[0])*.60),height=(int)Math.round((cut[3]-cut[1])*.55);
        int left=x+mx+(int)Math.round(at.x())-width/2,top=y+my+(int)Math.round(at.y())-height/2;
        body.drawImage(painted,left,top,left+width,top+height,x+cut[0],y+cut[1],x+cut[2],y+cut[3],null);
    }

    private static BufferedImage sharpen(BufferedImage image) {
        int[] source=image.getRGB(0,0,CELL,CELL,null,0,CELL), output=source.clone();
        for(int y=1;y<CELL-1;y++) for(int x=1;x<CELL-1;x++) {
            int i=y*CELL+x,c=source[i],l=source[i-1],r=source[i+1],a=source[i-CELL],b=source[i+CELL];
            if((c>>>24)!=255 || (l>>>24)!=255 || (r>>>24)!=255 || (a>>>24)!=255 || (b>>>24)!=255) continue;
            int rgb=0xff000000;
            for(int shift=0;shift<=16;shift+=8) {
                int value=c>>shift&255;
                int neighbors=(l>>shift&255)+(r>>shift&255)+(a>>shift&255)+(b>>shift&255);
                int local=value+(int)Math.round(.46*(value-neighbors*.25));
                rgb|=Math.max(0,Math.min(255,local))<<shift;
            }
            output[i]=rgb;
        }
        BufferedImage result=new BufferedImage(CELL,CELL,BufferedImage.TYPE_INT_ARGB);
        result.setRGB(0,0,CELL,CELL,output,0,CELL);
        return result;
    }

    private static String point(double x,double y) { return String.format(Locale.ROOT,"[%.3f,%.3f]",x,y); }
}
