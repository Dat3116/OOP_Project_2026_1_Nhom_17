package ui;

import entities.EnemyType;
import entities.TowerType;
import game.SkinTheme;
import java.awt.*;
import java.awt.geom.Path2D;

/** Pure Java 2D seasonal skin decorations for both ally towers and enemy units. */
public final class SkinOverlayArt {
    private SkinOverlayArt() {}

    public static void drawTowerSkin(Graphics2D graphics, SkinTheme theme, TowerType type, int x, int y, double time) {
        if (theme == null || theme == SkinTheme.DEFAULT) return;
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        switch (theme) {
            case CHRISTMAS -> drawChristmasTower(g, type, x, y, time);
            case HALLOWEEN -> drawHalloweenTower(g, type, x, y, time);
            case TET -> drawTetTower(g, type, x, y, time);
            case WINTER -> drawWinterTower(g, type, x, y, time);
            default -> {}
        }
        g.dispose();
    }

    public static void drawEnemySkin(Graphics2D graphics, SkinTheme theme, EnemyType type, int x, int y, double time) {
        if (theme == null || theme == SkinTheme.DEFAULT) return;
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        switch (theme) {
            case CHRISTMAS -> drawChristmasEnemy(g, type, x, y, time);
            case HALLOWEEN -> drawHalloweenEnemy(g, type, x, y, time);
            case TET -> drawTetEnemy(g, type, x, y, time);
            case WINTER -> drawWinterEnemy(g, type, x, y, time);
            default -> {}
        }
        g.dispose();
    }

    public static void drawThemeAtmosphere(Graphics2D graphics, SkinTheme theme, double time) {
        if (theme == null || theme == SkinTheme.DEFAULT) return;
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        switch (theme) {
            case CHRISTMAS, WINTER -> {
                int count = theme == SkinTheme.WINTER ? 62 : 42;
                for (int i = 0; i < count; i++) {
                    double seed = i * 47.3;
                    double sx = (seed * 29 + time * (22 + (i % 4) * 8) + Math.sin(time * 1.4 + i) * 18) % 1280;
                    double sy = (seed * 17 + time * (38 + (i % 5) * 11)) % 720;
                    int r = 2 + (i % 3);
                    g.setColor(theme == SkinTheme.WINTER ? new Color(230, 246, 255, 175) : new Color(255, 255, 255, 165));
                    g.fillOval((int) sx, (int) sy, r, r);
                }
            }
            case TET -> {
                // Drifting pink hoa đào & yellow hoa mai petals
                for (int i = 0; i < 34; i++) {
                    double seed = i * 53.1;
                    double px = (seed * 31 + time * (26 + (i % 4) * 7) + Math.sin(time * 2.1 + i) * 24) % 1280;
                    double py = (seed * 19 + time * (32 + (i % 4) * 8)) % 720;
                    Graphics2D p = (Graphics2D) g.create();
                    p.translate(px, py);
                    p.rotate(time * 2.2 + i);
                    p.setColor(i % 2 == 0 ? new Color(255, 148, 178, 190) : new Color(255, 218, 68, 195));
                    p.fillOval(-3, -2, 6, 4);
                    p.dispose();
                }
            }
            case HALLOWEEN -> {
                // Eerie floating purple & pumpkin-orange wisps
                for (int i = 0; i < 24; i++) {
                    double seed = i * 61.7;
                    double wx = (seed * 23 + Math.sin(time * 0.9 + i) * 42) % 1280;
                    if (wx < 0) wx += 1280;
                    double wy = 720 - ((seed * 13 + time * (18 + (i % 3) * 6)) % 720);
                    float pulse = (float) (0.45 + 0.45 * Math.sin(time * 3.5 + i));
                    g.setColor(i % 2 == 0
                        ? new Color(255, 142, 36, (int) (170 * pulse))
                        : new Color(184, 98, 255, (int) (165 * pulse)));
                    g.fillOval((int) wx - 3, (int) wy - 3, 6, 6);
                }
            }
            default -> {}
        }
        g.dispose();
    }

