package com.blueprintbuilder.network;

import com.blueprintbuilder.BlueprintBuilder;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

/**
 * Only the wand needs a custom packet. The builder GUI buttons use vanilla's container button packet
 * ({@code AbstractContainerMenu#clickMenuButton}), which already checks that the player has the builder open.
 */
public final class Network {
    private static final String VERSION = "1";

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(BlueprintBuilder.MOD_ID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

    private Network() {
    }

    public static void register() {
        CHANNEL.messageBuilder(WandPacket.class, 0, NetworkDirection.PLAY_TO_SERVER)
                .encoder(WandPacket::encode)
                .decoder(WandPacket::decode)
                .consumerMainThread(WandPacket::handle)
                .add();
    }
}
