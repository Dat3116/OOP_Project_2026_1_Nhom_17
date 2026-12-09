package ui;

import audio.GameAudio.Cue;
import game.Game;
import game.SkinTheme;
import game.TreasureVault;
import game.TreasureVault.WheelPrize;
import java.awt.*;
import java.awt.geom.Arc2D;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/** Stylized 2D animated Lucky Treasure Wheel with full Spin Result Showcase & Ally Weapon Skins. */
final class TreasureWheelPanel {
    private static final int WHEEL_CX = 430;
    private static final int WHEEL_CY = 392;
    private static final int WHEEL_R = 178;
    private static final double SPIN_DURATION = 4.2;
    private static final WheelPrize[] PRIZES = WheelPrize.values();
    private static final SkinTheme[] WEAPON_SKINS = {SkinTheme.DEFAULT, SkinTheme.CHRISTMAS, SkinTheme.HALLOWEEN};
    private static final Color[] SLICE_COLORS = {
        new Color(208, 44, 44),    // Skin Noel (festive red)
        new Color(244, 178, 42),   // Vàng +50 (sunny gold)
        new Color(62, 184, 96),    // Khiên +1 (meadow emerald)
        new Color(52, 176, 232),   // Đá quý +1 (sparkling diamond cyan)
        new Color(142, 68, 206),   // Skin Halloween (spooky purple)
        new Color(48, 176, 152),   // Hồi sinh +1 (bright teal)
        new Color(74, 134, 224),   // Vé +2 (cobalt blue)
        new Color(236, 118, 36)    // Độc đắc +150 (jackpot orange-gold)
    };
    private static final Font SLICE_FONT = UiPaint.BODY.deriveFont(Font.BOLD, 13f);
    private static final Font CARD_TITLE = UiPaint.BODY.deriveFont(Font.BOLD, 15.5f);
    private static final Font CARD_VALUE = UiPaint.BODY.deriveFont(Font.BOLD, 22f);
    private static final Font CARD_SUB = UiPaint.BODY.deriveFont(Font.PLAIN, 12.5f);
    private static final Font CHIP_FONT = UiPaint.BODY.deriveFont(Font.BOLD, 12f);
    private static final Font BANNER_FONT = UiPaint.BODY.deriveFont(Font.BOLD, 14.5f);

    private record SpinResultEntry(WheelPrize prize, String detail) {}

    private final Rectangle[] skinChips = new Rectangle[WEAPON_SKINS.length];
    private final Rectangle resultCloseBtn = new Rectangle(545, 476, 190, 48);
    private double angle;
    private double startAngle;
    private double targetAngle;
    private double spinElapsed;
    private boolean spinning;
    private int lastTickSlice = -1;
    private double pointerKick;
    private WheelPrize pendingPrize;
    private List<WheelPrize> pendingBatch = List.of();
    private WheelPrize lastWonPrize;
    private List<SpinResultEntry> lastSpinResults = List.of();
    private boolean resultModalOpen;
    private String lastSummary;
    private int currentSpinCount = 1;
    private double winFlashAge = 99;
    private double idleTime;

    TreasureWheelPanel() {
        int cardX = 670;
        int chipW = 124, chipH = 44, gap = 10;
        int startX = cardX + 14;
        for (int i = 0; i < skinChips.length; i++) {
            skinChips[i] = new Rectangle(startX + i * (chipW + gap), 372, chipW, chipH);
        }
    }

    boolean isSpinning() { return spinning; }
    boolean isResultModalOpen() { return resultModalOpen; }

    boolean isHoveringSkinChip(Point2D point, Game game) {
        if (point == null || spinning) return false;
        if (resultModalOpen) return resultCloseBtn.contains(point);
        for (Rectangle r : skinChips) {
            if (r.contains(point)) return true;
        }
        return false;
    }

