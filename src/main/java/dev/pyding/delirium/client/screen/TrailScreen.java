package dev.pyding.delirium.client.screen;

import dev.pyding.delirium.mushroom.*;
import dev.pyding.delirium.network.Paths;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import static dev.pyding.delirium.MagicDelirium.*;

/** Where a hopping mushroom can lead: one click goes, the pencil renames, the star keeps a place on top. */
public final class TrailScreen extends Screen {
    private static final int W=300, ROW=27, HEAD=26, INK=0x634329, RED=0x882f23, GREEN=0x32604a, GREY=0x9a8a72, GOLD=0xb7823b;
    private Paths data;
    private List<Paths.Row> rows=List.of();
    private int ticks,scroll,x,y,visible;
    private EditBox box;
    private GlobalPos editing;

    public static void show(Paths packet) {
        var mc=Minecraft.getInstance();
        if (mc.screen instanceof TrailScreen open) open.accept(packet);
        else mc.setScreen(new TrailScreen(packet));
    }
    private TrailScreen(Paths packet) { super(tr("trail.title")); accept(packet); }

    private void accept(Paths packet) {
        data=packet;
        ticks=0;
        var level=Minecraft.getInstance().level;
        rows=new ArrayList<>(packet.rows());
        rows.sort(Comparator.comparing((Paths.Row r) -> !r.star()).thenComparing(r -> r.at().dimension()!=level.dimension())
            .thenComparingDouble(r -> r.at().pos().distSqr(packet.here())));
        scroll=net.minecraft.util.Mth.clamp(scroll,0,Math.max(0,rows.size()-visible));
    }
    @Override protected void init() {
        visible=net.minecraft.util.Mth.clamp((height-HEAD-34)/ROW,2,7);
        x=(width-W)/2;
        y=(height-HEAD-visible*ROW-20)/2;
        scroll=net.minecraft.util.Mth.clamp(scroll,0,Math.max(0,rows.size()-visible));
        stop();
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void tick() {
        ticks++;
        if (minecraft.player==null || minecraft.player.distanceToSqr(data.here().getCenter())>64
            || !minecraft.level.getBlockState(data.here()).is(Kind.HICCUP.cap())) onClose();
    }

    private boolean here(Paths.Row r) { return local(r) && r.at().pos().equals(data.here()); }
    private boolean local(Paths.Row r) { return r.at().dimension()==minecraft.level.dimension(); }
    private int rest(Paths.Row r) { return Math.max(0,r.rest()-ticks); }
    private boolean ready(Paths.Row r) { return local(r) && !here(r) && rest(r)==0; }
    private static boolean in(double mx,double my,int x,int y,int w,int h) { return mx>=x && mx<x+w && my>=y && my<y+h; }

    private Component status(Paths.Row r) {
        if (here(r)) return tr("trail.here");
        if (!local(r)) return tr("trail.elsewhere");
        int seconds=(rest(r)+19)/20;
        return seconds==0?tr("trail.ready"):Component.literal("%d:%02d".formatted(seconds/60,seconds%60));
    }
    private void text(GuiGraphics g,Component line,int x,int y,int width,int color) {
        var cut=font.width(line)>width?Component.literal(font.plainSubstrByWidth(line.getString(),width-6)+"…"):line;
        g.drawString(font,cut,x,y,color,false);
    }

    @Override public void render(GuiGraphics g,int mx,int my,float delta) {
        renderBackground(g);
        int h=HEAD+visible*ROW+20;
        g.fill(x-4,y-4,x+W+4,y+h+4,0xff3a2038);
        g.fill(x-3,y-3,x+W+3,y+h+3,0xff9b643a);
        g.fill(x,y,x+W,y+h,0xfffff2cd);
        g.renderItem(new ItemStack(Kind.HICCUP.cap()),x+6,y+4);
        g.drawString(font,title,x+27,y+8,RED,false);
        var count=Component.literal(rows.size()+"/"+Trails.LIMIT);
        g.drawString(font,count,x+W-8-font.width(count),y+8,GOLD,false);
        g.fill(x+6,y+HEAD-4,x+W-6,y+HEAD-3,0xffcaa265);
        Component tip=null;
        if (rows.isEmpty()) for (int i=0;i<font.split(tr("trail.empty"),W-30).size();i++)
            g.drawString(font,font.split(tr("trail.empty"),W-30).get(i),x+15,y+HEAD+8+i*10,INK,false);
        for (int i=0;i<visible && scroll+i<rows.size();i++) {
            var r=rows.get(scroll+i);
            int top=y+HEAD+i*ROW;
            boolean over=in(mx,my,x+4,top,W-8,ROW-2) && editing==null, go=ready(r);
            g.fill(x+4,top,x+W-4,top+ROW-2,over && go?0x66d59a42:here(r)?0x3332604a:0x22855c37);
            g.drawString(font,r.star()?"★":"☆",x+10,top+8,r.star()?GOLD:GREY,false);
            int color=local(r)?INK:GREY;
            if (!r.at().equals(editing)) text(g,r.title(),x+25,top+4,170,local(r)?RED:GREY);
            var pos=r.at().pos();
            var where=(r.biome().isEmpty()?Component.empty():Component.translatable(r.biome()).append(", "))
                .append(pos.getX()+" "+pos.getY()+" "+pos.getZ());
            if (local(r) && !here(r)) where.append(", ").append(tr("trail.distance",(int)Math.sqrt(pos.distSqr(data.here()))));
            text(g,where,x+25,top+14,W-60,color);
            var status=status(r);
            g.drawString(font,status,x+W-30-font.width(status),top+4,go?GREEN:here(r)?GREEN:GREY,false);
            boolean pencil=in(mx,my,x+W-24,top+4,16,16);
            g.drawString(font,r.at().equals(editing)?"✔":"✎",x+W-20,top+8,pencil?RED:INK,false);
            if (!over) continue;
            tip=pencil?tr("trail.rename"):in(mx,my,x+6,top+3,15,18)?tr("trail.star")
                :go?tr("trail.go"):!local(r)?tr("trail.dimension",r.at().dimension().location().toString()):here(r)?null:tr("trail.resting");
        }
        if (rows.size()>visible) {
            int track=visible*ROW-2,size=Math.max(8,track*visible/rows.size());
            int top=y+HEAD+(track-size)*scroll/(rows.size()-visible);
            g.fill(x+W-3,y+HEAD,x+W-1,y+HEAD+track,0x33855c37);
            g.fill(x+W-3,top,x+W-1,top+size,0xff9b643a);
        }
        text(g,tr("trail.hint"),x+8,y+h-14,W-16,GREEN);
        if (box!=null) box.render(g,mx,my,delta);
        if (tip!=null) g.renderTooltip(font,tip,mx,my);
    }

    private void send(Paths.Row r,int what,String text) { dev.pyding.delirium.network.Packets.CHANNEL.sendToServer(new Paths.Act(data.here(),r.at(),what,text)); }
    private void stop() { editing=null; box=null; setFocused(null); }
    private void edit(Paths.Row r,int top) {
        editing=r.at();
        box=new EditBox(font,x+24,top+1,172,13,tr("trail.rename"));
        box.setMaxLength(Paths.LENGTH);
        box.setValue(r.name());
        box.setHint(r.title());
        box.setFocused(true);
        setFocused(box);
    }
    private void finish() {
        for (var r:rows) if (r.at().equals(editing)) send(r,Paths.NAME,box.getValue());
        stop();
    }

    @Override public boolean mouseClicked(double mx,double my,int button) {
        if (box!=null) {
            if (box.isMouseOver(mx,my)) return box.mouseClicked(mx,my,button);
            finish();
            return true;
        }
        if (button!=0) return super.mouseClicked(mx,my,button);
        for (int i=0;i<visible && scroll+i<rows.size();i++) {
            var r=rows.get(scroll+i);
            int top=y+HEAD+i*ROW;
            if (!in(mx,my,x+4,top,W-8,ROW-2)) continue;
            if (in(mx,my,x+W-24,top+4,16,16)) edit(r,top);
            else if (in(mx,my,x+6,top+3,15,18)) send(r,Paths.STAR,"");
            else if (ready(r)) { send(r,Paths.GO,""); onClose(); }
            return true;
        }
        return super.mouseClicked(mx,my,button);
    }
    @Override public boolean mouseScrolled(double mx,double my,double vertical) {
        if (box==null) scroll=net.minecraft.util.Mth.clamp(scroll-(int)Math.signum(vertical),0,Math.max(0,rows.size()-visible));
        return true;
    }
    @Override public boolean keyPressed(int key,int scan,int mods) {
        if (box!=null) {
            if (key==256) stop();
            else if (key==257 || key==335) finish();
            else box.keyPressed(key,scan,mods);
            return true;
        }
        if (minecraft.options.keyInventory.matches(key,scan)) { onClose(); return true; }
        return super.keyPressed(key,scan,mods);
    }
    @Override public boolean charTyped(char c,int mods) { return box!=null?box.charTyped(c,mods):super.charTyped(c,mods); }
}
