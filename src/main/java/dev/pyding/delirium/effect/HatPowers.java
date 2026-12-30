package dev.pyding.delirium.effect;

import dev.pyding.delirium.item.Hat;
import dev.pyding.delirium.mushroom.*;
import dev.pyding.delirium.worldgen.Habitat;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.tags.*;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.memory.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.*;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.common.*;
import net.minecraftforge.event.ItemAttributeModifierEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.TickEvent;

import static dev.pyding.delirium.MagicDelirium.*;

/** What an infused mushroom hat does for its owner. */
public final class HatPowers {
    private static final String HEATED=ID+".heatAt", FED=ID+".fireAt", RUN=ID+".run", AIR=ID+".air", SHELL=ID+".shellAt", BLAST=ID+".blastAt",
        NAP=ID+".napAt", AIMED=ID+".aimed", KEPT=ID+".keptHat", ICED=ID+".icedAI";
    private static final UUID WIND=UUID.fromString("7d0a5c52-0f3e-4b57-9c11-2b8d6a4e9f01"),
        STRETCH=UUID.fromString("7d0a5c52-0f3e-4b57-9c11-2b8d6a4e9f02"), STEP=UUID.fromString("7d0a5c52-0f3e-4b57-9c11-2b8d6a4e9f03");
    private static final int BLAST_RADIUS=2, MAX_HEAT=10;
    /** A run gains one percent of speed every tick and loses it three times as fast. */
    private static final int GUST=60, CALM=3;
    private static boolean blasting;

    public static void register(IEventBus bus) {
        bus.addListener(HatPowers::attributes);
        bus.addListener(HatPowers::tick);
        bus.addListener(HatPowers::brittle);
        bus.addListener(EventPriority.LOW,HatPowers::incoming);
        bus.addListener(EventPriority.LOW,HatPowers::cushion);
        bus.addListener(EventPriority.LOW,HatPowers::pay);
        bus.addListener(EventPriority.LOWEST,HatPowers::damaged);
        bus.addListener(HatPowers::target);
        bus.addListener(HatPowers::seen);
        bus.addListener(HatPowers::digest);
        bus.addListener(HatPowers::eaten);
        bus.addListener(EventPriority.LOWEST,HatPowers::mine);
        bus.addListener(EventPriority.HIGHEST,HatPowers::keep);
        bus.addListener(HatPowers::respawn);
    }

    private static List<Mob> enemies(ServerLevel l,Vec3 at,double radius) {
        return l.getEntitiesOfClass(Mob.class,new AABB(at,at).inflate(radius),
            m -> m instanceof Enemy && m.isAlive() && !Allies.is(m) && m.distanceToSqr(at)<=radius*radius);
    }
    private static boolean boss(LivingEntity e) { return e.getType().is(Tags.EntityTypes.BOSSES); }

    private static void attributes(ItemAttributeModifierEvent event) {
        if (event.getSlotType()!=EquipmentSlot.HEAD) return;
        var kind=Hat.kind(event.getItemStack());
        if (kind==Kind.SNOT) {
            var reach=new AttributeModifier(STRETCH,"hat_reach",2,AttributeModifier.Operation.ADDITION);
            event.addModifier(ForgeMod.BLOCK_REACH.get(),reach);
            event.addModifier(ForgeMod.ENTITY_REACH.get(),reach);
        } else if (kind==Kind.PUFF)
            event.addModifier(ForgeMod.STEP_HEIGHT_ADDITION.get(),new AttributeModifier(STEP,"hat_step",.4,AttributeModifier.Operation.ADDITION));
    }

    // ---- every tick

    private static void tick(TickEvent.PlayerTickEvent event) {
        var p=event.player;
        if (event.phase!=TickEvent.Phase.END || !p.isAlive() || p.isSpectator()) return;
        // Both sides: the client moves its own player.
        aloft(p);
        Updraft.ride(p);
        if (!(p.level() instanceof ServerLevel l)) return;
        Hat.eat(p);
        var kind=Hat.worn(p);
        run(p,kind==Kind.PUFF);
        if (kind!=Kind.WICK && p.hasEffect(OVERHEAT.get())) p.removeEffect(OVERHEAT.get());
        if (kind==null) return;
        switch (kind) {
            case SNOT -> pull(l,p);
            case WICK -> glow(l,p);
            case ZOMBIUM -> {
                if (p.tickCount%20!=0) return;
                for (var mob:enemies(l,p.position(),24)) if (mob.getTarget()==p && calm(mob,p)) forget(mob);
            }
            case DOZE -> { if (p.tickCount%5==0) for (var mob:enemies(l,p.position(),24)) notice(l,mob,p); }
            default -> {}
        }
    }

