package game;

import entities.Enemy;
import entities.EnemyType;
import entities.Tower;
import entities.TowerType;
import java.awt.*;
import java.awt.geom.Point2D;
import java.util.*;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import map.GameMap;
import map.Path;

/**
 * Exclusive Final Map (Difficulty.CUSTOM) tactical system with smooth 60 FPS cartoon-styled visuals:
 * 1. Per-wave enemy mutators: Swift March, Reinforced Armor, Smoke Screen, Rapid Reinforcement
 * 2. Multi-phase Boss mechanics: Phase 2 Enrage (<40% HP -> 3s shield + speed + 3-4 escorts),
 *    5s CC Immunity, and Marked Counter-Artillery every 10s (1.5s red ground warning -> 3s tower stun)
 * 3. Risk-Reward 3-card Command Selection after each cleared wave
 * 4. Top-right animated [!] wave buff pill & colored aura rings under buffed enemies
 */
public final class FinalMapSystem {
    public enum WaveBuff {
        NONE("", "", new Color(160, 176, 196)),
        SWIFT_MARCH("Hành quân thần tốc", "Địch +32% tốc chạy · -5% máu", new Color(255, 212, 68)),
        REINFORCED_ARMOR("Giáp gia cố", "Địch giảm 32% ST Trung liên · -15% Cối", new Color(118, 206, 255)),
        SMOKE_SCREEN("Màn khói nghi binh", "Mỗi 4.5s tung khói 2.5s (-30% tầm bắn)", new Color(196, 178, 236)),
        RAPID_REINFORCE("Tăng viện dồn dập", "Ra quân x1.8 liên tục · +12% máu", new Color(255, 108, 86));

        private final String title, detail;
        private final Color color;
        WaveBuff(String title, String detail, Color color) {
            this.title = title; this.detail = detail; this.color = color;
        }
        public String title() { return title; }
        public String detail() { return detail; }
        public Color color() { return color; }
    }

    public record CommandCard(String title, String benefit, String drawback, boolean riskReward, boolean special, int id) {}

    private static final class BossState {
        boolean phase2Triggered;
        double shieldTimer;
        double ccImmuneTimer;
        double counterShotTimer = 7.5;
    }

    private static final class MarkedStrike {
        final double startX, startY, targetX, targetY;
        final Tower targetTower;
        double age;
        static final double WARN_SECONDS = 1.5;
        MarkedStrike(double sx, double sy, double tx, double ty, Tower targetTower) {
            this.startX = sx; this.startY = sy; this.targetX = tx; this.targetY = ty; this.targetTower = targetTower;
        }
    }

    private static final class SmokeCloud {
        final double x, y;
        double age;
        static final double LIFE = 2.0;
        SmokeCloud(double x, double y) { this.x = x; this.y = y; }
    }

    private static final class CartoonBurst {
        final double x, y;
        final Color color;
        double age;
        static final double LIFE = 0.55;
        CartoonBurst(double x, double y, Color color) { this.x = x; this.y = y; this.color = color; }
    }

    private final Rectangle buffHud = new Rectangle(916, 17, 274, 62);
    private final Rectangle[] cardRects = {
        new Rectangle(210, 236, 270, 272),
        new Rectangle(505, 236, 270, 272),
        new Rectangle(800, 236, 270, 272)
    };

    private final Map<Enemy, BossState> bosses = new IdentityHashMap<>();
    private final Map<Tower, Double> towerStunTimers = new IdentityHashMap<>();
    private final Map<Tower, Integer> towerDamageDealt = new IdentityHashMap<>();
    private final List<MarkedStrike> strikes = new ArrayList<>();
    private final List<SmokeCloud> smokeClouds = new ArrayList<>();
    private final List<CartoonBurst> bursts = new ArrayList<>();

    private boolean active;
    private double time;
    private int currentWave = 1;
    private WaveBuff currentBuff = WaveBuff.NONE;
    private double smokeCycleTimer = 3.5;
    private double smokeActiveTimer;

    // Cumulative Risk-Reward & Special Command Card modifiers
    private double artilleryDamageBonus = 1.0;
    private double allFireRateBonus = 1.0;
    private double allRangeBonus = 1.0;
    private double killGoldBonus = 1.0;
    private double bossDamageBonus = 1.0;
    private double critChance;
    private boolean armorPiercing;
    private boolean stunResist;
    private double enemyHpPenalty = 1.0;
    private double enemySpeedPenalty = 1.0;
    private double extraSpawnRush = 1.0;
    private int extraArmorSquadNextWave;

    // Active 3-card selection modal after wave clear
    private boolean cardSelectionOpen;
    private double cardRevealAge;
    private List<CommandCard> offeredCards = List.of();

    public void reset(boolean enable) {
        active = enable;
        time = 0;
        currentWave = 1;
        currentBuff = enable ? buffForWave(1) : WaveBuff.NONE;
        smokeCycleTimer = 3.5;
        smokeActiveTimer = 0;
        bosses.clear();
        towerStunTimers.clear();
        towerDamageDealt.clear();
        strikes.clear();
        smokeClouds.clear();
        bursts.clear();
        artilleryDamageBonus = 1.0;
        allFireRateBonus = 1.0;
        allRangeBonus = 1.0;
        killGoldBonus = 1.0;
        bossDamageBonus = 1.0;
        critChance = 0.0;
        armorPiercing = false;
        stunResist = false;
        enemyHpPenalty = 1.0;
        enemySpeedPenalty = 1.0;
        extraSpawnRush = 1.0;
        extraArmorSquadNextWave = 0;
        cardSelectionOpen = false;
        cardRevealAge = 0;
        offeredCards = List.of();
    }