    // --- CHRISTMAS (Tailored Santa coat + Santa hat on gunners & mini decorated Christmas tree beside each tower) ---
    private static void drawChristmasTower(Graphics2D g, TowerType type, int x, int y, double time) {
        // 1. Charming decorated miniature Christmas Tree standing right beside the tower/artillery!
        int tx = x + 26, ty = y + 8;
        drawTowerChristmasTree(g, tx, ty, time);

        // 2. Crisp Santa coat trim & Santa Hat on the gunner/operator
        switch (type) {
            case MACHINE_GUN -> {
                drawSantaCoatAccent(g, x - 4, y - 24);
                drawSantaHat(g, x - 4, y - 34, 0.92);
            }
            case MORTAR_82 -> {
                drawSantaCoatAccent(g, x + 7, y - 24);
                drawSantaHat(g, x + 7, y - 34, 0.90);
            }
            case ARTILLERY_105 -> {
                drawSantaCoatAccent(g, x - 7, y - 26);
                drawSantaHat(g, x - 7, y - 36, 0.92);
            }
            case RADAR -> drawStar(g, x, y - 40, 8, 3.5, new Color(255, 234, 92));
        }
    }

    /** Tailored Santa coat & hat overlay for ally defender soldiers when Christmas skin is equipped. */
    public static void drawDefenderSkin(Graphics2D graphics, SkinTheme theme, int x, int y, double time) {
        if (theme == null || theme == SkinTheme.DEFAULT) return;
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        if (theme == SkinTheme.CHRISTMAS) {
            drawSantaCoatAccent(g, x, y - 16);
            drawSantaHat(g, x, y - 27, 0.78);
        } else if (theme == SkinTheme.HALLOWEEN) {
            drawPumpkin(g, x, y - 24, 5);
        }
        g.dispose();
    }

    private static void drawSantaCoatAccent(Graphics2D g, int x, int y) {
        // Rich crimson velvet Santa coat torso
        g.setColor(new Color(44, 14, 12));
        g.fillRoundRect(x - 7, y - 6, 14, 13, 5, 5);
        g.setPaint(new GradientPaint(x, y - 5, new Color(224, 38, 38), x, y + 6, new Color(168, 22, 24)));
        g.fillRoundRect(x - 6, y - 5, 12, 11, 4, 4);
        // Fluffy white fur vertical trim & bottom hem
        g.setColor(new Color(248, 250, 255));
        g.fillRoundRect(x - 1, y - 5, 3, 10, 2, 2);
        g.fillRoundRect(x - 6, y + 4, 12, 3, 2, 2);
        // Black belt with shiny golden buckle
        g.setColor(new Color(28, 24, 22));
        g.fillRect(x - 6, y + 1, 12, 2);
        g.setColor(new Color(255, 224, 78));
        g.fillRect(x - 2, y, 4, 4);
    }

    private static void drawTowerChristmasTree(Graphics2D g, int x, int y, double time) {
        // Soft ground shadow
        g.setColor(new Color(18, 24, 16, 115));
        g.fillOval(x - 12, y - 2, 24, 8);
        // Wooden trunk
        g.setColor(new Color(98, 56, 26));
        g.fillRect(x - 2, y - 4, 4, 6);
        // 3 layered cartoon pine tiers with crisp outline & snow-dusted tips
        for (int tier = 0; tier < 3; tier++) {
            int tw = 12 - tier * 3;
            int baseY = y - 3 - tier * 7;
            int topY = baseY - 11;
            g.setColor(new Color(20, 48, 24));
            g.fillPolygon(new int[]{x - tw - 1, x + tw + 1, x}, new int[]{baseY + 1, baseY + 1, topY - 1}, 3);
            g.setColor(tier == 0 ? new Color(28, 104, 46) : (tier == 1 ? new Color(36, 124, 54) : new Color(46, 142, 64)));
            g.fillPolygon(new int[]{x - tw, x + tw, x}, new int[]{baseY, baseY, topY}, 3);
            // Soft snow dusting on top of each tier
            g.setColor(new Color(240, 248, 255, 195));
            g.fillPolygon(new int[]{x - tw / 2, x + tw / 2, x}, new int[]{topY + 4, topY + 4, topY}, 3);
        }
        // Twinkling colorful fairy ornaments
        Color[] bulbs = {new Color(255, 62, 54), new Color(255, 228, 76), new Color(88, 214, 255), new Color(255, 146, 212)};
        int[][] pos = {{-5, -6}, {4, -7}, {-3, -13}, {3, -14}, {0, -19}};
        for (int i = 0; i < pos.length; i++) {
            boolean lit = ((int) (time * 4.2) + i) % 2 == 0;
            Color c = bulbs[i % bulbs.length];
            g.setColor(lit ? c : c.darker());
            g.fillOval(x + pos[i][0] - 2, y + pos[i][1] - 2, 4, 4);
        }
        // Shining golden star on top
        drawStar(g, x, y - 30, 5.5, 2.3, new Color(255, 236, 92));
    }

