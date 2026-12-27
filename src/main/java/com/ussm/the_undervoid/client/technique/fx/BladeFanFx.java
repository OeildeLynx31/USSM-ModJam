package com.ussm.the_undervoid.client.technique.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.ussm.the_undervoid.UnderVoidMod;
import com.ussm.the_undervoid.client.technique.TechniqueFx;
import com.ussm.the_undervoid.item.custom.KatanaItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;

// le katana qui tourne comme une helice. en 3e perso on cache le vrai katana (trop grand) et on dessine le notre
@EventBusSubscriber(modid = UnderVoidMod.MODID, value = Dist.CLIENT)
public class BladeFanFx implements TechniqueFx {
    public static final int DURATION = 40;
    private static final float SPIN = 75f; // degres par tick
    // la poignée dans le modele katana_in_hand
    private static final float GRIP_X = 13f / 16f - 0.5f, GRIP_Y = 2f / 16f - 0.5f, GRIP_Z = 0.25f / 16f - 0.5f;
    private static final float BLADE = 1.06f;
    private static final float BLADE_ANGLE = (float) Math.atan2(12.5, -11.5);

    // id du joueur -> tickCount au debut
    private static final Map<Integer, Integer> FANS = new HashMap<>();
    private static final Map<Integer, Integer> FLASH = new HashMap<>();

    @Override
    public void start(Player player, int stage) {
        if (stage == 0) {
            FANS.put(player.getId(), player.tickCount);
        } else if (stage == 1) {
            FANS.remove(player.getId());
        } else if (stage == 2) {
            FLASH.put(player.getId(), player.tickCount);
            if (player == Minecraft.getInstance().player) EarthStrikeFx.shake(0.6f, 4);
        }
    }

    @Override
    public int animationTicks() {
        return DURATION + 2;
    }

    @Override
    public boolean animate(PlayerModel<?> model, Player player, float age) {
        if (!FANS.containsKey(player.getId())) return false;
        boolean right = player.getMainArm() == HumanoidArm.RIGHT;
        float side = right ? 1f : -1f;
        float w = Mth.clamp(age / 2f, 0f, 1f) * (1f - Mth.clamp((age - DURATION) / 2f, 0f, 1f));
        // bras tendu la ou on regarde, l'autre en garde
        BladeStormFx.pose(right ? model.rightArm : model.leftArm, w, -Mth.HALF_PI + model.head.xRot, model.head.yRot - side * 0.15f, 0f);
        BladeStormFx.pose(right ? model.leftArm : model.rightArm, w, -0.9f + model.head.xRot * 0.5f, model.head.yRot + side * 0.45f, side * 0.1f);
        return true;
    }

    private static float age(Player player, float partialTick) {
        Integer start = FANS.get(player.getId());
        if (start == null) return -1f;
        float age = player.tickCount + partialTick - start;
        return age < 0 || age > DURATION + 1 ? -1f : age;
    }

    private static float flash(Player player, float partialTick) {
        Integer at = FLASH.get(player.getId());
        if (at == null) return 0f;
        float t = player.tickCount + partialTick - at;
        return t < 0 || t > 6 ? 0f : 1f - t / 6f;
    }

    private static Player hiddenFrom;
    private static ItemStack hidden = ItemStack.EMPTY;
    private static int hiddenSlot;

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onRenderPlayerPre(RenderPlayerEvent.Pre event) {
        Player player = event.getEntity();
        if (age(player, event.getPartialTick()) < 0 || player.isSleeping() || player.isFallFlying() || player.isVisuallySwimming()) return;
        Inventory inv = player.getInventory();
        if (!KatanaItem.isKatana(inv.getSelected())) return;
        restore();
        hiddenFrom = player;
        hiddenSlot = inv.selected;
        hidden = inv.getSelected();
        inv.items.set(hiddenSlot, ItemStack.EMPTY);
    }