    /** Advances card flip & sparkle animation smoothly even while combat clock is paused. */
    public void tickCardAnimation(double dt) {
        if (active && cardSelectionOpen) {
            cardRevealAge += dt;
            time += dt;
        }
    }

    public boolean isActive() { return active; }
    public boolean isCardSelectionOpen() { return active && cardSelectionOpen; }
    public WaveBuff getCurrentBuff() { return currentBuff; }

    public void onWaveStarted(int wave) {
        if (!active) return;
        currentWave = wave;
        currentBuff = buffForWave(wave);
        smokeCycleTimer = 4.0;
        smokeActiveTimer = 0;
        smokeClouds.clear();
    }

    private static WaveBuff buffForWave(int wave) {
        return switch (wave) {
            case 1 -> WaveBuff.SWIFT_MARCH;
            case 2 -> WaveBuff.REINFORCED_ARMOR;
            case 3 -> WaveBuff.SMOKE_SCREEN;
            case 4 -> WaveBuff.RAPID_REINFORCE;
            case 5 -> WaveBuff.SWIFT_MARCH;
            case 6 -> WaveBuff.REINFORCED_ARMOR;
            case 7 -> WaveBuff.SMOKE_SCREEN;
            default -> WaveBuff.RAPID_REINFORCE;
        };
    }

    public int consumeExtraArmorSquad() {
        int n = extraArmorSquadNextWave;
        extraArmorSquadNextWave = 0;
        return n;
    }

    public double spawnPaceMultiplier() {
        if (!active) return 1.0;
        double base = currentBuff == WaveBuff.RAPID_REINFORCE ? (1.0 / 1.8) : 1.0;
        return base * extraSpawnRush;
    }

    public double killGoldMultiplier() {
        return active ? killGoldBonus : 1.0;
    }

    public double enemyHpMultiplier() {
        if (!active) return 1.0;
        double waveMod = currentBuff == WaveBuff.SWIFT_MARCH ? 0.95
            : (currentBuff == WaveBuff.RAPID_REINFORCE ? 1.12 : 1.0);
        return waveMod * enemyHpPenalty;
    }

    public double enemySpeedMultiplier(Enemy enemy) {
        if (!active) return 1.0;
        double mul = enemySpeedPenalty;
        if (currentBuff == WaveBuff.SWIFT_MARCH) mul *= 1.32;
        BossState bs = bosses.get(enemy);
        if (bs != null && bs.phase2Triggered) mul *= 1.28;
        return mul;
    }

    public boolean isBossShielded(Enemy enemy) {
        if (!active) return false;
        BossState bs = bosses.get(enemy);
        return bs != null && bs.shieldTimer > 0;
    }

    public boolean isBossCcImmune(Enemy enemy) {
        if (!active) return false;
        BossState bs = bosses.get(enemy);
        return bs != null && bs.ccImmuneTimer > 0;
    }

    public void triggerBossCcImmunity(Enemy enemy) {
        if (!active) return;
        BossState bs = bosses.get(enemy);
        if (bs != null && bs.ccImmuneTimer <= 0) {
            bs.ccImmuneTimer = 5.0;
        }
    }

    public double damageMultiplier(TowerType towerType, Enemy target) {
        if (!active) return 1.0;
        if (isBossShielded(target)) return 0.0; // Boss Phase 2 temporary shield absorbs damage
        double mul = 1.0;
        if (currentBuff == WaveBuff.REINFORCED_ARMOR && !armorPiercing) {
            if (towerType == TowerType.MACHINE_GUN) mul *= 0.68; // -32% from Machine Gun
            else if (towerType == TowerType.MORTAR_82) mul *= 0.85; // -15% from Mortar
        }
        if (armorPiercing && towerType == TowerType.MACHINE_GUN) {
            mul *= 1.18;
        }
        if (towerType.usesShell()) {
            mul *= artilleryDamageBonus;
        }
        if (target.getType() == EnemyType.TANK || target.getType() == EnemyType.AIRCRAFT) {
            mul *= bossDamageBonus;
        }
        if (critChance > 0 && ThreadLocalRandom.current().nextDouble() < critChance) {
            mul *= 2.0;
        }
        return mul;
    }

    public void recordTowerDamage(Tower tower, int dmg) {
        if (!active || tower == null || dmg <= 0) return;
        towerDamageDealt.merge(tower, dmg, Integer::sum);
    }

    public boolean isTowerStunned(Tower tower) {
        return active && towerStunTimers.getOrDefault(tower, 0.0) > 0;
    }

    public double towerFireRateMultiplier(Tower tower) {
        if (!active) return 1.0;
        if (isTowerStunned(tower)) return 0.0;
        return allFireRateBonus;
    }

    public double towerRangeMultiplier() {
        if (!active) return 1.0;
        double smokeMul = smokeActiveTimer > 0 ? 0.70 : 1.0;
        return allRangeBonus * smokeMul;
    }

