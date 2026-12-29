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

    /** What the stats of this very bottle come to: the effect, the area in blocks and the time in seconds. */
    public static net.minecraft.network.chat.Component gains(ItemStack stack) {
        var kind=((Elixir)stack.getItem()).kind;
        var s=BrewStats.of(stack);
        boolean share=SHARE.equals(finish(stack));
        Object[] power=switch (kind) {
            case ZOMBIUM -> new Object[]{percent(s.strength(1))};
            case SNOT -> new Object[]{percent(1-s.drag())};
            case FUSE -> new Object[]{s.boom()};
            case CHILL -> new Object[]{percent(s.shield())};
            case PUFF -> new Object[]{s.jumps()};
            case PRICKLE -> new Object[]{percent(s.reflection())};
            case HICCUP -> new Object[]{Math.round(s.strength(12))};
            case DOZE -> new Object[]{number(s.strength(1))};
            case MINT -> new Object[]{s.gold()};
            case WICK -> new Object[]{s.burn(),s.wither()};
        };
        double range=switch (kind) {
            case CHILL -> s.range(share?26:20);
            case MINT -> s.range(20);
            case PUFF -> s.range(4);
            case PRICKLE,DOZE -> share?s.range(6):-1;
            default -> s.range(share?15:9);
        };
        int ticks=switch (kind) {
            case ZOMBIUM -> s.ticks(160,1200);
            case SNOT -> s.ticks(200,1200);
            case FUSE -> -1;
            case HICCUP -> s.ticks(60,200);
            case WICK -> s.ticks(200,600);
            case PUFF -> s.ticks(400);
            case MINT -> s.ticks(900);
            default -> s.ticks(1200);
        };
        var line=net.minecraft.network.chat.Component.empty().append(tr("gain."+kind.id(),power).copy().withStyle(net.minecraft.ChatFormatting.GOLD));
        if (range>=0) line.append("  ").append(tr(kind==Kind.PUFF?"gain.height":"gain.range",number(range)).copy().withStyle(net.minecraft.ChatFormatting.GREEN));
        if (ticks>=0) line.append("  ").append(tr("gain.time",Math.round(ticks/20d)).copy().withStyle(net.minecraft.ChatFormatting.LIGHT_PURPLE));
        return line;
    }
    private static long percent(double share) { return Math.round(100*share); }
    private static String number(double value) {
        long tenths=Math.round(10*value);
        return tenths%10==0?String.valueOf(tenths/10):tenths/10+"."+tenths%10;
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
            if (target instanceof Blaze) target.hurt(level.damageSources().indirectMagic(p,p),stats.bonus(10,5));
            if (target instanceof Player) {
                effect(target,MobEffects.FIRE_RESISTANCE,stats.ticks(1200),0);
                effect(target,MobEffects.DAMAGE_RESISTANCE,stats.ticks(1200),1);
                target.getPersistentData().putFloat(COLD,(float)(stats.shield()/.4));
                target.getPersistentData().putLong(COLD_END,level.getGameTime()+stats.ticks(1200));
            }
        }
    }

    private void apply(Player p,BrewStats stats) {
        var data=p.getPersistentData();
        switch (kind) {
            case PUFF -> Lift.start(p,stats.jumps(),stats.range(4),stats.ticks(400));
            case PRICKLE -> {
                data.putDouble(REFLECT,stats.reflection());
                effect(p,MIRROR,stats.ticks(1200),0);
            }
            case DOZE -> {
                data.putFloat(HEAL,stats.strength(1));
                effect(p,DREAM,stats.ticks(1200),0);
            }
            case MINT -> {
                data.putDouble(SCAN,stats.range(20));
                data.putInt(GOLD,stats.gold());
                data.putInt(GLOW,Math.round(stats.strength(30)));
                effect(p,RADAR,stats.ticks(900),0);
            }
            default -> {}
        }
    }

    private static void bounty(LivingDropsEvent event,Item gold,int count) {
        var e=event.getEntity();
        for (;count>0;count-=64) {
            var drop=new net.minecraft.world.entity.item.ItemEntity(e.level(),e.getX(),e.getY(),e.getZ(),new ItemStack(gold,Math.min(count,64)));
            drop.setDefaultPickUpDelay();
            event.getDrops().add(drop);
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
        // Nine nuggets make an ingot, nine ingots make a block.
        bounty(event,Items.GOLD_BLOCK,gold/81);
        bounty(event,Items.GOLD_INGOT,gold%81/9);
        bounty(event,Items.GOLD_NUGGET,gold%9);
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
