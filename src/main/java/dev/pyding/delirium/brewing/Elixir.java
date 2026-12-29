package dev.pyding.delirium.brewing;

import dev.pyding.delirium.MagicDelirium;
import dev.pyding.delirium.effect.Adhesion;
import dev.pyding.delirium.effect.Flourish;
import dev.pyding.delirium.effect.Slumber;
import dev.pyding.delirium.mushroom.Kind;
import dev.pyding.delirium.mushroom.Thicket;
import dev.pyding.delirium.network.Lift;
import dev.pyding.delirium.network.Mark;
import dev.pyding.delirium.worldgen.Habitat;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import static dev.pyding.delirium.MagicDelirium.*;
import static dev.pyding.delirium.mushroom.Mycelium.*;

public final class Elixir extends Item {
    static final ResourceKey<DamageType> REFLECTION=ResourceKey.create(Registries.DAMAGE_TYPE,id("reflection"));
    public final Kind kind;
    public Elixir(Kind kind) {
        super(new Properties().stacksTo(16).component(MagicDelirium.STATS.get(),BrewStats.BASE).rarity(Rarity.RARE));
        this.kind = kind;
    }
    @Override public UseAnim getUseAnimation(ItemStack stack) { return Splash.color(kind)==0 ? UseAnim.DRINK : UseAnim.NONE; }
    @Override public int getUseDuration(ItemStack stack, LivingEntity living) { return 32; }
    @Override public InteractionResultHolder<ItemStack> use(Level l, Player p, InteractionHand hand) {
        int color=Splash.color(kind);
        if (color==0) return ItemUtils.startUsingInstantly(l,p,hand);
        var stack=p.getItemInHand(hand);
        Splash.toss(l,p,stack,color);
        return InteractionResultHolder.sidedSuccess(stack,l.isClientSide);
    }
    public static final String WARD = "ward", SHARE = "share";
    private static final String ADDITIVE = "magicdelirium.finish";

    ItemStack bottle(String finish) {
        var stack = new ItemStack(this);
        if (!finish.isEmpty()) CustomData.update(DataComponents.CUSTOM_DATA,stack,tag -> tag.putString(ADDITIVE,finish));
        return stack;
    }

    public static String finish(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getString(ADDITIVE);
    }

