package dev.pyding.delirium.mushroom;

import dev.pyding.delirium.MagicDelirium;
import dev.pyding.delirium.brewing.Elixir;
import java.util.Locale;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.*;
import net.minecraft.world.level.biome.Biome;

import static net.minecraft.world.level.biome.Biomes.*;

public enum Kind {
    ZOMBIUM(DARK_FOREST, .7f, .8f, 1, 1, -1, Items.FERMENTED_SPIDER_EYE, Items.ROTTEN_FLESH, Items.BONE, Items.POPPY),
    SNOT(SWAMP, .8f, .9f, 0, -1, 2, Items.SLIME_BALL, Items.WHEAT, Items.SUGAR, Items.KELP),
    FUSE(DRIPSTONE_CAVES, .8f, .4f, 3, 0, -2, Items.GUNPOWDER, Items.COPPER_INGOT, Items.QUARTZ, Items.FLINT),
    CHILL(SNOWY_PLAINS, 0, .5f, -1, 0, 2, Items.SNOWBALL, Items.CLAY_BALL, Items.COAL, Items.BLUE_ORCHID),
    PUFF(WINDSWEPT_HILLS, .2f, .3f, -1, 3, 0, Items.FEATHER, Items.SUGAR, Items.DANDELION, Items.WHITE_WOOL),
    PRICKLE(JUNGLE, .95f, .9f, 2, -1, 0, Items.AMETHYST_SHARD, Items.IRON_INGOT, Items.CACTUS, Items.OBSIDIAN),
    HICCUP(WARPED_FOREST, 2, 0, 0, 2, -1, Items.ENDER_PEARL, Items.POPPED_CHORUS_FRUIT, Items.LAPIS_LAZULI, Items.PURPLE_DYE),
    DOZE(FLOWER_FOREST, .7f, .8f, 0, 0, 1, Items.HONEYCOMB, Items.WHITE_WOOL, Items.POPPY, Items.SWEET_BERRIES),
    MINT(BADLANDS, 2, 0, 1, 0, 0, Items.GOLD_NUGGET, Items.CARROT, Items.AMETHYST_SHARD, Items.SPIDER_EYE),
    WICK(CRIMSON_FOREST, 2, 0, 2, 0, -1, Items.BLAZE_POWDER, Items.CHARCOAL, Items.MAGMA_CREAM, Items.BRICK);

    public final ResourceKey<Biome> home;
    final float temperature, humidity;
    private final Item[] ingredients;
    private final int[] base;

    public int ingredientCount() { return ingredients.length; }
    public Item ingredient(int slot) { return ingredients[slot]; }
    public int[] baseStats() { return base.clone(); }
    public int baseStat(int stat) { return base[stat]; }

    Kind(ResourceKey<Biome> home, float temperature, float humidity, int power, int radius, int duration, Item... ingredients) {
        this.home = home;
        this.temperature = temperature;
        this.humidity = humidity;
        this.ingredients = ingredients;
        base = new int[]{power, radius, duration};
    }

    public boolean wool(int slot) { return this==PUFF && slot==3; }
    public net.minecraft.network.chat.Component ingredientName(int slot) {
        return wool(slot)?MagicDelirium.tr("wool"):ingredients[slot].getDescription();
    }
    public boolean accepts(int slot,ItemStack stack) {
        return wool(slot)?stack.is(net.minecraft.tags.ItemTags.WOOL):stack.is(ingredients[slot]);
    }

    public boolean fits(Holder<Biome> biome) {
        var c = biome.value().getModifiedClimateSettings();
        return biome.is(home) && Math.abs(c.temperature() - temperature) < .06
            && Math.abs(c.downfall() - humidity) < .06;
    }

    public String id() { return name().toLowerCase(Locale.ROOT); }
    public Cap cap() { return MagicDelirium.cap(this); }
    public Elixir brew() { return MagicDelirium.brew(this); }
}