    boolean clickSkinChip(Point2D point, Game game) {
        if (point == null || spinning) return false;
        if (resultModalOpen) {
            resultModalOpen = false;
            game.getAudioSettings().getPlayback().play(Cue.CLICK);
            return true;
        }
        TreasureVault vault = game.getTreasureVault();
        for (int i = 0; i < skinChips.length; i++) {
            if (!skinChips[i].contains(point)) continue;
            SkinTheme theme = WEAPON_SKINS[i];
            if (vault.isSkinUnlocked(theme)) {
                vault.equipSkin(theme);
                BattlefieldArt.setAllyWeaponSkin(theme);
                game.getAudioSettings().getPlayback().play(Cue.CLICK);
                lastSummary = "Đang dùng Skin súng: " + theme.getDisplayName();
            } else if (vault.unlockSkinWithGems(theme)) {
                BattlefieldArt.setAllyWeaponSkin(theme);
                game.getAudioSettings().getPlayback().play(Cue.VICTORY);
                lastSummary = "Đã dùng 3 Đá quý mở khóa Skin " + theme.getDisplayName() + "!";
            } else {
                game.getAudioSettings().getPlayback().play(Cue.CLICK);
                lastSummary = "Skin " + theme.getDisplayName() + " cần đủ 3 Đá quý (hiện có " + vault.getGems() + "/3)!";
            }
            return true;
        }
        return false;
    }

    void resetView() {
        if (!spinning) {
            winFlashAge = 99;
            resultModalOpen = false;
        }
    }

    void startSpin(Game game, int count) {
        if (spinning || resultModalOpen || (count != 1 && count != 5)) return;
        TreasureVault vault = game.getTreasureVault();
        if (!vault.consumeTickets(count)) return;

        var rng = ThreadLocalRandom.current();
        ArrayList<WheelPrize> batch = new ArrayList<>(count);
        int highlightIdx = -1;
        for (int i = 0; i < count; i++) {
            int idx = rng.nextInt(PRIZES.length);
            WheelPrize prize = PRIZES[idx];
            batch.add(prize);
            if (highlightIdx < 0 || prize.getSkin() != null || prize.getGems() > 0 || prize.getGold() > PRIZES[highlightIdx].getGold()) {
                highlightIdx = idx;
            }
        }
        int chosen = count == 1 ? batch.get(0).ordinal() : highlightIdx;
        pendingBatch = batch;
        pendingPrize = PRIZES[chosen];
        currentSpinCount = count;
        lastWonPrize = null;
        lastSummary = null;
        lastSpinResults = List.of();

        double sliceDeg = 360.0 / PRIZES.length;
        double sliceCenter = chosen * sliceDeg + sliceDeg * 0.5;
        double jitter = (rng.nextDouble() - 0.5) * (sliceDeg * 0.55);
        double desiredMod = ((90.0 - sliceCenter + jitter) % 360.0 + 360.0) % 360.0;
        double currentMod = ((angle % 360.0) + 360.0) % 360.0;
        double delta = desiredMod - currentMod;
        if (delta <= 0) delta += 360.0;
        int extraTurns = 5 + rng.nextInt(3);

        startAngle = angle;
        targetAngle = angle + extraTurns * 360.0 + delta;
        spinElapsed = 0;
        spinning = true;
        lastTickSlice = currentSliceIndex();
        game.getAudioSettings().getPlayback().play(Cue.CLICK);
    }

