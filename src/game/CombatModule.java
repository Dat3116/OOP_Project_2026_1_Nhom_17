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
    private static final int TOTAL_WAVES=CombatBalance.waveCount();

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
    private final Tutorial tutorial=new Tutorial();
    private final ui.TutorialPanel tutorialPanel=new ui.TutorialPanel();
    private final Map<Tower,Aim> aims=new IdentityHashMap<>();
    private final Map<Projectile,ProjectileFlight> flights=new IdentityHashMap<>();
    private final Map<Enemy,Double> headings=new IdentityHashMap<>();
    private final Map<Enemy,Double> hitAt=new IdentityHashMap<>();
    private final ArrayDeque<Impact> impacts=new ArrayDeque<>();
    private final List<WorldLayer> worldLayers=new ArrayList<>();
    private GameMap map;
    private Tower selectedTower;
    private TowerSlot menuSlot;
    private boolean choosingTrench;
    private double visualTime,waveStartedAt;
    private double nightFactor;
    private int gold;
    private int baseHealth;
    private int kills;
    private int spawned;
    private int wave;
    private int spawnedThisWave;
    private double spawnTimer;
    private double intermissionTimer;
    private boolean waveRewardPaid;
    private CombatBalance.Settings balance;
    private double firstWaveCountdown;
    private String message = "";

    private record Impact(double x,double y,TowerType type,double time) {}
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
            totalSeconds = tower.getType().getBuildSeconds() / 1.10;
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
        choosingTrench=false;
        visualTime=0;
        nightFactor=0;
        waveStartedAt=Double.NEGATIVE_INFINITY;
        balance=CombatBalance.settings(game.getDifficulty());
        gold=balance.gold();
        baseHealth=balance.baseHp();
        kills = 0;
        spawned = 0;
        wave = 1;
        game.getAudioSettings().getPlayback().setBattleWave(wave);
        spawnedThisWave = 0;
        spawnTimer = 0;
        intermissionTimer = 0;
        firstWaveCountdown=balance.firstWaveDelay();
        waveRewardPaid=false;
        message = "Bấm vào bệ trống để mở danh sách tháp. Nhấn H để xem hướng dẫn nhanh.";
        tutorial.startMatch();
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
            finishMatch(GameState.GAME_OVER);
            return;
        }
        // The centered tutorial card or quick reference covers the battlefield, so combat waits while it is open.
        if(tutorial.isReferenceOpen()||tutorial.active()!=null) return;

        visualTime+=deltaSeconds;
        double targetNight=(wave%2==0)?1.0:0.0;
        if(nightFactor<targetNight) nightFactor=Math.min(targetNight,nightFactor+deltaSeconds*.28);
        else if(nightFactor>targetNight) nightFactor=Math.max(targetNight,nightFactor-deltaSeconds*.28);
        while(!impacts.isEmpty()&&visualTime-impacts.peekFirst().time()>=HIT_EFFECT_SECONDS) {
            impacts.removeFirst();
        }
        hitAt.values().removeIf(time->visualTime-time>.16);
        updateConstructions(deltaSeconds);
        if(!tutorial.holdsClock()) firstWaveCountdown = Math.max(0, firstWaveCountdown - deltaSeconds);

        CombatBalance.Wave lineup=CombatBalance.wave(wave);
        int waveEnemyLimit=lineup.spawns().size();
        if (firstWaveCountdown == 0 && spawnedThisWave < waveEnemyLimit) {
            spawnTimer -= deltaSeconds;
            while (spawnTimer <= 0 && spawnedThisWave < waveEnemyLimit) {
                CombatBalance.Spawn spawn=lineup.spawns().get(spawnedThisWave);
                spawnEnemy(spawn.type(),lineup.modifiers(balance,wave));
                spawnTimer+=spawn.delayAfter()*balance.spawnPace();
            }
        }

        for (Enemy enemy : enemies) {
            if(enemy instanceof PatrolAircraft) continue;
            double oldX=enemy.getX(),oldY=enemy.getY();
            enemy.update(deltaSeconds);
            double dx=enemy.getX()-oldX,dy=enemy.getY()-oldY;
            if(enemy.getType().isAirborne()&&Math.abs(dx)+Math.abs(dy)>.01) {
                headings.put(enemy,Math.atan2(dy,dx));
            }
        }
        Iterator<Enemy> enemyIterator = enemies.iterator();
        while (enemyIterator.hasNext()) {
            Enemy enemy = enemyIterator.next();
            if (enemy.hasReachedEnd()) {
                baseHealth = Math.max(0, baseHealth - 1);
                tutorial.trigger(Tutorial.Tip.LEAK);
                headings.remove(enemy);
                hitAt.remove(enemy);
                enemyIterator.remove();
            }
        }

        for (Tower tower : towers.values()) {
            if(tower.getType().isBarracks()) continue;
            Aim aim=aims.computeIfAbsent(tower,t->new Aim(t.getSlot().getId().hashCode()));
            Point2D origin=game.getMapRenderer().getPaintedCenter(tower.getSlot());
            Enemy tracking=tower.targetInRange(enemies,origin);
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
            Projectile projectile=tower.fire(deltaSeconds,tracking,launch);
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
            double desiredBeam=tracking!=null
                ?aim.angle
                :aim.angle+Math.sin(visualTime*.85+aim.sweepPhase)*.52;
            aim.smoothBeam(desiredBeam,deltaSeconds,tracking!=null?6.5:3.2);
        }
        trenchDefense.update(deltaSeconds,visualTime,towers.values(),enemies,this::addSoldierShot);
        Iterator<Tower> damaged=towers.values().iterator();
        while(damaged.hasNext()) {
            Tower tower=damaged.next();
            if(tower.getHp()<tower.getMaxHp()) tutorial.trigger(Tutorial.Tip.DAMAGED);
            if(tower.getHp()>0) continue;
            damaged.remove();
            aims.remove(tower);
            tower.getSlot().release();
            if(tower.getType().isBarracks()) trenchDefense.removeBarracks(tower.getSlot());
            if(menuSlot==tower.getSlot()) closeMenu();
            message=tower.getType().getDisplayName()+" đã bị phá hủy.";
        }
        Iterator<Projectile> projectileIterator = projectiles.iterator();
        while (projectileIterator.hasNext()) {
            Projectile projectile=projectileIterator.next();
            Enemy target=projectile.getTarget();
            double x=projectile.getX(),y=projectile.getY();
            if (projectile.update(deltaSeconds, enemies)) {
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
                gold += enemy.getReward();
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
            finishMatch(GameState.GAME_OVER);
            return;
        }
        if(spawnedThisWave==waveEnemyLimit&&enemies.isEmpty()&&!trenchDefense.hasIncomingBombs()) {
            if(!waveRewardPaid) {
                gold+=lineup.clearGold();
                waveRewardPaid=true;
                if(wave==1) tutorial.trigger(Tutorial.Tip.WAVE_2);
                if(wave==2) tutorial.trigger(Tutorial.Tip.WAVE_3);
            }
            if (wave == TOTAL_WAVES) {
                finishMatch(GameState.VICTORY);
            } else {
                if(!tutorial.holdsClock()) intermissionTimer += deltaSeconds;
                if (intermissionTimer >= balance.intermission()) {
                    wave++;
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

    private void finishMatch(GameState result) {
        game.getRecords().record(game.getDifficulty(),result==GameState.VICTORY,wave,TOTAL_WAVES,kills,baseHealth,gold);
        game.finishGame(result);
    }

    private void addSoldierShot(Projectile shot,Point muzzle) {
        flights.put(shot,new ProjectileFlight(shot,new Point2D.Double(shot.getX(),shot.getY()),muzzle));
        projectiles.add(shot);
    }

    private void noteImpact(Projectile projectile,Enemy target) {
        hitAt.put(target,visualTime);
        if(impacts.size()==80) impacts.removeFirst();
        TowerType type=projectile.getType();
        impacts.addLast(new Impact(target.getX(),target.getY()-BattlefieldArt.altitude(target.getType()),
            type,visualTime));
        play(switch(type) {
            case TRENCH_POST -> Cue.IMPACT_POST;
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
        Path path = map.getPaths().get(spawned % map.getPaths().size());
        enemies.add(type.isAirborne()?new PatrolAircraft(260+65*(spawned%4),spawned%2==0,modifiers,balance.airPasses())
            :new Enemy(type,path,modifiers));
        if(spawnedThisWave==0) {
            waveStartedAt=visualTime;
            play(Cue.WAVE);
        }
        spawned++;
        spawnedThisWave++;
    }

    private static int getEnemyLimitForWave(int wave) {
        return CombatBalance.wave(wave).spawns().size();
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
            String difficultyName = game.getDifficulty() == Difficulty.HARD ? "Khó" : "Thường";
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
                if (tower.getSlot().canBuildBarracks()) {
                    tower.getSlot().release();
                }
                if(tower.getType().isBarracks()) {
                    trenchDefense.addBarracks(tower.getSlot());
                    tutorial.trigger(Tutorial.Tip.BARRACKS);
                }
                iterator.remove();
                message = "Đã xây xong " + tower.getType().getDisplayName() + ".";
            }
        }
    }

    @Override
    public void onSlotSelected(TowerSlot slot) {
        selectedTower = null;
        menuSlot=null;
        choosingTrench=false;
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
        hud.anchor(game.getMapRenderer().getPaintedCenter(slot),slot.canBuildBarracks());
        play(Cue.CLICK);
    }

    private String buildProblem(TowerSlot slot,TowerType type) {
        if(type.isBarracks()&&!slot.canBuildBarracks()) {
            return "Trại lính cần vị trí nối với chiến hào.";
        }
        if(slot.isOccupied()||towers.containsKey(slot.getId())||constructions.containsKey(slot.getId())
            ||trenchDefense.hasBarracks(slot)||game.getSquads().squadAt(slot)!=null||game.getSquads().hasPendingOrder(slot)) {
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
        if(choosingTrench) {
            if(button==MouseEvent.BUTTON1) {
                var destination=trenchDefense.destinationAt(menuSlot,point);
                if(destination!=null&&trenchDefense.order(menuSlot,destination)) {
                    message="Đã điều quân tới chiến hào.";
                    tutorial.complete(Tutorial.Tip.BARRACKS);
                    choosingTrench=false;
                    play(Cue.CLICK);
                }
            } else if(button==MouseEvent.BUTTON3) {
                choosingTrench=false;
            }
            return true;
        }
        if(selectedTower!=null&&selectedTower.getType().isBarracks()&&hud.rosterContains(point)) {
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
                    case RELOCATE -> {
                        if(!trenchDefense.choices(menuSlot).isEmpty()) {
                            choosingTrench=true;
                            play(Cue.CLICK);
                        }
                    }
                    case RECALL -> {
                        if(trenchDefense.canRecall(menuSlot)) {
                            trenchDefense.recall(menuSlot);
                            play(Cue.CLICK);
                        }
                    }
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
        if(tower.getType().isBarracks()) trenchDefense.removeBarracks(slot);
        if (!slot.canBuildBarracks()) {
            slot.release();
        }
        if(menuSlot==slot) closeMenu();
        message="Đã bán tháp, nhận "+refund+" vàng.";
        play(Cue.CLICK);
        return true;
    }

    private void closeMenu() {
        menuSlot=null;
        selectedTower=null;
        choosingTrench=false;
        game.clearSlotSelection();
    }

    @Override
    public boolean onKeyPressed(int keyCode) {
        if(keyCode==KeyEvent.VK_H) {
            tutorial.toggleReference();
            return true;
        }
        if(tutorial.isReferenceOpen()) {
            if(keyCode==KeyEvent.VK_ESCAPE) tutorial.closeReference();
            return true;
        }
        if(tutorial.active()!=null) {
            if(keyCode==KeyEvent.VK_ESCAPE) {
                tutorial.dismiss();
                return true;
            }
            return true;
        }
        if(keyCode==KeyEvent.VK_ESCAPE&&choosingTrench) {
            choosingTrench=false;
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
        int cost=selectedTower.getUpgradeCost();
        if(gold<cost) {
            message="Không đủ vàng nâng cấp.";
        } else if(selectedTower.upgrade()) {
            gold-=cost;
            if(selectedTower.getType().isBarracks()) trenchDefense.upgradeBarracks(selectedTower);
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

    @Override
    public void renderGround(Graphics2D g) {
        var renderer=game.getMapRenderer();
        for(Tower tower:towers.values()) renderer.drawBuiltTowerGround(g,tower.getSlot());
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
        drawDayNight(g);
    }

    private void drawDayNight(Graphics2D g) {
        if(nightFactor<=0.01) return;
        Graphics2D layer=(Graphics2D)g.create();
        // Warm dusk glow during transition, deep indigo night at full dark
        double dusk=Math.sin(nightFactor*Math.PI);
        if(dusk>0.05) {
            layer.setColor(new Color(140,72,28,(int)Math.round(dusk*38)));
            layer.fillRect(0,0,GameMap.WIDTH,GameMap.HEIGHT);
        }
        layer.setColor(new Color(8,16,38,(int)Math.round(nightFactor*148)));
        layer.fillRect(0,0,GameMap.WIDTH,GameMap.HEIGHT);

        if(nightFactor>0.12) {
            float power=(float)Math.min(1,(nightFactor-0.12)/0.55);
            // Command bunker warm lantern + flag spotlight
            drawLantern(layer,1055,126,64,power,new Color(255,204,116));
            drawLantern(layer,1085,54,44,power*.75f,new Color(255,220,145));

            // Friendly towers: directional searchlights + emplacement lamps
            for(Tower tower:towers.values()) {
                Point2D pos=game.getMapRenderer().getPaintedCenter(tower.getSlot());
                int tx=(int)Math.round(pos.getX()),ty=(int)Math.round(pos.getY());
                TowerType type=tower.getType();
                if(type.isBarracks()||type==TowerType.MORTAR_82) {
                    drawLantern(layer,tx,ty-8,type.isBarracks()?56:50,power,new Color(255,200,108));
                } else {
                    Aim aim=aims.get(tower);
                    double angle=aim==null?-2.55:aim.beamAngle;
                    double length=type==TowerType.MACHINE_GUN?115:155;
                    double spread=type==TowerType.RADAR?.30:.24;
                    Color beamColor=type==TowerType.RADAR?new Color(215,240,255):new Color(255,236,176);
                    drawBeam(layer,tx,ty-18,angle,length,spread,power*.82f,beamColor);
                    drawLantern(layer,tx,ty-14,32,power*.78f,beamColor);
                }
            }

            // Enemy vehicles: headlights & aircraft navigation/searchlights
            for(Enemy enemy:enemies) {
                if(enemy.isDead()) continue;
                EnemyType type=enemy.getType();
                double heading=enemy.getRouteHeading();
                if(Double.isNaN(heading)) heading=headings.getOrDefault(enemy,0.0);
                int ex=(int)Math.round(enemy.getX()),ey=(int)Math.round(enemy.getY());
                if(type==EnemyType.TANK) {
                    drawBeam(layer,ex,ey-14,heading,135,.26,power,new Color(255,244,196));
                    double gunAim=trenchDefense.weaponHeading(enemy,heading);
                    drawBeam(layer,ex,ey-24,gunAim,95,.16,power*.65f,new Color(255,214,132));
                } else if(type==EnemyType.JEEP) {
                    drawBeam(layer,ex,ey-12,heading,118,.24,power*.95f,new Color(255,246,204));
                } else if(type==EnemyType.AIRCRAFT) {
                    int airY=ey-BattlefieldArt.altitude(type);
                    // Ground searchlight cone under aircraft
                    drawLantern(layer,ex,ey,74,power*.55f,new Color(224,238,255));
                    // Blinking red/green navigation lights on wingtips
                    boolean blink=((int)(visualTime*4))%2==0;
                    drawLantern(layer,ex-18,airY-6,blink?16:10,power,new Color(255,64,64));
                    drawLantern(layer,ex+18,airY+6,blink?16:10,power,new Color(86,255,112));
                }
            }
        }
        layer.dispose();
        if(nightFactor>0.15) drawNightHealthBars(g);
    }

    private void drawNightHealthBars(Graphics2D g) {
        Graphics2D bar=(Graphics2D)g.create();
        bar.setComposite(AlphaComposite.SrcOver);
        // Bold, high-contrast tower health bars above night/light overlays
        for(Tower tower:towers.values()) {
            if(tower.getHp()>=tower.getMaxHp()) continue;
            Point2D pos=game.getMapRenderer().getPaintedCenter(tower.getSlot());
            int x=(int)Math.round(pos.getX()),y=(int)Math.round(pos.getY());
            int w=38,h=7;
            bar.setColor(new Color(14,16,12,248));
            bar.fillRoundRect(x-w/2-1,y+12,w+2,h+2,5,5);
            bar.setColor(tower.getHp()*3<tower.getMaxHp()?new Color(255,108,68):new Color(255,214,88));
            bar.fillRoundRect(x-w/2,y+13,Math.max(2,w*tower.getHp()/tower.getMaxHp()),h,4,4);
        }
        // Bold, high-contrast enemy health bars above night/light overlays
        for(Enemy enemy:enemies) {
            if(enemy.isDead()||enemy.getHp()>=enemy.getMaxHp()) continue;
            EnemyType type=enemy.getType();
            int x=(int)Math.round(enemy.getX());
            int y=(int)Math.round(enemy.getY())-BattlefieldArt.altitude(type);
            int width=type==EnemyType.TANK?42:28;
            int yBar=y-switch(type) {
                case TANK -> 69;
                case JEEP -> 78;
                case AIRCRAFT -> 33;
                default -> 42;
            };
            bar.setColor(new Color(14,16,12,248));
            bar.fillRoundRect(x-width/2-1,yBar-1,width+2,8,5,5);
            bar.setColor(enemy.getHp()*3<enemy.getMaxHp()?new Color(255,96,64):new Color(156,240,92));
            bar.fillRoundRect(x-width/2,yBar,Math.max(2,width*enemy.getHp()/enemy.getMaxHp()),6,4,4);
        }
        bar.dispose();
    }

    private static void drawBeam(Graphics2D g,double x,double y,double angle,double length,
                                 double halfSpread,float power,Color color) {
        double x1=x+Math.cos(angle-halfSpread)*length;
        double y1=y+Math.sin(angle-halfSpread)*length*BattlefieldArt.groundAspect();
        double x2=x+Math.cos(angle+halfSpread)*length;
        double y2=y+Math.sin(angle+halfSpread)*length*BattlefieldArt.groundAspect();
        Path2D.Double cone=new Path2D.Double();
        cone.moveTo(x,y);
        cone.lineTo(x1,y1);
        cone.lineTo(x2,y2);
        cone.closePath();
        g.setPaint(new java.awt.RadialGradientPaint((float)x,(float)y,(float)length,
            new float[]{0f,.45f,1f},
            new Color[]{
                new Color(color.getRed(),color.getGreen(),color.getBlue(),(int)(135*power)),
                new Color(color.getRed(),color.getGreen(),color.getBlue(),(int)(64*power)),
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
        BattlefieldArt.enemy(g,enemy.getType(),x,y,enemy.getDistanceTraveled(),heading,aim,
            enemy.getHp(),enemy.getMaxHp(),hitAt.containsKey(enemy));
        if(enemy.getType()==EnemyType.TANK||enemy.getType()==EnemyType.JEEP) {
            double flash=trenchDefense.weaponFlash(enemy,visualTime);
            if(flash>0) BattlefieldArt.vehicleFlash(g,enemy.getType(),x,y,heading,aim,flash);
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
                    drawRange(g,enemy.getX(),enemy.getY(),trenchDefense.tankRange(),TrenchDefense.TANK_MIN_RANGE);
                    break;
                }
            }
            return;
        }
        TowerType preview=hud.towerAt(game.getPointer());
        boolean previewing=selectedTower==null && !constructions.containsKey(menuSlot.getId()) && preview!=null;
        if(selectedTower==null&&!previewing) return;
        if((previewing&&preview.isBarracks())||(selectedTower!=null&&selectedTower.getType().isBarracks())) return;
        TowerType type=previewing?preview:selectedTower.getType();
        double range=previewing?type.getRange():selectedTower.getRange();
        Point2D center=game.getMapRenderer().getPaintedCenter(menuSlot);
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
        if(flight!=null) {
            flight.draw(g,projectile);
            return;
        }
        ReviewedArt.projectile(g,ReviewedArt.effectFor(projectile.getType()),
            projectile.getX(),projectile.getY(),projectile.getHeading());
    }

    private void drawImpact(Graphics2D g,Impact impact) {
        double t=(visualTime-impact.time())/HIT_EFFECT_SECONDS;
        ReviewedArt.impact(g,ReviewedArt.effectFor(impact.type()),impact.x(),impact.y(),t);
    }

    @Override
    public void renderOverlay(Graphics2D g) {
        hud.status(g,gold,baseHealth,balance.baseHp(),wave,TOTAL_WAVES,game.getDifficulty(),
            spawnedThisWave,getEnemyLimitForWave(wave),enemies.size(),kills,nightFactor>0.5);
        if(game.getState()!=GameState.PLAYING) return;
        drawWaveNotice(g);
        if(!game.isDebug()) hud.message(g,message);
        drawMenus(g);
        Tutorial.Tip tip=tutorial.active();
        if(tip!=null) tutorialPanel.tip(g,tip.title(),tip.lines(),tutorial.holdsClock(),game.getPointer());
        if(tutorial.isReferenceOpen()) tutorialPanel.reference(g);
    }

    private void drawMenus(Graphics2D g) {
        if(menuSlot==null) return;
        Point2D pointer=game.getPointer();
        if(choosingTrench) {
            trenchDefense.drawDestinations(g,menuSlot,pointer);
            hud.trenchOrder(g);
            return;
        }
        Construction construction=constructions.get(menuSlot.getId());
        if(selectedTower!=null) {
            if(selectedTower.getType().isBarracks()) {
                hud.barracksMenu(g,selectedTower,pointer,gold,
                    !trenchDefense.choices(menuSlot).isEmpty(),trenchDefense.canRecall(menuSlot),
                    trenchDefense.alive(menuSlot),trenchDefense.roster(selectedTower));
            } else {
                hud.towerMenu(g,selectedTower,pointer,gold);
            }
        } else if(construction!=null) {
            hud.constructionMenu(g,construction.tower,construction.remainingSeconds,construction.totalSeconds,pointer);
        } else {
            String capacity=game.getDifficulty()==Difficulty.HARD
                ?"Tổng số tháp  "+getCurrentTowerCount()+"/"+CombatBalance.HARD_TOWER_LIMIT:"";
            hud.buildMenu(g,pointer,type->buildProblem(menuSlot,type),this::getTypeQuota,capacity);
        }
    }

    private void drawWaveNotice(Graphics2D g) {
        boolean held=tutorial.holdsClock();
        if(firstWaveCountdown>0) {
            hud.waveNotice(g,"Chuẩn bị đợt 1",
                held?"Đang chờ chỉ huy đọc hướng dẫn"
                    :"Địch xuất hiện sau "+(int)Math.ceil(firstWaveCountdown)+" giây",
                firstWaveCountdown/balance.firstWaveDelay(),false);
        } else if(waveRewardPaid&&wave<TOTAL_WAVES) {
            double remaining=balance.intermission()-intermissionTimer;
            hud.waveNotice(g,"Đợt "+wave+" đã bị đẩy lùi",
                held?"Đợt "+(wave+1)+" chờ chỉ huy đọc hướng dẫn"
                :!CombatBalance.wave(wave).includesAircraft()&&CombatBalance.wave(wave+1).includesAircraft()
                    ?"Đợt "+(wave+1)+" có máy bay · Chuẩn bị radar"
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
