package dev.pyding.delirium.mixin;

import dev.pyding.delirium.mushroom.Cap;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Vanilla checks item identities directly here. Keep vanilla assembly and flower effects.
@Mixin(SuspiciousStewRecipe.class)
abstract class SuspiciousStewMixin {
    @Inject(method="matches(Lnet/minecraft/world/item/crafting/CraftingInput;Lnet/minecraft/world/level/Level;)Z",
            at=@At("RETURN"),cancellable=true)
    private void magicdelirium$stew(CraftingInput input,Level level,CallbackInfoReturnable<Boolean> result) {
        if (result.getReturnValue() || input.ingredientCount()!=4) return;
        int bowls=0,flowers=0,rare=0;
        for (var stack:input.items()) {
            if (stack.isEmpty()) continue;
            if (stack.is(Items.BOWL)) bowls++;
            else if (stack.getItem() instanceof BlockItem item && item.getBlock() instanceof Cap) rare++;
            else if (stack.is(ItemTags.SMALL_FLOWERS)) flowers++;
            else if (!stack.is(Items.BROWN_MUSHROOM) && !stack.is(Items.RED_MUSHROOM)) return;
        }
        if (rare>0 && flowers==1 && bowls==1) result.setReturnValue(true);
    }
}
