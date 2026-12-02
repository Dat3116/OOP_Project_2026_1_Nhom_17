package tdreview;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import javax.imageio.ImageIO;
import static tdreview.TowerMesh.*;
import static tdreview.TowerFinish.Surface.*;

/** The crew positions are local to each complete assembly and are authored once. */
final class TowerDesigns {
    record Seat(String role, V location, double facing, V head) {}
    record Design(String id, String name, Mesh mesh, V muzzle, List<Seat> crew, double pixels, double mapScale) {}
    private record Pose(Mesh mesh, V head) {}
    private record Palette(Material plate, Material edge, Material dark, Material tire, Material accent,
                           Material textile, Material canvas, Material boots, Material skin, Material helmet) {}
    private record Swatch(int x,int y,int width,int height) {
        Patch cut(BufferedImage image) { return new Patch(image,x,y,width,height); }
    }

    // The fixed crew and rotating gun use the same floor-space origin.
    static Mesh jeepCrew(Path art,BufferedImage painted) throws IOException {
        Palette metal=jeepPalette(art);
        Patch uniform=new Patch(painted,77,77,25,29);
        Palette p=new Palette(metal.plate,metal.edge,metal.dark,metal.tire,metal.accent,
            new Material(0x8c7a53,.16,uniform),new Material(0x9a7f51,.10,uniform),
            new Material(0x514333,.11,uniform),new Material(0xc2956b,.05,null),metal.helmet);
        Mesh m=new Mesh();
        m.lathe(p.dark,v(0,0,0),v(0,0,1),24,true,0,2.1,.65,2.1,1.1,1.24,20.5,1.24,21.5,1.77,22.6,1.77);
        m.lathe(p.edge,v(0,0,21.3),v(0,0,22),24,true,0,1.78,.45,1.95,.8,1.7);
        m.joint(operator(p,false,3).mesh(),jeepCrewPosition(),0,1);
        return m;
    }

    static V jeepCrewPosition() { return v(-10.6,0,0); }
    static V jeepCrewHead() { return jeepCrewPosition().plus(v(.2,0,23.9)); }

    static Mesh jeepSeat(BufferedImage rearReference) {
        Patch leather=new Patch(rearReference,250,111,25,25);
        Material sides=new Material(0x786446,.11,leather);
        Material cushion=new Material(0x837052,.13,leather);
        Mesh seat=new Mesh();
        seat.box(sides,3,0,0,9,9,3.7,.68);
        seat.box(cushion,3,0,2.3,8.3,8.9,1.45,.46);
        seat.boxAlong(sides,v(.7,0,1.3),v(-.6,0,13.6),4.6,.91,.53);
        seat.boxAlong(cushion,v(1.21,0,2.7),v(-.01,0,13.4),4.25,.68,.44);
        return seat;
    }

    static Mesh jeepGun(Path art) throws IOException {
        Palette p=jeepPalette(art);
        Mesh m=new Mesh();
        m.box(p.plate,.15,0,21.4,8.9,4.1,3.25,.53);
        m.box(p.dark,-4.15,0,21.7,.6,3.6,2.7,.24);
        m.box(p.edge,-.75,2.02,21.3,4.25,.94,2.54,.34);
        m.box(p.dark,-.5,-.25,24.45,3.9,1.65,.42,.15);
        m.box(p.dark,-2.3,-.65,19.8,1.4,1.08,2.0,.28);
        m.lathe(p.dark,v(4.1,0,23.1),v(16,0,23.1),24,true,0,1.45,1.2,1.66,7.6,1.3,11.8,.91);
        m.lathe(p.plate,v(15.4,0,23.1),v(16,0,23.1),24,true,0,1.07,.9,1.11,1.26,.89);
        m.oval(p.dark,jeepMuzzle(),.11,.61,.61);
        return m;
    }

    static V jeepMuzzle() { return v(16.72,0,23.1); }

    private static Palette jeepPalette(Path art) throws IOException {
        return palette(art,"jeep",143,381,32,25,117,114,21,25);
    }

