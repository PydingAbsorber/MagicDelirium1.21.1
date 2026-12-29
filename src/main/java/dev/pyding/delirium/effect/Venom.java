package dev.pyding.delirium.effect;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

import static dev.pyding.delirium.MagicDelirium.VENOM;

/** Half a point of damage a second per charge, through armour. Unlike vanilla poison it kills and spares neither undead nor spiders. */
public final class Venom extends MobEffect {
    public static final int CHARGES=10, TICKS=160, REACH=5;

    public Venom() { super(MobEffectCategory.HARMFUL,0x7fa83a); }

    public static void register(IEventBus bus) { bus.addListener(EventPriority.LOWEST,Venom::spread); }

    public static int charges(LivingEntity e) {
        var now=e.getEffect(VENOM);
        return now==null?0:now.getAmplifier()+1;
    }
    /** New charges join the old ones and start the time anew. */
    public static void add(LivingEntity e,int charges) {
        if (e.isAlive()) e.addEffect(new MobEffectInstance(VENOM,TICKS,Math.min(CHARGES,charges(e)+charges)-1));
    }

    // The clock belongs to the victim: a refreshed effect must neither skip a beat nor strike twice.
    @Override public boolean shouldApplyEffectTickThisTick(int duration,int amplifier) { return true; }
    @Override public boolean applyEffectTick(LivingEntity e,int amplifier) {
        if (e.tickCount%20!=0 || !(e.level() instanceof ServerLevel l)) return true;
        int pause=e.invulnerableTime;
        float last=e.lastHurt;
        e.invulnerableTime=0;
        e.hurt(e.damageSources().magic(),(amplifier+1)*.5f);
        e.invulnerableTime=pause;
        e.lastHurt=last;
        l.sendParticles(ParticleTypes.ITEM_SLIME,e.getX(),e.getY(.6),e.getZ(),1+amplifier/3,.2,.25,.2,.01);
        return true;
    }

    private static void spread(LivingDeathEvent event) {
        var dead=event.getEntity();
        int left=charges(dead);
        if (left==0 || !(dead.level() instanceof ServerLevel l)) return;
        var next=l.getEntitiesOfClass(Mob.class,dead.getBoundingBox().inflate(REACH),m -> m!=dead && m instanceof Enemy && m.isAlive()
                && !Allies.is(m) && m.distanceToSqr(dead)<=REACH*REACH)
            .stream().min(java.util.Comparator.comparingDouble(m -> m.distanceToSqr(dead))).orElse(null);
        if (next==null) return;
        add(next,left);
        var from=dead.getBoundingBox().getCenter();
        var way=next.getBoundingBox().getCenter().subtract(from);
        for (int i=0;i<=10;i++) {
            var at=from.add(way.scale(i/10.0));
            l.sendParticles(ParticleTypes.ITEM_SLIME,at.x,at.y,at.z,2,.04,.04,.04,0);
        }
    }
}
