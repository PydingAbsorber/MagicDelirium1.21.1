package dev.pyding.delirium.mushroom;

import dev.pyding.delirium.brewing.Elixir;
import dev.pyding.delirium.brewing.Splash;
import dev.pyding.delirium.effect.Adhesion;
import dev.pyding.delirium.effect.Flourish;
import dev.pyding.delirium.effect.Slumber;
import dev.pyding.delirium.network.Whisper;
import dev.pyding.delirium.worldgen.Habitat;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import static dev.pyding.delirium.MagicDelirium.*;

public final class Mycelium extends BlockEntity {
    private static final String INFECTED = ID + ".infectedUntil";
    private long nextPower, nextTalk, nextAggro, nextWarning;
    private long nextDebate, nextFx, retry;
    private int moteDelay, replyVariant, turn;
    private boolean alternate, initialized;
    private BlockPos partner;
    private long replyAt;
    private Mycelium partnerRoot;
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
        if (now-drowsySince>=200) {
            sleepingUntil=Long.MAX_VALUE;
            setChanged();
        }
    }

    public Mycelium(BlockPos p, BlockState s) { super(ROOT.get(), p, s); }

    void sparkle(net.minecraft.world.level.Level level,Kind k) {
        if (--moteDelay>0) return;
        var r=level.random;
        moteDelay=r.nextIntBetweenInclusive(40,100);
        if (!initialized) { initialized=true; return; }
        for (int i=0;i<2;i++) level.addParticle(Flourish.motes.get(k).get(),
            worldPosition.getX()+.2+r.nextDouble()*.6,worldPosition.getY()+.48+r.nextDouble()*.34,
            worldPosition.getZ()+.2+r.nextDouble()*.6,(r.nextDouble()-.5)*.023,.01,(r.nextDouble()-.5)*.023);
    }

    private static Whisper message(BlockPos pos,Kind k,String key,int variant) {
        return new Whisper(pos.immutable(),"voice."+k.id()+"."+key+(variant==0?"":".alt")+(CLEAN.get()?".clean":""));
    }

    static void tell(Player player,BlockPos pos,Kind k,String key) {
        if (player instanceof ServerPlayer viewer)
            PacketDistributor.sendToPlayer(viewer,message(pos,k,key,player.getRandom().nextInt(2)));
    }

    private void say(ServerLevel l,Kind k,String key,int variant) {
        var packet=message(worldPosition,k,key,variant);
        for (var p:l.players()) if (p.distanceToSqr(worldPosition.getCenter())<=144)
            PacketDistributor.sendToPlayer(p,packet);
    }

    private void speak(ServerLevel l,Kind k,String key) {
        say(l,k,key,l.random.nextInt(2));
    }

    private void talk(ServerLevel l,Kind k,long now) {
        if (replyAt!=0 || now<retry || now<nextDebate) return;
        boolean nearby=false;
        for (var pl:l.players()) if (pl.distanceToSqr(worldPosition.getCenter())<=100) {
            nearby=true;
            break;
        }
        if (!nearby) return;
        var debates=Debates.in(l);
        if (!debates.ready(worldPosition,now)) return;
        var others=new ArrayList<Mycelium>();
        Habitat.nearby(l,worldPosition,4,m -> {
            if (m!=this && m.getBlockState().getBlock() instanceof Cap cap && cap.kind!=k
                && m.replyAt==0 && now>=m.nextDebate && !debates.busy(m.worldPosition,now)) others.add(m);
        });
        if (others.isEmpty()) {
            retry=now+80;
            if (now>=nextTalk) {
                if (k==Kind.ZOMBIUM && l.random.nextInt(25)==0) say(l,k,"command",0);
                else speak(l,k,"near");
                nextTalk=now+1300+l.random.nextInt(600);
            }

            return;
        }
        var other=others.get(l.random.nextInt(others.size()));
        Kind b=((Cap)other.getBlockState().getBlock()).kind;
        Mycelium first=k.ordinal()<b.ordinal()?this:other;
        Mycelium second=first==this?other:this;
        Kind a=first==this?k:b, z=first==this?b:k;
        int variant=first.alternate?1:0;
        first.alternate=!first.alternate;
        debates.reserve(worldPosition,other.worldPosition,now);
        debates.reserve(other.worldPosition,worldPosition,now);
        first.say(l,a,"vs."+z.id(),variant);
        first.partner=second.worldPosition;
        first.partnerRoot=second;
        first.replyVariant=variant;
        first.turn=1;
        first.replyAt=now+Debates.LINE_TICKS;
        nextDebate=other.nextDebate=now+900+l.random.nextInt(500);
        nextTalk=other.nextTalk=now+1500;
    }

    void fx(ServerLevel l,Kind kind,long now) {
        if (now<nextFx) return;
        nextFx=now+35;
        Flourish.burst(l,worldPosition,kind);
    }

    static void stoke(ServerLevel l,BlockPos p) {
        for(int x=(p.getX()-5)>>4;x<=(p.getX()+5)>>4;x++) for(int z=(p.getZ()-5)>>4;z<=(p.getZ()+5)>>4;z++) {
            var chunk=l.getChunkSource().getChunkNow(x,z);
            if(chunk==null) continue;
            for(var be:chunk.getBlockEntities().values()) {
                if(!(be instanceof net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity furnace)
                    || be.isRemoved() || be.getBlockPos().distSqr(p)>25 || furnace.litTime>0
                    || furnace.getItem(0).isEmpty() || !furnace.getItem(1).isEmpty()) continue;
                furnace.litDuration=furnace.litTime=240;
                var at=be.getBlockPos();
                l.setBlockAndUpdate(at,be.getBlockState().setValue(net.minecraft.world.level.block.AbstractFurnaceBlock.LIT,true));
                furnace.setChanged();
                l.sendParticles(ParticleTypes.FLAME,at.getX()+.5,at.getY()+1,at.getZ()+.5,7,.2,.1,.2,.02);
                return;
            }
        }
    }

    void pulse(ServerLevel l, BlockState s, Kind k) {
        long now = l.getGameTime();
        BlockPos p = worldPosition;
        if (replyAt!=0 && now>=replyAt) {
            if (now==replyAt && l.hasChunkAt(partner) && l.getBlockEntity(partner)==partnerRoot
                && partnerRoot.getBlockState().getBlock() instanceof Cap other) {
                boolean mine=turn%2==0;
                Kind who=mine?k:other.kind, to=mine?other.kind:k;
                String suffix=turn<2?"":"."+(turn/2+1);
                (mine?this:partnerRoot).say(l,who,"vs."+to.id()+suffix,replyVariant);
                replyAt=++turn<6?now+Debates.LINE_TICKS:0;
            } else replyAt=0;
            if (replyAt==0) partnerRoot=null;
        }
        // Sleep suppresses abilities, but mushrooms can still talk in their sleep.
        if ((now + p.hashCode()) % 40 == 0) talk(l,k,now);
        if (asleep(l)) return;
        if (startSeed) { startSeed=false; Habitat.grow(l,p,k); }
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
            case WICK -> { if(l.random.nextInt(5)==0) stoke(l,p); }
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
                fx(l,k,now);
                for (var e : crowd) {
                    // Flat health loss also skips absorption and hurt cooldown.
                    Slumber.hit(e);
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
                if (now>=nextAggro || crowd.size()>1 && now>=nextFx) {
                    fx(l,k,now);
                    nextFx=now+160;
                }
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
                    fx(l,k,now);
                    Slumber.hit(e);
                    glue(e,100);
                    nextPower = now + 25;
                    break;
                }
            }
            case WICK -> {
                crowd.removeIf(Entity::fireImmune);
                crowd.sort(Comparator.comparingDouble(e->e.distanceToSqr(center)));
                for (var target:crowd) {
                    if (!Ember.launch(l,p,target)) continue;
                    fx(l,k,now);
                    break;
                }
            }
            default -> {
                for (var e : crowd) switch (k) {
                    case CHILL -> { Spores.fireSnow(l,p,e); fx(l,k,now); }
                    case PUFF -> {
                        if (!e.onGround()) continue;
                        fx(l,k,now);
                        Slumber.hit(e);
                        e.setDeltaMovement(e.getDeltaMovement().multiply(1,0,1).add(0,1.34,0));
                        e.hurtMarked=true;
                        effect(e,MobEffects.SLOW_FALLING,75,0);
                    }
                    case PRICKLE -> { if (fast(e)) Thicket.sting(l,p,e,4); }
                    case HICCUP -> { if (hop(e,16)) { Slumber.hit(e); fx(l,k,now); } }
                    case DOZE -> { if (Slumber.lull(l,p,e)) fx(l,k,now); }
                    case MINT -> { if (Thicket.steal(l,p,e,this)) return; }
                    default -> {}
                }
            }
        }
    }

    static boolean fast(LivingEntity e) {
        return e.isSprinting() || Math.hypot(e.getX()-e.xOld,e.getZ()-e.zOld)>.19 || e.getDeltaMovement().horizontalDistance()>.19;
    }
    public static void glue(LivingEntity e, int ticks) {
        e.getPersistentData().remove(Elixir.GLUE);
        effect(e,STUCK,ticks,0);
        effect(e,MobEffects.MOVEMENT_SLOWDOWN,ticks,4);
        e.setSprinting(false);
    }
    public static void effect(LivingEntity e, Holder<MobEffect> effect, int ticks, int amp) {
        if (ticks>0) e.addEffect(new MobEffectInstance(effect,ticks,amp));
    }
    public static boolean hop(LivingEntity e, int range) {
        var r = e.getRandom();
        for (int i=0;i<8;i++) {
            double x = e.getX()+r.nextIntBetweenInclusive(-range,range);
            double z = e.getZ()+r.nextIntBetweenInclusive(-range,range);
            if (e.randomTeleport(x,e.getY()+1,z,true)) return true;
        }
        return false;
    }

    public static void extendHypnosis(LivingDamageEvent.Post event) {
        if (event.getNewDamage()<=0 || !(event.getEntity() instanceof Mob victim)
            || !(event.getSource().getEntity() instanceof Mob attacker) || attacker==victim
            || !(attacker.level() instanceof ServerLevel level)) return;
        var fight=attacker.getExistingDataOrNull(FIGHT);
        if (fight==null || !fight.hypnosis() || fight.end()<=level.getGameTime()) return;
        long end=fight.end()+(victim.isDeadOrDying() ? 100 : 40);
        attacker.getPersistentData().putLong(INFECTED,end);
        attacker.setData(FIGHT,new Splash.Fight(fight.target(),fight.previous(),end,true));
    }

    public static void death(LivingDeathEvent event) {
        var e = event.getEntity();
        if (!(e instanceof Mob) || !(e.level() instanceof ServerLevel l)) return;
        if (e.hasEffect(STUCK) && Adhesion.flies(e)) {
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

