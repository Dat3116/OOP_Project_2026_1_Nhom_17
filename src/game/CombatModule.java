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
import java.awt.Point;
import java.awt.RenderingHints;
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
import map.AmbientScene;
import map.GroundRange;
import map.Path;
import map.TowerSlot;
import ui.BattlefieldArt;
import ui.ReviewedArt;
import ui.BattleHud;

public final class CombatModule implements GameModule {
    private static final Color RANGE_FILL=new Color(163,192,101,41);
    private static final Color RANGE_EDGE=new Color(212,226,151,164);
    private static final Color BLIND_FILL=new Color(179,96,67,40);
    private static final Color BLIND_EDGE=new Color(237,140,94,215);
    private static final Color RAIL=new Color(39,39,27,228);
    private static final Color AMBER=new Color(235,201,117);
    private static final BasicStroke RANGE_STROKE=new BasicStroke(1.5f,BasicStroke.CAP_ROUND,
        BasicStroke.JOIN_ROUND,10,new float[]{7,5},0);
    private static final BasicStroke SCAFFOLD_STROKE=new BasicStroke(2,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND);
    private static final Comparator<WorldLayer> DEPTH_ORDER=Comparator.comparingDouble(WorldLayer::y);
    private static final double HIT_EFFECT_SECONDS=.46;
    private static final double WAVE_NOTICE_SECONDS=2.4;
    private static final double NIGHT_RANGE_FACTOR=.50;
    private static final int BASE_SHIELD_COST=200;
    private static final double[][] BASE_FIRE_OFFSETS={
        {-17,14},{19,8},{-1,-14},{-37,2},{41,-2},{-5,20}
    };
    private int totalWaves() { return CombatBalance.waveCount(game.getDifficulty()); }

    private final Game game;
    private final Map<String, Tower> towers = new LinkedHashMap<>();
    private final Map<String, Construction> constructions = new LinkedHashMap<>();
    private final List<Enemy> enemies = new ArrayList<>();
    private final List<Projectile> projectiles = new ArrayList<>();
    private final BattleHud hud=new BattleHud();
    private final Ellipse2D.Double rangeOverlay=new Ellipse2D.Double();
    private final Ellipse2D.Double blindRange=new Ellipse2D.Double();
    private final Path2D.Double rangeRing=new Path2D.Double(Path2D.WIND_EVEN_ODD);
    private final ui.TowerActionEffects actionEffects=new ui.TowerActionEffects();
    private final TrenchDefense trenchDefense;
    private final WinterModeSystem winter=new WinterModeSystem();
    private final FinalMapSystem finalMap=new FinalMapSystem();
    private final java.util.function.Predicate<Enemy> canTakeSplash=enemy->!finalMap.isBossShielded(enemy);
    private final ui.ShellImpactEffects shellEffects=new ui.ShellImpactEffects();
    private final Tutorial tutorial=new Tutorial();
    private final ui.TutorialPanel tutorialPanel=new ui.TutorialPanel();
    private final Map<Tower,Aim> aims=new IdentityHashMap<>();
    private final Map<Projectile,ProjectileFlight> flights=new IdentityHashMap<>();
    private final Map<Enemy,Double> headings=new IdentityHashMap<>();
    private final Map<Enemy,Double> hitAt=new IdentityHashMap<>();
    private final ArrayDeque<Impact> impacts=new ArrayDeque<>();
    private final List<BaseSpark> baseSparks=new ArrayList<>();
    private final List<WorldLayer> worldLayers=new ArrayList<>();
    private final List<LootChest> lootChests=new ArrayList<>();
    private final List<LootToast> lootToasts=new ArrayList<>();
    private final Map<String,DestroyedTower> destroyedTowers=new LinkedHashMap<>();
    private GameMap map;
    private Tower selectedTower;
    private TowerSlot menuSlot;
    private double visualTime,waveStartedAt,nightFactor;
    private double baseX=1055,baseY=132;
    private double baseHitAt=Double.NEGATIVE_INFINITY,shieldFlashAt=Double.NEGATIVE_INFINITY;
    private double tempShieldTimer;
    private int reviveCharges;
    private int gold;
    private int baseHealth;
    private int maxBaseHealth;
    private int baseShields;
    private int baseBreachCount;
    private int kills;
    private int spawned;
    private int groundSpawned;
    private int wave;
    private int spawnedThisWave;
    private double spawnTimer;
    private double intermissionTimer;
    private boolean waveRewardPaid;
    private CombatBalance.Settings balance;
    private double firstWaveCountdown;
    private String message = "";

    private record Impact(double x,double y,TowerType type,double time,double blastRadius,double shockwaveRadius) {}
    private enum LootKind { REVIVE_TOWER,TEMP_SHIELD_1S,TREASURE_TICKET }
    private record DestroyedTower(TowerSlot slot,TowerType type,int level) {}
    private static final class LootChest {
        private static final double LIFE=18.0;
        private final double x,y;
        private final LootKind kind;
        private double age;
        private LootChest(double x,double y,LootKind kind) {
            this.x=x;this.y=y;this.kind=kind;
        }
    }
    private static final class LootToast {
        private static final double LIFE=2.2;
        private final double x,y;
        private final String text;
        private final Color color;
        private double age;
        private LootToast(double x,double y,String text,Color color) {
            this.x=x;this.y=y;this.text=text;this.color=color;
        }
    }
    private static final class BaseSpark {
        private double x,y,vx,vy,age,life;
        private final boolean shield;
        private BaseSpark(double x,double y,double vx,double vy,double life,boolean shield) {
            this.x=x;this.y=y;this.vx=vx;this.vy=vy;this.life=life;this.shield=shield;
        }
    }
    private record WorldLayer(double x,double y,Tower tower,Construction build,Enemy enemy) {}
    private static final class Aim {
        private double angle=-2.55;
        private double beamAngle=-2.55;
        private double sweepPhase;
        private double firedAt=Double.NEGATIVE_INFINITY;

        private Aim(int seed) {
            sweepPhase=(seed*1.37)%(Math.PI*2);
        }

        private void turn(double target,double maxStep) {
            double delta=Math.atan2(Math.sin(target-angle),Math.cos(target-angle));
            angle+=Math.max(-maxStep,Math.min(maxStep,delta));
        }

