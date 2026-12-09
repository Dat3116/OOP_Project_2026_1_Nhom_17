package ui;

import entities.TowerType;
import game.Game;
import game.MemoryPreferences;
import game.SkinTheme;
import game.TreasureVault;
import java.awt.Graphics2D;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import javax.swing.SwingUtilities;
import map.MapManager;

/** Checks the packaged art through the weapon selector and battlefield render entry points. */
public final class SeasonalArtCheck {
    public static void main(String[] args) throws Exception {
        System.setProperty("java.util.prefs.PreferencesFactory", MemoryPreferences.class.getName());
        SwingUtilities.invokeAndWait(() -> {
            Game game = new Game(new MapManager());
            for (int i = 0; i < 6; i++) game.getTreasureVault().grantPrize(TreasureVault.WheelPrize.GEM_1);
            game.showTreasureWheel();
            BattlefieldArt.setActiveSkin(SkinTheme.WINTER);
            select(game, SkinTheme.CHRISTMAS, 1);
            int[] christmas = checkSkin(SkinTheme.CHRISTMAS);
            select(game, SkinTheme.HALLOWEEN, 2);
            int[] halloween = checkSkin(SkinTheme.HALLOWEEN);
            for (int i = 0; i < christmas.length; i++) {
                assert christmas[i] != halloween[i] : "Both skins drew the same round for " + TowerType.values()[i];
            }
            select(game, SkinTheme.DEFAULT, 0);
            assert BattlefieldArt.effectiveAllySkin() == SkinTheme.WINTER;
            assert !SkinOverlayArt.hasProjectileModel(SkinTheme.DEFAULT, TowerType.RADAR);
            BattlefieldArt.setActiveSkin(SkinTheme.DEFAULT);
        });
        System.out.println("Seasonal selector, tower frames and muzzles, static base, rounds and impact timing passed.");
    }

    private static void select(Game game, SkinTheme theme, int chip) {
        game.click(new Point2D.Double(744 + chip * 134, 394), MouseEvent.BUTTON1);
        assert game.getTreasureVault().getEquippedSkin() == theme;
        assert BattlefieldArt.getAllyWeaponSkin() == theme;
        assert BattlefieldArt.getActiveSkin() == SkinTheme.WINTER;
    }

    private static int[] checkSkin(SkinTheme theme) {
        int[] rounds = new int[TowerType.values().length];
        for (TowerType type : TowerType.values()) {
            assert SeasonalModels.tower(theme, type) != null : type;
            int count = type == TowerType.RADAR && theme == SkinTheme.HALLOWEEN ? 8 : 16;
            assert SeasonalModels.tower(theme, type).frames().length == count;
            for (int i = 0; i < count; i++) {
                double heading = i * (2 * Math.PI / count);
                var model = render(g -> BattlefieldArt.tower(g, type, 0, 85, 129, heading, 0));
                var tip = BattlefieldArt.muzzle(type, heading);
                var flash = render(g -> BattlefieldArt.tower(g, type, 0, 85, 129, heading, 1));
                int x = 85 + tip.x, y = 129 + tip.y;
                assert Arrays.stream(model.getRGB(x - 4, y - 4, 9, 9, null, 0, 9))
                    .anyMatch(pixel -> (pixel >>> 24) >= 100) : "Muzzle outside " + theme + " " + type + " frame " + i;
                assert model.getRGB(x, y) != flash.getRGB(x, y) : "Muzzle flash missed the round origin";
                if (i == 0) {
                    var wrapped = render(g -> BattlefieldArt.tower(g, type, 0, 85, 129, -0.01, 0));
                    assert hash(model) == hash(wrapped) : "Frame selection failed at the angle seam";
                }
            }
            assert SkinOverlayArt.hasProjectileModel(theme, type) : type;
            var round = render(g -> SkinOverlayArt.drawThemedProjectile(g, theme, type, 85, 85, 0));
            var rotated = render(g -> SkinOverlayArt.drawThemedProjectile(g, theme, type, 85, 85, Math.PI / 2));
            assert hash(round) != hash(rotated);
            rounds[type.ordinal()] = hash(round);

            double duration = SkinOverlayArt.impactDuration(theme, type);
            assert duration > 0 : type;
            var impact = render(g -> SkinOverlayArt.drawThemedImpact(g, theme, type, 85, 85, duration * .32));
            var expired = render(g -> SkinOverlayArt.drawThemedImpact(g, theme, type, 85, 85, 1));
            assert hash(impact) != hash(expired);
            assert Arrays.stream(expired.getRGB(0, 0, 170, 170, null, 0, 170)).allMatch(pixel -> pixel == 0);
        }
        if (theme == SkinTheme.HALLOWEEN) {
            var mortar = SeasonalModels.tower(theme, TowerType.MORTAR_82);
            assert mortar.frameIndex(0) == 0 && mortar.frameIndex(Math.PI / 2) == 4;
            assert mortar.frameIndex(Math.PI) == 7 && mortar.frameIndex(-Math.PI / 2) == 10;
            assert mortar.muzzle(0).x > 30 && mortar.muzzle(Math.PI).x < -20;
            assert Math.abs(mortar.muzzle(-Math.PI / 2).x) < 10 : "Rear aim selected a right-facing muzzle";

            double right = BattlefieldArt.projectileLaunchHeading(TowerType.ARTILLERY_105, 0);
            double left = BattlefieldArt.projectileLaunchHeading(TowerType.ARTILLERY_105, Math.PI);
            assert right < 0 && Math.cos(right) > .9;
            assert left < -Math.PI / 2 && Math.cos(left) < -.9;
            var coffin = render(g -> SkinOverlayArt.drawThemedProjectile(g, theme, TowerType.ARTILLERY_105, 85, 85, 0));
            int minX = 170, maxX = 0;
            for (int y = 0; y < 170; y++) {
                for (int x = 0; x < 170; x++) {
                    if ((coffin.getRGB(x, y) >>> 24) >= 32) {
                        minX = Math.min(minX, x);
                        maxX = Math.max(maxX, x);
                    }
                }
            }
            assert maxX - minX + 1 == 42 : "Unexpected visible coffin width";

            var east = render(g -> BattlefieldArt.tower(g, TowerType.MACHINE_GUN, 0, 85, 129, 0, 0));
            var west = render(g -> BattlefieldArt.tower(g, TowerType.MACHINE_GUN, 0, 85, 129, Math.PI, 0));
            // Sample the visible feet in front of the slot center, below the rotating upper assembly.
            int[] base = east.getRGB(55, 130, 60, 14, null, 0, 60);
            assert Arrays.stream(base).anyMatch(pixel -> (pixel >>> 24) > 0);
            assert Arrays.equals(base, west.getRGB(55, 130, 60, 14, null, 0, 60)) : "Machine-gun base moved";
        }
        return rounds;
    }

    private static BufferedImage render(java.util.function.Consumer<Graphics2D> draw) {
        var image = new BufferedImage(170, 170, BufferedImage.TYPE_INT_ARGB);
        var g = image.createGraphics();
        try {
            draw.accept(g);
            return image;
        } finally {
            g.dispose();
        }
    }

    private static int hash(BufferedImage image) {
        return Arrays.hashCode(image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth()));
    }
}
