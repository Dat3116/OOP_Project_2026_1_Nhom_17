package ui;

import game.GameState;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import systems.EconomyManager;
import systems.WaveManager;

/**
 * Giao diện HUD và các màn hình trạng thái game sử dụng Java Swing (Graphics2D).
 * Kết nối với EconomyManager, WaveManager và GameState hiện tại.
 */
public class GameUI {

    /**
     * Kết quả trả về khi người chơi bấm chuột vào các nút trên UI.
     */
    public enum UIAction {
        NONE,
        START_GAME,
        PAUSE_GAME,
        RESUME_GAME,
        RESTART_GAME,
        RETURN_MENU,
        BUY_BASIC_TOWER,
        BUY_SNIPER_TOWER,
        BUY_CANNON_TOWER,
        UPGRADE_TOWER
    }

    private static final int DEFAULT_WIDTH = 1280;
    private static final int DEFAULT_HEIGHT = 720;

    // Giá mẫu cho các nút mua/nâng cấp tháp (có thể điều chỉnh khi ghép với class Tower)
    public static final int BASIC_TOWER_COST = 50;
    public static final int SNIPER_TOWER_COST = 100;
    public static final int CANNON_TOWER_COST = 150;
    public static final int UPGRADE_TOWER_COST = 75;

    private final EconomyManager economyManager;
    private final WaveManager waveManager;
    private GameState currentState;

    private int screenWidth;
    private int screenHeight;

    // Vùng bấm nút khi đang PLAYING
    private Rectangle pauseButton;
    private Rectangle buyBasicButton;
    private Rectangle buySniperButton;
    private Rectangle buyCannonButton;
    private Rectangle upgradeTowerButton;

    // Vùng bấm nút cho MENU, PAUSED, VICTORY, GAME_OVER
    private Rectangle menuStartButton;
    private Rectangle pauseResumeButton;
    private Rectangle pauseRestartButton;
    private Rectangle pauseMenuButton;
    private Rectangle endRestartButton;
    private Rectangle endMenuButton;

    // Trạng thái chọn nút mua tháp hiện tại (để highlight trên UI)
    private UIAction selectedTowerAction = UIAction.NONE;

    // Font chữ
    private static final Font FONT_HUD = new Font("SansSerif", Font.BOLD, 18);
    private static final Font FONT_TITLE = new Font("SansSerif", Font.BOLD, 42);
    private static final Font FONT_SUBTITLE = new Font("SansSerif", Font.PLAIN, 20);
    private static final Font FONT_BUTTON = new Font("SansSerif", Font.BOLD, 16);
    private static final Font FONT_SMALL = new Font("SansSerif", Font.PLAIN, 13);

    public GameUI(EconomyManager economyManager, WaveManager waveManager, GameState initialState) {
        this(economyManager, waveManager, initialState, DEFAULT_WIDTH, DEFAULT_HEIGHT);
    }

    public GameUI(EconomyManager economyManager, WaveManager waveManager,
                  GameState initialState, int screenWidth, int screenHeight) {
        if (economyManager == null) {
            throw new IllegalArgumentException("EconomyManager không được null");
        }
        if (waveManager == null) {
            throw new IllegalArgumentException("WaveManager không được null");
        }
        this.economyManager = economyManager;
        this.waveManager = waveManager;
        this.currentState = (initialState != null) ? initialState : GameState.MAIN_MENU;
        this.screenWidth = Math.max(640, screenWidth);
        this.screenHeight = Math.max(480, screenHeight);
        initButtonBounds();
    }

