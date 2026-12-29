package dev.pyding.delirium.item;

import com.mojang.serialization.Codec;
import dev.pyding.delirium.mushroom.Kind;
import dev.pyding.delirium.mushroom.Spores;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.enchantment.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.Vec3;

import static dev.pyding.delirium.MagicDelirium.*;

public final class Hat extends ArmorItem {
    /** The hat reaches mushrooms, and a kettle feels the hat, within this distance. */
    public static final int REACH=8;
    /** An infusion doubles the durability once, no matter how often the hat is infused again. */
    public static final int DURABILITY=100, INFUSED=2*DURABILITY;
    /** One hunger point buys this much durability per level of the enchantment. */
    public static final int MEAL=10;
    private static final ResourceKey<Enchantment> FEEDING=ResourceKey.create(Registries.ENCHANTMENT,id("feeding"));
    private static final TagKey<Item> MUSHROOMS=ItemTags.create(ResourceLocation.fromNamespaceAndPath("c","mushrooms"));
    public static final Codec<Kind> CODEC=Codec.stringResolver(Kind::id,name -> {
        for (var k:Kind.values()) if (k.id().equals(name)) return k;
        return null;
    });

    public Hat() { super(FELT,Type.HELMET,new Properties().durability(DURABILITY).rarity(Rarity.UNCOMMON)); }

    public static ArmorMaterial felt() {
        return new ArmorMaterial(Map.of(Type.HELMET,1),15,SoundEvents.ARMOR_EQUIP_LEATHER,
            () -> Ingredient.of(MUSHROOMS),
            List.of(new ArmorMaterial.Layer(id("hat"))),0,0);
    }

    /** Keeps the enchantments and name of the hat or helmet it was made from. */
    public static ItemStack infuse(ItemStack hat,Kind kind) {
        var result=hat.copyWithCount(1);
        result.set(CHARM.get(),kind);
        result.set(DataComponents.MAX_DAMAGE,INFUSED);
        result.set(DataComponents.RARITY,Rarity.RARE);
        result.setDamageValue(0);
        return result;
    }

    // ---- the potion inside

    public static ItemStack dose(ItemStack hat) { return hat.getOrDefault(DOSE.get(),ItemContainerContents.EMPTY).copyOne(); }
    private static void keep(ItemStack hat,ItemStack dose) {
        if (dose.isEmpty()) hat.remove(DOSE.get());
        else hat.set(DOSE.get(),ItemContainerContents.fromItems(List.of(dose)));
    }
    private static boolean fits(ItemStack hat,ItemStack potion) {
        return kind(hat)==Kind.PRICKLE && Spores.harmful(potion);
    }
    /** Right click with a potion puts it in, with an empty hand takes it out. A single bottle swaps with the one inside. */
    @Override public boolean overrideOtherStackedOnMe(ItemStack hat,ItemStack held,Slot slot,ClickAction action,Player p,SlotAccess hand) {
        if (action!=ClickAction.SECONDARY || !slot.allowModification(p)) return false;
        var inside=dose(hat);
        if (held.isEmpty()) {
            if (inside.isEmpty()) return false;
            keep(hat,ItemStack.EMPTY);
            hand.set(inside);
            p.playSound(SoundEvents.BUNDLE_REMOVE_ONE,.8f,.9f);
            return true;
        }
        if (!fits(hat,held) || !inside.isEmpty() && held.getCount()>1) return false;
        keep(hat,held.split(1));
        if (!inside.isEmpty()) hand.set(inside);
        p.playSound(SoundEvents.BUNDLE_INSERT,.8f,.9f);
        return true;
    }
    @Override public boolean overrideStackedOnOther(ItemStack hat,Slot slot,ClickAction action,Player p) {
        if (action!=ClickAction.SECONDARY || !fits(hat,slot.getItem()) || !dose(hat).isEmpty()) return false;
        var bottle=slot.safeTake(1,1,p);
        if (bottle.isEmpty()) return false;
        keep(hat,bottle);
        p.playSound(SoundEvents.BUNDLE_INSERT,.8f,.9f);
        return true;
    }
    /** A hat about to fall apart hands the potion back. */
    @Override public <T extends LivingEntity> int damageItem(ItemStack hat,int amount,T owner,java.util.function.Consumer<Item> broken) {
        if (owner instanceof Player p && hat.getDamageValue()+amount>=hat.getMaxDamage()) {
            var inside=dose(hat);
            if (!inside.isEmpty()) {
                keep(hat,ItemStack.EMPTY);
                p.getInventory().placeItemBackInInventory(inside);
            }
        }
        return amount;
    }
    @Override public void onDestroyed(net.minecraft.world.entity.item.ItemEntity hat) {
        var inside=dose(hat.getItem());
        if (!inside.isEmpty()) ItemUtils.onContainerDestroyed(hat,List.of(inside));
    }

    /** Any mushroom mends the hat on an anvil. Many mods leave theirs out of the common tag. */
    @Override public boolean isValidRepairItem(ItemStack hat,ItemStack with) {
        if (with.is(MUSHROOMS)) return true;
        var block=Block.byItem(with.getItem());
        if (block==Blocks.AIR) return false;
        var name=BuiltInRegistries.ITEM.getKey(with.getItem()).getPath();
        return block instanceof MushroomBlock || block instanceof FungusBlock || block instanceof HugeMushroomBlock
            || name.contains("mushroom") || name.contains("toadstool") || name.endsWith("fungus") || name.endsWith("shroom");
    }

