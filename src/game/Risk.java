package game;

import java.util.EnumSet;
import java.util.Set;

/**
 * Contingency Contract style risk modifiers for the final stage (Difficulty.CUSTOM).
 * Each {@link Group} is mutually exclusive: at most one tier per group may be active.
 */
public enum Risk {
    GOLD_1(Group.GOLD, 1, "I", "Quân nhu thiếu hụt I", "Vàng khởi đầu -10%"),
    GOLD_2(Group.GOLD, 2, "II", "Quân nhu thiếu hụt II", "Vàng khởi đầu -20%"),
    GOLD_3(Group.GOLD, 3, "III", "Quân nhu thiếu hụt III", "Vàng khởi đầu -30%"),

    BOUNTY_1(Group.BOUNTY, 1, "I", "Phong tỏa tiếp tế I", "Vàng diệt địch & qua đợt -10%"),
    BOUNTY_2(Group.BOUNTY, 2, "II", "Phong tỏa tiếp tế II", "Vàng diệt địch & qua đợt -20%"),

    COST_1(Group.COST, 1, "I", "Đội giá công binh I", "Chi phí xây & nâng cấp +15%"),
    COST_2(Group.COST, 2, "II", "Đội giá công binh II", "Chi phí xây & nâng cấp +25%"),

    TOWER_CAP_1(Group.TOWER_CAP, 1, "I", "Giới hạn biên chế I", "Tối đa 18 tháp trên bản đồ"),
    TOWER_CAP_2(Group.TOWER_CAP, 2, "II", "Giới hạn biên chế II", "Tối đa 12 tháp trên bản đồ"),
    TOWER_CAP_3(Group.TOWER_CAP, 3, "III", "Giới hạn biên chế III", "Tối đa 8 tháp trên bản đồ"),

    UPGRADE_CAP_2(Group.UPGRADE_CAP, 2, "II", "Hạn chế nâng cấp II", "Khóa tháp tối đa Cấp 2"),
    UPGRADE_CAP_3(Group.UPGRADE_CAP, 3, "III", "Hạn chế nâng cấp III", "Khóa tháp tối đa Cấp 1"),

    ENEMY_HP_1(Group.ENEMY_HP, 1, "I", "Sinh lực địch I", "Máu địch +20%"),
    ENEMY_HP_2(Group.ENEMY_HP, 2, "II", "Sinh lực địch II", "Máu địch +30%"),
    ENEMY_HP_3(Group.ENEMY_HP, 3, "III", "Sinh lực địch III", "Máu địch +50%"),

    ENEMY_ATK_1(Group.ENEMY_ATK, 1, "I", "Hỏa lực phản kích I", "Sát thương địch +25%"),
    ENEMY_ATK_2(Group.ENEMY_ATK, 2, "II", "Hỏa lực phản kích II", "Sát thương địch +50%"),
    ENEMY_ATK_3(Group.ENEMY_ATK, 3, "III", "Hỏa lực phản kích III", "Sát thương địch +85%"),

    ENEMY_SPD_1(Group.ENEMY_SPD, 1, "I", "Hành quân thần tốc I", "Tốc độ địch +14%"),
    ENEMY_SPD_2(Group.ENEMY_SPD, 2, "II", "Hành quân thần tốc II", "Tốc độ địch +28%"),

    AIR_RAID_2(Group.AIR_RAID, 2, "II", "Oanh tạc áp đảo II", "Máy bay thả 3 lượt bom, xuất kích nhanh +10%"),
    AIR_RAID_3(Group.AIR_RAID, 3, "III", "Oanh tạc áp đảo III", "Máy bay thả 5 lượt bom, xuất kích nhanh +18%"),

    BASE_SEAL_1(Group.BASE_SEAL, 1, "I", "Tử thủ căn cứ I", "Máu căn cứ tối đa còn 8"),
    BASE_SEAL_3(Group.BASE_SEAL, 3, "III", "Tử thủ không khoan nhượng", "Máu căn cứ tối đa còn 5");

