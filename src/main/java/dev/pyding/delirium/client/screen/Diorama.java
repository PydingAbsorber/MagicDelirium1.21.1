package dev.pyding.delirium.client.screen;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import dev.pyding.delirium.mushroom.Kind;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.*;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DripstoneThickness;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.*;
import net.minecraftforge.client.model.data.ModelData;

/** A still piece of the world where a mushroom lives, seen from one corner. It is lit and shaded like real blocks. */
final class Diorama implements BlockAndTintGetter {
    private static final int SIZE=5, MIDDLE=2;
    /** One block in book pixels, and where the camera looks from. At 45 degrees every plant would turn into a flat picture. */
    private static final float BLOCK=14, PITCH=28, YAW=-28;
    private static final Map<Kind,Diorama> SCENES=new EnumMap<>(Kind.class);

    private final Map<BlockPos,BlockState> blocks=new LinkedHashMap<>();
    private final ResourceKey<Biome> biome;
    /** Caves and the Nether get darker towards the edges. */
    private final boolean gloomy;
    private final int floor;

    /**
     * Every layer is five rows of five blocks from the bottom up. The first row and the first column are the far edges,
     * so whatever is tall belongs there. A dot is air.
     */
    private Diorama(Kind kind,ResourceKey<Biome> biome,boolean gloomy,int floor,Map<Character,BlockState> palette,String... layers) {
        this.biome=biome;
        this.gloomy=gloomy;
        this.floor=floor;
        for (int y=0;y<layers.length;y++) {
            var rows=layers[y].split(" ");
            for (int z=0;z<SIZE;z++) for (int x=0;x<SIZE;x++) {
                char c=rows[z].charAt(x);
                if (c!='.') blocks.put(new BlockPos(x,y,z),palette.get(c));
            }
        }
        blocks.put(new BlockPos(MIDDLE,floor,MIDDLE),kind.cap().defaultBlockState());
    }

    private static BlockState of(Block b) { return b.defaultBlockState(); }
    private static BlockState leaves(Block b) { return of(b).setValue(LeavesBlock.PERSISTENT,true); }
    private static final BlockState VINE=of(Blocks.VINE).setValue(VineBlock.NORTH,true);

