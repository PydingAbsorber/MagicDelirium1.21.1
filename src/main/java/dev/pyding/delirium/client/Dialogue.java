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
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.client.event.*;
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
        // Everyone hears the same line, but each player decides alone whether it is censored.
        var key=message.key()+(CLEAN.get()?".clean":"");
        var line=new Line(key,level.getGameTime()+80);
        lines.put(message.pos(),line);
        var kind=speaker(key);
        if (kind==null) return;
        line.voice=new Murmur(message.pos(),kind,tr(key).getString(),key.hashCode());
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
        // Forge 1.20.1 passes the projection stack as the pose stack at AFTER_LEVEL.
        if (!lines.isEmpty() && event.getStage()==RenderLevelStageEvent.Stage.AFTER_ENTITIES)
            view.set(event.getProjectionMatrix()).mul(event.getPoseStack().last().pose());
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
            if (kind==null) return;
            int width=text.stream().mapToInt(mc.font::width).max().orElse(1)+20;
            width=fit(Math.max(width,mc.font.width(kind.cap().getName())+34));
            int content=HEAD+FOOT-1+10*text.size(),h=fit(content);
            // A minimized window is only a few pixels wide.
            if (width+2*MARGIN>g.guiWidth()) return;
            int x=net.minecraft.util.Mth.clamp(cx-width/2,MARGIN,g.guiWidth()-width-MARGIN);
            int y=cy-h-POINT;
            if (line.command()) y=Math.max(CREST+1,y);
            for (int[] r:occupied) {
                if (x-MARGIN>=r[2] || x+width+MARGIN<=r[0] || y-CREST>=r[3] || y+h+POINT<=r[1]) continue;
                // Step aside while the tail still reaches the speaker, otherwise climb above the neighbour.
                int aside=cx<(r[0]+r[2])/2?r[0]-width-MARGIN:r[2]+MARGIN;
                if (aside>=MARGIN && aside+width<=g.guiWidth()-MARGIN && cx>=aside+15 && cx<=aside+width-16) x=aside;
                else y=r[1]-h-POINT;
            }
            if (y<=CREST) return;
            if (line.replyAt==0 && line.command()) {
                line.replyAt=now+40;
                line.until=now+80;
            }
            occupied.add(new int[]{x-MARGIN,y-CREST,x+width+MARGIN,y+h+POINT});
            g.pose().pushPose();
            g.pose().translate(x==cx-width/2?line.x-cx:0,line.y-cy,0);
            bubble(g,x,y,width,h,net.minecraft.util.Mth.clamp(cx,x+15,x+width-16),kind);
            int row=y+HEAD+(h-content)/2;
            for (var part:text) {
                g.drawString(mc.font,part,x+(width-mc.font.width(part)+1)/2,row,ink(kind),false);
                row+=10;
            }
            g.pose().popPose();
        });
    }

    /** Top edge to the text and text to the bottom edge. The name plate stands above the frame. */
    private static final int HEAD=11, FOOT=8, CREST=8, POINT=8;
    /** Flames, icicles and spikes stick out of the frame by up to this much. */
    private static final int MARGIN=8;
    /** The ornament repeats every 8 pixels, so a frame of such a size never cuts it in half. */
    private static final int STEP=8;
    private static int fit(int size) { return (size+STEP-1)/STEP*STEP; }

    private static void bubble(GuiGraphics g,int x,int y,int w,int h,int tip,Kind kind) {
        var frame="bubble/"+kind.id();
        slices(g,sprite(frame),x-MARGIN,y-MARGIN,w+2*MARGIN,h+2*MARGIN,64,64,20);
        g.blit(sprite(frame+"_tail"),tip-7,y+h-5,0,0,15,13,15,13);
        var font=Minecraft.getInstance().font;
        var name=kind.cap().getName();
        slices(g,sprite(frame+"_name"),x+6,y-7,font.width(name)+11,13,32,13,5);
        g.drawString(font,name,x+12,y-4,title(kind),false);
    }

    private static net.minecraft.resources.ResourceLocation sprite(String name) { return id("textures/gui/sprites/"+name+".png"); }

    /** Corners stay as they are, edges and the middle repeat. The game itself learned this only in 1.20.2. */
    private static void slices(GuiGraphics g,net.minecraft.resources.ResourceLocation texture,int x,int y,int w,int h,int tw,int th,int border) {
        int bx=Math.min(border,w/2), by=Math.min(border,h/2);
        int[] left={0,bx,w-bx,w}, top={0,by,h-by,h}, u={0,bx,tw-bx,tw}, v={0,by,th-by,th};
        for (int i=0;i<3;i++) for (int j=0;j<3;j++) {
            int sw=u[i+1]-u[i], sh=v[j+1]-v[j];
            if (sw<=0 || sh<=0) continue;
            for (int dx=left[i];dx<left[i+1];dx+=sw) for (int dy=top[j];dy<top[j+1];dy+=sh)
                g.blit(texture,x+dx,y+dy,u[i],v[j],Math.min(sw,left[i+1]-dx),Math.min(sh,top[j+1]-dy),tw,th);
        }
    }

    private static int title(Kind kind) {
        return switch (kind) {
            case ZOMBIUM -> 0xffffe3a6;
            case SNOT -> 0xfff2ff9b;
            case FUSE -> 0xffffd9a8;
            case CHILL -> 0xffd8fbff;
            case PUFF -> 0xfffff0e0;
            case PRICKLE -> 0xffeaf3a4;
            case HICCUP -> 0xffa8fff2;
            case DOZE -> 0xffffe9b0;
            case MINT -> 0xffffe98a;
            case WICK -> 0xffffd76a;
        };
    }

    private static int ink(Kind kind) {
        return switch (kind) {
            case ZOMBIUM -> 0xff4e1428;
            case SNOT -> 0xff23382a;
            case FUSE -> 0xff2c2233;
            case CHILL -> 0xff23285e;
            case PUFF -> 0xff55294f;
            case PRICKLE -> 0xff22382c;
            case HICCUP -> 0xff2b1f5c;
            case DOZE -> 0xff452a58;
            case MINT -> 0xff54283a;
            case WICK -> 0xff501630;
        };
    }
}
