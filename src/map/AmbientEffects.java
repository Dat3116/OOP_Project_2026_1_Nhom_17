package map;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.GradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.util.Random;

public final class AmbientEffects {
    public static final boolean ENABLE_AMBIENT_EFFECTS=Boolean.parseBoolean(
        System.getProperty("td.ambient","true"));

    private static final int SMOKE_COUNT=24;
    private static final double SMOKE_PERIOD=0.58;
    private static final double SMOKE_LIFE=SMOKE_COUNT*SMOKE_PERIOD;
    private static final double FLIGHT_TIME=20;
    private static final double DUST_LIFE=3.8;
    private static final double[][] DISTANT_SITES={{543,86},{753,85},{1161,83}};
    private static final float[] CLOUD_STOPS={0,.48f,.76f,1};
    private static final double[][] VALLEY_HAZE={{165,130,105},{480,105,118},{703,142,130},{1010,86,92}};
    // Swaying bushes/frond clusters per map: {x, y, scale, phase}
    private static final double[][] EASY_BUSHES={
        {35,165,1.25,0.2},{24,345,1.25,1.1},{38,468,1.3,2.0},{42,530,1.2,0.7},
        {270,175,1.0,2.7},{425,162,1.05,0.4},{725,160,1.0,3.1},{265,452,1.2,1.8},
        {368,305,1.0,1.3},{382,338,0.95,2.5},{818,200,1.0,0.9},{1152,278,1.1,1.5},
        {1125,385,1.05,2.4},{935,475,1.0,2.2},{1125,540,1.1,3.0},{1225,575,1.3,0.8},
        {1195,665,1.35,1.9},{1085,675,1.15,2.8},{855,680,1.1,0.5},{655,675,1.05,3.4}
    };
    private static final double[][] DIEN_BIEN_BUSHES={
        {32,130,1.25,0.0},{24,335,1.2,0.9},{30,425,1.2,1.7},{38,535,1.2,2.4},
        {46,650,1.35,3.1},{128,678,1.15,0.5},{472,690,1.05,1.4},{728,692,1.05,2.2},
        {1140,682,1.15,3.0},{1238,650,1.35,1.1},{1255,275,1.15,2.0},{1248,555,1.2,2.8},
        {272,330,0.95,0.7},{625,238,0.95,1.9},{845,295,0.95,2.6},{985,355,0.95,1.3}
    };
    private static final double[][] HARD_BUSHES={
        {24,225,1.15,0.3},{38,285,1.2,1.2},{52,415,1.15,2.1},{98,445,1.05,2.9},
        {42,570,1.25,0.8},{68,660,1.35,1.7},{215,682,1.15,2.5},{465,685,1.1,0.6},
        {725,680,1.15,1.5},{985,675,1.2,2.4},{1225,650,1.3,3.1},{1248,455,1.2,1.0},
        {1235,240,1.15,2.0},{1135,118,1.05,2.8},{215,295,0.95,0.5},{435,290,0.95,1.6},
        {595,228,0.95,2.7},{722,485,0.95,1.1},{875,585,1.0,2.3},{1025,478,0.95,3.2}
    };
    private static final double[][] CUSTOM_BUSHES={
        {26,205,1.1,0.4},{36,415,1.15,1.3},{48,625,1.2,2.2},{260,675,1.05,3.0},
        {575,672,1.0,0.8},{945,672,1.1,1.7},{1235,515,1.15,2.6},{1240,285,1.1,1.1},
        {640,340,0.9,2.0},{832,330,0.95,2.9},{760,468,0.95,0.5},{1048,430,0.95,1.8}
    };
    private static final double[][] GRASS={
        {62,212,1.1,0.2},{154,242,1.0,1.1},{298,216,0.9,2.0},{438,225,1.0,2.8},
        {520,336,0.95,0.7},{762,258,0.9,1.9},{845,355,1.0,3.1},{615,436,0.85,4.2},
        {322,506,1.0,1.4},{146,568,1.1,2.6},{468,668,0.95,3.5},{745,655,1.0,0.9},
        {925,658,0.95,2.2},{1170,662,1.05,3.8},{1215,505,1.0,1.6},{1145,275,0.9,4.5},
        {86,650,1.15,0.5},{265,672,1.0,2.9},{655,205,0.85,4.0},{1015,248,0.9,1.2}
    };
    private static final double[][] HORIZON_FLASHES={{295,92,0.0},{635,76,4.7},{860,82,9.3}};

