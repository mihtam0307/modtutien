package com.tutien.skill;

import com.tutien.ModSounds;
import com.tutien.fx.Fx;
import com.tutien.fx.Snd;
import com.tutien.fx.Timeline;
import com.tutien.fx.Timelines;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 周天四极阵 - Chu Thien Tu Cuc Tran (Chu Thiên Tứ Cực Trận).
 * Tang 1: Thai Cuc Dai Tran | Tang 2: Bat Quai Linh Van | Tang 3: Tu Tuong Than Quang | Tang 4: Thien Loi Chi Nhan.
 */
public final class ChuThienTuCucTran implements Skill {
    // ---- Thong so (sua o day de can bang) ----
    public static final double R1 = 9.0;          // ban kinh vong lon tang 1
    public static final double R_SMALL = 3.2;     // ban kinh 4 vong nho
    public static final double ORBIT = 10.6;      // khoang cach tam vong nho -> tam vong lon
    public static final double R2 = 6.4, R3 = 4.4, R4 = 2.8;
    public static final double H2 = 3.0, H3 = 6.0, H4 = 9.0;

    public static final float DMG_PULSE = 4.0f;       // 4 dot, tang 3
    public static final float DMG_STRIKE_MAX = 30.0f; // tam
    public static final float DMG_STRIKE_MIN = 12.0f; // mep
    public static final int SLOW_TICKS = 100;         // Lam cham II

    static final int T_SLOW = 90, T_L2 = 100, T_L3 = 130, T_L4 = 160, T_STRIKE = 220;
    static final int[] T_PULSE = {150, 165, 180, 195};
    static final int FADE_START = 228, END = 262;
    /** Moc phat giong (tick). Tach rieng khoi moc hieu ung de 4 cau niem khong de nhau (moi cau ~3 giay). */
    static final int V_L2 = 48, V_L3 = 106, V_L4 = 170;

    // Mau
    static final int GOLD = 0xFFD54A, GOLD_PALE = 0xFFF1B0, CYAN = 0x6FE7FF, WHITE = 0xFFFFFF;
    static final int VIOLET = 0xA66BFF, VIOLET_LIGHT = 0xD9B8FF;
    /** Tu Tuong: Dong-Thanh Long, Nam-Chu Tuoc, Tay-Bach Ho, Bac-Huyen Vu (Minecraft: +X dong, +Z nam). */
    static final int[] QUAD = {0x39FF8E, 0xFF5A1F, 0xF2F4FF, 0x4F6BFF};
    /** Bat quai theo thu tu Can, Doai, Ly, Chan, Ton, Kham, Can, Khon (bit0 = hao trong cung). */
    static final int[] BAGUA = {7, 3, 5, 1, 6, 2, 4, 0};

    @Override public String id() { return "chu_thien_tu_cuc_tran"; }
    @Override public String displayName() { return "Chu Thiên Tứ Cực Trận"; }
    @Override public String hanName() { return "周天四极阵"; }
    @Override public int cooldownTicks() { return 400; }

    @Override
    public boolean cast(ServerWorld world, ServerPlayerEntity caster) {
        Timelines.add(new Cast(world, caster));
        return true;
    }

    private static Vec3d dir(int i) {
        double a = i * Math.PI / 2;
        return new Vec3d(Math.cos(a), 0, Math.sin(a));
    }

    private static double clamp01(double v) { return MathHelper.clamp(v, 0.0, 1.0); }
    private static double easeOut(double p) { return 1 - Math.pow(1 - p, 3); }

    private static final class Cast extends Timeline {
        final UUID casterId;
        final Vec3d g;   // tam duoi dat
        final Vec3d c3, c4;

        Cast(ServerWorld w, ServerPlayerEntity p) {
            super(w);
            casterId = p.getUuid();
            g = new Vec3d(p.getX(), p.getY() + 0.12, p.getZ());
            c3 = g.add(0, H3, 0);
            c4 = g.add(0, H4, 0);
            p.sendMessage(Text.literal("周天四极阵 · Chu Thiên Tứ Cực Trận")
                    .formatted(Formatting.GOLD, Formatting.BOLD), true);
        }

        @Override
        public boolean tick() {
            int t = this.t++;
            if (t >= END) return true;
            double fade = t < FADE_START ? 1.0 : Math.max(0.0, 1.0 - (t - FADE_START) / (double) (END - FADE_START));
            boolean emit = (t % 2 == 0);

            events(t);
            waves(t);
            layer1(t, emit, fade);
            layer2(t, emit, fade);
            layer3(t, emit, fade);
            layer4(t, emit, fade);
            return false;
        }

