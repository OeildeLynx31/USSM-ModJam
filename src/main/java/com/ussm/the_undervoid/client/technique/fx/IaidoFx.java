package com.ussm.the_undervoid.client.technique.fx;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ussm.the_undervoid.UnderVoidMod;
import com.ussm.the_undervoid.client.technique.TechniqueFx;
import com.ussm.the_undervoid.client.technique.render.VoidSlashRenderer;
import com.ussm.the_undervoid.technique.custom.Iaido;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

@EventBusSubscriber(modid = UnderVoidMod.MODID, value = Dist.CLIENT)
public class IaidoFx implements TechniqueFx {
    private static final int DRAW = Iaido.DRAW;
    private static final int CUT = Iaido.CUT;
    private static final float[] CORE = {0.92f, 0.97f, 1f};
    private static final float[] SKY = {0.5f, 0.82f, 1f};
    private static final float[] DEEP = {0.25f, 0.5f, 1f};

    private static final Map<Integer, Flash> FLASHES = new HashMap<>();
    private static final ResourceLocation VIGNETTE = ResourceLocation.withDefaultNamespace("textures/misc/vignette.png");
    private static boolean ourSound;

    @Override
    public void start(Player player, int stage) {
        // UnderVoidMod.LOGGER.info("iaido fx {} {}", stage, player.getName().getString());
        int now = now();
        if (stage == 0) {
            FLASHES.put(player.getId(), new Flash(player, now));
            sound(player.position(), SoundEvents.ARMOR_EQUIP_IRON.value(), 0.9f, 1.4f);
            if (player == Minecraft.getInstance().player) {
                sound(player.position(), SoundEvents.WARDEN_HEARTBEAT, 1.0f, 0.9f);
                sound(player.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 0.7f, 0.6f);
            }
            return;
        }
        Flash f = FLASHES.get(player.getId());
        if (f == null) return;

        if (stage == 1) {
            f.drawAt = now;
            f.start = chest(player, 1f);
            f.end = f.start;
            sound(f.start, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0f, 1.6f);
            sound(f.start, SoundEvents.TRIDENT_THROW.value(), 1.0f, 1.8f);
        } else if (stage == 2) {
            f.cutAt = now;
            f.end = chest(player, 1f);
            if (f.start == null) f.start = f.end;
            sound(f.end, SoundEvents.IRON_TRAPDOOR_CLOSE, 0.6f, 2.0f); // le tchak du fourreau
            //sound(f.end, SoundEvents.ARMOR_EQUIP_CHAIN.value(), 0.8f, 1.8f);
            sound(f.start.lerp(f.end, 0.5), SoundEvents.GLASS_BREAK, 0.6f, 1.6f);
            shards(player, f);
        } else {
            FLASHES.remove(player.getId());
        }
    }

    @Override
    public int animationTicks() {
        return CUT + 12;
    }

    // main sur la poignée a la hanche, puis bras tendu sur le coté (lame vers l'arriere) et on rengaine
    @Override
    public boolean animate(PlayerModel<?> model, Player player, float age) {
        if (!FLASHES.containsKey(player.getId())) return false;
        float weight = age < 2f ? smooth(age / 2f) : 1f - smooth(Mth.clamp((age - CUT - 3f) / 7f, 0f, 1f));
        if (weight <= 0f) return false;

        float drawn;
        if (age < DRAW) drawn = 0f;
        else if (age < DRAW + 1.5f) drawn = smooth((age - DRAW) / 1.5f);
        else drawn = 1f - smooth(Mth.clamp((age - (CUT - 5)) / 5f, 0f, 1f));
        boolean left = player.getMainArm() == HumanoidArm.LEFT;
        float m = left ? -1f : 1f;
        float tremble = age > 10f && age < DRAW ? 0.025f * Mth.sin(age * 3.1f) : 0f; // la main tremble un peut avant

        VoidSlashFx.pose(left ? model.leftArm : model.rightArm, weight, Mth.lerp(drawn, 0.45f, 0.35f), Mth.PI * m, (Mth.lerp(drawn, -0.73f, 1.5f) + tremble) * m);
        VoidSlashFx.pose(left ? model.rightArm : model.leftArm, weight, Mth.lerp(drawn, -0.3f, 0.55f), 0f, Mth.lerp(drawn, 0.12f, -0.1f) * m);
        VoidSlashFx.pose(model.body, weight, Mth.lerp(drawn, 0.28f, 0.12f), Mth.lerp(drawn, -0.2f, 0.35f) * m, 0f);
        VoidSlashFx.pose(left ? model.leftLeg : model.rightLeg, weight, Mth.lerp(drawn, -0.45f, -0.6f), 0f, 0.06f * m);
        VoidSlashFx.pose(left ? model.rightLeg : model.leftLeg, weight, Mth.lerp(drawn, 0.35f, 0.55f), 0f, -0.06f * m);
        return true;
    }

