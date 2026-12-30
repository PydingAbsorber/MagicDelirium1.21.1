package dev.pyding.delirium.brewing;

import java.util.*;
import net.minecraft.core.registries.*;
import net.minecraft.tags.*;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.PotionUtils;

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
        result.addAll(PotionUtils.getMobEffects(stack));
        if (result.isEmpty()) {
            var mod=BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace();
            try {
                switch (mod) {
                    case "ars_nouveau" -> flask(stack,result);
                    case "irons_spellbooks" -> add(result,call(stack.getItem(),"getMobEffect"));
                    case "botania" -> brew(stack,result);
                    default -> {}
                }
            } catch (ReflectiveOperationException | LinkageError | ClassCastException e) {
                result.clear();
                if (BROKEN.add(mod)) com.mojang.logging.LogUtils.getLogger().warn("Cannot read the potions of {}",mod,e);
            }
        }
        var food=stack.getItem().getFoodProperties(stack,null);
        if (result.isEmpty() && food!=null) for (var bite:food.getEffects()) result.add(bite.getFirst());
        return result;
    }

    /** Ars Nouveau: a flask holds several sips of one potion, and its enchantment changes the effects. */
    private static void flask(ItemStack stack,List<MobEffectInstance> result) throws ReflectiveOperationException {
        for (Class<?> type=stack.getItem().getClass();type!=null;type=type.getSuperclass()) for (var part:type.getDeclaredClasses()) {
            if (!part.getSimpleName().equals("FlaskData")) continue;
            var data=part.getConstructor(ItemStack.class).newInstance(stack);
            if ((int)call(data,"getCount")<=0) return;
            for (var effect:(Iterable<?>)call(call(data,"getPotion"),"fullEffects"))
                add(result,open(stack.getItem().getClass().getMethod("getEffectInstance",MobEffectInstance.class)).invoke(stack.getItem(),effect));
            return;
        }
    }
    /** Botania: vials and flasks name a brew from its own registry. */
    private static void brew(ItemStack stack,List<MobEffectInstance> result) throws ReflectiveOperationException {
        var item=stack.getItem();
        var brew=open(item.getClass().getMethod("getBrew",ItemStack.class)).invoke(item,stack);
        if (brew==null) return;
        for (var effect:(Iterable<?>)open(brew.getClass().getMethod("getPotionEffects",ItemStack.class)).invoke(brew,stack)) add(result,effect);
    }
    private static Object call(Object on,String method) throws ReflectiveOperationException {
        return open(on.getClass().getMethod(method)).invoke(on);
    }
    /** A public method of an anonymous class still has to be opened first. */
    private static java.lang.reflect.Method open(java.lang.reflect.Method m) {
        m.setAccessible(true);
        return m;
    }
    private static void add(List<MobEffectInstance> result,Object effect) { if (effect instanceof MobEffectInstance e) result.add(e); }
}
