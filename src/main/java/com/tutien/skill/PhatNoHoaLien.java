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

import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 佛怒火莲 - Phat No Hoa Lien (Phật Nộ Hỏa Liên). Than thong hoa he.
 * Giai doan: Ngung Hoa (tu ra qua cau lua) -> Phi Hoa (bay toi diem nham) -> Lien Khai (hoa sen lua no 3 tang canh)
 * -> Phat No (canh khep lai nen chat) -> Hoa Lien Bao (no tung, canh vo bay ra, mua tan lua).
 * Nham vao diem dang nhin (toi da 30 block).
 */
public final class PhatNoHoaLien implements Skill {
    // ---- Thong so (sua o day de can bang) ----
    public static final double RANGE = 30.0;
    public static final double R_HIT = 7.0, R_BLAST = 9.5;
    public static final float DMG_PULSE = 3.0f;          // 4 dot khi hoa nua
    public static final float DMG_BLAST_MAX = 28.0f;     // tam
    public static final float DMG_BLAST_MIN = 10.0f;     // mep
    public static final int BURN_PULSE = 3, BURN_BLAST = 6;   // giay thieu dot

    // ---- Moc thoi gian (tick, 20 tick = 1 giay) ----
    static final int T_LAUNCH = 44, T_LAND = 72, T_CLOSE = 152, T_BLAST = 176;
    static final int FADE_START = 190, END = 240;
    static final int[] T_PULSE = {100, 116, 132, 148};
    /** Moc phat giong (tick). Chinh lai neu thay file giong moi dai/ngan khac. */
    static final int V_L1 = 0, V_L2 = 46, V_L3 = 100, V_L4 = 180;

    // ---- Mau ----
    static final int CRIMSON = 0xE0301E, RED = 0xFF3B1F, ORANGE = 0xFF7A1A, AMBER = 0xFFB347;
    static final int GOLD = 0xFFD54A, PALE = 0xFFF1B0, WHITE = 0xFFFFFF;

    @Override public String id() { return "phat_no_hoa_lien"; }
    @Override public String displayName() { return "Phật Nộ Hỏa Liên"; }
    @Override public String hanName() { return "佛怒火莲"; }
    @Override public int cooldownTicks() { return 600; }

    @Override
    public boolean cast(ServerWorld world, ServerPlayerEntity caster) {
        Timelines.add(new Cast(world, caster));
        return true;
    }

    private static double clamp01(double v) { return MathHelper.clamp(v, 0.0, 1.0); }
    private static double easeOut(double p) { return 1 - Math.pow(1 - p, 3); }

    private static final class Cast extends Timeline {
        final UUID casterId;
        final Vec3d g;       // chan nguoi tung
        final Vec3d core;    // vi tri qua cau lua truoc mat
        final Vec3d tg;      // diem nham (sat mat dat)
        final double height; // do cao cung bay

        Cast(ServerWorld w, ServerPlayerEntity p) {
            super(w);
            casterId = p.getUuid();
            g = new Vec3d(p.getX(), p.getY() + 0.12, p.getZ());
            Vec3d look = p.getRotationVec(1.0f);
            core = p.getEyePos().add(look.multiply(1.6)).add(0, -0.3, 0);
            HitResult hr = p.raycast(RANGE, 1.0f, false);
            tg = ground(hr.getPos());
            height = 3.0 + core.distanceTo(tg) * 0.3;
            p.sendMessage(Text.literal("佛怒火莲 · Phật Nộ Hỏa Liên").formatted(Formatting.RED, Formatting.BOLD), true);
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
            events(t);
            gather(t);
            flight(t);
            floorFx(t);
            waves(t);
            lotus(t);
            embers(t);
            closing(t);
            blast(t);
            rain(t, fade);
            return false;
        }