    private static void drawChristmasEnemy(Graphics2D g, EnemyType type, int x, int y, double time) {
        if (type.isInfantry()) {
            drawSantaHat(g, x, y - 29, 0.72);
        } else if (type == EnemyType.AIRCRAFT) {
            g.setColor(new Color(224, 38, 34, 195));
            g.fillOval(x - 6, y - 10, 12, 6);
            drawStar(g, x, y - 14, 6, 2.5, new Color(255, 228, 92));
        } else {
            // Gift box & antlers on Tank / Jeep
            int ty = type == EnemyType.TANK ? y - 34 : y - 28;
            g.setColor(new Color(214, 38, 36));
            g.fillRect(x - 6, ty, 12, 10);
            g.setColor(new Color(255, 224, 86));
            g.fillRect(x - 1, ty, 3, 10);
            g.fillRect(x - 6, ty + 4, 12, 2);
            drawSantaHat(g, x + 8, ty + 2, 0.75);
        }
    }

    // --- HALLOWEEN (Glowing pumpkins + circling flock of flapping bats around every tower!) ---
    private static void drawHalloweenTower(Graphics2D g, TowerType type, int x, int y, double time) {
        double glow = 0.7 + 0.3 * Math.sin(time * 6.0 + x);
        // Spooky purple rune ring
        g.setColor(new Color(156, 68, 236, (int) (130 * glow)));
        g.setStroke(new BasicStroke(2.0f));
        g.drawOval(x - 26, y - 8, 52, 24);
        // Glowing jack-o'-lantern pumpkin at right front
        drawPumpkin(g, x + 19, y + 6, 8);
        if (type == TowerType.MORTAR_82) {
            g.setColor(new Color(104, 255, 118, (int) (175 * glow)));
            g.fillOval(x - 6, y - 20, 12, 12);
        } else {
            drawPumpkin(g, x - 18, y + 5, 6);
        }
        // Lively flock of 4 smooth-flapping Halloween bats orbiting around the tower!
        for (int i = 0; i < 4; i++) {
            double orbit = time * (2.1 + (i % 2) * 0.45) + i * (Math.PI / 2.0) + x * 0.03;
            double rx = 28 + (i % 2) * 8;
            double ry = 13 + (i % 2) * 4;
            int bx = x + (int) Math.round(Math.cos(orbit) * rx);
            int by = y - 26 - (i % 2) * 8 + (int) Math.round(Math.sin(orbit) * ry)
                + (int) Math.round(Math.sin(time * 7.5 + i * 1.9) * 3.0);
            drawFlappingBat(g, bx, by, 0.72 + (i % 2) * 0.14, time * 12.0 + i * 2.1);
        }
    }

