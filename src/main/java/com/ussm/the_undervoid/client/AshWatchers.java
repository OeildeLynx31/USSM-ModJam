package com.ussm.the_undervoid.client;

import com.ussm.the_undervoid.item.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.ArrayList;
import java.util.List;

final class AshWatchers {
    private final List<RemotePlayer> figures = new ArrayList<>(3);
    private boolean appeared;

    void clear() {
        figures.clear();
        appeared = false;
    }

    boolean contains(Object entity) {
        return figures.contains(entity);
    }

    void tick(LocalPlayer player, int age) {
        if (age < 384 || age >= 658) {
            clear();
            return;
        }
        if (!appeared) {
            appeared = true;
            Vec3 forward = Vec3.directionFromRotation(0, player.getYRot());
            float distance = Mth.clamp(UndervoidFog.fogEnd() / OppressionEffects.fogFactor() * 0.70f, 6, 16);
            place(player, forward, distance, 0.07f);
            place(player, forward, distance + 1, -0.29f);
            place(player, forward, distance + 0.6f, 0.42f);
        }
        figures.removeIf(figure -> figure.distanceToSqr(player) < 14 || figure.distanceToSqr(player) > 1024
                || !player.level().isEmptyBlock(figure.blockPosition()));
        for (int i = 0; i < figures.size(); i++) {
            RemotePlayer figure = figures.get(i);
            figure.tickCount++;
            figure.yHeadRotO = figure.yHeadRot;
            figure.yBodyRotO = figure.yBodyRot;
            figure.xRotO = figure.getXRot();
            if (age < 486 + 8 * i) continue;
            float yaw = (float) Math.toDegrees(Math.atan2(figure.getX() - player.getX(), player.getZ() - figure.getZ()));
            figure.yHeadRot = Mth.approachDegrees(figure.yHeadRot, yaw, 27);
            figure.yBodyRot = Mth.approachDegrees(figure.yBodyRot, yaw, 5);
            figure.setXRot(Mth.approach(figure.getXRot(), 0, 7));
        }
    }

    private void place(LocalPlayer viewer, Vec3 forward, float distance, float angle) {
        var world = viewer.clientLevel;
        for (int attempt = 0; attempt < 5; attempt++) {
            Vec3 offset = forward.yRot(angle + (attempt % 2 == 0 ? 1 : -1) * attempt * 0.043f).scale(distance);
            BlockPos center = BlockPos.containing(viewer.position().add(offset));
            for (int dy : new int[]{0, -1, 1, -2, 2}) {
                BlockPos pos = center.above(dy);
                if (!MirageBlock.clear(world, pos)) continue;
                Vec3 feet = Vec3.atBottomCenterOf(pos);
                if (figures.stream().anyMatch(figure -> figure.distanceToSqr(feet) < 4)) continue;
                if (world.clip(new ClipContext(viewer.getEyePosition(), feet.add(0, 1.55, 0),
                        ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, viewer)).getType() != HitResult.Type.MISS) continue;
                RemotePlayer figure = new RemotePlayer(world, viewer.getGameProfile());
                figure.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.HAZMAT_MASK.get()));
                figure.setItemSlot(EquipmentSlot.CHEST, new ItemStack(ModItems.HAZMAT_SUIT.get()));
                figure.setItemSlot(EquipmentSlot.LEGS, new ItemStack(ModItems.HAZMAT_LEGGINGS.get()));
                figure.setItemSlot(EquipmentSlot.FEET, new ItemStack(ModItems.HAZMAT_BOOTS.get()));
                float yaw = viewer.getYRot() + angle * 95;
                figure.moveTo(feet, yaw, 21);
                figure.yHeadRot = figure.yHeadRotO = figure.yBodyRot = figure.yBodyRotO = yaw;
                figures.add(figure);
                return;
            }
        }
    }

    void render(RenderLevelStageEvent event) {
        if (figures.isEmpty()) return;
        var mc = Minecraft.getInstance();
        var buffers = mc.renderBuffers().bufferSource();
        var dispatcher = mc.getEntityRenderDispatcher();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        for (RemotePlayer figure : figures) {
            Vec3 pos = figure.position().subtract(event.getCamera().getPosition());
            dispatcher.render(figure, pos.x, pos.y, pos.z, figure.getYRot(), partial,
                    event.getPoseStack(), buffers, dispatcher.getPackedLightCoords(figure, partial));
        }
        buffers.endBatch();
    }
}
