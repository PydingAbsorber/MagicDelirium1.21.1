package dev.pyding.delirium;

import java.util.Locale;
import net.minecraft.world.item.*;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import static net.minecraft.world.level.biome.Biomes.*;

enum Kind {
    ZOMBIUM(DARK_FOREST, .7f, .8f, Items.FERMENTED_SPIDER_EYE, 3, 7, 1, 6, 4, 9),
    SNOT(SWAMP, .8f, .9f, Items.SLIME_BALL, 4, 5),
    FUSE(DRIPSTONE_CAVES, .8f, .4f, Items.GUNPOWDER, 9, 3, 0, 5),
    CHILL(SNOWY_PLAINS, 0, .5f, Items.SNOWBALL, 1, 9),
    PUFF(WINDSWEPT_HILLS, .2f, .3f, Items.FEATHER, 6, 8),
    PRICKLE(JUNGLE, .95f, .9f, Items.AMETHYST_SHARD, 8, 3, 7, 0),
    HICCUP(WARPED_FOREST, 2, 0, Items.ENDER_PEARL, 4, 0, 3, 9, 1, 7),
    DOZE(FLOWER_FOREST, .7f, .8f, Items.HONEYCOMB, 0, 4, 5, 1),
    MINT(BADLANDS, 2, 0, Items.GOLD_NUGGET, 5, 6, 2, 4),
    WICK(CRIMSON_FOREST, 2, 0, Items.BLAZE_POWDER, 2, 1, 8, 6, 3, 0);

    final ResourceKey<Biome> home;
    final float temperature, humidity;
    final Item ingredient;
    // Each pair sits opposite each other on a rotatable ritual square.
    final int[] pattern;

    Kind(ResourceKey<Biome> home, float temperature, float humidity, Item ingredient, int... pattern) {
        this.home = home;
        this.temperature = temperature;
        this.humidity = humidity;
        this.ingredient = ingredient;
        this.pattern = pattern;
    }

    boolean fits(Holder<Biome> biome) {
        var c = biome.value().getModifiedClimateSettings();
        return biome.is(home) && Math.abs(c.temperature() - temperature) < .06
            && Math.abs(c.downfall() - humidity) < .06;
    }

    String id() { return name().toLowerCase(Locale.ROOT); }
    Cap cap() { return Magic.CAPS.get(ordinal()).get(); }
    Elixir brew() { return Magic.DRINKS.get(ordinal()).get(); }
}