    private static void drawFlappingBat(Graphics2D g, int x, int y, double sc, double flapPhase) {
        int w = (int) Math.round(12 * sc);
        int flap = (int) Math.round(Math.sin(flapPhase) * 5.0 * sc);
        g.setColor(new Color(32, 16, 46, 235));
        g.fillPolygon(
            new int[]{x, x - w, x - w / 2, x, x + w / 2, x + w},
            new int[]{y - 2, y - 3 + flap, y + 3, y + 2, y + 3, y - 3 + flap}, 6);
        g.setColor(new Color(162, 74, 236, 170));
        g.setStroke(new BasicStroke(0.9f));
        g.drawPolygon(
            new int[]{x, x - w, x - w / 2, x, x + w / 2, x + w},
            new int[]{y - 2, y - 3 + flap, y + 3, y + 2, y + 3, y - 3 + flap}, 6);
        g.setColor(new Color(255, 166, 42));
        g.fillOval(x - 3, y - 2, 2, 2);
        g.fillOval(x + 1, y - 2, 2, 2);
    }

    private static void drawHalloweenEnemy(Graphics2D g, EnemyType type, int x, int y, double time) {
        if (type.isInfantry()) {
            drawPumpkin(g, x, y - 24, 6);
        } else if (type == EnemyType.AIRCRAFT) {
            drawBat(g, x, y - 10, 1.2);
        } else {
            int ty = type == EnemyType.TANK ? y - 30 : y - 25;
            g.setColor(new Color(148, 58, 228, 130));
            g.fillOval(x - 18, ty - 4, 36, 18);
            drawPumpkin(g, x, ty + 2, 7);
        }
    }

    // --- TET NGUYEN DAN ---
    private static void drawTetTower(Graphics2D g, TowerType type, int x, int y, double time) {
        // Hanging red lucky lanterns on both sides
        int sway = (int) Math.round(Math.sin(time * 3.2 + x * 0.1) * 2);
        drawLantern(g, x - 20 + sway, y - 10);
        drawLantern(g, x + 20 + sway, y - 10);
        // Pink hoa đào & yellow hoa mai blossoms around base
        Color[] blossoms = {new Color(255, 142, 174), new Color(255, 222, 64)};
        for (int i = 0; i < 5; i++) {
            double a = Math.toRadians(205 + i * 32);
            int bx = x + (int) Math.round(Math.cos(a) * 23);
            int by = y + 6 - (int) Math.round(Math.sin(a) * 10);
            g.setColor(blossoms[i % 2]);
            g.fillOval(bx - 3, by - 3, 6, 6);
            g.setColor(new Color(255, 248, 190));
            g.fillOval(bx - 1, by - 1, 2, 2);
        }
        if (type == TowerType.RADAR) {
            drawStar(g, x, y - 38, 9, 4, new Color(255, 220, 62));
        }
    }

    private static void drawTetEnemy(Graphics2D g, EnemyType type, int x, int y, double time) {
        if (type.isInfantry()) {
            // Festive red-gold helmet crest
            g.setColor(new Color(214, 34, 30));
            g.fillArc(x - 5, y - 30, 10, 8, 0, 180);
            g.setColor(new Color(255, 220, 76));
            g.fillOval(x - 2, y - 31, 4, 4);
        } else if (type == EnemyType.AIRCRAFT) {
            g.setColor(new Color(224, 36, 32, 180));
            g.drawOval(x - 14, y - 14, 28, 14);
            drawStar(g, x, y - 10, 6, 2.5, new Color(255, 224, 78));
        } else {
            // Red-gold lacquer band & lantern crest on Tank/Jeep
            int ty = type == EnemyType.TANK ? y - 32 : y - 26;
            g.setColor(new Color(214, 34, 30, 220));
            g.fillRoundRect(x - 10, ty, 20, 8, 4, 4);
            g.setColor(new Color(255, 220, 74));
            g.setStroke(new BasicStroke(1.4f));
            g.drawRoundRect(x - 10, ty, 20, 8, 4, 4);
            drawStar(g, x, ty + 4, 4.5, 2, new Color(255, 232, 92));
        }
    }

