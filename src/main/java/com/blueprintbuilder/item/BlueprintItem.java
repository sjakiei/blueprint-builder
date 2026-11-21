package com.blueprintbuilder.item;

import com.blueprintbuilder.blueprint.Blueprint;
import com.blueprintbuilder.registry.ModRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/** Holds a captured {@link Blueprint} in its NBT under {@code "Blueprint"}. Never used up by building. */
public class BlueprintItem extends Item {
    private static final String KEY = "Blueprint";

    public BlueprintItem(Properties properties) {
        super(properties);
    }

    public static ItemStack create(Blueprint blueprint) {
        ItemStack stack = new ItemStack(ModRegistry.BLUEPRINT.get());
        stack.getOrCreateTag().put(KEY, blueprint.save());
        return stack;
    }

    @Nullable
    public static Blueprint read(ItemStack stack) {
        CompoundTag data = data(stack);
        return data == null ? null : Blueprint.load(data);
    }

    @Nullable
    private static CompoundTag data(ItemStack stack) {
        if (!(stack.getItem() instanceof BlueprintItem) || stack.getTag() == null || !stack.getTag().contains(KEY, Tag.TAG_COMPOUND)) {
            return null;
        }
        return stack.getTag().getCompound(KEY);
    }

    public static String name(ItemStack stack) {
        CompoundTag data = data(stack);
        return data == null ? "" : data.getString("Name");
    }

    /** {sizeX, sizeY, sizeZ} without decoding the whole blueprint, or null. */
    @Nullable
    public static int[] size(ItemStack stack) {
        CompoundTag data = data(stack);
        if (data == null) {
            return null;
        }
        int[] size = data.getIntArray("Size");
        return size.length == 3 ? size : null;
    }

    @Override
    public Component getName(ItemStack stack) {
        String name = name(stack);
        return name.isEmpty() ? super.getName(stack) : Component.translatable("item.blueprintbuilder.blueprint.named", name);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        CompoundTag data = data(stack);
        if (data == null) {
            tooltip.add(Component.translatable("tooltip.blueprintbuilder.empty").withStyle(ChatFormatting.RED));
            return;
        }
        int[] size = data.getIntArray("Size");
        int[] shell = data.getIntArray("Shell");
        if (size.length == 3) {
            tooltip.add(Component.translatable("tooltip.blueprintbuilder.size", size[0], size[1], size[2]).withStyle(ChatFormatting.GRAY));
        }
        tooltip.add(Component.translatable("tooltip.blueprintbuilder.blocks", data.getInt("Blocks")).withStyle(ChatFormatting.GRAY));
        if (shell.length == 3) {
            tooltip.add(Component.translatable("tooltip.blueprintbuilder.shell", shell[0], shell[1], shell[2]).withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return false;
    }
}
