package dev.pyding.delirium.compat.jei;

import dev.pyding.delirium.client.screen.FieldView;
import dev.pyding.delirium.brewing.Infusion;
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
    @Override public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(new Category(registration.getJeiHelpers().getGuiHelper()));
    }
    @Override public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(POT.get(),TYPE);
    }
    @Override public void registerRecipes(IRecipeRegistration registration) {
        var recipes=new ArrayList<Batch>();
        for(var kind:Kind.values()) recipes.add(new Batch(kind.brew(),kind,null));
        recipes.add(new Batch(BELT.get(),null,null));
        for(var ritual:Infusion.values()) for(var k:Kind.values())
            recipes.add(new Batch(k.cap().asItem(),k,ritual));
        registration.addRecipes(TYPE,recipes);
    }

    private static final class Category implements IRecipeCategory<Batch> {
        private final IDrawable icon;
        Category(IGuiHelper gui) { icon=gui.createDrawableItemLike(POT.get()); }
        @Override public RecipeType<Batch> getRecipeType() { return TYPE; }
        @Override public Component getTitle() { return POT.get().getName(); }
        @Override public int getWidth() { return 160; }
        @Override public int getHeight() { return 86; }
        @Override public IDrawable getIcon() { return icon; }
        @Override public ResourceLocation getRegistryName(Batch batch) {
            if(batch.ritual!=null) return id("kettle/infusion/"+batch.ritual.weather.ordinal()+"/"+batch.potion.id());
            return id("kettle/"+(batch.potion==null?"belt":batch.potion.id()));
        }

        @Override public void setRecipe(IRecipeLayoutBuilder b,Batch batch,IFocusGroup focuses) {
            b.addInputSlot(3,3).setStandardSlotBackground().addItemStack(new ItemStack(Items.WATER_BUCKET));
            if(batch.ritual!=null) {
                for(int i=0;i<4;i++) input(b,i,new ItemStack(batch.ritual.ingredient(i)));
                input(b,4,new ItemStack(batch.output));
                b.addOutputSlot(138,30).setOutputSlotBackground().addItemStack(batch.ritual.apply(new ItemStack(batch.output)));
                return;
            }
            b.addOutputSlot(138,30).setOutputSlotBackground().addItemStack(new ItemStack(batch.output));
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
                    slots[i]=b.addInputSlot(47+22*i,30).setStandardSlotBackground().addItemStacks(variants);
                }
                b.createFocusLink(slots);
            } else {
                input(b,0,new ItemStack(k.cap()));
                for(int i=0;i<k.ingredientCount();i++) {
                    if(k.wool(i)) b.addInputSlot(25+22*i,30).setStandardSlotBackground().addIngredients(Ingredient.of(ItemTags.WOOL));
                    else input(b,i+1,new ItemStack(k.ingredient(i)));
                }
                b.addInputSlot(138,3).setStandardSlotBackground().addItemStack(new ItemStack(Items.GLASS_BOTTLE));
            }
        }
        private void input(IRecipeLayoutBuilder b,int index,ItemStack stack) {
            b.addInputSlot(3+22*index,30).setStandardSlotBackground().addItemStack(stack);
        }
        @Override public void draw(Batch batch,IRecipeSlotsView slots,GuiGraphics g,double mouseX,double mouseY) {
            var font=Minecraft.getInstance().font;
            g.drawString(font,tr("jei.hot"),24,7,0x493529,false);
            g.drawString(font,"→",113,34,0x61432c,false);
            for(int i=0;i<5;i++) g.drawString(font,""+(i+1),8+i*22,49,0x5e4430,false);
            int y=62;
            var note=batch.ritual==null?tr(batch.potion==null?"jei.belt":"jei.potion")
                :tr("ritual.jei",tr("field."+batch.ritual.weather.ordinal()+".sky"),Infusion.POWER,Infusion.RADIUS,Infusion.DURATION);
            for(var line:font.split(FieldView.marks(note),159)) {
                g.drawString(font,line,2,y,0x38332b,false);
                y+=10;
            }
        }
    }
}