    static List<Design> load(Path art) throws IOException {
        return List.of(radar(restored(art,"radar",palette(art,"radar",74,112,35,22,89,217,19,25),
                new Swatch(91,40,35,21),new Swatch(82,229,16,16))),
            mortar(restored(art,"mortar",palette(art,"mortar",145,154,13,20,32,200,19,19),
                new Swatch(183,78,13,16),new Swatch(62,129,16,16))),
            artillery(restored(art,"artillery",palette(art,"artillery",348,79,31,15,102,156,15,23),
                new Swatch(362,70,15,14),new Swatch(124,135,15,15))));
    }

    private static Palette restored(Path art,String id,Palette source,Swatch metal,Swatch cloth) throws IOException {
        BufferedImage image=ImageIO.read(art.resolve(id+".png").toFile());
        Patch steel=metal.cut(image),fabric=cloth.cut(image);
        return new Palette(source.plate.withSurface(PAINTED_STEEL,steel),source.edge.withSurface(RUBBED_STEEL,steel),
            source.dark.withSurface(OILED_STEEL,steel),source.tire.withSurface(RUBBER,null),
            source.accent.withSurface(BRASS,steel),source.textile.withSurface(CLOTH,fabric),
            source.canvas.withSurface(FABRIC_WEBBING,fabric),source.boots.withSurface(LEATHER,null),
            source.skin.withSurface(SKIN,null),source.helmet.withSurface(PAINTED_STEEL,steel));
    }

    private static Palette palette(Path art,String id,int mx,int my,int mw,int mh,int fx,int fy,int fw,int fh)
        throws IOException {
        BufferedImage image=ImageIO.read(art.resolve(id+".png").toFile());
        Patch metal=new Patch(image,mx,my,mw,mh), cloth=new Patch(image,fx,fy,fw,fh);
        return new Palette(
            new Material(id.equals("radar") ? 0x776e50 : 0x6e6d53,.36,metal),
            new Material(0x918465,.53,metal), new Material(0x4b483a,.22,metal),
            new Material(0x51483b,.11,metal), new Material(0x9d8252,.31,metal),
            new Material(0x827853,.11,cloth), new Material(0x9b8052,.09,cloth),
            new Material(0x59412e,.13,cloth), new Material(0xc08f63,.05,null),
            new Material(0x776e51,.29,metal));
    }

