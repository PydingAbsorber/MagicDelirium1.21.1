package dev.pyding.delirium;

import java.util.ArrayDeque;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import static dev.pyding.delirium.Magic.*;

@EventBusSubscriber(modid=ID, value=Dist.CLIENT)
public final class Dialogue {
    private static final ArrayDeque<String> lines = new ArrayDeque<>();
    private static long until;
    private static java.lang.ref.WeakReference<ClientLevel> world = new java.lang.ref.WeakReference<>(null);

    static void offer(String key) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        if (world.get() != level) {
            world = new java.lang.ref.WeakReference<>(level);
            lines.clear();
            until = 0;
        }
        if (lines.size() < 4 && !lines.contains(key)) lines.add(key);
    }

    @SubscribeEvent public static void draw(RenderGuiEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (lines.isEmpty() || mc.level == null || mc.level != world.get() || mc.options.hideGui) return;
        long now = mc.level.getGameTime();
        if (until != 0 && now >= until) {
            lines.remove();
            until = 0;
            if (lines.isEmpty()) return;
        }
        var g = event.getGuiGraphics();
        var text = mc.font.split(tr(lines.element()), 196);
        if (until == 0) until = now + 54 + 14 * text.size();
        int x = (g.guiWidth()-232)/2, y = g.guiHeight()/2-56;
        g.blit(id("textures/gui/whisper.png"),x,y,0,0,232,52,232,52);
        int row = y+24-text.size()*5;
        for (var line : text) {
            g.drawString(mc.font,line,x+116-mc.font.width(line)/2,row,0xffedc2,false);
            row+=10;
        }
    }
}


