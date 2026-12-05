package ui;

import entities.EnemyType;
import entities.TowerType;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import javax.imageio.ImageIO;

final class PaintedModels {
    private static final BufferedImage CONTACT=contactShadow();
    private static final ReviewedArt.Sprite[] TANK=ReviewedArt.rig("tank");
    private static final ReviewedArt.Sprite[] JEEP=ReviewedArt.rig("jeep");
    private static final BufferedImage DBP_SOLDIER=loadDbp("viet-soldier.png");
    private static final BufferedImage DBP_ARTILLERY=loadDbp("viet-artillery.png");
    private static final BufferedImage DBP_AA37=loadDbp("viet-aa37.png");
    private static final BufferedImage DBP_PARA=loadDbp("french-para.png");
    private static final BufferedImage DBP_BOMBER=loadDbp("b26-bomber.png");

    private PaintedModels() {}

    static void tower(Graphics2D g,TowerType type,int x,int y,double heading,double recoil) {
        var sprite=ReviewedArt.tower(type.name());
        Point kick=sprite.hasGroundFrames()?new Point():towerKick(type,heading,recoil);
        int drawX=x+kick.x,drawY=y+kick.y;
        double facing=towerHeading(sprite,heading);
        if(type==TowerType.ARTILLERY_105||type==TowerType.RADAR) drawCamoRing(g,x,y,type==TowerType.ARTILLERY_105);
        if(!sprite.hasGroundFrames()) contact(g,x,y,type.isBarracks()?83:68,33);
        sprite.draw(g,drawX,drawY,facing);
        if(recoil>.62&&!type.isBarracks()) {
            Point point=muzzle(type,heading);
            EmplacementArt.flash(g,drawX+point.x,drawY+point.y,type.usesShell()?9:5);
        }
    }

    static void towerShadow(Graphics2D g,TowerType type,int x,int y,double heading) {
        var sprite=ReviewedArt.tower(type.name());
        sprite.drawGroundShadow(g,x,y,towerHeading(sprite,heading));
    }

    private static double towerHeading(ReviewedArt.Sprite sprite,double yaw) {
        if(!sprite.hasGroundFrames()) return screenHeading(yaw);
        return Math.atan2(Math.sin(yaw)*EmplacementArt.SLOPE/TowerGroundArt.MAP_DEPTH,Math.cos(yaw));
    }

    static Point firingMuzzle(TowerType type,double heading) {
        Point point=muzzle(type,heading);
        if(!ReviewedArt.tower(type.name()).hasGroundFrames()) {
            Point kick=towerKick(type,heading,1);
            point.translate(kick.x,kick.y);
        }
        return point;
    }

    private static Point towerKick(TowerType type,double heading,double recoil) {
        int kick=recoil>.58&&!type.isBarracks()?2:0;
        return new Point(-(int)Math.round(kick*Math.cos(heading)),
            -(int)Math.round(kick*Math.sin(heading)*EmplacementArt.SLOPE));
    }

    static Point muzzle(TowerType type,double heading) {
        var sprite=ReviewedArt.tower(type.name());
        Point exact=sprite.groundMuzzle(towerHeading(sprite,heading));
        if(exact!=null) return exact;
        int horizontal=switch(type) {
            case MACHINE_GUN -> 39;
            case MORTAR_82 -> 24;
            case ARTILLERY_105 -> 48;
            case RADAR -> 31;
            default -> 0;
        };
        int vertical=switch(type) {
            case MACHINE_GUN -> -34;
            case MORTAR_82 -> -52;
            case ARTILLERY_105 -> -41;
            case RADAR -> -45;
            default -> 0;
        };
        boolean rear=Math.sin(heading)<0;
        return new Point(Math.cos(heading)<0?-horizontal:horizontal,vertical-(rear?11:0));
    }

    static void portrait(Graphics2D g,TowerType type,int x,int y,int size) {
        BufferedImage dbp=dbpTower(type);
        if(dbp!=null) {
            drawSprite(g,dbp,x,y-8,(int)Math.round(size*.82),.52,false);
            return;
        }
        Graphics2D image=(Graphics2D)g.create();
        image.translate(x,y);
        double scale=size/92.0;
        image.scale(scale,scale);
        ReviewedArt.tower(type.name()).draw(image,0,0,.39);
        image.dispose();
    }

