package dev.pyding.delirium.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.pyding.delirium.brewing.Kettle;
import dev.pyding.delirium.mushroom.Cap;
import dev.pyding.delirium.mushroom.Kind;
import dev.pyding.delirium.network.Mark;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;

import static dev.pyding.delirium.MagicDelirium.*;

@EventBusSubscriber(bus=EventBusSubscriber.Bus.MOD,modid=ID,value=Dist.CLIENT)
public final class Coating<T extends LivingEntity,M extends EntityModel<T>> extends RenderLayer<T,M> {
    @SubscribeEvent public static void infusionModels(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            dev.pyding.delirium.client.screen.BeltScreen.register();
            var property=id("infused_sky");
            for (Kind kind:Kind.values()) {
                ItemProperties.register(kind.cap().asItem(),property,(stack,level,entity,seed)->{
                    var state=stack.getTagElement("BlockStateTag");
                    return state==null?0:Cap.SKY.getValue(state.getString(Cap.SKY.getName())).orElse(0)*.25f;
                });
            }
        });
    }

    @SubscribeEvent public static void waterColor(RegisterColorHandlersEvent.Block event) {
        event.register((state,level,pos,tint) -> {
            int step=state.getValue(Kettle.STEP);
            if(step==1 && level!=null && pos!=null) return BiomeColors.getAverageWaterColor(level,pos);
            return Kettle.tint(step);
        }, POT.get());
    }

    private static final ModelPart SPIKE=spike();
    /** A straight needle of two boxes on the pixel grid, pointing along +Z. */
    private static ModelPart spike() {
        var mesh=new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("spike",CubeListBuilder.create()
            .texOffs(0,0).addBox(-1,-1,-1,2,2,3)
            .texOffs(0,5).addBox(0,-1,2,1,1,4),PartPose.ZERO);
        return LayerDefinition.create(mesh,16,16).bakeRoot();
    }
    Coating(LivingEntityRenderer<T,M> parent) { super(parent); }
    @SubscribeEvent public static void layers(EntityRenderersEvent.AddLayers event) {
        net.minecraft.client.Minecraft.getInstance().getEntityRenderDispatcher().renderers.values().forEach(Coating::attach);
        for (var skin:event.getSkins()) attach(event.getSkin(skin));
    }
    private static void attach(EntityRenderer<?> renderer) {
        if (renderer instanceof LivingEntityRenderer<?,?> living) add(living);
    }
    private static <T extends LivingEntity,M extends EntityModel<T>> void add(LivingEntityRenderer<T,M> living) {
        living.addLayer(new Coating<>(living));
    }

    @Override public void render(PoseStack pose,MultiBufferSource buffers,int light,T e,float swing,
                                 float speed,float partial,float age,float yaw,float pitch) {
        int mask=COAT.containsKey(e)?COAT.getOrDefault(e,0):Mark.mask(e);
        if ((mask&1)!=0) {
            var slime=RenderType.entityCutoutNoCullZOffset(id("textures/entity/slime.png"));
            getParentModel().renderToBuffer(pose,buffers.getBuffer(slime),light,OverlayTexture.NO_OVERLAY,1,1,1,1);
        }
        if ((mask&2)==0) return;
        var texture=buffers.getBuffer(RenderType.entityCutoutNoCull(id("textures/entity/spike.png")));
        float h=e.getBbHeight()/e.getScale(), w=e.getBbWidth()/e.getScale();
        for (int i=0;i<16;i++) {
            // Needles leave the four sides of the body squarely, in whole pixels, like parts of the model itself.
            int side=i%4;
            float up=(i*7%16+.5f)/16, across=((i*3+e.getId())%5-2)/4f;
            pose.pushPose();
            pose.translate(0,1.5f-Math.round(h*(.25f+.5f*up)*16)/16f,0);
            pose.mulPose(Axis.YP.rotationDegrees(side*90));
            pose.translate(Math.round(across*w*(side%2==0?.55f:.2f)*16)/16f,0,Math.round(w*(side%2==0?.2f:.42f)*16)/16f);
            pose.mulPose(Axis.XP.rotationDegrees((i/4%3-1)*22.5f));
            // Off the grid by a hair, or the faces flicker against the body.
            pose.translate(.012f,.012f,.012f);
            SPIKE.render(pose,texture,light,OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
    }
}

