package dev.pyding.delirium.client.screen;

import dev.pyding.delirium.brewing.MushroomField;
import dev.pyding.delirium.mushroom.Kind;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import static dev.pyding.delirium.MagicDelirium.*;
import static dev.pyding.delirium.brewing.MushroomField.*;
import static dev.pyding.delirium.client.screen.FieldBook.*;

public final class FieldView {
    private static final int[] COLORS={0x9c3729,0x216842,0x335b9a};
    private static final String[] SHORT={"power","range","time"};
    private static final String[][] SKY={
        {"...#...",".#...#.","..###..","#.###.#","..###..",".#...#.","...#..."},
        {"..###..",".#####.","#######",".......",".#..#..","#..#..#",".....#."},
        {"..####.","..###..",".###...",".#####.","...##..","..##...","..#...."},
        {"...#...",".#.#.#.","..###..","#######","..###..",".#.#.#.","...#..."}};
    private static void sky(FieldBook book,GuiGraphics g,int x,int y,int w) {
        int color=switch(w){case 0->0xffc27919;case 1->0xff3173ac;case 2->0xff834784;default->0xff278c99;};
        for(int j=0;j<7;j++) for(int i=0;i<7;i++) if(SKY[w][j].charAt(i)=='#')
            g.fill(x+i,y+j,x+i+1,y+j+1,color);
        if(book.over(x-1,y-1,9,9)) book.hover=tr("field."+w+".sky");
    }
    // Only the three markers use our bitmap font. Keep translations in the player's font.
    public static Component marks(Component text) {
        var value=text.getString();
        if(value.indexOf('\ue801')<0 && value.indexOf('\ue802')<0 && value.indexOf('\ue803')<0) return text;
        var result=Component.empty();
        int start=0;
        for(int i=0;i<value.length();i++) {
            char c=value.charAt(i);
            if(c<'\ue801' || c>'\ue803') continue;
            result.append(value.substring(start,i));
            result.append(Component.literal(String.valueOf(c)).withStyle(style->style.withFont(id("stats")).withColor(0xffffff)));
            start=i+1;
        }
        return result.append(value.substring(start));
    }
    private static void line(GuiGraphics g,Component text,int x,int y,int width,int color) {
        text=marks(text);
        var font=Minecraft.getInstance().font;
        float scale=Math.min(1,width/(float)Math.max(1,font.width(text)));
        g.pose().pushPose();
        g.pose().translate(x,y,0);
        g.pose().scale(scale,1,1);
        g.drawString(font,text,0,0,color,false);
        g.pose().popPose();
    }
    private static String signed(int n) { return n>0?"+"+n:""+n; }
    private static Component stat(int i,int n) { return Component.literal(signed(n)).append(tr("field."+SHORT[i])); }
    private static void stats(GuiGraphics g,int x,int y,int width,int... values) {
        for(int i=0;i<3;i++) line(g,stat(i,values[i]),x+i*width,y,width-1,COLORS[i]);
    }
    static void guide(FieldBook b,GuiGraphics g,int page,int x) {
        b.title(g,tr(page==0?"field":"field."+page),x+76);
        if(page==0) {
            int y=b.paragraph(g,tr("field.intro"),x,44,154);
            line(g,tr("field.legend"),x,y+4,154,GREEN);
            for(int i=0;i<9;i++) {
                int a=x+i%3*15,r=y+16+i/3*15;
                g.fill(a,r,a+14,r+14,(i%2==1)?0x6766a75f:0x23896031);
                if(i==4 || i%2==1) b.icon(g,(i==4?Kind.ZOMBIUM:Kind.SNOT).cap(),a,r,14);
            }
            b.paragraph(g,tr("field.side"),x+50,y+17,104);
            b.paragraph(g,tr("field.sky"),x,y+64,154);
            line(g,tr("field.open"),x,190,154,RED);
            return;
        }
        for(int i=0;i<2;i++) {
            Kind k=Kind.values()[2*(page-1)+i];
            int y=43+i*70;
            b.icon(g,k.cap(),x,y,18);
            if(b.over(x,y,80,18)) { b.example=k; b.hover=null; }
            line(g,k.cap().getName(),x+20,y+5,61,RED);
            stats(g,x+83,y+5,24,k.baseStats());
            for(int w=0;w<4;w++) {
                int row=y+20+w*11;
                sky(b,g,x+3,row,w);
                line(g,tr("field."+k.id()+"."+w),x+15,row,139,INK);
            }
            g.fill(x,y+65,x+153,y+66,0x50b7823b);
        }
        line(g,tr("field.note"+page),x,186,154,GREEN);
    }

