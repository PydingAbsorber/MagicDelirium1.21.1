package dev.pyding.delirium.brewing;

import java.util.*;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.*;
import net.minecraft.tags.*;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.PotionContents;

import static dev.pyding.delirium.MagicDelirium.*;

/** Reads the effects of a potion, no matter which mod brewed it. */
public final class Draught {
    /** Throwable bottles which are neither vanilla potions nor drinks. Data packs may add more. */
    private static final TagKey<Item> BOTTLES=ItemTags.create(id("potions"));
    private static final Set<String> BROKEN=new HashSet<>();
    private Draught() {}

    /** Arrows, pendants and weapons can carry potion effects too, but they are no bottles. */
    private static boolean bottle(ItemStack stack) {
        return stack.getItem() instanceof PotionItem || stack.getUseAnimation()==UseAnim.DRINK || stack.is(BOTTLES);
    }

    public static List<MobEffectInstance> effects(ItemStack stack) {
        if (stack.isEmpty() || !bottle(stack)) return List.of();
        var result=new ArrayList<MobEffectInstance>();
        // Vanilla and every mod which keeps to its format: Spectrum, Reliquary and most others.
        stack.getOrDefault(DataComponents.POTION_CONTENTS,PotionContents.EMPTY).getAllEffects().forEach(result::add);
        if (result.isEmpty()) {
            var mod=BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace();
            try {
                switch (mod) {
                    case "ars_nouveau" -> flask(stack,result);
                    case "irons_spellbooks" -> add(result,call(stack.getItem(),"getMobEffect"));
                    case "botania" -> brew(stack,result);
                    case "elixirum" -> elixir(stack,result);
                    default -> {}
                }
            } catch (ReflectiveOperationException | LinkageError | ClassCastException e) {
                result.clear();
                if (BROKEN.add(mod)) com.mojang.logging.LogUtils.getLogger().warn("Cannot read the potions of {}",mod,e);
            }
        }
        var food=stack.get(DataComponents.FOOD);
        if (result.isEmpty() && food!=null) for (var bite:food.effects()) result.add(bite.effect());
        return result;
    }

    /** Ars Nouveau: a flask holds several sips of one potion, and its enchantment changes the effects. */
    private static void flask(ItemStack stack,List<MobEffectInstance> result) throws ReflectiveOperationException {
        for (var part:stack.getComponents()) {
            if (!part.value().getClass().getSimpleName().equals("MultiPotionContents")) continue;
            if ((int)call(part.value(),"charges")<=0) return;
            for (var effect:((PotionContents)call(part.value(),"contents")).getAllEffects())
                add(result,stack.getItem().getClass().getMethod("getEffectInstance",MobEffectInstance.class),stack.getItem(),effect);
        }
    }
    /** Botania: vials and flasks name a brew from its own registry. */
    private static void brew(ItemStack stack,List<MobEffectInstance> result) throws ReflectiveOperationException {
        var item=stack.getItem();
        var brew=open(item.getClass().getMethod("getBrew",ItemStack.class)).invoke(item,stack);
        if (brew==null) return;
        for (var effect:(Iterable<?>)open(brew.getClass().getMethod("getPotionEffects",ItemStack.class)).invoke(brew,stack)) add(result,effect);
    }
    /** Ars Elixirum: elixirs are made of essences. Newer versions list the effects, older ones build them one by one. */
    private static void elixir(ItemStack stack,List<MobEffectInstance> result) throws ReflectiveOperationException {
        for (var part:stack.getComponents()) {
            var contents=part.value();
            if (!contents.getClass().getSimpleName().endsWith("ElixirContents")) continue;
            for (var m:contents.getClass().getMethods()) if (m.getName().equals("forEachEffect") && m.getParameterCount()==1) {
                open(m).invoke(contents,(Consumer<Object>)effect -> add(result,effect));
                return;
            }
            for (var effect:(Iterable<?>)call(contents,"effects"))
                if (!(boolean)call(effect,"isWeak") && !(boolean)call(effect,"isPale")) add(result,call(effect,"instantiate"));
        }
    }

    private static Object call(Object on,String method) throws ReflectiveOperationException {
        return open(on.getClass().getMethod(method)).invoke(on);
    }
    /** A public method of an anonymous class still has to be opened first. */
    private static java.lang.reflect.Method open(java.lang.reflect.Method m) {
        m.setAccessible(true);
        return m;
    }
    private static void add(List<MobEffectInstance> result,java.lang.reflect.Method change,Object on,MobEffectInstance effect) throws ReflectiveOperationException {
        add(result,open(change).invoke(on,effect));
    }
    private static void add(List<MobEffectInstance> result,Object effect) { if (effect instanceof MobEffectInstance e) result.add(e); }
}
