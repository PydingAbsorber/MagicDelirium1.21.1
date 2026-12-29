package dev.pyding.delirium;

import net.minecraft.world.item.component.ItemContainerContents;
import dev.pyding.delirium.brewing.BrewStats;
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
import dev.pyding.delirium.network.Dash;
import dev.pyding.delirium.network.Decant;
import dev.pyding.delirium.network.Lift;
import dev.pyding.delirium.network.Mark;
import dev.pyding.delirium.network.Paths;
import dev.pyding.delirium.network.Whisper;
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
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.*;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.registries.*;

@Mod(MagicDelirium.ID)
public final class MagicDelirium {
    public static final String ID = "magicdelirium";
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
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
    public static final Holder<MobEffect> SCORCH=status("scorch",0xe6501a,false);
    public static final Supplier<Kettle> POT = BLOCKS.register("kettle", Kettle::new);
    public static final Holder<MobEffect> SLEEP = status("sleep",0x9f8dd4,false);
    public static final Holder<MobEffect> NEEDLES = status("needles",0xbebe7e,false);
    static final DeferredRegister<net.minecraft.core.component.DataComponentType<?>> COMPONENTS =
        DeferredRegister.create(Registries.DATA_COMPONENT_TYPE,ID);
    public static final Supplier<net.minecraft.core.component.DataComponentType<BrewStats>> STATS=COMPONENTS.register("stats",
        () -> net.minecraft.core.component.DataComponentType.<BrewStats>builder().persistent(BrewStats.CODEC).build());
    public static final Supplier<net.minecraft.core.component.DataComponentType<Kind>> CHARM=COMPONENTS.register("hat_charm",
        () -> net.minecraft.core.component.DataComponentType.<Kind>builder().persistent(Hat.CODEC).build());
    /** The potion inside a hat infused with the thorn mushroom. */
    public static final Supplier<net.minecraft.core.component.DataComponentType<ItemContainerContents>> DOSE=COMPONENTS.register("hat_dose",
        () -> net.minecraft.core.component.DataComponentType.<ItemContainerContents>builder().persistent(ItemContainerContents.CODEC).build());
    static final DeferredRegister<ArmorMaterial> MATERIALS=DeferredRegister.create(Registries.ARMOR_MATERIAL,ID);
    public static final Holder<ArmorMaterial> FELT=MATERIALS.register("felt",Hat::felt);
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
    static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES,ID);
    public static final Supplier<AttachmentType<Integer>> COAT=ATTACHMENTS.register("coat",()->AttachmentType.builder(()->0).build());
    public static final Supplier<AttachmentType<Splash.Fight>> FIGHT = ATTACHMENTS.register("fight",
        () -> AttachmentType.builder(() -> new Splash.Fight(null,null,0,false)).build());
    public static final Holder<MobEffect> SECOND_WIND = status("second_wind",0x59e2dd,true);
    /** Pushes elytra forward like an endless rocket. */
    public static final Holder<MobEffect> TAILWIND = status("tailwind",0xffb6e8,true);
    public static final Holder<MobEffect> STUCK = status("stuck", 0x7bbc35, false);
    public static final Holder<MobEffect> TWIST = status("twist", 0xd87994, false);
    public static final Holder<MobEffect> MIRROR = status("mirror", 0x9effff, true);
    public static final Holder<MobEffect> DREAM = status("dream", 0xd2adff, true);
    public static final Holder<MobEffect> RADAR = status("radar", 0xffcc54, true);
    /** An enhanced slime mushroom eats half of the armour. */
    public static final Holder<MobEffect> CORROSION=EFFECTS.register("corrosion",() -> new MobEffect(MobEffectCategory.HARMFUL,0x9ccf3f) {}
        .addAttributeModifier(Attributes.ARMOR,id("corrosion"),-.5,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
        .addAttributeModifier(Attributes.ARMOR_TOUGHNESS,id("corrosion"),-.5,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    public static final Holder<MobEffect> VENOM=EFFECTS.register("venom",dev.pyding.delirium.effect.Venom::new);
    public static final Holder<MobEffect> FROST=status("frost",0x9fe6ff,false);
    public static final Holder<MobEffect> OVERHEAT=EFFECTS.register("overheat",() -> new MobEffect(MobEffectCategory.BENEFICIAL,0xff6a1c) {}
        .addAttributeModifier(Attributes.ATTACK_SPEED,id("overheat"),.03,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    public static final Holder<MobEffect> HARVEST=status("dream_harvest",0xe3c04a,true);
    public static final Holder<MobEffect> GOLDEN=status("dream_gold",0xffd84a,true);
    public static final Holder<MobEffect> LABOUR=EFFECTS.register("dream_work",() -> new MobEffect(MobEffectCategory.BENEFICIAL,0xc98a55) {}
        .addAttributeModifier(Attributes.BLOCK_BREAK_SPEED,id("dream_work"),.3,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    public static final Holder<MobEffect> FEAST=status("dream_feast",0xd98b4b,true);
    /** Fuel an enhanced fire mushroom leaves in modded machines. */
    public static final Supplier<Item> CINDER=ITEMS.register("cinder",() -> new Item(new Item.Properties()) {
        @Override public int getBurnTime(ItemStack stack,net.minecraft.world.item.crafting.RecipeType<?> type) { return 200; }
    });
    static final ModConfigSpec.Builder CONFIG = new ModConfigSpec.Builder();
    public static final ModConfigSpec.BooleanValue CLEAN = CONFIG.translation("magicdelirium.configuration.cleanLanguage")
        .define("cleanLanguage", false);

    private static Holder<MobEffect> status(String name, int color, boolean good) {
        return EFFECTS.register(name, () -> new MobEffect(good ? MobEffectCategory.BENEFICIAL : MobEffectCategory.HARMFUL, color) {});
    }

    public static Cap cap(Kind kind) { return CAPS.get(kind.ordinal()).get(); }
    public static Elixir brew(Kind kind) { return DRINKS.get(kind.ordinal()).get(); }

    public static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(ID, path); }
    public static Component tr(String key, Object... args) { return Component.translatable("md." + key, args); }

    public MagicDelirium(IEventBus bus, ModContainer mod) {
        mod.registerConfig(ModConfig.Type.COMMON, CONFIG.build());
        ENTITIES.register(bus);
        Flourish.register(bus);
        NeoForge.EVENT_BUS.addListener(Ember::healing);
        ITEMS.registerSimpleBlockItem("kettle", POT);
        for (Kind k : Kind.values()) {
            var cap = BLOCKS.register(k.id(), () -> new Cap(k));
            CAPS.add(cap);
            ITEMS.registerSimpleBlockItem(k.id(), cap);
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
        COMPONENTS.register(bus);
        MATERIALS.register(bus);
        HatPowers.register(NeoForge.EVENT_BUS);
        Dreams.register(NeoForge.EVENT_BUS);
        dev.pyding.delirium.effect.Venom.register(NeoForge.EVENT_BUS);
        Allies.register(NeoForge.EVENT_BUS);
        NeoForge.EVENT_BUS.addListener(Meadow::spawn);
        bus.addListener(Paths::register);
        bus.addListener(Dash::register);
        bus.addListener(Decant::register);
        MENUS.register(bus);
        bus.addListener(Belt.Cycle::register);
        bus.addListener(Whisper::register);
        NeoForge.EVENT_BUS.addListener(Splash::power);
        NeoForge.EVENT_BUS.addListener(Kettle::inspect);
        NeoForge.EVENT_BUS.addListener(Elixir::insulation);
        bus.addListener(Lift::register);
        bus.addListener(Mark::register);
        NeoForge.EVENT_BUS.addListener(Mark::tracking);
        NeoForge.EVENT_BUS.addListener(FirstMushroom::login);
        NeoForge.EVENT_BUS.addListener(Spores::crossing);
        ATTACHMENTS.register(bus);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,Splash::impact);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        TYPES.register(bus);
        EFFECTS.register(bus);
        FEATURES.register(bus);
        TABS.register(bus);
        NeoForge.EVENT_BUS.addListener(Spores::impact);
        NeoForge.EVENT_BUS.addListener(Thicket::harvest);
        NeoForge.EVENT_BUS.addListener(Slumber::wake);
        NeoForge.EVENT_BUS.addListener(Slumber::attack);
        NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.RightClickBlock.class,Slumber::interact);
        NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.RightClickItem.class,Slumber::interact);
        NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.EntityInteract.class,Slumber::interact);
        NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.EntityInteractSpecific.class,Slumber::interact);
        NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.LeftClickBlock.class,Slumber::interact);
        NeoForge.EVENT_BUS.addListener(Mycelium::death);
        NeoForge.EVENT_BUS.addListener(Elixir::auditDrops);
        NeoForge.EVENT_BUS.addListener(Mycelium::extendHypnosis);
        NeoForge.EVENT_BUS.addListener(Elixir::tick);
        NeoForge.EVENT_BUS.addListener(Elixir::reflect);
    }
}

