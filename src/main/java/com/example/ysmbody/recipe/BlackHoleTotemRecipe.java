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

public class BlackHoleTotemRecipe extends CustomRecipe {
    public BlackHoleTotemRecipe(CraftingBookCategory category) {
        super(category);
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        if (input.width() != 3 || input.height() != 3) {
            return false;
        }
        for (int i = 0; i < 9; i++) {
            ItemStack stack = input.getItem(i);
            if (i == 4) {
                if (!stack.is(Items.TOTEM_OF_UNDYING)) return false;
            } else {
                if (!stack.is(Items.OBSIDIAN)) return false;
            }
        }
        return true;
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        return new ItemStack(YsmBodyMod.BLACK_HOLE_TOTEM.get());
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width >= 3 && height >= 3;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return YsmBodyMod.BLACK_HOLE_TOTEM_RECIPE.get();
    }
}
