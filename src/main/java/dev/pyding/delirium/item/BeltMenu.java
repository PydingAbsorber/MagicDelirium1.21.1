package dev.pyding.delirium.item;

import dev.pyding.delirium.MagicDelirium;
import dev.pyding.delirium.brewing.Elixir;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

public final class BeltMenu extends AbstractContainerMenu {
    private final ItemStack belt;
    private final int locked;

    public BeltMenu(int id,Inventory inv) { this(id,inv,ItemStack.EMPTY); }

    BeltMenu(int id,Inventory inv,ItemStack belt) {
        super(MagicDelirium.BELT_MENU.get(),id);
        this.belt=belt;
        locked=belt.isEmpty() ? -1 : inv.player.getMainHandItem()==belt ? inv.selected : Inventory.SLOT_OFFHAND;
        var storage=new SimpleContainer(Belt.SIZE);
        if (!belt.isEmpty()) {
            var items=Belt.read(belt);
            for (int i=0;i<Belt.SIZE;i++) storage.setItem(i,items.get(i));
            storage.addListener(c->{
                for (int i=0;i<Belt.SIZE;i++) items.set(i,c.getItem(i));
                Belt.save(belt,items);
            });
        }
        for (int i=0;i<Belt.SIZE;i++) addSlot(new Slot(storage,i,17+i*18,20) {
            @Override public boolean mayPlace(ItemStack stack) { return stack.getItem() instanceof Elixir; }
        });
        for (int i=0;i<36;i++) {
            int slot=(i+9)%36;
            addSlot(new Slot(inv,slot,8+i%9*18,i<27?52+i/9*18:110) {
                @Override public boolean mayPickup(Player p) { return slot!=locked; }
                @Override public boolean mayPlace(ItemStack stack) { return slot!=locked; }
            });
        }
    }

    @Override public boolean stillValid(Player p) {
        return locked<0 || p.getInventory().getItem(locked)==belt;
    }
    @Override public void clicked(int slot,int button,ClickType type,Player player) {
        if (!stillValid(player) || type==ClickType.SWAP && button==locked) return;
        super.clicked(slot,button,type,player);
    }
    @Override public ItemStack quickMoveStack(Player p,int index) {
        var slot=slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(p)) return ItemStack.EMPTY;
        var item=slot.getItem();
        var old=item.copy();
        if (index<Belt.SIZE) {
            if (!moveItemStackTo(item,Belt.SIZE,slots.size(),true)) return ItemStack.EMPTY;
        } else if (!(item.getItem() instanceof Elixir) || !moveItemStackTo(item,0,Belt.SIZE,false)) return ItemStack.EMPTY;
        if (item.isEmpty()) slot.set(ItemStack.EMPTY); else slot.setChanged();
        slot.onTake(p,item);
        return old;
    }
}
