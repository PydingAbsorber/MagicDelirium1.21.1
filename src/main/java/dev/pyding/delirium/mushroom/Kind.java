package dev.pyding.delirium.mushroom;

import dev.pyding.delirium.MagicDelirium;
import dev.pyding.delirium.brewing.Elixir;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.*;
import net.minecraft.world.level.biome.Biome;

public enum Kind {
    ZOMBIUM(1, 1, -1, Items.FERMENTED_SPIDER_EYE, Items.ROTTEN_FLESH, Items.BONE, Items.POPPY),
    SNOT(0, -1, 2, Items.SLIME_BALL, Items.WHEAT, Items.SUGAR, Items.KELP),
    FUSE(3, 0, -2, Items.GUNPOWDER, Items.COPPER_INGOT, Items.QUARTZ, Items.FLINT),
    CHILL(-1, 0, 2, Items.SNOWBALL, Items.CLAY_BALL, Items.COAL, Items.BLUE_ORCHID),
    PUFF(-1, 3, 0, Items.FEATHER, Items.SUGAR, Items.DANDELION, Items.WHITE_WOOL),
    PRICKLE(2, -1, 0, Items.AMETHYST_SHARD, Items.IRON_INGOT, Items.CACTUS, Items.OBSIDIAN),
    HICCUP(0, 2, -1, Items.ENDER_PEARL, Items.POPPED_CHORUS_FRUIT, Items.LAPIS_LAZULI, Items.PURPLE_DYE),
    DOZE(0, 0, 1, Items.HONEYCOMB, Items.WHITE_WOOL, Items.POPPY, Items.SWEET_BERRIES),
    MINT(1, 0, 0, Items.GOLD_NUGGET, Items.CARROT, Items.AMETHYST_SHARD, Items.SPIDER_EYE),
    WICK(2, 0, -1, Items.BLAZE_POWDER, Items.CHARCOAL, Items.MAGMA_CREAM, Items.BRICK);

    /** Biomes where this mushroom is common. Data packs can extend the tag. */
    public final TagKey<Biome> home;
    private final Item[] ingredients;
    private final int[] base;

    public int ingredientCount() { return ingredients.length; }
    public Item ingredient(int slot) { return ingredients[slot]; }
    public int[] baseStats() { return base.clone(); }
    public int baseStat(int stat) { return base[stat]; }

    Kind(int power, int radius, int duration, Item... ingredients) {
        home = TagKey.create(Registries.BIOME, MagicDelirium.id("home/" + id()));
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

    public static List<Kind> natives(Holder<Biome> biome) {
        var found = new ArrayList<Kind>();
        for (Kind k : values()) if (biome.is(k.home)) found.add(k);
        return found;
    }

    public String id() { return name().toLowerCase(Locale.ROOT); }
    public Cap cap() { return MagicDelirium.cap(this); }
    public Elixir brew() { return MagicDelirium.brew(this); }
}

