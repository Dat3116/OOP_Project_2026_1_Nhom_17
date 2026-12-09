package ui;

import game.SkinTheme;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * High-contrast, luminance-preserving sprite palette grading with silhouette-aware top-surface snow dusting,
 * plus full-map seasonal terrain transformations (cached per theme for smooth 60 FPS).
 */
public final class SkinTint {
    private static final EnumMap<SkinTheme, WeakHashMap<BufferedImage, BufferedImage>> SPRITE_CACHE =
        new EnumMap<>(SkinTheme.class);
    private static final Map<String, BufferedImage> MAP_CACHE = new HashMap<>();

    static {
        for (SkinTheme t : SkinTheme.values()) SPRITE_CACHE.put(t, new WeakHashMap<>());
    }

    private SkinTint() {}

    public static BufferedImage tintSprite(BufferedImage src, SkinTheme theme) {
        return tintSprite(src, theme, "");
    }

    /**
     * Studio-grade luminance-preserving recoloring + silhouette-accurate frost dusting.
     * Preserves all dark ink outlines, shading depth, and micro-details without any rough overlays.
     */
    public static BufferedImage tintSprite(BufferedImage src, SkinTheme theme, String spriteId) {
        if (src == null || theme == null || theme == SkinTheme.DEFAULT) return src;
        WeakHashMap<BufferedImage, BufferedImage> cache = SPRITE_CACHE.get(theme);
        BufferedImage cached = cache.get(src);
        if (cached != null) return cached;

        int w = src.getWidth(), h = src.getHeight();
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB_PRE);
        int[] srcPx = src.getRGB(0, 0, w, h, null, 0, w);
        int[] dstPx = new int[srcPx.length];
        String id = spriteId == null ? "" : spriteId;
        boolean isDefender = id.startsWith("defender");
        boolean isMachineGun = id.startsWith("machine-gun");
        boolean isCrewArtillery = id.startsWith("mortar") || id.startsWith("artillery");

        // Precompute warm-soldier mask for crewed artillery/mortar so we can recolor ONLY the crewmen & their helmets,
        // leaving the cannon/mortar barrel and steel carriage completely natural!
        boolean[] warmCrewMask = null;
        if (theme == SkinTheme.CHRISTMAS && isCrewArtillery) {
            warmCrewMask = new boolean[srcPx.length];
            float[] tmp = new float[3];
            for (int i = 0; i < srcPx.length; i++) {
                int argb = srcPx[i];
                if (((argb >>> 24) & 255) < 40) continue;
                Color.RGBtoHSB((argb >> 16) & 255, (argb >> 8) & 255, argb & 255, tmp);
                float hd = tmp[0] * 360f;
                if (hd >= 25f && hd <= 40.5f && tmp[1] >= 0.34f && tmp[2] >= 0.24f && tmp[2] <= 0.62f) {
                    warmCrewMask[i] = true;
                }
            }
        }