    private static Design radar(Palette p) {
        Mesh m=new Mesh();
        for(int a:new int[]{-1,1}) for(int b:new int[]{-1,1}) {
            m.box(p.dark,a*15.8,b*13.9,0,8,7,2.3,.55);
            m.box(p.edge,a*15.8,b*13.9,2.25,7.3,6.4,.68,.19);
            m.boxAlong(p.plate,v(a*15.7,b*13.7,2.8),v(a*12.5,b*10.3,11),2.05,2.1,.62);
        }
        for(int b:new int[]{-1,1}) {
            brace(m,p,v(-14.8,b*13,3.7),v(11.5,b*10.3,10.0));
            brace(m,p,v(14.8,b*13,3.7),v(-11.5,b*10.3,10.0));
            brace(m,p,v(b*14.4,-13.0,3.4),v(b*12.0,10.7,9.9));
            brace(m,p,v(b*14.4,13.0,3.4),v(b*12.0,-10.7,9.9));
        }
        m.box(p.dark,0,0,10,31.5,27.8,3.25,.65);
        m.box(p.edge,0,0,12.7,30.8,27.2,1.26,.39);
        m.box(p.plate,0,0,13.5,27.3,24.7,1,.22);
        m.box(p.dark,-8.9,-7.6,14.1,12.8,9.8,4.15,.9);
        m.boxAlong(p.plate,v(-11.5,-7.5,17.0),v(-10.3,-7.5,34.4),2.5,3.15,.58);
        m.boxAlong(p.plate,v(-6,-8.0,17.5),v(-8.0,-8.0,34.2),2.0,2.06,.57);
        m.lathe(p.plate,v(-10,-12.8,20.2),v(-10,-15,20.2),24,true,0,4.1,1.2,4.6,3,4.5,3.65,3.75);
        m.lathe(p.edge,v(-10,-15.6,20.2),v(-10,-17,20.2),24,true,0,2.9,1.7,2.5);
        dish(m,p,v(-12.6,-7.8,37.3));

        for(double rail:new double[]{2.9,11.6}) {
            V heel=v(-8,rail,19.1),tip=v(31.6,rail,43.7);
            V axis=tip.minus(heel).unit();
            m.boxAlong(p.dark,v(-10,rail,15.9),v(25.1,rail,38),1.95,1.53,.45);
            m.boxAlong(p.plate,v(6.7,rail,14.5),v(2.1,rail,22.5),1.9,1.78,.41);
            m.lathe(p.plate,heel,tip,28,true,0,2.35,.7,2.85,5.2,2.85,6.5,2.5,38.0,2.34,39.6,2.2);
            for(double step:new double[]{11.5,21,35.0}) {
                V ring=heel.plus(axis.times(step));
                m.lathe(p.edge,ring,tip,24,true,0,2.45,.62,2.64,1.1,2.45);
            }
            V shoulder=tip.minus(axis.times(7.35));
            Material brass=new Material(0xd59f47,.76,p.plate.patch()).withSurface(BRASS,p.plate.paintPatch());
            m.lathe(brass,shoulder,tip,28,true,0,2.34,1.4,2.35,5.0,1.2,7.35,.21);
            V up=axis.cross(v(0,1,0));
            for(V wing:new V[]{up,v(0,1,0),v(0,-1,0)}) {
                V a=heel.plus(axis.times(5.5));
                fin(m,p,a,axis,wing);
            }
        }
        // The seat, console and operator occupy fixed positions on the platform.
        m.box(p.dark,-5.1,8.6,14.35,8.15,7.0,4.75,.55);
        m.box(p.textile,-5.7,8.9,18.65,7.9,6.8,1.5,.58);
        m.box(p.plate,6.1,8.15,14.5,9.1,8.8,10.8,1.1);
        m.boxAlong(p.edge,v(4.8,8.15,23.15),v(3,8.15,25.45),3.7,4.2,.34);
        m.boxAlong(p.dark,v(2.20,8.05,24.95),v(1.88,8.05,25.73),2.25,2.63,.14);
        m.boxAlong(new Material(0x898c57,.28,null),v(1.83,8.05,25.77),v(1.72,8.05,25.99),1.62,1.95,.05);
        for(int i=0;i<3;i++) m.oval(i==0?p.accent:p.dark,v(1.45,5.65+i*1.38,22.18),.47,.47,.46);
        Seat operator=attach(m,p,"Điều khiển radar",v(-6,9.15,15.5),-.11,true,0,1);
        return new Design("radar","Radar phòng không",m,v(31.6,11.6,43.7),List.of(operator),2.59,.43);
    }

    private static void brace(Mesh m,Palette p,V a,V b) {
        m.boxAlong(p.plate,a,b,.86,.82,.18);
    }

    private static void dish(Mesh m,Palette p,V middle) {
        V axis=v(.91,0,.415).unit(), side=v(0,1,0), up=axis.cross(side);
        int n=40;
        V[][] surface=new V[5][n];
        double[] rad={.01,.34,.62,.83,1};
        for(int row=0;row<rad.length;row++) for(int i=0;i<n;i++) {
            double a=i*Math.PI*2/n,r=rad[row];
            surface[row][i]=middle.plus(side.times(14.6*r*Math.cos(a))).plus(up.times(16.2*r*Math.sin(a)))
                .plus(axis.times(r*r*4.2));
        }
        Material face=new Material(0x71674a,.37,p.plate.patch()).withSurface(DISH,p.plate.paintPatch());
        Material rear=new Material(0x65614b,.22,p.plate.patch()).withSurface(OILED_STEEL,p.plate.paintPatch());
        V inset=axis.times(-1.3);
        for(int row=0;row<rad.length-1;row++) for(int i=0;i<n;i++) {
            int j=(i+1)%n;
            V a=surface[row][i],b=surface[row][j],c=surface[row+1][j],d=surface[row+1][i];
            m.skin(face,new Vertex(a,dishNormal(axis,side,up,rad[row],i,n)),
                new Vertex(b,dishNormal(axis,side,up,rad[row],j,n)),
                new Vertex(c,dishNormal(axis,side,up,rad[row+1],j,n)),
                new Vertex(d,dishNormal(axis,side,up,rad[row+1],i,n)));
            m.plate(rear,d.plus(inset),c.plus(inset),b.plus(inset),a.plus(inset));
        }
        V feed=middle.plus(axis.times(13)).plus(up.times(1.4));
        for(int i=0;i<n;i++) {
            V a=surface[4][i],b=surface[4][(i+1)%n];
            m.tube(p.edge,a,b,.55,.55);
            m.plate(p.edge,a,a.plus(inset),b.plus(inset),b);
        }
        for(int i:new int[]{11,26,35}) {
            V a=surface[3][i].plus(axis.times(.35));
            m.tube(p.edge,a,feed,.7,.56);
        }
        m.oval(p.edge,feed,1.8,1.7,1.7);
        m.lathe(p.dark,middle.minus(axis.times(3.6)),middle,24,true,0,4.8,1.8,4.9,2.4,4.5);
    }

