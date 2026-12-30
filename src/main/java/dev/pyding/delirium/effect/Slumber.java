package dev.pyding.delirium.effect;

import dev.pyding.delirium.mushroom.Kind;
import dev.pyding.delirium.mushroom.Mycelium;
import dev.pyding.delirium.worldgen.Habitat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

import static dev.pyding.delirium.MagicDelirium.*;

public final class Slumber {
    private static final String REST=ID+".rest", AI=ID+".pausedAI", SOURCE=ID+".sleeper";
    public static boolean lull(ServerLevel l,BlockPos p,LivingEntity e) {
        if (e.hasEffect(SLEEP.get()) || e.getPersistentData().getLong(REST)>l.getGameTime()) return false;
        return nap(e,200,p);
    }
    /** Puts a mob to sleep without a mushroom. */
    public static void nap(LivingEntity e,int ticks) { if (!e.hasEffect(SLEEP.get())) nap(e,ticks,BlockPos.ZERO); }
    private static boolean nap(LivingEntity e,int ticks,BlockPos p) {
        Mycelium.effect(e,SLEEP.get(),ticks,0);
        if (!e.hasEffect(SLEEP.get())) return false;
        e.getPersistentData().putLong(SOURCE,p.asLong());
        if (e instanceof Mob mob && !mob.isNoAi()) {
            mob.getNavigation().stop();
            mob.setTarget(null);
            mob.setNoAi(true);
            mob.getPersistentData().putBoolean(AI,true);
        }
        return true;
    }

    public static void wake(LivingDamageEvent event) {
        hit(event.getEntity());
    }

    public static void hit(LivingEntity e) {
        if (e.level() instanceof ServerLevel l && e.hasEffect(SLEEP.get())) {
            e.removeEffect(SLEEP.get());
            release(l,e);
        }
    }

    private static void release(ServerLevel l,LivingEntity e) {
        var tag=e.getPersistentData();
        if (e instanceof Mob m && tag.getBoolean(AI) && !e.hasEffect(FROST.get())) m.setNoAi(false);
        else if (e instanceof Mob && tag.getBoolean(AI)) HatPowers.keepFrozen(e);
        tag.remove(AI);
        tag.remove(SOURCE);
        tag.putLong(REST,l.getGameTime()+400);
    }

    public static void tick(ServerLevel l,LivingEntity e) {
        if (!e.hasEffect(SLEEP.get())) {
            if (e.getPersistentData().contains(SOURCE)) release(l,e);
            return;
        }
        e.setSprinting(false);
        e.setDeltaMovement(0,Math.min(0,e.getDeltaMovement().y),0);
        if (e.tickCount%20==0)
            l.sendParticles(ParticleTypes.CLOUD,e.getX(),e.getEyeY()+.2,e.getZ(),1,.08,.05,.08,.015);
        if (e instanceof Player player && e.getEffect(SLEEP.get()).getDuration()%200==1 && e.getPersistentData().contains(SOURCE)) {
            var p=BlockPos.of(e.getPersistentData().getLong(SOURCE));
            var food=player.getFoodData();
            if (player.distanceToSqr(p.getCenter())<=100 && food.getFoodLevel()>0 && l.getBlockState(p).is(Kind.DOZE.cap())) {
                food.setFoodLevel(food.getFoodLevel()-1);
                food.setSaturation(Math.min(food.getSaturationLevel(),food.getFoodLevel()));
                Habitat.grow(l,p,Kind.DOZE);
            }
        }
    }
    public static void interact(PlayerInteractEvent event) {
        if (event.getEntity().hasEffect(SLEEP.get()) && event.isCancelable())
            event.setCanceled(true);
    }
    public static void attack(AttackEntityEvent event) {
        if (event.getEntity().hasEffect(SLEEP.get())) event.setCanceled(true);
    }
}

