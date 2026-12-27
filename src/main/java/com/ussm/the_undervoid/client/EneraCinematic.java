package com.ussm.the_undervoid.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.ussm.the_undervoid.client.model.EneraModel;
import com.ussm.the_undervoid.UnderVoidMod;
import com.ussm.the_undervoid.entity.EneraArena;
import com.ussm.the_undervoid.entity.ModEntities;
import com.ussm.the_undervoid.entity.custom.SmokeBossEntity;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.Musics;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RegisterDimensionTransitionScreenEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.event.SelectMusicEvent;
import org.joml.Matrix4f;

import java.util.List;
import java.util.Random;
import java.util.function.BooleanSupplier;

@EventBusSubscriber(modid = UnderVoidMod.MODID, value = Dist.CLIENT)
public class EneraCinematic {
    private static final ResourceLocation VOID = ResourceLocation.fromNamespaceAndPath(UnderVoidMod.MODID, "textures/environment/enera_void.png");
    private static final int BARS_TICKS = 14;
    private static final ResourceLocation ENERA = ResourceLocation.fromNamespaceAndPath(UnderVoidMod.MODID, "textures/entity/enera.png");
    private static final ResourceLocation ENERA_GLOW = ResourceLocation.fromNamespaceAndPath(UnderVoidMod.MODID, "textures/entity/enera_glow.png");
    private static final ResourceLocation SKY_REFLECT = ResourceLocation.fromNamespaceAndPath(UnderVoidMod.MODID, "textures/environment/enera_sky_reflect.png");
    private static final int POINTS = 72;
    private static final float[] JAG = new float[POINTS];

    static {
        Random r = new Random(77);
        for (int i = 0; i < POINTS; i++) {
            if (i % 6 == 0) {
                JAG[i] = 0.3f + r.nextFloat() * 0.35f; // les grandes pointes
            } else if (i % 3 == 0) {
                JAG[i] = 0.08f + r.nextFloat() * 0.15f;
            } else {
                JAG[i] = -0.1f + r.nextFloat() * 0.12f;
            }
        }
    }

    private static int stage;
    private static int ticks;
    private static BlockPos heart = BlockPos.ZERO;
    private static SmokeBossEntity fakeBoss;
    private static SmokeBossEntity realBoss;

