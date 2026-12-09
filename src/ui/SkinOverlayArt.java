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

    // --- CHRISTMAS (Default uniforms + snow-frosted gun barrels/towers + mini Christmas tree & cute Snowman beside each tower) ---
    private static void drawChristmasTower(Graphics2D g, TowerType type, int x, int y, double time) {
        // 1. Charming decorated miniature Christmas Tree standing on the right side
        drawTowerChristmasTree(g, x + 26, y + 8, time);
        // 2. Cute cartoon Snowman with scarf & top hat standing on the left side
        drawTowerSnowman(g, x - 26, y + 9, time);
        if (type == TowerType.RADAR) {
            drawStar(g, x, y - 40, 8, 3.5, new Color(255, 234, 92));
        }
    }

    private static void drawTowerSnowman(Graphics2D g, int x, int y, double time) {
        double bob = Math.sin(time * 2.8 + x * 0.09) * 0.8;
        int by = (int) Math.round(y + bob);
        // Soft ground shadow
        g.setColor(new Color(18, 28, 36, 110));
        g.fillOval(x - 10, y - 2, 20, 7);
        // Little twig arms
        g.setColor(new Color(92, 54, 28));
        g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawLine(x - 6, by - 9, x - 13, by - 13);
        g.drawLine(x + 6, by - 9, x + 13, by - 13);
        // Lower snowball body (cartoon outline + snowy gradient)
        g.setColor(new Color(38, 52, 68));
        g.fillOval(x - 8, by - 13, 16, 14);
        g.setPaint(new GradientPaint(x - 4, by - 12, new Color(252, 254, 255), x + 4, by, new Color(204, 228, 246)));
        g.fillOval(x - 7, by - 12, 14, 12);
        // Upper snowball head
        g.setColor(new Color(38, 52, 68));
        g.fillOval(x - 6, by - 22, 12, 11);
        g.setPaint(new GradientPaint(x - 3, by - 21, new Color(254, 255, 255), x + 3, by - 12, new Color(214, 236, 250)));
        g.fillOval(x - 5, by - 21, 10, 9);
        // Cozy red scarf with gently fluttering tail
        int sway = (int) Math.round(Math.sin(time * 3.6 + x * 0.1) * 1.5);
        g.setColor(new Color(224, 38, 42));
        g.fillRoundRect(x - 5, by - 13, 10, 3, 2, 2);
        g.fillPolygon(new int[]{x + 2, x + 5, x + 7 + sway, x + 4 + sway},
            new int[]{by - 11, by - 11, by - 5, by - 5}, 4);
        g.setColor(new Color(255, 232, 118));
        g.fillRect(x - 3, by - 13, 2, 3);
        g.fillRect(x + 1, by - 13, 2, 3);
        // Coal eyes, buttons & carrot nose
        g.setColor(new Color(28, 30, 36));
        g.fillOval(x - 3, by - 19, 2, 2);
        g.fillOval(x + 1, by - 19, 2, 2);
        g.fillOval(x - 1, by - 9, 2, 2);
        g.fillOval(x - 1, by - 5, 2, 2);
        g.setColor(new Color(255, 134, 24));
        g.fillPolygon(new int[]{x, x, x + 5}, new int[]{by - 17, by - 15, by - 16}, 3);
        // Cute mini black top hat with crimson band
        g.setColor(new Color(32, 34, 42));
        g.fillRoundRect(x - 6, by - 23, 12, 3, 2, 2);
        g.fillRoundRect(x - 4, by - 29, 8, 7, 2, 2);
        g.setColor(new Color(224, 38, 42));
        g.fillRect(x - 4, by - 24, 8, 2);
    }

    /** Optional overhead icon for ally defender soldiers (Christmas outfit is painted directly onto the sprite in SkinTint). */
    public static void drawDefenderSkin(Graphics2D graphics, SkinTheme theme, int x, int y, double time) {
        if (theme != SkinTheme.HALLOWEEN) return;
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        drawPumpkin(g, x, y - 24, 5);
        g.dispose();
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

    /**
     * Vibrant neon-style glow rendered ABOVE the night darkness overlay for Christmas trees & Halloween pumpkins!
     * Smoothly scales with night intensity {@code power} (0..1).
     */
    public static void drawTowerNightNeon(Graphics2D graphics, SkinTheme theme, TowerType type,
            int x, int y, double time, float power) {
        if ((theme != SkinTheme.CHRISTMAS && theme != SkinTheme.HALLOWEEN) || power <= 0.02f) return;
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        float p = Math.max(0f, Math.min(1f, power));

        if (theme == SkinTheme.CHRISTMAS) {
            int tx = x + 26, ty = y + 8;
            float pulse = (float) (0.86 + 0.14 * Math.sin(time * 4.5 + x * 0.07));
            float glow = p * pulse;

            // 1. Wide ambient neon emerald-cyan bloom around the Christmas tree
            g.setPaint(new RadialGradientPaint(tx, ty - 14, 34f,
                new float[]{0f, 0.45f, 1f},
                new Color[]{
                    new Color(64, 255, 168, (int) (135 * glow)),
                    new Color(28, 224, 152, (int) (68 * glow)),
                    new Color(16, 180, 120, 0)
                }));
            g.fillOval(tx - 34, ty - 48, 68, 68);

            // 2. Crisp neon tube outline tracing each of the 3 pine tiers (outer bloom + bright core)
            for (int tier = 0; tier < 3; tier++) {
                int tw = 12 - tier * 3;
                int baseY = ty - 3 - tier * 7;
                int topY = baseY - 11;
                int[] xs = {tx - tw, tx + tw, tx};
                int[] ys = {baseY, baseY, topY};
                g.setStroke(new BasicStroke(3.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.setColor(new Color(44, 255, 148, (int) (115 * glow)));
                g.drawPolygon(xs, ys, 3);
                g.setStroke(new BasicStroke(1.35f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.setColor(new Color(196, 255, 224, (int) (235 * glow)));
                g.drawPolygon(xs, ys, 3);
            }

            // 3. Blazing twinkling neon fairy bulbs (each with its own radial halo)
            Color[] neonBulbs = {
                new Color(255, 52, 118),
                new Color(52, 236, 255),
                new Color(255, 232, 62),
                new Color(188, 92, 255),
                new Color(82, 255, 126)
            };
            int[][] pos = {{-5, -6}, {4, -7}, {-3, -13}, {3, -14}, {0, -19}};
            for (int i = 0; i < pos.length; i++) {
                float blink = (float) (0.55 + 0.45 * Math.sin(time * 6.5 + i * 1.45 + x * 0.1));
                float a = p * blink;
                Color c = neonBulbs[i % neonBulbs.length];
                int bx = tx + pos[i][0], by = ty + pos[i][1];
                g.setPaint(new RadialGradientPaint(bx, by, 7.5f, new float[]{0f, 1f},
                    new Color[]{new Color(c.getRed(), c.getGreen(), c.getBlue(), (int) (200 * a)),
                        new Color(c.getRed(), c.getGreen(), c.getBlue(), 0)}));
                g.fillOval(bx - 8, by - 8, 16, 16);
                g.setColor(new Color(255, 255, 255, (int) (245 * a)));
                g.fillOval(bx - 1, by - 1, 3, 3);
            }

            // 4. Radiant neon golden star on top of the tree
            int sy = ty - 30;
            g.setPaint(new RadialGradientPaint(tx, sy, 15f, new float[]{0f, 0.5f, 1f},
                new Color[]{new Color(255, 252, 168, (int) (225 * glow)),
                    new Color(255, 208, 42, (int) (125 * glow)),
                    new Color(255, 180, 20, 0)}));
            g.fillOval(tx - 15, sy - 15, 30, 30);
            drawStar(g, tx, sy, 6.0, 2.5, new Color(255, 252, 196, (int) (250 * p)));
            // 5. Soft frosty neon cyan aura around the companion Snowman on the left
            int sx = x - 26, smy = y - 4;
            g.setPaint(new RadialGradientPaint(sx, smy, 24f, new float[]{0f, 0.5f, 1f},
                new Color[]{new Color(148, 240, 255, (int) (120 * glow)),
                    new Color(88, 210, 255, (int) (55 * glow)),
                    new Color(64, 180, 255, 0)}));
            g.fillOval(sx - 24, smy - 24, 48, 48);
            if (type == TowerType.RADAR) {
                g.setPaint(new RadialGradientPaint(x, y - 40, 16f, new float[]{0f, 1f},
                    new Color[]{new Color(255, 238, 96, (int) (190 * glow)), new Color(255, 210, 40, 0)}));
                g.fillOval(x - 16, y - 56, 32, 32);
            }
        } else {
            // HALLOWEEN: blazing neon orange jack-o'-lantern pumpkins + electric purple rune ring!
            float flicker = (float) (0.84 + 0.16 * Math.sin(time * 7.2 + x * 0.11));
            float glow = p * flicker;

            // Electric neon purple magic ring glowing in the dark
            g.setStroke(new BasicStroke(4.2f));
            g.setColor(new Color(172, 62, 255, (int) (95 * glow)));
            g.drawOval(x - 26, y - 8, 52, 24);
            g.setStroke(new BasicStroke(1.4f));
            g.setColor(new Color(224, 152, 255, (int) (215 * glow)));
            g.drawOval(x - 26, y - 8, 52, 24);

            // Glowing neon pumpkins on both sides of the tower
            drawNeonPumpkinGlow(g, x + 19, y + 6, 8, glow);
            drawNeonPumpkinGlow(g, x - 18, y + 5, 6, glow);
            // Spooky-cute spectral neon glow on the floating ghost beside the tower
            int gx = x - 26 + (int) Math.round(Math.sin(time * 1.9 + x * 0.08) * 3.0);
            int gy = y - 16 + (int) Math.round(Math.sin(time * 3.2 + x * 0.13) * 4.0);
            g.setPaint(new RadialGradientPaint(gx, gy, 20f, new float[]{0f, 0.5f, 1f},
                new Color[]{new Color(196, 246, 255, (int) (145 * glow)),
                    new Color(148, 120, 255, (int) (75 * glow)),
                    new Color(120, 68, 255, 0)}));
            g.fillOval(gx - 20, gy - 20, 40, 40);
            drawFloatingGhost(g, gx, gy, time, x * 0.13, 0.72f * p);
        }
        g.dispose();
    }

    private static void drawNeonPumpkinGlow(Graphics2D g, int x, int y, int r, float glow) {
        // Wide neon orange-amber aura casting light onto the dark battlefield
        float haloR = r * 3.4f;
        g.setPaint(new RadialGradientPaint(x, y, haloR,
            new float[]{0f, 0.42f, 1f},
            new Color[]{
                new Color(255, 176, 36, (int) (185 * glow)),
                new Color(255, 96, 18, (int) (95 * glow)),
                new Color(255, 64, 0, 0)
            }));
        g.fillOval((int) (x - haloR), (int) (y - haloR), (int) (haloR * 2), (int) (haloR * 2));

        // Crisp neon-orange glowing pumpkin rim (double stroke: bloom + hot core)
        g.setStroke(new BasicStroke(3.2f));
        g.setColor(new Color(255, 118, 16, (int) (145 * glow)));
        g.drawOval(x - r, y - r + 1, r * 2, r * 2 - 2);
        g.setStroke(new BasicStroke(1.25f));
        g.setColor(new Color(255, 224, 112, (int) (240 * glow)));
        g.drawOval(x - r, y - r + 1, r * 2, r * 2 - 2);

        // Blazing neon yellow-white eyes & grin shining brightly in the night
        g.setColor(new Color(255, 252, 184, (int) (255 * Math.min(1f, glow * 1.1f))));
        g.fillOval(x - r / 2, y - 2, 3, 3);
        g.fillOval(x + r / 2 - 3, y - 2, 3, 3);
        g.fillRoundRect(x - r / 2, y + 2, r, 3, 2, 2);
        // Neon green glowing stem tip
        g.setColor(new Color(120, 255, 110, (int) (220 * glow)));
        g.fillRect(x - 1, y - r - 2, 2, 4);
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
        // Glowing jack-o'-lantern pumpkins on both sides
        drawPumpkin(g, x + 19, y + 6, 8);
        drawPumpkin(g, x - 18, y + 5, 6);
        // Cute floating cartoon ghost hovering beside every tower emplacement
        int gx = x - 26 + (int) Math.round(Math.sin(time * 1.9 + x * 0.08) * 3.0);
        int gy = y - 16 + (int) Math.round(Math.sin(time * 3.2 + x * 0.13) * 4.0);
        drawFloatingGhost(g, gx, gy, time, x * 0.13, 1.0f);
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

    private static void drawFloatingGhost(Graphics2D g, int x, int y, double time, double phase, float alphaScale) {
        Graphics2D gh = (Graphics2D) g.create();
        gh.translate(x, y);
        gh.rotate(Math.sin(time * 2.4 + phase) * 0.08);
        if (alphaScale < 0.99f) {
            gh.setComposite(AlphaComposite.SrcOver.derive(Math.max(0f, Math.min(1f, alphaScale))));
        }
        // Soft ethereal aura
        gh.setPaint(new RadialGradientPaint(0, 0, 14f, new float[]{0f, 1f},
            new Color[]{new Color(216, 240, 255, 115), new Color(166, 128, 255, 0)}));
        gh.fillOval(-14, -14, 28, 28);
        // Waving cartoon ghost silhouette (rounded dome + 3 softly fluttering bottom scallops)
        double w1 = Math.sin(time * 5.2 + phase) * 1.6;
        double w2 = Math.cos(time * 5.2 + phase) * 1.6;
        Path2D.Double body = new Path2D.Double();
        body.moveTo(-7, 6 + w1);
        body.lineTo(-7, -3);
        body.curveTo(-7, -11, 7, -11, 7, -3);
        body.lineTo(7, 6 - w1);
        body.curveTo(5, 9 + w2, 3, 5, 2, 7 + w2);
        body.curveTo(0, 10 - w1, -2, 5, -3, 7 - w2);
        body.curveTo(-5, 9 + w1, -6, 7, -7, 6 + w1);
        body.closePath();
        gh.setPaint(new GradientPaint(0, -10, new Color(252, 254, 255, 232), 0, 9, new Color(196, 220, 255, 200)));
        gh.fill(body);
        gh.setColor(new Color(82, 56, 128, 210));
        gh.setStroke(new BasicStroke(1.3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        gh.draw(body);
        // Little raised stubby ghost arms
        gh.setColor(new Color(244, 248, 255, 220));
        gh.fillOval(-9, -2, 4, 3);
        gh.fillOval(5, -2, 4, 3);
        // Expressive spooky-cute eyes & tiny 'o' mouth
        gh.setColor(new Color(34, 20, 56));
        gh.fillOval(-4, -5, 3, 4);
        gh.fillOval(1, -5, 3, 4);
        gh.fillOval(-1, 0, 2, 3);
        // Tiny eye sparkles
        gh.setColor(Color.WHITE);
        gh.fillOval(-3, -4, 1, 1);
        gh.fillOval(2, -4, 1, 1);
        gh.dispose();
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
