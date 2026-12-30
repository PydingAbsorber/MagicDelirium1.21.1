package dev.pyding.delirium.compat.jei;

import dev.pyding.delirium.client.screen.FieldView;
import dev.pyding.delirium.brewing.Infusion;
import dev.pyding.delirium.brewing.Kettle;
import dev.pyding.delirium.item.Hat;
import dev.pyding.delirium.mushroom.Kind;
import java.util.*;
import mezz.jei.api.*;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.*;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.Ingredient;

import static dev.pyding.delirium.MagicDelirium.*;

@JeiPlugin
public final class KettleJei implements IModPlugin {
    record Batch(Item output,Kind potion,Infusion ritual) {}
    static final RecipeType<Batch> TYPE=RecipeType.create(ID,"kettle",Batch.class);

    @Override public ResourceLocation getPluginUid() { return id("jei"); }
    @Override public void registerItemSubtypes(ISubtypeRegistration registration) {
        registration.registerSubtypeInterpreter(HAT.get(),(stack,context) -> {
            var kind=Hat.kind(stack);
            return kind==null?mezz.jei.api.ingredients.subtypes.IIngredientSubtypeInterpreter.NONE:kind.id();
        });
    }
    @Override public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(new Category(registration.getJeiHelpers().getGuiHelper()));
    }
    @Override public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(new ItemStack(POT.get()),TYPE);
    }
    @Override public void registerRecipes(IRecipeRegistration registration) {
        var recipes=new ArrayList<Batch>();
        for(var kind:Kind.values()) recipes.add(new Batch(kind.brew(),kind,null));
        recipes.add(new Batch(BELT.get(),null,null));
        for(var ritual:Infusion.values()) for(var k:Kind.values())
            recipes.add(new Batch(k.cap().asItem(),k,ritual));
        recipes.add(new Batch(HAT.get(),null,null));
        for(var k:Kind.values()) recipes.add(new Batch(HAT.get(),k,null));
        registration.addRecipes(TYPE,recipes);
    }

    private static final class Category implements IRecipeCategory<Batch> {
        private final IDrawable icon,background,slot;
        Category(IGuiHelper gui) {
            icon=gui.createDrawableItemStack(new ItemStack(POT.get()));
            background=gui.createBlankDrawable(getWidth(),getHeight());
            slot=gui.getSlotDrawable();
        }
        @Override public IDrawable getBackground() { return background; }
        @Override public RecipeType<Batch> getRecipeType() { return TYPE; }
        @Override public Component getTitle() { return POT.get().getName(); }
        @Override public int getWidth() { return 160; }
        @Override public int getHeight() { return 86; }
        @Override public IDrawable getIcon() { return icon; }
        @Override public ResourceLocation getRegistryName(Batch batch) {
            if(batch.ritual!=null) return id("kettle/infusion/"+batch.ritual.weather.ordinal()+"/"+batch.potion.id());
            if(batch.output==HAT.get()) return id("kettle/hat"+(batch.potion==null?"":"/"+batch.potion.id()));
            return id("kettle/"+(batch.potion==null?"belt":batch.potion.id()));
        }

        @Override public void setRecipe(IRecipeLayoutBuilder b,Batch batch,IFocusGroup focuses) {
            b.addSlot(RecipeIngredientRole.INPUT,3,3).setBackground(slot,-1,-1).addItemStack(new ItemStack(Items.WATER_BUCKET));
            if(batch.ritual!=null) {
                for(int i=0;i<4;i++) input(b,i,new ItemStack(batch.ritual.ingredient(i)));
                input(b,4,new ItemStack(batch.output));
                b.addSlot(RecipeIngredientRole.OUTPUT,138,30).setBackground(slot,-1,-1).addItemStack(batch.ritual.apply(new ItemStack(batch.output)));
                return;
            }
            if(batch.output==HAT.get()) { hat(b,batch.potion); return; }
            b.addSlot(RecipeIngredientRole.OUTPUT,138,30).setBackground(slot,-1,-1).addItemStack(new ItemStack(batch.output));
            var k=batch.potion;
            if(k==null) {
                input(b,0,new ItemStack(Items.LEATHER,16));
                input(b,1,new ItemStack(Items.STRING,8));
                // Keep the three examples distinct even when JEI filters by an input.
                var kinds=Kind.values();
                var slots=new mezz.jei.api.gui.builder.IRecipeSlotBuilder[3];
                for(int i=0;i<3;i++) {
                    var variants=new ArrayList<ItemStack>();
                    for(int n=0;n<kinds.length;n++) variants.add(new ItemStack(kinds[(n+i)%kinds.length].cap()));
                    slots[i]=b.addSlot(RecipeIngredientRole.INPUT,47+22*i,30).setBackground(slot,-1,-1).addItemStacks(variants);
                }
                b.createFocusLink(slots);
            } else {
                input(b,0,new ItemStack(k.cap()));
                for(int i=0;i<k.ingredientCount();i++) {
                    if(k.wool(i)) b.addSlot(RecipeIngredientRole.INPUT,25+22*i,30).setBackground(slot,-1,-1).addIngredients(Ingredient.of(ItemTags.WOOL));
                    else input(b,i+1,new ItemStack(k.ingredient(i)));
                }
                b.addSlot(RecipeIngredientRole.INPUT,138,3).setBackground(slot,-1,-1).addItemStack(new ItemStack(Items.GLASS_BOTTLE));
            }
        }
        private void hat(IRecipeLayoutBuilder b,Kind charm) {
            var plain=new ItemStack(HAT.get());
            b.addSlot(RecipeIngredientRole.OUTPUT,138,30).setBackground(slot,-1,-1).addItemStack(charm==null?plain:Hat.infuse(plain,charm));
            if(charm!=null) {
                input(b,0,plain);
                input(b,1,new ItemStack(charm.cap(),Kettle.CHARM_CAPS));
                input(b,2,new ItemStack(charm.brew()));
                return;
            }
            input(b,0,new ItemStack(Items.LEATHER_HELMET));
            input(b,1,new ItemStack(Items.RED_MUSHROOM_BLOCK,Kettle.HAT_BLOCKS));
            input(b,2,new ItemStack(Items.SLIME_BALL,Kettle.HAT_SLIME));
            b.addSlot(RecipeIngredientRole.INPUT,69,30).setBackground(slot,-1,-1).addItemStacks(
                Arrays.stream(Kind.values()).map(k->new ItemStack(k.cap(),Kettle.HAT_CAPS)).toList());
        }
        private void input(IRecipeLayoutBuilder b,int index,ItemStack stack) {
            b.addSlot(RecipeIngredientRole.INPUT,3+22*index,30).setBackground(slot,-1,-1).addItemStack(stack);
        }
        @Override public void draw(Batch batch,IRecipeSlotsView slots,GuiGraphics g,double mouseX,double mouseY) {
            var font=Minecraft.getInstance().font;
            g.drawString(font,tr("jei.hot"),24,7,0x493529,false);
            g.drawString(font,"→",113,34,0x61432c,false);
            boolean hat=batch.output==HAT.get();
            for(int i=0;i<(!hat?5:batch.potion==null?4:3);i++) g.drawString(font,""+(i+1),8+i*22,49,0x5e4430,false);
            int y=62;
            int least=batch.potion==null?Kettle.HAT_STATS:Kettle.CHARM_STATS;
            var note=hat?tr(batch.potion==null?"jei.hat":"jei.charm",least,least,least):batch.ritual==null?tr(batch.potion==null?"jei.belt":"jei.potion")
                :tr("ritual.jei",tr("field."+batch.ritual.weather.ordinal()+".sky"),Infusion.POWER,Infusion.RADIUS,Infusion.DURATION);
            for(var line:font.split(FieldView.marks(note),159)) {
                g.drawString(font,line,2,y,0x38332b,false);
                y+=10;
            }
        }
    }
}
