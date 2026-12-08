package render;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;

/** Reuses the painted pixels for short gait cycles and rotating wheels. */
final class SpriteMotion {
    static final int PHASES=24;
    static final double WALK_CYCLE=36;

    // Wheel centers and projected radii, in source cell coordinates.
    private static final int[][] JEEP={
        {76,202,26,27,192,203,25,27}, {59,182,17,23,150,205,19,23},
        {54,171,13,21,129,206,15,24}, {56,166,12,21,112,206,13,25},
        {63,166,11,20,100,206,10,24}, {64,169,10,19,98,208,9,24,175,200,7,18},
        {78,209,8,23,177,209,8,23}, {75,207,8,19,177,207,10,23},
        {53,202,6,15,157,205,9,23,195,166,8,19}, {52,198,6,13,141,205,12,22,201,174,10,17},
        {89,205,19,23,189,189,16,22}, {70,204,23,25,185,198,24,25},
        {61,202,24,24,182,203,27,25}, {44,187,16,23,111,205,15,24,196,185,18,22},
        {39,176,11,20,96,204,14,23}, {38,162,11,18,92,201,14,24},
        {48,169,11,19,80,199,12,25,200,202,7,17}, {65,208,8,20,185,210,8,20},
        {71,211,7,21,184,211,8,21}, {63,212,7,16,174,207,9,22,212,162,6,17},
        {62,210,7,16,168,200,13,23,220,165,7,21}, {64,208,7,15,150,198,15,23,221,169,13,19},
        {65,207,7,17,161,200,17,23,215,168,12,22}, {84,199,25,26,197,198,25,25}
    };
    // Ends of the visible track's row of five road wheels. Empty rows face the camera.
    private static final int[][] TANK={
        {62,166,195,168,12,11},{43,130,133,173,8,12},{50,129,96,174,5,10},{57,116,74,180,3,9},
        {},{172,179,205,119,4,9},{153,176,223,121,7,10},{106,175,214,130,10,11},
        {64,171,194,167,12,11},{47,135,138,174,8,11},{46,130,94,174,5,10},{57,119,76,181,3,8},
        {},{168,177,208,124,4,9},{140,176,222,120,7,10},{101,178,211,140,10,11}
    };

    // Track runs in hull cell pixels. Entries are endpoints, width and the number of links in the run.
    // Run order is bottom, exposed upper edge, then visible curved ends. Positive phase runs from A to B.
    private static final int[][] BELTS={
        {200,183,54,185,9,12, 45,147,203,147,8,12, 207,151,213,174,11,2, 43,177,39,151,11,2},
        {130,187,38,145,9,8, 35,113,143,161,8,9, 159,158,162,180,14,3, 208,144,211,160,11,2},
        {96,189,43,138,8,7, 38,105,110,173,8,8, 122,152,125,183,17,3, 196,142,199,171,14,3},
        {72,191,56,140,8,6, 83,162,87,186,19,3, 180,158,184,179,17,3},
        {83,164,83,190,21,3, 173,164,173,190,21,3},
        {177,191,204,136,8,6, 157,162,153,187,19,3, 72,158,69,181,18,3},
        {151,188,218,134,8,7, 224,104,150,173,8,8, 133,156,128,185,17,3, 55,143,51,169,14,3},
        {110,188,218,145,9,9, 227,127,108,170,8,10, 93,158,88,184,16,3, 49,143,45,158,12,2},
        {55,186,202,182,9,12, 204,147,46,150,8,12, 213,168,207,148,11,2, 40,150,46,179,11,2},
        {140,189,42,145,9,8, 38,118,151,165,8,9, 164,182,168,158,15,3, 213,166,217,145,12,3},
        {96,191,43,140,8,7, 40,107,113,172,8,8, 126,187,130,153,17,3, 206,173,209,143,15,3},
        {73,191,59,141,8,6, 86,190,83,164,19,3, 181,181,179,155,17,3},
        {83,190,83,164,21,3, 173,190,173,164,21,3},
        {178,191,205,136,8,6, 152,191,157,164,19,3, 68,184,73,159,17,3},
        {145,190,218,134,8,7, 226,107,143,173,8,8, 118,188,125,154,17,3, 50,169,57,146,14,3},
        {111,188,220,150,9,9, 228,130,107,173,8,10, 91,185,95,159,16,3, 47,163,51,145,12,2}
    };

    private SpriteMotion() {}

    static int phaseCount(String id) { return id.equals("jeep-approved-body")?8:PHASES; }

    static int phase(double distance,String id) {
        double cycle=switch(id) {
            case "tank-hull" -> 30;
            case "jeep-approved-body" -> 31;
            default -> WALK_CYCLE;
        };
        return (int)(distance%cycle*phaseCount(id)/cycle);
    }

