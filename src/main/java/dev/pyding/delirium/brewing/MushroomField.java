package dev.pyding.delirium.brewing;

import dev.pyding.delirium.item.Hat;
import dev.pyding.delirium.mushroom.Cap;
import dev.pyding.delirium.mushroom.Kind;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

import static dev.pyding.delirium.brewing.MushroomField.Weather.*;
import static dev.pyding.delirium.mushroom.Kind.*;

// A fresh snapshot at bottling and while inspecting. Never tick idle cauldrons.
public final class MushroomField {
    public static final int R=5;
    /** A windy hat makes the kettle see one more ring. */
    public final int radius,size;
    MushroomField(int radius) { this.radius=radius; size=2*radius+1; }
    MushroomField() { this(R); }
    public static int radius(Level level,BlockPos center) { return Hat.brewer(level,center)==PUFF?R+1:R; }
    public enum Weather { CLEAR, RAIN, STORM, SNOW }
    private static final Weather[] SKIES=Weather.values();
    static final int P=0,RANGE=1,TIME=2;
    private static final int[][] AXES={{1,0},{0,1},{1,1},{1,-1}};
    public final Map<Integer,Cell> cells=new LinkedHashMap<>();
    /** Infusion of the closest mushroom hat. */
    public Kind hat;
    /** What a greedy hat has poured from one number into another. */
    private int[] decanted=new int[3];
    public int key(int x,int z) { return (z+radius)*size+x+radius; }
    boolean inside(int x,int z) { return Math.abs(x)<=radius && Math.abs(z)<=radius; }
    Cell at(int x,int z) { return inside(x,z)?cells.get(key(x,z)):null; }