    private static int now() {
        return Minecraft.getInstance().levelRenderer.getTicks();
    }
    private static Flash myFlash() {
        Player me = Minecraft.getInstance().player;
        if (me == null) return null;
        Flash f = FLASHES.get(me.getId());
        return f != null && f.player == me ? f : null;
    }

    private static Vec3 chest(Player player, float pt) {
        return player.getPosition(pt).add(0, player.getBbHeight() * 0.55, 0);
    }

    private static void sound(Vec3 pos, SoundEvent sound, float volume, float pitch) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        ourSound = true; // sinon nos sons a nous se font etouffer aussi
        level.playLocalSound(pos.x, pos.y, pos.z, sound, SoundSource.PLAYERS, volume, pitch, false);
        ourSound = false;
    }

    // la ligne pete en petits eclats
    private static void shards(Player player, Flash f) {
        Vec3 d = f.end.subtract(f.start);
        int n = Mth.clamp((int) (d.length() * 2), 2, 12);
        RandomSource r = player.getRandom();
        for (int i = 0; i < n; i++) {
            Vec3 p = f.start.add(d.scale((i + r.nextFloat()) / n));
            player.level().addParticle(ParticleTypes.END_ROD, p.x, p.y, p.z, (r.nextFloat() - 0.5f) * 0.08f, (r.nextFloat() - 0.3f) * 0.06f, (r.nextFloat() - 0.5f) * 0.08f);
        }
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (FLASHES.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            FLASHES.clear();
            return;
        }
        int now = now();
        FLASHES.values().removeIf(f -> f.player.isRemoved() || f.player.level() != mc.level || isOver(f, now));

        Flash f = myFlash();
        if (f != null && f.drawAt < 0 && !f.beat && now - f.sheathAt >= 10) {
            f.beat = true;
            sound(f.player.position(), SoundEvents.WARDEN_HEARTBEAT, 1.0f, 1.0f); // 2eme batement
        }
    }

    private static boolean isOver(Flash f, int now) {
        if (f.cutAt >= 0) return now - f.cutAt > 10;
        if (f.drawAt >= 0) return now - f.drawAt > CUT - DRAW + 10;
        return now - f.sheathAt > DRAW + 10;
    }

    // on bouge plus jusqu'a la coupe, sauf au debut du degainé vu que c'est le serveur qui nous pousse
    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Pre event) {
        if (!event.getEntity().isLocalPlayer()) return;
        Flash f = myFlash();
        if (f == null || f.cutAt >= 0 || (f.drawAt >= 0 && now() - f.drawAt < 5)) return;
        event.getEntity().setDeltaMovement(Vec3.ZERO);
    }

    @SubscribeEvent
    public static void onMovementInput(MovementInputUpdateEvent event) {
        Flash f = myFlash();
        if(f == null || f.cutAt >= 0) return;

        var input = event.getInput();
        input.leftImpulse = 0f;
        input.forwardImpulse = 0f;
        input.up = input.down = input.left = input.right = false;
        input.jumping = input.shiftKeyDown = false;
    }

    @SubscribeEvent
    public static void onInteract(InputEvent.InteractionKeyMappingTriggered event) {
        Flash f = myFlash();
        // pas de clic tant que c'est figé, sinon on peut dash avec le katana
        if(f != null && f.cutAt < 0) {
            event.setCanceled(true);
            event.setSwingHand(false);
        }
    }

    // pendant la garde tout le reste est etouffé et plus grave, genre ralenti
    @SubscribeEvent
    public static void onPlaySound(PlaySoundEvent event) {
        Flash f = myFlash();
        if (ourSound || f == null || f.drawAt >= 0) return;
        SoundInstance sound = event.getSound();
        // la musique etc on touche pas
        if (sound == null || sound instanceof TickableSoundInstance || sound.isLooping() || sound.isRelative()
                || sound.getSource() == SoundSource.MUSIC || sound.getSource() == SoundSource.RECORDS
                || sound.getSource() == SoundSource.MASTER || sound.getSource() == SoundSource.VOICE) {
            return;
        }
        event.setSound(new Muffled(sound));
    }

    @SubscribeEvent
    public static void onFov(ViewportEvent.ComputeFov event) {
        Flash f = myFlash();
        if (f == null || !event.usedConfiguredFov()) return; // sinon la main zoom aussi
        float t = now() + (float) event.getPartialTick();
        float zoom;
        if (f.drawAt < 0) {
            zoom = 1f - 0.12f * smooth(Mth.clamp((t - f.sheathAt) / 14f, 0f, 1f));
        } else if (f.cutAt < 0) {
            // dezoom d'un coup au degainé
            float d = t - f.drawAt;
            if (d < 1.5f) zoom = Mth.lerp(smooth(d / 1.5f), 0.88f, 1.16f);
            else zoom = 1f + 0.16f * (float) Math.exp(-(d - 1.5f) / 3f);
        } else {
            zoom = 1f - 0.03f * (float) Math.exp(-(t - f.cutAt) / 2f);
        }
        float fovModifier = Mth.lerp(Minecraft.getInstance().options.fovEffectScale().get().floatValue(), 1.0F, zoom);
        event.setFOV(event.getFOV() * fovModifier);
    }

    @SubscribeEvent
    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        Flash f = myFlash();
        if (f == null || f.cutAt < 0) return;
        // petit shake quand ca coupe
        float d = now() + (float) event.getPartialTick() - f.cutAt;
        float shake = 1.4f * (float) Math.exp(-d / 3f) * Minecraft.getInstance().options.screenEffectScale().get().floatValue();
        event.setRoll(event.getRoll() + shake * Mth.sin(d * 3.3f));
        event.setPitch(event.getPitch() + 0.4f * shake * Mth.sin(d * 4.1f + 1f));
    }

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Pre event) {
        Flash f = myFlash();
        if (f == null) return;
        GuiGraphics g = event.getGuiGraphics();
        float t = now() + event.getPartialTick().getGameTimeDeltaPartialTick(false);
        int w = g.guiWidth(), h = g.guiHeight();

        // l'ecran devient sombre et un peu bleu
        float dim = f.drawAt < 0 ? smooth(Mth.clamp((t - f.sheathAt) / 10f, 0f, 1f)) : 1f - Mth.clamp((t - f.drawAt) / 3f, 0f, 1f);
        if (dim > 0f) {
            vignette(g, 0.75f * dim);
            g.fill(0, 0, w, h, ((int) (dim * 0.35f * 255) << 24) | 0x0C1424);
        }
        if (f.drawAt >= 0) {
            float d = t - f.drawAt;
            float flash = 0.45f * (1f - Mth.clamp(d / 4f, 0f, 1f));
            if (flash > 0.01f) g.fill(0, 0, w, h, ((int) (flash * 255) << 24) | 0xDDEEFF);

            float line = 1f - Mth.clamp(d / 6f, 0f, 1f);
            if (line > 0.01f) {
                int half = (int) (w * 0.5f * smooth(Mth.clamp(d / 1.5f, 0f, 1f)));
                g.fill(w / 2 - half, h / 2 - 3, w / 2 + half, h / 2 + 3, ((int) (line * 90) << 24) | 0x9CCBFF);
                g.fill(w / 2 - half, h / 2 - 1, w / 2 + half, h / 2 + 1, ((int) (line * 230) << 24) | 0xFFFFFF);
            }
        }
        if (f.cutAt >= 0) {
            float flash = 0.22f * (1f - Mth.clamp((t - f.cutAt) / 3f, 0f, 1f));
            if (flash > 0.01f) g.fill(0, 0, w, h, ((int) (flash * 255) << 24) | 0xFFFFFF);
        }
    }

    private static void vignette(GuiGraphics g, float strength) {
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.ZERO, GlStateManager.DestFactor.ONE_MINUS_SRC_COLOR, GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        g.setColor(strength, strength, strength, 1f);
        g.blit(VIGNETTE, 0, 0, -90, 0f, 0f, g.guiWidth(), g.guiHeight(), g.guiWidth(), g.guiHeight());
        g.setColor(1f, 1f, 1f, 1f);
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (FLASHES.isEmpty() || event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        float pt = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        float t = now() + pt;
        Vec3 cam = event.getCamera().getPosition();
        Matrix4f pose = event.getPoseStack().last().pose();
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        VertexConsumer c = buffers.getBuffer(VoidSlashRenderer.GLOW);
        for (Flash f : FLASHES.values()) {
            if (f.drawAt < 0) ring(c, pose, f.player.getPosition(pt).subtract(cam).add(0, 0.05, 0), t - f.sheathAt);
            else line(c, pose, f, cam, t, pt);
        }
        buffers.endBatch(VoidSlashRenderer.GLOW);
    }

    private static void ring(VertexConsumer c, Matrix4f pose, Vec3 feet, float age) {
        float r = Mth.lerp(smooth(Mth.clamp(age / DRAW, 0f, 1f)), 1.5f, 0.55f);
        float alpha = 0.55f * smooth(Mth.clamp(age / 6f, 0f, 1f));
        int seg = 32;
        for (int i = 0; i < seg; i++) {
            float a0 = Mth.TWO_PI * i / seg, a1 = Mth.TWO_PI * (i + 1) / seg;
            Vec3 o0 = new Vec3(Mth.cos(a0), 0, Mth.sin(a0)), o1 = new Vec3(Mth.cos(a1), 0, Mth.sin(a1));
            Vec3 p0 = feet.add(o0.scale(r)), p1 = feet.add(o1.scale(r));
            VoidSlashRenderer.band(c, pose, p0, feet.add(o0.scale(r + 0.15f)), feet.add(o1.scale(r + 0.15f)), p1, SKY, alpha, alpha, SKY, 0f, 0f);
            VoidSlashRenderer.band(c, pose, p0, feet.add(o0.scale(r - 0.15f)), feet.add(o1.scale(r - 0.15f)), p1, SKY, alpha, alpha, SKY, 0f, 0f);
        }
    }

    // la ligne du degainé, elle suit le joueur et reste en l'air jusqu'a la coupe
    private static void line(VertexConsumer c, Matrix4f pose, Flash f, Vec3 cam, float t, float pt) {
        float alpha, width;
        if (f.cutAt < 0) {
            f.end = chest(f.player, pt);
            alpha = 0.85f + 0.15f * Mth.sin(t * 2.3f);
            width = 1f;
        } else {
            float d = t - f.cutAt;
            alpha = 1f - Mth.clamp(d / 8f, 0f, 1f);
            width = 1f + 1.5f * (float) Math.exp(-d / 1.5f);
        }
        Vec3 a = f.start.subtract(cam), b = f.end.subtract(cam);
        Vec3 d = b.subtract(a);
        Vec3 side = d.cross(a.add(b).scale(0.5));
        if (alpha <= 0.01f || d.lengthSqr() < 0.01 || side.lengthSqr() < 1e-6) return;
        side = side.normalize();

        int n = 10;
        for (int i = 0; i < n; i++) {
            float k0 = (float) i / n, k1 = (float) (i + 1) / n;
            float w0 = width * (0.25f + 0.75f * Mth.sin(k0 * Mth.PI)), w1 = width * (0.25f + 0.75f * Mth.sin(k1 * Mth.PI));
            Vec3 p0 = a.add(d.scale(k0)), p1 = a.add(d.scale(k1));
            beam(c, pose, p0, p1, side, 0.04f * w0, 0.04f * w1, CORE, alpha);
            beam(c, pose, p0, p1, side, 0.16f * w0, 0.16f * w1, SKY, 0.5f * alpha);
            beam(c, pose, p0, p1, side, 0.45f * w0, 0.45f * w1, DEEP, 0.18f * alpha);
        }
    }

    private static void beam(VertexConsumer c, Matrix4f pose, Vec3 p0, Vec3 p1, Vec3 side, float w0, float w1, float[] col, float alpha) {
        VoidSlashRenderer.band(c, pose, p0, p0.add(side.scale(w0)), p1.add(side.scale(w1)), p1, col, alpha, alpha, col, 0f, 0f);
        VoidSlashRenderer.band(c, pose, p0, p0.subtract(side.scale(w0)), p1.subtract(side.scale(w1)), p1, col, alpha, alpha, col, 0f, 0f);
    }

    private static float smooth(float x) {
        return x * x * (3 - 2 * x);
    }

    private static class Flash {
        final Player player;
        final int sheathAt;
        int drawAt = -1;
        int cutAt = -1;
        boolean beat;
        Vec3 start, end;

        Flash(Player player, int sheathAt) {
            this.player = player;
            this.sheathAt = sheathAt;
        }
    }

    // meme son mais moins fort et plus grave
    private record Muffled(SoundInstance sound) implements SoundInstance {
        @Override public float getVolume() { return sound.getVolume() * 0.35f; }
        @Override public float getPitch() { return sound.getPitch() * 0.7f; }

        // le reste c'est juste le son de base
        @Override public ResourceLocation getLocation() { return sound.getLocation(); }
        @Override public WeighedSoundEvents resolve(SoundManager manager) { return sound.resolve(manager); }
        @Override public Sound getSound() { return sound.getSound(); }
        @Override public SoundSource getSource() { return sound.getSource(); }
        @Override public double getX() { return sound.getX(); }
        @Override public double getY() { return sound.getY(); }
        @Override public double getZ() { return sound.getZ(); }
        @Override public boolean isLooping() { return sound.isLooping(); }
        @Override public boolean isRelative() { return sound.isRelative(); }
        @Override public int getDelay() { return sound.getDelay(); }
        @Override public Attenuation getAttenuation() { return sound.getAttenuation(); }
        @Override public boolean canStartSilent() { return sound.canStartSilent(); }
        @Override public boolean canPlaySound() { return sound.canPlaySound(); }
        @Override public CompletableFuture<AudioStream> getStream(SoundBufferLibrary buffers, Sound s, boolean looping) { return sound.getStream(buffers, s, looping); }
    }
}
