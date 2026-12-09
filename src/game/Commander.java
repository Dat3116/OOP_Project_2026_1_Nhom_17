package game;

import entities.EnemyType;
import java.awt.Color;

/** Selectable pre-battle Commander archetypes with unique passive bonuses across all maps. */
public enum Commander {
    LOGISTICS(
        "Chỉ huy Hậu cần",
        "Hậu cần",
        "+60 vàng đầu · +25% thưởng Wave",
        new Color(238, 174, 48)
    ),
    ARTILLERY(
        "Chỉ huy Pháo binh",
        "Pháo binh",
        "+25% bán kính nổ · +22% ST Boss",
        new Color(224, 78, 62)
    ),
    ENGINEER(
        "Chỉ huy Công binh",
        "Công binh",
        "-15% giá xây/nâng · +4 máu căn cứ",
        new Color(68, 168, 224)
    );

    private final String displayName;
    private final String shortName;
    private final String perkSummary;
    private final Color accent;

    Commander(String displayName, String shortName, String perkSummary, Color accent) {
        this.displayName = displayName;
        this.shortName = shortName;
        this.perkSummary = perkSummary;
        this.accent = accent;
    }

    public String getDisplayName() { return displayName; }
    public String getShortName() { return shortName; }
    public String getPerkSummary() { return perkSummary; }
    public Color getAccent() { return accent; }

    public int startingGoldBonus() { return this == LOGISTICS ? 60 : 0; }
    public double waveRewardMultiplier() { return this == LOGISTICS ? 1.25 : 1.0; }
    public double splashMultiplier() { return this == ARTILLERY ? 1.25 : 1.0; }
    public double bossDamageMultiplier(EnemyType target) {
        return (this == ARTILLERY && (target == EnemyType.TANK || target == EnemyType.AIRCRAFT)) ? 1.22 : 1.0;
    }
    public double costMultiplier() { return this == ENGINEER ? 0.85 : 1.0; }
    public int baseHpBonus() { return this == ENGINEER ? 4 : 0; }

    public int adjustedCost(int baseCost) {
        return Math.max(1, (int) Math.round(baseCost * costMultiplier()));
    }
}
