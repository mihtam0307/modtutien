package com.tutien.skill;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.UUID;

/** Gay sat thuong khu vuc dung chung (tru nguoi tung chieu va gia treo ao giap). */
public final class Combat {
    private Combat() {}

    /** Sat thuong giam tuyen tinh tu maxD (tam) den minD (mep). knock: hat van ra ngoai va len cao. */
    public static void damageArea(ServerWorld w, UUID casterId, Vec3d c, double radius,
                                  float maxD, float minD, boolean knock) {
        damageArea(w, casterId, c, radius, maxD, minD, knock, 0);
    }

    /** Nhu ban tren, them thieu dot burnSeconds giay (0 = khong dot). */
    public static void damageArea(ServerWorld w, UUID casterId, Vec3d c, double radius,
                                  float maxD, float minD, boolean knock, int burnSeconds) {
        Box box = new Box(c.x - radius, c.y - 3, c.z - radius, c.x + radius, c.y + 12, c.z + radius);
        PlayerEntity caster = w.getPlayerByUuid(casterId);
        DamageSource src = w.getDamageSources().indirectMagic(caster, caster);
        for (LivingEntity e : w.getEntitiesByClass(LivingEntity.class, box,
                x -> x.isAlive() && !x.getUuid().equals(casterId) && !(x instanceof ArmorStandEntity))) {
            double dx = e.getX() - c.x, dz = e.getZ() - c.z;
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d > radius) continue;
            float amt = (float) MathHelper.lerp(d / radius, maxD, minD);
            e.damage(w, src, amt);
            if (burnSeconds > 0) e.setOnFireFor(burnSeconds);
            if (knock) {
                double len = Math.max(0.01, d);
                e.addVelocity(dx / len * 1.0, 0.7, dz / len * 1.0);
                e.knockedBack = true;
            }
        }
    }

    /** Lam cham (Slowness) moi sinh vat trong ban kinh (tru nguoi tung chieu va gia treo ao giap). amplifier 1 = Lam cham II. */
    public static void slowArea(ServerWorld w, UUID casterId, Vec3d c, double radius, int ticks, int amplifier) {
        Box box = new Box(c.x - radius, c.y - 3, c.z - radius, c.x + radius, c.y + 12, c.z + radius);
        PlayerEntity caster = w.getPlayerByUuid(casterId);
        for (LivingEntity e : w.getEntitiesByClass(LivingEntity.class, box,
                x -> x.isAlive() && !x.getUuid().equals(casterId) && !(x instanceof ArmorStandEntity))) {
            double dx = e.getX() - c.x, dz = e.getZ() - c.z;
            if (Math.sqrt(dx * dx + dz * dz) > radius) continue;
            e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, ticks, amplifier), caster);
        }
    }
}