    private static final class CloudShadows {
        private static final BufferedImage[] FRAMES=make();

        private static BufferedImage[] make() {
            var images=new BufferedImage[3];
            for(int i=0;i<images.length;i++) {
                int rx=210+i*35,ry=72+i*14;
                var image=new BufferedImage(2*rx,2*ry,BufferedImage.TYPE_INT_ARGB_PRE);
                Graphics2D g=image.createGraphics();
                g.setPaint(new RadialGradientPaint(rx,ry,rx,new float[]{0f,.65f,1f},
                    new Color[]{new Color(14,18,16,22),new Color(14,18,16,10),new Color(14,18,16,0)}));
                g.fillOval(0,0,image.getWidth(),image.getHeight());
                g.dispose();
                images[i]=image;
            }
            return images;
        }
    }

    private final AffineTransform spriteTransform=new AffineTransform();
    private final Random weather=new Random();
    private final BufferedImage[] smoke,dust;
    private final BufferedImage aircraft,haze;
    private double time,flightAt,dustAt,flightHeight;
    private boolean westbound,secondPlane;
    private int dustSite;
    private AmbientScene scene;

    public AmbientEffects() {
        smoke=ENABLE_AMBIENT_EFFECTS?makeClouds(new Color(46,44,42),new Color(94,91,85)):null;
        dust=ENABLE_AMBIENT_EFFECTS?makeClouds(new Color(113,101,82),new Color(171,151,114)):null;
        aircraft=ENABLE_AMBIENT_EFFECTS?makeAircraft():null;
        haze=ENABLE_AMBIENT_EFFECTS?makeHaze():null;
    }

    public void start(GameMap map) {
        scene=map==null?null:map.getAmbientScene();
        time=0;
        if(scene==null||!ENABLE_AMBIENT_EFFECTS) return;
        flightAt=5+weather.nextDouble()*6;
        dustAt=3+weather.nextDouble()*4;
        chooseFlight();
        dustSite=weather.nextInt(DISTANT_SITES.length);
    }

    public void update(double seconds) {
        time+=seconds;
        if(time>flightAt+FLIGHT_TIME) {
            flightAt=time+22+weather.nextDouble()*22;
            chooseFlight();
        }
        if(time>dustAt+DUST_LIFE) {
            dustAt=time+9+weather.nextDouble()*13;
            dustSite=(dustSite+1+weather.nextInt(DISTANT_SITES.length-1))%DISTANT_SITES.length;
        }
    }

    private void chooseFlight() {
        westbound=weather.nextBoolean();
        secondPlane=weather.nextDouble()<.4;
        flightHeight=20+weather.nextDouble()*5;
    }

    public void draw(Graphics2D graphics,MapRenderer mapRenderer) {
        if(!ENABLE_AMBIENT_EFFECTS||scene==null) return;
        Graphics2D layer=(Graphics2D)graphics.create();
        layer.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        drawCloudShadows(layer);
        if(scene!=AmbientScene.WINTER) {
            drawValleyHaze(layer);
            drawAircraft(layer);
        }
        if(scene==AmbientScene.NORMAL) {
            drawHorizonFlashes(layer);
            drawDistantDust(layer);
            drawSmoke(layer);
        }
        layer.setComposite(AlphaComposite.SrcOver);
        layer.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        mapRenderer.drawFlags(layer,time);
        drawMapAnimations(layer);
        drawSceneFires(layer);
        layer.setComposite(AlphaComposite.SrcOver);
        drawBirds(layer);
        drawSwayingFoliage(layer);
        if(scene!=AmbientScene.WINTER&&scene!=AmbientScene.HARD) drawAnimatedButterflies(layer);
        layer.dispose();
    }

