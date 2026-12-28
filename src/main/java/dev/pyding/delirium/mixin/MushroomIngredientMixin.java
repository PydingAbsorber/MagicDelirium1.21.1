package dev.pyding.delirium.mixin;

import dev.pyding.delirium.mushroom.Kind;
import java.util.ArrayList;
import java.util.Collection;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Expand only explicit mushroom ingredients. Ingredient caches this list for matching and JEI.
@Mixin(Ingredient.ItemValue.class)
abstract class MushroomIngredientMixin {
    @Inject(method="getItems",at=@At("RETURN"),cancellable=true)
    private void magicdelirium$alternatives(CallbackInfoReturnable<Collection<ItemStack>> result) {
        var stack=((Ingredient.ItemValue)(Object)this).item();
        if (!stack.is(Items.BROWN_MUSHROOM) && !stack.is(Items.RED_MUSHROOM)) return;
        var choices=new ArrayList<>(result.getReturnValue());
        for (var kind:Kind.values()) choices.add(new ItemStack(kind.cap()));
        result.setReturnValue(choices);
    }
}
