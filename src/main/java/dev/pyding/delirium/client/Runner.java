package dev.pyding.delirium.client;

import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.client.event.RenderGuiEvent;

import static dev.pyding.delirium.MagicDelirium.*;

@EventBusSubscriber(modid=ID,value=Dist.CLIENT)
public final class Runner {
    private static final int DURATION=5000;
    private long next=deadline();
    private static long started=-DURATION;
    private static boolean pale;

    private static long deadline() {
        return Util.getMillis()+ThreadLocalRandom.current().nextLong(90000,240001);
    }

    public void start() {
        started=Util.getMillis();
        pale=ThreadLocalRandom.current().nextBoolean();
    }

    @SubscribeEvent public static void render(RenderGuiEvent.Post event) {
        var mc=Minecraft.getInstance();
        if (mc.player==null || mc.options.hideGui || mc.screen!=null) return;
        var g=event.getGuiGraphics();
        animate(g,Util.getMillis());
        if (mc.player.hasEffect(SLEEP.get())) {
            g.fillGradient(0,0,g.guiWidth(),g.guiHeight(),0xb0101539,0xcc152456);
            dreams(g,(double)mc.level.getGameTime()+mc.getFrameTime());
            g.drawCenteredString(mc.font,tr("sleeping"),g.guiWidth()/2,g.guiHeight()/2-24,0xffe9d8ff);
        }
    }

    private static final net.minecraft.resources.ResourceLocation Z=id("textures/gui/dream_z.png");

    private static void dreams(GuiGraphics g,double ticks) {
        int w=g.guiWidth(),h=g.guiHeight();
        int count=net.minecraft.util.Mth.clamp(w/24,16,40);
        for (int i=0;i<count;i++) {
            int size=9+i*7%13;
            double phase=(ticks/(82+i*13%61)+i*.618034)%1;
            int y=(int)(h-phase*(h+size));
            int x=(int)((i+.5)*w/count+Math.sin(phase*7+i*2)*9)-size/2;
            float alpha=net.minecraft.util.Mth.clamp((Math.abs(y+size/2-h/2+20)-size/2-5)/16f,0f,1f);
            if (Math.abs(x+size/2-w/2)<145) g.setColor(1,1,1,alpha);
            g.blit(Z,x,y,size,size,0,0,12,12,12,12);
            g.setColor(1,1,1,1);
        }
    }

    public void draw(GuiGraphics g) {
        long now=Util.getMillis();
        if (now>=next && now-started>=DURATION) {
            start();
            next=deadline();
        }
        animate(g,now);
    }

    private static void animate(GuiGraphics g,long now) {
        long elapsed=now-started;
        if (elapsed<0) return;
        if (elapsed>=DURATION) return;
        int w=g.guiWidth(),h=g.guiHeight();
        float progress=elapsed/(float)DURATION;
        float stride=(float)Math.sin(progress*61);
        var pose=g.pose();
        pose.pushPose();
        pose.translate(w+13-(w+26)*progress,h*.5f+12,500);
        pose.scale(1.5f,1.5f+.18f*stride,1);
        g.blit(id(pale?"textures/gui/toadstool.png":"textures/gui/runner.png"),-8,-16,stride>0?16:0,0,16,16,32,16);
        pose.popPose();
    }
}

