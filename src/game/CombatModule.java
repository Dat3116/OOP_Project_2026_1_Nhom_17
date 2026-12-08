package game;

import audio.GameAudio.Cue;
import entities.Enemy;
import entities.EnemyType;
import entities.Projectile;
import entities.PatrolAircraft;
import entities.Tower;
import entities.TowerType;
import java.awt.BasicStroke;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.MultipleGradientPaint;
import java.awt.Point;
import java.awt.RadialGradientPaint;
import java.awt.geom.AffineTransform;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import map.GameMap;
import map.Path;
import map.TowerSlot;
import render.BattlefieldArt;
import render.NightLighting;
import render.SpriteAssets;
import ui.BattleHud;
import render.ShellImpactEffects;

public final class CombatModule implements GameModule {
    private static final Color RANGE_FILL=new Color(163,192,101,41);
    private static final Color RANGE_EDGE=new Color(212,226,151,164);
    private static final Color MAX_RANGE_EDGE=new Color(212,226,151,94);
    private static final float[] SCAN_FADE_STOPS={0,.62f,1};
    private static final Color[] SCAN_FADE_COLORS={
        new Color(238,199,120,62),new Color(236,207,139,50),new Color(228,209,147,29)
    };
    private static final double SCAN_HALF_DEGREES=Math.toDegrees(Tower.SCAN_HALF_ANGLE);
    private static final Color BLIND_FILL=new Color(179,96,67,40);
    private static final Color BLIND_EDGE=new Color(237,140,94,215);
    private static final Color RAIL=new Color(39,39,27,228);
    private static final Color AMBER=new Color(235,201,117);
    private static final Color NIGHT_HP=new Color(255,221,130);
    private static final BasicStroke RANGE_STROKE=new BasicStroke(1.5f,BasicStroke.CAP_ROUND,
        BasicStroke.JOIN_ROUND,10,new float[]{7,5},0);
    private static final BasicStroke SCAFFOLD_STROKE=new BasicStroke(2,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND);
    private static final Comparator<WorldLayer> DEPTH_ORDER=Comparator.comparingDouble(WorldLayer::y);
    private static final double HIT_EFFECT_SECONDS=.46;
    private static final double WAVE_NOTICE_SECONDS=2.4;
    private static final int TOTAL_WAVES=CombatBalance.waveCount();

    private final Game game;
    private final Map<String, Tower> towers = new LinkedHashMap<>();
    private final Map<String, Construction> constructions = new LinkedHashMap<>();
    private final List<Enemy> enemies = new ArrayList<>();
    private final List<Projectile> projectiles = new ArrayList<>();
    private final BattleHud hud=new BattleHud();
    private final NightLighting lighting=new NightLighting();
    private final Ellipse2D.Double rangeOverlay=new Ellipse2D.Double();
    private final Arc2D.Double scanSector=new Arc2D.Double(Arc2D.PIE);
    private RadialGradientPaint scanPaint;
    private final Ellipse2D.Double blindRange=new Ellipse2D.Double();
    private final Path2D.Double rangeRing=new Path2D.Double(Path2D.WIND_EVEN_ODD);
    private final ui.TowerActionEffects actionEffects=new ui.TowerActionEffects();
    private final EnemyCombat enemyCombat;
    private final Map<Tower,Aim> aims=new IdentityHashMap<>();
    private final Map<Projectile,ProjectileFlight> flights=new IdentityHashMap<>();
    private final Map<Enemy,Double> headings=new IdentityHashMap<>();
    private final Map<Enemy,Double> hitAt=new IdentityHashMap<>();
    private final ArrayDeque<Impact> impacts=new ArrayDeque<>();
    private final ShellImpactEffects shellEffects=new ShellImpactEffects();
    private final List<WorldLayer> worldLayers=new ArrayList<>();
    private GameMap map;
    private Tower selectedTower;
    private TowerSlot menuSlot;
    private double visualTime,waveStartedAt,nightFactor;
    private int gold;
    private int baseHealth;
    private int kills;
    private int spawned;
    private int wave;
    private int spawnedThisWave,groundSpawnedThisWave;
    private int maxBaseHealth;
    private RiskConfiguration risk=RiskConfiguration.NONE;
    private double splashDamageScale=1;
    private double spawnTimer;
    private double intermissionTimer;
    private boolean waveRewardPaid;
    private CombatBalance.Settings balance;
    private double firstWaveCountdown;
    private String message = "";

    private record Impact(double x,double y,TowerType type,double time,double blastRadius,double shockRadius) {}
    private record WorldLayer(double x,double y,Tower tower,Construction build,Enemy enemy) {}
    private static final class Aim {
        private double angle=-2.55;
        private double firedAt=Double.NEGATIVE_INFINITY;

