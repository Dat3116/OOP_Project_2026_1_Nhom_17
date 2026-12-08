package map;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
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
    private static final double[][] FLAGS={
        {1071.5,44.5,32,21,0.0},
        {975.0,152.3,20,14,1.3},
        {1242.0,163.0,18,13,2.4},
        {1106.5,215.8,22,14,3.7},
        {1054.0,601.4,23,14,4.9}
    };
    private static final double[][] GRASS={
        {62,212,1.1,0.2},{154,242,1.0,1.1},{298,216,0.9,2.0},{438,225,1.0,2.8},
        {520,336,0.95,0.7},{762,258,0.9,1.9},{845,355,1.0,3.1},{615,436,0.85,4.2},
        {322,506,1.0,1.4},{146,568,1.1,2.6},{468,668,0.95,3.5},{745,655,1.0,0.9},
        {925,658,0.95,2.2},{1170,662,1.05,3.8},{1215,505,1.0,1.6},{1145,275,0.9,4.5},
        {86,650,1.15,0.5},{265,672,1.0,2.9},{655,205,0.85,4.0},{1015,248,0.9,1.2}
    };
    private static final double[][] CANOPY={
        {58,42,42,26,0.0},{118,28,36,24,0.8},{152,66,34,22,1.5},{86,86,38,24,2.1},
        {26,105,30,22,2.9},{1248,280,30,20,1.1},{1252,415,32,24,2.3},{1240,660,36,26,3.2},
        {42,670,38,24,0.6},{118,688,32,20,1.9}
    };
    private static final double[][] HORIZON_FLASHES={{295,92,0.0},{635,76,4.7},{860,82,9.3}};

    private final AffineTransform spriteTransform=new AffineTransform();
    private final Random weather=new Random();
    private final BufferedImage[] smoke,dust;
    private final BufferedImage aircraft,haze;
    private double time,flightAt,dustAt,flightHeight;
    private boolean westbound,secondPlane;
    private int dustSite;

    public AmbientEffects() {
        smoke=ENABLE_AMBIENT_EFFECTS?makeClouds(new Color(46,44,42),new Color(94,91,85)):null;
        dust=ENABLE_AMBIENT_EFFECTS?makeClouds(new Color(113,101,82),new Color(171,151,114)):null;
        aircraft=ENABLE_AMBIENT_EFFECTS?makeAircraft():null;
        haze=ENABLE_AMBIENT_EFFECTS?makeHaze():null;
        reset();
    }

    public void reset() {
        time=0;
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

    public void draw(Graphics2D graphics,boolean restoredBackground) {
        if(!ENABLE_AMBIENT_EFFECTS) return;
        Graphics2D layer=(Graphics2D)graphics.create();
        layer.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        drawCloudShadows(layer);
        drawHorizonFlashes(layer);
        drawValleyHaze(layer);
        drawAircraft(layer);
        drawDistantDust(layer);
        if(restoredBackground) drawSmoke(layer);
        layer.setComposite(AlphaComposite.SrcOver);
        layer.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        drawBirds(layer);
        drawSwayingFoliage(layer);
        drawWavingFlags(layer);
        layer.dispose();
    }

    private void drawCloudShadows(Graphics2D g) {
        g.setComposite(AlphaComposite.SrcOver);
        for(int i=0;i<3;i++) {
            double cycle=(time*(14+i*4)+i*520)%1840;
            int cx=(int)(cycle-280);
            int cy=180+i*185+(int)(Math.sin(time*.25+i)*18);
            int rx=210+i*35,ry=72+i*14;
            g.setPaint(new RadialGradientPaint(cx,cy,rx,
                new float[]{0f,.65f,1f},
                new Color[]{new Color(14,18,16,22),new Color(14,18,16,10),new Color(14,18,16,0)}));
            g.fillOval(cx-rx,cy-ry,rx*2,ry*2);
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

    private void drawWavingFlags(Graphics2D g) {
        for(double[] f:FLAGS) {
            drawFlag(g,f[0],f[1],f[2],f[3],time,f[4]);
        }
    }

    private void drawSwayingFoliage(Graphics2D g) {
        for(double[] c:CANOPY) {
            double sway=Math.sin(time*1.85+c[4]+c[0]*.006)*3.6;
            double lift=Math.cos(time*1.4+c[4])*1.2;
            int cx=(int)Math.round(c[0]+sway),cy=(int)Math.round(c[1]+lift);
            int rx=(int)c[2],ry=(int)c[3];
            g.setColor(new Color(62,92,38,74));
            g.fillOval(cx-rx,cy-ry,rx*2,ry*2);
            g.setColor(new Color(102,134,54,58));
            g.fillOval(cx-rx/2,cy-ry+2,rx,ry);
        }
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

    private void drawValleyHaze(Graphics2D g) {
        for(int i=0;i<VALLEY_HAZE.length;i++) {
            double phase=time*.12+i*1.9;
            double[] site=VALLEY_HAZE[i];
            drawSprite(g,haze,site[0]+Math.sin(phase)*18,site[1]+Math.sin(phase*.5)*3,
                site[2],15+Math.cos(phase)*4,.23+.065*Math.sin(phase));
        }
    }

    /** Renders a smooth, opaque, anti-aliased waving Vietnamese flag anchored at (px, py). */
    public static void drawFlag(Graphics2D g,double px,double py,double w,double h,double time,double phase) {
        Graphics2D fg=(Graphics2D)g.create();
        fg.setComposite(AlphaComposite.SrcOver);
        fg.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        int slices=24;
        double sw=w/slices;
        double amp=h*.15;
        double[] topY=new double[slices+1];
        double[] botY=new double[slices+1];
        double[] dx=new double[slices+1];
        for(int i=0;i<=slices;i++) {
            double t=i/(double)slices;
            double env=Math.pow(t,.85);
            double wave=Math.sin(time*3.4-t*3.8+phase)*.74+Math.sin(time*5.3-t*6.2+phase*1.6)*.26;
            double flutter=wave*amp*env;
            // Slight foreshortening as cloth bends
            dx[i]=px+t*w*(1-.03*Math.abs(wave)*env);
            topY[i]=py+flutter;
            botY[i]=py+h+flutter*(1+.08*t);
        }
        for(int i=0;i<slices;i++) {
            double t=(i+.5)/slices;
            double slope=(topY[i+1]-topY[i])/Math.max(.5,sw);
            double shade=Math.max(-1,Math.min(1,-slope*1.9));
            int r=(int)Math.round(198+shade*28);
            int gr=(int)Math.round(32+Math.max(0,shade)*16);
            int b=(int)Math.round(28+Math.max(0,shade)*12);
            Path2D.Double seg=new Path2D.Double();
            seg.moveTo(dx[i],topY[i]);
            seg.lineTo(dx[i+1]+.45,topY[i+1]);
            seg.lineTo(dx[i+1]+.45,botY[i+1]);
            seg.lineTo(dx[i],botY[i]);
            seg.closePath();
            fg.setColor(new Color(Math.min(238,Math.max(145,r)),gr,b));
            fg.fill(seg);
        }
        // Crisp dark hand-painted outline around the waving cloth
        Path2D.Double outline=new Path2D.Double();
        outline.moveTo(dx[0],topY[0]);
        for(int i=1;i<=slices;i++) outline.lineTo(dx[i],topY[i]);
        for(int i=slices;i>=0;i--) outline.lineTo(dx[i],botY[i]);
        outline.closePath();
        fg.setColor(new Color(42,22,16,215));
        fg.setStroke(new java.awt.BasicStroke((float)Math.max(1.0,h*.065),
            java.awt.BasicStroke.CAP_ROUND,java.awt.BasicStroke.JOIN_ROUND));
        fg.draw(outline);

        // Golden 5-pointed star riding and tilting smoothly with the center cloth wave
        int mid=slices/2;
        double starX=(dx[mid-1]+dx[mid+1])*.5;
        double starY=(topY[mid]+botY[mid])*.5;
        double localSlope=Math.atan2(topY[mid+2]-topY[mid-2],dx[mid+2]-dx[mid-2]);
        double outer=h*.29,inner=outer*.40;
        Path2D.Double star=new Path2D.Double();
        for(int k=0;k<10;k++) {
            double a=-Math.PI/2+k*Math.PI/5+localSlope*.45;
            double rad=k%2==0?outer:inner;
            double sx=starX+Math.cos(a)*rad,sy=starY+Math.sin(a)*rad;
            if(k==0) star.moveTo(sx,sy); else star.lineTo(sx,sy);
        }
        star.closePath();
        fg.setColor(new Color(92,48,12,185));
        fg.setStroke(new java.awt.BasicStroke((float)Math.max(.8,h*.045)));
        fg.draw(star);
        fg.setColor(new Color(255,222,68));
        fg.fill(star);
        fg.dispose();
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
