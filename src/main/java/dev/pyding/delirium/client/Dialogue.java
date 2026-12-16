package dev.pyding.delirium.client;

import dev.pyding.delirium.network.Whisper;
import java.lang.Math;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import org.joml.*;

import static dev.pyding.delirium.MagicDelirium.*;

@EventBusSubscriber(modid=ID,value=Dist.CLIENT)
public final class Dialogue {
    private static final class Line {
        final String key;
        long until;
        double x,y;
        long last;
        long replyAt;

        Line(String key,long until) { this.key=key; this.until=until; }

        boolean command() { return key.startsWith("voice.zombium.command"); }

        void move(double tx,double ty,long time) {
            double dt=(time-last)*1e-9;
            double blend=last==0 || dt>.15 ? 1 : -Math.expm1(-dt*24);
            x+=(tx-x)*blend;
            y+=(ty-y)*blend;
            last=time;
        }
    }
    private static final Map<BlockPos,Line> lines=new LinkedHashMap<>();
    private static final Matrix4f view=new Matrix4f();
    private static ClientLevel world;

    public static void offer(Whisper message) {
        var level=Minecraft.getInstance().level;
        if (level==null) return;
        if (world!=level) lines.clear();
        world=level;
        var current=lines.get(message.pos());
        if (current!=null && current.command() && current.until>level.getGameTime()) return;
        if (lines.size()>=12) lines.remove(lines.keySet().iterator().next());
        lines.put(message.pos(),new Line(message.key(),level.getGameTime()+80));
    }

    @SubscribeEvent public static void leave(ClientPlayerNetworkEvent.LoggingOut event) {
        lines.clear();
        world=null;
    }

    @SubscribeEvent public static void camera(RenderLevelStageEvent event) {
        if (!lines.isEmpty() && event.getStage()==RenderLevelStageEvent.Stage.AFTER_LEVEL)
            view.set(event.getProjectionMatrix()).mul(event.getModelViewMatrix());
    }

    @SubscribeEvent public static void draw(RenderGuiEvent.Post event) {
        var mc=Minecraft.getInstance();
        if (lines.isEmpty() || world==null || world!=mc.level) return;
        long now=world.getGameTime();
        lines.values().removeIf(line -> now>=line.until);
        if (mc.options.hideGui || mc.screen!=null || mc.player==null || lines.isEmpty()) return;
        var camera=mc.gameRenderer.getMainCamera();
        var eye=camera.getPosition();
        var g=event.getGuiGraphics();
        long time=System.nanoTime();
        var occupied=new ArrayList<int[]>();
        lines.forEach((pos,line)->{
            if (line.replyAt>0 && now>=line.replyAt) {
                // Local gag only. Never send chat on the player's behalf.
                var reply=tr(line.key.replace(".command",".answer"));
                mc.gui.getChat().addMessage(net.minecraft.network.chat.Component.translatable(
                    "chat.type.text",mc.player.getDisplayName(),reply));
                line.replyAt=-1;
            }
            Vec3 point=pos.getCenter().add(0,.48,0);
            Vec3 delta=point.subtract(eye);
            if (delta.lengthSqr()>144) return;
            var v=view.transform(new Vector4f((float)delta.x,(float)delta.y,(float)delta.z,1));
            if (v.w<=0 || Math.abs(v.x)>v.w || Math.abs(v.y)>v.w) return;
            if (world.clip(new ClipContext(eye,point,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,mc.player)).getType()!=HitResult.Type.MISS) return;
            line.move((1+v.x/v.w)*g.guiWidth()/2,(1-v.y/v.w)*g.guiHeight()/2,time);
            int cx=(int)Math.round(line.x),cy=(int)Math.round(line.y);
            var text=mc.font.split(tr(line.key),Math.min(146,g.guiWidth()-28));
            int width=text.stream().mapToInt(mc.font::width).max().orElse(1)+20;
            int h=12+10*text.size();
            int x=Math.clamp(cx-width/2,3,g.guiWidth()-width-3);
            int y=cy-h-9;
            if (line.command()) y=Math.max(4,y);
            for (int[] r:occupied) if (x<r[2] && x+width>r[0] && y<r[3] && y+h>r[1]) y=r[1]-h-10;
            if (y<4) return;
            if (line.replyAt==0 && line.command()) {
                line.replyAt=now+40;
                line.until=now+80;
            }
            occupied.add(new int[]{x,y,x+width,y+h});
            g.pose().pushPose();
            g.pose().translate(x==cx-width/2?line.x-cx:0,line.y-cy,0);
            bubble(g,x,y,width,h,Math.clamp(cx,x+9,x+width-9));
            int row=y+7;
            for (var part:text) {
                g.drawString(mc.font,part,x+(width-mc.font.width(part))/2,row,0xff402537,false);
                row+=10;
            }
            g.pose().popPose();
        });
    }

    private static void round(GuiGraphics g,int x,int y,int r,int b,int color) {
        g.fill(x+4,y,r-4,b,color);
        g.fill(x+2,y+1,r-2,b-1,color);
        g.fill(x+1,y+2,r-1,b-2,color);
        g.fill(x,y+4,r,b-4,color);
    }

    private static void bubble(GuiGraphics g,int x,int y,int w,int h,int tip) {
        int r=x+w,b=y+h, ink=0xff392139, cream=0xfffff2ce;
        round(g,x,y+2,r,b+2,0x60301929);
        round(g,x,y,r,b,ink);
        round(g,x+1,y+1,r-1,b-1,0xffbf7950);
        round(g,x+2,y+2,r-2,b-3,cream);
        g.fill(x+6,y+2,r-6,y+3,0xfffffdf0);
        for (int i=0;i<7;i++) {
            g.fill(tip-7+i,b-1+i,tip+8-i,b+i,ink);
            if (i<6) g.fill(tip-5+i,b-3+i,tip+6-i,b-2+i,cream);
        }
        g.fill(tip-3,b,tip+4,b+1,cream);
        g.fill(tip-2,b+1,tip+3,b+2,cream);
        g.fill(tip-1,b+2,tip+2,b+3,cream);
        g.fill(tip,b+3,tip+1,b+4,cream);
        g.fill(r-6,b-6,r-3,b-5,0xffd58b46);
        g.fill(r-5,b-7,r-4,b-4,0xffd58b46);
    }
}
