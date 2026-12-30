package dev.pyding.delirium.mushroom;

import dev.pyding.delirium.MagicDelirium;
import dev.pyding.delirium.brewing.Elixir;
import dev.pyding.delirium.brewing.Splash;
import dev.pyding.delirium.effect.Adhesion;
import dev.pyding.delirium.effect.Flourish;
import dev.pyding.delirium.effect.Slumber;
import dev.pyding.delirium.item.Hat;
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
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;

import static dev.pyding.delirium.MagicDelirium.*;

public final class Mycelium extends BlockEntity {
    private static final String INFECTED = ID + ".infectedUntil";
    private static final int HURL=30;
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
    /** Whoever planted it in a matching hat. A peaceful mushroom stays enhanced for good. */
    UUID owner;
    /** What the owner sees in the list of paths. */
    public String label="", biome="";
    public int number;
    private int shots;
    private LivingEntity prey;
    private Set<UUID> burned;
    private long fuse;
    /** A planted explosive mushroom is harmless until this moment, even in a chain reaction. */
    private long armed;
    private static final int ARMING=80;
    /** Since when a grown explosive mushroom has been waiting. An enhanced one gains up to +200% damage in a minute. */
    private long ripe;
    private static final int CHARGING=1200;
    /** Thorny vines to other enhanced mushrooms, by the position of the other end. */
    final Map<BlockPos,Bramble> vines=new HashMap<>();
    /** Client side: whole vines and how many times each was hit. */
    public final Map<BlockPos,Integer> brambles=new HashMap<>();
    private final Map<BlockPos,Integer> cooling=new HashMap<>();