        // ------------------------------------------------------------ NGUNG HOA (0 - 2.2s)
        private void gather(int t) {
            if (t >= T_LAUNCH) return;
            double p = clamp01(t / (double) T_LAUNCH);
            double r = 0.25 + 0.75 * easeOut(p);
            Fx.shell(world, core, r, 10, ORANGE, 1.3f);
            Fx.shell(world, core, r * 0.65, 6, GOLD, 1.1f);
            Fx.dust(world, core.x, core.y, core.z, WHITE, 1.8f);
            world.spawnParticles(ParticleTypes.FLAME, core.x, core.y, core.z, 2, r * 0.3, r * 0.3, r * 0.3, 0.02);
            if (t % 2 == 0) {
                for (int k = 0; k < 3; k++) {
                    double a = t * 0.14 + k * Math.PI * 2 / 3;
                    Vec3d n = new Vec3d(Math.cos(a), 0.45 * (k - 1), Math.sin(a));
                    double spin = t * 0.2 * (k % 2 == 0 ? 1 : -1);
                    Fx.ringN(world, core, n, r + 0.55 + 0.25 * k, spin, 1.0, 0.3, k == 1 ? GOLD : ORANGE, 0.9f, 1.0);
                }
            }
            // nang luong hoi tu vao qua cau
            double outer = 4.5 * (1 - p) + 0.7;
            Fx.shell(world, core, outer, 8, RED, 0.9f);
            Fx.shell(world, core, outer * 0.8, 5, AMBER, 0.8f);
        }

        // ------------------------------------------------------------ PHI HOA (2.2 - 3.6s)
        private Vec3d bez(double e) {
            Vec3d end = tg.add(0, 0.5, 0);
            Vec3d ctrl = core.add(end).multiply(0.5).add(0, height * 2, 0);
            return core.multiply((1 - e) * (1 - e)).add(ctrl.multiply(2 * (1 - e) * e)).add(end.multiply(e * e));
        }

        private void flight(int t) {
            if (t < T_LAUNCH || t >= T_LAND) return;
            double p = (t - T_LAUNCH) / (double) (T_LAND - T_LAUNCH);
            double e = p * p * 0.5 + p * 0.5;
            Vec3d pos = bez(e);
            Fx.shell(world, pos, 0.8, 12, ORANGE, 1.3f);
            Fx.shell(world, pos, 0.5, 6, GOLD, 1.1f);
            Fx.dust(world, pos.x, pos.y, pos.z, WHITE, 1.8f);
            world.spawnParticles(ParticleTypes.FLAME, pos.x, pos.y, pos.z, 4, 0.3, 0.3, 0.3, 0.03);
            for (int k = 1; k <= 10; k++) {
                Vec3d tp = bez(Math.max(0.0, e - k * 0.025));
                int col = k < 4 ? AMBER : (k < 7 ? RED : CRIMSON);
                Fx.dust(world, tp.x, tp.y, tp.z, col, Math.max(0.5f, 1.5f - k * 0.1f));
                if (k % 3 == 0) {
                    world.spawnParticles(ParticleTypes.SMALL_FLAME, tp.x, tp.y, tp.z, 1, 0.1, 0.1, 0.1, 0.01);
                }
            }
        }

        // ------------------------------------------------------------ TRAN PHAP MAT DAT
        private void floorFx(int t) {
            if (t % 2 != 0) return;
            double rot = t * 0.012;
            // vong tu hoa duoi chan nguoi tung
            if (t >= 6 && t < T_LAND) {
                double sw = clamp01((t - 6) / 24.0);
                double f = t < T_LAUNCH ? 1.0 : Math.max(0.0, 1.0 - (t - T_LAUNCH) / 28.0);
                if (f > 0) {
                    Fx.ring(world, g, 3.2, rot, sw, 0.5, ORANGE, 1.3f, f);
                    Fx.ring(world, g, 2.7, -rot, sw, 0.55, GOLD, 1.0f, f);
                    Fx.star(world, g, 3.0, 6, 2, rot * 2, sw, 0.6, AMBER, 1.0f, f);
                }
            }
            // tran lien hoa duoi diem nham
            if (t >= T_LAND && t < T_BLAST) {
                double bp = clamp01((t - T_LAND) / 30.0);
                double shrink = t < T_CLOSE ? 1.0 : 1.0 - 0.85 * clamp01((t - T_CLOSE) / (double) (T_BLAST - T_CLOSE));
                double r = 8.0 * shrink;
                Fx.ring(world, tg, r, rot, bp, 0.5, GOLD, 1.4f, 1.0);
                Fx.ring(world, tg, r - 0.6, -rot, bp, 0.55, RED, 1.1f, 1.0);
                Fx.star(world, tg, r * 0.75, 8, 3, rot * 2, bp, 0.7, ORANGE, 1.0f, 1.0);
                Fx.ticks(world, tg, r - 1.3, r - 0.75, 36, -rot, 0.4, AMBER, 0.9f, bp);
            }
        }

