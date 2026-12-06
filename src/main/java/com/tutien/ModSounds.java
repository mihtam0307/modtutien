package com.tutien;

import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

/** Cac "slot" giong doc. Mac dinh rong (khong phat gi). Them file .ogg vao sounds.json de co giong. */
public final class ModSounds {
    public static final SoundEvent VOICE_CTTC_L1 = register("voice.chu_thien_tu_cuc.l1");
    public static final SoundEvent VOICE_CTTC_L2 = register("voice.chu_thien_tu_cuc.l2");
    public static final SoundEvent VOICE_CTTC_L3 = register("voice.chu_thien_tu_cuc.l3");
    public static final SoundEvent VOICE_CTTC_L4 = register("voice.chu_thien_tu_cuc.l4");

    public static final SoundEvent VOICE_VKQT_L1 = register("voice.van_kiem_quy_tong.l1");
    public static final SoundEvent VOICE_VKQT_L2 = register("voice.van_kiem_quy_tong.l2");
    public static final SoundEvent VOICE_VKQT_L3 = register("voice.van_kiem_quy_tong.l3");
    public static final SoundEvent VOICE_VKQT_L4 = register("voice.van_kiem_quy_tong.l4");

    public static final SoundEvent VOICE_PNHL_L1 = register("voice.phat_no_hoa_lien.l1");
    public static final SoundEvent VOICE_PNHL_L2 = register("voice.phat_no_hoa_lien.l2");
    public static final SoundEvent VOICE_PNHL_L3 = register("voice.phat_no_hoa_lien.l3");
    public static final SoundEvent VOICE_PNHL_L4 = register("voice.phat_no_hoa_lien.l4");

    public static final SoundEvent VOICE_TDTB_L1 = register("voice.tat_dau_thanh_binh.l1");
    public static final SoundEvent VOICE_TDTB_L2 = register("voice.tat_dau_thanh_binh.l2");
    public static final SoundEvent VOICE_TDTB_L3 = register("voice.tat_dau_thanh_binh.l3");
    public static final SoundEvent VOICE_TDTB_L4 = register("voice.tat_dau_thanh_binh.l4");

    private static SoundEvent register(String name) {
        Identifier id = Identifier.of(TuTienMod.MOD_ID, name);
        return Registry.register(Registries.SOUND_EVENT, id, SoundEvent.of(id));
    }

    public static void init() {}
}
