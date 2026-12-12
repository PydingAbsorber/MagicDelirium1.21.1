package dev.pyding.delirium;

import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import static dev.pyding.delirium.Magic.*;

final class Kettle extends Block {
    // Keep existing saves: 0 empty, 1 water, 2..11 steeping, 12..21 bottled once.
    private static final int CAP=2, READY=12, BASE=22, STIR=23, SIMMER=33, FINISH=43,
        DOUBLE=53, WARD=63, SHARE=73;
    static final IntegerProperty STEP = IntegerProperty.create("step",0,82);
    static final int[] X = {0,0,4,-4,4,-4}, Z = {-4,4,0,0,-4,4};
    Kettle() { super(Properties.ofFullCopy(Blocks.CAULDRON)); }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) { b.add(STEP); }
    @Override protected VoxelShape getShape(BlockState s, net.minecraft.world.level.BlockGetter l, BlockPos p, CollisionContext c) {
        return Blocks.CAULDRON.defaultBlockState().getShape(l,p,c);
    }
    private static boolean hot(Level l, BlockPos p) {
        var fire = l.getBlockState(p.below());
        return fire.is(BlockTags.FIRE) || CampfireBlock.isLitCampfire(fire);
    }
    @Override public void animateTick(BlockState s, Level l, BlockPos p, RandomSource r) {
        int step=s.getValue(STEP);
        if (step==0 || !hot(l,p)) return;
        var particle = step>=SIMMER && step<FINISH ? ParticleTypes.WITCH : ParticleTypes.BUBBLE_POP;
        l.addParticle(particle,p.getX()+.25+r.nextDouble()*.5,p.getY()+.97,p.getZ()+.25+r.nextDouble()*.5,0,.03,0);
    }

    private static BlockPos slot(BlockPos center, int index, Rotation rotation) {
        return center.offset(new BlockPos(X[index],0,Z[index]).rotate(rotation));
    }

    // Pick the most complete rotation, so the first planting sets the player's orientation.
    private static boolean aligned(ServerLevel l, BlockPos p, Kind k, Player player) {
        int best=-1;
        Rotation chosen=Rotation.NONE;
        for (Rotation rotation : Rotation.values()) {
            int found=0;
            for (int i=0;i<k.pattern.length;i++)
                if (l.getBlockState(slot(p,i,rotation)).is(CAPS.get(k.pattern[i]).get())) found++;
            if (found==k.pattern.length) return true;
            if (found>best) { best=found; chosen=rotation; }
        }
        for (int i=0;i<k.pattern.length;i++) {
            var at=slot(p,i,chosen);
            Cap need=CAPS.get(k.pattern[i]).get();
            if (l.getBlockState(at).is(need)) continue;
            for (int j=0;j<24;j++) {
                double t=j/24.0;
                l.sendParticles(ParticleTypes.END_ROD,p.getX()+.5+(at.getX()-p.getX())*t,
                    p.getY()+1.2, p.getZ()+.5+(at.getZ()-p.getZ())*t,1,0,0,0,0);
            }
            l.sendParticles(ParticleTypes.HAPPY_VILLAGER,at.getX()+.5,at.getY()+.45,at.getZ()+.5,40,.19,.3,.19,.01);
            hint(player,"missing",need.getName());
            break;
        }
        return false;
    }

    @Override protected void tick(BlockState s, ServerLevel l, BlockPos p, RandomSource r) {
        int step=s.getValue(STEP);
        if (step<SIMMER || step>=FINISH || !hot(l,p)) return;
        update(l,p,s,step+FINISH-SIMMER);
        l.sendParticles(ParticleTypes.END_ROD,p.getX()+.5,p.getY()+1,p.getZ()+.5,24,.25,.15,.25,.04);
    }

    private static void update(Level l, BlockPos p, BlockState s, int step) {
        l.setBlockAndUpdate(p,s.setValue(STEP,step));
        l.playSound(null,p,net.minecraft.sounds.SoundEvents.BREWING_STAND_BREW,net.minecraft.sounds.SoundSource.BLOCKS,1,1);
    }

    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState s, Level level, BlockPos p,
                                                        Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level instanceof ServerLevel l)) return ItemInteractionResult.SUCCESS;
        int step=s.getValue(STEP);
        if (step==0) {
            if (!stack.is(Items.WATER_BUCKET)) return hint(player,"water");
            player.setItemInHand(hand,ItemUtils.createFilledResult(stack,player,new ItemStack(Items.BUCKET)));
            update(l,p,s,1);
            return hint(player,"wart");
        }
        if (step==1 || step==BASE) {
            if (!hot(l,p)) return hint(player,"heat");
            if (step==1) {
                if (!stack.is(Items.NETHER_WART)) return hint(player,"wart");
                stack.consume(1,player);
                update(l,p,s,BASE);
                return hint(player,"cap");
            }
            if (!(stack.getItem() instanceof BlockItem bi && bi.getBlock() instanceof Cap cap)) return hint(player,"cap");
            stack.consume(1,player);
            update(l,p,s,CAP+cap.kind.ordinal());
            return hint(player,"need",cap.kind.ingredient.getDescription());
        }
        int index=step<BASE ? (step-CAP)%10 : (step-STIR)%10;
        Kind k=Kind.values()[index];
        int stage=step-index;
        if (stage==READY || stage>=DOUBLE) {
            if (!stack.is(Items.GLASS_BOTTLE)) return hint(player,"bottle");
            var drink=k.brew().bottle(stage==WARD ? Elixir.WARD : stage==SHARE ? Elixir.SHARE : "");
            player.setItemInHand(hand,ItemUtils.createFilledResult(stack,player,drink));
            update(l,p,s,stage==DOUBLE ? READY+index : 0);
            return stage==DOUBLE ? hint(player,"another") : ItemInteractionResult.CONSUME;
        }
        if (stack.isEmpty() && player.isShiftKeyDown() && (stage==CAP || stage==STIR)) {
            popResource(l,p,new ItemStack(k.cap()));
            if (stage==STIR) popResource(l,p,new ItemStack(k.ingredient));
            update(l,p,s,BASE);
            return hint(player,"cap");
        }
        if (!hot(l,p)) return hint(player,"heat");
        if (stage==CAP) {
            if (!stack.is(k.ingredient)) return hint(player,"need",k.ingredient.getDescription());
            stack.consume(1,player);
            update(l,p,s,STIR+index);
            return hint(player,"stir");
        }
        if (stage==STIR) {
            if (!stack.is(Items.STICK)) return hint(player,"stir");
            if (!aligned(l,p,k,player)) return ItemInteractionResult.CONSUME;
            update(l,p,s,SIMMER+index);
            l.scheduleTick(p,this,120);
            return hint(player,"wait");
        }
        if (stage==SIMMER) {
            if (!l.getBlockTicks().hasScheduledTick(p,this)) l.scheduleTick(p,this,120);
            return hint(player,"wait");
        }
        int finish=stack.is(Items.REDSTONE) ? DOUBLE : stack.is(Items.GLOWSTONE_DUST) ? WARD
            : stack.is(Items.DRAGON_BREATH) ? SHARE : 0;
        if (finish==0) return hint(player,"finish");
        if (finish==SHARE) player.setItemInHand(hand,ItemUtils.createFilledResult(stack,player,new ItemStack(Items.GLASS_BOTTLE)));
        else stack.consume(1,player);
        update(l,p,s,finish+index);
        return hint(player,"bottle");
    }
    private static ItemInteractionResult hint(Player player, String key, Object... args) {
        player.displayClientMessage(tr(key,args),true);
        return ItemInteractionResult.CONSUME;
    }
}