    /**
     * Khởi tạo / cập nhật lại vị trí các nút dựa trên kích thước màn hình.
     */
    private void initButtonBounds() {
        int centerX = screenWidth / 2;
        int centerY = screenHeight / 2;

        // Nút tạm dừng ở góc trên bên phải khi PLAYING
        pauseButton = new Rectangle(screenWidth - 130, 16, 110, 40);

        // Bảng nút mua tháp & nâng cấp ở góc dưới
        int bottomY = screenHeight - 86;
        int btnW = 155;
        int btnH = 66;
        int gap = 14;
        int startX = 20;

        buyBasicButton = new Rectangle(startX, bottomY, btnW, btnH);
        buySniperButton = new Rectangle(startX + (btnW + gap), bottomY, btnW, btnH);
        buyCannonButton = new Rectangle(startX + (btnW + gap) * 2, bottomY, btnW, btnH);
        upgradeTowerButton = new Rectangle(startX + (btnW + gap) * 3 + 16, bottomY, 175, btnH);

        // Nút cho màn hình MAIN_MENU
        menuStartButton = new Rectangle(centerX - 120, centerY + 20, 240, 56);

        // Nút cho màn hình PAUSED
        pauseResumeButton = new Rectangle(centerX - 120, centerY - 30, 240, 50);
        pauseRestartButton = new Rectangle(centerX - 120, centerY + 34, 240, 50);
        pauseMenuButton = new Rectangle(centerX - 120, centerY + 98, 240, 50);

        // Nút cho màn hình VICTORY và GAME_OVER
        endRestartButton = new Rectangle(centerX - 210, centerY + 60, 195, 52);
        endMenuButton = new Rectangle(centerX + 15, centerY + 60, 195, 52);
    }

    public void setScreenSize(int width, int height) {
        if (width > 0 && height > 0 && (width != this.screenWidth || height != this.screenHeight)) {
            this.screenWidth = width;
            this.screenHeight = height;
            initButtonBounds();
        }
    }

    public GameState getGameState() {
        return currentState;
    }

    public void setGameState(GameState currentState) {
        if (currentState != null) {
            this.currentState = currentState;
        }
    }

    public UIAction getSelectedTowerAction() {
        return selectedTowerAction;
    }

    public void clearSelectedTowerAction() {
        this.selectedTowerAction = UIAction.NONE;
    }

    /**
     * Tiện ích vẽ khi muốn truyền trực tiếp GameState mới nhất.
     */
    public void draw(Graphics2D g, GameState state) {
        setGameState(state);
        draw(g);
    }

    /**
     * Vẽ toàn bộ giao diện tương ứng với GameState hiện tại.
     */
    public void draw(Graphics2D g) {
        if (g == null) {
            return;
        }
        Graphics2D g2d = (Graphics2D) g.create();
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        switch (currentState) {
            case PLAYING -> drawPlayingHUD(g2d);
            case MAIN_MENU -> drawMainMenu(g2d);
            case PAUSED -> {
                drawPlayingHUD(g2d);
                drawPausedOverlay(g2d);
            }
            case VICTORY -> {
                drawPlayingHUD(g2d);
                drawEndOverlay(g2d, true);
            }
            case GAME_OVER -> {
                drawPlayingHUD(g2d);
                drawEndOverlay(g2d, false);
            }
            default -> {
                // LEVEL_SELECT, SETTINGS được xử lý bởi màn hình khác nếu có
            }
        }

        g2d.dispose();
    }

