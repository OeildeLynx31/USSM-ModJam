package com.ussm.the_undervoid.client.mixin;

import com.ussm.the_undervoid.block.entity.AshHeartBlockEntity;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.CampfireSmokeParticle;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CampfireSmokeParticle.class)
abstract class CampfireSmokeParticleMixin extends TextureSheetParticle {
    @Unique
    private BlockPos undervoid$origin;
    @Unique
    private boolean undervoid$drawnIn;

    protected CampfireSmokeParticleMixin(ClientLevel level, double x, double y, double z) {
        super(level, x, y, z);
    }

    @Inject(method = "<init>", at = @At("RETURN"))
    private void undervoid$rememberOrigin(ClientLevel level, double x, double y, double z,
                                          double dx, double dy, double dz, boolean signal, CallbackInfo ci) {
        undervoid$origin = BlockPos.containing(x, y, z);
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void undervoid$followRitual(CallbackInfo ci) {
        Vec3 target = AshHeartBlockEntity.findSmokeTarget(level, undervoid$origin);
        if (target == null) {
            if (undervoid$drawnIn) {
                remove();
                ci.cancel();
            }
            return;
        }

        undervoid$drawnIn = true;
        hasPhysics = false;
        double dx = target.x - x;
        double dy = target.y - y;
        double dz = target.z - z;
        double speed = Math.min(0.35, 0.65 / Math.max(1.0, Math.sqrt(dx * dx + dy * dy + dz * dz)));
        xd = dx * speed;
        yd = dy * speed;
        zd = dz * speed;
    }
}
