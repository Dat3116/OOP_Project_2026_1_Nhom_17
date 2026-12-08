package render;

import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;

/** Reprojects existing tower artwork once per direction and caches it at game scale. */
final class TowerGroundArt {
    // Median depth/width of the painted circular emplacements in Dien Bien Phu.
    static final double MAP_DEPTH=.522;
    private static final double MAP_HEIGHT=Math.sqrt(1-MAP_DEPTH*MAP_DEPTH);
    private static final int SUPERSAMPLE=2, MESH_STEP=4;
    // Allow the longest projected barrel and trail legs to cast past the axle in both directions.
    private static final int SHADOW_PAD=34, SHADOW_RGB=0x261d12;
    // Crates and sandbag walls in the painting cast short shadows to the lower right.
    private static final double SHADOW_X=.34, SHADOW_DEPTH=.29;
    private static final double AXLE_FLOOR_Y=9, AXLE_HALF_DEPTH=16;

    record Camera(double sourceDepth,double muzzleReach,double contactRadius,double deckY,double deckRadius,
                  double strength) {
        Camera {
            if(!Double.isFinite(strength)||strength<0||strength>1)
                throw new IllegalArgumentException("Perspective strength must be between 0 and 1");
        }
    }

    record Barrel(Point2D.Double collar,double halfWidth,double drop) {
        double offset(Point2D.Double muzzle,double x,double y) {
            double dx=muzzle.x-collar.x,dy=muzzle.y-collar.y;
            double along=((x-collar.x)*dx+(y-collar.y)*dy)/(dx*dx+dy*dy);
            double lateral=Math.abs((x-collar.x)*dy-(y-collar.y)*dx)/Math.hypot(dx,dy);
            // Keep the rim together as it moves. Blend the displacement back along the tube and into the collar.
            double barrel=smooth((along+.64)/1.32)*(1-smooth((along-1.36)/.36));
            return drop*barrel*(1-smooth((lateral-halfWidth)/10));
        }
    }

    record Finish(double shadowStrength,double earthTint) {}

    record Axle(Point2D.Double left,Point2D.Double right) {}

    private record Wheel(Point2D.Double foot,double shift,double blendWidth) {
        double offset(double x,double y) {
            double across=1-smooth((Math.abs(x-foot.x)-15)/(blendWidth-15));
            double belowAxle=smooth((y-foot.y+64)/47);
            return shift*across*belowAxle;
        }
    }

    record Frame(BufferedImage sprite,int left,int top,BufferedImage shadow,int shadowLeft,int shadowTop,Point muzzle) {
        void draw(Graphics2D g,int x,int y) {
            g.drawImage(sprite,x+left,y+top,null);
        }

        void drawShadow(Graphics2D g,int x,int y) {
            g.drawImage(shadow,x+shadowLeft,y+shadowTop,null);
        }
    }

    private TowerGroundArt() {}

    private record Surface(BufferedImage sprite,int left,int top,double[][] mesh) {}

    static Frame prepare(BufferedImage source,Camera camera,double scale,double yaw,Point2D.Double anchor,
                         Point2D.Double muzzle,Point2D.Double[] contacts,Barrel barrel,Finish finish,Axle axle) {
        var projection=new Projection(camera,yaw,anchor,muzzle,contacts,barrel,axle);
        var texture=new Texture(source,anchor,contacts,finish.earthTint);
        var surface=surface(source,projection,texture,anchor,scale);
        int left=surface.left();
        double[][] mesh=surface.mesh();
        int muzzleColumn=Math.max(0,Math.min(mesh.length-1,
            (int)Math.round(((muzzle.x-anchor.x)*scale-left)*SUPERSAMPLE-.5)));
        double row=Math.max(0,Math.min(mesh[0].length-1.000001,muzzle.y/MESH_STEP));
        int sample=(int)row;
        double mx=muzzle.x-anchor.x,my=mesh[muzzleColumn][sample]
            +(mesh[muzzleColumn][sample+1]-mesh[muzzleColumn][sample])*(row-sample);
        Point shot=new Point((int)Math.round(mx*scale),(int)Math.round(my*scale));
        int shadowLeft=left-SHADOW_PAD,shadowTop=-SHADOW_PAD;
        BufferedImage shadow=shadow(texture,projection,scale,shadowLeft,shadowTop,
            surface.sprite().getWidth()+3*SHADOW_PAD,finish.shadowStrength);
        var cutout=SpriteScale.trim(surface.sprite(),left,surface.top());
        var footprint=SpriteScale.trim(shadow,shadowLeft,shadowTop);
        return new Frame(cutout.image(),cutout.left(),cutout.top(),footprint.image(),footprint.left(),footprint.top(),shot);
    }