    // --- WINTER (refined: silhouette snow-camo is baked cleanly in SkinTint, only subtle atmospheric glows here) ---
    private static void drawWinterTower(Graphics2D g, TowerType type, int x, int y, double time) {
        // Soft ground frost aura blending the tower base into the snow without rough shapes
        g.setPaint(new RadialGradientPaint(x, y + 4, 28,
            new float[]{0f, 0.7f, 1f},
            new Color[]{new Color(224, 244, 255, 62), new Color(176, 224, 255, 28), new Color(176, 224, 255, 0)}));
        g.fillOval(x - 28, y - 10, 56, 28);
        if (type == TowerType.RADAR) {
            // Subtle crystalline cyan pulse on the icy radar dish
            float pulse = (float) (0.72 + 0.28 * Math.sin(time * 3.8 + x));
            g.setPaint(new RadialGradientPaint(x, y - 30, 18,
                new float[]{0f, 1f},
                new Color[]{new Color(176, 242, 255, (int) (105 * pulse)), new Color(120, 210, 255, 0)}));
            g.fillOval(x - 18, y - 48, 36, 36);
        }
    }

    private static void drawWinterEnemy(Graphics2D g, EnemyType type, int x, int y, double time) {
        // Silhouette-accurate white snow-camo & top frost rim are rendered cleanly pixel-by-pixel in SkinTint.
        // Only add a subtle crisp icy contrail glint for the frost-camo bomber.
        if (type == EnemyType.AIRCRAFT) {
            g.setColor(new Color(220, 244, 255, 115));
            g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.drawLine(x - 24, y - 4, x - 34, y - 2);
            g.drawLine(x + 24, y - 4, x + 34, y - 2);
        }
    }

    // --- Shared mini-icon helpers ---
    private static void drawSantaHat(Graphics2D g, int x, int y, double sc) {
        int w = (int) Math.round(12 * sc), h = (int) Math.round(11 * sc);
        g.setColor(new Color(214, 32, 32));
        g.fillPolygon(new int[]{x - w / 2, x + w / 2, x + 2}, new int[]{y, y, y - h}, 3);
        g.setColor(Color.WHITE);
        g.fillRoundRect(x - w / 2 - 1, y - 2, w + 2, (int) Math.max(3, 4 * sc), 3, 3);
        g.fillOval(x, y - h - 2, (int) Math.max(3, 4 * sc), (int) Math.max(3, 4 * sc));
    }

    private static void drawPumpkin(Graphics2D g, int x, int y, int r) {
        g.setColor(new Color(242, 124, 22));
        g.fillOval(x - r, y - r + 1, r * 2, r * 2 - 2);
        g.setColor(new Color(74, 128, 42));
        g.fillRect(x - 1, y - r - 2, 2, 4);
        g.setColor(new Color(255, 236, 98));
        g.fillOval(x - r / 2, y - 2, 3, 3);
        g.fillOval(x + r / 2 - 3, y - 2, 3, 3);
        g.fillRect(x - r / 2, y + 2, r, 2);
    }

    private static void drawBat(Graphics2D g, int x, int y, double sc) {
        int w = (int) Math.round(13 * sc), h = (int) Math.round(6 * sc);
        g.setColor(new Color(34, 18, 46, 235));
        g.fillPolygon(
            new int[]{x, x - w, x - w / 2, x, x + w / 2, x + w},
            new int[]{y - 2, y - h, y + h / 2, y + 2, y + h / 2, y - h}, 6);
        g.setColor(new Color(255, 146, 36));
        g.fillOval(x - 3, y - 2, 2, 2);
        g.fillOval(x + 1, y - 2, 2, 2);
    }

    private static void drawLantern(Graphics2D g, int x, int y) {
        g.setColor(new Color(216, 28, 24));
        g.fillOval(x - 4, y - 5, 8, 10);
        g.setColor(new Color(255, 222, 82));
        g.fillRect(x - 2, y - 6, 4, 2);
        g.fillRect(x - 2, y + 5, 4, 2);
        g.drawLine(x, y + 7, x, y + 10);
    }

    private static void drawStar(Graphics2D g, double cx, double cy, double outer, double inner, Color color) {
        Path2D.Double star = new Path2D.Double();
        for (int k = 0; k < 10; k++) {
            double a = -Math.PI / 2 + k * Math.PI / 5;
            double r = k % 2 == 0 ? outer : inner;
            double sx = cx + Math.cos(a) * r, sy = cy + Math.sin(a) * r;
            if (k == 0) star.moveTo(sx, sy); else star.lineTo(sx, sy);
        }
        star.closePath();
        g.setColor(color);
        g.fill(star);
    }