        private void turn(double target,double maxStep) {
            double delta=Math.atan2(Math.sin(target-angle),Math.cos(target-angle));
            angle+=Math.max(-maxStep,Math.min(maxStep,delta));
        }
    }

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
        enemyCombat=new EnemyCombat(game);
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
        menuSlot=null;
        visualTime=0;
        waveStartedAt=Double.NEGATIVE_INFINITY;
        balance=CombatBalance.settings(game.getDifficulty());
        risk=game.getBattle().risk();
        splashDamageScale=risk.multiplier(RiskConfiguration.Condition.SPLASH);
        gold=risk.apply(RiskConfiguration.Condition.START_GOLD,balance.gold());
        maxBaseHealth=risk.apply(RiskConfiguration.Condition.BASE_HEALTH,balance.baseHp());
        baseHealth=maxBaseHealth;
        kills = 0;
        spawned = 0;
        wave = 1;
        nightFactor=0;
        game.getAudioSettings().getPlayback().startBattleMusic();
        spawnedThisWave = 0;
        groundSpawnedThisWave=0;
        spawnTimer = 0;
        intermissionTimer = 0;
        firstWaveCountdown=balance.firstWaveDelay();
        waveRewardPaid=false;
        message = "Bấm vào bệ trống để mở danh sách tháp.";
    }

    @Override
    public void onSessionEnded() {
        actionEffects.clear();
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
        headings.clear();
        hitAt.clear();
        impacts.clear();
        worldLayers.clear();
        aims.clear();
        flights.clear();
        enemyCombat.reset();
        selectedTower = null;
        menuSlot=null;
        map = null;
    }

    @Override
    public int getEnemyCount() {
        return enemies.size();
    }

    @Override public void onMatchFinished(GameState result) {
        game.getRecords().record(game.getBattle(),result==GameState.VICTORY,wave,TOTAL_WAVES,kills,baseHealth,gold);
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

        visualTime+=deltaSeconds;
        if(game.getDifficulty().hasNight()) nightFactor=nextNightFactor(nightFactor,wave,deltaSeconds);
        game.setAmbientNight(nightFactor);
        while(!impacts.isEmpty()&&visualTime-impacts.peekFirst().time()>=HIT_EFFECT_SECONDS) {
            impacts.removeFirst();
        }
        hitAt.values().removeIf(time->visualTime-time>.16);
        firstWaveCountdown = Math.max(0, firstWaveCountdown - deltaSeconds);

        CombatBalance.Wave lineup=CombatBalance.wave(game.getDifficulty(),wave);
        int waveEnemyLimit=lineup.spawns().size();
        if (firstWaveCountdown == 0 && spawnedThisWave < waveEnemyLimit) {
            spawnTimer -= deltaSeconds;
            while (spawnTimer <= 0 && spawnedThisWave < waveEnemyLimit) {
                CombatBalance.Spawn spawn=lineup.spawns().get(spawnedThisWave);
                spawnEnemy(spawn.type(),lineup.modifiers(balance,wave,risk));
                spawnTimer+=spawn.delayAfter()*balance.spawnPace();
            }
        }

        for (Enemy enemy : enemies) {
            enemy.rememberScanPosition();
            if(enemy instanceof PatrolAircraft) continue;
            double oldX=enemy.getX(),oldY=enemy.getY();
            enemy.update(deltaSeconds);
            double dx=enemy.getX()-oldX,dy=enemy.getY()-oldY;
            if(enemy.getType().isAirborne()&&Math.abs(dx)+Math.abs(dy)>.01) {
                headings.put(enemy,Math.atan2(dy,dx));
            }
        }
        enemyCombat.moveAircraft(deltaSeconds,visualTime,towers.values(),enemies);
        Iterator<Enemy> enemyIterator = enemies.iterator();
        while (enemyIterator.hasNext()) {
            Enemy enemy = enemyIterator.next();
            if (enemy.hasReachedEnd()) {
                baseHealth = Math.max(0, baseHealth - 1);
                game.getTutorial().trigger(Tutorial.Tip.LEAK);
                headings.remove(enemy);
                hitAt.remove(enemy);
                enemyIterator.remove();
            }
        }

        for(Tower tower:towers.values()) if(tower.getType().isScoutRadar()) {
            Point2D origin=game.getMapRenderer().getPaintedCenter(tower.getSlot());
            tower.scan(deltaSeconds,visualTime,enemies,origin);
        }
        updateConstructions(deltaSeconds);
        boolean night=isNight();
        for (Tower tower : towers.values()) {
            if(tower.getType().isScoutRadar()||tower.getHp()<=0) continue;
            Aim aim=aims.computeIfAbsent(tower,unused->new Aim());
            Point2D origin=game.getMapRenderer().getPaintedCenter(tower.getSlot());
            Enemy tracking=tower.targetInRange(enemies,origin,night,visualTime);
            Point2D launch=origin;
            double targetAngle=aim.angle;
            if(tracking!=null) {
                targetAngle=BattlefieldArt.aimAngle(tracking.getX()-origin.getX(),tracking.getY()-origin.getY());
                aim.turn(targetAngle,8*deltaSeconds);
                if(tower.getType().targetsAir()) {
                    Point muzzle=BattlefieldArt.muzzle(tower.getType(),targetAngle);
                    launch=new Point2D.Double(origin.getX()+muzzle.x,origin.getY()+muzzle.y);
                }
            }
            Projectile projectile=tower.fire(deltaSeconds,tracking,launch,origin,night,visualTime);
            if (projectile != null) {
                projectiles.add(projectile);
                aim.angle=targetAngle;
                aim.firedAt=visualTime;
                if(!tower.getType().targetsAir()) {
                    Point muzzle=tower.getType()==TowerType.MACHINE_GUN
                        ?BattlefieldArt.firingMuzzle(tower.getType(),aim.angle):BattlefieldArt.muzzle(tower.getType(),aim.angle);
                    flights.put(projectile,new ProjectileFlight(projectile,origin,muzzle));
                }
                if(tower.getType().usesShell()) {
                    play(tower.getType()==TowerType.MORTAR_82?Cue.FIRE_MORTAR:Cue.FIRE_ARTILLERY);
                }
                if(tower.getType().targetsAir()) play(Cue.FIRE_RADAR);
            }
        }
        enemyCombat.resolveAttacks(deltaSeconds,visualTime,towers.values(),enemies);
        Iterator<Tower> damaged=towers.values().iterator();
        while(damaged.hasNext()) {
            Tower tower=damaged.next();
            if(tower.getHp()>0) {
                if(tower.getHp()<tower.getMaxHp()) game.getTutorial().trigger(Tutorial.Tip.DAMAGED);
                continue;
            }
            damaged.remove();
            aims.remove(tower);
            tower.getSlot().release();
            if(menuSlot==tower.getSlot()) closeMenu();
            message=tower.getType().getDisplayName()+" đã bị phá hủy.";
        }
        Iterator<Projectile> projectileIterator = projectiles.iterator();
        while (projectileIterator.hasNext()) {
            Projectile projectile=projectileIterator.next();
            Enemy target=projectile.getTarget();
            double x=projectile.getX(),y=projectile.getY();
            if (projectile.update(deltaSeconds,enemies,splashDamageScale)) {
                projectileIterator.remove();
                flights.remove(projectile);
            } else {
                ProjectileFlight flight=flights.get(projectile);
                if(flight!=null) flight.advance(Math.hypot(projectile.getX()-x,projectile.getY()-y));
            }
            if(projectile.hasImpacted()) noteImpact(projectile,target);
        }

        enemyIterator = enemies.iterator();
        while (enemyIterator.hasNext()) {
            Enemy enemy = enemyIterator.next();
            if (enemy.isDead()) {
                gold+=risk.apply(RiskConfiguration.Condition.REWARD,enemy.getReward());
                kills++;
                headings.remove(enemy);
                hitAt.remove(enemy);
                enemyIterator.remove();
            } else if(enemy instanceof PatrolAircraft plane&&plane.hasDeparted()) {
                headings.remove(enemy);
                hitAt.remove(enemy);
                enemyIterator.remove();
            }
        }

        if (baseHealth <= 0) {
            game.finishGame(GameState.GAME_OVER);
            return;
        }
        if(spawnedThisWave==waveEnemyLimit&&enemies.isEmpty()&&!enemyCombat.hasIncomingBombs()) {
            if(!waveRewardPaid) {
                gold+=lineup.clearGold();
                waveRewardPaid=true;
                if(wave==1) game.getTutorial().trigger(Tutorial.Tip.WAVE_2);
                if(wave==2) game.getTutorial().trigger(Tutorial.Tip.WAVE_3);
                if(game.getTutorial().isOpen()) return;
            }
            if (wave == TOTAL_WAVES) {
                game.finishGame(GameState.VICTORY);
            } else {
                intermissionTimer += deltaSeconds;
                if (intermissionTimer >= balance.intermission()) {
                    wave++;
                    game.getAudioSettings().getPlayback().setBattleWave(wave);
                    spawnedThisWave = 0;
                    groundSpawnedThisWave=0;
                    spawnTimer = 0;
                    intermissionTimer = 0;
                    waveRewardPaid=false;
                }
            }
        } else {
            intermissionTimer = 0;
        }
    }

    static double nextNightFactor(double current,int wave,double seconds) {
        double step=seconds*.35;
        return wave%2==0?Math.min(1,current+step):Math.max(0,current-step);
    }

    private boolean isNight() { return game.getDifficulty().hasNight()&&(wave&1)==0; }

    private void noteImpact(Projectile projectile,Enemy target) {
        hitAt.put(target,visualTime);
        if(impacts.size()==80) impacts.removeFirst();
        TowerType type=projectile.getType();
        impacts.addLast(new Impact(target.getX(),projectile.getTargetY(),type,visualTime,
            projectile.getSplashRadius(),projectile.getShockwaveRadius()));
        play(switch(type) {
            case MACHINE_GUN -> Cue.IMPACT_MACHINE_GUN;
            case MORTAR_82 -> Cue.IMPACT_MORTAR;
            case ARTILLERY_105 -> Cue.IMPACT_ARTILLERY;
            case RADAR -> Cue.IMPACT_RADAR;
            case SCOUT_RADAR -> throw new IllegalStateException("Support radar cannot fire");
        });
    }

    private void play(Cue cue) {
        game.getAudioSettings().getPlayback().play(cue);
    }

    private void spawnEnemy(EnemyType type,Enemy.Modifiers modifiers) {
        if(type.isAirborne()) {
            double lane=map.getId().equals("dien-bien")?260+65*(spawned%4):
                Math.max(180,map.getPaths().get(0).getEnd().y);
            enemies.add(new PatrolAircraft(lane,spawned%2==0,modifiers,balance.airPasses()));
        } else {
            int route=CombatBalance.route(game.getDifficulty(),wave,groundSpawnedThisWave++,spawned,map.getPaths().size());
            Path path=map.getPaths().get(route);
            enemies.add(new Enemy(type,path,modifiers));
        }
        if(spawnedThisWave==0) {
            waveStartedAt=visualTime;
            play(Cue.WAVE);
        }
        spawned++;
        spawnedThisWave++;
    }

    private int getEnemyLimitForWave(int wave) {
        return CombatBalance.wave(game.getDifficulty(),wave).spawns().size();
    }

    private String getTowerLimitMessage(TowerType type) {
        if (game.getDifficulty() == Difficulty.HARD) {
            if (getCurrentTowerCount() >= CombatBalance.HARD_TOWER_LIMIT) {
                return "Chế độ Khó chỉ cho phép tối đa " + CombatBalance.HARD_TOWER_LIMIT
                    + " tháp tổng cộng.";
            }
        }
        if (game.getDifficulty() == Difficulty.EASY) {
            return null;
        }

        int limit=CombatBalance.towerLimit(game.getDifficulty(),type);
        if (getTowerCount(type) >= limit) {
            String difficultyName=game.getDifficulty().label();
            return "Chế độ " + difficultyName + " giới hạn " + type.getDisplayName() + " ở "
                + limit + " tháp.";
        }
        return null;
    }

    private int getCurrentTowerCount() {
        return towers.size() + constructions.size();
    }

    private String getTypeQuota(TowerType type) {
        if(game.getDifficulty()==Difficulty.EASY) return "";
        return getTowerCount(type)+"/"+CombatBalance.towerLimit(game.getDifficulty(),type);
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
                if(menuSlot==tower.getSlot()) selectedTower=tower;
                iterator.remove();
                message = "Đã xây xong " + tower.getType().getDisplayName() + ".";
            }
        }
    }

    @Override
    public void onSlotSelected(TowerSlot slot) {
        selectedTower = null;
        menuSlot=null;
        if (slot == null || map == null || !map.getTowerSlots().contains(slot)) {
            return;
        }
        Tower existing = towers.get(slot.getId());
        Construction construction = constructions.get(slot.getId());
        if (existing==null && construction==null && slot.isOccupied()) {
            message = "Bệ này đã có công trình.";
            game.clearSlotSelection();
            return;
        }
        menuSlot=slot;
        selectedTower=existing;
        hud.anchor(game.getMapRenderer().getPaintedCenter(slot),game.getBattle().availableTowers());
        play(Cue.CLICK);
    }

    private String buildProblem(TowerSlot slot,TowerType type) {
        if(!game.getBattle().allows(type)) return "Tháp này bị khóa trong trận hiện tại.";
        if(slot.isOccupied()) {
            return "Bệ này đã có công trình.";
        }
        if(constructions.size()>=CombatBalance.CONSTRUCTION_LIMIT) {
            return "Chỉ có thể xây tối đa "+CombatBalance.CONSTRUCTION_LIMIT+" tháp cùng lúc.";
        }
        String towerLimitMessage = getTowerLimitMessage(type);
        if (towerLimitMessage != null) {
            return towerLimitMessage;
        }
        if (gold < type.getCost()) return "Cần thêm " + (type.getCost()-gold) + " vàng.";
        return null;
    }

    private void build(TowerType type) {
        TowerSlot slot=menuSlot;
        if(slot==null) return;
        String problem=buildProblem(slot,type);
        if(problem!=null) {
            message=problem;
            return;
        }
        if (!slot.occupy()) {
            message = "Bệ này đã có công trình.";
            return;
        }
        Tower tower = new Tower(slot,type);
        constructions.put(slot.getId(), new Construction(tower));
        gold -= type.getCost();
        message = "Đang xây " + type.getDisplayName() + ".";
        closeMenu();
    }

    @Override
    public boolean onPointerPressed(Point2D.Double point, int button) {
        if(map==null) return false;
        Construction construction=menuSlot==null?null:constructions.get(menuSlot.getId());
        if(menuSlot!=null&&hud.contains(point,selectedTower==null&&construction==null)) {
            if(button==MouseEvent.BUTTON1) {
                BattleHud.Action action=hud.actionAt(point,selectedTower,construction!=null);
                hud.press(action);
                switch(action) {
                    case CLOSE -> closeMenu();
                    case UPGRADE -> upgrade();
                    case REPAIR -> repair();
                    case SELL,CANCEL_BUILD -> removeTower(menuSlot);
                    case NONE -> {
                        TowerType type=hud.towerAt(point);
                        if(selectedTower==null&&construction==null&&type!=null) build(type);
                    }
                }
            }
            return true;
        }
        if(button!=MouseEvent.BUTTON3) return false;
        TowerSlot slot=map.findSlot(point);
        return slot!=null&&removeTower(slot);
    }

    private boolean removeTower(TowerSlot slot) {
        Construction construction = constructions.remove(slot.getId());
        if (construction != null) {
            slot.release();
            gold += construction.tower.getType().getCost();
            if(menuSlot==slot) closeMenu();
            message = "Đã hủy xây tháp, hoàn lại toàn bộ vàng.";
            play(Cue.CLICK);
            return true;
        }
        Tower tower = towers.remove(slot.getId());
        if (tower == null) {
            return false;
        }
        int refund=tower.getSellValue();
        gold+=refund;
        actionEffects.add(BattleHud.Action.SELL,game.getMapRenderer().getPaintedCenter(slot),visualTime);
        aims.remove(tower);
        slot.release();
        if(menuSlot==slot) closeMenu();
        message="Đã bán tháp, nhận "+refund+" vàng.";
        play(Cue.CLICK);
        return true;
    }

    private void closeMenu() {
        menuSlot=null;
        selectedTower=null;
        game.clearSlotSelection();
    }

    @Override
    public boolean onKeyPressed(int keyCode) {
        TowerType requestedType = TowerType.forKey(keyCode);
        if (requestedType != null && menuSlot!=null && selectedTower==null
            && !constructions.containsKey(menuSlot.getId())) {
            build(requestedType);
            return true;
        }
        if(keyCode==KeyEvent.VK_X&&menuSlot!=null) return removeTower(menuSlot);
        if (selectedTower == null) {
            return false;
        }
        if (keyCode == KeyEvent.VK_U) {
            upgrade();
            return true;
        }
        return false;
    }

    private void upgrade() {
        if(selectedTower.isMaxLevel()) {
            message="Tháp đã đạt cấp tối đa.";
            return;
        }
        int cost=selectedTower.getUpgradeCost();
        if(gold<cost) {
            message="Không đủ vàng nâng cấp.";
        } else if(selectedTower.upgrade()) {
            gold-=cost;
            actionEffects.add(BattleHud.Action.UPGRADE,game.getMapRenderer().getPaintedCenter(selectedTower.getSlot()),visualTime);
            message="Đã nâng tháp lên cấp "+selectedTower.getLevel()+".";
            play(Cue.UPGRADE);
        }
    }

    private void repair() {
        int cost=selectedTower.getRepairCost();
        if(cost==0) return;
        if(gold<cost) {
            message="Cần "+cost+" vàng để sửa tháp.";
            return;
        }
        gold-=cost;
        selectedTower.repair();
        game.getTutorial().complete(Tutorial.Tip.DAMAGED);
        actionEffects.add(BattleHud.Action.REPAIR,game.getMapRenderer().getPaintedCenter(selectedTower.getSlot()),visualTime);
        message="Đã sửa "+selectedTower.getType().getDisplayName()+".";
        play(Cue.UPGRADE);
    }

    @Override
    public void renderGround(Graphics2D g) {
        var renderer=game.getMapRenderer();
        for(Tower tower:towers.values()) renderer.drawBuiltTowerGround(g,tower.getSlot());
        if(impacts.isEmpty()) return;
        for(Impact impact:impacts) {
            if(impact.blastRadius()>0) shellEffects.draw(g,impact.x(),impact.y(),impact.blastRadius(),
                impact.shockRadius(),impactProgress(impact),impact.type()==TowerType.MORTAR_82);
        }
    }

    @Override
    public void renderWorld(Graphics2D g) {
        boolean night=nightFactor>.02;
        worldLayers.clear();
        for(Tower tower:towers.values()) addTowerLayer(tower,null);
        for(Construction build:constructions.values()) addTowerLayer(build.tower,build);
        // Ground shadows go behind the sorted actors regardless of their screen positions.
        for(WorldLayer layer:worldLayers) drawTowerShadow(g,layer);
        for(Enemy enemy:enemies) {
            BattlefieldArt.enemyShadow(g,enemy.getType(),(int)Math.round(enemy.getX()),(int)Math.round(enemy.getY()),
                bodyHeading(enemy));
            if(!enemy.getType().isAirborne())
                worldLayers.add(new WorldLayer(enemy.getX(),enemy.getY(),null,null,enemy));
        }
        if(night&&nightFactor>.10) drawGroundLights(g);
        drawRange(g);
        worldLayers.sort(DEPTH_ORDER);
        for(WorldLayer layer:worldLayers) {
            int x=(int)Math.round(layer.x()),y=(int)Math.round(layer.y());
            if(layer.enemy()!=null) {
                drawEnemy(g,layer.enemy(),x,y,night);
            } else if(layer.build()!=null) {
                drawConstruction(g,layer.build(),x,y);
            } else {
                Tower tower=layer.tower();
                Aim aim=aims.get(tower);
                if(tower.getType().isScoutRadar())
                    BattlefieldArt.tower(g,tower.getType(),tower.getLevel(),x,y,tower.getScanAngle(),0);
                else if(aim==null) BattlefieldArt.tower(g,tower.getType(),tower.getLevel(),x,y);
                else BattlefieldArt.tower(g,tower.getType(),tower.getLevel(),x,y,aim.angle,
                    Math.max(0,1-(visualTime-aim.firedAt)/.20));
                if(!night) drawTowerHealth(g,tower,x,y,false);
                else if(nightFactor>.10) {
                    var previous=g.getComposite();
                    NightLighting.power(g,nightFactor);
                    lighting.towerLens(g,tower.getType(),x,y,aim==null?-2.55:aim.angle);
                    g.setComposite(previous);
                }
            }
        }
        if(!night) enemyCombat.drawEffects(g,visualTime);
        for(Enemy enemy:enemies) if(enemy.getType().isAirborne()) {
            drawEnemy(g,enemy,(int)Math.round(enemy.getX()),(int)Math.round(enemy.getY()),night);
        }
        if(night) {
            drawNight(g);
            enemyCombat.drawEffects(g,visualTime);
        }
        if(isNight()) for(Enemy enemy:enemies) if(enemy.isRadarDetected(visualTime)) {
            BattlefieldArt.enemyDetection(g,enemy.getType(),(int)Math.round(enemy.getX()),(int)Math.round(enemy.getY()));
        }
        for(Projectile projectile:projectiles) drawProjectile(g,projectile);
        for(Impact impact:impacts) drawImpact(g,impact);
        actionEffects.draw(g,visualTime);
    }

    private void drawGroundLights(Graphics2D graphics) {
        Graphics2D g=(Graphics2D)graphics.create();
        NightLighting.power(g,nightFactor);
        if(map.getId().equals("dien-bien")) lighting.bunker(g);
        for(WorldLayer layer:worldLayers) if(layer.tower()!=null&&layer.build()==null) {
            Tower tower=layer.tower();
            Aim aim=aims.get(tower);
            lighting.towerGround(g,tower.getType(),(int)Math.round(layer.x()),(int)Math.round(layer.y()),
                aim==null?-2.55:aim.angle);
        }
        for(Enemy enemy:enemies) {
            var type=enemy.getType();
            if(type==EnemyType.TANK||type==EnemyType.JEEP)
                lighting.vehicleGround(g,type,(int)Math.round(enemy.getX()),(int)Math.round(enemy.getY()),bodyHeading(enemy));
        }
        g.dispose();
    }

    private void drawNight(Graphics2D g) {
        lighting.shade(g,nightFactor);
        for(WorldLayer layer:worldLayers) if(layer.tower()!=null&&layer.build()==null)
            drawTowerHealth(g,layer.tower(),(int)Math.round(layer.x()),(int)Math.round(layer.y()),true);
        for(Enemy enemy:enemies) {
            int x=(int)Math.round(enemy.getX()),y=(int)Math.round(enemy.getY());
            BattlefieldArt.enemyHealth(g,enemy.getType(),x,y,enemy.getHp(),enemy.getMaxHp(),true);
            if(enemy.getType()==EnemyType.TANK||enemy.getType()==EnemyType.JEEP)
                drawVehicleFlash(g,enemy,x,y,bodyHeading(enemy));
        }
    }

    private static void drawTowerHealth(Graphics2D g,Tower tower,int x,int y,boolean night) {
        if(tower.getHp()>=tower.getMaxHp()) return;
        g.setColor(RAIL);
        g.fillRoundRect(x-17,y+13,34,6,5,5);
        g.setColor(night?NIGHT_HP:AMBER);
        g.fillRect(x-16,y+15,32*tower.getHp()/tower.getMaxHp(),night?3:2);
    }

    private void drawTowerShadow(Graphics2D g,WorldLayer layer) {
        Tower tower=layer.tower();
        int x=(int)Math.round(layer.x()),y=(int)Math.round(layer.y());
        var original=g.getComposite();
        if(layer.build()!=null) g.setComposite(AlphaComposite.SrcOver.derive(constructionOpacity(layer.build())));
        Aim aim=aims.get(tower);
        if(aim==null) BattlefieldArt.towerShadow(g,tower.getType(),x,y);
        else BattlefieldArt.towerShadow(g,tower.getType(),x,y,aim.angle);
        g.setComposite(original);
    }

    private double bodyHeading(Enemy enemy) {
        double heading=enemy.getRouteHeading();
        return Double.isNaN(heading)?headings.getOrDefault(enemy,0.0):heading;
    }

    private void drawEnemy(Graphics2D g,Enemy enemy,int x,int y,boolean night) {
        double heading=bodyHeading(enemy);
        double aim=enemyCombat.weaponHeading(enemy,heading);
        BattlefieldArt.enemyBody(g,enemy.getType(),x,y,enemy.getDistanceTraveled(),heading,aim,hitAt.containsKey(enemy));
        if(!night) {
            BattlefieldArt.enemyHealth(g,enemy.getType(),x,y,enemy.getHp(),enemy.getMaxHp(),false);
            drawVehicleFlash(g,enemy,x,y,heading);
        } else if(nightFactor>.10) {
            var type=enemy.getType();
            if(type.isAirborne()||type==EnemyType.TANK||type==EnemyType.JEEP) {
                var previous=g.getComposite();
                NightLighting.power(g,nightFactor);
                if(type.isAirborne()) lighting.aircraftLights(g,x,y,BattlefieldArt.altitude(type),heading,visualTime);
                else lighting.vehicleLenses(g,type,x,y,heading);
                g.setComposite(previous);
            }
        }
    }

    private void drawVehicleFlash(Graphics2D g,Enemy enemy,int x,int y,double heading) {
        if(enemy.getType()==EnemyType.TANK||enemy.getType()==EnemyType.JEEP) {
            double flash=enemyCombat.weaponFlash(enemy,visualTime);
            if(flash>0) BattlefieldArt.vehicleFlash(g,enemy.getType(),x,y,heading,enemyCombat.weaponHeading(enemy,heading),flash);
        }
    }

    private void addTowerLayer(Tower tower,Construction build) {
        Point2D point=game.getMapRenderer().getPaintedCenter(tower.getSlot());
        worldLayers.add(new WorldLayer(point.getX(),point.getY(),tower,build,null));
    }

    private void drawRange(Graphics2D g) {
        if(game.getState()!=GameState.PLAYING) return;
        if(menuSlot==null) {
            Point2D pointer=game.getPointer();
            if(pointer==null) return;
            for(Enemy enemy:enemies) {
                if(enemy.getType()==EnemyType.TANK&&Math.abs(pointer.getX()-enemy.getX())<=37
                    &&pointer.getY()>=enemy.getY()-60&&pointer.getY()<=enemy.getY()+12) {
                    drawRange(g,enemy.getX(),enemy.getY(),enemyCombat.tankRange(),EnemyCombat.TANK_MIN_RANGE);
                    break;
                }
            }
            return;
        }
        TowerType preview=hud.towerAt(game.getPointer());
        boolean previewing=selectedTower==null && !constructions.containsKey(menuSlot.getId()) && preview!=null;
        if(selectedTower==null&&!previewing) return;
        TowerType type=previewing?preview:selectedTower.getType();
        double range=previewing?type.getRange():selectedTower.getRange();
        double vision=type.nightVisionRange(range);
        Point2D center=game.getMapRenderer().getPaintedCenter(menuSlot);
        double x=center.getX(),y=center.getY();
        if(type.isScoutRadar()) {
            drawRange(g,x,y,range,0);
            if(!previewing) drawScanFan(g,selectedTower.getScanAngle());
        } else if(isNight()&&vision<range) {
            setRangeEllipse(x,y,range);
            g.setStroke(RANGE_STROKE);
            g.setColor(MAX_RANGE_EDGE);
            g.draw(rangeOverlay);
            drawRange(g,x,y,vision,type.getMinimumRange());
        } else {
            drawRange(g,x,y,range,type.getMinimumRange());
        }
    }

    private void setRangeEllipse(double x,double y,double range) {
        double height=range*BattlefieldArt.groundAspect();
        rangeOverlay.setFrame(x-range,y-height,range*2,height*2);
    }

    private void drawScanFan(Graphics2D g,double angle) {
        double center=-Math.toDegrees(angle%(2*Math.PI));
        if(scanPaint==null||scanSector.x!=rangeOverlay.x||scanSector.y!=rangeOverlay.y
            ||scanSector.width!=rangeOverlay.width||scanSector.height!=rangeOverlay.height) {
            var projection=new AffineTransform();
            projection.translate(rangeOverlay.getCenterX(),rangeOverlay.getCenterY());
            projection.scale(rangeOverlay.width/2,rangeOverlay.height/2);
            var origin=new Point2D.Double();
            scanPaint=new RadialGradientPaint(origin,1,origin,SCAN_FADE_STOPS,SCAN_FADE_COLORS,
                MultipleGradientPaint.CycleMethod.NO_CYCLE,MultipleGradientPaint.ColorSpaceType.SRGB,projection);
        }
        scanSector.setArc(rangeOverlay.x,rangeOverlay.y,rangeOverlay.width,rangeOverlay.height,
            center-SCAN_HALF_DEGREES,2*SCAN_HALF_DEGREES,Arc2D.PIE);
        var previousPaint=g.getPaint();
        g.setPaint(scanPaint);
        g.fill(scanSector);
        g.setPaint(previousPaint);
    }

    private void drawRange(Graphics2D g,double x,double y,double range,double minimum) {
        setRangeEllipse(x,y,range);
        g.setColor(RANGE_FILL);
        if(minimum>0) {
            double depth=minimum*BattlefieldArt.groundAspect();
            blindRange.setFrame(x-minimum,y-depth,minimum*2,depth*2);
            rangeRing.reset();
            rangeRing.append(rangeOverlay,false);
            rangeRing.append(blindRange,false);
            g.fill(rangeRing);
            g.setColor(BLIND_FILL);
            g.fill(blindRange);
            g.setStroke(RANGE_STROKE);
            g.setColor(BLIND_EDGE);
            g.draw(blindRange);
        } else {
            g.fill(rangeOverlay);
        }
        g.setStroke(RANGE_STROKE);
        g.setColor(RANGE_EDGE);
        g.draw(rangeOverlay);
    }

    private void drawConstruction(Graphics2D g,Construction build,int x,int y) {
        double progress=1-build.remainingSeconds/build.totalSeconds;
        g.setComposite(AlphaComposite.SrcOver.derive(constructionOpacity(build)));
        BattlefieldArt.tower(g,build.tower.getType(),0,x,y);
        g.setComposite(AlphaComposite.SrcOver);
        g.setColor(RAIL);
        g.fillRoundRect(x-28,y+7,56,9,6,6);
        g.setColor(AMBER);
        g.fillRoundRect(x-26,y+9,(int)Math.round(52*progress),5,5,5);
        g.setStroke(SCAFFOLD_STROKE);
        g.drawLine(x-24,y+3,x-24,y-15);
        g.drawLine(x+24,y+3,x+24,y-15);
        g.drawLine(x-24,y-10,x-13,y-14);
        g.drawLine(x+12,y-14,x+24,y-10);
    }

    private static float constructionOpacity(Construction build) {
        return (float)(.28+.62*(1-build.remainingSeconds/build.totalSeconds));
    }

    private void drawProjectile(Graphics2D g,Projectile projectile) {
        ProjectileFlight flight=flights.get(projectile);
        if(flight!=null) {
            flight.draw(g,projectile);
            return;
        }
        SpriteAssets.projectile(g,SpriteAssets.effectFor(projectile.getType()),
            projectile.getX(),projectile.getY(),projectile.getHeading());
    }

    private void drawImpact(Graphics2D g,Impact impact) {
        SpriteAssets.impact(g,SpriteAssets.effectFor(impact.type()),impact.x(),impact.y(),impactProgress(impact));
    }

    private double impactProgress(Impact impact) {
        return (visualTime-impact.time())/HIT_EFFECT_SECONDS;
    }

    @Override
    public void renderOverlay(Graphics2D g) {
        hud.status(g,gold,baseHealth,maxBaseHealth,wave,TOTAL_WAVES,game.getDifficulty(),
            spawnedThisWave,getEnemyLimitForWave(wave),enemies.size(),kills,isNight());
        if(game.getState()!=GameState.PLAYING) return;
        drawWaveNotice(g);
        if(!game.isDebug()) hud.message(g,message);
        if(menuSlot==null) return;
        Point2D pointer=game.getPointer();
        Construction construction=constructions.get(menuSlot.getId());
        if(selectedTower!=null) {
            hud.towerMenu(g,selectedTower,pointer,gold);
        } else if(construction!=null) {
            hud.constructionMenu(g,construction.tower,construction.remainingSeconds,construction.totalSeconds,pointer);
        } else {
            String capacity=game.getDifficulty()==Difficulty.HARD
                ?"Tổng số tháp  "+getCurrentTowerCount()+"/"+CombatBalance.HARD_TOWER_LIMIT:"";
            hud.buildMenu(g,pointer,type->buildProblem(menuSlot,type),this::getTypeQuota,capacity);
        }
    }

    private void drawWaveNotice(Graphics2D g) {
        if(firstWaveCountdown>0) {
            hud.waveNotice(g,"Chuẩn bị đợt 1",
                "Địch xuất hiện sau "+(int)Math.ceil(firstWaveCountdown)+" giây",
                firstWaveCountdown/balance.firstWaveDelay(),false);
        } else if(intermissionTimer>0) {
            double remaining=balance.intermission()-intermissionTimer;
            hud.waveNotice(g,"Đợt "+wave+" đã bị đẩy lùi",
                !CombatBalance.wave(wave).includesAircraft()&&CombatBalance.wave(wave+1).includesAircraft()
                    ?"Đợt "+(wave+1)+" có máy bay · Chuẩn bị Radar phòng không"
                    :"Đợt "+(wave+1)+" bắt đầu sau "+(int)Math.ceil(remaining)+" giây",
                remaining/balance.intermission(),false);
        } else {
            double age=visualTime-waveStartedAt;
            if(age<WAVE_NOTICE_SECONDS) {
                hud.waveNotice(g,wave==TOTAL_WAVES?"Đợt tấn công cuối":"Đợt "+wave+" bắt đầu",
                    getEnemyLimitForWave(wave)+" đơn vị đang tiến vào trận",
                    1-age/WAVE_NOTICE_SECONDS,true);
            }
        }
    }
}
