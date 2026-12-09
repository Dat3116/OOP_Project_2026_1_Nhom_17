package ui;

import entities.TowerType;
import game.SkinTheme;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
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

    record TowerModel(BufferedImage[] frames, BufferedImage base, Point anchor, Point[] muzzles, double scale) {
        void draw(Graphics2D graphics, int x, int y, double heading, double recoil, TowerType type) {
            int frame = ReviewedArt.direction(heading, frames.length);
            drawFrame(graphics, x, y, frame, scale);
            if (recoil > .62) {
                Point tip = muzzle(heading);
                EmplacementArt.flash(graphics, x + tip.x, y + tip.y, type.usesShell() ? 9 : 5);
            }
        }

        void portrait(Graphics2D g, int x, int y, int size) {
            BufferedImage frame = frames[0];
            double portraitScale = Math.min(size / (double) frame.getWidth(), size / (double) anchor.y);
            drawFrame(g, x, y, 0, portraitScale);
        }

        private void drawFrame(Graphics2D graphics, int x, int y, int frame, double zoom) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.translate(x, y);
            g.scale(zoom, zoom);
            if (base != null) g.drawImage(base, -anchor.x, -anchor.y, null);
            g.drawImage(frames[frame], -anchor.x, -anchor.y, null);
            g.dispose();
        }

        Point muzzle(double heading) {
            Point tip = muzzles[ReviewedArt.direction(heading, frames.length)];
            return new Point((int) Math.round((tip.x - anchor.x) * scale),
                (int) Math.round((tip.y - anchor.y) * scale));
        }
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
            Point anchor = new Point(Integer.parseInt(spec[3]), Integer.parseInt(spec[4]));
            double scale = Double.parseDouble(spec[5]);
            String[] marks = ReviewedArt.metadata(key + ".muzzles").split(";");
            if ((count != 8 && count != 16) || marks.length != count || !(scale > 0 && scale <= 1)) return null;

            String folder = ROOT + theme + "/towers/" + model + "/";
            BufferedImage base = layered ? ReviewedArt.optionalImage(folder + "layers/base.png", width, height) : null;
            if (layered && base == null) return null;
            String frameName = layered ? "layers/top_%02d.png" : "sprites/frame_%02d.png";
            BufferedImage[] frames = new BufferedImage[count];
            Point[] muzzles = new Point[count];
            for (int i = 0; i < count; i++) {
                frames[i] = ReviewedArt.optionalImage(folder + String.format(Locale.ROOT, frameName, i), width, height);
                if (frames[i] == null) return null;
                String[] xy = marks[i].split(",");
                if (xy.length != 2) return null;
                muzzles[i] = new Point(Integer.parseInt(xy[0]), Integer.parseInt(xy[1]));
            }
            return new TowerModel(frames, base, anchor, muzzles, scale);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

}
