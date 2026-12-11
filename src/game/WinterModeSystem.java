package game;

import entities.Enemy;
import entities.EnemyType;
import entities.Tower;
import java.awt.*;
import java.awt.geom.Point2D;
import java.util.*;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import map.GameMap;

/**
 * Full Winter Campaign mechanics & lightweight Graphics2D effects exclusively for the Hard Winter map:
 * - Blizzard/Cold Snap (-18% fire rate on unheated idle towers + white/blue frost rim)
 * - Placeable Heater/Brazier stations (warm RadialGradientPaint aura + embers; chill immunity + fog vision)
 * - Barrel heat steam puffs right after a tower fires in cold air
 * - Icy road slow (-10% on NORMAL/ELITE; SCOUT/TANK/JEEP immune) + fading snow footprints/tracks
 * - Mid-wave Fog Banks (-20% tower range, distant enemies fade)
 * - Winter Boss (TANK) Freezing Gust every 8-10s freezing 1-2 nearest towers for 3s (click 3x to shatter!)
 * - Ice-block overlay + 5 flying light-blue triangle shards on shatter/thaw
 * - 76-particle diagonal blizzard snow + pale-blue cold tint + 4-corner frost vignette + HUD thermometer
 */
public final class WinterModeSystem {
    public static final int HEATER_COST = 65;
    public static final double HEATER_RADIUS = 175.0;
    private static final double CHILL_RATE_FACTOR = 0.82; // -18% fire rate
    private static final double FOG_RANGE_FACTOR = 0.80;  // -20% range in fog
    private static final double HEATED_FOG_FACTOR = 0.92; // +12% fog vision inside heater aura
    private static final double FREEZE_DURATION = 1.8;
    private static final int CLICKS_TO_SHATTER = 2;
    private static final int SNOW_COUNT = 76;

    private static final class Heater {
        final double x, y;
        Heater(double x, double y) { this.x = x; this.y = y; }
    }

    private static final class FrozenState {
        double remaining;
        int clicksLeft;
        FrozenState() { this.remaining = FREEZE_DURATION; this.clicksLeft = CLICKS_TO_SHATTER; }
    }

    private static final class IceShard {
        double x, y, vx, vy, angle, spin, age, life;
        int size;
        IceShard(double x, double y, double vx, double vy, double spin, int size) {
            this.x = x; this.y = y; this.vx = vx; this.vy = vy;
            this.spin = spin; this.size = size; this.life = 0.65;
            this.angle = ThreadLocalRandom.current().nextDouble(Math.PI * 2);
        }
    }

    private static final class SteamPuff {
        double x, y, vx, vy, age, life;
        SteamPuff(double x, double y, double vx, double vy) {
            this.x = x; this.y = y; this.vx = vx; this.vy = vy; this.life = 0.72;
        }
    }

    private static final class SnowTrack {
        final double x, y, heading;
        final boolean vehicle;
        double age;
        static final double LIFE = 2.6;
        SnowTrack(double x, double y, double heading, boolean vehicle) {
            this.x = x; this.y = y; this.heading = heading; this.vehicle = vehicle;
        }
    }

    private static final class GustRing {
        final double x, y;
        double age;
        static final double LIFE = 0.75;
        GustRing(double x, double y) { this.x = x; this.y = y; }
    }

    private static final class Snowflake {
        double x, y, speed, size, driftPhase;
    }

    private final Rectangle heaterButton = new Rectangle(18, 152, 256, 48);
    private final Rectangle weatherHud = new Rectangle(916, 17, 274, 62);
    private final Rectangle briefingButton = new Rectangle(510, 496, 260, 46);
    private final List<Heater> heaters = new ArrayList<>();
    private final Map<Tower, FrozenState> frozenTowers = new IdentityHashMap<>();
    private final Map<Tower, Double> towerLastFiredAt = new IdentityHashMap<>();
    private final Map<Tower, Boolean> towerChilled = new IdentityHashMap<>();
    private final Map<Enemy, Double> bossGustCooldown = new IdentityHashMap<>();
    private final Map<Enemy, Point2D.Double> lastTrackPos = new IdentityHashMap<>();
    private final List<IceShard> shards = new ArrayList<>();
    private final List<SteamPuff> steams = new ArrayList<>();
    private final List<SnowTrack> tracks = new ArrayList<>();
    private final List<GustRing> gustRings = new ArrayList<>();
    private final Snowflake[] snow = new Snowflake[SNOW_COUNT];

    private boolean active;
    private boolean briefingOpen;
    private boolean placingHeater;
    private double time;
    private double nextColdSnapIn;
    private double coldSnapTimer;
    private double nextFogIn;
    private double fogTimer;
    private double bossGustFlashTimer;
    private double vignetteIntensity;

    public WinterModeSystem() {
        var rng = ThreadLocalRandom.current();
        for (int i = 0; i < SNOW_COUNT; i++) {
            Snowflake f = new Snowflake();
            f.x = rng.nextDouble(GameMap.WIDTH);
            f.y = rng.nextDouble(GameMap.HEIGHT);
            f.speed = 46 + rng.nextDouble(54);
            f.size = 2 + rng.nextInt(3); // 2-4px
            f.driftPhase = rng.nextDouble(Math.PI * 2);
            snow[i] = f;
        }
    }

    public void reset(boolean enable) {
        active = enable;
        briefingOpen = enable;
        placingHeater = false;
        time = 0;
        heaters.clear();
        frozenTowers.clear();
        towerLastFiredAt.clear();
        towerChilled.clear();
        bossGustCooldown.clear();
        lastTrackPos.clear();
        shards.clear();
        steams.clear();
        tracks.clear();
        gustRings.clear();
        coldSnapTimer = 0;
        fogTimer = 0;
        bossGustFlashTimer = 0;
        vignetteIntensity = 0;
        nextColdSnapIn = 18.0;
        nextFogIn = 28.0;
    }

