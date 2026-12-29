package dev.pyding.delirium.brewing;

import dev.pyding.delirium.MagicDelirium;
import dev.pyding.delirium.effect.Adhesion;
import dev.pyding.delirium.effect.Flourish;
import dev.pyding.delirium.mushroom.Ember;
import dev.pyding.delirium.mushroom.Kind;
import java.util.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;

import static dev.pyding.delirium.mushroom.Mycelium.*;

public final class Splash {
    public static int color(Kind kind) {
        return switch (kind) {
            case ZOMBIUM -> 0xcd183e;
            case SNOT -> 0xb8eb3d;
            case FUSE -> 0xffbb29;
            case HICCUP -> 0xb454dc;
            case WICK -> 0xff5212;
            default -> 0;
        };
    }

    public static void toss(Level level,Player player,ItemStack stack,int color) {
        level.playSound(null, player.getX(),player.getY(),player.getZ(),SoundEvents.SPLASH_POTION_THROW,
            SoundSource.PLAYERS,.5f,.95f);
        if (!level.isClientSide) {
            var bottle = new ThrownPotion(level,player);
            ItemStack dose = stack.copyWithCount(1);
            dose.set(DataComponents.POTION_CONTENTS,new PotionContents(Optional.empty(),Optional.of(color),List.of()));
            bottle.setItem(dose);
            bottle.shootFromRotation(player,player.getXRot(),player.getYRot(),-20,.5f,1);
            level.addFreshEntity(bottle);
        }
        stack.consume(1,player);
    }

    public static void impact(ProjectileImpactEvent event) {
        if (!(event.getProjectile() instanceof ThrownPotion bottle) || !(bottle.level() instanceof ServerLevel level)
            || !(bottle.getItem().getItem() instanceof Elixir potion) || color(potion.kind)==0) return;
        var hit=event.getRayTraceResult();
        Vec3 center=hit.getLocation();
        if (hit instanceof BlockHitResult block) center=center.relative(block.getDirection(),.02);
        var owner=bottle.getOwner() instanceof Player player ? player : null;
        String finish=Elixir.finish(bottle.getItem());
        var stats=BrewStats.of(bottle.getItem());
        if (owner!=null && Elixir.WARD.equals(finish)) effect(owner,MobEffects.ABSORPTION,stats.ticks(1200),1);
        burst(level,potion.kind,center,owner,Elixir.SHARE.equals(finish)?15:9,stats);
        event.setCanceled(true);
        level.playSound(null,center.x,center.y,center.z,SoundEvents.SPLASH_POTION_BREAK,SoundSource.NEUTRAL,.6f,1);
        bottle.discard();
    }

