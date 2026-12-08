package input;

import java.awt.event.ActionEvent;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.event.MouseMotionListener;
import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.KeyStroke;
import game.Game;
import game.GamePanel;

public final class InputHandler implements MouseListener,MouseMotionListener {
    private final Game game;
    private final GamePanel panel;
    public InputHandler(Game game,GamePanel panel) {
        this.game=game;
        this.panel=panel;
        panel.addMouseListener(this);
        panel.addMouseMotionListener(this);
        bindKey(KeyEvent.VK_ESCAPE);
        bindKey(KeyEvent.VK_F3);
        bindKey(KeyEvent.VK_LEFT);
        bindKey(KeyEvent.VK_RIGHT);
        bindKey(KeyEvent.VK_UP);
        bindKey(KeyEvent.VK_DOWN);
        bindKey(KeyEvent.VK_HOME);
        bindKey(KeyEvent.VK_END);
        bindKey(KeyEvent.VK_E);
        bindKey(KeyEvent.VK_U);
        bindKey(KeyEvent.VK_X);
        bindKey(KeyEvent.VK_H);
        bindKey(KeyEvent.VK_R);
        bindKey(KeyEvent.VK_ENTER);
        bindKey(KeyEvent.VK_SPACE);
        bindKey(KeyEvent.VK_1);
        bindKey(KeyEvent.VK_2);
        bindKey(KeyEvent.VK_3);
        bindKey(KeyEvent.VK_4);
        bindKey(KeyEvent.VK_5);
        panel.addComponentListener(new ComponentAdapter() {
            @Override public void componentResized(ComponentEvent event) { game.movePointer(null); }
        });
    }
    public void bindKey(int keyCode) {
        String name="key-"+keyCode;
        panel.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(keyCode,0,true),name);
        panel.getActionMap().put(name,new AbstractAction() {
            @Override public void actionPerformed(ActionEvent event) { game.keyPressed(keyCode);panel.uiInputChanged(); }
        });
    }
    @Override public void mousePressed(MouseEvent event) {
        game.click(panel.getViewport().toGame(event.getX(),event.getY()),event.getButton());
        panel.uiInputChanged();
    }
    @Override public void mouseMoved(MouseEvent event) {
        game.movePointer(panel.getViewport().toGame(event.getX(),event.getY()));
        panel.uiInputChanged();
    }
    @Override public void mouseDragged(MouseEvent event) { mouseMoved(event); }
    @Override public void mouseExited(MouseEvent event) { game.movePointer(null);panel.uiInputChanged(); }
    @Override public void mouseEntered(MouseEvent event) { mouseMoved(event); }
    @Override public void mouseReleased(MouseEvent event) {
        game.releasePointer(panel.getViewport().toGame(event.getX(),event.getY()),event.getButton());
        panel.uiInputChanged();
    }
    @Override public void mouseClicked(MouseEvent event) {}
}
