package render;

import entities.TowerType;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Properties;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.imageio.ImageIO;

/** Sprite and effect atlases from the approved review pack. Angles are in screen space. */
public final class SpriteAssets {
    private static final String ROOT = "/resources/";
    private static final int CELL = 256, ANCHOR_X = 128, ANCHOR_Y = 174;
    private static final Properties DATA = properties();
    private static final ConcurrentHashMap<String, Sprite> SPRITES = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<Effect, Frames> EFFECTS = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, Sprite[]> RIGS = new ConcurrentHashMap<>();
    private static boolean prepared;
    private static boolean easyPrepared;

    public enum Effect {
        TRACER("jeep", 26, 57), TANK("tank", 41, 101), RADAR("radar", 61, 104),
        MORTAR("mortar", 42, 94), ARTILLERY("artillery", 49, 153), BOMB("mortar", "artillery", 37, 155);

        private final String round, impact;
        private final int roundSize, impactSize;

        Effect(String id, int roundSize, int impactSize) { this(id, id, roundSize, impactSize); }
        Effect(String round, String impact, int roundSize, int impactSize) {
            this.round = round;
            this.impact = impact;
            this.roundSize = roundSize;
            this.impactSize = impactSize;
        }
    }

    private record Frames(BufferedImage round, int noseX, int noseY, BufferedImage[] impacts,
                          int anchorX, int anchorY) {}

    private record GroundArt(TowerGroundArt.Frame[] frames,BufferedImage portrait) {}

    static final class Sprite {
        private final SpriteScale.Frame[] frames;
        private final boolean walking;
        private final TowerGroundArt.Frame[] groundFrames;
        private final BufferedImage groundPortrait;
        private final SpriteScale.Frame[][] motionFrames;
        private final double scale,referenceScale;
        private final int anchorX,anchorY;
        private final String id;
        private final Point2D.Double[] muzzles, mounts, floorOffsets;

        private Sprite(String id) {
            this.id=id;
            String descriptor = "sprite." + id;
            String[] entry = values(descriptor);
            BufferedImage atlas = image(entry[0]);
            referenceScale=Double.parseDouble(entry[1]);
            scale=Double.parseDouble(DATA.getProperty(descriptor+".displayScale",entry[1]));
            frames = new SpriteScale.Frame[Integer.parseInt(entry[2])];
            int columns=entry.length>3?number(entry,3):4;
            int rows=(frames.length+columns-1)/columns;
            int cellWidth=entry.length>6?number(entry,6):CELL,cellHeight=entry.length>7?number(entry,7):CELL;
            if(atlas.getWidth()<Math.min(columns,frames.length)*cellWidth || atlas.getHeight()<rows*cellHeight) {
                throw new UncheckedIOException(new IOException("Incomplete sprite atlas " + entry[0]));
            }
            anchorX=(int)Math.round((entry.length>4?number(entry,4):ANCHOR_X)*scale);
            anchorY=(int)Math.round((entry.length>5?number(entry,5):ANCHOR_Y)*scale);
            String projection=DATA.getProperty(descriptor+".projection");
            muzzles = marks(descriptor + ".muzzles");
            mounts = marks(descriptor + ".mounts");
            var floor=marks(descriptor+".floor");
            if(floor.length!=0 && floor.length!=frames.length)
                throw new IllegalArgumentException("Incomplete footprint data for "+id);
            floorOffsets=new Point2D.Double[floor.length];
            for(int i=0;i<floor.length;i++) {
                floorOffsets[i]=new Point2D.Double(anchorX-Math.round(floor[i].x*scale),
                    anchorY-Math.round(floor[i].y*scale));
            }
            if(projection!=null) {
                GroundArt art=groundArt(atlas,descriptor,projection,columns,cellWidth,cellHeight);
                groundFrames=art.frames();
                groundPortrait=art.portrait();
                motionFrames=null;
                walking=false;
                return;
            }
            groundFrames=null;
            groundPortrait=null;
            walking=switch(id) {
                case "infantry","scout","elite" -> true;
                default -> false;
            };
            boolean wheels=id.equals("jeep-approved-body")||id.equals("tank-hull");
            motionFrames=walking||wheels?new SpriteScale.Frame[frames.length][SpriteMotion.phaseCount(id)]:null;
            int width=(int)Math.round(cellWidth*scale),height=(int)Math.round(cellHeight*scale);
            for (int i = 0; i < frames.length; i++) {
                int sx=i%columns*cellWidth,sy=i/columns*cellHeight;
                BufferedImage cell=atlas.getSubimage(sx,sy,cellWidth,cellHeight);
                var base=SpriteScale.resize(cell,width,height);
                frames[i]=SpriteScale.trim(base,-anchorX,-anchorY);
                if(motionFrames==null) continue;
                for(int phase=0;phase<motionFrames[i].length;phase++) {
                    var moving=wheels?SpriteMotion.wheels(base,id,i,phase,scale):SpriteMotion.walk(cell,id,i,phase,scale);
                    motionFrames[i][phase]=SpriteScale.trim(moving,-anchorX,-anchorY);
                }
            }
        }

