package game;

import entities.TowerType;
import java.util.Arrays;
import java.util.List;

public final class RiskConfiguration {
    public enum Condition {
        HEALTH("Máu địch", "Tăng HP tối đa và HP lúc xuất hiện", 20,40,60),
        DAMAGE("Sát thương địch", "Tăng sát thương bắn trả và bom", 15,30),
        SPEED("Tốc độ địch", "Tăng tốc di chuyển của mọi loại địch", 10,20),
        SPLASH("Kháng nổ lan", "Giảm sát thương lan, mảnh văng và sóng xung kích", -10,-20),
        START_GOLD("Vàng ban đầu", "Giảm lượng vàng khi bắt đầu trận", -15,-30),
        REWARD("Vàng hạ địch", "Giảm vàng nhận được mỗi lần hạ địch", -10,-20),
        BASE_HEALTH("Máu căn cứ", "Giảm HP tối đa và HP ban đầu của căn cứ", -20,-40);

        private final String label,description;
        private final int[] percentages;

        Condition(String label,String description,int... percentages) {
            this.label=label;
            this.description=description;
            this.percentages=percentages;
        }

        public String label() { return label; }
        public String description() { return description; }
        public int maxLevel() { return percentages.length; }
        public int percent(int level) { return level==0?0:percentages[level-1]; }
    }

    public static final List<TowerType> BANNABLE=List.of(TowerType.MACHINE_GUN,TowerType.MORTAR_82,
        TowerType.ARTILLERY_105,TowerType.SCOUT_RADAR);
    private static final Condition[] CONDITIONS=Condition.values();
    public static final int MAX_SCORE=Arrays.stream(CONDITIONS).mapToInt(Condition::maxLevel).sum()+2;
    public static final RiskConfiguration NONE=new RiskConfiguration(new int[CONDITIONS.length],null);

    private final int[] levels;
    private final TowerType bannedTower;

    private RiskConfiguration(int[] levels,TowerType bannedTower) {
        this.levels=levels;
        this.bannedTower=bannedTower;
    }

    public int level(Condition condition) { return levels[condition.ordinal()]; }
    public TowerType bannedTower() { return bannedTower; }
    public int score() { return Arrays.stream(levels).sum()+(bannedTower==null?0:2); }

    public String label() {
        int score=score();
        if(score==0) return "Tiêu chuẩn";
        if(score<=4) return "Thử thách nhẹ";
        if(score<=8) return "Thử thách cao";
        if(score<=12) return "Khắc nghiệt";
        return "Cực hạn";
    }

    public RiskConfiguration with(Condition condition,int level) {
        if(level<0||level>condition.maxLevel()) throw new IllegalArgumentException("Invalid Risk level");
        int[] changed=levels.clone();
        changed[condition.ordinal()]=level;
        return new RiskConfiguration(changed,bannedTower);
    }

    public RiskConfiguration banning(TowerType type) {
        if(type!=null&&!BANNABLE.contains(type)) throw new IllegalArgumentException("This tower cannot be banned");
        return new RiskConfiguration(levels,type);
    }

    double multiplier(Condition condition) { return 1+condition.percent(level(condition))/100.0; }
    int apply(Condition condition,int value) { return (int)Math.round(value*multiplier(condition)); }

    String encode() {
        var out=new StringBuilder();
        for(int level:levels) out.append(level);
        return out.append(':').append(bannedTower==null?"":bannedTower.name()).toString();
    }

    static RiskConfiguration decode(String text) {
        if(text==null) return NONE;
        int separator=CONDITIONS.length;
        if(text.length()<=separator||text.charAt(separator)!=':') return NONE;
        RiskConfiguration result=NONE;
        try {
            for(Condition condition:CONDITIONS)
                result=result.with(condition,Character.digit(text.charAt(condition.ordinal()),10));
            String ban=text.substring(separator+1);
            return ban.isEmpty()?result:result.banning(TowerType.valueOf(ban));
        } catch(IllegalArgumentException ignored) { return NONE; }
    }
}
