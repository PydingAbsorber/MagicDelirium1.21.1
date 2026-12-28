package dev.pyding.delirium.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.pyding.delirium.MagicDelirium;
import dev.pyding.delirium.mushroom.Kind;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.*;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.world.level.levelgen.structure.Structure;

/** Plants at most one mushroom per call. Odds live in the placed features, habitats in the biome tags. */
public final class WildCaps extends Feature<WildCaps.Spawn> {
    /** Ruins full of gold, where Mint grows whatever the biome is. */
    private static final TagKey<Structure> GOLD_HAUNTS=TagKey.create(Registries.STRUCTURE,MagicDelirium.id("gold_haunts"));
    private static final int TRIES=12;
    // Most columns of a cave biome are solid rock, so caves need a wider search.
    private static final int CAVE_TRIES=32;
    private static final int HIGH_GROUND=60;

    public enum Source implements StringRepresentable {
        ANYWHERE("anywhere"), HOME("home"), GOLD("gold");
        static final Codec<Source> CODEC=StringRepresentable.fromEnum(Source::values);
        private final String id;
        Source(String id) { this.id=id; }
        @Override public String getSerializedName() { return id; }
    }

    public record Spawn(Source source,boolean cave) implements FeatureConfiguration {
        static final Codec<Spawn> CODEC=RecordCodecBuilder.create(i -> i.group(
            Source.CODEC.fieldOf("source").forGetter(Spawn::source),
            Codec.BOOL.optionalFieldOf("cave",false).forGetter(Spawn::cave)).apply(i,Spawn::new));
    }

    public WildCaps() { super(Spawn.CODEC); }

    @Override public boolean place(FeaturePlaceContext<Spawn> ctx) {
        var level=ctx.level();
        var rng=ctx.random();
        var source=ctx.config().source();
        boolean cave=ctx.config().cave();
        boolean roofed=level.dimensionType().hasCeiling();
        // Under a bedrock roof every floor is a cave floor already.
        if (cave && roofed) return false;
        var chunk=new ChunkPos(ctx.origin());
        if (source==Source.GOLD && !nearGold(level,chunk)) return false;
        // Rolled once per call, otherwise the retries below would always succeed.
        boolean anyCave=level.dimensionType().hasSkyLight() && rng.nextInt(9)==0;

        for (int i=cave?CAVE_TRIES:TRIES;i>0;i--) {
            int x=chunk.getMinBlockX()+rng.nextInt(16), z=chunk.getMinBlockZ()+rng.nextInt(16);
            var top=level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,new BlockPos(x,0,z));
            BlockPos p;
            if (roofed) p=floor(level,x,z,level.getMinBuildHeight()+level.dimensionType().logicalHeight()-8,rng);
            else if (cave) p=floor(level,x,z,top.getY()-8,rng);
            else p=fits(level,top)?top:null;
            if (p==null) continue;
            var kind=switch (source) {
                case ANYWHERE -> Kind.values()[rng.nextInt(Kind.values().length)];
                case GOLD -> Kind.MINT;
                case HOME -> cave?caveNative(level,p,top,anyCave,rng):surfaceNative(level,p,rng);
            };
            if (kind!=null) return level.setBlock(p,kind.cap().defaultBlockState(),2);
        }
        return false;
    }

    private static Kind surfaceNative(WorldGenLevel level,BlockPos p,RandomSource rng) {
        var natives=Kind.natives(level.getBiome(p));
        // Height counts as a mountain, so terrain mods need no entry for every peak.
        if (level.dimensionType().natural() && p.getY()>=level.getSeaLevel()+HIGH_GROUND && !natives.contains(Kind.PUFF))
            natives.add(Kind.PUFF);
        return pick(natives,rng);
    }

    private static Kind caveNative(WorldGenLevel level,BlockPos p,BlockPos top,boolean anyCave,RandomSource rng) {
        var biome=level.getBiome(p);
        // A plain cave shares the biome above it, but surface mushrooms do not belong there.
        if (!biome.equals(level.getBiome(top))) {
            var natives=Kind.natives(biome);
            if (!natives.isEmpty()) return pick(natives,rng);
        }
        return anyCave?Kind.FUSE:null;
    }

    private static Kind pick(List<Kind> kinds,RandomSource rng) {
        return kinds.isEmpty()?null:kinds.get(rng.nextInt(kinds.size()));
    }

    // Reservoir sampling: every floor of the column is equally likely.
    private static BlockPos floor(WorldGenLevel level,int x,int z,int top,RandomSource rng) {
        var p=new BlockPos.MutableBlockPos(x,0,z);
        BlockPos found=null;
        int seen=0;
        for (int y=level.getMinBuildHeight()+1;y<top;y++) {
            if (fits(level,p.setY(y)) && rng.nextInt(++seen)==0) found=p.immutable();
        }
        return found;
    }

    private static boolean fits(WorldGenLevel level,BlockPos p) {
        var state=level.getBlockState(p);
        // Replacing half of a tall plant would leave the other half floating.
        if (!state.canBeReplaced() || !state.getFluidState().isEmpty() || state.getBlock() instanceof DoublePlantBlock) return false;
        var below=p.below();
        var ground=level.getBlockState(below);
        return !ground.is(BlockTags.LOGS) && !ground.is(Blocks.BEDROCK) && ground.isFaceSturdy(level,below,Direction.UP);
    }

    private static boolean nearGold(WorldGenLevel level,ChunkPos center) {
        var structures=level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (int x=center.x-1;x<=center.x+1;x++) for (int z=center.z-1;z<=center.z+1;z++) {
            var references=level.getChunk(x,z,ChunkStatus.STRUCTURE_REFERENCES).getAllReferences();
            for (var entry:references.entrySet())
                if (!entry.getValue().isEmpty() && structures.wrapAsHolder(entry.getKey()).is(GOLD_HAUNTS)) return true;
        }
        return false;
    }
}