    private static Diorama build(Kind k) {
        return switch (k) {
            case ZOMBIUM -> new Diorama(k,Biomes.DARK_FOREST,true,1,Map.of(
                'p',of(Blocks.PODZOL),'g',of(Blocks.GRASS_BLOCK),'s',of(Blocks.SOUL_SAND),'o',of(Blocks.SOUL_SOIL),
                'L',of(Blocks.DARK_OAK_LOG),'l',leaves(Blocks.DARK_OAK_LEAVES),'b',of(Blocks.BONE_BLOCK),
                'f',of(Blocks.SOUL_FIRE),'d',of(Blocks.DEAD_BUSH),'m',of(Blocks.BROWN_MUSHROOM)),
                "ppgps pgpss gposo psoss gpsos",
                "LL.bf L...b ..... d.... m...d",
                "LLl.. Ll... l.... ..... .....",
                "ll... l.... ..... ..... .....");
            case SNOT -> new Diorama(k,Biomes.SWAMP,false,2,Map.of(
                'g',of(Blocks.GRASS_BLOCK),'m',of(Blocks.MUD),'w',of(Blocks.WATER),'r',of(Blocks.MUDDY_MANGROVE_ROOTS),
                'L',of(Blocks.OAK_LOG),'l',leaves(Blocks.OAK_LEAVES),'v',VINE,
                'o',of(Blocks.BLUE_ORCHID),'p',of(Blocks.LILY_PAD),'c',of(Blocks.SUGAR_CANE)),
                "mmmmm mmmmm mmmmm mmmmm mmmmm",
                "ggggm gggmw ggmmw mwwmw rwwwm",
                "Lo.c. v..c. ....p .p... ...p.",
                "lll.. ll... l.... ..... .....");
            case FUSE -> new Diorama(k,Biomes.DRIPSTONE_CAVES,true,1,Map.of(
                's',of(Blocks.STONE),'d',of(Blocks.DRIPSTONE_BLOCK),'c',of(Blocks.COAL_ORE),'g',of(Blocks.GRAVEL),
                'a',of(Blocks.ANDESITE),'t',of(Blocks.POINTED_DRIPSTONE),
                'T',of(Blocks.POINTED_DRIPSTONE).setValue(PointedDripstoneBlock.THICKNESS,DripstoneThickness.FRUSTUM),'i',of(Blocks.IRON_ORE)),
                "ssdds sddgs ddags dgssc ssgcs",
                "scdsT ds..t s.... T...t c.t..",
                "ssc.t i.... d.... t.... .....");
            case CHILL -> new Diorama(k,Biomes.SNOWY_TAIGA,false,1,Map.of(
                's',of(Blocks.SNOW_BLOCK),'p',of(Blocks.PACKED_ICE),'b',of(Blocks.BLUE_ICE),
                'L',of(Blocks.SPRUCE_LOG),'l',leaves(Blocks.SPRUCE_LEAVES),'n',of(Blocks.SNOW),
                'N',of(Blocks.SNOW).setValue(SnowLayerBlock.LAYERS,3)),
                "sspps sssbp psssp pbsss sppss",
                "sLsNp Nn..n p.... Nn..n n..nN",
                ".l..p l.... p.... ..... .....",
                ".n..n n.... n.... ..... .....");
            case PUFF -> new Diorama(k,Biomes.MEADOW,false,2,Map.of(
                's',of(Blocks.STONE),'g',of(Blocks.GRASS_BLOCK),'e',of(Blocks.EMERALD_ORE),'c',of(Blocks.CALCITE),
                'h',of(Blocks.GRASS),'d',of(Blocks.OXEYE_DAISY),'t',of(Blocks.WHITE_TULIP),'b',of(Blocks.CORNFLOWER)),
                "..... .sss. .scs. .ss.. .....",
                "sggg. ggggg ggggg gggge .ggs.",
                "sgg.. gh..t gd... h...b ..dh.",
                "gd... h.... ..... ..... .....");
            case PRICKLE -> new Diorama(k,Biomes.JUNGLE,false,1,Map.of(
                'g',of(Blocks.GRASS_BLOCK),'s',of(Blocks.SAND),'m',of(Blocks.MOSS_BLOCK),
                'L',of(Blocks.JUNGLE_LOG),'l',leaves(Blocks.JUNGLE_LEAVES),'v',VINE,
                'c',of(Blocks.CACTUS),'f',of(Blocks.FERN),'M',of(Blocks.MELON),'d',of(Blocks.DEAD_BUSH)),
                "gmgss mggss ggmgs mggss gmgss",
                "Ll.cd v.... l.... Mf..d lf.d.",
                "Ll.c. v.... ..... ..... .....",
                "ll... l.... ..... ..... .....");
            case HICCUP -> new Diorama(k,Biomes.END_HIGHLANDS,false,1,Map.of(
                'e',of(Blocks.END_STONE),'o',of(Blocks.OBSIDIAN),
                'C',of(Blocks.CHORUS_PLANT).setValue(PipeBlock.DOWN,true).setValue(PipeBlock.UP,true),
                'E',of(Blocks.CHORUS_PLANT).setValue(PipeBlock.DOWN,true).setValue(PipeBlock.EAST,true).setValue(PipeBlock.UP,true),
                'W',of(Blocks.CHORUS_PLANT).setValue(PipeBlock.WEST,true).setValue(PipeBlock.UP,true),
                'F',of(Blocks.CHORUS_FLOWER)),
                ".eeee eeeee eeeee eeeee eeee.",
                ".C.oo ....o ..... C.... .....",
                ".EW.o ..... ..... F.... .....",
                ".FF.. ..... ..... ..... .....");
            case DOZE -> new Diorama(k,Biomes.CHERRY_GROVE,false,1,Map.of(
                'g',of(Blocks.GRASS_BLOCK),'L',of(Blocks.CHERRY_LOG),'l',leaves(Blocks.CHERRY_LEAVES),
                'p',of(Blocks.PINK_PETALS).setValue(PinkPetalsBlock.AMOUNT,4),'P',of(Blocks.PINK_PETALS).setValue(PinkPetalsBlock.AMOUNT,2),
                'a',of(Blocks.ALLIUM),'v',of(Blocks.LILY_OF_THE_VALLEY),'t',of(Blocks.PINK_TULIP),'h',of(Blocks.GRASS)),
                "ggggg ggggg ggggg ggggg ggggg",
                "Lp.at pP..h a...P v..Pp tpPv.",
                "Ll... l.... ..... ..... .....",
                "lll.. ll... l.... ..... .....");
            case MINT -> new Diorama(k,Biomes.NETHER_WASTES,true,1,Map.of(
                'n',of(Blocks.NETHERRACK),'b',of(Blocks.BLACKSTONE),'g',of(Blocks.GILDED_BLACKSTONE),'G',of(Blocks.GOLD_BLOCK),
                'o',of(Blocks.OBSIDIAN),'c',of(Blocks.CRYING_OBSIDIAN),'q',of(Blocks.NETHER_GOLD_ORE),
                'B',of(Blocks.POLISHED_BLACKSTONE_BRICKS),'k',of(Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS)),
                "Bocok kBbgn qbBkn nnkBq nqnnn",
                "Go..c B.... k.... g...G ...q.",
                ".o..o k.... ..... G.... .....");
            case WICK -> new Diorama(k,Biomes.BASALT_DELTAS,true,1,Map.of(
                'b',of(Blocks.BASALT),'s',of(Blocks.BLACKSTONE),'m',of(Blocks.MAGMA_BLOCK),'L',of(Blocks.LAVA),
                'c',of(Blocks.CRIMSON_NYLIUM),'f',of(Blocks.FIRE),'u',of(Blocks.CRIMSON_FUNGUS),'r',of(Blocks.CRIMSON_ROOTS)),
                "bsbmb sbccs bccsL mcsLL bsmLb",
                "bb.fb b...u b.... fr... b....",
                "b...b b.... ..... ..... .....");
        };
    }

