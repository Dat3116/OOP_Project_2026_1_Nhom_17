package ui;

import java.awt.*;
import java.awt.geom.Path2D;

enum UiIcon {
    PLAY,SETTINGS,POWER,BACK,MENU,CLOSE,MUSIC,SOUND,MUTE,HOME,GROUP,ENEMY,MACHINE_GUN,ARTILLERY,
    MEDAL,FLAG,BULLET,CROSSHAIR,SHIELD,UPGRADE,WRENCH,SELL,TREASURE;

    void draw(Graphics2D graphics,double x,double y,double size,Color color) {
        Graphics2D g=(Graphics2D)graphics.create();
        g.translate(x,y);
        g.scale(size/24,size/24);
        g.setColor(color);
        g.setStroke(new BasicStroke(2.5f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        switch(this) {
            case BULLET -> { g.rotate(Math.PI/4); g.fillRoundRect(-3,-10,6,21,5,5); }
            case CROSSHAIR -> {
                g.drawOval(-8,-8,16,16);g.fillOval(-2,-2,4,4);
                g.drawLine(-11,0,-6,0);g.drawLine(6,0,11,0);
                g.drawLine(0,-11,0,-6);g.drawLine(0,6,0,11);
            }
            case SHIELD -> {
                g.fillPolygon(new int[]{-9,0,9,7,0,-7},new int[]{-7,-10,-7,5,10,5},6);
                g.setColor(new Color(115,82,43));g.drawLine(0,-6,0,5);
            }
            case UPGRADE -> {
                for(int offset:new int[]{-5,2}) {
                    g.fillPolygon(new int[]{-9,0,9,9,0,-9},
                        new int[]{offset+4,offset-4,offset+4,offset+8,offset,offset+8},6);
                }
            }
            case WRENCH -> {
                g.setStroke(new BasicStroke(5,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
                g.drawLine(-7,8,4,-3);g.drawArc(-2,-10,13,13,115,246);
            }
            case SELL -> {
                g.setFont(new Font(Font.SANS_SERIF,Font.BOLD,23));g.drawString("$",-7,8);
            }
            case PLAY -> {
                Path2D.Double triangle=new Path2D.Double();
                triangle.moveTo(-5,-8);triangle.lineTo(8,0);triangle.lineTo(-5,8);triangle.closePath();
                g.fill(triangle);
            }
            case BACK -> {
                g.fillPolygon(new int[]{-10,0,0,10,10,0,0},new int[]{0,-9,-4,-4,4,4,9},7);
            }
            case CLOSE -> { g.drawLine(-6,-6,6,6);g.drawLine(-6,6,6,-6); }
            case MENU -> {
                g.drawLine(-8,-6,8,-6);g.drawLine(-8,0,8,0);g.drawLine(-8,6,8,6);
            }
            case POWER -> {
                g.drawArc(-8,-8,16,16,135,270);g.drawLine(0,-11,0,-1);
            }
            case SETTINGS -> {
                g.fillOval(-8,-8,16,16);g.setStroke(new BasicStroke(4));
                for(int i=0;i<8;i++) {
                    double angle=i*Math.PI/4;
                    g.drawLine((int)(Math.cos(angle)*7),(int)(Math.sin(angle)*7),
                        (int)(Math.cos(angle)*11),(int)(Math.sin(angle)*11));
                }
                g.setColor(new Color(42,54,18));g.fillOval(-4,-4,8,8);
            }
            case MUSIC -> {
                g.drawLine(-3,5,-3,-8);g.drawLine(-3,-8,8,-10);g.drawLine(8,-10,8,2);
                g.fillOval(-9,3,7,5);g.fillOval(2,0,7,5);
            }
            case SOUND,MUTE -> {
                g.fillPolygon(new int[]{-9,-5,1,1,-5,-9},new int[]{-3,-3,-8,8,3,3},6);
                if(this==MUTE) {
                    g.drawLine(5,-4,11,4);g.drawLine(11,-4,5,4);
                } else {
                    g.drawArc(-3,-6,13,12,-65,130);g.drawArc(-3,-10,20,20,-55,110);
                }
            }
            case MEDAL -> {
                g.fillPolygon(new int[]{-7,-2,2,-2,-8},new int[]{4,2,11,9,11},5);
                g.fillPolygon(new int[]{7,2,-2,2,8},new int[]{4,2,11,9,11},5);
                g.fillOval(-8,-11,16,16);
                g.setColor(UiPaint.TEXT);
                g.drawOval(-5,-8,10,10);
                g.drawLine(-3,-3,-1,-1);g.drawLine(-1,-1,3,-5);
            }
            case FLAG -> {
                g.drawLine(-7,-10,-7,10);
                g.fillPolygon(new int[]{-7,8,5,9,-7},new int[]{-9,-9,-4,1,1},5);
                g.drawLine(-10,10,3,10);
            }
            case HOME -> {
                g.fillPolygon(new int[]{-11,0,11},new int[]{0,-10,0},3);g.fillRect(-7,-1,14,11);
                g.setColor(new Color(42,54,18));g.fillRect(-2,3,5,8);
            }
            case ENEMY -> {
                g.fillOval(-8,-10,16,16);g.fillRect(-5,1,10,8);
                g.setColor(new Color(39,45,16));g.fillOval(-5,-5,4,4);g.fillOval(1,-5,4,4);
                g.setStroke(new BasicStroke(1));g.drawLine(-2,6,-2,10);g.drawLine(2,6,2,10);
            }
            case GROUP -> {
                g.drawOval(-3,-9,6,6);g.drawArc(-7,-1,14,14,0,180);
                g.drawArc(-12,-7,6,6,90,230);g.drawArc(-14,1,10,10,35,120);
            }
            case MACHINE_GUN -> {
                g.setColor(new Color(140,158,142));g.fillRoundRect(-8,-3,13,6,3,3);
                g.setColor(color);g.drawLine(-9,-4,8,-4);g.drawLine(3,-1,11,-1);
                g.drawLine(-1,3,-7,10);g.drawLine(-1,3,6,10);
                g.drawLine(-5,-4,-5,-7);
            }
            case ARTILLERY -> {
                g.setColor(new Color(137,160,146));
                g.setStroke(new BasicStroke(5,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
                g.drawLine(-5,0,9,-7);
                g.setColor(color);g.setStroke(new BasicStroke(1.8f));
                g.drawOval(-10,0,9,9);g.drawLine(-2,4,9,8);g.drawLine(-4,0,9,-7);
            }
            case TREASURE -> {
                // Crisp treasure chest icon
                g.fillRoundRect(-10,-3,20,13,3,3);
                g.fillArc(-10,-10,20,14,0,180);
                g.setColor(new Color(48,30,12));
                g.setStroke(new BasicStroke(1.6f));
                g.drawLine(-10,-3,10,-3);
                g.setColor(new Color(255,222,94));
                g.fillRoundRect(-3,-5,6,6,2,2);
            }
        }
        g.dispose();
    }
}