        // ------------------------------------------------------------ SONG XUNG
        private void waves(int t) {
            if (t >= T_LAND && t < T_LAND + 10) {
                double rad = (t - T_LAND + 1) / 10.0 * (R_HIT + 2);
                Fx.ring(world, tg, rad, 0, 1, 0.5, AMBER, 1.5f, 1.0);
                Fx.ring(world, tg, rad * 0.8, 0, 1, 0.5, WHITE, 1.2f, 1.0);
            }
            for (int ps : T_PULSE) {
                if (t >= ps && t < ps + 8) {
                    double rad = (t - ps + 1) / 8.0 * R_HIT;
                    Fx.ring(world, tg, rad, 0, 1, 0.5, ORANGE, 1.4f, 1.0);
                    Fx.ring(world, tg, rad * 0.85, 0, 1, 0.55, RED, 1.1f, 1.0);
                }
            }
        }

        // ------------------------------------------------------------ LIEN KHAI (3.6s - 7.6s)
        /** 0 = canh khep, 1 = nho het co. Nho dan 3.6 - 5.6s; khep lai 7.6 - 8.8s. */
        private double openness(int t) {
            if (t < T_CLOSE) return easeOut(clamp01((t - T_LAND) / 40.0));
            return 1.0 - 0.92 * clamp01((t - T_CLOSE) / (double) (T_BLAST - T_CLOSE));
        }

        private void lotus(int t) {
            if (t < T_LAND || t >= T_BLAST || t % 3 != 0) return;
            double open = openness(t);
            double grow = 0.3 + 0.7 * easeOut(clamp01((t - T_LAND) / 36.0));
            double spin = t * 0.018;
            // 3 tang canh: ngoai do tham, giua cam, trong vang
            petalLayer(14, 1.3, 5.2 * grow, 1.15, 0.12 + open * 1.40, -0.30 - 0.55 * open,
                    spin, CRIMSON, ORANGE, 1.2f, 0.5);
            petalLayer(10, 0.8, 4.0 * grow, 0.95, 0.10 + open * 1.05, -0.25 - 0.40 * open,
                    -spin * 1.3 + 0.3, ORANGE, AMBER, 1.1f, 0.45);
            petalLayer(8, 0.4, 2.8 * grow, 0.70, 0.08 + open * 0.70, -0.20 - 0.25 * open,
                    spin * 1.6 + 0.2, GOLD, PALE, 1.0f, 0.4);
            // nhuy sen: hai cot xoan oc lua
            double colH = (1.2 + 3.0 * open) * grow;
            Fx.helix(world, tg, colH, 0.45, t * 0.35, 3, GOLD, 1.1f, 1.0);
            Fx.helix(world, tg, colH * 0.8, 0.8, -t * 0.28, 2, AMBER, 1.0f, 1.0);
            world.spawnParticles(ParticleTypes.FLAME, tg.x, tg.y + colH * 0.5, tg.z, 3, 0.4, colH * 0.3, 0.4, 0.01);
        }

        private void petalLayer(int count, double baseR, double len, double width, double open, double curl,
                                double rot, int rgb, int rib, float scale, double step) {
            for (int i = 0; i < count; i++) {
                double az = rot + i * Math.PI * 2 / count;
                Vec3d base = new Vec3d(tg.x + Math.cos(az) * baseR, tg.y + 0.05, tg.z + Math.sin(az) * baseR);
                Fx.petal(world, base, az, len, width, open, curl, step, rgb, rib, scale, 1.0);
            }
        }

        /** Tan lua bay len tu cac canh sen. */
        private void embers(int t) {
            if (t < T_LAND || t >= T_BLAST) return;
            ThreadLocalRandom rnd = ThreadLocalRandom.current();
            for (int k = 0; k < 3; k++) {
                double a = rnd.nextDouble() * Math.PI * 2, rad = Math.sqrt(rnd.nextDouble()) * 6.0;
                world.spawnParticles(ParticleTypes.SMALL_FLAME, tg.x + Math.cos(a) * rad, tg.y + 0.2,
                        tg.z + Math.sin(a) * rad, 0, 0.0, 1.0, 0.0, 0.12);
            }
        }

