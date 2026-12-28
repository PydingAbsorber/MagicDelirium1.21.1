package dev.pyding.delirium.client;

import dev.pyding.delirium.network.Lift;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import static dev.pyding.delirium.MagicDelirium.*;

@EventBusSubscriber(modid=ID,value=Dist.CLIENT)
public final class AirJump {
    private static boolean held;
    private static int pending;

    @SubscribeEvent public static void input(MovementInputUpdateEvent event) {
        Player p=event.getEntity();
        boolean pressed=event.getInput().jumping;
        boolean tap=pressed && !held;
        held=pressed;
        if (p.onGround() || p.tickCount<2 || !p.hasEffect(SECOND_WIND) || p.hasEffect(SLEEP)
                || p.isPassenger() || p.isInWaterOrBubble() || p.isInLava() || p.getAbilities().flying) {
            pending=0;
        } else if (pending>0) {
            if (tap || --pending==0) {
                PacketDistributor.sendToServer(new Lift(tap));
                pending=0;
            }
        } else if (tap) pending=4;
    }
}