    public record Change(Cell from,Cell to,int stat,int amount) {}
    public static final class Cell {
        public final Kind kind;
        public final Weather weather;
        final int x,z;
        private final int[] value,available;
        public int[] values() { return value.clone(); }
        public final Map<Cell,Integer> near=new LinkedHashMap<>();
        public final Set<Cell> bridged=new LinkedHashSet<>();
        public final List<Change> changes=new ArrayList<>();
        public boolean asleep;
        public int axes;
        Cell(Kind k,Weather w,int x,int z) {
            kind=k; weather=w; this.x=x; this.z=z;
            value=k.baseStats();
            available=k.baseStats();
        }
        void add(Cell to,int stat,int amount) {
            if (amount==0) return;
            to.value[stat]+=amount;
            var c=new Change(this,to,stat,amount);
            changes.add(c);
            if (to!=this) to.changes.add(c);
        }
    }
    void plant(Kind kind,Weather weather,int x,int z) {
        cells.put(key(x,z),new Cell(kind,weather,x,z));
    }
    public static MushroomField scan(Level level,BlockPos center) {
        var hat=Hat.brewer(level,center);
        var field=scan(level,center,hat,null);
        // The hopping hat always brews in whichever weather suits this field best.
        if (hat==HICCUP) for (var sky:SKIES) {
            var other=scan(level,center,hat,sky);
            if (other.total()>field.total()) field=other;
        }
        if (hat==MINT && level.getBlockEntity(center) instanceof Stitching pot) field.decanted=pot.decanted.clone();
        return field;
    }
    private static MushroomField scan(Level level,BlockPos center,Kind hat,Weather forced) {
        var field=new MushroomField(hat==PUFF?R+1:R);
        field.hat=hat;
        int r=field.radius;
        for(int z=-r;z<=r;z++) for(int x=-r;x<=r;x++) {
            var pos=center.offset(x,0,z);
            var state=level.getBlockState(pos);
            if (state.getBlock() instanceof Cap cap) {
                int sky=state.getValue(Cap.SKY);
                field.plant(cap.kind,sky!=0?SKIES[sky]:forced!=null?forced:weather(level,pos),x,z);
            }
        }
        field.resolve();
        return field;
    }
    private int total() { var s=stats(); return s.power()+s.radius()+s.duration(); }
    private static Weather weather(Level level,BlockPos pos) {
        if (!level.isRaining() || level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,
                pos.getX(),pos.getZ())>pos.getY()+1) return CLEAR;
        return switch(level.getBiome(pos).value().getPrecipitationAt(pos)) {
            case SNOW -> SNOW;
            case RAIN -> level.isThundering()?STORM:RAIN;
            default -> CLEAR;
        };
    }
    public BrewStats stats() {
        int[] sum={1,1,1};
        for(var c:cells.values()) for(int i=0;i<3;i++) sum[i]+=c.value[i];
        if(hat==MINT) {
            // Never pour more than a number really has.
            int have=0,want=0;
            int[] taken=new int[3];
            for(int i=0;i<3;i++) if(decanted[i]<0) have+=taken[i]=Math.min(-decanted[i],Math.max(0,sum[i]-1));
            for(int i=0;i<3;i++) sum[i]-=taken[i];
            for(int i=0;i<3;i++) if(decanted[i]>0) {
                want=Math.min(have,decanted[i]);
                sum[i]+=want;
                have-=want;
            }
            for(int i=0;i<3 && have>0;i++) if(decanted[i]<0) {
                want=Math.min(have,taken[i]);
                sum[i]+=want;
                have-=want;
            }
        }
        return new BrewStats(sum[0],sum[1],sum[2]);
    }

    private void neighbors(Cell c) {
        boolean diagonal=switch(c.kind) {
            case ZOMBIUM -> c.weather==STORM;
            case SNOT,CHILL -> c.weather==RAIN;
            default -> false;
        };
        boolean far=c.weather==STORM && (c.kind==FUSE || c.kind==CHILL);
        for(int i=0;i<(diagonal?4:2);i++) for(int sign:new int[]{-1,1})
            for(int d=1;d<=(far?2:1);d++) {
                var n=at(c.x+sign*d*AXES[i][0],c.z+sign*d*AXES[i][1]);
                if (n!=null) c.near.put(n,1);
            }
    }
    private Cell closest(Cell c,int[] axis,int sign) {
        int x=c.x,z=c.z;
        while(inside(x+=axis[0]*sign,z+=axis[1]*sign)) {
            var other=at(x,z);
            if(other!=null) return other;
        }
        return null;
    }
    private void bridge(Cell c) {
        for(int i=c.weather==RAIN?2:0;i<(c.weather==RAIN || c.weather==STORM?4:2);i++) {
            Cell a=closest(c,AXES[i],1), b=closest(c,AXES[i],-1);
            if(a==null || b==null) continue;
            if(c.weather==SNOW && (a.x+b.x!=2*c.x || a.z+b.z!=2*c.z)) continue;
            int weight=c.weather==SNOW?2:1;
            a.near.merge(b,weight,Math::max);
            b.near.merge(a,weight,Math::max);
            c.bridged.add(a);
            c.bridged.add(b);
        }
    }
    private int freeAxes(Cell c) {
        int count=0;
        for(int i=c.weather==RAIN?2:0;i<(c.weather==RAIN?4:2);i++) {
            int obstacles=0;
            for(int sign:new int[]{-1,1}) {
                int x=c.x,z=c.z;
                while(inside(x+=sign*AXES[i][0],z+=sign*AXES[i][1]))
                    if ((x==0 && z==0) || at(x,z)!=null) obstacles++;
            }
            if(obstacles<=(c.weather==STORM?1:0)) count++;
        }
        return count;
    }
    // For non-stacking auras keep the strongest applicable source per target.
    private record Bonus(Cell source,int amount) {}
    private static void best(Map<Cell,Bonus> map,Cell target,Cell source,int amount) {
        if(amount>0 && (!map.containsKey(target) || map.get(target).amount<amount))
            map.put(target,new Bonus(source,amount));
    }
    void resolve() {
        cells.values().forEach(this::neighbors);
        // Physical sleep precedes portals. Rebuild if a portal puts another portal to sleep.
        for(var c:cells.values()) if(c.kind==DOZE && c.weather!=STORM)
            for(var n:c.near.keySet()) if(n.kind!=DOZE) n.asleep=true;
        boolean changed;
        do {
            changed=false;
            for(var c:cells.values()) if(c.kind==HICCUP && !c.asleep) bridge(c);
            for(var c:cells.values()) if(c.kind==DOZE && c.weather!=STORM)
                for(var n:c.near.keySet()) if(n.kind==HICCUP && !n.asleep) { n.asleep=true; changed=true; }
            if(changed) for(var c:cells.values()) { c.near.clear(); c.bridged.clear(); neighbors(c); }
        } while(changed);

        Map<Cell,Bonus> sleep=new LinkedHashMap<>(), fire=new LinkedHashMap<>(),
            power=new LinkedHashMap<>(), range=new LinkedHashMap<>(), loss=new LinkedHashMap<>();
        List<Map<Cell,Bonus>> shield=List.of(new LinkedHashMap<>(),new LinkedHashMap<>(),new LinkedHashMap<>());
        for(var c:cells.values()) if(c.kind==DOZE) c.near.forEach((n,w)->{
            if(c.weather==STORM) c.add(n,P,w);
            else if(n.kind!=DOZE) {
                n.asleep=true;
                best(sleep,n,c,(c.weather==RAIN?3:2)*w);
                if(c.weather==SNOW) protect(shield,c,n,1,false);
            }
        });
        sleep.forEach((n,b)->b.source.add(n,TIME,b.amount));
        for(var c:cells.values()) if(!c.asleep) {
            var weather=c.weather;
            switch(c.kind) {
                case ZOMBIUM -> {
                    var kinds=new EnumMap<Kind,Bonus>(Kind.class);
                    for(var n:c.near.keySet()) {
                        int w=c.near.get(n);
                        var old=kinds.get(n.kind);
                        if(weather==SNOW && old!=null) c.add(c,P,w);
                        if(old==null || old.amount<w) kinds.put(n.kind,new Bonus(n,w));
                    }
                    if(weather!=SNOW) for(var b:kinds.values()) c.add(c,weather==RAIN?TIME:P,b.amount);
                }
                case PRICKLE -> {
                    int occupied=0;
                    for(int i=0;i<2;i++) for(int sign:new int[]{-1,1}) {
                        int x=c.x+sign*AXES[i][0],z=c.z+sign*AXES[i][1];
                        if((x==0 && z==0) || at(x,z)!=null) occupied++;
                    }
                    c.add(c,P,weather==SNOW?occupied:occupied!=0?0:weather==STORM?5:weather==RAIN?1:3);
                }
                case PUFF -> {
                    c.axes=freeAxes(c);
                    c.add(c,weather==SNOW?TIME:RANGE,6*c.axes);
                }
                case SNOT -> c.near.forEach((n,w)->{
                    if(n.kind!=SNOT) return;
                    c.add(c,weather==SNOW?P:TIME,2*w);
                    if(weather==STORM) c.add(c,P,w);
                });
                case FUSE -> c.near.forEach((n,w)->{
                    if(weather==SNOW) c.add(n,P,w);
                    else if(weather==RAIN) best(range,n,c,n.kind.baseStat(RANGE)*w);
                    else {
                        best(power,n,c,n.kind.baseStat(P)*w);
                        best(loss,n,c,n.kind.baseStat(TIME));
                    }
                });
                case CHILL -> c.near.forEach((n,w)->protect(shield,c,n,weather==SNOW?1+w:1,weather==STORM));
                case WICK -> c.near.forEach((n,w)->best(fire,n,c,w));
                default -> {}
            }
        }
        power.forEach((n,b)->b.source.add(n,P,b.amount));
        range.forEach((n,b)->b.source.add(n,RANGE,b.amount));
        loss.forEach((n,b)->{ b.source.add(n,TIME,-b.amount); n.available[TIME]=0; });
        for(int i=0;i<3;i++) for(var e:shield.get(i).entrySet())
            e.getValue().source.add(e.getKey(),i,e.getValue().amount);
        fire.forEach((n,b)->{
            var c=b.source;
            int w=b.amount;
            switch(c.weather) {
                case CLEAR -> { c.add(n,P,2*w); c.add(n,TIME,-1); }
                case RAIN -> c.add(n,RANGE,2*w);
                case STORM -> { c.add(n,P,3*w); c.add(n,TIME,-2); }
                case SNOW -> { c.add(n,P,w); c.add(n,TIME,w); }
            }
        });
        for(var c:cells.values()) if(c.kind==MINT && !c.asleep) {
            int take=switch(c.weather){case CLEAR->RANGE;case STORM->TIME;default->P;};
            int give=switch(c.weather){case RAIN->TIME;case SNOW->RANGE;default->P;};
            c.near.forEach((n,w)->{
                if(n.available[take]<=0) return;
                n.available[take]--;
                c.add(n,take,-1);
                c.add(c,give,2*w);
            });
        }
    }
    private static void protect(List<Map<Cell,Bonus>> shield,Cell c,Cell n,int factor,boolean onlyPower) {
        for(int i=0;i<(onlyPower?1:3);i++) best(shield.get(i),n,c,-n.kind.baseStat(i)*factor);
    }
}

