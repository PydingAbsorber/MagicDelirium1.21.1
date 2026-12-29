package dev.pyding.delirium.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import dev.pyding.delirium.item.Hat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.extensions.common.*;
import net.neoforged.neoforge.client.model.data.ModelData;

import static dev.pyding.delirium.MagicDelirium.*;

/**
 * The worn hat is its own item model, placed by display.head like a block on a head.
 * Hat.getArmorTexture hands over the block atlas, because the quads already carry atlas coordinates.
 */
@EventBusSubscriber(modid=ID,value=Dist.CLIENT)
public final class HatModel extends HumanoidModel<LivingEntity> {
    private static HatModel model;
    private final RandomSource random=RandomSource.create();
    private ItemStack stack=ItemStack.EMPTY;

    private HatModel() { super(LayerDefinition.create(HumanoidModel.createMesh(CubeDeformation.NONE,0),64,64).bakeRoot()); }

    @Override public void renderToBuffer(PoseStack pose,VertexConsumer out,int light,int overlay,int color) {
        var item=Minecraft.getInstance().getItemRenderer().getModel(stack,null,null,0);
        pose.pushPose();
        if (young) {
            // The same head as in AgeableListModel.
            pose.scale(.75f,.75f,.75f);
            pose.translate(0,1,0);
        }
        head.translateAndRotate(pose);
        // The same place where CustomHeadLayer puts a block.
        pose.translate(0,-.25f,0);
        pose.mulPose(Axis.YP.rotationDegrees(180));
        pose.scale(.625f,-.625f,-.625f);
        // The inventory icon is flat, so the model picks its own part for the head.
        item=item.applyTransform(ItemDisplayContext.HEAD,pose,false);
        pose.translate(-.5f,-.5f,-.5f);
        float a=(color>>>24)/255f, r=(color>>16&255)/255f, g=(color>>8&255)/255f, b=(color&255)/255f;
        for (int i=0;i<=6;i++) {
            random.setSeed(42);
            for (var quad:item.getQuads(null,i==6?null:Direction.from3DDataValue(i),random,ModelData.EMPTY,null))
                out.putBulkData(pose.last(),quad,r,g,b,a,light,overlay,false);
        }
        pose.popPose();
    }

    @SubscribeEvent public static void extensions(RegisterClientExtensionsEvent event) {
        event.registerItem(new IClientItemExtensions() {
            @Override public HumanoidModel<?> getHumanoidArmorModel(LivingEntity entity,ItemStack stack,
                                                                    EquipmentSlot slot,HumanoidModel<?> original) {
                if (slot!=EquipmentSlot.HEAD) return original;
                if (model==null) model=new HatModel();
                // Armour is drawn right after this call.
                model.stack=stack;
                return model;
            }
        },HAT.get());
    }

    @SubscribeEvent public static void property(FMLClientSetupEvent event) {
        event.enqueueWork(() -> ItemProperties.register(HAT.get(),id("charm"),(stack,level,entity,seed) -> {
            var kind=Hat.kind(stack);
            return kind==null?0:(kind.ordinal()+1)/10f;
        }));
    }
}
