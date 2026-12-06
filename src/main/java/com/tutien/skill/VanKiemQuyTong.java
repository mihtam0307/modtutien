package com.tutien.skill;

import com.tutien.ModSounds;
import com.tutien.fx.Fx;
import com.tutien.fx.Snd;
import com.tutien.fx.Timeline;
import com.tutien.fx.Timelines;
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
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 万剑归宗 - Van Kiem Quy Tong (Vạn Kiếm Quy Tông). Than thong phi kiem.
 * Nham vao diem dang nhin (toi da 40 block). Giai doan: Trieu Kiem -> Khoa Dinh -> Van Kiem Te Phat -> Thien Kiem Tran The.
 */
public final class VanKiemQuyTong implements Skill {
    // ---- Thong so ----
    public static final double RANGE = 40.0;
    public static final double R_HIT = 5.5, R_STRIKE = 6.5;
    public static final float DMG_PULSE = 3.5f;        // 6 dot
    public static final float DMG_STRIKE_MAX = 24.0f;  // tam
    public static final float DMG_STRIKE_MIN = 10.0f;  // mep

    static final int N = 48;
    static final int T_AIM = 50, T_LAUNCH = 92, LAUNCH_SPAN = 40, FLIGHT = 12;
    static final int T_GIANT = 120, T_FALL = 140, T_STRIKE = 156, FADE_START = 166, END = 192;
    static final int[] T_PULSE = {104, 112, 120, 128, 136, 144};
    /** Moc phat giong (tick): cau 3 "van kiem" trung luc xuat kiem (4.6s), cau 4 "tran the" trung nhat chem (7.8s). */
    static final int V_L2 = 30, V_L3 = 86, V_L4 = 128;
    static final double[] RING_R = {4.2, 3.2, 2.2};
    static final double[] RING_H = {5.0, 6.4, 7.8};
    static final double GIANT_LEN = 11.0, GIANT_FALL_H = 14.0;

    static final int SILVER = 0xDDEEFF, WHITE = 0xFFFFFF, GOLD = 0xFFD54A, CYAN = 0x6FE7FF, BRONZE = 0xB8860B;

    @Override public String id() { return "van_kiem_quy_tong"; }
    @Override public String displayName() { return "Vạn Kiếm Quy Tông"; }
    @Override public String hanName() { return "万剑归宗"; }
    @Override public int cooldownTicks() { return 500; }

    @Override
    public boolean cast(ServerWorld world, ServerPlayerEntity caster) {
        Timelines.add(new Cast(world, caster));
        return true;
    }

    private static double clamp01(double v) { return MathHelper.clamp(v, 0.0, 1.0); }
    private static double easeOut(double p) { return 1 - Math.pow(1 - p, 3); }

    private static final class Sword {
        final int ring;
        final double phase, ox, oz;
        int appear, launch, t0;
        boolean launched, done;
        Vec3d from, ctrl, to;
        Sword(int ring, double phase, double ox, double oz) {
            this.ring = ring; this.phase = phase; this.ox = ox; this.oz = oz;
        }
    }

    private static final class Cast extends Timeline {
        final UUID casterId;
        final Vec3d g, tg;
        final List<Sword> swords = new ArrayList<>();
        double spin = 0;
        int launchedCount = 0, arrived = 0;

        Cast(ServerWorld w, ServerPlayerEntity p) {
            super(w);
            casterId = p.getUuid();
            g = new Vec3d(p.getX(), p.getY() + 0.12, p.getZ());
            HitResult hr = p.raycast(RANGE, 1.0f, false);
            tg = ground(hr.getPos());

            ThreadLocalRandom rnd = ThreadLocalRandom.current();
            for (int k = 0; k < 3; k++) {
                for (int j = 0; j < 16; j++) {
                    double ang = rnd.nextDouble() * Math.PI * 2, rad = Math.sqrt(rnd.nextDouble()) * 2.6;
                    swords.add(new Sword(k, j * Math.PI * 2 / 16 + k * 0.2, Math.cos(ang) * rad, Math.sin(ang) * rad));
                }
            }
            List<Integer> order = new ArrayList<>();
            for (int i = 0; i < N; i++) order.add(i);
            Collections.shuffle(order, rnd);
            for (int i = 0; i < N; i++) {
                Sword s = swords.get(i);
                s.appear = (int) (i * 0.8);
                s.launch = T_LAUNCH + (int) (order.get(i) * (double) LAUNCH_SPAN / N);
            }
            p.sendMessage(Text.literal("万剑归宗 · Vạn Kiếm Quy Tông").formatted(Formatting.AQUA, Formatting.BOLD), true);
        }