        for (int y = 0; y < h; y++) {
            int row = y * w;
            for (int x = 0; x < w; x++) {
                int i = row + x;
                int argb = srcPx[i];
                int a = (argb >>> 24) & 255;
                if (a < 8) { dstPx[i] = argb; continue; }

                int r = (argb >> 16) & 255;
                int g = (argb >> 8) & 255;
                int b = argb & 255;
                double lum = (r * 0.299 + g * 0.587 + b * 0.114) / 255.0;
                double maxC = Math.max(r, Math.max(g, b)) / 255.0;
                double minC = Math.min(r, Math.min(g, b)) / 255.0;
                double sat = maxC > 0.001 ? (maxC - minC) / maxC : 0.0;

                // Keep crisp dark ink outlines & deep crevices razor sharp
                if (lum < 0.16) {
                    int nr = clamp((int) (r * 0.90));
                    int ng = clamp((int) (g * 0.94));
                    int nb = clamp((int) (b * (theme == SkinTheme.WINTER ? 1.12 : 1.0)));
                    dstPx[i] = (a << 24) | (nr << 16) | (ng << 8) | nb;
                    continue;
                }

                // Detect upward-facing top edges of the sprite silhouette for realistic snow dusting
                double topExposure = 0.0;
                if (theme == SkinTheme.WINTER || theme == SkinTheme.CHRISTMAS) {
                    int aUp1 = y > 0 ? ((srcPx[i - w] >>> 24) & 255) : 0;
                    int aUp2 = y > 1 ? ((srcPx[i - w * 2] >>> 24) & 255) : 0;
                    int aUp3 = y > 2 ? ((srcPx[i - w * 3] >>> 24) & 255) : 0;
                    if (aUp1 < 40) topExposure = 1.0;
                    else if (aUp2 < 40) topExposure = 0.72;
                    else if (aUp3 < 40) topExposure = 0.38;
                }

                // Smooth S-curve contrast preserving highlight/shadow modeling
                double cLum = Math.max(0.0, Math.min(1.0, (lum - 0.12) / 0.84));
                int nr = r, ng = g, nb = b;

                switch (theme) {
                    case WINTER -> {
                        // Crisp Winter Snow-Camo matching winter_skin_concept_sheet:
                        // Smooth snow-white lit surfaces, cool glacier steel-blue mid-shadows, dark slate joints
                        double camoNoise = 0.5 + 0.5 * Math.sin(x * 0.24 + y * 0.19) * Math.cos(x * 0.13 - y * 0.27);
                        boolean isSkinTone = (r > g + 18) && (g > b + 8) && lum > 0.35 && lum < 0.80 && sat > 0.22;
                        if (isSkinTone) {
                            // Keep faces/hands natural with cool winter lighting
                            nr = clamp((int) (r * 0.96));
                            ng = clamp((int) (g * 0.96));
                            nb = clamp((int) (b * 1.04 + 6));
                        } else {
                            // High-contrast snow-white & steel-blue winter camo preserving original shading
                            double camoShift = camoNoise > 0.62 ? -0.14 : 0.08;
                            double wLum = Math.max(0.18, Math.min(0.98, Math.pow(cLum, 0.78) + camoShift));
                            double blueTint = (1.0 - wLum) * 34.0 + (camoNoise > 0.62 ? 16.0 : 4.0);
                            nr = clamp((int) (wLum * 238 - blueTint * 0.45));
                            ng = clamp((int) (wLum * 244 - blueTint * 0.12));
                            nb = clamp((int) (wLum * 252 + blueTint * 0.35));
                        }
                        // Crisp snow frost settling naturally along top-facing edges
                        if (topExposure > 0.0 && lum > 0.20) {
                            double blend = topExposure * 0.78;
                            nr = clamp((int) (nr * (1.0 - blend) + 242 * blend));
                            ng = clamp((int) (ng * (1.0 - blend) + 249 * blend));
                            nb = clamp((int) (nb * (1.0 - blend) + 255 * blend));
                        }
                    }
                    case CHRISTMAS -> {
                        // Pixel-accurate Santa Claus outfit: ONLY soldiers & their helmets wear Santa red + white fur!
                        // Gun barrels, cannon steel, tripods, faces, and leather boots stay 100% clean & natural!
                        float[] hsb = Color.RGBtoHSB(r, g, b, null);
                        float hueDeg = hsb[0] * 360f;
                        float hSat = hsb[1];
                        float hBri = hsb[2];

                        boolean isSkinTone = (hueDeg >= 14f && hueDeg <= 35f) && (r > g + 18) && hBri > 0.40f && hSat > 0.16f && hSat < 0.62f;
                        boolean isSantaCloth = false;
                        boolean isSantaHatRim = false;

                        if (!isSkinTone) {
                            if (isDefender) {
                                // Pure soldier sprite: recolor all olive-green cap, jacket, sleeves, and pants
                                isSantaCloth = hueDeg >= 38f && hueDeg <= 86f && hSat >= 0.16f && hBri >= 0.20f && hBri <= 0.78f;
                                if (isSantaCloth && topExposure >= 0.38) isSantaHatRim = true;
                            } else if (isMachineGun) {
                                // Gunner's olive uniform & helmet have warmer/richer saturation than the cool gunmetal barrel & tan ammo box
                                isSantaCloth = hueDeg >= 41.0f && hueDeg <= 62f && hSat >= 0.45f && hBri >= 0.25f && hBri <= 0.72f;
                                if (isSantaCloth && topExposure >= 0.38) isSantaHatRim = true;
                            } else if (isCrewArtillery && warmCrewMask != null) {
                                // Crewmen's warm khaki uniforms (hue 27-40.5, non-specular) + their olive helmets directly above their bodies
                                boolean isCrewUniform = warmCrewMask[i];
                                boolean isCrewHelmet = false;
                                if (!isCrewUniform && hueDeg >= 44f && hueDeg <= 88f && hSat >= 0.26f && hBri >= 0.22f && hBri <= 0.62f) {
                                    // Require a solid soldier torso (>= 4 warm pixels) directly below so cannon barrels never turn red!
                                    int maxDrop = Math.min(h - 1, y + Math.max(10, h / 14));
                                    int warmCount = 0;
                                    for (int dy = y + 3; dy <= maxDrop; dy++) {
                                        if (warmCrewMask[dy * w + x]) warmCount++;
                                    }
                                    isCrewHelmet = warmCount >= 4;
                                }
                                isSantaCloth = isCrewUniform || isCrewHelmet;
                                if (isCrewHelmet && topExposure >= 0.38) isSantaHatRim = true;
                            } else {
                                // Generic ally sprite fallback (e.g. radar): keep clean steel with gentle snow dusting
                                isSantaCloth = false;
                            }
                        }

                        if (isSantaCloth) {
                            // Map uniform & helmet directly into shaded Santa velvet crimson preserving all hand-painted folds
                            double clothShade = Math.max(0.0, Math.min(1.0, (lum - 0.14) / 0.56));
                            double curved = Math.pow(clothShade, 0.88);
                            nr = clamp((int) (98 + curved * 146));
                            ng = clamp((int) (14 + curved * 40));
                            nb = clamp((int) (16 + curved * 38));

                            // Fluffy white Santa fur trim along hat rim & bright upper collar/cuff highlights
                            if (isSantaHatRim) {
                                double fur = Math.min(1.0, topExposure * 0.96);
                                nr = clamp((int) (nr * (1.0 - fur) + 248 * fur));
                                ng = clamp((int) (ng * (1.0 - fur) + 250 * fur));
                                nb = clamp((int) (nb * (1.0 - fur) + 255 * fur));
                            } else if (lum > 0.55 && hSat < 0.36f) {
                                double trim = Math.max(0.0, Math.min(0.62, (lum - 0.55) / 0.18));
                                nr = clamp((int) (nr * (1.0 - trim) + 246 * trim));
                                ng = clamp((int) (ng * (1.0 - trim) + 246 * trim));
                                nb = clamp((int) (nb * (1.0 - trim) + 252 * trim));
                            }
                        } else {
                            // Keep faces, boots, ammo boxes, gun barrels, and cannons 100% clean & natural
                            nr = r;
                            ng = g;
                            nb = b;
                            if (topExposure >= 0.72 && lum > 0.24 && !isSkinTone) {
                                double snow = topExposure * 0.34;
                                nr = clamp((int) (nr * (1.0 - snow) + 245 * snow));
                                ng = clamp((int) (ng * (1.0 - snow) + 249 * snow));
                                nb = clamp((int) (nb * (1.0 - snow) + 255 * snow));
                            }
                        }
                    }
                    case HALLOWEEN -> {
                        // Sharp gothic obsidian-violet metal with glowing pumpkin-orange speculars
                        if (r > g + 14 && cLum > 0.42) {
                            nr = clamp((int) (cLum * 242 + 16));
                            ng = clamp((int) (cLum * 132 + 8));
                            nb = clamp((int) (cLum * 26));
                        } else {
                            nr = clamp((int) (cLum * 136 + 16));
                            ng = clamp((int) (cLum * 84 + 8));
                            nb = clamp((int) (cLum * 188 + 26));
                        }
                    }
                    case TET -> {
                        // Glossy imperial crimson lacquer with warm gleaming gold highlights
                        if (cLum > 0.64) {
                            nr = clamp((int) (cLum * 246 + 10));
                            ng = clamp((int) (cLum * 206));
                            nb = clamp((int) (cLum * 68));
                        } else {
                            nr = clamp((int) (cLum * 224 + 18));
                            ng = clamp((int) (cLum * 56 + 6));
                            nb = clamp((int) (cLum * 42 + 4));
                        }
                    }
                    default -> {}
                }
                dstPx[i] = (a << 24) | (nr << 16) | (ng << 8) | nb;
            }
        }
        out.setRGB(0, 0, w, h, dstPx, 0, w);
        cache.put(src, out);
        return out;
    }

    /** Transforms an entire map background into the seasonal skin concept and caches it. */
    public static BufferedImage themeMap(BufferedImage base, String mapId, SkinTheme theme) {
        if (base == null || theme == null || theme == SkinTheme.DEFAULT) return base;
        String key = mapId + ":" + theme.name();
        BufferedImage cached = MAP_CACHE.get(key);
        if (cached != null) return cached;

        int w = base.getWidth(), h = base.getHeight();
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        int[] pixels = base.getRGB(0, 0, w, h, null, 0, w);

        for (int i = 0; i < pixels.length; i++) {
            int rgb = pixels[i];
            int r = (rgb >> 16) & 255;
            int g = (rgb >> 8) & 255;
            int b = rgb & 255;
            int lum = (r * 30 + g * 59 + b * 11) / 100;
            boolean isGrass = (g >= r - 12) && (g > b + 6);
            boolean isRoad = (r > g + 8) && (g > b + 6) && lum > 72;
            int nr = r, ng = g, nb = b;

            switch (theme) {
                case WINTER -> {
                    if (isGrass) {
                        double snow = Math.max(0.0, Math.min(1.0, (lum - 48) / 85.0));
                        nr = clamp((int) (r * 0.35 + 110 + snow * 118));
                        ng = clamp((int) (g * 0.42 + 122 + snow * 112));
                        nb = clamp((int) (b * 0.45 + 142 + snow * 102));
                    } else if (isRoad) {
                        nr = clamp((int) (lum * 0.88 + 42));
                        ng = clamp((int) (lum * 0.94 + 48));
                        nb = clamp((int) (lum * 1.06 + 58));
                    } else {
                        nr = clamp((int) (r * 0.82 + 24));
                        ng = clamp((int) (g * 0.92 + 34));
                        nb = clamp((int) (b * 1.12 + 48));
                    }
                }
                case CHRISTMAS -> {
                    if (isGrass) {
                        double snow = Math.max(0.0, Math.min(1.0, (lum - 46) / 76.0));
                        nr = clamp((int) (r * 0.30 + 62 + snow * 172));
                        ng = clamp((int) (g * 0.50 + 78 + snow * 156));
                        nb = clamp((int) (b * 0.45 + 78 + snow * 164));
                    } else if (isRoad) {
                        nr = clamp((int) (r * 1.06 + 24));
                        ng = clamp((int) (g * 0.98 + 20));
                        nb = clamp((int) (b * 0.95 + 22));
                    } else {
                        nr = clamp((int) (r * 0.92 + 24));
                        ng = clamp((int) (g * 0.95 + 26));
                        nb = clamp((int) (b * 1.08 + 38));
                    }
                }
                case HALLOWEEN -> {
                    if (isGrass) {
                        nr = clamp((int) (r * 0.62 + 26));
                        ng = clamp((int) (g * 0.42 + 10));
                        nb = clamp((int) (b * 0.98 + 44));
                    } else if (isRoad) {
                        nr = clamp((int) (r * 0.96 + 14));
                        ng = clamp((int) (g * 0.66 + 4));
                        nb = clamp((int) (b * 0.68 + 18));
                    } else {
                        nr = clamp((int) (r * 0.78 + 18));
                        ng = clamp((int) (g * 0.58 + 6));
                        nb = clamp((int) (b * 1.06 + 34));
                    }
                }
                case TET -> {
                    if (isGrass) {
                        nr = clamp((int) (r * 1.14 + 14));
                        ng = clamp((int) (g * 1.16 + 12));
                        nb = clamp((int) (b * 0.76));
                    } else if (isRoad) {
                        nr = clamp((int) (r * 1.12 + 16));
                        ng = clamp((int) (g * 1.02 + 8));
                        nb = clamp((int) (b * 0.78));
                    } else {
                        nr = clamp((int) (r * 1.12 + 14));
                        ng = clamp((int) (g * 0.98 + 6));
                        nb = clamp((int) (b * 0.82));
                    }
                }
                default -> {}
            }
            pixels[i] = 0xff000000 | (nr << 16) | (ng << 8) | nb;
        }
        out.setRGB(0, 0, w, h, pixels, 0, w);

        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        paintMapProps(g, w, h, theme);
        g.dispose();

        MAP_CACHE.put(key, out);
        return out;
    }

    private static void paintMapProps(Graphics2D g, int w, int h, SkinTheme theme) {
        double sx = w / 1280.0, sy = h / 720.0;
        switch (theme) {
            case CHRISTMAS -> {
                int[][] trees = {{54, 150}, {46, 360}, {64, 580}, {1242, 248}, {1218, 608}, {1145, 650}, {210, 665}};
                for (int[] t : trees) drawMiniChristmasTree(g, (int) (t[0] * sx), (int) (t[1] * sy), sx);
            }
            case HALLOWEEN -> {
                int[][] pumpkins = {{58, 170}, {44, 410}, {72, 610}, {1242, 255}, {1210, 610}, {910, 675}, {360, 675}};
                for (int[] p : pumpkins) drawMapPumpkin(g, (int) (p[0] * sx), (int) (p[1] * sy), (int) (13 * sx));
            }
            case TET -> {
                int[][] blossoms = {{54, 165}, {44, 395}, {68, 600}, {1242, 255}, {1212, 605}, {1120, 665}, {250, 670}};
                for (int i = 0; i < blossoms.length; i++) {
                    drawTetBlossomCluster(g, (int) (blossoms[i][0] * sx), (int) (blossoms[i][1] * sy), i % 2 == 0, sx);
                }
            }
            case WINTER -> {
                int[][] drifts = {{60, 180}, {45, 420}, {80, 630}, {1242, 255}, {1210, 620}, {650, 690}};
                for (int[] d : drifts) {
                    int dx = (int) (d[0] * sx), dy = (int) (d[1] * sy);
                    g.setPaint(new RadialGradientPaint(dx, dy, (float) (36 * sx),
                        new float[]{0f, 1f},
                        new Color[]{new Color(238, 249, 255, 165), new Color(224, 242, 255, 0)}));
                    g.fillOval(dx - (int) (36 * sx), dy - (int) (11 * sy), (int) (72 * sx), (int) (22 * sy));
                }
            }
            default -> {}
        }
    }

    private static void drawMiniChristmasTree(Graphics2D g, int x, int y, double s) {
        g.setColor(new Color(18, 24, 16, 110));
        g.fillOval(x - (int) (22 * s), y - (int) (4 * s), (int) (44 * s), (int) (14 * s));
        g.setColor(new Color(26, 92, 42));
        for (int tier = 0; tier < 3; tier++) {
            int tw = (int) ((24 - tier * 5) * s);
            int ty = y - (int) ((tier * 13) * s);
            int top = ty - (int) (20 * s);
            g.fillPolygon(new int[]{x - tw, x + tw, x}, new int[]{ty, ty, top}, 3);
            g.setColor(new Color(240, 248, 255, 200));
            g.fillPolygon(new int[]{x - tw / 2, x + tw / 2, x}, new int[]{top + (int) (9 * s), top + (int) (9 * s), top}, 3);
            g.setColor(new Color(26, 92, 42));
        }
        Color[] ornaments = {new Color(255, 58, 48), new Color(255, 224, 72), new Color(96, 212, 255)};
        for (int i = 0; i < 5; i++) {
            g.setColor(ornaments[i % ornaments.length]);
            g.fillOval(x + (int) (((i - 2) * 6) * s), y - (int) ((8 + (i % 3) * 11) * s), (int) (5 * s), (int) (5 * s));
        }
        g.setColor(new Color(255, 232, 84));
        g.fillOval(x - (int) (4 * s), y - (int) (50 * s), (int) (9 * s), (int) (9 * s));
    }

    private static void drawMapPumpkin(Graphics2D g, int x, int y, int r) {
        g.setPaint(new RadialGradientPaint(x, y, r * 2.4f, new float[]{0f, 1f},
            new Color[]{new Color(255, 148, 32, 130), new Color(255, 110, 20, 0)}));
        g.fillOval(x - (int) (r * 2.4), y - (int) (r * 2.4), (int) (r * 4.8), (int) (r * 4.8));
        g.setColor(new Color(240, 118, 20));
        g.fillOval(x - r, y - r + 2, r * 2, r * 2 - 4);
        g.setColor(new Color(72, 128, 38));
        g.fillRect(x - 2, y - r - 3, 4, 6);
        g.setColor(new Color(255, 236, 96));
        g.fillOval(x - r / 2, y - 3, 4, 4);
        g.fillOval(x + r / 2 - 4, y - 3, 4, 4);
        g.fillRect(x - r / 2, y + 3, r, 3);
    }

    private static void drawTetBlossomCluster(Graphics2D g, int x, int y, boolean peach, double s) {
        Color main = peach ? new Color(255, 136, 174, 225) : new Color(255, 218, 56, 225);
        Color core = peach ? new Color(255, 226, 236) : new Color(255, 248, 176);
        g.setColor(new Color(86, 48, 24));
        g.setStroke(new BasicStroke((float) (3 * s), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawLine(x - (int) (18 * s), y + (int) (10 * s), x + (int) (16 * s), y - (int) (12 * s));
        for (int i = 0; i < 7; i++) {
            int bx = x + (int) (((i - 3) * 7 + (i % 2 == 0 ? 3 : -3)) * s);
            int by = y + (int) ((((i % 3) - 1) * 7) * s);
            int r = (int) ((5 + (i % 2) * 2) * s);
            g.setColor(main);
            g.fillOval(bx - r, by - r, r * 2, r * 2);
            g.setColor(core);
            g.fillOval(bx - 2, by - 2, 4, 4);
        }
        g.setColor(new Color(216, 26, 24));
        g.fillOval(x - (int) (5 * s), y + (int) (6 * s), (int) (10 * s), (int) (13 * s));
        g.setColor(new Color(255, 224, 82));
        g.fillRect(x - (int) (3 * s), y + (int) (5 * s), (int) (6 * s), (int) (2 * s));
        g.fillRect(x - (int) (3 * s), y + (int) (19 * s), (int) (6 * s), (int) (2 * s));
    }

    private static int clamp(int v) { return Math.max(0, Math.min(255, v)); }
}