    static BufferedImage portrait(BufferedImage source,Camera camera,double yaw,Point2D.Double anchor,
                                  Point2D.Double muzzle,Point2D.Double[] contacts,Barrel barrel,Finish finish,Axle axle) {
        var projection=new Projection(camera,yaw,anchor,muzzle,contacts,barrel,axle);
        var texture=new Texture(source,anchor,contacts,finish.earthTint);
        return SpriteScale.trim(surface(source,projection,texture,anchor,1).sprite(),0,0).image();
    }

    private static Surface surface(BufferedImage source,Projection projection,Texture texture,
                                   Point2D.Double anchor,double scale) {
        int left=(int)Math.floor(-anchor.x*scale),right=(int)Math.ceil((source.getWidth()-anchor.x)*scale);
        int meshRows=(source.getHeight()+MESH_STEP-1)/MESH_STEP+1;
        int columns=(right-left)*SUPERSAMPLE;
        double[][] mesh=new double[columns][meshRows];
        double minY=Double.POSITIVE_INFINITY,maxY=Double.NEGATIVE_INFINITY;
        for(int col=0;col<columns;col++) {
            double x=anchor.x+(left+(col+.5)/SUPERSAMPLE)/scale;
            double[] values=mesh[col];
            for(int sample=0;sample<meshRows;sample++) {
                double y=projection.y(x,sample*MESH_STEP);
                // A monotone mesh keeps overlapping illustrated planes from folding or tearing.
                values[sample]=sample==0?y:Math.max(y,values[sample-1]+MESH_STEP*.42);
            }
            minY=Math.min(minY,values[0]*scale);
            maxY=Math.max(maxY,values[meshRows-1]*scale);
        }
        int top=(int)Math.floor(minY),bottom=(int)Math.ceil(maxY);
        var high=new BufferedImage(columns,(bottom-top)*SUPERSAMPLE,BufferedImage.TYPE_INT_ARGB_PRE);
        int[] pixels=((DataBufferInt)high.getRaster().getDataBuffer()).getData();
        for(int col=0;col<columns;col++) {
            double x=anchor.x+(left+(col+.5)/SUPERSAMPLE)/scale;
            double[] values=mesh[col];
            for(int row=0,from=0;row<high.getHeight();row++) {
                double y=(top+(row+.5)/SUPERSAMPLE)/scale;
                if(y<values[0]||y>=values[meshRows-1]) continue;
                while(values[from+1]<=y) from++;
                double sourceY=MESH_STEP*(from+(y-values[from])/(values[from+1]-values[from]));
                pixels[row*columns+col]=texture.at(x,sourceY);
            }
        }
        return new Surface(SpriteScale.resize(high,right-left,bottom-top),left,top,mesh);
    }

    private static final class Projection {
        private final Camera camera;
        private final Point2D.Double anchor,muzzle;
        private final Point2D.Double[] contacts;
        private final Barrel barrel;
        private final Wheel[] wheels;
        private final double heightFactor,depthFactor,tipDepth,pivotY;

        Projection(Camera camera,double yaw,Point2D.Double anchor,Point2D.Double muzzle,Point2D.Double[] contacts,
                   Barrel barrel,Axle axle) {
            this.camera=camera;
            this.anchor=anchor;
            this.muzzle=muzzle;
            this.contacts=contacts;
            this.barrel=barrel;
            double sourceHeight=Math.sqrt(1-camera.sourceDepth*camera.sourceDepth);
            heightFactor=MAP_HEIGHT/sourceHeight;
            depthFactor=MAP_DEPTH-camera.sourceDepth*heightFactor;
            tipDepth=camera.muzzleReach*Math.sin(yaw);
            pivotY=depthFactor*depth(anchor.x,anchor.y);
            wheels=wheels(axle,yaw);
        }

