package com.tutien.item;

import com.mojang.serialization.Codec;
import com.tutien.TuTienMod;
import net.minecraft.component.ComponentType;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public final class ModComponents {
    /** Chi so chieu dang chon trong Thien Thu Cong Phap. */
    public static final ComponentType<Integer> SKILL_INDEX = Registry.register(
            Registries.DATA_COMPONENT_TYPE,
            Identifier.of(TuTienMod.MOD_ID, "skill_index"),
            ComponentType.<Integer>builder().codec(Codec.INT).packetCodec(PacketCodecs.VAR_INT).build());

    public static void init() {}
}
