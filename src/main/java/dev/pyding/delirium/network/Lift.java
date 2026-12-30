package dev.pyding.delirium.network;

import dev.pyding.delirium.MagicDelirium;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;

public record Lift(boolean forward) {
    private static final String JUMPS=MagicDelirium.ID+".jumps", RANGE=MagicDelirium.ID+".liftRange";

    public static void start(Player p,int charges,double range,int ticks) {
        var data=p.getPersistentData();
        data.putInt(JUMPS,charges);
        data.putDouble(RANGE,range);
        p.removeEffect(MagicDelirium.SECOND_WIND.get());
        if (charges>0 && ticks>0)
            p.addEffect(new MobEffectInstance(MagicDelirium.SECOND_WIND.get(),ticks));
        launch(p,range,false);
    }

    // Invert vanilla ascent: move, subtract gravity, then apply vertical drag.
    public static double speed(double height) {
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

    void again(Player p) {
        if (!p.isAlive() || p.onGround() || p.isPassenger() || p.isInWaterOrBubble() || p.isInLava()
            || p.getAbilities().flying || p.hasEffect(MagicDelirium.SLEEP.get()) || !p.hasEffect(MagicDelirium.SECOND_WIND.get())) return;
        var data=p.getPersistentData();
        int left=data.getInt(JUMPS);
        if (left<=0) return;
        data.putInt(JUMPS,left-1);
        if (left==1) p.removeEffect(MagicDelirium.SECOND_WIND.get());
        launch(p,data.contains(RANGE)?data.getDouble(RANGE):4,forward);
        dev.pyding.delirium.effect.Flourish.echo(p,dev.pyding.delirium.mushroom.Kind.PUFF,.6f);
    }
}