        private Vec3d ground(Vec3d p) {
            BlockPos.Mutable m = new BlockPos.Mutable(p.x, p.y, p.z);
            for (int i = 0; i < 48 && m.getY() > world.getBottomY(); i++) {
                if (!world.getBlockState(m).isAir()) return new Vec3d(p.x, m.getY() + 1.12, p.z);
                m.move(0, -1, 0);
            }
            return new Vec3d(p.x, p.y + 0.12, p.z);
        }

        @Override
        public boolean tick() {
            int t = this.t++;
            if (t >= END) return true;
            double fade = t < FADE_START ? 1.0 : Math.max(0.0, 1.0 - (t - FADE_START) / (double) (END - FADE_START));
            boolean emit = (t % 2 == 0);
            if (t < T_LAUNCH + LAUNCH_SPAN) spin += 0.03 + 0.07 * clamp01((t - 40) / 40.0);
            events(t);
            circles(t, emit, fade);
            swords(t, emit);
            giant(t, fade);
            strikeFx(t);
            return false;
        }

        // ------------------------------------------------------------ TRAN PHAP MAT DAT
        private void circles(int t, boolean emit, double fade) {
            if (!emit) return;
            double rot = t * 0.015;
            if (t >= 20) {
                double sw = clamp01((t - 20) / 30.0);
                Fx.ring(world, g, 5.0, rot, sw, 0.5, GOLD, 1.3f, fade);
                Fx.ring(world, g, 4.4, -rot, sw, 0.55, SILVER, 1.0f, fade);
                Fx.star(world, g, 4.2, 8, 3, rot, sw, 0.55, GOLD, 1.0f, fade);
            }
            if (t >= T_AIM) {
                double sw = clamp01((t - T_AIM) / 30.0);
                Fx.ring(world, tg, 6.0, -rot * 2, sw, 0.5, CYAN, 1.4f, fade);
                Fx.ring(world, tg, 5.3, rot * 2, sw, 0.55, WHITE, 1.0f, fade);
                Fx.star(world, tg, 5.0, 8, 3, rot * 3, sw, 0.55, CYAN, 1.1f, fade);
                Fx.ticks(world, tg, 1.0, 2.2, 8, rot * 3, 0.3, WHITE, 1.0f, fade * sw);
                Fx.line(world, g.add(0, 1.0, 0), tg.add(0, 0.5, 0), clamp01((t - T_AIM - 10) / 20.0),
                        0.7, CYAN, 0.8f, fade);
            }
        }

        // ------------------------------------------------------------ PHI KIEM
        private Vec3d orbitPos(Sword s) {
            double a = s.phase + (s.ring % 2 == 0 ? spin : -spin);
            return new Vec3d(g.x + Math.cos(a) * RING_R[s.ring], g.y + RING_H[s.ring], g.z + Math.sin(a) * RING_R[s.ring]);
        }

