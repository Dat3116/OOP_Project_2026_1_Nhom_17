package game;

import java.awt.Color;

/** Visual skin themes unlockable from the Treasure Wheel for both allies and enemies. */
public enum SkinTheme {
    DEFAULT("Mặc định", "Mặc định", new Color(156, 168, 128)),
    CHRISTMAS("Giáng Sinh", "Noel", new Color(214, 52, 46)),
    HALLOWEEN("Halloween", "Hallow.", new Color(236, 128, 34)),
    TET("Tết Nguyên Đán", "Tết", new Color(224, 42, 38)),
    WINTER("Mùa Đông", "Mùa Đông", new Color(122, 206, 242));

    private final String displayName;
    private final String shortName;
    private final Color accent;

    SkinTheme(String displayName, String shortName, Color accent) {
        this.displayName = displayName;
        this.shortName = shortName;
        this.accent = accent;
    }

    public String getDisplayName() { return displayName; }
    public String getShortName() { return shortName; }
    public Color getAccent() { return accent; }
}
