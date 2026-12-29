package dev.pyding.delirium.mushroom;

import dev.pyding.delirium.effect.*;
import dev.pyding.delirium.worldgen.Habitat;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.CollisionContext;

/** A thorny vine between two enhanced mushrooms. Both ends know it, the one with the lesser position runs it. */
final class Bramble {
    private static final int REACH=8, LINKS=3, TRIES=3, REGROW=600, CHARGES=5, PAUSE=20;
    private final Map<UUID,Long> touched=new HashMap<>();
    private boolean live, shown;
    private long down;
    int hits;

    boolean shown() { return shown; }

    static void tick(ServerLevel l,Mycelium root,long now) {
        var p=root.getBlockPos();
        if ((now+p.hashCode())%20==0) link(l,root);
        for (var it=root.vines.entrySet().iterator();it.hasNext();) {
            var entry=it.next();
            var other=entry.getKey();
            var vine=entry.getValue();
            boolean runs=p.compareTo(other)<0;
            if (l.isLoaded(other) && !(l.getBlockEntity(other) instanceof Mycelium end && end.vines.get(p)==vine)) {
                it.remove();
                if (runs) root.share();
                continue;
            }
            if (!runs) continue;
            boolean whole=vine.live && l.isLoaded(other) && now>=vine.down;
            if (whole!=vine.shown) {
                vine.shown=whole;
                root.share();
                if (whole) l.playSound(null,p,SoundEvents.VINE_PLACE,SoundSource.BLOCKS,1,.8f);
            }
            if (whole) vine.guard(l,root,other,now);
        }
    }

    private static boolean ready(ServerLevel l,Mycelium m) {
        var s=m.getBlockState();
        return s.is(Kind.PRICKLE.cap()) && s.getValue(Cap.AGE)==2 && !s.getValue(BlockStateProperties.WATERLOGGED) && !m.asleep(l) && m.boosted();
    }
    private static boolean clear(ServerLevel l,BlockPos a,BlockPos b) {
        return l.clip(new ClipContext(a.getCenter(),b.getCenter(),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,CollisionContext.empty())).getType()==HitResult.Type.MISS;
    }

    private static void link(ServerLevel l,Mycelium root) {
        var p=root.getBlockPos();
        boolean ready=ready(l,root);
        for (var entry:List.copyOf(root.vines.entrySet())) {
            var other=entry.getKey();
            if (!l.isLoaded(other) || !(l.getBlockEntity(other) instanceof Mycelium end)) { entry.getValue().live=false; continue; }
            if (clear(l,p,other)) { entry.getValue().live=ready && ready(l,end); continue; }
            root.vines.remove(other);
            end.vines.remove(p);
            root.share();
            end.share();
        }
        if (!ready || root.vines.size()>=LINKS) return;
        var ends=new ArrayList<Mycelium>();
        Habitat.nearby(l,p,REACH,m -> {
            if (m!=root && m.vines.size()<LINKS && !root.vines.containsKey(m.getBlockPos()) && m.getBlockPos().distSqr(p)<=REACH*REACH
                && ready(l,m) && clear(l,p,m.getBlockPos())) ends.add(m);
        });
        ends.sort(Comparator.comparingDouble(m -> m.getBlockPos().distSqr(p)));
        for (var end:ends) {
            if (root.vines.size()>=LINKS) return;
            var vine=new Bramble();
            vine.live=true;
            root.vines.put(end.getBlockPos().immutable(),vine);
            end.vines.put(p.immutable(),vine);
        }
    }

    private void guard(ServerLevel l,Mycelium root,BlockPos other,long now) {
        Vec3 a=root.getBlockPos().getCenter(), b=other.getCenter();
        touched.values().removeIf(t -> now-t>=PAUSE);
        for (var e:l.getEntitiesOfClass(LivingEntity.class,new AABB(a,b).inflate(1.5),root::foe)) {
            if (touched.containsKey(e.getUUID()) || e instanceof Mob mob && mob.isNoAi()) continue;
            // Count the whole step, or a fast one would jump over the vine.
            var body=e.getBoundingBox().expandTowards(e.xOld-e.getX(),0,e.zOld-e.getZ()).inflate(.12,.5,.12);
            if (!body.contains(a) && !body.contains(b) && body.clip(a,b).isEmpty()) continue;
            touched.put(e.getUUID(),now);
            Slumber.hit(e);
            Venom.add(e,CHARGES);
            throwBack(e,a,b);
            root.fx(l,Kind.PRICKLE,now);
            l.sendParticles(ParticleTypes.CRIT,e.getX(),e.getY(.4),e.getZ(),8,.2,.2,.2,.1);
            if (++hits<TRIES) { root.share(); continue; }
            snap(l,a,b,now);
            root.share();
            return;
        }
    }

    /** Back to the side it came from. */
    private static void throwBack(LivingEntity e,Vec3 a,Vec3 b) {
        var side=new Vec3(a.z-b.z,0,b.x-a.x);
        var from=new Vec3(e.xOld-a.x,0,e.zOld-a.z);
        if (side.lengthSqr()<.01) side=from;
        else {
            double where=side.normalize().dot(from);
            if (Math.abs(where)<.05) where=-side.dot(new Vec3(e.getX()-e.xOld,0,e.getZ()-e.zOld));
            if (where<0) side=side.scale(-1);
        }
        side=side.normalize().scale(.9);
        e.setDeltaMovement(side.x,.35,side.z);
        e.hurtMarked=true;
    }

    private void snap(ServerLevel l,Vec3 a,Vec3 b,long now) {
        hits=0;
        down=now+REGROW;
        shown=false;
        touched.clear();
        var way=b.subtract(a);
        var leaves=new BlockParticleOption(ParticleTypes.BLOCK,Blocks.VINE.defaultBlockState());
        for (int i=0;i<=12;i++) {
            var at=a.add(way.scale(i/12.0));
            l.sendParticles(leaves,at.x,at.y,at.z,4,.15,.25,.15,.05);
        }
        var middle=a.add(way.scale(.5));
        l.playSound(null,middle.x,middle.y,middle.z,SoundEvents.VINE_BREAK,SoundSource.BLOCKS,1.5f,.7f);
    }
}
