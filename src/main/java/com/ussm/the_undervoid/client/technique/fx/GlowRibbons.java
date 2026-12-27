package com.ussm.the_undervoid.client.technique.fx;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

public class GlowRibbons {
    // normal null = face a la camera, sinon a plat
    public static void strip(VertexConsumer consumer, Matrix4f pose, Vec3[] pts, float[] w, float[] al, Vec3 normal,
                             float width, float r, float g, float b, float alpha) {
        int n = pts.length;
        Vec3[] side = new Vec3[n];
        for (int i = 0; i < n; i++) {
            Vec3 d = pts[Math.min(i + 1, n - 1)].subtract(pts[Math.max(i - 1, 0)]);
            Vec3 s = d.cross(normal == null ? pts[i] : normal);
            side[i] = s.lengthSqr() < 1e-10 ? Vec3.ZERO : s.normalize().scale(width * w[i]);
        }
        for (int i = 0; i < n - 1; i++) {
            Vec3 p = pts[i], q = pts[i + 1];
            float a0 = al[i] * alpha, a1 = al[i + 1] * alpha;
            if (a0 <= 0.002f && a1 <= 0.002f) continue;
            quad(consumer, pose, p, p.add(side[i]), q.add(side[i + 1]), q, r, g, b, a0, 0f, 0f, a1);
            quad(consumer, pose, p, p.subtract(side[i]), q.subtract(side[i + 1]), q, r, g, b, a0, 0f, 0f, a1);
        }
    }

    public static void ring(VertexConsumer consumer, Matrix4f pose, Vec3 o, float a0, float a1, float r0, float r1,
                            float r, float g, float b, float al0, float al1) {
        if (r1 <= r0) return;
        float c0 = Mth.cos(a0), s0 = Mth.sin(a0), c1 = Mth.cos(a1), s1 = Mth.sin(a1);
        quad(consumer, pose, o.add(c0 * r0, 0, s0 * r0), o.add(c0 * r1, 0, s0 * r1), o.add(c1 * r1, 0, s1 * r1), o.add(c1 * r0, 0, s1 * r0),
                r, g, b, al0, al1, al1, al0);
    }

    public static void wall(VertexConsumer consumer, Matrix4f pose, Vec3 o, float a0, float a1, float radius, float height,
                            float r, float g, float b, float alpha) {
        float c0 = Mth.cos(a0) * radius, s0 = Mth.sin(a0) * radius, c1 = Mth.cos(a1) * radius, s1 = Mth.sin(a1) * radius;
        quad(consumer, pose, o.add(c0, 0, s0), o.add(c1, 0, s1), o.add(c1, height, s1), o.add(c0, height, s0), r, g, b, alpha, alpha, 0f, 0f);
    }

    public static void quad(VertexConsumer consumer, Matrix4f pose, Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3,
                            float r, float g, float b, float a0, float a1, float a2, float a3) {
        vertex(consumer, pose, p0, r, g, b, a0);
        vertex(consumer, pose, p1, r, g, b, a1);
        vertex(consumer, pose, p2, r, g, b, a2);
        vertex(consumer, pose, p3, r, g, b, a3);
        // et a l'envers, sinon des fois on voit rien
        vertex(consumer, pose, p3, r, g, b, a3);
        vertex(consumer, pose, p2, r, g, b, a2);
        vertex(consumer, pose, p1, r, g, b, a1);
        vertex(consumer, pose, p0, r, g, b, a0);
    }

    private static void vertex(VertexConsumer consumer, Matrix4f pose, Vec3 p, float r, float g, float b, float a) {
        consumer.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor(r, g, b, a);
    }
}
