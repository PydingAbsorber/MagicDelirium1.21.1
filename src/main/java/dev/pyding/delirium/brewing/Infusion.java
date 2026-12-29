package dev.pyding.delirium.brewing;

import dev.pyding.delirium.mushroom.Cap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.BlockItemStateProperties;
import static dev.pyding.delirium.brewing.MushroomField.Weather.*;
import static net.minecraft.world.item.Items.*;

public enum Infusion {
    RAINFALL(RAIN,0x3287db, NAUTILUS_SHELL, PRISMARINE_CRYSTALS, HEART_OF_THE_SEA),
    THUNDER(STORM,0x8256ea, LIGHTNING_ROD, COPPER_BLOCK, CREEPER_HEAD),
    FROST(MushroomField.Weather.SNOW,0xadf5ff, BLUE_ICE, SNOW_BLOCK, GHAST_TEAR);

    public static final int POWER=240, RADIUS=236, DURATION=233;
    public final MushroomField.Weather weather;
    final int color;
    private final Item[] ingredients;
    Infusion(MushroomField.Weather weather,int color,Item first,Item second,Item third) {
        this.weather=weather;
        this.color=color;
        ingredients=new Item[]{first,second,third,END_CRYSTAL};
    }

    public Item ingredient(int slot) { return ingredients[slot]; }
    static boolean enough(BrewStats stats,boolean cheap) {
        return stats.power()>=Kettle.price(POWER,cheap) && stats.radius()>=Kettle.price(RADIUS,cheap) && stats.duration()>=Kettle.price(DURATION,cheap);
    }

    public ItemStack apply(ItemStack mushroom) {
        var result=mushroom.copyWithCount(1);
        var state=result.getOrDefault(DataComponents.BLOCK_STATE,BlockItemStateProperties.EMPTY);
        result.set(DataComponents.BLOCK_STATE,state.with(Cap.SKY,weather.ordinal()));
        result.remove(DataComponents.ENCHANTMENT_GLINT_OVERRIDE);
        return result;
    }
}
