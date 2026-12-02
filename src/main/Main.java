package main;

import javax.swing.SwingUtilities;
import game.CombatModule;
import game.Game;
import map.BattlefieldEffects;
import map.MapManager;

public final class Main {
    private Main() {}
    public static void main(String[] args) {
        SwingUtilities.invokeLater(()->{
            Game game=new Game(new MapManager());
            game.addModule(new CombatModule(game));
            game.addModule(new BattlefieldEffects(game));
            game.showWindow();
        });
    }
}
