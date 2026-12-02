package unit;

import java.util.ArrayList;
import java.util.List;
import map.DefenseSlot;
import map.GameMap;
import map.TowerSlot;
import map.Trench;
import map.TrenchEntryPoint;

public final class SquadController {
    public static final int DEFAULT_SIZE=4;
    public record Destination(Trench trench,TrenchEntryPoint entry) {}
    private record Order(String id,TowerSlot source,Squad squad,Destination destination,int size) {}
    private final List<Order> waiting=new ArrayList<>();
    private double departureDelay=1.25;
    private final GameMap map;
    private final List<Squad> squads=new ArrayList<>();

    public SquadController(GameMap map) { this.map=map; }

    public void setDepartureDelay(double seconds) {
        if(!Double.isFinite(seconds)||seconds<0) throw new IllegalArgumentException("Invalid departure delay");
        departureDelay=seconds;
    }

    public boolean hasPendingOrder(TowerSlot source) {
        return waiting.stream().anyMatch(order->order.source()==source);
    }

    public List<Destination> availableDestinations(TowerSlot source,int size) {
        return deploymentChoices(source,size,false);
    }

    public List<Destination> deploymentChoices(TowerSlot source,int size,boolean includeDeparting) {
        List<Destination> result=new ArrayList<>();
        if(size<3||size>5||source==null||source.isOccupied()||!source.canBuildBarracks()||!map.getTowerSlots().contains(source))
            return List.of();
        if(squads.stream().anyMatch(squad->squad.getSourceId().equals(source.getId()))) return List.of();
        for(Trench trench:map.getTrenches()) {
            for(TrenchEntryPoint entry:trench.getEntries()) {
                if(canSelect(new Destination(trench,entry),includeDeparting)&&entry.sourceId().equals(source.getId())&&entry.defenseSlots(size).size()==size)
                    result.add(new Destination(trench,entry));
            }
        }
        return List.copyOf(result);
    }

    public Squad deploy(String id,TowerSlot source,Destination destination,int size) {
        if(id==null||id.isBlank()||squads.stream().anyMatch(squad->squad.getId().equals(id))
            ||!availableDestinations(source,size).contains(destination)) return null;
        if(!destination.trench().reserve(destination.entry().id(),id)) return null;
        Squad squad=new Squad(id,destination.trench(),destination.entry(),destination.entry().defenseSlots(size));
        squads.add(squad);
        return squad;
    }

    public Squad squadAt(TowerSlot source) {
        if(source==null||!map.getTowerSlots().contains(source)) return null;
        for(Squad squad:squads)
            if(squad.ownsSection()&&squad.getSourceId().equals(source.getId())) return squad;
        return null;
    }

    /** Barracks owns the section reservation and assigns the individual firing position. */
    public Squad deployIndividual(String id,Destination destination,DefenseSlot position) {
        Squad squad=new Squad(id,destination.trench(),destination.entry(),List.of(position),false);
        squads.add(squad);
        return squad;
    }

    public void relocateIndividual(Squad squad,Destination destination,DefenseSlot position) {
        squad.relocate(destination.entry(),List.of(position));
    }

    public void removeIndividual(Squad squad) {
        if(!squad.ownsSection()) squads.remove(squad);
    }

    public List<Destination> relocationDestinations(Squad squad) {
        return relocationChoices(squad,false);
    }

    public List<Destination> relocationChoices(Squad squad,boolean includeDeparting) {
        if(squad==null||!squads.contains(squad)||!squad.canRelocate()) return List.of();
        Trench trench=squad.getTrench();
        List<Destination> result=new ArrayList<>();
        for(TrenchEntryPoint entry:trench.getEntries())
            if(entry.sourceId().equals(squad.getSourceId())&&!entry.id().equals(squad.getEntry().id())
                &&canSelect(new Destination(trench,entry),includeDeparting)
                &&trench.connectionBetween(squad.getEntry(),entry)!=null
                &&entry.defenseSlots(squad.getSlots().size()).size()==squad.getSlots().size())
                result.add(new Destination(trench,entry));
        return List.copyOf(result);
    }

    public boolean relocate(Squad squad,Destination destination) {
        if(destination==null||!relocationDestinations(squad).contains(destination)) return false;
        if(!destination.trench().reserve(destination.entry().id(),squad.getId())) return false;
        squad.relocate(destination.entry());
        squad.releaseDepartureAfter(0,departureDelay);
        return true;
    }

    private boolean sameSection(Destination a,Destination b) {
        return a.trench()==b.trench()&&a.entry().id().equals(b.entry().id());
    }

    private boolean canSelect(Destination destination,boolean includeDeparting) {
        if(waiting.stream().anyMatch(order->sameSection(order.destination(),destination))) return false;
        if(destination.trench().getState(destination.entry().id())==Trench.State.AVAILABLE) return true;
        return includeDeparting&&squads.stream().anyMatch(squad->squad.ownsSection()&&squad.getTrench()==destination.trench()
            &&squad.isLeaving(destination.entry()));
    }

    public boolean order(String id,TowerSlot source,Destination destination,int size) {
        if(destination==null||hasPendingOrder(source)) return false;
        Squad squad=squadAt(source);
        if(squad==null&&(id==null||id.isBlank()||squads.stream().anyMatch(team->team.getId().equals(id))
            ||waiting.stream().anyMatch(queued->id.equals(queued.id())))) return false;
        var choices=squad==null?deploymentChoices(source,size,true):relocationChoices(squad,true);
        if(!choices.contains(destination)) return false;
        Order order=new Order(id,source,squad,destination,size);
        if(destination.trench().getState(destination.entry().id())==Trench.State.AVAILABLE)
            return execute(order);
        waiting.add(order);
        return true;
    }

    private boolean execute(Order order) {
        return order.squad()==null?deploy(order.id(),order.source(),order.destination(),order.size())!=null
            :relocate(order.squad(),order.destination());
    }

    public boolean cancelOrder(TowerSlot source) {
        return waiting.removeIf(order->order.source()==source);
    }

    public List<Squad> getSquads() { return List.copyOf(squads); }
    public void update(double seconds) {
        for(Squad squad:squads) {
            squad.update(seconds);
            squad.releaseDepartureAfter(seconds,departureDelay);
        }
        squads.removeIf(squad->{
            if(!squad.hasReturned()) return false;
            squad.getTrench().releaseAll(squad.getId());
            return true;
        });
        for(int i=0;i<waiting.size();) {
            Order order=waiting.get(i);
            Destination target=order.destination();
            if(target.trench().getState(target.entry().id())!=Trench.State.AVAILABLE) { i++; continue; }
            waiting.remove(i);
            execute(order);
        }
    }

    public boolean recall(String id) {
        for(Squad squad:squads) {
            if(!squad.getId().equals(id)||squad.isReturning()) continue;
            waiting.removeIf(order->order.squad()==squad);
            squad.requestRecall();
            squad.releaseDepartureAfter(0,departureDelay);
            return true;
        }
        return false;
    }

    public void clear() {
        waiting.clear();
        for(Squad squad:squads) squad.getTrench().releaseAll(squad.getId());
        squads.clear();
    }
}
