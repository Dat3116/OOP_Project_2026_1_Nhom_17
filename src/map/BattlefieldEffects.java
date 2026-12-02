package map;

import audio.GameAudio.Cue;
import game.Game;
import game.GameModule;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;

/** Cosmetic cues derived from published map state at the end of an active tick. */
public final class BattlefieldEffects implements GameModule {
    private static final double DUST_SECONDS=0.75;
    private static final BufferedImage DUST=makeDust();
    private final Game game;
    private SlotView[] slots=new SlotView[0];

    public BattlefieldEffects(Game game) {
        this.game=game;
    }

    @Override public void onMapStarted(GameMap map) {
        slots=map.getTowerSlots().stream()
            .map(slot->new SlotView(slot,game.getMapRenderer().getPaintedCenter(slot)))
            .toArray(SlotView[]::new);
    }

    @Override public void onSessionEnded() {
        slots=new SlotView[0];
    }

    @Override public void update(double seconds) {
        if(game.isDebug()) {
            for(SlotView view:slots) {
                view.occupied=view.slot.isOccupied();
                view.dustAge=DUST_SECONDS;
            }
        } else {
            boolean startedConstruction=false;
            for(SlotView view:slots) {
                boolean occupied=view.slot.isOccupied();
                if(occupied&&!view.occupied) {
                    view.dustAge=0;
                    startedConstruction=true;
                }
                view.occupied=occupied;
                view.dustAge+=seconds;
            }
            if(startedConstruction) game.getAudioSettings().getPlayback().play(Cue.BUILD);
        }
    }

    @Override public void renderWorld(Graphics2D graphics) {
        if(game.isDebug()) return;
        for(SlotView view:slots) {
            if(view.dustAge>=DUST_SECONDS) continue;
            double t=view.dustAge/DUST_SECONDS;
            for(int i=0;i<5;i++) {
                int spread=(int)((10+22*t)*(i-2)/2);
                int size=(int)(10+14*t+(i%2)*5);
                int y=view.y+5-(int)((9+i*2)*t);
                graphics.setComposite(AlphaComposite.SrcOver.derive((float)(0.68*(1-t))));
                graphics.drawImage(DUST,view.x+spread-size/2,y-size/2,size,size,null);
            }
        }
    }

    private static BufferedImage makeDust() {
        BufferedImage image=new BufferedImage(48,48,BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g=image.createGraphics();
        float[] stops={0,.48f,1};
        for(int i=0;i<4;i++) {
            g.setPaint(new RadialGradientPaint(15+i*6,25-i%2*4,10+i%3*2,stops,
                new Color[]{new Color(219,193,143,125),new Color(168,135,87,85),new Color(136,102,66,0)}));
            g.fillRect(0,0,48,48);
        }
        g.dispose();
        return image;
    }

    private static final class SlotView {
        private final TowerSlot slot;
        private final int x,y;
        private boolean occupied;
        private double dustAge=DUST_SECONDS;

        private SlotView(TowerSlot slot,Point2D point) {
            this.slot=slot;
            x=(int)Math.round(point.getX());
            y=(int)Math.round(point.getY());
            occupied=slot.isOccupied();
        }
    }
}
