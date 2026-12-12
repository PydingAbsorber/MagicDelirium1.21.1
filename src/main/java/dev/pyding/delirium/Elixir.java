package dev.pyding.delirium;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.damagesource.*;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import static dev.pyding.delirium.Magic.*;
import static dev.pyding.delirium.Mycelium.*;

final class Elixir extends Item {
    static final ResourceKey<DamageType> REFLECTION=ResourceKey.create(Registries.DAMAGE_TYPE,id("reflection"));
    final Kind kind;
    Elixir(Kind kind) {
        super(new Properties().stacksTo(1).rarity(Rarity.RARE));
        this.kind = kind;
    }
    @Override public UseAnim getUseAnimation(ItemStack stack) { return Splash.color(kind)==0 ? UseAnim.DRINK : UseAnim.NONE; }
    @Override public int getUseDuration(ItemStack stack, LivingEntity living) { return 32; }
    @Override public InteractionResultHolder<ItemStack> use(Level l, Player p, InteractionHand hand) {
        int color=Splash.color(kind);
        return color==0 ? ItemUtils.startUsingInstantly(l,p,hand) : Splash.toss(l,p,hand,color);
    }
    static final String WARD = "ward", SHARE = "share";
    private static final String ADDITIVE = "magicdelirium.finish";

    ItemStack bottle(String finish) {
        var stack = new ItemStack(this);
        if (!finish.isEmpty()) CustomData.update(DataComponents.CUSTOM_DATA,stack,tag -> tag.putString(ADDITIVE,finish));
        return stack;
    }

    static String finish(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getString(ADDITIVE);
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context,
                                          java.util.List<net.minecraft.network.chat.Component> tooltip, TooltipFlag flag) {
        String choice=finish(stack);
        if (WARD.equals(choice) || SHARE.equals(choice)) {
            boolean wider=SHARE.equals(choice) && (Splash.color(kind)!=0 || kind==Kind.CHILL);
            tooltip.add(tr(wider ? "wider" : choice).copy().withStyle(net.minecraft.ChatFormatting.GOLD));
        }
        tooltip.add(tr("brief."+kind.id()).copy().withStyle(net.minecraft.ChatFormatting.AQUA));
    }

    @Override public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity e) {
        if (!(e instanceof Player p) || Splash.color(kind)!=0) return stack;
        if (!level.isClientSide) {
            String choice=finish(stack);
            if (kind==Kind.CHILL) cool(level,p,SHARE.equals(choice)?26:20);
            else apply(p);
            if (WARD.equals(choice)) effect(p,MobEffects.ABSORPTION,1200,1);
            if (SHARE.equals(choice) && kind!=Kind.CHILL) {
                for (Player other : level.players()) {
                    if (other!=p && other.isAlive() && !other.isSpectator() && p.distanceToSqr(other)<=36) apply(other);
                }
            }
        }
        return p.hasInfiniteMaterials() ? stack : new ItemStack(Items.GLASS_BOTTLE);
    }

    private void cool(Level level, Player p, int radius) {
        Habitat.cool((ServerLevel)level,p.blockPosition(),radius,false);
        for (var target:level.getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(radius),
                e -> e.isAlive() && !e.isSpectator() && e.distanceToSqr(p)<=radius*radius)) {
            target.clearFire();
            if (target instanceof Blaze) target.hurt(level.damageSources().indirectMagic(p,p),10);
            if (target instanceof Player) {
                effect(target,MobEffects.FIRE_RESISTANCE,1200,0);
                effect(target,MobEffects.DAMAGE_RESISTANCE,1200,1);
            }
        }
    }

    private void apply(Player p) {
        switch (kind) {
            case PUFF -> {
                Lift.launch(p);
                effect(p,MobEffects.SLOW_FALLING,400,0);
                effect(p,SECOND_WIND,400,0);
            }
            case PRICKLE -> effect(p,MIRROR,1200,0);
            case DOZE -> effect(p,DREAM,1200,0);
            case MINT -> effect(p,RADAR,900,0);
            default -> {}
        }
    }

    static boolean flies(LivingEntity e) {
        return e instanceof FlyingMob || e instanceof net.minecraft.world.entity.animal.FlyingAnimal
            || e instanceof Blaze || e instanceof net.minecraft.world.entity.ambient.Bat
            || e instanceof net.minecraft.world.entity.monster.Vex || e instanceof net.minecraft.world.entity.monster.breeze.Breeze
            || e instanceof net.minecraft.world.entity.boss.wither.WitherBoss || e instanceof net.minecraft.world.entity.monster.Phantom
            || e.isFallFlying() || e instanceof Player p && p.getAbilities().flying;
    }

    static void tick(EntityTickEvent.Post event) {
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
            e.setSprinting(false);
            var v=e.getDeltaMovement();
            boolean falling=flies(e) && !e.onGround();
            if (e instanceof Mob m) {
                m.getNavigation().stop();
                m.setSpeed(0);
                m.setZza(0);
                m.setXxa(0);
            }
            e.setDeltaMovement(v.x*.18,falling?Math.min(-.35,v.y-.08):v.y,v.z*.18);
            if (falling && !e.level().isClientSide) e.hurtMarked=true;
        }
        if (!(e instanceof Player p) || !(p.level() instanceof ServerLevel l) || p.tickCount%20 != 0) return;
        if (p.hasEffect(DREAM) && p.isShiftKeyDown()) {
            p.heal(1);
            effect(p,MobEffects.INVISIBILITY,30,0);
        }
        if (p.hasEffect(RADAR)) for (var mob : l.getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(20), m -> p.distanceToSqr(m)<=400))
            effect(mob,MobEffects.GLOWING,30,0);
    }

    static void reflect(LivingDamageEvent.Post event) {
        var source=event.getSource();
        if (source.is(DamageTypes.THORNS) || source.is(REFLECTION)) return;
        if (event.getEntity() instanceof Player p && !p.level().isClientSide && p.hasEffect(MIRROR)
            && event.getOriginalDamage()>0 && source.getEntity() instanceof LivingEntity attacker
            && attacker!=p && attacker.isAlive())
            attacker.hurt(p.damageSources().source(REFLECTION,p),event.getOriginalDamage()*.5f);
    }
}
