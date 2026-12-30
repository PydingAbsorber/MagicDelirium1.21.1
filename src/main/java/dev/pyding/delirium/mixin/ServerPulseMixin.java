package dev.pyding.delirium.mixin;

import dev.pyding.delirium.effect.Pulse;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerLevel.class)
abstract class ServerPulseMixin {
    @Inject(method="tickNonPassenger",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;tick()V"))
    private void magicdelirium$before(Entity entity,CallbackInfo info) { Pulse.before(entity); }

    @Inject(method="tickNonPassenger",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;tick()V",shift=At.Shift.AFTER))
    private void magicdelirium$after(Entity entity,CallbackInfo info) { Pulse.after(entity); }

    @Inject(method="tickPassenger",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;rideTick()V",shift=At.Shift.AFTER))
    private void magicdelirium$rode(Entity vehicle,Entity entity,CallbackInfo info) { Pulse.after(entity); }
}