    static void enemy(Graphics2D g,EnemyType type,int x,int y,double travel,double heading,double aim) {
        boolean flip=Math.cos(heading)<0;
        if(type==EnemyType.ELITE&&DBP_PARA!=null) {
            contact(g,x,y,22,10);
            drawWalkingSoldier(g,DBP_PARA,x,y,46,travel,flip,true);
            return;
        }
        if(type==EnemyType.AIRCRAFT&&DBP_BOMBER!=null) {
            int sway=(int)Math.round(Math.sin(travel*.04)*2);
            drawSprite(g,DBP_BOMBER,x,y+sway,78,.50,flip);
            return;
        }
        boolean vehicle=type==EnemyType.TANK||type==EnemyType.JEEP;
        if(!type.isAirborne()) {
            int width=type==EnemyType.TANK?89:type==EnemyType.JEEP?72:19;
            contact(g,x,y,width,Math.max(9,width/2));
        }
        if(vehicle) {
            ReviewedArt.Sprite[] rig=type==EnemyType.TANK?TANK:JEEP;
            Point mount=rig[0].mount(heading);
            rig[0].drawMoving(g,x,y,heading,travel,true);
            rig[1].draw(g,x+mount.x,y+mount.y,aim);
            if(type==EnemyType.TANK) drawUsFlag(g,x+mount.x,y+mount.y-14);
            if(rig.length==3) rig[2].draw(g,x,y,heading);
        } else {
            ReviewedArt.Sprite sprite=ReviewedArt.enemy(type.name());
            if(type.isAirborne()) sprite.draw(g,x,y,heading);
            else sprite.drawMoving(g,x,y,heading,travel,false);
        }
    }

    static Point vehicleMuzzle(EnemyType type,double body,double aim) {
        ReviewedArt.Sprite[] rig=type==EnemyType.TANK?TANK:JEEP;
        Point point=rig[0].mount(body), tip=rig[1].muzzle(aim);
        point.translate(tip.x,tip.y);
        return point;
    }

    static void soldier(Graphics2D g,int x,int y,double heading,double gait) {
        contact(g,x,y,18,9);
        if(DBP_SOLDIER!=null) {
            drawWalkingSoldier(g,DBP_SOLDIER,x,y,42,gait,Math.cos(heading)<0,true);
            return;
        }
        ReviewedArt.Sprite sprite=ReviewedArt.sprite("defender");
        sprite.drawMoving(g,x,y,screenHeading(heading),gait,false);
    }

    static void guard(Graphics2D g,int x,int y,double heading,double progress) {
        contact(g,x,y,18,9);
        if(DBP_SOLDIER!=null) {
            int dip=(int)Math.round(Math.sin(Math.min(1,progress)*Math.PI)*2);
            drawWalkingSoldier(g,DBP_SOLDIER,x,y+dip,42,0,Math.cos(heading)<0,false);
            return;
        }
        if(progress<1) {
            int dip=(int)Math.round(Math.sin(progress*Math.PI)*2);
            float blend=(float)Math.max(0,Math.min(1,(progress-.20)/.65));
            g.setComposite(AlphaComposite.SrcOver.derive(1-blend));
            ReviewedArt.sprite("defender").draw(g,x,y+dip,heading);
            g.setComposite(AlphaComposite.SrcOver.derive(blend));
            ReviewedArt.sprite("defender-guard").draw(g,x,y+dip,heading);
            g.setComposite(AlphaComposite.SrcOver);
        } else {
            ReviewedArt.sprite("defender-guard").draw(g,x,y,heading);
        }
    }

    static double screenHeading(double yaw) {
        return Math.atan2(Math.sin(yaw)*EmplacementArt.SLOPE,Math.cos(yaw));
    }

    private static void contact(Graphics2D g,int x,int y,int width,int height) {
        g.drawImage(CONTACT,x-width/2+2,y-height/2+2,width,height,null);
    }

    private static BufferedImage dbpTower(TowerType type) {
        return switch(type) {
            case ARTILLERY_105 -> DBP_ARTILLERY;
            case RADAR -> DBP_AA37;
            default -> null;
        };
    }

    private static BufferedImage loadDbp(String name) {
        try(InputStream in=PaintedModels.class.getResourceAsStream("/resources/models/dbp/"+name)) {
            return in==null?null:ImageIO.read(in);
        } catch(IOException ignored) {
            return null;
        }
    }

