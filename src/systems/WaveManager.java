package systems;

import game.GameState;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;

/**
 * Quản lý các đợt quái (wave), bao gồm đợt xuất hiện Boss,
 * thời gian sinh quái, kết nối với EconomyManager và kiểm tra điều kiện thắng/thua.
 *
 * TODO: Khi class Enemy (và BossEnemy nếu có) đã hoàn thiện,
 * hãy import class Enemy và thay kiểu Object trong danh sách enemies thành Enemy.
 */
public class WaveManager {
    private static final int DEFAULT_TOTAL_WAVES = 5;
    private static final double DEFAULT_SPAWN_INTERVAL = 1.2;
    private static final double DEFAULT_TIME_BETWEEN_WAVES = 5.0;
    private static final int WAVE_CLEAR_BONUS_GOLD = 25;

    private final EconomyManager economyManager;

    // TODO: Đổi List<Object> thành List<Enemy> khi class Enemy đã sẵn sàng
    private final List<Object> enemies;

    private int currentWave;
    private final int totalWaves;

    private boolean waveInProgress;
    private int enemiesToSpawn;
    private boolean bossToSpawn;

    private double spawnInterval;
    private double spawnTimer;
    private double timeBetweenWaves;
    private double waveDelayTimer;

    public WaveManager(EconomyManager economyManager) {
        this(economyManager, new ArrayList<>(), DEFAULT_TOTAL_WAVES);
    }

    public WaveManager(EconomyManager economyManager, int totalWaves) {
        this(economyManager, new ArrayList<>(), totalWaves);
    }

    // TODO: Đổi List<Object> thành List<Enemy> khi class Enemy đã sẵn sàng
    public WaveManager(EconomyManager economyManager, List<Object> enemies, int totalWaves) {
        if (economyManager == null) {
            throw new IllegalArgumentException("EconomyManager không được null");
        }
        this.economyManager = economyManager;
        this.enemies = (enemies != null) ? enemies : new ArrayList<>();
        this.totalWaves = Math.max(1, totalWaves);
        this.currentWave = 0;
        this.waveInProgress = false;
        this.enemiesToSpawn = 0;
        this.bossToSpawn = false;
        this.spawnInterval = DEFAULT_SPAWN_INTERVAL;
        this.spawnTimer = 0.0;
        this.timeBetweenWaves = DEFAULT_TIME_BETWEEN_WAVES;
        this.waveDelayTimer = 0.0;
    }

    /**
     * Bắt đầu đợt quái tiếp theo nếu vẫn còn wave chưa chạy.
     */
    public boolean startNextWave() {
        if (waveInProgress || currentWave >= totalWaves || isGameOver()) {
            return false;
        }
        currentWave++;
        enemiesToSpawn = calculateEnemyCount(currentWave);
        bossToSpawn = isBossWave(currentWave);
        spawnTimer = 0.0;
        waveDelayTimer = 0.0;
        waveInProgress = true;
        return true;
    }

    /**
     * Cập nhật bộ đếm sinh quái, danh sách quái và trạng thái đợt quái mỗi khung hình.
     *
     * @param deltaTime thời gian trôi qua giữa 2 frame (tính bằng giây)
     */
    public void update(double deltaTime) {
        if (deltaTime <= 0 || isGameOver() || isVictory()) {
            return;
        }

        if (!waveInProgress) {
            if (currentWave < totalWaves) {
                waveDelayTimer += deltaTime;
                if (waveDelayTimer >= timeBetweenWaves) {
                    startNextWave();
                }
            }
            return;
        }

        // Xử lý thời gian sinh quái trong đợt hiện tại
        if (enemiesToSpawn > 0 || bossToSpawn) {
            spawnTimer += deltaTime;
            if (spawnTimer >= spawnInterval) {
                spawnTimer -= spawnInterval;
                if (enemiesToSpawn > 0) {
                    spawnEnemy(false);
                    enemiesToSpawn--;
                } else if (bossToSpawn) {
                    spawnEnemy(true);
                    bossToSpawn = false;
                }
            }
        }

        // Cập nhật toàn bộ quái đang hoạt động trên bản đồ
        updateEnemies(deltaTime);

        // Kiểm tra đã dọn sạch đợt hiện tại hay chưa
        if (enemiesToSpawn <= 0 && !bossToSpawn && enemies.isEmpty()) {
            waveInProgress = false;
            waveDelayTimer = 0.0;
            economyManager.addGold(WAVE_CLEAR_BONUS_GOLD);
        }
    }

    /**
     * Sinh 1 quái thường hoặc Boss và thêm vào danh sách enemies.
     */
    private void spawnEnemy(boolean isBoss) {
        Object enemy = createEnemy(isBoss);
        if (enemy != null) {
            enemies.add(enemy);
        }
    }