    /** Adds lively, smoothly flapping cartoon butterflies and sunlit pollen sparkles on default maps. */
    private void drawAnimatedButterflies(Graphics2D g) {
        g.setComposite(AlphaComposite.SrcOver);
        for(int i=0;i<5;i++) {
            double p=time*(0.42+i*0.07)+i*1.9;
            double bx=160+i*220+Math.sin(p)*95+Math.cos(p*0.6)*40;
            double by=190+(i%3)*155+Math.sin(p*1.7+i)*38;
            double flap=0.28+0.72*Math.abs(Math.sin(time*(9.5+i*1.1)+i));
            Graphics2D bf=(Graphics2D)g.create();
            bf.translate(bx,by);
            bf.rotate(Math.cos(p)*0.35);
            Color wing=i%2==0?new Color(255,222,78,225):new Color(128,224,255,220);
            Color rim=new Color(52,32,16,185);
            int w=(int)Math.max(2,Math.round(6*flap));
            bf.setColor(wing);
            bf.fillOval(-w-1,-4,w,6);
            bf.fillOval(1,-4,w,6);
            bf.setColor(rim);
            bf.setStroke(new java.awt.BasicStroke(1.0f));
            bf.drawOval(-w-1,-4,w,6);
            bf.drawOval(1,-4,w,6);
            bf.fillRect(-1,-3,2,6);
            bf.dispose();
        }
        // Soft sunlit cartoon sparkles drifting across the valley
        for(int i=0;i<10;i++) {
            double cycle=(time*(18+(i%4)*5)+i*137)%1280;
            double sy=110+(i*61)%540+Math.sin(time*1.8+i)*14;
            float pulse=(float)(0.35+0.65*Math.abs(Math.sin(time*2.6+i*1.4)));
            g.setColor(new Color(255,244,176,(int)(140*pulse)));
            g.fillOval((int)cycle,(int)sy,3,3);
        }
    }

    private void drawCloudShadows(Graphics2D g) {
        g.setComposite(AlphaComposite.SrcOver);
        for(int i=0;i<CloudShadows.FRAMES.length;i++) {
            double cycle=(time*(14+i*4)+i*520)%1840;
            int cx=(int)(cycle-280);
            int cy=180+i*185+(int)(Math.sin(time*.25+i)*18);
            BufferedImage shadow=CloudShadows.FRAMES[i];
            g.drawImage(shadow,cx-shadow.getWidth()/2,cy-shadow.getHeight()/2,null);
        }
    }

    private void drawHorizonFlashes(Graphics2D g) {
        g.setComposite(AlphaComposite.SrcOver);
        for(double[] site:HORIZON_FLASHES) {
            double cycle=(time+site[2])%13.5;
            if(cycle>.55) continue;
            float intensity=(float)(Math.sin(cycle/.55*Math.PI)*.75);
            int r=46+(int)(cycle*40);
            g.setPaint(new RadialGradientPaint((float)site[0],(float)site[1],r,
                new float[]{0f,.45f,1f},
                new Color[]{
                    new Color(255,214,132,(int)(120*intensity)),
                    new Color(230,126,52,(int)(52*intensity)),
                    new Color(230,126,52,0)
                }));
            g.fillOval((int)site[0]-r,(int)site[1]-r,r*2,r*2);
        }
    }

    private void drawBirds(Graphics2D g) {
        g.setStroke(new java.awt.BasicStroke(1.3f,java.awt.BasicStroke.CAP_ROUND,java.awt.BasicStroke.JOIN_ROUND));
        g.setColor(new Color(44,48,42,155));
        for(int flock=0;flock<2;flock++) {
            double dir=flock==0?1:-1;
            double cycle=(time*(26+flock*6)+flock*680)%1640;
            double leadX=dir>0?cycle-140:1420-cycle;
            double leadY=68+flock*46+Math.sin(time*.7+flock*2)*14;
            for(int b=0;b<4;b++) {
                double bx=leadX-dir*(b*11+(b%2)*4);
                double by=leadY+(b-1.5)*7+Math.sin(time*2.2+b+flock)*2;
                double flap=Math.sin(time*8.5+b*1.3+flock)*3.5;
                Path2D.Double wing=new Path2D.Double();
                wing.moveTo(bx-5,by+flap);
                wing.quadTo(bx-2,by-2,bx,by);
                wing.quadTo(bx+2,by-2,bx+5,by+flap);
                g.draw(wing);
            }
        }
    }