    private static void run(Player p,boolean wind) {
        var data=p.getPersistentData();
        int time=data.getInt(RUN);
        if (!wind && time==0) return;
        boolean running=wind && p.isSprinting() && !p.isPassenger() && !p.isFallFlying() && !p.isSwimming();
        boolean flying=wind && soars(p) && dev.pyding.delirium.effect.Motion.of(p).lengthSqr()>.01;
        int next=!wind?0:running || flying?Math.min(GUST,time+1):Math.max(0,time-CALM);
        data.putInt(RUN,next);
        // The vanilla price of a sprint is 0.1 exhaustion per metre.
        if (running && !p.getAbilities().flying) {
            var food=p.getFoodData();
            double step=Math.min(2,dev.pyding.delirium.effect.Motion.of(p).horizontalDistance());
            food.setExhaustion((float)Math.max(0,food.getExhaustionLevel()-.1*step));
        }
        var speed=p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed==null) return;
        if (next==0) speed.removeModifier(WIND);
        else if (next!=time || speed.getModifier(WIND)==null) {
            speed.removeModifier(WIND);
            speed.addTransientModifier(new AttributeModifier(WIND,"hat_wind",next/100.0,AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
    }

    /** Counts ticks off the ground. Jetpacks and other gadgets never tell anyone that they fly. */
    private static void aloft(Player p) {
        if (Hat.worn(p)!=Kind.PUFF) return;
        var data=p.getPersistentData();
        boolean ground=p.onGround() || p.isPassenger() || p.isInWaterOrBubble() || p.isInLava() || p.onClimbable();
        int air=data.getInt(AIR), next=ground?0:Math.min(20,air+1);
        if (next!=air) data.putInt(AIR,next);
    }
    /** A jump ends sooner, and a fall is faster than this. */
    private static boolean hovers(Player p) {
        return p.getPersistentData().getInt(AIR)>=20 && dev.pyding.delirium.effect.Motion.of(p).y>-.25;
    }
    private static boolean soars(Player p) {
        var mount=p.getVehicle();
        if (mount!=null) return mount.getControllingPassenger()==p && !mount.onGround() && !mount.isInWaterOrBubble()
            && (mount.isNoGravity() || mount instanceof net.minecraft.world.entity.animal.FlyingAnimal);
        return p.getAbilities().flying || p.isFallFlying() || hovers(p);
    }
    /** Ground speed is an attribute, but every kind of flight has its own physics. The wind stretches the step instead. */
    public static Vec3 gust(Entity e,Vec3 step) {
        var pilot=e instanceof Player p?p:e.getControllingPassenger() instanceof Player p?p:null;
        if (pilot==null || pilot.isSpectator() || pilot.isSwimming() || Hat.worn(pilot)!=Kind.PUFF || pilot.getRootVehicle()!=e || !soars(pilot)) return step;
        var wind=pilot.getAttribute(Attributes.MOVEMENT_SPEED).getModifier(WIND);
        if (wind==null) return step;
        double more=1+wind.getAmount();
        // Without wings only the way forward grows, so jumps and lifts keep their height.
        boolean wings=e!=pilot || pilot.getAbilities().flying || pilot.isFallFlying();
        return step.multiply(more,wings?more:1,more);
    }

    /** At full speed the wind carries a runner over water. The modifier is synced, so both sides agree. */
    public static boolean skims(LivingEntity e) {
        if (!(e instanceof Player p) || !p.isSprinting() || Hat.worn(p)!=Kind.PUFF) return false;
        var wind=p.getAttribute(Attributes.MOVEMENT_SPEED).getModifier(WIND);
        return wind!=null && wind.getAmount()>.59;
    }

    private static void pull(ServerLevel l,Player p) {
        var chest=p.position().add(0,.6,0);
        for (var item:l.getEntitiesOfClass(ItemEntity.class,p.getBoundingBox().inflate(Hat.REACH),
                i -> i.isAlive() && !i.hasPickUpDelay() && !i.getPersistentData().contains("PreventRemoteMovement"))) {
            var way=chest.subtract(item.position());
            double distance=way.length();
            if (distance>Hat.REACH || distance<.3 || !room(p,item.getItem())) continue;
            item.setDeltaMovement(way.scale(Math.min(.55,.15+.4/distance)/distance));
            item.hasImpulse=true;
        }
    }
    private static boolean room(Player p,ItemStack stack) {
        var bag=p.getInventory();
        return bag.getFreeSlot()>=0 || bag.getSlotWithRemainingSpace(stack)>=0;
    }

    private static void glow(ServerLevel l,Player p) {
        int heat=heat(p);
        if (heat>0 && p.tickCount%(24-2*heat)==0)
            l.sendParticles(ParticleTypes.FLAME,p.getX(),p.getY()+1,p.getZ(),heat==MAX_HEAT?4:1,.3,.5,.3,.01);
    }

    // ---- being hurt

    /** Ice is brittle: whoever is frozen takes half as much again. */
    private static void brittle(LivingHurtEvent event) {
        if (event.getEntity().hasEffect(FROST.get()) && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY))
            event.setAmount(event.getAmount()*1.5f);
    }
    private static void incoming(LivingAttackEvent event) {
        if (!(event.getEntity() instanceof Player p) || !(p.level() instanceof ServerLevel l)) return;
        var source=event.getSource();
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        var kind=Hat.worn(p);
        if (kind==null) return;
        switch (kind) {
            case WICK -> {
                int heat=heat(p);
                if (heat==0 || !source.is(DamageTypes.IN_FIRE) && !source.is(DamageTypes.ON_FIRE)
                    && !source.is(DamageTypes.HOT_FLOOR)) return;
                event.setCanceled(true);
                // Heat is the fuel: one level a second turns fire into one point of health.
                var data=p.getPersistentData();
                if (data.getLong(FED)>l.getGameTime()) return;
                data.putLong(FED,l.getGameTime()+20);
                p.heal(1);
                heat(p,heat-1,p.getEffect(OVERHEAT.get()).getDuration());
            }
            case CHILL -> {
                var data=p.getPersistentData();
                long now=l.getGameTime();
                // A blow swallowed by the hurt cooldown must not waste the shell.
                if (event.getAmount()<3 || data.getLong(SHELL)>now || p.invulnerableTime>10 || p.getAbilities().instabuild) return;
                event.setCanceled(true);
                data.putLong(SHELL,now+120);
                p.getCooldowns().addCooldown(HAT.get(),120);
                l.sendParticles(ParticleTypes.SNOWFLAKE,p.getX(),p.getY()+1,p.getZ(),40,.5,.8,.5,.05);
                l.playSound(null,p.getX(),p.getY(),p.getZ(),SoundEvents.GLASS_BREAK,SoundSource.PLAYERS,1,1.4f);
                if (source.getEntity() instanceof LivingEntity attacker && attacker!=p) freeze(attacker,60);
            }
            default -> {}
        }
    }

    private static void cushion(LivingHurtEvent event) {
        if (event.getSource().is(DamageTypeTags.IS_EXPLOSION) && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)
            && event.getEntity() instanceof Player p && Hat.worn(p)==Kind.FUSE) event.setAmount(event.getAmount()*.2f);
    }

