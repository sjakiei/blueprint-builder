package com.blueprintbuilder.registry;

import com.blueprintbuilder.BlueprintBuilder;
import com.blueprintbuilder.builder.BuilderBlock;
import com.blueprintbuilder.builder.BuilderBlockEntity;
import com.blueprintbuilder.builder.BuilderMenu;
import com.blueprintbuilder.item.ArchitectsWandItem;
import com.blueprintbuilder.item.BlueprintCopyRecipe;
import com.blueprintbuilder.item.BlueprintItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModRegistry {
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, BlueprintBuilder.MOD_ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, BlueprintBuilder.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, BlueprintBuilder.MOD_ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES, BlueprintBuilder.MOD_ID);
    private static final DeferredRegister<RecipeSerializer<?>> RECIPES = DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS, BlueprintBuilder.MOD_ID);

    public static final RegistryObject<Block> BUILDER = BLOCKS.register("blueprint_builder",
            () -> new BuilderBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLUE)
                    .strength(3.5F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)));

    public static final RegistryObject<Item> BUILDER_ITEM = ITEMS.register("blueprint_builder",
            () -> new BlockItem(BUILDER.get(), new Item.Properties()));
    public static final RegistryObject<Item> ARCHITECTS_WAND = ITEMS.register("architects_wand",
            () -> new ArchitectsWandItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> BLANK_BLUEPRINT = ITEMS.register("blank_blueprint",
            () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> BLUEPRINT = ITEMS.register("blueprint",
            () -> new BlueprintItem(new Item.Properties().stacksTo(1)));

    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<BuilderBlockEntity>> BUILDER_BE = BLOCK_ENTITIES.register("blueprint_builder",
            () -> BlockEntityType.Builder.of(BuilderBlockEntity::new, BUILDER.get()).build(null));

    public static final RegistryObject<MenuType<BuilderMenu>> BUILDER_MENU = MENUS.register("blueprint_builder",
            () -> IForgeMenuType.create(BuilderMenu::new));

    public static final RegistryObject<RecipeSerializer<BlueprintCopyRecipe>> BLUEPRINT_COPY = RECIPES.register("blueprint_copy",
            () -> new SimpleCraftingRecipeSerializer<>(BlueprintCopyRecipe::new));

    /** Blocks the builder may build over (air always counts as free). Editable with a datapack. */
    public static final TagKey<Block> FREE_TO_REPLACE = TagKey.create(Registries.BLOCK,
            new ResourceLocation(BlueprintBuilder.MOD_ID, "free_to_replace"));

    private ModRegistry() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        MENUS.register(modBus);
        RECIPES.register(modBus);
    }
}