    private void drawSwayingFoliage(Graphics2D g) {
        double[][] bushes=switch(scene) {
            case EASY -> EASY_BUSHES;
            case NORMAL -> DIEN_BIEN_BUSHES;
            case HARD,WINTER -> HARD_BUSHES;
            case CUSTOM -> CUSTOM_BUSHES;
        };
        for(double[] b:bushes) drawSwayingBush(g,b[0],b[1],b[2],b[3]);
        if(scene==AmbientScene.WINTER) return;
        if(scene==AmbientScene.NORMAL) {
            g.setStroke(new java.awt.BasicStroke(1.6f,java.awt.BasicStroke.CAP_ROUND,java.awt.BasicStroke.JOIN_ROUND));
            for(double[] gr:GRASS) {
                double x=gr[0],y=gr[1],sc=gr[2],ph=gr[3];
                double gust=Math.sin(time*2.6+ph+x*.009)*4.2*sc;
                for(int b=-1;b<=1;b++) {
                    double bx=x+b*4.0*sc;
                    double h=(8.5+(b==0?3.0:0))*sc;
                    double tipX=bx+b*2.5*sc+gust;
                    double tipY=y-h;
                    g.setColor(b==0?new Color(108,136,56,175):new Color(74,102,42,165));
                    Path2D.Double blade=new Path2D.Double();
                    blade.moveTo(bx,y);
                    blade.quadTo(bx+gust*.35,y-h*.55,tipX,tipY);
                    g.draw(blade);
                }
            }
        }
        // Wind-blown leaves and golden valley dust motes
        for(int i=0;i<14;i++) {
            double cycle=(time*(26+(i%5)*7)+i*145)%1440;
            double lx=cycle-70;
            double ly=80+(i*53)%580+Math.sin(time*2.0+i*1.5)*20;
            if(i%2==0) {
                Graphics2D lf=(Graphics2D)g.create();
                lf.translate(lx,ly);
                lf.rotate(time*2.4+i);
                lf.setColor(new Color(98,130,52,150));
                lf.fillOval(-4,-2,8,4);
                lf.dispose();
            } else {
                g.setColor(new Color(242,226,176,95));
                g.fillOval((int)lx,(int)ly,3,3);
            }
        }
    }

    private void drawSwayingBush(Graphics2D g,double x,double y,double sc,double phase) {
        boolean winter=scene==AmbientScene.WINTER;
        // Traveling wind wave bends layered hand-painted olive/golden (or frosted snow) foliage fronds
        double wind=Math.sin(time*2.3+phase+x*.007)*5.6*sc+Math.sin(time*4.1+phase*1.5)*1.5*sc;
        double lift=Math.cos(time*2.3+phase)*1.2*sc;
        // Subtle grounded base shadow
        g.setColor(winter?new Color(44,64,86,68):new Color(22,26,14,72));
        g.fillOval((int)(x-15*sc),(int)(y-3*sc),(int)(30*sc),(int)(8*sc));
        // Back shadow fronds
        g.setStroke(new java.awt.BasicStroke((float)(2.4*sc),java.awt.BasicStroke.CAP_ROUND,java.awt.BasicStroke.JOIN_ROUND));
        for(int f=-3;f<=3;f++) {
            double spread=f*5.8*sc;
            double len=(11.5+(3-Math.abs(f))*3.1)*sc;
            double tipX=x+spread+wind*(.75+Math.abs(f)*.08);
            double tipY=y-len+lift;
            g.setColor(winter?new Color(62,88,112,185):new Color(34,44,20,185));
            Path2D.Double back=new Path2D.Double();
            back.moveTo(x+spread*.2,y+1);
            back.quadTo(x+spread*.55+wind*.32,y-len*.55,tipX,tipY);
            g.draw(back);
        }
        // Mid fronds
        g.setStroke(new java.awt.BasicStroke((float)(1.9*sc),java.awt.BasicStroke.CAP_ROUND,java.awt.BasicStroke.JOIN_ROUND));
        for(int f=-3;f<=3;f++) {
            double spread=f*5.4*sc;
            double len=(10.5+(3-Math.abs(f))*3.0)*sc;
            double tipX=x+spread+wind*(.92+Math.abs(f)*.09);
            double tipY=y-len+lift;
            g.setColor(winter
                ?(f%2==0?new Color(128,162,188,210):new Color(168,198,220,210))
                :(f%2==0?new Color(74,90,38,215):new Color(98,112,48,205)));
            Path2D.Double frond=new Path2D.Double();
            frond.moveTo(x+spread*.18,y);
            frond.quadTo(x+spread*.55+wind*.38,y-len*.52,tipX,tipY);
            g.draw(frond);
        }
        // Sunlit golden-olive or frosted snow blade tips
        g.setStroke(new java.awt.BasicStroke((float)(1.35*sc),java.awt.BasicStroke.CAP_ROUND,java.awt.BasicStroke.JOIN_ROUND));
        for(int f=-2;f<=2;f++) {
            double spread=f*4.8*sc;
            double len=(9.0+(2-Math.abs(f))*3.2)*sc;
            double midX=x+spread*.62+wind*.45;
            double midY=y-len*.52+lift*.5;
            double tipX=x+spread+wind*(1.05+Math.abs(f)*.08);
            double tipY=y-len+lift;
            g.setColor(winter?new Color(232,246,255,220):new Color(152,158,72,200));
            Path2D.Double tip=new Path2D.Double();
            tip.moveTo(midX,midY);
            tip.lineTo(tipX,tipY);
            g.draw(tip);
        }
    }

