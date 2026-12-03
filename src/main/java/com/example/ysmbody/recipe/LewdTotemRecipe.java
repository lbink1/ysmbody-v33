package com.example.ysmbody.recipe;

import com.example.ysmbody.YsmBodyMod;
import com.example.ysmbody.item.AphrodisiacCharmItem;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

public class LewdTotemRecipe extends CustomRecipe {
    public LewdTotemRecipe(CraftingBookCategory category) {
        super(category);
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        boolean hasCharm = false;
        boolean hasTotem = false;
        int totalItems = 0;

        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (stack.isEmpty()) continue;
            totalItems++;
            if (stack.getItem() instanceof AphrodisiacCharmItem && !hasCharm) {
                hasCharm = true;
            } else if (stack.is(Items.TOTEM_OF_UNDYING) && !hasTotem) {
                hasTotem = true;
            } else {
                return false;
            }
        }
        return totalItems == 2 && hasCharm && hasTotem;
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        return new ItemStack(YsmBodyMod.LEWD_TOTEM.get());
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return YsmBodyMod.LEWD_TOTEM_RECIPE.get();
    }
}