    /**
     * Smooth, vibrant 60 FPS themed projectiles for Christmas & Halloween ally weapon skins.
     * Returns true if a themed projectile was drawn (overriding the default projectile).
     */
    public static boolean drawThemedProjectile(Graphics2D graphics, SkinTheme theme, TowerType type,
            double x, double y, double heading, double time) {
        if (theme != SkinTheme.CHRISTMAS && theme != SkinTheme.HALLOWEEN) return false;
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.translate(x, y);

        if (theme == SkinTheme.CHRISTMAS) {
            // Every shot is a cute flying Christmas Gift Box with ribbon, bow & twinkling snow-gold trail!
            int s = type == TowerType.ARTILLERY_105 ? 14 : (type == TowerType.MORTAR_82 ? 12 : 9);
            float haloR = s * 1.25f;
            g.setPaint(new RadialGradientPaint(0, 0, haloR, new float[]{0f, 1f},
                new Color[]{new Color(255, 236, 138, 145), new Color(255, 120, 80, 0)}));
            g.fillOval((int) -haloR, (int) -haloR, (int) (haloR * 2), (int) (haloR * 2));
            // Trailing snow-gold tail
            g.setColor(new Color(255, 248, 224, 165));
            g.setStroke(new BasicStroke(type.usesShell() ? 3.0f : 2.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.drawLine(0, 0, (int) (-Math.cos(heading) * (s + 6)), (int) (-Math.sin(heading) * (s + 6)));
            // Spinning wrapped Christmas gift box
            g.rotate(type.usesShell() ? time * 9.5 : heading);
            Color boxColor = type == TowerType.MORTAR_82 ? new Color(46, 168, 72)
                : (type == TowerType.RADAR ? new Color(56, 148, 224) : new Color(224, 46, 44));
            g.setColor(new Color(44, 20, 14));
            g.fillRoundRect(-s / 2 - 1, -s / 2 - 1, s + 2, s + 2, 4, 4);
            g.setColor(boxColor);
            g.fillRoundRect(-s / 2, -s / 2, s, s, 3, 3);
            // Golden ribbon cross & tiny bow on top
            g.setColor(new Color(255, 228, 88));
            int rw = Math.max(2, s / 4);
            g.fillRect(-rw / 2, -s / 2, rw, s);
            g.fillRect(-s / 2, -rw / 2, s, rw);
            g.fillOval(-3, -s / 2 - 2, 3, 3);
            g.fillOval(0, -s / 2 - 2, 3, 3);
        } else {
            // HALLOWEEN
            if (type.usesShell()) {
                // Spinning glowing Jack-o'-lantern Pumpkin Bomb with violet-orange flame tail
                g.setPaint(new RadialGradientPaint(0, 0, 18, new float[]{0f, 0.55f, 1f},
                    new Color[]{new Color(255, 162, 36, 175), new Color(164, 62, 242, 95), new Color(120, 32, 200, 0)}));
                g.fillOval(-18, -18, 36, 36);
                g.setColor(new Color(172, 74, 246, 185));
                g.setStroke(new BasicStroke(4.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.drawLine(0, 0, (int) (-Math.cos(heading) * 20), (int) (-Math.sin(heading) * 20));
                g.rotate(time * 8.0);
                int r = type == TowerType.ARTILLERY_105 ? 8 : 6;
                drawPumpkin(g, 0, 0, r);
            } else {
                // Spectral violet-green plasma bolt for Machine Gun / Radar
                g.rotate(heading);
                g.setPaint(new GradientPaint(-18, 0, new Color(148, 56, 232, 0), 6, 0, new Color(178, 92, 255, 235)));
                g.setStroke(new BasicStroke(4.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.drawLine(-18, 0, 6, 0);
                g.setColor(new Color(128, 255, 146, 240));
                g.fillOval(0, -3, 8, 6);
            }
        }

        g.dispose();
        return true;
    }

    /**
     * Smooth, vibrant 60 FPS themed explosion impacts for Christmas & Halloween ally weapon skins.
     * Returns true if a themed impact was drawn.
     */
    public static boolean drawThemedImpact(Graphics2D graphics, SkinTheme theme, TowerType type,
            double x, double y, double t) {
        if (theme != SkinTheme.CHRISTMAS && theme != SkinTheme.HALLOWEEN) return false;
        if (t < 0 || t >= 1.0) return true;
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.translate(x, y);
        double maxR = type == TowerType.ARTILLERY_105 ? 48 : (type == TowerType.MORTAR_82 ? 38 : 20);
        double ease = 1.0 - Math.pow(1.0 - t, 2.5);
        float alpha = (float) Math.max(0.0, 1.0 - t);

        if (theme == SkinTheme.CHRISTMAS) {
            // Festive crimson-gold & snow-white star burst
            float r = (float) Math.max(4, maxR * ease);
            g.setPaint(new RadialGradientPaint(0, 0, r, new float[]{0f, 0.55f, 1f},
                new Color[]{
                    new Color(255, 252, 212, (int) (220 * alpha)),
                    new Color(238, 66, 54, (int) (145 * alpha)),
                    new Color(180, 236, 255, 0)
                }));
            g.fillOval((int) -r, (int) -r, (int) (r * 2), (int) (r * 2));
            g.setStroke(new BasicStroke(2.4f * alpha + 0.6f));
            g.setColor(new Color(255, 234, 122, (int) (235 * alpha)));
            g.drawOval((int) -r, (int) -(r * 0.72), (int) (r * 2), (int) (r * 1.44));
            // Radiating golden stars & snow sparkles
            int rays = type.usesShell() ? 7 : 4;
            for (int i = 0; i < rays; i++) {
                double a = (Math.PI * 2 * i / rays) + t * 1.2;
                double d = maxR * (0.35 + ease * 0.85);
                double px = Math.cos(a) * d, py = Math.sin(a) * d * 0.75;
                if (i % 2 == 0) {
                    drawStar(g, px, py, 5.5 * alpha + 1.5, 2.4 * alpha + 0.6,
                        new Color(255, 236, 112, (int) (245 * alpha)));
                } else {
                    g.setColor(new Color(236, 248, 255, (int) (235 * alpha)));
                    g.fillOval((int) px - 3, (int) py - 3, 6, 6);
                }
            }
        } else {
            // HALLOWEEN: spooky violet-and-pumpkin-orange arcane shockwave + fleeing bats & ghost embers
            float r = (float) Math.max(4, maxR * ease);
            g.setPaint(new RadialGradientPaint(0, 0, r, new float[]{0f, 0.52f, 1f},
                new Color[]{
                    new Color(255, 168, 42, (int) (225 * alpha)),
                    new Color(148, 52, 232, (int) (165 * alpha)),
                    new Color(88, 24, 168, 0)
                }));
            g.fillOval((int) -r, (int) -r, (int) (r * 2), (int) (r * 2));
            g.setStroke(new BasicStroke(2.6f * alpha + 0.6f));
            g.setColor(new Color(188, 96, 255, (int) (230 * alpha)));
            g.drawOval((int) -r, (int) -(r * 0.72), (int) (r * 2), (int) (r * 1.44));
            int rays = type.usesShell() ? 6 : 4;
            for (int i = 0; i < rays; i++) {
                double a = (Math.PI * 2 * i / rays) - t * 1.1;
                double d = maxR * (0.35 + ease * 0.90);
                int px = (int) Math.round(Math.cos(a) * d), py = (int) Math.round(Math.sin(a) * d * 0.72);
                if (i % 2 == 0 && type.usesShell()) {
                    drawBat(g, px, py, 0.65 * alpha + 0.25);
                } else {
                    g.setColor(i % 2 == 0
                        ? new Color(128, 255, 146, (int) (235 * alpha))
                        : new Color(255, 144, 34, (int) (235 * alpha)));
                    g.fillOval(px - 3, py - 3, 6, 6);
                }
            }
        }

        g.dispose();
        return true;
    }
}