    private void drawValleyHaze(Graphics2D g) {
        for(int i=0;i<VALLEY_HAZE.length;i++) {
            double phase=time*.12+i*1.9;
            double[] site=VALLEY_HAZE[i];
            drawSprite(g,haze,site[0]+Math.sin(phase)*18,site[1]+Math.sin(phase*.5)*3,
                site[2],15+Math.cos(phase)*4,.23+.065*Math.sin(phase));
        }
    }

    private void drawMapAnimations(Graphics2D g) {
        switch(scene) {
            case EASY -> drawFireGlow(g,1048,152,26,.16);
            case NORMAL -> drawFireGlow(g,1038,148,26,.14);
            case HARD,WINTER -> {
                drawWaterShimmer(g,278,412,24,7,0.0);
                drawWaterShimmer(g,1048,165,22,6,1.8);
                if(scene==AmbientScene.HARD) drawFireGlow(g,1102,308,28,.16);
            }
            case CUSTOM -> {
                drawWaterShimmer(g,85,545,18,6,0.6);
                drawWaterShimmer(g,860,702,24,6,2.1);
                drawFireGlow(g,1144,152,26,.16);
            }
        }
    }

    private void drawSceneFires(Graphics2D g) {
        for(int i=0;i<scene.fires.size();i++) {
            AmbientScene.Fire fire=scene.fires.get(i);
            boolean wreck=scene==AmbientScene.EASY;
            if(fire.rise()>0) {
                drawSmokePlume(g,fire.x(),fire.y()-4,fire.drift(),fire.rise(),
                    wreck?1.1:1.0,wreck?.70:.54,wreck?19:11,wreck?.36:.58+i*.027,i*2.61);
            }
            drawFireGlow(g,fire.x(),fire.y()-2,fire.width()*.42,wreck?.22:.13);
            if(wreck) {
                drawWreckFire(g,fire,i);
            } else {
                BufferedImage frame=DistantFlame.frame(time,i);
                spriteTransform.setToTranslation(fire.x(),fire.y());
                spriteTransform.scale(fire.width()/frame.getWidth(),fire.height()/frame.getHeight());
                spriteTransform.translate(-DistantFlame.PIVOT_X,-DistantFlame.PIVOT_Y);
                g.setComposite(AlphaComposite.SrcOver.derive(fire.rise()>0?.88f:.50f));
                g.drawImage(frame,spriteTransform,null);
            }
        }
    }

