package com.tutien.skill;

import com.tutien.ModSounds;
import com.tutien.fx.Fx;
import com.tutien.fx.Snd;
import com.tutien.fx.Timeline;
import com.tutien.fx.Timelines;
import com.tutien.fx.Warrior;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 撒豆成兵 - Tat Dau Thanh Binh (Tát Đậu Thành Binh). Than thong trieu binh, y tuong tu Tien Nghich.
 * Giai doan: Ngung Dau (linh dau hoi tu o tay) -> Tat Dau (rai dau bay thanh cung) -> Hoa Binh (dau moc mam,
 * hoa linh binh 3 lop + dai tuong) -> Hanh Quan (bao vay, tieu van, tien vu) -> Xung Tran (thuong dam, khien chem)
 * -> Binh Hon Quy Nhat (binh tan thanh dong anh sang don vao dai tuong) -> Thien Binh Phap Tuong tran the (kich bo xuong).
 * Nham vao diem dang nhin (toi da 30 block, gan hon 10 block thi tran dat o 10 block phia truoc).
 */
public final class TatDauThanhBinh implements Skill {
    // ---- Thong so (sua o day de can bang) ----
    public static final double RANGE = 30.0, MIN_DIST = 10.0;
    public static final double R_OUT = 8.5, R_IN = 5.5;               // ban kinh 2 vong binh luc dau
    public static final double R_OUT_END = 7.0, R_IN_END = 3.2;       // ban kinh khi bao vay khep lai
    public static final double R_VOLLEY = 6.5, R_THRUST = 5.5, R_SLAM = 9.0;
    public static final float DMG_VOLLEY = 3.5f;                      // 3 dot tien vu
    public static final float DMG_THRUST = 3.0f;                      // 3 dot thuong xung
    public static final float DMG_SLAM_MAX = 26.0f, DMG_SLAM_MIN = 9.0f;   // Phap Tuong tran the
    public static final int SLOW_TICKS = 120;                         // Lam cham II (Van Khon)
    public static final double GIANT_SCALE = 5.0, GENERAL_SCALE = 1.7;
    public static final double GIANT_BACK = 9.5;                      // phap tuong dung sau tam tran bao nhieu block
    /** Ve moi binh moi N tick (so lon = nhe may hon nhung hat thua hon). */
    static final int SOLDIER_PERIOD = 5;

    // ---- Moc thoi gian (tick, 20 tick = 1 giay) ----
    static final int T_LAUNCH0 = 32, FLIGHT = 20;                     // dau bay 20 tick, binh dau tien rai o tick 32
    static final int T_GEN_LAUNCH = 62, GEN_FLIGHT = 24;              // hat dau lon cua dai tuong
    static final int T_HORN = 124, T_MARCH0 = 140, T_MARCH1 = 180;
    static final int[] T_VOLLEY = {146, 158, 170};
    static final int ARROW_FLIGHT = 14;
    static final int[] T_THRUST = {178, 186, 194};
    static final int T_UNITE = 196, T_GIANT = 206, T_RAISE = 216, T_SWING = 238, T_SLAM = 246;
    static final int T_GFADE = 258, END = 290;
    /** Moc phat giong (tick). Chinh lai sau khi co file giong that (do do dai bang ffprobe). */
    static final int V_L1 = 0, V_L2 = 51, V_L3 = 104, V_L4 = 170;

    // ---- Mau ----
    static final int GOLD = 0xFFD54A, AMBER = 0xFFB347, JADE = 0x58FFC8, LEAF = 0x7CFF6B;
    static final int WHITE = 0xFFFFFF, PALE = 0xFFF1B0, CRIMSON = 0xE0303A, RED = 0xFF5A3A;
    static final int BRONZE = 0xD9A82E;

    @Override public String id() { return "tat_dau_thanh_binh"; }
    @Override public String displayName() { return "Tát Đậu Thành Binh"; }
    @Override public String hanName() { return "撒豆成兵"; }
    @Override public int cooldownTicks() { return 700; }

    @Override
    public boolean cast(ServerWorld world, ServerPlayerEntity caster) {
        Timelines.add(new Cast(world, caster));
        return true;
    }

    private static double clamp01(double v) { return MathHelper.clamp(v, 0.0, 1.0); }
    private static double easeOut(double p) { return 1 - Math.pow(1 - p, 3); }
    private static double easeIn(double p) { return p * p; }
    private static double smooth(double p) { return p * p * (3 - 2 * p); }

    /** Xung 0 -> 1 -> 0: tang trong up tick, giam trong down tick, bat dau o t0. */
    private static double pulse(int t, int t0, int up, int down) {
        if (t < t0 || t > t0 + up + down) return 0.0;
        return t < t0 + up ? (t - t0) / (double) up : 1.0 - (t - t0 - up) / (double) down;
    }

    private static double pulses(int t, int[] at, int up, int down) {
        double m = 0.0;
        for (int a : at) m = Math.max(m, pulse(t, a, up, down));
        return m;
    }

    private static Vec3d bez(Vec3d a, Vec3d c, Vec3d b, double s) {
        double u = 1 - s;
        return a.multiply(u * u).add(c.multiply(2 * u * s)).add(b.multiply(s * s));
    }

    // ======================================================================
    private static final class Sol {
        final int idx;
        final Warrior.Kind kind;
        final boolean outer;      // true = vong ngoai (cung thu), false = vong trong (khien / thuong)
        final double ang;
        final int launch, land;
        Sol(int idx, Warrior.Kind kind, boolean outer, double ang, int launch, int land) {
            this.idx = idx; this.kind = kind; this.outer = outer; this.ang = ang; this.launch = launch; this.land = land;
        }
        int formStart() { return land + 4; }
        int dissolveStart() { return T_UNITE + idx / 2; }
    }

