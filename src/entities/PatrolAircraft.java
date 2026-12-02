package entities;

import java.awt.geom.Point2D;
import java.util.function.Consumer;
import java.util.function.Supplier;
import map.GameMap;

/** A single aircraft keeps its damage across successive passes. */
public final class PatrolAircraft extends Enemy {
    public static final double BOMB_FALL_SECONDS=.93;
    public static final double BOMB_BLAST_RADIUS=64;
    public static final int ALTITUDE=117;
    private static final double BORDER=185, TURN_DELAY=2.4;

    public record BombDrop(double x,double y,double velocity,double releaseTime) {
        public double xAt(double age) { return x+velocity*age; }
        public double heightAt(double age) {
            double progress=age/BOMB_FALL_SECONDS;
            return ALTITUDE*(1-progress*progress);
        }
    }

    private double x,y,distance,delay;
    private double releaseX=Double.NaN;
    private boolean needsPass=true;
    private int direction=1;
    private int passesLeft;

    public PatrolAircraft(double lane,boolean westbound) {
        this(lane,westbound,Modifiers.BASE,Integer.MAX_VALUE);
    }

    public PatrolAircraft(double lane,boolean westbound,Modifiers modifiers,int passes) {
        super(EnemyType.AIRCRAFT,0,0,modifiers);
        passesLeft=passes;
        direction=westbound?-1:1;
        x=westbound?GameMap.WIDTH+BORDER:-BORDER;
        y=lane;
    }

    @Override public double getX() { return x; }
    @Override public double getY() { return y; }
    @Override public double getDistanceTraveled() { return distance; }
    @Override public double getRouteHeading() { return direction==1?0:Math.PI; }
    public boolean hasDeparted() { return passesLeft==0; }

    @Override public void move(double seconds) {
        fly(seconds,0,()->new Point2D.Double(Double.NaN,y),drop->{});
    }

    public void fly(double seconds,double time,Supplier<Point2D.Double> plan,Consumer<BombDrop> drop) {
        if(!Double.isFinite(seconds)||seconds<0) throw new IllegalArgumentException("Invalid time");
        if(isDead()) return;
        while(seconds>0&&!hasDeparted()) {
            if(delay>0) {
                double waited=Math.min(seconds,delay);
                delay-=waited;
                seconds-=waited;
                time+=waited;
                if(delay==0) {
                    direction=-direction;
                    needsPass=true;
                }
                continue;
            }
            double velocity=direction*getSpeed();
            if(needsPass) {
                Point2D.Double target=plan.get();
                y=target.y;
                releaseX=target.x-velocity*BOMB_FALL_SECONDS;
                needsPass=false;
            }
            double exit=direction==1?GameMap.WIDTH+BORDER:-BORDER;
            double remaining=Math.abs(exit-x)/getSpeed();
            double step=Math.min(seconds,remaining);
            double travel=step*getSpeed();
            double releaseAfter=(releaseX-x)/velocity;
            if(releaseAfter>=0&&releaseAfter<=step) {
                drop.accept(new BombDrop(releaseX,y,velocity,time+releaseAfter));
                releaseX=Double.NaN;
            }
            x+=velocity*step;
            distance+=travel;
            seconds-=step;
            time+=step;
            if(step>=remaining) {
                x=exit;
                passesLeft--;
                delay=TURN_DELAY;
            }
        }
    }
}
