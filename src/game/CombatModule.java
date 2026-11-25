package game;

import entities.Enemy;
import entities.EnemyType;
import entities.Projectile;
import entities.Tower;
import entities.TowerType;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import map.GameMap;
import map.Path;
import map.TowerSlot;

public final class CombatModule implements GameModule {
    private static final Color PANEL = new Color(20, 32, 25, 225);
    private static final Color TEXT = new Color(245, 229, 188);
    private static final Color ENEMY_COLOR = new Color(185, 71, 54);
    private static final int STARTING_GOLD = 180;
    private static final int STARTING_BASE_HEALTH = 10;
    private static final int TOTAL_WAVES = 8;
    private static final int EARLY_WAVE_ENEMIES = 8;
    private static final int MIDDLE_WAVE_ENEMIES = 18;
    private static final int FINAL_WAVE_ENEMIES = 30;
    private static final double INTERMISSION_SECONDS = 5;
    private static final int MAX_CONCURRENT_BUILDS = 3;
    private static final int MAX_HARD_TOWERS = 8;
    private static final int NORMAL_TRENCH_POST_LIMIT = 5;
    private static final int HARD_TRENCH_POST_LIMIT = 4;
    private static final int HARD_MACHINE_GUN_LIMIT = 3;
    private static final int HARD_MORTAR_LIMIT = 2;
    private static final int HARD_ARTILLERY_LIMIT = 1;
    private static final double FIRST_WAVE_WARNING_SECONDS = 5;

    private final Game game;
    private final Map<String, Tower> towers = new LinkedHashMap<>();
    private final Map<String, Construction> constructions = new LinkedHashMap<>();
    private final List<Enemy> enemies = new ArrayList<>();
    private final List<Projectile> projectiles = new ArrayList<>();
    private GameMap map;
    private Tower selectedTower;
    private TowerType selectedBuildType = TowerType.TRENCH_POST;
    private int gold;
    private int baseHealth;
    private int kills;
    private int spawned;
    private int wave;
    private int spawnedThisWave;
    private double spawnTimer;
    private double spawnInterval = 1.35;
    private double intermissionTimer;
    private double firstWaveCountdown;
    private String message = "";

    private static final class Construction {
        private final Tower tower;
        private final double totalSeconds;
        private double remainingSeconds;

        private Construction(Tower tower) {
            this.tower = tower;
            totalSeconds = tower.getType().getBuildSeconds();
            remainingSeconds = totalSeconds;
        }
    }

    public CombatModule(Game game) {
        if (game == null) {
            throw new IllegalArgumentException("Game must not be null");
        }
        this.game = game;
    }

    @Override
    public void onMapStarted(GameMap map) {
        if (map == null) {
            throw new IllegalArgumentException("Map must not be null");
        }
        this.map = map;
        towers.clear();
        enemies.clear();
        projectiles.clear();
        selectedTower = null;
        selectedBuildType = TowerType.TRENCH_POST;
        gold = STARTING_GOLD;
        baseHealth = STARTING_BASE_HEALTH;
        kills = 0;
        spawned = 0;
        wave = 1;
        spawnedThisWave = 0;
        spawnTimer = 0;
        intermissionTimer = 0;
        firstWaveCountdown = FIRST_WAVE_WARNING_SECONDS;
        switch (game.getDifficulty()) {
            case EASY:
                spawnInterval = 1.7;
                break;
            case HARD:
                spawnInterval = 1.0;
                break;
            default:
                spawnInterval = 1.35;
                break;
        }
        message = "Chọn loại tháp bằng phím 1-4, rồi bấm vào bệ trống.";
    }

    @Override
    public void onSessionEnded() {
        for (Tower tower : towers.values()) {
            tower.getSlot().release();
        }
        for (Construction construction : constructions.values()) {
            construction.tower.getSlot().release();
        }
        towers.clear();
        constructions.clear();
        enemies.clear();
        projectiles.clear();
        selectedTower = null;
        map = null;
    }

    @Override
    public int getEnemyCount() {
        return enemies.size();
    }