    public static void freeze(LivingEntity e,int ticks) {
        if (boss(e)) return;
        Mycelium.effect(e,FROST.get(),ticks,0);
        if (!e.hasEffect(FROST.get())) return;
        Mycelium.effect(e,MobEffects.MOVEMENT_SLOWDOWN,ticks,9);
        e.setTicksFrozen(Math.max(e.getTicksFrozen(),e.getTicksRequiredToFreeze()+ticks));
        if (e instanceof Mob mob && !mob.isNoAi()) {
            mob.setNoAi(true);
            mob.getPersistentData().putBoolean(ICED,true);
        }
    }
    /** Woken while frozen: the ice now decides when the mob moves again. */
    static void keepFrozen(LivingEntity e) { e.getPersistentData().putBoolean(ICED,true); }
    static void thaw(LivingEntity e) {
        if (!(e instanceof Mob mob) || mob.level().isClientSide || !mob.isNoAi() || mob.hasEffect(FROST.get())
            || !mob.getPersistentData().getBoolean(ICED) || mob.hasEffect(SLEEP.get())) return;
        mob.getPersistentData().remove(ICED);
        mob.setNoAi(false);
    }

    /** A greedy hat pays for up to half of a blow: one nugget for two points of damage. */
    private static void pay(LivingDamageEvent event) {
        if (!(event.getEntity() instanceof Player p) || p.level().isClientSide || Hat.worn(p)!=Kind.MINT
            || p.getAbilities().instabuild || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        float half=event.getAmount()/2;
        if (half<=0) return;
        // Even a scratch costs a whole nugget, otherwise most blows would pass for free.
        int price=spend(p,(int)Math.min(4096,Math.ceil(half/2-1e-4)));
        if (price==0) return;
        float saved=Math.min(half,2*price);
        event.setAmount(event.getAmount()-saved);
        p.level().playSound(null,p.getX(),p.getY(),p.getZ(),SoundEvents.CHAIN_BREAK,SoundSource.PLAYERS,.8f,1.6f);
        ((ServerLevel)p.level()).sendParticles(Flourish.motes.get(Kind.MINT).get(),p.getX(),p.getY()+1,p.getZ(),12,.4,.6,.4,.05);
    }
    private static int spend(Player p,int want) {
        int paid=0;
        var bag=p.getInventory();
        for (int worth:new int[]{1,9,81}) {
            var coin=worth==1?Items.GOLD_NUGGET:worth==9?Items.GOLD_INGOT:Items.GOLD_BLOCK;
            for (int i=0;i<bag.getContainerSize() && paid<want;i++) {
                var stack=bag.getItem(i);
                while (stack.is(coin) && paid<want) {
                    stack.shrink(1);
                    int change=Math.max(0,worth-(want-paid));
                    paid+=worth-change;
                    if (change>=9) bag.placeItemBackInInventory(new ItemStack(Items.GOLD_INGOT,change/9));
                    if (change%9>0) bag.placeItemBackInInventory(new ItemStack(Items.GOLD_NUGGET,change%9));
                }
            }
        }
        return paid;
    }

    // ---- hitting

    /** The chance in percent to pass on the potion in the hat: 10, and 10 more for every grown thorn mushroom nearby. */
    static int infect(ServerLevel l,Player p) {
        int[] chance={10};
        Habitat.nearby(l,p.blockPosition(),Hat.REACH,root -> {
            var s=root.getBlockState();
            if (s.is(Kind.PRICKLE.cap()) && s.getValue(Cap.AGE)==2) chance[0]+=10;
        });
        return Math.min(100,chance[0]);
    }

    private static void damaged(LivingDamageEvent event) {
        var source=event.getSource();
        // Only real swings count. Waves and potions must not feed themselves.
        if (event.getAmount()<=0 || !(event.getEntity().level() instanceof ServerLevel l) || !source.is(DamageTypes.PLAYER_ATTACK)
            || !(source.getDirectEntity() instanceof Player p) || event.getEntity()==p) return;
        var victim=event.getEntity();
        var kind=Hat.worn(p);
        if (kind==null) return;
        switch (kind) {
            case WICK -> stoke(l,p,victim);
            case PRICKLE -> {
                var dose=Hat.dose(p.getItemBySlot(EquipmentSlot.HEAD));
                if (dose.isEmpty() || victim.getHealth()<=event.getAmount() || l.random.nextInt(100)>=infect(l,p)) return;
                Spores.dose(l,p.position(),p,dose,victim);
                l.playSound(null,victim.getX(),victim.getY(),victim.getZ(),SoundEvents.SPLASH_POTION_BREAK,SoundSource.PLAYERS,.6f,1.3f);
            }
            default -> {}
        }
    }

    /** Heat lives in the level of the effect: one level per blow, and all of it fades 10 seconds after the last one. */
    private static int heat(Player p) {
        var effect=p.getEffect(OVERHEAT.get());
        return effect==null?0:effect.getAmplifier()+1;
    }
    private static void heat(Player p,int heat,int ticks) {
        p.removeEffect(OVERHEAT.get());
        if (heat>0 && ticks>0) p.addEffect(new MobEffectInstance(OVERHEAT.get(),ticks,heat-1,false,false,true));
    }

    private static void stoke(ServerLevel l,Player p,LivingEntity victim) {
        // One swing with a sweep is one portion of heat.
        var data=p.getPersistentData();
        if (data.getLong(HEATED)==l.getGameTime()) return;
        data.putLong(HEATED,l.getGameTime());
        int heat=heat(p);
        if (heat<MAX_HEAT) {
            heat(p,heat+1,200);
            if (heat+1==MAX_HEAT) l.playSound(null,p.getX(),p.getY(),p.getZ(),SoundEvents.FIRECHARGE_USE,SoundSource.PLAYERS,1,.8f);
            return;
        }
        heat(p,0,0);
        var look=p.getLookAngle();
        var from=p.getEyePosition();
        for (int i=1;i<=5;i++) {
            var at=from.add(look.scale(i));
            l.sendParticles(ParticleTypes.FLAME,at.x,at.y-.4,at.z,8,.12*i,.15,.12*i,.02);
        }
        l.playSound(null,p.getX(),p.getY(),p.getZ(),SoundEvents.BLAZE_SHOOT,SoundSource.PLAYERS,.8f,1);
        victim.setSecondsOnFire(5);
        for (var mob:enemies(l,from,5)) {
            if (mob==victim || mob.getBoundingBox().getCenter().subtract(from).normalize().dot(look)<.6 || !p.hasLineOfSight(mob)) continue;
            mob.setSecondsOnFire(5);
            mob.hurt(l.damageSources().indirectMagic(p,p),10);
        }
    }

    // ---- being noticed

    /** The dead leave their own alone until struck. */
    private static boolean calm(LivingEntity mob,Player p) {
        return mob.getMobType()==MobType.UNDEAD && !boss(mob) && mob.getLastHurtByMob()!=p;
    }
    private static void forget(Mob mob) {
        mob.setTarget(null);
        if (mob.getBrain().checkMemory(MemoryModuleType.ATTACK_TARGET,MemoryStatus.REGISTERED))
            mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
    }
    private static boolean drowse(ServerLevel l,Mob mob) {
        var data=mob.getPersistentData();
        if (boss(mob) || data.getLong(NAP)>l.getGameTime()) return false;
        data.putLong(NAP,l.getGameTime()+600);
        Slumber.nap(mob,100);
        return true;
    }
    /** Wardens and some modded mobs pick a victim without telling anyone. Only a fresh choice counts, not a long fight. */
    private static void notice(ServerLevel l,Mob mob,Player p) {
        var data=mob.getPersistentData();
        boolean aimed=mob.getTarget()==p;
        if (aimed==data.getBoolean(AIMED)) return;
        data.putBoolean(AIMED,aimed);
        if (aimed && drowse(l,mob)) {
            forget(mob);
            data.putBoolean(AIMED,false);
        }
    }
    private static void target(LivingChangeTargetEvent event) {
        if (!(event.getEntity() instanceof Mob mob) || !(event.getNewTarget() instanceof Player p)
            || !(mob.level() instanceof ServerLevel l)) return;
        var kind=Hat.worn(p);
        if (kind==null) return;
        switch (kind) {
            case ZOMBIUM -> { if (calm(mob,p)) event.setCanceled(true); }
            case DOZE -> {
                if (mob instanceof Enemy && mob.getTarget()!=p && drowse(l,mob)) event.setCanceled(true);
            }
            default -> {}
        }
    }
    private static void seen(LivingEvent.LivingVisibilityEvent event) {
        if (event.getEntity() instanceof Player p && Hat.worn(p)==Kind.DOZE) event.modifyVisibility(.5);
    }

    // ---- food

    private static boolean spoiled(ItemStack stack,LivingEntity eater) {
        var food=stack.getFoodProperties(eater);
        return food!=null && food.getEffects().stream().anyMatch(e -> e.getFirst().getEffect().getCategory()==MobEffectCategory.HARMFUL);
    }
    private static void digest(MobEffectEvent.Applicable event) {
        // The food hands out its effects on the very last tick of eating.
        if (event.getEntity() instanceof Player p && Hat.worn(p)==Kind.ZOMBIUM && p.isUsingItem() && p.getUseItemRemainingTicks()<=0
            && event.getEffectInstance().getEffect().getCategory()==MobEffectCategory.HARMFUL && spoiled(p.getUseItem(),p))
            event.setResult(Event.Result.DENY);
    }
    private static void eaten(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof Player p) || p.level().isClientSide || Hat.worn(p)!=Kind.ZOMBIUM || !spoiled(event.getItem(),p)) return;
        var had=event.getItem().getFoodProperties(p);
        var food=p.getFoodData();
        food.setFoodLevel(Math.min(20,food.getFoodLevel()+Math.max(0,8-had.getNutrition())));
        food.setSaturation(Math.min(food.getFoodLevel(),food.getSaturationLevel()+Math.max(0,12.8f-had.getNutrition()*had.getSaturationModifier()*2)));
    }

    // ---- mining

    private static void mine(BlockEvent.BreakEvent event) {
        if (blasting || event.isCanceled() || !(event.getPlayer() instanceof ServerPlayer p) || !(p.level() instanceof ServerLevel l)
            || Hat.worn(p)!=Kind.FUSE || !event.getState().is(Tags.Blocks.ORES) || p.getAbilities().instabuild
            || !p.hasCorrectToolForDrops(event.getState())) return;
        var data=p.getPersistentData();
        if (data.getLong(BLAST)>l.getGameTime()) return;
        data.putLong(BLAST,l.getGameTime()+60);
        blasting=true;
        try { blast(l,p,event.getPos().immutable()); }
        finally { blasting=false; }
    }

    private static void blast(ServerLevel l,ServerPlayer p,BlockPos center) {
        var tool=p.getMainHandItem();
        var loot=new ArrayList<ItemStack>();
        int xp=0;
        for (var q:BlockPos.betweenClosed(center.offset(-BLAST_RADIUS,-BLAST_RADIUS,-BLAST_RADIUS),center.offset(BLAST_RADIUS,BLAST_RADIUS,BLAST_RADIUS))) {
            if (q.equals(center) || !l.hasChunkAt(q)) continue;
            // Like dynamite: the middle always goes, the edge is ragged and the corners stay.
            double reach=2.4*(.7+l.random.nextDouble()*.6);
            if (q.distSqr(center)>reach*reach) continue;
            var at=q.immutable();
            var state=l.getBlockState(at);
            // Fluids stay, and so does anything with contents, unbreakable or too hard for this pickaxe.
            if (state.isAir() || state.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock || state.hasBlockEntity()
                || state.getDestroySpeed(l,at)<0 || !p.hasCorrectToolForDrops(state)
                || ForgeHooks.onBlockBreakEvent(l,p.gameMode.getGameModeForPlayer(),p,at)==-1) continue;
            var used=Dreams.lucky(p,state,tool);
            if (used==null) used=tool;
            for (var stack:Block.getDrops(state,l,at,null,p,used)) merge(loot,stack);
            xp+=state.getExpDrop(l,l.random,at,used.getEnchantmentLevel(Enchantments.BLOCK_FORTUNE),used.getEnchantmentLevel(Enchantments.SILK_TOUCH));
            l.setBlock(at,state.getFluidState().createLegacyBlock(),Block.UPDATE_ALL);
        }
        for (var stack:loot) Block.popResource(l,center,stack);
        if (xp>0) net.minecraft.world.entity.ExperienceOrb.award(l,center.getCenter(),xp);
        l.sendParticles(ParticleTypes.EXPLOSION_EMITTER,center.getX()+.5,center.getY()+.5,center.getZ()+.5,1,0,0,0,0);
        l.playSound(null,center,SoundEvents.GENERIC_EXPLODE,SoundSource.PLAYERS,1,1);
    }
    private static void merge(List<ItemStack> loot,ItemStack add) {
        for (var stack:loot) if (ItemStack.isSameItemSameTags(stack,add)) {
            int move=Math.min(add.getCount(),stack.getMaxStackSize()-stack.getCount());
            stack.grow(move);
            add.shrink(move);
            if (add.isEmpty()) return;
        }
        if (!add.isEmpty()) loot.add(add.copy());
    }

    // ---- death

    /** Moves the hat out of the drops instead of copying it, so grave mods can never see a second one. */
    private static void keep(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        for (var it=event.getDrops().iterator();it.hasNext();) {
            var stack=it.next().getItem();
            if (Hat.kind(stack)!=Kind.SNOT) continue;
            var root=p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
            root.put(KEPT,stack.save(new net.minecraft.nbt.CompoundTag()));
            p.getPersistentData().put(Player.PERSISTED_NBT_TAG,root);
            it.remove();
            return;
        }
    }
    private static void respawn(PlayerEvent.PlayerRespawnEvent event) {
        var p=event.getEntity();
        var root=p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if (!root.contains(KEPT)) return;
        var hat=ItemStack.of(root.getCompound(KEPT));
        root.remove(KEPT);
        p.getPersistentData().put(Player.PERSISTED_NBT_TAG,root);
        if (hat.isEmpty() || p.getInventory().contains(hat)) return;
        if (p.getItemBySlot(EquipmentSlot.HEAD).isEmpty()) p.setItemSlot(EquipmentSlot.HEAD,hat);
        else p.getInventory().placeItemBackInInventory(hat);
    }
}