    private static final class Arrow {
        final Vec3d from, to;
        final int launch;
        final double peak;
        Arrow(Vec3d from, Vec3d to, int launch, double peak) {
            this.from = from; this.to = to; this.launch = launch; this.peak = peak;
        }
        Vec3d at(double s) {
            return from.add(to.subtract(from).multiply(s)).add(0, peak * 4 * s * (1 - s), 0);
        }
    }

    // ======================================================================
    private static final class Cast extends Timeline {
        final UUID casterId;
        final Vec3d g;          // chan nguoi tung
        final Vec3d hand;       // noi linh dau hoi tu
        final Vec3d ctr;        // tam tran (diem nham, sat mat dat)
        final double az0;       // huong tu nguoi tung toi tam tran
        final Vec3d fwd0;       // vector don vi nam ngang theo huong tren
        final Sol[] sol = new Sol[24];
        final Vec3d genFoot;    // cho dai tuong dung, cung la cho phap tuong hien ra
        final Vec3d genLand;
        final double genAz;     // dai tuong quay mat ve phia nguoi tung
        final List<Arrow> arrows = new ArrayList<>();

        Cast(ServerWorld w, ServerPlayerEntity p) {
            super(w);
            casterId = p.getUuid();
            g = new Vec3d(p.getX(), p.getY() + 0.12, p.getZ());
            Vec3d look = p.getRotationVec(1.0f);
            hand = p.getEyePos().add(look.multiply(1.1)).add(0, -0.5, 0);

            HitResult hr = p.raycast(RANGE, 1.0f, false);
            Vec3d aim = hr.getPos();
            double dx = aim.x - g.x, dz = aim.z - g.z;
            double d = Math.sqrt(dx * dx + dz * dz);
            double lx = look.x, lz = look.z;
            double ll = Math.sqrt(lx * lx + lz * lz);
            if (ll < 0.05) { lx = 1.0; lz = 0.0; ll = 1.0; }
            if (d < MIN_DIST) {
                aim = new Vec3d(g.x + lx / ll * MIN_DIST, aim.y, g.z + lz / ll * MIN_DIST);
                dx = aim.x - g.x;
                dz = aim.z - g.z;
                d = MIN_DIST;
            }
            fwd0 = new Vec3d(dx / d, 0, dz / d);
            az0 = Math.atan2(dz, dx);
            ctr = new Vec3d(aim.x, groundY(aim.x, aim.z, MathHelper.clamp(aim.y, g.y - 8, g.y + 6)), aim.z);

            // 24 binh: i chan = cung thu (vong ngoai), i le = vong trong xen ke khien / thuong; quet vong tron quanh tam
            for (int i = 0; i < 24; i++) {
                boolean outer = i % 2 == 0;
                Warrior.Kind kind = outer ? Warrior.Kind.ARCHER
                        : (((i / 2) % 2 == 0) ? Warrior.Kind.SHIELD : Warrior.Kind.SPEAR);
                double ang = az0 + Math.PI + i * Math.PI * 2 / 24;
                int launch = T_LAUNCH0 + (int) (i * 0.8);
                sol[i] = new Sol(i, kind, outer, ang, launch, launch + FLIGHT);
            }
            Vec3d gp = new Vec3d(ctr.x + fwd0.x * GIANT_BACK, ctr.y, ctr.z + fwd0.z * GIANT_BACK);
            genFoot = new Vec3d(gp.x, groundY(gp.x, gp.z, ctr.y), gp.z);
            genLand = genFoot;
            genAz = az0 + Math.PI;
            p.sendMessage(Text.literal("撒豆成兵 · Tát Đậu Thành Binh").formatted(Formatting.GOLD, Formatting.BOLD), true);
        }

        /** Do cao mat dat tai (x, z): quet xuong tu ref + 5, bo qua khong khi, co, hoa (khong co va cham). */
        private double groundY(double x, double z, double ref) {
            BlockPos.Mutable m = new BlockPos.Mutable(x, ref + 5, z);
            for (int i = 0; i < 28 && m.getY() > world.getBottomY(); i++) {
                if (!world.getBlockState(m).getCollisionShape(world, m).isEmpty()) return m.getY() + 1.05;
                m.move(0, -1, 0);
            }
            return ref + 0.05;
        }

        // ------------------------------------------------------------ vi tri binh theo thoi gian
        private double press(int t) {
            return smooth(clamp01((t - T_MARCH0) / (double) (T_MARCH1 - T_MARCH0)));
        }

        private double radiusOf(Sol s, int t) {
            double q = press(t);
            return s.outer ? R_OUT + (R_OUT_END - R_OUT) * q : R_IN + (R_IN_END - R_IN) * q;
        }

        private Vec3d landSpot(Sol s) {
            double r = s.outer ? R_OUT : R_IN;
            double x = ctr.x + Math.cos(s.ang) * r, z = ctr.z + Math.sin(s.ang) * r;
            return new Vec3d(x, groundY(x, z, ctr.y), z);
        }

        private Vec3d posOf(Sol s, int t) {
            double r = radiusOf(s, t);
            double x = ctr.x + Math.cos(s.ang) * r, z = ctr.z + Math.sin(s.ang) * r;
            return new Vec3d(x, groundY(x, z, ctr.y), z);
        }

        private Vec3d giantChest() {
            return genFoot.add(0, 1.45 * GIANT_SCALE, 0);
        }

        @Override
        public boolean tick() {
            int t = this.t++;
            if (t >= END) return true;
            events(t);
            gather(t);
            beans(t);
            sprouts(t);
            circle(t);
            soldiers(t);
            general(t);
            arrowFlight(t);
            streams(t);
            giant(t);
            slam(t);
            return false;
        }

