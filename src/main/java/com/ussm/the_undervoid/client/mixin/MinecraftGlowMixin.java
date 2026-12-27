package com.ussm.the_undervoid.client.mixin;

import com.ussm.the_undervoid.client.technique.fx.VeilFx;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
abstract class MinecraftGlowMixin {
    @Inject(method = "shouldEntityAppearGlowing", at = @At("HEAD"), cancellable = true)
    private void undervoid$glowInVeil(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (VeilFx.glows(entity)) {
            cir.setReturnValue(true);
        }
    }
}
