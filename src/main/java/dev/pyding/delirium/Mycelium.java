package dev.pyding.delirium;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.*;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.animal.SnowGolem;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import static dev.pyding.delirium.Magic.*;

final class Mycelium extends BlockEntity {
    private static final String INFECTED = ID + ".infectedUntil";
    private long nextPower, nextTalk, nextAggro, nextWarning;
    private BlockPos partner;
    private long replyAt;
    private Kind speaker;
    ItemStack infusion=ItemStack.EMPTY;
    int hits;
    boolean startSeed;
    private long sleepingUntil, drowsySince=-1, lastLull=-1000;

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag,registries);
        if (!infusion.isEmpty()) tag.put("brew",infusion.save(registries));
        tag.putInt("hits",hits);
        tag.putLong("until",sleepingUntil);
    }
    @Override protected void loadAdditional(CompoundTag tag,HolderLookup.Provider registries) {
        super.loadAdditional(tag,registries);
        infusion=ItemStack.parseOptional(registries,tag.getCompound("brew"));
        hits=tag.getInt("hits");
        sleepingUntil=tag.getLong("until");
    }
    boolean asleep(ServerLevel level) {return sleepingUntil>level.getGameTime();}
    private void lull(long now) {
        if (now<sleepingUntil) return;
        if (drowsySince==-1 || now-lastLull>40) drowsySince=now;
        lastLull=now;
        if (now-drowsySince>200) {
            sleepingUntil=now+400;
            setChanged();
        }
    }

    Mycelium(BlockPos p, BlockState s) { super(ROOT.get(), p, s); }

    static void tell(Player player, Kind k, String key) {
        String line = "voice." + k.id() + "." + key + (CLEAN.get() ? ".clean" : "");
        if (player instanceof ServerPlayer viewer) PacketDistributor.sendToPlayer(viewer, new Whisper(line));
    }

    private void speak(ServerLevel l, Kind k, String key) {
        for (Player p : l.players()) if (p.distanceToSqr(worldPosition.getCenter()) <= 100) tell(p, k, key);
    }

    private void talk(ServerLevel l, Kind k, long now) {
        if (now < nextTalk || !l.hasNearbyAlivePlayer(worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), 10)) return;
        nextTalk = now + 900 + l.random.nextInt(500);
        int seen = 0;
        Mycelium other = null;
        for (BlockPos p : BlockPos.betweenClosed(worldPosition.offset(-3,-1,-3), worldPosition.offset(3,1,3))) {
            if (l.getBlockState(p).getBlock() instanceof Cap cap && cap.kind != k
                && l.getBlockEntity(p) instanceof Mycelium m && !m.asleep(l) && m.nextTalk <= now && m.replyAt == 0
                && l.random.nextInt(++seen) == 0) other = m;
        }
        if (other == null) {
            speak(l,k,"near");
            return;
        }
        Kind b = ((Cap)other.getBlockState().getBlock()).kind;
        Mycelium first = k.ordinal() < b.ordinal() ? this : other;
        Mycelium second = first == this ? other : this;
        Kind a = first == this ? k : b;
        Kind z = first == this ? b : k;
        other.nextTalk = nextTalk;
        first.speak(l,a,"vs." + z.id());
        second.partner = first.worldPosition;
        second.speaker = a;
        second.replyAt = now + 45;
    }

    void pulse(ServerLevel l, BlockState s, Kind k) {
        long now = l.getGameTime();
        BlockPos p = worldPosition;
        if (now<sleepingUntil) {
            replyAt=0;
            if ((now+p.hashCode())%40==0) l.sendParticles(ParticleTypes.CLOUD,p.getX()+.5,p.getY()+1,p.getZ()+.5,1,0,0,0,.01);
            return;
        }
        if (startSeed) { startSeed=false; Habitat.grow(l,p,k); }
        if (replyAt != 0 && now >= replyAt) {
            if (l.getBlockState(partner).is(speaker.cap())) speak(l,k,"vs." + speaker.id());
            replyAt = 0;
        }
        if ((now + p.hashCode()) % 40 == 0) talk(l,k,now);
        if (s.getValue(Cap.AGE) < 2 || now < nextPower) return;
        nextPower=now+switch (k) {
            case FUSE -> 3;
            case SNOT,PRICKLE -> 5;
            case MINT,PUFF,WICK -> 40;
            case HICCUP -> 100;
            default -> 20;
        };
        switch(k) {
            case CHILL -> Habitat.cool(l,p,8,true);
            case WICK -> Habitat.kindle(l,p);
            case DOZE -> Habitat.nearby(l,p,10,m -> { if (m!=this) m.lull(now); });
            case HICCUP -> Habitat.breath(l,p);
            default -> {}
        }
        Vec3 center = p.getCenter();
        int radius=switch(k) {
            case FUSE -> 3;
            case ZOMBIUM -> 7;
            case CHILL -> 8;
            case DOZE -> 10;
            default -> 5;
        };
        var crowd = l.getEntitiesOfClass(LivingEntity.class, new AABB(p).inflate(radius),
            e -> (e instanceof Mob || e instanceof Player) && e.isAlive() && !e.isSpectator()
                && !(e instanceof Player pl && pl.isCreative()) && e.distanceToSqr(center) <= radius * radius);
        if (crowd.isEmpty()) return;
        switch (k) {
            case FUSE -> {
                if (crowd.stream().allMatch(Entity::isShiftKeyDown)) return;
                speak(l,k,"trigger");
                l.setBlockAndUpdate(p, s.setValue(Cap.AGE, 0));
                l.sendParticles(ParticleTypes.EXPLOSION_EMITTER, center.x,center.y,center.z,1,0,0,0,0);
                l.playSound(null,p,SoundEvents.GENERIC_EXPLODE.value(),SoundSource.BLOCKS,2,1);
                for (var e : crowd) {
                    // Flat health loss also skips absorption and hurt cooldown.
                    e.setHealth(Math.max(0, e.getHealth() - 16));
                    e.hurtMarked = true;
                    if (e.getHealth() <= 0) {
                        e.die(l.damageSources().genericKill());
                        if (e instanceof Creeper && e.isDeadOrDying()) Habitat.grow(l,e.blockPosition(),k);
                    }
                    else e.animateHurt(0);
                }
                Spores.burst(l,p,infusion,crowd);
            }
            case ZOMBIUM -> {
                Player victim = null;
                if (now >= nextAggro) {
                    nextAggro = now + 160;
                    for (var e : crowd) if (e instanceof Player pl) {
                        effect(pl,TWIST,45,0);
                        victim = pl;
                    }
                }
                for (int i = 0; i < crowd.size(); i++) {
                    var e = crowd.get(i);
                    if (!(e instanceof Mob mob)) continue;
                    var data=mob.getPersistentData();
                    long end=Math.max(now+80,data.getLong(INFECTED));
                    data.putLong(INFECTED,end);
                    if (crowd.size() < 2) continue;
                    var target = victim != null ? victim : crowd.get((i+1) % crowd.size());
                    if (!target.isAlive()) continue;
                    var old=mob.getExistingDataOrNull(FIGHT);
                    mob.setData(FIGHT,new Splash.Fight(target,old==null ? mob.getTarget() : old.previous(),end,true));
                    mob.setTarget(target);

                }
            }
            case SNOT -> {
                for (var e : crowd) {
                    if (e.hasEffect(STUCK) || !fast(e)) continue;
                    Vec3 path = e.getBoundingBox().getCenter().subtract(center);
                    if (l.clip(new ClipContext(center,center.add(path),ClipContext.Block.COLLIDER,
                            ClipContext.Fluid.NONE,e)).getType() != HitResult.Type.MISS) continue;
                    if (now >= nextWarning) {
                        speak(l,k,"trigger");
                        nextWarning = now + 240;
                    }
                    for (int i=0;i<=16;i++) {
                        Vec3 v = center.add(path.scale(i / 16.0));
                        l.sendParticles(ParticleTypes.ITEM_SLIME,v.x,v.y,v.z,3,.06,.06,.06,.01);
                    }
                    l.playSound(null,p,SoundEvents.SLIME_SQUISH,SoundSource.BLOCKS,1,1);
                    glue(e,100);
                    nextPower = now + 25;
                    break;
                }
            }
            default -> {
                for (var e : crowd) switch (k) {
                    case CHILL -> Spores.fireSnow(l,p,e);
                    case PUFF -> {
                        if (!e.onGround()) continue;
                        e.setDeltaMovement(e.getDeltaMovement().multiply(1,0,1).add(0,1.34,0));
                        e.hurtMarked=true;
                        effect(e,MobEffects.SLOW_FALLING,75,0);
                    }
                    case PRICKLE -> { if (fast(e)) Thicket.sting(l,p,e,4); }
                    case HICCUP -> hop(e,16);
                    case DOZE -> Slumber.lull(l,p,e);
                    case MINT -> { if (Thicket.steal(l,p,e,this)) return; }
                    case WICK -> {
                        e.igniteForSeconds(6);
                        if (e.hurt(l.damageSources().inFire(),4) && e instanceof SnowGolem && e.isDeadOrDying()
                            && l.random.nextInt(5)==0) Habitat.grow(l,e.blockPosition(),k);
                    }
                    default -> {}
                }
            }
        }
    }

    static boolean fast(LivingEntity e) {
        return e.isSprinting() || Math.hypot(e.getX()-e.xOld,e.getZ()-e.zOld)>.19 || e.getDeltaMovement().horizontalDistance()>.19;
    }
    static void glue(LivingEntity e, int ticks) {
        effect(e,STUCK,ticks,0);
        effect(e,MobEffects.MOVEMENT_SLOWDOWN,ticks,4);
        e.setSprinting(false);
    }
    static void effect(LivingEntity e, Holder<MobEffect> effect, int ticks, int amp) {
        e.addEffect(new MobEffectInstance(effect,ticks,amp));
    }
    static void hop(LivingEntity e, int range) {
        var r = e.getRandom();
        for (int i=0;i<8;i++) {
            double x = e.getX()+r.nextIntBetweenInclusive(-range,range);
            double z = e.getZ()+r.nextIntBetweenInclusive(-range,range);
            if (e.randomTeleport(x,e.getY()+1,z,true)) return;
        }
    }

    static void extendHypnosis(LivingDamageEvent.Post event) {
        if (event.getNewDamage()<=0 || !(event.getEntity() instanceof Mob victim)
            || !(event.getSource().getEntity() instanceof Mob attacker) || attacker==victim
            || !(attacker.level() instanceof ServerLevel level)) return;
        var fight=attacker.getExistingDataOrNull(FIGHT);
        if (fight==null || !fight.hypnosis() || fight.end()<=level.getGameTime()) return;
        long end=fight.end()+(victim.isDeadOrDying() ? 100 : 40);
        attacker.getPersistentData().putLong(INFECTED,end);
        attacker.setData(FIGHT,new Splash.Fight(fight.target(),fight.previous(),end,true));
    }

    static void death(LivingDeathEvent event) {
        var e = event.getEntity();
        if (!(e instanceof Mob) || !(e.level() instanceof ServerLevel l)) return;
        if (e.hasEffect(STUCK) && Elixir.flies(e)) {
            var ground=e.blockPosition();
            while (ground.getY()>l.getMinBuildHeight() && l.isEmptyBlock(ground.below())) ground=ground.below();
            Habitat.grow(l,ground,Kind.SNOT);
        }
        if (e.getPersistentData().getLong(INFECTED) <= l.getGameTime() || l.random.nextInt(100) != 0) return;
        var p = e.blockPosition();
        var sprout = Kind.ZOMBIUM.cap().defaultBlockState().setValue(Cap.AGE,0);
        if (l.isEmptyBlock(p) && sprout.canSurvive(l,p)) l.setBlockAndUpdate(p,sprout);
    }
}