        // ------------------------------------------------------------ NGUNG DAU (0 - 1.6s)
        private void gather(int t) {
            if (t >= T_LAUNCH0 + 6) return;
            double p = clamp01(t / (double) T_LAUNCH0);
            double r = 0.18 + 0.30 * easeOut(p);
            Fx.shell(world, hand, r, 7, JADE, 1.2f);
            Fx.shell(world, hand, r * 0.55, 4, WHITE, 1.3f);
            Fx.dust(world, hand.x, hand.y, hand.z, PALE, 2.0f);
            // 14 hat linh dau quay quanh, 2 vong nghieng nguoc chieu
            for (int k = 0; k < 14; k++) {
                int ringId = k % 2;
                double a = t * (ringId == 0 ? 0.30 : -0.24) + k * Math.PI * 2 / 7.0;
                Vec3d n = ringId == 0 ? new Vec3d(0.35, 1, 0.2) : new Vec3d(-0.4, 0.7, 0.9);
                Vec3d[] uv = Fx.basis(n);
                double rr = 0.55 + 0.25 * ringId + 0.2 * p;
                Vec3d q = hand.add(uv[0].multiply(Math.cos(a) * rr)).add(uv[1].multiply(Math.sin(a) * rr));
                Fx.dust(world, q.x, q.y, q.z, k % 4 < 2 ? GOLD : LEAF, 1.5f);
            }
            if (t % 2 == 0) {
                // linh khi hoi tu vao tay
                for (int k = 0; k < 5; k++) {
                    double a = ThreadLocalRandom.current().nextDouble() * Math.PI * 2;
                    double e = ThreadLocalRandom.current().nextDouble() - 0.5;
                    Vec3d from = hand.add(Math.cos(a) * 3.2 * (1 - p) + 0.3, e * 3.0 * (1 - p), Math.sin(a) * 3.2 * (1 - p));
                    Fx.line(world, from, hand, 1.0, 0.8, k % 2 == 0 ? JADE : GOLD, 0.9f, 0.5);
                }
            }
            // phu van duoi chan nguoi tung: vong doi + ngu hanh (ngu giac sao)
            if (t % 2 == 0) {
                double sw = clamp01(t / 22.0), rot = t * 0.015;
                double f = t < T_LAUNCH0 ? 1.0 : Math.max(0.0, 1.0 - (t - T_LAUNCH0) / 6.0);
                if (f > 0) {
                    Fx.ring(world, g, 3.0, rot, sw, 0.5, GOLD, 1.3f, f);
                    Fx.ring(world, g, 2.5, -rot, sw, 0.55, JADE, 1.0f, f);
                    Fx.star(world, g, 2.7, 5, 2, rot * 2, sw, 0.6, AMBER, 1.0f, f);
                    Fx.ticks(world, g, 3.1, 3.5, 40, -rot, 0.4, PALE, 0.8f, f * sw);
                }
            }
        }

        // ------------------------------------------------------------ TAT DAU: dau bay theo cung
        private void beans(int t) {
            for (Sol s : sol) {
                if (t >= s.launch && t < s.land) {
                    Vec3d to = landSpot(s);
                    double p = (t - s.launch) / (double) FLIGHT;
                    double h = 2.2 + hand.distanceTo(to) * 0.12;
                    drawBean(hand, to, h, p, 1.0f);
                }
            }
            // hat dau lon cua dai tuong
            if (t >= T_GEN_LAUNCH && t < T_GEN_LAUNCH + GEN_FLIGHT) {
                double p = (t - T_GEN_LAUNCH) / (double) GEN_FLIGHT;
                double h = 3.5 + hand.distanceTo(genLand) * 0.18;
                drawBean(hand, genLand, h, p, 2.2f);
            }
        }

        private void drawBean(Vec3d from, Vec3d to, double h, double p, float size) {
            Vec3d pos = from.add(to.subtract(from).multiply(p)).add(0, h * 4 * p * (1 - p), 0);
            Fx.dust(world, pos.x, pos.y, pos.z, GOLD, 1.5f * size);
            Fx.dust(world, pos.x, pos.y, pos.z, WHITE, 0.8f * size);
            for (int kk = 1; kk <= 5; kk++) {
                double pp = Math.max(0.0, p - kk * 0.035);
                Vec3d tp = from.add(to.subtract(from).multiply(pp)).add(0, h * 4 * pp * (1 - pp), 0);
                int col = kk < 3 ? AMBER : (kk < 5 ? LEAF : JADE);
                Fx.dust(world, tp.x, tp.y, tp.z, col, Math.max(0.5f, (1.3f - kk * 0.14f) * (size > 1 ? 1.6f : 1.0f)));
            }
        }