    /** Opens the 3-Card Selection modal (Safe / Special-Tactical / Risk-Reward) after clearing a wave. */
    public void openWaveCardSelection(int clearedWave) {
        if (!active || clearedWave >= CombatBalance.waveCount(Difficulty.CUSTOM)) return;
        cardSelectionOpen = true;
        cardRevealAge = 0;
        var rng = ThreadLocalRandom.current();

        // Slot 1: Safe / Utility cards (Range separated from Shield!)
        CommandCard[] safePool = {
            new CommandCard("Tiếp tế Quân nhu", "Nhận ngay +80 Vàng & sửa đầy toàn bộ tháp", "Không có bất lợi", false, false, 1),
            new CommandCard("Mở rộng Tầm ngắm", "+18% Tầm bắn cho toàn bộ tháp trên sân", "Không có bất lợi", false, false, 2),
            new CommandCard("Săn thưởng Chiến trường", "+20% Vàng nhận được khi hạ mỗi địch", "Không có bất lợi", false, false, 4)
        };
        CommandCard card1 = safePool[rng.nextInt(safePool.length)];

        // Slot 2: Special & Tactical cards (Shield separated with lower ~18% chance)
        CommandCard card2;
        if (rng.nextDouble() < 0.18) {
            card2 = new CommandCard("Lá chắn Thành trì", "+1 Khiên căn cứ (miễn nhiễm 1 địch bất kỳ)", "Thẻ phòng thủ hiếm", false, false, 3);
        } else {
            CommandCard[] specialPool = {
                new CommandCard("Đạn Xuyên Giáp", "Xuyên bỏ Giáp gia cố & +18% sát thương Trung liên", "Thẻ đặc biệt vĩnh viễn", false, true, 5),
                new CommandCard("Bão Đạn Chí Mạng", "20% cơ hội bắn chí mạng x2 sát thương mọi tháp", "Thẻ đặc biệt vĩnh viễn", false, true, 6),
                new CommandCard("Hồi phục Thành trì", "Hồi ngay +1 máu nhà chính & +1 Thẻ hồi sinh tháp", "Thẻ đặc biệt cứu nguy", false, true, 7),
                new CommandCard("Kháng Tê Liệt", "Giảm 50% thời gian choáng từ Boss & +12% tốc bắn", "Thẻ đặc biệt vĩnh viễn", false, true, 8)
            };
            card2 = specialPool[rng.nextInt(specialPool.length)];
        }

        // Slot 3: Risk-Reward trade-off cards
        CommandCard[] riskPool = {
            new CommandCard("Hỏa lực Pháo binh", "+30% Sát thương Pháo & Cối", "NHƯNG địch đợt sau +20% máu tối đa", true, false, 101),
            new CommandCard("Chi viện Khẩn cấp", "Nhận ngay +150 Vàng quân nhu", "NHƯNG đợt tới thêm 1 tiểu đội thiết giáp", true, false, 102),
            new CommandCard("Cường hóa Nạp đạn", "+30% Tốc độ bắn toàn bộ tháp", "NHƯNG địch đợt sau +15% tốc di chuyển", true, false, 103),
            new CommandCard("Tử thủ Diệt Boss", "+40% Sát thương lên Xe tăng & Máy bay", "NHƯNG địch đợt sau ra quân nhanh hơn 25%", true, false, 104)
        };
        CommandCard card3 = riskPool[rng.nextInt(riskPool.length)];
        offeredCards = List.of(card1, card2, card3);
    }

    public interface CardCallbacks {
        void addGold(int amount);
        void addShield(int amount);
        void healBase(int amount);
        void addReviveCharge(int amount);
        void repairAllTowers();
        void setMessage(String msg);
    }

    public boolean handleCardClick(Point2D p, CardCallbacks cb) {
        if (!isCardSelectionOpen()) return false;
        if (p == null) return true;
        for (int i = 0; i < cardRects.length && i < offeredCards.size(); i++) {
            if (cardRects[i].contains(p)) {
                applyCard(offeredCards.get(i), cb);
                return true;
            }
        }
        return true;
    }

    public boolean handleCardKey(int index, CardCallbacks cb) {
        if (!isCardSelectionOpen() || index < 0 || index >= offeredCards.size()) return false;
        applyCard(offeredCards.get(index), cb);
        return true;
    }

    private void applyCard(CommandCard card, CardCallbacks cb) {
        cardSelectionOpen = false;
        offeredCards = List.of();
        switch (card.id) {
            case 1 -> {
                cb.addGold(80);
                cb.repairAllTowers();
                cb.setMessage("Thẻ Mệnh lệnh: +80 Vàng & sửa đầy toàn bộ tháp!");
            }
            case 2 -> {
                allRangeBonus += 0.18;
                cb.setMessage("Thẻ Mệnh lệnh: +18% Tầm bắn cho toàn bộ tháp!");
            }
            case 3 -> {
                cb.addShield(1);
                cb.setMessage("Thẻ Mệnh lệnh: +1 Khiên căn cứ (miễn nhiễm 1 địch bất kỳ)!");
            }
            case 4 -> {
                killGoldBonus += 0.20;
                cb.setMessage("Thẻ Mệnh lệnh: +20% Vàng thưởng khi tiêu diệt địch!");
            }
            case 5 -> {
                armorPiercing = true;
                cb.setMessage("Thẻ Đặc biệt: Đạn Xuyên Giáp — bỏ qua Giáp gia cố & +18% ST Trung liên!");
            }
            case 6 -> {
                critChance = Math.min(0.60, critChance + 0.20);
                cb.setMessage("Thẻ Đặc biệt: Bão Đạn Chí Mạng — tăng +20% tỉ lệ chí mạng x2 sát thương!");
            }
            case 7 -> {
                cb.healBase(1);
                cb.addReviveCharge(1);
                cb.setMessage("Thẻ Đặc biệt: Hồi +1 máu nhà chính & nhận +1 Thẻ hồi sinh tháp!");
            }
            case 8 -> {
                stunResist = true;
                allFireRateBonus += 0.12;
                cb.setMessage("Thẻ Đặc biệt: Kháng Tê Liệt (-50% thời gian choáng) & +12% tốc bắn!");
            }
            case 101 -> {
                artilleryDamageBonus += 0.30;
                enemyHpPenalty += 0.20;
                cb.setMessage("Đánh đổi: Pháo & Cối +30% ST, nhưng địch đợt sau +20% máu!");
            }
            case 102 -> {
                cb.addGold(150);
                extraArmorSquadNextWave++;
                cb.setMessage("Đánh đổi: +150 Vàng ngay, nhưng đợt tới có thêm tiểu đội xe thiết giáp!");
            }
            case 103 -> {
                allFireRateBonus += 0.30;
                enemySpeedPenalty += 0.15;
                cb.setMessage("Đánh đổi: +30% Tốc bắn toàn bộ tháp, nhưng địch nhanh hơn 15%!");
            }
            case 104 -> {
                bossDamageBonus += 0.40;
                extraSpawnRush *= 0.75;
                cb.setMessage("Đánh đổi: +40% ST lên Boss/Xe tăng, nhưng địch ra quân nhanh hơn 25%!");
            }
            default -> {}
        }
    }

