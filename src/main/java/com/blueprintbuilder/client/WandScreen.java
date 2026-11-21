package com.blueprintbuilder.client;

import com.blueprintbuilder.ServerConfig;
import com.blueprintbuilder.item.ArchitectsWandItem;
import com.blueprintbuilder.network.Network;
import com.blueprintbuilder.network.WandPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;

/** All wand settings in one place: wall / floor / ceiling thickness, name, clear and save. */
public class WandScreen extends Screen {
    private static final int PANEL_W = 220;
    private static final int PANEL_H = 190;
    private static final int TEXT = 0x404040;

    private final InteractionHand hand;
    private int wall;
    private int floor;
    private int ceiling;
    private int left;
    private int top;
    private EditBox nameBox;
    private Button saveButton;
    private boolean sent;

    public WandScreen(InteractionHand hand) {
        super(Component.translatable("screen.blueprintbuilder.wand"));
        this.hand = hand;
    }

    private ItemStack wand() {
        return minecraft.player.getItemInHand(hand);
    }

    @Override
    protected void init() {
        ItemStack wand = wand();
        if (!(wand.getItem() instanceof ArchitectsWandItem)) {
            onClose();
            return;
        }
        if (nameBox == null) {
            wall = ArchitectsWandItem.getWall(wand);
            floor = ArchitectsWandItem.getFloor(wand);
            ceiling = ArchitectsWandItem.getCeiling(wand);
        }
        left = (width - PANEL_W) / 2;
        top = (height - PANEL_H) / 2;

        addStepper(0, () -> wall, v -> wall = v);
        addStepper(1, () -> floor, v -> floor = v);
        addStepper(2, () -> ceiling, v -> ceiling = v);

        String oldName = nameBox == null ? "" : nameBox.getValue();
        nameBox = new EditBox(font, left + 60, top + 120, PANEL_W - 70, 18, Component.translatable("screen.blueprintbuilder.name"));
        nameBox.setMaxLength(32);
        nameBox.setValue(oldName);
        nameBox.setHint(Component.literal("Blueprint"));
        addRenderableWidget(nameBox);

        addRenderableWidget(Button.builder(Component.translatable("screen.blueprintbuilder.clear"), b -> send(WandPacket.Action.CLEAR))
                .bounds(left + 10, top + 148, 95, 20).build());
        saveButton = addRenderableWidget(Button.builder(Component.translatable("screen.blueprintbuilder.save"), b -> send(WandPacket.Action.SAVE))
                .bounds(left + PANEL_W - 105, top + 148, 95, 20).build());
    }

    private void addStepper(int row, java.util.function.IntSupplier get, java.util.function.IntConsumer set) {
        int y = top + 44 + row * 24;
        int max = ServerConfig.get(ServerConfig.MAX_THICKNESS);
        addRenderableWidget(Button.builder(Component.literal("-"), b -> set.accept(Math.max(1, get.getAsInt() - 1)))
                .bounds(left + 120, y, 20, 20).build());
        addRenderableWidget(Button.builder(Component.literal("+"), b -> set.accept(Math.min(max, get.getAsInt() + 1)))
                .bounds(left + 180, y, 20, 20).build());
    }

    @Override
    public void tick() {
        nameBox.tick();
        saveButton.active = problem() == null;
    }

    /** Why saving is not possible right now, or null. */
    @Nullable
    private Component problem() {
        ArchitectsWandItem.Selection selection = ArchitectsWandItem.getSelection(wand(), minecraft.level);
        if (selection == null) {
            return Component.translatable("screen.blueprintbuilder.no_selection");
        }
        int max = ServerConfig.get(ServerConfig.MAX_BLUEPRINT_SIZE);
        if (selection.sizeX() > max || selection.sizeY() > max || selection.sizeZ() > max) {
            return Component.translatable("message.blueprintbuilder.too_big", max);
        }
        if (!ArchitectsWandItem.hasBlank(minecraft.player)) {
            return Component.translatable("message.blueprintbuilder.no_blank");
        }
        return null;
    }

    private void send(WandPacket.Action action) {
        sent = true;
        Network.CHANNEL.sendToServer(new WandPacket(hand, action, wall, floor, ceiling, nameBox.getValue()));
        onClose();
    }

    @Override
    public void removed() {
        if (!sent && nameBox != null) {
            Network.CHANNEL.sendToServer(new WandPacket(hand, WandPacket.Action.SETTINGS, wall, floor, ceiling, ""));
        }
        super.removed();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        Panels.panel(g, left, top, PANEL_W, PANEL_H);
        g.drawString(font, title, left + (PANEL_W - font.width(title)) / 2, top + 8, TEXT, false);

        ArchitectsWandItem.Selection selection = ArchitectsWandItem.getSelection(wand(), minecraft.level);
        Component info = selection == null
                ? Component.translatable("screen.blueprintbuilder.no_selection")
                : Component.translatable("screen.blueprintbuilder.size", selection.sizeText());
        g.drawString(font, info, left + 10, top + 24, TEXT, false);

        String[] labels = {"screen.blueprintbuilder.walls", "screen.blueprintbuilder.floor", "screen.blueprintbuilder.ceiling"};
        int[] values = {wall, floor, ceiling};
        for (int row = 0; row < 3; row++) {
            int y = top + 44 + row * 24;
            g.drawString(font, Component.translatable(labels[row]), left + 10, y + 6, TEXT, false);
            String value = String.valueOf(values[row]);
            g.drawString(font, value, left + 160 - font.width(value) / 2, y + 6, TEXT, false);
        }
        g.drawString(font, Component.translatable("screen.blueprintbuilder.name"), left + 10, top + 125, TEXT, false);

        super.render(g, mouseX, mouseY, partialTick);

        Component problem = problem();
        if (problem != null) {
            g.drawString(font, problem, left + (PANEL_W - font.width(problem)) / 2, top + 175, 0xC03030, false);
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        // Don't close the screen with the inventory key while typing a name.
        if (nameBox.isFocused() && minecraft.options.keyInventory.matches(keyCode, scanCode)) {
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
