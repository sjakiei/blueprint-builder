package com.blueprintbuilder.client;

import com.blueprintbuilder.builder.BuildStatus;
import com.blueprintbuilder.builder.BuilderBlockEntity;
import com.blueprintbuilder.builder.BuilderMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Rotation;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

public class BuilderScreen extends AbstractContainerScreen<BuilderMenu> {
    private static final int TEXT = 0x404040;
    private static final int STATUS_Y = 108;

    private final List<Button> positionButtons = new ArrayList<>();
    private Button startButton;

    public BuilderScreen(BuilderMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        imageWidth = 176;
        imageHeight = 240;
        inventoryLabelY = BuilderMenu.INVENTORY_Y - 11;
    }

    @Nullable
    private BuilderBlockEntity builder() {
        return minecraft.level != null && minecraft.level.getBlockEntity(menu.pos()) instanceof BuilderBlockEntity b ? b : null;
    }

    @Override
    protected void init() {
        super.init();
        positionButtons.clear();
        // Movement pad: N/W/E/S as a cross, Up/Down beside it.
        move(Direction.NORTH, "N", 30, 44, 20);
        move(Direction.WEST, "W", 8, 64, 20);
        move(Direction.EAST, "E", 52, 64, 20);
        move(Direction.SOUTH, "S", 30, 84, 20);
        move(Direction.UP, Component.translatable("screen.blueprintbuilder.up").getString(), 80, 44, 34);
        move(Direction.DOWN, Component.translatable("screen.blueprintbuilder.down").getString(), 80, 84, 34);
        positionButtons.add(button(Component.translatable("screen.blueprintbuilder.rotate"), BuilderBlockEntity.BUTTON_ROTATE, 120, 44, 50));
        positionButtons.add(button(Component.translatable("screen.blueprintbuilder.mirror"), BuilderBlockEntity.BUTTON_MIRROR, 120, 64, 50));
        startButton = addRenderableWidget(Button.builder(Component.translatable("screen.blueprintbuilder.start"), b -> {
            BuilderBlockEntity builder = builder();
            boolean running = builder != null && (builder.status().isRunning() || builder.status() == BuildStatus.NO_PERMISSION);
            click(running ? BuilderBlockEntity.BUTTON_PAUSE : BuilderBlockEntity.BUTTON_START);
        }).bounds(leftPos + 120, topPos + 84, 50, 18).build());
    }

    private void move(Direction direction, String label, int x, int y, int w) {
        Button button = button(Component.literal(label), direction.get3DDataValue(), x, y, w);
        button.setTooltip(net.minecraft.client.gui.components.Tooltip.create(
                Component.translatable("screen.blueprintbuilder.move", Component.translatable("direction.blueprintbuilder." + direction.getName()))));
        positionButtons.add(button);
    }

    private Button button(Component label, int id, int x, int y, int w) {
        return addRenderableWidget(Button.builder(label, b -> click(id)).bounds(leftPos + x, topPos + y, w, 18).build());
    }

    private void click(int id) {
        if (minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
        }
    }