    @SubscribeEvent
    public static void onRenderPlayerPost(RenderPlayerEvent.Post event) {
        Player player = event.getEntity();
        if (hiddenFrom != player) return;
        ItemStack katana = hidden;
        restore();

        float pt = event.getPartialTick();
        PlayerModel<AbstractClientPlayer> model = event.getRenderer().getModel();
        HumanoidArm arm = player.getMainArm();
        float side = arm == HumanoidArm.RIGHT ? 1f : -1f;
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        // sinon le katana est pas sur la main
        float scale = player.getScale();
        pose.scale(scale, scale, scale);
        pose.mulPose(Axis.YP.rotationDegrees(180f - Mth.rotLerp(pt, player.yBodyRotO, player.yBodyRot)));
        pose.scale(-1f, -1f, 1f);
        pose.scale(0.9375f, 0.9375f, 0.9375f);
        pose.translate(0f, -1.501f, 0f);
        model.translateToHand(arm, pose);
        pose.translate(-side / 16f, 10.5f / 16f, 0f);
        pose.mulPose(Axis.XP.rotationDegrees(90f));
        drawFan(pose, event.getMultiBufferSource(), age(player, pt), flash(player, pt), side, 1.2f, event.getPackedLight(), katana, player);
        pose.popPose();
    }

    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || event.getHand() != InteractionHand.MAIN_HAND) return;
        float age = age(player, event.getPartialTick());
        if (age < 0 || !KatanaItem.isKatana(event.getItemStack())) return;
        event.setCanceled(true);

        float side = player.getMainArm() == HumanoidArm.RIGHT ? 1f : -1f;
        float grow = grow(age);
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        float shake = 0.006f * grow;
        pose.translate(0.34f * side + shake * Mth.sin(age * 2.7f), -0.62f + 0.22f * grow + shake * Mth.sin(age * 3.3f), -0.95f);
        pose.mulPose(Axis.XP.rotationDegrees(-8f));
        pose.mulPose(Axis.YP.rotationDegrees(-10f * side));
        drawFan(pose, event.getMultiBufferSource(), age, flash(player, event.getPartialTick()), side, 0.62f, event.getPackedLight(), event.getItemStack(), player);
        pose.popPose();
    }

    private static float grow(float age) {
        return Mth.clamp(age / 3f, 0f, 1f) * (1f - Mth.clamp((age - DURATION + 3f) / 3f, 0f, 1f));
    }

    private static void drawFan(PoseStack pose, MultiBufferSource buffers, float age, float flash, float side, float size,
                                int light, ItemStack katana, Player player) {
        if (age < 0) return;
        float grow = grow(age);
        pose.pushPose();
        // ca accelere au debut
        float spin = (age < 4f ? age * age / 8f : age - 2f) * SPIN * side;
        glow(pose.last().pose(), buffers.getBuffer(RenderType.dragonRays()), BLADE * size, grow, flash, side, spin * Mth.DEG_TO_RAD, age);
        pose.mulPose(Axis.ZP.rotationDegrees(spin));
        pose.scale(size, size, size);
        pose.translate(-GRIP_X, -GRIP_Y, -GRIP_Z);
        Minecraft.getInstance().getItemRenderer().renderStatic(katana, ItemDisplayContext.NONE, light, OverlayTexture.NO_OVERLAY,
                pose, buffers, player.level(), player.getId());
        pose.popPose();
    }

    private static void glow(Matrix4f m, VertexConsumer c, float radius, float grow, float flash, float side, float spin, float age) {
        if (grow <= 0.01f) return;
        float rad = radius * (0.35f + 0.65f * grow);
        float fill = (0.08f + 0.3f * flash) * grow;
        float rim = (0.5f + 0.5f * flash) * grow;
        int seg = 40;
        for (int i = 0; i < seg; i++) {
            float a0 = Mth.TWO_PI * i / seg, a1 = Mth.TWO_PI * (i + 1) / seg;
            Vec3 c0 = point(a0, 1f), c1 = point(a1, 1f);
            BladeStormFx.quad(c, m, c0.scale(rad * 0.2f), 0f, c0.scale(rad * 0.8f), fill, c1.scale(rad * 0.8f), fill, c1.scale(rad * 0.2f), 0f, 0.5f, 0.8f, 1f);
            BladeStormFx.quad(c, m, c0.scale(rad * 0.8f), fill, c0.scale(rad * 0.97f), fill * 1.8f, c1.scale(rad * 0.97f), fill * 1.8f, c1.scale(rad * 0.8f), fill, 0.55f, 0.85f, 1f);
            BladeStormFx.quad(c, m, c0.scale(rad * 0.97f), 0f, c0.scale(rad), rim, c1.scale(rad), rim, c1.scale(rad * 0.97f), 0f, 0.92f, 0.98f, 1f);
            BladeStormFx.quad(c, m, c0.scale(rad), rim * 0.45f, c0.scale(rad * 1.12f), 0f, c1.scale(rad * 1.12f), 0f, c1.scale(rad), rim * 0.45f, 0.45f, 0.8f, 1f);
        }

        // des tourbillons qui tournent moins vite que la lame, ca fait ventilo
        for (int k = 0; k < 3; k++) {
            float r = rad * (0.5f + 0.15f * k);
            float start = spin * 0.55f + k * Mth.TWO_PI / 3f;
            int steps = 10;
            for (int i = 0; i < steps; i++) {
                float t0 = (float) i / steps, t1 = (float) (i + 1) / steps;
                float a0 = start - side * 1.1f * t0, a1 = start - side * 1.1f * t1;
                float al0 = 0.45f * grow * (1f - t0), al1 = 0.45f * grow * (1f - t1);
                BladeStormFx.quad(c, m, point(a0, r - 0.02f * radius), al0, point(a0, r + 0.02f * radius), al0,
                        point(a1, r + 0.02f * radius), al1, point(a1, r - 0.02f * radius), al1, 0.8f, 0.93f, 1f);
            }
        }

        for (int k = 1; k <= 5; k++) {
            float a = BLADE_ANGLE + spin - side * k * 0.32f;
            float alpha = 0.5f * grow * (1f - k / 6f);
            Vec3 dir = point(a, 1f), across = point(a + Mth.HALF_PI, 1f);
            Vec3 base = dir.scale(rad * 0.12f), tip = dir.scale(rad * 0.98f);
            float wBase = 0.045f * radius, wTip = 0.012f * radius;
            BladeStormFx.quad(c, m, base.add(across.scale(-wBase)), alpha, base.add(across.scale(wBase)), alpha,
                    tip.add(across.scale(wTip)), alpha * 0.6f, tip.add(across.scale(-wTip)), alpha * 0.6f, 0.85f, 0.95f, 1f);
        }

        // la trainee derriere la lame
        int trail = 12;
        float spread = 1.9f;
        for (int i = 0; i < trail; i++) {
            float a0 = BLADE_ANGLE + spin - side * spread * i / trail, a1 = BLADE_ANGLE + spin - side * spread * (i + 1) / trail;
            float al0 = 0.55f * grow * (1f - (float) i / trail), al1 = 0.55f * grow * (1f - (float) (i + 1) / trail);
            BladeStormFx.tri(c, m, Vec3.ZERO, 0f, point(a0, rad), al0, point(a1, rad), al1, 0.75f, 0.92f, 1f);
        }
    }

    private static Vec3 point(float angle, float r) {
        return new Vec3(Mth.cos(angle) * r, Mth.sin(angle) * r, 0);
    }
    private static void restore() {
        if (hiddenFrom != null) {
            hiddenFrom.getInventory().items.set(hiddenSlot, hidden);
            hiddenFrom = null;
            hidden = ItemStack.EMPTY;
          }
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        restore();
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            FANS.clear();
            FLASH.clear();
            return;
        }
        FANS.entrySet().removeIf(e -> !(mc.level.getEntity(e.getKey()) instanceof Player p) || p.tickCount - e.getValue() > DURATION + 2 || p.tickCount < e.getValue());
        FLASH.entrySet().removeIf(e -> !FANS.containsKey(e.getKey()));
    }
}