    public enum Group {
        GOLD("Quân nhu khởi đầu"),
        BOUNTY("Phong tỏa tiếp tế"),
        COST("Đội giá công binh"),
        TOWER_CAP("Giới hạn biên chế"),
        UPGRADE_CAP("Hạn chế nâng cấp"),
        ENEMY_HP("Sinh lực địch"),
        ENEMY_ATK("Hỏa lực phản kích"),
        ENEMY_SPD("Hành quân thần tốc"),
        AIR_RAID("Oanh tạc cơ áp đảo"),
        BASE_SEAL("Tử thủ căn cứ");

        private final String displayName;

        Group(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return displayName;
        }
    }

    private final Group group;
    private final int points;
    private final String tierLabel;
    private final String title;
    private final String description;

    Risk(Group group, int points, String tierLabel, String title, String description) {
        this.group = group;
        this.points = points;
        this.tierLabel = tierLabel;
        this.title = title;
        this.description = description;
    }

    public Group getGroup() {
        return group;
    }

    public int getPoints() {
        return points;
    }

    public String getTierLabel() {
        return tierLabel;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public static int totalRisk(Set<Risk> risks) {
        int sum = 0;
        for (Risk risk : risks) {
            sum += risk.points;
        }
        return sum;
    }

    public static void toggle(EnumSet<Risk> selected, Risk risk) {
        if (selected.contains(risk)) {
            selected.remove(risk);
            return;
        }
        selected.removeIf(existing -> existing.group == risk.group);
        selected.add(risk);
    }

    public static Risk selectedInGroup(Set<Risk> risks, Group group) {
        for (Risk risk : risks) {
            if (risk.group == group) {
                return risk;
            }
        }
        return null;
    }

    static double goldMultiplier(Set<Risk> risks) {
        if (risks.contains(GOLD_3)) return 0.70;
        if (risks.contains(GOLD_2)) return 0.80;
        if (risks.contains(GOLD_1)) return 0.90;
        return 1.0;
    }

    static double bountyMultiplier(Set<Risk> risks) {
        if (risks.contains(BOUNTY_2)) return 0.80;
        if (risks.contains(BOUNTY_1)) return 0.90;
        return 1.0;
    }

    static double costMultiplier(Set<Risk> risks) {
        if (risks.contains(COST_2)) return 1.25;
        if (risks.contains(COST_1)) return 1.15;
        return 1.0;
    }

    static int totalTowerCap(Set<Risk> risks) {
        if (risks.contains(TOWER_CAP_3)) return 8;
        if (risks.contains(TOWER_CAP_2)) return 12;
        if (risks.contains(TOWER_CAP_1)) return 18;
        return Integer.MAX_VALUE;
    }

    static int maxTowerLevel(Set<Risk> risks) {
        if (risks.contains(UPGRADE_CAP_3)) return 1;
        if (risks.contains(UPGRADE_CAP_2)) return 2;
        return 3;
    }

    static double enemyHealthMultiplier(Set<Risk> risks) {
        if (risks.contains(ENEMY_HP_3)) return 1.50;
        if (risks.contains(ENEMY_HP_2)) return 1.30;
        if (risks.contains(ENEMY_HP_1)) return 1.20;
        return 1.0;
    }

    static double enemyDamageMultiplier(Set<Risk> risks) {
        if (risks.contains(ENEMY_ATK_3)) return 1.85;
        if (risks.contains(ENEMY_ATK_2)) return 1.50;
        if (risks.contains(ENEMY_ATK_1)) return 1.25;
        return 1.0;
    }

    static double enemySpeedMultiplier(Set<Risk> risks) {
        if (risks.contains(ENEMY_SPD_2)) return 1.28;
        if (risks.contains(ENEMY_SPD_1)) return 1.14;
        return 1.0;
    }

    static int airPassesOverride(Set<Risk> risks, int basePasses) {
        if (risks.contains(AIR_RAID_3)) return 5;
        if (risks.contains(AIR_RAID_2)) return 4;
        return basePasses;
    }

    static double spawnPaceMultiplier(Set<Risk> risks) {
        if (risks.contains(AIR_RAID_3)) return 0.82;
        if (risks.contains(AIR_RAID_2)) return 0.90;
        return 1.0;
    }

    static int baseHpOverride(Set<Risk> risks, int baseHp) {
        if (risks.contains(BASE_SEAL_3)) return Math.min(baseHp, 5);
        if (risks.contains(BASE_SEAL_1)) return Math.min(baseHp, 8);
        return baseHp;
    }
}
