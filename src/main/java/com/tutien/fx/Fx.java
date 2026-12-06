package com.tutien.fx;

import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.concurrent.ThreadLocalRandom;

/** Bo ve hinh hoc bang hat: vong tron, sao, tram, van, bat quai, xoan oc, set. Tat ca nam tren mat phang ngang. */
public final class Fx {
    private Fx() {}

    public static Vec3d pt(Vec3d c, double r, double a) {
        return new Vec3d(c.x + Math.cos(a) * r, c.y, c.z + Math.sin(a) * r);
    }

    public static void dust(ServerWorld w, double x, double y, double z, int rgb, float scale) {
        w.spawnParticles(new DustParticleEffect(rgb, scale), x, y, z, 1, 0, 0, 0, 0);
    }

    private static boolean skip(double fade) {
        return fade < 1.0 && ThreadLocalRandom.current().nextDouble() > fade;
    }

    /** Vong tron; sweep 0..1 = ti le cung da ve (hieu ung "tu ve"). */
    public static void ring(ServerWorld w, Vec3d c, double r, double rot, double sweep,
                            double step, int rgb, float scale, double fade) {
        if (r < 0.1) return;
        int n = Math.max(8, (int) (2 * Math.PI * r / step));
        int lim = (int) (n * MathHelper.clamp(sweep, 0.0, 1.0));
        for (int i = 0; i < lim; i++) {
            if (skip(fade)) continue;
            double a = rot + i * 2 * Math.PI / n;
            dust(w, c.x + Math.cos(a) * r, c.y, c.z + Math.sin(a) * r, rgb, scale);
        }
    }

    public static void arc(ServerWorld w, Vec3d c, double r, double a0, double a1,
                           double step, int rgb, float scale, double fade) {
        int n = Math.max(2, (int) (Math.abs(a1 - a0) * r / step));
        for (int i = 0; i <= n; i++) {
            if (skip(fade)) continue;
            double a = a0 + (a1 - a0) * i / n;
            dust(w, c.x + Math.cos(a) * r, c.y, c.z + Math.sin(a) * r, rgb, scale);
        }
    }

    public static void line(ServerWorld w, Vec3d a, Vec3d b, double prog,
                            double step, int rgb, float scale, double fade) {
        Vec3d d = b.subtract(a);
        int n = Math.max(1, (int) (d.length() / step));
        int lim = (int) (n * MathHelper.clamp(prog, 0.0, 1.0));
        for (int i = 0; i <= lim; i++) {
            if (skip(fade)) continue;
            Vec3d p = a.add(d.multiply((double) i / n));
            dust(w, p.x, p.y, p.z, rgb, scale);
        }
    }

    /** Sao {n/k}: n=6,k=2 la luc giac sao; n=8,k=3 la bat giac sao. */
    public static void star(ServerWorld w, Vec3d c, double r, int n, int k, double rot,
                            double prog, double step, int rgb, float scale, double fade) {
        for (int i = 0; i < n; i++) {
            double a1 = rot + i * 2 * Math.PI / n;
            double a2 = rot + ((i + k) % n) * 2 * Math.PI / n;
            line(w, pt(c, r, a1), pt(c, r, a2), prog, step, rgb, scale, fade);
        }
    }

    /** Vach chia do (van) giua hai ban kinh. */
    public static void ticks(ServerWorld w, Vec3d c, double rIn, double rOut, int count, double rot,
                             double step, int rgb, float scale, double fade) {
        for (int i = 0; i < count; i++) {
            double a = rot + i * 2 * Math.PI / count;
            line(w, pt(c, rIn, a), pt(c, rOut, a), 1.0, step, rgb, scale, fade);
        }
    }

    /** Mot quai: 3 hao xep theo ban kinh. bits: bit0 = hao trong cung (1 = duong, 0 = am). */
    public static void trigram(ServerWorld w, Vec3d c, double r, double angle, int bits,
                               double step, int rgb, float scale, double fade) {
        Vec3d tan = new Vec3d(-Math.sin(angle), 0, Math.cos(angle));
        for (int row = 0; row < 3; row++) {
            double rr = r + row * 0.55;
            boolean yang = ((bits >> row) & 1) == 1;
            Vec3d mid = pt(c, rr, angle);
            if (yang) {
                line(w, mid.add(tan.multiply(-0.85)), mid.add(tan.multiply(0.85)), 1.0, step, rgb, scale, fade);
            } else {
                line(w, mid.add(tan.multiply(-0.85)), mid.add(tan.multiply(-0.17)), 1.0, step, rgb, scale, fade);
                line(w, mid.add(tan.multiply(0.17)), mid.add(tan.multiply(0.85)), 1.0, step, rgb, scale, fade);
            }
        }
    }

    /** Tru xoan oc (cot anh sang) tu base huong len tren. */
    public static void helix(ServerWorld w, Vec3d base, double h, double r, double phase,
                             int strands, int rgb, float scale, double fade) {
        if (h < 0.5) return;
        int steps = (int) (h / 0.3);
        for (int i = 0; i <= steps; i++) {
            double y = base.y + h * i / steps;
            for (int k = 0; k < strands; k++) {
                if (skip(fade)) continue;
                double a = phase + y * 2.4 + k * 2 * Math.PI / strands;
                dust(w, base.x + Math.cos(a) * r, y, base.z + Math.sin(a) * r, rgb, scale);
            }
        }
    }

