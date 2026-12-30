package dev.pyding.delirium.brewing;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.pyding.delirium.MagicDelirium;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.item.ItemStack;

public record BrewStats(int power,int radius,int duration) {
    private static final String TAG="BrewStats";
    static final BrewStats BASE=new BrewStats(1,1,1);
    public static final Codec<BrewStats> CODEC=RecordCodecBuilder.create(b->b.group(
        Codec.INT.optionalFieldOf("power",1).forGetter(BrewStats::power),
        Codec.INT.optionalFieldOf("radius",1).forGetter(BrewStats::radius),
        Codec.INT.optionalFieldOf("duration",1).forGetter(BrewStats::duration)
    ).apply(b,BrewStats::new));

    /** Three numbers with the icons of the stats. The icons carry their font along, so they show in the action bar too. */
    public static net.minecraft.network.chat.Component price(int power,int radius,int duration) {
        var result=net.minecraft.network.chat.Component.empty();
        int[] stats={power,radius,duration};
        for (int i=0;i<3;i++) result.append((i==0?"":" ")+stats[i]).append(net.minecraft.network.chat.Component
            .literal(String.valueOf((char)('\ue801'+i))).withStyle(s -> s.withFont(MagicDelirium.id("stats")).withColor(0xffffff)));
        return result;
    }
    public static net.minecraft.network.chat.Component price(int each) { return price(each,each,each); }

    public static BrewStats of(ItemStack stack) {
        if (!stack.hasTag()) return BASE;
        return CODEC.parse(NbtOps.INSTANCE,stack.getTag().getCompound(TAG)).result().orElse(BASE);
    }
    public void save(ItemStack stack) {
        stack.getOrCreateTag().put(TAG,CODEC.encodeStart(NbtOps.INSTANCE,this).result().orElseThrow());
    }
    /** Raises every number which helps the potion. Penalties stay as they are. */
    BrewStats raise(double times) {
        return new BrewStats(up(power,times),up(radius,times),up(duration,times));
    }
    private static int up(int stat,double times) { return stat<=0?stat:(int)Math.min(Integer.MAX_VALUE,Math.ceil(stat*times-1e-6)); }
    /** A good field gives hundreds of points, so one point adds only 2%. A missing one still costs 10%. */
    static double factor(int stat) { return stat<1?Math.max(0,(9d+stat)/10):1+(stat-1)*.02; }
    float strength(float base) { return (float)(base*Math.min(5,factor(power))); }
    double range(double base) { return base*Math.min(5,factor(radius)); }
    int ticks(int base) { return ticks(base,10*base); }
    int ticks(int base,int most) { return (int)Math.min(most,Math.round(base*factor(duration))); }
    /** One more point for every few points of power. */
    int bonus(int base,int step) { return Math.max(0,base+Math.floorDiv(power,step)); }
    // What the power of each potion comes to. The tooltip shows the same numbers.
    int boom() { return bonus(10,5); }
    int burn() { return bonus(4,10); }
    /** Percent of healing taken away. */
    int wither() { return net.minecraft.util.Mth.clamp(25+power,0,100); }
    /** Share of a hit sent back: half, and 3% more for every 4 points of power. */
    double reflection() { return net.minecraft.util.Mth.clamp(power<1?(4d+power)/10:.5+(power-1)*.0075,0,2.5); }
    /** Share of a hit taken away: 40%, and 1% more for every 3 points of power. */
    double shield() { return power<1?.4*factor(power):Math.min(.95,.4+(power-1)/300d); }
    /** Nuggets for one mob, up to a whole block of gold. */
    int gold() { return Math.min(81,bonus(1,5)); }
    int jumps() { return Math.min(10,bonus(1,25)); }
    /** How much speed the slime leaves. */
    double drag() { return Math.pow(.18,strength(1)); }

    /** A potion which is never used up works with modest numbers. */
    public static final int ENDLESS=50;
    public BrewStats endless() { return new BrewStats(Math.min(power,ENDLESS),Math.min(radius,ENDLESS),Math.min(duration,ENDLESS)); }
}