    /** Draws the scene so that the ground under the mushroom has its middle at this point. */
    static void draw(GuiGraphics g,Kind kind,int cx,int cy) {
        var mc=Minecraft.getInstance();
        if (mc.level==null) return;
        var scene=SCENES.computeIfAbsent(kind,Diorama::build);
        g.flush();
        var pose=g.pose();
        pose.pushPose();
        // A full second layer of ground would run into the text below.
        pose.translate(cx,scene.floor>1 && scene.blocks.containsKey(BlockPos.ZERO)?cy-BLOCK*.85f:cy,100);
        pose.scale(BLOCK,-BLOCK,BLOCK);
        pose.mulPose(Axis.XP.rotationDegrees(PITCH));
        pose.mulPose(Axis.YP.rotationDegrees(YAW));
        pose.translate(-SIZE/2f,-scene.floor,-SIZE/2f);
        for (var layer:Paint.LAYERS) scene.paint(mc,pose,g.bufferSource(),layer);
        pose.popPose();
    }

    private void paint(Minecraft mc,PoseStack pose,MultiBufferSource.BufferSource buffers,RenderType layer) {
        var type=layer==RenderType.translucent()?Paint.WATER:layer;
        var out=buffers.getBuffer(type);
        for (var entry:blocks.entrySet()) {
            var at=entry.getKey();
            pose.pushPose();
            pose.translate(at.getX(),at.getY(),at.getZ());
            var state=entry.getValue();
            var fluid=state.getFluidState();
            if (!fluid.isEmpty() && ItemBlockRenderTypes.getRenderLayer(fluid)==layer)
                mc.getBlockRenderer().renderLiquid(at,this,new Poured(out,pose.last(),at),state,fluid);
            if (state.getRenderShape()==RenderShape.MODEL) block(mc,state,at,pose,out,layer);
            pose.popPose();
        }
        buffers.endBatch(type);
    }
    private void block(Minecraft mc,BlockState state,BlockPos at,PoseStack pose,VertexConsumer out,RenderType layer) {
        var model=mc.getBlockRenderer().getBlockModel(state);
        long seed=state.getSeed(at);
        if (model.getRenderTypes(state,RandomSource.create(seed),ModelData.EMPTY).contains(layer))
            mc.getBlockRenderer().renderBatched(state,at,this,pose,out,true,RandomSource.create(seed),ModelData.EMPTY,layer);
    }

