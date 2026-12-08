package game;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.Map;
import javax.swing.SwingUtilities;
import map.AmbientEffects;
import map.GameMap;
import map.MapManager;

public final class AmbientPresentationCheck {
    private static final Map<Difficulty,Rectangle> FIRE_REGIONS=Map.of(
        Difficulty.EASY,new Rectangle(163,480,128,171),
        Difficulty.HARD,new Rectangle(219,10,947,68),
        Difficulty.CUSTOM,new Rectangle(167,10,860,70));

    public static void main(String[] args) throws Exception {
        SwingUtilities.invokeAndWait(AmbientPresentationCheck::verifyPresentation);
        System.out.println("Ambient: map-specific animation, pause, restart, effect switch and gameplay isolation passed.");
    }

    private static void verifyPresentation() {
        Game game=new Game(new MapManager(),new RecordStore(null));
        game.getTutorial().disable();
        game.addModule(new CombatModule(game));
        for(Difficulty mode:Difficulty.values()) {
            game.startGame(mode);
            BufferedImage initial=scene(game);
            game.updatePresentation(1.27);
            BufferedImage moved=scene(game);
            Rectangle fire=FIRE_REGIONS.getOrDefault(mode,new Rectangle(245,4,200,120));
            if(AmbientEffects.ENABLE_AMBIENT_EFFECTS)
                assert changed(initial,moved,fire)>100:mode+" ambient failed to animate";
            else assert changed(initial,moved,fire)==0;
            assert changed(initial,moved,new Rectangle(540,330,180,120))==0;
            assert game.getEnemyCount()==0;

            game.pause();
            game.updatePresentation(2);
            assert changed(moved,scene(game),fire)==0:mode+" pause advanced ambient";
            game.resume();
            game.updatePresentation(.37);
            assert game.getEnemyCount()==0;

            game.startGame(mode);
            assert changed(initial,scene(game),fire)==0:mode+" replay inherited ambient state";
        }
        game.startGame(Difficulty.HARD);
        BufferedImage before=scene(game);
        game.setAmbientNight(.9);
        int changed=changed(before,scene(game),FIRE_REGIONS.get(Difficulty.HARD));
        assert (changed>0)==AmbientEffects.ENABLE_AMBIENT_EFFECTS;
    }

    private static BufferedImage scene(Game game) {
        BufferedImage image=new BufferedImage(GameMap.WIDTH,GameMap.HEIGHT,BufferedImage.TYPE_INT_ARGB);
        var g=image.createGraphics();
        try { game.renderScene(g); }
        finally { g.dispose(); }
        return image;
    }

    private static int changed(BufferedImage a,BufferedImage b,Rectangle bounds) {
        int changed=0;
        for(int y=bounds.y;y<bounds.y+bounds.height;y++)
            for(int x=bounds.x;x<bounds.x+bounds.width;x++) if(a.getRGB(x,y)!=b.getRGB(x,y)) changed++;
        return changed;
    }
}
