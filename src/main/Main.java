package main;

import javax.swing.SwingUtilities;
import game.Game;
import map.MapManager;

public final class Main {
    private Main() {}
    public static void main(String[] args) {
        SwingUtilities.invokeLater(()->new Game(new MapManager()).showWindow());
    }
}