    public static void burst(ServerLevel level,Kind kind,Vec3 center,Player owner,int baseRadius,BrewStats stats) {
        double radius=stats.range(baseRadius);
        Flourish.impact(level,kind,center,radius);
        var mobs=Elixir.nearby(level,Mob.class,center,radius,m -> {
            if (kind==Kind.ZOMBIUM) return true;
            if (owner!=null && owner.isAlliedTo(m)) return false;
            if (!(m instanceof Enemy) && !(kind==Kind.SNOT && Adhesion.flies(m))) return false;
            if (kind==Kind.FUSE) return true;
            var ray=new ClipContext(center,m.getEyePosition(),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,m);
            return level.clip(ray).getType()==HitResult.Type.MISS;
        });
        if (kind==Kind.ZOMBIUM) {
            if (mobs.size()<2) return;
            for (int i=0;i<mobs.size();i++) {
                var mob=mobs.get(i);
                var target=mobs.get((i+1)%mobs.size());
                var old=mob.getExistingDataOrNull(MagicDelirium.FIGHT);
                mob.setData(MagicDelirium.FIGHT,new Fight(target,old==null?mob.getTarget():old.previous(),level.getGameTime()+stats.ticks(160,1200),false,stats.strength(1)));
                aim(mob,target);
            }
            return;
        }
        if (kind==Kind.HICCUP) for (var p:Elixir.nearby(level,Player.class,center,radius,p -> !p.isSpectator()
            // A mushroom which repeats the potion spares its friends.
            && (owner!=null || !dev.pyding.delirium.item.Hat.friend(p))
            && level.clip(new ClipContext(center,p.getEyePosition(),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()==HitResult.Type.MISS))
            hop(p,Math.round(stats.strength(12)));
        for (var mob:mobs) strike(level,kind,center,owner,mob,stats);
    }

    /** What a thrown potion does to one creature. */
    public static void strike(ServerLevel level,Kind kind,Vec3 center,Player owner,LivingEntity e,BrewStats stats) {
        switch (kind) {
            case ZOMBIUM -> {
                if (!(e instanceof Mob mob)) return;
                var target=level.getNearestEntity(Mob.class,net.minecraft.world.entity.ai.targeting.TargetingConditions.forNonCombat().range(9),
                    mob,mob.getX(),mob.getY(),mob.getZ(),mob.getBoundingBox().inflate(9));
                if (target==null) return;
                var old=mob.getExistingDataOrNull(MagicDelirium.FIGHT);
                mob.setData(MagicDelirium.FIGHT,new Fight(target,old==null?mob.getTarget():old.previous(),level.getGameTime()+stats.ticks(160,1200),false,stats.strength(1)));
                aim(mob,target);
            }
            case SNOT -> {
                glue(e,stats.ticks(200,1200));
                e.getPersistentData().putDouble(Elixir.GLUE,stats.drag());
            }
            case FUSE -> {
                e.hurt(level.damageSources().indirectMagic(owner,owner),stats.boom());
                e.knockback(Math.min(4,stats.strength(2)),center.x-e.getX(),center.z-e.getZ());
            }
            case HICCUP -> { hop(e,Math.round(stats.strength(12))); if (e instanceof Mob mob) mob.setTarget(null); effect(e,MobEffects.LEVITATION,stats.ticks(60,200),0); }
            case WICK -> {
                e.igniteForSeconds(stats.ticks(200,600)/20f);
                e.hurt(level.damageSources().indirectMagic(owner,owner),stats.burn());
                Ember.scorch(e,stats.ticks(200,600),stats.wither());
            }
            default -> {}
        }
    }

    /** Piglins, wardens and other mobs with a brain ignore an ordinary target. */
    public static void aim(Mob mob,LivingEntity target) {
        if (mob.getTarget()!=target) mob.setTarget(target);
        var brain=mob.getBrain();
        if (brain.checkMemory(MemoryModuleType.ATTACK_TARGET,MemoryStatus.REGISTERED)
            && brain.getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null)!=target) {
            brain.setMemory(MemoryModuleType.ATTACK_TARGET,target);
            brain.eraseMemory(MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE);
        }
    }

    public static void power(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof Mob) || !(event.getSource().getEntity() instanceof Mob attacker)) return;
        var fight=attacker.getExistingDataOrNull(MagicDelirium.FIGHT);
        if (fight!=null && fight.target==event.getEntity() && fight.end>attacker.level().getGameTime())
            event.setAmount(event.getAmount()*fight.multiplier);
    }

    public record Fight(LivingEntity target,LivingEntity previous,long end,boolean hypnosis,float multiplier) {
        public Fight(LivingEntity target,LivingEntity previous,long end,boolean hypnosis) {
            this(target,previous,end,hypnosis,1);
        }
        void tick(Mob mob) {
            long remaining=end-mob.level().getGameTime();
            boolean lost=target==null || !target.isAlive() || target.level()!=mob.level()
                || target.isSpectator() || target instanceof Player player && player.isCreative();
            if (hypnosis && remaining>0 && lost) {
                if (mob.tickCount%10!=0) return;
                var next=mob.level().getNearestEntity(Mob.class,
                    net.minecraft.world.entity.ai.targeting.TargetingConditions.forNonCombat().range(7),
                    mob,mob.getX(),mob.getY(),mob.getZ(),mob.getBoundingBox().inflate(7));
                if (next!=null) {
                    mob.setData(MagicDelirium.FIGHT,new Fight(next,previous,end,true,multiplier));
                    aim(mob,next);
                }
                return;
            }
            if (remaining<=0 || lost) {
                mob.removeData(MagicDelirium.FIGHT);
                if (mob.getBrain().checkMemory(MemoryModuleType.ATTACK_TARGET,MemoryStatus.REGISTERED)
                    && mob.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null)==target)
                    mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
                if (mob.getTarget()==target) {
                    mob.setTarget(previous!=null && previous.isAlive() ? previous : null);
                    mob.getNavigation().stop();
                }
                if (mob.getLastHurtByMob() instanceof Mob) mob.setLastHurtByMob(null);
                return;
            }
            aim(mob,target);
            if (hypnosis) {
                if (mob.tickCount%20!=0) return;
                mob.getNavigation().moveTo(target,1.2);
                if ((mob.distanceToSqr(target)<5 || mob.isWithinMeleeAttackRange(target)) && mob.hasLineOfSight(target)) {
                    mob.swing(InteractionHand.MAIN_HAND);
                    target.hurt(mob.damageSources().mobAttack(mob),3);
                }
                return;
            }
            if (remaining%10!=0) return;
            mob.getNavigation().moveTo(target,1.15);
            // Animals have no attack of their own, and mobs with a brain may refuse one. Strike for anyone who stands
            // close and has not landed a blow lately.
            if (remaining%20==0 && (mob.isWithinMeleeAttackRange(target) || mob.distanceToSqr(target)<4) && mob.hasLineOfSight(target)
                && (target.getLastHurtByMob()!=mob || target.tickCount-target.getLastHurtByMobTimestamp()>=30)) {
                double own=mob.getAttributes().hasAttribute(Attributes.ATTACK_DAMAGE)?mob.getAttributeValue(Attributes.ATTACK_DAMAGE):0;
                mob.swing(InteractionHand.MAIN_HAND);
                target.hurt(mob.damageSources().mobAttack(mob),(float)Math.max(2,own));
            }
        }
    }
}


