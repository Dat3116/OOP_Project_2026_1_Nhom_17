package map;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.util.Random;
import render.NightLighting;

public final class AmbientEffects {
    public static final boolean ENABLE_AMBIENT_EFFECTS=Boolean.parseBoolean(
        System.getProperty("td.ambient","true"));

    private static final int SMOKE_COUNT=24;
    private static final double SMOKE_PERIOD=0.58;
    private static final double SMOKE_LIFE=SMOKE_COUNT*SMOKE_PERIOD;
    private static final double DUST_LIFE=3.8;
    private static final int MIN_CLOUD_SIZE=6,MAX_CLOUD_SIZE=70;
    private static final double[][] DISTANT_SITES={{543,86},{753,85},{1161,83}};
    private static final float[] CLOUD_STOPS={0,.48f,.76f,1};
    private static final double[][] VALLEY_HAZE={{165,130,105},{480,105,118},{703,142,130},{1010,86,92}};

    private final AffineTransform spriteTransform=new AffineTransform();
    private final Random weather=new Random();
    private final NightLighting lighting=new NightLighting();
    private AmbientScene scene=AmbientScene.EMPTY;
    private double time,flightAt,dustAt,flightHeight,night;
    private boolean westbound,secondPlane;
    private int dustSite;

    private static final class Art {
        static final BufferedImage[] SMOKE=makeClouds(new Color(46,44,42),new Color(94,91,85));
        static final BufferedImage[][] SIZED_SMOKE=cacheCloudSizes(SMOKE);
        static final BufferedImage[] DUST=makeClouds(new Color(113,101,82),new Color(171,151,114));
        static final BufferedImage AIRCRAFT=makeAircraft();
        static final BufferedImage HAZE=makeHaze();
        static final BufferedImage[] FLAMES=makeFlames();
        static final AlphaComposite[] OPACITIES=makeOpacities();
        static void preload() {}
    }

    public static void prepare(GameMap map) {
        if(!ENABLE_AMBIENT_EFFECTS) return;
        Art.preload();
        var scene=AmbientScene.forMap(map);
        if(scene.flight()!=null&&!scene.fires().isEmpty()) DistantFlame.frame(0,0);
    }

    public void start(GameMap map) {
        scene=AmbientScene.forMap(map);
        time=0;
        night=0;
        if(!ENABLE_AMBIENT_EFFECTS) return;
        var flight=scene.flight();
        if(flight!=null) flightAt=flight.firstDelay()+weather.nextDouble()*6;
        if(scene.normal()) dustAt=3+weather.nextDouble()*4;
        if(flight!=null) chooseFlight(flight);
        if(scene.normal()) dustSite=weather.nextInt(DISTANT_SITES.length);
    }

    public void setNight(double darkness) { night=darkness; }

    public void update(double seconds) {
        time+=seconds;
        var flight=scene.flight();
        if(flight!=null&&time>flightAt+flight.duration()) {
            flightAt=time+flight.rest()+weather.nextDouble()*22;
            chooseFlight(flight);
        }
        if(scene.normal()&&time>dustAt+DUST_LIFE) {
            dustAt=time+9+weather.nextDouble()*13;
            dustSite=(dustSite+1+weather.nextInt(DISTANT_SITES.length-1))%DISTANT_SITES.length;
        }
    }

    private void chooseFlight(AmbientScene.Flight flight) {
        westbound=weather.nextBoolean();
        secondPlane=weather.nextDouble()<.4;
        flightHeight=flight.altitude()+weather.nextDouble()*flight.variation();
    }

    public void draw(Graphics2D graphics,MapRenderer map) {
        if(!ENABLE_AMBIENT_EFFECTS||scene==AmbientScene.EMPTY) return;
        Graphics2D layer=(Graphics2D)graphics.create();
        layer.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        if(scene.normal()) drawValleyHaze(layer);
        if(scene.flight()!=null) drawAircraft(layer,scene.flight());
        if(scene.normal()) {
            drawDistantDust(layer);
            if(map.hasRestoredBackground()) drawNormalSmoke(layer);
            map.drawFlags(layer,time);
        }
        for(int i=0;i<scene.fires().size();i++) {
            AmbientScene.Fire fire=scene.fires().get(i);
            drawFireSmoke(layer,fire,i);
            if(fire.foreground()) drawJeepFire(layer,fire,i);
            else drawHorizonFire(layer,fire,i);
        }
        layer.dispose();
    }

