package com.tutien.fx;

import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Ve linh binh bang hat mau tu pha (khong dung texture). Dung cho chieu Tat Dau Thanh Binh.
 * Co 4 loai: SHIELD (khien + kiem), SPEAR (thuong), ARCHER (cung), GENERAL (dai tuong: kich, ao choang, co lenh).
 * Toa do cuc bo cua binh si (nhan voi ti le s): fw = ve phia truoc, sd = sang ben, up = len cao (chan = 0, dinh mu ~ 2.3).
 */
public final class Warrior {
    public enum Kind { SHIELD, SPEAR, ARCHER, GENERAL }

    public static final int BRONZE = 0xD9A82E, DARK = 0x7A5A14, JADE = 0x58FFC8, WHITE = 0xFFFFFF;
    public static final int CRIMSON = 0xE0303A, WOOD = 0xB88A4A, STEEL = 0xDDE8FF, GOLD = 0xFFD54A;

    /** Chieu cao toi da (tinh ca long mu) o ti le 1. */
    private static final double TOP = 2.3;

    private Warrior() {}

    private static double sq(double v) { return v * v; }

    /** "But ve" gan voi mot binh si: doi toa do cuc bo sang the gioi, cat theo do hien hinh. */
    private static final class Pen {
        final ServerWorld w;
        final Vec3d foot, f, sd;
        final double s, clipY, step, fade;
        final float k;

        Pen(ServerWorld w, Vec3d foot, double az, double s, double form, double fade) {
            this.w = w;
            this.foot = foot;
            this.f = new Vec3d(Math.cos(az), 0, Math.sin(az));
            this.sd = new Vec3d(-Math.sin(az), 0, Math.cos(az));
            this.s = s;
            this.clipY = form >= 0.999 ? Double.MAX_VALUE : form * TOP * s;
            this.step = 0.24 * Math.max(1.0, Math.pow(s, 0.65));
            this.k = (float) Math.max(0.8, Math.min(2.2, 1.0 + 0.25 * (s - 1.0)));
            this.fade = fade;
        }

        void put(double fw, double sdw, double up, int rgb, float sc) {
            double y = up * s;
            if (y > clipY || y < -0.02) return;
            if (fade < 1.0 && ThreadLocalRandom.current().nextDouble() > fade) return;
            Vec3d p = foot.add(f.multiply(fw * s)).add(sd.multiply(sdw * s));
            Fx.dust(w, p.x, foot.y + y, p.z, rgb, sc * k);
        }

        void seg(double f1, double s1, double u1, double f2, double s2, double u2, int rgb, float sc) {
            double len = Math.sqrt(sq(f2 - f1) + sq(s2 - s1) + sq(u2 - u1)) * s;
            int n = Math.max(1, (int) (len / step));
            for (int i = 0; i <= n; i++) {
                double a = (double) i / n;
                put(f1 + (f2 - f1) * a, s1 + (s2 - s1) * a, u1 + (u2 - u1) * a, rgb, sc);
            }
        }
    }

