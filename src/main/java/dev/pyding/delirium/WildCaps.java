package dev.pyding.delirium;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.*;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

final class WildCaps extends Feature<NoneFeatureConfiguration> {
    WildCaps() { super(NoneFeatureConfiguration.CODEC); }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        var level = ctx.level();
        var pos = ctx.origin();
        boolean nether = level.getLevel().dimensionType().ultraWarm();
        if (!nether) {
            var top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos);
            if (plant(level, top, false)) return true;
        }
        // One column per selected chunk. Underground, only try sheltered floors.
        int start = nether ? 119 : 40;
        for (int y = start; y > (nether ? 31 : -60); y--) {
            var p = pos.atY(y);
            if (level.isEmptyBlock(p) && !level.isEmptyBlock(p.below()) && plant(level, p, true)) return true;
        }
        return false;
    }

    private boolean plant(WorldGenLevel level, BlockPos p, boolean cave) {
        var ground = level.getBlockState(p.below());
        if (!ground.isSolidRender(level, p.below()) || !level.getBlockState(p).canBeReplaced()
            || !level.getFluidState(p).isEmpty()) return false;
        var biome = level.getBiome(p);
        for (Kind k : Kind.values()) {
            if (!k.fits(biome)) continue;
            if (cave != (k == Kind.FUSE || k == Kind.WICK || k == Kind.HICCUP)) continue;
            if (k == Kind.FUSE && !sheltered(level,p)) continue;
            if (k == Kind.PUFF && p.getY() < 80) continue;
            if (k == Kind.WICK && !ground.is(Blocks.CRIMSON_NYLIUM)) continue;
            if (k == Kind.HICCUP && !ground.is(Blocks.WARPED_NYLIUM)) continue;
            return level.setBlock(p, k.cap().defaultBlockState(), 2);
        }
        return false;
    }

    // The FEATURES pass precedes lighting. Check the roof and actual light sources.
    private boolean sheltered(WorldGenLevel level, BlockPos p) {
        if (level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG,p.getX(),p.getZ()) <= p.getY()+2) return false;
        for (BlockPos at : BlockPos.withinManhattan(p,7,7,7)) {
            int distance = p.distManhattan(at);
            if (distance > 7) break;
            if (level.getBlockState(at).getLightEmission(level,at) > 7+distance) return false;
        }
        return true;
    }
}