        private Wheel[] wheels(Axle axle,double yaw) {
            if(axle==null) return new Wheel[0];
            // Both tires sit on a single flat axle footprint. Only its oblique depth changes as it turns.
            double depth=MAP_DEPTH*AXLE_HALF_DEPTH*Math.cos(yaw);
            if(axle.left==null) return new Wheel[]{wheel(axle.right,AXLE_FLOOR_Y-depth,47)};
            if(axle.right==null) return new Wheel[]{wheel(axle.left,AXLE_FLOOR_Y+depth,47)};
            double width=Math.max(20,Math.min(47,Math.abs(axle.left.x-axle.right.x)-2));
            return new Wheel[]{wheel(axle.left,AXLE_FLOOR_Y+depth,width),
                wheel(axle.right,AXLE_FLOOR_Y-depth,width)};
        }

        private Wheel wheel(Point2D.Double foot,double groundY,double width) {
            double original=projectY(foot.x,foot.y,depth(foot.x,foot.y));
            return new Wheel(foot,groundY-original,width);
        }

        double y(double x,double y) {
            return y(x,y,depth(x,y));
        }

        double y(double x,double y,double depth) {
            double groundY=projectY(x,y,depth);
            for(Wheel wheel:wheels) groundY+=wheel.offset(x,y);
            return y-anchor.y+camera.strength*(groundY-(y-anchor.y));
        }

        double floorY(double depth) {
            return (camera.sourceDepth+camera.strength*(MAP_DEPTH-camera.sourceDepth))*depth
                -camera.strength*pivotY;
        }

        private double projectY(double x,double y,double depth) {
            // A pitch change affects ground depth and object height differently:
            // y' = (cos(target)/cos(source))*y + (sin(target)-sin(source)*cos(target)/cos(source))*depth.
            double offset=barrel==null?0:barrel.offset(muzzle,x,y);
            return heightFactor*(y-anchor.y)+depthFactor*depth-pivotY+offset;
        }

        double depth(double x,double y) {
            double dx=x-anchor.x,dy=y-anchor.y;
            double weight=1/(180+dx*dx+.17*dy*dy),sum=0;
            for(var foot:contacts) {
                double fx=x-foot.x,fy=y-foot.y;
                double local=1/(120+fx*fx+.23*fy*fy);
                weight+=local;
                sum+=local*(foot.y-anchor.y);
            }
            double floor=sum/(weight*camera.sourceDepth);
            // Blend the measured support plane toward the direction of the raised equipment.
            double tipX=(x-muzzle.x)/(camera.muzzleReach+26);
            double towardTip=smooth((anchor.y-y-22)/Math.max(66,anchor.y-muzzle.y-22))/(1+tipX*tipX);
            // The dish rises above the fixed rear of the deck. Only the two rails extend forward.
            if(camera.deckRadius>0 && tipDepth>0 && y<muzzle.y)
                towardTip*=1-smooth((muzzle.y-y)/(camera.deckRadius*4));
            double depth=floor+(tipDepth-floor)*towardTip;
            if(camera.deckRadius>0) {
                // The radar turret sits on a circular deck. Treat its top as a separate horizontal plane.
                double deckOffset=y-camera.deckY;
                double band=1-smooth((Math.abs(deckOffset)-camera.deckRadius*.70)/(camera.deckRadius*1.8));
                double inside=1-smooth((Math.abs(dx)-41)/24);
                depth+=(deckOffset/camera.sourceDepth-depth)*band*inside;
            }
            return depth;
        }
    }

