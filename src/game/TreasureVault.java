package game;

import java.util.EnumSet;
import java.util.prefs.Preferences;

/** Persistent storage for treasure wheel tickets, unlocked skins, and battle bonuses. */
public final class TreasureVault {
    private static final String KEY_TICKETS = "treasure-tickets";
    private static final String KEY_BONUS_GOLD = "treasure-bonus-gold";
    private static final String KEY_FREE_SHIELDS = "treasure-free-shields";
    private static final String KEY_REVIVE_TOKENS = "treasure-revive-tokens";
    private static final String KEY_GEMS = "treasure-gems";
    private static final String KEY_SKIN_MASK = "treasure-skin-mask";
    private static final String KEY_EQUIPPED_SKIN = "treasure-equipped-skin";
    private static final String KEY_WINTER_MAP_UNLOCKED = "treasure-winter-map-unlocked";
    private static final String KEY_STARTER_GRANTED = "treasure-starter-v2";
    private static final int DUPLICATE_SKIN_GOLD = 120;
    public static final int WINTER_MAP_GEMS_REQUIRED = 2;
    public static final int WEAPON_SKIN_GEMS_REQUIRED = 3;

    public enum WheelPrize {
        SKIN_CHRISTMAS("Skin Súng Giáng Sinh", "Skin Noel", 0, 0, 0, 0, 0, SkinTheme.CHRISTMAS),
        GOLD_50("+50 Vàng khởi đầu", "Vàng +50", 50, 0, 0, 0, 0, null),
        SHIELD_1("+1 Khiên căn cứ", "Khiên +1", 0, 1, 0, 0, 0, null),
        GEM_1("+1 Đá quý", "Đá quý +1", 0, 0, 0, 0, 1, null),
        SKIN_HALLOWEEN("Skin Súng Halloween", "Skin Hallow.", 0, 0, 0, 0, 0, SkinTheme.HALLOWEEN),
        REVIVE_1("+1 Thẻ hồi sinh tháp", "Hồi sinh +1", 0, 0, 1, 0, 0, null),
        TICKET_2("+2 Vé quay kho báu", "Vé +2", 0, 0, 0, 2, 0, null),
        JACKPOT_150("ĐỘC ĐẮC +150 Vàng!", "Vàng +150", 150, 0, 0, 0, 0, null);

        private final String displayName;
        private final String shortLabel;
        private final int gold;
        private final int shields;
        private final int revives;
        private final int tickets;
        private final int gems;
        private final SkinTheme skin;

        WheelPrize(String displayName, String shortLabel, int gold, int shields, int revives, int tickets, int gems, SkinTheme skin) {
            this.displayName = displayName;
            this.shortLabel = shortLabel;
            this.gold = gold;
            this.shields = shields;
            this.revives = revives;
            this.tickets = tickets;
            this.gems = gems;
            this.skin = skin;
        }

        public String getDisplayName() { return displayName; }
        public String getShortLabel() { return shortLabel; }
        public int getGold() { return gold; }
        public int getShields() { return shields; }
        public int getRevives() { return revives; }
        public int getTickets() { return tickets; }
        public int getGems() { return gems; }
        public SkinTheme getSkin() { return skin; }
    }

    public record BattleBonuses(int gold, int shields, int revives) {
        public boolean hasAny() { return gold > 0 || shields > 0 || revives > 0; }
    }

    public record PrizeOutcome(String summary, boolean newSkinUnlocked) {}

    private final Preferences preferences;
    private int tickets;
    private int bonusGold;
    private int freeShields;
    private int reviveTokens;
    private int gems;
    private boolean winterMapUnlocked;
    private final EnumSet<SkinTheme> unlockedSkins = EnumSet.of(SkinTheme.DEFAULT);
    private SkinTheme equippedSkin = SkinTheme.DEFAULT;

    public TreasureVault() {
        this.preferences = safePreferences();
        this.tickets = Math.max(0, readInt(KEY_TICKETS, 5));
        this.bonusGold = Math.max(0, readInt(KEY_BONUS_GOLD, 0));
        this.freeShields = Math.max(0, readInt(KEY_FREE_SHIELDS, 0));
        this.reviveTokens = Math.max(0, readInt(KEY_REVIVE_TOKENS, 0));
        this.gems = Math.max(0, readInt(KEY_GEMS, 0));
        this.winterMapUnlocked = readInt(KEY_WINTER_MAP_UNLOCKED, 0) != 0 || this.gems >= WINTER_MAP_GEMS_REQUIRED;
        int mask = readInt(KEY_SKIN_MASK, 1);
        for (SkinTheme theme : SkinTheme.values()) {
            if ((mask & (1 << theme.ordinal())) != 0) unlockedSkins.add(theme);
        }
        int eqOrd = readInt(KEY_EQUIPPED_SKIN, 0);
        if (eqOrd >= 0 && eqOrd < SkinTheme.values().length) {
            SkinTheme candidate = SkinTheme.values()[eqOrd];
            if (unlockedSkins.contains(candidate)) equippedSkin = candidate;
        }
        // Grant starter tickets once so the player can test both Quay x1 and Quay x5 right away
        if (readInt(KEY_STARTER_GRANTED, 0) == 0) {
            if (tickets < 5) tickets = 5;
            putInt(KEY_STARTER_GRANTED, 1);
            save();
        }
    }

