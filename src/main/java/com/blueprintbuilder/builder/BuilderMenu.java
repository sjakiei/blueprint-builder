package com.blueprintbuilder.builder;

import com.blueprintbuilder.registry.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.SlotItemHandler;

import javax.annotation.Nullable;

public class BuilderMenu extends AbstractContainerMenu {
    public static final int BLUEPRINT_SLOT_X = 8;
    public static final int BLUEPRINT_SLOT_Y = 20;
    public static final int INVENTORY_Y = 158;

    private final BlockPos pos;
    private final ContainerLevelAccess access;
    @Nullable
    private final BuilderBlockEntity builder;

    /** Client side, opened from the server via {@code NetworkHooks.openScreen}. */
    public BuilderMenu(int id, Inventory playerInventory, FriendlyByteBuf buf) {
        this(id, playerInventory, buf.readBlockPos(), BuilderBlockEntity.createSlot(() -> {
        }), ContainerLevelAccess.NULL, null);
    }

    /** Server side. */
    public BuilderMenu(int id, Inventory playerInventory, BuilderBlockEntity builder) {
        this(id, playerInventory, builder.getBlockPos(), builder.inventory(),
                ContainerLevelAccess.create(builder.getLevel(), builder.getBlockPos()), builder);
    }

    private BuilderMenu(int id, Inventory playerInventory, BlockPos pos, IItemHandler slotHandler,
                        ContainerLevelAccess access, @Nullable BuilderBlockEntity builder) {
        super(ModRegistry.BUILDER_MENU.get(), id);
        this.pos = pos;
        this.access = access;
        this.builder = builder;

        addSlot(new SlotItemHandler(slotHandler, 0, BLUEPRINT_SLOT_X, BLUEPRINT_SLOT_Y));
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, INVENTORY_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInventory, col, 8 + col * 18, INVENTORY_Y + 58));
        }
    }

    public BlockPos pos() {
        return pos;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (builder != null) {
            builder.handleButton(id, player);
        }
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if (index == 0) {
            if (!moveItemStackTo(stack, 1, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else if (!moveItemStackTo(stack, 0, 1, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return original;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, ModRegistry.BUILDER.get());
    }
}
