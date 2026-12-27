package com.ussm.the_undervoid.client.mixin;

import com.ussm.the_undervoid.client.technique.fx.MirrorClonesFx;
import com.ussm.the_undervoid.client.technique.fx.VeilFx;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
abstract class EntitySprintParticleMixin {
    // en gros pas de particules quand il court dans le voile sinon on le suit a la trace, et pareil avec les clones vu qu'eux en font pas
    @Inject(method = "canSpawnSprintParticle", at = @At("HEAD"), cancellable = true)
    private void undervoid$noSprintParticles(CallbackInfoReturnable<Boolean> cir) {
        Entity self = (Entity) (Object) this;
        if (self.level().isClientSide && (VeilFx.veiled(self) || MirrorClonesFx.hasClones(self))) cir.setReturnValue(false);
    }
}
