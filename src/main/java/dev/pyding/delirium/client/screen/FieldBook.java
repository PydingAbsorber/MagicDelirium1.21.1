package dev.pyding.delirium.client.screen;

import com.mojang.math.Axis;
import dev.pyding.delirium.client.Runner;
import dev.pyding.delirium.brewing.BrewStats;
import dev.pyding.delirium.brewing.Infusion;
import dev.pyding.delirium.brewing.Kettle;
import dev.pyding.delirium.item.Hat;
import dev.pyding.delirium.mushroom.Kind;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.*;
import net.minecraft.world.level.ItemLike;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;

import static dev.pyding.delirium.MagicDelirium.*;

@EventBusSubscriber(modid=ID, value=Dist.CLIENT)
public final class FieldBook extends Screen {

    @SubscribeEvent public static void hideDreamer(RenderPlayerEvent.Pre event) {
        var player=event.getEntity();
        if ((player.hasEffect(DREAM.get()) || (COAT.getOrDefault(player,0)&4)!=0) && player.isShiftKeyDown()) event.setCanceled(true);
    }

    @SubscribeEvent public static void confuse(MovementInputUpdateEvent e) {
        if (e.getEntity().hasEffect(SLEEP.get())) {
            var input=e.getInput();
            input.leftImpulse=input.forwardImpulse=0;
            input.up=input.down=input.left=input.right=input.jumping=input.shiftKeyDown=false;
            return;
        }
        if (e.getEntity().hasEffect(TWIST.get())) {
            var in=e.getInput();
            in.forwardImpulse*=-1;
            in.leftImpulse*=-1;
        }
    }

