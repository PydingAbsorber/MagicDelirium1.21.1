package dev.pyding.delirium.mixin;

import dev.pyding.delirium.MagicDelirium;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Thaumaturge is optional. While the inspector's elixir works, its overlays treat the drinker as wearing goggles.
@Pseudo
@Mixin(targets="com.leclowndu93150.thaumaturge.api.items.GogglesAccess",remap=false)
abstract class GogglesMixin {
    @Inject(method="wearsRevealingGear",at=@At("HEAD"),cancellable=true,require=0)
    private static void magicdelirium$inspect(LivingEntity entity,CallbackInfoReturnable<Boolean> result) {
        if (entity!=null && entity.hasEffect(MagicDelirium.RADAR)) result.setReturnValue(true);
    }
}
