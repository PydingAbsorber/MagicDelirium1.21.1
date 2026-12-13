package dev.pyding.delirium;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import static dev.pyding.delirium.Magic.*;

final class Slumber {
    private static final String REST=ID+".rest", AI=ID+".pausedAI", SOURCE=ID+".sleeper";
    static boolean lull(ServerLevel l,BlockPos p,LivingEntity e) {
        if (e.hasEffect(SLEEP) || e.getPersistentData().getLong(REST)>l.getGameTime()) return false;
        Mycelium.effect(e,SLEEP,e instanceof Player?1800:3600,0);
        if (!e.hasEffect(SLEEP)) return false;
        e.getPersistentData().putLong(SOURCE,p.asLong());
        if (e instanceof Mob mob && !mob.isNoAi()) {
            mob.getNavigation().stop();
            mob.setTarget(null);
            mob.setNoAi(true);
            mob.getPersistentData().putBoolean(AI,true);
        }
        return true;
    }

    static void wake(LivingDamageEvent.Post event) {
        var e=event.getEntity();
        if (e.level() instanceof ServerLevel l && e.hasEffect(SLEEP)) {
            e.removeEffect(SLEEP);
            release(l,e);
        }
    }

    private static void release(ServerLevel l,LivingEntity e) {
        var tag=e.getPersistentData();
        if (e instanceof Mob m && tag.getBoolean(AI)) m.setNoAi(false);
        tag.remove(AI);
        tag.remove(SOURCE);
        tag.putLong(REST,l.getGameTime()+200);
    }

    static void tick(ServerLevel l,LivingEntity e) {
        if (!e.hasEffect(SLEEP)) {
            if (e.getPersistentData().contains(SOURCE)) release(l,e);
            return;
        }
        e.setSprinting(false);
        e.setDeltaMovement(0,Math.min(0,e.getDeltaMovement().y),0);
        if (e.tickCount%20==0)
            l.sendParticles(ParticleTypes.CLOUD,e.getX(),e.getEyeY()+.2,e.getZ(),1,.08,.05,.08,.015);
        if (e instanceof Player player && e.getEffect(SLEEP).getDuration()%200==1 && e.getPersistentData().contains(SOURCE)) {
            var p=BlockPos.of(e.getPersistentData().getLong(SOURCE));
            var food=player.getFoodData();
            if (player.distanceToSqr(p.getCenter())<=100 && food.getFoodLevel()>0 && l.getBlockState(p).is(Kind.DOZE.cap())) {
                food.setFoodLevel(food.getFoodLevel()-1);
                food.setSaturation(Math.min(food.getSaturationLevel(),food.getFoodLevel()));
                Habitat.grow(l,p,Kind.DOZE);
            }
        }
    }
    static void interact(PlayerInteractEvent event) {
        if (event.getEntity().hasEffect(SLEEP) && event instanceof net.neoforged.bus.api.ICancellableEvent cancel)
            cancel.setCanceled(true);
    }
    static void attack(AttackEntityEvent event) {
        if (event.getEntity().hasEffect(SLEEP)) event.setCanceled(true);
    }
}

