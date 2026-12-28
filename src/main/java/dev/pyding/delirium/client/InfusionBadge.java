package dev.pyding.delirium.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.pyding.delirium.mushroom.Cap;
import dev.pyding.delirium.mushroom.Mycelium;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

import static dev.pyding.delirium.MagicDelirium.*;

@EventBusSubscriber(modid=ID,value=Dist.CLIENT)
public final class InfusionBadge implements BlockEntityRenderer<Mycelium> {
    private final BlockEntityRendererProvider.Context context;
    private static final RenderType[] ICONS={null,icon("rain"),icon("storm"),icon("snow")};

    private static RenderType icon(String name) {
        return RenderType.entityCutoutNoCull(id("textures/block/infusion_"+name+".png"));
    }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ROOT.get(),InfusionBadge::new);
    }

    private InfusionBadge(BlockEntityRendererProvider.Context context) { this.context=context; }

    @Override public int getViewDistance() { return 24; }

    @Override public void render(Mycelium root,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay) {
        var state=root.getBlockState();
        int sky=state.getValue(Cap.SKY);
        if(sky==0) return;
        pose.pushPose();
        pose.translate(.5,.24+.15*state.getValue(Cap.AGE),.5);
        pose.mulPose(context.getEntityRenderer().cameraOrientation());
        pose.scale(1,-1,1);
        var v=buffers.getBuffer(ICONS[sky]);
        var m=pose.last();
        float u=23/32f, t=9/32f;
        v.addVertex(m,.28f,-.54f,.22f).setColor(-1).setUv(u,0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(m,0,0,1);
        v.addVertex(m,.28f,-.26f,.22f).setColor(-1).setUv(u,t).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(m,0,0,1);
        v.addVertex(m,.56f,-.26f,.22f).setColor(-1).setUv(1,t).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(m,0,0,1);
        v.addVertex(m,.56f,-.54f,.22f).setColor(-1).setUv(1,0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(m,0,0,1);
        pose.popPose();
    }
}
