package dev.pyding.delirium.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.pyding.delirium.mushroom.Cap;
import dev.pyding.delirium.mushroom.Mycelium;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.client.event.EntityRenderersEvent;

import static dev.pyding.delirium.MagicDelirium.*;

@EventBusSubscriber(bus=EventBusSubscriber.Bus.MOD,modid=ID,value=Dist.CLIENT)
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

    @Override public int getViewDistance() { return 48; }

    @Override public void render(Mycelium root,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay) {
        root.brambles.forEach((end,torn) -> bramble(root,end,torn,pose,buffers));
        var state=root.getBlockState();
        int sky=state.getValue(Cap.SKY);
        if(sky==0 || !root.getBlockPos().closerToCenterThan(context.getBlockEntityRenderDispatcher().camera.getPosition(),24)) return;
        pose.pushPose();
        pose.translate(.5,.24+.15*state.getValue(Cap.AGE),.5);
        pose.mulPose(context.getEntityRenderer().cameraOrientation());
        pose.scale(1,-1,1);
        var v=buffers.getBuffer(ICONS[sky]);
        var m=pose.last();
        float u=23/32f, t=9/32f;
        v.vertex(m.pose(),.28f,-.54f,.22f).color(-1).uv(u,0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(m.normal(),0,0,1).endVertex();
        v.vertex(m.pose(),.28f,-.26f,.22f).color(-1).uv(u,t).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(m.normal(),0,0,1).endVertex();
        v.vertex(m.pose(),.56f,-.26f,.22f).color(-1).uv(1,t).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(m.normal(),0,0,1).endVertex();
        v.vertex(m.pose(),.56f,-.54f,.22f).color(-1).uv(1,0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(m.normal(),0,0,1).endVertex();
        pose.popPose();
    }

    private static final RenderType BRAMBLE=RenderType.entityCutoutNoCull(id("textures/entity/bramble.png"));
    /** The more a vine has suffered, the drier it looks. */
    private static final int[] WEAR={0xffffffff,0xffd9c08a,0xffb98a5e};

    /** Two crossed strips, one tile for every block of length. */
    private static void bramble(Mycelium root,BlockPos end,int torn,PoseStack pose,MultiBufferSource buffers) {
        var way=Vec3.atLowerCornerOf(end.subtract(root.getBlockPos()));
        int tiles=Math.max(1,(int)Math.round(way.length()));
        var flat=new Vec3(-way.z,0,way.x);
        flat=flat.lengthSqr()<.01?new Vec3(1,0,0):flat.normalize();
        var up=way.horizontalDistanceSqr()<.01?new Vec3(0,0,.5):new Vec3(0,.5,0);
        var v=buffers.getBuffer(BRAMBLE);
        var m=pose.last();
        int color=WEAR[net.minecraft.util.Mth.clamp(torn,0,WEAR.length-1)];
        for (int i=0;i<tiles;i++) {
            var a=way.scale(i/(double)tiles).add(.5,.5,.5);
            var b=way.scale((i+1)/(double)tiles).add(.5,.5,.5);
            int light=LevelRenderer.getLightColor(root.getLevel(),root.getBlockPos().offset(BlockPos.containing(a.add(b).scale(.5))));
            for (int side=-1;side<=1;side+=2) {
                var h=up.add(flat.scale(.3*side));
                corner(v,m,a.subtract(h),0,1,color,light);
                corner(v,m,b.subtract(h),1,1,color,light);
                corner(v,m,b.add(h),1,0,color,light);
                corner(v,m,a.add(h),0,0,color,light);
            }
        }
    }
    private static void corner(com.mojang.blaze3d.vertex.VertexConsumer v,PoseStack.Pose m,Vec3 at,float u,float t,int color,int light) {
        v.vertex(m.pose(),(float)at.x,(float)at.y,(float)at.z).color(color).uv(u,t).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(m.normal(),0,1,0).endVertex();
    }
}
