package dev.pyding.delirium.effect;

import net.minecraft.world.effect.*;
import net.minecraft.world.entity.LivingEntity;

/** One health a second through armour. Never uses up or waits for the hurt cooldown. */
public final class Bleeding extends MobEffect {
    public Bleeding() { super(MobEffectCategory.HARMFUL,0xa3182b); }
    @Override public boolean shouldApplyEffectTickThisTick(int duration,int amplifier) { return duration%20==0; }
    @Override public boolean applyEffectTick(LivingEntity e,int amplifier) {
        int pause=e.invulnerableTime;
        e.invulnerableTime=0;
        e.hurt(e.damageSources().magic(),1);
        e.invulnerableTime=pause;
        return true;
    }
}
