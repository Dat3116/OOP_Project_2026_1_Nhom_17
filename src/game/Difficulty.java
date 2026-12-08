package game;

public enum Difficulty {
    EASY("Dễ"), NORMAL("Thường"), HARD("Khó"), CUSTOM("Tùy chỉnh");

    private final String label;

    Difficulty(String label) { this.label=label; }

    public String label() { return label; }
    public boolean hasNight() { return this!=EASY; }
}