        private void swords(int t, boolean emit) {
            ThreadLocalRandom rnd = ThreadLocalRandom.current();
            for (Sword s : swords) {
                if (t < s.appear || s.done) continue;
                if (!s.launched) {
                    Vec3d pos = orbitPos(s);
                    if (t == s.appear) {
                        world.spawnParticles(ParticleTypes.END_ROD, pos.x, pos.y, pos.z, 5, 0.2, 0.2, 0.2, 0.04);
                    }
                    Vec3d out = new Vec3d(pos.x - g.x, 0, pos.z - g.z);
                    out = (out.lengthSquared() < 1.0E-6 ? new Vec3d(1, 0, 0) : out.normalize()).multiply(0.35).add(0, 1, 0).normalize();
                    Vec3d aim = tg.subtract(pos).normalize();
                    double bl = easeOut(clamp01((t - T_AIM) / 30.0));
                    Vec3d dir = out.multiply(1 - bl).add(aim.multiply(bl)).normalize();
                    if (emit) Fx.sword(world, pos, dir, 1.8, SILVER, GOLD, 1.0f);
                    if (t >= s.launch) {
                        s.launched = true;
                        s.t0 = t;
                        s.from = pos;
                        s.to = tg.add(s.ox, 0, s.oz);
                        s.ctrl = pos.add(s.to).multiply(0.5).add(0, 7, 0);
                        if (launchedCount++ % 3 == 0) {
                            Snd.play(world, pos, "item.trident.throw", 1.2f, 0.8f + (float) rnd.nextDouble() * 0.5f);
                        }
                    }
                } else {
                    double p = (t - s.t0) / (double) FLIGHT;
                    if (p >= 1.0) {
                        s.done = true;
                        world.spawnParticles(ParticleTypes.CRIT, s.to.x, s.to.y + 0.1, s.to.z, 8, 0.4, 0.2, 0.4, 0.3);
                        world.spawnParticles(ParticleTypes.END_ROD, s.to.x, s.to.y + 0.3, s.to.z, 3, 0.2, 0.3, 0.2, 0.05);
                        Fx.dust(world, s.to.x, s.to.y + 0.1, s.to.z, WHITE, 1.8f);
                        if (arrived++ % 4 == 0) {
                            Snd.play(world, s.to, "item.trident.hit", 1.2f, 0.9f + (float) rnd.nextDouble() * 0.4f);
                        }
                        continue;
                    }
                    double e = p * p * 0.7 + p * 0.3;
                    Vec3d pos = s.from.multiply((1 - e) * (1 - e)).add(s.ctrl.multiply(2 * (1 - e) * e)).add(s.to.multiply(e * e));
                    Vec3d vel = s.ctrl.subtract(s.from).multiply(2 * (1 - e)).add(s.to.subtract(s.ctrl).multiply(2 * e));
                    Vec3d dir = vel.lengthSquared() < 1.0E-6 ? new Vec3d(0, -1, 0) : vel.normalize();
                    Fx.sword(world, pos, dir, 1.8, SILVER, GOLD, 1.0f);
                    for (int k = 1; k <= 4; k++) {
                        Vec3d tp = pos.subtract(dir.multiply(k * 0.7));
                        Fx.dust(world, tp.x, tp.y, tp.z, CYAN, 1.2f - k * 0.2f);
                    }
                }
            }
        }

        // ------------------------------------------------------------ THIEN KIEM KHONG LO
        private void giant(int t, double fade) {
            if (t < T_GIANT || t >= FADE_START + 14) return;
            double prog = clamp01((t - T_GIANT) / 20.0);
            double fall = t < T_FALL ? 0.0 : clamp01((t - T_FALL) / (double) (T_STRIKE - T_FALL));
            double h = GIANT_FALL_H * (1 - fall * fall * fall);
            Vec3d tip = tg.add(0, h, 0);
            Vec3d top = tip.add(0, GIANT_LEN, 0);
            Fx.line(world, tip, top, prog, 0.3, WHITE, 1.7f, fade);
            Fx.line(world, tip, top.add(0.55, 0, 0), prog, 0.35, SILVER, 1.2f, fade);
            Fx.line(world, tip, top.add(-0.55, 0, 0), prog, 0.35, SILVER, 1.2f, fade);
            Fx.line(world, tip, top.add(0, 0, 0.55), prog, 0.35, SILVER, 1.2f, fade);
            Fx.line(world, tip, top.add(0, 0, -0.55), prog, 0.35, SILVER, 1.2f, fade);
            if (prog >= 1.0) {
                Fx.line(world, top.add(-2.2, 0, 0), top.add(2.2, 0, 0), 1.0, 0.3, GOLD, 1.6f, fade);
                Fx.line(world, top.add(0, 0, -2.2), top.add(0, 0, 2.2), 1.0, 0.3, GOLD, 1.6f, fade);
                Fx.line(world, top, top.add(0, 2.6, 0), 1.0, 0.3, BRONZE, 1.3f, fade);
                Fx.ring(world, top.add(0, 2.8, 0), 0.4, t * 0.2, 1.0, 0.2, GOLD, 1.2f, fade);
                Fx.ring(world, tip.add(0, GIANT_LEN * 0.5, 0), 1.5, -t * 0.15, 1.0, 0.4, CYAN, 1.1f, fade);
            }
            if (t >= T_FALL && t < T_STRIKE) {
                world.spawnParticles(ParticleTypes.END_ROD, tip.x, tip.y, tip.z, 4, 0.3, 0.3, 0.3, 0.08);
            }
        }

