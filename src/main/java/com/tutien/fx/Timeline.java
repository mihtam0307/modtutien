package com.tutien.fx;

import net.minecraft.server.world.ServerWorld;

/** Mot hieu ung chay theo tung tick tren server. */
public abstract class Timeline {
    protected final ServerWorld world;
    protected int t = 0;

    protected Timeline(ServerWorld world) {
        this.world = world;
    }

    /** @return true khi hieu ung ket thuc. */
    public abstract boolean tick();
}