        // ------------------------------------------------------------ HOA BINH: mam non, cot sang, phu van
        private void sprouts(int t) {
            for (Sol s : sol) {
                int a = t - s.land;
                if (a < 0 || a > 34) continue;
                Vec3d f = landSpot(s);
                if (a == 0) {
                    world.spawnParticles(ParticleTypes.TOTEM_OF_UNDYING, f.x, f.y + 0.3, f.z, 10, 0.3, 0.2, 0.3, 0.25);
                }
                if (a < 6) {                                                // mam dau moc len
                    double p = (a + 1) / 6.0;
                    Vec3d top = f.add(0, 1.3 * p, 0);
                    Fx.line(world, f, top, 1.0, 0.25, LEAF, 1.2f, 1.0);
                    Fx.line(world, top, top.add(0.45 * p, 0.2 * p, 0), 1.0, 0.2, LEAF, 1.1f, 1.0);
                    Fx.line(world, top, top.add(-0.45 * p, 0.2 * p, 0), 1.0, 0.2, LEAF, 1.1f, 1.0);
                }
                if (a % 2 == 0 && a <= 30) {
                    double life = 1.0 - a / 34.0;
                    Fx.ring(world, f.add(0, 0.05, 0), 0.5 + 0.55 * easeOut(clamp01(a / 12.0)), a * 0.08, 1.0, 0.4,
                            JADE, 1.1f, life);
                    Fx.ring(world, f.add(0, 0.05, 0), 0.9, -a * 0.06, clamp01(a / 10.0), 0.45, GOLD, 1.0f, life);
                    if (a >= 2) {
                        Fx.helix(world, f, 3.4 * easeOut(clamp01((a - 2) / 14.0)), 0.55, a * 0.5, 2, JADE, 1.0f, life);
                        Fx.helix(world, f, 3.0 * easeOut(clamp01((a - 2) / 14.0)), 0.3, -a * 0.6, 2, GOLD, 1.0f, life);
                    }
                }
            }
            // cot sang cua dai tuong
            int a = t - (T_GEN_LAUNCH + GEN_FLIGHT);
            if (a >= 0 && a <= 44 && t % 2 == 0) {
                double life = 1.0 - a / 44.0;
                double h = 9.0 * easeOut(clamp01(a / 22.0));
                Fx.helix(world, genFoot, h, 1.1, a * 0.4, 3, GOLD, 1.3f, life);
                Fx.helix(world, genFoot, h * 0.85, 0.6, -a * 0.5, 3, JADE, 1.2f, life);
                Fx.line(world, genFoot, genFoot.add(0, h, 0), 1.0, 0.5, WHITE, 1.6f, life);
                if (a < 14) {
                    Fx.ring(world, genFoot.add(0, 0.05, 0), (a + 1) / 14.0 * 6.0, 0, 1, 0.5, GOLD, 1.5f, 1.0);
                }
                Fx.ring(world, genFoot.add(0, 0.05, 0), 2.6, a * 0.05, 1.0, 0.5, JADE, 1.2f, life);
                Fx.star(world, genFoot.add(0, 0.05, 0), 2.4, 5, 2, -a * 0.06, 1.0, 0.6, AMBER, 1.0f, life);
            }
        }

        // ------------------------------------------------------------ BINH TRAN duoi dat
        private void circle(int t) {
            if (t < 56 || t >= T_UNITE + 22) return;
            double prog = clamp01((t - 56) / 26.0);
            double fade = t < T_UNITE ? 1.0 : Math.max(0.0, 1.0 - (t - T_UNITE) / 22.0);
            double q = press(t);
            double ro = R_OUT + 1.3 - (R_OUT - R_OUT_END) * q;
            double ri = R_IN - (R_IN - R_IN_END) * q;
            double rot = t * 0.008;
            Vec3d c = ctr.add(0, 0.08, 0);
            // chia deu cho 3 tick de khong dot bien so hat: moi bo phan ve moi 3 tick
            switch (t % 3) {
                case 0 -> {
                    Fx.ring(world, c, ro, rot, prog, 0.55, GOLD, 1.4f, fade);
                    Fx.ticks(world, c, ro - 1.9, ro - 1.35, 48, -rot, 0.5, PALE, 0.8f, fade * prog);
                }
                case 1 -> {
                    Fx.ring(world, c, ro - 0.55, -rot, prog, 0.6, JADE, 1.1f, fade);
                    Fx.ring(world, c, ri + 0.7, rot * 1.5, prog, 0.6, GOLD, 1.2f, fade);
                }
                default -> {
                    Fx.star(world, c, ro - 1.1, 12, 5, rot * 2, prog, 0.9, AMBER, 0.9f, fade);
                    Fx.star(world, c, ri, 5, 2, -rot * 3, prog, 0.7, JADE, 1.0f, fade);
                    if (t >= T_MARCH0) {                                    // vung van khon (do)
                        double pr = clamp01((t - T_MARCH0) / 10.0);
                        Fx.ring(world, c, R_VOLLEY, -rot * 2, pr, 0.5, CRIMSON, 1.3f, fade);
                        Fx.ring(world, c, R_VOLLEY - 0.4, rot * 2, pr, 0.55, RED, 1.0f, fade);
                    }
                }
            }
        }

        // ------------------------------------------------------------ LINH BINH
        private void soldiers(int t) {
            for (Sol s : sol) {
                if ((t + s.idx) % SOLDIER_PERIOD != 0) continue;
                if (t < s.formStart()) continue;
                double form = clamp01((t - s.formStart()) / 26.0);
                double fade = 1.0;
                if (t >= s.dissolveStart()) {
                    fade = 1.0 - clamp01((t - s.dissolveStart()) / 14.0);
                    if (fade <= 0.02) continue;
                }
                boolean marching = t >= T_MARCH0 && t < T_MARCH1;
                Vec3d pos = posOf(s, t);
                double face = s.ang + Math.PI;                              // nhin vao tam
                double phase = t * 0.55 + s.idx;
                double act = 0.0;
                switch (s.kind) {
                    case SPEAR -> act = pulses(t, T_THRUST, 3, 6);
                    case SHIELD -> act = pulses(t, new int[]{T_THRUST[0] + 2, T_THRUST[1] + 2, T_THRUST[2] + 2}, 3, 6);
                    case ARCHER -> {
                        for (int tv : T_VOLLEY) {
                            if (t >= tv - 10 && t < tv) act = Math.max(act, (t - (tv - 10)) / 10.0);
                        }
                    }
                    default -> { }
                }
                int armor = s.kind == Warrior.Kind.ARCHER ? BRONZE : (s.kind == Warrior.Kind.SHIELD ? 0xE6B93A : 0xCFA02E);
                Warrior.draw(world, pos, face, s.kind, 1.0, form, phase, marching ? 1.0 : 0.0, act, fade, armor, JADE);
                if (marching && t % 8 == 0) {
                    world.spawnParticles(ParticleTypes.CLOUD, pos.x, pos.y + 0.1, pos.z, 1, 0.2, 0.02, 0.2, 0.01);
                }
            }
        }

