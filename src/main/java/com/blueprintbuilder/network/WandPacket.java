package com.blueprintbuilder.network;

import com.blueprintbuilder.item.ArchitectsWandItem;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Sent by the wand UI: always stores the thickness settings, then optionally clears or saves the selection. */
public record WandPacket(InteractionHand hand, Action action, int wall, int floor, int ceiling, String name) {

    public enum Action {SETTINGS, CLEAR, SAVE}

    public void encode(FriendlyByteBuf buf) {
        buf.writeEnum(hand);
        buf.writeEnum(action);
        buf.writeVarInt(wall);
        buf.writeVarInt(floor);
        buf.writeVarInt(ceiling);
        buf.writeUtf(name, 64);
    }

    public static WandPacket decode(FriendlyByteBuf buf) {
        return new WandPacket(buf.readEnum(InteractionHand.class), buf.readEnum(Action.class),
                buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readUtf(64));
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer player = ctx.get().getSender();
        ctx.get().setPacketHandled(true);
        if (player == null) {
            return;
        }
        ItemStack wand = player.getItemInHand(hand);
        if (!(wand.getItem() instanceof ArchitectsWandItem)) {
            return;
        }
        ArchitectsWandItem.setThickness(wand, wall, floor, ceiling);
        switch (action) {
            case CLEAR -> ArchitectsWandItem.clearSelection(wand);
            case SAVE -> ArchitectsWandItem.capture(player, wand, name);
            case SETTINGS -> {
            }
        }
    }
}
