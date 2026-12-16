package dev.pyding.delirium.client.screen;

import dev.pyding.delirium.brewing.BrewStats;
import dev.pyding.delirium.brewing.Elixir;
import dev.pyding.delirium.item.Belt;
import dev.pyding.delirium.item.BeltMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import static dev.pyding.delirium.MagicDelirium.*;

@EventBusSubscriber(modid=ID,value=Dist.CLIENT)
public final class BeltScreen extends AbstractContainerScreen<BeltMenu> {
    BeltScreen(BeltMenu menu,Inventory inv,Component title) {
        super(menu,inv,title);
        imageHeight=134;
        inventoryLabelY=40;
    }
    @SubscribeEvent public static void register(RegisterMenuScreensEvent e) {
        e.register(BELT_MENU.get(),BeltScreen::new);
    }
    @SubscribeEvent public static void tooltip(ItemTooltipEvent e) {
        if (!(e.getItemStack().getItem() instanceof Elixir) || !Minecraft.getInstance().isSameThread() || !Screen.hasShiftDown()) return;
        var s=BrewStats.of(e.getItemStack());
        e.getToolTip().add(tr("power",s.power()).copy().withStyle(net.minecraft.ChatFormatting.GOLD));
        e.getToolTip().add(tr("radius",s.radius()).copy().withStyle(net.minecraft.ChatFormatting.GREEN));
        e.getToolTip().add(tr("duration",s.duration()).copy().withStyle(net.minecraft.ChatFormatting.LIGHT_PURPLE));
    }
    @SubscribeEvent public static void scroll(InputEvent.MouseScrollingEvent e) {
        var mc=Minecraft.getInstance();
        if (mc.screen!=null || mc.player==null || !Screen.hasShiftDown() || e.getScrollDeltaY()==0
            || !Belt.held(mc.player).is(BELT.get())) return;
        e.setCanceled(true);
        if (!mc.player.isUsingItem()) PacketDistributor.sendToServer(new Belt.Cycle(e.getScrollDeltaY()<0));
    }
    @SubscribeEvent public static void hud(RenderGuiEvent.Post e) {
        var mc=Minecraft.getInstance();
        if (mc.screen!=null || mc.player==null || mc.options.hideGui || !Screen.hasShiftDown()) return;
        var belt=Belt.held(mc.player);
        if (!belt.is(BELT.get())) return;
        var slots=Belt.read(belt);
        int active=Belt.index(belt,slots);
        var g=e.getGuiGraphics();
        int x=g.guiWidth()/2-80,y=g.guiHeight()-84;
        panel(g,x-3,y-3,166,26);
        for (int i=0;i<Belt.SIZE;i++) {
            int left=x+i*20;
            g.fill(left,y,left+20,y+20,i==active?0xffffd76d:0xff754637);
            g.fill(left+1,y+1,left+19,y+19,i==active?0xff865234:0xff352333);
            g.renderItem(slots.get(i),left+2,y+2);
            g.renderItemDecorations(mc.font,slots.get(i),left+2,y+2);
        }
        if (!slots.get(active).isEmpty()) g.drawCenteredString(mc.font,slots.get(active).getHoverName(),x+80,y-15,0xffffde99);
    }
    private static void panel(GuiGraphics g,int x,int y,int w,int h) {
        g.fill(x,y,x+w,y+h,0xff301d2a);
        g.fill(x+1,y+1,x+w-1,y+h-1,0xffa4623b);
        g.fill(x+3,y+3,x+w-3,y+h-3,0xfff5dfaf);
    }
    @Override protected void renderBg(GuiGraphics g,float delta,int mx,int my) {
        panel(g,leftPos,topPos,imageWidth,imageHeight);
        for (var slot:menu.slots) {
            int x=leftPos+slot.x,y=topPos+slot.y;
            g.fill(x-1,y-1,x+17,y+17,0xff946043);
            g.fill(x,y,x+16,y+16,slot.index<Belt.SIZE?0xff49313f:0xffb99872);
        }
    }
    @Override public void render(GuiGraphics g,int x,int y,float delta) {
        super.render(g,x,y,delta);
        renderTooltip(g,x,y);
    }
}