    private static Preferences safePreferences() {
        try {
            return Preferences.userNodeForPackage(Game.class);
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private int readInt(String key, int fallback) {
        if (preferences == null) return fallback;
        try {
            return preferences.getInt(key, fallback);
        } catch (RuntimeException ignored) {
            return fallback;
        }
    }

    private void putInt(String key, int value) {
        if (preferences == null) return;
        try {
            preferences.putInt(key, value);
        } catch (RuntimeException ignored) {
        }
    }

    private void save() {
        int mask = 0;
        for (SkinTheme theme : unlockedSkins) mask |= (1 << theme.ordinal());
        putInt(KEY_TICKETS, tickets);
        putInt(KEY_BONUS_GOLD, bonusGold);
        putInt(KEY_FREE_SHIELDS, freeShields);
        putInt(KEY_REVIVE_TOKENS, reviveTokens);
        putInt(KEY_GEMS, gems);
        putInt(KEY_WINTER_MAP_UNLOCKED, winterMapUnlocked ? 1 : 0);
        putInt(KEY_SKIN_MASK, mask);
        putInt(KEY_EQUIPPED_SKIN, equippedSkin.ordinal());
    }

    public int getTickets() { return tickets; }
    public int getBonusGold() { return bonusGold; }
    public int getFreeShields() { return freeShields; }
    public int getReviveTokens() { return reviveTokens; }
    public int getGems() { return gems; }
    public boolean isWinterMapUnlocked() { return winterMapUnlocked || gems >= WINTER_MAP_GEMS_REQUIRED; }
    public SkinTheme getEquippedSkin() { return equippedSkin; }
    public boolean isSkinUnlocked(SkinTheme theme) { return unlockedSkins.contains(theme); }

    public boolean unlockSkinWithGems(SkinTheme theme) {
        if (theme == null || unlockedSkins.contains(theme) || gems < WEAPON_SKIN_GEMS_REQUIRED) return false;
        gems -= WEAPON_SKIN_GEMS_REQUIRED;
        unlockedSkins.add(theme);
        equippedSkin = theme;
        save();
        return true;
    }

    public boolean equipSkin(SkinTheme theme) {
        if (theme == null || !unlockedSkins.contains(theme)) return false;
        equippedSkin = theme;
        save();
        return true;
    }

    public void addTickets(int amount) {
        if (amount <= 0) return;
        tickets += amount;
        save();
    }

    public boolean consumeTicket() {
        return consumeTickets(1);
    }

    public boolean consumeTickets(int count) {
        if (count <= 0 || tickets < count) return false;
        tickets -= count;
        save();
        return true;
    }

    public PrizeOutcome grantPrize(WheelPrize prize) {
        if (prize == null) return new PrizeOutcome("", false);
        if (prize.getSkin() != null) {
            SkinTheme skin = prize.getSkin();
            if (unlockedSkins.contains(skin)) {
                bonusGold += DUPLICATE_SKIN_GOLD;
                save();
                return new PrizeOutcome(prize.getDisplayName() + " (trùng -> +" + DUPLICATE_SKIN_GOLD + " Vàng)", false);
            }
            if (gems >= WEAPON_SKIN_GEMS_REQUIRED) {
                gems -= WEAPON_SKIN_GEMS_REQUIRED;
                unlockedSkins.add(skin);
                equippedSkin = skin;
                save();
                return new PrizeOutcome("Mở khóa " + prize.getDisplayName() + " (-3 Đá quý)!", true);
            }
            // Not enough gems yet: grant +1 Gem toward unlocking it!
            gems++;
            if (gems >= WINTER_MAP_GEMS_REQUIRED) winterMapUnlocked = true;
            save();
            return new PrizeOutcome(prize.getShortLabel() + " cần 3 Đá quý (tặng +1 Đá quý · " + gems + "/3)", false);
        }
        bonusGold += prize.getGold();
        freeShields += prize.getShields();
        reviveTokens += prize.getRevives();
        tickets += prize.getTickets();
        boolean justUnlockedWinter = false;
        if (prize.getGems() > 0) {
            boolean wasUnlocked = winterMapUnlocked;
            gems += prize.getGems();
            if (gems >= WINTER_MAP_GEMS_REQUIRED) winterMapUnlocked = true;
            justUnlockedWinter = !wasUnlocked && winterMapUnlocked;
        }
        save();
        if (justUnlockedWinter) {
            return new PrizeOutcome("+1 Đá quý — Đủ 2 viên mở Map Mùa Đông!", false);
        }
        return new PrizeOutcome(prize.getDisplayName(), false);
    }

    /** Claims and resets stored wheel bonuses at the start of a battle. */
    public BattleBonuses claimBattleBonuses() {
        BattleBonuses claimed = new BattleBonuses(bonusGold, freeShields, reviveTokens);
        if (claimed.hasAny()) {
            bonusGold = 0;
            freeShields = 0;
            reviveTokens = 0;
            save();
        }
        return claimed;
    }
}
