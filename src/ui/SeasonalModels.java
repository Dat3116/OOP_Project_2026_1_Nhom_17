package ui;

import entities.TowerType;
import game.SkinTheme;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.EnumMap;
import java.util.Locale;

/** Runtime sprites and source-pixel anchors for the two seasonal asset packs. */
final class SeasonalModels {
    private static final String ROOT = "/resources/models/seasonal/";

    private static final class Christmas {
        private static final EnumMap<TowerType, TowerModel> TOWERS = load("christmas", "anti-air-radar");
    }

    private static final class Halloween {
        private static final EnumMap<TowerType, TowerModel> TOWERS = load("halloween", "anti-air-witch");
    }

    private record Placement(AffineTransform imageToSlot, Point muzzle, double railHeading) {
        static Placement from(Point ground, Point tip, Point railStart, double scale) {
            AffineTransform imageToSlot = transform(ground, scale);
            Point2D muzzle = imageToSlot.transform(tip, null);
            double heading = railStart == null ? Double.NaN
                : Math.atan2(tip.y - railStart.y, tip.x - railStart.x);
            return new Placement(imageToSlot, new Point((int) Math.round(muzzle.getX()), (int) Math.round(muzzle.getY())),
                heading);
        }
    }

    record TowerModel(BufferedImage[] frames, BufferedImage base, Point portraitAnchor, Placement[] placements,
                      int[] frameOrder) {
        int frameIndex(double heading) {
            return frameOrder[ReviewedArt.direction(heading, frameOrder.length)];
        }

        void draw(Graphics2D graphics, int x, int y, double heading, double recoil, TowerType type) {
            int frame = frameIndex(heading);
            Placement pose = placements[frame];
            drawFrame(graphics, x, y, frame, pose.imageToSlot());
            if (recoil > .62) {
                Point tip = pose.muzzle();
                if (Double.isFinite(pose.railHeading())) {
                    Graphics2D flash = (Graphics2D) graphics.create();
                    flash.translate(x + tip.x, y + tip.y);
                    flash.rotate(pose.railHeading());
                    EmplacementArt.flash(flash, 0, 0, 5);
                    flash.dispose();
                } else {
                    EmplacementArt.flash(graphics, x + tip.x, y + tip.y, type.usesShell() ? 9 : 5);
                }
            }
        }

        void portrait(Graphics2D g, int x, int y, int size) {
            BufferedImage frame = frames[0];
            double portraitScale = Math.min(size / (double) frame.getWidth(), size / (double) portraitAnchor.y);
            drawFrame(g, x, y, 0, transform(portraitAnchor, portraitScale));
        }

        private void drawFrame(Graphics2D graphics, int x, int y, int frame, AffineTransform placement) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.translate(x, y);
            if (base != null) g.drawImage(base, placement, null);
            g.drawImage(frames[frame], placement, null);
            g.dispose();
        }

        Point muzzle(double heading) {
            return new Point(placements[frameIndex(heading)].muzzle());
        }

        double railHeading(double heading) {
            return placements[frameIndex(heading)].railHeading();
        }
    }

    // The seasonal frames already contain the oblique view. Align the painted footprint
    // to the slot with a uniform scale and translation, without another camera projection.
    private static AffineTransform transform(Point anchor, double scale) {
        return new AffineTransform(scale, 0, 0, scale, -anchor.x * scale, -anchor.y * scale);
    }

    private SeasonalModels() {}

    static void prepare(SkinTheme theme) {
        assets(theme);
    }

    static TowerModel tower(SkinTheme theme, TowerType type) {
        var assets = assets(theme);
        return assets == null ? null : assets.get(type);
    }

    private static EnumMap<TowerType, TowerModel> assets(SkinTheme theme) {
        if (theme == SkinTheme.CHRISTMAS) return Christmas.TOWERS;
        if (theme == SkinTheme.HALLOWEEN) return Halloween.TOWERS;
        return null;
    }

    private static EnumMap<TowerType, TowerModel> load(String theme, String antiAirModel) {
        var towers = new EnumMap<TowerType, TowerModel>(TowerType.class);
        for (TowerType type : TowerType.values()) {
            String model = switch (type) {
                case MACHINE_GUN -> "machine-gun";
                case MORTAR_82 -> "mortar";
                case ARTILLERY_105 -> "artillery";
                case RADAR -> antiAirModel;
            };
            boolean layered = theme.equals("halloween") && type == TowerType.MACHINE_GUN;
            TowerModel tower = loadTower(theme, model, layered);
            if (tower != null) towers.put(type, tower);
        }
        return towers;
    }

    private static TowerModel loadTower(String theme, String model, boolean layered) {
        String key = theme + "." + model;
        String[] spec = ReviewedArt.metadata(key).split(",");
        if (spec.length != 6) return null;
        try {
            int count = Integer.parseInt(spec[0]);
            int width = Integer.parseInt(spec[1]);
            int height = Integer.parseInt(spec[2]);
            Point portraitAnchor = new Point(Integer.parseInt(spec[3]), Integer.parseInt(spec[4]));
            double scale = Double.parseDouble(spec[5]);
            Point[] muzzles = points(key + ".muzzles");
            Point[] ground = points(key + ".ground");
            Point[] railStarts = points(key + ".railStarts");
            if ((count != 8 && count != 16) || muzzles.length != count || !(scale > 0 && scale <= 1)
                || (ground.length != 1 && (layered || ground.length != count))
                || (railStarts.length != 0 && railStarts.length != count)) return null;
            int[] order = frameOrder(key, count);
            if (order == null) return null;

            String folder = ROOT + theme + "/towers/" + model + "/";
            BufferedImage base = layered ? ReviewedArt.optionalImage(folder + "layers/base.png", width, height) : null;
            if (layered && base == null) return null;
            String frameName = layered ? "layers/top_%02d.png" : "sprites/frame_%02d.png";
            BufferedImage[] frames = new BufferedImage[count];
            Placement[] placements = new Placement[count];
            for (int i = 0; i < count; i++) {
                frames[i] = ReviewedArt.optionalImage(folder + String.format(Locale.ROOT, frameName, i), width, height);
                if (frames[i] == null) return null;
                Point anchor = ground[ground.length == 1 ? 0 : i];
                if (anchor.x < 0 || anchor.x >= width || anchor.y < 0 || anchor.y >= height) return null;
                placements[i] = Placement.from(anchor, muzzles[i], railStarts.length == 0 ? null : railStarts[i], scale);
            }
            return new TowerModel(frames, base, portraitAnchor, placements, order);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private static int[] frameOrder(String key, int count) {
        String order = ReviewedArt.metadata(key + ".frameOrder");
        int[] frames = new int[count];
        if (order.isBlank()) {
            for (int i = 0; i < count; i++) frames[i] = i;
        } else {
            String[] entries = order.split(",");
            if (entries.length != count) return null;
            for (int i = 0; i < count; i++) {
                frames[i] = Integer.parseInt(entries[i]);
                if (frames[i] < 0 || frames[i] >= count) return null;
            }
        }
        return frames;
    }

    private static Point[] points(String key) {
        String[] marks = ReviewedArt.metadata(key).split(";");
        Point[] result = new Point[marks.length];
        for (int i = 0; i < marks.length; i++) {
            String[] xy = marks[i].split(",");
            if (xy.length != 2) return new Point[0];
            result[i] = new Point(Integer.parseInt(xy[0]), Integer.parseInt(xy[1]));
        }
        return result;
    }
}
