package com.tutien.fx;

import net.minecraft.registry.Registries;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

public final class Snd {
    private Snd() {}

    /** Phat am thanh goc cua Minecraft theo id (vd "block.bell.resonate"). Id sai thi bo qua. */
    public static void play(ServerWorld w, Vec3d p, String vanillaId, float vol, float pitch) {
        SoundEvent e = Registries.SOUND_EVENT.get(Identifier.of("minecraft", vanillaId));
        if (e != null) play(w, p, e, vol, pitch);
    }

    public static void play(ServerWorld w, Vec3d p, SoundEvent e, float vol, float pitch) {
        w.playSound(null, p.x, p.y, p.z, e, SoundCategory.PLAYERS, vol, pitch);
    }
}
