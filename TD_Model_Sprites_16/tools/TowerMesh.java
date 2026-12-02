package tdreview;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Orthographic software turntable for the fixed equipment and crew assemblies. */
final class TowerMesh {
    static final int CELL = 256, ANCHOR_X = 128, ANCHOR_Y = 174, SUPERSAMPLE = 2;
    static final double GROUND = .56, UP = Math.sqrt(1 - GROUND * GROUND);
    private static final V LIGHT = v(-.52, -.55, .74).unit();
    private static final V LIGHT_X = v(LIGHT.y, -LIGHT.x, 0).unit();
    private static final V LIGHT_Y = LIGHT.cross(LIGHT_X);

    record V(double x, double y, double z) {
        V plus(V b) { return v(x + b.x, y + b.y, z + b.z); }
        V minus(V b) { return v(x - b.x, y - b.y, z - b.z); }
        V times(double k) { return v(x * k, y * k, z * k); }
        double dot(V b) { return x*b.x + y*b.y + z*b.z; }
        V cross(V b) { return v(y*b.z-z*b.y, z*b.x-x*b.z, x*b.y-y*b.x); }
        V unit() { return times(1 / Math.max(1e-8, Math.sqrt(dot(this)))); }
        V yaw(double c, double s) { return v(x*c-y*s, x*s+y*c, z); }
    }

    record Material(int rgb, double gleam, Patch patch, TowerFinish.Surface surface, Patch paintPatch) {
        Material(int rgb,double gleam,Patch patch) { this(rgb,gleam,patch,TowerFinish.Surface.LEGACY,patch); }
        Material withSurface(TowerFinish.Surface finish,Patch swatch) { return new Material(rgb,gleam,patch,finish,swatch); }
    }
    record Vertex(V point, V normal) {}
    record Triangle(Vertex a, Vertex b, Vertex c, Material material, int group) {}
    record Mark(double x, double y) {}
    record Image(BufferedImage pixels, int[] visible) {}

    static V v(double x, double y, double z) { return new V(x, y, z); }
    static Material matte(int rgb) { return new Material(rgb, .07, null); }

    static final class Patch {
        private final float[][] values;
        private final int width, height;

        Patch(BufferedImage source, int x, int y, int width, int height) {
            this.width = width;
            this.height = height;
            values = new float[height][width];
            double sum = 0, count = 0;
            for (int row = 0; row < height; row++) for (int col = 0; col < width; col++) {
                int argb = source.getRGB(x + col, y + row);
                float value = ((argb >> 16 & 255) * .29f + (argb >> 8 & 255) * .59f + (argb & 255) * .12f);
                values[row][col] = (argb >>> 24) > 240 ? value : Float.NaN;
                if (Float.isFinite(values[row][col])) { sum += value; count++; }
            }
            float average = (float) (sum / Math.max(1, count));
            for (float[] row : values) for (int col = 0; col < width; col++) {
                row[col] = Float.isFinite(row[col]) ? row[col] - average : 0;
            }
        }

        double sample(double u, double w) {
            double x = mirror(u, width), y = mirror(w, height);
            int i = (int) x, j = (int) y;
            int i1 = Math.min(i + 1, width - 1), j1 = Math.min(j + 1, height - 1);
            return mix(mix(values[j][i], values[j][i1], x-i), mix(values[j1][i], values[j1][i1], x-i), y-j);
        }

        private static double mirror(double p, int size) {
            double period = 2.0 * (size - 1);
            double offset = p - Math.floor(p / period) * period;
            return Math.min(offset, period - offset);
        }
    }

    static final class Mesh {
        private final List<Triangle> faces = new ArrayList<>();

        List<Triangle> triangles() { return List.copyOf(faces); }

        void joint(Mesh part, V center, double angle, int group) {
            double cos = Math.cos(angle), sin = Math.sin(angle);
            for (Triangle t : part.faces) {
                faces.add(new Triangle(move(t.a, center, cos, sin), move(t.b, center, cos, sin),
                    move(t.c, center, cos, sin), t.material, group));
            }
        }

        private static Vertex move(Vertex point, V offset, double cos, double sin) {
            return new Vertex(point.point.yaw(cos, sin).plus(offset), point.normal.yaw(cos, sin));
        }

        void plate(Material material, V... points) {
            V normal = points[1].minus(points[0]).cross(points[2].minus(points[0])).unit();
            for (int i = 1; i < points.length - 1; i++) {
                faces.add(new Triangle(new Vertex(points[0], normal), new Vertex(points[i], normal),
                    new Vertex(points[i + 1], normal), material, 0));
            }
        }

