package dev.pyding.delirium.effect;

import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public final class Adhesion {
    private Adhesion() {}

    public static boolean flies(LivingEntity e) {
        return e instanceof FlyingMob || e instanceof net.minecraft.world.entity.animal.FlyingAnimal
            || e instanceof Blaze || e instanceof Bat || e instanceof Mob m && m.getNavigation() instanceof FlyingPathNavigation
            || e instanceof net.minecraft.world.entity.monster.Vex || e instanceof net.minecraft.world.entity.monster.breeze.Breeze
            || e instanceof net.minecraft.world.entity.boss.wither.WitherBoss || e instanceof net.minecraft.world.entity.monster.Phantom
            || e.isFallFlying() || e instanceof Player p && p.getAbilities().flying;
    }

    public static void tick(LivingEntity e,double drag) {
        e.setSprinting(false);
        if (e instanceof Mob mob) {
            mob.getNavigation().stop();
            mob.setSpeed(0);
            mob.setZza(0);
            mob.setXxa(0);
        }
        var v=e.getDeltaMovement();
        if (e instanceof Mob && flies(e) && !e.level().isClientSide) {
            if (e instanceof Bat bat && bat.isResting()) bat.setResting(false);
            // Flight controllers can overwrite velocity. Correct actual travel after AI,
            // respecting collisions even for a vex and never adding a second fall.
            // A vex ignores blocks during its own tick. Replay its descent with collisions.
            if (e instanceof net.minecraft.world.entity.monster.Vex && e.getY()<e.yo)
                e.setPos(e.getX(),e.yo,e.getZ());
            double down=.35+e.getY()-e.yo;
            if (down>0) {
                boolean ghost=e.noPhysics;
                e.noPhysics=false;
                try { e.move(MoverType.SELF,new Vec3(0,-down,0)); }
                finally { e.noPhysics=ghost; }
            }
            e.setDeltaMovement(v.x*drag,0,v.z*drag);
        } else {
            boolean falling=e instanceof Player && flies(e) && !e.onGround();
            if (falling && !e.level().isClientSide) e.hurtMarked=true;
            double vy=falling?Math.min(-.35,v.y-.08):v.y;
            e.setDeltaMovement(v.x*drag,vy,v.z*drag);
        }
    }
}
