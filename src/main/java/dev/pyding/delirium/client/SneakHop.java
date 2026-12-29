package dev.pyding.delirium.client;

import dev.pyding.delirium.item.Hat;
import dev.pyding.delirium.mushroom.Kind;
import dev.pyding.delirium.network.Dash;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import static dev.pyding.delirium.MagicDelirium.*;

/** Jump pressed while sneaking. While the hat rests, the jump stays an ordinary one. */
@EventBusSubscriber(modid=ID,value=Dist.CLIENT)
public final class SneakHop {
    private static boolean held, swallowed;

    @SubscribeEvent public static void input(MovementInputUpdateEvent event) {
        var p=event.getEntity();
        var in=event.getInput();
        boolean tap=in.jumping && !held;
        held=in.jumping;
        if (!held) swallowed=false;
        if (tap && in.shiftKeyDown && Hat.worn(p)==Kind.HICCUP && !p.getCooldowns().isOnCooldown(HAT.get()) && !p.isPassenger()
            && !p.getAbilities().flying && !p.isFallFlying() && !p.isInWaterOrBubble() && !p.isInLava()) {
            swallowed=true;
            PacketDistributor.sendToServer(new Dash());
        }
        // Without this the held key would turn into a jump on the next tick.
        if (swallowed) in.jumping=false;
    }
}