    private static BufferedImage shadow(Texture texture,Projection projection,double scale,int left,int top,int width,
                                        double strength) {
        int height=2*SHADOW_PAD+12;
        int[] cast=new int[width*height];
        double minFloor=Double.POSITIVE_INFINITY,maxFloor=Double.NEGATIVE_INFINITY;
        for(var foot:projection.contacts) {
            double contact=projection.floorY((foot.y-projection.anchor.y)/projection.camera.sourceDepth);
            minFloor=Math.min(minFloor,contact);
            maxFloor=Math.max(maxFloor,contact);
        }
        double overhang=projection.camera.muzzleReach*MAP_DEPTH*.4;
        for(int y=0;y<texture.height;y+=2) for(int x=0;x<texture.width;x+=2) {
            int alpha=texture.pixels[y*texture.width+x]>>>24;
            if(alpha<96) continue;
            double depth=projection.depth(x+.5,y+.5);
            double floorY=projection.floorY(depth);
            // A tall silhouette gives only an approximate depth. Bound its cast footprint to the
            // painted displacement from its supports rather than stretching steel along the road.
            floorY=Math.max(minFloor-overhang,Math.min(maxFloor+overhang,floorY));
            double z=Math.max(0,(floorY-projection.y(x+.5,y+.5,depth))/MAP_HEIGHT);
            int sx=(int)Math.round((x+.5-projection.anchor.x+z*SHADOW_X)*scale-left);
            int sy=(int)Math.round((floorY+MAP_DEPTH*z*SHADOW_DEPTH)*scale-top);
            if(sx>=0&&sx<width&&sy>=0&&sy<height) {
                int index=sy*width+sx;
                cast[index]=Math.max(cast[index],alpha*72/255);
            }
        }
        var shadow=new BufferedImage(width,height,BufferedImage.TYPE_INT_ARGB_PRE);
        double radius=projection.camera.contactRadius*scale;
        double[] xContact=new double[projection.contacts.length],yContact=new double[xContact.length];
        for(int i=0;i<xContact.length;i++) {
            var foot=projection.contacts[i];
            xContact[i]=(foot.x-projection.anchor.x)*scale-left;
            // Place the contact shadow on the actual sprite edge, including the bottom of each tire.
            double edgeY=texture.contactY(foot.x,foot.y);
            yContact[i]=projection.y(foot.x,edgeY)*scale-top;
        }
        double minX=xContact[0],maxX=xContact[0],minY=yContact[0],maxY=yContact[0];
        for(int i=1;i<xContact.length;i++) {
            minX=Math.min(minX,xContact[i]);maxX=Math.max(maxX,xContact[i]);
            minY=Math.min(minY,yContact[i]);maxY=Math.max(maxY,yContact[i]);
        }
        double middleX=(minX+maxX)/2,middleY=(minY+maxY)/2;
        double spreadX=(maxX-minX)/2+radius,spreadY=Math.max(radius*2,(maxY-minY)/2+radius);
        double[] wheelX=new double[projection.wheels.length],wheelY=new double[wheelX.length];
        for(int i=0;i<wheelX.length;i++) {
            var wheel=projection.wheels[i];
            wheelX[i]=(wheel.foot.x-projection.anchor.x)*scale-left;
            wheelY[i]=projection.y(wheel.foot.x,wheel.foot.y)*scale-top+.35;
        }
        for(int y=0;y<height;y++) for(int x=0;x<width;x++) {
            int sum=0;
            for(int j=Math.max(0,y-2);j<=Math.min(height-1,y+2);j++) {
                for(int i=Math.max(0,x-2);i<=Math.min(width-1,x+2);i++) sum+=cast[j*width+i];
            }
            int alpha=sum/25;
            double dx=(x-middleX)/spreadX,dy=(y-middleY)/spreadY;
            double under=Math.max(0,1-dx*dx-dy*dy);
            int ambient=(int)(42*strength*under*under);
            alpha+=ambient-alpha*ambient/255;
            for(int i=0;i<xContact.length;i++) {
                double fx=(x-xContact[i])/radius,fy=(y-yContact[i]-1)/(radius*MAP_DEPTH);
                double contact=Math.max(0,1-(fx*fx+fy*fy)/3);
                alpha=Math.max(alpha,Math.min(212,(int)(134*strength*contact*contact)));
            }
            for(int i=0;i<wheelX.length;i++) {
                double fx=(x-wheelX[i])/(radius*1.2),fy=(y-wheelY[i])/(radius*.34);
                double footprint=Math.max(0,1-fx*fx-fy*fy);
                alpha=Math.max(alpha,(int)(226*footprint*footprint));
            }
            if(alpha>0) shadow.setRGB(x,y,(alpha<<24)|SHADOW_RGB);
        }
        return shadow;
    }

    private static double smooth(double value) {
        double t=Math.max(0,Math.min(1,value));
        return t*t*(3-2*t);
    }

    private static final class Texture {
        private final int width,height;
        private final int[] pixels;