    private static void drawSprite(Graphics2D g,BufferedImage img,int x,int y,int targetHeight,double anchorY,boolean flipX) {
        int drawH=targetHeight;
        int drawW=Math.max(1,(int)Math.round(img.getWidth()*(drawH/(double)img.getHeight())));
        int top=y-(int)Math.round(drawH*anchorY);
        var prev=g.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        if(flipX) g.drawImage(img,x+drawW/2,top,-drawW,drawH,null);
        else g.drawImage(img,x-drawW/2,top,drawW,drawH,null);
        if(prev!=null) g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,prev);
    }

    private static void drawWalkingSoldier(Graphics2D g,BufferedImage img,int x,int y,int targetHeight,
                                           double travel,boolean flipX,boolean walking) {
        if(!walking) {
            drawSprite(g,img,x,y,targetHeight,.90,flipX);
            return;
        }
        double scale=targetHeight/(double)img.getHeight();
        int srcW=img.getWidth(),srcH=img.getHeight();
        int hipSrcY=(int)Math.round(srcH*.62);
        int midSrcX=srcW/2;
        double drawW=srcW*scale,drawH=targetHeight;
        double hipY=hipSrcY*scale;
        double phase=travel*.24;
        double swing=Math.sin(phase);
        double lift=Math.abs(Math.cos(phase));

        Graphics2D g2=(Graphics2D)g.create();
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g2.translate(x,y-drawH*.90);
        if(flipX) {
            g2.scale(-1,1);
        }
        g2.translate(-drawW/2,0);

        // Left leg swing around hip
        Graphics2D left=(Graphics2D)g2.create();
        left.translate(drawW*.34,hipY-Math.max(0,swing)*1.8);
        left.rotate(swing*.34);
        left.drawImage(img,(int)Math.round(-drawW*.34),0,(int)Math.round(drawW*.16),(int)Math.round(drawH-hipY),
            0,hipSrcY,midSrcX,srcH,null);
        left.dispose();

        // Right leg swing opposite
        Graphics2D right=(Graphics2D)g2.create();
        right.translate(drawW*.66,hipY-Math.max(0,-swing)*1.8);
        right.rotate(-swing*.34);
        right.drawImage(img,(int)Math.round(-drawW*.16),0,(int)Math.round(drawW*.34),(int)Math.round(drawH-hipY),
            midSrcX,hipSrcY,srcW,srcH,null);
        right.dispose();

        // Upper torso with natural walk bob and slight counter-sway
        Graphics2D torso=(Graphics2D)g2.create();
        torso.translate(drawW/2,hipY-lift*1.6);
        torso.rotate(-swing*.05);
        int overlap=(int)Math.round(srcH*.06);
        torso.drawImage(img,(int)Math.round(-drawW/2),(int)Math.round(-hipY),
            (int)Math.round(drawW/2),(int)Math.round(overlap*scale),
            0,0,srcW,Math.min(srcH,hipSrcY+overlap),null);
        torso.dispose();

        g2.dispose();
    }

    private static void drawUsFlag(Graphics2D g,int x,int y) {
        int fx=x-7,fy=y-5,fw=14,fh=9;
        g.setColor(new Color(28,24,18,210));
        g.fillRect(fx-1,fy-1,fw+2,fh+2);
        // Red & white horizontal stripes
        g.setColor(new Color(242,240,234));
        g.fillRect(fx,fy,fw,fh);
        g.setColor(new Color(188,38,44));
        for(int row=0;row<fh;row+=2) g.fillRect(fx,fy+row,fw,1);
        // Blue canton with white stars
        g.setColor(new Color(34,62,138));
        g.fillRect(fx,fy,6,5);
        g.setColor(new Color(248,248,242));
        g.fillRect(fx+1,fy+1,1,1);
        g.fillRect(fx+4,fy+1,1,1);
        g.fillRect(fx+2,fy+3,1,1);
    }

    private static void drawCamoRing(Graphics2D g,int x,int y,boolean heavy) {
        int rx=heavy?40:36,ry=heavy?21:19;
        g.setColor(new Color(138,116,80,190));
        g.setStroke(new BasicStroke(heavy?6f:5f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        g.drawOval(x-rx,y-ry+4,rx*2,ry*2);
        g.setColor(new Color(62,48,30,200));
        g.setStroke(new BasicStroke(1.4f));
        g.drawOval(x-rx-2,y-ry+2,rx*2+4,ry*2+4);
        // Subtle jungle foliage sprigs around the sandbag parapet
        g.setColor(new Color(74,104,48,215));
        int[] ang={20,150,215,325};
        for(int deg:ang) {
            double a=Math.toRadians(deg);
            int fx=x+(int)Math.round(Math.cos(a)*rx),fy=y+4+(int)Math.round(Math.sin(a)*ry);
            g.fillOval(fx-6,fy-4,12,7);
        }
    }

    private static BufferedImage contactShadow() {
        BufferedImage image=new BufferedImage(52,52,BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g=image.createGraphics();
        g.setPaint(new RadialGradientPaint(26,26,26,new float[]{0,.55f,1},
            new Color[]{new Color(27,23,14,146),new Color(27,23,14,70),new Color(27,23,14,0)}));
        g.fillRect(0,0,52,52);
        g.dispose();
        return image;
    }

}
