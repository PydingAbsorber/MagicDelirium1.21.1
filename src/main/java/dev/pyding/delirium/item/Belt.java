package dev.pyding.delirium.item;

import dev.pyding.delirium.brewing.Elixir;
import dev.pyding.delirium.brewing.Splash;
import java.util.List;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.*;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import static dev.pyding.delirium.MagicDelirium.*;

public final class Belt extends Item {
    public static final int SIZE=8;
    private static final String SLOT=ID+".slot";
    public Belt() { super(new Properties().stacksTo(1).component(DataComponents.CONTAINER,ItemContainerContents.EMPTY)); }

    public static NonNullList<ItemStack> read(ItemStack belt) {
        var slots=NonNullList.withSize(SIZE,ItemStack.EMPTY);
        belt.getOrDefault(DataComponents.CONTAINER,ItemContainerContents.EMPTY).copyInto(slots);
        return slots;
    }
    public static int index(ItemStack belt,List<ItemStack> slots) {
        int first=Math.floorMod(belt.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getInt(SLOT),SIZE);
        for (int n=0;n<SIZE;n++) {
            int i=(first+n)%SIZE;
            if (slots.get(i).getItem() instanceof Elixir) return i;
        }
        return 0;
    }
    static void save(ItemStack belt,List<ItemStack> slots) {
        belt.set(DataComponents.CONTAINER,ItemContainerContents.fromItems(slots));
    }
    static void scroll(ItemStack belt,int step) {
        var slots=read(belt);
        int old=index(belt,slots);
        for (int n=1;n<SIZE;n++) {
            int i=Math.floorMod(old+step*n,SIZE);
            if (slots.get(i).getItem() instanceof Elixir) {
                CustomData.update(DataComponents.CUSTOM_DATA,belt,t->t.putInt(SLOT,i));
                break;
            }
        }
    }
    public static ItemStack held(Player p) {
        return p.getMainHandItem().is(BELT.get()) ? p.getMainHandItem() : p.getOffhandItem();
    }

    public record Cycle(boolean forward) implements CustomPacketPayload {
        static final Type<Cycle> TYPE=new Type<>(id("cycle"));
        @Override public Type<Cycle> type() { return TYPE; }
        public static void register(RegisterPayloadHandlersEvent e) {
            e.registrar("1").playToServer(TYPE,StreamCodec.composite(ByteBufCodecs.BOOL,Cycle::forward,Cycle::new),
                (packet,ctx)->{
                    var p=ctx.player();
                    var belt=held(p);
                    if (p.isAlive() && p.containerMenu==p.inventoryMenu && !p.isUsingItem() && belt.is(BELT.get()))
                        scroll(belt,packet.forward?1:-1);
                });
        }
    }

    @Override public void appendHoverText(ItemStack belt,TooltipContext context,List<Component> lines,TooltipFlag flag) {
        lines.add(tr("belt.load").copy().withStyle(net.minecraft.ChatFormatting.GOLD));
        lines.add(tr("belt.choose").copy().withStyle(net.minecraft.ChatFormatting.AQUA));
    }
    @Override public boolean canFitInsideContainerItems() { return false; }
    @Override public UseAnim getUseAnimation(ItemStack belt) { return UseAnim.DRINK; }
    @Override public int getUseDuration(ItemStack belt,LivingEntity entity) { return 32; }
    @Override public net.minecraft.sounds.SoundEvent getDrinkingSound() { return SoundEvents.GENERIC_DRINK; }

    @Override public InteractionResultHolder<ItemStack> use(Level level,Player p,InteractionHand hand) {
        var belt=p.getItemInHand(hand);
        if (p.isShiftKeyDown()) {
            if (!level.isClientSide) p.openMenu(new SimpleMenuProvider(
                (id,inv,owner)->new BeltMenu(id,inv,belt),belt.getHoverName()));
            return InteractionResultHolder.sidedSuccess(belt,level.isClientSide);
        }
        var slots=read(belt);
        var dose=slots.get(index(belt,slots));
        if (!(dose.getItem() instanceof Elixir potion)) {
            if (!level.isClientSide) p.displayClientMessage(tr("belt.empty"),true);
            return InteractionResultHolder.fail(belt);
        }
        int color=Splash.color(potion.kind);
        if (color==0) return ItemUtils.startUsingInstantly(level,p,hand);
        Splash.toss(level,p,dose,color);
        save(belt,slots);
        return InteractionResultHolder.sidedSuccess(belt,level.isClientSide);
    }

    @Override public ItemStack finishUsingItem(ItemStack belt,Level level,LivingEntity entity) {
        if (level.isClientSide || !(entity instanceof Player p)) return belt;
        var slots=read(belt);
        int i=index(belt,slots);
        var dose=slots.get(i);
        if (dose.getItem() instanceof Elixir potion && Splash.color(potion.kind)==0) {
            potion.finishUsingItem(dose,level,p);
            save(belt,slots);
        }
        return belt;
    }
}