    public boolean isActive() { return active; }
    public boolean isBriefingOpen() { return active && briefingOpen; }
    public void dismissBriefing() { briefingOpen = false; }
    public boolean clickBriefing(Point2D p) {
        if (!isBriefingOpen()) return false;
        if (p == null || briefingButton.contains(p)) {
            briefingOpen = false;
        }
        return true;
    }
    public boolean isPlacingHeater() { return active && placingHeater; }
    public void cancelHeaterPlacement() { placingHeater = false; }
    public void toggleHeaterPlacement(int gold) {
        if (!active) return;
        if (placingHeater) placingHeater = false;
        else if (gold >= HEATER_COST) placingHeater = true;
    }

    public boolean heaterButtonContains(Point2D p) {
        return active && p != null && heaterButton.contains(p);
    }

    public boolean placeHeaterAt(double x, double y) {
        if (!active || !placingHeater) return false;
        if (y < 92 || y > GameMap.HEIGHT - 36 || x < 36 || x > GameMap.WIDTH - 36) return false;
        heaters.add(new Heater(x, y));
        placingHeater = false;
        return true;
    }

    public boolean isColdSnapActive() { return active && coldSnapTimer > 0; }
    public boolean isColdSnapWarning() { return active && coldSnapTimer <= 0 && nextColdSnapIn <= 4.5; }
    public boolean isFogActive() { return active && fogTimer > 0; }

    public double enemySpeedMultiplier(EnemyType type) {
        if (!active) return 1.0;
        // Winter slowdown across all enemies: regular infantry -22%, scout/vehicles -14%, aircraft -12%
        return switch (type) {
            case NORMAL, ELITE -> 0.78;
            case SCOUT, JEEP, TANK -> 0.86;
            case AIRCRAFT -> 0.88;
        };
    }

    public boolean isHeated(Point2D pos) {
        if (!active || pos == null) return false;
        for (Heater h : heaters) {
            if (Math.hypot(pos.getX() - h.x, pos.getY() - h.y) <= HEATER_RADIUS) return true;
        }
        return false;
    }

    public boolean isTowerFrozen(Tower tower) {
        return active && frozenTowers.containsKey(tower);
    }

    public boolean isTowerChilled(Tower tower) {
        return active && Boolean.TRUE.equals(towerChilled.get(tower));
    }

    public double towerFireRateMultiplier(Tower tower) {
        if (!active) return 1.0;
        if (isTowerFrozen(tower)) return 0.0;
        return isTowerChilled(tower) ? CHILL_RATE_FACTOR : 1.0;
    }

    public double towerRangeMultiplier(Point2D origin) {
        if (!active || fogTimer <= 0) return 1.0;
        return isHeated(origin) ? HEATED_FOG_FACTOR : FOG_RANGE_FACTOR;
    }

    /** Opacity for distant enemies during a Fog Bank (0.42..1.0). */
    public float enemyFogAlpha(Enemy enemy, Collection<Tower> towers, java.util.function.Function<Tower, Point2D> centerFn) {
        if (!active || fogTimer <= 0) return 1.0f;
        double minD = Double.POSITIVE_INFINITY;
        for (Heater h : heaters) {
            minD = Math.min(minD, Math.hypot(enemy.getX() - h.x, enemy.getY() - h.y));
        }
        for (Tower t : towers) {
            Point2D c = centerFn.apply(t);
            minD = Math.min(minD, Math.hypot(enemy.getX() - c.getX(), enemy.getY() - c.getY()));
        }
        if (minD <= 175) return 1.0f;
        double fade = Math.max(0.42, 1.0 - (minD - 175) / 220.0);
        return (float) fade;
    }

    public void onTowerFired(Tower tower, double muzzleX, double muzzleY) {
        if (!active) return;
        towerLastFiredAt.put(tower, time);
        towerChilled.put(tower, false);
        // Spawn 3-4 faint white heat steam puffs from barrel meeting cold air
        var rng = ThreadLocalRandom.current();
        for (int i = 0; i < 4; i++) {
            steams.add(new SteamPuff(
                muzzleX + rng.nextDouble(-3, 3),
                muzzleY + rng.nextDouble(-3, 3),
                rng.nextDouble(-10, 14),
                -18 - rng.nextDouble(16)
            ));
        }
    }

    /** Returns true if a click hit a frozen tower (decrementing clicks or shattering ice). */
    public boolean clickFrozenTower(Point2D click, Collection<Tower> towers,
            java.util.function.Function<Tower, Point2D> centerFn, Runnable onShatterSound) {
        if (!active || frozenTowers.isEmpty() || click == null) return false;
        for (Tower t : towers) {
            FrozenState state = frozenTowers.get(t);
            if (state == null) continue;
            Point2D c = centerFn.apply(t);
            if (Math.hypot(click.getX() - c.getX(), click.getY() - (c.getY() - 12)) <= 36) {
                state.clicksLeft--;
                if (state.clicksLeft <= 0) {
                    frozenTowers.remove(t);
                    spawnIceShards(c.getX(), c.getY() - 14);
                }
                if (onShatterSound != null) onShatterSound.run();
                return true;
            }
        }
        return false;
    }