        // ------------------------------------------------------------ TANG 1
        private void layer1(int t, boolean emit, double fade) {
            double rot = t * 0.01;
            if (emit) {
                double sweep = clamp01(t / 36.0);
                Fx.ring(world, g, R1, 0, sweep, 0.5, GOLD, 1.4f, fade);
                Fx.ring(world, g, R1 - 0.55, 0, sweep, 0.55, GOLD_PALE, 1.0f, fade);
                if (t >= 14) {
                    double p = clamp01((t - 14) / 30.0);
                    Fx.ring(world, g, R1 * 0.62, rot, p, 0.5, CYAN, 1.1f, fade);
                    Fx.star(world, g, R1 - 0.8, 6, 2, rot, p, 0.6, GOLD, 1.2f, fade);
                    Fx.ticks(world, g, R1 - 1.7, R1 - 1.15, 48, -rot, 0.35, GOLD_PALE, 0.9f, fade * p);
                }
                if (t >= 30) {
                    double p = clamp01((t - 30) / 20.0);
                    Fx.ring(world, g, 2.0, -rot * 2, p, 0.4, GOLD_PALE, 1.0f, fade);
                    Fx.star(world, g, 1.9, 8, 3, rot * 2, p, 0.45, CYAN, 1.0f, fade);
                }
            }
            // 4 vong tron nho toa ra tu vong lon
            for (int i = 0; i < 4; i++) {
                int start = 44 + i * 6;
                if (t < start) continue;
                double pr = clamp01((t - start) / 28.0);
                double e = easeOut(pr);
                Vec3d sc = g.add(dir(i).multiply(ORBIT * e));
                double r = R_SMALL * e;
                if (emit) {
                    int col = QUAD[i];
                    Fx.ring(world, sc, r, rot * 3 + i, 1, 0.45, col, 1.3f, fade);
                    Fx.ring(world, sc, r * 0.72, -rot * 3, 1, 0.45, GOLD_PALE, 1.0f, fade);
                    Fx.star(world, sc, r * 0.7, 8, 3, rot * 4, 1, 0.5, col, 1.0f, fade);
                }
                if (pr < 1.0) {
                    world.spawnParticles(ParticleTypes.END_ROD, sc.x, sc.y + 0.1, sc.z, 3, 0.25, 0.1, 0.25, 0.02);
                }
            }
        }

        // ------------------------------------------------------------ TANG 2
        private void layer2(int t, boolean emit, double fade) {
            if (t < T_L2 || !emit) return;
            double p = easeOut(clamp01((t - T_L2) / 30.0));
            Vec3d c = g.add(0, H2 * p, 0);
            double r = R2 * p;
            double rot = -t * 0.018;
            Fx.ring(world, c, r, rot, 1, 0.5, VIOLET, 1.3f, fade);
            Fx.ring(world, c, r - 0.5, rot, 1, 0.55, GOLD_PALE, 0.9f, fade);
            Fx.star(world, c, r - 0.9, 8, 3, rot, 1, 0.55, VIOLET_LIGHT, 1.1f, fade);
            Fx.ticks(world, c, r - 1.6, r - 1.2, 32, -rot, 0.3, VIOLET_LIGHT, 0.9f, fade);
            if (p > 0.6) {
                for (int k = 0; k < 8; k++) {
                    Fx.trigram(world, c, r + 0.35, rot + k * Math.PI / 4, BAGUA[k], 0.3, GOLD, 1.0f, fade);
                }
            }
            if (t % 4 == 0) {
                for (int k = 0; k < 8; k++) {
                    double a = k * Math.PI / 4;
                    Vec3d top = Fx.pt(new Vec3d(g.x, c.y, g.z), r, a);
                    Vec3d bot = Fx.pt(g, r, a);
                    Fx.line(world, bot, top, 1.0, 0.9, VIOLET_LIGHT, 0.7f, fade);
                }
            }
        }

        // ------------------------------------------------------------ TANG 3
        private void layer3(int t, boolean emit, double fade) {
            if (t < T_L3 || !emit) return;
            double p = easeOut(clamp01((t - T_L3) / 30.0));
            Vec3d c = g.add(0, H3 * p, 0);
            double r = R3 * p;
            double rot = t * 0.03;
            for (int i = 0; i < 4; i++) {
                double a0 = rot + i * Math.PI / 2 - Math.PI / 4 + 0.08;
                double a1 = rot + i * Math.PI / 2 + Math.PI / 4 - 0.08;
                Fx.arc(world, c, r, a0, a1, 0.4, QUAD[i], 1.4f, fade);
                Fx.arc(world, c, r - 0.45, a0, a1, 0.45, QUAD[i], 1.0f, fade);
            }
            Fx.star(world, c, r - 0.9, 4, 1, -rot * 2, 1, 0.5, WHITE, 1.0f, fade);
            world.spawnParticles(ParticleTypes.ENCHANT, c.x, c.y + 0.3, c.z, 6, 1.2, 0.6, 1.2, 0.4);
            for (int i = 0; i < 4; i++) {
                Vec3d base = g.add(dir(i).multiply(ORBIT));
                Fx.helix(world, base, H3 * p, 0.55, t * 0.3 + i, 2, QUAD[i], 1.1f, fade);
                if (p >= 1.0) {
                    Fx.line(world, base.add(0, H3, 0), c, 1.0, 0.5, QUAD[i], 1.0f, fade);
                }
            }
        }

