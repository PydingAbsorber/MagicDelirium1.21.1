package dev.pyding.delirium.mushroom;

import dev.pyding.delirium.brewing.BrewStats;
import dev.pyding.delirium.brewing.Draught;
import dev.pyding.delirium.brewing.Elixir;
import dev.pyding.delirium.brewing.Splash;
import dev.pyding.delirium.effect.Flourish;
import dev.pyding.delirium.effect.Slumber;
import dev.pyding.delirium.item.Hat;
import dev.pyding.delirium.worldgen.Habitat;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;

import static dev.pyding.delirium.MagicDelirium.*;

public final class Spores {
    private static final int GUARD=12;
    private static final String ICE=ID+".snow", HARD=ID+".hardSnow", THAWED=ID+".thawedAt";

    /** Enhanced snowballs hurt only those who came to fight. Livestock and guests get the harmless kind. */
    static boolean hostile(LivingEntity e) {
        return e instanceof net.minecraft.world.entity.monster.Enemy
            || e instanceof Mob mob && mob.getTarget() instanceof net.minecraft.world.entity.player.Player;
    }
    /** A hard snowball freezes for 3 seconds, then the victim gets 3 seconds of rest. */
    private static void harden(ServerLevel l,LivingEntity e) {
        var data=e.getPersistentData();
        long now=l.getGameTime();
        if (data.getLong(THAWED)>now) return;
        data.putLong(THAWED,now+120);
        dev.pyding.delirium.effect.HatPowers.freeze(e,60);
        l.sendParticles(ParticleTypes.SNOWFLAKE,e.getX(),e.getY(.5),e.getZ(),20,.3,.5,.3,.03);
    }

