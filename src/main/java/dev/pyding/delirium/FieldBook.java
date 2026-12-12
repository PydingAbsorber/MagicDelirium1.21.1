package dev.pyding.delirium;

import com.mojang.math.Axis;
import net.minecraft.Util;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.*;
import net.minecraft.world.level.ItemLike;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import static dev.pyding.delirium.Magic.*;

@EventBusSubscriber(modid=ID, value=Dist.CLIENT)
public final class FieldBook extends Screen {
    private static boolean jumping;

    @SubscribeEvent public static void hideDreamer(RenderPlayerEvent.Pre event) {
        var player=event.getEntity();
        if ((player.hasEffect(DREAM) || player.hasData(COAT) && (player.getData(COAT)&4)!=0) && player.isShiftKeyDown()) event.setCanceled(true);
    }

    @SubscribeEvent public static void confuse(MovementInputUpdateEvent e) {
        if (e.getEntity().hasEffect(SLEEP)) {
            var input=e.getInput();
            input.leftImpulse=input.forwardImpulse=0;
            input.up=input.down=input.left=input.right=input.jumping=input.shiftKeyDown=false;
            return;
        }
        boolean pressed=e.getInput().jumping;
        if (pressed && !jumping && !e.getEntity().onGround() && e.getEntity().hasEffect(SECOND_WIND))
            PacketDistributor.sendToServer(Lift.REQUEST);
        jumping=pressed;
        if (e.getEntity().hasEffect(TWIST)) {
            var in=e.getInput();
            in.forwardImpulse*=-1;
            in.leftImpulse*=-1;
        }
    }

    private static final int INK=0x634329, RED=0x882f23, GREEN=0x32604a, GOLD=0xb7823b;
    private static final int INDEX=-1, METHOD=20, W=392, H=240;
    private static final Kind[] KINDS=Kind.values();
    private final Runner runner=new Runner();
    private int specimenClicks;
    private int page=INDEX, back=INDEX, mx, my;
    private long opened=Util.getMillis(), turned;
    private float scale;
    private Component hover;
    static void open() { Minecraft.getInstance().setScreen(new FieldBook()); }
    private FieldBook() { super(tr("title")); }

    @Override protected void init() {
        scale=Math.min((width-6f)/W,(height-6f)/H);
    }
    private int local(double coordinate, int size, int canvas) {
        return (int)((coordinate-size*.5)/scale+canvas*.5);
    }
    @Override public void render(GuiGraphics g,int x,int y,float delta) {
        super.render(g,x,y,delta);
        mx=local(x,width,W);
        my=local(y,height,H);
        hover=null;
        var pose=g.pose();
        pose.pushPose();
        pose.translate(width*.5,height*.5,0);
        pose.scale(scale,scale,1);
        float t=Math.min(1,(Util.getMillis()-opened)/580f);
        float turn=Math.max(0,1-(Util.getMillis()-turned)/165f);
        pose.mulPose(Axis.ZP.rotationDegrees(-5*(1-t)+turn*1.4f));
        pose.translate(-196,-120,0);
        if (t<.45f) {
            cover(g,Math.min(1,1.6f-t*3.55f));
        } else {
            float fold=Math.max(.015f,1-(1-t)*(1-t)*3.3f);
            pose.pushPose();
            pose.translate(196,0,0);
            pose.scale(fold,1,1);
            g.blit(id("textures/gui/folio.png"),-196,0,0,0,196,H,W,H);
            pose.popPose();
            g.blit(id("textures/gui/folio.png"),196,0,196,0,196,H,W,H);
            if (t>.81f) {
                if (page==INDEX) index(g);
                else if (page==METHOD) method(g);
                else if (page<10) mushroom(g,KINDS[page]);
                else recipe(g,KINDS[page-10]);
                navigation(g);
            }
        }
        pose.popPose();
        if (hover!=null && t>=1) g.renderTooltip(font,hover,x,y);
        runner.draw(g);
    }
    private void cover(GuiGraphics g,float factor) {
        var pose=g.pose();
        pose.pushPose();
        pose.translate(196,0,0);
        pose.scale(factor,1,1);
        g.blit(id("textures/gui/cover.png"),0,0,0,0,196,H,196,H);
        pose.popPose();
    }