        private GroundArt groundArt(BufferedImage atlas,String descriptor,String values,int columns,
                                    int cellWidth,int cellHeight) {
            var p=values.split(",");
            var camera=new TowerGroundArt.Camera(Double.parseDouble(p[0]),Double.parseDouble(p[1]),
                Double.parseDouble(p[2]),p.length>3?Double.parseDouble(p[3]):0,p.length>4?Double.parseDouble(p[4]):0,
                Double.parseDouble(DATA.getProperty(descriptor+".projectionStrength","1")));
            var material=DATA.getProperty(descriptor+".finish","1,0").split(",");
            var finish=new TowerGroundArt.Finish(Double.parseDouble(material[0]),Double.parseDouble(material[1]));
            String barrelData=DATA.getProperty(descriptor+".barrels");
            String[] barrels=barrelData==null?null:barrelData.split(";");
            String axleData=DATA.getProperty(descriptor+".axles");
            String[] axles=axleData==null?null:axleData.split("/");
            var pivots=marks(descriptor+".pivots");
            String contactData=DATA.getProperty(descriptor+".contacts","");
            var contacts=contactData.split("/");
            if(contactData.isBlank()||(pivots.length!=1&&pivots.length!=frames.length)
                ||(contacts.length!=1&&contacts.length!=frames.length)||muzzles.length!=frames.length
                ||(barrels!=null&&barrels.length!=frames.length)||(axles!=null&&axles.length!=frames.length)) {
                throw new UncheckedIOException(new IOException("Incomplete ground coordinates for "+descriptor));
            }
            var fixedContacts=contacts.length==1?points(contacts[0]):null;
            var projected=new TowerGroundArt.Frame[frames.length];
            int portraitDirection=id.equals("perspective-mortar")||id.equals("perspective-radar")?2:1;
            BufferedImage portrait=null;
            for(int i=0;i<projected.length;i++) {
                int sx=i%columns*cellWidth,sy=i/columns*cellHeight;
                var pivot=pivots[pivots.length==1?0:i];
                var muzzle=new Point2D.Double(pivot.x+muzzles[i].x,pivot.y+muzzles[i].y);
                var feet=fixedContacts==null?points(contacts[i]):fixedContacts;
                if(feet.length==0) throw new UncheckedIOException(new IOException("Missing ground contacts for "+descriptor));
                TowerGroundArt.Barrel barrel=null;
                if(barrels!=null&&!barrels[i].equals("-")) {
                    var settings=barrels[i].split(",");
                    barrel=new TowerGroundArt.Barrel(new Point2D.Double(number(settings,0),number(settings,1)),
                        number(settings,2),number(settings,3));
                }
                TowerGroundArt.Axle axle=null;
                if(axles!=null) {
                    String[] wheels=axles[i].split(";");
                    axle=new TowerGroundArt.Axle(wheelContact(wheels[0]),wheelContact(wheels[1]));
                }
                BufferedImage cell=atlas.getSubimage(sx,sy,cellWidth,cellHeight);
                double yaw=i*2*Math.PI/projected.length;
                projected[i]=TowerGroundArt.prepare(cell,camera,scale,yaw,pivot,muzzle,feet,barrel,finish,axle);
                if(i==portraitDirection)
                    portrait=TowerGroundArt.portrait(cell,camera,yaw,pivot,muzzle,feet,barrel,finish,axle);
            }
            return new GroundArt(projected,portrait);
        }

        private static Point2D.Double wheelContact(String value) {
            if(value.equals("-")) return null;
            var xy=value.split(",");
            return new Point2D.Double(number(xy,0)+.5,number(xy,1)+.65);
        }