        // ------------------------------------------------------------ DAI TUONG
        private void general(int t) {
            int g0 = T_GEN_LAUNCH + GEN_FLIGHT;
            if (t < g0 + 10 || t >= T_GIANT + 10 || t % 2 != 0) return;
            double form = clamp01((t - g0 - 10) / 30.0);
            double fade = t < T_UNITE ? 1.0 : Math.max(0.0, 1.0 - (t - T_UNITE) / 14.0);
            if (fade <= 0.02) return;
            // cu chi ra lenh: kich chi ve truoc luc tien vu / thuong xung
            double ang = 0.3 + 0.9 * Math.max(pulses(t, T_VOLLEY, 3, 6), pulses(t, T_THRUST, 3, 6));
            Warrior.draw(world, genFoot, genAz, Warrior.Kind.GENERAL, GENERAL_SCALE, form, t * 0.2, 0.0, ang, fade,
                    0xFFC94A, JADE);
            if (t % 6 == 0 && t < T_UNITE) {
                Fx.ring(world, genFoot.add(0, 0.06, 0), 1.8 + 0.3 * Math.sin(t * 0.2), t * 0.05, 1.0, 0.4, GOLD, 1.1f, 1.0);
            }
        }

        // ------------------------------------------------------------ TIEN VU
        private void fireVolley(int t) {
            ThreadLocalRandom rnd = ThreadLocalRandom.current();
            for (Sol s : sol) {
                if (s.kind != Warrior.Kind.ARCHER) continue;
                Vec3d pos = posOf(s, t);
                Vec3d from = pos.add(Math.cos(s.ang + Math.PI) * 0.8, 1.4, Math.sin(s.ang + Math.PI) * 0.8);
                double a = rnd.nextDouble() * Math.PI * 2, rr = Math.sqrt(rnd.nextDouble()) * 3.0;
                double x = ctr.x + Math.cos(a) * rr, z = ctr.z + Math.sin(a) * rr;
                Vec3d to = new Vec3d(x, groundY(x, z, ctr.y), z);
                arrows.add(new Arrow(from, to, t, 5.0 + rnd.nextDouble() * 3.0));
            }
        }

        private void arrowFlight(int t) {
            Iterator<Arrow> it = arrows.iterator();
            while (it.hasNext()) {
                Arrow a = it.next();
                int age = t - a.launch;
                if (age >= ARROW_FLIGHT) {
                    // trung dich: tia sang nho
                    Vec3d p = a.to;
                    world.spawnParticles(ParticleTypes.CRIT, p.x, p.y + 0.2, p.z, 4, 0.2, 0.15, 0.2, 0.2);
                    Fx.ring(world, p.add(0, 0.06, 0), 0.5, 0, 1.0, 0.3, GOLD, 1.0f, 1.0);
                    it.remove();
                    continue;
                }
                double s = (age + 1) / (double) ARROW_FLIGHT;
                Vec3d pos = a.at(s);
                Vec3d dir = a.at(Math.min(1.0, s + 0.03)).subtract(a.at(Math.max(0.0, s - 0.03)));
                if (dir.lengthSquared() < 1.0E-6) continue;
                dir = dir.normalize();
                Fx.dust(world, pos.x, pos.y, pos.z, WHITE, 1.7f);
                for (int kk = 1; kk <= 5; kk++) {                            // than tien
                    Vec3d q = pos.subtract(dir.multiply(0.22 * kk));
                    Fx.dust(world, q.x, q.y, q.z, kk < 4 ? GOLD : BRONZE, 1.1f);
                }
                for (int kk = 0; kk < 4; kk++) {                             // vet sang
                    Vec3d q = pos.subtract(dir.multiply(1.3 + 0.35 * kk));
                    Fx.dust(world, q.x, q.y, q.z, JADE, Math.max(0.5f, 1.0f - kk * 0.15f));
                }
            }
        }

        // ------------------------------------------------------------ BINH HON QUY NHAT: dong anh sang vao dai tuong
        private void streams(int t) {
            if (t < T_UNITE || t > T_UNITE + 52) return;
            Vec3d chest = giantChest();
            for (Sol s : sol) {
                int a = t - s.dissolveStart();
                if (a < 0 || a > 34) continue;
                Vec3d from = posOf(s, T_MARCH1).add(0, 1.0, 0);
                Vec3d mid = from.add(chest).multiply(0.5).add(0, 6.0 + from.distanceTo(chest) * 0.25, 0);
                for (int j = 0; j < 4; j++) {
                    double sp = (a * 0.05 + j * 0.25 + s.idx * 0.037) % 1.0;
                    Vec3d p1 = bez(from, mid, chest, sp);
                    Fx.dust(world, p1.x, p1.y, p1.z, j % 2 == 0 ? JADE : GOLD, 1.4f);
                    Vec3d p2 = bez(from, mid, chest, Math.max(0.0, sp - 0.03));
                    Fx.dust(world, p2.x, p2.y, p2.z, WHITE, 0.9f);
                }
            }
            // vien cau binh hon o nguc phap tuong
            double p = clamp01((t - T_UNITE) / 36.0);
            Fx.shell(world, chest, 0.3 + 1.6 * p, 10, WHITE, 1.3f);
            Fx.shell(world, chest, 0.2 + 1.2 * p, 8, GOLD, 1.3f);
            Fx.shell(world, chest, 0.4 + 2.0 * p, 5, JADE, 1.0f);
            if (t % 3 == 0) {
                ThreadLocalRandom rnd = ThreadLocalRandom.current();
                double a = rnd.nextDouble() * Math.PI * 2;
                Fx.bolt(world, chest, chest.add(Math.cos(a) * 3.0, rnd.nextDouble() * 2.0 - 1.0, Math.sin(a) * 3.0), 0.3);
            }
        }