    /**
     * Vẽ HUD khi đang chơi: máu căn cứ, vàng, wave ở góc trên;
     * bảng mua tháp và nâng cấp tháp ở góc dưới.
     */
    private void drawPlayingHUD(Graphics2D g) {
        // Thanh thông tin góc trên bên trái
        int hudX = 16;
        int hudY = 14;
        int hudW = 540;
        int hudH = 46;

        g.setColor(new Color(18, 26, 22, 200));
        g.fillRoundRect(hudX, hudY, hudW, hudH, 12, 12);
        g.setColor(new Color(196, 166, 98));
        g.setStroke(new BasicStroke(2f));
        g.drawRoundRect(hudX, hudY, hudW, hudH, 12, 12);

        g.setFont(FONT_HUD);

        // Máu căn cứ
        g.setColor(new Color(235, 92, 92));
        g.drawString("Máu: " + economyManager.getBaseHealth(), hudX + 18, hudY + 29);

        // Tiền (Gold)
        g.setColor(new Color(245, 206, 74));
        g.drawString("Vàng: " + economyManager.getGold(), hudX + 165, hudY + 29);

        // Số Wave
        String waveText = "Wave: " + waveManager.getCurrentWave() + "/" + waveManager.getTotalWaves();
        if (waveManager.isCurrentWaveBossWave()) {
            waveText += " (BOSS)";
            g.setColor(new Color(255, 132, 82));
        } else {
            g.setColor(new Color(145, 220, 255));
        }
        g.drawString(waveText, hudX + 320, hudY + 29);

        // Nút Tạm dừng ở góc trên phải
        drawButton(g, pauseButton, "Tạm dừng", null, new Color(64, 78, 70), true, false);

        // Bảng điều khiển mua & nâng cấp tháp ở góc dưới
        int panelX = 12;
        int panelY = screenHeight - 98;
        int panelW = 706;
        int panelH = 86;

        g.setColor(new Color(18, 26, 22, 205));
        g.fillRoundRect(panelX, panelY, panelW, panelH, 14, 14);
        g.setColor(new Color(196, 166, 98));
        g.setStroke(new BasicStroke(2f));
        g.drawRoundRect(panelX, panelY, panelW, panelH, 14, 14);

        int gold = economyManager.getGold();

        drawButton(g, buyBasicButton, "Tháp Cơ Bản", BASIC_TOWER_COST + " Vàng",
                new Color(52, 110, 74), gold >= BASIC_TOWER_COST,
                selectedTowerAction == UIAction.BUY_BASIC_TOWER);

        drawButton(g, buySniperButton, "Tháp Bắn Tỉa", SNIPER_TOWER_COST + " Vàng",
                new Color(48, 96, 132), gold >= SNIPER_TOWER_COST,
                selectedTowerAction == UIAction.BUY_SNIPER_TOWER);

        drawButton(g, buyCannonButton, "Tháp Pháo", CANNON_TOWER_COST + " Vàng",
                new Color(138, 74, 52), gold >= CANNON_TOWER_COST,
                selectedTowerAction == UIAction.BUY_CANNON_TOWER);

        drawButton(g, upgradeTowerButton, "Nâng cấp tháp", UPGRADE_TOWER_COST + " Vàng",
                new Color(156, 118, 36), gold >= UPGRADE_TOWER_COST,
                selectedTowerAction == UIAction.UPGRADE_TOWER);
    }

    /**
     * Vẽ màn hình chính (MENU / MAIN_MENU).
     */
    private void drawMainMenu(Graphics2D g) {
        g.setColor(new Color(15, 24, 20, 235));
        g.fillRect(0, 0, screenWidth, screenHeight);

        int centerX = screenWidth / 2;
        int centerY = screenHeight / 2;

        g.setFont(FONT_TITLE);
        g.setColor(new Color(245, 212, 110));
        drawCenteredString(g, "THỦ THÀNH - TOWER DEFENSE", centerX, centerY - 70);

        g.setFont(FONT_SUBTITLE);
        g.setColor(new Color(220, 226, 220));
        drawCenteredString(g, "Bảo vệ căn cứ trước " + waveManager.getTotalWaves() + " đợt tấn công!",
                centerX, centerY - 22);

        drawButton(g, menuStartButton, "BẮT ĐẦU CHƠI", null, new Color(56, 135, 76), true, false);
    }