    @Override
    public void update(double deltaSeconds) {
        if (map == null) {
            return;
        }
        if (!Double.isFinite(deltaSeconds) || deltaSeconds < 0) {
            throw new IllegalArgumentException("Invalid time");
        }
        if (baseHealth <= 0) {
            game.finishGame(GameState.GAME_OVER);
            return;
        }

        updateConstructions(deltaSeconds);
        firstWaveCountdown = Math.max(0, firstWaveCountdown - deltaSeconds);

        int waveEnemyLimit = getEnemyLimitForWave(wave);
        if (firstWaveCountdown == 0 && spawnedThisWave < waveEnemyLimit) {
            spawnTimer -= deltaSeconds;
            while (spawnTimer <= 0 && spawnedThisWave < waveEnemyLimit) {
                spawnEnemy();
                spawnTimer += spawnInterval;
            }
        }

        for (Enemy enemy : enemies) {
            enemy.update(deltaSeconds);
        }
        Iterator<Enemy> enemyIterator = enemies.iterator();
        while (enemyIterator.hasNext()) {
            Enemy enemy = enemyIterator.next();
            if (enemy.hasReachedEnd()) {
                baseHealth = Math.max(0, baseHealth - 1);
                enemyIterator.remove();
            }
        }

        for (Tower tower : towers.values()) {
            Projectile projectile = tower.update(deltaSeconds, enemies);
            if (projectile != null) {
                projectiles.add(projectile);
            }
        }
        Iterator<Projectile> projectileIterator = projectiles.iterator();
        while (projectileIterator.hasNext()) {
            if (projectileIterator.next().update(deltaSeconds, enemies)) {
                projectileIterator.remove();
            }
        }

        enemyIterator = enemies.iterator();
        while (enemyIterator.hasNext()) {
            Enemy enemy = enemyIterator.next();
            if (enemy.isDead()) {
                gold += enemy.getReward();
                kills++;
                enemyIterator.remove();
            }
        }

        if (baseHealth <= 0) {
            game.finishGame(GameState.GAME_OVER);
            return;
        }
        if (spawnedThisWave == waveEnemyLimit && enemies.isEmpty()) {
            if (wave == TOTAL_WAVES) {
                game.finishGame(GameState.VICTORY);
            } else {
                intermissionTimer += deltaSeconds;
                message = "Đợt " + wave + " đã bị đẩy lùi.";
                if (intermissionTimer >= INTERMISSION_SECONDS) {
                    wave++;
                    spawnedThisWave = 0;
                    spawnTimer = 0;
                    intermissionTimer = 0;
                    message = "Đợt " + wave + " bắt đầu.";
                }
            }
        } else {
            intermissionTimer = 0;
        }
    }

    private void spawnEnemy() {
        if (map.getPaths().isEmpty()) {
            throw new IllegalStateException("The selected map has no enemy paths");
        }
        Path path = map.getPaths().get(spawned % map.getPaths().size());
        EnemyType[] types = EnemyType.values();
        EnemyType type = types[spawned % types.length];
        enemies.add(new Enemy(type, path));
        spawned++;
        spawnedThisWave++;
    }

    private static int getEnemyLimitForWave(int wave) {
        if (wave <= 3) {
            return EARLY_WAVE_ENEMIES;
        }
        if (wave <= 7) {
            return MIDDLE_WAVE_ENEMIES;
        }
        return FINAL_WAVE_ENEMIES;
    }

    private String getTowerLimitMessage(TowerType type) {
        if (game.getDifficulty() == Difficulty.HARD) {
            if (getCurrentTowerCount() >= MAX_HARD_TOWERS) {
                return "Chế độ Khó chỉ cho phép tối đa " + MAX_HARD_TOWERS
                    + " tháp tổng cộng.";
            }
        }
        if (game.getDifficulty() == Difficulty.EASY) {
            return null;
        }

        int limit = getTowerTypeLimit(type);
        if (getTowerCount(type) >= limit) {
            String difficultyName = game.getDifficulty() == Difficulty.HARD ? "Khó" : "Thường";
            return "Chế độ " + difficultyName + " giới hạn " + type.getDisplayName() + " ở "
                + limit + " tháp.";
        }
        return null;
    }