    static BufferedImage wheels(BufferedImage base,String id,int facing,int phase,double scale) {
        if(phase==0) return base;
        BufferedImage result=copy(base);
        double turn=phase*(2*Math.PI/phaseCount(id));
        if(id.equals("jeep-approved-body")) {
            if(facing>6&&facing<18) turn=-turn;
            int[] wheels=JEEP[facing];
            for(int i=0;i<wheels.length;i+=4)
                rotateWheel(base,result,wheels[i],wheels[i+1],wheels[i+2],wheels[i+3],scale,turn);
        } else if(id.equals("tank-hull")) {
            int[] track=TANK[facing];
            if(track.length>0) {
                if(facing>4&&facing<12) turn=-turn;
                for(int i=0;i<5;i++) {
                    double fraction=i/4.0;
                    double x=track[0]+(track[2]-track[0])*fraction;
                    double y=track[1]+(track[3]-track[1])*fraction;
                    rotateWheel(base,result,x,y,track[4],track[5],scale,turn);
                }
            }
            int[] belts=BELTS[facing];
            double linkPhase=(phase*4.0/PHASES)%1;
            for(int i=0;i<belts.length;i+=6) moveTreads(base,result,belts,i,scale,linkPhase);
        }
        return result;
    }

    private static void rotateWheel(BufferedImage source,BufferedImage result,double x,double y,
                                    int radiusX,int radiusY,double scale,double turn) {
        double cx=x*scale,cy=y*scale,rx=radiusX*scale,ry=radiusY*scale;
        double c=Math.cos(turn),s=Math.sin(turn);
        int minX=Math.max(0,(int)(cx-rx)),maxX=Math.min(source.getWidth()-1,(int)(cx+rx));
        int minY=Math.max(0,(int)(cy-ry)),maxY=Math.min(source.getHeight()-1,(int)(cy+ry));
        for(int row=minY;row<=maxY;row++) {
            for(int col=minX;col<=maxX;col++) {
                double u=(col-cx)/rx,v=(row-cy)/ry;
                double radius=u*u+v*v;
                if(radius>=1) continue;
                int fromX=(int)Math.round(cx+rx*(c*u+s*v));
                int fromY=(int)Math.round(cy+ry*(c*v-s*u));
                int original=source.getRGB(col,row),swatch=source.getRGB(fromX,fromY);
                if((original>>>24)<230||(swatch>>>24)<230) continue;
                double amount=Math.min(1,(1-radius)*3)*.75;
                result.setRGB(col,row,0xff000000|blend(original,swatch,16,amount)<<16
                    |blend(original,swatch,8,amount)<<8|blend(original,swatch,0,amount));
            }
        }
    }

    private static int blend(int left,int right,int shift,double amount) {
        return (int)Math.round((left>>shift&255)*(1-amount)+(right>>shift&255)*amount);
    }

    private static void moveTreads(BufferedImage source,BufferedImage result,int[] belt,int i,double scale,double phase) {
        double ax=belt[i]*scale,ay=belt[i+1]*scale,bx=belt[i+2]*scale,by=belt[i+3]*scale;
        double length=Math.hypot(bx-ax,by-ay),tx=(bx-ax)/length,ty=(by-ay)/length;
        double radius=belt[i+4]*scale*.5,pitch=length/belt[i+5];
        int left=Math.max(1,(int)Math.floor(Math.min(ax,bx)-radius));
        int right=Math.min(source.getWidth()-2,(int)Math.ceil(Math.max(ax,bx)+radius));
        int top=Math.max(1,(int)Math.floor(Math.min(ay,by)-radius));
        int bottom=Math.min(source.getHeight()-2,(int)Math.ceil(Math.max(ay,by)+radius));
        for(int y=top;y<=bottom;y++) for(int x=left;x<=right;x++) {
            double along=(x-ax)*tx+(y-ay)*ty;
            double across=Math.abs((y-ay)*tx-(x-ax)*ty);
            double weight=Math.min(1,radius-across)*Math.min(1,Math.min(along,length-along));
            if(weight<=0) continue;
            int original=source.getRGB(x,y);
            if((original>>>24)<190) continue;
            double back=-Math.min(along,pitch*phase),ahead=Math.min(length-along,pitch*(1-phase));
            int first=sample(source,x+tx*back,y+ty*back,original);
            int next=sample(source,x+tx*ahead,y+ty*ahead,original);
            int moving=mix(first,next,phase);
            result.setRGB(x,y,mix(result.getRGB(x,y),moving,weight));
        }
    }

    private static int sample(BufferedImage source,double x,double y,int fallback) {
        int u=(int)x,v=(int)y;
        int a=source.getRGB(u,v),b=source.getRGB(u+1,v),c=source.getRGB(u,v+1),d=source.getRGB(u+1,v+1);
        if((a>>>24)<180) a=fallback;
        if((b>>>24)<180) b=fallback;
        if((c>>>24)<180) c=fallback;
        if((d>>>24)<180) d=fallback;
        return mix(mix(a,b,x-u),mix(c,d,x-u),y-v);
    }