    public void update(double dt, Collection<Tower> towers, List<Enemy> enemies, GameMap map,
            java.util.function.Function<Tower, Point2D> centerFn,
            java.util.function.Consumer<Enemy> spawnEscort,
            java.util.function.Consumer<String> onMessage,
            Runnable onImpactSound) {
        if (!active) return;
        time += dt;

        // 1. Smoke Screen mutator: every 5s enemies pop a 2s smoke screen reducing tower range -25%
        if (currentBuff == WaveBuff.SMOKE_SCREEN && !enemies.isEmpty()) {
            if (smokeActiveTimer > 0) {
                smokeActiveTimer = Math.max(0, smokeActiveTimer - dt);
            } else {
                smokeCycleTimer -= dt;
                if (smokeCycleTimer <= 0) {
                    smokeActiveTimer = 2.5;
                    smokeCycleTimer = 4.5;
                    int pops = 0;
                    for (Enemy e : enemies) {
                        if (!e.isDead() && !e.getType().isAirborne() && pops < 4) {
                            smokeClouds.add(new SmokeCloud(e.getX(), e.getY() - 8));
                            pops++;
                        }
                    }
                    if (onMessage != null) {
                        onMessage.accept("Màn khói nghi binh! Tầm bắn các tháp giảm 30% trong 2.5 giây!");
                    }
                }
            }
        } else {
            smokeActiveTimer = 0;
        }
        smokeClouds.removeIf(s -> { s.age += dt; return s.age >= SmokeCloud.LIFE; });

        // 2. Tower stun timers
        towerStunTimers.keySet().retainAll(towers);
        towerDamageDealt.keySet().retainAll(towers);
        for (var entry : towerStunTimers.entrySet()) {
            entry.setValue(Math.max(0.0, entry.getValue() - dt));
        }

        // 3. Boss Tank multi-phase logic (Phase 2 Enrage <40% HP + Marked Counter-Artillery every 10s)
        bosses.keySet().retainAll(enemies);
        List<Enemy> snapshot = new ArrayList<>(enemies);
        for (Enemy e : snapshot) {
            if (e.isDead() || e.hasReachedEnd() || e.getType() != EnemyType.TANK) continue;
            BossState bs = bosses.computeIfAbsent(e, k -> new BossState());
            bs.shieldTimer = Math.max(0, bs.shieldTimer - dt);
            bs.ccImmuneTimer = Math.max(0, bs.ccImmuneTimer - dt);

            // Phase 2 Enrage when HP drops below 45%
            if (!bs.phase2Triggered && e.getHp() > 0 && e.getHp() * 100 <= e.getMaxHp() * 45) {
                bs.phase2Triggered = true;
                bs.shieldTimer = 3.5;
                bs.ccImmuneTimer = 5.0;
                bursts.add(new CartoonBurst(e.getX(), e.getY() - 16, new Color(255, 92, 54)));
                if (onImpactSound != null) onImpactSound.run();
                // Summon 4 escort soldiers right onto the map path
                if (map != null && !map.getPaths().isEmpty() && spawnEscort != null) {
                    Path p = map.getPaths().get(0);
                    Enemy.Modifiers escMod = new Enemy.Modifiers(1.08, 1.20, 0.75);
                    for (int k = 0; k < 4; k++) {
                        Enemy escort = new Enemy(k < 2 ? EnemyType.ELITE : EnemyType.SCOUT, p, escMod);
                        double targetDist = Math.max(0, e.getDistanceTraveled() - 24 - k * 22);
                        double step = Math.max(0.1, escort.getSpeed() * 60.0);
                        if (targetDist > 0) escort.update(targetDist / step);
                        spawnEscort.accept(escort);
                    }
                }
                if (onMessage != null) {
                    onMessage.accept("BOSS CUỒNG NỘ (Phase 2)! Bật khiên 3.5s, tăng 28% tốc & gọi 4 lính hộ tống!");
                }
            }

            // Marked Counter-Artillery every 8.5s targeting highest-damage tower
            bs.counterShotTimer -= dt;
            if (bs.counterShotTimer <= 0 && !towers.isEmpty()) {
                bs.counterShotTimer = 8.5;
                Tower topTower = pickHighestDamageTower(towers);
                if (topTower != null) {
                    Point2D tc = centerFn.apply(topTower);
                    strikes.add(new MarkedStrike(e.getX(), e.getY() - 24, tc.getX(), tc.getY(), topTower));
                    if (onMessage != null) {
                        onMessage.accept("Boss đánh dấu phản pháo vào " + topTower.getType().getDisplayName() + "!");
                    }
                }
            }
        }

        // 4. Resolve Marked Counter-Artillery strikes (1.5s red ground warning -> 3s tower stun)
        Iterator<MarkedStrike> sit = strikes.iterator();
        while (sit.hasNext()) {
            MarkedStrike st = sit.next();
            st.age += dt;
            if (st.age >= MarkedStrike.WARN_SECONDS) {
                if (towers.contains(st.targetTower)) {
                    towerStunTimers.put(st.targetTower, stunResist ? 1.5 : 3.0);
                }
                bursts.add(new CartoonBurst(st.targetX, st.targetY - 8, new Color(255, 86, 62)));
                if (onImpactSound != null) onImpactSound.run();
                sit.remove();
            }
        }
        bursts.removeIf(b -> { b.age += dt; return b.age >= CartoonBurst.LIFE; });
    }

