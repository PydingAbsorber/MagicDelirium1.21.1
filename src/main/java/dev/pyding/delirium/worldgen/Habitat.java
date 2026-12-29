package dev.pyding.delirium.worldgen;

import dev.pyding.delirium.MagicDelirium;
import dev.pyding.delirium.mushroom.Cap;
import dev.pyding.delirium.mushroom.Kind;
import dev.pyding.delirium.mushroom.Mycelium;
import java.util.function.Consumer;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;

public final class Habitat {
    public static boolean grow(ServerLevel l, BlockPos center, Kind k) {
        for (var q:BlockPos.withinManhattan(center,3,3,3)) {
            if (!l.hasChunkAt(q) || !l.isEmptyBlock(q)) continue;
            var state=k.cap().defaultBlockState().setValue(Cap.AGE,0);
            if (!state.canSurvive(l,q)) continue;
            if (l.setBlockAndUpdate(q.immutable(),state)) {
                l.sendParticles(ParticleTypes.HAPPY_VILLAGER,q.getX()+.5,q.getY()+.3,q.getZ()+.5,6,.2,.15,.2,.01);
                return true;
            }
        }
        return false;
    }

    // Only examine loaded block entities, never load a neighbor for an aura.
    public static void nearby(ServerLevel l, BlockPos p, int radius, Consumer<Mycelium> visit) {
        for (int x=(p.getX()-radius)>>4;x<=(p.getX()+radius)>>4;x++)
            for (int z=(p.getZ()-radius)>>4;z<=(p.getZ()+radius)>>4;z++) {
                var chunk=l.getChunkSource().getChunkNow(x,z);
                if (chunk==null) continue;
                for (var be:chunk.getBlockEntities().values())
                    if (be instanceof Mycelium root && !be.isRemoved() && be.getBlockPos().distSqr(p)<=radius*radius)
                        visit.accept(root);
            }
    }

    public static java.util.List<Mycelium> around(ServerLevel l,BlockPos p,int radius) {
        var found=new java.util.ArrayList<Mycelium>();
        nearby(l,p,radius,found::add);
        return found;
    }

    private static boolean burning(BlockState s) {
        return s.is(BlockTags.FIRE) || CampfireBlock.isLitCampfire(s) || AbstractCandleBlock.isLit(s);
    }

    // Skip entire 16³ sections which contain no fire or water.
    public static void cool(ServerLevel l,BlockPos p,double range,boolean freeze) {
        int radius=(int)Math.min(60000000,range);
        if (radius>256) {
            for (var holder:l.getChunkSource().chunkMap.getChunks()) {
                var pos=holder.getPos();
                if (Math.abs(pos.getMiddleBlockX()-p.getX())<=radius+8 && Math.abs(pos.getMiddleBlockZ()-p.getZ())<=radius+8)
                    coolChunk(l,p,radius,range,freeze,pos.x,pos.z);
            }
            return;
        }
        for (int cx=(p.getX()-radius)>>4;cx<=(p.getX()+radius)>>4;cx++)
            for (int cz=(p.getZ()-radius)>>4;cz<=(p.getZ()+radius)>>4;cz++)
                coolChunk(l,p,radius,range,freeze,cx,cz);
    }

    private static void coolChunk(ServerLevel l,BlockPos p,int radius,double range,boolean freeze,int cx,int cz) {
        int x=p.getX(), y=p.getY(), z=p.getZ();
        var cursor=new BlockPos.MutableBlockPos();
        var chunk=l.getChunkSource().getChunkNow(cx,cz);
        if (chunk==null) return;
        int height=freeze?radius:radius/2;
        for (int cy=Math.max(l.getMinSection(),(y-height)>>4);cy<=Math.min(l.getMaxSection()-1,(y+height)>>4);cy++) {
            var section=chunk.getSection(l.getSectionIndexFromSectionY(cy));
            if (section.hasOnlyAir() || !section.maybeHas(s -> burning(s) || freeze && s.is(Blocks.WATER))) continue;
            for (int a=Math.max(cx*16,x-radius);a<=Math.min(cx*16+15,x+radius);a++)
                for (int b=Math.max(cz*16,z-radius);b<=Math.min(cz*16+15,z+radius);b++)
                    for (int h=Math.max(cy*16,y-height);h<=Math.min(cy*16+15,y+height);h++) {
                        var state=section.getBlockState(a&15,h&15,b&15);
                        if (state.isAir() || cursor.set(a,h,b).distSqr(p)+(freeze?0:3d*(h-y)*(h-y))>range*range) continue;
                        if (burning(state)) {
                            var at=cursor.immutable();
                            if (state.is(BlockTags.FIRE)) l.removeBlock(at,false);
                            else l.setBlockAndUpdate(at,state.setValue(BlockStateProperties.LIT,false));
                            l.sendParticles(ParticleTypes.CLOUD,a+.5,h+.5,b+.5,3,.2,.15,.2,.01);
                        } else if (freeze && state.is(Blocks.WATER) && state.getFluidState().isSource()
                            && l.isEmptyBlock(cursor.above())) {
                            var at=cursor.immutable();
                            l.setBlockAndUpdate(at,Blocks.FROSTED_ICE.defaultBlockState());
                            l.scheduleTick(at,Blocks.FROSTED_ICE,100+l.random.nextInt(60));
                        }
                    }
        }
    }

    public static void breath(ServerLevel level,BlockPos p) {
        for (var cloud:level.getEntitiesOfClass(AreaEffectCloud.class,new AABB(p))) {
            if (!(cloud.getOwner() instanceof EnderDragon) || cloud.distanceToSqr(p.getCenter())>cloud.getRadius()*cloud.getRadius()+1) continue;
            var tag=cloud.getPersistentData();
            String key=MagicDelirium.ID+".spore."+p.asLong();
            if (!tag.contains(key) && grow(level,p,Kind.HICCUP)) tag.putBoolean(key,true);
        }
    }
}
