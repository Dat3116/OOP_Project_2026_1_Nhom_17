package tdreview;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import javax.imageio.ImageIO;
import static tdreview.TowerMesh.*;

final class RenderTowers {
    private static final Color INK = new Color(246, 227, 186), DIM = new Color(196, 179, 141);
    private static final int ANGLES = 16, COLUMNS = 4;

    record Turntable(TowerDesigns.Design design, BufferedImage atlas, List<Image> frames) {}

    public static void main(String[] args) throws IOException {
        Path pack = Path.of(args[0]), updates = Path.of(args[1]);
        Path modelDir = pack.resolve("models");
        Path geometry = pack.resolve("models-3d");
        Files.createDirectories(geometry);
        BufferedImage barracks = fixedBarracks(pack);
        ImageIO.write(barracks,"png",modelDir.resolve("barracks.png").toFile());
        List<Turntable> boards=new ArrayList<>();
        TowerFinish finish=new TowerFinish(pack.resolve("art/tower-materials.png"));
        StringBuilder manifest=new StringBuilder("{\n  \"barracks\": { \"frameCount\": 1, \"reference\": \"art/barracks-fixed.png\" }");
        for(TowerDesigns.Design design:TowerDesigns.load(pack.resolve("art"))) {
            Turntable board=render(design,finish);
            boards.add(board);
            ImageIO.write(board.atlas,"png",modelDir.resolve(design.id()+".png").toFile());
            ExportTowerModel.write(design,geometry.resolve(design.id()+".glb"),finish);
            appendMetadata(manifest,board);
        }
        Files.writeString(updates,manifest.append("\n}\n").toString());
        makePreview(pack,barracks,boards);
        makeOverview(pack,barracks);
    }

