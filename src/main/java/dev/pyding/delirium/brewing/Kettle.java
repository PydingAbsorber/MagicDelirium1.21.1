package dev.pyding.delirium.brewing;

import dev.pyding.delirium.client.FieldOutline;
import dev.pyding.delirium.client.screen.FieldBook;
import dev.pyding.delirium.item.Hat;
import dev.pyding.delirium.mushroom.Cap;
import dev.pyding.delirium.mushroom.Kind;
import dev.pyding.delirium.mushroom.Stash;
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
    private static final int HAT_CRAFT=RITUAL+12, HAT_CHARM=HAT_CRAFT+1;
    /** What the field must reach to make a mushroom hat, and to infuse one. */
    public static final int HAT_STATS=100, CHARM_STATS=150, HAT_CAPS=5, HAT_BLOCKS=8, HAT_SLIME=4, CHARM_CAPS=3;
    private static final int[] COLORS={0xd22b58,0x83c837,0xe8a129,0x63d8ff,0xff92d2,0x22ae71,0x7936d6,0xc371ff,0xffd53c,0xf24a16};
    private static int index(int step) { return (step<LEGACY?step-CAP:step-SECOND)%10; }
    public static int tint(int step) {
        if(step>=HAT_CRAFT) return step==HAT_CRAFT?0xc2543c:0xe07ff0;
        if(step>=RITUAL) return RITUALS[(step-RITUAL)/4].color;
        if(step==SEW || step==LEGACY) return 0x964cb0;
        return step<CAP?-1:COLORS[index(step)];
    }
    @Override public Stitching newBlockEntity(BlockPos pos,BlockState state) { return new Stitching(pos,state); }
    @Override public <T extends net.minecraft.world.level.block.entity.BlockEntity> net.minecraft.world.level.block.entity.BlockEntityTicker<T> getTicker(
            Level level,BlockState state,net.minecraft.world.level.block.entity.BlockEntityType<T> type) {
        if(level.isClientSide || type!=STITCHING.get()) return null;
        return (l,p,s,be) -> { if((l.getGameTime()+p.hashCode())%20==0) work((ServerLevel)l,p,s,(Stitching)be); };
    }
    /** A slimy hat asks a fifth less of the field. */
    static int price(int stat,boolean cheap) { return cheap?stat-stat/5:stat; }
    private static boolean cheap(Level l,BlockPos p) { return Hat.brewer(l,p)==Kind.SNOT; }
    private static boolean ready(int step) {
        int stage=step-index(step);
        return step>=CAP && step<SEW && step!=LEGACY && (stage==READY || stage>=FINISH && stage<THIRD);
    }

    /** Hats which do something while nobody clicks: ageing and automatic brewing. */
    private void work(ServerLevel l,BlockPos p,BlockState s,Stitching c) {
        int step=s.getValue(STEP);
        boolean done=ready(step);
        if(!done && c.aging!=0) { c.aging=0; c.setChanged(); }
        var hat=Hat.brewer(l,p);
        if(done && hat==Kind.DOZE && c.aging==0) { c.aging=l.getGameTime(); c.setChanged(); }
        if(done && c.aging!=0) l.sendParticles(ParticleTypes.ENCHANT,p.getX()+.5,p.getY()+1.2,p.getZ()+.5,3,.2,.1,.2,.1);
        if(hat!=Kind.WICK) return;
        if(step==0) {
            if(!hot(l,p) || choice(l,p)==null) return;
            boolean spring=false;
            for(var side:Direction.Plane.HORIZONTAL) spring|=l.getFluidState(p.relative(side)).isSourceOfType(net.minecraft.world.level.material.Fluids.WATER);
            if(!spring) {
                if(Stash.take(l,p,i -> i.is(Items.WATER_BUCKET),false).isEmpty()) return;
                Stash.put(l,p,new ItemStack(Items.BUCKET));
            }
            update(l,p,s,1);
        } else if(step==1 || step==LEGACY) {
            var kind=choice(l,p);
            if(kind!=null && hot(l,p)) feed(l,p,s,i -> plain(i,kind));
        } else if(done) {
            if(Stash.take(l,p,i -> i.is(Items.GLASS_BOTTLE),false).isEmpty()) return;
            for(var drink:pour(l,p,Kind.values()[index(step)])) Stash.put(l,p,drink);
            update(l,p,s,0);
        } else if(step<SEW) {
            var kind=Kind.values()[index(step)];
            for(int i=0;i<4;i++) if(step-index(step)==ORDER[i]) {
                int slot=i;
                feed(l,p,s,stack -> kind.accepts(slot,stack));
                return;
            }
        }
    }
    private static boolean plain(ItemStack stack,Kind kind) {
        // Never boil a mushroom which carries a weather infusion.
        return stack.is(kind.cap().asItem()) && stack.getTagElement("BlockStateTag")==null;
    }
    private void feed(ServerLevel l,BlockPos p,BlockState s,java.util.function.Predicate<ItemStack> wanted) {
        if(!hot(l,p)) return;
        var stack=Stash.take(l,p,wanted,false);
        if(stack.isEmpty()) return;
        add(l,p,s,stack,null,null);
        if(!stack.isEmpty()) Stash.put(l,p,stack);
    }
    /** The first potion whose every ingredient and bottle is waiting beside the kettle. */
    private static Kind choice(ServerLevel l,BlockPos p) {
        if(Stash.take(l,p,i -> i.is(Items.GLASS_BOTTLE),true).isEmpty()) return null;
        for(var k:Kind.values()) {
            boolean all=!Stash.take(l,p,i -> plain(i,k),true).isEmpty();
            for(int i=0;i<4 && all;i++) { int slot=i; all=!Stash.take(l,p,stack -> k.accepts(slot,stack),true).isEmpty(); }
            if(all) return k;
        }
        return null;
    }

    /** Fills one bottle, or two under a zombie hat. */
    private static java.util.List<ItemStack> pour(ServerLevel l,BlockPos p,Kind k) {
        var field=MushroomField.scan(l,p);
        var stats=field.stats();
        if(l.getBlockEntity(p) instanceof Stitching c && c.aging!=0)
            stats=stats.raise(1+Math.min(10,(l.getGameTime()-c.aging)/1200)*.03);
        if(field.hat==Kind.FUSE && l.random.nextInt(10)<3) {
            stats=stats.raise(1.5);
            l.sendParticles(ParticleTypes.TOTEM_OF_UNDYING,p.getX()+.5,p.getY()+1,p.getZ()+.5,30,.3,.3,.3,.3);
        }
        var drink=k.brew().bottle("");
        stats.save(drink);
        return field.hat==Kind.ZOMBIUM?java.util.List.of(drink,drink.copy()):java.util.List.of(drink);
    }

    /** A frugal hat returns each ingredient with a chance of 35%, but only once nothing can be taken back. */
    private static void thrift(ServerLevel l,BlockPos p,Player player,ItemStack... used) {
        if(Hat.brewer(l,p)!=Kind.CHILL) return;
        for(var stack:used) {
            int saved=0;
            for(int i=0;i<stack.getCount();i++) if(l.random.nextInt(100)<35) saved++;
            if(saved>0) give(l,p,player,stack.copyWithCount(saved));
        }
    }

    public static final IntegerProperty STEP = IntegerProperty.create("step",0,HAT_CHARM);
    public Kettle() { super(Properties.copy(Blocks.CAULDRON)); }
    @Override public void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) { b.add(STEP); }
    @Override public VoxelShape getShape(BlockState s, net.minecraft.world.level.BlockGetter l, BlockPos p, CollisionContext c) {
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

    @Override public boolean triggerEvent(BlockState state,Level level,BlockPos pos,int id,int data) {
        if(id!=1) return super.triggerEvent(state,level,pos,id,data);
        if(level.isClientSide) FieldOutline.show(pos);
        return true;
    }

    public static void inspect(net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock event) {
        if (!event.getEntity().isShiftKeyDown() || !event.getLevel().getBlockState(event.getPos()).is(POT.get())) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getLevel().isClientSide) FieldBook.inspect(event.getPos());
    }

    @Override public void appendHoverText(ItemStack stack,net.minecraft.world.level.BlockGetter context,
            java.util.List<net.minecraft.network.chat.Component> lines,TooltipFlag flag) {
        lines.add(tr("field.inspect").copy().withStyle(net.minecraft.ChatFormatting.GREEN));
    }

    @Override public void tick(BlockState s, ServerLevel l, BlockPos p, RandomSource r) {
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

    @Override public InteractionResult use(BlockState s,Level level,BlockPos p,
                                                        Player player,InteractionHand hand,BlockHitResult hit) {
        var stack=player.getItemInHand(hand);
        if (!(level instanceof ServerLevel l)) return InteractionResult.SUCCESS;
        if(s.getValue(STEP)==0) {
            if (!stack.is(Items.WATER_BUCKET)) return hint(player,"water");
            player.setItemInHand(hand,ItemUtils.createFilledResult(stack,player,new ItemStack(Items.BUCKET)));
            update(l,p,s,1);
            return hint(player,"cap");
        }
        return add(l,p,s,stack,player,hand);
    }

    @Override public void entityInside(BlockState state,Level level,BlockPos p,net.minecraft.world.entity.Entity e) {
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

    @Override public void onRemove(BlockState state,Level l,BlockPos p,BlockState next,boolean moving) {
        if(!l.isClientSide && !next.is(this) && (state.getValue(STEP)==SEW || state.getValue(STEP)>=HAT_CRAFT) && l.getBlockEntity(p) instanceof Stitching craft)
            craft.refund(stack->popResource(l,p,stack));
        if(!l.isClientSide && !next.is(this) && state.getValue(STEP)>=RITUAL && state.getValue(STEP)<HAT_CRAFT)
            refundRitual((ServerLevel)l,p,null,state.getValue(STEP));
        super.onRemove(state,l,p,next,moving);
    }

    private static void give(ServerLevel l,BlockPos p,Player player,ItemStack result) {
        if(player==null) popResource(l,p.above(),result);
        else player.getInventory().placeItemBackInInventory(result);
    }

    private static final int[] ORDER={CAP,SECOND,THIRD,FOURTH,SIMMER};
    private InteractionResult add(ServerLevel l,BlockPos p,BlockState s,ItemStack stack,Player player,InteractionHand hand) {
        int step=s.getValue(STEP);
        boolean start=step==1 || step==LEGACY;
        if(step==HAT_CRAFT || start && stack.is(Items.LEATHER_HELMET)) return hat(l,p,s,stack,player);
        if(step==HAT_CHARM || start && stack.is(HAT.get())) return charm(l,p,s,stack,player);
        if(step>=RITUAL) return infuse(l,p,s,stack,player,step);
        if(start && stack.getItem() instanceof Elixir) return concentrate(l,p,s,stack,player);
        if(start) for(var ritual:RITUALS) if(stack.is(ritual.ingredient(0))) {
            if(!hot(l,p)) return hint(player,"heat");
            if(!Infusion.enough(MushroomField.scan(l,p).stats(),cheap(l,p))) return requirement(l,p,player);
            Splash.spend(stack,1,player);
            update(l,p,s,RITUAL+4*ritual.ordinal());
            return hint(player,"need",ritual.ingredient(1).getDescription());
        }
        if(step==SEW || start && (stack.is(Items.LEATHER) || stack.is(Items.STRING)))
            return stitch(l,p,s,stack,player);
        if(start) {
            if (!hot(l,p)) return hint(player,"heat");
            if (!(stack.getItem() instanceof BlockItem bi && bi.getBlock() instanceof Cap cap)) return hint(player,"cap");
            Splash.spend(stack,1,player);
            update(l,p,s,CAP+cap.kind.ordinal());
            return hint(player,"need",cap.kind.ingredientName(0));
        }
        int index=index(step),stage=step-index;
        Kind k=Kind.values()[index];
        // Also drain old saved kettles that had already received a finishing ingredient.
        if(stage==READY || stage>=FINISH && stage<THIRD) {
            if(player==null || !stack.is(Items.GLASS_BOTTLE)) return hint(player,"bottle");
            var drinks=pour(l,p,k);
            stack.shrink(1);
            var rest=stack.copy();
            player.setItemInHand(hand,drinks.get(0));
            for(var drink:drinks.subList(1,drinks.size())) give(l,p,player,drink);
            if(!rest.isEmpty()) give(l,p,player,rest);
            update(l,p,s,0);
            return InteractionResult.CONSUME;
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
            Splash.spend(stack,1,player);
            update(l,p,s,ORDER[i+1]+index);
            if(i<3) return hint(player,"need",k.ingredientName(i+1));
            l.scheduleTick(p,this,120);
            thrift(l,p,player,new ItemStack(k.cap()),new ItemStack(k.ingredient(0)),new ItemStack(k.ingredient(1)),
                new ItemStack(k.ingredient(2)),new ItemStack(k.ingredient(3)));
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

    private static InteractionResult requirement(ServerLevel l,BlockPos p,Player player) {
        boolean cheap=cheap(l,p);
        return hint(player,"ritual.cost",BrewStats.price(price(Infusion.POWER,cheap),price(Infusion.RADIUS,cheap),price(Infusion.DURATION,cheap)));
    }

    private static InteractionResult infuse(ServerLevel l,BlockPos p,BlockState s,ItemStack stack,Player player,int step) {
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
            Splash.spend(stack,1,player);
            update(l,p,s,step+1);
            return slot==3?hint(player,"ritual.last"):hint(player,"need",recipe.ingredient(slot+1).getDescription());
        }
        if(!(stack.getItem() instanceof BlockItem item && item.getBlock() instanceof Cap)) return hint(player,"ritual.last");
        if(!Infusion.enough(MushroomField.scan(l,p).stats(),cheap(l,p))) return requirement(l,p,player);
        var result=recipe.apply(stack);
        Splash.spend(stack,1,player);
        update(l,p,s,0);
        give(l,p,player,result);
        for(int i=0;i<4;i++) thrift(l,p,player,new ItemStack(recipe.ingredient(i)));
        l.sendParticles(ParticleTypes.ENCHANT,p.getX()+.5,p.getY()+1,p.getZ()+.5,32,.4,.5,.4,.6);
        return hint(player,"infused",tr("field."+recipe.weather.ordinal()+".sky"));
    }

    /** A thorny hat boils a finished potion down once more. */
    private static InteractionResult concentrate(ServerLevel l,BlockPos p,BlockState s,ItemStack stack,Player player) {
        if(Hat.brewer(l,p)!=Kind.PRICKLE) return hint(player,"cap");
        if(!hot(l,p)) return hint(player,"heat");
        if(Elixir.concentrated(stack)) return hint(player,"concentrate.twice");
        var result=stack.copyWithCount(1);
        BrewStats.of(stack).raise(1.25).save(result);
        Elixir.concentrate(result);
        Splash.spend(stack,1,player);
        update(l,p,s,0);
        give(l,p,player,result);
        l.sendParticles(ParticleTypes.WITCH,p.getX()+.5,p.getY()+1,p.getZ()+.5,24,.25,.2,.25,.05);
        return hint(player,"concentrate.done");
    }

    private static InteractionResult stitch(ServerLevel l,BlockPos p,BlockState s,ItemStack stack,Player player) {
        if(!(l.getBlockEntity(p) instanceof Stitching c)) return InteractionResult.PASS;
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
            int least=price(30,cheap(l,p));
            if(stats.power()<least || stats.radius()<least || stats.duration()<least) return hint(player,"weak",BrewStats.price(least));
        }
        Splash.spend(stack,cap!=null?1:leather+thread,player);
        c.leather+=leather;
        c.thread+=thread;
        if(cap!=null) c.caps.add(cap);
        c.setChanged();
        if(done) {
            thrift(l,p,player,new ItemStack(Items.LEATHER,16),new ItemStack(Items.STRING,8));
            for(var k:c.caps) thrift(l,p,player,new ItemStack(k.cap()));
            c.clear();
            update(l,p,s,0);
            give(l,p,player,new ItemStack(BELT.get()));
            return hint(player,"sewn");
        }
        update(l,p,s,SEW);
        return hint(player,"sewing",c.leather,c.thread,c.caps.size());
    }
    private static boolean reaches(ServerLevel l,BlockPos p,int least) {
        var stats=MushroomField.scan(l,p).stats();
        return stats.power()>=least && stats.radius()>=least && stats.duration()>=least;
    }

    private static InteractionResult hat(ServerLevel l,BlockPos p,BlockState s,ItemStack stack,Player player) {
        if(!(l.getBlockEntity(p) instanceof Stitching c)) return InteractionResult.PASS;
        if(stack.isEmpty()) return cancel(l,p,s,c,player);
        if(!hot(l,p)) return hint(player,"heat");
        if(s.getValue(STEP)!=HAT_CRAFT) {
            if(!reaches(l,p,price(HAT_STATS,cheap(l,p)))) return hint(player,"hat.weak",BrewStats.price(price(HAT_STATS,cheap(l,p))));
            c.helmet=stack.copyWithCount(1);
            Splash.spend(stack,1,player);
            c.setChanged();
            update(l,p,s,HAT_CRAFT);
            return progress(player,c);
        }
        Kind cap=stack.getItem() instanceof BlockItem bi && bi.getBlock() instanceof Cap b ? b.kind:null;
        int blocks=stack.is(Items.RED_MUSHROOM_BLOCK)?Math.min(HAT_BLOCKS-c.blocks,stack.getCount()):0;
        int slime=stack.is(Items.SLIME_BALL)?Math.min(HAT_SLIME-c.slime,stack.getCount()):0;
        if(cap!=null && (c.caps.contains(cap) || c.caps.size()==HAT_CAPS)) return hint(player,"hat.distinct",HAT_CAPS);
        if(cap==null && blocks+slime==0) return progress(player,c);
        boolean done=c.blocks+blocks==HAT_BLOCKS && c.slime+slime==HAT_SLIME && c.caps.size()+(cap==null?0:1)==HAT_CAPS;
        if(done && !reaches(l,p,price(HAT_STATS,cheap(l,p)))) return hint(player,"hat.weak",BrewStats.price(price(HAT_STATS,cheap(l,p))));
        Splash.spend(stack,cap!=null?1:blocks+slime,player);
        c.blocks+=blocks;
        c.slime+=slime;
        if(cap!=null) c.caps.add(cap);
        c.setChanged();
        if(done) {
            // Enchantments and a custom name survive. Wear and dye do not.
            var result=new ItemStack(HAT.get());
            if(c.helmet.hasTag()) result.setTag(c.helmet.getTag().copy());
            result.setDamageValue(0);
            var display=result.getTagElement("display");
            if(display!=null) {
                display.remove("color");
                if(display.isEmpty()) result.removeTagKey("display");
            }
            thrift(l,p,player,new ItemStack(Items.RED_MUSHROOM_BLOCK,HAT_BLOCKS),new ItemStack(Items.SLIME_BALL,HAT_SLIME));
            for(var k:c.caps) thrift(l,p,player,new ItemStack(k.cap()));
            return finish(l,p,s,c,player,result);
        }
        update(l,p,s,HAT_CRAFT);
        return progress(player,c);
    }
    private static InteractionResult progress(Player player,Stitching c) {
        return hint(player,"hat.progress",c.blocks,HAT_BLOCKS,c.slime,HAT_SLIME,c.caps.size(),HAT_CAPS);
    }

    private static InteractionResult charm(ServerLevel l,BlockPos p,BlockState s,ItemStack stack,Player player) {
        if(!(l.getBlockEntity(p) instanceof Stitching c)) return InteractionResult.PASS;
        if(stack.isEmpty()) return cancel(l,p,s,c,player);
        if(!hot(l,p)) return hint(player,"heat");
        if(s.getValue(STEP)!=HAT_CHARM) {
            if(!reaches(l,p,price(CHARM_STATS,cheap(l,p)))) return hint(player,"hat.weak",BrewStats.price(price(CHARM_STATS,cheap(l,p))));
            c.helmet=stack.copyWithCount(1);
            Splash.spend(stack,1,player);
            c.setChanged();
            update(l,p,s,HAT_CHARM);
            return hint(player,"hat.pick",CHARM_CAPS);
        }
        if(c.count<CHARM_CAPS) {
            if(!(stack.getItem() instanceof BlockItem bi && bi.getBlock() instanceof Cap cap)
                || c.charm!=null && c.charm!=cap.kind) return wanted(player,c);
            if(cap.kind==Hat.kind(c.helmet)) return hint(player,"hat.same");
            int add=Math.min(CHARM_CAPS-c.count,stack.getCount());
            Splash.spend(stack,add,player);
            c.charm=cap.kind;
            c.count+=add;
            c.setChanged();
            update(l,p,s,HAT_CHARM);
            return wanted(player,c);
        }
        if(!stack.is(c.charm.brew())) return wanted(player,c);
        if(!reaches(l,p,price(CHARM_STATS,cheap(l,p)))) return hint(player,"hat.weak",BrewStats.price(price(CHARM_STATS,cheap(l,p))));
        Splash.spend(stack,1,player);
        l.sendParticles(ParticleTypes.ENCHANT,p.getX()+.5,p.getY()+1,p.getZ()+.5,32,.4,.5,.4,.6);
        thrift(l,p,player,new ItemStack(c.charm.cap(),CHARM_CAPS),new ItemStack(c.charm.brew()));
        return finish(l,p,s,c,player,Hat.infuse(c.helmet,c.charm));
    }
    private static InteractionResult wanted(Player player,Stitching c) {
        if(c.charm==null) return hint(player,"hat.pick",CHARM_CAPS);
        if(c.count<CHARM_CAPS) return hint(player,"hat.more",c.charm.cap().getName(),c.count,CHARM_CAPS);
        return hint(player,"need",c.charm.brew().getDescription());
    }

    private static InteractionResult cancel(ServerLevel l,BlockPos p,BlockState s,Stitching c,Player player) {
        c.refund(item->give(l,p,player,item));
        update(l,p,s,1);
        return hint(player,"cap");
    }
    private static InteractionResult finish(ServerLevel l,BlockPos p,BlockState s,Stitching c,Player player,ItemStack result) {
        c.clear();
        update(l,p,s,0);
        give(l,p,player,result);
        return hint(player,"hat.done",result.getHoverName());
    }

    private static InteractionResult hint(Player player,String key,Object... args) {
        if(player!=null) player.displayClientMessage(tr(key,args),true);
        return InteractionResult.CONSUME;
    }
}
