package tdreview;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.StringJoiner;
import javax.imageio.ImageIO;
import static tdreview.TowerMesh.*;

/** GLB with one equipment mesh, one node per fixed crew member and a muzzle marker. */
final class ExportTowerModel {
    private static final double MODEL_UNIT = .055;
    private static final V ZERO=v(0,0,0);
    private record Point(V p,V n,int rgb) {}
    private record PaintedVertex(Material material,V localPoint) {}
    private record Geometry(Map<Point,Integer> vertices,List<PaintedVertex> paint,List<Integer> indices) {}

    static void write(TowerDesigns.Design design,Path file,TowerFinish finish) throws IOException {
        List<Triangle> faces=design.mesh().triangles();
        ByteArrayOutputStream bin=new ByteArrayOutputStream();
        StringJoiner views=new StringJoiner(",", "[","]"),access=new StringJoiner(",", "[","]");
        StringJoiner meshes=new StringJoiner(",", "[","]"),nodes=new StringJoiner(",", "[","]");
        StringJoiner children=new StringJoiner(",", "[","]");
        int n=design.crew().size();
        for(int i=1;i<=n+2;i++) children.add(Integer.toString(i));
        nodes.add("{\"name\":"+quote(design.name())+",\"children\":"+children+",\"extras\":{\"crewCount\":"+n+"}}");
        for(int i=0;i<=n;i++) {
            TowerDesigns.Seat seat=i==0?null:design.crew().get(i-1);
            String name=seat==null?"Thiết bị":seat.role();
            double heading=seat==null?0:seat.facing();
            V at=seat==null?ZERO:seat.location();
            Geometry geo=geometry(faces,i,at,heading);
            encode(geo,i,bin,views,access);
            meshes.add("{\"name\":"+quote(name)+",\"primitives\":[{\"attributes\":{\"POSITION\":"+5*i+
                ",\"NORMAL\":"+(5*i+1)+",\"COLOR_0\":"+(5*i+2)+",\"TEXCOORD_0\":"+(5*i+4)
                +"},\"indices\":"+(5*i+3)+",\"material\":0}]}");
            nodes.add("{\"name\":"+quote(name)+",\"mesh\":"+i+",\"translation\":"+vector(at,MODEL_UNIT)+
                ",\"rotation\":[0,"+num(Math.sin(heading*.5))+",0,"+num(Math.cos(heading*.5))+"]}");
        }
        nodes.add("{\"name\":\"Điểm phát đạn\",\"translation\":"+vector(design.muzzle(),MODEL_UNIT)+"}");
        int textureView=(n+1)*5;
        ByteArrayOutputStream png=new ByteArrayOutputStream();
        ImageIO.write(finish.textureAtlas(),"png",png);
        views.add("{\"buffer\":0,\"byteOffset\":"+bin.size()+",\"byteLength\":"+png.size()+"}");
        png.writeTo(bin);
        while(bin.size()%4!=0) bin.write(0);
        String json="{\"asset\":{\"version\":\"2.0\",\"generator\":\"Thu Thanh model review\"},\"scene\":0,"
            +"\"scenes\":[{\"nodes\":[0]}],\"nodes\":"+nodes+",\"meshes\":"+meshes+
            ",\"buffers\":[{\"byteLength\":"+bin.size()+"}],\"bufferViews\":"+views+
            ",\"images\":[{\"bufferView\":"+textureView+",\"mimeType\":\"image/png\"}],"
            +"\"samplers\":[{\"magFilter\":9729,\"minFilter\":9729,\"wrapS\":33071,\"wrapT\":33071}],"
            +"\"textures\":[{\"sampler\":0,\"source\":0}]"+
            ",\"accessors\":"+access+",\"materials\":[{\"name\":\"Sơn và vải\",\"doubleSided\":true,"
            +"\"pbrMetallicRoughness\":{\"baseColorTexture\":{\"index\":0},\"metallicFactor\":0.0,\"roughnessFactor\":0.91}}]}";
        byte[] header=json.getBytes(StandardCharsets.UTF_8);
        int padded=(header.length+3)&~3;
        ByteBuffer fileBytes=ByteBuffer.allocate(12+8+padded+8+bin.size()).order(ByteOrder.LITTLE_ENDIAN);
        fileBytes.putInt(0x46546c67).putInt(2).putInt(fileBytes.capacity());
        fileBytes.putInt(padded).putInt(0x4e4f534a).put(header);
        for(int i=header.length;i<padded;i++) fileBytes.put((byte)0x20);
        fileBytes.putInt(bin.size()).putInt(0x004e4942).put(bin.toByteArray());
        Files.write(file,fileBytes.array());
    }

