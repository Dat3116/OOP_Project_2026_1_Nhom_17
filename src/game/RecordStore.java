package game;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/** Persists the highest score and furthest wave reached for each difficulty. */
public final class RecordStore {
    public record Best(int score,int wave,boolean cleared) {
        public static final Best EMPTY=new Best(0,0,false);
        public boolean hasRecord() { return score>0||wave>0; }
    }

    public record RunResult(Difficulty difficulty,int score,int wave,int totalWaves,
                            boolean victory,boolean newRecord,Best best,RiskConfiguration risk) {}

    public record CustomRun(int score,int wave,int totalWaves,boolean victory,RiskConfiguration risk) {}

    private record Snapshot(EnumMap<Difficulty,Best> best,List<CustomRun> victories,CustomRun latestCustom) {}

    private static final int CUSTOM_RECORD_LIMIT=10;
    private static final Comparator<CustomRun> CUSTOM_ORDER=
        Comparator.comparingInt((CustomRun run)->run.risk().score()).thenComparingInt(CustomRun::score).reversed();

    private static final NumberFormat FORMAT=NumberFormat.getIntegerInstance(Locale.forLanguageTag("vi-VN"));
    private static final ThreadPoolExecutor DISK=new ThreadPoolExecutor(0,1,1,TimeUnit.SECONDS,
        new LinkedBlockingQueue<>(),task->new Thread(task,"Thủ Thành records"));

    private final Path file;
    private final EnumMap<Difficulty,Best> records=new EnumMap<>(Difficulty.class);
    private final List<CustomRun> customVictories=new ArrayList<>();
    private CustomRun latestCustom;
    private CompletableFuture<Void> io;
    private RunResult lastRun;
    private long match;

    public RecordStore() {
        this(Path.of(System.getProperty("user.home","."),"td-oop-records.properties"));
    }

    RecordStore(Path file) {
        this.file=file==null?null:file.toAbsolutePath();
        for(Difficulty d:Difficulty.values()) records.put(d,Best.EMPTY);
        io=file==null?CompletableFuture.completedFuture(null):CompletableFuture.runAsync(this::load,DISK);
    }

    public static int calculateScore(boolean victory,int kills,int baseHealth,int gold) {
        return Math.max(0,kills*15+baseHealth*100+gold+(victory?500:0));
    }

    public static String formatScore(int score) {
        synchronized(FORMAT) {
            return FORMAT.format(score);
        }
    }

    public synchronized Best getBest(Difficulty difficulty) {
        return records.getOrDefault(difficulty,Best.EMPTY);
    }

    public synchronized RunResult getLastRun() {
        return lastRun;
    }

    public synchronized List<CustomRun> getCustomVictories() { return List.copyOf(customVictories); }
    public synchronized CustomRun getLatestCustom() { return latestCustom; }

    public synchronized void clearLastRun() {
        match++;
        lastRun=null;
    }

    public synchronized RunResult record(Difficulty difficulty,boolean victory,int wave,int totalWaves,
                            int kills,int baseHealth,int gold) {
        return record(new BattleConfiguration(difficulty,RiskConfiguration.NONE),victory,wave,totalWaves,kills,baseHealth,gold);
    }

    public synchronized RunResult record(BattleConfiguration battle,boolean victory,int wave,int totalWaves,
                            int kills,int baseHealth,int gold) {
        if(lastRun!=null) return lastRun;
        int score=calculateScore(victory,kills,baseHealth,gold);
        RunResult result=result(battle.difficulty(),victory,wave,totalWaves,score,battle.risk());
        lastRun=result;
        // Reads finish before the first write. A late result must not repopulate the UI after replay.
        if(file==null||io.isDone()) persist(result,match);
        else queue(result,match);
        return result;
    }

    private RunResult result(Difficulty difficulty,boolean victory,int wave,int totalWaves,int score,
                             RiskConfiguration risk) {
        if(difficulty==Difficulty.CUSTOM) {
            CustomRun run=new CustomRun(score,wave,totalWaves,victory,risk);
            CustomRun first=customVictories.isEmpty()?null:customVictories.get(0);
            boolean newRecord=victory&&(first==null||CUSTOM_ORDER.compare(run,first)<0);
            Best best=newRecord?new Best(score,wave,true):
                first==null?Best.EMPTY:new Best(first.score(),first.wave(),true);
            return new RunResult(difficulty,score,wave,totalWaves,victory,newRecord,best,risk);
        }
        Best previous=getBest(difficulty);
        boolean newRecord=score>previous.score();
        Best updated=new Best(
            Math.max(previous.score(),score),
            Math.max(previous.wave(),wave),
            previous.cleared()||victory
        );
        return new RunResult(difficulty,score,wave,totalWaves,victory,newRecord,updated,risk);
    }

    private boolean updateRecords(RunResult result) {
        boolean changed=!result.best().equals(records.put(result.difficulty(),result.best()));
        if(result.difficulty()!=Difficulty.CUSTOM) return changed;
        latestCustom=new CustomRun(result.score(),result.wave(),result.totalWaves(),result.victory(),result.risk());
        if(latestCustom.victory()) {
            customVictories.add(latestCustom);
            customVictories.sort(CUSTOM_ORDER);
            if(customVictories.size()>CUSTOM_RECORD_LIMIT) customVictories.remove(CUSTOM_RECORD_LIMIT);
        }
        return true;
    }

