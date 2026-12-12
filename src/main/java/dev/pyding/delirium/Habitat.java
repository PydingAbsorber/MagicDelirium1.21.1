package dev.pyding.delirium;

import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import java.util.function.Consumer;

final class Habitat {
    static boolean grow(ServerLevel l, BlockPos center, Kind k) {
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
    static void nearby(ServerLevel l, BlockPos p, int radius, Consumer<Mycelium> visit) {
        for (int x=(p.getX()-radius)>>4;x<=(p.getX()+radius)>>4;x++)
            for (int z=(p.getZ()-radius)>>4;z<=(p.getZ()+radius)>>4;z++) {
                var chunk=l.getChunkSource().getChunkNow(x,z);
                if (chunk==null) continue;
                for (var be:chunk.getBlockEntities().values())
                    if (be instanceof Mycelium root && !be.isRemoved() && be.getBlockPos().distSqr(p)<=radius*radius)
                        visit.accept(root);
            }
    }

    private static boolean burning(BlockState s) {
        return s.is(BlockTags.FIRE) || CampfireBlock.isLitCampfire(s) || AbstractCandleBlock.isLit(s);
    }

    // Skip entire 16³ sections which contain no fire or water.
    static void cool(ServerLevel l,BlockPos p,int radius,boolean freeze) {
        int x=p.getX(), y=p.getY(), z=p.getZ();
        var cursor=new BlockPos.MutableBlockPos();
        for (int cx=(x-radius)>>4;cx<=(x+radius)>>4;cx++)
            for (int cz=(z-radius)>>4;cz<=(z+radius)>>4;cz++) {
                var chunk=l.getChunkSource().getChunkNow(cx,cz);
                if (chunk==null) continue;
                for (int cy=Math.max(l.getMinSection(),(y-radius)>>4);cy<=Math.min(l.getMaxSection()-1,(y+radius)>>4);cy++) {
                    var section=chunk.getSection(l.getSectionIndexFromSectionY(cy));
                    if (section.hasOnlyAir() || !section.maybeHas(s -> burning(s) || freeze && s.is(Blocks.WATER))) continue;
                    for (int a=Math.max(cx*16,x-radius);a<=Math.min(cx*16+15,x+radius);a++)
                        for (int b=Math.max(cz*16,z-radius);b<=Math.min(cz*16+15,z+radius);b++)
                            for (int h=Math.max(cy*16,y-radius);h<=Math.min(cy*16+15,y+radius);h++) {
                                var state=section.getBlockState(a&15,h&15,b&15);
                                if (state.isAir() || cursor.set(a,h,b).distSqr(p)>radius*radius) continue;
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
    }

    static void kindle(ServerLevel l,BlockPos p) {
        if (!l.getGameRules().getBoolean(GameRules.RULE_DOFIRETICK)) return;
        for (int i=0;i<18;i++) {
            var at=p.offset(l.random.nextIntBetweenInclusive(-4,4),l.random.nextIntBetweenInclusive(-1,1),
                l.random.nextIntBetweenInclusive(-4,4));
            if (p.distSqr(at)>16 || !l.hasChunkAt(at) || !l.isEmptyBlock(at) || l.isRainingAt(at)) continue;
            var fire=BaseFireBlock.getState(l,at);
            if (fire.canSurvive(l,at)) { l.setBlockAndUpdate(at,fire); return; }
        }
    }

    static void breath(ServerLevel level,BlockPos p) {
        for (var cloud:level.getEntitiesOfClass(AreaEffectCloud.class,new AABB(p))) {
            if (!(cloud.getOwner() instanceof EnderDragon) || cloud.distanceToSqr(p.getCenter())>cloud.getRadius()*cloud.getRadius()+1) continue;
            var tag=cloud.getPersistentData();
            String key=Magic.ID+".spore."+p.asLong();
            if (!tag.contains(key) && grow(level,p,Kind.HICCUP)) tag.putBoolean(key,true);
        }
    }
}