    /**
     * Ve mot binh si (goi moi 3-4 tick la du, hat dust song ~1 giay).
     *
     * @param foot  vi tri chan
     * @param az    huong nhin (rad, x = cos, z = sin)
     * @param kind  loai binh
     * @param s     ti le (1 = cao 2 block; dai tuong ~1.7; phap tuong khong lo ~5)
     * @param form  do hien hinh 0..1 (hien dan tu chan len dau)
     * @param phase pha buoc chan (rad)
     * @param move  0 = dung yen, 1 = dang hanh quan
     * @param act   SPEAR: do dam 0..1 | SHIELD: vung kiem 0..1 | ARCHER: do keo cung 0..1 |
     *              GENERAL: GOC cay kich (rad; 0 = thang dung, am = ngua ra sau, duong = chem ve truoc, ~2.3 = bo xuong dat)
     * @param fade  xac suat ve tung hat 0..1 (dung de tan dan)
     * @param armor mau giap
     * @param glow  mau ngoc quang (mat, nguc, vai)
     */
    public static void draw(ServerWorld w, Vec3d foot, double az, Kind kind, double s, double form,
                            double phase, double move, double act, double fade, int armor, int glow) {
        if (form <= 0.02 || fade <= 0.02) return;
        Pen p = new Pen(w, foot, az, s, form, fade);
        boolean gen = kind == Kind.GENERAL;

        // ---- chan + giay ----
        double sw = Math.sin(phase) * move, cw = Math.cos(phase) * move;
        double lf = 0.32 * sw, ll = 0.20 * Math.max(0.0, cw);
        double rf = -0.32 * sw, rl = 0.20 * Math.max(0.0, -cw);
        p.seg(0, 0.15, 0.95, lf, 0.17, ll + 0.04, DARK, 1.3f);
        p.seg(0, -0.15, 0.95, rf, -0.17, rl + 0.04, DARK, 1.3f);
        p.put(lf + 0.08, 0.17, ll + 0.03, armor, 1.6f);
        p.put(rf + 0.08, -0.17, rl + 0.03, armor, 1.6f);

        // ---- gia vay, than, nguc ----
        p.seg(0, -0.22, 0.95, 0, 0.22, 0.95, armor, 1.4f);
        p.put(0.1, 0, 0.82, DARK, 1.4f);
        p.seg(0, 0, 0.95, 0, 0, 1.55, armor, 1.6f);
        p.put(0.14, 0, 1.35, glow, 1.5f);
        p.put(0.12, 0.13, 1.2, armor, 1.3f);
        p.put(0.12, -0.13, 1.2, armor, 1.3f);

        // ---- vai ----
        p.seg(0, -0.34, 1.55, 0, 0.34, 1.55, armor, 1.3f);
        p.put(0, 0.37, 1.60, glow, 1.7f);
        p.put(0, -0.37, 1.60, glow, 1.7f);

        // ---- dau + mu + long mu ----
        for (int i = 0; i < 6; i++) {
            double a = i * Math.PI / 3;
            p.put(Math.cos(a) * 0.15, Math.sin(a) * 0.15, 1.72, armor, 1.2f);
        }
        p.put(0, 0, 1.92, armor, 1.6f);
        p.put(0.16, 0.06, 1.74, WHITE, 0.9f);
        p.put(0.16, -0.06, 1.74, WHITE, 0.9f);
        double plume = gen ? 1.6 : 1.0;
        p.seg(-0.08, 0, 1.92, -0.28 * plume, 0, 2.12 + 0.1 * (plume - 1), CRIMSON, 1.2f);

        switch (kind) {
            case SPEAR -> {
                double base = 0.35 + 0.8 * act;
                p.seg(0, 0.34, 1.5, base, 0.30, 1.30, armor, 1.1f);          // tay sau
                p.seg(0, -0.34, 1.5, base + 0.55, -0.12, 1.26, armor, 1.1f);  // tay truoc
                p.seg(base - 0.9, 0.30, 1.25, base + 1.55, 0.30, 1.32, WOOD, 1.1f);
                p.put(base + 1.42, 0.30, 1.31, CRIMSON, 1.7f);               // tua do
                p.seg(base + 1.55, 0.30, 1.32, base + 1.95, 0.30, 1.34, WHITE, 1.6f);
                p.put(base + 2.0, 0.30, 1.35, glow, 2.1f);
                if (act > 0.3) {                                              // vet dam
                    p.seg(base + 2.0, 0.30, 1.35, base + 2.0 + 1.5 * act, 0.30, 1.36, glow, 1.2f);
                }
            }
            case SHIELD -> {
                double a = -0.5 + act * 2.2;
                double tipF = 0.3 + 0.95 * Math.sin(a), tipU = 1.25 + 0.75 * Math.cos(a);
                p.seg(0, 0.34, 1.5, 0.3, 0.32, 1.25, armor, 1.1f);
                p.seg(0, -0.34, 1.5, 0.42, -0.30, 1.25, armor, 1.1f);
                p.seg(0.3, 0.32, 1.25, tipF, 0.32, tipU, STEEL, 1.2f);
                p.put(tipF, 0.32, tipU, glow, 1.9f);
                if (act > 0.1) {                                              // cung kiem
                    for (int kk = 1; kk <= 4; kk++) {
                        double a2 = a - kk * 0.28;
                        p.put(0.3 + 0.95 * Math.sin(a2), 0.32, 1.25 + 0.75 * Math.cos(a2), glow, 1.4f);
                    }
                }
                if (p.clipY >= 1.8 * s) {                                     // khien (hien sau cung)
                    Vec3d c = foot.add(p.f.multiply(0.5 * s)).add(p.sd.multiply(-0.32 * s)).add(0, 1.25 * s, 0);
                    Fx.ringN(w, c, p.f, 0.5 * s, 0, 1.0, 0.26 * Math.max(1.0, s), armor, 1.3f, fade);
                    Fx.ringN(w, c, p.f, 0.28 * s, 0, 1.0, 0.3 * Math.max(1.0, s), glow, 1.0f, fade);
                    Fx.dust(w, c.x + p.f.x * 0.06, c.y, c.z + p.f.z * 0.06, WHITE, 2.0f);
                }
            }
            case ARCHER -> {
                double nock = 0.45 - 0.5 * act;
                double topF = 0.55, topU = 1.35 + 0.6;
                for (int i = -4; i <= 4; i++) {                               // than cung
                    double u = i / 4.0;
                    p.put(0.55 + 0.22 * (1 - u * u), -0.20, 1.35 + 0.6 * u, WOOD, 1.2f);
                }
                p.seg(topF, -0.20, topU, nock, -0.20, 1.35, STEEL, 0.8f);     // day cung
                p.seg(topF, -0.20, 1.35 - 0.6, nock, -0.20, 1.35, STEEL, 0.8f);
                p.seg(0, 0.34, 1.5, nock, -0.20, 1.35, armor, 1.1f);
                p.seg(0, -0.34, 1.5, 0.64, -0.20, 1.35, armor, 1.1f);
                if (act > 0.05) {                                             // mui ten
                    p.seg(nock, -0.20, 1.35, nock + 1.0, -0.20, 1.35, GOLD, 1.0f);
                    p.put(nock + 1.05, -0.20, 1.35, WHITE, 1.8f);
                    p.put(nock + 1.2, -0.20, 1.35, glow, 1.2f);
                }
            }
            case GENERAL -> {
                // ky lenh tren lung (chi ve khi chua phong to thanh phap tuong)
                if (s < 3.0) {
                    p.seg(-0.25, 0, 0.9, -0.25, 0, 3.3, GOLD, 1.1f);
                    p.put(-0.25, 0, 3.4, WHITE, 2.2f);
                    for (int col = 0; col <= 4; col++) {
                        double sdw = 0.12 + col * 0.22;
                        double wave = wave(phase, col);
                        for (int row = 0; row <= 3; row++) {
                            double up = 3.2 - row * 0.22;
                            boolean edge = col == 4 || row == 0 || row == 3;
                            p.put(wave, sdw, up, edge ? GOLD : CRIMSON, edge ? 1.3f : 1.7f);
                        }
                    }
                    p.put(wave(phase, 2), 0.56, 2.88, WHITE, 1.4f);           // huy hieu giua co
                }
                // ao choang
                for (int kk = -1; kk <= 1; kk++) {
                    double wv = 0.12 * Math.sin(phase * 0.7 + kk);
                    p.seg(-0.05, kk * 0.3, 1.5, -0.7 + wv, kk * 0.38, 0.55, CRIMSON, 1.3f);
                }
                // kich: than + luoi trang nguyet
                double ang = act;
                double dF = Math.sin(ang), dU = Math.cos(ang);
                double hF = 0.45, hU = 1.3;
                p.seg(0, 0.34, 1.5, hF, 0.33, hU, armor, 1.2f);
                p.seg(0, -0.34, 1.5, hF + dF * 0.9, 0.2, hU + dU * 0.9, armor, 1.2f);
                p.seg(hF - dF * 0.8, 0.33, hU - dU * 0.8, hF + dF * 3.0, 0.33, hU + dU * 3.0, WOOD, 1.2f);
                p.seg(hF + dF * 3.0, 0.33, hU + dU * 3.0, hF + dF * 3.7, 0.33, hU + dU * 3.7, STEEL, 1.7f);
                p.put(hF + dF * 3.25, 0.62, hU + dU * 3.25, WHITE, 1.6f);
                p.put(hF + dF * 3.25, 0.04, hU + dU * 3.25, WHITE, 1.6f);
                p.put(hF + dF * 3.8, 0.33, hU + dU * 3.8, glow, 2.3f);
                if (ang > 0.5) {                                              // vet chem
                    for (int kk = 1; kk <= 6; kk++) {
                        double a2 = ang - kk * 0.22;
                        p.put(hF + Math.sin(a2) * 3.4, 0.33, hU + Math.cos(a2) * 3.4, glow, 1.8f);
                    }
                }
            }
        }

        // ---- vong ngoc quang duoi chan ----
        if (form > 0.15) {
            Fx.ring(w, foot.add(0, 0.08, 0), 0.55 * s, phase * 0.1, 1.0, 0.45 * Math.max(1.0, s * 0.7),
                    glow, 0.8f, fade);
        }
    }

    private static double wave(double phase, int col) {
        return -0.25 - 0.10 * Math.sin(phase * 0.5 + col * 0.9);
    }
}
