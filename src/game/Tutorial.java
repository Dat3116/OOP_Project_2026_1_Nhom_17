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
        WELCOME(true,"Chào chỉ huy!",
            "Địch sẽ đi theo con đường vào căn cứ. Mỗi tên lọt qua trừ 1 máu căn cứ.",
            "Bấm chuột trái vào một bệ trống để chọn tháp (hoặc phím 1–5).",
            "Đợt 1 chỉ có bộ binh: Trung liên, hoặc Trại lính ở các bệ sát chiến hào, là đủ."),
        BARRACKS(false,"Trại lính đã sẵn sàng",
            "Bấm vào Trại lính → Điều quân, rồi chọn một đoạn chiến hào trên bản đồ.",
            "Lính nấp trong hào chịu ít sát thương hơn. Rút quân về trại để hồi máu.",
            "Lính hy sinh sẽ được bổ sung dần theo thời gian."),
        LEAK(false,"Địch đã lọt vào căn cứ",
            "Mỗi tên lọt qua trừ 1 máu căn cứ — hết máu là thua.",
            "Đặt thêm tháp ở đoạn đường chung, nơi hai nhánh đường gặp nhau, để bắn được cả hai luồng địch."),
        WAVE_2(true,"Sắp tới: Xe Jeep và lính tinh nhuệ",
            "Trại lính không làm gì được Jeep, Trung liên chỉ gây 32% sát thương lên Jeep.",
            "Cối 82 mm nổ lan và ưu tiên bắn Jeep. Vòng đỏ là vùng mù: địch quá gần cối sẽ không bị bắn.",
            "Bấm vào tháp đã xây → Nâng cấp (phím U) để tăng sát thương, tầm bắn và máu."),
        DAMAGED(false,"Tháp đang bị hư hại",
            "Thanh vàng dưới tháp là máu. Tháp hết máu sẽ bị phá hủy.",
            "Bấm vào tháp → Sửa để hồi đầy máu (tốn vàng)."),
        WAVE_3(true,"Sắp tới: Xe tăng và máy bay!",
            "Xe tăng miễn nhiễm Trại lính và Trung liên, lại bắn phá tháp. Hãy xây Pháo 105 mm.",
            "Máy bay thả bom vào cả tháp lẫn lính trong hào. Chỉ Cao xạ 37 mm bắn hạ được.",
            "Rê chuột lên xe tăng để xem tầm bắn của nó.");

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

    private final Set<Tip> seen=EnumSet.noneOf(Tip.class);
    private final Deque<Tip> queue=new ArrayDeque<>();
    private Tip active;
    private boolean disabled;
    private boolean referenceOpen;

    void startMatch() {
        seen.clear();
        queue.clear();
        active=null;
        disabled=false;
        referenceOpen=false;
    }

    /** Queues a tip the first time its trigger happens. Tips that hold the wave clock jump the queue. */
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
    boolean holdsClock() { return active!=null&&active.holdsClock; }

    boolean isReferenceOpen() { return referenceOpen; }
    void toggleReference() { referenceOpen=!referenceOpen; }
    void closeReference() { referenceOpen=false; }
}