        // ------------------------------------------------------------ TANG 4
        private void layer4(int t, boolean emit, double fade) {
            if (t < T_L4) return;
            ThreadLocalRandom rnd = ThreadLocalRandom.current();
            double p = easeOut(clamp01((t - T_L4) / 30.0));
            Vec3d c = g.add(0, H4 * p, 0);
            double r = R4 * p;
            double rot = t * 0.09;
            if (emit) {
                Fx.ring(world, c, r, rot, 1, 0.4, WHITE, 1.3f, fade);
                Fx.ring(world, c, r * 0.7, -rot * 1.3, 1, 0.4, GOLD, 1.1f, fade);
                Fx.star(world, c, r * 0.7, 6, 2, rot * 1.5, 1, 0.45, WHITE, 1.2f, fade);
            }
            if (t >= 185 && t < T_STRIKE) {
                double orb = 0.35 + (t - 185) * 0.03;
                for (int k = 0; k < 10; k++) {
                    Vec3d v = new Vec3d(rnd.nextGaussian(), rnd.nextGaussian(), rnd.nextGaussian());
                    if (v.lengthSquared() < 1.0E-6) continue;
                    v = v.normalize().multiply(orb);
                    Fx.dust(world, c4.x + v.x, c4.y + v.y, c4.z + v.z, k % 2 == 0 ? WHITE : GOLD, 1.0f);
                }
                if (t % 3 == 0) {
                    double a = rnd.nextDouble() * Math.PI * 2;
                    Fx.bolt(world, c4, c3.add(Math.cos(a) * R3, 0, Math.sin(a) * R3), 0.35);
                }
            }
        }

        // ------------------------------------------------------------ SONG XUNG
        private void waves(int t) {
            if (t >= T_SLOW && t < T_SLOW + 12) {
                Fx.ring(world, g, (t - T_SLOW + 1) / 12.0 * (R1 + 4), 0, 1, 0.5, WHITE, 1.2f, 1.0);
            }
            for (int ps : T_PULSE) {
                if (t >= ps && t < ps + 8) {
                    Fx.ring(world, g, (t - ps + 1) / 8.0 * R1, 0, 1, 0.5, CYAN, 1.3f, 1.0);
                }
            }
            if (t >= T_STRIKE && t < T_STRIKE + 4) {
                ThreadLocalRandom rnd = ThreadLocalRandom.current();
                for (int k = 0; k < 3; k++) {
                    Fx.bolt(world, c4, g.add((rnd.nextDouble() - 0.5), 0, (rnd.nextDouble() - 0.5)), 0.5);
                }
                for (double y = g.y; y <= c4.y; y += 0.5) {
                    world.spawnParticles(ParticleTypes.END_ROD, g.x, y, g.z, 3, 0.35, 0.0, 0.35, 0.02);
                }
            }
            if (t >= T_STRIKE && t < T_STRIKE + 14) {
                double rad = (t - T_STRIKE + 1) / 14.0 * (R1 + 3);
                Fx.ring(world, g, rad, 0, 1, 0.4, WHITE, 1.8f, 1.0);
                Fx.ring(world, g, rad * 0.8, 0, 1, 0.5, GOLD, 1.4f, 1.0);
            }
        }

