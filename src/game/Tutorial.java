package game;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.prefs.Preferences;

/**
 * Beginner guidance shown before waves and on key events.
 * Only activates in EASY difficulty and only on the player's very first Easy playthrough.
 */
final class Tutorial {
    private static final String FIRST_PLAY_KEY="easy-tutorial-started";

    enum Tip {
        WELCOME(true,"Chào chỉ huy!",
            "Địch sẽ tiến theo đường vào căn cứ. Mỗi tên lọt qua trừ 1 máu căn cứ.",
            "Bấm chuột trái vào bệ trống để chọn tháp (hoặc phím 1–4).",
            "Đợt 1 chỉ có bộ binh thường và trinh sát: xây Trung liên (phím 1) là đủ chặn tốt."),
        LEAK(false,"Nhà chính đang bị tấn công!",
            "Mỗi tên lọt qua trừ 1 máu căn cứ và làm nhà chính bốc cháy.",
            "Bạn có thể bấm Khiên căn cứ (phím B, tốn 200 vàng) để chặn đứng 1 lính hoặc 1 phương tiện địch lọt vào."),
        WAVE_2(true,"Đợt 2: Ban đêm, Xe Jeep & Lính tinh nhuệ",
            "Đợt 2 là Ban đêm: tầm bắn giảm 50%! Xây Radar phòng không (phím 4) để khôi phục 100% tầm bắn trong vùng phủ sóng.",
            "Xe Jeep chạy nhanh, Trung liên chỉ gây 32% sát thương. Dùng Cối 82 mm (phím 2) nổ lan (vòng đỏ là vùng mù gần).",
            "Bấm vào tháp đã xây → Nâng cấp (phím U) để tăng sát thương, tầm bắn và máu."),
        DAMAGED(false,"Tháp đang bị hư hại",
            "Thanh máu dưới tháp cạn dần — hết máu tháp sẽ bị phá hủy.",
            "Bấm vào tháp → Sửa để hồi đầy máu bằng vàng."),
        WAVE_3(true,"Đợt 3: Xe tăng & Máy bay xuất hiện!",
            "Xe tăng miễn nhiễm Trung liên và bắn phá trực tiếp tháp. Hãy xây Pháo 105 mm (phím 3) để tiêu diệt.",
            "Máy bay thả bom diện rộng lên tháp — chỉ Radar phòng không (phím 4) mới bắn hạ được.",
            "Rê chuột vào xe tăng để xem tầm bắn của nó.");

        private final boolean holdsClock;
        private final String title;
        private final List<String> lines;

        Tip(boolean holdsClock,String title,String... lines) {
            this.holdsClock=holdsClock;
            this.title=title;
            this.lines=List.of(lines);
        }

        String title() { return title; }
        List<String> lines() { return lines; }
    }

    private final Preferences preferences;
    private final Set<Tip> seen=EnumSet.noneOf(Tip.class);
    private final Deque<Tip> queue=new ArrayDeque<>();
    private Tip active;
    private boolean firstPlayUsed;
    private boolean disabled=true;
    private boolean referenceOpen;

    Tutorial() {
        this(defaultPreferences());
    }

    Tutorial(Preferences preferences) {
        this.preferences=preferences;
    }

    private static Preferences defaultPreferences() {
        try {
            return Preferences.userNodeForPackage(Game.class);
        } catch(RuntimeException ignored) {
            return null;
        }
    }

    /** Activates tutorial ONLY for Difficulty.EASY on the very first playthrough. */
    void startMatch(Difficulty difficulty) {
        seen.clear();
        queue.clear();
        active=null;
        referenceOpen=false;
        if(difficulty==Difficulty.EASY&&!hasStartedFirstPlay()) {
            markFirstPlayStarted();
            disabled=false;
        } else {
            disabled=true;
        }
    }

    private boolean hasStartedFirstPlay() {
        if(firstPlayUsed) return true;
        if(preferences==null) return false;
        try {
            return preferences.getBoolean(FIRST_PLAY_KEY,false);
        } catch(RuntimeException ignored) {
            return false;
        }
    }

    private void markFirstPlayStarted() {
        firstPlayUsed=true;
        if(preferences==null) return;
        try {
            preferences.putBoolean(FIRST_PLAY_KEY,true);
        } catch(RuntimeException ignored) {
            // Keep running cleanly even if Preferences storage is restricted.
        }
    }

    void trigger(Tip tip) {
        if(disabled||!seen.add(tip)) return;
        if(active==null) {
            active=tip;
        } else if(tip.holdsClock&&!active.holdsClock) {
            queue.addFirst(active);
            active=tip;
        } else {
            queue.addLast(tip);
        }
    }

    void complete(Tip tip) {
        seen.add(tip);
        queue.remove(tip);
        if(active==tip) advance();
    }

    void dismiss() {
        if(active!=null) advance();
    }

    void disable() {
        disabled=true;
        queue.clear();
        active=null;
    }

    private void advance() {
        active=queue.pollFirst();
    }

    Tip active() { return active; }
    boolean holdsClock() { return active!=null&&active.holdsClock; }

    boolean isReferenceOpen() { return referenceOpen; }
    void toggleReference() { referenceOpen=!referenceOpen; }
    void closeReference() { referenceOpen=false; }
}
