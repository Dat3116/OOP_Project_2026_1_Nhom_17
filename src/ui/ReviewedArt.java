package ui;

import entities.TowerType;
import game.SkinTheme;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.HashMap;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import javax.imageio.ImageIO;

/** Sprite and effect atlases from the approved review pack. Angles are in screen space. */
public final class ReviewedArt {
    private static final String ROOT = "/resources/models/reviewed/";
    private static final int CELL = 256, ANCHOR_X = 128, ANCHOR_Y = 174;
    private static final Properties DATA = properties();
    private static final Map<String, Sprite> SPRITES = new HashMap<>();
    private static final Map<String, Sprite> TOWERS = new HashMap<>();
    private static final Map<Effect, Frames> EFFECTS = new HashMap<>();
    private static final Map<SkinTheme, Map<TowerType, Frames>> SEASONAL_EFFECTS = new EnumMap<>(SkinTheme.class);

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

    private record RoundArt(BufferedImage image, int pivotX, int pivotY, double scale) {}
    private record ImpactArt(BufferedImage image, int count, int columns, int cell,
                             int anchorX, int anchorY, double scale, double duration) {}
    private record Frames(RoundArt round, ImpactArt impact) {}

    static final class Sprite {
        private final BufferedImage[] frames;
        private final BufferedImage[] walkSources;
        private final TowerGroundArt.Frame[] groundFrames;
        private final BufferedImage[][] motionFrames;
        private final double scale;
        private final int anchorX,anchorY;
        private final String id;
        private final Point2D.Double[] muzzles, mounts;

        private Sprite(String id) {
            this.id=id;
            String descriptor = "sprite." + id;
            String[] entry = values(descriptor);
            BufferedImage atlas = image(entry[0]);
            scale = Double.parseDouble(entry[1]);
            frames = new BufferedImage[Integer.parseInt(entry[2])];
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
            if(projection!=null) {
                groundFrames=groundFrames(atlas,descriptor,projection,columns,cellWidth,cellHeight);
                motionFrames=null;
                walkSources=null;
                return;
            }
            groundFrames=null;
            motionFrames=new BufferedImage[frames.length][SpriteMotion.phaseCount(id)];
            walkSources=switch(id) {
                case "infantry","scout","elite","defender" -> new BufferedImage[frames.length];
                default -> null;
            };
            int width=(int)Math.round(cellWidth*scale),height=(int)Math.round(cellHeight*scale);
            for (int i = 0; i < frames.length; i++) {
                int sx=i%columns*cellWidth,sy=i/columns*cellHeight;
                if(walkSources!=null) walkSources[i]=atlas.getSubimage(sx,sy,cellWidth,cellHeight);
                BufferedImage cached = new BufferedImage(width,height,BufferedImage.TYPE_INT_ARGB_PRE);
                Graphics2D g = cached.createGraphics();
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                g.drawImage(atlas,0,0,width,height,sx,sy,sx+cellWidth,sy+cellHeight,null);
                g.dispose();
                frames[i] = cached;
            }
        }

        private TowerGroundArt.Frame[] groundFrames(BufferedImage atlas,String descriptor,String values,int columns,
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
                projected[i]=TowerGroundArt.prepare(atlas.getSubimage(sx,sy,cellWidth,cellHeight),camera,scale,
                    i*2*Math.PI/projected.length,pivot,muzzle,feet,barrel,finish,axle,id);
            }
            return projected;
        }

        private static Point2D.Double wheelContact(String value) {
            if(value.equals("-")) return null;
            var xy=value.split(",");
            return new Point2D.Double(number(xy,0)+.5,number(xy,1)+.65);
        }

        private game.SkinTheme spriteSkin() {
            boolean enemy=id.startsWith("infantry")||id.startsWith("scout")||id.startsWith("elite")
                ||id.startsWith("tank")||id.startsWith("jeep")||id.startsWith("aircraft");
            return enemy?BattlefieldArt.getActiveSkin():BattlefieldArt.effectiveAllySkin();
        }

        void draw(Graphics2D g, int x, int y, double heading) {
            int i=direction(heading,frames.length);
            if(groundFrames!=null) groundFrames[i].draw(g,x,y);
            else g.drawImage(SkinTint.tintSprite(frames[i],spriteSkin(),id),x-anchorX,y-anchorY,null);
        }

        boolean hasGroundFrames() { return groundFrames!=null; }

        void drawGroundShadow(Graphics2D g,int x,int y,double heading) {
            if(groundFrames!=null) groundFrames[direction(heading,groundFrames.length)].drawShadow(g,x,y);
        }