    public static int feeding(ItemStack stack) {
        for (var e:stack.getOrDefault(DataComponents.ENCHANTMENTS,ItemEnchantments.EMPTY).entrySet())
            if (e.getKey().is(FEEDING)) return e.getIntValue();
        return 0;
    }

    /** Every two seconds the enchanted hat eats up to half a hunger point. It never takes the last three drumsticks. */
    public static void eat(Player p) {
        var hat=p.getItemBySlot(EquipmentSlot.HEAD);
        if (p.tickCount%40!=0 || !hat.is(HAT.get()) || !hat.isDamaged() || p.getFoodData().getFoodLevel()<=6) return;
        int bite=feeding(hat)*MEAL/2;
        if (bite==0) return;
        int mended=Math.min(bite,hat.getDamageValue());
        hat.setDamageValue(hat.getDamageValue()-mended);
        // Four points of exhaustion are one hunger point.
        p.causeFoodExhaustion(2f*mended/bite);
    }

    public static Kind kind(ItemStack stack) { return stack.is(HAT.get())?stack.get(CHARM.get()):null; }
    public static Kind worn(LivingEntity e) { return kind(e.getItemBySlot(EquipmentSlot.HEAD)); }

    /** Mushrooms never treat someone in a mushroom hat as an enemy. */
    public static boolean friend(Entity e) {
        return e instanceof LivingEntity living && living.getItemBySlot(EquipmentSlot.HEAD).is(HAT.get());
    }

    /** The closest player whose hat carries this infusion. */
    public static Player near(Level level,Vec3 at,Kind kind) {
        Player best=null;
        double distance=REACH*REACH;
        for (var p:level.players()) {
            double d=p.distanceToSqr(at);
            if (d>distance || !p.isAlive() || p.isSpectator() || worn(p)!=kind) continue;
            best=p;
            distance=d;
        }
        return best;
    }

    /** The infusion which helps this kettle: the one on the closest hat. */
    public static Kind brewer(Level level,BlockPos pos) {
        Kind best=null;
        double distance=REACH*REACH;
        for (var p:level.players()) {
            double d=p.distanceToSqr(pos.getCenter());
            var kind=worn(p);
            if (kind==null || d>distance || !p.isAlive() || p.isSpectator()) continue;
            best=kind;
            distance=d;
        }
        return best;
    }

    @Override public ResourceLocation getArmorTexture(ItemStack stack,Entity entity,EquipmentSlot slot,
                                                      ArmorMaterial.Layer layer,boolean inner) {
        // HatModel draws the baked item model.
        return ResourceLocation.withDefaultNamespace("textures/atlas/blocks.png");
    }

    public static Component heading(Kind kind,int part) {
        return tr(part==1?"hat.for."+kind.id():"hat.part"+part);
    }

    private static final java.util.regex.Pattern PERCENT=java.util.regex.Pattern.compile("[+−]?\\d+%");
    /** One line per bonus with the percents in colour. */
    public static List<Component> perks(Kind kind,int part,int text,int number) {
        var result=new ArrayList<Component>();
        var all=tr("hat."+kind.id()+"."+part).getString();
        if (part==1 && dev.pyding.delirium.mushroom.Cap.PEACEFUL.contains(kind)) all+="\n"+tr("hat.planted").getString();
        for (var line:all.split("\n")) {
            var row=Component.empty();
            var match=PERCENT.matcher(line);
            int from=0;
            while (match.find()) {
                row.append(Component.literal(line.substring(from,match.start())).withColor(text));
                row.append(Component.literal(match.group()).withColor(number));
                from=match.end();
            }
            result.add(row.append(Component.literal(line.substring(from)).withColor(text)));
        }
        return result;
    }

    @Override public void appendHoverText(ItemStack stack,TooltipContext context,List<Component> lines,TooltipFlag flag) {
        var kind=kind(stack);
        lines.add(tr("hat.peace").copy().withStyle(ChatFormatting.GREEN));
        int feeding=feeding(stack);
        if (feeding>0) lines.add(tr("hat.feeding",feeding*MEAL).copy().withStyle(ChatFormatting.GRAY));
        if (kind==null) return;
        lines.add(tr("infused",kind.cap().getName()).copy().withStyle(ChatFormatting.LIGHT_PURPLE));
        for (int i=0;i<3;i++) {
            lines.add(heading(kind,i).copy().withStyle(ChatFormatting.GOLD));
            for (var perk:perks(kind,i,0xaaaaaa,0x7ddf64)) lines.add(Component.literal(" ").append(perk));
        }
        var inside=dose(stack);
        if (!inside.isEmpty()) lines.add(tr("hat.dose",inside.getHoverName()).copy().withStyle(ChatFormatting.AQUA));
        else if (kind==Kind.PRICKLE) lines.add(tr("hat.dose.empty").copy().withStyle(ChatFormatting.DARK_AQUA));
    }
}
