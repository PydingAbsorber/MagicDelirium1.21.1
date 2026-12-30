package dev.pyding.delirium;

import dev.pyding.delirium.brewing.Elixir;
import dev.pyding.delirium.brewing.Kettle;
import dev.pyding.delirium.brewing.Splash;
import dev.pyding.delirium.brewing.Stitching;
import dev.pyding.delirium.effect.Allies;
import dev.pyding.delirium.effect.Dreams;
import dev.pyding.delirium.effect.Flourish;
import dev.pyding.delirium.effect.HatPowers;
import dev.pyding.delirium.effect.Slumber;
import dev.pyding.delirium.item.Belt;
import dev.pyding.delirium.item.BeltMenu;
import dev.pyding.delirium.item.Guide;
import dev.pyding.delirium.item.Hat;
import dev.pyding.delirium.mushroom.Cap;
import dev.pyding.delirium.mushroom.Ember;
import dev.pyding.delirium.mushroom.Kind;
import dev.pyding.delirium.mushroom.Meadow;
import dev.pyding.delirium.mushroom.Mycelium;
import dev.pyding.delirium.mushroom.Spores;
import dev.pyding.delirium.mushroom.Thicket;
import dev.pyding.delirium.network.Mark;
import dev.pyding.delirium.worldgen.FirstMushroom;
import dev.pyding.delirium.worldgen.WildCaps;
import java.util.*;
import java.util.function.Supplier;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.common.*;
import net.minecraftforge.registries.*;

