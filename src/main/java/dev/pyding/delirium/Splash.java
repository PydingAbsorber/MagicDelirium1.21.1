package dev.pyding.delirium;

import java.util.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import static dev.pyding.delirium.Mycelium.*;

final class Splash {
    static int color(Kind kind) {
        return switch (kind) {
            case ZOMBIUM -> 0xcd183e;
            case SNOT -> 0xb8eb3d;
            case FUSE -> 0xffbb29;
            case HICCUP -> 0xb454dc;
            case WICK -> 0xff5212;
            default -> 0;
        };
    }

    static InteractionResultHolder<ItemStack> toss(Level level, Player player, InteractionHand hand, int color) {
        ItemStack stack = player.getItemInHand(hand);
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
        return InteractionResultHolder.sidedSuccess(stack,level.isClientSide);
    }

    static void impact(ProjectileImpactEvent event) {
        if (!(event.getProjectile() instanceof ThrownPotion bottle) || !(bottle.level() instanceof ServerLevel level)
            || !(bottle.getItem().getItem() instanceof Elixir potion) || color(potion.kind)==0) return;
        var hit=event.getRayTraceResult();
        Vec3 center=hit.getLocation();
        if (hit instanceof BlockHitResult block) center=center.relative(block.getDirection(),.02);
        var owner=bottle.getOwner() instanceof Player player ? player : null;
        String finish=Elixir.finish(bottle.getItem());
        if (owner!=null && Elixir.WARD.equals(finish)) effect(owner,MobEffects.ABSORPTION,1200,1);
        burst(level,potion.kind,center,owner,Elixir.SHARE.equals(finish)?15:9);
    }

    static void burst(ServerLevel level,Kind kind,Vec3 center,Player owner,int radius) {
        var mobs=level.getEntitiesOfClass(Mob.class,new AABB(center,center).inflate(radius),m -> {
            if (!m.isAlive() || m.distanceToSqr(center)>radius*radius) return false;
            if (kind==Kind.ZOMBIUM) return true;
            if (!(m instanceof Enemy) || (owner!=null && owner.isAlliedTo(m))) return false;
            if (kind==Kind.FUSE) return true;
            var ray=new ClipContext(center,m.getEyePosition(),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,m);
            return level.clip(ray).getType()==HitResult.Type.MISS;
        });
        if (kind==Kind.ZOMBIUM) {
            if (mobs.size()<2) return;
            for (int i=0;i<mobs.size();i++) {
                var mob=mobs.get(i);
                var target=mobs.get((i+1)%mobs.size());
                var old=mob.getExistingDataOrNull(Magic.FIGHT);
                mob.setData(Magic.FIGHT,new Fight(target,old==null?mob.getTarget():old.previous(),level.getGameTime()+160,false));
                mob.setTarget(target);
            }
            return;
        }
        for (var mob:mobs) switch (kind) {
            case SNOT -> glue(mob,200);
            case FUSE -> {
                mob.hurt(level.damageSources().indirectMagic(owner,owner),10);
                mob.knockback(2,center.x-mob.getX(),center.z-mob.getZ());
            }
            case HICCUP -> { hop(mob,12); mob.setTarget(null); effect(mob,MobEffects.LEVITATION,60,0); }
            case WICK -> {
                mob.igniteForSeconds(10);
                mob.hurt(level.damageSources().indirectMagic(owner,owner),4);
                if (owner!=null && owner.isAlive()) owner.heal(2);
            }
            default -> {}
        }
    }

    record Fight(LivingEntity target, LivingEntity previous, long end, boolean hypnosis) {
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
                    mob.setData(Magic.FIGHT,new Fight(next,previous,end,true));
                    mob.setTarget(next);
                }
                return;
            }
            if (remaining<=0 || lost) {
                mob.removeData(Magic.FIGHT);
                if (mob.getTarget()==target) {
                    mob.setTarget(previous!=null && previous.isAlive() ? previous : null);
                    mob.getNavigation().stop();
                }
                if (mob.getLastHurtByMob() instanceof Mob) mob.setLastHurtByMob(null);
                return;
            }
            if (mob.getTarget()!=target) mob.setTarget(target);
            if (hypnosis) {
                if (mob.tickCount%20!=0) return;
                mob.getNavigation().moveTo(target,1.2);
                if (mob.distanceToSqr(target)<5 && mob.hasLineOfSight(target)) {
                    mob.swing(InteractionHand.MAIN_HAND);
                    target.hurt(mob.damageSources().mobAttack(mob),3);
                }
                return;
            }
            if (remaining%10!=0) return;
            mob.getNavigation().moveTo(target,1.15);
            // Passive animals lack a melee goal and an attack damage attribute.
            if (remaining%20==0 && !mob.getAttributes().hasAttribute(Attributes.ATTACK_DAMAGE)
                && mob.distanceToSqr(target)<4 && mob.hasLineOfSight(target)) {
                mob.swing(InteractionHand.MAIN_HAND);
                target.hurt(mob.damageSources().mobAttack(mob),2);
            }
        }
    }
}


