package dev.pyding.delirium;

import java.util.*;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.bus.api.EventPriority;
import java.util.function.Supplier;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.*;
import net.neoforged.neoforge.registries.*;

@Mod(Magic.ID)
public final class Magic {
    public static final String ID = "magicdelirium";
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    static final DeferredRegister<BlockEntityType<?>> TYPES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);
    static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, ID);
    static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, ID);
    static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);
    static final List<Supplier<Cap>> CAPS = new ArrayList<>();
    static final List<Supplier<Elixir>> DRINKS = new ArrayList<>();
    static final Supplier<Kettle> POT = BLOCKS.register("kettle", Kettle::new);
    static final Holder<MobEffect> SLEEP = status("sleep",0x9f8dd4,false);
    static final Holder<MobEffect> NEEDLES = status("needles",0xbebe7e,false);
    static final Supplier<Item> BOOK = ITEMS.register("guide", Guide::new);
    static final Supplier<BlockEntityType<Mycelium>> ROOT = TYPES.register("root", () ->
        BlockEntityType.Builder.of(Mycelium::new, CAPS.stream().map(Supplier::get).toArray(Block[]::new)).build(null));
    static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES,ID);
    static final Supplier<AttachmentType<Integer>> COAT=ATTACHMENTS.register("coat",()->AttachmentType.builder(()->0).build());
    static final Supplier<AttachmentType<Splash.Fight>> FIGHT = ATTACHMENTS.register("fight",
        () -> AttachmentType.builder(() -> new Splash.Fight(null,null,0,false)).build());
    static final Holder<MobEffect> SECOND_WIND = status("second_wind",0x59e2dd,true);
    static final Holder<MobEffect> STUCK = status("stuck", 0x7bbc35, false);
    static final Holder<MobEffect> TWIST = status("twist", 0xd87994, false);
    static final Holder<MobEffect> MIRROR = status("mirror", 0x9effff, true);
    static final Holder<MobEffect> DREAM = status("dream", 0xd2adff, true);
    static final Holder<MobEffect> RADAR = status("radar", 0xffcc54, true);
    static final ModConfigSpec.Builder CONFIG = new ModConfigSpec.Builder();
    static final ModConfigSpec.BooleanValue CLEAN = CONFIG.translation("magicdelirium.configuration.cleanLanguage")
        .define("cleanLanguage", false);

    private static Holder<MobEffect> status(String name, int color, boolean good) {
        return EFFECTS.register(name, () -> new MobEffect(good ? MobEffectCategory.BENEFICIAL : MobEffectCategory.HARMFUL, color) {});
    }

    static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(ID, path); }
    static Component tr(String key, Object... args) { return Component.translatable("md." + key, args); }

    public Magic(IEventBus bus, ModContainer mod) {
        mod.registerConfig(ModConfig.Type.COMMON, CONFIG.build());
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
            .displayItems((params, out) -> ITEMS.getEntries().forEach(item -> out.accept(item.get()))).build());
        bus.addListener(Whisper::register);
        bus.addListener(Lift::register);
        bus.addListener(Mark::register);
        NeoForge.EVENT_BUS.addListener(Mark::tracking);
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
        NeoForge.EVENT_BUS.addListener(Mycelium::extendHypnosis);
        NeoForge.EVENT_BUS.addListener(Elixir::tick);
        NeoForge.EVENT_BUS.addListener(Elixir::reflect);
    }
}