    private int getTowerTypeLimit(TowerType type) {
        if (game.getDifficulty() == Difficulty.HARD) {
            switch (type) {
                case TRENCH_POST:
                    return HARD_TRENCH_POST_LIMIT;
                case MACHINE_GUN:
                    return HARD_MACHINE_GUN_LIMIT;
                case MORTAR_82:
                    return HARD_MORTAR_LIMIT;
                case ARTILLERY_105:
                    return HARD_ARTILLERY_LIMIT;
                default:
                    throw new IllegalStateException("Unsupported tower type: " + type);
            }
        }
        switch (type) {
            case TRENCH_POST:
                return NORMAL_TRENCH_POST_LIMIT;
            case MACHINE_GUN:
            case MORTAR_82:
                return 3;
            case ARTILLERY_105:
                return 2;
            default:
                throw new IllegalStateException("Unsupported tower type: " + type);
        }
    }

    private int getCurrentTowerCount() {
        return towers.size() + constructions.size();
    }

    private int getTowerCount(TowerType type) {
        int count = 0;
        for (Tower tower : towers.values()) {
            if (tower.getType() == type) {
                count++;
            }
        }
        for (Construction construction : constructions.values()) {
            if (construction.tower.getType() == type) {
                count++;
            }
        }
        return count;
    }

