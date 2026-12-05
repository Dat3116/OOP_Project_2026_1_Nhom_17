package game;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.NumberFormat;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Properties;

/** Persists the highest score and furthest wave reached for each difficulty. */
public final class RecordStore {
    public record Best(int score,int wave,boolean cleared) {
        public static final Best EMPTY=new Best(0,0,false);
        public boolean hasRecord() { return score>0||wave>0; }
    }

    public record RunResult(Difficulty difficulty,int score,int wave,int totalWaves,
                            boolean victory,boolean newRecord,Best best) {}

    private static final NumberFormat FORMAT=NumberFormat.getIntegerInstance(Locale.forLanguageTag("vi-VN"));

    private final Path file;
    private final EnumMap<Difficulty,Best> records=new EnumMap<>(Difficulty.class);
    private RunResult lastRun;

    public RecordStore() {
        this(Path.of(System.getProperty("user.home","."),"td-oop-records.properties"));
    }

    RecordStore(Path file) {
        this.file=file;
        for(Difficulty d:Difficulty.values()) records.put(d,Best.EMPTY);
        load();
    }

    public static int calculateScore(boolean victory,int kills,int baseHealth,int gold) {
        return Math.max(0,kills*15+baseHealth*100+gold+(victory?500:0));
    }

    public static String formatScore(int score) {
        synchronized(FORMAT) {
            return FORMAT.format(score);
        }
    }

    public Best getBest(Difficulty difficulty) {
        return records.getOrDefault(difficulty,Best.EMPTY);
    }

    public RunResult getLastRun() {
        return lastRun;
    }

    public void clearLastRun() {
        lastRun=null;
    }

    public RunResult record(Difficulty difficulty,boolean victory,int wave,int totalWaves,
                            int kills,int baseHealth,int gold) {
        int score=calculateScore(victory,kills,baseHealth,gold);
        Best previous=getBest(difficulty);
        boolean newRecord=score>previous.score();
        Best updated=new Best(
            Math.max(previous.score(),score),
            Math.max(previous.wave(),wave),
            previous.cleared()||victory
        );
        if(!updated.equals(previous)) {
            records.put(difficulty,updated);
            save();
        }
        lastRun=new RunResult(difficulty,score,wave,totalWaves,victory,newRecord,updated);
        return lastRun;
    }

    private void load() {
        if(file==null||!Files.isRegularFile(file)) return;
        Properties props=new Properties();
        try(InputStream in=Files.newInputStream(file)) {
            props.load(in);
        } catch(IOException ignored) {
            return;
        }
        for(Difficulty d:Difficulty.values()) {
            String key=d.name().toLowerCase(Locale.ROOT);
            int score=parseInt(props.getProperty(key+".score"),0);
            int wave=parseInt(props.getProperty(key+".wave"),0);
            boolean cleared=Boolean.parseBoolean(props.getProperty(key+".cleared","false"));
            records.put(d,new Best(Math.max(0,score),Math.max(0,wave),cleared));
        }
    }

    private void save() {
        if(file==null) return;
        Properties props=new Properties();
        for(Difficulty d:Difficulty.values()) {
            Best best=getBest(d);
            String key=d.name().toLowerCase(Locale.ROOT);
            props.setProperty(key+".score",Integer.toString(best.score()));
            props.setProperty(key+".wave",Integer.toString(best.wave()));
            props.setProperty(key+".cleared",Boolean.toString(best.cleared()));
        }
        try {
            Path parent=file.getParent();
            if(parent!=null) Files.createDirectories(parent);
            try(OutputStream out=Files.newOutputStream(file)) {
                props.store(out,"TD-OOP High Score Records");
            }
        } catch(IOException ignored) {
            // Keep in-memory records even if disk storage is unavailable.
        }
    }

    private static int parseInt(String value,int fallback) {
        if(value==null) return fallback;
        try { return Integer.parseInt(value.trim()); }
        catch(NumberFormatException ignored) { return fallback; }
    }
}