    /**
     * Tạo đối tượng Enemy cho đợt hiện tại.
     * TODO: Thay nội dung hàm này bằng việc khởi tạo Enemy / BossEnemy thực tế khi class Enemy hoàn thiện.
     *
     * Ví dụ:
     *   if (isBoss) {
     *       return new BossEnemy(currentWave, spawnPoint);
     *   }
     *   return new NormalEnemy(currentWave, spawnPoint);
     */
    protected Object createEnemy(boolean isBoss) {
        // TODO: Gọi constructor của Enemy / BossEnemy tại đây
        return null;
    }

    /**
     * Cập nhật di chuyển/trạng thái của từng Enemy và xử lý khi quái chết hoặc chạm căn cứ.
     */
    private void updateEnemies(double deltaTime) {
        Iterator<Object> iterator = enemies.iterator();
        while (iterator.hasNext()) {
            Object enemy = iterator.next();

            // TODO: Khi class Enemy hoàn thiện, bỏ comment và gọi các hàm tương ứng của Enemy:
            // enemy.update(deltaTime);
            //
            // if (enemy.isDead()) {
            //     economyManager.addGold(enemy.getRewardGold());
            //     iterator.remove();
            // } else if (enemy.hasReachedBase()) {
            //     economyManager.takeDamage(enemy.getDamageToBase());
            //     iterator.remove();
            // }
            if (enemy == null) {
                iterator.remove();
            }
        }
    }

    /**
     * Gọi hàm này từ bên ngoài (ví dụ Tower/Projectile) khi 1 quái bị tiêu diệt.
     */
    public void onEnemyKilled(Object enemy, int rewardGold) {
        if (enemies.remove(enemy)) {
            economyManager.addGold(rewardGold);
        }
    }

    /**
     * Gọi hàm này khi 1 quái đi tới cuối đường và gây sát thương lên căn cứ.
     */
    public void onEnemyReachedBase(Object enemy, int damage) {
        if (enemies.remove(enemy)) {
            economyManager.takeDamage(damage);
        }
    }

    /**
     * Xác định wave có xuất hiện Boss hay không (mặc định: wave cuối hoặc mỗi 5 wave).
     */
    public boolean isBossWave(int waveNumber) {
        return waveNumber > 0 && (waveNumber == totalWaves || waveNumber % 5 == 0);
    }

    public boolean isCurrentWaveBossWave() {
        return isBossWave(currentWave);
    }

    /**
     * Tính số lượng quái thường trong mỗi đợt (tăng dần theo currentWave).
     */
    protected int calculateEnemyCount(int waveNumber) {
        return 5 + waveNumber * 3;
    }

    /**
     * Thua khi máu căn cứ trong EconomyManager về 0.
     */
    public boolean isGameOver() {
        return economyManager.isBaseDestroyed();
    }

    /**
     * Thắng khi căn cứ chưa bị phá hủy, đã hoàn thành tất cả các wave,
     * không còn quái chờ sinh và không còn quái trên bản đồ.
     */
    public boolean isVictory() {
        return !isGameOver()
                && currentWave >= totalWaves
                && !waveInProgress
                && enemiesToSpawn <= 0
                && !bossToSpawn
                && enemies.isEmpty();
    }

    /**
     * Trả về GameState tương ứng theo điều kiện thắng/thua hiện tại.
     */
    public GameState checkGameState() {
        if (isGameOver()) {
            return GameState.GAME_OVER;
        }
        if (isVictory()) {
            return GameState.VICTORY;
        }
        return GameState.PLAYING;
    }

    /**
     * Đặt lại toàn bộ tiến trình wave về trạng thái ban đầu.
     */
    public void reset() {
        enemies.clear();
        currentWave = 0;
        waveInProgress = false;
        enemiesToSpawn = 0;
        bossToSpawn = false;
        spawnTimer = 0.0;
        waveDelayTimer = 0.0;
    }

    public EconomyManager getEconomyManager() {
        return economyManager;
    }

    // TODO: Đổi List<Object> thành List<Enemy> khi class Enemy đã sẵn sàng
    public List<Object> getEnemies() {
        return Collections.unmodifiableList(enemies);
    }

    public int getCurrentWave() {
        return currentWave;
    }

    public int getTotalWaves() {
        return totalWaves;
    }

    public boolean isWaveInProgress() {
        return waveInProgress;
    }

    public int getEnemiesToSpawn() {
        return enemiesToSpawn + (bossToSpawn ? 1 : 0);
    }

    public double getSpawnInterval() {
        return spawnInterval;
    }

    public void setSpawnInterval(double spawnInterval) {
        if (spawnInterval > 0) {
            this.spawnInterval = spawnInterval;
        }
    }

    public double getTimeBetweenWaves() {
        return timeBetweenWaves;
    }

    public void setTimeBetweenWaves(double timeBetweenWaves) {
        if (timeBetweenWaves >= 0) {
            this.timeBetweenWaves = timeBetweenWaves;
        }
    }

    public double getWaveDelayTimer() {
        return waveDelayTimer;
    }
}
