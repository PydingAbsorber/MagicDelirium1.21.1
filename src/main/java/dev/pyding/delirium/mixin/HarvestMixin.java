package dev.pyding.delirium.mixin;

import dev.pyding.delirium.effect.Dreams;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Good dreams change what a player digs up. Everything else drops as usual. */
@Mixin(Block.class)
abstract class HarvestMixin {
    @Inject(method="dropResources(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemStack;)V",
            at=@At("HEAD"),cancellable=true)
    private static void magicdelirium$dream(BlockState state,Level level,BlockPos pos,BlockEntity contents,Entity digger,ItemStack tool,CallbackInfo info) {
        if (!(level instanceof ServerLevel l) || !(digger instanceof Player p)) return;
        var drops=Dreams.harvest(l,pos,state,contents,p,tool);
        if (drops==null) return;
        for (var stack:drops) Block.popResource(l,pos,stack);
        state.spawnAfterBreak(l,pos,tool,true);
        info.cancel();
    }
}