        void skin(Material material, Vertex a, Vertex b, Vertex c, Vertex d) {
            faces.add(new Triangle(a, b, c, material, 0));
            faces.add(new Triangle(a, c, d, material, 0));
        }

        void box(Material material, double x, double y, double z, double w, double d, double h, double bevel) {
            boxAlong(material, v(x,y,z), v(x,y,z+h), w/2, d/2, bevel);
        }

        void boxAlong(Material material, V a, V b, double width, double depth, double bevel) {
            V axis = b.minus(a).unit();
            V x = Math.abs(axis.z) > .99 ? v(1,0,0) : v(0,0,1).cross(axis).unit();
            V y = axis.cross(x);
            double e = Math.min(bevel, Math.sqrt(b.minus(a).dot(b.minus(a))) * .28);
            double[] pos = {-1,-1, 1,-1, 1,1, -1,1};
            V[][] ring = new V[4][4];
            V[] middle = { a, a.plus(axis.times(e)), b.minus(axis.times(e)), b };
            for (int i=0; i<4; i++) {
                double inset = i==0 || i==3 ? e : 0;
                for (int j=0; j<4; j++) {
                    ring[i][j]=middle[i].plus(x.times((width-inset)*pos[j*2])).plus(y.times((depth-inset)*pos[j*2+1]));
                }
            }
            plate(material, ring[0][3], ring[0][2], ring[0][1], ring[0][0]);
            plate(material, ring[3]);
            for (int i=0; i<3; i++) for (int j=0; j<4; j++) {
                int next=(j+1)%4;
                plate(material, ring[i][j], ring[i][next], ring[i+1][next], ring[i+1][j]);
            }
        }

        void tube(Material material, V start, V end, double startRadius, double endRadius) {
            double length=Math.sqrt(end.minus(start).dot(end.minus(start)));
            lathe(material,start,end,24,true,0,startRadius,length,endRadius);
        }

        void lathe(Material material, V start, V end, int sides, boolean close, double... profile) {
            V axis=end.minus(start).unit(), x=axis.cross(Math.abs(axis.z)>.85?v(0,1,0):v(0,0,1)).unit();
            V y=axis.cross(x);
            int rings=profile.length/2;
            V[][] positions=new V[rings][sides];
            V[] radials=new V[sides];
            for(int j=0;j<sides;j++) {
                double angle=j*2*Math.PI/sides;
                radials[j]=x.times(Math.cos(angle)).plus(y.times(Math.sin(angle)));
                for(int i=0;i<rings;i++) {
                    positions[i][j]=start.plus(axis.times(profile[i*2])).plus(radials[j].times(profile[i*2+1]));
                }
            }
            for(int i=0;i<rings-1;i++) {
                double dz=profile[2*i+2]-profile[2*i], dr=profile[2*i+3]-profile[2*i+1];
                for(int j=0;j<sides;j++) {
                    int k=(j+1)%sides;
                    V nj=radials[j].times(dz).minus(axis.times(dr)).unit();
                    V nk=radials[k].times(dz).minus(axis.times(dr)).unit();
                    skin(material,new Vertex(positions[i][j],nj),new Vertex(positions[i][k],nk),
                        new Vertex(positions[i+1][k],nk),new Vertex(positions[i+1][j],nj));
                }
            }
            if(close) {
                V[] reverse=new V[sides];
                for(int i=0;i<sides;i++) reverse[i]=positions[0][sides-1-i];
                plate(material,reverse);
                plate(material,positions[rings-1]);
            }
        }

        void oval(Material material, V center, double rx, double ry, double rz) {
            Vertex[][] lattice=new Vertex[13][22];
            for(int r=0;r<lattice.length;r++) {
                double latitude=Math.PI*(r/(lattice.length-1.0)-.5);
                for(int j=0;j<22;j++) {
                    double a=j*Math.PI/11;
                    V p=v(Math.cos(latitude)*Math.cos(a),Math.cos(latitude)*Math.sin(a),Math.sin(latitude));
                    V normal=v(p.x/rx,p.y/ry,p.z/rz).unit();
                    lattice[r][j]=new Vertex(center.plus(v(rx*p.x,ry*p.y,rz*p.z)),normal);
                }
            }
            for(int i=0;i<lattice.length-1;i++) for(int j=0;j<22;j++) {
                int k=(j+1)%22;
                skin(material,lattice[i][j],lattice[i][k],lattice[i+1][k],lattice[i+1][j]);
            }
        }
    }