    public static void setStage(int newStage, BlockPos pos) {
        Minecraft mc = Minecraft.getInstance();
        if (newStage == EneraArena.RIFT) {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.getMusicManager().stopPlaying();
        }
        if (newStage == EneraArena.IN_ARENA) mc.getMusicManager().stopPlaying(); // la musique du boss demarre
        stage = newStage;
        ticks = 0;
        heart = pos;
        fakeBoss = null;
        realBoss = null;
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (stage == 0) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            stage = 0;
            return;
        }
        ticks++;
        if (stage == EneraArena.IN_ARENA && (realBoss == null || realBoss.isRemoved()) && ticks % 5 == 0) {
            List<SmokeBossEntity> bosses = mc.level.getEntitiesOfClass(SmokeBossEntity.class, mc.player.getBoundingBox().inflate(48));
            realBoss = bosses.isEmpty() ? null : bosses.get(0);
        }
        if ((stage == EneraArena.FIGHT && ticks > 40) || (stage == EneraArena.RETURN && ticks > 40)) stage = 0;
    }

    private static boolean frozen() {
        return stage == EneraArena.RIFT || stage == EneraArena.IN_ARENA || stage == EneraArena.OUTRO
                || (stage == EneraArena.RETURN && ticks < 10);
    }
    private static float bars(float t) {
        return switch (stage) {
            case EneraArena.RIFT, EneraArena.OUTRO -> Mth.clamp(t / BARS_TICKS, 0f, 1f);
            case EneraArena.IN_ARENA -> 1f;
            case EneraArena.FIGHT -> 1f - Mth.clamp(t / BARS_TICKS, 0f, 1f);
            case EneraArena.RETURN -> 1f - Mth.clamp((t - 10) / BARS_TICKS, 0f, 1f);
            default -> 0f;
        };
    }

    private static float cover(float t) {
        return switch (stage) {
            case EneraArena.RIFT -> Mth.clamp((t - (EneraArena.RIFT_TICKS - 20)) / 12f, 0f, 1f);
            case EneraArena.IN_ARENA -> 1f - Mth.clamp((t - 4) / 26f, 0f, 1f);
            case EneraArena.OUTRO -> Mth.clamp(t / EneraArena.FADE_TICKS, 0f, 1f);
            case EneraArena.RETURN -> 1f - Mth.clamp((t - 6) / 24f, 0f, 1f);
            default -> 0f;
        };
    }

    private static float ease(float x) {
        return x * x * (3f - 2f * x);
    }

    @SubscribeEvent
    public static void onMovementInput(MovementInputUpdateEvent event) {
        if (!frozen()) return;
        var input = event.getInput();
        input.leftImpulse = 0f;
        input.forwardImpulse = 0f;
        input.up = input.down = input.left = input.right = false;
        input.jumping = input.shiftKeyDown = false;
    }

    // petit zoom pendant la faille, et un coup quand il chope le joueur
    @SubscribeEvent
    public static void onFov(ComputeFovModifierEvent event) {
        float zoom = switch (stage) {
            case EneraArena.RIFT -> 0.08f * Mth.clamp(ticks / 130f, 0f, 1f)
                    + 0.05f * Math.max(0f, 1f - Math.abs(ticks - EneraArena.GRAB_TICK) / 8f);
            case EneraArena.IN_ARENA -> 0.08f * (1f - Mth.clamp(ticks / 80f, 0f, 1f));
            default -> 0f;
        };
        if (zoom > 0f) event.setNewFovModifier(event.getNewFovModifier() * (1f - zoom));
    }

    @SubscribeEvent
    public static void onMusic(SelectMusicEvent event) {
        Minecraft mc = Minecraft.getInstance();
        boolean inArena = mc.level != null && mc.level.dimension().equals(EneraArena.ARENA);
        if (stage == EneraArena.RIFT && ticks < 130) event.setMusic(null); // le silence avant
        else if (inArena || stage == EneraArena.RIFT) event.setMusic(Musics.END_BOSS); // TODO une vraie musique pour enera
    }

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        if(stage == 0) return;
        float t = ticks + event.getPartialTick().getGameTimeDeltaPartialTick(false);
        GuiGraphics g = event.getGuiGraphics();
        drawCover(g, cover(t), t);

        int w = g.guiWidth();
        int h = g.guiHeight();
        float b = bars(t);
        int bar = Math.round(h * 0.11f * (b * b * (3f - 2f * b)));
        if (bar > 0) {
            g.fill(0, 0, w, bar, 0xFF000000);
            g.fill(0, h - bar, w, h, 0xFF000000);
        }
        if (stage == EneraArena.IN_ARENA || stage == EneraArena.FIGHT) drawLine(g, t, bar);
    }

    // le vide a la place de l'ecran "chargement du terrain"
    @SubscribeEvent
    public static void onTransitionScreens(RegisterDimensionTransitionScreenEvent event) {
        event.registerIncomingEffect(EneraArena.ARENA, VoidTransitionScreen::new);
        event.registerOutgoingEffect(EneraArena.ARENA, VoidTransitionScreen::new);
    }

    private static class VoidTransitionScreen extends ReceivingLevelScreen {
        VoidTransitionScreen(BooleanSupplier levelReceived, Reason reason) {
            super(levelReceived, reason);
        }

        @Override
        public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            renderBackground(g, mouseX, mouseY, partialTick);
        }

        @Override
        public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            drawCover(g, 1f, ticks + partialTick);
        }
    }

    private static void drawCover(GuiGraphics g, float alpha, float t) {
        if (alpha <= 0f) return;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1f, 1f, 1f, alpha);
        g.blit(VOID, 0, 0, t * 0.35f, t * 0.12f, g.guiWidth(), g.guiHeight(), 256, 256);
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        RenderSystem.disableBlend();
    }

    // la phrase d'enera, mot par mot
    private static void drawLine(GuiGraphics g, float t, int bar) {
        if (stage == EneraArena.IN_ARENA && t < 40f) return;
        String[] words = Component.translatable("the_undervoid.enera.intro").getString().toUpperCase().split(" ");
        int shown = stage == EneraArena.IN_ARENA ? Math.min(words.length, 1 + (int) ((t - 40f) / 8)) : words.length;
        float alpha = stage == EneraArena.FIGHT ? 1f - Mth.clamp(t / 20f, 0f, 1f) : 1f;
        if (alpha <= 0.02f) return;

        Minecraft mc = Minecraft.getInstance();
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < shown; i++) text.append(i == 0 ? "" : " ").append(words[i]);
        float scale = 3f;
        g.pose().pushPose();
        g.pose().translate(g.guiWidth() * 0.06f, g.guiHeight() - bar - 14 - 9 * scale, 0);
        g.pose().scale(scale, scale, 1f);
        int a = Math.max(4, (int) (alpha * 255));
        g.drawString(mc.font, text.toString(), 0, 0, (a << 24) | 0xF2EEFF, true);
        g.pose().popPose();
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_SOLID_BLOCKS) {
            if (mc.level != null && mc.level.dimension().equals(EneraArena.ARENA)) renderMirrorFloor(event);
            return;
        }
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        if (stage == EneraArena.RIFT) renderRift(event);
        else if (stage == EneraArena.IN_ARENA && realBoss != null && realBoss.isAlive()) renderBossRing(event);
    }

    // le sol miroir, le truc le plus galère a faire de tout le mod
    private static void renderMirrorFloor(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        float pt = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        float radius = EneraArena.RADIUS + 0.5f;
        if (stage == EneraArena.IN_ARENA) radius = Mth.clamp(ticks + pt - EneraArena.FLOOR_START, 0f, EneraArena.RADIUS) + 0.5f;
        if (radius <= 0.6f) return;

        Vec3 cam = event.getCamera().getPosition();
        double cx = Math.round(mc.player.getX() / EneraArena.SLOT_SPACING) * (double) EneraArena.SLOT_SPACING + 0.5;
        Vec3 o = new Vec3(cx, EneraArena.FLOOR_Y + 1.001, 0.5).subtract(cam);
        float rot = EneraArenaEffects.skyRotation(mc.levelRenderer.getTicks() + pt);

        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        RenderType type = RenderType.entityTranslucentEmissive(SKY_REFLECT);
        VertexConsumer c = buffers.getBuffer(type);
        Matrix4f pose = event.getPoseStack().last().pose();
        int rings = Mth.ceil(radius);
        int seg = 64;
        for (int i = 0; i < rings; i++) {
            float r0 = radius * i / rings;
            float r1 = radius * (i + 1) / rings;
            for (int j = 0; j < seg; j++) {
                float a0 = Mth.TWO_PI * j / seg;
                float a1 = Mth.TWO_PI * (j + 1) / seg;
                float[][] q = {{r0, a0}, {r1, a0}, {r1, a1}, {r0, a1}};
                float[] us = new float[4];
                for (int k = 0; k < 4; k++) us[k] = mirrorU(o, q[k][0], q[k][1], rot);
                // sinon y'a une ligne moche la ou la texture se rejoint
                float min = Math.min(Math.min(us[0], us[1]), Math.min(us[2], us[3]));
                for (int k = 0; k < 4; k++) if (us[k] - min > 0.5f) us[k] -= 1f;
                for (int k = 0; k < 4; k++) mirrorVertex(c, pose, o, q[k][0], q[k][1], us[k], radius);
            }
        }
        buffers.endBatch(type);

        VertexConsumer glow = buffers.getBuffer(RenderType.lightning());
        for (int j = 0; j < seg; j++) {
            float a0 = Mth.TWO_PI * j / seg;
            float a1 = Mth.TWO_PI * (j + 1) / seg;
            ring(glow, pose, o, a0, a1, radius - 0.4f, radius, 0f, 0.35f);
            ring(glow, pose, o, a0, a1, radius, radius + 0.15f, 0.35f, 0f);
        }
        buffers.endBatch(RenderType.lightning());
    }

    private static Vec3 reflected(Vec3 o, float r, float a) {
        return new Vec3(o.x + Mth.cos(a) * r, -o.y, o.z + Mth.sin(a) * r).normalize();
    }

    private static float mirrorU(Vec3 o, float r, float a, float rot) {
        Vec3 d = reflected(o, r, a);
        float u = (float) ((Mth.atan2(d.z, d.x) + rot) / Mth.TWO_PI);
        return u - Mth.floor(u);
    }

    private static void mirrorVertex(VertexConsumer c, Matrix4f pose, Vec3 o, float r, float a, float u, float radius) {
        Vec3 d = reflected(o, r, a);
        float v = 0.5f - (float) (Math.asin(Mth.clamp(d.y, -1, 1)) / Mth.PI);
        float alpha = 0.9f * (1f - ease(Mth.clamp((r - (radius - 4f)) / 4f, 0f, 1f)));
        c.addVertex(pose, (float) o.x + Mth.cos(a) * r, (float) o.y, (float) o.z + Mth.sin(a) * r)
                .setColor(0.72f, 0.85f, 1f, alpha).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT).setNormal(0f, 1f, 0f);
    }

    private static void renderRift(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        float t = ticks + event.getPartialTick().getGameTimeDeltaPartialTick(false);
        float open = ease(Mth.clamp((t - 10) / 70f, 0f, 1f));
        if (open <= 0f) return;

        Vec3 cam = event.getCamera().getPosition();
        Vec3 rift = EneraArena.riftPos(heart);
        // a la fin elle grossit d'un coup et elle avale le joueur
        float engulf = ease(Mth.clamp((t - 130) / 45f, 0f, 1f));
        Vec3 center = rift.lerp(cam, engulf * 0.92).subtract(cam);
        //float grow = 1f + 20f * engulf;
        float grow = 1f + 38f * engulf * engulf * engulf;
        float halfW = 1.7f * open * grow;
        float halfH = 4.2f * Mth.clamp(open * 1.6f, 0f, 1f) * grow;

        double len = Math.sqrt(center.x * center.x + center.z * center.z);
        float rx;
        float rz;
        if (len < 1e-3) {
            rx = 1f;
            rz = 0f;
        } else {
            rx = (float) (center.z / len);
            rz = (float) (-center.x / len);
        }

        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        Matrix4f pose = event.getPoseStack().last().pose();
        float[][] shape = outline(halfW, halfH, t, 0f);
        float[][] crackle = outline(halfW, halfH, t, 0.05f * halfW); // crépite

        // halo bleu derriere
        VertexConsumer glow = buffers.getBuffer(RenderType.lightning());
        for (int i = 0; i < POINTS; i++) {
            float[] p = shape[i];
            float[] q = shape[(i + 1) % POINTS];
            edgeVertex(glow, pose, center, rx, rz, 0f, 0f, 0.25f, 0.55f, 1f, 0.22f * open);
            edgeVertex(glow, pose, center, rx, rz, p[0] * 1.9f, p[1] * 1.25f, 0.25f, 0.55f, 1f, 0f);
            edgeVertex(glow, pose, center, rx, rz, q[0] * 1.9f, q[1] * 1.25f, 0.25f, 0.55f, 1f, 0f);
            edgeVertex(glow, pose, center, rx, rz, 0f, 0f, 0.25f, 0.55f, 1f, 0.22f * open);
        }
        buffers.endBatch(RenderType.lightning());

        RenderType inside = RenderType.entityTranslucentEmissive(VOID);
        VertexConsumer fill = buffers.getBuffer(inside);
        float sx = t * 0.004f;
        float sy = t * 0.0015f;
        for (int i = 0; i < POINTS; i++) {
            float[] p = shape[i];
            float[] q = shape[(i + 1) % POINTS];
            fillVertex(fill, pose, center, rx, rz, 0f, 0f, sx, sy, 0.5f);
            fillVertex(fill, pose, center, rx, rz, p[0], p[1], sx, sy, 1f);
            fillVertex(fill, pose, center, rx, rz, q[0], q[1], sx, sy, 1f);
            fillVertex(fill, pose, center, rx, rz, q[0], q[1], sx, sy, 1f);
        }
        buffers.endBatch(inside);

        renderFakeBoss(event, buffers, rift, cam, t);

        glow = buffers.getBuffer(RenderType.lightning());
        float flicker = 0.85f + 0.15f * Mth.sin(t * 1.7f);
        float s = Math.min(grow, 4f);
        edge(glow, pose, center, rx, rz, crackle, 0.05f * s, 1f, 1f, 1f, flicker);
        edge(glow, pose, center, rx, rz, shape, 0.22f * s, 0.55f, 0.9f, 1f, 0.85f * flicker);
        edge(glow, pose, center, rx, rz, shape, 0.75f * s, 0.25f, 0.5f, 1f, 0.45f * flicker);
        buffers.endBatch(RenderType.lightning());
    }

    // le faux enera sort de la faille et flotte un peu devant
    private static Vec3 fakeBossFeet(Vec3 cam, Vec3 rift, float t) {
        float appear = ease(Mth.clamp((t - 30) / 30f, 0f, 1f));
        float out = ease(Mth.clamp((t - 70) / 30f, 0f, 1f));
        Vec3 dir = flatDir(rift, cam);
        return rift.add(dir.scale(-0.8 * (1 - appear) + EneraArena.PULL_DISTANCE * 0.3 * out))
                .add(0, -1.3 + 0.12 * Mth.sin(t * 0.12f), 0);
    }

    private static Vec3 flatDir(Vec3 from, Vec3 to) {
        Vec3 flat = new Vec3(to.x - from.x, 0, to.z - from.z);
        return flat.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : flat.normalize();
    }

    private static void renderFakeBoss(RenderLevelStageEvent event, MultiBufferSource.BufferSource buffers, Vec3 rift, Vec3 cam, float t) {
        float appear = ease(Mth.clamp((t - 30) / 30f, 0f, 1f));
        if (appear <= 0f) return;
        Minecraft mc = Minecraft.getInstance();
        if (fakeBoss == null) {
            fakeBoss = ModEntities.SMOKE_BOSS.get().create(mc.level);
            if (fakeBoss == null) return;
        }
        if (!(mc.getEntityRenderDispatcher().getRenderer(fakeBoss) instanceof EneraRenderer renderer)) return;

        Vec3 feet = fakeBossFeet(cam, rift, t);
        Vec3 toCam = cam.subtract(feet);
        float yaw = (float) (Mth.atan2(toCam.z, toCam.x) * Mth.RAD_TO_DEG) - 90f;
        float reach = ease(Mth.clamp((t - (EneraArena.GRAB_TICK - 12)) / 12f, 0f, 1f));

        // on bouge le modele a la main, bras gauche levé vers le joueur
        EneraModel model = renderer.getModel();
        model.setupAnim(fakeBoss, 0f, 0f, t, 0f, 0f);
        ModelPart waist = model.root().getChild("Waist");
        ModelPart leftArm = waist.getChild("Left Arm");
        float tremble = reach * 0.04f * Mth.sin(t * 1.9f); // il force, ca tremble un peu
        leftArm.xRot = -1.75f * reach + tremble;
        leftArm.yRot = -0.15f * reach;
        waist.getChild("Head").xRot = 0.15f * reach;
        waist.getChild("Right Arm").xRot = 0.25f * reach;

        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        pose.translate(feet.x - cam.x, feet.y - cam.y, feet.z - cam.z);
        pose.mulPose(Axis.YP.rotationDegrees(180f - yaw));
        pose.scale(-1f, -1f, 1f);
        float scale = 1.2f * (0.6f + 0.4f * appear);
        pose.scale(scale, scale, scale);
        pose.translate(0f, -1.501f, 0f);
        model.renderToBuffer(pose, buffers.getBuffer(model.renderType(ENERA)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, -1);
        model.renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(ENERA_GLOW)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, -1);
        pose.popPose();
        buffers.endBatch();

        if (reach > 0.5f) renderTelekinesis(event, buffers, feet, yaw, cam, t, (reach - 0.5f) * 2f);
    }

    // les fils de telekinesie entre sa main et le jouer
    private static void renderTelekinesis(RenderLevelStageEvent event, MultiBufferSource.BufferSource buffers, Vec3 feet,
                                          float yaw, Vec3 cam, float t, float strength) {
        float rad = yaw * Mth.DEG_TO_RAD;
        Vec3 forward = new Vec3(-Mth.sin(rad), 0, Mth.cos(rad));
        Vec3 left = new Vec3(Mth.cos(rad), 0, Mth.sin(rad));
        // la main a peu pres, fait au pif
        Vec3 hand = feet.add(0, 2.05, 0).add(left.scale(0.45)).add(forward.scale(1.0));
        Vec3 chest = cam.add(0, -0.5, 0).add(hand.subtract(cam).normalize().scale(0.6));

        Matrix4f pose = event.getPoseStack().last().pose();
        VertexConsumer c = buffers.getBuffer(RenderType.lightning());
        Vec3 h = hand.subtract(cam);
        Vec3 end = chest.subtract(cam);
        Vec3 along = end.subtract(h);
        Vec3 sideA = along.cross(new Vec3(0, 1, 0)).normalize();
        Vec3 sideB = along.cross(sideA).normalize();
        int strands = 5;
        int seg = 14;
        for (int k = 0; k < strands; k++) {
            float phase = k * 1.3f;
            Vec3 prev = h;
            for (int i = 1; i <= seg; i++) {
                float f = (float) i / seg;
                float wave = Mth.sin(f * Mth.PI) * 0.22f;
                Vec3 p = h.add(along.scale(f))
                        .add(sideA.scale(wave * Mth.sin(t * 0.35f + f * 6f + phase)))
                        .add(sideB.scale(wave * Mth.cos(t * 0.3f + f * 5f + phase)));
                ribbon(c, pose, prev, p, 0.035f, 0.6f, 0.92f, 1f, 0.8f * strength);
                ribbon(c, pose, prev, p, 0.12f, 0.3f, 0.6f, 1f, 0.25f * strength);
                prev = p;
            }
        }
        Vec3 toCam = h.scale(-1).normalize();
        Vec3 u = toCam.cross(new Vec3(0, 1, 0)).normalize().scale(0.35 * strength);
        Vec3 v = toCam.cross(u).normalize().scale(0.35 * strength);
        float glow = 0.6f + 0.25f * Mth.sin(t * 0.8f);
        c.addVertex(pose, (float) (h.x - u.x - v.x), (float) (h.y - u.y - v.y), (float) (h.z - u.z - v.z)).setColor(0.5f, 0.85f, 1f, 0f);
        c.addVertex(pose, (float) (h.x + u.x - v.x), (float) (h.y + u.y - v.y), (float) (h.z + u.z - v.z)).setColor(0.5f, 0.85f, 1f, 0f);
        c.addVertex(pose, (float) h.x, (float) h.y, (float) h.z).setColor(0.85f, 0.97f, 1f, glow * strength);
        c.addVertex(pose, (float) (h.x - u.x + v.x), (float) (h.y - u.y + v.y), (float) (h.z - u.z + v.z)).setColor(0.5f, 0.85f, 1f, 0f);
        c.addVertex(pose, (float) (h.x + u.x - v.x), (float) (h.y + u.y - v.y), (float) (h.z + u.z - v.z)).setColor(0.5f, 0.85f, 1f, 0f);
        c.addVertex(pose, (float) (h.x + u.x + v.x), (float) (h.y + u.y + v.y), (float) (h.z + u.z + v.z)).setColor(0.5f, 0.85f, 1f, 0f);
        c.addVertex(pose, (float) (h.x - u.x + v.x), (float) (h.y - u.y + v.y), (float) (h.z - u.z + v.z)).setColor(0.5f, 0.85f, 1f, 0f);
        c.addVertex(pose, (float) h.x, (float) h.y, (float) h.z).setColor(0.85f, 0.97f, 1f, glow * strength);
        buffers.endBatch(RenderType.lightning());
    }

    private static void ribbon(VertexConsumer c, Matrix4f pose, Vec3 a, Vec3 b, float width, float r, float g, float bl, float alpha) {
        Vec3 d = b.subtract(a);
        Vec3 mid = a.add(b).scale(0.5);
        Vec3 side = d.cross(mid).normalize().scale(width);
        c.addVertex(pose, (float) (a.x - side.x), (float) (a.y - side.y), (float) (a.z - side.z)).setColor(r, g, bl, alpha);
        c.addVertex(pose, (float) (a.x + side.x), (float) (a.y + side.y), (float) (a.z + side.z)).setColor(r, g, bl, alpha);
        c.addVertex(pose, (float) (b.x + side.x), (float) (b.y + side.y), (float) (b.z + side.z)).setColor(r, g, bl, alpha);
        c.addVertex(pose, (float) (b.x - side.x), (float) (b.y - side.y), (float) (b.z - side.z)).setColor(r, g, bl, alpha);
    }

    // une fois chopé la camera regarde enera et ca secoue
    @SubscribeEvent
    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (stage != EneraArena.RIFT) return;
        float t = ticks + (float) event.getPartialTick();
        float look = ease(Mth.clamp((t - (EneraArena.GRAB_TICK - 6)) / 16f, 0f, 1f));
        if (look <= 0f) return;

        Vec3 cam = event.getCamera().getPosition();
        Vec3 face = fakeBossFeet(cam, EneraArena.riftPos(heart), t).add(0, 2.35, 0).subtract(cam);
        float yaw = (float) (Mth.atan2(face.z, face.x) * Mth.RAD_TO_DEG) - 90f;
        float pitch = (float) -(Mth.atan2(face.y, Math.sqrt(face.x * face.x + face.z * face.z)) * Mth.RAD_TO_DEG);
        float since = t - EneraArena.GRAB_TICK;
        float shake = 0f;
        if(since > 0) shake = 1.6f * (float) Math.exp(-since / 12f);
        event.setYaw(Mth.rotLerp(look, event.getYaw(), yaw) + shake * Mth.sin(t * 2.9f));
        event.setPitch(Mth.lerp(look, event.getPitch(), pitch) + shake * Mth.sin(t * 3.7f + 1f));
        event.setRoll(look * 3f + shake * 1.5f * Mth.sin(t * 2.1f));
    }

    private static void renderBossRing(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        float pt = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        float t = ticks + pt;
        Vec3 cam = event.getCamera().getPosition();
        Vec3 feet = realBoss.getPosition(pt).subtract(cam).add(0, 0.03, 0);
        float fadeIn = Mth.clamp((t - 10) / 20f, 0f, 1f);
        float radius = 1.7f + 0.12f * Mth.sin(t * 0.25f);

        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer glow = buffers.getBuffer(RenderType.lightning());
        Matrix4f pose = event.getPoseStack().last().pose();
        int seg = 40;
        for (int i = 0; i < seg; i++) {
            float a0 = Mth.TWO_PI * i / seg;
            float a1 = Mth.TWO_PI * (i + 1) / seg;
            ring(glow, pose, feet, a0, a1, radius - 0.35f, radius, 0f, 0.8f * fadeIn);
            ring(glow, pose, feet, a0, a1, radius, radius + 0.35f, 0.8f * fadeIn, 0f);
        }
        buffers.endBatch(RenderType.lightning());
    }

    private static void ring(VertexConsumer c, Matrix4f pose, Vec3 o, float a0, float a1, float r0, float r1, float al0, float al1) {
        float x = (float) o.x;
        float y = (float) o.y;
        float z = (float) o.z;
        c.addVertex(pose, x + Mth.cos(a0) * r0, y, z + Mth.sin(a0) * r0).setColor(0.45f, 0.85f, 1f, al0);
        c.addVertex(pose, x + Mth.cos(a0) * r1, y, z + Mth.sin(a0) * r1).setColor(0.45f, 0.85f, 1f, al1);
        c.addVertex(pose, x + Mth.cos(a1) * r1, y, z + Mth.sin(a1) * r1).setColor(0.45f, 0.85f, 1f, al1);
        c.addVertex(pose, x + Mth.cos(a1) * r0, y, z + Mth.sin(a1) * r0).setColor(0.45f, 0.85f, 1f, al0);
    }

    // forme d'etoile a 4 branches
    private static float[][] outline(float halfW, float halfH, float t, float jitter) {
        float[][] pts = new float[POINTS][2];
        float k = 0.7f;
        Random crack = new Random(ticks * 31L + 7);
        for (int i = 0; i < POINTS; i++) {
            float a = Mth.TWO_PI * i / POINTS;
            float ca = Math.abs(Mth.cos(a));
            float sa = Math.abs(Mth.sin(a));
            float r = (float) (1.0 / Math.pow(Math.pow(ca, k) + Math.pow(sa * halfW / halfH, k), 1.0 / k));
            r *= 1f + JAG[i] * (1f + 0.25f * Mth.sin(t * 0.3f + i * 1.7f));
            float x = Mth.cos(a) * r * halfW;
            float y = Mth.sin(a) * r * halfW;
            if (jitter > 0f) {
                x += (crack.nextFloat() - 0.5f) * jitter;
                y += (crack.nextFloat() - 0.5f) * jitter;
            }
            pts[i][0] = x;
            pts[i][1] = y;
        }
        return pts;
    }

    private static void edge(VertexConsumer c, Matrix4f pose, Vec3 o, float rx, float rz, float[][] pts, float width,
                             float r, float g, float b, float alpha) {
        for (int i = 0; i < POINTS; i++) {
            float[] p = pts[i];
            float[] q = pts[(i + 1) % POINTS];
            float pl = Math.max(1e-3f, Mth.sqrt(p[0] * p[0] + p[1] * p[1]));
            float ql = Math.max(1e-3f, Mth.sqrt(q[0] * q[0] + q[1] * q[1]));
            edgeVertex(c, pose, o, rx, rz, p[0], p[1], r, g, b, alpha);
            edgeVertex(c, pose, o, rx, rz, p[0] + p[0] / pl * width, p[1] + p[1] / pl * width, r, g, b, 0f);
            edgeVertex(c, pose, o, rx, rz, q[0] + q[0] / ql * width, q[1] + q[1] / ql * width, r, g, b, 0f);
            edgeVertex(c, pose, o, rx, rz, q[0], q[1], r, g, b, alpha);
        }
    }

    private static void edgeVertex(VertexConsumer c, Matrix4f pose, Vec3 o, float rx, float rz, float x, float y,
                                   float r, float g, float b, float a) {
        c.addVertex(pose, (float) o.x + rx * x, (float) o.y + y, (float) o.z + rz * x).setColor(r, g, b, a);
    }

    private static void fillVertex(VertexConsumer c, Matrix4f pose, Vec3 o, float rx, float rz, float x, float y, float su, float sv, float light) {
        c.addVertex(pose, (float) o.x + rx * x, (float) o.y + y, (float) o.z + rz * x)
                .setColor(0.75f * light + 0.1f, 0.85f * light + 0.1f, 1f, 0.97f).setUv(x * 0.12f + su, -y * 0.12f + sv)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0f, 1f, 0f);
    }
}