    public void update(double dt, Collection<Tower> towers, List<Enemy> enemies,
            java.util.function.Function<Tower, Point2D> centerFn, boolean waveActive,
            java.util.function.Consumer<String> onMessage) {
        if (!active) return;
        time += dt;
        bossGustFlashTimer = Math.max(0, bossGustFlashTimer - dt);

        // 1. Weather cycle (Cold Snap & random Fog Bank during active combat)
        if (waveActive) {
            if (coldSnapTimer > 0) {
                coldSnapTimer = Math.max(0, coldSnapTimer - dt);
                if (coldSnapTimer == 0) nextColdSnapIn = 22 + ThreadLocalRandom.current().nextDouble(8);
            } else {
                nextColdSnapIn -= dt;
                if (nextColdSnapIn <= 0) {
                    coldSnapTimer = 11.0;
                    if (onMessage != null) {
                        onMessage.accept("Bão lạnh ập tới! Tháp ngoài Trạm sưởi bị giảm 18% tốc độ bắn.");
                    }
                }
            }

            if (fogTimer > 0) {
                fogTimer = Math.max(0, fogTimer - dt);
                if (fogTimer == 0) nextFogIn = 24 + ThreadLocalRandom.current().nextDouble(12);
            } else {
                nextFogIn -= dt;
                if (nextFogIn <= 0) {
                    fogTimer = 9.5;
                    if (onMessage != null) {
                        onMessage.accept("Đợt sương mù dày đặc! Tầm bắn giảm 20% — đặt Trạm sưởi để xuyên sương.");
                    }
                }
            }
        }

        double targetVignette = (coldSnapTimer > 0 || bossGustFlashTimer > 0) ? 1.0 : 0.0;
        vignetteIntensity += (targetVignette - vignetteIntensity) * Math.min(1.0, dt * 3.5);

        // 2. Tower chill & frozen timer updates
        towerChilled.keySet().retainAll(towers);
        towerLastFiredAt.keySet().retainAll(towers);
        Iterator<Map.Entry<Tower, FrozenState>> fit = frozenTowers.entrySet().iterator();
        while (fit.hasNext()) {
            var entry = fit.next();
            if (!towers.contains(entry.getKey())) { fit.remove(); continue; }
            entry.getValue().remaining -= dt;
            if (entry.getValue().remaining <= 0) {
                Point2D c = centerFn.apply(entry.getKey());
                spawnIceShards(c.getX(), c.getY() - 14);
                fit.remove();
            }
        }
        for (Tower t : towers) {
            Point2D c = centerFn.apply(t);
            if (coldSnapTimer > 0 && !isHeated(c)) {
                double lastFired = towerLastFiredAt.getOrDefault(t, -10.0);
                // Chilled if idle/not firing continuously during cold snap
                if (time - lastFired >= 1.6) {
                    towerChilled.put(t, true);
                }
            } else {
                towerChilled.put(t, false);
            }
        }

        // 3. Winter Boss (Heavy Tank) Freezing Gust every 8-10s
        bossGustCooldown.keySet().retainAll(enemies);
        for (Enemy e : enemies) {
            if (e.isDead() || e.hasReachedEnd() || e.getType() != EnemyType.TANK) continue;
            double cd = bossGustCooldown.getOrDefault(e, 6.0);
            cd -= dt;
            if (cd <= 0) {
                cd = 10.0 + ThreadLocalRandom.current().nextDouble(2.0);
                triggerBossFreezingGust(e, towers, centerFn, onMessage);
            }
            bossGustCooldown.put(e, cd);
        }

        // 4. Snow footprints & tank tracks behind ground enemies
        lastTrackPos.keySet().retainAll(enemies);
        for (Enemy e : enemies) {
            if (e.isDead() || e.getType().isAirborne()) continue;
            Point2D.Double prev = lastTrackPos.get(e);
            double spacing = (e.getType() == EnemyType.TANK || e.getType() == EnemyType.JEEP) ? 18 : 15;
            if (prev == null || Math.hypot(e.getX() - prev.x, e.getY() - prev.y) >= spacing) {
                double h = Double.isFinite(e.getRouteHeading()) ? e.getRouteHeading() : 0;
                boolean veh = e.getType() == EnemyType.TANK || e.getType() == EnemyType.JEEP;
                tracks.add(new SnowTrack(e.getX(), e.getY(), h, veh));
                if (tracks.size() > 140) tracks.remove(0);
                lastTrackPos.put(e, new Point2D.Double(e.getX(), e.getY()));
            }
        }
        tracks.removeIf(tr -> { tr.age += dt; return tr.age >= SnowTrack.LIFE; });

        // 5. Particles: snow, steam, ice shards, gust rings
        double windX = coldSnapTimer > 0 ? -155.0 : (bossGustFlashTimer > 0 ? -185.0 : -62.0);
        double fallMul = coldSnapTimer > 0 ? 1.85 : 1.0;
        for (Snowflake f : snow) {
            f.x += (windX + Math.sin(time * 2.2 + f.driftPhase) * 22) * dt;
            f.y += f.speed * fallMul * dt;
            if (f.y > GameMap.HEIGHT + 6) { f.y = -6; f.x = ThreadLocalRandom.current().nextDouble(GameMap.WIDTH + 180); }
            if (f.x < -10) f.x += GameMap.WIDTH + 20;
            if (f.x > GameMap.WIDTH + 180) f.x -= GameMap.WIDTH + 180;
        }
        steams.removeIf(s -> {
            s.age += dt;
            s.x += s.vx * dt;
            s.y += s.vy * dt;
            return s.age >= s.life;
        });
        shards.removeIf(s -> {
            s.age += dt;
            s.x += s.vx * dt;
            s.y += s.vy * dt;
            s.vy += 260 * dt;
            s.angle += s.spin * dt;
            return s.age >= s.life;
        });
        gustRings.removeIf(r -> { r.age += dt; return r.age >= GustRing.LIFE; });
    }