    private static V dishNormal(V axis,V side,V up,double r,int i,int n) {
        double a=i*Math.PI*2/n;
        return axis.minus(side.times(Math.cos(a)*r*.52)).minus(up.times(Math.sin(a)*r*.48)).unit();
    }

    private static void fin(Mesh m,Palette p,V a,V axis,V wing) {
        V b=a.plus(axis.times(6.2));
        V tip=a.plus(wing.times(5)).plus(axis.times(-.42));
        V far=tip.plus(axis.times(3.5));
        V offset=axis.cross(wing).times(.23);
        m.plate(p.edge,a.plus(offset),tip.plus(offset),far.plus(offset),b.plus(offset));
        m.plate(p.plate,b.minus(offset),far.minus(offset),tip.minus(offset),a.minus(offset));
        m.plate(p.edge,tip.minus(offset),far.minus(offset),far.plus(offset),tip.plus(offset));
    }

    private static Design mortar(Palette p) {
        Mesh m=new Mesh();
        m.box(p.dark,-11.2,0,0,22.7,19.8,3.0,.83);
        m.box(p.plate,-11.2,0,1.8,22.1,19.2,2.42,.64);
        m.box(p.edge,-11,0,3.7,20.8,17.9,1.1,.30);
        m.box(p.dark,-10.8,0,4.5,15.7,13.2,.81,.21);
        for(int y:new int[]{-1,1}) {
            for(double x:new double[]{-19,-4.0}) bolt(m,p,v(x,y*7.1,4.86),v(0,0,1),.72);
            V foot=v(13.7,y*13.6,2.1),neck=v(2.7,y*3.82,22.0);
            m.box(p.dark,foot.x(),foot.y(),0,6.8,6.8,1.85,.53);
            m.box(p.edge,foot.x(),foot.y(),1.57,6.2,6.2,1.09,.28);
            m.lathe(p.plate,foot,neck,26,true,0,1.79,1.24,2.1,2.0,1.85,19.2,2.23,20.7,2.8,22.2,2.7);
            m.boxAlong(p.plate,v(-3,y*5.4,6.4),v(1,y*9.0,12.5),.90,.86,.25);
        }
        V root=v(-13.3,0,5.1),end=v(13.1,0,43.0),axis=end.minus(root).unit();
        hollowTube(m,p,root,end,4.8,3.95);
        collar(m,p,root.plus(axis.times(3.6)),axis,3.9,5.8);
        V joint=root.plus(axis.times(21.8));
        collar(m,p,joint,axis,4.1,5.65);
        m.lathe(p.plate,v(joint.x(),-5.55,joint.z()),v(joint.x(),5.55,joint.z()),25,true,0,3.1,.6,3.7,10.3,3.7,11.1,3.09);
        for(int sign:new int[]{-1,1}) {
            bolt(m,p,v(joint.x(),sign*5.5,joint.z()),v(0,sign,0),2.26);
        }
        Seat first=attach(m,p,"Người giữ ống",v(-12.2,10.5,0),-.55,false,1,1);
        Seat second=attach(m,p,"Người nạp",v(-8.0,-14.8,0),.80,false,2,2);
        return new Design("mortar","Cối 82",m,end,List.of(first,second),2.76,.37);
    }

