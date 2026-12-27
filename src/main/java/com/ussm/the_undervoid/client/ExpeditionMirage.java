package com.ussm.the_undervoid.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.ArrayList;
import java.util.List;

final class ExpeditionMirage {
    private final List<MirageBlock> props = new ArrayList<>();
    private final RemotePlayer copy;
    private final BlockPos barrel;
    private final Vec3 drift;
    private int watched;
    private boolean turned;
    private boolean watcher;
    private List<Vec3> replay;

    private ExpeditionMirage(LocalPlayer viewer, BlockPos feet, Direction across, boolean camp, boolean self) {
        ClientLevel world = viewer.clientLevel;
        var others = world.players().stream().filter(p -> p != viewer && p.isAlive() && !p.isSpectator()
                && !p.isInvisibleTo(viewer) && p.distanceToSqr(viewer) < 32 * 32).toList();
        AbstractClientPlayer original = self || others.isEmpty() ? viewer : others.get(world.random.nextInt(others.size()));
        copy = new RemotePlayer(world, original.getGameProfile()) {
            @Override
            public boolean isModelPartShown(PlayerModelPart part) {
                return original.isModelPartShown(part);
            }
        };
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot != EquipmentSlot.BODY) copy.setItemSlot(slot, original.getItemBySlot(slot).copy());
        }
        barrel = camp ? feet.relative(across) : null;
        if (camp) {
            BlockState wood = Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, across.getOpposite());
            props.add(new MirageBlock(barrel, wood, 12));
            props.add(new MirageBlock(barrel.above(), Blocks.LANTERN.defaultBlockState(), 15));
            BlockPos roll = feet.relative(across.getOpposite());
            if (MirageBlock.clear(world, roll)) {
                props.add(new MirageBlock(roll, Blocks.GRAY_CARPET.defaultBlockState(), 9));
                BlockPos end = roll.relative(viewer.getDirection());
                if (MirageBlock.clear(world, end)) props.add(new MirageBlock(end, Blocks.RED_CARPET.defaultBlockState(), 8));
            }
            copy.setPose(Pose.CROUCHING);
            copy.setShiftKeyDown(true);
        }
        float initialYaw = across.toYRot();
        drift = !camp && MirageBlock.clear(world, feet.relative(across)) ? Vec3.atLowerCornerOf(across.getNormal()).scale(0.066) : Vec3.ZERO;
        copy.moveTo(Vec3.atBottomCenterOf(feet), initialYaw, camp ? 28 : 0);
        copy.yHeadRot = copy.yHeadRotO = copy.yBodyRot = copy.yBodyRotO = initialYaw;
    }

    static ExpeditionMirage find(LocalPlayer viewer, Vec3 forward, int side, boolean camp) {
        ClientLevel world = viewer.clientLevel;
        int range = Mth.clamp((int) (UndervoidFog.fogEnd() * 0.63f), 5, camp ? 12 : 9);
        for (int i = 0; i < 20; i++) {
            int sign = (i & 1) == 0 ? side : -side;
            float angle = camp ? 0.16f + i % 6 * 0.06f : 0.47f + i % 6 * 0.05f;
            Vec3 offset = forward.yRot(angle * sign).scale(Math.max(5, range - i / 4));
            BlockPos center = BlockPos.containing(viewer.position().add(offset));
            Direction across = sign > 0 ? viewer.getDirection().getClockWise() : viewer.getDirection().getCounterClockWise();
            for (int y : new int[]{0, -1, 1, -2, 2, -3}) {
                BlockPos feet = center.above(y);
                if (!MirageBlock.clear(world, feet) || (camp && !MirageBlock.clear(world, feet.relative(across)))) continue;
                if (world.clip(new ClipContext(viewer.getEyePosition(), Vec3.atCenterOf(feet.above()),
                        ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, viewer)).getType() == HitResult.Type.MISS) {
                    return new ExpeditionMirage(viewer, feet, across, camp, false);
                }
            }
        }
        return null;
    }

    static ExpeditionMirage memory(LocalPlayer player, List<Vec3> route) {
        for (int i = 0; i + 10 < route.size(); i++) {
            Vec3 point = route.get(i);
            double distance = player.distanceToSqr(point);
            if (distance < 16 || distance > 196 || point.subtract(player.position()).normalize().dot(player.getLookAngle()) < 0.4) continue;
            if (!MirageBlock.clear(player.clientLevel, BlockPos.containing(point))) continue;
            if (player.level().clip(new ClipContext(player.getEyePosition(), point.add(0,1.4,0),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getType() != HitResult.Type.MISS) continue;
            var flash = new ExpeditionMirage(player, BlockPos.containing(point), player.getDirection(), false, true);
            flash.replay = List.copyOf(route.subList(i, Math.min(i+30,route.size())));
            return flash;
        }
        return null;
    }

    void watch() {
        watcher = true;
        turned = true;
    }

    boolean isCopy(Object entity) {
        return copy == entity;
    }

    boolean tick(LocalPlayer viewer, int age) {
        boolean camp = barrel != null;
        Vec3 point = camp ? Vec3.atCenterOf(barrel) : copy.position();
        Vec3 toCopy = copy.getEyePosition().subtract(viewer.getEyePosition());
        double gaze = toCopy.normalize().dot(viewer.getLookAngle());
        if (gaze > 0.955) watched++;
        if (watcher && age > 12 && gaze < 0.25) return false;
        if (age == 2) OppressionEffects.play(camp ? SoundEvents.BARREL_OPEN : SoundEvents.GRAVEL_STEP, point, 0.7f, 0.93f);
        if (camp && age == 31) OppressionEffects.play(SoundEvents.ITEM_PICKUP, point, 0.32f, 0.94f);
        if (viewer.distanceToSqr(point) < 16 || toCopy.lengthSqr() < 12 || toCopy.lengthSqr() > 900
                || (age > 16 && gaze < 0.05) || !watcher && watched >= (camp ? 56 : 12)
                || !viewer.level().isEmptyBlock(copy.blockPosition())
                || props.stream().anyMatch(prop -> !viewer.level().isEmptyBlock(prop.pos()))) {
            if (camp) OppressionEffects.play(SoundEvents.BARREL_CLOSE, point, 0.55f, 0.84f);
            return false;
        }
        copy.tickCount++;
        copy.yHeadRotO = copy.yHeadRot;
        copy.yBodyRotO = copy.yBodyRot;
        copy.xRotO = copy.getXRot();
        copy.xo = copy.getX();
        copy.yo = copy.getY();
        copy.zo = copy.getZ();
        turned |= watched >= (camp ? 13 : 3) || age >= (camp ? 64 : 23);
        if (replay != null) {
            int frame = age / 3;
            if (frame + 1 >= replay.size()) return false;
            Vec3 next = replay.get(frame).lerp(replay.get(frame+1), (age%3)/3.0);
            if (copy.distanceToSqr(next) > 4 || !viewer.level().isEmptyBlock(BlockPos.containing(next))) return false;
            copy.walkAnimation.update((float)Math.min(0.7,copy.position().distanceTo(next)*3),0.4f);
            copy.setPos(next);
            return true;
        }
        boolean walk = !turned && drift != Vec3.ZERO && age < 16;
        if (walk) copy.setPos(copy.position().add(drift));
        copy.walkAnimation.update(walk ? 0.48f : 0f, 0.4f);
        if (turned) {
            float yaw = (float) Math.toDegrees(Math.atan2(toCopy.x, -toCopy.z));
            copy.yHeadRot = Mth.approachDegrees(copy.yHeadRot, yaw, 17);
            copy.yBodyRot = Mth.approachDegrees(copy.yBodyRot, yaw, 4);
            copy.setXRot(Mth.approach(copy.getXRot(), 0, 6));
        }
        return true;
    }

    void render(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        Vec3 camera = event.getCamera().getPosition();
        var buffers = mc.renderBuffers().bufferSource();
        var pose = event.getPoseStack();
        for (MirageBlock prop : props) prop.render(event);
        var dispatcher = mc.getEntityRenderDispatcher();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 pos = copy.getPosition(partial).subtract(camera);
        int light = watcher ? 0 : dispatcher.getPackedLightCoords(copy, partial);
        if (barrel != null) light = LightTexture.pack(Math.max(10, LightTexture.block(light)), LightTexture.sky(light));
        dispatcher.render(copy, pos.x, pos.y, pos.z, copy.getYRot(), partial, pose, buffers, light);
        buffers.endBatch();
    }
}