    private void center(GuiGraphics g,Component text,int cx,int y,int color) {
        g.drawString(font,text,cx-font.width(text)/2,y,color,false);
    }
    private void title(GuiGraphics g,Component text,int cx) {
        var pose=g.pose();
        pose.pushPose();
        pose.translate(cx,21,0);
        float pixels=scale*(float)minecraft.getWindow().getGuiScale();
        float s=(float)Math.min(Math.round(1.4f*pixels),Math.floor(154*pixels/Math.max(1,font.width(text))))/(float)pixels;
        pose.scale(s,s,1);
        center(g,text,0,0,RED);
        pose.popPose();
        g.fill(cx-69,37,cx+69,38,0xffcaa265);
        g.fill(cx-2,36,cx+2,39,0xff915337);
    }
    private int paragraph(GuiGraphics g,Component text,int x,int y,int maxWidth) {
        for (var line:font.split(text,maxWidth)) {
            g.drawString(font,line,x,y,INK,false);
            y+=10;
        }
        return y;
    }
    private boolean over(int x,int y,int w,int h) { return mx>=x && mx<x+w && my>=y && my<y+h; }
    private void icon(GuiGraphics g,ItemLike item,int x,int y,int size) {
        var pose=g.pose();
        pose.pushPose();
        pose.translate(x,y,0);
        pose.scale(size/16f,size/16f,1);
        g.renderItem(new ItemStack(item),0,0);
        pose.popPose();
        if (over(x,y,size,size)) hover=item.asItem().getDescription();
    }
    private void index(GuiGraphics g) {
        title(g,tr("mushrooms"),104);
        title(g,tr("potions"),287);
        for (int i=0;i<20;i++) {
            Kind k=KINDS[i%10];
            int x=i<10?26:208, y=42+i%10*16;
            boolean active=over(x,y,157,16);
            if (active) g.fill(x,y,x+157,y+16,0x38b87b21);
            ItemLike item=i<10?k.cap():k.brew();
            icon(g,item,x+2,y,16);
            g.drawString(font,item.asItem().getDescription(),x+23,y+4,active?RED:INK,false);
            g.drawString(font,Integer.toString(2*i+1),x+139,y+4,GOLD,false);
        }
    }
    private void mushroom(GuiGraphics g,Kind k) {
        title(g,k.cap().getName(),104);
        title(g,tr("behavior"),287);
        g.blit(id("textures/gui/specimen.png"),45,43,0,0,118,83,118,83);
        icon(g,k.cap(),69,47,70);
        center(g,tr("where"),104,132,GREEN);
        paragraph(g,tr("habitat."+k.id()),28,148,153);
        int row=paragraph(g,tr("trait."+k.id()),212,46,151);
        g.drawString(font,tr("breed"),212,row+7,GREEN,false);
        paragraph(g,tr("breed."+k.id()),212,row+19,151);
        link(g,tr("brewLink",k.brew().getDescription()),287,187);
    }
    private void recipe(GuiGraphics g,Kind k) {
        title(g,k.brew().getDescription(),104);
        title(g,tr("garden"),287);
        icon(g,k.brew(),28,45,34);
        paragraph(g,tr("brief."+k.id()),69,48,111);
        paragraph(g,tr("use."+k.id()),28,80,153);
        ingredient(g,k.cap(),154);
        ingredient(g,k.ingredient,176);
        for (int x=-4;x<=4;x++) for (int z=-4;z<=4;z++) {
            int px=287+x*13, py=101+z*13;
            g.fill(px-6,py-6,px+6,py+6,(x==0 || z==0)?0x34bd8634:0x18845732);
        }
        icon(g,POT.get(),279,93,16);
        for (int i=0;i<k.pattern.length;i++) {
            int px=287+Kettle.X[i]*13, py=101+Kettle.Z[i]*13;
            g.fill(px-8,py-8,px+8,py+8,0xffe2c489);
            icon(g,CAPS.get(k.pattern[i]).get(),px-8,py-8,16);
        }
        paragraph(g,tr("layout"),211,164,154);
    }
    private void ingredient(GuiGraphics g,ItemLike item,int y) {
        g.drawString(font,y==154?"1":"2",24,y+4,GOLD,false);
        icon(g,item,32,y,17);
        paragraph(g,item.asItem().getDescription(),52,y+2,130);
    }
    private void method(GuiGraphics g) {
        title(g,tr("method"),104);
        title(g,tr("last"),287);
        int row=paragraph(g,tr("setup"),28,45,153);
        row=paragraph(g,tr("order"),28,row+7,153);
        paragraph(g,tr("stirring"),28,row+7,153);
        row=paragraph(g,tr("choose"),211,45,153);
        Item[] items={Items.REDSTONE,Items.GLOWSTONE_DUST,Items.DRAGON_BREATH};
        String[] keys={"double","ward","share"};
        for (int i=0;i<3;i++) {
            row+=5;
            icon(g,items[i],209,row,16);
            row=paragraph(g,tr(keys[i]),230,row,136);
        }
        paragraph(g,tr("collect"),211,row+7,153);
    }
    private void link(GuiGraphics g,Component text,int x,int y) {
        boolean active=over(x-80,y-4,160,17);
        int half=font.width(text)/2;
        g.fill(x-half,y+10,x+half,y+11,active?0xff963a28:0xffb79357);
        center(g,text,x,y,active?RED:GREEN);
    }
    private void navigation(GuiGraphics g) {
        if (page!=INDEX) {
            for (int x:new int[]{22,334}) {
                int u=x==22?0:36, v=over(x,202,36,25)?24:0;
                g.blit(id("textures/gui/arrows.png"),x,202,u,v,36,24,72,48);
            }
        }
        link(g,tr(page==METHOD?"back":"method"),111,209);
        if (page==INDEX) center(g,tr("title"),280,209,INK);
        else link(g,tr("index"),280,209);
        if (page>=0 && page<20) {
            center(g,Component.literal(Integer.toString(page*2+1)),171,209,GOLD);
            center(g,Component.literal(Integer.toString(page*2+2)),220,209,GOLD);
        }
    }
    private void go(int next) {
        if (next==page) return;
        if (next==METHOD) back=page;
        specimenClicks=0;
        page=next;
        turned=Util.getMillis();
        opened=0;
        if (minecraft.player!=null) minecraft.player.playSound(SoundEvents.BOOK_PAGE_TURN,.55f,1);
    }
    private void turn(int direction) {
        if (page==METHOD) go(back);
        else if (page==INDEX) go(direction>0?0:19);
        else go(page+direction>19?INDEX:page+direction);
    }
    @Override public boolean mouseClicked(double x,double y,int button) {
        mx=local(x,width,W);
        my=local(y,height,H);
        if (button==1) go(page==METHOD?back:INDEX);
        else if (button!=0) return false;
        else if (page!=INDEX && over(12,199,48,34)) turn(-1);
        else if (page!=INDEX && over(332,199,48,34)) turn(1);
        else if (over(60,201,120,26)) go(page==METHOD?back:METHOD);
        else if (over(210,201,120,26)) go(INDEX);
        else if (page==INDEX && (over(26,42,157,160)||over(208,42,157,160)))
            go((my-42)/16+(mx>196?10:0));
        else if (page>=0 && page<KINDS.length && over(69,47,70,70)) {
            if (++specimenClicks==10) {
                specimenClicks=0;
                runner.start();
            }
        }
        else if (page>=0 && page<10 && over(207,182,160,18)) go(page+10);
        else if (page>=10 && page<METHOD && over(25,150,156,20)) go(page-10);
        else return false;
        return true;
    }
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical) {
        if (vertical!=0) turn(vertical<0?1:-1);
        return true;
    }
    @Override public boolean keyPressed(int key,int scan,int mods) {
        if (key==263 || key==262) { turn(key==263?-1:1); return true; }
        if (key==268 || key==259) { go(page==METHOD?back:INDEX); return true; }
        return super.keyPressed(key,scan,mods);
    }
}

