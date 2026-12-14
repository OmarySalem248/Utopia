package game.engine.event;

import game.engine.engineering.EngineeringRequest;


import game.engine.event.events.BuildingCompleteEvent;
import game.engine.event.events.ColonistCastRayEvent;
import game.engine.event.events.ColonistMoveEvent;
import game.engine.event.events.EnviroDamageEvent;
import game.engine.event.events.MineDamageEvent;
import game.engine.event.events.MineObserveEvent;
import game.engine.event.events.OrderPlacedEvent;
import game.engine.event.events.ResourceProducedEvent;
import game.engine.event.events.SaleEvent;
import game.engine.event.events.TileGetNeighboursEvent;
import game.engine.event.events.UtopianReady;
import game.engine.colonist.ColonistAvatar;
import game.engine.Colony;
import game.engine.Game;

public class EventManager {
    private final Game game;
    private final GameEventBus eventBus;

    public EventManager(Game game, GameEventBus eventBus) {
        this.game     = game;
        this.eventBus = eventBus;
        subscribeAll();
    }

    private void subscribeAll() {
        eventBus.subscribe(GameEventType.RESOURCE_PRODUCED, event -> {
            ResourceProducedEvent rpe = (ResourceProducedEvent) event.data();
            game.getColony().getResources().add(rpe.produced());
        });
        eventBus.subscribe(GameEventType.SCHEDULE_TICKABLE, event -> {
            ScheduleRequest req = (ScheduleRequest) event.data();
            game.getClock().schedule(req.target(), req.delay());
        });
        eventBus.subscribe(GameEventType.COLONIST_MOVE, event -> {
            ColonistMoveEvent mov = (ColonistMoveEvent) event.data();
            game.getMap().moveAvatar( mov.avatar(),mov.to());
        });
        eventBus.subscribe(GameEventType.COLONIST_CASTRAY, event -> {
            ColonistCastRayEvent ray = (ColonistCastRayEvent) event.data();
            game.getMap().colonistCastRay( ray.visible() , ray.origin(), ray.dx(),ray.dy(),ray.memoryMap());
        });
        eventBus.subscribe(GameEventType.TILE_NEIGHBOURS, event -> {
            TileGetNeighboursEvent tilen= (TileGetNeighboursEvent) event.data();
            game.getMap().popNeighbours(tilen.origin(), tilen.neighbours());
        });
        eventBus.subscribe(GameEventType.BUILDING_COMPLETE, event -> {
            BuildingCompleteEvent done = (BuildingCompleteEvent) event.data();
            game.getColony().completeProject(done.project(), game.getMap());
        });
        eventBus.subscribe(GameEventType.ENVIRO_DAMAGE, event -> {
            EnviroDamageEvent hit = (EnviroDamageEvent) event.data();
            game.getMap().damageEnviro(hit);
            // Felled: the regrowth stage turns back into a tree after its tree class's growth time
            if (hit.result().sapling != null) {
                game.getClock().schedule(hit.result().sapling, hit.result().sapling.getGrowthTicks());
            }
        });
        eventBus.subscribe(GameEventType.MINE_DAMAGE, event -> {
            MineDamageEvent hit = (MineDamageEvent) event.data();
            if (game.getMap().getMineMap() != null) game.getMap().getMineMap().damage(hit);
            else hit.result().gone = true;
        });
        eventBus.subscribe(GameEventType.MINE_OBSERVE, event -> {
            MineObserveEvent look = (MineObserveEvent) event.data();
            if (game.getMap().getMineMap() != null) game.getMap().getMineMap().observe(look.at(), look.memory());
        });
        eventBus.subscribe(GameEventType.ORDER_PLACED, event -> {
            OrderPlacedEvent placed = (OrderPlacedEvent) event.data();
            placed.order().getRestaurant().placeOrder(placed.order());
        });
        eventBus.subscribe(GameEventType.SALE, event -> {
            SaleEvent sale = (SaleEvent) event.data();
            game.getColony().getTreasury().applySale(sale.total(), sale.split(), sale.seller(), sale.what());
        });
        eventBus.subscribe(GameEventType.UTOPIAN_READY, event -> {
            UtopianReady ready = (UtopianReady) event.data();
            if (game.spawnUtopian(ready)) ready.tube().clear(); // else the tube holds them and asks again
        });
        eventBus.subscribe(GameEventType.ENGINEERING_REQUEST, event ->
                game.getColony().getEngineeringQueue().submit((EngineeringRequest) event.data()));
    }
}