    private static Geometry geometry(List<Triangle> faces,int group,V offset,double yaw) {
        Map<Point,Integer> vertices=new LinkedHashMap<>();
        List<PaintedVertex> paint=new ArrayList<>();
        List<Integer> indices=new ArrayList<>();
        double c=Math.cos(-yaw),s=Math.sin(-yaw);
        for(Triangle face:faces) {
            if(face.group()!=group) continue;
            V a=face.b().point().minus(face.a().point()),b=face.c().point().minus(face.a().point());
            V normal=a.cross(b);
            if(normal.dot(normal)<1e-13) continue;
            V summed=face.a().normal().plus(face.b().normal()).plus(face.c().normal());
            Vertex[] triangle=normal.dot(summed)>0 ? new Vertex[]{face.a(),face.b(),face.c()}
                : new Vertex[]{face.a(),face.c(),face.b()};
            for(Vertex vertex:triangle) {
                // Keep the original vertex identity and bake the new surface into separate attributes.
                Point point=new Point(vertex.point().minus(offset).yaw(c,s),vertex.normal().yaw(c,s).unit(),
                    exportColor(face.material(),vertex.point()));
                indices.add(vertices.computeIfAbsent(point,key->{
                    paint.add(new PaintedVertex(face.material(),vertex.point()));
                    return vertices.size();
                }));
            }
        }
        return new Geometry(vertices,paint,indices);
    }

    private static void encode(Geometry geo,int i,ByteArrayOutputStream bin,StringJoiner views,StringJoiner access) {
        int count=geo.vertices.size();
        List<Point> points=new ArrayList<>(geo.vertices.keySet());
        ByteBuffer positions=buffer(count*12), normals=buffer(count*12),colors=buffer(count*4),
            uv=buffer(count*8);
        V min=v(Double.POSITIVE_INFINITY,Double.POSITIVE_INFINITY,Double.POSITIVE_INFINITY),max=min.times(-1);
        int j=0;
        for(Point data:points) {
            V pos=convert(data.p,MODEL_UNIT),normal=convert(data.n,1);
            PaintedVertex vertex=geo.paint.get(j++);
            int color=TowerFinish.albedo(vertex.material);
            Mark texel=TowerFinish.textureCoordinates(vertex.material.surface(),vertex.localPoint);
            triple(positions,pos);
            triple(normals,normal);
            colors.put((byte)linear(color>>16&255)).put((byte)linear(color>>8&255))
                .put((byte)linear(color&255)).put((byte)255);
            uv.putFloat((float)texel.x()).putFloat((float)texel.y());
            min=v(Math.min(min.x(),pos.x()),Math.min(min.y(),pos.y()),Math.min(min.z(),pos.z()));
            max=v(Math.max(max.x(),pos.x()),Math.max(max.y(),pos.y()),Math.max(max.z(),pos.z()));
        }
        ByteBuffer indices=buffer(geo.indices.size()*4);
        for(int index:geo.indices) indices.putInt(index);
        addView(bin,views,positions,34962);
        addView(bin,views,normals,34962);
        addView(bin,views,colors,34962);
        addView(bin,views,indices,34963);
        addView(bin,views,uv,34962);
        access.add(attribute(5*i,5126,count,"VEC3")+",\"min\":"+list(min)+",\"max\":"+list(max)+"}");
        access.add(attribute(5*i+1,5126,count,"VEC3")+"}");
        access.add(attribute(5*i+2,5121,count,"VEC4")+",\"normalized\":true}");
        access.add(attribute(5*i+3,5125,geo.indices.size(),"SCALAR")+"}");
        access.add(attribute(5*i+4,5126,count,"VEC2")+"}");
    }

    private static ByteBuffer buffer(int size) { return ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN); }
    private static V convert(V p,double scale) { return v(p.x()*scale,p.z()*scale,-p.y()*scale); }
    private static void triple(ByteBuffer buffer,V p) {
        buffer.putFloat((float)p.x()).putFloat((float)p.y()).putFloat((float)p.z());
    }

    private static String attribute(int view,int format,int count,String type) {
        return "{\"bufferView\":"+view+",\"componentType\":"+format+",\"count\":"+count+",\"type\":"+quote(type);
    }

    private static void addView(ByteArrayOutputStream bin,StringJoiner views,ByteBuffer data,int target) {
        views.add("{\"buffer\":0,\"byteOffset\":"+bin.size()+",\"byteLength\":"+data.capacity()+",\"target\":"+target+"}");
        bin.writeBytes(data.array());
    }

    private static int linear(int srgb) {
        double c=srgb/255.0;
        return (int)Math.round(255*(c<.04045?c/12.92:Math.pow((c+.055)/1.055,2.4)));
    }

    private static String vector(V p,double scale) { return list(convert(p,scale)); }
    private static String list(V p) { return "["+num(p.x())+","+num(p.y())+","+num(p.z())+"]"; }
    private static String num(double value) { return String.format(Locale.ROOT,"%.8f",value); }
    private static String quote(String value) { return "\""+value.replace("\"","\\\"")+"\""; }
}