    private Kind kind() { return ((Cap)getBlockState().getBlock()).kind; }
    /** Works on both sides: hats are visible to everyone and the owner is synced. */
    public boolean boosted() {
        return level!=null && getBlockState().getBlock() instanceof Cap cap
            && (owner!=null || Hat.near(level,worldPosition.getCenter(),cap.kind)!=null);
    }
    public boolean friend(Entity e) { return Hat.friend(e) || owner!=null && owner.equals(e.getUUID()); }
    public UUID owner() { return owner; }
    void charge(Player planter) {
        owner=planter.getUUID();
        share();
    }
    public void share() {
        setChanged();
        if (level!=null) level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),2);
    }
    @Override public CompoundTag getUpdateTag() {
        var tag=new CompoundTag();
        saveOwner(tag);
        var ends=vines.entrySet().stream().filter(v -> worldPosition.compareTo(v.getKey())<0 && v.getValue().shown()).toList();
        tag.putLongArray("vines",ends.stream().mapToLong(v -> v.getKey().asLong()).toArray());
        tag.putIntArray("torn",ends.stream().mapToInt(v -> v.getValue().hits).toArray());
        return tag;
    }
    @Override public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }
    private void saveOwner(CompoundTag tag) {
        if (owner==null) return;
        tag.putUUID("owner",owner);
        tag.putString("label",label);
        tag.putString("biome",biome);
        tag.putInt("number",number);
    }

    /** The wearer of a matching hat whose mushrooms reach this place. */
    public static Player master(ServerLevel l,Vec3 at,Kind kind,double radius) {
        Player best=null;
        double distance=radius*radius;
        for (var p:l.players()) {
            double d=p.distanceToSqr(at);
            if (d>distance || !p.isAlive() || p.isSpectator() || Hat.worn(p)!=kind) continue;
            best=p;
            distance=d;
        }
        return best;
    }

    @Override protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (!infusion.isEmpty()) tag.put("brew",infusion.save(new CompoundTag()));
        tag.putInt("hits",hits);
        tag.putLong("until",sleepingUntil);
        tag.putLong("ripe",ripe);
        saveOwner(tag);
    }
    @Override public void load(CompoundTag tag) {
        super.load(tag);
        infusion=ItemStack.of(tag.getCompound("brew"));
        hits=tag.getInt("hits");
        sleepingUntil=tag.getLong("until");
        ripe=tag.getLong("ripe");
        brambles.clear();
        var ends=tag.getLongArray("vines");
        var torn=tag.getIntArray("torn");
        for (int i=0;i<ends.length && i<torn.length;i++) brambles.put(BlockPos.of(ends[i]),torn[i]);
        owner=tag.hasUUID("owner")?tag.getUUID("owner"):null;
        label=tag.getString("label");
        biome=tag.getString("biome");
        number=tag.getInt("number");
    }
    /** The renderer also draws the vines, so they must stay visible while the mushroom itself is not. */
    @Override public AABB getRenderBoundingBox() {
        var box=new AABB(worldPosition);
        for (var end:brambles.keySet()) box=box.minmax(new AABB(end));
        return box;
    }
    boolean asleep(ServerLevel level) {return sleepingUntil>level.getGameTime();}
    public boolean isAsleep() { return level instanceof ServerLevel l && asleep(l); }
    private void lull(long now) {
        if (now<sleepingUntil || boosted()) return;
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
        return new Whisper(pos.immutable(),"voice."+k.id()+"."+key+(variant==0?"":".alt"));
    }

    /** The mushroom answers whoever touched it, and everyone around hears the same words. */
    static void tell(Player player,BlockPos pos,Kind k,String key) {
        if (player instanceof ServerPlayer viewer)
            announce(viewer.serverLevel(),message(pos,k,key,player.getRandom().nextInt(2)));
    }

    private static void announce(ServerLevel l,Whisper packet) {
        for (var p:l.players()) if (p.distanceToSqr(packet.pos().getCenter())<=144)
            dev.pyding.delirium.network.Packets.send(p,packet);
    }

    private void say(ServerLevel l,Kind k,String key,int variant) {
        announce(l,message(worldPosition,k,key,variant));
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

    /** Keeps every furnace nearby lit. Modded machines get a cinder in the slot which takes only fuel. */
    private static void fuel(ServerLevel l,BlockPos p) {
        for (int x=(p.getX()-4)>>4;x<=(p.getX()+4)>>4;x++) for (int z=(p.getZ()-4)>>4;z<=(p.getZ()+4)>>4;z++) {
            var chunk=l.getChunkSource().getChunkNow(x,z);
            if (chunk==null) continue;
            for (var be:List.copyOf(chunk.getBlockEntities().values())) {
                var at=be.getBlockPos();
                if (be.isRemoved() || at.distSqr(p)>16) continue;
                if (be instanceof net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity furnace) {
                    if (furnace.getItem(0).isEmpty() || furnace.litTime>60) continue;
                    furnace.litDuration=furnace.litTime=120;
                    var state=be.getBlockState();
                    if (state.hasProperty(net.minecraft.world.level.block.AbstractFurnaceBlock.LIT))
                        l.setBlockAndUpdate(at,state.setValue(net.minecraft.world.level.block.AbstractFurnaceBlock.LIT,true));
                    furnace.setChanged();
                } else feed(be);
            }
        }
    }
    private static void feed(BlockEntity machine) {
        var cinder=new ItemStack(CINDER.get());
        var junk=new ItemStack(net.minecraft.world.item.Items.DIRT);
        for (int side=-1;side<6;side++) {
            var store=machine.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER,side<0?null:Direction.values()[side]).orElse(null);
            if (store==null || store.getSlots()>=9) continue;
            for (int i=0;i<store.getSlots();i++) {
                if (store.getStackInSlot(i).is(CINDER.get())) return;
                if (!store.getStackInSlot(i).isEmpty() || !store.isItemValid(i,cinder) || store.isItemValid(i,junk)) continue;
                if (store.insertItem(i,cinder.copy(),false).isEmpty()) return;
            }
        }
    }

    /** Ice thickens step by step, and a cauldron of lava sets into obsidian in five seconds. */
    private void chill(ServerLevel l) {
        for (var q:BlockPos.betweenClosed(worldPosition.offset(-4,-4,-4),worldPosition.offset(4,4,4))) {
            if (q.distSqr(worldPosition)>16 || !l.isLoaded(q)) continue;
            var state=l.getBlockState(q);
            if (state.is(net.minecraft.world.level.block.Blocks.LAVA_CAULDRON)) {
                var at=q.immutable();
                int time=cooling.merge(at,1,Integer::sum);
                l.sendParticles(ParticleTypes.SNOWFLAKE,at.getX()+.5,at.getY()+1,at.getZ()+.5,3,.2,.1,.2,.01);
                if (time<5) continue;
                cooling.remove(at);
                l.setBlockAndUpdate(at,net.minecraft.world.level.block.Blocks.CAULDRON.defaultBlockState());
                l.levelEvent(1501,at,0);
                Stash.put(l,at,new ItemStack(net.minecraft.world.item.Items.OBSIDIAN));
                continue;
            }
            if (l.random.nextInt(30)!=0) continue;
            var next=state.is(net.minecraft.world.level.block.Blocks.FROSTED_ICE)?net.minecraft.world.level.block.Blocks.ICE
                :state.is(net.minecraft.world.level.block.Blocks.ICE)?net.minecraft.world.level.block.Blocks.PACKED_ICE
                :state.is(net.minecraft.world.level.block.Blocks.PACKED_ICE)?net.minecraft.world.level.block.Blocks.BLUE_ICE:null;
            if (next!=null) l.setBlockAndUpdate(q.immutable(),next.defaultBlockState());
        }
        cooling.keySet().removeIf(at -> !l.getBlockState(at).is(net.minecraft.world.level.block.Blocks.LAVA_CAULDRON));
    }

    private void explode(ServerLevel l,BlockState s,long now,boolean strong,List<LivingEntity> crowd) {
        var p=worldPosition;
        var center=p.getCenter();
        fuse=0;
        float damage=strong?32*(1+2*charge(now)):16;
        ripe=0;
        speak(l,Kind.FUSE,"trigger");
        l.setBlockAndUpdate(p,s.setValue(Cap.AGE,0));
        l.sendParticles(ParticleTypes.EXPLOSION_EMITTER,center.x,center.y,center.z,strong?3:1,strong?2:0,strong?.6:0,strong?2:0,0);
        fx(l,Kind.FUSE,now);
        for (var e : crowd) {
            // Flat health loss also skips absorption and hurt cooldown.
            Slumber.hit(e);
            e.setHealth(Math.max(0, e.getHealth() - damage));
            e.hurtMarked = true;
            if (e.getHealth() <= 0) {
                e.die(l.damageSources().genericKill());
                if (e instanceof Creeper && e.isDeadOrDying()) Habitat.grow(l,e.blockPosition(),Kind.FUSE);
            }
            else e.animateHurt(0);
        }
        if (strong) Habitat.nearby(l,p,6,m -> {
            if (m!=this && m.fuse==0 && now>=m.armed && m.getBlockState().is(Kind.FUSE.cap()) && m.getBlockState().getValue(Cap.AGE)==2) m.fuse=now+4;
        });
    }

    private float charge(long now) { return ripe==0?0:net.minecraft.util.Mth.clamp((now-ripe)/(float)CHARGING,0,1); }

    /** A mushroom set down again must not skip its cooldown: it takes root for at least one full pause between attacks. */
    void settle(Kind kind) {
        long now=level.getGameTime();
        if (kind==Kind.FUSE) armed=now+ARMING;
        nextPower=now+switch (kind) { case HICCUP -> 100; case FUSE -> ARMING; default -> 40; };
        nextAggro=now+160;
    }

    private List<LivingEntity> crowd(ServerLevel l,double reach) {
        var center=worldPosition.getCenter();
        return l.getEntitiesOfClass(LivingEntity.class, new AABB(worldPosition).inflate(reach),
            e -> foe(e) && e.distanceToSqr(center) <= reach * reach);
    }
    boolean foe(LivingEntity e) {
        return (e instanceof Mob || e instanceof Player) && e.isAlive() && !e.isSpectator()
            && !(e instanceof Player pl && pl.isCreative()) && !friend(e) && !dev.pyding.delirium.effect.Allies.is(e);
    }
    private static boolean clear(ServerLevel l,Vec3 from,LivingEntity e) {
        return l.clip(new ClipContext(from,e.getBoundingBox().getCenter(),ClipContext.Block.COLLIDER,
            ClipContext.Fluid.NONE,e)).getType()==HitResult.Type.MISS;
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
        if (k==Kind.PRICKLE) Bramble.tick(l,this,now);
        if (k==Kind.FUSE) {
            boolean grown=s.getValue(Cap.AGE)==2 && now>=armed;
            if (!grown) ripe=0;
            else if (ripe==0) { ripe=now; setChanged(); }
            else if (now%10==0 && l.random.nextFloat()<charge(now) && boosted())
                l.sendParticles(ParticleTypes.SMALL_FLAME,p.getX()+.5,p.getY()+.9,p.getZ()+.5,now-ripe<CHARGING?1:3,.12,.08,.12,.01);
        }
        if (asleep(l)) return;
        if (startSeed) { startSeed=false; Habitat.grow(l,p,k); }
        // One more chance per tick at the vanilla random tick rate: twice as fast.
        if (k==Kind.FUSE && s.getValue(Cap.AGE)<2 && l.random.nextInt(1365)==0 && boosted()) {
            l.setBlockAndUpdate(p,s.cycle(Cap.AGE));
            return;
        }
        if (now<armed && now%4==0) l.sendParticles(ParticleTypes.SMOKE,p.getX()+.5,p.getY()+.9,p.getZ()+.5,2,.08,.05,.08,.01);
        if (fuse!=0 && now>=fuse && s.getValue(Cap.AGE)==2) {
            boolean strong=boosted();
            explode(l,s,now,strong,crowd(l,strong?6:3));
            return;
        }
        if (shots>0 && now%4==0) {
            shots--;
            if (prey==null || !prey.isAlive() || !Ember.launch(l,p,prey,true,burned)) shots=0;
        }
        if (k==Kind.CHILL && s.getValue(Cap.AGE)==2 && boosted()) Spores.intercept(l,p);
        if (s.getValue(Cap.AGE) < 2 || now < nextPower) return;
        boolean strong=boosted();
        nextPower=now+switch (k) {
            case FUSE -> 3;
            case SNOT,PRICKLE -> 5;
            case MINT,PUFF,WICK -> 40;
            case HICCUP -> 100;
            default -> 20;
        };
        if (strong && k==Kind.PRICKLE) nextPower=now+30;
        switch(k) {
            case CHILL -> { Habitat.cool(l,p,8,true); if (strong) chill(l); }
            case WICK -> { if (strong) fuel(l,p); else if(l.random.nextInt(5)==0) stoke(l,p); }
            case DOZE -> { Habitat.nearby(l,p,10,m -> { if (m!=this) m.lull(now); }); if (strong) Meadow.tend(l,p); }
            case HICCUP -> Habitat.breath(l,p);
            default -> {}
        }
        Vec3 center = p.getCenter();
        double radius=switch(k) {
            case FUSE -> strong?6:3;
            case ZOMBIUM -> strong?14:7;
            case SNOT -> strong?10:5;
            case PRICKLE -> strong?8:5;
            case CHILL -> strong?16:8;
            case DOZE -> 10;
            default -> 5;
        };
        var crowd=crowd(l,radius);
        if (crowd.isEmpty()) return;
        switch (k) {
            case FUSE -> {
                if (crowd.stream().allMatch(Entity::isShiftKeyDown)) return;
                explode(l,s,now,strong,crowd);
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
                        effect(pl,TWIST.get(),45,0);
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
                    var old=MagicDelirium.FIGHT.get(mob);
                    MagicDelirium.FIGHT.put(mob,new Splash.Fight(target,old==null ? mob.getTarget() : old.previous(),end,true,strong?2:1));
                    Splash.aim(mob,target);

                }
            }
            case SNOT -> {
                for (var e : crowd) {
                    if (e.hasEffect(STUCK.get()) || !strong && !fast(e)) continue;
                    Vec3 path = e.getBoundingBox().getCenter().subtract(center);
                    if (!clear(l,center,e)) continue;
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
                    if (strong) {
                        effect(e,CORROSION.get(),160,0);
                        for (var slot:EquipmentSlot.values()) {
                            var gear=e.getItemBySlot(slot);
                            if (gear.isDamageableItem()) gear.hurtAndBreak(40,e,victim -> victim.broadcastBreakEvent(slot));
                        }
                    }
                    nextPower = now + 25;
                    break;
                }
            }
            case WICK -> {
                crowd.sort(Comparator.comparingDouble(e->e.distanceToSqr(center)));
                for (var target:crowd) {
                    burned=new HashSet<>();
                    if (!Ember.launch(l,p,target,strong,burned)) continue;
                    if (strong) { prey=target; shots=3; }
                    fx(l,k,now);
                    break;
                }
            }
            default -> {
                for (var e : crowd) switch (k) {
                    case CHILL -> { Spores.fireSnow(l,p,e,strong && Spores.hostile(e)); fx(l,k,now); }
                    case PUFF -> {
                        if (!e.onGround()) continue;
                        fx(l,k,now);
                        Slumber.hit(e);
                        // Enemies fly high and land hard. Everyone else gets a soft ride.
                        boolean hurl=strong && (e instanceof Player || Spores.hostile(e));
                        e.setDeltaMovement(e.getDeltaMovement().multiply(1,0,1).add(0,hurl?dev.pyding.delirium.network.Lift.speed(HURL):1.34,0));
                        e.hurtMarked=true;
                        if (!hurl) effect(e,MobEffects.SLOW_FALLING,75,0);
                    }
                    case PRICKLE -> {
                        if (!strong) { if (fast(e)) Thicket.sting(l,p,e,4); continue; }
                        if (!clear(l,center,e)) continue;
                        var path=e.getBoundingBox().getCenter().subtract(center);
                        for (int i=1;i<=8;i++) {
                            var at=center.add(path.scale(i/8.0));
                            l.sendParticles(ParticleTypes.CRIT,at.x,at.y,at.z,1,0,0,0,0);
                        }
                        Thicket.sting(l,p,e,12);
                    }
                    case HICCUP -> { if (hop(e,16)) { Slumber.hit(e); fx(l,k,now); } }
                    case DOZE -> { if (Slumber.lull(l,p,e)) fx(l,k,now); }
                    case MINT -> {
                        if (strong && e instanceof Mob mob) Thicket.shake(l,p,mob,this);
                        if (Thicket.steal(l,p,e,this)) return;
                    }
                    default -> {}
                }
            }
        }
    }

    static boolean fast(LivingEntity e) {
        // The server learns how fast a player moves only from the client's own reports.
        if (e instanceof Player p) return p.isSprinting() || dev.pyding.delirium.effect.Motion.of(p).horizontalDistance()>.24;
        return e.isSprinting() || Math.hypot(e.getX()-e.xOld,e.getZ()-e.zOld)>.19 || e.getDeltaMovement().horizontalDistance()>.19;
    }
    public static void glue(LivingEntity e, int ticks) {
        e.getPersistentData().remove(Elixir.GLUE);
        effect(e,STUCK.get(),ticks,0);
        effect(e,MobEffects.MOVEMENT_SLOWDOWN,ticks,4);
        e.setSprinting(false);
    }
    public static void effect(LivingEntity e, MobEffect effect, int ticks, int amp) {
        if (ticks>0) e.addEffect(new MobEffectInstance(effect,ticks,amp));
    }
    public static boolean hop(LivingEntity e, int range) {
        var r = e.getRandom();
        if (range<1) return false;
        if (e instanceof Player) e.stopRiding();
        for (int i=0;i<24;i++) {
            double x = e.getX()+r.nextIntBetweenInclusive(-range,range);
            double z = e.getZ()+r.nextIntBetweenInclusive(-range,range);
            // Also look higher: the ground may rise.
            if (e.randomTeleport(x,e.getY()+1+i%4*3,z,true)) return true;
        }
        return false;
    }

    public static void extendHypnosis(LivingDamageEvent event) {
        if (event.getAmount()<=0 || !(event.getEntity() instanceof Mob victim)
            || !(event.getSource().getEntity() instanceof Mob attacker) || attacker==victim
            || !(attacker.level() instanceof ServerLevel level)) return;
        var fight=MagicDelirium.FIGHT.get(attacker);
        if (fight==null || !fight.hypnosis() || fight.end()<=level.getGameTime()) return;
        long end=fight.end()+(victim.getHealth()<=event.getAmount() ? 100 : 40);
        attacker.getPersistentData().putLong(INFECTED,end);
        MagicDelirium.FIGHT.put(attacker,new Splash.Fight(fight.target(),fight.previous(),end,true,fight.multiplier()));
    }

    public static void death(LivingDeathEvent event) {
        var e = event.getEntity();
        if (!(e instanceof Mob) || !(e.level() instanceof ServerLevel l)) return;
        if (e.hasEffect(STUCK.get()) && Adhesion.flies(e)) {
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