    void update(double seconds, Game game) {
        idleTime += seconds;
        winFlashAge += seconds;
        pointerKick = Math.max(0, pointerKick - seconds * 7.5);
        if (!spinning) return;

        spinElapsed += seconds;
        double t = Math.min(1.0, spinElapsed / SPIN_DURATION);
        double eased = 1.0 - Math.pow(1.0 - t, 4);
        angle = startAngle + (targetAngle - startAngle) * eased;

        int slice = currentSliceIndex();
        if (slice != lastTickSlice) {
            lastTickSlice = slice;
            pointerKick = 1.0;
            game.getAudioSettings().getPlayback().play(Cue.CLICK);
        }

        if (t >= 1.0) {
            spinning = false;
            angle = targetAngle % 360.0;
            lastWonPrize = pendingPrize;
            TreasureVault vault = game.getTreasureVault();
            List<SpinResultEntry> results = new ArrayList<>(pendingBatch.size());
            for (WheelPrize p : pendingBatch) {
                TreasureVault.PrizeOutcome out = vault.grantPrize(p);
                results.add(new SpinResultEntry(p, out.summary()));
            }
            lastSpinResults = results;
            resultModalOpen = true;
            lastSummary = results.size() == 1 ? results.get(0).detail()
                : "Đã nhận " + results.size() + " phần thưởng từ lượt Quay x5!";
            BattlefieldArt.setAllyWeaponSkin(vault.getEquippedSkin());
            pendingPrize = null;
            pendingBatch = List.of();
            winFlashAge = 0;
            game.getAudioSettings().getPlayback().play(Cue.VICTORY);
        }
    }

    private int currentSliceIndex() {
        double sliceDeg = 360.0 / PRIZES.length;
        double rel = ((90.0 - angle) % 360.0 + 360.0) % 360.0;
        return (int) (rel / sliceDeg) % PRIZES.length;
    }

    void draw(Graphics2D graphics, Game game) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        drawCartoonWheel(g);
        drawCartoonCards(g, game.getTreasureVault(), game.getPointer());

