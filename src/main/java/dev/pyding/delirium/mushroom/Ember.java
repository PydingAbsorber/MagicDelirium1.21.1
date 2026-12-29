package dev.pyding.delirium.mushroom;

import dev.pyding.delirium.MagicDelirium;
import dev.pyding.delirium.effect.Flourish;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.SmallFireball;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;

public final class Ember extends SmallFireball {
    private static final double FALL=.064;
    /** Sideways correction per tick. Walkers get caught, sprinters who turn away still escape. */
    private static final double STEER=.012;
    private LivingEntity target;
    private int flight;
    /** An enhanced shot: wider, stronger and stops all healing. */
    boolean fierce;
    /** Everyone this volley has already burned. They take half from its other shots. */
    java.util.Set<java.util.UUID> burned=new java.util.HashSet<>();

    public Ember(EntityType<? extends Ember> type, Level level) {
        super(type,level);
        accelerationPower=0;
    }

    @Override protected float getInertia() { return 1; }
    @Override protected float getLiquidInertia() { return 1; }
    @Override protected ParticleOptions getTrailParticle() { return null; }
    @Override public void tick() {
        if (tickCount>=50) { discard(); return; }
        super.tick();
        if (isRemoved()) return;
        setDeltaMovement(getDeltaMovement().add(0,-FALL,0));
        if (!level().isClientSide) steer();
        if (level().isClientSide) {
            var v=getDeltaMovement();
            for (int i=0;i<3;i++) {
                var at=position().subtract(v.scale(i/3.0));
                level().addParticle(Flourish.motes.get(Kind.WICK).get(),at.x,at.y+.12,at.z,0,-.015,0);
            }
        }
    }

    private void steer() {
        int left=flight-tickCount;
        if (left<=0 || target==null || !target.isAlive() || target.level()!=level()) return;
        var v=getDeltaMovement();
        double x=(target.getX()-getX())/left-v.x, z=(target.getZ()-getZ())/left-v.z;
        double size=Math.hypot(x,z);
        if (size<1e-4) return;
        double part=Math.min(1,STEER/size);
        setDeltaMovement(v.add(x*part,0,z*part));
        hasImpulse=true;
    }

    @Override protected void onHit(HitResult hit) {
        if (level() instanceof ServerLevel l) Spores.pop(l,this,hit);
    }

    public static boolean launch(ServerLevel l,BlockPos p,LivingEntity target,boolean fierce,java.util.Set<java.util.UUID> burned) {
        Vec3 origin=p.getCenter().add(0,.12,0);
        var ball=new Ember(MagicDelirium.EMBER.get(),l);
        ball.setPos(origin);
        Vec3 offset=target.getBoundingBox().getCenter().subtract(origin);
        // Use the same discrete motion as tick(). Shorter flights clear lower ceilings.
        int high=13+(int)(offset.horizontalDistance()*2);
        for (int ticks=high;ticks>=4;ticks--) {
            Vec3 speed=offset.scale(1.0/ticks).add(0,FALL*(ticks-1)*.5,0);
            if (speed.lengthSqr()>1.6) break;
            Vec3 step=speed;
            AABB body=ball.getBoundingBox();
            boolean clear=true;
            for (int i=0;i<ticks;i++) {
                if (!l.noBlockCollision(ball,body.expandTowards(step))) { clear=false; break; }
                body=body.move(step);
                step=step.add(0,-FALL,0);
            }
            if (clear) {
                ball.setDeltaMovement(speed);
                ball.target=target;
                ball.flight=ticks;
                ball.fierce=fierce;
                if (burned!=null) ball.burned=burned;
                return l.addFreshEntity(ball);
            }
        }
        return false;
    }

    public static void scorch(LivingEntity e,int ticks,int power) {
        if (ticks<=0 || power<=-4) return;
        Mycelium.effect(e,MagicDelirium.SCORCH,ticks,Math.min(power,16)+3);
    }

    public static void healing(LivingHealEvent event) {
        var burn=event.getEntity().getEffect(MagicDelirium.SCORCH);
        if (burn!=null) event.setAmount(event.getAmount()*Math.max(0,19-burn.getAmplifier())/20f);
    }
}
