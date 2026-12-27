package com.ussm.the_undervoid.client;

import com.ussm.the_undervoid.block.ModBlocks;
import com.ussm.the_undervoid.oppression.OppressionSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

final class ForestStalker {
    private final RemotePlayer shade;
    private final boolean brief;
    private Vec3 cover, lean;
    private float exposure;
    private int retreat, watched;

    ForestStalker(LocalPlayer player, boolean brief) {
        this.brief = brief;
        shade = new RemotePlayer(player.clientLevel, player.getGameProfile());
    }

    private boolean visible(LocalPlayer p, Vec3 point) {
        return p.level().clip(new ClipContext(p.getEyePosition(), point.add(0, 1.5, 0),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS;
    }

    private boolean hide(LocalPlayer p, int age) {
        int radius = brief ? 7 : Math.max(4, 9 - age / 210);
        var base = p.blockPosition();
        var view = p.getLookAngle();
        for (int i = 0; i < 80; i++) {
            double angle = p.getRandom().nextDouble() * Math.PI * 2;
            var at = base.offset(Mth.floor(Math.cos(angle) * radius), 0, Mth.floor(Math.sin(angle) * radius));
            for (int dy = -2; dy <= 2; dy++) {
                var trunk = at.above(dy);
                var state = p.level().getBlockState(trunk.above());
                if (!state.is(ModBlocks.VOID_LOG.get()) && !state.is(BlockTags.LOGS)) continue;
                Vec3 delta = Vec3.atCenterOf(trunk).subtract(p.position());
                var back = Direction.getNearest(delta.x, 0, delta.z);
                var feet = trunk.relative(back);
                if (!MirageBlock.clear(p.clientLevel, feet)) continue;
                var point = Vec3.atBottomCenterOf(feet);
                if (visible(p, point) || brief && delta.normalize().dot(view) < 0.4) continue;
                for (var side : new Direction[]{back.getClockWise(), back.getCounterClockWise()}) {
                    if (!MirageBlock.clear(p.clientLevel, feet.relative(side))) continue;
                    Vec3 peek = point.add(Vec3.atLowerCornerOf(side.getNormal()).scale(0.82));
                    if (!visible(p, peek)) continue;
                    cover = point;
                    lean = peek;
                    exposure = 0;
                    shade.moveTo(point, 0, 0);
                    OppressionEffects.play(OppressionSounds.SPLINTER.get(), point, 0.52f, 0.82f);
                    return true;
                }
            }
        }
        return false;
    }

    boolean tick(LocalPlayer p, int age) {
        if (cover == null) {
            if (age == 1 || age % 20 == 0) hide(p, age);
            return cover != null || age < (brief ? 50 : 160);
        }
        if (p.distanceToSqr(cover) < 4 || !p.level().isEmptyBlock(BlockPos.containing(cover))) {
            cover = null;
            return !brief;
        }
        double gaze = p.getLookAngle().dot(lean.subtract(p.position()).normalize());
        if (gaze > 0.948 && exposure > 0.35f || p.distanceToSqr(cover) < 10) {
            retreat = 32;
            watched++;
        }
        exposure = Mth.approach(exposure, retreat > 0 ? 0 : 1, retreat > 0 ? 0.16f : 0.04f);
        if (retreat > 0) retreat--;
        if (brief && watched > 0 && exposure == 0) return false;
        if (!brief && age % 24 == 0 && (p.distanceToSqr(cover) > 160 || gaze < 0.1 && age % 96 == 0)) {
            if (!hide(p, age) && p.distanceToSqr(cover) > 200) cover = null;
            return true;
        }
        Vec3 pos = cover.lerp(lean, exposure);
        shade.xo = shade.getX();
        shade.yo = shade.getY();
        shade.zo = shade.getZ();
        shade.setPos(pos);
        shade.tickCount++;
        float yaw = (float)Math.toDegrees(Math.atan2(pos.x - p.getX(), p.getZ() - pos.z));
        shade.yHeadRot = shade.yHeadRotO = shade.yBodyRot = shade.yBodyRotO = yaw;
        return true;
    }

    boolean owns(Object entity) { return entity == shade; }

    void render(RenderLevelStageEvent event) {
        if (cover == null) return;
        var mc = Minecraft.getInstance();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var offset = shade.getPosition(partial).subtract(event.getCamera().getPosition());
        var buffers = mc.renderBuffers().bufferSource();
        mc.getEntityRenderDispatcher().render(shade, offset.x, offset.y, offset.z, shade.yBodyRot, partial,
                event.getPoseStack(), buffers, 0);
        buffers.endBatch();
    }
}
