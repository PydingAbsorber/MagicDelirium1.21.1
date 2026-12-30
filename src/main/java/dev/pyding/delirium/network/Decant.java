package dev.pyding.delirium.network;

import dev.pyding.delirium.brewing.Stitching;
import dev.pyding.delirium.item.Hat;
import dev.pyding.delirium.mushroom.Kind;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;

/** Pours a little of one number into another in the kettle's book. */
public record Decant(BlockPos kettle,int from,int to) {
    void pour(Player p) {
        if (from<0 || from>2 || to<0 || to>2 || from==to || p.distanceToSqr(kettle.getCenter())>81
            || !p.level().isLoaded(kettle) || Hat.brewer(p.level(),kettle)!=Kind.MINT
            || !(p.level().getBlockEntity(kettle) instanceof Stitching pot)) return;
        pot.decant(from,to);
    }
}
