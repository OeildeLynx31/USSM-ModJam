package com.ussm.the_undervoid.client.technique.fx;

import com.ussm.the_undervoid.UnderVoidMod;
import com.ussm.the_undervoid.client.technique.TechniqueFx;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent;

import java.util.HashSet;
import java.util.Set;

@EventBusSubscriber(modid = UnderVoidMod.MODID, value = Dist.CLIENT)
public class EarthStrikeFx implements TechniqueFx {
    private static int shakeStart = -1000;
    private static int shakeLength = 1;
    private static float shakePower;
    private static final Set<Integer> STOPPED = new HashSet<>();

    @Override
    public void start(Player player, int stage) {
        boolean me = player == Minecraft.getInstance().player;
        if (stage == 2) {
            STOPPED.add(player.getId());
        } else if (stage == 0) {
            STOPPED.remove(player.getId());
            if (me) shake(1.0f, 5);
        } else if (stage == 1) {
            float side = player.getMainArm() == HumanoidArm.RIGHT ? 1f : -1f;
            BladeStormFx.addArc(player, side * 2.2f, 1.6f, 2.5f, 0.45f, 1.1f, 1.05f, 6, 1.25f);
            if (me) shake(1.8f, 7);
        }
    }

    @Override
    public int animationTicks() {
        return 17;
    }

    @Override
    public boolean animate(PlayerModel<?> model, Player player, float age) {
        if (STOPPED.contains(player.getId())) return false;
        boolean right = player.getMainArm() == HumanoidArm.RIGHT;
        float side = right ? 1f : -1f;
        ModelPart arm = right ? model.rightArm : model.leftArm;
        ModelPart other = right ? model.leftArm : model.rightArm;
        ModelPart leg = right ? model.rightLeg : model.leftLeg;
        ModelPart otherLeg = right ? model.leftLeg : model.rightLeg;

        if (age < 6f) {
            // coup de pied dans le sol
            float k = Mth.sin(age / 6f * Mth.PI);
            BladeStormFx.pose(leg, k, -1.35f, 0f, side * 0.1f);
            BladeStormFx.pose(otherLeg, k, 0.25f, 0f, 0f);
            BladeStormFx.pose(arm, k, 0.55f, 0f, side * 0.25f);
            BladeStormFx.pose(other, k, -0.6f, 0f, -side * 0.55f);
        } else if (age < 9.5f) {
            // on lève le katana
            float k = Mth.clamp((age - 6f) / 3f, 0f, 1f);
            k = k * k * (3f - 2f * k);
            BladeStormFx.pose(arm, k, -2.8f, side * 0.35f, -side * 0.3f);
            BladeStormFx.pose(other, k, -0.7f, side * 0.3f, 0f);
            model.body.yRot = side * 0.3f * k;
        } else {
            // et paf
            float t = Mth.clamp((age - 9.5f) / 2f, 0f, 1f);
            t = t * t * (3f - 2f * t);
            float w = 1f - Mth.clamp((age - 12f) / 5f, 0f, 1f);
            BladeStormFx.pose(arm, w, Mth.lerp(t, -2.8f, -0.7f), side * Mth.lerp(t, 0.35f, -0.6f), -side * 0.3f * (1f - t));
            BladeStormFx.pose(other, w, Mth.lerp(t, -0.7f, -0.4f), side * 0.3f * (1f - t), -side * 0.2f * t);
            model.body.yRot = side * Mth.lerp(t, 0.3f, -0.35f) * w;
        }
        return true;
    }

    public static void shake(float power, int ticks) {
        Minecraft mc = Minecraft.getInstance();
        int now = mc.levelRenderer.getTicks();
        float left = now - shakeStart < shakeLength ? shakePower * (1f - (float) (now - shakeStart) / shakeLength) : 0f;
        if (power < left) return;
        shakeStart = now;
        shakeLength = Math.max(1, ticks);
        shakePower = power;
    }

    @SubscribeEvent
    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        float t = mc.levelRenderer.getTicks() + (float) event.getPartialTick() - shakeStart;
        if (t < 0 || t > shakeLength) return;
        float k = 1f - t / shakeLength;
        float amp = shakePower * k * k * mc.options.screenEffectScale().get().floatValue();
        event.setPitch(event.getPitch() + amp * Mth.sin(t * 4.1f));
        event.setYaw(event.getYaw() + amp * 0.6f * Mth.sin(t * 3.3f + 1f));
        event.setRoll(event.getRoll() + amp * 0.8f * Mth.sin(t * 2.7f + 2f));
    }
}