    @Override
    protected void containerTick() {
        BuilderBlockEntity builder = builder();
        boolean hasBlueprint = builder != null && builder.blueprintSize() != null;
        BuildStatus status = builder == null ? BuildStatus.IDLE : builder.status();
        for (Button button : positionButtons) {
            button.active = hasBlueprint && !status.isRunning();
        }
        boolean running = status.isRunning() || status == BuildStatus.NO_PERMISSION;
        startButton.active = hasBlueprint;
        startButton.setMessage(Component.translatable(running ? "screen.blueprintbuilder.pause"
                : status == BuildStatus.IDLE || status == BuildStatus.DONE ? "screen.blueprintbuilder.start" : "screen.blueprintbuilder.resume"));
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        Panels.panel(g, leftPos, topPos, imageWidth, imageHeight);
        Panels.slot(g, leftPos + BuilderMenu.BLUEPRINT_SLOT_X, topPos + BuilderMenu.BLUEPRINT_SLOT_Y);
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                Panels.slot(g, leftPos + 8 + col * 18, topPos + BuilderMenu.INVENTORY_Y + row * 18);
            }
        }
        for (int col = 0; col < 9; col++) {
            Panels.slot(g, leftPos + 8 + col * 18, topPos + BuilderMenu.INVENTORY_Y + 58);
        }
        // Status area
        g.fill(leftPos + 7, topPos + STATUS_Y - 3, leftPos + imageWidth - 7, topPos + STATUS_Y + 38, 0xFFB0B0B0);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, titleLabelX, titleLabelY, TEXT, false);
        g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, TEXT, false);

        BuilderBlockEntity builder = builder();
        int[] size = builder == null ? null : builder.blueprintSize();
        if (builder == null || size == null) {
            g.drawString(font, Component.translatable("screen.blueprintbuilder.insert"), 30, 25, 0x606060, false);
            return;
        }

        g.drawString(font, font.plainSubstrByWidth(builder.blueprintName(), 140), 30, 20, TEXT, false);
        int w = builder.placement().width(size[0], size[2]);
        int d = builder.placement().depth(size[0], size[2]);
        String turn = rotationText(builder.placement().rotation()) + (builder.placement().mirrored() ? ", mirrored" : "");
        g.drawString(font, w + " x " + size[1] + " x " + d + "  (" + turn + ")", 30, 30, 0x606060, false);

        renderStatus(g, builder, mouseX, mouseY);
    }

    private static String rotationText(Rotation rotation) {
        return switch (rotation) {
            case NONE -> "0°";
            case CLOCKWISE_90 -> "90°";
            case CLOCKWISE_180 -> "180°";
            case COUNTERCLOCKWISE_90 -> "270°";
        };
    }

    private void renderStatus(GuiGraphics g, BuilderBlockEntity builder, int mouseX, int mouseY) {
        BuildStatus status = builder.status();
        int total = Math.max(1, builder.total());
        int percent = status == BuildStatus.DONE ? 100 : builder.progress() * 100 / total;
        Component line = Component.empty().append(status.label()).append("  " + percent + "%  (" + builder.progress() + "/" + builder.total() + ")");
        g.drawString(font, line, 10, STATUS_Y, statusColor(status), false);

        int y = STATUS_Y + 12;
        switch (status) {
            case MISSING_MATERIALS -> {
                List<Item> missing = builder.missing();
                for (int i = 0; i < missing.size() && i < 9; i++) {
                    int x = 9 + i * 18;
                    ItemStack stack = new ItemStack(missing.get(i));
                    g.renderItem(stack, x, y);
                    if (isHovering(x, y, 16, 16, mouseX, mouseY)) {
                        g.renderTooltip(font, stack.getHoverName(), mouseX - leftPos, mouseY - topPos);
                    }
                }
                if (missing.size() > 9) {
                    g.drawString(font, "+" + (missing.size() - 9), 9 + 9 * 18 - 4, y + 4, TEXT, false);
                }
            }
            case BLOCKED, NO_PERMISSION -> {
                List<BlockPos> blocked = builder.blocked();
                if (!blocked.isEmpty()) {
                    String key = status == BuildStatus.BLOCKED ? "screen.blueprintbuilder.blocked_at" : "screen.blueprintbuilder.no_permission_at";
                    g.drawString(font, Component.translatable(key, blocked.get(0).toShortString()), 10, y, TEXT, false);
                    if (builder.blockedTotal() > 1) {
                        g.drawString(font, Component.translatable("screen.blueprintbuilder.more_blocked", builder.blockedTotal() - 1), 10, y + 11, TEXT, false);
                    }
                }
            }
            default -> g.drawString(font, Component.translatable("status.blueprintbuilder." + status.name().toLowerCase(java.util.Locale.ROOT) + ".hint"), 10, y, 0x606060, false);
        }
    }

    private static int statusColor(BuildStatus status) {
        return switch (status) {
            case BUILDING, DONE -> 0x207020;
            case BLOCKED, NO_PERMISSION -> 0xA02020;
            case MISSING_MATERIALS, NOT_LOADED -> 0xA06000;
            default -> TEXT;
        };
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
    }
}