    private record Projected(double x,double y,double depth,double u,double w,double lightDepth,V normal,V local) {}
    private record Face(Triangle triangle,Projected a,Projected b,Projected c) {}

    static Mark mark(V center, double heading, double scale) {
        V p = rotate(center,heading);
        return new Mark(p.x*scale, (GROUND*p.y-UP*p.z)*scale);
    }

    private static V rotate(V p,double heading) {
        double yaw=Math.atan2(Math.sin(heading)/GROUND, Math.cos(heading));
        return p.yaw(Math.cos(yaw), Math.sin(yaw));
    }

    static Image render(Mesh mesh, double heading, double pixelScale) {
        return render(mesh,heading,pixelScale,null);
    }

    static Image render(Mesh mesh,double heading,double pixelScale,TowerFinish finish) {
        int width=CELL*SUPERSAMPLE;
        double scale=pixelScale*SUPERSAMPLE, center=width*.5;
        int[] paint=new int[width*width],groups=new int[paint.length], visible=new int[4];
        boolean restored=finish!=null;
        float[] depth=new float[paint.length],shadow=new float[paint.length];
        Arrays.fill(depth,Float.NEGATIVE_INFINITY);
        Arrays.fill(shadow,Float.NEGATIVE_INFINITY);
        List<Face> faces=new ArrayList<>(mesh.faces.size());
        for(Triangle t:mesh.faces) {
            Face f=new Face(t,project(t.a,heading,scale,center),project(t.b,heading,scale,center),project(t.c,heading,scale,center));
            faces.add(f);
            raster(f.a.u,f.a.w,f.b.u,f.b.w,f.c.u,f.c.w,width,(p,wa,wb,wc) -> {
                float z=(float)(f.a.lightDepth*wa+f.b.lightDepth*wb+f.c.lightDepth*wc);
                if(z>shadow[p]) shadow[p]=z;
            });
        }
        for(Face f:faces) {
            raster(f.a.x,f.a.y,f.b.x,f.b.y,f.c.x,f.c.y,width,(p,wa,wb,wc) -> {
                float z=(float)(f.a.depth*wa+f.b.depth*wb+f.c.depth*wc);
                if(z<=depth[p]) return;
                depth[p]=z;
                groups[p]=f.triangle.group;
                double u=f.a.u*wa+f.b.u*wb+f.c.u*wc, w=f.a.w*wa+f.b.w*wb+f.c.w*wc;
                double space=f.a.lightDepth*wa+f.b.lightDepth*wb+f.c.lightDepth*wc;
                V n=blend(f.a.normal,f.b.normal,f.c.normal,wa,wb,wc).unit();
                V local=blend(f.a.local,f.b.local,f.c.local,wa,wb,wc);
                Material material=f.triangle.material;
                double shade=blocked(shadow,width,(int)u,(int)w,space);
                if(restored) {
                    V normal=blend(f.triangle.a.normal,f.triangle.b.normal,f.triangle.c.normal,wa,wb,wc).unit();
                    paint[p]=finish.shade(material,n,normal,local,LIGHT,shade);
                } else {
                    paint[p]=shade(material,n,local,shade);
                }
            });
        }
        int[] ink=paint.clone();
        for(int y=2;y<width-2;y++) for(int x=2;x<width-2;x++) {
            int p=y*width+x;
            if (paint[p]==0) {
                if(paint[p-1]!=0||paint[p+1]!=0||paint[p-width]!=0||paint[p+width]!=0) {
                    ink[p]=restored?0xd5221c14:0xd530261b;
                }
                continue;
            }
            visible[groups[p]]++;
            boolean edge=paint[p-1]==0||paint[p+1]==0||paint[p-width]==0||paint[p+width]==0;
            double step=Math.max(depth[p]-depth[p-1],depth[p]-depth[p+1]);
            step=Math.max(step, Math.max(depth[p]-depth[p-width],depth[p]-depth[p+width]));
            if(restored&&x>=3&&y>=3&&x<width-3&&y<width-3) {
                ink[p]=TowerFinish.contour(paint,depth,groups,p,width,edge,step);
            } else if(edge) {
                ink[p]=tint(paint[p],.59,3);
            } else if(step>3.1) {
                ink[p]=tint(paint[p],.79,2);
            }
        }
        BufferedImage high=new BufferedImage(width,width,BufferedImage.TYPE_INT_ARGB);
        high.setRGB(0,0,width,width,ink,0,width);
        BufferedImage result=new BufferedImage(CELL,CELL,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=result.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(high,0,0,CELL,CELL,null);
        g.dispose();
        return new Image(result,visible);
    }

    private static Projected project(Vertex p,double heading,double scale,double center) {
        V local=p.point,w=rotate(local,heading),n=rotate(p.normal,heading);
        return new Projected(ANCHOR_X*SUPERSAMPLE+w.x*scale,ANCHOR_Y*SUPERSAMPLE+(GROUND*w.y-UP*w.z)*scale,
            UP*w.y+GROUND*w.z,center+w.dot(LIGHT_X)*scale,center+w.dot(LIGHT_Y)*scale,w.dot(LIGHT),n,local);
    }

    private interface Pixel { void draw(int index,double wa,double wb,double wc); }

    private static void raster(double ax,double ay,double bx,double by,double cx,double cy,int size,Pixel draw) {
        double area=edge(ax,ay,bx,by,cx,cy);
        if(Math.abs(area)<1e-7) return;
        int left=Math.max(0,(int)Math.floor(Math.min(ax,Math.min(bx,cx))));
        int top=Math.max(0,(int)Math.floor(Math.min(ay,Math.min(by,cy))));
        int right=Math.min(size-1,(int)Math.ceil(Math.max(ax,Math.max(bx,cx))));
        int bottom=Math.min(size-1,(int)Math.ceil(Math.max(ay,Math.max(by,cy))));
        for(int y=top;y<=bottom;y++) for(int x=left;x<=right;x++) {
            double wa=edge(bx,by,cx,cy,x+.5,y+.5)/area,wb=edge(cx,cy,ax,ay,x+.5,y+.5)/area,wc=1-wa-wb;
            if(wa>=0&&wb>=0&&wc>=0) draw.draw(y*size+x,wa,wb,wc);
        }
    }

    private static double edge(double ax,double ay,double bx,double by,double x,double y) {
        return (bx-ax)*(y-ay)-(by-ay)*(x-ax);
    }

    private static V blend(V a,V b,V c,double x,double y,double z) {
        return v(a.x*x+b.x*y+c.x*z, a.y*x+b.y*y+c.y*z, a.z*x+b.z*y+c.z*z);
    }

    private static double blocked(float[] shadow,int size,int x,int y,double depth) {
        if(x<4||x>=size-4||y<4||y>=size-4) return 0;
        double behind=depth+.95;
        int amount=0;
        for(int dy=-3;dy<=3;dy+=3) for(int dx=-3;dx<=3;dx+=3) {
            if(shadow[(y+dy)*size+x+dx]>behind) amount++;
        }
        return amount/9.0;
    }

    private static int shade(Material m,V n,V p,double shadow) {
        double sun=Math.max(0,n.dot(LIGHT));
        double light=.57 + .55*Math.pow(sun,.79)*(1-shadow*.66) + .085*Math.max(0,n.z);
        double sky=Math.max(0,n.dot(v(-.3,.31,.90)));
        light+=sky*.12;
        double reflect= Math.max(0,n.dot(v(-.31,.16,.94)));
        double gold=Math.pow(reflect,5)*m.gleam*54*(1-shadow*.74);
        double worn=texture(m,p);
        light*=.86+.14*Math.min(1,Math.max(0,p.z/7.0));
        int rgb=m.rgb;
        return 0xff000000 | channel((rgb>>16&255)*light+gold+worn+3)<<16
            | channel((rgb>>8&255)*light+gold*.71+worn*.83+1)<<8
            | channel((rgb&255)*light+gold*.36+worn*.55);
    }

    static int exportColor(Material m,V p) {
        int rgb=m.rgb;
        double worn=texture(m,p);
        return channel((rgb>>16&255)+worn+3)<<16 | channel((rgb>>8&255)+worn*.83+1)<<8
            | channel((rgb&255)+worn*.55);
    }

    private static double texture(Material m,V p) {
        double grain=m.patch==null?0:m.patch.sample(p.x*2.3+p.z*.62+p.y*.35,p.y*2.2-p.z*1.5)*.47
            +m.patch.sample(p.x*.77-p.y*1.47,p.z*.77+p.y*.31)*.29;
        return grain+2.3*Math.sin(p.x*.92+p.y*.3+p.z*.39)*Math.sin(p.z*.82-p.y*.63+p.x*.18);
    }

    private static int tint(int argb,double scale,int warm) {
        return argb&0xff000000 | channel((argb>>16&255)*scale+warm)<<16
            | channel((argb>>8&255)*scale+warm*.6)<<8 | channel((argb&255)*scale);
    }

    private static int channel(double x) { return (int)Math.round(Math.min(255,Math.max(0,x))); }
    private static double mix(double a,double b,double x) { return a+(b-a)*x; }
}
