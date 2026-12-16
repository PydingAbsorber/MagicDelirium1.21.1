package dev.pyding.delirium.network;

import dev.pyding.delirium.MagicDelirium;
import dev.pyding.delirium.brewing.Elixir;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public record Lift() implements CustomPacketPayload {
    public static final Lift REQUEST = new Lift();
    private static final Type<Lift> TYPE = new Type<>(MagicDelirium.id("lift"));

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(TYPE, StreamCodec.<RegistryFriendlyByteBuf,Lift>unit(REQUEST),
            (packet,context) -> again(context.player()));
    }
    @Override public Type<Lift> type() { return TYPE; }

    public static void launch(Player p) {
        p.setDeltaMovement(p.getDeltaMovement().multiply(1,0,1).add(0,2.1,0));
        p.fallDistance=0;
        p.hurtMarked=true;
    }

    static void again(Player p) {
        if (p.isAlive() && !p.onGround() && !p.isPassenger() && !p.isInWaterOrBubble() && !p.isInLava()
            && !p.getAbilities().flying && p.hasEffect(MobEffects.SLOW_FALLING) && p.hasEffect(MagicDelirium.SECOND_WIND)) {
            int left=p.getPersistentData().getInt(Elixir.JUMPS)-1;
            if (left<=0) p.removeEffect(MagicDelirium.SECOND_WIND);
            else p.getPersistentData().putInt(Elixir.JUMPS,left);
            launch(p);
        }
    }
}
