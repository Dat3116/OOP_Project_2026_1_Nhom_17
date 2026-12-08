package game;

import entities.TowerType;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Beginner guidance shown while playing: each tip appears once, at the moment its mechanic first matters.
 * Tips already seen are remembered for the rest of the program run, so retrying a level does not repeat them.
 */
final class Tutorial {
    enum Tip {
        WELCOME("Chào chỉ huy!",
            "Chặn địch trước khi chúng đến căn cứ. Mỗi địch lọt qua làm căn cứ mất 1 máu.",
            "Bấm vào bệ trống rồi chọn tháp bằng chuột hoặc phím 1-5.",
            "Đợt 1 có bộ binh và trinh sát. Trung liên bắn nhanh, phù hợp để mở đầu."),
        EASY_WELCOME("Phòng thủ rừng tre",
            "Địch theo một tuyến đường đến căn cứ. Mỗi tên lọt qua làm căn cứ mất 1 máu.",
            "Bấm bệ trống rồi chọn Trung liên (1) hoặc Cối 82 mm (2). Trận đấu diễn ra ban ngày.",
            "Trung liên phù hợp với bộ binh. Dùng cối khi địch đi thành cụm hoặc khi gặp Jeep."),
        LEAK("Địch đã lọt vào căn cứ",
            "Căn cứ hết máu thì trận đấu kết thúc.",
            "Đặt tháp gần đoạn đường dẫn vào căn cứ để chặn địch lọt qua."),
        WAVE_2("Đợt 2: Phòng thủ ban đêm",
            "Dùng Cối 82 mm để đánh Jeep. Vòng đỏ là vùng mù ở cự ly gần.",
            "Ban đêm, hỏa lực mặt đất tự phát hiện địch trong vòng trong. Vòng ngoài là tầm bắn tối đa.",
            "Radar trinh sát (5) đánh dấu tạm thời trong quạt "+TowerType.SCOUT_SCAN_DEGREES+"°. Nâng cấp để giữ dấu lâu hơn. Địch cần được quét lại để gia hạn dấu.",
            "Radar phòng không (4) bắn máy bay với toàn bộ tầm bắn cả ngày lẫn đêm."),
        EASY_WAVE_2("Đợt 2: Chặn xe Jeep",
            "Jeep nhanh và có thể bắn trả. Dùng Cối 82 mm ở đoạn có nhiều địch đi qua.",
            "Bấm vào tháp để nâng cấp, sửa hoặc bán."),
        DAMAGED("Tháp đang bị hư hại",
            "Thanh máu xuất hiện dưới tháp. Tháp hết máu sẽ bị phá hủy.",
            "Chọn tháp rồi bấm Sửa để hồi đầy máu bằng vàng."),
        WAVE_3("Sắp tới: Xe tăng và máy bay",
            "Xe tăng bắn phá công trình và miễn nhiễm Trung liên. Dùng Pháo 105 mm.",
            "Máy bay thả bom vào các vị trí xây tháp. Dùng Radar phòng không để bắn hạ.",
            "Rê chuột lên xe tăng để xem tầm bắn của nó.");

        private final String title;
        private final List<String> lines;

        Tip(String title,String... lines) {
            this.title=title;
            this.lines=List.of(lines);
        }

        String title() { return title; }
        List<String> lines() { return lines; }
    }

    private final Set<Tip> seen=EnumSet.noneOf(Tip.class);
    private final Deque<Tip> queue=new ArrayDeque<>();
    private Tip active;
    private boolean disabled;
    private boolean referenceOpen;
    private Difficulty difficulty=Difficulty.NORMAL;

    void startMatch(Difficulty difficulty) {
        clearOverlay();
        this.difficulty=difficulty;
        trigger(Tip.WELCOME);
    }

    void clearOverlay() {
        queue.clear();
        active=null;
        referenceOpen=false;
    }

    void trigger(Tip tip) {
        if(difficulty==Difficulty.EASY) {
            if(tip==Tip.WELCOME) tip=Tip.EASY_WELCOME;
            if(tip==Tip.WAVE_2) tip=Tip.EASY_WAVE_2;
            if(tip==Tip.WAVE_3) return;
        }
        if(disabled||!seen.add(tip)) return;
        if(active==null) active=tip;
        else queue.addLast(tip);
    }

    /** Marks a tip as done because the player already performed what it explains. */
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
    boolean isOpen() { return active!=null||referenceOpen; }

    boolean isReferenceOpen() { return referenceOpen; }
    void toggleReference() { referenceOpen=!referenceOpen; }
    void closeReference() { referenceOpen=false; }
}
