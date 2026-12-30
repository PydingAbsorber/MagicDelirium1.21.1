package dev.pyding.delirium.client;

import dev.pyding.delirium.mushroom.*;
import dev.pyding.delirium.network.Paths;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.client.event.RenderGuiEvent;

import static dev.pyding.delirium.MagicDelirium.*;

/** The name of the player's own hopping mushroom while they look at it. */
@EventBusSubscriber(modid=ID,value=Dist.CLIENT)
public final class TrailLabel {
    @SubscribeEvent public static void render(RenderGuiEvent.Post event) {
        var mc=Minecraft.getInstance();
        if (mc.player==null || mc.screen!=null || mc.options.hideGui || !(mc.hitResult instanceof BlockHitResult hit)
            || hit.getType()!=HitResult.Type.BLOCK || !mc.level.getBlockState(hit.getBlockPos()).is(Kind.HICCUP.cap())
            || !(mc.level.getBlockEntity(hit.getBlockPos()) instanceof Mycelium root) || !mc.player.getUUID().equals(root.owner())
            || root.number==0) return;
        var g=event.getGuiGraphics();
        g.drawCenteredString(mc.font,Paths.name(root.label,root.biome,root.number),g.guiWidth()/2,g.guiHeight()/2+12,0xffd9b8ff);
    }
}
