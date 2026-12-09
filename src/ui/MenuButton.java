package ui;

import java.awt.*;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;

/** Animated stylized menu button with springy hover scale, press squash, icon bounce, and gloss sheen. */
final class MenuButton {
    private final Rectangle bounds;
    private final Runnable action;
    private final String label;
    private final UiIcon icon;
    private final boolean card;
    private final BufferedImage normalImage, hoverImage, disabledImage;
    private final Shape labelShape;
    private final double phaseOffset;
    private double hover;
    private double animTime;
    private boolean held, enabled = true;

    MenuButton(String label, UiIcon icon, int x, int y, int width, int height, Runnable action) {
        this(label, icon, x, y, width, height, action, false);
    }

    MenuButton(String label, UiIcon icon, int x, int y, int width, int height, Runnable action, boolean card) {
        bounds = new Rectangle(x, y, width, height);
        this.label = label;
        this.icon = icon;
        this.card = card;
        this.action = action;
        this.phaseOffset = (x * 0.017 + y * 0.023) % (Math.PI * 2);
        normalImage = PaintedSkin.face(label, width, height, card, false);
        hoverImage = PaintedSkin.face(label, width, height, card, true);
        disabledImage = new java.awt.image.ColorConvertOp(
            java.awt.color.ColorSpace.getInstance(java.awt.color.ColorSpace.CS_GRAY), null)
            .filter(normalImage, null);
        int size = card ? (label.length() > 14 ? 14 : 24) : bounds.width > 300 ? 30 : bounds.width > 250 ? 24 : 19;
        labelShape = label.isEmpty() ? null : UiPaint.displayShape(
            label.toUpperCase(java.util.Locale.ROOT),
            bounds.width / 2 + (card || icon == null ? 0 : 12),
            card ? 42 : bounds.height / 2 + 8, size);
    }

    boolean contains(Point2D point) { return point != null && bounds.contains(point); }
    boolean isEnabled() { return enabled; }
    void setEnabled(boolean value) { enabled = value; }
    void setHeld(boolean value) { held = value && enabled; }
    void reset() { held = false; hover = 0; }
    void activate() { if (enabled) action.run(); }

    void update(double seconds, boolean over) {
        animTime += seconds;
        double target = over && enabled ? 1 : 0;
        hover += (target - hover) * (1 - Math.exp(-15 * seconds));
        if (Math.abs(target - hover) < 0.001) hover = target;
    }

    void draw(Graphics2D graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        // Cartoon spring scale & gentle idle float
        double idleFloat = (!card && enabled && !label.isEmpty())
            ? Math.sin(animTime * 2.4 + phaseOffset) * 1.4 : 0.0;
        double scale = held ? 0.96 : (1.0 + hover * (card ? 0.035 : 0.052));
        double liftY = held ? 2.5 : (-hover * 3.2 + idleFloat);

        double cx = bounds.x + bounds.width * 0.5;
        double cy = bounds.y + bounds.height * 0.5 + liftY;
        g.translate(cx, cy);
        g.scale(scale, scale);
        g.translate(-bounds.width * 0.5, -bounds.height * 0.5);

        if (!enabled) {
            float alpha = ((AlphaComposite) g.getComposite()).getAlpha();
            g.setComposite(AlphaComposite.SrcOver.derive(alpha * 0.38f));
        }

        // Soft animated drop shadow
        if (enabled && !label.isEmpty()) {
            g.setColor(new Color(8, 12, 16, (int) (90 + hover * 55)));
            g.fillRoundRect(4, (int) (6 + hover * 3), bounds.width - 6, bounds.height - 4, 18, 18);
        }

        g.drawImage(enabled ? normalImage : disabledImage, 0, 0, bounds.width, bounds.height, null);
        if (hover > 0.001) {
            Graphics2D blend = (Graphics2D) g.create();
            float alpha = ((AlphaComposite) blend.getComposite()).getAlpha();
            blend.setComposite(AlphaComposite.SrcOver.derive(alpha * (float) hover));
            blend.drawImage(hoverImage, 0, 0, bounds.width, bounds.height, null);
            blend.dispose();
        }

        // Animated cartoon glossy sheen sweeping across button face
        if (enabled && !card && !label.isEmpty()) {
            Graphics2D sheen = (Graphics2D) g.create();
            Shape clip = new RoundRectangle2D.Double(4, 4, bounds.width - 8, bounds.height - 8, 14, 14);
            sheen.setClip(clip);
            // Subtle top cartoon specular highlight bar
            sheen.setPaint(new GradientPaint(0, 4, new Color(255, 255, 240, (int) (46 + hover * 48)),
                0, bounds.height * 0.48f, new Color(255, 255, 240, 0)));
            sheen.fillRect(4, 4, bounds.width - 8, bounds.height / 2);

            // Periodic diagonal glossy sweep (faster/brighter on hover)
            double period = hover > 0.2 ? 1.5 : 4.2;
            double p = ((animTime + phaseOffset) % period) / period;
            if (p < 0.42) {
                float sx = (float) (-70 + (p / 0.42) * (bounds.width + 140));
                int a = (int) ((hover > 0.2 ? 118 : 58) * Math.sin((p / 0.42) * Math.PI));
                sheen.setPaint(new LinearGradientPaint(sx - 34, 0, sx + 34, bounds.height,
                    new float[]{0f, 0.5f, 1f},
                    new Color[]{new Color(255, 252, 224, 0), new Color(255, 252, 224, a), new Color(255, 252, 224, 0)}));
                sheen.fillRect((int) sx - 45, 0, 90, bounds.height);
            }
            sheen.dispose();
        }

        // Bright golden animated highlight rim on hover
        if (hover > 0.02 && enabled) {
            g.setColor(new Color(255, 232, 128, (int) (hover * 205)));
            g.setStroke(new BasicStroke(2.2f));
            g.drawRoundRect(2, 2, bounds.width - 5, bounds.height - 5, 16, 16);
        }

        // Playful animated icon bounce/wiggle on hover
        if (!card && icon != null) {
            Graphics2D ig = (Graphics2D) g.create();
            double ix = label.isEmpty() ? bounds.width / 2.0 : 35.0;
            double iy = bounds.height / 2.0;
            ig.translate(ix, iy);
            if (hover > 0.05) {
                ig.rotate(Math.sin(animTime * 11.0) * 0.14 * hover);
                double is = 1.0 + 0.12 * hover;
                ig.scale(is, is);
            }
            icon.draw(ig, 0, 0, label.isEmpty() ? 24 : 28,
                hover > 0.3 ? new Color(255, 244, 178) : UiPaint.TEXT);
            ig.dispose();
        }

        if (labelShape != null) UiPaint.paintDisplay(g, labelShape);
        g.dispose();
    }
}