        // ------------------------------------------------------------ PHAT NO (7.6s - 8.8s)
        private void closing(int t) {
            if (t < T_CLOSE || t >= T_BLAST) return;
            double p = clamp01((t - T_CLOSE) / (double) (T_BLAST - T_CLOSE));
            Vec3d bud = tg.add(0, 3.2, 0);
            if (t % 2 == 0) {
                ThreadLocalRandom rnd = ThreadLocalRandom.current();
                for (int k = 0; k < 4; k++) {
                    double a = rnd.nextDouble() * Math.PI * 2, rr = 7.0 + rnd.nextDouble();
                    Vec3d from = new Vec3d(tg.x + Math.cos(a) * rr, tg.y + 0.2, tg.z + Math.sin(a) * rr);
                    Fx.line(world, from, bud, 1.0, 0.7, k % 2 == 0 ? GOLD : ORANGE, 0.9f, 0.6);
                }
            }
            Fx.shell(world, bud, 0.3 + 1.5 * p, 12, WHITE, 1.2f);
            Fx.shell(world, bud, 0.2 + 1.1 * p, 10, GOLD, 1.3f);
        }

        // ------------------------------------------------------------ HOA LIEN BAO (8.8s)
        private void blast(int t) {
            if (t < T_BLAST || t >= T_BLAST + 30) return;
            int a = t - T_BLAST;
            double age = a / 30.0;
            if (a < 14) {
                double rad = (a + 1) / 14.0 * (R_BLAST + 4);
                Fx.ring(world, tg, rad, 0, 1, 0.4, WHITE, 1.9f, 1.0);
                Fx.ring(world, tg, rad * 0.85, 0, 1, 0.45, ORANGE, 1.5f, 1.0);
                Fx.ring(world, tg, rad * 0.7, 0, 1, 0.5, CRIMSON, 1.3f, 1.0);
            }
            if (a % 2 != 0) return;
            // cot lua xoan oc + tru sang
            double h = 14.0 * easeOut(clamp01(a / 10.0));
            Fx.helix(world, tg, h, 1.6, a * 0.5, 4, ORANGE, 1.4f, 1.0 - age);
            Fx.helix(world, tg, h, 0.8, -a * 0.6, 3, GOLD, 1.3f, 1.0 - age);
            Fx.line(world, tg, tg.add(0, h, 0), 1.0, 0.4, WHITE, 1.8f, 1.0 - age);
            // 12 tia lua toa ra
            for (int k = 0; k < 12; k++) {
                double az = k * Math.PI / 6;
                Vec3d end = tg.add(Math.cos(az) * 11.0, 0.2, Math.sin(az) * 11.0);
                Fx.line(world, tg.add(0, 0.2, 0), end, 1.0, 0.7, k % 2 == 0 ? ORANGE : AMBER, 1.3f, 1.0 - age);
            }
            // canh sen vo bay ra theo cung parabol
            if (a < 14) {
                for (int k = 0; k < 14; k++) {
                    double az = k * Math.PI * 2 / 14 + 0.2;
                    double d = 1.5 + a * 0.7;
                    double y = Math.max(0.1, 0.8 + a * 0.45 - a * a * 0.028);
                    Vec3d base = new Vec3d(tg.x + Math.cos(az) * d, tg.y + y, tg.z + Math.sin(az) * d);
                    Fx.petal(world, base, az, 2.2, 0.6, 1.0, -0.4, 0.5, k % 2 == 0 ? CRIMSON : ORANGE, AMBER,
                            1.1f, 1.0 - a / 14.0);
                }
            }
        }

        /** Mua tan lua roi xuong sau vu no. */
        private void rain(int t, double fade) {
            if (t < T_BLAST + 4) return;
            ThreadLocalRandom rnd = ThreadLocalRandom.current();
            int n = (int) Math.round(8 * fade);
            for (int k = 0; k < n; k++) {
                double a = rnd.nextDouble() * Math.PI * 2, rad = Math.sqrt(rnd.nextDouble()) * R_BLAST;
                world.spawnParticles(ParticleTypes.FLAME, tg.x + Math.cos(a) * rad, tg.y + 8 + rnd.nextDouble() * 6,
                        tg.z + Math.sin(a) * rad, 0, 0.0, -1.0, 0.0, 0.35);
            }
        }

