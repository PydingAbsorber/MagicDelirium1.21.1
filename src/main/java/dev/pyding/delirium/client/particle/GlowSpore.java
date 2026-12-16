package dev.pyding.delirium.client.particle;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.pyding.delirium.MagicDelirium;
import dev.pyding.delirium.effect.Flourish;
import dev.pyding.delirium.mushroom.Kind;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

@EventBusSubscriber(modid=MagicDelirium.ID,value=Dist.CLIENT)
public final class GlowSpore extends TextureSheetParticle {
    // Kenney's sprites encode light intensity on black.
    private static boolean glowing;
    static final ParticleRenderType GLOW=(tessellator,textures)->{
        var buffer=ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT.begin(tessellator,textures);
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA,GlStateManager.DestFactor.ONE);
        RenderSystem.depthMask(false);
        glowing=true;
        return buffer;
    };

    @SubscribeEvent public static void resetBlend(RenderLevelStageEvent event) {
        if (glowing && event.getStage()==RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            RenderSystem.defaultBlendFunc();
            glowing=false;
        }
    }

    @SubscribeEvent public static void renderers(net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(MagicDelirium.EMBER.get(),c->new net.minecraft.client.renderer.entity.ThrownItemRenderer<>(c,1.15f,true));
    }

    @SubscribeEvent public static void register(RegisterParticleProvidersEvent event) {
        Flourish.splashes.forEach((kind,type)->event.registerSpriteSet(type.get(),sprites->
            (options,level,x,y,z,radius,vy,vz)->new ImpactParticle(level,x,y,z,radius,kind,sprites)));
        Flourish.motes.forEach((kind,type)->event.registerSpriteSet(type.get(),sprites->
            (options,level,x,y,z,vx,vy,vz)->new GlowSpore(level,x,y,z,vx,vy,vz,kind,sprites)));
    }

    private GlowSpore(ClientLevel level,double x,double y,double z,double vx,double vy,double vz,Kind k,SpriteSet sprites) {
        super(level,x,y,z);
        int rgb=switch(k) {
            case ZOMBIUM -> 0xff6551; case SNOT -> 0xa6f34c; case FUSE -> 0xffaf51;
            case CHILL -> 0x86eaff; case PUFF -> 0xffb6e8; case PRICKLE -> 0x51e1a5;
            case HICCUP -> 0x9875ff; case DOZE -> 0xda86ff; case MINT -> 0xffd452; case WICK -> 0xff6529;
        };
        setColor((rgb>>16)/255f,((rgb>>8)&255)/255f,(rgb&255)/255f);
        xd=vx; yd=vy+.018; zd=vz;
        lifetime=19+random.nextInt(14);
        quadSize=.075f+random.nextFloat()*.04f;
        friction=.94f;
        hasPhysics=false;
        pickSprite(sprites);
    }
    @Override public float getQuadSize(float delta) {
        return quadSize*(float)Math.sin(Math.PI*(age+delta)/lifetime);
    }
    @Override public int getLightColor(float delta) { return 0xf000f0; }
    @Override public ParticleRenderType getRenderType() { return GLOW; }
}