    private void drawSmokePlume(Graphics2D g,double ox,double oy,double driftX,double riseY,
            double scale,double maxAlpha,int count,double period,double phaseOffset) {
        if(smoke==null) return;
        double life=count*period;
        double firstAge=(time+phaseOffset)%period;
        long newest=(long)((time+phaseOffset)/period);
        for(int i=count-1;i>=0;i--) {
            double age=firstAge+i*period;
            double t=age/life;
            long puff=newest-i;
            double ph=puff*1.67+phaseOffset;
            double spread=(8+34*t)*scale;
            double x=ox+driftX*Math.pow(t,1.25)+Math.sin(ph+age*1.1)*spread*.22;
            double y=oy-riseY*t+Math.cos(ph)*spread*.10;
            double alpha=maxAlpha*fade(t,.06,.52);
            drawSprite(g,smoke[Math.floorMod(puff,smoke.length)],x,y,spread,spread*.86,alpha);
        }
        g.setComposite(AlphaComposite.SrcOver);
    }

    private static final class WreckFlames {
        private static final BufferedImage[] FRAMES=makeFlames();
    }

    private void drawWreckFire(Graphics2D g,AmbientScene.Fire fire,int index) {
        double phase=index*2.21;
        double pulse=.52+.22*Math.sin(time*6.7+phase)+.14*Math.sin(time*12.7+phase*2);
        double width=fire.width()*(.91+.15*pulse);
        double height=fire.height()*(.77+.34*pulse);
        double x=fire.x()+Math.sin(time*5.3+phase)*width*.022;
        double y=fire.y()-height*.47;
        double clock=time*8+phase*4;
        long tick=(long)clock;
        double blend=clock-tick;
        double opacity=.84+.14*pulse;
        var flames=WreckFlames.FRAMES;
        int frame=Math.floorMod(tick,flames.length);
        drawSprite(g,flames[frame],x,y,width,height,opacity*(1-blend));
        drawSprite(g,flames[(frame+1)%flames.length],x,y,width,height,opacity*blend);
        drawRisingEmbers(g,fire.x(),fire.y(),fire.width(),60,6,phase);
    }

    private static BufferedImage[] makeFlames() {
        BufferedImage[] frames=new BufferedImage[8];
        for(int frame=0;frame<frames.length;frame++) {
            BufferedImage image=new BufferedImage(96,56,BufferedImage.TYPE_INT_ARGB_PRE);
            Graphics2D g=image.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            for(int tongue=0;tongue<7;tongue++) {
                double phase=frame*Math.PI/4+tongue*2.31;
                double x=13+tongue*11.5+2*Math.sin(phase);
                double height=14+12*Math.sin(Math.PI*tongue/6)+8*Math.sin(phase)+5*Math.sin(2*phase);
                double lean=5+5*Math.sin(phase+1.3),base=49+(tongue%3)*2;
                flame(g,x,base,9,height,lean,new Color(255,157,55,181),new Color(181,57,17,85));
                flame(g,x+1,base,5.7,height*.68,lean*.62,new Color(255,223,124,244),new Color(244,102,25,174));
                flame(g,x+.5,base-1,3.1,height*.39,lean*.32,new Color(255,246,176,250),new Color(254,158,53,144));
            }
            g.dispose();
            frames[frame]=image;
        }
        return frames;
    }

    private static void flame(Graphics2D g,double x,double base,double halfWidth,double height,double lean,
                              Color hot,Color edge) {
        var tongue=new Path2D.Double();
        tongue.moveTo(x-halfWidth,base);
        tongue.curveTo(x-halfWidth-2,base-height*.42,x+lean-4,base-height*.57,x+lean,base-height);
        tongue.curveTo(x+lean+5,base-height*.40,x+halfWidth+4,base-height*.35,x+halfWidth,base);
        tongue.quadTo(x,base+3,x-halfWidth,base);
        g.setPaint(new GradientPaint((float)x,(float)(base-height),edge,(float)x,(float)base,hot));
        g.fill(tongue);
    }