    /** Tia set gap khuc tu a den b. */
    public static void bolt(ServerWorld w, Vec3d a, Vec3d b, double jitter) {
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        Vec3d d = b.subtract(a);
        int n = Math.max(2, (int) (d.length() / 0.7));
        Vec3d prev = a;
        for (int i = 1; i <= n; i++) {
            Vec3d p = a.add(d.multiply((double) i / n));
            if (i < n) {
                p = p.add((rnd.nextDouble() - 0.5) * 2 * jitter, (rnd.nextDouble() - 0.5) * jitter,
                        (rnd.nextDouble() - 0.5) * 2 * jitter);
            }
            Vec3d seg = p.subtract(prev);
            int m = Math.max(1, (int) (seg.length() / 0.25));
            for (int j = 0; j <= m; j++) {
                Vec3d q = prev.add(seg.multiply((double) j / m));
                w.spawnParticles(ParticleTypes.ELECTRIC_SPARK, q.x, q.y, q.z, 1, 0.02, 0.02, 0.02, 0.0);
            }
            dust(w, p.x, p.y, p.z, 0xFFFFFF, 1.6f);
            prev = p;
        }
    }

    /** Mot thanh phi kiem: than kiem tu base theo huong dir, chuoi kiem (hilt) o base, dau kiem sang. */
    public static void sword(ServerWorld w, Vec3d base, Vec3d dir, double len, int bladeRgb, int hiltRgb, float scale) {
        Vec3d d = dir.normalize();
        Vec3d tip = base.add(d.multiply(len));
        int n = Math.max(2, (int) (len / 0.3));
        for (int i = 0; i <= n; i++) {
            Vec3d p = base.add(d.multiply(len * i / n));
            dust(w, p.x, p.y, p.z, bladeRgb, scale);
        }
        Vec3d ref = Math.abs(d.y) > 0.95 ? new Vec3d(1, 0, 0) : new Vec3d(0, 1, 0);
        Vec3d side = d.crossProduct(ref).normalize().multiply(0.32);
        for (int i = -2; i <= 2; i++) {
            Vec3d p = base.add(side.multiply(i / 2.0));
            dust(w, p.x, p.y, p.z, hiltRgb, scale);
        }
        w.spawnParticles(ParticleTypes.END_ROD, tip.x, tip.y, tip.z, 1, 0, 0, 0, 0);
    }

    // ======================================================================
    // Bo ve moi cho Phat No Hoa Lien (hinh hoc 3D)
    // ======================================================================

    /** Hai vector don vi vuong goc voi n (de ve hinh tren mat phang bat ky). */
    public static Vec3d[] basis(Vec3d n) {
        Vec3d d = n.normalize();
        Vec3d ref = Math.abs(d.y) > 0.95 ? new Vec3d(1, 0, 0) : new Vec3d(0, 1, 0);
        Vec3d u = d.crossProduct(ref).normalize();
        Vec3d v = d.crossProduct(u).normalize();
        return new Vec3d[]{u, v};
    }

    /** Vong tron tren mat phang co phap tuyen n (vong nghieng, vong dung). */
    public static void ringN(ServerWorld w, Vec3d c, Vec3d n, double r, double rot, double sweep,
                             double step, int rgb, float scale, double fade) {
        if (r < 0.1) return;
        Vec3d[] uv = basis(n);
        int cnt = Math.max(8, (int) (2 * Math.PI * r / step));
        int lim = (int) (cnt * MathHelper.clamp(sweep, 0.0, 1.0));
        for (int i = 0; i < lim; i++) {
            if (skip(fade)) continue;
            double a = rot + i * 2 * Math.PI / cnt;
            Vec3d p = c.add(uv[0].multiply(Math.cos(a) * r)).add(uv[1].multiply(Math.sin(a) * r));
            dust(w, p.x, p.y, p.z, rgb, scale);
        }
    }

    /** Vo cau bang hat (qua cau lua, nang luong). count = so hat moi lan goi. */
    public static void shell(ServerWorld w, Vec3d c, double r, int count, int rgb, float scale) {
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        for (int i = 0; i < count; i++) {
            Vec3d v = new Vec3d(rnd.nextGaussian(), rnd.nextGaussian(), rnd.nextGaussian());
            if (v.lengthSquared() < 1.0E-6) continue;
            v = v.normalize().multiply(r);
            dust(w, c.x + v.x, c.y + v.y, c.z + v.z, rgb, scale);
        }
    }

    /**
     * Mot canh sen: moc o base, huong ra ngoai theo phuong vi az. open = goc so voi phuong thang dung
     * (0 = khep dung, 1.5 = nam ngang), curl = do cong dan theo chieu dai (am = mut canh cong len/vao trong).
     * Ve vien canh (hai ben) + gan giua; width = nua be rong lon nhat.
     */
    public static void petal(ServerWorld w, Vec3d base, double az, double len, double width,
                             double open, double curl, double step, int rgb, int ribRgb,
                             float scale, double fade) {
        Vec3d radial = new Vec3d(Math.cos(az), 0, Math.sin(az));
        Vec3d tan = new Vec3d(-Math.sin(az), 0, Math.cos(az));
        int n = Math.max(4, (int) (len / step));
        double ds = len / n;
        Vec3d p = base;
        for (int i = 0; i <= n; i++) {
            double s = (double) i / n;
            double th = open + curl * s;
            Vec3d dir = radial.multiply(Math.sin(th)).add(0, Math.cos(th), 0);
            double wd = width * Math.pow(Math.sin(Math.PI * Math.min(1.0, s * 0.92 + 0.04)), 0.8);
            if (!skip(fade)) {
                Vec3d e1 = p.add(tan.multiply(wd));
                Vec3d e2 = p.add(tan.multiply(-wd));
                dust(w, e1.x, e1.y, e1.z, rgb, scale);
                dust(w, e2.x, e2.y, e2.z, rgb, scale);
                if (i % 2 == 0) dust(w, p.x, p.y, p.z, ribRgb, scale);
            }
            p = p.add(dir.multiply(ds));
        }
    }
}
