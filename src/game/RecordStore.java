package game;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.text.NumberFormat;
import java.util.EnumMap;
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
                            boolean victory,boolean newRecord,Best best) {}

    private static final NumberFormat FORMAT=NumberFormat.getIntegerInstance(Locale.forLanguageTag("vi-VN"));
    private static final ThreadPoolExecutor DISK=new ThreadPoolExecutor(0,1,1,TimeUnit.SECONDS,
        new LinkedBlockingQueue<>(),task->new Thread(task,"Thủ Thành records"));

    private final Path file;
    private final EnumMap<Difficulty,Best> records=new EnumMap<>(Difficulty.class);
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

    public synchronized void clearLastRun() {
        match++;
        lastRun=null;
    }

    public synchronized RunResult record(Difficulty difficulty,boolean victory,int wave,int totalWaves,
                            int kills,int baseHealth,int gold) {
        if(lastRun!=null) return lastRun;
        int score=calculateScore(victory,kills,baseHealth,gold);
        RunResult result=result(difficulty,victory,wave,totalWaves,score);
        lastRun=result;
        // Reads finish before the first write. A late result must not repopulate the UI after replay.
        if(file==null||io.isDone()) persist(result,match);
        else queue(result,match);
        return result;
    }

    private RunResult result(Difficulty difficulty,boolean victory,int wave,int totalWaves,int score) {
        Best previous=getBest(difficulty);
        boolean newRecord=score>previous.score();
        Best updated=new Best(
            Math.max(previous.score(),score),
            Math.max(previous.wave(),wave),
            previous.cleared()||victory
        );
        return new RunResult(difficulty,score,wave,totalWaves,victory,newRecord,updated);
    }

    // Called with the store lock. Writes capture a snapshot and never hold the lock during file I/O.
    private void persist(RunResult result,long runMatch) {
        Best updated=result.best();
        boolean changed=!updated.equals(records.put(result.difficulty(),updated));
        if(match==runMatch) lastRun=result;
        if(changed&&file!=null) {
            var snapshot=new EnumMap<>(records);
            io=io.thenRunAsync(()->save(snapshot),DISK);
        }
    }

    private void queue(RunResult pending,long runMatch) {
        io=io.thenRunAsync(()->{
            EnumMap<Difficulty,Best> snapshot;
            synchronized(this) {
                RunResult result=result(pending.difficulty(),pending.victory(),pending.wave(),pending.totalWaves(),pending.score());
                boolean changed=!result.best().equals(records.put(result.difficulty(),result.best()));
                if(match==runMatch) lastRun=result;
                if(!changed) return;
                snapshot=new EnumMap<>(records);
            }
            save(snapshot);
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
        synchronized(this) { records.putAll(loaded); }
    }

    private void save(EnumMap<Difficulty,Best> snapshot) {
        Properties props=new Properties();
        for(Difficulty d:Difficulty.values()) {
            Best best=snapshot.get(d);
            String key=d.name().toLowerCase(Locale.ROOT);
            props.setProperty(key+".score",Integer.toString(best.score()));
            props.setProperty(key+".wave",Integer.toString(best.wave()));
            props.setProperty(key+".cleared",Boolean.toString(best.cleared()));
        }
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