    private void drawValleyHaze(Graphics2D g) {
        for(int i=0;i<VALLEY_HAZE.length;i++) {
            double phase=time*.12+i*1.9;
            double[] site=VALLEY_HAZE[i];
            drawSprite(g,Art.HAZE,site[0]+Math.sin(phase)*18,site[1]+Math.sin(phase*.5)*3,
                site[2],15+Math.cos(phase)*4,.23+.065*Math.sin(phase));
        }
    }

    private void drawNormalSmoke(Graphics2D g) {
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
            drawSprite(g,Art.SMOKE[Math.floorMod(puff,Art.SMOKE.length)],x,y,spread,spread*.86,alpha);
        }
    }

    private void drawFireSmoke(Graphics2D g,AmbientScene.Fire fire,int index) {
        if(fire.rise()==0) return;
        boolean foreground=fire.foreground();
        int count=foreground?22:11;
        double period=foreground?.36:.58+index*.027;
        double lifetime=(count-1)*period;
        double clock=time+index*2.61;
        long newest=(long)(clock/period);
        for(long puff=newest-count;puff<=newest;puff++) {
            double phase=puff*1.73+index*3.17;
            double age=clock-puff*period-.19*period*Math.sin(phase*2.3);
            if(age<=0||age>=lifetime) continue;
            double t=age/lifetime;
            double size=(foreground?16+46*t:8+48*t)*(.88+.16*Math.cos(phase));
            double drift=fire.drift()*t*(.46+.54*t);
            double x=fire.x()+drift+(.20*size+2)*Math.sin(phase+age*.68);
            double y=fire.y()-5-fire.rise()*t+size*.105*Math.cos(phase);
            double alpha=(foreground?.65:.58)*fade(t,.055,.48);
            drawFireCloud(g,Math.floorMod(puff+index,Art.SMOKE.length),x,y,size,alpha);
        }
    }

    private void drawJeepFire(Graphics2D g,AmbientScene.Fire fire,int index) {
        double phase=index*2.21;
        double pulse=.52+.22*Math.sin(time*6.7+phase)+.14*Math.sin(time*12.7+phase*2);
        double width=fire.width()*(.91+.15*pulse);
        double height=fire.height()*(.77+.34*pulse);
        double x=fire.x()+Math.sin(time*5.3+phase)*width*.022;
        double y=fire.y()-height*.47;
        long tick=(long)(time*8+phase*4);
        double blend=time*8+phase*4-tick;
        double opacity=.84+.14*pulse;
        int frame=Math.floorMod(tick,Art.FLAMES.length);
        g.setComposite(opacity(.11+.1*pulse+.26*night));
        lighting.lamp(g,(int)fire.x(),(int)fire.y()-2,(int)(fire.width()*.49),false);
        drawSprite(g,Art.FLAMES[frame],x,y,width,height,opacity*(1-blend));
        drawSprite(g,Art.FLAMES[(frame+1)%Art.FLAMES.length],x,y,width,height,opacity*blend);
        drawEmbers(g,fire,index);
    }

    private void drawHorizonFire(Graphics2D g,AmbientScene.Fire fire,int index) {
        double pulse=Math.sin(time*6.3+index*2.31);
        double strength=fire.rise()>0?1:.55;
        g.setComposite(opacity((.14+.025*pulse+.21*night)*strength));
        lighting.lamp(g,(int)fire.x(),(int)fire.y()-2,(int)(fire.width()*.40),false);

        BufferedImage frame=DistantFlame.frame(time,index);
        spriteTransform.setToTranslation(fire.x(),fire.y());
        spriteTransform.scale(fire.width()/frame.getWidth(),fire.height()/frame.getHeight());
        spriteTransform.translate(-DistantFlame.PIVOT_X,-DistantFlame.PIVOT_Y);
        g.setComposite(opacity((.84+.10*night)*strength));
        g.drawImage(frame,spriteTransform,null);
        if(fire.flash()) drawDistantFlash(g,fire);
    }

    private static final Color EMBER=new Color(255,182,75);

    private void drawEmbers(Graphics2D g,AmbientScene.Fire fire,int index) {
        g.setColor(EMBER);
        for(int i=0;i<3;i++) {
            double age=(time+i*.86+index*1.21)%2.6;
            if(age>.68) continue;
            double t=age/.68;
            g.setComposite(opacity(.66*fade(t,.13,.74)));
            int x=(int)(fire.x()+(i-1)*5+age*8);
            int y=(int)(fire.y()-fire.height()*.50-24*age);
            g.fillRect(x,y,1+i%2,1);
        }
    }

    private void drawDistantFlash(Graphics2D g,AmbientScene.Fire fire) {
        double age=(time+19)%53;
        if(age>=2.3) return;
        double x=fire.x()+fire.width()*.23,y=fire.y()-3;
        if(age<.26) {
            g.setComposite(opacity(.54*(1-age/.26)));
            lighting.lamp(g,(int)x,(int)y,13,false);
        }
        double t=age/2.3;
        drawFireCloud(g,4,x+12*t,y-17*t,11+24*t,.42*fade(t,.10,.75));
    }

    private static void drawFireCloud(Graphics2D g,int variant,double x,double y,double size,double alpha) {
        int width=Math.max(MIN_CLOUD_SIZE,Math.min(MAX_CLOUD_SIZE,(int)Math.round(size)));
        BufferedImage sprite=Art.SIZED_SMOKE[variant][width-MIN_CLOUD_SIZE];
        int left=(int)Math.round(x-width*.5),top=(int)Math.round(y-sprite.getHeight()*.5);
        if(alpha<=0||left>=GameMap.WIDTH||left+width<=0
            ||top>=GameMap.HEIGHT||top+sprite.getHeight()<=0) return;
        g.setComposite(opacity(alpha));
        g.drawImage(sprite,left,top,null);
    }

    private static BufferedImage[][] cacheCloudSizes(BufferedImage[] clouds) {
        var sprites=new BufferedImage[clouds.length][MAX_CLOUD_SIZE-MIN_CLOUD_SIZE+1];
        for(int i=0;i<clouds.length;i++) for(int w=MIN_CLOUD_SIZE;w<=MAX_CLOUD_SIZE;w++) {
            int h=(int)Math.round(w*.83);
            BufferedImage sprite=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB_PRE);
            Graphics2D g=sprite.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(clouds[i],0,0,w,h,null);
            g.dispose();
            sprites[i][w-MIN_CLOUD_SIZE]=sprite;
        }
        return sprites;
    }

    private void drawAircraft(Graphics2D g,AmbientScene.Flight flight) {
        double progress=(time-flightAt)/flight.duration();
        if(progress<=0||progress>=1) return;
        drawPlane(g,flight,progress,0,1);
        if(secondPlane) drawPlane(g,flight,progress-.055,-4,.76);
    }

    private void drawPlane(Graphics2D g,AmbientScene.Flight flight,double progress,int altitudeOffset,double scale) {
        if(progress<=0||progress>=1) return;
        double span=flight.endX()-flight.startX();
        double x=westbound?flight.endX()-span*progress:flight.startX()+span*progress;
        double y=flightHeight+altitudeOffset+Math.sin(progress*7)*2;
        double width=flight.width()*scale*(.88+.16*Math.sin(progress*Math.PI));
        double height=width*Art.AIRCRAFT.getHeight()/Art.AIRCRAFT.getWidth();
        drawSprite(g,Art.AIRCRAFT,x,y,westbound?-width:width,height,flight.opacity()*fade(progress,.11,.13));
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
            drawSprite(g,Art.DUST[i%Art.DUST.length],x+(i-2)*(2+2*t)-2*t,y-1-11*t,
                size,size*.74,.54*fade(t,.05,.73));
        }
    }

    private static double fade(double t,double enter,double exit) {
        return Math.min(1,t/enter)*Math.min(1,(1-t)/exit);
    }

    private void drawSprite(Graphics2D g,BufferedImage sprite,double x,double y,
            double width,double height,double opacity) {
        double halfWidth=Math.abs(width)*.5,halfHeight=height*.5;
        if(opacity<=0||x+halfWidth<0||x-halfWidth>GameMap.WIDTH
            ||y+halfHeight<0||y-halfHeight>GameMap.HEIGHT) return;
        spriteTransform.setToTranslation(x-width/2,y-height/2);
        spriteTransform.scale(width/sprite.getWidth(),height/sprite.getHeight());
        g.setComposite(opacity(opacity));
        g.drawImage(sprite,spriteTransform,null);
    }

    private static AlphaComposite opacity(double alpha) {
        return Art.OPACITIES[(int)Math.round(alpha*(Art.OPACITIES.length-1))];
    }

    private static AlphaComposite[] makeOpacities() {
        AlphaComposite[] values=new AlphaComposite[256];
        for(int i=0;i<values.length;i++) values[i]=AlphaComposite.SrcOver.derive(i/255f);
        return values;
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