        // ------------------------------------------------------------ SU KIEN, AM THANH, SAT THUONG
        private void events(int t) {
            if (t == 0) {
                Snd.play(world, g, ModSounds.VOICE_CTTC_L1, 3.0f, 1.0f);
                Snd.play(world, g, "block.beacon.activate", 2.0f, 0.5f);
                Snd.play(world, g, "block.bell.resonate", 3.0f, 0.5f);
                Snd.play(world, g, "entity.evoker.prepare_summon", 1.5f, 0.7f);
            }
            if (t == 10 || t == 20 || t == 30) {
                Snd.play(world, g, "block.amethyst_block.resonate", 1.5f, 0.6f + (t / 10 - 1) * 0.2f);
            }
            for (int i = 0; i < 4; i++) {
                int start = 44 + i * 6;
                if (t == start) {
                    Snd.play(world, g, "entity.evoker.cast_spell", 1.2f, 1.0f + i * 0.15f);
                }
                if (t == start + 28) {
                    Vec3d sc = g.add(dir(i).multiply(ORBIT));
                    Snd.play(world, sc, "block.bell.use", 2.0f, 0.6f + i * 0.15f);
                    Snd.play(world, sc, "block.anvil.land", 0.5f, 0.5f);
                    world.spawnParticles(ParticleTypes.END_ROD, sc.x, sc.y + 0.3, sc.z, 24, 0.9, 0.2, 0.9, 0.12);
                    world.spawnParticles(ParticleTypes.ENCHANT, sc.x, sc.y + 0.5, sc.z, 20, 1.5, 0.6, 1.5, 0.5);
                }
            }
            if (t == T_SLOW) {
                Snd.play(world, g, "block.respawn_anchor.charge", 2.0f, 0.8f);
                Snd.play(world, g, "block.beacon.power_select", 2.0f, 0.9f);
                for (LivingEntity e : targets(R1 + 2)) {
                    e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, SLOW_TICKS, 1), caster());
                }
            }
            if (t == V_L2) Snd.play(world, g, ModSounds.VOICE_CTTC_L2, 3.0f, 1.0f);
            if (t == V_L3) Snd.play(world, g, ModSounds.VOICE_CTTC_L3, 3.0f, 1.0f);
            if (t == V_L4) Snd.play(world, g, ModSounds.VOICE_CTTC_L4, 3.0f, 1.0f);
            if (t == T_L2) {
                Snd.play(world, g, "block.end_portal_frame.fill", 2.0f, 0.5f);
                Snd.play(world, g, "entity.illusioner.prepare_mirror", 1.5f, 0.8f);
            }
            if (t == T_L3) {
                Snd.play(world, g, "entity.evoker.prepare_attack", 1.5f, 0.8f);
                Snd.play(world, g, "block.beacon.power_select", 2.0f, 0.7f);
            }
            for (int ps : T_PULSE) {
                if (t == ps) {
                    Snd.play(world, g, "entity.lightning_bolt.impact", 1.5f, 1.6f);
                    Snd.play(world, g, "block.anvil.land", 1.0f, 0.4f);
                    damage(R1, DMG_PULSE, false, false);
                }
            }
            if (t == T_L4) {
                Snd.play(world, g, "entity.warden.sonic_charge", 2.0f, 0.7f);
            }
            if (t >= 185 && t < T_STRIKE && t % 20 == 5) {
                Snd.play(world, g, "block.beacon.ambient", 2.0f, 0.5f + (t - 185) * 0.01f);
            }
            if (t == T_STRIKE) {
                Snd.play(world, g, "entity.lightning_bolt.thunder", 10.0f, 0.8f);
                Snd.play(world, g, "entity.generic.explode", 3.0f, 0.6f);
                Snd.play(world, g, "item.trident.thunder", 3.0f, 0.7f);
                Snd.play(world, g, "entity.dragon_fireball.explode", 2.0f, 0.8f);
                world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, g.x, g.y + 0.5, g.z, 1, 0, 0, 0, 0);
                world.spawnParticles(ParticleTypes.FIREWORK, g.x, g.y + 0.5, g.z, 80, 4.0, 0.4, 4.0, 0.25);
                damage(R1, 0, true, true);
            }
            if (t == FADE_START + 10) {
                Snd.play(world, g, "block.beacon.deactivate", 2.0f, 0.6f);
            }
        }

        private PlayerEntity caster() {
            return world.getPlayerByUuid(casterId);
        }

        private Iterable<LivingEntity> targets(double radius) {
            Box box = new Box(g.x - radius, g.y - 3, g.z - radius, g.x + radius, g.y + 12, g.z + radius);
            return world.getEntitiesByClass(LivingEntity.class, box,
                    e -> e.isAlive() && !e.getUuid().equals(casterId) && !(e instanceof ArmorStandEntity));
        }

        private void damage(double radius, float amount, boolean knock, boolean scaleByDist) {
            PlayerEntity c = caster();
            DamageSource src = world.getDamageSources().indirectMagic(c, c);
            for (LivingEntity e : targets(radius)) {
                double dx = e.getX() - g.x, dz = e.getZ() - g.z;
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > radius) continue;
                float amt = scaleByDist ? (float) MathHelper.lerp(d / radius, DMG_STRIKE_MAX, DMG_STRIKE_MIN) : amount;
                e.damage(world, src, amt);
                if (knock) {
                    double len = Math.max(0.01, d);
                    e.addVelocity(dx / len * 0.9, 0.55, dz / len * 0.9);
                    e.knockedBack = true;
                }
            }
        }
    }
}
