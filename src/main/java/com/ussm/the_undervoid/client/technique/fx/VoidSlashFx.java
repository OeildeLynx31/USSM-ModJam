package com.ussm.the_undervoid.client.technique.fx;

import com.ussm.the_undervoid.client.technique.TechniqueFx;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;

public class VoidSlashFx implements TechniqueFx {
    @Override
    public void start(Player player, int stage) {
        player.level().playLocalSound(player.getX(), player.getEyeY(), player.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.0f, 0.65f, false);
    }

    @Override
    public int animationTicks() {
        return 12;
    }

    // bras armé a droite puis grand balayage jusqu'a gauche, le corps suit
    @Override
    public boolean animate(PlayerModel<?> model, Player player, float age) {
        float weight;
        if (age < 1.5f) {
            weight = smooth(age / 1.5f);
        } else {
            weight = 1f - smooth(Mth.clamp((age - 6f) / 5f, 0f, 1f));
        }
        if (weight <= 0f) return false;

        float sweep = smooth(Mth.clamp((age - 1.5f) / 2f, 0f, 1f));
        boolean left = player.getMainArm() == HumanoidArm.LEFT;
        float m = left ? -1f : 1f;
        ModelPart mainArm = left ? model.leftArm : model.rightArm;
        ModelPart otherArm = left ? model.rightArm : model.leftArm;

        pose(mainArm, weight, -1.45f, Mth.lerp(sweep, 1.0f, -1.1f) * m, -0.25f * m);
        pose(otherArm, weight, -0.2f, 0f, Mth.lerp(sweep, -0.2f, -0.55f) * m);
        pose(model.body, weight, 0.1f, Mth.lerp(sweep, 0.45f, -0.5f) * m, 0f);
        pose(left ? model.leftLeg : model.rightLeg, weight, -0.35f, 0f, 0.05f * m);
        pose(left ? model.rightLeg : model.leftLeg, weight, 0.3f, 0f, -0.05f * m);
        return true;
    }

    static void pose(ModelPart part, float k, float x, float y, float z) {
        part.xRot = Mth.lerp(k, part.xRot, x);
        part.yRot = Mth.lerp(k, part.yRot, y);
        part.zRot = Mth.lerp(k, part.zRot, z);
    }

    private static float smooth(float x) {
        return x * x * (3f - 2f * x);
    }
}
