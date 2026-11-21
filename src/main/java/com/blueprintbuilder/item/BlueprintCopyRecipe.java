package com.blueprintbuilder.item;

import com.blueprintbuilder.registry.ModRegistry;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/** Blueprint + Blank Blueprint = the original Blueprint stays in the grid and you get a copy. */
public class BlueprintCopyRecipe extends CustomRecipe {
    public BlueprintCopyRecipe(ResourceLocation id, CraftingBookCategory category) {
        super(id, category);
    }

    @Override
    public boolean matches(CraftingContainer container, Level level) {
        return findSource(container) >= 0;
    }

    /** Slot of the written blueprint when the grid holds exactly one written and one blank blueprint, else -1. */
    private static int findSource(CraftingContainer container) {
        int source = -1;
        int blanks = 0;
        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack stack = container.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            if (stack.is(ModRegistry.BLUEPRINT.get()) && BlueprintItem.size(stack) != null && source < 0) {
                source = i;
            } else if (stack.is(ModRegistry.BLANK_BLUEPRINT.get())) {
                blanks++;
            } else {
                return -1;
            }
        }
        return blanks == 1 ? source : -1;
    }

    @Override
    public ItemStack assemble(CraftingContainer container, RegistryAccess access) {
        int source = findSource(container);
        return source < 0 ? ItemStack.EMPTY : container.getItem(source).copyWithCount(1);
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingContainer container) {
        NonNullList<ItemStack> remaining = super.getRemainingItems(container);
        int source = findSource(container);
        if (source >= 0) {
            remaining.set(source, container.getItem(source).copyWithCount(1));
        }
        return remaining;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRegistry.BLUEPRINT_COPY.get();
    }
}