        g.dispose();
    }

    /** Drawn on top of buttons when a spin just finished so every won item is showcased clearly. */
    void drawResultModal(Graphics2D graphics, Game game) {
        if (!resultModalOpen || lastSpinResults.isEmpty()) return;
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        g.setColor(new Color(8, 14, 24, 185));
        g.fillRect(0, 0, 1280, 720);

        int count = lastSpinResults.size();
        int cardW = count == 1 ? 260 : 176;
        int gap = 14;
        int totalW = count * cardW + (count - 1) * gap;
        int pw = Math.max(460, totalW + 76);
        int ph = 352;
        int px = 640 - pw / 2, py = 186;

        // Cartoon oak-and-cream modal box
        g.setColor(new Color(38, 24, 14));
        g.fillRoundRect(px - 4, py - 4, pw + 8, ph + 8, 28, 28);
        g.setPaint(new GradientPaint(0, py, new Color(168, 108, 52), 0, py + ph, new Color(104, 60, 26)));
        g.fillRoundRect(px, py, pw, ph, 24, 24);
        g.setPaint(new GradientPaint(0, py + 12, new Color(252, 243, 218), 0, py + ph - 14, new Color(234, 218, 182)));
        g.fillRoundRect(px + 12, py + 12, pw - 24, ph - 24, 18, 18);

        // Header ribbon
        g.setColor(new Color(38, 24, 14));
        g.fillRoundRect(436, py - 24, 408, 52, 18, 18);
        g.setPaint(new GradientPaint(0, py - 22, new Color(246, 182, 48), 0, py + 24, new Color(196, 102, 16)));
        g.fillRoundRect(440, py - 20, 400, 44, 15, 15);
        g.setColor(new Color(255, 244, 172));
        g.setStroke(new BasicStroke(2.2f));
        g.drawRoundRect(440, py - 20, 400, 44, 15, 15);
        UiPaint.centered(g, count == 1 ? "PHẦN THƯỞNG LƯỢT QUAY" : "KẾT QUẢ QUAY X5",
            640, py + 9, UiPaint.BODY.deriveFont(Font.BOLD, 20f), new Color(255, 252, 232));

        // Draw every single won item card!
        int startX = 640 - totalW / 2;
        int cy = py + 58;
        int ch = 204;
        for (int i = 0; i < count; i++) {
            SpinResultEntry entry = lastSpinResults.get(i);
            int cx = startX + i * (cardW + gap);
            Color sliceColor = SLICE_COLORS[entry.prize().ordinal() % SLICE_COLORS.length];
            drawCartoonCardBox(g, cx, cy, cardW, ch, sliceColor, sliceColor.darker().darker());

            // Big shiny icon medallion
            int mx = cx + cardW / 2, my = cy + 66;
            g.setColor(new Color(24, 18, 14, 155));
            g.fillOval(mx - 34, my - 34, 68, 68);
            g.setColor(new Color(255, 234, 132));
            g.setStroke(new BasicStroke(2.2f));
            g.drawOval(mx - 34, my - 34, 68, 68);
            Graphics2D ig = (Graphics2D) g.create();
            ig.translate(mx, my);
            ig.scale(2.1, 2.1);
            drawSliceIcon(ig, entry.prize(), 0, 0);
            ig.dispose();

            // Short label & outcome detail
            UiPaint.centered(g, entry.prize().getShortLabel(), mx, cy + 128,
                UiPaint.BODY.deriveFont(Font.BOLD, 15f), new Color(255, 250, 224));
            drawCenteredWrap(g, entry.detail(), mx, cy + 152, cardW - 18,
                UiPaint.BODY.deriveFont(Font.PLAIN, 12f), new Color(242, 246, 252));
        }

        // Glossy green OK button
        Point2D pointer = game.getPointer();
        boolean over = pointer != null && resultCloseBtn.contains(pointer);
        int bx = resultCloseBtn.x, by = resultCloseBtn.y, bw = resultCloseBtn.width, bh = resultCloseBtn.height;
        g.setColor(new Color(34, 22, 14));
        g.fillRoundRect(bx - 2, by - 1, bw + 4, bh + 4, 18, 18);
        g.setPaint(new GradientPaint(0, by, over ? new Color(108, 218, 86) : new Color(84, 196, 68),
            0, by + bh, over ? new Color(48, 150, 46) : new Color(38, 132, 40)));
        g.fillRoundRect(bx, by, bw, bh, 16, 16);
        g.setColor(new Color(255, 242, 158));
        g.setStroke(new BasicStroke(2.0f));
        g.drawRoundRect(bx + 1, by + 1, bw - 2, bh - 2, 15, 15);
        UiPaint.centered(g, "NHẬN QUÀ", bx + bw / 2, by + 31,
            UiPaint.BODY.deriveFont(Font.BOLD, 17f), new Color(255, 252, 232));

        g.dispose();
    }

    private static void drawCenteredWrap(Graphics2D g, String text, int cx, int y, int maxW, Font font, Color color) {
        g.setFont(font);
        g.setColor(color);
        FontMetrics fm = g.getFontMetrics();
        String[] words = text.split(" ");
        StringBuilder line = new StringBuilder();
        int cy = y;
        for (String w : words) {
            String test = line.isEmpty() ? w : line + " " + w;
            if (fm.stringWidth(test) > maxW && !line.isEmpty()) {
                g.drawString(line.toString(), cx - fm.stringWidth(line.toString()) / 2, cy);
                cy += fm.getHeight();
                line = new StringBuilder(w);
            } else {
                line = new StringBuilder(test);
            }
        }
        if (!line.isEmpty()) g.drawString(line.toString(), cx - fm.stringWidth(line.toString()) / 2, cy);
    }

    private void drawCartoonWheel(Graphics2D g) {
        g.setColor(new Color(42, 28, 16, 85));
        g.fillOval(WHEEL_CX - WHEEL_R - 18, WHEEL_CY - WHEEL_R - 8, (WHEEL_R + 18) * 2, (WHEEL_R + 18) * 2);

        g.setColor(new Color(44, 26, 14));
        g.fillOval(WHEEL_CX - WHEEL_R - 20, WHEEL_CY - WHEEL_R - 20, (WHEEL_R + 20) * 2, (WHEEL_R + 20) * 2);

        g.setPaint(new RadialGradientPaint(WHEEL_CX, WHEEL_CY, WHEEL_R + 18,
            new float[]{0.82f, 0.92f, 1.0f},
            new Color[]{new Color(142, 82, 28), new Color(255, 206, 84), new Color(168, 98, 28)}));
        g.fillOval(WHEEL_CX - WHEEL_R - 16, WHEEL_CY - WHEEL_R - 16, (WHEEL_R + 16) * 2, (WHEEL_R + 16) * 2);

        double sliceDeg = 360.0 / PRIZES.length;
        int winIdx = (!spinning && lastWonPrize != null && winFlashAge < 4.0) ? lastWonPrize.ordinal() : -1;
        for (int i = 0; i < PRIZES.length; i++) {
            double start = angle + i * sliceDeg;
            Arc2D.Double arc = new Arc2D.Double(
                WHEEL_CX - WHEEL_R, WHEEL_CY - WHEEL_R, WHEEL_R * 2, WHEEL_R * 2,
                start, sliceDeg, Arc2D.PIE);
            Color base = SLICE_COLORS[i % SLICE_COLORS.length];
            if (i == winIdx && Math.sin(idleTime * 12) > 0) base = base.brighter();
            g.setColor(base);
            g.fill(arc);
            g.setColor(new Color(48, 28, 14, 220));
            g.setStroke(new BasicStroke(2.4f));
            g.draw(arc);

            double midRad = Math.toRadians(-(start + sliceDeg * 0.5));
            Graphics2D tg = (Graphics2D) g.create();
            tg.translate(WHEEL_CX, WHEEL_CY);
            tg.rotate(midRad);
            int iconX = WHEEL_R - 22;
            drawSliceIcon(tg, PRIZES[i], iconX, 0);
            tg.setFont(SLICE_FONT);
            String label = PRIZES[i].getShortLabel();
            FontMetrics fm = tg.getFontMetrics();
            int tx = iconX - 15 - fm.stringWidth(label);
            int ty = fm.getAscent() / 2 - 2;
            tg.setColor(new Color(34, 20, 10, 230));
            tg.drawString(label, tx + 1, ty + 2);
            tg.setColor(new Color(255, 252, 236));
            tg.drawString(label, tx, ty);
            tg.dispose();
        }

        g.setPaint(new GradientPaint(0, WHEEL_CY - WHEEL_R, new Color(255, 255, 255, 58),
            0, WHEEL_CY + 20, new Color(255, 255, 255, 0)));
        g.fillOval(WHEEL_CX - WHEEL_R + 10, WHEEL_CY - WHEEL_R + 8, (WHEEL_R - 10) * 2, WHEEL_R);

        for (int i = 0; i < 16; i++) {
            double a = Math.toRadians(i * 22.5 + angle * 0.25);
            int sx = WHEEL_CX + (int) Math.round(Math.cos(a) * (WHEEL_R + 8));
            int sy = WHEEL_CY + (int) Math.round(Math.sin(a) * (WHEEL_R + 8));
            boolean lit = ((int) (idleTime * 6.5) + i) % 2 == 0;
            if (lit) {
                g.setColor(new Color(255, 244, 152, 130));
                g.fillOval(sx - 7, sy - 7, 14, 14);
            }
            g.setColor(new Color(52, 30, 12));
            g.fillOval(sx - 5, sy - 5, 10, 10);
            g.setColor(lit ? new Color(255, 250, 188) : new Color(214, 158, 56));
            g.fillOval(sx - 3, sy - 3, 6, 6);
        }

        g.setColor(new Color(44, 26, 14));
        g.fillOval(WHEEL_CX - 33, WHEEL_CY - 33, 66, 66);
        g.setPaint(new GradientPaint(WHEEL_CX, WHEEL_CY - 28, new Color(68, 138, 212),
            WHEEL_CX, WHEEL_CY + 28, new Color(30, 68, 126)));
        g.fillOval(WHEEL_CX - 29, WHEEL_CY - 29, 58, 58);
        g.setColor(new Color(255, 224, 112));
        g.setStroke(new BasicStroke(3f));
        g.drawOval(WHEEL_CX - 29, WHEEL_CY - 29, 58, 58);
        Polygon gem = new Polygon(
            new int[]{WHEEL_CX, WHEEL_CX + 15, WHEEL_CX, WHEEL_CX - 15},
            new int[]{WHEEL_CY - 17, WHEEL_CY, WHEEL_CY + 17, WHEEL_CY}, 4);
        g.setPaint(new GradientPaint(WHEEL_CX, WHEEL_CY - 16, new Color(255, 248, 172),
            WHEEL_CX, WHEEL_CY + 16, new Color(242, 162, 34)));
        g.fill(gem);
        g.setColor(new Color(255, 254, 232));
        g.setStroke(new BasicStroke(1.6f));
        g.draw(gem);

        Graphics2D pg = (Graphics2D) g.create();
        pg.translate(WHEEL_CX, WHEEL_CY - WHEEL_R - 18);
        pg.rotate(-pointerKick * 0.30);
        Polygon arrow = new Polygon(new int[]{-16, 16, 0}, new int[]{-11, -11, 28}, 3);
        pg.setColor(new Color(44, 26, 14));
        pg.setStroke(new BasicStroke(5.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        pg.draw(arrow);
        pg.setPaint(new GradientPaint(0, -10, new Color(255, 238, 112), 0, 26, new Color(236, 138, 24)));
        pg.fill(arrow);
        pg.setColor(new Color(255, 252, 220, 180));
        pg.setStroke(new BasicStroke(1.5f));
        pg.drawLine(-8, -7, 8, -7);
        pg.dispose();
    }

    private void drawCartoonCards(Graphics2D g, TreasureVault vault, Point2D pointer) {
        int cardX = 670, cardW = 420;

        // Card 1: Tickets + Gems summary
        drawCartoonCardBox(g, cardX, 196, cardW, 86, new Color(46, 98, 162), new Color(28, 60, 108));
        UiIcon.TREASURE.draw(g, cardX + 38, 238, 32, new Color(255, 224, 96));
        g.setFont(CARD_TITLE);
        g.setColor(new Color(224, 242, 255));
        g.drawString("VÉ QUAY: ", cardX + 68, 226);
        g.setFont(CARD_VALUE);
        g.setColor(vault.getTickets() > 0 ? new Color(255, 232, 104) : new Color(255, 162, 136));
        g.drawString(vault.getTickets() + " vé", cardX + 150, 228);
        g.setFont(CARD_SUB);
        g.setColor(new Color(172, 242, 255));
        g.drawString("Đá quý: " + vault.getGems() + " viên  (2 viên mở Map Đông · 3 viên mở Skin súng)", cardX + 68, 252);
        g.setColor(new Color(244, 234, 184));
        g.drawString("Quà trận tới: +" + vault.getBonusGold() + " Vàng · +" + vault.getFreeShields() + " Khiên · +" + vault.getReviveTokens() + " HS", cardX + 68, 271);

        // Card 2: Ally Gun Skins (Mặc định, Giáng Sinh, Halloween — applies to ally guns & bullets on ALL maps)
        drawCartoonCardBox(g, cardX, 292, cardW, 132, new Color(58, 112, 74), new Color(34, 72, 48));
        g.setFont(CARD_TITLE);
        g.setColor(new Color(242, 252, 224));
        g.drawString("SKIN SÚNG & ĐẠN PHE TA (Áp dụng mọi map)", cardX + 16, 318);
        g.setFont(CARD_SUB);
        g.setColor(new Color(208, 236, 212));
        g.drawString("Bấm để trang bị hoặc dùng 3 Đá quý để mở khóa ngay:", cardX + 16, 338);
        g.setColor(new Color(176, 234, 255));
        g.drawString("Map Mùa Đông: " + (vault.isWinterMapUnlocked() ? "Đã mở khóa!" : "Cần 2 Đá quý (" + vault.getGems() + "/2)"), cardX + 16, 358);

        for (int i = 0; i < WEAPON_SKINS.length; i++) {
            SkinTheme theme = WEAPON_SKINS[i];
            Rectangle r = skinChips[i];
            boolean unlocked = vault.isSkinUnlocked(theme);
            boolean equipped = vault.getEquippedSkin() == theme;
            boolean canBuy = !unlocked && vault.getGems() >= TreasureVault.WEAPON_SKIN_GEMS_REQUIRED;
            boolean over = pointer != null && r.contains(pointer) && !spinning && !resultModalOpen;

            Color bg = unlocked
                ? (equipped ? new Color(82, 62, 22, 245) : (over ? new Color(62, 82, 56, 240) : new Color(34, 52, 40, 235)))
                : (canBuy ? new Color(46, 86, 128, 240) : new Color(22, 30, 26, 210));
            g.setColor(bg);
            g.fillRoundRect(r.x, r.y, r.width, r.height, 10, 10);
            g.setColor(equipped ? new Color(255, 232, 102)
                : (canBuy ? new Color(142, 234, 255) : (unlocked ? theme.getAccent() : new Color(96, 104, 96))));
            g.setStroke(new BasicStroke(equipped || canBuy ? 2.2f : 1.4f));
            g.drawRoundRect(r.x, r.y, r.width, r.height, 10, 10);

            UiPaint.centered(g, theme.getDisplayName(), r.x + r.width / 2, r.y + 18,
                CHIP_FONT, unlocked || canBuy ? new Color(252, 248, 226) : new Color(148, 154, 148));
            String sub = equipped ? "✓ Đang dùng" : (unlocked ? "Bấm trang bị" : (canBuy ? "Mở (3 Đá quý)" : "Cần 3 Đá quý"));
            UiPaint.centered(g, sub, r.x + r.width / 2, r.y + 35,
                CARD_SUB.deriveFont(10.5f),
                equipped ? new Color(255, 228, 104) : (canBuy ? new Color(162, 244, 255) : (unlocked ? new Color(168, 238, 168) : new Color(188, 168, 146))));
        }

        // Result status bar
        if (lastSummary != null) {
            drawCartoonCardBox(g, cardX, 434, cardW, 40, new Color(224, 138, 30), new Color(168, 82, 14));
            UiPaint.centered(g, lastSummary, cardX + cardW / 2, 460, BANNER_FONT, new Color(255, 252, 228));
        } else if (spinning) {
            drawCartoonCardBox(g, cardX, 434, cardW, 40, new Color(56, 108, 168), new Color(34, 68, 116));
            UiPaint.centered(g, currentSpinCount == 5 ? "Đang quay 5 vòng may mắn..." : "Đang quay may mắn...",
                cardX + cardW / 2, 460, BANNER_FONT, new Color(255, 242, 168));
        }
    }

    private static void drawSliceIcon(Graphics2D g, WheelPrize prize, int x, int y) {
        Graphics2D ig = (Graphics2D) g.create();
        ig.translate(x, y);
        ig.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        if (prize.getSkin() == SkinTheme.CHRISTMAS) {
            // Cute Santa Hat icon for Christmas Gun Skin
            ig.setColor(new Color(40, 18, 14));
            ig.fillPolygon(new int[]{-9, 9, 2}, new int[]{5, 5, -10}, 3);
            ig.setColor(new Color(238, 42, 40));
            ig.fillPolygon(new int[]{-7, 7, 1}, new int[]{4, 4, -8}, 3);
            ig.setColor(Color.WHITE);
            ig.fillRoundRect(-8, 2, 16, 5, 3, 3);
            ig.fillOval(-1, -11, 5, 5);
        } else if (prize.getSkin() == SkinTheme.HALLOWEEN) {
            // Glowing Jack-o'-lantern Pumpkin icon for Halloween Gun Skin
            ig.setColor(new Color(38, 18, 12));
            ig.fillOval(-10, -8, 20, 17);
            ig.setColor(new Color(246, 126, 22));
            ig.fillOval(-8, -6, 16, 13);
            ig.setColor(new Color(74, 142, 46));
            ig.fillRect(-1, -10, 3, 4);
            ig.setColor(new Color(255, 238, 96));
            ig.fillOval(-4, -2, 3, 3);
            ig.fillOval(1, -2, 3, 3);
            ig.fillRect(-4, 3, 8, 2);
        } else if (prize.getGems() > 0) {
            // Sparkling faceted cyan-diamond Gem icon
            Polygon gem = new Polygon(new int[]{0, 9, 0, -9}, new int[]{-10, 0, 10, 0}, 4);
            ig.setColor(new Color(28, 18, 44));
            ig.setStroke(new BasicStroke(3.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            ig.draw(gem);
            ig.setPaint(new GradientPaint(0, -9, new Color(214, 252, 255), 0, 9, new Color(46, 196, 255)));
            ig.fill(gem);
            ig.setColor(new Color(255, 255, 255, 215));
            ig.fillPolygon(new int[]{0, 4, 0, -4}, new int[]{-7, 0, -1, 0}, 4);
        } else if (prize.getShields() > 0) {
            Polygon sh = new Polygon(new int[]{-7, 0, 7, 5, 0, -5}, new int[]{-6, -8, -6, 4, 8, 4}, 6);
            ig.setColor(new Color(32, 24, 14));
            ig.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            ig.draw(sh);
            ig.setColor(new Color(142, 238, 255));
            ig.fill(sh);
            ig.setColor(new Color(255, 252, 232));
            ig.setStroke(new BasicStroke(1.3f));
            ig.drawLine(0, -5, 0, 5);
        } else if (prize.getRevives() > 0) {
            ig.setColor(new Color(32, 24, 14));
            ig.fillOval(-9, -9, 18, 18);
            ig.setColor(new Color(128, 244, 142));
            ig.fillOval(-7, -7, 14, 14);
            ig.setColor(new Color(24, 68, 32));
            ig.fillRoundRect(-2, -5, 4, 10, 2, 2);
            ig.fillRoundRect(-5, -2, 10, 4, 2, 2);
        } else if (prize.getTickets() > 0) {
            ig.setColor(new Color(38, 24, 12));
            ig.fillRoundRect(-10, -7, 20, 14, 4, 4);
            ig.setColor(new Color(255, 224, 96));
            ig.fillRoundRect(-8, -5, 16, 10, 3, 3);
            ig.setColor(new Color(196, 86, 26));
            ig.fillRect(-4, -2, 8, 4);
        } else if (prize.getGold() >= 150) {
            ig.setColor(new Color(44, 24, 10));
            ig.fillOval(-10, -10, 20, 20);
            ig.setPaint(new GradientPaint(0, -8, new Color(255, 248, 152), 0, 8, new Color(242, 168, 24)));
            ig.fillOval(-8, -8, 16, 16);
            ig.setColor(new Color(168, 86, 12));
            ig.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 11));
            ig.drawString("$", -3, 4);
        } else {
            ig.setColor(new Color(44, 26, 10));
            ig.fillOval(-9, -9, 18, 18);
            ig.setPaint(new GradientPaint(0, -7, new Color(255, 242, 138), 0, 7, new Color(234, 158, 24)));
            ig.fillOval(-7, -7, 14, 14);
            ig.setColor(new Color(255, 252, 212));
            ig.drawOval(-5, -5, 10, 10);
        }
        ig.dispose();
    }

    private static void drawCartoonCardBox(Graphics2D g, int x, int y, int w, int h, Color top, Color bot) {
        g.setColor(new Color(40, 24, 14));
        g.fillRoundRect(x - 2, y - 2, w + 4, h + 5, 18, 18);
        g.setPaint(new GradientPaint(0, y, top, 0, y + h, bot));
        g.fillRoundRect(x, y, w, h, 16, 16);
        g.setPaint(new GradientPaint(0, y + 2, new Color(255, 255, 255, 52), 0, y + h * 0.45f, new Color(255, 255, 255, 0)));
        g.fillRoundRect(x + 6, y + 3, w - 12, h / 2 - 4, 12, 12);
        g.setColor(new Color(255, 232, 142, 180));
        g.setStroke(new BasicStroke(1.8f));
        g.drawRoundRect(x, y, w, h, 16, 16);
    }
}