    static void example(FieldBook b,GuiGraphics g,Kind k,int x) {
        // Draw the example on the opposite page, leaving the weather rules visible.
        String[] rows=switch(k) {
            case ZOMBIUM -> new String[]{" 4 ","501"," 9 "};
            case SNOT -> new String[]{"11","11"};
            case FUSE -> new String[]{"521"};
            case CHILL -> new String[]{"232"};
            case PUFF -> new String[]{"  |  ","--4--","  |  "};
            case PRICKLE,HICCUP -> new String[]{"2-6-5"};
            case DOZE -> new String[]{"721"};
            case MINT -> new String[]{" 4 ","484"," 4 "};
            case WICK -> new String[]{" 1 ","191"," 1 "};
        };
        g.pose().pushPose();
        g.pose().translate(0,0,250);
        g.fill(x-5,43,x+158,198,0xff9b643a);
        g.fill(x-4,44,x+157,197,0xfffff2cd);
        b.center(g,k.cap().getName(),x+76,51,RED);
        for(int i=0;i<rows.length;i++) for(int j=0;j<rows[i].length();j++) {
            char v=rows[i].charAt(j);
            int a=x+76-rows[i].length()*22/2+j*22,y=97-rows.length*11+i*22;
            g.fill(a,y,a+21,y+21,v-'0'==k.ordinal()?0x74d59a42:0x22774b27);
            if(v=='-') g.fill(a,y+10,a+21,y+12,0xff679b68);
            if(v=='|') g.fill(a+10,y,a+12,y+21,0xff679b68);
            if(Character.isDigit(v)) b.icon(g,Kind.values()[v-'0'].cap(),a+1,y+1,19);
        }
        b.paragraph(g,tr("field.example."+k.id()),x+2,134,150);
        g.pose().popPose();
    }

