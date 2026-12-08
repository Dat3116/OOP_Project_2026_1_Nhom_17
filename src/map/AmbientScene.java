package map;

import java.util.List;

record AmbientScene(boolean normal,Flight flight,Restoration restoration,List<Fire> fires) {
    record Flight(double startX,double endX,double altitude,double variation,double width,
                  double duration,double firstDelay,double rest,double opacity) {}
    record Restoration(String resource,int x,int y) {}
    record Fire(double x,double y,double width,double height,double rise,double drift,
                boolean foreground,boolean flash) {}

    private static final double SCALE=GameMap.HEIGHT/941.0;
    private static final double LEFT=(GameMap.WIDTH-1672*SCALE)/2;
    static final AmbientScene EMPTY=new AmbientScene(false,null,null,List.of());
    private static final AmbientScene NORMAL=new AmbientScene(true,
        new Flight(247,1135,20,5,22,20,5,22,.81),null,List.of());
    private static final AmbientScene EASY=new AmbientScene(false,null,
        restoration("easy-wreck",200,608),List.of(
            fire(253,831,25,24,194,82,true,false),
            fire(336,844,29,48,0,0,true,false)));
    private static final AmbientScene HARD=new AmbientScene(false,
        new Flight(70,1220,27,8,17,24,7,29,.73),
        restoration("hard-horizon",0,0),List.of(
            fire(411,81,74,37,118,111,false,false),
            fire(765,81,44,22,77,89,false,false),
            fire(1163,85,78,41,132,109,false,true),
            fire(1477,84,53,28,107,101,false,false),
            fire(367,82,30,11,0,0,false,false),
            fire(1114,85,35,13,0,0,false,false)));
    private static final AmbientScene CUSTOM=new AmbientScene(false,
        new Flight(65,1235,30,9,15,25,8,30,.68),
        restoration("custom-horizon",0,0),List.of(
            fire(291,88,53,31,115,103,false,false),
            fire(508,84,23,17,65,78,false,false),
            fire(991,89,45,35,119,104,false,true),
            fire(1276,89,39,25,102,108,false,false),
            fire(256,86,24,10,0,0,false,false),
            fire(961,89,23,12,0,0,false,false)));

    static AmbientScene forMap(GameMap map) {
        return map==null?EMPTY:switch(map.getId()) {
            case "dien-bien" -> NORMAL;
            case "easy" -> EASY;
            case "hard" -> HARD;
            case "custom" -> CUSTOM;
            default -> EMPTY;
        };
    }

    private static Restoration restoration(String name,int x,int y) {
        return new Restoration("/resources/effects/ambient/"+name+".png",x,y);
    }

    private static Fire fire(int x,int y,int w,int h,int rise,int drift,boolean foreground,boolean flash) {
        return new Fire(LEFT+x*SCALE,y*SCALE,w*SCALE,h*SCALE,rise*SCALE,drift*SCALE,foreground,flash);
    }
}