    private static int mix(int from,int to,double weight) {
        return (from&0xff000000)|blend(from,to,16,weight)<<16|blend(from,to,8,weight)<<8|blend(from,to,0,weight);
    }

    static BufferedImage walk(BufferedImage base,String id,int facing,int phase,double scale) {
        int size=(int)Math.round(base.getWidth()*scale);
        // Draw limbs at twice display resolution so narrow diagonals survive the gait cycle.
        BufferedImage result=new BufferedImage(2*size,2*size,BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g=result.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        double renderScale=result.getWidth()/(double)base.getWidth();
        g.scale(renderScale,renderScale);
        double heading=facing*Math.PI/8,cycle=phase*2*Math.PI/PHASES;
        double hipY=113-Math.abs(Math.sin(cycle))*3.5;
        boolean profile=facing==0||facing==8;
        boolean nearLeft=facing<=3||facing>=9&&facing<=11;
        // Pull the rear leg out of the profile silhouette. The visible boot supplies its hidden shape.
        drawLeg(g,base,id,facing,!nearLeft,profile,hipY,heading,cycle+(nearLeft?Math.PI:0),true);
        g.setComposite(AlphaComposite.SrcAtop);
        g.setColor(new Color(30,24,17,38));
        g.fillRect(0,100,base.getWidth(),110);
        g.setComposite(AlphaComposite.SrcOver);
        drawLeg(g,base,id,facing,nearLeft,profile,hipY,heading,cycle+(nearLeft?0:Math.PI),false);
        g.translate(.8*Math.sin(2*cycle),hipY-113);
        g.drawImage(base,0,0,base.getWidth(),114,0,0,base.getWidth(),114,null);
        g.dispose();
        return SpriteScale.resize(result,size,size);
    }

    private static void drawLeg(Graphics2D g,BufferedImage base,String id,int facing,boolean left,boolean profile,
                                double hipY,double heading,double cycle,boolean far) {
        double direction=Math.cos(heading),depth=Math.sin(heading);
        // The planted boot travels backward relative to the torso. Lift it on the recovery stroke.
        double step=Math.cos(cycle),lift=Math.max(0,-Math.sin(cycle));
        double footX=31*direction*step,footY=14*depth*step-15*lift;
        if(Math.abs(direction)<.4) footX+=(left?-1:1)*3*lift;
        double kneeX=footX*.58+6*direction*lift,kneeY=footY*.30-3*lift;
        Path2D mask=legMask(id,facing,left,profile);
        Graphics2D leg=(Graphics2D)g.create();
        if(profile&&far) leg.translate(-3*direction,-4);
        paintLegSection(leg,base,mask,113,139,0,hipY,kneeX,139+kneeY);
        paintLegSection(leg,base,mask,139,180,kneeX,139+kneeY,footX,180+footY);
        leg.dispose();
    }

    private static Path2D legMask(String id,int facing,boolean left,boolean profile) {
        int seam=id.equals("scout")?126:128;
        int boot=switch(facing) {
            case 1,2,13,14,15 -> seam+5;
            case 5,6,7,9,10 -> seam-4;
            default -> seam;
        };
        Path2D mask=new Path2D.Double();
        if(profile) {
            int inner=facing==0?98:151,outer=facing==0?155:99,ankle=facing==0?140:112;
            mask.moveTo(inner,110);
            mask.lineTo(outer,110);
            mask.lineTo(ankle,155);
            mask.lineTo(outer,165);
            mask.lineTo(outer,180);
            mask.lineTo(inner,180);
        } else {
            int edge=left?0:256;
            mask.moveTo(edge,110);
            mask.lineTo(seam,110);
            mask.lineTo(seam,136);
            mask.lineTo(boot,162);
            mask.lineTo(boot,180);
            mask.lineTo(edge,180);
        }
        mask.closePath();
        return mask;
    }

    private static void paintLegSection(Graphics2D graphics,BufferedImage source,Path2D mask,
                                        int top,int bottom,double ax,double ay,double bx,double by) {
        Graphics2D g=(Graphics2D)graphics.create();
        double dx=(bx-ax)/(bottom-top),dy=(by-ay)/(bottom-top);
        g.transform(new AffineTransform(1,0,dx,dy,ax-dx*top,ay-dy*top));
        g.clip(mask);
        g.drawImage(source,0,top,source.getWidth(),bottom,0,top,source.getWidth(),bottom,null);
        g.dispose();
    }

    private static BufferedImage copy(BufferedImage source) {
        BufferedImage result=new BufferedImage(source.getWidth(),source.getHeight(),BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g=result.createGraphics();
        g.drawImage(source,0,0,null);
        g.dispose();
        return result;
    }
}