    private static Turntable render(TowerDesigns.Design design,TowerFinish finish) throws IOException {
        BufferedImage atlas=new BufferedImage(CELL*COLUMNS,CELL*COLUMNS,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=atlas.createGraphics();
        g.setComposite(AlphaComposite.Src);
        List<Image> frames=new ArrayList<>();
        Set<Integer> distinct=new HashSet<>();
        int[] leastVisible=new int[design.crew().size()];
        Arrays.fill(leastVisible,Integer.MAX_VALUE);
        for(int i=0;i<ANGLES;i++) {
            Image frame=TowerMesh.render(design.mesh(),angle(i),design.pixels(),finish);
            BufferedImage pixels=frame.pixels();
            for(int x=0;x<CELL;x++) {
                if((pixels.getRGB(x,0)>>>24)!=0 || (pixels.getRGB(x,CELL-1)>>>24)!=0 ||
                    (pixels.getRGB(0,x)>>>24)!=0 || (pixels.getRGB(CELL-1,x)>>>24)!=0) {
                    throw new IOException(design.id()+" frame "+i+" clips its cell");
                }
            }
            if(!distinct.add(Arrays.hashCode(pixels.getRGB(0,0,CELL,CELL,null,0,CELL)))) {
                throw new IOException(design.id()+" repeats an orientation");
            }
            for(int crew=0;crew<leastVisible.length;crew++) {
                int visible=frame.visible()[crew+1];
                leastVisible[crew]=Math.min(leastVisible[crew],visible);
                if(visible<160) throw new IOException(design.id()+" crew "+(crew+1)+" hidden at "+i+": "+visible);
            }
            g.drawImage(pixels,i%COLUMNS*CELL,i/COLUMNS*CELL,null);
            frames.add(frame);
        }
        g.dispose();
        System.out.printf("%s: %d unique angles, %d crew, min visible supersampled pixels %s%n",
            design.id(),frames.size(),design.crew().size(),Arrays.toString(leastVisible));
        return new Turntable(design,atlas,frames);
    }

    private static double angle(int i) { return i*2*Math.PI/ANGLES; }

    private static void appendMetadata(StringBuilder json,Turntable board) {
        TowerDesigns.Design d=board.design;
        json.append(",\n  \"").append(d.id()).append("\": { \"frameCount\": 16, \"scale\": ").append(d.mapScale())
            .append(", \"model3d\": \"models-3d/").append(d.id()).append(".glb\", \"muzzles\": ");
        appendMarks(json,d.muzzle(),d.pixels());
        json.append(", \"crew\": [");
        for(int i=0;i<d.crew().size();i++) {
            TowerDesigns.Seat seat=d.crew().get(i);
            if(i>0) json.append(", ");
            json.append("{ \"role\": \"").append(seat.role()).append("\", \"local\": [")
                .append(number(seat.location().x())).append(",").append(number(seat.location().y())).append(",")
                .append(number(seat.location().z())).append("], \"localFacingRadians\": ").append(number(seat.facing()))
                .append(", \"head\": ");
            appendMarks(json,seat.head(),d.pixels());
            json.append(" }");
        }
        json.append("] }");
    }

    private static void appendMarks(StringBuilder json,V point,double scale) {
        json.append("[");
        for(int i=0;i<ANGLES;i++) {
            if(i>0) json.append(", ");
            Mark p=TowerMesh.mark(point,angle(i),scale);
            json.append("[").append(number(p.x())).append(",").append(number(p.y())).append("]");
        }
        json.append("]");
    }

    private static String number(double amount) { return String.format(Locale.ROOT,"%.3f",amount); }

    private static BufferedImage fixedBarracks(Path pack) throws IOException {
        Path selected=pack.resolve("art/barracks-fixed.png");
        if(Files.isRegularFile(selected)) return ImageIO.read(selected.toFile());
        BufferedImage previous=ImageIO.read(pack.resolve("models/barracks.png").toFile());
        // The marked reference is the second column of the second row in the clean source atlas.
        BufferedImage fixed=previous.getSubimage(CELL,CELL,CELL,CELL);
        ImageIO.write(fixed,"png",selected.toFile());
        return fixed;
    }

    private static Graphics2D board(BufferedImage image,String title,String subtitle) {
        Graphics2D g=image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setPaint(new GradientPaint(0,0,new Color(51,49,35),0,image.getHeight(),new Color(31,33,24)));
        g.fillRect(0,0,image.getWidth(),image.getHeight());
        g.setColor(INK);g.setFont(new Font("Serif",Font.BOLD,41));g.drawString(title,38,62);
        g.setColor(DIM);g.setFont(new Font("SansSerif",Font.PLAIN,17));g.drawString(subtitle,41,95);
        return g;
    }

    private static void makePreview(Path pack,BufferedImage barracks,List<Turntable> pictures) throws IOException {
        BufferedImage image=new BufferedImage(1372,1064,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=board(image,"Thủ Thành · Tháp và kíp vận hành",
            "Một cụm tháp và cùng một kíp vận hành qua các góc nhìn. Trại lính giữ góc đã đánh dấu.");
        int[] angles={1,5,9,13};
        String[] headings={"22,5°","112,5°","202,5°","292,5°"};
        g.setFont(new Font("SansSerif",Font.BOLD,15));
        for(int col=0;col<angles.length;col++) g.drawString(headings[col],275+264*col,134);
        for(int row=0;row<pictures.size();row++) {
            Turntable item=pictures.get(row);
            int top=150+row*228;
            card(g,37,top,1298,211);
            g.setFont(new Font("Serif",Font.BOLD,25));g.setColor(INK);
            g.drawString(item.design.name(),56,top+47);
            g.setFont(new Font("SansSerif",Font.PLAIN,16));g.setColor(DIM);
            g.drawString(item.design.crew().size()+" người",57,top+74);
            for(int col=0;col<angles.length;col++) {
                g.drawImage(item.frames.get(angles[col]).pixels(),220+264*col,top+15,213,213,null);
            }
        }
        int row=836;
        card(g,37,row,1298,185);
        g.setFont(new Font("Serif",Font.BOLD,25));g.setColor(INK);
        g.drawString("Trại lính",56,row+51);
        g.setFont(new Font("SansSerif",Font.PLAIN,16));g.setColor(DIM);
        g.drawString("Góc cố định",57,row+78);
        g.drawImage(barracks,241,row+7,194,194,null);
        g.dispose();
        ImageIO.write(image,"png",pack.resolve("thap-va-kip-van-hanh.png").toFile());
    }

    private static void card(Graphics2D g,int x,int y,int width,int height) {
        g.setColor(new Color(69,62,44));g.fillRoundRect(x,y,width,height,16,16);
        g.setColor(new Color(112,93,59));g.drawRoundRect(x,y,width,height,16,16);
    }

    private static void makeOverview(Path pack,BufferedImage barracks) throws IOException {
        String[] ids={"barracks","machine-gun","mortar","artillery","radar","tank","jeep","aircraft","infantry","scout","elite","defender"};
        String[] names={"Trại lính","Trung liên","Cối 82","Pháo 105","Radar phòng không","Xe tăng","Xe gắn trung liên",
            "Máy bay","Bộ binh địch","Trinh sát","Lính tinh nhuệ","Lính chiến hào"};
        BufferedImage image=new BufferedImage(1230,1265,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=board(image,"Thủ Thành · Tổng quan model","Góc quay đại diện của các sprite. Trại lính có một góc cố định.");
        int[] angles={2,6,10,14};
        for(int i=0;i<ids.length;i++) {
            int y=124+92*i;
            card(g,37,y,1155,83);
            g.setColor(INK);g.setFont(new Font("SansSerif",Font.BOLD,17));g.drawString(names[i],55,y+47);
            if(i==0) {
                g.drawImage(barracks,282,y-2,104,104,null);
                continue;
            }
            BufferedImage atlas=ImageIO.read(pack.resolve("models").resolve(ids[i]+".png").toFile());
            for(int col=0;col<4;col++) {
                int k=angles[col],x=281+224*col,sy=(k/4)*CELL,sx=(k%4)*CELL;
                int top=i==7?y-18:y-2;
                g.drawImage(atlas,x,top,x+105,top+105,sx,sy,sx+CELL,sy+CELL,null);
            }
        }
        g.dispose();
        ImageIO.write(image,"png",pack.resolve("bo-model-16-huong.png").toFile());
    }
}
