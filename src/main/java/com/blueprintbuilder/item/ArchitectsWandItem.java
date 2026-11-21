package com.blueprintbuilder.item;

import com.blueprintbuilder.ServerConfig;
import com.blueprintbuilder.blueprint.BlockRules;
import com.blueprintbuilder.blueprint.Blueprint;
import com.blueprintbuilder.blueprint.ShellShape;
import com.blueprintbuilder.client.ClientHooks;
import com.blueprintbuilder.registry.ModRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Right-click two diagonally opposite blocks to select a box, shift+right-click to open the wand UI.
 * Selection and settings live in the wand's own NBT, so every wand remembers its own thickness settings.
 */
public class ArchitectsWandItem extends Item {
    private static final String CORNER_1 = "Corner1";
    private static final String CORNER_2 = "Corner2";
    private static final String DIMENSION = "Dimension";
    private static final String WALL = "Wall";
    private static final String FLOOR = "Floor";
    private static final String CEILING = "Ceiling";

    public ArchitectsWandItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        if (player.isShiftKeyDown()) {
            openScreen(context.getLevel(), context.getHand());
            return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
        }
        if (!context.getLevel().isClientSide) {
            ItemStack stack = context.getItemInHand();
            BlockPos pos = context.getClickedPos();
            String dimension = context.getLevel().dimension().location().toString();
            CompoundTag tag = stack.getOrCreateTag();
            boolean startNew = !tag.contains(CORNER_1) || tag.contains(CORNER_2) || !dimension.equals(tag.getString(DIMENSION));
            if (startNew) {
                tag.putLong(CORNER_1, pos.asLong());
                tag.remove(CORNER_2);
                tag.putString(DIMENSION, dimension);
                player.displayClientMessage(Component.translatable("message.blueprintbuilder.corner1", pos.toShortString()), true);
            } else {
                tag.putLong(CORNER_2, pos.asLong());
                Selection selection = getSelection(stack, context.getLevel());
                player.displayClientMessage(Component.translatable("message.blueprintbuilder.corner2", pos.toShortString(),
                        selection == null ? "?" : selection.sizeText()), true);
            }
            context.getLevel().playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.3F, startNew ? 1.2F : 1.6F);
        }
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            openScreen(level, hand);
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        return InteractionResultHolder.pass(stack);
    }

    private static void openScreen(Level level, InteractionHand hand) {
        if (level.isClientSide) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.openWandScreen(hand));
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.blueprintbuilder.architects_wand.tooltip").withStyle(ChatFormatting.GRAY));
        Selection selection = level == null ? null : getSelection(stack, level);
        if (selection != null) {
            tooltip.add(Component.translatable("tooltip.blueprintbuilder.selection", selection.sizeText()).withStyle(ChatFormatting.AQUA));
        }
    }

    // --- selection & settings -----------------------------------------------------------------------------------

    /** A finished two-corner selection in {@code level}'s dimension, or null. */
    @Nullable
    public static Selection getSelection(ItemStack stack, Level level) {
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(CORNER_1, Tag.TAG_LONG) || !tag.contains(CORNER_2, Tag.TAG_LONG)) {
            return null;
        }
        if (!level.dimension().location().toString().equals(tag.getString(DIMENSION))) {
            return null;
        }
        return new Selection(BlockPos.of(tag.getLong(CORNER_1)), BlockPos.of(tag.getLong(CORNER_2)));
    }

    /** First corner when only one is set (the outline then follows the crosshair), else null. */
    @Nullable
    public static BlockPos getPendingCorner(ItemStack stack, Level level) {
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(CORNER_1, Tag.TAG_LONG) || tag.contains(CORNER_2)
                || !level.dimension().location().toString().equals(tag.getString(DIMENSION))) {
            return null;
        }
        return BlockPos.of(tag.getLong(CORNER_1));
    }

    public static int getWall(ItemStack stack) {
        return getThickness(stack, WALL);
    }

    public static int getFloor(ItemStack stack) {
        return getThickness(stack, FLOOR);
    }

    public static int getCeiling(ItemStack stack) {
        return getThickness(stack, CEILING);
    }

    private static int getThickness(ItemStack stack, String key) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.contains(key) ? tag.getInt(key) : 1;
    }

    public static void setThickness(ItemStack stack, int wall, int floor, int ceiling) {
        int max = ServerConfig.get(ServerConfig.MAX_THICKNESS);
        CompoundTag tag = stack.getOrCreateTag();
        tag.putInt(WALL, clamp(wall, max));
        tag.putInt(FLOOR, clamp(floor, max));
        tag.putInt(CEILING, clamp(ceiling, max));
    }

    private static int clamp(int value, int max) {
        return Math.max(1, Math.min(max, value));
    }

    public static void clearSelection(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag != null) {
            tag.remove(CORNER_1);
            tag.remove(CORNER_2);
            tag.remove(DIMENSION);
        }
    }

    /** Server side: turns the selection into a blueprint item, using up one Blank Blueprint. */
    public static void capture(ServerPlayer player, ItemStack wand, String name) {
        Level level = player.level();
        Selection selection = getSelection(wand, level);
        if (selection == null) {
            player.displayClientMessage(Component.translatable("message.blueprintbuilder.no_selection").withStyle(ChatFormatting.RED), true);
            return;
        }
        int max = ServerConfig.get(ServerConfig.MAX_BLUEPRINT_SIZE);
        if (selection.sizeX() > max || selection.sizeY() > max || selection.sizeZ() > max) {
            player.displayClientMessage(Component.translatable("message.blueprintbuilder.too_big", max).withStyle(ChatFormatting.RED), true);
            return;
        }
        if (!level.hasChunksAt(selection.min(), selection.max())) {
            player.displayClientMessage(Component.translatable("message.blueprintbuilder.not_loaded").withStyle(ChatFormatting.RED), true);
            return;
        }
        if (!player.getAbilities().instabuild && !consumeBlank(player)) {
            player.displayClientMessage(Component.translatable("message.blueprintbuilder.no_blank").withStyle(ChatFormatting.RED), true);
            return;
        }

        ShellShape shape = new ShellShape(selection.sizeX(), selection.sizeY(), selection.sizeZ(),
                getWall(wand), getFloor(wand), getCeiling(wand));
        BlockPos min = selection.min();
        String cleanName = name == null || name.isBlank() ? "Blueprint" : name.strip();
        if (cleanName.length() > 32) {
            cleanName = cleanName.substring(0, 32);
        }
        Blueprint blueprint = Blueprint.capture(cleanName, shape,
                rel -> BlockRules.normalizeForCapture(level.getBlockState(min.offset(rel))));

        ItemStack result = BlueprintItem.create(blueprint);
        if (!player.getInventory().add(result)) {
            player.drop(result, false);
        }
        clearSelection(wand);
        level.playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0F, 1.0F);
        player.displayClientMessage(Component.translatable("message.blueprintbuilder.saved", cleanName, blueprint.blockCount()), true);
    }

    private static boolean consumeBlank(Player player) {
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.is(ModRegistry.BLANK_BLUEPRINT.get())) {
                stack.shrink(1);
                return true;
            }
        }
        return false;
    }

    public static boolean hasBlank(Player player) {
        return player.getAbilities().instabuild || player.getInventory().contains(new ItemStack(ModRegistry.BLANK_BLUEPRINT.get()));
    }

    public record Selection(BlockPos a, BlockPos b) {
        public BlockPos min() {
            return new BlockPos(Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()));
        }

        public BlockPos max() {
            return new BlockPos(Math.max(a.getX(), b.getX()), Math.max(a.getY(), b.getY()), Math.max(a.getZ(), b.getZ()));
        }

        public int sizeX() {
            return Math.abs(a.getX() - b.getX()) + 1;
        }

        public int sizeY() {
            return Math.abs(a.getY() - b.getY()) + 1;
        }

        public int sizeZ() {
            return Math.abs(a.getZ() - b.getZ()) + 1;
        }

        public String sizeText() {
            return sizeX() + " x " + sizeY() + " x " + sizeZ();
        }
    }
}