    private Snapshot snapshot() {
        return new Snapshot(new EnumMap<>(records),List.copyOf(customVictories),latestCustom);
    }

    // Called with the store lock. Writes capture a snapshot and never hold the lock during file I/O.
    private void persist(RunResult result,long runMatch) {
        boolean changed=updateRecords(result);
        if(match==runMatch) lastRun=result;
        if(changed&&file!=null) {
            Snapshot captured=snapshot();
            io=io.thenRunAsync(()->save(captured),DISK);
        }
    }

    private void queue(RunResult pending,long runMatch) {
        io=io.thenRunAsync(()->{
            Snapshot captured;
            synchronized(this) {
                RunResult result=result(pending.difficulty(),pending.victory(),pending.wave(),pending.totalWaves(),pending.score(),pending.risk());
                boolean changed=updateRecords(result);
                if(match==runMatch) lastRun=result;
                if(!changed) return;
                captured=snapshot();
            }
            save(captured);
        },DISK);
    }

    synchronized CompletableFuture<Void> pendingIO() { return io; }

    private void load() {
        if(!Files.isRegularFile(file)) return;
        Properties props=new Properties();
        try(InputStream in=Files.newInputStream(file)) {
            props.load(in);
        } catch(IOException|IllegalArgumentException|SecurityException ignored) {
            return;
        }
        var loaded=new EnumMap<Difficulty,Best>(Difficulty.class);
        for(Difficulty d:Difficulty.values()) {
            String key=d.name().toLowerCase(Locale.ROOT);
            int score=parseInt(props.getProperty(key+".score"),0);
            int wave=parseInt(props.getProperty(key+".wave"),0);
            boolean cleared=Boolean.parseBoolean(props.getProperty(key+".cleared","false"));
            loaded.put(d,new Best(Math.max(0,score),Math.max(0,wave),cleared));
        }
        List<CustomRun> victories=new ArrayList<>();
        for(int i=0;i<CUSTOM_RECORD_LIMIT;i++) {
            CustomRun run=readCustom(props,"custom.victory."+i);
            if(run!=null&&run.victory()) victories.add(run);
        }
        victories.sort(CUSTOM_ORDER);
        synchronized(this) {
            records.putAll(loaded);
            customVictories.addAll(victories);
            latestCustom=readCustom(props,"custom.latest");
        }
    }

    private static CustomRun readCustom(Properties props,String key) {
        int score=parseInt(props.getProperty(key+".score"),-1);
        if(score<0) return null;
        return new CustomRun(score,parseInt(props.getProperty(key+".wave"),0),
            parseInt(props.getProperty(key+".total"),0),Boolean.parseBoolean(props.getProperty(key+".won")),
            RiskConfiguration.decode(props.getProperty(key+".risk")));
    }

    private static void writeCustom(Properties props,String key,CustomRun run) {
        props.setProperty(key+".score",Integer.toString(run.score()));
        props.setProperty(key+".wave",Integer.toString(run.wave()));
        props.setProperty(key+".total",Integer.toString(run.totalWaves()));
        props.setProperty(key+".won",Boolean.toString(run.victory()));
        props.setProperty(key+".risk",run.risk().encode());
    }

    private void save(Snapshot snapshot) {
        Properties props=new Properties();
        for(Difficulty d:Difficulty.values()) {
            Best best=snapshot.best().get(d);
            String key=d.name().toLowerCase(Locale.ROOT);
            props.setProperty(key+".score",Integer.toString(best.score()));
            props.setProperty(key+".wave",Integer.toString(best.wave()));
            props.setProperty(key+".cleared",Boolean.toString(best.cleared()));
        }
        for(int i=0;i<snapshot.victories().size();i++)
            writeCustom(props,"custom.victory."+i,snapshot.victories().get(i));
        if(snapshot.latestCustom()!=null) writeCustom(props,"custom.latest",snapshot.latestCustom());
        Path temp=null;
        try {
            Path parent=file.getParent();
            Files.createDirectories(parent);
            temp=Files.createTempFile(parent,"td-records-",".tmp");
            try(OutputStream out=Files.newOutputStream(temp)) {
                props.store(out,"TD-OOP High Score Records");
            }
            try { Files.move(temp,file,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE); }
            catch(AtomicMoveNotSupportedException ignored) { Files.move(temp,file,StandardCopyOption.REPLACE_EXISTING); }
        } catch(IOException|SecurityException ignored) {
            // Keep in-memory records even if disk storage is unavailable.
        } finally {
            if(temp!=null) try { Files.deleteIfExists(temp); } catch(IOException|SecurityException ignored) {}
        }
    }

    private static int parseInt(String value,int fallback) {
        if(value==null) return fallback;
        try { return Integer.parseInt(value.trim()); }
        catch(NumberFormatException ignored) { return fallback; }
    }
}