        Point groundMuzzle(double heading) {
            return groundFrames==null?muzzle(heading):new Point(groundFrames[direction(heading,groundFrames.length)].muzzle());
        }

        void drawMoving(Graphics2D g,int x,int y,double heading,double distance,boolean vehicle) {
            int frame=direction(heading,frames.length);
            if(distance<=0||(!vehicle&&walkSources==null)) {
                draw(g,x,y,heading);
                return;
            }
            int phase=SpriteMotion.phase(distance,id);
            BufferedImage image=motionFrames[frame][phase];
            if(image==null) {
                image=vehicle?SpriteMotion.wheels(frames[frame],id,frame,phase,scale)
                    :SpriteMotion.walk(walkSources[frame],id,frame,phase,scale);
                motionFrames[frame][phase]=image;
            }
            g.drawImage(SkinTint.tintSprite(image,spriteSkin(),id),x-anchorX,y-anchorY,null);
        }

        Point mount(double heading) { return mark(mounts, heading); }
        Point muzzle(double heading) { return mark(muzzles, heading); }

        private Point mark(Point2D.Double[] points, double heading) {
            if (points.length == 0) return null;
            Point2D p = points[direction(heading,points.length)];
            return new Point((int) Math.round(p.getX() * scale), (int) Math.round(p.getY() * scale));
        }
    }

    private ReviewedArt() {}

    public static Effect effectFor(TowerType type) {
        return switch (type) {
            case MORTAR_82 -> Effect.MORTAR;
            case ARTILLERY_105 -> Effect.ARTILLERY;
            case RADAR -> Effect.RADAR;
            default -> Effect.TRACER;
        };
    }

    static Sprite tower(String name) { return TOWERS.computeIfAbsent(name,ReviewedArt::loadTower); }

    private static Sprite loadTower(String name) {
        String preview=DATA.getProperty("towerPreviews."+name);
        if(preview!=null) {
            try {
                return sprite(preview);
            } catch(UncheckedIOException error) {
                System.err.println("Dùng ảnh tháp gốc cho "+name+": "+error.getCause().getMessage());
            }
        }
        return sprite(DATA.getProperty("towerTypes."+name));
    }
    static Sprite enemy(String name) { return sprite(DATA.getProperty("enemyTypes." + name)); }
    static Sprite sprite(String id) { return SPRITES.computeIfAbsent(id, Sprite::new); }

    static Sprite[] rig(String id) {
        String[] entries = values("rigs." + id);
        Sprite[] layers=new Sprite[entries.length];
        for(int i=0;i<entries.length;i++) layers[i]=sprite(entries[i]);
        return layers;
    }

    public static void projectile(Graphics2D graphics, Effect effect, double x, double y, double heading) {
        projectile(graphics,effect,x,y,heading,Double.POSITIVE_INFINITY);
    }

    public static void projectile(Graphics2D graphics,Effect effect,double x,double y,double heading,double trailLength) {
        drawRound(graphics, EFFECTS.computeIfAbsent(effect, ReviewedArt::effect).round, x, y, heading, trailLength);
    }

    private static void drawRound(Graphics2D graphics, RoundArt round, double x, double y, double heading, double trailLength) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.translate(x, y);
        g.rotate(heading);
        g.scale(round.scale, round.scale);
        if(trailLength<round.scale*round.pivotX) {
            double trail=trailLength/round.scale;
            g.clip(new Rectangle2D.Double(-trail,-round.pivotY,trail+round.image.getWidth()-round.pivotX,round.image.getHeight()));
        }
        g.drawImage(round.image, -round.pivotX, -round.pivotY, null);
        g.dispose();
    }

    public static void impact(Graphics2D g, Effect effect, double x, double y, double progress) {
        if (progress < 0 || progress >= 1) return;
        drawImpact(g, EFFECTS.computeIfAbsent(effect, ReviewedArt::effect).impact, x, y, progress);
    }

    private static void drawImpact(Graphics2D g, ImpactArt f, double x, double y, double progress) {
        if (progress < 0 || progress >= 1) return;
        int i = (int) (progress * f.count);
        int sx = i % f.columns * f.cell, sy = i / f.columns * f.cell;
        int size = (int) Math.round(f.cell * f.scale);
        int left = (int) Math.round(x - f.anchorX * f.scale), top = (int) Math.round(y - f.anchorY * f.scale);
        g.drawImage(f.image, left, top, left + size, top + size,
            sx, sy, sx + f.cell, sy + f.cell, null);
    }

    private static Frames effect(Effect e) {
        String[] round = values("round." + e.round), hit = values("impact." + e.impact);
        BufferedImage body = image(round[0]);
        return new Frames(new RoundArt(body, number(round, 1), number(round, 2), e.roundSize / (double) body.getWidth()),
            impactArt(hit, image(hit[0]), e.impactSize / (double) number(hit, 3), 0));
    }

    private static ImpactArt impactArt(String[] hit, BufferedImage sheet, double scale, double duration) {
        return new ImpactArt(sheet, number(hit, 1), number(hit, 2), number(hit, 3),
            number(hit, 4), number(hit, 5), scale, duration);
    }

    static void prepareSeasonalEffects(SkinTheme theme) {
        if (theme == SkinTheme.CHRISTMAS || theme == SkinTheme.HALLOWEEN) {
            SEASONAL_EFFECTS.computeIfAbsent(theme, ReviewedArt::loadSeasonalEffects);
        }
    }

    private static Map<TowerType, Frames> loadSeasonalEffects(SkinTheme theme) {
        var result = new EnumMap<TowerType, Frames>(TowerType.class);
        for (TowerType type : TowerType.values()) {
            String key = theme.name().toLowerCase(Locale.ROOT) + "." + type.name();
            String[] round = metadata("round." + key).split(",");
            String[] hit = metadata("impact." + key).split(",");
            RoundArt body = null;
            ImpactArt burst = null;
            if (round.length == 5) {
                BufferedImage image = optionalImage(round[0], 192, 96);
                if (image != null) body = new RoundArt(image, number(round, 1), number(round, 2),
                    number(round, 4) / (double) number(round, 3));
            }
            if (hit.length == 9) {
                int count = number(hit, 1), columns = number(hit, 2), cell = number(hit, 3);
                BufferedImage sheet = optionalImage(hit[0], columns * cell, ((count + columns - 1) / columns) * cell);
                if (sheet != null) burst = impactArt(hit, sheet, number(hit, 7) / (double) number(hit, 6),
                    number(hit, 8) / 1000.0);
            }
            result.put(type, new Frames(body, burst));
        }
        return result;
    }

    private static Frames seasonal(SkinTheme theme, TowerType type) {
        prepareSeasonalEffects(theme);
        var effects = SEASONAL_EFFECTS.get(theme);
        return effects == null ? new Frames(null, null) : effects.get(type);
    }

    static boolean hasSeasonalRound(SkinTheme theme, TowerType type) {
        return seasonal(theme, type).round != null;
    }

    static boolean hasSeasonalImpact(SkinTheme theme, TowerType type) {
        return seasonal(theme, type).impact != null;
    }

    static double seasonalImpactDuration(SkinTheme theme, TowerType type) {
        ImpactArt impact = seasonal(theme, type).impact;
        return impact == null ? 0 : impact.duration;
    }

    static boolean seasonalProjectile(Graphics2D g, SkinTheme theme, TowerType type, double x, double y, double heading) {
        RoundArt round = seasonal(theme, type).round;
        if (round == null) return false;
        drawRound(g, round, x, y, heading, Double.POSITIVE_INFINITY);
        return true;
    }

    static boolean seasonalImpact(Graphics2D g, SkinTheme theme, TowerType type, double x, double y, double age) {
        ImpactArt impact = seasonal(theme, type).impact;
        if (impact == null) return false;
        drawImpact(g, impact, x, y, age / impact.duration);
        return true;
    }

    static int direction(double heading,int directions) {
        return Math.floorMod((int) Math.round(heading * directions / (2 * Math.PI)), directions);
    }

    private static int number(String[] values, int i) { return Integer.parseInt(values[i]); }
    private static String[] values(String name) { return DATA.getProperty(name).split(","); }
    static String metadata(String name) { return DATA.getProperty(name, ""); }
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
        try (InputStream stream = open("assets.properties");
             InputStream overrides = ReviewedArt.class.getResourceAsStream(ROOT+"approved-overrides.properties");
             InputStream seasonal = ReviewedArt.class.getResourceAsStream("/resources/models/seasonal/assets.properties")) {
            Properties result = new Properties();
            result.load(stream);
            if(overrides!=null) result.load(overrides);
            if(seasonal!=null) result.load(seasonal);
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

    static BufferedImage optionalImage(String file, int width, int height) {
        try {
            BufferedImage result = image(file);
            return result.getWidth() == width && result.getHeight() == height ? result : null;
        } catch (UncheckedIOException ignored) {
            return null;
        }
    }

    private static InputStream open(String file) throws IOException {
        InputStream stream = ReviewedArt.class.getResourceAsStream(file.startsWith("/") ? file : ROOT + file);
        if (stream == null) throw new IOException("Missing resource " + ROOT + file);
        return stream;
    }
}
