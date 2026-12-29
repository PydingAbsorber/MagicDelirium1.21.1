package dev.pyding.delirium.mixin;

import dev.pyding.delirium.effect.HatPowers;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The footing lies above the water. Vanilla's own is lower: wet feet would end the sprint. */
@Mixin(LiquidBlock.class)
abstract class WaterRunnerMixin {
    @Inject(method="getCollisionShape",at=@At("HEAD"),cancellable=true)
    private void magicdelirium$skim(BlockState state,BlockGetter level,BlockPos pos,CollisionContext context,CallbackInfoReturnable<VoxelShape> result) {
        if (context instanceof EntityCollisionContext at && at.getEntity() instanceof LivingEntity runner && HatPowers.skims(runner)
            && state.getFluidState().is(FluidTags.WATER) && context.isAbove(Shapes.block(),pos,true)) result.setReturnValue(Shapes.block());
    }
}