    static final int INK=0x634329, RED=0x882f23, GREEN=0x32604a, GOLD=0xb7823b;
    private static final int INDEX=-1, FIELD=10, RECIPES=13, RITUAL=18, HATS=19, METHOD=20, W=392, H=240;
    private static final Kind[] KINDS=Kind.values();
    private final Runner runner=new Runner();
    private FieldView view;
    public static void inspect(net.minecraft.core.BlockPos pos) {
        var book=new FieldBook();
        book.view=new FieldView(pos);
        book.opened=0;
        Minecraft.getInstance().setScreen(book);
    }
    @Override public boolean isPauseScreen() { return view==null; }
    @Override public void tick() { if(view!=null) view.tick(this); }
    Kind example;
    private int specimenClicks;
    private Kind hat=Kind.ZOMBIUM;
    private int page=INDEX, back=INDEX, mx, my;
    private long opened=Util.getMillis(), turned;
    private float scale;
    Component hover;
    public static void open() {
        var mc=Minecraft.getInstance();
        mc.setScreen(new FieldBook());
        mc.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN,1));
    }
    /** A different mushroom greets the reader every time. */
    private final Kind emblem=KINDS[net.minecraft.util.RandomSource.create().nextInt(KINDS.length)];
    private FieldBook() { super(tr("title")); }

    @Override protected void init() {
        scale=Math.min((width-6f)/W,(height-6f)/H);
    }
    private int local(double coordinate, int size, int canvas) {
        return (int)((coordinate-size*.5)/scale+canvas*.5);
    }
    @Override public void render(GuiGraphics g,int x,int y,float delta) {
        renderBackground(g);
        super.render(g,x,y,delta);
        mx=local(x,width,W);
        my=local(y,height,H);
        hover=null;
        example=null;
        var pose=g.pose();
        pose.pushPose();
        pose.translate(width*.5,height*.5,0);
        pose.scale(scale,scale,1);
        float t=Math.min(1,(Util.getMillis()-opened)/700f);
        float turn=Math.max(0,1-(Util.getMillis()-turned)/165f);
        if (t>=.45f) pose.mulPose(Axis.ZP.rotationDegrees(-1.2f*(1-t)+turn*1.4f));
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
                if (view!=null) view.draw(this,g,mx,my);
                else if (page==INDEX) index(g);
                else if (page==METHOD) method(g);
                else if (page==RITUAL) ritual(g);
                else if (page==HATS) hats(g);
                else if (page<10) mushroom(g,KINDS[page]);
                else if (page<RECIPES) {
                    FieldView.guide(this,g,(page-FIELD)*2,28);
                    FieldView.guide(this,g,(page-FIELD)*2+1,211);
                    if(example!=null) FieldView.example(this,g,example,mx<196?211:28);
                } else {
                    int first=(page-RECIPES)*2;
                    recipe(g,KINDS[first],0);
                    recipe(g,KINDS[first+1],183);
                }
                if(view==null) navigation(g);
            }
        }
        pose.popPose();
        if (hover!=null && t>=1) g.renderTooltip(font,font.split(hover,Math.min(185,width/2)),x,y);
        runner.draw(g);
    }
    private void cover(GuiGraphics g,float factor) {
        var pose=g.pose();
        pose.pushPose();
        // Snap the closed cover to whole screen pixels before the page turns.
        float pixels=scale*(float)minecraft.getWindow().getGuiScale();
        float unit=Math.max(1,(int)(6*pixels))/pixels;
        pose.translate(196,120-16*unit,0);
        pose.scale(factor*unit,unit,1);
        g.blit(id("textures/gui/cover.png"),0,0,0,0,31,31,32,32);
        g.blit(id("textures/block/"+emblem.id()+".png"),9,6,0,0,16,16,16,16);
        pose.popPose();
    }

    void center(GuiGraphics g,Component text,int cx,int y,int color) {
        g.drawString(font,text,cx-font.width(text)/2,y,color,false);
    }
    void title(GuiGraphics g,Component text,int cx) {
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
    int paragraph(GuiGraphics g,Component text,int x,int y,int maxWidth) {
        for (var line:font.split(FieldView.marks(text),maxWidth)) {
            g.drawString(font,line,x,y,INK,false);
            y+=10;
        }
        return y;
    }
    boolean over(int x,int y,int w,int h) { return mx>=x && mx<x+w && my>=y && my<y+h; }
    void icon(GuiGraphics g,ItemLike item,int x,int y,int size) { icon(g,new ItemStack(item),x,y,size); }
    void icon(GuiGraphics g,ItemStack stack,int x,int y,int size) {
        var pose=g.pose();
        pose.pushPose();
        pose.translate(x,y,0);
        pose.scale(size/16f,size/16f,1);
        g.renderItem(stack,0,0);
        pose.popPose();
        if (over(x,y,size,size)) hover=stack.getItem().getDescription();
    }
    private void index(GuiGraphics g) {
        title(g,tr("mushrooms"),104);
        title(g,tr("potions"),287);
        for(int i=0;i<10;i++) {
            entry(g,KINDS[i].cap(),KINDS[i].cap().getName(),26,42+i*16,2*i+1);
            entry(g,KINDS[i].brew(),KINDS[i].brew().getDescription(),208,55+i*12,2*RECIPES+i+1);
        }
        entry(g,Items.END_CRYSTAL,tr("ritual"),208,175,2*RITUAL+1);
        entry(g,HAT.get(),HAT.get().getDescription(),208,187,2*HATS+1);
        entry(g,POT.get(),tr("field"),208,42,2*FIELD+1);
    }
    private void entry(GuiGraphics g,ItemLike item,Component name,int x,int y,int number) {
        int size=x==208?12:14;
        boolean active=over(x,y,157,size);
        if(active) g.fill(x,y,x+157,y+size,0x38b87b21);
        icon(g,item,x+2,y,size);
        g.drawString(font,name,x+21,y+3,active?RED:item==POT.get()?GREEN:INK,false);
        g.drawString(font,Integer.toString(number),x+139,y+3,GOLD,false);
    }
    private void mushroom(GuiGraphics g,Kind k) {
        title(g,k.cap().getName(),104);
        title(g,tr("behavior"),287);
        Diorama.draw(g,k,104,99);
        center(g,tr("where"),104,139,GREEN);
        paragraph(g,tr("habitat."+k.id()),28,153,153);
        // Shrink a long description instead of letting it run into the recipe link.
        float fit=1;
        while(fit>.7f && 46+(19+10*(font.split(tr("trait."+k.id()),(int)(151/fit)).size()+font.split(tr("breed."+k.id()),(int)(151/fit)).size()))*fit>182) fit-=.05f;
        g.pose().pushPose();
        g.pose().translate(212,46,0);
        g.pose().scale(fit,fit,1);
        int row=paragraph(g,tr("trait."+k.id()),0,0,(int)(151/fit));
        g.drawString(font,tr("breed"),0,row+7,GREEN,false);
        paragraph(g,tr("breed."+k.id()),0,row+19,(int)(151/fit));
        g.pose().popPose();
        link(g,tr("brewLink",k.brew().getDescription()),287,187);
    }
    private void recipe(GuiGraphics g,Kind k,int dx) {
        title(g,k.brew().getDescription(),104+dx);
        icon(g,k.brew(),28+dx,45,34);
        paragraph(g,tr("brief."+k.id()),69+dx,48,111);
        paragraph(g,tr("use."+k.id()),28+dx,80,153);
        for(int i=0;i<5;i++) {
            int x=28+dx+i*31;
            var item=i==0?k.cap().asItem():k.ingredient(i-1);
            g.fill(x,158,x+24,182,over(x,158,24,24)?0x55ba852f:0x277d5026);
            g.fill(x,181,x+24,182,0x90936634);
            icon(g,item,x+2,160,20);
            if(over(x,158,24,24)) hover=i==0?item.getDescription():k.ingredientName(i-1);
            center(g,Component.literal(""+(i+1)),x+12,186,i==0?GREEN:INK);
        }
    }
    private void ritual(GuiGraphics g) {
        title(g,tr("ritual"),104);
        title(g,tr("method"),287);
        int y=paragraph(g,tr("ritual.what"),28,45,153);
        y=paragraph(g,tr("ritual.cost",BrewStats.price(Infusion.POWER,Infusion.RADIUS,Infusion.DURATION)),28,y+7,153);
        paragraph(g,tr("ritual.how"),28,y+7,153);
        for(var recipe:Infusion.values()) {
            int top=45+recipe.ordinal()*50;
            center(g,tr("field."+recipe.weather.ordinal()+".sky"),287,top,GREEN);
            for(int i=0;i<5;i++) {
                int x=212+i*32;
                if(i>0) center(g,Component.literal("→"),x-5,top+21,GOLD);
                if(i<4) icon(g,recipe.ingredient(i),x,top+14,22);
                else {
                    icon(g,KINDS[(int)(Util.getMillis()/1500%KINDS.length)].cap(),x,top+14,22);
                    if(over(x,top+14,22,22)) hover=tr("ritual.last");
                }
            }
        }
    }
    private void hats(GuiGraphics g) {
        title(g,HAT.get().getDescription(),104);
        title(g,tr("ritual"),287);
        icon(g,HAT.get(),28,43,34);
        paragraph(g,tr("hat.peace"),69,48,111);
        var left=java.util.List.of(tr("hat.recipe",BrewStats.price(Kettle.HAT_STATS)),tr("ritual"),
            tr("hat.charm",BrewStats.price(Kettle.CHARM_STATS),Hat.DURABILITY,Hat.INFUSED),tr("hat.repair"),tr("hat.mend"));
        float small=1;
        while(small>.7f && 80+leftLines(left,small)*small>197) small-=.05f;
        g.pose().pushPose();
        g.pose().translate(28,80,0);
        g.pose().scale(small,small,1);
        int y=0;
        for(int i=0;i<left.size();i++) {
            if(i%2==1) { g.drawString(font,left.get(i),0,y+2,GREEN,false); y+=12; }
            else y=paragraph(g,left.get(i),0,y,(int)(155/small));
        }
        g.pose().popPose();
        for(var k:KINDS) {
            int x=211+k.ordinal()*15;
            if(k==hat || over(x,42,15,16)) g.fill(x,42,x+15,58,k==hat?0x70b87b21:0x38b87b21);
            icon(g,Hat.infuse(new ItemStack(HAT.get()),k),x,43,14);
            if(over(x,42,15,16)) hover=k.cap().getName();
        }
        center(g,hat.cap().getName(),287,62,RED);
        // Shrink a long description instead of letting it run into the page turner.
        float fit=1;
        while(fit>.7f && (74+hatLines(fit)*fit>196 || font.width(Hat.heading(hat,1))*fit>155)) fit-=.05f;
        g.pose().pushPose();
        g.pose().translate(211,74,0);
        g.pose().scale(fit,fit,1);
        y=0;
        for(int i=0;i<3;i++) {
            g.drawString(font,Hat.heading(hat,i),0,y,GREEN,false);
            y+=10;
            for(var perk:Hat.perks(hat,i,INK&0xffffff,0x2f7d32)) y=perk(g,perk,y,(int)(155/fit));
            y+=2;
        }
        g.pose().popPose();
    }
    private int leftLines(java.util.List<? extends Component> left,float fit) {
        int y=0;
        for(int i=0;i<left.size();i++) y+=i%2==1?12:10*font.split(left.get(i),(int)(155/fit)).size();
        return y;
    }
    private int hatLines(float fit) {
        int y=0;
        for(int i=0;i<3;i++) {
            y+=12;
            for(var perk:Hat.perks(hat,i,0,0)) y+=10*font.split(perk,(int)(155/fit)-2*INDENT).size();
        }
        return y;
    }
    private static final int INDENT=5;
    /** A wrapped line goes deeper, so it is clear where the next bonus starts. */
    private int perk(GuiGraphics g,Component perk,int y,int width) {
        int x=INDENT;
        for(var line:font.split(perk,width-2*INDENT)) {
            g.drawString(font,line,x,y,INK,false);
            x=2*INDENT;
            y+=10;
        }
        return y;
    }
    private void method(GuiGraphics g) {
        title(g,tr("method"),104);
        title(g,tr("last"),287);
        int row=paragraph(g,tr("setup"),28,45,153);
        row=paragraph(g,tr("order"),28,row+7,153);
        row=paragraph(g,tr("brewing"),28,row+4,153);
        icon(g,BELT.get(),28,row+6,16);
        g.drawString(font,BELT.get().getDescription(),48,row+10,GREEN,false);
        paragraph(g,tr("beltRecipe",BrewStats.price(30)),28,row+25,153);
        icon(g,POT.get(),219,51,30);
        center(g,Component.literal("→"),266,62,GOLD);
        icon(g,Items.GLASS_BOTTLE,283,54,23);
        center(g,Component.literal("→"),318,62,GOLD);
        icon(g,Kind.HICCUP.brew(),331,51,28);
        row=paragraph(g,tr("collect"),211,90,153);
        paragraph(g,tr("fieldCheck"),211,row+10,153);
    }
    /** How far beside its words a link still reacts. It must never reach the page turners. */
    private static final int LINK=4;
    private boolean linked(String key,int x,int y) {
        int half=font.width(tr(key))/2;
        return over(x-half-LINK,y-4,2*(half+LINK),17);
    }
    private void link(GuiGraphics g,Component text,int x,int y) {
        int half=font.width(text)/2;
        boolean active=over(x-half-LINK,y-4,2*(half+LINK),17);
        g.fill(x-half,y+10,x+half,y+11,active?0xff963a28:0xffb79357);
        center(g,text,x,y,active?RED:GREEN);
    }
    private static final int LEFT=22, RIGHT=334, TURNER=198;
    private void navigation(GuiGraphics g) {
        if (page!=INDEX) {
            for (int x:new int[]{LEFT,RIGHT}) {
                int u=x==LEFT?0:36, v=over(x,TURNER,36,24)?24:0;
                g.blit(id("textures/gui/arrows.png"),x,TURNER,u,v,36,24,72,48);
            }
        }
        link(g,tr(page==METHOD?"back":"method"),page==INDEX?104:111,208);
        if (page==INDEX) center(g,tr("title"),287,208,INK);
        else link(g,tr("index"),280,208);
        if (page>=0 && page<METHOD) {
            center(g,Component.literal(Integer.toString(page*2+1)),171,208,GOLD);
            center(g,Component.literal(Integer.toString(page*2+2)),220,208,GOLD);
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
        else if (page==INDEX) go(direction>0?0:METHOD-1);
        else go(page+direction>=METHOD?INDEX:page+direction);
    }
    @Override public boolean mouseClicked(double x,double y,int button) {
        mx=local(x,width,W);
        my=local(y,height,H);
        if(view!=null) { if(button==1) onClose(); else view.pin(mx,my); return true; }
        if (button==1) go(page==METHOD?back:INDEX);
        else if (button!=0) return false;
        else if (page!=INDEX && over(LEFT,TURNER,36,24)) turn(-1);
        else if (page!=INDEX && over(RIGHT,TURNER,36,24)) turn(1);
        else if (linked(page==METHOD?"back":"method",page==INDEX?104:111,208)) go(page==METHOD?back:METHOD);
        else if (page!=INDEX && linked("index",280,208)) go(INDEX);
        else if (page==INDEX && over(26,42,157,160)) go((my-42)/16);
        else if (page==INDEX && over(208,42,157,13)) go(FIELD);
        else if (page==INDEX && over(208,55,157,120)) go(RECIPES+(my-55)/24);
        else if (page==INDEX && over(208,175,157,12)) go(RITUAL);
        else if (page==INDEX && over(208,187,157,13)) go(HATS);
        else if (page==HATS && over(211,42,150,16)) hat=KINDS[(mx-211)/15];
        else if (page>=0 && page<KINDS.length && over(69,60,70,70)) {
            if (++specimenClicks==10) {
                specimenClicks=0;
                runner.start();
            }
        }
        else if (page>=0 && page<10 && over(207,182,160,18)) go(RECIPES+page/2);
        else if (page>=RECIPES && page<RITUAL && (over(28,158,24,24)||over(211,158,24,24)))
            go((page-RECIPES)*2+(mx>196?1:0));
        else return false;
        return true;
    }
    @Override public boolean mouseScrolled(double x,double y,double vertical) {
        if(view!=null) { view.scroll(vertical); return true; }
        if (vertical!=0) turn(vertical<0?1:-1);
        return true;
    }
    @Override public boolean keyPressed(int key,int scan,int mods) {
        if(view!=null) return super.keyPressed(key,scan,mods);
        if (key==263 || key==262) { turn(key==263?-1:1); return true; }
        if (key==268 || key==259) { go(page==METHOD?back:INDEX); return true; }
        return super.keyPressed(key,scan,mods);
    }
}