    private void triggerBossFreezingGust(Enemy boss, Collection<Tower> towers,
            java.util.function.Function<Tower, Point2D> centerFn,
            java.util.function.Consumer<String> onMessage) {
        List<Tower> candidates = new ArrayList<>();
        for (Tower t : towers) {
            if (frozenTowers.containsKey(t)) continue;
            Point2D c = centerFn.apply(t);
            if (Math.hypot(boss.getX() - c.getX(), boss.getY() - c.getY()) <= 310) {
                candidates.add(t);
            }
        }
        if (candidates.isEmpty()) return;
        candidates.sort(Comparator.comparingDouble(t -> {
            Point2D c = centerFn.apply(t);
            return Math.hypot(boss.getX() - c.getX(), boss.getY() - c.getY());
        }));
        int count = Math.min(2, candidates.size());
        for (int i = 0; i < count; i++) {
            frozenTowers.put(candidates.get(i), new FrozenState());
        }
        gustRings.add(new GustRing(boss.getX(), boss.getY()));
        bossGustFlashTimer = 2.6;
        if (onMessage != null) {
            onMessage.accept("Xe tăng Mùa Đông tung gió rét đóng băng " + count + " tháp trong 1.8s! Click 2 lần để phá băng!");
        }
    }

    private void spawnIceShards(double x, double y) {
        var rng = ThreadLocalRandom.current();
        for (int i = 0; i < 5; i++) {
            double a = (Math.PI * 2 * i / 5.0) + rng.nextDouble(-0.3, 0.3);
            double spd = 75 + rng.nextDouble(65);
            shards.add(new IceShard(x, y, Math.cos(a) * spd, Math.sin(a) * spd - 65,
                rng.nextDouble(-8, 8), 7 + rng.nextInt(5)));
        }
    }

    // ================= RENDERING =================

    /** Draws snow tracks and Heater warm zones directly on the ground layer. */
    public void renderGround(Graphics2D g, Point2D pointer) {
        if (!active) return;
        Graphics2D fx = (Graphics2D) g.create();
        fx.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        // 1. Fading snow footprints & vehicle tracks
        for (SnowTrack tr : tracks) {
            float alpha = (float) Math.max(0, (1.0 - tr.age / SnowTrack.LIFE) * 0.55);
            fx.setColor(new Color(118, 134, 148, (int) (alpha * 255)));
            Graphics2D tg = (Graphics2D) fx.create();
            tg.translate(tr.x, tr.y);
            tg.rotate(tr.heading);
            if (tr.vehicle) {
                tg.fillRect(-5, -8, 10, 3);
                tg.fillRect(-5, 5, 10, 3);
            } else {
                tg.fillOval(-3, -3, 4, 2);
                tg.fillOval(1, 2, 4, 2);
            }
            tg.dispose();
        }

        // 2. Heater active zones: crisp green range ring + warm orange-gold fire glow inside
        for (Heater h : heaters) {
            float r = (float) HEATER_RADIUS;
            int rx = (int) r, ry = (int) (r * 0.62);
            // Green operational range fill & crisp dashed green border
            fx.setColor(new Color(98, 224, 128, 30));
            fx.fillOval((int) h.x - rx, (int) h.y - ry, rx * 2, ry * 2);
            fx.setStroke(new BasicStroke(2.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10, new float[]{8, 6}, 0));
            fx.setColor(new Color(122, 246, 146, 210));
            fx.drawOval((int) h.x - rx, (int) h.y - ry, rx * 2, ry * 2);
            // Warm orange-gold firelight core (RadialGradientPaint) contrasting against icy ground
            float pulse = (float) (0.86 + 0.14 * Math.sin(time * 5.2 + h.x * 0.05));
            float fireR = r * 0.58f;
            fx.setPaint(new RadialGradientPaint((float) h.x, (float) h.y, fireR,
                new float[]{0f, 0.55f, 1f},
                new Color[]{
                    new Color(255, 178, 66, (int) (118 * pulse)),
                    new Color(246, 126, 38, (int) (52 * pulse)),
                    new Color(240, 108, 24, 0)
                }));
            fx.fillOval((int) (h.x - fireR), (int) (h.y - fireR * 0.62), (int) (fireR * 2), (int) (fireR * 1.24));
        }

        // 3. Heater placement preview cursor with crisp green range circle
        if (placingHeater && pointer != null) {
            float r = (float) HEATER_RADIUS;
            int rx = (int) r, ry = (int) (r * 0.62);
            fx.setColor(new Color(102, 232, 134, 48));
            fx.fillOval((int) pointer.getX() - rx, (int) pointer.getY() - ry, rx * 2, ry * 2);
            fx.setStroke(new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10, new float[]{8, 5}, 0));
            fx.setColor(new Color(138, 255, 162, 235));
            fx.drawOval((int) pointer.getX() - rx, (int) pointer.getY() - ry, rx * 2, ry * 2);
            drawHeaterBrazier(fx, pointer.getX(), pointer.getY(), 0.85f);
        }