        Texture(BufferedImage image,Point2D.Double anchor,Point2D.Double[] contacts,double earthTint) {
            width=image.getWidth();
            height=image.getHeight();
            int[] source=image.getRGB(0,0,width,height,null,0,width);
            pixels=new int[source.length];
            for(int y=0;y<height;y++) {
                double nearSoil=smooth((y-anchor.y*.45)/(anchor.y*.48));
                for(int x=0;x<width;x++) {
                    int pixel=source[y*width+x],alpha=pixel>>>24;
                    if(alpha==0) continue;
                    int color=edgeColor(source,x,y,pixel);
                    if(earthTint>0) color=terrainLight(color,earthTint,nearSoil,contactShade(x,y,contacts));
                    int r=((color>>16&255)*alpha+127)/255,g=((color>>8&255)*alpha+127)/255,b=((color&255)*alpha+127)/255;
                    pixels[y*width+x]=(alpha<<24)|(r<<16)|(g<<8)|b;
                }
            }
        }

        private static double contactShade(int x,int y,Point2D.Double[] contacts) {
            double shade=0;
            for(var foot:contacts) {
                double dx=(x-foot.x)/15,dy=(y-foot.y)/13;
                shade=Math.max(shade,1-dx*dx-dy*dy);
            }
            return shade;
        }

        private static int terrainLight(int color,double tint,double nearSoil,double contactShade) {
            int r=color>>16&255,g=color>>8&255,b=color&255;
            double luminance=.30*r+.58*g+.12*b;
            double dusty=tint*nearSoil,gloss=Math.max(0,luminance-105)*tint;
            double light=1-.22*contactShade;
            int red=(int)((r+(130-r)*dusty*.17-gloss*.38)*light);
            int green=(int)((g+(104-g)*dusty*.20-gloss*.61)*light);
            int blue=(int)((b+(67-b)*dusty*.24-gloss*.75)*light);
            return (red<<16)|(green<<8)|blue;
        }

        double contactY(double x,double y) {
            int row=(int)Math.round(y),column=(int)Math.round(x);
            for(int check=row+9;check>=row-8;check--) {
                if((get(column,check)>>>24)>=104) return check+.65;
            }
            return y;
        }

        private int edgeColor(int[] source,int x,int y,int pixel) {
            int r=pixel>>16&255,g=pixel>>8&255,b=pixel&255;
            // Correct light matte on the cutout edge. Keep the original alpha and interior RGB.
            if(r<166||g<150||b<124||Math.abs(r-b)>75||!bordersAlpha(source,x,y)) return pixel;
            int closest=18,match=pixel;
            for(int j=Math.max(1,y-3);j<=Math.min(height-2,y+3);j++) {
                for(int i=Math.max(1,x-3);i<=Math.min(width-2,x+3);i++) {
                    int distance=(x-i)*(x-i)+(y-j)*(y-j);
                    int p=source[j*width+i];
                    if(distance<closest&&(p>>>24)>=225&&!bordersAlpha(source,i,j)) {
                        closest=distance;
                        match=p;
                    }
                }
            }
            int neighborLight=((match>>16&255)+(match>>8&255)+(match&255))/3;
            return (r+g+b)/3-neighborLight>=26?match:pixel;
        }

        private boolean bordersAlpha(int[] source,int x,int y) {
            int i=y*width+x;
            return x<=0||x>=width-1||y<=0||y>=height-1
                ||(source[i-1]>>>24)<90||(source[i+1]>>>24)<90||(source[i-width]>>>24)<90||(source[i+width]>>>24)<90;
        }

        int at(double x,double y) {
            // Bilinear sampling in premultiplied alpha avoids a bright seam at transparent pixels.
            x-=.5;
            y-=.5;
            int ix=(int)Math.floor(x),iy=(int)Math.floor(y);
            int tx=(int)((x-ix)*256),ty=(int)((y-iy)*256);
            int top=mix(get(ix,iy),get(ix+1,iy),tx);
            int bottom=mix(get(ix,iy+1),get(ix+1,iy+1),tx);
            return mix(top,bottom,ty);
        }

        private int get(int x,int y) {
            return x>=0&&x<width&&y>=0&&y<height?pixels[y*width+x]:0;
        }

        private static int mix(int a,int b,int weight) {
            int inverse=256-weight;
            int rb=((a&0x00ff00ff)*inverse+(b&0x00ff00ff)*weight)>>>8&0x00ff00ff;
            int ag=(((a>>>8)&0x00ff00ff)*inverse+((b>>>8)&0x00ff00ff)*weight)&0xff00ff00;
            return rb|ag;
        }
    }
}
