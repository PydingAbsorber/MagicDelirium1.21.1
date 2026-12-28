package dev.pyding.delirium.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.pyding.delirium.brewing.Kettle;
import dev.pyding.delirium.mushroom.Cap;
import dev.pyding.delirium.mushroom.Kind;
import dev.pyding.delirium.network.Mark;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.core.component.DataComponents;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

import static dev.pyding.delirium.MagicDelirium.*;

@EventBusSubscriber(modid=ID,value=Dist.CLIENT)
public final class Coating<T extends LivingEntity,M extends EntityModel<T>> extends RenderLayer<T,M> {
    @SubscribeEvent public static void infusionModels(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            var property=id("infused_sky");
            for (Kind kind:Kind.values()) {
                ItemProperties.register(kind.cap().asItem(),property,(stack,level,entity,seed)->{
                    var state=stack.get(DataComponents.BLOCK_STATE);
                    Integer sky=state==null?null:state.get(Cap.SKY);
                    return sky==null?0:sky*.25f;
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
    private static ModelPart spike() {
        var mesh=new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("spike",CubeListBuilder.create().texOffs(0,0)
            .addBox(-.5f,-.5f,-2,1,1,7),PartPose.ZERO);
        return LayerDefinition.create(mesh,16,16).bakeRoot();
    }
    Coating(LivingEntityRenderer<T,M> parent) { super(parent); }
    @SubscribeEvent public static void layers(EntityRenderersEvent.AddLayers event) {
        for (var type:event.getEntityTypes()) attach(event.getRenderer(type));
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
        int mask=e.hasData(COAT)?e.getData(COAT):Mark.mask(e);
        if ((mask&1)!=0) {
            var slime=RenderType.entityCutoutNoCullZOffset(id("textures/entity/slime.png"));
            getParentModel().renderToBuffer(pose,buffers.getBuffer(slime),light,OverlayTexture.NO_OVERLAY);
        }
        if ((mask&2)==0) return;
        var texture=buffers.getBuffer(RenderType.entityCutoutNoCull(id("textures/entity/spike.png")));
        float h=e.getBbHeight()/e.getScale(), w=e.getBbWidth()/e.getScale();
        for (int i=0;i<9;i++) {
            pose.pushPose();
            pose.translate(0,1.5f-h*(.28f+.065f*i),0);
            pose.mulPose(Axis.YP.rotationDegrees(e.getId()*23+i*137));
            pose.translate(0,0,w*.30f);
            pose.mulPose(Axis.XP.rotationDegrees(i%2==0?28:-18));
            SPIKE.render(pose,texture,light,OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
    }
}

