package dev.pyding.delirium.effect;

import dev.pyding.delirium.item.Hat;
import dev.pyding.delirium.mushroom.Kind;
import java.util.List;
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
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.common.Tags;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.player.*;
import net.minecraftforge.event.level.*;
import net.minecraftforge.event.TickEvent;

import static dev.pyding.delirium.MagicDelirium.*;

/** A night in the sleeper's hat ends with one random dream. */
public final class Dreams {
    private static final String NEXT=ID+".nextDream", NIGHTMARE=ID+".nightmare";
    private static final int DAY=24000, LENGTH=12000;
    public static final List<java.util.function.Supplier<MobEffect>> SWEET=List.of(HARVEST,GOLDEN,LABOUR,FEAST);
    private static final List<Item> TREASURE=List.of(Items.DIAMOND,Items.GOLDEN_APPLE,Items.NETHERITE_SCRAP,Items.TOTEM_OF_UNDYING,Items.HEART_OF_THE_SEA);

    public static void register(IEventBus bus) {
        bus.addListener(Dreams::allow);
        bus.addListener(Dreams::morning);
        bus.addListener(Dreams::dig);
        bus.addListener(Dreams::loot);
        bus.addListener((PlayerSpawnPhantomsEvent e) -> {
            if (Hat.worn(e.getEntity())==Kind.DOZE) e.setResult(net.minecraftforge.eventbus.api.Event.Result.DENY);
        });
        bus.addListener((TickEvent.PlayerTickEvent e) -> {
            var p=e.player;
            if (e.phase==TickEvent.Phase.START && !p.level().isClientSide && p.hasEffect(FEAST.get())) p.getFoodData().setExhaustion(0);
        });
    }

    /** Covers both lying down and staying in bed. QuietNightMixin deals with monsters nearby. */
    private static void allow(SleepingTimeCheckEvent event) {
        if (Hat.worn(event.getEntity())==Kind.DOZE) event.setResult(net.minecraftforge.eventbus.api.Event.Result.ALLOW);
    }

    private static void dig(PlayerEvent.BreakSpeed event) {
        if (event.getEntity().hasEffect(LABOUR.get())) event.setNewSpeed(event.getNewSpeed()*1.3f);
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
        for (var old:SWEET) p.removeEffect(old.get());
        p.addEffect(new MobEffectInstance(SWEET.get(pick).get(),LENGTH));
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
        if (!p.hasEffect(GOLDEN.get()) || !state.is(Tags.Blocks.ORES) || p.level().isClientSide) return null;
        if (tool.getEnchantmentLevel(Enchantments.SILK_TOUCH)>0) return null;
        var copy=tool.copy();
        var enchantments=EnchantmentHelper.getEnchantments(copy);
        enchantments.put(Enchantments.BLOCK_FORTUNE,tool.getEnchantmentLevel(Enchantments.BLOCK_FORTUNE)+1);
        EnchantmentHelper.setEnchantments(enchantments,copy);
        return copy;
    }

    /** What a dreamer digs up, or null when no dream matters here. */
    public static List<ItemStack> harvest(ServerLevel l,net.minecraft.core.BlockPos at,BlockState state,
                                          net.minecraft.world.level.block.entity.BlockEntity contents,Player p,ItemStack tool) {
        boolean twice=p.hasEffect(HARVEST.get()) && ripe(state);
        var lucky=lucky(p,state,tool);
        if (!twice && lucky==null) return null;
        var drops=new java.util.ArrayList<ItemStack>();
        for (var stack:Block.getDrops(state,l,at,contents,p,lucky==null?tool:lucky)) {
            drops.add(stack);
            if (twice) drops.add(stack.copy());
        }
        return drops;
    }
}
