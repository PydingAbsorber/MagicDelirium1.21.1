package dev.pyding.delirium.network;

import dev.pyding.delirium.MagicDelirium;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.phys.Vec3;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public record Lift(boolean forward) implements CustomPacketPayload {
    private static final String JUMPS=MagicDelirium.ID+".jumps", RANGE=MagicDelirium.ID+".liftRange";
    private static final Type<Lift> TYPE = new Type<>(MagicDelirium.id("lift"));

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(TYPE, StreamCodec.composite(ByteBufCodecs.BOOL,Lift::forward,Lift::new),
            (packet,context) -> packet.again(context.player()));
    }
    @Override public Type<Lift> type() { return TYPE; }

    public static void start(Player p,int power,double range,int ticks) {
        var data=p.getPersistentData();
        int charges=Math.max(0,1+Math.floorDiv(power,10));
        data.putInt(JUMPS,charges);
        data.putDouble(RANGE,range);
        p.removeEffect(MagicDelirium.SECOND_WIND);
        if (charges>0 && ticks>0)
            p.addEffect(new MobEffectInstance(MagicDelirium.SECOND_WIND,ticks));
        launch(p,range,false);
    }

    // Invert vanilla ascent: move, subtract gravity, then apply vertical drag.
    private static double speed(double height) {
        double velocity=0, distance=0, step=1, interval=.08;
        while (distance<height && velocity<3.9) {
            double remaining=(height-distance)/step;
            if (remaining<=interval) return Math.min(velocity+remaining,3.9);
            velocity+=interval;
            distance+=interval*step;
            step=1+step*.98;
            interval/=.98;
        }
        return Math.min(velocity,3.9);
    }

    private static void launch(Player p,double range,boolean forward) {
        Vec3 motion=p.getDeltaMovement().multiply(1,0,1);
        if (forward) {
            // Compensate for 0.91 air drag over roughly 28 airborne ticks.
            motion=Vec3.directionFromRotation(0,p.getYRot()).scale(range*.097);
        }
        p.setDeltaMovement(motion.add(0,speed(forward?2.5:range),0));
        p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING,40));
        p.fallDistance=0;
        p.hurtMarked=true;
    }

    private void again(Player p) {
        if (!p.isAlive() || p.onGround() || p.isPassenger() || p.isInWaterOrBubble() || p.isInLava()
            || p.getAbilities().flying || p.hasEffect(MagicDelirium.SLEEP) || !p.hasEffect(MagicDelirium.SECOND_WIND)) return;
        var data=p.getPersistentData();
        int left=data.getInt(JUMPS);
        if (left<=0) return;
        data.putInt(JUMPS,left-1);
        if (left==1) p.removeEffect(MagicDelirium.SECOND_WIND);
        launch(p,data.contains(RANGE)?data.getDouble(RANGE):4,forward);
        dev.pyding.delirium.effect.Flourish.echo(p,dev.pyding.delirium.mushroom.Kind.PUFF,.6f);
    }
}
