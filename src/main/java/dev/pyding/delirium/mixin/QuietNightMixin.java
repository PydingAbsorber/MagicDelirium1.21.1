package dev.pyding.delirium.mixin;

import dev.pyding.delirium.item.Hat;
import dev.pyding.delirium.mushroom.Kind;
import net.minecraft.world.entity.monster.*;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Monsters nearby do not keep a sleeper's hat awake. */
@Mixin({Monster.class,ZombifiedPiglin.class})
abstract class QuietNightMixin {
    @Inject(method="isPreventingPlayerRest",at=@At("HEAD"),cancellable=true)
    private void magicdelirium$hush(Player player,CallbackInfoReturnable<Boolean> result) {
        if (Hat.worn(player)==Kind.DOZE) result.setReturnValue(false);
    }
}
