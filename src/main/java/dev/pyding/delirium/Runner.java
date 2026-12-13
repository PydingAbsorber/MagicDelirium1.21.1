package dev.pyding.delirium;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import java.util.concurrent.ThreadLocalRandom;
import static dev.pyding.delirium.Magic.*;

@EventBusSubscriber(modid=ID,value=Dist.CLIENT)
public final class Runner {
    private static final int DURATION=5000;
    private long next=deadline();
    private static long started=-DURATION;
    private static boolean pale;

    private static long deadline() {
        return Util.getMillis()+ThreadLocalRandom.current().nextLong(90000,240001);
    }

    void start() {
        started=Util.getMillis();
        pale=ThreadLocalRandom.current().nextBoolean();
    }

    @SubscribeEvent public static void render(RenderGuiEvent.Post event) {
        var mc=Minecraft.getInstance();
        if (mc.player==null || mc.options.hideGui || mc.screen!=null) return;
        var g=event.getGuiGraphics();
        animate(g,Util.getMillis());
        if (mc.player.hasEffect(SLEEP)) {
            g.fill(0,0,g.guiWidth(),g.guiHeight(),0xb31c1234);
            g.drawCenteredString(mc.font,tr("sleeping"),g.guiWidth()/2,g.guiHeight()/2-24,0xffe9d8ff);
        }
    }

    void draw(GuiGraphics g) {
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