    static void pop(ServerLevel l,Ember ball,HitResult hit) {
        var pos=hit.getLocation();
        var at=BlockPos.containing(pos);
        int reach=ball.fierce?4:2;
        l.sendParticles(ParticleTypes.EXPLOSION,pos.x,pos.y,pos.z,1,0,0,0,0);
        l.sendParticles(Flourish.motes.get(Kind.WICK).get(),pos.x,pos.y,pos.z,24,.28,.25,.28,.12);
        l.playSound(null,at,Flourish.POP.get(),net.minecraft.sounds.SoundSource.BLOCKS,1,1);
        for (var e:l.getEntitiesOfClass(LivingEntity.class,new AABB(pos,pos).inflate(reach),e ->
            e.isAlive() && !Hat.friend(e) && !e.isSpectator() && e.getBoundingBox().distanceToSqr(pos)<=reach*reach
            && !(e instanceof net.minecraft.world.entity.player.Player pl && pl.isCreative()))) {
            if (l.clip(new net.minecraft.world.level.ClipContext(ball.position(),e.getBoundingBox().getCenter(),
                    net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,e))
                    .getType()!=HitResult.Type.MISS) continue;
            Slumber.hit(e);
            float damage=ball.fierce?10:8;
            if (!ball.burned.add(e.getUUID())) {
                damage*=.5f;
                e.invulnerableTime=0;
            }
            Ember.scorch(e,120,ball.fierce?100:25);
            e.igniteForSeconds(6);
            // Flames cannot hurt a warden or a zombified piglin, but the blast can.
            var source=e.fireImmune()?l.damageSources().explosion(ball,null):l.damageSources().fireball(ball,null);
            if (e.hurt(source,damage) && e instanceof net.minecraft.world.entity.animal.SnowGolem
                && e.isDeadOrDying() && l.random.nextInt(5)==0) Habitat.grow(l,e.blockPosition(),Kind.WICK);
        }
        if (hit instanceof BlockHitResult block && l.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOFIRETICK)) {
            var side=block.getBlockPos().relative(block.getDirection());
            var fire=net.minecraft.world.level.block.BaseFireBlock.getState(l,side);
            if (l.isEmptyBlock(side) && !l.isRainingAt(side) && fire.canSurvive(l,side)) l.setBlockAndUpdate(side,fire);
        }
        ball.discard();
    }

    static void fireSnow(ServerLevel l,BlockPos p,LivingEntity target,boolean hard) {
        var ball=new Snowball(l,p.getX()+.5,p.getY()+.6,p.getZ()+.5);
        ball.getPersistentData().putBoolean(ICE,true);
        ball.getPersistentData().putBoolean(HARD,hard);
        var aim=target.getBoundingBox().getCenter().subtract(ball.position());
        ball.shoot(aim.x,aim.y+.007*aim.lengthSqr(),aim.z,1.55f,0);
        l.addFreshEntity(ball);
    }

    /** An enhanced ice mushroom knocks down everything monsters shoot nearby. */
    static void intercept(ServerLevel l,BlockPos p) {
        var from=p.getCenter();
        for (var shot:l.getEntitiesOfClass(Projectile.class,new AABB(p).inflate(GUARD),s -> s.isAlive()
                && s.getOwner() instanceof net.minecraft.world.entity.monster.Enemy && !dev.pyding.delirium.effect.Allies.is(s.getOwner())
                && s.distanceToSqr(from)<=GUARD*GUARD && !resting(s))) {
            var way=shot.position().subtract(from);
            for (int i=1;i<=8;i++) {
                var at=from.add(way.scale(i/8.0));
                l.sendParticles(ParticleTypes.SNOWFLAKE,at.x,at.y,at.z,1,0,0,0,0);
            }
            l.sendParticles(ParticleTypes.ITEM_SNOWBALL,shot.getX(),shot.getY(),shot.getZ(),8,.1,.1,.1,.05);
            l.playSound(null,shot.getX(),shot.getY(),shot.getZ(),net.minecraft.sounds.SoundEvents.GLASS_BREAK,
                net.minecraft.sounds.SoundSource.BLOCKS,.5f,1.7f);
            shot.discard();
        }
    }
    /** Arrows stuck in a wall are no threat. */
    private static boolean resting(Projectile s) {
        return s.tickCount>1 && s.position().distanceToSqr(s.xo,s.yo,s.zo)<1e-4;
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
                // A villager in the way gets the harmless kind.
                boolean hard=shot.getPersistentData().getBoolean(HARD) && hostile(e);
                float damage=(hard?3:0)+(e instanceof Blaze?1:0);
                if (e.hurt(l.damageSources().thrown(shot,null),damage) && e.isDeadOrDying())
                    Habitat.grow(l,e.blockPosition(),Kind.CHILL);
                if (hard && e.isAlive()) harden(l,e);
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
            if (shot instanceof ThrownPotion bottle && block==Kind.PRICKLE.cap()) {
                var dose=bottle.getItem();
                if (!harmful(dose)) return;
                root.infusion=dose.copyWithCount(1);
                root.setChanged();
                l.sendParticles(ParticleTypes.WITCH,pos.getX()+.5,pos.getY()+.6,pos.getZ()+.5,15,.2,.2,.2,.03);
            } else if (shot instanceof LlamaSpit && !shot.getPersistentData().getBoolean("magicdelirium.seeded") && block==Kind.PUFF.cap()) {
                root.startSeed=true;
            }
        });
    }

    /** Only what harms can be soaked up or put in a hat. Every potion of this mod that can be thrown does. */
    public static boolean harmful(ItemStack dose) {
        if (dose.getItem() instanceof Elixir elixir) return Splash.color(elixir.kind)!=0;
        for (var effect:Draught.effects(dose))
            if (effect.getEffect().value().getCategory()==MobEffectCategory.HARMFUL) return true;
        return false;
    }
    /** A prick or a blow repeats the harmful side of the potion on its victim. */
    public static void dose(ServerLevel l,Vec3 from,net.minecraft.world.entity.player.Player owner,ItemStack dose,LivingEntity e) {
        if (!e.isAlive()) return;
        // The blow has just landed. Let the potion hurt as well, but leave no gap for a second blow.
        int pause=e.invulnerableTime;
        float last=e.lastHurt;
        e.invulnerableTime=0;
        spill(l,from,owner,dose,e);
        e.invulnerableTime=pause;
        e.lastHurt=last;
    }
    private static void spill(ServerLevel l,Vec3 from,net.minecraft.world.entity.player.Player owner,ItemStack dose,LivingEntity e) {
        if (dose.getItem() instanceof Elixir elixir) {
            Splash.strike(l,elixir.kind,from,owner,e,BrewStats.of(dose).endless());
            l.sendParticles(Flourish.motes.get(elixir.kind).get(),e.getX(),e.getY(.6),e.getZ(),8,.25,.3,.25,.04);
            return;
        }
        for (var effect:Draught.effects(dose)) {
            var type=effect.getEffect().value();
            if (type.getCategory()!=MobEffectCategory.HARMFUL) continue;
            if (type.isInstantenous()) type.applyInstantenousEffect(owner,owner,e,effect.getAmplifier(),1);
            else e.addEffect(new MobEffectInstance(effect));
        }
        l.sendParticles(ParticleTypes.WITCH,e.getX(),e.getY(.6),e.getZ(),8,.25,.3,.25,.03);
    }
}