    /**
     * Vẽ màn hình thông báo PAUSED.
     */
    private void drawPausedOverlay(Graphics2D g) {
        drawModalBackdrop(g);

        int panelW = 380;
        int panelH = 310;
        int panelX = (screenWidth - panelW) / 2;
        int panelY = (screenHeight - panelH) / 2 + 10;

        drawDialogPanel(g, panelX, panelY, panelW, panelH);

        g.setFont(FONT_TITLE);
        g.setColor(new Color(245, 212, 110));
        drawCenteredString(g, "TẠM DỪNG", screenWidth / 2, panelY + 62);

        drawButton(g, pauseResumeButton, "Tiếp tục", null, new Color(56, 135, 76), true, false);
        drawButton(g, pauseRestartButton, "Chơi lại", null, new Color(165, 118, 42), true, false);
        drawButton(g, pauseMenuButton, "Về Menu", null, new Color(128, 56, 56), true, false);
    }

    /**
     * Vẽ màn hình thông báo VICTORY hoặc GAME_OVER.
     */
    private void drawEndOverlay(Graphics2D g, boolean isVictory) {
        drawModalBackdrop(g);

        int panelW = 500;
        int panelH = 300;
        int panelX = (screenWidth - panelW) / 2;
        int panelY = (screenHeight - panelH) / 2;

        drawDialogPanel(g, panelX, panelY, panelW, panelH);

        int centerX = screenWidth / 2;

        g.setFont(FONT_TITLE);
        g.setColor(isVictory ? new Color(110, 232, 136) : new Color(240, 92, 92));
        drawCenteredString(g, isVictory ? "CHIẾN THẮNG!" : "THẤT BẠI!", centerX, panelY + 72);

        g.setFont(FONT_SUBTITLE);
        g.setColor(new Color(235, 235, 230));
        String summary = isVictory
                ? "Bạn đã vượt qua toàn bộ " + waveManager.getTotalWaves() + " đợt quái!"
                : "Căn cứ đã bị phá hủy ở Wave " + waveManager.getCurrentWave() + "/" + waveManager.getTotalWaves();
        drawCenteredString(g, summary, centerX, panelY + 122);

        g.setFont(FONT_HUD);
        g.setColor(new Color(245, 206, 74));
        drawCenteredString(g,
                "Máu còn lại: " + economyManager.getBaseHealth() + "  |  Vàng: " + economyManager.getGold(),
                centerX, panelY + 162);

        drawButton(g, endRestartButton, "Chơi lại", null, new Color(56, 135, 76), true, false);
        drawButton(g, endMenuButton, "Về Menu", null, new Color(128, 56, 56), true, false);
    }

    /**
     * Xử lý tọa độ chuột bấm vào các nút trên UI theo GameState hiện tại.
     *
     * @param mouseX tọa độ X của chuột
     * @param mouseY tọa độ Y của chuột
     * @return hành động UIAction tương ứng với nút được bấm, hoặc UIAction.NONE nếu không trúng nút nào
     */
    public UIAction handleClick(int mouseX, int mouseY) {
        switch (currentState) {
            case PLAYING -> {
                if (pauseButton.contains(mouseX, mouseY)) {
                    return UIAction.PAUSE_GAME;
                }
                if (buyBasicButton.contains(mouseX, mouseY)) {
                    if (economyManager.getGold() >= BASIC_TOWER_COST) {
                        selectedTowerAction = UIAction.BUY_BASIC_TOWER;
                        // TODO: Gọi logic chọn chế độ đặt Tháp Cơ Bản ở đây hoặc từ GamePanel dựa trên UIAction trả về
                        return UIAction.BUY_BASIC_TOWER;
                    }
                    return UIAction.NONE;
                }
                if (buySniperButton.contains(mouseX, mouseY)) {
                    if (economyManager.getGold() >= SNIPER_TOWER_COST) {
                        selectedTowerAction = UIAction.BUY_SNIPER_TOWER;
                        // TODO: Gọi logic chọn chế độ đặt Tháp Bắn Tỉa
                        return UIAction.BUY_SNIPER_TOWER;
                    }
                    return UIAction.NONE;
                }
                if (buyCannonButton.contains(mouseX, mouseY)) {
                    if (economyManager.getGold() >= CANNON_TOWER_COST) {
                        selectedTowerAction = UIAction.BUY_CANNON_TOWER;
                        // TODO: Gọi logic chọn chế độ đặt Tháp Pháo
                        return UIAction.BUY_CANNON_TOWER;
                    }
                    return UIAction.NONE;
                }
                if (upgradeTowerButton.contains(mouseX, mouseY)) {
                    if (economyManager.getGold() >= UPGRADE_TOWER_COST) {
                        selectedTowerAction = UIAction.UPGRADE_TOWER;
                        // TODO: Gọi logic nâng cấp tháp đang chọn và trừ vàng bằng economyManager.spendGold(UPGRADE_TOWER_COST)
                        return UIAction.UPGRADE_TOWER;
                    }
                    return UIAction.NONE;
                }
            }
            case MAIN_MENU -> {
                if (menuStartButton.contains(mouseX, mouseY)) {
                    return UIAction.START_GAME;
                }
            }
            case PAUSED -> {
                if (pauseResumeButton.contains(mouseX, mouseY)) {
                    return UIAction.RESUME_GAME;
                }
                if (pauseRestartButton.contains(mouseX, mouseY)) {
                    return UIAction.RESTART_GAME;
                }
                if (pauseMenuButton.contains(mouseX, mouseY)) {
                    return UIAction.RETURN_MENU;
                }
            }
            case VICTORY, GAME_OVER -> {
                if (endRestartButton.contains(mouseX, mouseY)) {
                    return UIAction.RESTART_GAME;
                }
                if (endMenuButton.contains(mouseX, mouseY)) {
                    return UIAction.RETURN_MENU;
                }
            }
            default -> {
                return UIAction.NONE;
            }
        }
        return UIAction.NONE;
    }

