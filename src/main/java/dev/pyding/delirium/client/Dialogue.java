package dev.pyding.delirium.client;

import dev.pyding.delirium.mushroom.Kind;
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
        Murmur voice;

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
    private static final net.minecraft.resources.ResourceLocation BUBBLE=id("bubble"), TAIL=id("bubble_tail"), PLATE=id("bubble_name");

    public static void offer(Whisper message) {
        var level=Minecraft.getInstance().level;
        if (level==null) return;
        if (world!=level) lines.clear();
        world=level;
        var current=lines.get(message.pos());
        if (current!=null && current.command() && current.until>level.getGameTime()) return;
        var sounds=Minecraft.getInstance().getSoundManager();
        // A mushroom has one mouth: a new line cuts the old one short.
        if (current!=null && current.voice!=null) sounds.stop(current.voice);
        if (lines.size()>=12) lines.remove(lines.keySet().iterator().next());
        var line=new Line(message.key(),level.getGameTime()+80);
        lines.put(message.pos(),line);
        var kind=speaker(message.key());
        if (kind==null) return;
        line.voice=new Murmur(message.pos(),kind,tr(message.key()).getString(),message.key().hashCode());
        sounds.play(line.voice);
    }

    private static Kind speaker(String key) {
        var part=key.split("\\.");
        for (var kind:Kind.values()) if (part.length>1 && kind.id().equals(part[1])) return kind;
        return null;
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
            var kind=speaker(line.key);
            int width=text.stream().mapToInt(mc.font::width).max().orElse(1)+20;
            if (kind!=null) width=Math.max(width,mc.font.width(kind.cap().getName())+23);
            int h=HEAD+FOOT-1+10*text.size();
            int x=Math.clamp(cx-width/2,3,g.guiWidth()-width-3);
            int y=cy-h-POINT;
            if (line.command()) y=Math.max(CREST+1,y);
            for (int[] r:occupied) if (x<r[2] && x+width>r[0] && y-CREST<r[3] && y+h+POINT>r[1]) y=r[1]-h-POINT;
            if (y<=CREST) return;
            if (line.replyAt==0 && line.command()) {
                line.replyAt=now+40;
                line.until=now+80;
            }
            occupied.add(new int[]{x,y-CREST,x+width,y+h+POINT});
            g.pose().pushPose();
            g.pose().translate(x==cx-width/2?line.x-cx:0,line.y-cy,0);
            bubble(g,x,y,width,h,Math.clamp(cx,x+14,x+width-15),kind);
            int row=y+HEAD;
            for (var part:text) {
                g.drawString(mc.font,part,x+(width-mc.font.width(part)+1)/2,row,0xff4a2230,false);
                row+=10;
            }
            g.pose().popPose();
        });
    }

    /** Top edge to the text and text to the bottom edge. The name plate stands above the frame. */
    private static final int HEAD=11, FOOT=8, CREST=8, POINT=7;

    private static void bubble(GuiGraphics g,int x,int y,int w,int h,int tip,Kind kind) {
        g.blitSprite(BUBBLE,x,y,w,h);
        g.blitSprite(TAIL,tip-6,y+h-4,13,11);
        if (kind==null) return;
        var font=Minecraft.getInstance().font;
        var name=kind.cap().getName();
        g.blitSprite(PLATE,x+6,y-7,font.width(name)+11,13);
        g.drawString(font,name,x+12,y-4,0xffffe7b0,false);
    }
}
