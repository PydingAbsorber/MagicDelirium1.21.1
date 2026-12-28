package dev.pyding.delirium.brewing;

import dev.pyding.delirium.client.FieldOutline;
import dev.pyding.delirium.client.screen.FieldBook;
import dev.pyding.delirium.mushroom.Cap;
import dev.pyding.delirium.mushroom.Kind;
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

import static dev.pyding.delirium.MagicDelirium.*;

public final class Kettle extends Block implements EntityBlock {
    // Keep existing saves: 0 empty, 1 water, 2..11 steeping, 12..21 bottled once.
    private static final int CAP=2, READY=12, LEGACY=22, SECOND=23, SIMMER=33, FINISH=43,
        THIRD=83, FOURTH=93, SEW=103, RITUAL=104;
    private static final Infusion[] RITUALS=Infusion.values();
    private static final int[] COLORS={0xd22b58,0x83c837,0xe8a129,0x63d8ff,0xff92d2,0x22ae71,0x7936d6,0xc371ff,0xffd53c,0xf24a16};
    private static int index(int step) { return (step<LEGACY?step-CAP:step-SECOND)%10; }
    public static int tint(int step) {
        if(step>=RITUAL) return RITUALS[(step-RITUAL)/4].color;
        if(step==SEW || step==LEGACY) return 0x964cb0;
        return step<CAP?-1:COLORS[index(step)];
    }
    @Override public Stitching newBlockEntity(BlockPos pos,BlockState state) { return new Stitching(pos,state); }
    public static final IntegerProperty STEP = IntegerProperty.create("step",0,RITUAL+4*RITUALS.length-1);
    public Kettle() { super(Properties.ofFullCopy(Blocks.CAULDRON)); }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) { b.add(STEP); }
    @Override protected VoxelShape getShape(BlockState s, net.minecraft.world.level.BlockGetter l, BlockPos p, CollisionContext c) {
        return Blocks.CAULDRON.defaultBlockState().getShape(l,p,c);
    }
    private static boolean hot(Level l, BlockPos p) {
        var fire = l.getBlockState(p.below());
        return fire.getFluidState().is(net.minecraft.tags.FluidTags.LAVA) || fire.is(BlockTags.FIRE) || CampfireBlock.isLitCampfire(fire);
    }
    @Override public void animateTick(BlockState s, Level l, BlockPos p, RandomSource r) {
        int step=s.getValue(STEP);
        if (step==0 || !hot(l,p)) return;
        var particle = step>=SIMMER && step<FINISH ? ParticleTypes.WITCH : ParticleTypes.BUBBLE_POP;
        l.addParticle(particle,p.getX()+.25+r.nextDouble()*.5,p.getY()+.97,p.getZ()+.25+r.nextDouble()*.5,0,.03,0);
    }

    @Override public void setPlacedBy(Level level,BlockPos pos,BlockState state,
                                       net.minecraft.world.entity.LivingEntity placer,ItemStack stack) {
        if (!level.isClientSide) level.blockEvent(pos,this,1,0);
    }

    @Override protected boolean triggerEvent(BlockState state,Level level,BlockPos pos,int id,int data) {
        if(id!=1) return super.triggerEvent(state,level,pos,id,data);
        if(level.isClientSide) FieldOutline.show(pos);
        return true;
    }

    public static void inspect(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock event) {
        if (!event.getEntity().isShiftKeyDown() || !event.getLevel().getBlockState(event.getPos()).is(POT.get())) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getLevel().isClientSide) FieldBook.inspect(event.getPos());
    }

    @Override public void appendHoverText(ItemStack stack,Item.TooltipContext context,
            java.util.List<net.minecraft.network.chat.Component> lines,TooltipFlag flag) {
        lines.add(tr("field.inspect").copy().withStyle(net.minecraft.ChatFormatting.GREEN));
    }

    @Override protected void tick(BlockState s, ServerLevel l, BlockPos p, RandomSource r) {
        int step=s.getValue(STEP);
        if (step<SIMMER || step>=FINISH) return;
        if (!hot(l,p)) { l.scheduleTick(p,this,20); return; }
        update(l,p,s,step+FINISH-SIMMER);
        l.sendParticles(ParticleTypes.END_ROD,p.getX()+.5,p.getY()+1,p.getZ()+.5,24,.25,.15,.25,.04);
    }

    private static void update(Level l, BlockPos p, BlockState s, int step) {
        l.setBlockAndUpdate(p,s.setValue(STEP,step));
        l.playSound(null,p,net.minecraft.sounds.SoundEvents.BREWING_STAND_BREW,net.minecraft.sounds.SoundSource.BLOCKS,1,1);
    }

    @Override protected ItemInteractionResult useItemOn(ItemStack stack,BlockState s,Level level,BlockPos p,
                                                        Player player,InteractionHand hand,BlockHitResult hit) {
        if (!(level instanceof ServerLevel l)) return ItemInteractionResult.SUCCESS;
        if(s.getValue(STEP)==0) {
            if (!stack.is(Items.WATER_BUCKET)) return hint(player,"water");
            player.setItemInHand(hand,ItemUtils.createFilledResult(stack,player,new ItemStack(Items.BUCKET)));
            update(l,p,s,1);
            return hint(player,"cap");
        }
        return add(l,p,s,stack,player,hand);
    }

    @Override protected void entityInside(BlockState state,Level level,BlockPos p,net.minecraft.world.entity.Entity e) {
        if(!(level instanceof ServerLevel l) || !(e instanceof net.minecraft.world.entity.item.ItemEntity item)
            || !e.isAlive() || state.getValue(STEP)==0 || e.getY()<p.getY()+.2
            || Math.abs(e.getX()-p.getX()-.5)>.38 || Math.abs(e.getZ()-p.getZ()-.5)>.38) return;
        // Don't rescan a full field every tick for a dropped item below the stat threshold.
        if(item.getPersistentData().getLong(ID+".retryAt")>l.getGameTime()) return;
        var stack=item.getItem().copy();
        if(stack.isEmpty() || stack.is(Items.GLASS_BOTTLE) || !hot(l,p)) return;
        add(l,p,state,stack,null,null);
        if(stack.isEmpty()) item.discard();
        else if(stack.getCount()!=item.getItem().getCount()) item.setItem(stack);
        else item.getPersistentData().putLong(ID+".retryAt",l.getGameTime()+10);
    }

    @Override protected void onRemove(BlockState state,Level l,BlockPos p,BlockState next,boolean moving) {
        if(!l.isClientSide && !next.is(this) && state.getValue(STEP)==SEW && l.getBlockEntity(p) instanceof Stitching craft)
            craft.refund(stack->popResource(l,p,stack));
        if(!l.isClientSide && !next.is(this) && state.getValue(STEP)>=RITUAL)
            refundRitual((ServerLevel)l,p,null,state.getValue(STEP));
        super.onRemove(state,l,p,next,moving);
    }

    private static void give(ServerLevel l,BlockPos p,Player player,ItemStack result) {
        if(player==null) popResource(l,p.above(),result);
        else player.getInventory().placeItemBackInInventory(result);
    }

    private static final int[] ORDER={CAP,SECOND,THIRD,FOURTH,SIMMER};
    private ItemInteractionResult add(ServerLevel l,BlockPos p,BlockState s,ItemStack stack,Player player,InteractionHand hand) {
        int step=s.getValue(STEP);
        boolean start=step==1 || step==LEGACY;
        if(step>=RITUAL) return infuse(l,p,s,stack,player,step);
        if(start) for(var ritual:RITUALS) if(stack.is(ritual.ingredient(0))) {
            if(!hot(l,p)) return hint(player,"heat");
            if(!Infusion.enough(MushroomField.scan(l,p).stats())) return requirement(player);
            stack.consume(1,player);
            update(l,p,s,RITUAL+4*ritual.ordinal());
            return hint(player,"need",ritual.ingredient(1).getDescription());
        }
        if(step==SEW || start && (stack.is(Items.LEATHER) || stack.is(Items.STRING)))
            return stitch(l,p,s,stack,player);
        if(start) {
            if (!hot(l,p)) return hint(player,"heat");
            if (!(stack.getItem() instanceof BlockItem bi && bi.getBlock() instanceof Cap cap)) return hint(player,"cap");
            stack.consume(1,player);
            update(l,p,s,CAP+cap.kind.ordinal());
            return hint(player,"need",cap.kind.ingredientName(0));
        }
        int index=index(step),stage=step-index;
        Kind k=Kind.values()[index];
        // Also drain old saved kettles that had already received a finishing ingredient.
        if(stage==READY || stage>=FINISH && stage<THIRD) {
            if(player==null || !stack.is(Items.GLASS_BOTTLE)) return hint(player,"bottle");
            var drink=k.brew().bottle("");
            drink.set(STATS.get(),MushroomField.scan(l,p).stats());
            stack.shrink(1);
            player.setItemInHand(hand,drink);
            if(!stack.isEmpty()) give(l,p,player,stack);
            update(l,p,s,0);
            return ItemInteractionResult.CONSUME;
        }
        for(int i=0;i<4;i++) if(stage==ORDER[i]) {
            if(stack.isEmpty()) {
                give(l,p,player,new ItemStack(k.cap()));
                for(int j=0;j<i;j++) give(l,p,player,new ItemStack(k.ingredient(j)));
                update(l,p,s,1);
                return hint(player,"cap");
            }
            if(!hot(l,p)) return hint(player,"heat");
            if(!k.accepts(i,stack)) return hint(player,"need",k.ingredientName(i));
            stack.consume(1,player);
            update(l,p,s,ORDER[i+1]+index);
            if(i<3) return hint(player,"need",k.ingredientName(i+1));
            l.scheduleTick(p,this,120);
            return hint(player,"wait");
        }
        if(!hot(l,p)) return hint(player,"heat");
        if(!l.getBlockTicks().hasScheduledTick(p,this)) l.scheduleTick(p,this,120);
        return hint(player,"wait");
    }

    // Four consecutive states per weather. The state also records exactly what to refund.
    private static void refundRitual(ServerLevel l,BlockPos p,Player player,int step) {
        var recipe=RITUALS[(step-RITUAL)/4];
        for(int i=0;i<=(step-RITUAL)%4;i++) give(l,p,player,new ItemStack(recipe.ingredient(i)));
    }

    private static ItemInteractionResult requirement(Player player) {
        return hint(player,"ritual.cost",Infusion.POWER,Infusion.RADIUS,Infusion.DURATION);
    }

    private static ItemInteractionResult infuse(ServerLevel l,BlockPos p,BlockState s,ItemStack stack,Player player,int step) {
        var recipe=RITUALS[(step-RITUAL)/4];
        int slot=(step-RITUAL)%4+1;
        if(stack.isEmpty()) {
            update(l,p,s,1);
            refundRitual(l,p,player,step);
            return hint(player,"cap");
        }
        if(!hot(l,p)) return hint(player,"heat");
        if(slot<4) {
            if(!stack.is(recipe.ingredient(slot))) return hint(player,"need",recipe.ingredient(slot).getDescription());
            stack.consume(1,player);
            update(l,p,s,step+1);
            return slot==3?hint(player,"ritual.last"):hint(player,"need",recipe.ingredient(slot+1).getDescription());
        }
        if(!(stack.getItem() instanceof BlockItem item && item.getBlock() instanceof Cap)) return hint(player,"ritual.last");
        if(!Infusion.enough(MushroomField.scan(l,p).stats())) return requirement(player);
        var result=recipe.apply(stack);
        stack.consume(1,player);
        update(l,p,s,0);
        give(l,p,player,result);
        l.sendParticles(ParticleTypes.ENCHANT,p.getX()+.5,p.getY()+1,p.getZ()+.5,32,.4,.5,.4,.6);
        return hint(player,"infused",tr("field."+recipe.weather.ordinal()+".sky"));
    }

    private static ItemInteractionResult stitch(ServerLevel l,BlockPos p,BlockState s,ItemStack stack,Player player) {
        if(!(l.getBlockEntity(p) instanceof Stitching c)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if(stack.isEmpty()) {
            c.refund(item->give(l,p,player,item));
            update(l,p,s,1);
            return hint(player,"cap");
        }
        if(!hot(l,p)) return hint(player,"heat");
        Kind cap=stack.getItem() instanceof BlockItem bi && bi.getBlock() instanceof Cap b ? b.kind:null;
        int leather=stack.is(Items.LEATHER)?Math.min(16-c.leather,stack.getCount()):0;
        int thread=stack.is(Items.STRING)?Math.min(8-c.thread,stack.getCount()):0;
        if(cap!=null && (c.caps.contains(cap) || c.caps.size()==3)) return hint(player,"distinct");
        if(cap==null && leather+thread==0) return hint(player,"sewing",c.leather,c.thread,c.caps.size());
        boolean done=c.leather+leather==16 && c.thread+thread==8 && c.caps.size()+(cap==null?0:1)==3;
        if(done || s.getValue(STEP)!=SEW) {
            var stats=MushroomField.scan(l,p).stats();
            if(stats.power()<30 || stats.radius()<30 || stats.duration()<30) return hint(player,"weak");
        }
        stack.consume(cap!=null?1:leather+thread,player);
        c.leather+=leather;
        c.thread+=thread;
        if(cap!=null) c.caps.add(cap);
        c.setChanged();
        if(done) {
            c.clear();
            update(l,p,s,0);
            give(l,p,player,new ItemStack(BELT.get()));
            return hint(player,"sewn");
        }
        update(l,p,s,SEW);
        return hint(player,"sewing",c.leather,c.thread,c.caps.size());
    }
    private static ItemInteractionResult hint(Player player,String key,Object... args) {
        if(player!=null) player.displayClientMessage(tr(key,args),true);
        return ItemInteractionResult.CONSUME;
    }
}