        // ------------------------------------------------------------ THIEN BINH PHAP TUONG
        private double giantAngle(int t) {
            if (t < T_RAISE) return 0.3;
            if (t < T_SWING) return 0.3 + (-0.95 - 0.3) * smooth(clamp01((t - T_RAISE) / (double) (T_SWING - T_RAISE - 4)));
            if (t < T_SLAM) return -0.95 + (2.3 + 0.95) * easeIn(clamp01((t - T_SWING) / (double) (T_SLAM - T_SWING)));
            return 2.3;
        }

        private void giant(int t) {
            if (t < T_GIANT || t >= T_GFADE + 26 || t % 2 != 0) return;
            double form = clamp01((t - T_GIANT) / 22.0);
            double fade = t < T_GFADE ? 1.0 : Math.max(0.0, 1.0 - (t - T_GFADE) / 26.0);
            if (fade <= 0.02) return;
            Warrior.draw(world, genFoot, genAz, Warrior.Kind.GENERAL, GIANT_SCALE, form, t * 0.1, 0.0,
                    giantAngle(t), fade, 0xFFCF4A, 0x7CFFD6);
            // phap luan sau dau: 2 vong + 8 nan hoa quay
            if (form > 0.6) {
                double hc = 9.6;
                Vec3d c = genFoot.add(0, hc, 0).add(-Math.cos(genAz) * 1.2, 0, -Math.sin(genAz) * 1.2);
                Vec3d n = new Vec3d(Math.cos(genAz), 0, Math.sin(genAz));
                double rot = t * 0.05;
                Fx.ringN(world, c, n, 2.8, rot, 1.0, 0.45, GOLD, 1.6f, fade);
                Fx.ringN(world, c, n, 2.2, -rot, 1.0, 0.5, JADE, 1.3f, fade);
                Fx.ringN(world, c, n, 3.3, rot * 0.5, 0.92, 0.6, PALE, 1.1f, fade);
                Vec3d[] uv = Fx.basis(n);
                for (int k = 0; k < 8; k++) {
                    double a = rot * 1.5 + k * Math.PI / 4;
                    Vec3d p0 = c.add(uv[0].multiply(Math.cos(a) * 0.5)).add(uv[1].multiply(Math.sin(a) * 0.5));
                    Vec3d p1 = c.add(uv[0].multiply(Math.cos(a) * 2.8)).add(uv[1].multiply(Math.sin(a) * 2.8));
                    Fx.line(world, p0, p1, 1.0, 0.55, k % 2 == 0 ? GOLD : AMBER, 1.2f, fade);
                }
            }
            if (t < T_SLAM) {                                                // linh khi cuon quanh chan
                Fx.ring(world, genFoot.add(0, 0.08, 0), 3.5 + 0.6 * Math.sin(t * 0.3), t * 0.06, 1.0, 0.6, GOLD, 1.4f, fade);
                Fx.ring(world, genFoot.add(0, 0.08, 0), 2.6, -t * 0.05, 1.0, 0.6, JADE, 1.2f, fade);
            }
        }

        // ------------------------------------------------------------ TRAN THE (giay 12.3)
        private void slam(int t) {
            if (t < T_SLAM || t >= T_SLAM + 44) return;
            int a = t - T_SLAM;
            double age = a / 44.0;
            Vec3d c = ctr.add(0, 0.1, 0);
            if (a < 14) {
                double rad = (a + 1) / 14.0 * (R_SLAM + 4);
                Fx.ring(world, c, rad, 0, 1, 0.4, WHITE, 1.9f, 1.0);
                Fx.ring(world, c, rad * 0.85, 0, 1, 0.45, GOLD, 1.5f, 1.0);
                Fx.ring(world, c, rad * 0.7, 0, 1, 0.5, JADE, 1.3f, 1.0);
                Fx.ring(world, c, rad * 0.55, 0, 1, 0.55, CRIMSON, 1.2f, 1.0);
            }
            if (a % 2 == 0 && a < 34) {
                double h = 12.0 * easeOut(clamp01(a / 10.0));
                double life = 1.0 - a / 34.0;
                Fx.helix(world, ctr, h, 1.5, a * 0.5, 4, GOLD, 1.4f, life);
                Fx.helix(world, ctr, h, 0.8, -a * 0.6, 3, JADE, 1.3f, life);
                Fx.line(world, ctr, ctr.add(0, h, 0), 1.0, 0.4, WHITE, 1.8f, life);
                for (int k = 0; k < 12; k++) {
                    double az = k * Math.PI / 6;
                    Vec3d end = ctr.add(Math.cos(az) * 11.0, 0.2, Math.sin(az) * 11.0);
                    Fx.line(world, ctr.add(0, 0.2, 0), end, 1.0, 0.7, k % 2 == 0 ? GOLD : JADE, 1.3f, life);
                }
            }
            // manh dau vang bay toe ra theo cung parabol
            if (a < 26) {
                for (int k = 0; k < 40; k++) {
                    double sp = 0.6 + 0.4 * ((k * 37) % 10) / 10.0;
                    double az = k * Math.PI * 2 / 40 + 0.3 * Math.sin(k * 7.0);
                    double d = 1.2 + a * 0.65 * sp;
                    double y = Math.max(0.1, 0.6 + a * 0.55 * sp - a * a * 0.03);
                    Fx.dust(world, ctr.x + Math.cos(az) * d, ctr.y + y, ctr.z + Math.sin(az) * d,
                            k % 3 == 0 ? JADE : GOLD, 1.5f);
                }
            }
            // mua dau vang roi xuong
            if (a >= 4) {
                ThreadLocalRandom rnd = ThreadLocalRandom.current();
                int n = (int) Math.round(8 * (1.0 - age));
                for (int k = 0; k < n; k++) {
                    double ang = rnd.nextDouble() * Math.PI * 2, rad = Math.sqrt(rnd.nextDouble()) * R_SLAM;
                    world.spawnParticles(ParticleTypes.TOTEM_OF_UNDYING, ctr.x + Math.cos(ang) * rad,
                            ctr.y + 7 + rnd.nextDouble() * 5, ctr.z + Math.sin(ang) * rad, 0, 0.0, -1.0, 0.0, 0.3);
                }
            }
        }