    private static Design artillery(Palette p) {
        Mesh m=new Mesh();
        m.box(p.dark,-6,0,8.2,24,23.8,9.4,1.6);
        m.tube(p.plate,v(-7,-18.7,11.0),v(-7,18.7,11.0),2.1,2.1);
        for(int side:new int[]{-1,1}) {
            wheel(m,p,v(-7,side*16.8,11.4),side);
            V a=v(-35,side*10.2,2.0),b=v(-8,side*5.8,13.3);
            m.boxAlong(p.plate,a,b,2.5,2.09,.64);
            m.boxAlong(p.edge,v(-34,side*10.2,3.75),v(-9,side*5.8,14.9),1.66,.45,.26);
            m.box(p.dark,-35,side*10.2,.20,7.6,6.0,2.55,.53);
            bolt(m,p,v(-31.8,side*9.7,5.14),v(0,0,1),.72);
        }
        V foot=v(-17.5,0,14.3),tip=v(39.4,0,36.9),axis=tip.minus(foot).unit();
        hollowTube(m,p,foot,tip,4.87,3.25);
        for(double offset:new double[]{12,24,42.5,52.1}) {
            V center=foot.plus(axis.times(offset));
            collar(m,p,center,axis,offset==12?4.4:.7,5.42-offset*.028);
        }
        for(int sign:new int[]{-1,1}) {
            for(int band=0;band<2;band++) {
                double shift=band*4.3;
                V a=v(-18,sign*(5.55+band*.90),11.9+shift);
                V b=v(16,sign*(5.55+band*.90),25.2+shift);
                m.lathe(p.plate,a,b,25,true,0,2.0,.9,2.54,6.5,2.49,7.1,2.27,30,2.13,36.7,1.78);
                collar(m,p,a.plus(b.minus(a).unit().times(10.3)),axis,1.15,2.72);
            }
        }
        shield(m,p);
        m.boxAlong(p.dark,v(-17.4,0,13.5),v(-8.7,0,17.0),3.4,2.6,.85);
        m.tube(p.edge,v(-13.2,10.1,17.0),v(-8.2,10.1,17.0),.75,.75);
        m.lathe(p.plate,v(-13.2,10.1,17.0),v(-14,10.1,17.0),24,false,0,2.97,.74,3.09,.77,2.18,0,2.15);
        Seat first=attach(m,p,"Người chỉnh hướng",v(-19.4,18.25,0),-.54,false,1,1);
        Seat second=attach(m,p,"Người ở khóa nòng",v(-23.9,-14.85,0),.44,false,2,2);
        return new Design("artillery","Pháo 105",m,tip,List.of(first,second),2.73,.45);
    }

    private static void shield(Mesh m,Palette p) {
        V[] a={v(-.1,-13.5,11.1),v(-.1,13.5,11.1),v(-3,13.5,20.4),v(-6.3,9.9,29.7),
            v(-6.3,-9.9,29.7),v(-3,-13.5,20.4)};
        V[] back=new V[a.length];
        for(int i=0;i<a.length;i++) back[i]=a[a.length-1-i].plus(v(-1.8,0,0));
        m.plate(p.plate,a); m.plate(p.dark,back);
        for(int i=0;i<a.length;i++) {
            V from=a[i],to=a[(i+1)%a.length];
            m.plate(p.edge,from.plus(v(-1.8,0,0)),from,to,to.plus(v(-1.8,0,0)));
            m.tube(p.edge,from,to,.47,.46);
        }
        for(int sign:new int[]{-1,1}) {
            bolt(m,p,v(-4.30,sign*9.1,23.94),v(.91,0,.36),.91);
            bolt(m,p,v(-1.32,sign*10.7,15.15),v(.91,0,.36),.76);
            bolt(m,p,v(-6.64,sign*7.3,27.3),v(-.92,0,-.31),.83);
        }
    }

    private static void hollowTube(Mesh m,Palette p,V root,V tip,double low,double high) {
        V axis=tip.minus(root).unit();
        double len=Math.sqrt(tip.minus(root).dot(tip.minus(root)));
        m.lathe(p.plate,root,tip,36,true,0,low*.8,1.32,low,5.2,low,(len-3.4),high,
            len-2.65,high*1.15,len-.9,high*1.15,len,high);
        // The inset dark face and raised rim read as an open muzzle from forward headings.
        V end=tip.plus(axis.times(.1));
        m.lathe(p.dark,end,tip.plus(axis.times(2)),32,true,0,high*.82,.16,high*.78);
        Material inner=matte(0x27241d);
        m.lathe(inner,tip.plus(axis.times(.26)),tip.plus(axis.times(2)),32,true,0,high*.68,.03,high*.68);
        m.lathe(p.edge,root,tip,36,false,len-.66,high*1.08,len,high*1.07,len+.35,high*.9,len+.27,high*.73);
    }

