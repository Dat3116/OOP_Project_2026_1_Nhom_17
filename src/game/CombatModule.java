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
    private static final int STARTING_LIVES = 20;

    private final Game game;
    private final Map<String, Tower> towers = new LinkedHashMap<>();
    private final List<Enemy> enemies = new ArrayList<>();
    private final List<Projectile> projectiles = new ArrayList<>();
    private GameMap map;
    private Tower selectedTower;
    private TowerType selectedBuildType = TowerType.TRENCH_POST;
    private int gold;
    private int lives;
    private int kills;
    private int spawned;
    private double spawnTimer;
    private double spawnInterval = 1.35;
    private String message = "";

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
        lives = STARTING_LIVES;
        kills = 0;
        spawned = 0;
        spawnTimer = 0;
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
        towers.clear();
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
        if (lives > 0) {
            spawnTimer -= deltaSeconds;
            while (spawnTimer <= 0) {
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
                lives = Math.max(0, lives - 1);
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
        if (gold < selectedBuildType.getCost()) {
            message = "Không đủ vàng mua " + selectedBuildType.getDisplayName() + ".";
            return;
        }
        if (slot.isOccupied() || (!slot.canBuildBarracks() && !slot.occupy())) {
            message = "Bệ này đã có công trình.";
            return;
        }
        Tower tower = new Tower(slot, selectedBuildType);
        towers.put(slot.getId(), tower);
        selectedTower = tower;
        gold -= selectedBuildType.getCost();
        message = "Đã xây " + selectedBuildType.getDisplayName() + ".";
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
    }

    @Override
    public void renderOverlay(Graphics2D graphics) {
        graphics.setColor(PANEL);
        graphics.fillRoundRect(18, 18, 690, 106, 14, 14);
        graphics.setColor(TEXT);
        graphics.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 17));
        graphics.drawString("Mạng: " + lives + "    Vàng: " + gold + "    Hạ: " + kills, 34, 47);
        int wave = spawned / 8 + 1;
        graphics.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        graphics.drawString("Đợt " + wave + "    Quái: " + enemies.size(), 34, 70);
        graphics.drawString("[1] Hỏa điểm 60  [2] Trung liên 85  [3] Cối 82 mm 130  [4] Pháo 105 mm 200", 34, 88);
        graphics.drawString("Xây: " + selectedBuildType.getDisplayName()
            + " · bấm bệ · U nâng cấp · X bán · " + message, 34, 107);
        if (lives == 0) {
            graphics.setColor(new Color(30, 20, 18, 210));
            graphics.fillRoundRect(460, 315, 360, 84, 16, 16);
            graphics.setColor(new Color(255, 205, 153));
            graphics.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 30));
            graphics.drawString("Thất bại", 585, 367);
        }
    }
}
