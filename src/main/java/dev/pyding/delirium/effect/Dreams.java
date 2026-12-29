package dev.pyding.delirium.effect;

import dev.pyding.delirium.item.Hat;
import dev.pyding.delirium.mushroom.Kind;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.*;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.event.level.*;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import static dev.pyding.delirium.MagicDelirium.*;

/** A night in the sleeper's hat ends with one random dream. */
public final class Dreams {
    private static final String NEXT=ID+".nextDream", NIGHTMARE=ID+".nightmare";
    private static final int DAY=24000, LENGTH=12000;
    public static final List<Holder<MobEffect>> SWEET=List.of(HARVEST,GOLDEN,LABOUR,FEAST);
    private static final List<Item> TREASURE=List.of(Items.DIAMOND,Items.GOLDEN_APPLE,Items.NETHERITE_SCRAP,Items.TOTEM_OF_UNDYING,Items.HEART_OF_THE_SEA);

    public static void register(IEventBus bus) {
        bus.addListener(Dreams::allow);
        bus.addListener(Dreams::stay);
        bus.addListener(Dreams::morning);
        bus.addListener(Dreams::blocks);
        bus.addListener(Dreams::loot);
        bus.addListener((PlayerSpawnPhantomsEvent e) -> {
            if (Hat.worn(e.getEntity())==Kind.DOZE) e.setResult(PlayerSpawnPhantomsEvent.Result.DENY);
        });
        bus.addListener((PlayerTickEvent.Pre e) -> {
            var p=e.getEntity();
            if (!p.level().isClientSide && p.hasEffect(FEAST)) p.getFoodData().setExhaustion(0);
        });
    }

    private static void allow(CanPlayerSleepEvent event) {
        var problem=event.getProblem();
        if ((problem==Player.BedSleepingProblem.NOT_POSSIBLE_NOW || problem==Player.BedSleepingProblem.NOT_SAFE)
            && Hat.worn(event.getEntity())==Kind.DOZE) event.setProblem(null);
    }
    private static void stay(CanContinueSleepingEvent event) {
        if (event.getProblem()==Player.BedSleepingProblem.NOT_POSSIBLE_NOW && event.getEntity() instanceof Player p
            && Hat.worn(p)==Kind.DOZE) event.setContinueSleeping(true);
    }

    private static void morning(SleepFinishedTimeEvent event) {
        if (!(event.getLevel() instanceof ServerLevel l)) return;
        for (var p:List.copyOf(l.players())) if (p.isSleepingLongEnough() && Hat.worn(p)==Kind.DOZE) dream(l,p,l.random.nextInt(40));
    }

    /** Four good dreams at 22.5% each and a nightmare at 10%. */
    static void dream(ServerLevel l,ServerPlayer p,int roll) {
        var data=p.getPersistentData();
        if (data.getLong(NEXT)>l.getGameTime()) return;
        data.putLong(NEXT,l.getGameTime()+DAY);
        if (roll>=36 && l.getDifficulty()!=Difficulty.PEACEFUL && nightmare(l,p)) return;
        int pick=roll%SWEET.size();
        for (var old:SWEET) p.removeEffect(old);
        p.addEffect(new MobEffectInstance(SWEET.get(pick),LENGTH));
        if (SWEET.get(pick)==FEAST) {
            p.getFoodData().setFoodLevel(20);
            p.getFoodData().setSaturation(20);
        }
    }

    private static boolean nightmare(ServerLevel l,ServerPlayer p) {
        // Husks do not burn, and the dreamer always wakes up in daylight.
        var mob=EntityType.HUSK.create(l);
        if (mob==null) return false;
        for (int i=0;i<24;i++) {
            var at=p.blockPosition().offset(l.random.nextIntBetweenInclusive(-5,5),l.random.nextIntBetweenInclusive(-1,1),l.random.nextIntBetweenInclusive(-5,5));
            if (at.distSqr(p.blockPosition())<4 || !l.getBlockState(at.below()).isFaceSturdy(l,at.below(),net.minecraft.core.Direction.UP)) continue;
            mob.moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,l.random.nextFloat()*360,0);
            if (!l.noCollision(mob)) continue;
            mob.setCustomName(tr("dream.monster"));
            mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(40);
            mob.setHealth(40);
            mob.setPersistenceRequired();
            mob.getPersistentData().putBoolean(NIGHTMARE,true);
            mob.setTarget(p);
            return l.addFreshEntity(mob);
        }
        return false;
    }
    private static void loot(LivingDropsEvent event) {
        var e=event.getEntity();
        if (!e.getPersistentData().getBoolean(NIGHTMARE)) return;
        event.getDrops().add(new ItemEntity(e.level(),e.getX(),e.getY(),e.getZ(),
            new ItemStack(TREASURE.get(e.getRandom().nextInt(TREASURE.size())))));
    }

    private static boolean ripe(BlockState s) {
        return s.getBlock() instanceof CropBlock crop && crop.isMaxAge(s)
            || s.getBlock() instanceof NetherWartBlock && s.getValue(NetherWartBlock.AGE)==3
            || s.getBlock() instanceof CocoaBlock && s.getValue(CocoaBlock.AGE)==2;
    }

    /** The tool as the golden dream sees it, or null when the dream does not matter here. */
    static ItemStack lucky(Player p,BlockState state,ItemStack tool) {
        if (!p.hasEffect(GOLDEN) || !state.is(Tags.Blocks.ORES) || !(p.level() instanceof ServerLevel l)) return null;
        var enchantments=l.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        if (tool.getEnchantmentLevel(enchantments.getOrThrow(Enchantments.SILK_TOUCH))>0) return null;
        var fortune=enchantments.getOrThrow(Enchantments.FORTUNE);
        var copy=tool.copy();
        copy.enchant(fortune,tool.getEnchantmentLevel(fortune)+1);
        return copy;
    }

    private static void blocks(BlockDropsEvent event) {
        if (!(event.getBreaker() instanceof Player p)) return;
        var l=event.getLevel();
        var state=event.getState();
        var at=event.getPos();
        if (p.hasEffect(HARVEST) && ripe(state))
            for (var item:List.copyOf(event.getDrops())) event.getDrops().add(spawn(l,at,item.getItem().copy()));
        var tool=lucky(p,state,event.getTool());
        if (tool==null || event.getDrops().isEmpty()) return;
        event.getDrops().clear();
        for (var stack:Block.getDrops(state,l,at,event.getBlockEntity(),p,tool)) event.getDrops().add(spawn(l,at,stack));
    }
    private static ItemEntity spawn(ServerLevel l,net.minecraft.core.BlockPos p,ItemStack stack) {
        var item=new ItemEntity(l,p.getX()+.5,p.getY()+.4,p.getZ()+.5,stack);
        item.setDefaultPickUpDelay();
        return item;
    }
}
