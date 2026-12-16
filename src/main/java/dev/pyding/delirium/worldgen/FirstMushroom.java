package dev.pyding.delirium.worldgen;

import dev.pyding.delirium.MagicDelirium;
import dev.pyding.delirium.mushroom.Kind;
import dev.pyding.delirium.mushroom.Mycelium;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

public final class FirstMushroom {
    private static final String SEEN=MagicDelirium.ID+".firstMushroom";

    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var level=player.serverLevel();
        if (level.dimension()!=Level.OVERWORLD || level.isFlat() || level.isDebug()) return;
        if (player.getStats().getValue(Stats.CUSTOM.get(Stats.PLAY_TIME))>0) return;
        var data=player.getPersistentData();
        var saved=data.getCompound(Player.PERSISTED_NBT_TAG);
        if (saved.getBoolean(SEEN)) return;
        // On a cold server the neighbouring chunks might not be ready at login.
        if (place(level,player,false) || place(level,player,true)) {
            saved.putBoolean(SEEN,true);
            data.put(Player.PERSISTED_NBT_TAG,saved);
        }
    }

    private static boolean place(ServerLevel level,ServerPlayer player,boolean fallback) {
        var origin=player.blockPosition();
        var aim=player.position().add(player.getLookAngle().scale(12));
        var center=player.chunkPosition();
        BlockPos best=null;
        double score=Double.MAX_VALUE;
        for (int cx=center.x-1;cx<=center.x+1;cx++) for (int cz=center.z-1;cz<=center.z+1;cz++) {
            var chunk=fallback?level.getChunk(cx,cz):level.getChunkSource().getChunkNow(cx,cz);
            if (chunk==null) continue;
            // Share an existing surface mushroom when several players join near spawn.
            for (var be:chunk.getBlockEntities().values()) {
                if (!(be instanceof Mycelium)) continue;
                var p=be.getBlockPos();
                if (p.distSqr(origin)<=24*24 && p.getY()==chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,p.getX(),p.getZ())+1)
                    return true;
            }
            for (int x=cx*16;x<cx*16+16;x++) for (int z=cz*16;z<cz*16+16;z++) {
                int y=chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z)+1;
                var pos=new BlockPos(x,y,z);
                double distance=pos.distSqr(origin);
                if (distance<(fallback?1:121) || level.isOutsideBuildHeight(y) || !level.getWorldBorder().isWithinBounds(pos)) continue;
                // Prefer a visible spot in an adjacent chunk, outside the largest aura.
                double cost=pos.distToCenterSqr(aim)+3.0*(y-origin.getY())*(y-origin.getY());
                if (distance<121) cost+=4096;
                if (cx==center.x && cz==center.z) {
                    if (!fallback) continue;
                    cost+=512;
                }
                if (cost>=score) continue;
                var state=chunk.getBlockState(pos);
                if (!state.isAir() && !state.is(Blocks.SHORT_GRASS) && !state.is(Blocks.FERN) && !state.is(Blocks.SNOW)) continue;
                var ground=chunk.getBlockState(pos.below());
                if (ground.hasBlockEntity() || ground.is(BlockTags.LOGS) || !ground.isFaceSturdy(level,pos.below(),Direction.UP)) continue;
                if (level.clip(new ClipContext(player.getEyePosition(),pos.getCenter(),ClipContext.Block.COLLIDER,
                        ClipContext.Fluid.NONE,player)).getType()!=HitResult.Type.MISS) cost+=1024;
                if (cost<score) {
                    score=cost;
                    best=pos;
                }
            }
        }
        if (best==null) return false;
        var mushroom=choose(level.getBiome(best),best).cap().defaultBlockState();
        return mushroom.canSurvive(level,best) && level.setBlockAndUpdate(best,mushroom);
    }

    static Kind choose(Holder<Biome> biome,BlockPos pos) {
        if (biome.is(Biomes.DARK_FOREST)) return Kind.ZOMBIUM;
        if (biome.value().coldEnoughToSnow(pos) || biome.is(BiomeTags.IS_TAIGA)) return Kind.CHILL;
        if (biome.is(Biomes.SWAMP) || biome.is(Biomes.MANGROVE_SWAMP) || biome.is(BiomeTags.IS_RIVER)
                || biome.is(BiomeTags.IS_OCEAN)) return Kind.SNOT;
        if (biome.is(BiomeTags.IS_BADLANDS) || biome.is(Biomes.DESERT)) return Kind.MINT;
        if (biome.is(BiomeTags.IS_JUNGLE) || biome.is(BiomeTags.IS_SAVANNA)) return Kind.PRICKLE;
        if (biome.is(BiomeTags.IS_MOUNTAIN) || biome.is(BiomeTags.IS_HILL)
                || biome.is(BiomeTags.IS_BEACH) || biome.is(Biomes.STONY_SHORE)) return Kind.PUFF;
        return Kind.DOZE;
    }
}
