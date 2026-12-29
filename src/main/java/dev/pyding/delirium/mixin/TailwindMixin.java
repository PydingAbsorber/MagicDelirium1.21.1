package dev.pyding.delirium.mixin;

import dev.pyding.delirium.effect.HatPowers;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Only the entity's own steps grow. The server also moves players to where their client already is, and that must stay exact. */
@Mixin(Entity.class)
abstract class TailwindMixin {
    @ModifyVariable(method="move",at=@At("HEAD"),argsOnly=true)
    private Vec3 magicdelirium$gust(Vec3 step,MoverType type) {
        return type==MoverType.SELF?HatPowers.gust((Entity)(Object)this,step):step;
    }
}
