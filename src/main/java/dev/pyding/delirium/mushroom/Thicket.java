package dev.pyding.delirium.mushroom;

import dev.pyding.delirium.effect.Slumber;
import dev.pyding.delirium.effect.Venom;
import dev.pyding.delirium.item.Hat;
import dev.pyding.delirium.worldgen.Habitat;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.Container;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.ZombifiedPiglin;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.*;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.level.BlockEvent;

import static dev.pyding.delirium.MagicDelirium.*;

public final class Thicket {
    private static final String MEAL=ID+".meal", SHAKEN=ID+".shaken";
    /** How much venom one prick leaves. */
    private static final int CHARGES=3;
    private static final EquipmentSlot[] ARMOR={EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET};

    public static void harvest(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel l) || !event.getState().is(Kind.PRICKLE.cap())
            || event.getPlayer().isCreative() || Hat.friend(event.getPlayer()) || !(l.getBlockEntity(event.getPos()) instanceof Mycelium root)) return;
        if (++root.hits<3) {
            root.setChanged();
            event.setCanceled(true);
            Mycelium.tell(event.getPlayer(),event.getPos(),Kind.PRICKLE,root.hits==1?"touch":"near");
            return;
        }
        if (!root.asleep(l)) sting(l,event.getPos(),event.getPlayer(),10);
    }

    static void sting(ServerLevel l, BlockPos p, LivingEntity e, int damage) {
        if (l.getBlockState(p).getValue(BlockStateProperties.WATERLOGGED)) return;
        if (l.isRainingAt(p.above())) damage/=2;
        int[] before=new int[ARMOR.length];
        for (int i=0;i<ARMOR.length;i++) {
            var armor=e.getItemBySlot(ARMOR[i]);
            if (armor.isDamageableItem()) before[i]=armor.getMaxDamage();
        }
        Slumber.hit(e);
        if (!e.hurt(l.damageSources().cactus(),damage)) return;
        if (l.getBlockEntity(p) instanceof Mycelium root) root.fx(l,Kind.PRICKLE,l.getGameTime());
        Mycelium.effect(e,NEEDLES.get(),240,0);
        Venom.add(e,CHARGES);
        if (l.getBlockEntity(p) instanceof Mycelium root && !root.infusion.isEmpty() && l.random.nextInt(100)<(root.boosted()?25:10))
            Spores.dose(l,p.getCenter(),null,root.infusion,e);
        int best=0;
        for (int i=0;i<ARMOR.length;i++) {
            if (before[i]==0) continue;
            var stack=e.getItemBySlot(ARMOR[i]);
            var slot=ARMOR[i];
            if (!stack.isEmpty()) stack.hurtAndBreak(32,e,owner -> owner.broadcastBreakEvent(slot));
            if (stack.isEmpty()) best=Math.max(best,before[i]);
        }
        if (best>0 && l.random.nextFloat()<Math.min(.95f,best/600f)) Habitat.grow(l,p,Kind.PRICKLE);
    }

    private static ItemStack find(Container inv) {
        for (int i=0;i<inv.getContainerSize();i++) {
            var stack=inv.getItem(i);
            if (stack.is(Items.GOLD_INGOT) || stack.is(Items.GOLD_NUGGET) || stack.is(Items.GOLD_BLOCK)) return stack;
        }
        return ItemStack.EMPTY;
    }
    private static ItemStack gold(LivingEntity e) {
        if (e instanceof Player player) return find(player.getInventory());
        if (e instanceof Piglin piglin) {
            var stack=find(piglin.getInventory());
            if (!stack.isEmpty()) return stack;
        }
        for (var slot:EquipmentSlot.values()) {
            var stack=e.getItemBySlot(slot);
            if (stack.is(Items.GOLD_INGOT) || stack.is(Items.GOLD_NUGGET) || stack.is(Items.GOLDEN_SWORD)
                || stack.is(Items.GOLDEN_AXE) || stack.is(Items.GOLDEN_HELMET) || stack.is(Items.GOLDEN_CHESTPLATE)
                || stack.is(Items.GOLDEN_LEGGINGS) || stack.is(Items.GOLDEN_BOOTS)) return stack;
        }
        return ItemStack.EMPTY;
    }

    static boolean steal(ServerLevel l, BlockPos p, LivingEntity e, Mycelium root) {
        boolean pig=e instanceof AbstractPiglin || e instanceof ZombifiedPiglin;
        boolean strong=root.boosted();
        // An enhanced one beats up everybody, with or without gold.
        if (!pig && !strong && !(e instanceof Player)) return false;
        var stack=gold(e);
        if (stack.isEmpty() && !pig && !strong) return false;
        if (pig) {
            var mob=(Mob)e;
            mob.getNavigation().moveTo(p.getX()+.5,p.getY(),p.getZ()+.5,1.2);
            if (mob.distanceToSqr(p.getCenter())<4) {
                mob.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                if (++root.hits>=3 && net.minecraftforge.event.ForgeEventFactory.getMobGriefingEvent(l,mob)) {
                    l.destroyBlock(p,true,mob);
                    return true;
                }
            }
        }
        Slumber.hit(e);
        if (!e.hurt(l.damageSources().magic(),strong?10:2)) return false;
        if (strong || !stack.isEmpty()) root.fx(l,Kind.MINT,l.getGameTime());
        if (e.isDeadOrDying() || stack.isEmpty()) return false;
        if (strong) { Stash.put(l,p,stack.split(1)); return false; }
        var item=new ItemEntity(l,e.getX(),e.getY()+.7,e.getZ(),stack.split(1));
        item.setPickUpDelay(12);
        item.setTarget(item.getUUID());
        item.getPersistentData().putLong(MEAL,p.asLong());
        l.addFreshEntity(item);
        return false;
    }

    /** An enhanced greedy mushroom empties the pockets of every mob once, before the first blow. */
    static void shake(ServerLevel l,BlockPos p,Mob mob,Mycelium root) {
        var data=mob.getPersistentData();
        if (data.getBoolean(SHAKEN) || dev.pyding.delirium.effect.Allies.is(mob) || mob.isBaby()
            || mob.getType().is(net.minecraftforge.common.Tags.EntityTypes.BOSSES)
            || !l.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOMOBLOOT)) return;
        data.putBoolean(SHAKEN,true);
        var table=l.getServer().getLootData().getLootTable(mob.getLootTable());
        var params=new LootParams.Builder(l).withParameter(LootContextParams.THIS_ENTITY,mob)
            .withParameter(LootContextParams.ORIGIN,mob.position())
            .withParameter(LootContextParams.DAMAGE_SOURCE,l.damageSources().magic()).create(LootContextParamSets.ENTITY);
        table.getRandomItems(params,stack -> Stash.put(l,p,stack));
        mob.animateHurt(0);
        root.fx(l,Kind.MINT,l.getGameTime());
        l.sendParticles(ParticleTypes.HAPPY_VILLAGER,mob.getX(),mob.getY(.6),mob.getZ(),8,.3,.3,.3,.01);
    }

    public static void eat(ServerLevel l,ItemEntity drop) {
        if (drop.tickCount<6 || drop.tickCount>10 || !drop.getPersistentData().contains(MEAL)) return;
        var p=BlockPos.of(drop.getPersistentData().getLong(MEAL));
        if (!l.hasChunkAt(p) || !l.getBlockState(p).is(Kind.MINT.cap())) { drop.setTarget(null); return; }
        Vec3 delta=p.getCenter().subtract(drop.position());
        drop.setDeltaMovement(delta.scale(1.0/(11-drop.tickCount)));
        drop.hurtMarked=true;
        if (drop.tickCount==10) {
            drop.discard();
            l.playSound(null,p,SoundEvents.GENERIC_EAT,SoundSource.BLOCKS,1,1);
            l.sendParticles(ParticleTypes.HAPPY_VILLAGER,p.getX()+.5,p.getY()+.7,p.getZ()+.5,8,.2,.2,.2,.01);
            if (l.random.nextInt(20)==0) Habitat.grow(l,p,Kind.MINT);
        }
    }
}