    private void drawFireGlow(Graphics2D g,double x,double y,double radius,double baseAlpha) {
        double pulse=baseAlpha*(0.82+0.18*Math.sin(time*7.4+x*.05)+0.10*Math.cos(time*13.1));
        float r=(float)Math.max(8,radius);
        int a=(int)Math.max(0,Math.min(255,pulse*255));
        g.setComposite(AlphaComposite.SrcOver);
        g.setPaint(new RadialGradientPaint((float)x,(float)y,r,new float[]{0f,0.55f,1f},
            new Color[]{new Color(255,156,52,a),new Color(235,96,24,a/2),new Color(220,70,12,0)}));
        g.fillOval((int)(x-r),(int)(y-r),(int)(r*2),(int)(r*2));
    }

    private void drawRisingEmbers(Graphics2D g,double ox,double oy,double spreadX,double riseY,int count,double phase) {
        g.setComposite(AlphaComposite.SrcOver);
        for(int i=0;i<count;i++) {
            double life=1.8+(i%4)*0.45;
            double t=((time+phase+i*0.37)%life)/life;
            double ex=ox+(Math.sin(i*2.7)*0.5)*spreadX+t*26+Math.sin(time*4.5+i*2.1)*6;
            double ey=oy-t*riseY;
            int alpha=(int)(235*fade(t,0.12,0.45));
            if(alpha<=8) continue;
            g.setColor(i%2==0?new Color(255,204,78,alpha):new Color(255,124,38,alpha));
            int sz=t<0.55?3:2;
            g.fillOval((int)ex,(int)ey,sz,sz);
        }
    }

    private void drawWaterShimmer(Graphics2D g,double cx,double cy,double rx,double ry,double phase) {
        g.setComposite(AlphaComposite.SrcOver);
        g.setStroke(new java.awt.BasicStroke(1.3f,java.awt.BasicStroke.CAP_ROUND,java.awt.BasicStroke.JOIN_ROUND));
        for(int i=0;i<3;i++) {
            double t=(time*0.55+phase+i*0.33)%1.0;
            double y=cy+(i-1)*ry*0.55;
            double x=cx-rx*0.55+t*rx*1.1;
            int alpha=(int)(130*Math.sin(t*Math.PI));
            if(alpha<=8) continue;
            g.setColor(new Color(214,236,244,alpha));
            g.drawLine((int)(x-5),(int)y,(int)(x+5),(int)y);
        }
    }

    private void drawSmoke(Graphics2D g) {
        double firstAge=time%SMOKE_PERIOD;
        long newest=(long)(time/SMOKE_PERIOD);
        for(int i=SMOKE_COUNT-1;i>=0;i--) {
            double age=firstAge+i*SMOKE_PERIOD;
            double t=age/SMOKE_LIFE;
            long puff=newest-i;
            double phase=puff*1.73;
            double spread=7+43*t;
            double x=403-134*Math.pow(t,1.47)+Math.sin(phase+age*.62)*spread*.20;
            double y=106-123*t+Math.cos(phase)*spread*.13;
            double alpha=.67*fade(t,.035,.48);
            drawSprite(g,smoke[Math.floorMod(puff,smoke.length)],x,y,spread,spread*.86,alpha);
        }
    }

    private void drawAircraft(Graphics2D g) {
        double progress=(time-flightAt)/FLIGHT_TIME;
        if(progress<=0||progress>=1) return;
        drawPlane(g,progress,0,1);
        if(secondPlane) drawPlane(g,progress-.055,-4,.76);
    }

    private void drawPlane(Graphics2D g,double progress,int altitudeOffset,double scale) {
        if(progress<=0||progress>=1) return;
        double x=westbound?1135-888*progress:247+888*progress;
        double y=flightHeight+altitudeOffset+Math.sin(progress*7)*2;
        double width=22*scale*(.88+.16*Math.sin(progress*Math.PI));
        double height=width*aircraft.getHeight()/aircraft.getWidth();
        drawSprite(g,aircraft,x,y,westbound?-width:width,height,.81*fade(progress,.11,.13));
    }

