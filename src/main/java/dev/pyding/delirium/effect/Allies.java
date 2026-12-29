package dev.pyding.delirium.effect;

import dev.pyding.delirium.brewing.Splash;
import dev.pyding.delirium.mushroom.*;
import java.util.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.*;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import static dev.pyding.delirium.MagicDelirium.*;

/** Mobs slain under an enhanced hypnosis get up and fight for the hat's owner. */
public final class Allies {
    private static final String OWNER=ID+".allyOf", UNTIL=ID+".allyUntil";
    private static final int LIFE=600, SIGHT=16;

    public static void register(IEventBus bus) {
        bus.addListener(Allies::death);
        bus.addListener(Allies::tick);
        bus.addListener(Allies::target);
        bus.addListener((LivingDropsEvent e) -> { if (is(e.getEntity())) e.setCanceled(true); });
        bus.addListener((LivingExperienceDropEvent e) -> { if (is(e.getEntity())) e.setCanceled(true); });
    }

    public static boolean is(Entity e) { return e instanceof Mob && e.getPersistentData().hasUUID(OWNER); }

    private static void death(LivingDeathEvent event) {
        // Slimes would split into new enemies and creepers would blow up beside the owner.
        if (!(event.getEntity() instanceof Mob dead) || !(dead.level() instanceof ServerLevel l) || is(dead)
            || dead instanceof Slime || dead instanceof Creeper || dead.getType().is(Tags.EntityTypes.BOSSES)
            || !(event.getSource().getEntity() instanceof Mob killer)) return;
        var fight=killer.getExistingDataOrNull(FIGHT);
        if (fight==null || !fight.hypnosis() || fight.multiplier()<2 || fight.end()<=l.getGameTime()) return;
        Player owner=Mycelium.master(l,dead.position(),Kind.ZOMBIUM,22);
        if (owner==null || !(dead.getType().create(l) instanceof Mob ally)) return;
        ally.moveTo(dead.getX(),dead.getY(),dead.getZ(),dead.getYRot(),0);
        if (ally instanceof AgeableMob young && dead.isBaby()) young.setBaby(true);
        for (var slot:EquipmentSlot.values()) {
            ally.setItemSlot(slot,dead.getItemBySlot(slot).copy());
            ally.setDropChance(slot,0);
        }
        var data=ally.getPersistentData();
        data.putUUID(OWNER,owner.getUUID());
        data.putLong(UNTIL,l.getGameTime()+LIFE);
        if (!l.addFreshEntity(ally)) return;
        l.sendParticles(ParticleTypes.SOUL,ally.getX(),ally.getY()+.6,ally.getZ(),14,.3,.5,.3,.03);
        Flourish.sprinkle(l,ally.blockPosition(),Kind.ZOMBIUM);
    }

    private static void tick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Mob mob) || mob.tickCount%10!=0 || !(mob.level() instanceof ServerLevel l) || !is(mob)) return;
        var data=mob.getPersistentData();
        if (data.getLong(UNTIL)<=l.getGameTime()) {
            l.sendParticles(ParticleTypes.POOF,mob.getX(),mob.getY()+.6,mob.getZ(),12,.3,.4,.3,.02);
            mob.discard();
            return;
        }
        if (mob.isOnFire() && l.isDay()) mob.clearFire();
        var fight=mob.getExistingDataOrNull(FIGHT);
        if (fight!=null && fight.target()!=null && fight.target().isAlive()) return;
        var owner=l.getPlayerByUUID(data.getUUID(OWNER));
        var foe=l.getEntitiesOfClass(Mob.class,mob.getBoundingBox().inflate(SIGHT),m -> m instanceof Enemy && m.isAlive() && !is(m))
            .stream().min(Comparator.comparingDouble(m -> m.distanceToSqr(mob))).orElse(null);
        if (foe!=null) {
            mob.setData(FIGHT,new Splash.Fight(foe,null,data.getLong(UNTIL),false));
            Splash.aim(mob,foe);
        } else if (owner!=null && mob.distanceToSqr(owner)>16) mob.getNavigation().moveTo(owner,1.1);
    }

    private static void target(LivingChangeTargetEvent event) {
        var next=event.getNewAboutToBeSetTarget();
        if (next!=null && is(event.getEntity()) && (next instanceof Player || is(next))) event.setCanceled(true);
    }
}
