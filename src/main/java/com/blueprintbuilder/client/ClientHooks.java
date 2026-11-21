package com.blueprintbuilder.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;

/** Entry points called from common code through {@code DistExecutor}, so the server never loads client classes. */
public final class ClientHooks {
    private ClientHooks() {
    }

    public static void openWandScreen(InteractionHand hand) {
        Minecraft.getInstance().setScreen(new WandScreen(hand));
    }
}