    private void drawModalBackdrop(Graphics2D g) {
        g.setColor(new Color(8, 12, 10, 175));
        g.fillRect(0, 0, screenWidth, screenHeight);
    }

    private void drawDialogPanel(Graphics2D g, int x, int y, int w, int h) {
        g.setColor(new Color(26, 36, 30, 240));
        g.fillRoundRect(x, y, w, h, 18, 18);
        g.setColor(new Color(204, 174, 104));
        g.setStroke(new BasicStroke(2.5f));
        g.drawRoundRect(x, y, w, h, 18, 18);
    }

    private void drawButton(Graphics2D g, Rectangle rect, String label, String subLabel,
                            Color baseColor, boolean enabled, boolean selected) {
        Color fill = enabled ? baseColor : new Color(68, 72, 70);
        g.setColor(fill);
        g.fillRoundRect(rect.x, rect.y, rect.width, rect.height, 10, 10);

        g.setColor(selected ? new Color(255, 232, 110) : (enabled ? new Color(220, 200, 145) : new Color(110, 115, 112)));
        g.setStroke(new BasicStroke(selected ? 3f : 1.8f));
        g.drawRoundRect(rect.x, rect.y, rect.width, rect.height, 10, 10);

        g.setFont(FONT_BUTTON);
        g.setColor(enabled ? Color.WHITE : new Color(175, 178, 175));
        int centerX = rect.x + rect.width / 2;

        if (subLabel == null || subLabel.isEmpty()) {
            FontMetrics fm = g.getFontMetrics();
            int textY = rect.y + (rect.height - fm.getHeight()) / 2 + fm.getAscent();
            drawCenteredString(g, label, centerX, textY);
        } else {
            drawCenteredString(g, label, centerX, rect.y + 27);
            g.setFont(FONT_SMALL);
            g.setColor(enabled ? new Color(250, 224, 120) : new Color(150, 150, 150));
            drawCenteredString(g, subLabel, centerX, rect.y + 50);
        }
    }

    private void drawCenteredString(Graphics2D g, String text, int centerX, int baselineY) {
        FontMetrics fm = g.getFontMetrics();
        int textWidth = fm.stringWidth(text);
        g.drawString(text, centerX - textWidth / 2, baselineY);
    }
}
