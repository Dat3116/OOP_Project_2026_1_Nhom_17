package map;

import java.awt.image.BufferedImage;
import java.util.HashSet;
import java.util.Set;

public final class DistantFlameCheck {
    public static void main(String[] args) {
        BufferedImage first=DistantFlame.frame(.025,0);
        Set<BufferedImage> frames=new HashSet<>();
        Set<Integer> tipRows=new HashSet<>();
        for(int i=0;i<20;i++) {
            BufferedImage frame=DistantFlame.frame((i+.5)/20.0,0);
            assert frame.getWidth()==first.getWidth()&&frame.getHeight()==first.getHeight();
            assert frames.add(frame);
            tipRows.add(firstLitRow(frame));
            for(int y=DistantFlame.PIVOT_Y-4;y<frame.getHeight();y++)
                for(int x=0;x<frame.getWidth();x++)
                    assert frame.getRGB(x,y)==first.getRGB(x,y):"Flame base shifted at frame "+i;
        }
        assert tipRows.size()>=4:"Flame should visibly grow and recede";
        assert DistantFlame.frame(1.025,0)==first;
        assert DistantFlame.frame(.025,1)!=first;
        assert (first.getRGB(DistantFlame.PIVOT_X,DistantFlame.PIVOT_Y-3)>>>24)>50;
        for(int i=0;i<20;i++) {
            BufferedImage a=DistantFlame.frame((i+.5)/20.0,0);
            BufferedImage b=DistantFlame.frame((i+1.5)/20.0,0);
            assert silhouetteDifference(a,b)<.035:"Abrupt animation step at frame "+i;
        }
        System.out.println("Distant flame: 20 cached frames, stationary burning core, moving tips and continuous loop passed.");
    }

    private static int firstLitRow(BufferedImage frame) {
        for(int y=0;y<frame.getHeight();y++) for(int x=0;x<frame.getWidth();x++)
            if((frame.getRGB(x,y)>>>24)>45) return y;
        return frame.getHeight();
    }

    private static double silhouetteDifference(BufferedImage a,BufferedImage b) {
        int difference=0;
        for(int y=0;y<a.getHeight();y++) for(int x=0;x<a.getWidth();x++)
            difference+=Math.abs((a.getRGB(x,y)>>>24)-(b.getRGB(x,y)>>>24));
        return difference/(255.0*a.getWidth()*a.getHeight());
    }
}