        fx.dispose();
    }

    /** Draws Heater braziers + rising embers, chilled frost rims, frozen ice blocks, steam & ice shards. */
    public void renderWorld(Graphics2D g, Collection<Tower> towers,
            java.util.function.Function<Tower, Point2D> centerFn) {
        if (!active) return;
        Graphics2D fx = (Graphics2D) g.create();
        fx.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        // 1. Heater braziers + rising orange embers
        for (Heater h : heaters) {
            drawHeaterBrazier(fx, h.x, h.y, 1.0f);
        }

        // 2. Boss Freezing Gust expanding icy rings
        for (GustRing ring : gustRings) {
            double t = ring.age / GustRing.LIFE;
            int r = (int) (26 + t * 290);
            int a = (int) ((1.0 - t) * 210);
            fx.setStroke(new BasicStroke((float) (4.5 * (1.0 - t) + 1.2)));
            fx.setColor(new Color(162, 234, 255, a));
            fx.drawOval((int) ring.x - r, (int) ring.y - (int) (r * 0.6), r * 2, (int) (r * 1.2));
        }

        // 3. Chilled tower frost rim & Boss-frozen translucent ice block
        for (Tower t : towers) {
            Point2D c = centerFn.apply(t);
            int cx = (int) Math.round(c.getX()), cy = (int) Math.round(c.getY());
            if (isTowerChilled(t) && !isTowerFrozen(t)) {
                // White/pale-blue frost cap on top of chilled tower
                fx.setColor(new Color(216, 244, 255, 195));
                fx.fillArc(cx - 20, cy - 36, 40, 14, 0, 180);
                fx.setColor(new Color(142, 212, 255, 225));
                fx.setStroke(new BasicStroke(2.0f));
                fx.drawArc(cx - 20, cy - 36, 40, 14, 0, 180);
            }
            FrozenState fs = frozenTowers.get(t);
            if (fs != null) {
                // Translucent ice-blue rounded rectangle block encasing the tower
                int bx = cx - 28, by = cy - 48, bw = 56, bh = 58;
                fx.setColor(new Color(138, 222, 255, 138));
                fx.fillRoundRect(bx, by, bw, bh, 14, 14);
                fx.setColor(new Color(224, 248, 255, 228));
                fx.setStroke(new BasicStroke(2.4f));
                fx.drawRoundRect(bx, by, bw, bh, 14, 14);
                // Specular ice sheen
                fx.setColor(new Color(255, 255, 255, 120));
                fx.drawLine(bx + 8, by + 10, bx + 20, by + 22);
                fx.drawLine(bx + 12, by + 6, bx + 26, by + 18);
                // Crack lines as player clicks to break ice
                int cracks = CLICKS_TO_SHATTER - fs.clicksLeft;
                if (cracks >= 1) {
                    fx.setColor(new Color(240, 252, 255, 240));
                    fx.setStroke(new BasicStroke(1.8f));
                    fx.drawLine(cx - 10, by + 12, cx + 4, by + 28);
                    fx.drawLine(cx + 4, by + 28, cx - 6, by + 42);
                }
                if (cracks >= 2) {
                    fx.drawLine(cx + 12, by + 16, cx - 2, by + 32);
                    fx.drawLine(cx - 2, by + 32, cx + 14, by + 46);
                }
                // Click-to-break prompt badge
                fx.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 11));
                String prompt = "Click x" + fs.clicksLeft + " phá băng!";
                int pw = fx.getFontMetrics().stringWidth(prompt);
                fx.setColor(new Color(14, 34, 48, 230));
                fx.fillRoundRect(cx - pw / 2 - 6, by - 22, pw + 12, 18, 8, 8);
                fx.setColor(new Color(172, 240, 255));
                fx.drawString(prompt, cx - pw / 2, by - 9);
            }
        }

        // 4. Barrel heat steam puffs
        for (SteamPuff s : steams) {
            double t = s.age / s.life;
            int r = (int) (3 + t * 8);
            int a = (int) ((1.0 - t) * 125);
            fx.setColor(new Color(242, 248, 255, a));
            fx.fillOval((int) s.x - r, (int) s.y - r, r * 2, r * 2);
        }

        // 5. Ice shatter flying light-blue triangle shards (4-5 pieces)
        for (IceShard sh : shards) {
            float alpha = (float) Math.max(0, 1.0 - sh.age / sh.life);
            Graphics2D sg = (Graphics2D) fx.create();
            sg.translate(sh.x, sh.y);
            sg.rotate(sh.angle);
            int r = sh.size;
            Polygon tri = new Polygon(new int[]{0, -r, r}, new int[]{-r, r, r / 2}, 3);
            sg.setColor(new Color(176, 236, 255, (int) (235 * alpha)));
            sg.fill(tri);
            sg.setColor(new Color(240, 252, 255, (int) (245 * alpha)));
            sg.draw(tri);
            sg.dispose();
        }

        fx.dispose();
    }

    /** Draws Fog Bank mist, 76 diagonal snowflakes, pale-blue cold tint, and 4-corner frost vignette. */
    public void renderEnvironment(Graphics2D g) {
        if (!active) return;
        Graphics2D fx = (Graphics2D) g.create();
        fx.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        // 1. Pale-blue cold screen light (spec: new Color(170, 215, 255, 35))
        fx.setColor(new Color(170, 215, 255, 35));
        fx.fillRect(0, 0, GameMap.WIDTH, GameMap.HEIGHT);

        // 2. Mid-wave Fog Bank mist overlay
        if (fogTimer > 0) {
            float fogAlpha = (float) Math.min(1.0, Math.min(fogTimer / 1.2, (9.5 - fogTimer) / 1.2 + 0.15));
            fx.setColor(new Color(216, 232, 245, (int) (68 * fogAlpha)));
            fx.fillRect(0, 0, GameMap.WIDTH, GameMap.HEIGHT);
            for (int i = 0; i < 4; i++) {
                int mx = (int) (((time * (28 + i * 11) + i * 380) % 1680) - 240);
                int my = 90 + i * 155;
                fx.setPaint(new RadialGradientPaint(mx + 220, my + 60, 240,
                    new float[]{0f, 1f},
                    new Color[]{new Color(230, 242, 252, (int) (72 * fogAlpha)), new Color(230, 242, 252, 0)}));
                fx.fillOval(mx, my, 440, 120);
            }
        }

        // 3. 76 diagonal blizzard snowflakes (2-4px white circles)
        for (Snowflake f : snow) {
            int sz = (int) f.size;
            fx.setColor(coldSnapTimer > 0 ? new Color(245, 252, 255, 225) : new Color(235, 248, 255, 185));
            fx.fillOval((int) f.x, (int) f.y, sz, sz);
        }

        // 4. 4-corner frosted white vignette during Cold Snap or Boss Freezing Gust
        if (vignetteIntensity > 0.02) {
            int alpha = (int) (135 * vignetteIntensity);
            int[][] corners = {{0, 0}, {GameMap.WIDTH, 0}, {0, GameMap.HEIGHT}, {GameMap.WIDTH, GameMap.HEIGHT}};
            for (int[] c : corners) {
                float r = 290f;
                fx.setPaint(new RadialGradientPaint(c[0], c[1], r,
                    new float[]{0f, 0.55f, 1f},
                    new Color[]{new Color(224, 244, 255, alpha), new Color(186, 228, 255, alpha / 2), new Color(186, 228, 255, 0)}));
                fx.fillOval((int) (c[0] - r), (int) (c[1] - r), (int) (r * 2), (int) (r * 2));
            }
        }

        fx.dispose();
    }

    /** Draws Winter HUD elements: Thermometer/Snowflake weather indicator + Trạm sưởi build button. */
    public void renderHud(Graphics2D g, Point2D pointer, int gold) {
        if (!active) return;
        Graphics2D fx = (Graphics2D) g.create();
        fx.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        fx.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        // 1. Thermometer + Snowflake weather status pill (top-right next to status bar)
        boolean cold = isColdSnapActive();
        boolean warn = isColdSnapWarning();
        boolean fog = isFogActive();
        Color bg = cold ? new Color(22, 48, 72, 238)
            : (fog ? new Color(34, 48, 62, 236) : new Color(20, 30, 38, 232));
        Color border = cold ? new Color(148, 232, 255)
            : (warn ? new Color(255, 206, 92) : new Color(128, 172, 202));
        fx.setColor(bg);
        fx.fillRoundRect(weatherHud.x, weatherHud.y, weatherHud.width, weatherHud.height, 14, 14);
        fx.setColor(border);
        fx.setStroke(new BasicStroke(1.8f));
        fx.drawRoundRect(weatherHud.x, weatherHud.y, weatherHud.width, weatherHud.height, 14, 14);

        // Thermometer icon
        int tx = weatherHud.x + 22, ty = weatherHud.y + 15;
        fx.setColor(new Color(216, 236, 250));
        fx.drawRoundRect(tx - 3, ty, 6, 22, 4, 4);
        fx.fillOval(tx - 6, ty + 19, 12, 12);
        fx.setColor(cold ? new Color(118, 224, 255) : new Color(246, 134, 78));
        int mercury = cold ? 6 : (fog ? 11 : 15);
        fx.fillRect(tx - 1, ty + 21 - mercury, 3, mercury + 2);
        fx.fillOval(tx - 4, ty + 21, 8, 8);

        // Spinning snowflake icon
        Graphics2D sf = (Graphics2D) fx.create();
        sf.translate(weatherHud.x + weatherHud.width - 24, weatherHud.y + 31);
        sf.rotate(time * (cold ? 2.4 : 0.7));
        sf.setColor(cold ? new Color(172, 242, 255) : new Color(196, 228, 248));
        sf.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int k = 0; k < 4; k++) {
            sf.drawLine(-9, 0, 9, 0);
            sf.rotate(Math.PI / 4);
        }
        sf.dispose();

        String headline = cold ? String.format("BÃO LẠNH · %.0fs", coldSnapTimer)
            : (warn ? String.format("Sắp có gió rét (%.0fs)!", nextColdSnapIn)
            : (fog ? String.format("SƯƠNG MÙ · %.0fs", fogTimer) : "Mùa Đông · -6°C"));
        String sub = cold ? "Tốc bắn -18% ngoài Trạm sưởi"
            : (fog ? "Tầm bắn -20% · Địch xa mờ" : "Địch di chuyển chậm · Bão tuyết");
        fx.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
        fx.setColor(cold ? new Color(172, 242, 255) : (warn ? new Color(255, 222, 112) : new Color(228, 242, 255)));
        fx.drawString(headline, weatherHud.x + 40, weatherHud.y + 27);
        fx.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 11));
        fx.setColor(new Color(188, 212, 232));
        fx.drawString(sub, weatherHud.x + 40, weatherHud.y + 46);

        // 2. Stylized cartoon Placeable Trạm sưởi / Bếp lửa button (under Base Shield)
        boolean canBuy = gold >= HEATER_COST;
        boolean hot = heaterButtonContains(pointer);
        int hx = heaterButton.x, hy = heaterButton.y, hw = heaterButton.width, hh = heaterButton.height;
        Color hTop = placingHeater ? new Color(255, 178, 56)
            : (canBuy ? (hot ? new Color(242, 148, 44) : new Color(214, 118, 32)) : new Color(56, 52, 48));
        Color hBot = placingHeater ? new Color(196, 98, 18)
            : (canBuy ? (hot ? new Color(178, 84, 18) : new Color(148, 66, 16)) : new Color(36, 34, 32));
        fx.setColor(new Color(28, 18, 12, 235));
        fx.fillRoundRect(hx - 2, hy - 1, hw + 4, hh + 4, 15, 15);
        fx.setColor(hBot.darker());
        fx.fillRoundRect(hx, hy + 3, hw, hh - 2, 13, 13);
        fx.setPaint(new GradientPaint(0, hy, hTop, 0, hy + hh - 4, hBot));
        fx.fillRoundRect(hx, hy, hw, hh - 4, 13, 13);
        fx.setPaint(new GradientPaint(0, hy + 2, new Color(255, 255, 255, canBuy ? 72 : 24), 0, hy + hh * 0.45f, new Color(255, 255, 255, 0)));
        fx.fillRoundRect(hx + 6, hy + 2, hw - 12, hh / 2 - 4, 10, 10);
        fx.setColor(placingHeater ? new Color(255, 244, 168)
            : (canBuy ? new Color(255, 224, 126) : new Color(118, 112, 102)));
        fx.setStroke(new BasicStroke(placingHeater ? 2.2f : 1.6f));
        fx.drawRoundRect(hx + 1, hy + 1, hw - 2, hh - 6, 12, 12);
        // Mini brazier flame icon
        drawMiniFireIcon(fx, hx + 24, hy + 25);
        fx.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
        fx.setColor(placingHeater || canBuy ? new Color(255, 250, 226) : new Color(166, 168, 160));
        fx.drawString(placingHeater ? "Bấm lên bản đồ đặt Trạm sưởi" : "Đặt Trạm sưởi / Bếp lửa",
            hx + 44, hy + 19);
        fx.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 11));
        fx.setColor(canBuy ? new Color(255, 238, 162) : new Color(216, 136, 106));
        fx.drawString(HEATER_COST + " vàng · Chống lạnh & xuyên sương [F]",
            hx + 44, hy + 36);

        fx.dispose();
    }

    /** Renders the frosted Winter Campaign briefing modal on top of all HUD layers. */
    public void renderBriefingOverlay(Graphics2D g, Point2D pointer) {
        if (!active || !briefingOpen) return;
        Graphics2D fx = (Graphics2D) g.create();
        fx.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        fx.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        renderBriefing(fx, pointer);
        fx.dispose();
    }

    private void renderBriefing(Graphics2D g, Point2D pointer) {
        // Frosty translucent dim veil
        g.setColor(new Color(8, 18, 32, 178));
        g.fillRect(0, 0, GameMap.WIDTH, GameMap.HEIGHT);

        int px = 284, py = 148, pw = 712, ph = 420;
        g.drawImage(BriefingArt.HALO,250,88,null);

        // Frosted crystalline panel body
        g.setPaint(new GradientPaint(0, py, new Color(16, 36, 58, 246), 0, py + ph, new Color(10, 22, 38, 248)));
        g.fillRoundRect(px, py, pw, ph, 22, 22);
        // Double frosted ice border
        g.setStroke(new BasicStroke(2.8f));
        g.setPaint(new GradientPaint(0, py, new Color(224, 246, 255), 0, py + ph, new Color(102, 182, 234)));
        g.drawRoundRect(px, py, pw, ph, 22, 22);
        g.setStroke(new BasicStroke(1.2f));
        g.setColor(new Color(188, 232, 255, 115));
        g.drawRoundRect(px + 8, py + 8, pw - 16, ph - 16, 16, 16);

        // Decorative hanging icicles along top inner edge
        int[] icicleX = {px + 42, px + 88, px + 148, px + pw - 152, px + pw - 92, px + pw - 44};
        int[] icicleLen = {16, 24, 12, 14, 22, 16};
        for (int i = 0; i < icicleX.length; i++) {
            int ix = icicleX[i], len = icicleLen[i];
            g.setColor(new Color(204, 240, 255, 175));
            g.fillPolygon(new int[]{ix - 5, ix + 5, ix}, new int[]{py + 2, py + 2, py + 2 + len}, 3);
        }

        // Winter Serif Display Title with ice-white to glacier-blue metallic gradient
        Font titleFont = new Font(Font.SERIF, Font.BOLD, 30);
        String title = "❄  CHIẾN DỊCH MÙA ĐÔNG  ❄";
        g.setFont(titleFont);
        int tw = g.getFontMetrics().stringWidth(title);
        int tx = 640 - tw / 2, ty = py + 62;
        g.setColor(new Color(6, 14, 26, 220));
        g.drawString(title, tx + 2, ty + 3);
        g.setPaint(new GradientPaint(0, ty - 26, new Color(246, 252, 255), 0, ty + 4, new Color(138, 218, 255)));
        g.drawString(title, tx, ty);

        // Frost divider line
        g.setPaint(new GradientPaint(px + 60, 0, new Color(140, 214, 255, 0), 640, 0, new Color(196, 238, 255, 220), true));
        g.fillRect(px + 60, py + 78, pw - 120, 2);

        // Subtitle
        Font subFont = new Font(Font.SERIF, Font.ITALIC, 15);
        g.setFont(subFont);
        String sub = "Cảnh báo thời tiết khắc nghiệt — Nắm vững cơ chế băng giá trước khi tác chiến";
        g.setColor(new Color(184, 222, 246));
        g.drawString(sub, 640 - g.getFontMetrics().stringWidth(sub) / 2, py + 104);

        // 4 clean winter briefing cards (pure BMP glyphs so Windows Serif renders with zero missing boxes)
        String[][] items = {
            {"❄  Bão lạnh & Kẹt nòng", "Trong đợt Bão lạnh, tháp ngoài vùng ấm giảm 18% tốc độ bắn và phủ băng trắng trên nóc."},
            {"◆  Trạm sưởi / Bếp lửa [F] · 65 vàng", "Đặt quanh cụm tháp (vòng xanh hiển thị phạm vi) để chống lạnh và tăng tầm nhìn xuyên sương."},
            {"❖  Đường đóng băng & Sương mù", "Địch di chuyển chậm hơn trên đường tuyết (bộ binh -22%, cơ giới -14%). Sương mù giảm 20% tầm bắn."},
            {"★  Boss Xe tăng Mùa Đông", "Mỗi 10–12 giây tung gió rét đóng băng 1–2 tháp trong 1.8 giây — click 2 lần vào tháp để phá băng!"}
        };
        int rowY = py + 126;
        Font headFont = new Font(Font.SERIF, Font.BOLD, 15);
        Font bodyFont = new Font(Font.SANS_SERIF, Font.PLAIN, 13);
        for (String[] item : items) {
            g.setColor(new Color(22, 46, 72, 195));
            g.fillRoundRect(px + 30, rowY, pw - 60, 50, 12, 12);
            g.setColor(new Color(126, 198, 242, 125));
            g.setStroke(new BasicStroke(1.2f));
            g.drawRoundRect(px + 30, rowY, pw - 60, 50, 12, 12);
            g.setFont(headFont);
            g.setColor(new Color(214, 244, 255));
            g.drawString(item[0], px + 44, rowY + 20);
            g.setFont(bodyFont);
            g.setColor(new Color(188, 216, 236));
            g.drawString(item[1], px + 44, rowY + 40);
            rowY += 56;
        }

        // Frosted ice CTA button
        boolean over = pointer != null && briefingButton.contains(pointer);
        g.setPaint(new GradientPaint(0, briefingButton.y,
            over ? new Color(68, 158, 214) : new Color(40, 114, 168),
            0, briefingButton.y + briefingButton.height,
            over ? new Color(36, 102, 154) : new Color(22, 68, 108)));
        g.fillRoundRect(briefingButton.x, briefingButton.y, briefingButton.width, briefingButton.height, 14, 14);
        g.setColor(over ? new Color(242, 252, 255) : new Color(172, 232, 255));
        g.setStroke(new BasicStroke(2.0f));
        g.drawRoundRect(briefingButton.x, briefingButton.y, briefingButton.width, briefingButton.height, 14, 14);
        Font btnFont = new Font(Font.SERIF, Font.BOLD, 17);
        g.setFont(btnFont);
        String btnTxt = "❄  BẮT ĐẦU CHIẾN ĐẤU";
        g.setColor(new Color(244, 252, 255));
        g.drawString(btnTxt, briefingButton.x + (briefingButton.width - g.getFontMetrics().stringWidth(btnTxt)) / 2,
            briefingButton.y + 29);
    }

    private static final class BriefingArt {
        private static final java.awt.image.BufferedImage HALO=makeHalo();

        private static java.awt.image.BufferedImage makeHalo() {
            var image=new java.awt.image.BufferedImage(780,540,java.awt.image.BufferedImage.TYPE_INT_ARGB_PRE);
            Graphics2D g=image.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            g.setPaint(new RadialGradientPaint(390,270,390,new float[]{0f,.7f,1f},
                new Color[]{new Color(142,216,255,58),new Color(92,174,232,24),new Color(60,140,210,0)}));
            g.fillOval(0,0,image.getWidth(),image.getHeight());
            g.dispose();
            return image;
        }
    }

    private void drawHeaterBrazier(Graphics2D g, double x, double y, float opacity) {
        Graphics2D fx = (Graphics2D) g.create();
        fx.setComposite(AlphaComposite.SrcOver.derive(opacity));
        int ix = (int) Math.round(x), iy = (int) Math.round(y);
        // Dark iron firebowl stand
        fx.setColor(new Color(26, 22, 18, 150));
        fx.fillOval(ix - 14, iy + 2, 28, 10);
        fx.setColor(new Color(62, 54, 48));
        fx.fillRoundRect(ix - 11, iy - 7, 22, 11, 6, 6);
        fx.setColor(new Color(138, 118, 92));
        fx.drawRoundRect(ix - 11, iy - 7, 22, 11, 6, 6);
        // Flickering warm orange-yellow fire
        double fl = Math.sin(time * 11.0 + x);
        int fh = (int) (15 + fl * 3);
        fx.setColor(new Color(244, 104, 24, 235));
        fx.fillPolygon(new int[]{ix - 8, ix + 8, ix + (int) (fl * 2)}, new int[]{iy - 5, iy - 5, iy - 5 - fh}, 3);
        fx.setColor(new Color(255, 226, 98, 245));
        fx.fillPolygon(new int[]{ix - 4, ix + 4, ix}, new int[]{iy - 5, iy - 5, iy - 3 - fh * 2 / 3}, 3);
        // Rising warm ember sparks
        for (int i = 0; i < 4; i++) {
            double p = (time * 1.6 + i * 0.27 + x * 0.01) % 1.0;
            int ex = ix + (int) (Math.sin(time * 6 + i * 2) * 9);
            int ey = iy - 12 - (int) (p * 34);
            fx.setColor(new Color(255, 206, 78, (int) ((1.0 - p) * 235)));
            fx.fillOval(ex - 1, ey - 1, 3, 3);
        }
        fx.dispose();
    }

    private void drawMiniFireIcon(Graphics2D g, int x, int y) {
        g.setColor(new Color(242, 106, 26));
        g.fillPolygon(new int[]{x - 7, x + 7, x}, new int[]{y + 5, y + 5, y - 11}, 3);
        g.setColor(new Color(255, 224, 92));
        g.fillPolygon(new int[]{x - 4, x + 4, x}, new int[]{y + 5, y + 5, y - 5}, 3);
    }
}
