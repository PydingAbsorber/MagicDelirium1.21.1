package dev.pyding.delirium.mushroom;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.entity.living.MobSpawnEvent;

/** The quiet meadow around an enhanced sleeping mushroom. */
public final class Meadow {
    private static final int QUIET=32, GROWTH=8, PULSE=20;
    /** Position and the last pulse of every working mushroom. Never saved: a loaded one renews itself every second. */
    private static final Map<ServerLevel,Map<BlockPos,Long>> SPOTS=new WeakHashMap<>();

    static void tend(ServerLevel l,BlockPos center) {
        long now=l.getGameTime();
        var spots=SPOTS.computeIfAbsent(l,k -> new HashMap<>());
        spots.values().removeIf(last -> last<now-3*PULSE);
        spots.put(center.immutable(),now);
        // Two extra random ticks per vanilla one make growth three times as fast.
        int speed=l.getGameRules().getInt(GameRules.RULE_RANDOMTICKING), side=2*GROWTH+1;
        double expected=(double)side*side*side*2*speed*PULSE/4096;
        int count=(int)expected+(l.random.nextDouble()<expected%1?1:0);
        for (int i=0;i<Math.min(count,20000);i++) {
            var q=center.offset(l.random.nextInt(side)-GROWTH,l.random.nextInt(side)-GROWTH,l.random.nextInt(side)-GROWTH);
            if (!l.isLoaded(q)) continue;
            var state=l.getBlockState(q);
            if (state.isRandomlyTicking() && plant(state) && mine(spots,center,q)) state.randomTick(l,q,l.random);
        }
        for (var young:l.getEntitiesOfClass(AgeableMob.class,new AABB(center).inflate(GROWTH),m -> m.isAlive() && m.getAge()<0))
            if (mine(spots,center,young.blockPosition())) young.setAge(Math.min(0,young.getAge()+2*PULSE));
    }

    private static boolean plant(BlockState s) {
        var b=s.getBlock();
        return !(b instanceof Cap) && !(b instanceof SpreadingSnowyDirtBlock) && !(b instanceof MushroomBlock)
            && (b instanceof BonemealableBlock || b instanceof BushBlock || b instanceof SugarCaneBlock || b instanceof CactusBlock
                || s.is(net.minecraft.tags.BlockTags.CROPS));
    }

    /** Several mushrooms never stack: each spot answers to a single one in reach. */
    private static boolean mine(Map<BlockPos,Long> spots,BlockPos self,BlockPos q) {
        if (self.distSqr(q)>GROWTH*GROWTH) return false;
        for (var other:spots.keySet()) if (other.distSqr(q)<=GROWTH*GROWTH && other.compareTo(self)<0) return false;
        return true;
    }

    public static void spawn(MobSpawnEvent.PositionCheck event) {
        if (event.getSpawnType()!=MobSpawnType.NATURAL && event.getSpawnType()!=MobSpawnType.PATROL || !(event.getEntity() instanceof Enemy)) return;
        var l=event.getLevel().getLevel();
        var spots=SPOTS.get(l);
        if (spots==null) return;
        long now=l.getGameTime();
        for (var spot:spots.entrySet()) if (spot.getValue()>=now-3*PULSE
            && spot.getKey().distToCenterSqr(event.getX(),event.getY(),event.getZ())<=QUIET*QUIET) {
            event.setResult(net.minecraftforge.eventbus.api.Event.Result.DENY);
            return;
        }
    }
}
