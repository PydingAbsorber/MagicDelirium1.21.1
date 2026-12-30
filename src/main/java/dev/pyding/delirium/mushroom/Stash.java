package dev.pyding.delirium.mushroom;

import java.util.function.Predicate;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.items.*;

/** Chests, barrels and modded storage beside a block. */
public final class Stash {
    private static final Direction[] SIDES=Direction.values();

    /** Machines and hoppers have fewer slots than any chest. */
    private static IItemHandler at(ServerLevel l,BlockPos p) {
        var chest=l.isLoaded(p)?l.getBlockEntity(p):null;
        if (chest==null) return null;
        var store=chest.getCapability(ForgeCapabilities.ITEM_HANDLER).orElse(null);
        return store!=null && store.getSlots()>=9?store:null;
    }

    /** Stores what fits and drops the rest. */
    public static void put(ServerLevel l,BlockPos p,ItemStack stack) {
        for (var side:SIDES) {
            var store=at(l,p.relative(side));
            if (store!=null) stack=ItemHandlerHelper.insertItemStacked(store,stack,false);
            if (stack.isEmpty()) return;
        }
        Block.popResource(l,p,stack);
    }

    public static ItemStack take(ServerLevel l,BlockPos p,Predicate<ItemStack> wanted,boolean simulate) {
        for (var side:SIDES) {
            var store=at(l,p.relative(side));
            if (store==null) continue;
            for (int i=0;i<store.getSlots();i++) {
                if (!wanted.test(store.getStackInSlot(i))) continue;
                var taken=store.extractItem(i,1,simulate);
                if (!taken.isEmpty()) return taken;
            }
        }
        return ItemStack.EMPTY;
    }
}
