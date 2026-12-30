package dev.pyding.delirium.effect;

import java.util.Map;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.LogicalSide;

/** Minecraft 1.20.1 does not tell the server how fast a player walks, so the steps between ticks are measured here. */
public final class Motion {
    private record Step(Vec3 at,Vec3 moved) {}
    private static final Map<Player,Step> STEPS=new com.google.common.collect.MapMaker().weakKeys().makeMap();
    /** Anything longer in one tick is a teleport. */
    private static final double JUMP=100;
    private Motion() {}

    public static void register(IEventBus bus) { bus.addListener(EventPriority.HIGHEST,Motion::tick); }

    private static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase!=TickEvent.Phase.START || event.side!=LogicalSide.SERVER) return;
        var p=event.player;
        var old=STEPS.get(p);
        var moved=old==null?Vec3.ZERO:p.position().subtract(old.at);
        STEPS.put(p,new Step(p.position(),moved.lengthSqr()>JUMP?Vec3.ZERO:moved));
    }

    public static Vec3 of(Player p) {
        if (p.level().isClientSide) return p.getDeltaMovement();
        var step=STEPS.get(p);
        return step==null?Vec3.ZERO:step.moved;
    }
}