    private void updateConstructions(double deltaSeconds) {
        Iterator<Map.Entry<String, Construction>> iterator = constructions.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<String, Construction> entry = iterator.next();
            Construction construction = entry.getValue();
            construction.remainingSeconds = Math.max(0,
                construction.remainingSeconds - deltaSeconds);
            if (construction.remainingSeconds == 0) {
                Tower tower = construction.tower;
                towers.put(entry.getKey(), tower);
                if (tower.getSlot().canBuildBarracks()) {
                    tower.getSlot().release();
                }
                iterator.remove();
                message = "Đã xây xong " + tower.getType().getDisplayName() + ".";
            }
        }
    }

    @Override
    public void onSlotSelected(TowerSlot slot) {
        selectedTower = null;
        if (slot == null || map == null || !map.getTowerSlots().contains(slot)) {
            return;
        }
        Tower existing = towers.get(slot.getId());
        if (existing != null) {
            selectedTower = existing;
            message = "Đã chọn " + existing.getType().getDisplayName() + " cấp "
                + existing.getLevel() + "; nâng cấp " + existing.getUpgradeCost() + " vàng.";
            return;
        }
        Construction construction = constructions.get(slot.getId());
        if (construction != null) {
            message = "Đang xây " + construction.tower.getType().getDisplayName() + ".";
            return;
        }
        if (slot.isOccupied()) {
            message = "Bệ này đã có công trình.";
            return;
        }
        if (constructions.size() >= MAX_CONCURRENT_BUILDS) {
            message = "Chỉ có thể xây tối đa 3 tháp cùng lúc.";
            return;
        }
        String towerLimitMessage = getTowerLimitMessage(selectedBuildType);
        if (towerLimitMessage != null) {
            message = towerLimitMessage;
            return;
        }
        if (gold < selectedBuildType.getCost()) {
            message = "Không đủ vàng mua " + selectedBuildType.getDisplayName() + ".";
            return;
        }
        if (!slot.occupy()) {
            message = "Bệ này đã có công trình.";
            return;
        }
        Tower tower = new Tower(slot, selectedBuildType);
        constructions.put(slot.getId(), new Construction(tower));
        gold -= selectedBuildType.getCost();
        message = "Bắt đầu xây " + selectedBuildType.getDisplayName() + " ("
            + selectedBuildType.getBuildSeconds() + " giây).";
    }

    @Override
    public boolean onPointerPressed(Point2D.Double point, int button) {
        if (map == null || button != MouseEvent.BUTTON3) {
            return false;
        }
        TowerSlot slot = map.findSlot(point);
        if (slot == null) {
            return false;
        }
        Construction construction = constructions.remove(slot.getId());
        if (construction != null) {
            slot.release();
            gold += construction.tower.getType().getCost();
            message = "Đã hủy xây tháp, hoàn lại toàn bộ vàng.";
            return true;
        }
        Tower tower = towers.remove(slot.getId());
        if (tower == null) {
            return false;
        }
        gold += tower.getType().getCost() / 2;
        if (!slot.canBuildBarracks()) {
            slot.release();
        }
        if (selectedTower == tower) {
            selectedTower = null;
        }
        message = "Đã bán tháp, nhận lại một nửa giá xây.";
        return true;
    }

    @Override
    public boolean onKeyPressed(int keyCode) {
        if (game.isDebug() && (keyCode == KeyEvent.VK_3 || keyCode == KeyEvent.VK_4)) {
            return false;
        }
        TowerType requestedType = TowerType.forKey(keyCode);
        if (requestedType != null) {
            selectedBuildType = requestedType;
            message = "Đã chọn " + requestedType.getDisplayName() + " ("
                + requestedType.getCost() + " vàng).";
            return true;
        }
        if (selectedTower == null) {
            return false;
        }
        if (keyCode == KeyEvent.VK_U) {
            if (selectedTower.getLevel() >= 3) {
                message = "Tháp đã đạt cấp tối đa.";
                return true;
            }
            int cost = selectedTower.getUpgradeCost();
            if (gold < cost) {
                message = "Không đủ vàng nâng cấp.";
            } else if (!selectedTower.upgrade()) {
                message = "Tháp đã đạt cấp tối đa.";
            } else {
                gold -= cost;
                message = "Đã nâng tháp lên cấp " + selectedTower.getLevel() + ".";
            }
            return true;
        }
        if (keyCode == KeyEvent.VK_X) {
            TowerSlot slot = selectedTower.getSlot();
            int refund = selectedTower.getType().getCost() / 2;
            towers.remove(slot.getId());
            if (!slot.canBuildBarracks()) {
                slot.release();
            }
            selectedTower = null;
            gold += refund;
            message = "Đã bán tháp, nhận lại một nửa giá xây.";
            return true;
        }
        return false;
    }

    @Override
    public void renderWorld(Graphics2D graphics) {
        for (Tower tower : towers.values()) {
            Point2D.Double position = tower.getSlot().getPosition();
            Color towerColor = tower.getType().getColor();
            if (tower == selectedTower) {
                graphics.setColor(new Color(towerColor.getRed(), towerColor.getGreen(),
                    towerColor.getBlue(), 58));
                graphics.fill(new Ellipse2D.Double(position.x - tower.getRange(),
                    position.y - tower.getRange(), tower.getRange() * 2, tower.getRange() * 2));
            }
            graphics.setColor(new Color(31, 39, 31));
            graphics.fillOval((int) position.x - 15, (int) position.y - 11, 30, 22);
            graphics.setColor(towerColor);
            switch (tower.getType()) {
                case TRENCH_POST:
                    graphics.fillOval((int) position.x - 10, (int) position.y - 15, 20, 20);
                    graphics.setColor(new Color(47, 57, 43));
                    graphics.setStroke(new BasicStroke(4));
                    graphics.drawLine((int) position.x, (int) position.y - 5,
                        (int) position.x + 10, (int) position.y - 9);
                    break;
                case MACHINE_GUN:
                    graphics.fillRoundRect((int) position.x - 13, (int) position.y - 10, 25, 13, 5, 5);
                    graphics.setColor(new Color(47, 57, 43));
                    graphics.setStroke(new BasicStroke(3));
                    graphics.drawLine((int) position.x + 3, (int) position.y - 8,
                        (int) position.x + 14, (int) position.y - 10);
                    break;
                case MORTAR_82:
                    graphics.fillOval((int) position.x - 10, (int) position.y - 11, 20, 13);
                    graphics.setColor(new Color(47, 57, 43));
                    graphics.setStroke(new BasicStroke(5));
                    graphics.drawLine((int) position.x, (int) position.y - 7,
                        (int) position.x + 5, (int) position.y - 18);
                    break;
                case ARTILLERY_105:
                    graphics.fillOval((int) position.x - 10, (int) position.y - 12, 8, 8);
                    graphics.fillOval((int) position.x + 3, (int) position.y - 12, 8, 8);
                    graphics.setColor(new Color(47, 57, 43));
                    graphics.setStroke(new BasicStroke(5));
                    graphics.drawLine((int) position.x - 4, (int) position.y - 8,
                        (int) position.x + 15, (int) position.y - 15);
                    break;
                default:
                    throw new IllegalStateException("Unsupported tower type: " + tower.getType());
            }
            graphics.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 10));
            graphics.setColor(Color.WHITE);
            graphics.drawString(tower.getType().getShortName() + tower.getLevel(),
                (int) position.x - 10, (int) position.y + 22);
        }

        for (Enemy enemy : enemies) {
            int x = (int) Math.round(enemy.getX());
            int y = (int) Math.round(enemy.getY());
            graphics.setColor(new Color(20, 25, 20, 190));
            graphics.fillOval(x - 10, y - 10, 20, 20);
            graphics.setColor(ENEMY_COLOR);
            graphics.fillOval(x - 7, y - 8, 14, 14);
            int barWidth = 28;
            graphics.setColor(Color.DARK_GRAY);
            graphics.fillRect(x - barWidth / 2, y - 16, barWidth, 4);
            graphics.setColor(new Color(100, 205, 105));
            graphics.fillRect(x - barWidth / 2, y - 16,
                Math.max(0, barWidth * enemy.getHp() / enemy.getMaxHp()), 4);
        }

        for (Projectile projectile : projectiles) {
            graphics.setColor(projectile.getType().getColor());
            graphics.fillOval((int) projectile.getX() - 4, (int) projectile.getY() - 4, 8, 8);
        }

        for (Construction construction : constructions.values()) {
            Point2D.Double position = construction.tower.getSlot().getPosition();
            int x = (int) Math.round(position.x);
            int y = (int) Math.round(position.y);
            int barWidth = 54;
            int barHeight = 7;
            int barX = x - barWidth / 2;
            int barY = y - 31;
            double progress = 1 - construction.remainingSeconds / construction.totalSeconds;

            int tenths = (int) Math.ceil(construction.remainingSeconds * 10);
            String timer = "Còn lại: " + tenths / 10 + "," + tenths % 10 + " giây";
            graphics.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 10));
            int labelWidth = graphics.getFontMetrics().stringWidth(timer);
            int labelX = x - labelWidth / 2;
            graphics.setColor(new Color(18, 22, 18, 225));
            graphics.fillRoundRect(labelX - 5, barY - 20, labelWidth + 10, 34, 7, 7);
            graphics.setColor(TEXT);
            graphics.drawString(timer, labelX, barY - 7);
            graphics.setColor(new Color(59, 49, 34));
            graphics.fillRoundRect(barX, barY, barWidth, barHeight, 5, 5);
            graphics.setColor(new Color(230, 190, 101));
            graphics.fillRoundRect(barX, barY, (int) Math.round(barWidth * progress),
                barHeight, 5, 5);

        }
    }

    @Override
    public void renderOverlay(Graphics2D graphics) {
        drawBuildHud(graphics);
        drawBaseHealthHud(graphics);
        drawCombatStatsHud(graphics);

        if (firstWaveCountdown > 0) {
            graphics.setColor(new Color(18, 24, 21, 232));
            graphics.fillRoundRect(350, 280, 580, 132, 18, 18);
            graphics.setColor(new Color(224, 185, 112));
            graphics.setStroke(new BasicStroke(2));
            graphics.drawRoundRect(350, 280, 580, 132, 18, 18);
            graphics.setColor(TEXT);
            graphics.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 25));
            String warning = "Kẻ địch chuẩn bị tấn công";
            graphics.drawString(warning,
                (GameMap.WIDTH - graphics.getFontMetrics().stringWidth(warning)) / 2, 332);
            graphics.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 19));
            String countdown = "Wave 1 bắt đầu sau "
                + (int) Math.ceil(firstWaveCountdown) + " giây";
            graphics.drawString(countdown,
                (GameMap.WIDTH - graphics.getFontMetrics().stringWidth(countdown)) / 2, 372);
        }
        if (baseHealth == 0) {
            graphics.setColor(new Color(30, 20, 18, 210));
            graphics.fillRoundRect(460, 315, 360, 84, 16, 16);
            graphics.setColor(new Color(255, 205, 153));
            graphics.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 30));
            graphics.drawString("Thất bại", 585, 367);
        }
    }

    private void drawBuildHud(Graphics2D graphics) {
        graphics.setColor(PANEL);
        graphics.fillRoundRect(18, 18, 450, 116, 14, 14);
        graphics.setColor(TEXT);
        graphics.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
        graphics.drawString("Xây tháp · Đang chọn: " + selectedBuildType.getDisplayName(), 34, 41);
        graphics.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        graphics.drawString("[1] Hỏa điểm 60  [2] Trung liên 85  [3] Cối 82 mm 130  [4] Pháo 105 mm 200",
            34, 60);
        graphics.drawString("Chuột trái để xây · U: nâng cấp · X: bán tháp",
            34, 79);
        graphics.drawString(message, 34, 98);
        graphics.drawString(getTowerLimitSummary(), 34, 117);
    }

    private String getTowerLimitSummary() {
        if (game.getDifficulty() == Difficulty.EASY) {
            return "Không giới hạn số tháp";
        }
        String difficultyName = game.getDifficulty() == Difficulty.HARD ? "Khó" : "Thường";
        String summary = " Hỏa điểm "
            + getTowerCount(TowerType.TRENCH_POST) + "/"
            + getTowerTypeLimit(TowerType.TRENCH_POST) + " · Trung liên "
            + getTowerCount(TowerType.MACHINE_GUN) + "/"
            + getTowerTypeLimit(TowerType.MACHINE_GUN) + " · Cối 82 mm "
            + getTowerCount(TowerType.MORTAR_82) + "/"
            + getTowerTypeLimit(TowerType.MORTAR_82) + " · Pháo 105 mm "
            + getTowerCount(TowerType.ARTILLERY_105) + "/"
            + getTowerTypeLimit(TowerType.ARTILLERY_105);
        if (game.getDifficulty() == Difficulty.HARD) {
            summary += " · Tổng " + getCurrentTowerCount() + "/" + MAX_HARD_TOWERS;
        }
        return summary;
    }

    private void drawBaseHealthHud(Graphics2D graphics) {
        if (map == null || map.getPaths().isEmpty()) {
            return;
        }
        Point2D.Double goal = map.getPaths().get(0).getEnd();
        int panelWidth = 220;
        int panelHeight = 56;
        int panelX = Math.max(8, Math.min(GameMap.WIDTH - panelWidth - 8,
            (int) Math.round(goal.x) - panelWidth / 2 + 27));
        int panelY = Math.max(8, (int) Math.round(goal.y) - panelHeight - 80);
        int healthX = panelX + 12;
        int healthY = panelY + 29;
        int healthWidth = panelWidth - 24;
        int healthHeight = 13;
        double healthRatio = baseHealth / (double) STARTING_BASE_HEALTH;

        graphics.setColor(PANEL);
        graphics.fillRoundRect(panelX, panelY, panelWidth, panelHeight, 12, 12);
        graphics.setColor(TEXT);
        graphics.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
        graphics.drawString("Căn cứ", panelX + 12, panelY + 19);
        graphics.drawString(baseHealth + "/" + STARTING_BASE_HEALTH,
            panelX + panelWidth - 48, panelY + 19);
        graphics.setColor(new Color(55, 39, 32));
        graphics.fillRoundRect(healthX, healthY, healthWidth, healthHeight, 7, 7);
        if (baseHealth > 0) {
            graphics.setColor(healthRatio > 0.5 ? new Color(103, 176, 88)
                : healthRatio > 0.25 ? new Color(224, 169, 67) : new Color(202, 74, 58));
            graphics.fillRoundRect(healthX, healthY,
                (int) Math.round(healthWidth * healthRatio), healthHeight, 7, 7);
        }
        graphics.setColor(new Color(224, 210, 170));
        graphics.drawRoundRect(healthX, healthY, healthWidth, healthHeight, 7, 7);
    }

    private void drawCombatStatsHud(Graphics2D graphics) {
        int panelWidth = 250;
        int panelHeight = 140;
        int panelX = GameMap.WIDTH - panelWidth - 18;
        int panelY = GameMap.HEIGHT - panelHeight - 18;

        graphics.setColor(PANEL);
        graphics.fillRoundRect(panelX, panelY, panelWidth, panelHeight, 14, 14);
        graphics.setColor(TEXT);
        graphics.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 18));
        graphics.drawString("Vàng: " + gold, panelX + 14, panelY + 27);
        graphics.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        String difficultyName = game.getDifficulty() == Difficulty.HARD ? "Khó"
            : game.getDifficulty() == Difficulty.EASY ? "Dễ" : "Thường";
        graphics.drawString("Đợt " + wave + "/" + TOTAL_WAVES
            + " · Độ khó: " + difficultyName, panelX + 14, panelY + 53);
        graphics.drawString("Quái xuất hiện: " + spawnedThisWave + "/"
            + getEnemyLimitForWave(wave), panelX + 14, panelY + 77);
        graphics.drawString("Trên đường: " + enemies.size(), panelX + 14, panelY + 101);
        graphics.drawString("Đã hạ: " + kills, panelX + 14, panelY + 125);
    }
}
