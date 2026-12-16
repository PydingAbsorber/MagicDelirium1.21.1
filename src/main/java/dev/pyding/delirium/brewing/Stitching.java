package dev.pyding.delirium.brewing;

import dev.pyding.delirium.MagicDelirium;
import dev.pyding.delirium.mushroom.Kind;
import java.util.EnumSet;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

// No ticker. Keep the partially assembled belt across chunk unloads.
public final class Stitching extends BlockEntity {
    int leather,thread;
    final EnumSet<Kind> caps=EnumSet.noneOf(Kind.class);

    public Stitching(BlockPos pos,BlockState state) { super(MagicDelirium.STITCHING.get(),pos,state); }

    @Override protected void saveAdditional(CompoundTag tag,HolderLookup.Provider registries) {
        super.saveAdditional(tag,registries);
        tag.putInt("leather",leather);
        tag.putInt("thread",thread);
        for(var k:caps) tag.putBoolean(k.id(),true);
    }
    @Override protected void loadAdditional(CompoundTag tag,HolderLookup.Provider registries) {
        super.loadAdditional(tag,registries);
        leather=tag.getInt("leather");
        thread=tag.getInt("thread");
        caps.clear();
        for(var k:Kind.values()) if(tag.getBoolean(k.id())) caps.add(k);
    }
    void clear() { leather=thread=0; caps.clear(); setChanged(); }
    void refund(java.util.function.Consumer<ItemStack> out) {
        if(leather>0) out.accept(new ItemStack(Items.LEATHER,leather));
        if(thread>0) out.accept(new ItemStack(Items.STRING,thread));
        for(var k:caps) out.accept(new ItemStack(k.cap()));
        clear();
    }
}
