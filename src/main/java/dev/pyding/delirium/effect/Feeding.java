package dev.pyding.delirium.effect;

import dev.pyding.delirium.MagicDelirium;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.*;

/** The mushroom hat mends itself with the hunger of its owner. */
public final class Feeding extends Enchantment {
    public Feeding() { super(Rarity.UNCOMMON,EnchantmentCategory.ARMOR_HEAD,new EquipmentSlot[]{EquipmentSlot.HEAD}); }
    @Override public int getMaxLevel() { return 3; }
    @Override public int getMinCost(int level) { return 5+10*(level-1); }
    @Override public int getMaxCost(int level) { return 35+10*(level-1); }
    @Override public boolean canEnchant(ItemStack stack) { return stack.is(MagicDelirium.HAT.get()); }
    @Override public boolean canApplyAtEnchantingTable(ItemStack stack) { return canEnchant(stack); }
}