        // ------------------------------------------------------------ AM THANH, SAT THUONG, SU KIEN
        private void events(int t) {
            // ---- giong doc ----
            if (t == V_L1) Snd.play(world, g, ModSounds.VOICE_TDTB_L1, 3.0f, 1.0f);
            if (t == V_L2) Snd.play(world, g, ModSounds.VOICE_TDTB_L2, 3.0f, 1.0f);
            if (t == V_L3) Snd.play(world, g, ModSounds.VOICE_TDTB_L3, 3.0f, 1.0f);
            if (t == V_L4) Snd.play(world, g, ModSounds.VOICE_TDTB_L4, 3.0f, 1.0f);

            // ---- Ngung Dau ----
            if (t == 0) {
                Snd.play(world, hand, "block.amethyst_block.resonate", 2.0f, 0.7f);
                Snd.play(world, g, "block.beacon.activate", 1.5f, 0.9f);
                Snd.play(world, g, "entity.evoker.prepare_summon", 1.5f, 0.9f);
            }
            if (t < T_LAUNCH0 && t % 6 == 3) {
                Snd.play(world, hand, "block.amethyst_block.chime", 1.5f, 0.8f + t * 0.03f);
                Snd.play(world, hand, "entity.experience_orb.pickup", 0.8f, 1.2f + t * 0.02f);
            }

            // ---- Tat Dau ----
            if (t == T_LAUNCH0) {
                Snd.play(world, hand, "entity.player.attack.sweep", 2.0f, 0.7f);
                Snd.play(world, hand, "block.amethyst_block.break", 2.0f, 1.2f);
                Snd.play(world, g, "item.trident.return", 1.5f, 1.4f);
            }
            for (Sol s : sol) {
                if (t == s.launch && s.idx % 2 == 0) {
                    Snd.play(world, hand, "entity.experience_orb.pickup", 0.9f, 1.3f + (s.idx % 5) * 0.12f);
                }
                if (t == s.land) {
                    Vec3d p = landSpot(s);
                    Snd.play(world, p, "block.amethyst_block.chime", 1.3f, 0.9f + (s.idx % 8) * 0.06f);
                    Snd.play(world, p, "block.grass.place", 1.5f, 0.7f);
                }
                if (t == s.formStart()) {
                    Vec3d p = landSpot(s);
                    Snd.play(world, p, s.idx % 2 == 0 ? "item.armor.equip_chain" : "item.armor.equip_iron", 1.6f,
                            0.7f + (s.idx % 4) * 0.08f);
                }
            }
            if (t == T_GEN_LAUNCH) {
                Snd.play(world, hand, "entity.player.attack.sweep", 2.0f, 0.5f);
                Snd.play(world, hand, "block.beacon.power_select", 2.0f, 0.8f);
            }
            if (t == T_GEN_LAUNCH + GEN_FLIGHT) {
                Snd.play(world, genFoot, "block.bell.use", 3.0f, 0.5f);
                Snd.play(world, genFoot, "entity.warden.sonic_charge", 2.5f, 0.8f);
                Snd.play(world, genFoot, "entity.ender_dragon.growl", 1.5f, 0.6f);
                world.spawnParticles(ParticleTypes.TOTEM_OF_UNDYING, genFoot.x, genFoot.y + 0.4, genFoot.z, 40, 1.2, 0.4, 1.2, 0.3);
                world.spawnParticles(ParticleTypes.END_ROD, genFoot.x, genFoot.y + 0.6, genFoot.z, 20, 0.8, 0.6, 0.8, 0.15);
            }
            if (t == T_GEN_LAUNCH + GEN_FLIGHT + 40) {
                Snd.play(world, genFoot, "item.armor.equip_netherite", 2.5f, 0.6f);
                Snd.play(world, genFoot, "block.anvil.land", 1.5f, 0.6f);
            }

            // ---- Hanh Quan: kem lenh, trong tran ----
            if (t == T_HORN) {
                Snd.play(world, ctr, "event.raid.horn", 4.0f, 1.0f);
                Snd.play(world, ctr, "block.bell.resonate", 2.5f, 0.5f);
                Snd.play(world, ctr, "entity.evoker.cast_spell", 2.0f, 0.7f);
            }
            if (t >= T_HORN + 4 && t < T_MARCH1 && t % 8 == 4) {
                boolean strong = ((t - T_HORN) / 8) % 2 == 0;
                Snd.play(world, ctr, "block.note_block.basedrum", 3.5f, strong ? 0.55f : 0.65f);
                Snd.play(world, ctr, "block.note_block.bass", 2.0f, 0.5f);
            }
            if (t >= T_HORN + 8 && t < T_MARCH1 && t % 8 == 0) {
                Snd.play(world, ctr, "block.note_block.snare", 1.5f, 0.8f);
            }
            if (t == T_MARCH0) {
                Snd.play(world, ctr, "block.beacon.power_select", 2.5f, 0.6f);
                Snd.play(world, ctr, "entity.warden.sonic_charge", 2.0f, 1.0f);
                Combat.slowArea(world, casterId, ctr, R_OUT + 1.0, SLOW_TICKS, 1);     // Van Khon: lam cham II
            }
            if (t >= T_MARCH0 && t < T_MARCH1 && t % 6 == 0) {
                Snd.play(world, ctr, "entity.iron_golem.step", 2.0f, 0.6f);
                Snd.play(world, ctr, "item.armor.equip_chain", 1.6f, 0.7f);
            }

            // ---- Tien Vu ----
            for (int v = 0; v < T_VOLLEY.length; v++) {
                int tv = T_VOLLEY[v];
                if (t == tv) {
                    fireVolley(t);
                    Snd.play(world, ctr, "item.crossbow.shoot", 3.0f, 0.8f);
                    Snd.play(world, ctr, "entity.arrow.shoot", 3.0f, 0.7f);
                    Snd.play(world, ctr, "entity.player.attack.sweep", 2.0f, 1.2f);
                }
                if (t == tv + ARROW_FLIGHT) {
                    Snd.play(world, ctr, "entity.arrow.hit", 3.0f, 0.8f);
                    Snd.play(world, ctr, "block.amethyst_block.hit", 2.0f, 0.7f);
                    Snd.play(world, ctr, "block.bell.use", 2.0f, 0.6f + v * 0.1f);
                    Combat.damageArea(world, casterId, ctr, R_VOLLEY, DMG_VOLLEY, DMG_VOLLEY, false);
                    world.spawnParticles(ParticleTypes.CRIT, ctr.x, ctr.y + 0.5, ctr.z, 30, 2.5, 0.4, 2.5, 0.3);
                }
            }

            // ---- Xung Tran ----
            for (int i = 0; i < T_THRUST.length; i++) {
                if (t == T_THRUST[i]) {
                    Snd.play(world, ctr, "entity.player.attack.strong", 3.0f, 0.7f);
                    Snd.play(world, ctr, "item.trident.hit", 2.5f, 0.8f);
                    Snd.play(world, ctr, "entity.iron_golem.attack", 2.0f, 0.7f);
                    Snd.play(world, ctr, "block.bell.use", 2.5f, 0.45f + i * 0.1f);
                    Combat.damageArea(world, casterId, ctr, R_THRUST, DMG_THRUST, DMG_THRUST, false);
                    Fx.ring(world, ctr.add(0, 0.1, 0), 3.0, 0, 1, 0.4, WHITE, 1.6f, 1.0);
                    world.spawnParticles(ParticleTypes.CRIT, ctr.x, ctr.y + 0.8, ctr.z, 40, 2.0, 0.6, 2.0, 0.4);
                    world.spawnParticles(ParticleTypes.SWEEP_ATTACK, ctr.x, ctr.y + 0.8, ctr.z, 3, 1.5, 0.3, 1.5, 0.0);
                }
            }

            // ---- Binh Hon Quy Nhat ----
            if (t == T_UNITE) {
                Snd.play(world, ctr, "entity.warden.sonic_charge", 3.0f, 0.7f);
                Snd.play(world, ctr, "entity.ender_dragon.growl", 2.0f, 0.5f);
                Snd.play(world, ctr, "block.respawn_anchor.charge", 2.5f, 0.6f);
            }
            if (t > T_UNITE && t < T_SLAM && t % 8 == 0) {
                Snd.play(world, genFoot, "block.beacon.ambient", 2.5f, 0.5f + (t - T_UNITE) * 0.01f);
            }
            if (t == T_GIANT) {
                Snd.play(world, genFoot, "entity.evoker.prepare_summon", 3.0f, 0.5f);
                Snd.play(world, genFoot, "block.end_portal_frame.fill", 3.0f, 0.5f);
                Snd.play(world, genFoot, "block.beacon.activate", 3.0f, 0.6f);
            }
            if (t == T_RAISE) {
                Snd.play(world, genFoot, "item.trident.return", 3.0f, 0.5f);
                Snd.play(world, genFoot, "entity.ender_dragon.flap", 2.0f, 0.6f);
            }
            if (t == T_SWING) {
                Snd.play(world, genFoot, "item.trident.riptide_3", 3.0f, 0.6f);
                Snd.play(world, genFoot, "entity.player.attack.sweep", 3.0f, 0.5f);
                Snd.play(world, genFoot, "entity.warden.sonic_charge", 3.0f, 1.1f);
            }

            // ---- Tran The ----
            if (t == T_SLAM) {
                Snd.play(world, ctr, "entity.generic.explode", 4.0f, 0.5f);
                Snd.play(world, ctr, "entity.dragon_fireball.explode", 3.0f, 0.6f);
                Snd.play(world, ctr, "item.mace.smash_ground_heavy", 3.0f, 0.6f);
                Snd.play(world, ctr, "entity.lightning_bolt.thunder", 3.0f, 0.8f);
                Snd.play(world, ctr, "block.bell.resonate", 3.0f, 0.4f);
                Snd.play(world, ctr, "entity.warden.sonic_boom", 3.0f, 0.7f);
                Snd.play(world, ctr, "block.anvil.land", 2.0f, 0.5f);
                world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, ctr.x, ctr.y + 0.5, ctr.z, 1, 0, 0, 0, 0);
                world.spawnParticles(ParticleTypes.TOTEM_OF_UNDYING, ctr.x, ctr.y + 0.8, ctr.z, 160, 4.0, 1.0, 4.0, 0.45);
                world.spawnParticles(ParticleTypes.END_ROD, ctr.x, ctr.y + 1.0, ctr.z, 50, 1.0, 3.0, 1.0, 0.25);
                world.spawnParticles(ParticleTypes.CRIT, ctr.x, ctr.y + 0.6, ctr.z, 80, 3.5, 0.6, 3.5, 0.5);
                Combat.damageArea(world, casterId, ctr, R_SLAM, DMG_SLAM_MAX, DMG_SLAM_MIN, true);
            }
            if (t == T_GFADE) {
                Snd.play(world, genFoot, "block.beacon.deactivate", 2.5f, 0.6f);
                Snd.play(world, genFoot, "block.amethyst_block.resonate", 2.5f, 0.5f);
            }
        }
    }
}