        void draw(Graphics2D g, int x, int y, double heading) {
            int i=direction(heading,frames.length);
            if(groundFrames!=null) groundFrames[i].draw(g,x,y);
            else frames[i].draw(g,x,y);
        }

        BufferedImage popupImage() { return groundPortrait; }

        boolean hasGroundFrames() { return groundFrames!=null; }

        void drawGroundShadow(Graphics2D g,int x,int y,double heading) {
            if(groundFrames!=null) groundFrames[direction(heading,groundFrames.length)].drawShadow(g,x,y);
        }

        Point groundMuzzle(double heading) {
            return groundFrames==null?muzzle(heading):new Point(groundFrames[direction(heading,groundFrames.length)].muzzle());
        }

        void drawMoving(Graphics2D g,int x,int y,double heading,double distance,boolean vehicle) {
            int frame=direction(heading,frames.length);
            if(distance<=0||motionFrames==null||(!vehicle&&!walking)) {
                draw(g,x,y,heading);
                return;
            }
            int phase=SpriteMotion.phase(distance,id);
            motionFrames[frame][phase].draw(g,x,y);
        }

        Point mount(double heading) { return mark(mounts,heading,scale); }
        Point muzzle(double heading) { return mark(muzzles,heading,scale); }
        Point referenceMount(double heading) { return mark(mounts,heading,referenceScale); }
        Point referenceMuzzle(double heading) { return mark(muzzles,heading,referenceScale); }

        int floorOffsetX(double heading) {
            return floorOffsets.length==0?0:(int)floorOffsets[direction(heading,frames.length)].x;
        }
        int floorOffsetY(double heading) {
            return floorOffsets.length==0?0:(int)floorOffsets[direction(heading,frames.length)].y;
        }

        private Point mark(Point2D.Double[] points,double heading,double scale) {
            if (points.length == 0) return null;
            Point2D p = points[direction(heading,points.length)];
            return new Point((int) Math.round(p.getX() * scale), (int) Math.round(p.getY() * scale));
        }
    }

    private SpriteAssets() {}

    /** Load and filter the active atlases before the first combat frame. Reused across restarts. */
    public static synchronized void prepareBattlefield() {
        if(prepared) return;
        for(TowerType type:TowerType.values()) if(!type.isScoutRadar()) tower(type.name());
        ScoutRadarArt.prepare();
        for(var type:entities.EnemyType.values()) {
            if(DATA.containsKey("enemyTypes."+type.name())) enemy(type.name());
        }
        rig("jeep");
        rig("tank");
        var sources=new HashMap<String,BufferedImage>();
        for(Effect e:Effect.values()) EFFECTS.computeIfAbsent(e,key->effect(key,sources));
        prepared=true;
    }

    public static synchronized void prepareEasyBattlefield() {
        if(prepared||easyPrepared) return;
        tower(TowerType.MACHINE_GUN.name());
        tower(TowerType.MORTAR_82.name());
        for(var type:entities.EnemyType.values()) {
            if(type.isInfantry()&&DATA.containsKey("enemyTypes."+type.name())) enemy(type.name());
        }
        rig("jeep");
        var sources=new HashMap<String,BufferedImage>();
        for(Effect e:new Effect[]{Effect.TRACER,Effect.MORTAR})
            EFFECTS.computeIfAbsent(e,key->effect(key,sources));
        easyPrepared=true;
    }

    public static Effect effectFor(TowerType type) {
        return switch (type) {
            case MORTAR_82 -> Effect.MORTAR;
            case ARTILLERY_105 -> Effect.ARTILLERY;
            case RADAR -> Effect.RADAR;
            case MACHINE_GUN -> Effect.TRACER;
            case SCOUT_RADAR -> throw new IllegalArgumentException("Support radar has no projectile");
        };
    }

    static Sprite tower(String name) { return sprite(DATA.getProperty("towerTypes."+name)); }
    static Sprite enemy(String name) { return sprite(DATA.getProperty("enemyTypes." + name)); }
    static Sprite sprite(String id) { return SPRITES.computeIfAbsent(id, Sprite::new); }

    static Sprite[] rig(String id) {
        return RIGS.computeIfAbsent(id,SpriteAssets::loadRig);
    }

