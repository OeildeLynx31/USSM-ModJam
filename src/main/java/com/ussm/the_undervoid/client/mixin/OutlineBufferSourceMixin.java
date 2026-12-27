package com.ussm.the_undervoid.client.mixin;

import com.ussm.the_undervoid.client.technique.fx.VeilFx;
import net.minecraft.client.renderer.OutlineBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(OutlineBufferSource.class)
abstract class OutlineBufferSourceMixin {
    @Shadow private int teamR;
    @Shadow private int teamG;
    @Shadow private int teamB;

    @Inject(method = "setColor", at = @At("TAIL"))
    private void undervoid$veilColor(int r, int g, int b, int a, CallbackInfo ci) {
        // dans le voile tout le monde en bleu pale, peu importe l'equipe
        if (VeilFx.viewing()) {
            teamR = 160;
            teamG = 215;
            teamB = 255;
        }
    }
}
