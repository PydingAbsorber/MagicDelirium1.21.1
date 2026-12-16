package dev.pyding.delirium.mushroom;

import dev.pyding.delirium.brewing.BrewStats;
import dev.pyding.delirium.brewing.Elixir;
import dev.pyding.delirium.brewing.Splash;
import dev.pyding.delirium.effect.Flourish;
import dev.pyding.delirium.effect.Slumber;
import dev.pyding.delirium.worldgen.Habitat;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;

import static dev.pyding.delirium.MagicDelirium.*;

public final class Spores {
    private static final String ICE=ID+".snow";

    static void pop(ServerLevel l,SmallFireball ball,HitResult hit) {
        var pos=hit.getLocation();
        var at=BlockPos.containing(pos);
        l.sendParticles(ParticleTypes.EXPLOSION,pos.x,pos.y,pos.z,1,0,0,0,0);
        l.sendParticles(Flourish.motes.get(Kind.WICK).get(),pos.x,pos.y,pos.z,24,.28,.25,.28,.12);
        l.playSound(null,at,Flourish.POP.get(),net.minecraft.sounds.SoundSource.BLOCKS,1,1);
        for (var e:l.getEntitiesOfClass(LivingEntity.class,new AABB(pos,pos).inflate(2),e ->
            e.isAlive() && !e.fireImmune() && !e.isSpectator() && e.getBoundingBox().distanceToSqr(pos)<=4
            && !(e instanceof net.minecraft.world.entity.player.Player pl && pl.isCreative()))) {
            if (l.clip(new net.minecraft.world.level.ClipContext(ball.position(),e.getBoundingBox().getCenter(),
                    net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,e))
                    .getType()!=HitResult.Type.MISS) continue;
            Slumber.hit(e);
            Ember.scorch(e,120,1);
            e.igniteForSeconds(6);
            if (e.hurt(l.damageSources().fireball(ball,null),8) && e instanceof net.minecraft.world.entity.animal.SnowGolem
                && e.isDeadOrDying() && l.random.nextInt(5)==0) Habitat.grow(l,e.blockPosition(),Kind.WICK);
        }
        if (hit instanceof BlockHitResult block && l.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOFIRETICK)) {
            var side=block.getBlockPos().relative(block.getDirection());
            var fire=net.minecraft.world.level.block.BaseFireBlock.getState(l,side);
            if (l.isEmptyBlock(side) && !l.isRainingAt(side) && fire.canSurvive(l,side)) l.setBlockAndUpdate(side,fire);
        }
        ball.discard();
    }

    static void fireSnow(ServerLevel l,BlockPos p,LivingEntity target) {
        var ball=new Snowball(l,p.getX()+.5,p.getY()+.6,p.getZ()+.5);
        ball.getPersistentData().putBoolean(ICE,true);
        var aim=target.getBoundingBox().getCenter().subtract(ball.position());
        ball.shoot(aim.x,aim.y+.007*aim.lengthSqr(),aim.z,1.55f,0);
        l.addFreshEntity(ball);
    }

    // Cross-shaped plants have no collision box. Check the swept path of spit.
    public static void crossing(net.neoforged.neoforge.event.tick.EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof LlamaSpit shot) || !(shot.level() instanceof ServerLevel l)
                || shot.getPersistentData().getBoolean("magicdelirium.seeded")) return;
        var end=shot.position().add(shot.getDeltaMovement());
        Habitat.nearby(l,shot.blockPosition(),3,root -> {
            var p=root.getBlockPos();
            if (root.getBlockState().is(Kind.PUFF.cap()) && new AABB(p).inflate(.12).clip(shot.position(),end).isPresent()) {
                root.startSeed=true;
                shot.getPersistentData().putBoolean("magicdelirium.seeded",true);
            }
        });
    }
    public static void impact(ProjectileImpactEvent ev) {
        var shot=ev.getProjectile();
        if (!(shot.level() instanceof ServerLevel l)) return;
        var hit=ev.getRayTraceResult();
        if (shot instanceof Snowball && shot.getPersistentData().getBoolean(ICE)) {
            if (hit instanceof EntityHitResult entity && entity.getEntity() instanceof LivingEntity e) {
                Slumber.hit(e);
                e.clearFire();
                if (e.hurt(l.damageSources().thrown(shot,null),e instanceof Blaze?1:0) && e.isDeadOrDying())
                    Habitat.grow(l,e.blockPosition(),Kind.CHILL);
                ev.setCanceled(true);
                l.broadcastEntityEvent(shot,(byte)3);
                shot.discard();
            }
            return;
        }
        if (!(shot instanceof LlamaSpit || shot instanceof ThrownPotion)) return;
        var center=BlockPos.containing(hit.getLocation());
        int radius=shot instanceof ThrownPotion ? 4 : 1;
        Habitat.nearby(l,center,radius,root -> {
            var pos=root.getBlockPos();
            var block=root.getBlockState().getBlock();
            if (shot instanceof ThrownPotion bottle && block==Kind.FUSE.cap()) {
                var dose=bottle.getItem();
                if (!(dose.getItem() instanceof Elixir) &&
                    !dose.getOrDefault(DataComponents.POTION_CONTENTS,PotionContents.EMPTY).hasEffects()) return;
                root.infusion=dose.copyWithCount(1);
                root.setChanged();
                l.sendParticles(ParticleTypes.WITCH,pos.getX()+.5,pos.getY()+.6,pos.getZ()+.5,15,.2,.2,.2,.03);
            } else if (shot instanceof LlamaSpit && !shot.getPersistentData().getBoolean("magicdelirium.seeded") && block==Kind.PUFF.cap()) {
                root.startSeed=true;
            }
        });
    }

    static void burst(ServerLevel l,BlockPos p,ItemStack dose,java.util.List<LivingEntity> crowd) {
        if (dose.isEmpty()) return;
        if (dose.getItem() instanceof Elixir elixir) {
            Splash.burst(l,elixir.kind,p.getCenter(),null,Elixir.SHARE.equals(Elixir.finish(dose))?15:9,BrewStats.of(dose));
            return;
        }
        var contents=dose.getOrDefault(DataComponents.POTION_CONTENTS,PotionContents.EMPTY);
        for (var e:crowd) if (e.isAlive()) for (var effect:contents.getAllEffects()) {
            var type=effect.getEffect().value();
            if (type.isInstantenous()) type.applyInstantenousEffect(null,null,e,effect.getAmplifier(),1);
            else e.addEffect(new MobEffectInstance(effect));
        }
        l.levelEvent(2002,p,contents.getColor());
    }
}