    private final BlockPos origin;
    private MushroomField field;
    private int pinned=-1,first,ticks;
    FieldView(BlockPos pos) {
        origin=pos.immutable();
        field=scan(Minecraft.getInstance().level,origin);
    }
    void tick(FieldBook b) {
        var mc=Minecraft.getInstance();
        if(mc.level==null || mc.player==null || !mc.level.getBlockState(origin).is(POT.get())
                || mc.player.distanceToSqr(origin.getCenter())>81) { b.onClose(); return; }
        if(++ticks%4==0) field=scan(mc.level,origin);
    }
    private int cell() { return 154/field.size+(field.size>11?1:0); }
    private int source=-1;
    /** With a greedy hat: first click the number to take from, then the one to add to. */
    private boolean decant(int x,int y) {
        if(field.hat!=Kind.MINT || y<43 || y>71) return false;
        for(int i=0;i<3;i++) {
            if(Math.abs(x-281-i*34)>16) continue;
            if(source<0) source=i;
            else {
                if(source!=i) dev.pyding.delirium.network.Packets.CHANNEL.sendToServer(new dev.pyding.delirium.network.Decant(origin,source,i));
                source=-1;
            }
            return true;
        }
        return false;
    }
    private int slot(int x,int y) {
        if(x<27 || y<44 || x>=181 || y>=198) return -1;
        int cell=cell(),a=(x-27)/cell,b=(y-44)/cell;
        return a>=field.size || b>=field.size?-1:a+b*field.size;
    }
    void pin(int x,int y) {
        if(decant(x,y)) return;
        int key=slot(x,y);
        pinned=pinned==key?-1:key;
        first=0;
    }
    void scroll(double amount) { first=Math.max(0,first-(int)Math.signum(amount)); }
    void draw(FieldBook b,GuiGraphics g,int mx,int my) {
        b.title(g,tr("field"),104);
        b.title(g,tr("field.total"),287);
        Cell selected=field.cells.getOrDefault(pinned,field.cells.get(slot(mx,my)));
        Set<Cell> related=new HashSet<>();
        if(selected!=null) {
            related.addAll(selected.bridged);
            for(var change:selected.changes) {
                related.add(change.from()); related.add(change.to());
            }
        }
        int size=field.size,cell=cell();
        if(field.hat!=Kind.MINT) source=-1;
        for(int i=0;i<size*size;i++) {
            int x=27+i%size*cell,y=44+i/size*cell;
            var c=field.cells.get(i);
            int color=c!=null && c==selected?0xffdf9864:c!=null && related.contains(c)?0xffefca71:
                c!=null && selected!=null && (selected.near.containsKey(c) || c.near.containsKey(selected))?0xffb9d391:
                (i%2==0?0x26855c37:0x14855c37);
            g.fill(x,y,x+cell-1,y+cell-1,color);
            if(i==field.key(0,0)) b.icon(g,POT.get(),x,y,cell-1);
            if(c!=null) {
                b.icon(g,c.kind.cap(),x,y,cell-1);
                if(c.asleep) g.drawString(Minecraft.getInstance().font,"z",x+8,y-2,0xff324d8c,false);
            }
        }
        b.center(g,tr("field.top"),104,209,INK);
        b.center(g,tr("field.pin"),287,209,GREEN);
        var s=field.stats();
        int[] values={s.power(),s.radius(),s.duration()};
        for(int i=0;i<3;i++) {
            int x=281+i*34;
            if(field.hat==Kind.MINT) g.fill(x-16,43,x+16,71,i==source?0x90d59a42:b.over(x-16,43,32,28)?0x50d59a42:0x28b87b21);
            b.center(g,tr("field.legend"+i),x,46,COLORS[i]);
            b.center(g,Component.literal(""+values[i]),x,60,COLORS[i]);
        }
        line(g,tr("field.final"),211,60,51,RED);
        g.fill(211,75,365,76,0x70b7823b);
        if(selected==null) {
            first=0;
            int y=b.paragraph(g,tr(field.cells.isEmpty()?"field.empty":"field.hover"),211,84,153);
            line(g,tr("field.legend"),211,y+9,153,GREEN);
            if(field.hat!=null) {
                line(g,tr("hat.field",field.hat.cap().getName()),211,180,154,RED);
                line(g,field.hat==Kind.MINT?tr("hat.decant"):tr("hat.kettle."+field.hat.id()),211,191,154,GREEN);
            }
            for(int w=0;w<4;w++) {
                int x=211+w%2*77,row=y+27+w/2*15;
                sky(b,g,x,row,w);
                line(g,tr("field."+w+".sky"),x+12,row,62,INK);
            }
            return;
        }
        var c=selected;
        b.icon(g,c.kind.cap(),211,78,16);
        line(g,c.kind.cap().getName(),230,82,72,RED);
        int w=c.weather.ordinal();
        sky(b,g,307,82,w);
        line(g,tr("field."+w+".sky"),318,82,46,GREEN);
        line(g,tr("field.base"),211,97,39,INK);
        stats(g,253,97,37,c.kind.baseStats());
        line(g,tr("field.result"),211,108,39,GREEN);
        stats(g,253,108,37,c.values());
        line(g,tr(c.asleep?"field.sleep":"field."+c.kind.id()+"."+w),211,121,154,RED);
        var rows=new ArrayList<Component>();
        if(!c.asleep && c.kind==Kind.PUFF) rows.add(tr("field.axes",c.axes));
        if(!c.asleep && c.kind==Kind.HICCUP) {
            var ends=c.bridged.iterator();
            while(ends.hasNext()) rows.add(ends.next().kind.cap().getName().copy().append(" ↔ ").append(ends.next().kind.cap().getName()));
        }
        var groups=new LinkedHashMap<Cell,int[]>();
        for(var a:c.changes) {
            var other=a.to()==c?a.from():a.to();
            var v=groups.computeIfAbsent(other,n->new int[6]);
            v[a.stat()+(a.to()==c?0:3)]+=a.amount();
        }
        var counts=new LinkedHashMap<String,Integer>();
        groups.forEach((n,v)->{
            for(int i=0;i<=3;i+=3) {
                if(v[i]==0 && v[i+1]==0 && v[i+2]==0) continue;
                var row=Component.empty().append(tr(n==c?"field.self":i==0?"field.from":"field.to"));
                if(n!=c) row.append(" ").append(n.kind.cap().getName());
                for(int j=0;j<3;j++) if(v[i+j]!=0) row.append(" ").append(stat(j,v[i+j]));
                counts.merge(row.getString(),1,Integer::sum);
            }
        });
        counts.forEach((row,n)->rows.add(Component.literal(n>1?n+"×  "+row:row)));
        if(rows.isEmpty()) rows.add(tr("field.none"));
        first=net.minecraft.util.Mth.clamp(first,0,Math.max(0,rows.size()-5));
        for(int i=0;i<5 && first+i<rows.size();i++) line(g,rows.get(first+i),211,134+i*11,154,INK);
        if(rows.size()>5) line(g,tr("field.scroll",first+5,rows.size()),211,191,154,GREEN);
    }
}