        // ------------------------------------------------------------ SONG XUNG & KIEM KHI
        private void strikeFx(int t) {
            if (t < T_STRIKE || t >= T_STRIKE + 22) return;
            double age = (t - T_STRIKE) / 22.0;
            if (t < T_STRIKE + 14) {
                double rad = (t - T_STRIKE + 1) / 14.0 * (R_STRIKE + 4);
                Fx.ring(world, tg, rad, 0, 1, 0.4, WHITE, 1.8f, 1.0);
                Fx.ring(world, tg, rad * 0.8, 0, 1, 0.5, CYAN, 1.4f, 1.0);
            }
            if (t % 2 == 0) {
                for (int k = 0; k < 8; k++) {
                    double a = k * Math.PI / 4 + Math.PI / 8;
                    Vec3d end = tg.add(Math.cos(a) * 9.0, 0, Math.sin(a) * 9.0);
                    Fx.line(world, tg, end, 1.0, 0.5, k % 2 == 0 ? WHITE : CYAN, 1.3f, 1.0 - age);
                }
            }
        }

        // ------------------------------------------------------------ SU KIEN, AM THANH, SAT THUONG
        private void events(int t) {
            if (t == 0) {
                Snd.play(world, g, ModSounds.VOICE_VKQT_L1, 3.0f, 1.0f);
                Snd.play(world, g, "item.trident.return", 2.0f, 0.6f);
                Snd.play(world, g, "block.beacon.activate", 2.0f, 0.8f);
            }
            if (t < 40 && t % 8 == 0) {
                Snd.play(world, g, "block.amethyst_block.chime", 1.5f, 1.2f + t * 0.01f);
            }
            if (t == V_L2) Snd.play(world, g, ModSounds.VOICE_VKQT_L2, 3.0f, 1.0f);
            if (t == V_L3) Snd.play(world, g, ModSounds.VOICE_VKQT_L3, 3.0f, 1.0f);
            if (t == V_L4) Snd.play(world, g, ModSounds.VOICE_VKQT_L4, 3.0f, 1.0f);
            if (t == T_AIM) {
                Snd.play(world, tg, "block.beacon.power_select", 2.0f, 0.8f);
                Snd.play(world, tg, "entity.evoker.prepare_attack", 1.5f, 0.8f);
            }
            if (t == T_LAUNCH) {
                Snd.play(world, g, "entity.evoker.cast_spell", 2.0f, 0.7f);
            }
            for (int ps : T_PULSE) {
                if (t == ps) Combat.damageArea(world, casterId, tg, R_HIT, DMG_PULSE, DMG_PULSE, false);
            }
            if (t == T_GIANT) {
                Snd.play(world, tg, "block.beacon.ambient", 2.5f, 0.5f);
                Snd.play(world, tg, "item.trident.return", 2.0f, 0.5f);
            }
            if (t == T_FALL) {
                Snd.play(world, tg, "item.trident.riptide_3", 2.5f, 0.5f);
            }
            if (t == T_STRIKE) {
                Snd.play(world, tg, "item.mace.smash_ground_heavy", 4.0f, 0.8f);
                Snd.play(world, tg, "entity.generic.explode", 3.0f, 0.6f);
                Snd.play(world, tg, "block.anvil.land", 2.0f, 0.3f);
                Snd.play(world, tg, "entity.lightning_bolt.impact", 2.0f, 1.2f);
                world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, tg.x, tg.y + 0.5, tg.z, 1, 0, 0, 0, 0);
                world.spawnParticles(ParticleTypes.CRIT, tg.x, tg.y + 0.5, tg.z, 80, 4.0, 0.5, 4.0, 0.6);
                Combat.damageArea(world, casterId, tg, R_STRIKE, DMG_STRIKE_MAX, DMG_STRIKE_MIN, true);
            }
            if (t == FADE_START + 6) {
                Snd.play(world, g, "block.beacon.deactivate", 2.0f, 0.7f);
            }
        }
    }
}