    private static final String DENSE="magicdelirium.concentrated";
    static boolean concentrated(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getBoolean(DENSE);
    }
    static void concentrate(ItemStack stack) { CustomData.update(DataComponents.CUSTOM_DATA,stack,tag -> tag.putBoolean(DENSE,true)); }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context,
                                          java.util.List<net.minecraft.network.chat.Component> tooltip, TooltipFlag flag) {
        String choice=finish(stack);
        if (WARD.equals(choice) || SHARE.equals(choice)) {
            boolean wider=SHARE.equals(choice) && (Splash.color(kind)!=0 || kind==Kind.CHILL);
            tooltip.add(tr(wider ? "wider" : choice).copy().withStyle(net.minecraft.ChatFormatting.GOLD));
        }
        if (concentrated(stack)) tooltip.add(tr("concentrate").copy().withStyle(net.minecraft.ChatFormatting.GOLD));
        tooltip.add(tr("tooltip."+kind.id()).copy().withStyle(net.minecraft.ChatFormatting.AQUA));
        if (kind==Kind.MINT && net.neoforged.fml.ModList.get().isLoaded("thaumaturge"))
            tooltip.add(tr("tooltip.goggles").copy().withStyle(net.minecraft.ChatFormatting.LIGHT_PURPLE));
    }

    @Override public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity e) {
        if (!(e instanceof Player p) || Splash.color(kind)!=0) return stack;
        if (level.isClientSide) return stack;
        drink(stack,p);
        stack.consume(1,p);
        return stack;
    }

    private static final String COLD=ID+".cold", COLD_END=ID+".coldEnd";
    public static final String REFLECT=ID+".reflect", HEAL=ID+".heal",
        SCAN=ID+".scan", GLOW=ID+".glow", GOLD=ID+".auditGold", AUDITED=ID+".auditUntil", GLUE=ID+".glue";

    void drink(ItemStack stack,Player p) {
        var level=(ServerLevel)p.level();
        var stats=BrewStats.of(stack);
        String choice=finish(stack);
        boolean share=SHARE.equals(choice);
        if (kind==Kind.CHILL) cool(level,p,stats.range(share?26:20),stats);
        else apply(p,stats);
        Flourish.potion(level,kind,p.position().add(0,1,0));
        if (WARD.equals(choice)) effect(p,MobEffects.ABSORPTION,stats.ticks(1200),1);
        if (share && kind!=Kind.CHILL) {
            double radius=stats.range(6);
            for (var other:level.players())
                if (other!=p && other.isAlive() && !other.isSpectator() && inRange(other,p.position(),radius))
                    apply(other,stats);
        }
    }

    private static boolean inRange(LivingEntity e,net.minecraft.world.phys.Vec3 center,double radius) {
        double dy=e.getY()-center.y;
        return e.distanceToSqr(center)+3*dy*dy<=radius*radius;
    }

    static <T extends LivingEntity> java.util.List<T> nearby(ServerLevel level,Class<T> type,
            net.minecraft.world.phys.Vec3 center,double radius,java.util.function.Predicate<T> valid) {
        java.util.function.Predicate<T> filter=e->e.isAlive() && inRange(e,center,radius) && valid.test(e);
        if (radius<=128) return level.getEntitiesOfClass(type,new net.minecraft.world.phys.AABB(center,center).inflate(radius,radius*.5,radius),filter);
        // A large stat must not trigger a scan over billions of empty chunk coordinates.
        var result=new java.util.ArrayList<T>();
        for (var e:level.getAllEntities()) if (type.isInstance(e) && filter.test(type.cast(e))) result.add(type.cast(e));
        return result;
    }

    private void cool(ServerLevel level,Player p,double radius,BrewStats stats) {
        Habitat.cool(level,p.blockPosition(),radius,false);
        for (var target:nearby(level,LivingEntity.class,p.position(),radius,e->!e.isSpectator())) {
            target.clearFire();
            if (target instanceof Blaze) target.hurt(level.damageSources().indirectMagic(p,p),stats.strength(10));
            if (target instanceof Player) {
                effect(target,MobEffects.FIRE_RESISTANCE,stats.ticks(1200),0);
                effect(target,MobEffects.DAMAGE_RESISTANCE,stats.ticks(1200),1);
                target.getPersistentData().putFloat(COLD,stats.strength(1));
                target.getPersistentData().putLong(COLD_END,level.getGameTime()+stats.ticks(1200));
            }
        }
    }

    private void apply(Player p,BrewStats stats) {
        var data=p.getPersistentData();
        switch (kind) {
            case PUFF -> Lift.start(p,stats.power(),stats.range(4),stats.ticks(400));
            case PRICKLE -> {
                data.putDouble(REFLECT,Math.max(0,(4d+stats.power())/10));
                effect(p,MIRROR,stats.ticks(1200),0);
            }
            case DOZE -> {
                data.putFloat(HEAL,stats.strength(1));
                effect(p,DREAM,stats.ticks(1200),0);
            }
            case MINT -> {
                data.putDouble(SCAN,stats.range(20));
                data.putInt(GOLD,Math.max(0,stats.power()));
                data.putInt(GLOW,Math.round(stats.strength(30)));
                effect(p,RADAR,stats.ticks(900),0);
            }
            default -> {}
        }
    }

    public static void auditDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof Mob mob) || !(mob.level() instanceof ServerLevel level)
            || !mob.hasEffect(MobEffects.GLOWING)
            || !level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOMOBLOOT)) return;
        var data=mob.getPersistentData();
        if (data.getLong(AUDITED)<=level.getGameTime()) return;
        // Protect against malformed item components spawning millions of entities.
        int gold=Math.min(data.getInt(GOLD),65536);
        while (gold>0) {
            var stack=new ItemStack(Items.GOLD_NUGGET,Math.min(gold,64));
            var drop=new net.minecraft.world.entity.item.ItemEntity(level,mob.getX(),mob.getY(),mob.getZ(),stack);
            drop.setDefaultPickUpDelay();
            event.getDrops().add(drop);
            gold-=stack.getCount();
        }
    }

    public static void tick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof net.minecraft.world.entity.item.ItemEntity item && item.level() instanceof ServerLevel server)
            Thicket.eat(server,item);
        if (!(event.getEntity() instanceof LivingEntity e)) return;
        if (e.level() instanceof ServerLevel server) {
            Mark.sync(e);
            Slumber.tick(server,e);
        }
        if (e instanceof Mob mob && !mob.level().isClientSide && !e.hasEffect(SLEEP)) {
            var fight=mob.getExistingDataOrNull(FIGHT);
            if (fight!=null) fight.tick(mob);
        }
        if (e.hasEffect(STUCK)) {
            var data=e.getPersistentData();
            Adhesion.tick(e,data.contains(GLUE)?data.getDouble(GLUE):.18);
        }
        if (!(e instanceof Player p) || !(p.level() instanceof ServerLevel l) || p.tickCount%20 != 0) return;
        if (p.hasEffect(DREAM) && p.isShiftKeyDown()) {
            p.heal(p.getPersistentData().contains(HEAL)?p.getPersistentData().getFloat(HEAL):1);
            effect(p,MobEffects.INVISIBILITY,30,0);
        }
        if (p.hasEffect(RADAR)) {
            // Power controls how long the outline remains after leaving the scan.
            var data=p.getPersistentData();
            double radius=data.contains(SCAN)?data.getDouble(SCAN):20;
            int ticks=data.contains(GLOW)?data.getInt(GLOW):30;
            int gold=data.contains(GOLD)?data.getInt(GOLD):1;
            long now=l.getGameTime();
            for (var mob:nearby(l,Mob.class,p.position(),radius,Mob::isAlive)) {
                if (ticks<=0) continue;
                effect(mob,MobEffects.GLOWING,ticks,0);
                var mark=mob.getPersistentData();
                if (mark.getLong(AUDITED)>now && mark.getInt(GOLD)>gold) continue;
                mark.putLong(AUDITED,now+ticks);
                mark.putInt(GOLD,gold);
            }
        }
    }

    public static void insulation(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof Player p) || !p.hasEffect(MobEffects.FIRE_RESISTANCE)) return;
        var resistance=p.getEffect(MobEffects.DAMAGE_RESISTANCE);
        var data=p.getPersistentData();
        if (resistance==null || resistance.getAmplifier()!=1 || data.getLong(COLD_END)<=p.level().getGameTime()) return;
        float factor=data.getFloat(COLD);
        if (factor!=1) event.addReductionModifier(
            net.neoforged.neoforge.common.damagesource.DamageContainer.Reduction.MOB_EFFECTS,
            (container,amount)->Math.min(container.getNewDamage(),amount*factor));
    }

    public static void reflect(LivingDamageEvent.Post event) {
        var source=event.getSource();
        if (source.is(DamageTypes.THORNS) || source.is(REFLECTION)) return;
        if (event.getEntity() instanceof Player p && !p.level().isClientSide && p.hasEffect(MIRROR)
            && event.getOriginalDamage()>0 && source.getEntity() instanceof LivingEntity attacker
            && attacker!=p && attacker.isAlive()
            && attacker.hurt(p.damageSources().source(REFLECTION,p),event.getOriginalDamage()*(p.getPersistentData().contains(REFLECT)?p.getPersistentData().getFloat(REFLECT):.5f)))
            Flourish.echo(attacker,Kind.PRICKLE,.8f);
    }
}
