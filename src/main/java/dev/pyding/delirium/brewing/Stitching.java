package dev.pyding.delirium.brewing;

import dev.pyding.delirium.MagicDelirium;
import dev.pyding.delirium.mushroom.Kind;
import java.util.EnumSet;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

// Keeps the partially assembled belt or hat across chunk unloads. Ticks once a second for a hat which works the kettle.
public final class Stitching extends BlockEntity {
    int leather,thread;
    int slime,blocks,count;
    ItemStack helmet=ItemStack.EMPTY;
    Kind charm;
    static final int POUR=5, MOST=20;
    /** What a greedy hat moves between power, radius and duration. The sum is always zero. */
    final int[] decanted=new int[3];
    /** When a sleeper's hat let the finished potion age. The potion then ages alone. */
    long aging;
    final EnumSet<Kind> caps=EnumSet.noneOf(Kind.class);

    public Stitching(BlockPos pos,BlockState state) { super(MagicDelirium.STITCHING.get(),pos,state); }

    @Override protected void saveAdditional(CompoundTag tag,HolderLookup.Provider registries) {
        super.saveAdditional(tag,registries);
        tag.putInt("leather",leather);
        tag.putInt("thread",thread);
        tag.putInt("slime",slime);
        tag.putInt("blocks",blocks);
        tag.putInt("count",count);
        tag.putIntArray("decanted",decanted);
        tag.putLong("aging",aging);
        if(!helmet.isEmpty()) tag.put("helmet",helmet.save(registries));
        if(charm!=null) tag.putString("charm",charm.id());
        for(var k:caps) tag.putBoolean(k.id(),true);
    }
    @Override protected void loadAdditional(CompoundTag tag,HolderLookup.Provider registries) {
        super.loadAdditional(tag,registries);
        leather=tag.getInt("leather");
        thread=tag.getInt("thread");
        slime=tag.getInt("slime");
        blocks=tag.getInt("blocks");
        count=tag.getInt("count");
        aging=tag.getLong("aging");
        var moved=tag.getIntArray("decanted");
        for(int i=0;i<3;i++) decanted[i]=moved.length==3?moved[i]:0;
        helmet=ItemStack.parseOptional(registries,tag.getCompound("helmet"));
        charm=null;
        for(var k:Kind.values()) if(k.id().equals(tag.getString("charm"))) charm=k;
        caps.clear();
        for(var k:Kind.values()) if(tag.getBoolean(k.id())) caps.add(k);
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        var tag=new CompoundTag();
        tag.putIntArray("decanted",decanted);
        return tag;
    }
    @Override public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }
    public void decant(int from,int to) {
        var next=decanted.clone();
        next[from]-=POUR;
        next[to]+=POUR;
        int moved=0;
        for(int n:next) moved+=Math.max(0,n);
        if(moved>MOST) return;
        System.arraycopy(next,0,decanted,0,3);
        setChanged();
        level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),2);
    }

    void clear() { leather=thread=slime=blocks=count=0; helmet=ItemStack.EMPTY; charm=null; caps.clear(); setChanged(); }
    void refund(java.util.function.Consumer<ItemStack> out) {
        if(leather>0) out.accept(new ItemStack(Items.LEATHER,leather));
        if(thread>0) out.accept(new ItemStack(Items.STRING,thread));
        for(var k:caps) out.accept(new ItemStack(k.cap()));
        if(slime>0) out.accept(new ItemStack(Items.SLIME_BALL,slime));
        if(blocks>0) out.accept(new ItemStack(Items.RED_MUSHROOM_BLOCK,blocks));
        if(charm!=null && count>0) out.accept(new ItemStack(charm.cap(),count));
        if(!helmet.isEmpty()) out.accept(helmet);
        clear();
    }
}
