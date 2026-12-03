package com.example.ysmbody.recipe;

import com.example.ysmbody.YsmBodyMod;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

public class WonderTotemRecipe extends CustomRecipe {
    public WonderTotemRecipe(CraftingBookCategory category) {
        super(category);
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        boolean hasHead = false;
        boolean hasTotem = false;
        int totalItems = 0;

        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (stack.isEmpty()) continue;
            totalItems++;
            if (stack.is(Items.PLAYER_HEAD) && !hasHead) {
                hasHead = true;
            } else if (stack.is(Items.TOTEM_OF_UNDYING) && !hasTotem) {
                hasTotem = true;
            } else {
                return false;
            }
        }
        return totalItems == 2 && hasHead && hasTotem;
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        return new ItemStack(YsmBodyMod.WONDER_TOTEM.get());
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return YsmBodyMod.WONDER_TOTEM_RECIPE.get();
    }
}
