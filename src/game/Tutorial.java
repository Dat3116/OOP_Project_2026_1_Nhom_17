package game;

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
            "Bấm vào bệ trống rồi chọn tháp bằng chuột hoặc phím 1–4.",
            "Đợt 1 có bộ binh và trinh sát. Trung liên bắn nhanh, phù hợp để mở đầu."),
        LEAK("Địch đã lọt vào căn cứ",
            "Căn cứ hết máu thì trận đấu kết thúc.",
            "Đặt tháp ở đoạn đường chung để kiểm soát cả hai luồng địch."),
        WAVE_2("Sắp tới: Xe Jeep và lính tinh nhuệ",
            "Trung liên gây ít sát thương lên Jeep. Cối 82 mm nổ lan và ưu tiên Jeep.",
            "Vòng đỏ là vùng mù của cối: địch quá gần sẽ không bị bắn.",
            "Chọn tháp rồi bấm Nâng cấp hoặc phím U để tăng sức mạnh."),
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

    void startMatch() {
        clearOverlay();
        trigger(Tip.WELCOME);
    }

    void clearOverlay() {
        queue.clear();
        active=null;
        referenceOpen=false;
    }

    void trigger(Tip tip) {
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