    private void drawDistantDust(Graphics2D g) {
        double age=time-dustAt;
        if(age<0||age>=DUST_LIFE) return;
        double x=DISTANT_SITES[dustSite][0],y=DISTANT_SITES[dustSite][1];
        if(age<.22) {
            float alpha=(float)(.78*(1-age/.22));
            g.setComposite(AlphaComposite.SrcOver.derive(alpha));
            g.setColor(new Color(211,164,94));
            g.fillOval((int)x-3,(int)y-3,6,4);
            g.setColor(new Color(246,213,150));
            g.fillOval((int)x-1,(int)y-2,3,2);
        }
        for(int i=0;i<5;i++) {
            double elapsed=age-.09*i;
            if(elapsed<=0) continue;
            double t=elapsed/DUST_LIFE;
            double size=4+17*t;
            drawSprite(g,dust[i%dust.length],x+(i-2)*(2+2*t)-2*t,y-1-11*t,
                size,size*.74,.54*fade(t,.05,.73));
        }
    }

    private static double fade(double t,double enter,double exit) {
        return Math.min(1,t/enter)*Math.min(1,(1-t)/exit);
    }

    private void drawSprite(Graphics2D g,BufferedImage sprite,double x,double y,
            double width,double height,double opacity) {
        if(opacity<=0) return;
        spriteTransform.setToTranslation(x-width/2,y-height/2);
        spriteTransform.scale(width/sprite.getWidth(),height/sprite.getHeight());
        g.setComposite(AlphaComposite.SrcOver.derive((float)opacity));
        g.drawImage(sprite,spriteTransform,null);
    }

    private static BufferedImage[] makeClouds(Color shadow,Color light) {
        var sprites=new BufferedImage[6];
        var random=new Random(1954);
        for(int i=0;i<sprites.length;i++) {
            BufferedImage cloud=new BufferedImage(64,64,BufferedImage.TYPE_INT_ARGB_PRE);
            Graphics2D g=cloud.createGraphics();
            for(int lobe=0;lobe<12;lobe++) {
                double angle=random.nextDouble()*Math.PI*2;
                double distance=lobe==0?0:6+random.nextDouble()*11;
                float x=(float)(32+Math.cos(angle)*distance);
                float y=(float)(32+Math.sin(angle)*distance);
                float radius=10+random.nextFloat()*10;
                Color tone=lobe%4==1?light:shadow;
                Color[] stops={withAlpha(tone,200),withAlpha(tone,135),
                    withAlpha(tone,66),withAlpha(tone,0)};
                g.setPaint(new RadialGradientPaint(x,y,radius,CLOUD_STOPS,stops));
                g.fillRect((int)(x-radius),(int)(y-radius),(int)(radius*2+2),(int)(radius*2+2));
            }
            g.dispose();
            sprites[i]=cloud;
        }
        return sprites;
    }

    private static Color withAlpha(Color color,int alpha) {
        return new Color(color.getRed(),color.getGreen(),color.getBlue(),alpha);
    }

    private static BufferedImage makeHaze() {
        BufferedImage image=new BufferedImage(144,32,BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g=image.createGraphics();
        g.scale(4,1);
        g.setPaint(new RadialGradientPaint(18,16,15,CLOUD_STOPS,
            new Color[]{new Color(224,218,190,172),new Color(217,218,201,110),
                new Color(205,213,205,45),new Color(205,213,205,0)}));
        g.fillRect(0,0,36,32);
        g.dispose();
        return image;
    }

    private static BufferedImage makeAircraft() {
        BufferedImage plane=new BufferedImage(96,38,BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g=plane.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        var body=new Path2D.Double();
        body.moveTo(4,19);body.lineTo(8,12);body.lineTo(17,12);body.lineTo(23,17);
        body.lineTo(43,17);body.lineTo(33,7);body.lineTo(44,6);body.lineTo(64,17);
        body.quadTo(83,16,91,22);body.quadTo(82,26,66,25);
        body.lineTo(48,34);body.lineTo(38,33);body.lineTo(48,25);
        body.lineTo(21,23);body.lineTo(9,25);body.closePath();
        g.setColor(new Color(49,54,55));
        g.fill(body);
        g.setColor(new Color(112,119,115));
        g.drawLine(24,18,76,19);
        g.fillOval(74,18,9,3);
        g.dispose();
        return plane;
    }
}
