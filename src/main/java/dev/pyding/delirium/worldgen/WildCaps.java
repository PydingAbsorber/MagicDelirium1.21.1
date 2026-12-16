package dev.pyding.delirium.worldgen;

import dev.pyding.delirium.mushroom.Kind;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.*;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

public final class WildCaps extends Feature<NoneFeatureConfiguration> {
    public WildCaps() { super(NoneFeatureConfiguration.CODEC); }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        var level = ctx.level();
        var pos = ctx.origin();
        var dimension = level.getLevel().dimension();
        if (dimension==Level.NETHER) {
            var p = pos.mutable();
            for (int y=119; y>=32; y--) {
                p.setY(y);
                if (level.isEmptyBlock(p) && !level.isEmptyBlock(p.below()) && plant(level,p,true)) return true;
            }
            return false;
        }
        if (dimension!=Level.OVERWORLD) return false;

        var top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos);
        boolean surface = plant(level,top,false);
        // One roll per column, so a stack of caves doesn't multiply the odds.
        boolean dripstoneOnly = ctx.random().nextInt(3)!=0;
        var p = pos.mutable();
        for (int y=top.getY()-3; y>level.getMinBuildHeight(); y--) {
            p.setY(y);
            if (!level.isEmptyBlock(p) || !level.getBlockState(p.below()).isSolidRender(level,p.below())) continue;
            if (dripstoneOnly && !level.getBiome(p).is(Kind.FUSE.home)) continue;
            if (sheltered(level,p,top.getY())) {
                return level.setBlock(p.immutable(),Kind.FUSE.cap().defaultBlockState(),2) || surface;
            }
        }
        return surface;
    }

    private boolean plant(WorldGenLevel level, BlockPos p, boolean nether) {
        var ground = level.getBlockState(p.below());
        if (!ground.isSolidRender(level, p.below()) || !level.getBlockState(p).canBeReplaced()
            || !level.getFluidState(p).isEmpty()) return false;
        var biome = level.getBiome(p);
        for (Kind k : Kind.values()) {
            if (k==Kind.FUSE || nether!=(k==Kind.WICK || k==Kind.HICCUP) || !k.fits(biome)) continue;
            if (k == Kind.PUFF && p.getY() < 80) continue;
            if (k == Kind.WICK && !ground.is(Blocks.CRIMSON_NYLIUM)) continue;
            if (k == Kind.HICCUP && !ground.is(Blocks.WARPED_NYLIUM)) continue;
            return level.setBlock(p.immutable(), k.cap().defaultBlockState(), 2);
        }
        return false;
    }

    // The FEATURES pass precedes lighting. Check the roof and actual light sources.
    private boolean sheltered(WorldGenLevel level, BlockPos p, int top) {
        var roof = p.mutable();
        do {
            if (roof.move(0,1,0).getY()>=top) return false;
            var state=level.getBlockState(roof);
            if (state.isSolidRender(level,roof) && !state.is(BlockTags.LOGS)) break;
        } while (true);
        for (BlockPos at : BlockPos.withinManhattan(p,7,7,7)) {
            int distance = p.distManhattan(at);
            if (distance > 7) break;
            if (level.getBlockState(at).getLightEmission(level,at) > 7+distance) return false;
        }
        return true;
    }
}