        private void smoothBeam(double target,double deltaSeconds,double rate) {
            double delta=Math.atan2(Math.sin(target-beamAngle),Math.cos(target-beamAngle));
            beamAngle+=delta*(1-Math.exp(-rate*deltaSeconds));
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
        trenchDefense=new TrenchDefense(game);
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
        nightFactor=0;
        baseHitAt=Double.NEGATIVE_INFINITY;
        shieldFlashAt=Double.NEGATIVE_INFINITY;
        baseSparks.clear();
        lootChests.clear();
        lootToasts.clear();
        destroyedTowers.clear();
        tempShieldTimer=0;
        reviveCharges=0;
        winter.reset(map.getAmbientScene()==AmbientScene.WINTER);
        finalMap.reset(map.getAmbientScene()==AmbientScene.CUSTOM);
        waveStartedAt=Double.NEGATIVE_INFINITY;
        balance=CombatBalance.settings(game.getDifficulty());
        Commander cmd=game.getCommander();
        gold=balance.gold()+cmd.startingGoldBonus();
        maxBaseHealth=balance.baseHp()+cmd.baseHpBonus();
        baseHealth=maxBaseHealth;
        baseShields=0;
        baseBreachCount=0;
        TreasureVault.BattleBonuses bonuses=game.getTreasureVault().claimBattleBonuses();
        if(bonuses.hasAny()) {
            gold+=bonuses.gold();
            baseShields+=bonuses.shields();
            reviveCharges+=bonuses.revives();
        }
        Point2D base=map.getBasePosition();
        baseX=base.getX(); baseY=base.getY();
        kills = 0;
        spawned = 0;
        groundSpawned = 0;
        wave = 1;
        game.getAudioSettings().getPlayback().setBattleWave(wave);
        spawnedThisWave = 0;
        spawnTimer = 0;
        intermissionTimer = 0;
        firstWaveCountdown=balance.firstWaveDelay();
        waveRewardPaid=false;
        message = (baseShields>0||reviveCharges>0||gold>balance.gold())
            ? "Đã nhận quà Vòng quay kho báu cho trận này! Bấm vào bệ trống để xây tháp."
            : "Bấm vào bệ trống để mở danh sách tháp. Nhấn H để xem hướng dẫn nhanh.";
        tutorial.startMatch(game.getDifficulty());
        tutorial.trigger(Tutorial.Tip.WELCOME);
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
        baseSparks.clear();
        lootChests.clear();
        lootToasts.clear();
        destroyedTowers.clear();
        tempShieldTimer=0;
        reviveCharges=0;
        winter.reset(false);
        finalMap.reset(false);
        worldLayers.clear();
        aims.clear();
        flights.clear();
        trenchDefense.reset();
        selectedTower = null;
        menuSlot=null;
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
        finalMap.tickCardAnimation(deltaSeconds);
        if(tutorial.isReferenceOpen()||tutorial.active()!=null||winter.isBriefingOpen()||finalMap.isCardSelectionOpen()) return;

        visualTime+=deltaSeconds;
        BattlefieldArt.setSkinTime(visualTime);
        tempShieldTimer=Math.max(0,tempShieldTimer-deltaSeconds);
        lootChests.removeIf(c->{ c.age+=deltaSeconds; return c.age>=LootChest.LIFE; });
        lootToasts.removeIf(t->{ t.age+=deltaSeconds; return t.age>=LootToast.LIFE; });
        double targetNight=isNightForWave(wave)?1.0:0.0;
        if(nightFactor<targetNight) nightFactor=Math.min(targetNight,nightFactor+deltaSeconds*.28);
        else if(nightFactor>targetNight) nightFactor=Math.max(targetNight,nightFactor-deltaSeconds*.28);
        SkinTheme weaponSkin=BattlefieldArt.getAllyWeaponSkin();
        impacts.removeIf(impact->visualTime-impact.time()>=Math.max(HIT_EFFECT_SECONDS,
            ui.SkinOverlayArt.impactDuration(weaponSkin,impact.type())));
        Iterator<BaseSpark> sparkIt=baseSparks.iterator();
        while(sparkIt.hasNext()) {
            BaseSpark s=sparkIt.next();
            s.age+=deltaSeconds;
            if(s.age>=s.life) { sparkIt.remove(); continue; }
            s.x+=s.vx*deltaSeconds;
            s.y+=s.vy*deltaSeconds;
            s.vy+=(s.shield?38:135)*deltaSeconds;
        }
        hitAt.values().removeIf(time->visualTime-time>.16);
        updateConstructions(deltaSeconds);
        firstWaveCountdown = Math.max(0, firstWaveCountdown - deltaSeconds);

        CombatBalance.Wave lineup=CombatBalance.wave(game.getDifficulty(),wave);
        int waveEnemyLimit=lineup.spawns().size();
        if (firstWaveCountdown == 0 && spawnedThisWave < waveEnemyLimit) {
            spawnTimer -= deltaSeconds;
            while (spawnTimer <= 0 && spawnedThisWave < waveEnemyLimit) {
                CombatBalance.Spawn spawn=lineup.spawns().get(spawnedThisWave);
                Enemy.Modifiers baseMod=lineup.modifiers(balance,wave);
                Enemy.Modifiers finalMod=finalMap.isActive()
                    ?new Enemy.Modifiers(baseMod.health()*finalMap.enemyHpMultiplier(),baseMod.speed(),baseMod.damage())
                    :baseMod;
                spawnEnemy(spawn.type(),finalMod);
                spawnTimer+=spawn.delayAfter()*balance.spawnPace()*finalMap.spawnPaceMultiplier();
            }
        }

        for (Enemy enemy : enemies) {
            if(enemy instanceof PatrolAircraft) continue;
            double oldX=enemy.getX(),oldY=enemy.getY();
            enemy.update(deltaSeconds*winter.enemySpeedMultiplier(enemy.getType())*finalMap.enemySpeedMultiplier(enemy));
            double dx=enemy.getX()-oldX,dy=enemy.getY()-oldY;
            if(enemy.getType().isAirborne()&&Math.abs(dx)+Math.abs(dy)>.01) {
                headings.put(enemy,Math.atan2(dy,dx));
            }
        }
        Iterator<Enemy> enemyIterator = enemies.iterator();
        while (enemyIterator.hasNext()) {
            Enemy enemy = enemyIterator.next();
            if (enemy.hasReachedEnd()) {
                if(baseShields>0) {
                    baseShields--;
                    kills++;
                    shieldFlashAt=visualTime;
                    spawnBaseSparks(20,true);
                    play(Cue.IMPACT_RADAR);
                    message="Khiên căn cứ đã chặn đứng 1 địch lao tới!"
                        +(baseShields>0?" (Còn "+baseShields+" khiên)":"");
                } else {
                    baseHealth = Math.max(0, baseHealth - 1);
                    baseBreachCount++;
                    baseHitAt=visualTime;
                    spawnBaseSparks(26,false);
                    play(Cue.IMPACT_ARTILLERY);
                    tutorial.trigger(Tutorial.Tip.LEAK);
                    message="Địch đã lọt vào nhà chính! ("+baseHealth+"/"+maxBaseHealth+" HP)";
                }
                headings.remove(enemy);
                hitAt.remove(enemy);
                enemyIterator.remove();
            }
        }

        for (Tower tower : towers.values()) {
            Aim aim=aims.computeIfAbsent(tower,t->new Aim(t.getSlot().getId().hashCode()));
            Point2D origin=game.getMapRenderer().getPaintedCenter(tower.getSlot());
            double rateMul=winter.towerFireRateMultiplier(tower)*finalMap.towerFireRateMultiplier(tower);
            if(rateMul<=0) continue; // Frozen by Winter Boss or paralyzed by Final Boss
            double range=effectiveRange(tower.getType(),tower.getRange(),origin);
            Enemy tracking=tower.targetInRange(enemies,origin,range);
            Point2D launch=origin;
            double targetAngle=aim.angle;
            if(tracking!=null) {
                targetAngle=BattlefieldArt.aimAngle(tracking.getX()-origin.getX(),tracking.getY()-origin.getY());
                aim.turn(targetAngle,8*deltaSeconds*rateMul);
                if(tower.getType().targetsAir()) {
                    Point muzzle=BattlefieldArt.missileOrigin(targetAngle);
                    launch=new Point2D.Double(origin.getX()+muzzle.x,origin.getY()+muzzle.y);
                }
            }
            Commander cmd=game.getCommander();
            double dmgMul=tracking!=null
                ?cmd.bossDamageMultiplier(tracking.getType())*finalMap.damageMultiplier(tower.getType(),tracking)
                :1.0;
            if(finalMap.isBossShielded(tracking)) dmgMul=0.02;
            Projectile projectile=tower.fire(deltaSeconds*rateMul,tracking,launch,dmgMul,cmd.splashMultiplier());
            if (projectile != null) {
                projectiles.add(projectile);
                finalMap.recordTowerDamage(tower,tower.getDamage());
                aim.angle=targetAngle;
                aim.firedAt=visualTime;
                Point steamMuzzle=tower.getType()==TowerType.MACHINE_GUN
                    ?BattlefieldArt.firingMuzzle(tower.getType(),aim.angle):BattlefieldArt.muzzle(tower.getType(),aim.angle);
                winter.onTowerFired(tower,origin.getX()+steamMuzzle.x,origin.getY()+steamMuzzle.y);
                flights.put(projectile,new ProjectileFlight(projectile,origin,steamMuzzle,
                    BattlefieldArt.projectileLaunchHeading(tower.getType(),aim.angle)));
                if(tower.getType().usesShell()) {
                    play(tower.getType()==TowerType.MORTAR_82?Cue.FIRE_MORTAR:Cue.FIRE_ARTILLERY);
                }
                if(tower.getType().targetsAir()) play(Cue.FIRE_RADAR);
            }
            double desiredBeam=tower.getType()==TowerType.RADAR
                ?(visualTime*1.35+aim.sweepPhase)%(Math.PI*2)
                :(tracking!=null?aim.angle:aim.angle+Math.sin(visualTime*.85+aim.sweepPhase)*.52);
            aim.smoothBeam(desiredBeam,deltaSeconds,tracking!=null?6.5:3.2);
        }
        trenchDefense.update(deltaSeconds,visualTime,towers.values(),enemies,false);
        winter.update(deltaSeconds,towers.values(),enemies,
            t->game.getMapRenderer().getPaintedCenter(t.getSlot()),
            firstWaveCountdown<=0&&(!enemies.isEmpty()||spawnedThisWave<waveEnemyLimit),
            m->message=m);
        finalMap.update(deltaSeconds,towers.values(),enemies,map,
            t->game.getMapRenderer().getPaintedCenter(t.getSlot()),
            enemies::add,
            m->message=m,
            ()->play(Cue.IMPACT_ARTILLERY));
        Iterator<Tower> damaged=towers.values().iterator();
        while(damaged.hasNext()) {
            Tower tower=damaged.next();
            if(tower.getHp()<tower.getMaxHp()) tutorial.trigger(Tutorial.Tip.DAMAGED);
            if(tower.getHp()>0) continue;
            destroyedTowers.put(tower.getSlot().getId(),
                new DestroyedTower(tower.getSlot(),tower.getType(),tower.getLevel()));
            damaged.remove();
            aims.remove(tower);
            tower.getSlot().release();
            if(menuSlot==tower.getSlot()) closeMenu();
            message=tower.getType().getDisplayName()+" đã bị phá hủy."
                +(reviveCharges>0?" Bấm vào bệ đó để hồi sinh!":"");
        }
        Iterator<Projectile> projectileIterator = projectiles.iterator();
        while (projectileIterator.hasNext()) {
            Projectile projectile=projectileIterator.next();
            Enemy target=projectile.getTarget();
            double x=projectile.getX(),y=projectile.getY();
            if (projectile.update(deltaSeconds,enemies,canTakeSplash)) {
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
                gold += (int) Math.round(enemy.getReward() * finalMap.killGoldMultiplier());
                kills++;
                maybeDropLootChest(enemy);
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
        if(spawnedThisWave==waveEnemyLimit&&enemies.isEmpty()&&!trenchDefense.hasIncomingBombs()) {
            if(!waveRewardPaid) {
                gold+=(int)Math.round(lineup.clearGold()*game.getCommander().waveRewardMultiplier());
                waveRewardPaid=true;
                if(wave==1) {
                    message="Đợt 2 là Ban đêm: tầm bắn giảm 50%! Xây Radar phòng không để khôi phục tầm bắn.";
                    tutorial.trigger(Tutorial.Tip.WAVE_2);
                }
                if(wave==2) tutorial.trigger(Tutorial.Tip.WAVE_3);
                if(finalMap.isActive()&&wave<totalWaves()) finalMap.openWaveCardSelection(wave);
            }
            if (wave == totalWaves()) {
                game.finishGame(GameState.VICTORY, baseHealth, maxBaseHealth);
            } else {
                intermissionTimer += deltaSeconds;
                if (intermissionTimer >= balance.intermission()) {
                    wave++;
                    finalMap.onWaveStarted(wave);
                    int extraSquads=finalMap.consumeExtraArmorSquad();
                    if(extraSquads>0&&map!=null&&!map.getPaths().isEmpty()) {
                        Enemy.Modifiers m=lineup.modifiers(balance,wave);
                        for(int s=0;s<extraSquads;s++) {
                            enemies.add(new Enemy(EnemyType.JEEP,map.getPaths().get(0),m));
                            enemies.add(new Enemy(EnemyType.JEEP,map.getPaths().get(0),m));
                            enemies.add(new Enemy(EnemyType.TANK,map.getPaths().get(0),m));
                        }
                    }
                    game.getAudioSettings().getPlayback().setBattleWave(wave);
                    spawnedThisWave = 0;
                    spawnTimer = 0;
                    intermissionTimer = 0;
                    waveRewardPaid=false;
                }
            }
        } else {
            intermissionTimer = 0;
        }
    }

    private void noteImpact(Projectile projectile,Enemy target) {
        hitAt.put(target,visualTime);
        if(impacts.size()==80) impacts.removeFirst();
        TowerType type=projectile.getType();
        double y=target.getY()-BattlefieldArt.altitude(target.getType())
            -ui.SkinOverlayArt.projectileBodyOffset(BattlefieldArt.getAllyWeaponSkin(),type,target.getType());
        impacts.addLast(new Impact(target.getX(),y,
            type,visualTime,projectile.getSplashRadius(),projectile.getShockwaveRadius()));
        play(switch(type) {
            case MACHINE_GUN -> Cue.IMPACT_MACHINE_GUN;
            case MORTAR_82 -> Cue.IMPACT_MORTAR;
            case ARTILLERY_105 -> Cue.IMPACT_ARTILLERY;
            case RADAR -> Cue.IMPACT_RADAR;
        });
    }

    private void play(Cue cue) {
        game.getAudioSettings().getPlayback().play(cue);
    }

    private void spawnEnemy(EnemyType type,Enemy.Modifiers modifiers) {
        if (map.getPaths().isEmpty()) {
            throw new IllegalStateException("The selected map has no enemy paths");
        }
        Path path = map.getPaths().get(CombatBalance.route(game.getDifficulty(),wave,groundSpawned,spawned,map.getPaths().size()));
        enemies.add(type.isAirborne()?new PatrolAircraft(260+65*(spawned%4),spawned%2==0,modifiers,balance.airPasses())
            :new Enemy(type,path,modifiers));
        if(!type.isAirborne()) groundSpawned++;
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
            String difficultyName = switch(game.getDifficulty()) {
                case HARD -> "Khó";
                case CUSTOM -> "Tùy chỉnh";
                default -> "Thường";
            };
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
        if (existing==null && construction==null && !slot.isOccupied()
            && reviveCharges>0 && destroyedTowers.containsKey(slot.getId())) {
            reviveTowerAt(slot);
            game.clearSlotSelection();
            return;
        }
        if (existing==null && construction==null && slot.isOccupied()) {
            message = "Bệ này đã có công trình.";
            game.clearSlotSelection();
            return;
        }
        menuSlot=slot;
        selectedTower=existing;
        hud.anchor(game.getMapRenderer().getPaintedCenter(slot));
        play(Cue.CLICK);
    }

    private String buildProblem(TowerSlot slot,TowerType type) {
        if(slot.isOccupied()||towers.containsKey(slot.getId())||constructions.containsKey(slot.getId())
            ||game.getSquads().squadAt(slot)!=null||game.getSquads().hasPendingOrder(slot)) {
            return "Bệ này đã có công trình.";
        }
        if(constructions.size()>=CombatBalance.CONSTRUCTION_LIMIT) {
            return "Chỉ có thể xây tối đa "+CombatBalance.CONSTRUCTION_LIMIT+" tháp cùng lúc.";
        }
        String towerLimitMessage = getTowerLimitMessage(type);
        if (towerLimitMessage != null) {
            return towerLimitMessage;
        }
        int cost=game.getCommander().adjustedCost(type.getCost());
        if (gold < cost) return "Cần thêm " + (cost-gold) + " vàng.";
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
        destroyedTowers.remove(slot.getId());
        constructions.put(slot.getId(), new Construction(tower));
        gold -= game.getCommander().adjustedCost(type.getCost());
        tutorial.complete(Tutorial.Tip.WELCOME);
        message = "Đang xây " + type.getDisplayName() + ".";
        closeMenu();
    }

    @Override
    public boolean onPointerPressed(Point2D.Double point, int button) {
        if(map==null) return false;
        if(tutorial.isReferenceOpen()) {
            tutorial.closeReference();
            return true;
        }
        if(tutorial.active()!=null) {
            switch(tutorialPanel.tipAt(point)) {
                case NEXT -> { tutorial.dismiss(); play(Cue.CLICK); return true; }
                case SKIP -> {
                    tutorial.disable();
                    message="Đã tắt hướng dẫn. Nhấn H bất cứ lúc nào để xem bảng tra cứu.";
                    play(Cue.CLICK);
                    return true;
                }
                case PANEL,NONE -> { return true; }
            }
        }
        if(winter.isBriefingOpen()) {
            if(button==MouseEvent.BUTTON1) {
                winter.clickBriefing(point);
                play(Cue.CLICK);
            }
            return true;
        }
        if(finalMap.isCardSelectionOpen()) {
            if(button==MouseEvent.BUTTON1&&finalMap.handleCardClick(point,cardCallbacks())) {
                play(Cue.UPGRADE);
            }
            return true;
        }
        if(button==MouseEvent.BUTTON1&&hud.shieldContains(point)) {
            buyBaseShield();
            return true;
        }
        if(winter.isActive()) {
            if(button==MouseEvent.BUTTON3&&winter.isPlacingHeater()) {
                winter.cancelHeaterPlacement();
                message="Đã hủy đặt Trạm sưởi.";
                return true;
            }
            if(button==MouseEvent.BUTTON1&&winter.heaterButtonContains(point)) {
                if(!winter.isPlacingHeater()&&gold<WinterModeSystem.HEATER_COST) {
                    message="Cần "+WinterModeSystem.HEATER_COST+" vàng để đặt Trạm sưởi (thiếu "+(WinterModeSystem.HEATER_COST-gold)+" vàng).";
                } else {
                    winter.toggleHeaterPlacement(gold);
                    message=winter.isPlacingHeater()?"Bấm vào vị trí gần các tháp để đặt Trạm sưởi (chuột phải để hủy).":"Đã hủy đặt Trạm sưởi.";
                }
                play(Cue.CLICK);
                return true;
            }
            if(button==MouseEvent.BUTTON1&&winter.isPlacingHeater()) {
                if(gold>=WinterModeSystem.HEATER_COST&&winter.placeHeaterAt(point.x,point.y)) {
                    gold-=WinterModeSystem.HEATER_COST;
                    play(Cue.BUILD);
                    message="Đã đặt Trạm sưởi! Các tháp trong vòng ấm được chống lạnh & tăng tầm nhìn xuyên sương.";
                }
                return true;
            }
            if(button==MouseEvent.BUTTON1&&winter.clickFrozenTower(point,towers.values(),
                t->game.getMapRenderer().getPaintedCenter(t.getSlot()),()->play(Cue.IMPACT_RADAR))) {
                return true;
            }
        }
        if(button==MouseEvent.BUTTON1&&tryCollectChest(point)) {
            return true;
        }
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
        if(button==MouseEvent.BUTTON1&&menuSlot==null
            &&Math.hypot(point.x-baseX,point.y-baseY)<=68&&map.findSlot(point)==null) {
            buyBaseShield();
            return true;
        }
        if(button!=MouseEvent.BUTTON3) return false;
        TowerSlot slot=map.findSlot(point);
        return slot!=null&&removeTower(slot);
    }

    private void buyBaseShield() {
        if(baseShields>0) {
            message="Nhà chính đang có Khiên bảo vệ (chặn 1 lính hoặc 1 phương tiện địch).";
            return;
        }
        if(gold<BASE_SHIELD_COST) {
            message="Cần "+BASE_SHIELD_COST+" vàng để kích hoạt Khiên căn cứ (thiếu "+(BASE_SHIELD_COST-gold)+" vàng).";
            return;
        }
        gold-=BASE_SHIELD_COST;
        baseShields=1;
        shieldFlashAt=visualTime;
        spawnBaseSparks(14,true);
        play(Cue.UPGRADE);
        message="Đã bật Khiên căn cứ — chặn 1 lính hoặc 1 phương tiện địch lọt vào.";
    }

    private void spawnBaseSparks(int count,boolean shield) {
        var rng=java.util.concurrent.ThreadLocalRandom.current();
        for(int i=0;i<count;i++) {
            double angle=rng.nextDouble(-Math.PI*.95,-Math.PI*.05);
            double speed=shield?rng.nextDouble(45,125):rng.nextDouble(55,155);
            double ox=baseX-8+rng.nextDouble(-22,22);
            double oy=baseY+14+rng.nextDouble(-10,10);
            baseSparks.add(new BaseSpark(ox,oy,Math.cos(angle)*speed,Math.sin(angle)*speed-24,
                rng.nextDouble(.45,.95),shield));
        }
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
        if(winter.isBriefingOpen()) {
            if(keyCode==KeyEvent.VK_ESCAPE||keyCode==KeyEvent.VK_ENTER||keyCode==KeyEvent.VK_SPACE) {
                winter.dismissBriefing();
                play(Cue.CLICK);
            }
            return true;
        }
        if(finalMap.isCardSelectionOpen()) {
            int idx=keyCode==KeyEvent.VK_1?0:keyCode==KeyEvent.VK_2?1:keyCode==KeyEvent.VK_3?2:-1;
            if(idx>=0&&finalMap.handleCardKey(idx,cardCallbacks())) play(Cue.UPGRADE);
            return true;
        }
        if(keyCode==KeyEvent.VK_H) {
            tutorial.toggleReference();
            return true;
        }
        if(tutorial.isReferenceOpen()) {
            if(keyCode==KeyEvent.VK_ESCAPE) tutorial.closeReference();
            return true;
        }
        if(tutorial.active()!=null) {
            if(keyCode==KeyEvent.VK_ESCAPE) tutorial.dismiss();
            return true;
        }
        if (keyCode == KeyEvent.VK_B) {
            buyBaseShield();
            return true;
        }
        if (keyCode == KeyEvent.VK_F && winter.isActive()) {
            if(!winter.isPlacingHeater()&&gold<WinterModeSystem.HEATER_COST) {
                message="Cần "+WinterModeSystem.HEATER_COST+" vàng để đặt Trạm sưởi.";
            } else {
                winter.toggleHeaterPlacement(gold);
            }
            return true;
        }
        if (keyCode == KeyEvent.VK_ESCAPE && winter.isPlacingHeater()) {
            winter.cancelHeaterPlacement();
            return true;
        }
        if (game.isDebug() && keyCode>=KeyEvent.VK_3 && keyCode<=KeyEvent.VK_5) {
            return false;
        }
        TowerType requestedType = TowerType.forKey(keyCode);
        if (requestedType != null && menuSlot!=null && selectedTower==null
            && !constructions.containsKey(menuSlot.getId())) {
            build(requestedType);
            return true;
        }
        if (selectedTower == null) {
            return false;
        }
        if (keyCode == KeyEvent.VK_U) {
            upgrade();
            return true;
        }
        return keyCode==KeyEvent.VK_X && removeTower(selectedTower.getSlot());
    }

    private void upgrade() {
        if(selectedTower.isMaxLevel()) {
            message="Tháp đã đạt cấp tối đa.";
            return;
        }
        int cost=game.getCommander().adjustedCost(selectedTower.getUpgradeCost());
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
        tutorial.complete(Tutorial.Tip.DAMAGED);
        actionEffects.add(BattleHud.Action.REPAIR,game.getMapRenderer().getPaintedCenter(selectedTower.getSlot()),visualTime);
        message="Đã sửa "+selectedTower.getType().getDisplayName()+".";
        play(Cue.UPGRADE);
    }

    private FinalMapSystem.CardCallbacks cardCallbacks() {
        return new FinalMapSystem.CardCallbacks() {
            @Override public void addGold(int amount) { gold+=amount; }
            @Override public void addShield(int amount) { baseShields+=amount; shieldFlashAt=visualTime; }
            @Override public void healBase(int amount) { baseHealth=Math.min(maxBaseHealth,baseHealth+amount); }
            @Override public void addReviveCharge(int amount) { reviveCharges+=amount; }
            @Override public void repairAllTowers() { for(Tower t:towers.values()) t.repair(); }
            @Override public void setMessage(String msg) { message=msg; }
        };
    }

    @Override
    public void renderGround(Graphics2D g) {
        var renderer=game.getMapRenderer();
        for(Tower tower:towers.values()) renderer.drawBuiltTowerGround(g,tower.getSlot());
        winter.renderGround(g,game.getPointer());
        finalMap.renderGround(g,enemies);
        for(Impact impact:impacts) {
            if(impact.blastRadius()>0) {
                double progress=(visualTime-impact.time())/HIT_EFFECT_SECONDS;
                shellEffects.draw(g,impact.x(),impact.y(),impact.blastRadius(),impact.shockwaveRadius(),
                    progress,impact.type()==TowerType.MORTAR_82);
            }
        }
    }

    @Override
    public void renderWorld(Graphics2D g) {
        worldLayers.clear();
        for(Tower tower:towers.values()) addTowerLayer(tower,null);
        for(Construction build:constructions.values()) addTowerLayer(build.tower,build);
        // Ground shadows go behind the sorted actors regardless of their screen positions.
        for(WorldLayer layer:worldLayers) drawTowerShadow(g,layer);
        drawRange(g);
        for(Enemy enemy:enemies) if(!enemy.getType().isAirborne()) {
            worldLayers.add(new WorldLayer(enemy.getX(),enemy.getY(),null,null,enemy));
        }
        worldLayers.sort(DEPTH_ORDER);
        for(WorldLayer layer:worldLayers) {
            int x=(int)Math.round(layer.x()),y=(int)Math.round(layer.y());
            if(layer.enemy()!=null) {
                drawEnemy(g,layer.enemy(),x,y);
            } else if(layer.build()!=null) {
                drawConstruction(g,layer.build(),x,y);
            } else {
                Tower tower=layer.tower();
                Aim aim=aims.get(tower);
                if(aim==null) BattlefieldArt.tower(g,tower.getType(),tower.getLevel(),x,y);
                else BattlefieldArt.tower(g,tower.getType(),tower.getLevel(),x,y,aim.angle,
                    Math.max(0,1-(visualTime-aim.firedAt)/.20));
                if(tower.getHp()<tower.getMaxHp()) {
                    g.setColor(RAIL);
                    g.fillRoundRect(x-17,y+13,34,6,5,5);
                    g.setColor(AMBER);
                    g.fillRect(x-16,y+15,32*tower.getHp()/tower.getMaxHp(),2);
                }
            }
        }
        trenchDefense.draw(g,visualTime);
        for(Enemy enemy:enemies) if(enemy.getType().isAirborne()) {
            drawEnemy(g,enemy,(int)Math.round(enemy.getX()),(int)Math.round(enemy.getY()));
        }
        for(Projectile projectile:projectiles) drawProjectile(g,projectile);
        for(Impact impact:impacts) drawImpact(g,impact);
        actionEffects.draw(g,visualTime);
        drawReviveSlotMarkers(g);
        drawLootChests(g);
        drawBaseEffects(g);
        drawLootToasts(g);
        if(winter.isActive()) {
            winter.renderWorld(g,towers.values(),t->game.getMapRenderer().getPaintedCenter(t.getSlot()));
            winter.renderEnvironment(g);
        } else {
            finalMap.renderWorld(g,towers.values(),enemies,t->game.getMapRenderer().getPaintedCenter(t.getSlot()));
            ui.SkinOverlayArt.drawThemeAtmosphere(g,BattlefieldArt.getActiveSkin(),visualTime);
        }
        drawDayNight(g);
    }

    private void maybeDropLootChest(Enemy enemy) {
        var rng=java.util.concurrent.ThreadLocalRandom.current();
        if(rng.nextDouble()>0.045) return;
        double cx=Math.max(64,Math.min(GameMap.WIDTH-64,enemy.getX()));
        double cy=Math.max(122,Math.min(GameMap.HEIGHT-56,enemy.getY()));
        double roll=rng.nextDouble();
        LootKind kind;
        if(!destroyedTowers.isEmpty()&&roll<0.48) {
            kind=LootKind.REVIVE_TOWER;
        } else if(roll<0.15) {
            // Reduced shield drop rate (~15% from chests)
            kind=LootKind.TEMP_SHIELD_1S;
        } else if(roll<0.55) {
            kind=LootKind.REVIVE_TOWER;
        } else {
            kind=LootKind.TREASURE_TICKET;
        }
        lootChests.add(new LootChest(cx,cy,kind));
    }

    private boolean tryCollectChest(Point2D.Double point) {
        for(int i=lootChests.size()-1;i>=0;i--) {
            LootChest chest=lootChests.get(i);
            if(Math.hypot(point.x-chest.x,point.y-(chest.y-6))<=30) {
                lootChests.remove(i);
                openChest(chest);
                return true;
            }
        }
        return false;
    }

    private void openChest(LootChest chest) {
        switch(chest.kind) {
            case REVIVE_TOWER -> {
                reviveCharges++;
                play(Cue.UPGRADE);
                lootToasts.add(new LootToast(chest.x,chest.y-18,"+1 Hồi sinh tháp!",new Color(144,242,148)));
                message=destroyedTowers.isEmpty()
                    ?"Nhặt rương: +1 Thẻ hồi sinh tháp! Sẽ dùng được ngay khi có tháp bị vỡ."
                    :"Nhặt rương: +1 Thẻ hồi sinh tháp! Bấm vào bệ tháp vừa vỡ để hồi sinh miễn phí.";
            }
            case TEMP_SHIELD_1S -> {
                baseShields++;
                shieldFlashAt=visualTime;
                spawnBaseSparks(18,true);
                play(Cue.IMPACT_RADAR);
                lootToasts.add(new LootToast(chest.x,chest.y-18,"+1 Khiên căn cứ!",new Color(132,236,255)));
                message="Nhặt rương: +1 Khiên căn cứ (miễn nhiễm 1 địch bất kỳ lao tới, hiện có "+baseShields+")!";
            }
            case TREASURE_TICKET -> {
                game.getTreasureVault().addTickets(1);
                play(Cue.VICTORY);
                lootToasts.add(new LootToast(chest.x,chest.y-18,"+1 Vé quay kho báu!",new Color(255,224,96)));
                message="Nhặt rương: +1 Vé quay kho báu! Mở mục Vòng quay kho báu ở sảnh chính để quay.";
            }
        }
    }

    private void reviveTowerAt(TowerSlot slot) {
        DestroyedTower dead=destroyedTowers.remove(slot.getId());
        if(dead==null||!slot.occupy()) return;
        reviveCharges=Math.max(0,reviveCharges-1);
        Tower revived=new Tower(slot,dead.type());
        while(revived.getLevel()<dead.level()&&revived.upgrade()) {}
        revived.repair();
        towers.put(slot.getId(),revived);
        Point2D center=game.getMapRenderer().getPaintedCenter(slot);
        play(Cue.UPGRADE);
        lootToasts.add(new LootToast(center.getX(),center.getY()-26,
            "Hồi sinh "+dead.type().getDisplayName()+" (Cấp "+dead.level()+")!",new Color(152,248,158)));
        message="Đã hồi sinh "+dead.type().getDisplayName()+" cấp "+dead.level()+" thành công!";
    }

    private void drawReviveSlotMarkers(Graphics2D g) {
        if(reviveCharges<=0||destroyedTowers.isEmpty()) return;
        Graphics2D fx=(Graphics2D)g.create();
        fx.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        double pulse=0.5+0.5*Math.sin(visualTime*6.0);
        for(DestroyedTower dead:destroyedTowers.values()) {
            TowerSlot slot=dead.slot();
            if(slot.isOccupied()||towers.containsKey(slot.getId())) continue;
            Point2D c=game.getMapRenderer().getPaintedCenter(slot);
            int cx=(int)Math.round(c.getX()),cy=(int)Math.round(c.getY());
            int rx=(int)(36+pulse*5),ry=(int)(21+pulse*3);
            fx.setColor(new Color(110,238,136,(int)(58+42*pulse)));
            fx.fillOval(cx-rx,cy-ry,rx*2,ry*2);
            fx.setStroke(new BasicStroke(2.6f));
            fx.setColor(new Color(182,255,156,(int)(185+60*pulse)));
            fx.drawOval(cx-rx,cy-ry,rx*2,ry*2);
            fx.setFont(new java.awt.Font(java.awt.Font.SANS_SERIF,java.awt.Font.BOLD,11));
            String tag="HỒI SINH "+dead.type().getDisplayName();
            int tw=fx.getFontMetrics().stringWidth(tag);
            fx.setColor(new Color(16,32,20,220));
            fx.fillRoundRect(cx-tw/2-6,cy-38,tw+12,18,8,8);
            fx.setColor(new Color(172,255,168));
            fx.drawString(tag,cx-tw/2,cy-25);
        }
        fx.dispose();
    }

    private void drawLootChests(Graphics2D g) {
        if(lootChests.isEmpty()) return;
        Graphics2D fx=(Graphics2D)g.create();
        fx.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        Point2D pointer=game.getPointer();
        for(LootChest chest:lootChests) {
            double remaining=LootChest.LIFE-chest.age;
            if(remaining<4.0&&Math.sin(visualTime*18)<0) continue;
            double dropBounce=chest.age<0.45?Math.abs(Math.sin(chest.age/0.45*Math.PI))*14*(1-chest.age/0.45):0;
            double bob=Math.sin(visualTime*4.4+chest.x*0.05)*2.6;
            double cx=chest.x,cy=chest.y-dropBounce+bob;
            boolean over=pointer!=null&&Math.hypot(pointer.getX()-chest.x,pointer.getY()-(chest.y-6))<=30;
            float glowR=over?34f:26f;
            fx.setPaint(new java.awt.RadialGradientPaint((float)cx,(float)(cy-4),glowR,
                new float[]{0f,0.55f,1f},
                new Color[]{new Color(255,224,96,over?195:135),new Color(248,172,42,over?85:48),new Color(248,160,30,0)}));
            fx.fillOval((int)(cx-glowR),(int)(cy-4-glowR),(int)(glowR*2),(int)(glowR*2));

            // Ground shadow
            fx.setColor(new Color(18,16,10,120));
            fx.fillOval((int)(chest.x-15),(int)(chest.y+4),30,9);

            // Wooden chest body
            int bx=(int)Math.round(cx-14),by=(int)Math.round(cy-10);
            fx.setColor(new Color(128,72,28));
            fx.fillRoundRect(bx,by,28,17,4,4);
            // Domed lid
            fx.setColor(new Color(156,92,36));
            fx.fillArc(bx,by-9,28,18,0,180);
            // Gold metal trim & bands
            fx.setColor(new Color(244,196,72));
            fx.setStroke(new BasicStroke(2.0f));
            fx.drawRoundRect(bx,by,28,17,4,4);
            fx.drawArc(bx,by-9,28,18,0,180);
            fx.fillRect(bx+4,by-7,3,24);
            fx.fillRect(bx+21,by-7,3,24);
            // Dark seam & golden clasp lock
            fx.setColor(new Color(46,24,10));
            fx.drawLine(bx,by+1,bx+28,by+1);
            fx.setColor(new Color(255,232,118));
            fx.fillRoundRect((int)cx-4,by-2,8,8,2,2);
            fx.setColor(new Color(88,48,14));
            fx.drawRoundRect((int)cx-4,by-2,8,8,2,2);

            if(over) {
                fx.setFont(new java.awt.Font(java.awt.Font.SANS_SERIF,java.awt.Font.BOLD,11));
                String hint="Bấm mở rương!";
                int tw=fx.getFontMetrics().stringWidth(hint);
                fx.setColor(new Color(20,24,16,228));
                fx.fillRoundRect((int)cx-tw/2-6,by-28,tw+12,18,8,8);
                fx.setColor(new Color(255,232,126));
                fx.drawString(hint,(int)cx-tw/2,by-15);
            }
        }
        fx.dispose();
    }

    private void drawLootToasts(Graphics2D g) {
        if(lootToasts.isEmpty()) return;
        Graphics2D fx=(Graphics2D)g.create();
        fx.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        fx.setFont(new java.awt.Font(java.awt.Font.SANS_SERIF,java.awt.Font.BOLD,14));
        for(LootToast toast:lootToasts) {
            double t=toast.age/LootToast.LIFE;
            float alpha=(float)Math.max(0,1-Math.pow(t,1.6));
            int tx=(int)Math.round(toast.x);
            int ty=(int)Math.round(toast.y-t*34);
            int tw=fx.getFontMetrics().stringWidth(toast.text);
            fx.setColor(new Color(14,18,12,(int)(210*alpha)));
            fx.fillRoundRect(tx-tw/2-8,ty-15,tw+16,22,10,10);
            fx.setColor(new Color(toast.color.getRed(),toast.color.getGreen(),toast.color.getBlue(),(int)(255*alpha)));
            fx.drawString(toast.text,tx-tw/2,ty+1);
        }
        fx.dispose();
    }

    private void drawBaseEffects(Graphics2D g) {
        Graphics2D fx=(Graphics2D)g.create();
        fx.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);

        // 1. Persistent flickering flames & smoke on the command bunker once breached
        int flames=Math.min(BASE_FIRE_OFFSETS.length,baseBreachCount);
        for(int i=0;i<flames;i++) {
            double fxPos=baseX+BASE_FIRE_OFFSETS[i][0],fyPos=baseY+BASE_FIRE_OFFSETS[i][1];
            double flicker=Math.sin(visualTime*(9.5+i*1.7)+i*2.1);
            double sway=Math.cos(visualTime*(6.2+i)+i)*2.5;
            double h=15+4.5*flicker+(i==0?4:0);
            double w=10+2.0*Math.cos(visualTime*8+i);
            // Warm fire halo
            float rad=(float)(26+5*flicker);
            fx.setPaint(new java.awt.RadialGradientPaint((float)fxPos,(float)(fyPos-6),rad,
                new float[]{0f,.5f,1f},
                new Color[]{new Color(255,150,42,140),new Color(255,78,24,55),new Color(255,60,20,0)}));
            fx.fillOval((int)(fxPos-rad),(int)(fyPos-6-rad),(int)(rad*2),(int)(rad*2));
            // Rising smoke wisp above flame
            double smokePhase=(visualTime*1.6+i*.43)%1.0;
            int smR=(int)(6+smokePhase*11);
            fx.setColor(new Color(42,38,34,(int)((1-smokePhase)*110)));
            fx.fillOval((int)(fxPos+sway*1.5-smokePhase*8-smR),(int)(fyPos-14-smokePhase*34-smR),smR*2,smR*2);
            // Outer orange-red flame tongue
            Path2D.Double outer=new Path2D.Double();
            outer.moveTo(fxPos-w*.6,fyPos+2);
            outer.quadTo(fxPos-w*.8,fyPos-h*.5,fxPos+sway,fyPos-h);
            outer.quadTo(fxPos+w*.8,fyPos-h*.5,fxPos+w*.6,fyPos+2);
            outer.closePath();
            fx.setColor(new Color(246,96,24,235));
            fx.fill(outer);
            // Bright yellow-white hot core
            Path2D.Double core=new Path2D.Double();
            core.moveTo(fxPos-w*.32,fyPos+1);
            core.quadTo(fxPos-w*.4,fyPos-h*.35,fxPos+sway*.5,fyPos-h*.68);
            core.quadTo(fxPos+w*.4,fyPos-h*.35,fxPos+w*.32,fyPos+1);
            core.closePath();
            fx.setColor(new Color(255,234,118,245));
            fx.fill(core);
            // Tiny rising ember spark from each flame
            double ep=(visualTime*2.3+i*.67)%1.0;
            int ex=(int)(fxPos+Math.sin(visualTime*7+i)*5+sway);
            int ey=(int)(fyPos-8-ep*28);
            fx.setColor(new Color(255,220,96,(int)((1-ep)*245)));
            fx.fillOval(ex-1,ey-1,3,3);
        }

        // 2. Fiery breach impact flash right when an enemy enters the command bunker
        double hitAge=visualTime-baseHitAt;
        if(hitAge>=0&&hitAge<.65) {
            float t=(float)(hitAge/.65);
            float r=28+t*68;
            fx.setPaint(new java.awt.RadialGradientPaint((float)(baseX-8),(float)(baseY+12),r,
                new float[]{0f,.45f,1f},
                new Color[]{
                    new Color(255,244,172,(int)((1-t)*220)),
                    new Color(255,112,32,(int)((1-t)*155)),
                    new Color(255,60,20,0)
                }));
            fx.fillOval((int)(baseX-8-r),(int)(baseY+12-r),(int)(r*2),(int)(r*2));
        }

        // 3. Protective glowing energy barrier around command bunker when baseShields > 0 or tempShieldTimer > 0
        if(baseShields>0||tempShieldTimer>0) {
            double pulse=.5+.5*Math.sin(visualTime*3.6);
            int rx=86,ry=52;
            fx.setPaint(new java.awt.RadialGradientPaint((float)baseX,(float)baseY,rx,
                new float[]{0f,.65f,1f},
                new Color[]{new Color(108,224,255,18),new Color(108,224,255,(int)(42+24*pulse)),new Color(148,240,255,(int)(95+35*pulse))}));
            fx.fillOval((int)baseX-rx,(int)baseY-ry,rx*2,ry*2);
            fx.setStroke(new BasicStroke(2.4f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
            fx.setColor(new Color(156,238,255,(int)(175+55*pulse)));
            fx.drawOval((int)baseX-rx,(int)baseY-ry,rx*2,ry*2);
            // Rotating golden-cyan energy arc
            int startDeg=(int)((visualTime*75)%360);
            fx.setStroke(new BasicStroke(3.2f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
            fx.setColor(new Color(255,232,140,210));
            fx.drawArc((int)baseX-rx-2,(int)baseY-ry-2,(rx+2)*2,(ry+2)*2,startDeg,58);
            fx.drawArc((int)baseX-rx-2,(int)baseY-ry-2,(rx+2)*2,(ry+2)*2,(startDeg+180)%360,58);
        }

        // 4. Shield activation / block deflect shockwave ring
        double shieldAge=visualTime-shieldFlashAt;
        if(shieldAge>=0&&shieldAge<.55) {
            float t=(float)(shieldAge/.55);
            int rx=(int)(70+t*56),ry=(int)(42+t*34);
            fx.setStroke(new BasicStroke(4f*(1-t)+1f));
            fx.setColor(new Color(172,244,255,(int)((1-t)*235)));
            fx.drawOval((int)baseX-rx,(int)baseY-ry,rx*2,ry*2);
        }

        // 5. Flying fire / shield sparks with bright glowing streaks
        for(BaseSpark s:baseSparks) {
            float alpha=(float)Math.max(0,1-s.age/s.life);
            Color c=s.shield?new Color(154,240,255,(int)(alpha*255)):new Color(255,196,64,(int)(alpha*255));
            Color tail=s.shield?new Color(255,244,180,(int)(alpha*180)):new Color(255,86,24,(int)(alpha*185));
            fx.setStroke(new BasicStroke(2.2f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
            fx.setColor(tail);
            fx.drawLine((int)s.x,(int)s.y,(int)(s.x-s.vx*.045),(int)(s.y-s.vy*.045));
            fx.setColor(c);
            fx.fillOval((int)s.x-2,(int)s.y-2,4,4);
        }
        fx.dispose();
    }

    private static boolean isNightForWave(int waveNumber) {
        return ((waveNumber-1)/2)%2==1;
    }

    private boolean isNight() {
        return nightFactor>0.5;
    }

    private boolean isCoveredByRadar(Point2D origin) {
        for(Tower other:towers.values()) {
            if(other.getType()!=TowerType.RADAR||other.getHp()<=0) continue;
            Point2D radarPos=game.getMapRenderer().getPaintedCenter(other.getSlot());
            double dx=origin.getX()-radarPos.getX(),dy=origin.getY()-radarPos.getY();
            double r=other.getRange();
            if(GroundRange.distanceSquared(dx,dy)<=r*r) return true;
        }
        return false;
    }

    private double effectiveRange(TowerType type,double baseRange,Point2D origin) {
        double range=(!isNight()||type==TowerType.RADAR||isCoveredByRadar(origin))
            ?baseRange:Math.max(type.getMinimumRange()+30,baseRange*NIGHT_RANGE_FACTOR);
        return Math.max(type.getMinimumRange()+30,range*winter.towerRangeMultiplier(origin)*finalMap.towerRangeMultiplier());
    }

    private void drawDayNight(Graphics2D g) {
        if(nightFactor<=0.01) return;
        Graphics2D layer=(Graphics2D)g.create();
        double dusk=Math.sin(nightFactor*Math.PI);
        if(dusk>0.05) {
            layer.setColor(new Color(140,72,28,(int)Math.round(dusk*38)));
            layer.fillRect(0,0,GameMap.WIDTH,GameMap.HEIGHT);
        }
        layer.setColor(new Color(8,16,38,(int)Math.round(nightFactor*148)));
        layer.fillRect(0,0,GameMap.WIDTH,GameMap.HEIGHT);

        if(nightFactor>0.12) {
            float power=(float)Math.min(1,(nightFactor-0.12)/0.55);
            // Command bunker warm lantern + flag spotlight + night fire/shield glow
            drawLantern(layer,baseX,baseY-6,64,power,new Color(255,204,116));
            if("dien-bien".equals(map.getId())) drawLantern(layer,1085,54,44,power*.75f,new Color(255,220,145));
            if(baseBreachCount>0) {
                float fireGlow=(float)(power*(.85+.15*Math.sin(visualTime*11)));
                drawLantern(layer,baseX,baseY+4,84,fireGlow,new Color(255,112,38));
            }
            if(baseShields>0) {
                drawLantern(layer,baseX,baseY,108,power*.85f,new Color(118,226,255));
            }

            // Friendly towers: smooth directional searchlights + radar night-vision sweep
            for(Tower tower:towers.values()) {
                Point2D pos=game.getMapRenderer().getPaintedCenter(tower.getSlot());
                int tx=(int)Math.round(pos.getX()),ty=(int)Math.round(pos.getY());
                TowerType type=tower.getType();
                if(type==TowerType.MORTAR_82) {
                    drawLantern(layer,tx,ty-8,50,power,new Color(255,200,108));
                } else {
                    Aim aim=aims.get(tower);
                    double angle=aim==null?-2.55:aim.beamAngle;
                    double length=type==TowerType.RADAR?tower.getRange()*.55:(type==TowerType.MACHINE_GUN?115:150);
                    double spread=type==TowerType.RADAR?.26:.22;
                    Color beamColor=type==TowerType.RADAR?new Color(135,235,255):new Color(255,236,176);
                    drawBeam(layer,tx,ty-18,angle,length,spread,power*(type==TowerType.RADAR?.62f:.78f),beamColor,true);
                    drawLantern(layer,tx,ty-14,type==TowerType.RADAR?42:30,power*.78f,beamColor);
                }
                ui.SkinOverlayArt.drawTowerNightNeon(layer,BattlefieldArt.effectiveAllySkin(),type,tx,ty,visualTime,power);
            }

            // Enemy vehicles: headlights aligned strictly with screen-space movement heading!
            for(Enemy enemy:enemies) {
                if(enemy.isDead()) continue;
                EnemyType type=enemy.getType();
                double heading=enemy.getRouteHeading();
                if(Double.isNaN(heading)) heading=headings.getOrDefault(enemy,0.0);
                double ex=enemy.getX(),ey=enemy.getY();
                if(type==EnemyType.TANK) {
                    double noseX=ex+Math.cos(heading)*22,noseY=ey+Math.sin(heading)*14-12;
                    drawBeam(layer,noseX,noseY,heading,125,.24,power,new Color(255,244,196),false);
                    double gunAim=trenchDefense.weaponHeading(enemy,heading);
                    drawBeam(layer,ex,ey-24,gunAim,92,.15,power*.62f,new Color(255,214,132),false);
                } else if(type==EnemyType.JEEP) {
                    double noseX=ex+Math.cos(heading)*16,noseY=ey+Math.sin(heading)*10-10;
                    drawBeam(layer,noseX,noseY,heading,112,.22,power*.95f,new Color(255,246,204),false);
                } else if(type==EnemyType.AIRCRAFT) {
                    int airY=(int)Math.round(ey)-BattlefieldArt.altitude(type);
                    drawLantern(layer,ex,ey,74,power*.52f,new Color(224,238,255));
                    boolean blink=((int)(visualTime*4))%2==0;
                    drawLantern(layer,ex-18,airY-6,blink?16:10,power,new Color(255,64,64));
                    drawLantern(layer,ex+18,airY+6,blink?16:10,power,new Color(86,255,112));
                }
            }
        }
        layer.dispose();
        if(nightFactor>0.12) drawNightHealthBars(g);
    }

    private void drawNightHealthBars(Graphics2D g) {
        Graphics2D bar=(Graphics2D)g.create();
        bar.setComposite(AlphaComposite.SrcOver);
        // High-contrast tower HP bars drawn above darkness and light cones
        for(Tower tower:towers.values()) {
            if(tower.getHp()>=tower.getMaxHp()) continue;
            Point2D pos=game.getMapRenderer().getPaintedCenter(tower.getSlot());
            int x=(int)Math.round(pos.getX()),y=(int)Math.round(pos.getY());
            int w=40,h=7;
            bar.setColor(new Color(10,12,10,252));
            bar.fillRoundRect(x-w/2-2,y+11,w+4,h+4,6,6);
            bar.setColor(new Color(245,235,205,120));
            bar.drawRoundRect(x-w/2-2,y+11,w+4,h+4,6,6);
            bar.setColor(tower.getHp()*3<tower.getMaxHp()?new Color(255,92,58):new Color(255,218,84));
            bar.fillRoundRect(x-w/2,y+13,Math.max(2,w*tower.getHp()/tower.getMaxHp()),h,4,4);
        }
        // High-contrast enemy HP bars drawn above darkness and light cones
        for(Enemy enemy:enemies) {
            if(enemy.isDead()||enemy.getHp()>=enemy.getMaxHp()) continue;
            EnemyType type=enemy.getType();
            int x=(int)Math.round(enemy.getX());
            int y=(int)Math.round(enemy.getY())-BattlefieldArt.altitude(type);
            int width=type==EnemyType.TANK?44:30;
            int yBar=y-switch(type) {
                case TANK -> 69;
                case JEEP -> 78;
                case AIRCRAFT -> 33;
                default -> 42;
            };
            bar.setColor(new Color(10,12,10,252));
            bar.fillRoundRect(x-width/2-2,yBar-2,width+4,9,6,6);
            bar.setColor(new Color(245,245,235,115));
            bar.drawRoundRect(x-width/2-2,yBar-2,width+4,9,6,6);
            bar.setColor(enemy.getHp()*3<enemy.getMaxHp()?new Color(255,84,56):new Color(148,250,84));
            bar.fillRoundRect(x-width/2,yBar,Math.max(2,width*enemy.getHp()/enemy.getMaxHp()),6,4,4);
        }
        bar.dispose();
    }

    private static void drawBeam(Graphics2D g,double x,double y,double angle,double length,
                                 double halfSpread,float power,Color color,boolean groundSpace) {
        double yScale=groundSpace?BattlefieldArt.groundAspect():1.0;
        double x1=x+Math.cos(angle-halfSpread)*length;
        double y1=y+Math.sin(angle-halfSpread)*length*yScale;
        double x2=x+Math.cos(angle+halfSpread)*length;
        double y2=y+Math.sin(angle+halfSpread)*length*yScale;
        Path2D.Double cone=new Path2D.Double();
        cone.moveTo(x,y);
        cone.lineTo(x1,y1);
        cone.lineTo(x2,y2);
        cone.closePath();
        g.setPaint(new java.awt.RadialGradientPaint((float)x,(float)y,(float)length,
            new float[]{0f,.45f,1f},
            new Color[]{
                new Color(color.getRed(),color.getGreen(),color.getBlue(),(int)(135*power)),
                new Color(color.getRed(),color.getGreen(),color.getBlue(),(int)(60*power)),
                new Color(color.getRed(),color.getGreen(),color.getBlue(),0)
            }));
        g.fill(cone);
    }

    private static void drawLantern(Graphics2D g,double x,double y,double radius,float power,Color color) {
        g.setPaint(new java.awt.RadialGradientPaint((float)x,(float)y,(float)radius,
            new float[]{0f,.5f,1f},
            new Color[]{
                new Color(color.getRed(),color.getGreen(),color.getBlue(),(int)(115*power)),
                new Color(color.getRed(),color.getGreen(),color.getBlue(),(int)(42*power)),
                new Color(color.getRed(),color.getGreen(),color.getBlue(),0)
            }));
        g.fillOval((int)Math.round(x-radius),(int)Math.round(y-radius),(int)Math.round(radius*2),(int)Math.round(radius*2));
    }

    private void drawTowerShadow(Graphics2D g,WorldLayer layer) {
        Tower tower=layer.tower();
        if(!BattlefieldArt.hasContactShadow(tower.getType())) return;
        int x=(int)Math.round(layer.x()),y=(int)Math.round(layer.y());
        var original=g.getComposite();
        if(layer.build()!=null) g.setComposite(AlphaComposite.SrcOver.derive(constructionOpacity(layer.build())));
        Aim aim=aims.get(tower);
        if(aim==null) BattlefieldArt.towerShadow(g,tower.getType(),x,y);
        else BattlefieldArt.towerShadow(g,tower.getType(),x,y,aim.angle);
        g.setComposite(original);
    }

    private void drawEnemy(Graphics2D g,Enemy enemy,int x,int y) {
        double heading=enemy.getRouteHeading();
        if(Double.isNaN(heading)) heading=headings.getOrDefault(enemy,0.0);
        double aim=trenchDefense.weaponHeading(enemy,heading);
        float fogAlpha=winter.enemyFogAlpha(enemy,towers.values(),t->game.getMapRenderer().getPaintedCenter(t.getSlot()));
        var prev=g.getComposite();
        if(fogAlpha<0.99f) g.setComposite(AlphaComposite.SrcOver.derive(fogAlpha));
        BattlefieldArt.enemy(g,enemy.getType(),x,y,enemy.getDistanceTraveled(),heading,aim,
            enemy.getHp(),enemy.getMaxHp(),hitAt.containsKey(enemy));
        if(enemy.getType()==EnemyType.TANK||enemy.getType()==EnemyType.JEEP) {
            double flash=trenchDefense.weaponFlash(enemy,visualTime);
            if(flash>0) BattlefieldArt.vehicleFlash(g,enemy.getType(),x,y,heading,aim,flash);
        }
        if(fogAlpha<0.99f) g.setComposite(prev);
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
                    drawRange(g,enemy.getX(),enemy.getY(),trenchDefense.tankRange(),TrenchDefense.TANK_MIN_RANGE);
                    break;
                }
            }
            return;
        }
        TowerType preview=hud.towerAt(game.getPointer());
        boolean previewing=selectedTower==null && !constructions.containsKey(menuSlot.getId()) && preview!=null;
        if(selectedTower==null&&!previewing) return;
        TowerType type=previewing?preview:selectedTower.getType();
        Point2D center=game.getMapRenderer().getPaintedCenter(menuSlot);
        double baseRange=previewing?type.getRange():selectedTower.getRange();
        double range=effectiveRange(type,baseRange,center);
        drawRange(g,center.getX(),center.getY(),range,type.getMinimumRange());
    }

    private void drawRange(Graphics2D g,double x,double y,double range,double minimum) {
        double height=range*BattlefieldArt.groundAspect();
        rangeOverlay.setFrame(x-range,y-height,range*2,height*2);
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
        SkinTheme theme=BattlefieldArt.getAllyWeaponSkin();
        if(flight!=null && !projectile.getType().targetsAir()) {
            flight.draw(g,projectile,theme,visualTime);
            return;
        }
        double x=projectile.getX(),y=projectile.getY(),heading=projectile.getHeading();
        if(flight!=null) {
            x=flight.missileX(x);
            y=flight.missileY(y);
        }
        if(!ui.SkinOverlayArt.drawThemedProjectile(g,theme,projectile.getType(),x,y,heading)) {
            ReviewedArt.projectile(g,ReviewedArt.effectFor(projectile.getType()),x,y,heading);
        }
    }

    private void drawImpact(Graphics2D g,Impact impact) {
        double age=visualTime-impact.time();
        if(ui.SkinOverlayArt.drawThemedImpact(g,BattlefieldArt.getAllyWeaponSkin(),
            impact.type(),impact.x(),impact.y(),age)) {
            return;
        }
        ReviewedArt.impact(g,ReviewedArt.effectFor(impact.type()),impact.x(),impact.y(),age/HIT_EFFECT_SECONDS);
    }

    @Override
    public void renderOverlay(Graphics2D g) {
        hud.status(g,gold,baseHealth,maxBaseHealth,wave,totalWaves(),game.getDifficulty(),
            spawnedThisWave,getEnemyLimitForWave(wave),enemies.size(),kills,isNight());
        if(game.getState()!=GameState.PLAYING) return;
        hud.baseShieldButton(g,game.getPointer(),gold,BASE_SHIELD_COST,baseShields);
        winter.renderHud(g,game.getPointer(),gold);
        drawLootStatusBadges(g);
        drawWaveNotice(g);
        if(!game.isDebug()) hud.message(g,message);
        drawMenus(g);
        Tutorial.Tip tip=tutorial.active();
        if(tip!=null) tutorialPanel.tip(g,tip.title(),tip.lines(),tutorial.holdsClock(),game.getPointer());
        if(tutorial.isReferenceOpen()) tutorialPanel.reference(g);
        winter.renderBriefingOverlay(g,game.getPointer());
        finalMap.renderHud(g,game.getPointer());
    }

    private void drawLootStatusBadges(Graphics2D g) {
        int bx=18,by=winter.isActive()?208:152;
        g.setFont(new java.awt.Font(java.awt.Font.SANS_SERIF,java.awt.Font.BOLD,12));
        if(tempShieldTimer>0) {
            String txt=String.format("Khiên bảo vệ: %.1fs",tempShieldTimer);
            g.setColor(new Color(18,52,66,228));
            g.fillRoundRect(bx,by,176,26,10,10);
            g.setColor(new Color(138,242,255));
            g.setStroke(new BasicStroke(1.5f));
            g.drawRoundRect(bx,by,176,26,10,10);
            g.drawString(txt,bx+12,by+17);
            by+=32;
        }
        if(reviveCharges>0) {
            String txt="Thẻ hồi sinh tháp: "+reviveCharges+(destroyedTowers.isEmpty()?"":" · Bấm bệ vỡ");
            int w=Math.max(176,g.getFontMetrics().stringWidth(txt)+24);
            g.setColor(new Color(22,52,28,228));
            g.fillRoundRect(bx,by,w,26,10,10);
            g.setColor(new Color(152,248,158));
            g.setStroke(new BasicStroke(1.5f));
            g.drawRoundRect(bx,by,w,26,10,10);
            g.drawString(txt,bx+12,by+17);
            by+=32;
        }
        Commander cmd=game.getCommander();
        String cmdTxt="Chỉ huy: "+cmd.getShortName();
        int cw=Math.max(132,g.getFontMetrics().stringWidth(cmdTxt)+22);
        g.setColor(new Color(26,38,52,226));
        g.fillRoundRect(bx,by,cw,24,10,10);
        g.setColor(cmd.getAccent());
        g.setStroke(new BasicStroke(1.4f));
        g.drawRoundRect(bx,by,cw,24,10,10);
        g.setColor(new Color(246,248,252));
        g.drawString(cmdTxt,bx+11,by+16);
        by+=30;
        int tickets=game.getTreasureVault().getTickets();
        if(tickets>0) {
            String txt="Vé kho báu: "+tickets;
            g.setColor(new Color(48,34,16,220));
            g.fillRoundRect(bx,by,132,24,10,10);
            g.setColor(new Color(255,222,102));
            g.setStroke(new BasicStroke(1.3f));
            g.drawRoundRect(bx,by,132,24,10,10);
            g.drawString(txt,bx+12,by+16);
        }
    }

    private void drawMenus(Graphics2D g) {
        if(menuSlot==null) return;
        Point2D pointer=game.getPointer();
        Construction construction=constructions.get(menuSlot.getId());
        if(selectedTower!=null) {
            hud.towerMenu(g,selectedTower,pointer,gold,
                game.getCommander().adjustedCost(selectedTower.getUpgradeCost()));
        } else if(construction!=null) {
            hud.constructionMenu(g,construction.tower,construction.remainingSeconds,construction.totalSeconds,pointer);
        } else {
            String capacity=game.getDifficulty()==Difficulty.HARD
                ?"Tổng số tháp  "+getCurrentTowerCount()+"/"+CombatBalance.HARD_TOWER_LIMIT:"";
            hud.buildMenu(g,pointer,type->buildProblem(menuSlot,type),this::getTypeQuota,
                type->game.getCommander().adjustedCost(type.getCost()),capacity);
        }
    }

    private void drawWaveNotice(Graphics2D g) {
        if(firstWaveCountdown>0) {
            hud.waveNotice(g,"Chuẩn bị đợt 1",
                "Địch xuất hiện sau "+(int)Math.ceil(firstWaveCountdown)+" giây",
                firstWaveCountdown/balance.firstWaveDelay(),false);
        } else if(intermissionTimer>0) {
            double remaining=balance.intermission()-intermissionTimer;
            boolean firstNight=wave==2;
            hud.waveNotice(g,firstNight?"Đợt 2 đã bị đẩy lùi · Sắp vào Ban đêm":"Đợt "+wave+" đã bị đẩy lùi",
                firstNight
                    ?"Tầm bắn giảm 50% · Xây Radar để khôi phục ("+(int)Math.ceil(remaining)+" giây)"
                :!CombatBalance.wave(game.getDifficulty(),wave).includesAircraft()
                    &&CombatBalance.wave(game.getDifficulty(),wave+1).includesAircraft()
                    ?"Đợt "+(wave+1)+" có máy bay · Chuẩn bị radar"
                    :"Đợt "+(wave+1)+" bắt đầu sau "+(int)Math.ceil(remaining)+" giây",
                remaining/balance.intermission(),firstNight);
        } else {
            double age=visualTime-waveStartedAt;
            if(age<WAVE_NOTICE_SECONDS) {
                hud.waveNotice(g,wave==totalWaves()?"Đợt tấn công cuối":"Đợt "+wave+" bắt đầu",
                    getEnemyLimitForWave(wave)+" đơn vị đang tiến vào trận",
                    1-age/WAVE_NOTICE_SECONDS,true);
            }
        }
    }
}