    private static void collar(Mesh m,Palette p,V from,V axis,double width,double radius) {
        double bevel=Math.min(.58,width*.27);
        m.lathe(p.edge,from,from.plus(axis),28,true,0,radius*.9,bevel,radius,width-bevel,radius,width,radius*.88);
    }

    private static void bolt(Mesh m,Palette p,V at,V axis,double r) {
        V tip=at.plus(axis.times(r*.54));
        m.lathe(p.dark,at,tip,12,true,0,r*1.16,.19,r*1.05);
        m.lathe(p.accent,at.plus(axis.times(.09)),tip,8,true,0,r,r*.51,r*.76);
    }

    private static void wheel(Mesh m,Palette p,V hub,int sign) {
        V axis=v(0,sign,0),base=hub.minus(axis.times(2.45));
        m.lathe(p.tire,base,base.plus(axis),44,true,0,9.25,.98,10.33,1.85,11.28,3.8,11.40,
            4.68,10.46,5.25,9.4);
        m.lathe(p.dark,hub,hub.plus(axis),38,true,.85,7.8,2.39,8.16,2.95,7.77,3.08,6.85,3.23,6.37);
        m.lathe(p.plate,hub,hub.plus(axis),38,true,2.71,6.36,3.21,6.54,3.5,6.05,3.80,5.55,3.79,3.8);
        m.lathe(p.edge,hub,hub.plus(axis),38,true,3.60,3.01,4.12,3.26,4.67,2.83,4.83,2.4);
        for(int i=0;i<6;i++) {
            double a=i*Math.PI/3;
            bolt(m,p,hub.plus(v(4.67*Math.cos(a),sign*3.85,4.67*Math.sin(a))),axis,.54);
        }
        for(int i=0;i<20;i++) {
            double a=i*Math.PI/10;
            V radial=v(Math.cos(a),0,Math.sin(a));
            V from=hub.plus(radial.times(11.24)).minus(axis.times(.9));
            V to=from.plus(axis.times(2.15));
            m.tube(p.dark,from,to,.25,.25);
        }
    }

    private static Seat attach(Mesh base,Palette p,String role,V at,double angle,boolean seated,int job,int group) {
        Pose pose=operator(p,seated,job);
        base.joint(pose.mesh,at,angle,group);
        return new Seat(role,at,angle,pose.head.yaw(Math.cos(angle),Math.sin(angle)).plus(at));
    }