    private static Sprite[] loadRig(String id) {
        String[] entries = values("rigs." + id);
        Sprite[] layers=new Sprite[entries.length];
        for(int i=0;i<entries.length;i++) layers[i]=sprite(entries[i]);
        return layers;
    }

    public static void projectile(Graphics2D graphics, Effect effect, double x, double y, double heading) {
        projectile(graphics,effect,x,y,heading,Double.POSITIVE_INFINITY);
    }

    public static void projectile(Graphics2D graphics,Effect effect,double x,double y,double heading,double trailLength) {
        Frames f = EFFECTS.computeIfAbsent(effect, SpriteAssets::effect);
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.translate(x, y);
        g.rotate(heading);
        if(trailLength<f.noseX) {
            g.clip(new Rectangle2D.Double(-trailLength,-f.noseY,trailLength+f.round.getWidth()-f.noseX,f.round.getHeight()));
        }
        g.drawImage(f.round, -f.noseX, -f.noseY, null);
        g.dispose();
    }

    public static void impact(Graphics2D g, Effect effect, double x, double y, double progress) {
        if (progress < 0 || progress >= 1) return;
        Frames f = EFFECTS.computeIfAbsent(effect, SpriteAssets::effect);
        int i=(int)(progress*f.impacts.length);
        g.drawImage(f.impacts[i],(int)Math.round(x)-f.anchorX,(int)Math.round(y)-f.anchorY,null);
    }

    private static Frames effect(Effect e) {
        return effect(e,new HashMap<>());
    }

    private static Frames effect(Effect e,Map<String,BufferedImage> sources) {
        String[] round = values("round." + e.round), hit = values("impact." + e.impact);
        BufferedImage bullet=sources.computeIfAbsent(round[0],SpriteAssets::image);
        BufferedImage sheet=sources.computeIfAbsent(hit[0],SpriteAssets::image);
        double scale=e.roundSize/(double)bullet.getWidth();
        int cell=number(hit,3),columns=number(hit,2);
        BufferedImage[] impacts=new BufferedImage[number(hit,1)];
        for(int i=0;i<impacts.length;i++) {
            BufferedImage frame=sheet.getSubimage(i%columns*cell,i/columns*cell,cell,cell);
            impacts[i]=SpriteScale.resize(frame,e.impactSize,e.impactSize);
        }
        return new Frames(SpriteScale.resize(bullet,e.roundSize,(int)Math.round(bullet.getHeight()*scale)),
            (int)Math.round(number(round,1)*scale),(int)Math.round(number(round,2)*scale),impacts,
            (int)Math.round(number(hit,4)*e.impactSize/(double)cell),(int)Math.round(number(hit,5)*e.impactSize/(double)cell));
    }

    static int direction(double heading,int directions) {
        return Math.floorMod((int) Math.round(heading * directions / (2 * Math.PI)), directions);
    }

    private static int number(String[] values, int i) { return Integer.parseInt(values[i]); }
    private static String[] values(String name) { return DATA.getProperty(name).split(","); }
    private static Point2D.Double[] marks(String name) {
        return points(DATA.getProperty(name,""));
    }
    private static Point2D.Double[] points(String value) {
        if (value.isBlank()) return new Point2D.Double[0];
        String[] entries = value.split(";");
        Point2D.Double[] result = new Point2D.Double[entries.length];
        for (int i = 0; i < entries.length; i++) {
            String[] point = entries[i].split(",");
            result[i] = new Point2D.Double(Double.parseDouble(point[0]), Double.parseDouble(point[1]));
        }
        return result;
    }

    private static Properties properties() {
        try (InputStream stream = open("config/assets.properties");
             InputStream overrides = open("config/approved-overrides.properties")) {
            Properties result = new Properties();
            result.load(stream);
            result.load(overrides);
            return result;
        } catch (IOException error) {
            throw new IllegalStateException("Could not read reviewed sprite metadata", error);
        }
    }

    private static BufferedImage image(String file) {
        try (InputStream stream = open(file)) {
            BufferedImage result = ImageIO.read(stream);
            if (result == null) throw new IOException("Invalid image " + file);
            return result;
        } catch (IOException error) {
            throw new UncheckedIOException("Could not load reviewed sprite " + file, error);
        }
    }

    private static InputStream open(String file) throws IOException {
        InputStream stream = SpriteAssets.class.getResourceAsStream(ROOT + file);
        if (stream == null) throw new IOException("Missing resource " + ROOT + file);
        return stream;
    }
}
