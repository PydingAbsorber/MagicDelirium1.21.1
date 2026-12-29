package dev.pyding.delirium.mushroom;

import dev.pyding.delirium.MagicDelirium;
import dev.pyding.delirium.brewing.Infusion;
import dev.pyding.delirium.item.Hat;
import net.minecraft.core.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.material.*;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED;

public final class Cap extends Block implements EntityBlock, SimpleWaterloggedBlock {
    public static final IntegerProperty SKY=IntegerProperty.create("infused_sky",0,3);
    public static final IntegerProperty AGE = BlockStateProperties.AGE_2;
    static final VoxelShape[] SHAPES = {box(5,0,5,11,5,11), box(4,0,4,12,9,12), box(2,0,2,14,14,14)};
    public final Kind kind;

    public Cap(Kind kind) {
        super(Properties.of().noCollission().instabreak().sound(SoundType.FUNGUS).randomTicks()
            .lightLevel(s -> s.getValue(AGE) == 2 && kind == Kind.WICK ? 12 : 0));
        this.kind = kind;
        registerDefaultState(defaultBlockState().setValue(AGE, 2).setValue(WATERLOGGED,false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(AGE,WATERLOGGED,SKY); }
    @Override protected java.util.List<ItemStack> getDrops(BlockState state,LootParams.Builder loot) {
        var drops=super.getDrops(state,loot);
        int sky=state.getValue(SKY);
        if(sky==0) return drops;
        var ritual=Infusion.values()[sky-1];
        var result=new java.util.ArrayList<>(drops);
        result.replaceAll(stack->stack.is(asItem())?ritual.apply(stack):stack);
        return result;
    }

    @Override protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return SHAPES[s.getValue(AGE)];
    }
    @Override protected boolean canSurvive(BlockState s, LevelReader l, BlockPos p) {
        return l.getBlockState(p.below()).isFaceSturdy(l, p.below(), Direction.UP);
    }
    @Override public boolean canPlaceLiquid(Player player,BlockGetter l,BlockPos p,BlockState s,Fluid f) {
        return kind==Kind.PRICKLE && !s.getValue(WATERLOGGED) && f==Fluids.WATER;
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        var fluid=context.getLevel().getFluidState(context.getClickedPos());
        return defaultBlockState().setValue(WATERLOGGED,kind==Kind.PRICKLE && fluid.isSourceOfType(Fluids.WATER));
    }
    @Override protected FluidState getFluidState(BlockState s) {
        return s.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(s);
    }
    @Override protected BlockState updateShape(BlockState s, Direction d, BlockState n, LevelAccessor l, BlockPos p, BlockPos q) {
        if (s.getValue(WATERLOGGED)) l.scheduleTick(p,Fluids.WATER,Fluids.WATER.getTickDelay(l));
        return d == Direction.DOWN && !canSurvive(s,l,p) ? Blocks.AIR.defaultBlockState() : s;
    }
    @Override protected boolean isRandomlyTicking(BlockState s) { return s.getValue(AGE) < 2; }
    @Override protected void randomTick(BlockState s, ServerLevel l, BlockPos p, RandomSource random) {
        l.setBlockAndUpdate(p, s.cycle(AGE));
    }
    @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new Mycelium(p, s); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> type) {
        if (type!=MagicDelirium.ROOT.get()) return null;
        if (l.isClientSide) return (world,p,state,be) -> ((Mycelium)be).sparkle(world,kind);
        return
            (world, p, state, be) -> ((Mycelium)be).pulse((ServerLevel)world, state, kind);
    }
    /** These serve a base rather than a battle, so they keep the power of the hat they were planted in. */
    public static final java.util.Set<Kind> PEACEFUL=java.util.EnumSet.of(Kind.DOZE,Kind.CHILL,Kind.PUFF,Kind.HICCUP);
    @Override public void setPlacedBy(Level level,BlockPos p,BlockState s,net.minecraft.world.entity.LivingEntity placer,ItemStack stack) {
        super.setPlacedBy(level,p,s,placer,stack);
        if (!level.isClientSide && level.getBlockEntity(p) instanceof Mycelium fresh) fresh.settle(kind);
        if (!(level instanceof ServerLevel l) || !(placer instanceof net.minecraft.server.level.ServerPlayer player)
            || !PEACEFUL.contains(kind) || Hat.worn(player)!=kind || !(l.getBlockEntity(p) instanceof Mycelium root)) return;
        root.charge(player);
        if (kind==Kind.HICCUP) Trails.of(l).add(l,p,player,root);
        else player.displayClientMessage(MagicDelirium.tr("hat.charged",getName()),true);
    }
    @Override protected void onRemove(BlockState s,Level level,BlockPos p,BlockState next,boolean moving) {
        if (kind==Kind.HICCUP && !next.is(this) && level instanceof ServerLevel l && l.getBlockEntity(p) instanceof Mycelium root && root.owner!=null)
            Trails.of(l).remove(root.owner,GlobalPos.of(l.dimension(),p));
        super.onRemove(s,level,p,next,moving);
    }
    @Override protected InteractionResult useWithoutItem(BlockState s, Level l, BlockPos p, Player player, BlockHitResult hit) {
        if (kind==Kind.HICCUP && Hat.worn(player)==Kind.HICCUP) {
            if (player instanceof net.minecraft.server.level.ServerPlayer viewer) Trails.of(viewer.serverLevel()).show(viewer,p);
            return InteractionResult.sidedSuccess(l.isClientSide);
        }
        if (!l.isClientSide) Mycelium.tell(player, p, kind, "touch");
        return InteractionResult.sidedSuccess(l.isClientSide);
    }
    @Override public BlockState playerWillDestroy(Level l, BlockPos p, BlockState s, Player player) {
        if (!l.isClientSide) Mycelium.tell(player, p, kind, "break");
        return super.playerWillDestroy(l,p,s,player);
    }
}