        // ------------------------------------------------------------ SU KIEN, AM THANH, SAT THUONG
        private void events(int t) {
            if (t == V_L1) Snd.play(world, g, ModSounds.VOICE_PNHL_L1, 3.0f, 1.0f);
            if (t == V_L2) Snd.play(world, g, ModSounds.VOICE_PNHL_L2, 3.0f, 1.0f);
            if (t == V_L3) Snd.play(world, g, ModSounds.VOICE_PNHL_L3, 3.0f, 1.0f);
            if (t == V_L4) Snd.play(world, g, ModSounds.VOICE_PNHL_L4, 3.0f, 1.0f);

            if (t == 0) {
                Snd.play(world, core, "item.firecharge.use", 2.0f, 0.6f);
                Snd.play(world, core, "entity.blaze.shoot", 1.5f, 0.5f);
                Snd.play(world, g, "block.respawn_anchor.charge", 2.0f, 0.6f);
            }
            if (t < T_LAUNCH && t % 10 == 5) {
                Snd.play(world, core, "block.fire.ambient", 2.0f, 0.6f + t * 0.01f);
            }
            if (t == T_LAUNCH) {
                Snd.play(world, core, "entity.ghast.shoot", 2.0f, 0.7f);
                Snd.play(world, core, "item.firecharge.use", 2.0f, 0.5f);
            }
            if (t == T_LAND) {
                Snd.play(world, tg, "entity.generic.explode", 2.0f, 1.0f);
                Snd.play(world, tg, "entity.dragon_fireball.explode", 2.0f, 0.9f);
                Snd.play(world, tg, "block.bell.use", 2.5f, 0.5f);
                Snd.play(world, tg, "block.beacon.power_select", 2.0f, 0.6f);
                world.spawnParticles(ParticleTypes.FLAME, tg.x, tg.y + 0.3, tg.z, 80, 1.5, 0.3, 1.5, 0.25);
                world.spawnParticles(ParticleTypes.END_ROD, tg.x, tg.y + 0.5, tg.z, 20, 0.8, 0.5, 0.8, 0.15);
            }
            if (t > T_LAND && t < T_LAND + 40 && t % 8 == 4) {
                int k = (t - T_LAND) / 8;
                Snd.play(world, tg, "block.amethyst_block.chime", 1.5f, 0.8f + k * 0.12f);
                Snd.play(world, tg, "block.fire.ambient", 2.0f, 0.7f + k * 0.05f);
            }
            for (int i = 0; i < T_PULSE.length; i++) {
                if (t == T_PULSE[i]) {
                    Snd.play(world, tg, "entity.ghast.shoot", 1.5f, 0.5f);
                    Snd.play(world, tg, "block.bell.use", 2.5f, 0.4f + i * 0.1f);
                    Snd.play(world, tg, "entity.blaze.shoot", 1.5f, 0.6f);
                    Combat.damageArea(world, casterId, tg, R_HIT, DMG_PULSE, DMG_PULSE, false, BURN_PULSE);
                }
            }
            if (t == T_CLOSE) {
                Snd.play(world, tg, "entity.warden.sonic_charge", 2.5f, 0.6f);
                Snd.play(world, tg, "entity.ender_dragon.growl", 1.5f, 0.5f);
            }
            if (t > T_CLOSE && t < T_BLAST && t % 8 == 0) {
                Snd.play(world, tg, "block.beacon.ambient", 2.5f, 0.5f + (t - T_CLOSE) * 0.02f);
            }
            if (t == T_BLAST) {
                Snd.play(world, tg, "entity.generic.explode", 4.0f, 0.5f);
                Snd.play(world, tg, "entity.dragon_fireball.explode", 3.0f, 0.6f);
                Snd.play(world, tg, "item.mace.smash_ground_heavy", 3.0f, 0.7f);
                Snd.play(world, tg, "entity.lightning_bolt.thunder", 3.0f, 0.9f);
                Snd.play(world, tg, "block.bell.resonate", 3.0f, 0.4f);
                world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, tg.x, tg.y + 0.5, tg.z, 1, 0, 0, 0, 0);
                world.spawnParticles(ParticleTypes.FLAME, tg.x, tg.y + 0.5, tg.z, 150, 4.0, 0.6, 4.0, 0.35);
                world.spawnParticles(ParticleTypes.LAVA, tg.x, tg.y + 0.5, tg.z, 30, 3.0, 0.5, 3.0, 0.0);
                world.spawnParticles(ParticleTypes.END_ROD, tg.x, tg.y + 1.0, tg.z, 40, 1.0, 3.0, 1.0, 0.2);
                Combat.damageArea(world, casterId, tg, R_BLAST, DMG_BLAST_MAX, DMG_BLAST_MIN, true, BURN_BLAST);
            }
            if (t == FADE_START + 10) {
                Snd.play(world, tg, "block.fire.extinguish", 2.0f, 0.7f);
                Snd.play(world, tg, "block.beacon.deactivate", 2.0f, 0.6f);
            }
        }
    }
}