    private Tower pickHighestDamageTower(Collection<Tower> towers) {
        Tower best = null;
        int bestDmg = -1;
        for (Tower t : towers) {
            if (t.getHp() <= 0) continue;
            int d = towerDamageDealt.getOrDefault(t, 0);
            if (best == null || d > bestDmg) {
                best = t;
                bestDmg = d;
            }
        }
        return best;
    }

    // ================= SMOOTH CARTOON RENDERING =================

    /** Draws colored buff rings under enemies & red warning circles for Boss Marked Strikes. */
    public void renderGround(Graphics2D g, List<Enemy> enemies) {
        if (!active) return;
        Graphics2D fx = (Graphics2D) g.create();
        fx.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        // 1. Distinct animated colored aura rings under buffed enemies (Spec Image 3)
        if (currentBuff != WaveBuff.NONE) {
            Color c = currentBuff.color();
            double pulse = 0.5 + 0.5 * Math.sin(time * 5.2);
            for (Enemy e : enemies) {
                if (e.isDead() || e.getType().isAirborne()) continue;
                int rx = e.getType() == EnemyType.TANK ? 30 : (e.getType() == EnemyType.JEEP ? 24 : 14);
                int ry = (int) (rx * 0.54);
                int ex = (int) Math.round(e.getX()), ey = (int) Math.round(e.getY()) + 2;
                fx.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), (int) (46 + 26 * pulse)));
                fx.fillOval(ex - rx, ey - ry, rx * 2, ry * 2);
                fx.setStroke(new BasicStroke(2.0f));
                fx.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), (int) (165 + 65 * pulse)));
                fx.drawOval(ex - rx, ey - ry, rx * 2, ry * 2);
            }
        }

        // 2. Boss Marked Counter-Artillery red danger circles (1.5s telegraph before impact)
        for (MarkedStrike st : strikes) {
            double t = Math.min(1.0, st.age / MarkedStrike.WARN_SECONDS);
            int cx = (int) Math.round(st.targetX), cy = (int) Math.round(st.targetY);
            int rx = 38, ry = 23;
            fx.setColor(new Color(242, 52, 42, (int) (45 + 65 * t)));
            fx.fillOval(cx - rx, cy - ry, rx * 2, ry * 2);
            fx.setStroke(new BasicStroke(2.6f));
            fx.setColor(new Color(255, 92, 74, 235));
            fx.drawOval(cx - rx, cy - ry, rx * 2, ry * 2);
            // Shrinking inner impact ring
            int irx = (int) Math.max(4, rx * (1.0 - t));
            int iry = (int) Math.max(2, ry * (1.0 - t));
            fx.setColor(new Color(255, 224, 96, 235));
            fx.setStroke(new BasicStroke(2.0f));
            fx.drawOval(cx - irx, cy - iry, irx * 2, iry * 2);
        }

        fx.dispose();
    }

    /** Draws Boss Phase 2 shields, parabolic cartoon shells, stunned tower sparks, and smoke clouds. */
    public void renderWorld(Graphics2D g, Collection<Tower> towers, List<Enemy> enemies,
            java.util.function.Function<Tower, Point2D> centerFn) {
        if (!active) return;
        Graphics2D fx = (Graphics2D) g.create();
        fx.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        // 1. Boss Phase 2 Enrage aura & 3-second temporary energy shield dome
        for (Enemy e : enemies) {
            if (e.isDead()) continue;
            BossState bs = bosses.get(e);
            if (bs == null) continue;
            int ex = (int) Math.round(e.getX()), ey = (int) Math.round(e.getY()) - 18;
            if (bs.phase2Triggered) {
                float p = (float) (0.7 + 0.3 * Math.sin(time * 9.0));
                fx.setPaint(new RadialGradientPaint(ex, ey, 38,
                    new float[]{0f, 1f},
                    new Color[]{new Color(255, 86, 42, (int) (105 * p)), new Color(255, 42, 22, 0)}));
                fx.fillOval(ex - 38, ey - 38, 76, 76);
            }
            if (bs.shieldTimer > 0) {
                int r = 34;
                fx.setColor(new Color(124, 234, 255, 78));
                fx.fillOval(ex - r, ey - r, r * 2, r * 2);
                fx.setColor(new Color(224, 250, 255, 235));
                fx.setStroke(new BasicStroke(2.6f));
                fx.drawOval(ex - r, ey - r, r * 2, r * 2);
            }
        }

        // 2. Smooth parabolic cartoon shell flying toward Marked Tower
        for (MarkedStrike st : strikes) {
            double t = Math.min(1.0, st.age / MarkedStrike.WARN_SECONDS);
            double sx = st.startX + (st.targetX - st.startX) * t;
            double sy = st.startY + (st.targetY - st.startY) * t - Math.sin(t * Math.PI) * 135;
            fx.setColor(new Color(44, 20, 14));
            fx.fillOval((int) sx - 8, (int) sy - 8, 16, 16);
            fx.setPaint(new RadialGradientPaint((float) sx, (float) sy, 7,
                new float[]{0f, 1f}, new Color[]{new Color(255, 236, 112), new Color(236, 62, 42)}));
            fx.fillOval((int) sx - 6, (int) sy - 6, 12, 12);
        }

        // 3. Stunned / Paralyzed towers (smooth orbiting cartoon electric stars & badge)
        for (Tower t : towers) {
            double rem = towerStunTimers.getOrDefault(t, 0.0);
            if (rem <= 0) continue;
            Point2D c = centerFn.apply(t);
            int cx = (int) Math.round(c.getX()), cy = (int) Math.round(c.getY()) - 34;
            fx.setStroke(new BasicStroke(2.0f));
            fx.setColor(new Color(255, 224, 72, 220));
            fx.drawOval(cx - 20, cy - 7, 40, 14);
            for (int k = 0; k < 3; k++) {
                double a = time * 6.5 + k * Math.PI * 2 / 3.0;
                int sx = cx + (int) Math.round(Math.cos(a) * 20);
                int sy = cy + (int) Math.round(Math.sin(a) * 7);
                fx.setColor(new Color(52, 32, 12));
                fx.fillOval(sx - 5, sy - 5, 10, 10);
                fx.setColor(new Color(255, 240, 104));
                fx.fillOval(sx - 3, sy - 3, 6, 6);
            }
            fx.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 11));
            String tag = String.format("Tê liệt %.1fs", rem);
            int tw = fx.getFontMetrics().stringWidth(tag);
            fx.setColor(new Color(46, 22, 18, 228));
            fx.fillRoundRect(cx - tw / 2 - 6, cy - 26, tw + 12, 17, 8, 8);
            fx.setColor(new Color(255, 214, 104));
            fx.drawString(tag, cx - tw / 2, cy - 14);
        }

        // 4. Smooth puffy cartoon smoke screen clouds
        for (SmokeCloud sc : smokeClouds) {
            double t = sc.age / SmokeCloud.LIFE;
            float alpha = (float) Math.sin(t * Math.PI);
            int baseR = (int) (26 + t * 24);
            for (int k = 0; k < 4; k++) {
                double a = k * Math.PI / 2.0 + time * 1.4;
                int px = (int) (sc.x + Math.cos(a) * (12 + t * 14));
                int py = (int) (sc.y + Math.sin(a) * (8 + t * 8) - t * 18);
                int r = baseR - (k % 2) * 6;
                fx.setColor(new Color(188, 196, 212, (int) (135 * alpha)));
                fx.fillOval(px - r, py - r, r * 2, r * 2);
                fx.setColor(new Color(238, 244, 255, (int) (95 * alpha)));
                fx.fillOval(px - r / 2, py - r + 4, r, r);
            }
        }

        // 5. Cartoon shockwave bursts
        for (CartoonBurst b : bursts) {
            double t = b.age / CartoonBurst.LIFE;
            int r = (int) (14 + t * 52);
            int a = (int) ((1.0 - t) * 230);
            fx.setStroke(new BasicStroke((float) (4.5 * (1.0 - t) + 1.0)));
            fx.setColor(new Color(b.color.getRed(), b.color.getGreen(), b.color.getBlue(), a));
            fx.drawOval((int) b.x - r, (int) b.y - (int) (r * 0.65), r * 2, (int) (r * 1.3));
        }

        fx.dispose();
    }

    /** Draws top-right [!] Wave Buff badge and the 3-Card Risk-Reward Selection modal. */
    public void renderHud(Graphics2D g, Point2D pointer) {
        if (!active) return;
        Graphics2D fx = (Graphics2D) g.create();
        fx.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        fx.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        // 1. Top-right cartoon [!] Wave Buff pill (Spec Image 3)
        if (currentBuff != WaveBuff.NONE) {
            Color c = currentBuff.color();
            fx.setColor(new Color(28, 18, 14, 235));
            fx.fillRoundRect(buffHud.x - 2, buffHud.y - 1, buffHud.width + 4, buffHud.height + 3, 16, 16);
            fx.setPaint(new GradientPaint(0, buffHud.y, new Color(46, 36, 54, 242), 0, buffHud.y + buffHud.height, new Color(24, 20, 34, 246)));
            fx.fillRoundRect(buffHud.x, buffHud.y, buffHud.width, buffHud.height, 14, 14);
            fx.setColor(c);
            fx.setStroke(new BasicStroke(2.0f));
            fx.drawRoundRect(buffHud.x, buffHud.y, buffHud.width, buffHud.height, 14, 14);

            // [!] alert icon medallion
            fx.setColor(c);
            fx.fillOval(buffHud.x + 12, buffHud.y + 17, 28, 28);
            fx.setColor(new Color(32, 20, 12));
            fx.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 17));
            fx.drawString("!", buffHud.x + 23, buffHud.y + 37);

            fx.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
            fx.setColor(c);
            fx.drawString("[!] Đợt " + currentWave + ": " + currentBuff.title(), buffHud.x + 48, buffHud.y + 27);
            fx.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 11));
            fx.setColor(new Color(224, 230, 242));
            fx.drawString(currentBuff.detail(), buffHud.x + 48, buffHud.y + 46);
        }

        // 2. 3-Card Risk-Reward Command Selection Modal after each wave
        if (cardSelectionOpen) {
            renderCardSelectionModal(fx, pointer);
        }

        fx.dispose();
    }

    private void renderCardSelectionModal(Graphics2D g, Point2D pointer) {
        g.setColor(new Color(10, 16, 28, 178));
        g.fillRect(0, 0, GameMap.WIDTH, GameMap.HEIGHT);

        int px = 175, py = 138, pw = 930, ph = 428;
        // Cartoon oak-and-cream panel matching the lobby & Lucky Wheel
        g.setColor(new Color(38, 24, 14));
        g.fillRoundRect(px - 4, py - 4, pw + 8, ph + 8, 28, 28);
        g.setPaint(new GradientPaint(0, py, new Color(168, 108, 52), 0, py + ph, new Color(104, 60, 26)));
        g.fillRoundRect(px, py, pw, ph, 24, 24);
        g.setPaint(new GradientPaint(0, py + 14, new Color(252, 243, 218), 0, py + ph - 16, new Color(234, 218, 182)));
        g.fillRoundRect(px + 14, py + 14, pw - 28, ph - 28, 18, 18);

        // Ribbon header
        g.setColor(new Color(38, 24, 14));
        g.fillRoundRect(410, py - 24, 460, 56, 20, 20);
        g.setPaint(new GradientPaint(0, py - 22, new Color(62, 118, 184), 0, py + 28, new Color(32, 68, 118)));
        g.fillRoundRect(414, py - 20, 452, 48, 16, 16);
        g.setColor(new Color(255, 224, 112));
        g.setStroke(new BasicStroke(2.4f));
        g.drawRoundRect(414, py - 20, 452, 48, 16, 16);
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 22));
        String header = "CHỌN THẺ MỆNH LỆNH";
        g.setColor(new Color(255, 248, 224));
        g.drawString(header, 640 - g.getFontMetrics().stringWidth(header) / 2, py + 12);

        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
        String sub = "Hoàn thành Đợt " + currentWave + " — Chọn 1 trong 3 thẻ (bấm chuột hoặc phím 1–3)";
        g.setColor(new Color(92, 58, 26));
        g.drawString(sub, 640 - g.getFontMetrics().stringWidth(sub) / 2, py + 64);

        for (int i = 0; i < offeredCards.size() && i < cardRects.length; i++) {
            CommandCard card = offeredCards.get(i);
            Rectangle r = cardRects[i];
            // Staggered 3D card-flip & pop-in animation (0.62s per card, 0.13s stagger)
            double localAge = Math.max(0.0, cardRevealAge - i * 0.13);
            double flipT = Math.min(1.0, localAge / 0.62);
            double ease = 1.0 - Math.pow(1.0 - flipT, 3);
            double flipCos = Math.cos((1.0 - ease) * Math.PI); // -1 -> 0 -> +1
            double scaleX = Math.max(0.06, Math.abs(flipCos));
            boolean showBack = flipCos < 0;
            double liftY = (1.0 - ease) * 42.0;
            boolean over = !showBack && flipT >= 0.95 && pointer != null && r.contains(pointer);

            Graphics2D cg = (Graphics2D) g.create();
            double hoverScale = over ? 1.038 : 1.0;
            cg.translate(r.x + r.width / 2.0, r.y + r.height / 2.0 + liftY - (over ? 5 : 0));
            cg.scale(scaleX * hoverScale, (0.86 + 0.14 * ease) * hoverScale);
            cg.translate(-r.width / 2.0, -r.height / 2.0);

            if (showBack) {
                // Ornate spinning golden-indigo sparkling card back during first half of flip
                cg.setColor(new Color(38, 24, 14));
                cg.fillRoundRect(-3, -3, r.width + 6, r.height + 7, 22, 22);
                cg.setPaint(new GradientPaint(0, 0, new Color(46, 78, 138), 0, r.height, new Color(22, 36, 72)));
                cg.fillRoundRect(0, 0, r.width, r.height, 18, 18);
                cg.setColor(new Color(255, 224, 112));
                cg.setStroke(new BasicStroke(2.6f));
                cg.drawRoundRect(6, 6, r.width - 12, r.height - 12, 14, 14);
                Polygon crest = new Polygon(
                    new int[]{r.width / 2, r.width / 2 + 34, r.width / 2, r.width / 2 - 34},
                    new int[]{r.height / 2 - 44, r.height / 2, r.height / 2 + 44, r.height / 2}, 4);
                cg.setPaint(new GradientPaint(0, r.height / 2 - 40, new Color(255, 244, 152),
                    0, r.height / 2 + 40, new Color(214, 138, 28)));
                cg.fill(crest);
                cg.dispose();
                continue;
            }

            Color top = card.riskReward ? new Color(214, 62, 52)
                : (card.special ? new Color(152, 82, 224)
                : (i == 0 ? new Color(64, 168, 78) : new Color(54, 134, 206)));
            Color bot = card.riskReward ? new Color(132, 28, 26)
                : (card.special ? new Color(82, 36, 146)
                : (i == 0 ? new Color(34, 102, 46) : new Color(28, 76, 134)));

            cg.setColor(new Color(38, 24, 14));
            cg.fillRoundRect(-3, -3, r.width + 6, r.height + 7, 22, 22);
            cg.setPaint(new GradientPaint(0, 0, top, 0, r.height, bot));
            cg.fillRoundRect(0, 0, r.width, r.height, 18, 18);
            cg.setPaint(new GradientPaint(0, 4, new Color(255, 255, 255, over ? 88 : 54), 0, 90, new Color(255, 255, 255, 0)));
            cg.fillRoundRect(8, 4, r.width - 16, 86, 14, 14);
            cg.setColor(over ? new Color(255, 244, 152) : new Color(255, 224, 128, 195));
            cg.setStroke(new BasicStroke(over ? 3.0f : 2.0f));
            cg.drawRoundRect(1, 1, r.width - 2, r.height - 2, 18, 18);

            // Tag pill (An toàn / Đặc biệt / Chiến thuật / ĐÁNH ĐỔI)
            String tag = card.riskReward ? "ĐÁNH ĐỔI (RỦI RO CAO)"
                : (card.special ? "★ THẺ ĐẶC BIỆT ★" : (i == 0 ? "AN TOÀN" : "CHIẾN THUẬT"));
            cg.setColor(new Color(22, 18, 26, 195));
            cg.fillRoundRect(18, 16, r.width - 36, 26, 12, 12);
            cg.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
            cg.setColor(card.riskReward ? new Color(255, 214, 92) : new Color(224, 248, 255));
            cg.drawString(tag, r.width / 2 - cg.getFontMetrics().stringWidth(tag) / 2, 33);

            // Title
            cg.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 18));
            cg.setColor(new Color(255, 252, 232));
            cg.drawString(card.title, r.width / 2 - cg.getFontMetrics().stringWidth(card.title) / 2, 82);

            // Benefit box
            cg.setColor(new Color(18, 26, 24, 175));
            cg.fillRoundRect(16, 102, r.width - 32, 62, 12, 12);
            drawWrapped(cg, card.benefit, 26, 124, r.width - 52, new Font(Font.SANS_SERIF, Font.BOLD, 13), new Color(172, 252, 168));

            // Drawback box
            cg.setColor(card.riskReward ? new Color(62, 16, 16, 200) : new Color(18, 26, 24, 115));
            cg.fillRoundRect(16, 174, r.width - 32, 54, 12, 12);
            drawWrapped(cg, card.drawback, 26, 195, r.width - 52, new Font(Font.SANS_SERIF, Font.PLAIN, 12),
                card.riskReward ? new Color(255, 194, 124) : new Color(204, 224, 214));

            // Select footer
            cg.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
            String pick = "Bấm chọn [" + (i + 1) + "]";
            cg.setColor(new Color(255, 242, 176));
            cg.drawString(pick, r.width / 2 - cg.getFontMetrics().stringWidth(pick) / 2, r.height - 16);

            // Diagonal golden sparkle sheen sweeping across the revealed card
            double sheenP = ((time * 0.65 + i * 0.31) % 1.8) / 0.55;
            if (sheenP < 1.0) {
                Graphics2D sh = (Graphics2D) cg.create();
                sh.setClip(new java.awt.geom.RoundRectangle2D.Double(2, 2, r.width - 4, r.height - 4, 16, 16));
                float sx = (float) (-60 + sheenP * (r.width + 120));
                int a = (int) (120 * Math.sin(sheenP * Math.PI));
                sh.setPaint(new LinearGradientPaint(sx - 35, 0, sx + 35, r.height,
                    new float[]{0f, 0.5f, 1f},
                    new Color[]{new Color(255, 252, 220, 0), new Color(255, 250, 200, a), new Color(255, 252, 220, 0)}));
                sh.fillRect((int) sx - 45, 0, 90, r.height);
                sh.dispose();
            }

            // Twinkling 4-point golden star sparkles around card corners
            int[][] stars = {{12, 14}, {r.width - 14, 16}, {14, r.height - 18}, {r.width - 14, r.height - 16}};
            for (int k = 0; k < stars.length; k++) {
                double sp = 0.35 + 0.65 * Math.abs(Math.sin(time * 4.8 + i * 1.7 + k * 1.3));
                int sz = (int) Math.round(4 + 5 * sp);
                int sx = stars[k][0], sy = stars[k][1];
                cg.setColor(new Color(255, 248, 178, (int) (235 * sp)));
                cg.fillPolygon(
                    new int[]{sx, sx + 2, sx + sz, sx + 2, sx, sx - 2, sx - sz, sx - 2},
                    new int[]{sy - sz, sy - 2, sy, sy + 2, sy + sz, sy + 2, sy, sy - 2}, 8);
            }

            cg.dispose();
        }
    }

    private static void drawWrapped(Graphics2D g, String text, int x, int y, int maxW, Font font, Color color) {
        g.setFont(font);
        g.setColor(color);
        FontMetrics fm = g.getFontMetrics();
        String[] words = text.split(" ");
        StringBuilder line = new StringBuilder();
        int cy = y;
        for (String w : words) {
            String test = line.isEmpty() ? w : line + " " + w;
            if (fm.stringWidth(test) > maxW && !line.isEmpty()) {
                g.drawString(line.toString(), x, cy);
                cy += fm.getHeight();
                line = new StringBuilder(w);
            } else {
                line = new StringBuilder(test);
            }
        }
        if (!line.isEmpty()) g.drawString(line.toString(), x, cy);
    }
}