    // ---- the tiny world

    @Override public float getShade(Direction side,boolean shade) {
        if (!shade) return 1;
        return switch (side) { case UP -> 1; case DOWN -> .5f; case NORTH,SOUTH -> .8f; default -> .6f; };
    }
    /** Only block light: the light of the sky would follow the time of day outside the book. */
    @Override public int getBrightness(LightLayer layer,BlockPos p) {
        if (layer==LightLayer.SKY) return 0;
        if (!gloomy) return 15;
        int far=Math.max(Math.abs(p.getX()-MIDDLE),Math.abs(p.getZ()-MIDDLE));
        return 15-far;
    }
    @Override public LevelLightEngine getLightEngine() { return Minecraft.getInstance().level.getLightEngine(); }
    @Override public int getBlockTint(BlockPos p,ColorResolver resolver) {
        return Minecraft.getInstance().level.registryAccess().registryOrThrow(Registries.BIOME).getHolder(biome)
            .map(b -> resolver.getColor(b.value(),p.getX(),p.getZ())).orElse(0xffffff);
    }
    @Override public BlockEntity getBlockEntity(BlockPos p) { return null; }
    @Override public BlockState getBlockState(BlockPos p) { return blocks.getOrDefault(p,Blocks.AIR.defaultBlockState()); }
    @Override public FluidState getFluidState(BlockPos p) { return getBlockState(p).getFluidState(); }
    @Override public int getHeight() { return 16; }
    @Override public int getMinBuildHeight() { return 0; }

    /** Fluids know nothing about poses and write their place within the chunk. */
    private record Poured(VertexConsumer out,PoseStack.Pose pose,BlockPos at) implements VertexConsumer {
        @Override public VertexConsumer vertex(double x,double y,double z) {
            out.vertex(pose.pose(),(float)x-at.getX(),(float)y-at.getY(),(float)z-at.getZ());
            return this;
        }
        @Override public VertexConsumer color(int r,int g,int b,int a) { out.color(r,g,b,a); return this; }
        @Override public VertexConsumer uv(float u,float v) { out.uv(u,v); return this; }
        @Override public VertexConsumer overlayCoords(int u,int v) { out.overlayCoords(u,v); return this; }
        @Override public VertexConsumer uv2(int u,int v) { out.uv2(u,v); return this; }
        @Override public VertexConsumer normal(float x,float y,float z) { out.normal(pose.normal(),x,y,z); return this; }
        @Override public void endVertex() { out.endVertex(); }
        @Override public void defaultColor(int r,int g,int b,int a) { out.defaultColor(r,g,b,a); }
        @Override public void unsetDefaultColor() { out.unsetDefaultColor(); }
    }

    private static final class Paint extends RenderType {
        static final List<RenderType> LAYERS=List.of(solid(),cutoutMipped(),cutout(),translucent());
        /** Vanilla draws water into a separate target on Fabulous graphics, and a screen would never show it. */
        static final RenderType WATER=create("magicdelirium_diorama_water",DefaultVertexFormat.BLOCK,VertexFormat.Mode.QUADS,1536,false,true,
            CompositeState.builder().setLightmapState(LIGHTMAP).setShaderState(RENDERTYPE_TRANSLUCENT_SHADER)
                .setTextureState(BLOCK_SHEET_MIPPED).setTransparencyState(TRANSLUCENT_TRANSPARENCY).createCompositeState(false));
        private Paint() { super("",DefaultVertexFormat.BLOCK,VertexFormat.Mode.QUADS,0,false,false,() -> {},() -> {}); }
    }
}
