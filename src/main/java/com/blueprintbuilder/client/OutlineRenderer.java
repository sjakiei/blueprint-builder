package com.blueprintbuilder.client;

import com.blueprintbuilder.BlueprintBuilder;
import com.blueprintbuilder.builder.BuildStatus;
import com.blueprintbuilder.builder.BuilderBlockEntity;
import com.blueprintbuilder.builder.BuilderTracker;
import com.blueprintbuilder.item.ArchitectsWandItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Draws the wand selection (outer + inner box) and the build area of every nearby builder. */
@Mod.EventBusSubscriber(modid = BlueprintBuilder.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class OutlineRenderer {
    private static final double BUILDER_RANGE_SQR = 160 * 160;

    private OutlineRenderer() {
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            return;
        }
        PoseStack pose = event.getPoseStack();
        Vec3 camera = event.getCamera().getPosition();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());

        pose.pushPose();
        pose.translate(-camera.x, -camera.y, -camera.z);
        renderWand(mc, pose, lines);
        renderBuilders(mc, pose, lines);
        pose.popPose();
        buffers.endBatch(RenderType.lines());
    }

    private static void renderWand(Minecraft mc, PoseStack pose, VertexConsumer lines) {
        ItemStack wand = mc.player.getItemInHand(InteractionHand.MAIN_HAND);
        if (!(wand.getItem() instanceof ArchitectsWandItem)) {
            wand = mc.player.getItemInHand(InteractionHand.OFF_HAND);
            if (!(wand.getItem() instanceof ArchitectsWandItem)) {
                return;
            }
        }

        BlockPos a;
        BlockPos b;
        ArchitectsWandItem.Selection selection = ArchitectsWandItem.getSelection(wand, mc.level);
        if (selection != null) {
            a = selection.a();
            b = selection.b();
        } else {
            a = ArchitectsWandItem.getPendingCorner(wand, mc.level);
            if (a == null) {
                return;
            }
            HitResult hit = mc.hitResult;
            b = hit instanceof BlockHitResult blockHit && hit.getType() == HitResult.Type.BLOCK ? blockHit.getBlockPos() : a;
        }

        int minX = Math.min(a.getX(), b.getX()), minY = Math.min(a.getY(), b.getY()), minZ = Math.min(a.getZ(), b.getZ());
        int maxX = Math.max(a.getX(), b.getX()) + 1, maxY = Math.max(a.getY(), b.getY()) + 1, maxZ = Math.max(a.getZ(), b.getZ()) + 1;
        box(pose, lines, new AABB(minX, minY, minZ, maxX, maxY, maxZ).inflate(0.01), 1.0F, 0.85F, 0.2F);

        int wall = ArchitectsWandItem.getWall(wand);
        int floor = ArchitectsWandItem.getFloor(wand);
        int ceiling = ArchitectsWandItem.getCeiling(wand);
        if (maxX - minX > 2 * wall && maxZ - minZ > 2 * wall && maxY - minY > floor + ceiling) {
            AABB inner = new AABB(minX + wall, minY + floor, minZ + wall, maxX - wall, maxY - ceiling, maxZ - wall);
            box(pose, lines, inner.deflate(0.01), 0.3F, 0.8F, 1.0F);
        }
    }

    private static void renderBuilders(Minecraft mc, PoseStack pose, VertexConsumer lines) {
        Vec3 eye = mc.player.position();
        for (BuilderBlockEntity builder : BuilderTracker.snapshot()) {
            if (builder.isRemoved() || builder.getLevel() != mc.level) {
                continue;
            }
            AABB area = builder.buildArea();
            if (area == null || builder.status() == BuildStatus.DONE || area.getCenter().distanceToSqr(eye) > BUILDER_RANGE_SQR) {
                continue;
            }
            float[] color = switch (builder.status()) {
                case BUILDING -> new float[]{0.3F, 1.0F, 0.4F};
                case BLOCKED, NO_PERMISSION -> new float[]{1.0F, 0.3F, 0.3F};
                case MISSING_MATERIALS, NOT_LOADED -> new float[]{1.0F, 0.6F, 0.1F};
                default -> new float[]{0.3F, 0.8F, 1.0F};
            };
            box(pose, lines, area.inflate(0.01), color[0], color[1], color[2]);
            for (BlockPos pos : builder.blocked()) {
                box(pose, lines, new AABB(pos).inflate(0.03), 1.0F, 0.1F, 0.1F);
            }
        }
    }

    private static void box(PoseStack pose, VertexConsumer lines, AABB box, float r, float g, float b) {
        LevelRenderer.renderLineBox(pose, lines, box, r, g, b, 1.0F);
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        BuilderTracker.clear();
    }
}