    private static Pose operator(Palette p,boolean seated,int job) {
        Mesh m=new Mesh();
        Material uniform=job==2?new Material(0x887753,.12,p.textile.patch())
            .withSurface(p.textile.surface(),p.textile.paintPatch()):p.textile;
        Material leggings=new Material(job==2?0x685f43:0x6f6648,.12,p.textile.patch())
            .withSurface(p.textile.surface(),p.textile.paintPatch());
        Material strap=matte(0x51412d),shade=matte(0x685033);
        if(p.textile.surface()==CLOTH) {
            strap=strap.withSurface(LEATHER,null);
            shade=shade.withSurface(LEATHER,null);
        }
        boolean loader=job==2;
        double hip=seated?5.75:12.3,lift=seated?5.15:7.42,lean=job==1?2.78:job==2?1.5:1.18;
        for(int side:new int[]{-1,1}) {
            V pelvis=v(0,side*2.19,hip);
            V knee=v((seated?5.45:job==3?3.88:2.1)+side*.52,side*2.52,seated?4.87:6.65);
            V boot=v(seated?6.3:job==3?4.6+side*.84:side*.84,side*2.8,2.55);
            m.oval(leggings,knee,1.85,1.82,2.02);
            limb(m,uniform,pelvis,knee,2.19,1.75);
            limb(m,leggings,knee,boot,1.72,1.33);
            m.box(strap,boot.x()+.65,boot.y(),.1,4.65,3.08,.55,.19);
            m.oval(p.boots,v(boot.x()+.63,boot.y(),1.25),2.52,1.56,1.25);
            m.lathe(p.boots,v(boot.x(),boot.y(),1.20),v(boot.x(),boot.y(),4.78),20,true,
                0,1.19,.94,1.62,2.54,1.41,3.30,1.56,3.60,1.5);
        }

        V girdle=v(.18,0,hip+.94), shoulders=v(lean,0,hip+lift);
        m.oval(uniform,v(lean*.55,0,hip+lift*.51),3.0,seated?3.62:4.23,lift*.71);
        m.oval(uniform,shoulders,2.48,4.39,1.66);
        m.box(strap,girdle.x(),girdle.y(),girdle.z()-.48,4.95,7.48,.94,.32);
        m.box(p.edge,2.79,0,girdle.z()-.42,1.0,1.35,.83,.19);
        for(int side:new int[]{-1,1}) {
            double y=side*3.45;
            m.box(p.canvas,-1.05,y,hip-.12,2.60,2.16,2.81,.54);
            m.box(shade,-1.09,y,hip+2.19,2.72,2.29,.57,.16);
            V a=v(lean+.22,y*.79,shoulders.z()+.86);
            V b=v(-2.54,side*1.9,hip+.91);
            V front=v(lean+2.83,side*2.65,hip+lift*.55);
            m.tube(p.canvas,a,front,.37,.39);
            m.tube(p.canvas,a,b,.34,.40);
            m.box(uniform,lean+1.9,side*1.98,hip+lift*.39,1.63,1.65,2.2,.33);
        }
        m.oval(shade,v(-2.0,0,hip+lift*.62),1.55,2.44,2.30);
        V head=v(lean+(job==3?-.30:.75),0,shoulders.z()+3.7);
        m.tube(p.skin,shoulders.plus(v(.3,0,.1)),head.minus(v(0,0,1.35)),1.07,.99);
        if(job!=3) {
        m.oval(p.skin,head,2.13,2.03,2.54);
        m.oval(p.skin,head.plus(v(.83,0,-.91)),1.56,1.47,1.45);
        m.oval(p.skin,head.plus(v(1.84,0,-.09)),.84,.62,.67);
        for(int side:new int[]{-1,1}) {
            m.oval(p.skin,head.plus(v(-.27,side*1.92,-.3)),.49,.39,.7);
            m.oval(shade,head.plus(v(1.73,side*1.03,.32)),.30,.36,.20);
            m.tube(strap,head.plus(v(-.36,side*2.15,.6)),head.plus(v(.65,side*1.37,-1.86)),.13,.14);
        }
        V rim=head.plus(v(-.33,0,.52));
        m.lathe(p.helmet,rim,rim.plus(v(0,0,1)),34,true,0,2.57,.15,2.91,.40,3.08,.79,3.1,
            1.01,2.8,1.76,2.63,2.31,2.28,2.78,1.62,2.98,.42,3.0,.04);
        m.lathe(p.edge,rim,rim.plus(v(0,0,1)),34,false,.10,2.84,.21,3.01,.36,3.1);
        }
        for(int side:new int[]{-1,1}) {
            V upper=shoulders.plus(v(.6,side*3.27,-1.02));
            V elbow=shoulders.plus(v(seated?4.05:3.59,side*(loader?3.86:3.71),-3.35));
            V hand=shoulders.plus(v(seated?7.67:6.56,side*(loader?1.70:1.1),
                seated?-1.58:loader?(side==-1?-.65:-2.85):-.69));
            if(job==3) {
                elbow=v(4.8,side*3.45,17.65);
                hand=side<0?v(9,-1.7,20.4):v(9.8,1.7,20.0);
            }
            limb(m,uniform,upper,elbow,1.6,1.16);
            V cuff=elbow.plus(hand.minus(elbow).times(.26));
            m.lathe(uniform,elbow,cuff,18,true,0,1.20,.55,1.26,1.1,1.16);
            limb(m,p.skin,cuff,hand,1.0,.73);
            m.oval(p.skin,hand,1.05,.72,.68);
        }
        return new Pose(m,head.plus(v(-.25,0,1.69)));
    }

    private static void limb(Mesh m,Material material,V start,V end,double a,double b) {
        double length=Math.sqrt(end.minus(start).dot(end.minus(start)));
        m.lathe(material,start,end,18,true,0,a*.82,length*.22,a,length*.65,a*.44+b*.62,length,b);
    }
}
