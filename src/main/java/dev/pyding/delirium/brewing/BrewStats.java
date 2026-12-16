package dev.pyding.delirium.brewing;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.pyding.delirium.MagicDelirium;
import net.minecraft.world.item.ItemStack;

public record BrewStats(int power,int radius,int duration) {
    static final BrewStats BASE=new BrewStats(1,1,1);
    public static final Codec<BrewStats> CODEC=RecordCodecBuilder.create(b->b.group(
        Codec.INT.optionalFieldOf("power",1).forGetter(BrewStats::power),
        Codec.INT.optionalFieldOf("radius",1).forGetter(BrewStats::radius),
        Codec.INT.optionalFieldOf("duration",1).forGetter(BrewStats::duration)
    ).apply(b,BrewStats::new));

    public static BrewStats of(ItemStack stack) { return stack.getOrDefault(MagicDelirium.STATS.get(),BASE); }
    static double factor(int stat) { return Math.max(0,(9d+stat)/10); }
    float strength(float base) { return (float)(base*factor(power)); }
    double range(double base) { return base*factor(radius); }
    int ticks(int base) { return Math.toIntExact(Math.min(Integer.MAX_VALUE,Math.round(base*factor(duration)))); }
}
