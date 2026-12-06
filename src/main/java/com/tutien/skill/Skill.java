package com.tutien.skill;

import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

public interface Skill {
    String id();
    String displayName();
    String hanName();
    int cooldownTicks();
    /** @return true neu tung chieu thanh cong (se bat hoi chieu). */
    boolean cast(ServerWorld world, ServerPlayerEntity caster);
}