@Mod(MagicDelirium.ID)
public final class MagicDelirium {
    public static final String ID = "magicdelirium";
    static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS,ID);
    static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS,ID);
    static final DeferredRegister<BlockEntityType<?>> TYPES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);
    static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, ID);
    static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, ID);
    static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);
    private static final List<Supplier<Cap>> CAPS = new ArrayList<>();
    private static final List<Supplier<Elixir>> DRINKS = new ArrayList<>();
    private static final DeferredRegister<EntityType<?>> ENTITIES=DeferredRegister.create(Registries.ENTITY_TYPE,ID);
    public static final Supplier<EntityType<Ember>> EMBER=ENTITIES.register("ember",()->EntityType.Builder
        .<Ember>of(Ember::new,MobCategory.MISC).sized(.3125f,.3125f).noSave()
        .clientTrackingRange(4).updateInterval(2).build(id("ember").toString()));
    public static final Supplier<MobEffect> SCORCH=status("scorch",0xe6501a,false);
    public static final Supplier<Kettle> POT = BLOCKS.register("kettle", Kettle::new);
    public static final Supplier<MobEffect> SLEEP = status("sleep",0x9f8dd4,false);
    public static final Supplier<MobEffect> NEEDLES = status("needles",0xbebe7e,false);
    static final DeferredRegister<net.minecraft.world.item.enchantment.Enchantment> ENCHANTMENTS=DeferredRegister.create(ForgeRegistries.ENCHANTMENTS,ID);
    public static final Supplier<net.minecraft.world.item.enchantment.Enchantment> FEEDING=ENCHANTMENTS.register("feeding",dev.pyding.delirium.effect.Feeding::new);
    public static final Supplier<Item> HAT=ITEMS.register("hat",Hat::new);
    static final DeferredRegister<net.minecraft.world.inventory.MenuType<?>> MENUS=DeferredRegister.create(Registries.MENU,ID);
    public static final Supplier<net.minecraft.world.inventory.MenuType<BeltMenu>> BELT_MENU=MENUS.register("belt",
        () -> new net.minecraft.world.inventory.MenuType<>(BeltMenu::new,net.minecraft.world.flag.FeatureFlags.VANILLA_SET));
    public static final Supplier<Item> BELT=ITEMS.register("belt",Belt::new);
    static final Supplier<Item> BOOK = ITEMS.register("guide", Guide::new);
    public static final Supplier<BlockEntityType<Stitching>> STITCHING=TYPES.register("stitching",
        ()->BlockEntityType.Builder.of(Stitching::new,POT.get()).build(null));
    public static final Supplier<BlockEntityType<Mycelium>> ROOT = TYPES.register("root", () ->
        BlockEntityType.Builder.of(Mycelium::new, CAPS.stream().map(Supplier::get).toArray(Block[]::new)).build(null));
    public static final Map<net.minecraft.world.entity.Entity,Integer> COAT=new com.google.common.collect.MapMaker().weakKeys().makeMap();
    public static final Map<net.minecraft.world.entity.Mob,Splash.Fight> FIGHT=new com.google.common.collect.MapMaker().weakKeys().makeMap();
    public static final Supplier<MobEffect> SECOND_WIND = status("second_wind",0x59e2dd,true);
    /** Pushes elytra forward like an endless rocket. */
    public static final Supplier<MobEffect> TAILWIND = status("tailwind",0xffb6e8,true);
    public static final Supplier<MobEffect> STUCK = status("stuck", 0x7bbc35, false);
    public static final Supplier<MobEffect> TWIST = status("twist", 0xd87994, false);
    public static final Supplier<MobEffect> MIRROR = status("mirror", 0x9effff, true);
    public static final Supplier<MobEffect> DREAM = status("dream", 0xd2adff, true);
    public static final Supplier<MobEffect> RADAR = status("radar", 0xffcc54, true);
    /** An enhanced slime mushroom eats half of the armour. */
    public static final Supplier<MobEffect> CORROSION=EFFECTS.register("corrosion",() -> new MobEffect(MobEffectCategory.HARMFUL,0x9ccf3f) {}
        .addAttributeModifier(Attributes.ARMOR,"3b0a7c1e-52d4-4f0b-9a36-6e2f0c8d1a01",-.5,AttributeModifier.Operation.MULTIPLY_TOTAL)
        .addAttributeModifier(Attributes.ARMOR_TOUGHNESS,"3b0a7c1e-52d4-4f0b-9a36-6e2f0c8d1a02",-.5,AttributeModifier.Operation.MULTIPLY_TOTAL));
    public static final Supplier<MobEffect> VENOM=EFFECTS.register("venom",dev.pyding.delirium.effect.Venom::new);
    public static final Supplier<MobEffect> FROST=status("frost",0x9fe6ff,false);
    public static final Supplier<MobEffect> OVERHEAT=EFFECTS.register("overheat",() -> new MobEffect(MobEffectCategory.BENEFICIAL,0xff6a1c) {}
        .addAttributeModifier(Attributes.ATTACK_SPEED,"3b0a7c1e-52d4-4f0b-9a36-6e2f0c8d1a03",.03,AttributeModifier.Operation.MULTIPLY_TOTAL));
    public static final Supplier<MobEffect> HARVEST=status("dream_harvest",0xe3c04a,true);
    public static final Supplier<MobEffect> GOLDEN=status("dream_gold",0xffd84a,true);
    public static final Supplier<MobEffect> LABOUR=status("dream_work",0xc98a55,true);
    public static final Supplier<MobEffect> FEAST=status("dream_feast",0xd98b4b,true);
    /** Fuel an enhanced fire mushroom leaves in modded machines. */
    public static final Supplier<Item> CINDER=ITEMS.register("cinder",() -> new Item(new Item.Properties()) {
        @Override public int getBurnTime(ItemStack stack,net.minecraft.world.item.crafting.RecipeType<?> type) { return 200; }
    });
    static final ForgeConfigSpec.Builder CONFIG = new ForgeConfigSpec.Builder();
    public static final ForgeConfigSpec.BooleanValue CLEAN = CONFIG.translation("magicdelirium.configuration.cleanLanguage")
        .define("cleanLanguage", false);

    private static Supplier<MobEffect> status(String name, int color, boolean good) {
        return EFFECTS.register(name, () -> new MobEffect(good ? MobEffectCategory.BENEFICIAL : MobEffectCategory.HARMFUL, color) {});
    }

    private static void forget(net.minecraftforge.event.entity.EntityLeaveLevelEvent event) {
        COAT.remove(event.getEntity());
        if (event.getEntity() instanceof net.minecraft.world.entity.Mob mob) FIGHT.remove(mob);
    }

    public static Cap cap(Kind kind) { return CAPS.get(kind.ordinal()).get(); }
    public static Elixir brew(Kind kind) { return DRINKS.get(kind.ordinal()).get(); }

    public static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(ID, path); }
    public static Component tr(String key, Object... args) { return Component.translatable("md." + key, args); }

    public MagicDelirium(net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext context) {
        IEventBus bus=context.getModEventBus();
        context.registerConfig(ModConfig.Type.COMMON, CONFIG.build());
        ENTITIES.register(bus);
        Flourish.register(bus);
        MinecraftForge.EVENT_BUS.addListener(Ember::healing);
        ITEMS.register("kettle", () -> new BlockItem(POT.get(),new Item.Properties()));
        for (Kind k : Kind.values()) {
            var cap = BLOCKS.register(k.id(), () -> new Cap(k));
            CAPS.add(cap);
            ITEMS.register(k.id(), () -> new BlockItem(cap.get(),new Item.Properties()));
            DRINKS.add(ITEMS.register("brew_" + k.id(), () -> new Elixir(k)));
        }
        FEATURES.register("caps", WildCaps::new);
        TABS.register("cabinet", () -> CreativeModeTab.builder().title(tr("title"))
            .icon(() -> BOOK.get().getDefaultInstance())
            .displayItems((params,out) -> {
                CAPS.forEach(cap -> out.accept(cap.get()));
                DRINKS.forEach(drink -> out.accept(drink.get()));
                out.accept(BELT.get());
                out.accept(HAT.get());
                for (var k:Kind.values()) out.accept(Hat.infuse(new ItemStack(HAT.get()),k));
                out.accept(BOOK.get());
                out.accept(POT.get());
            }).build());
        ENCHANTMENTS.register(bus);
        dev.pyding.delirium.network.Packets.register();
        dev.pyding.delirium.effect.Motion.register(MinecraftForge.EVENT_BUS);
        HatPowers.register(MinecraftForge.EVENT_BUS);
        Dreams.register(MinecraftForge.EVENT_BUS);
        dev.pyding.delirium.effect.Venom.register(MinecraftForge.EVENT_BUS);
        Allies.register(MinecraftForge.EVENT_BUS);
        MinecraftForge.EVENT_BUS.addListener(Meadow::spawn);
        MENUS.register(bus);
        MinecraftForge.EVENT_BUS.addListener(Splash::power);
        MinecraftForge.EVENT_BUS.addListener(Kettle::inspect);
        MinecraftForge.EVENT_BUS.addListener(Elixir::insulation);
        MinecraftForge.EVENT_BUS.addListener(Mark::tracking);
        MinecraftForge.EVENT_BUS.addListener(FirstMushroom::login);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST,Splash::impact);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        TYPES.register(bus);
        EFFECTS.register(bus);
        FEATURES.register(bus);
        TABS.register(bus);
        MinecraftForge.EVENT_BUS.addListener(Spores::impact);
        MinecraftForge.EVENT_BUS.addListener(Thicket::harvest);
        MinecraftForge.EVENT_BUS.addListener(Slumber::wake);
        MinecraftForge.EVENT_BUS.addListener(Slumber::attack);
        MinecraftForge.EVENT_BUS.addListener(Slumber::interact);
        MinecraftForge.EVENT_BUS.addListener(Mycelium::death);
        MinecraftForge.EVENT_BUS.addListener(Elixir::auditDrops);
        MinecraftForge.EVENT_BUS.addListener(Mycelium::extendHypnosis);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST,Elixir::blow);
        MinecraftForge.EVENT_BUS.addListener(Elixir::reflect);
        MinecraftForge.EVENT_BUS.addListener(MagicDelirium::forget);
    }
}

