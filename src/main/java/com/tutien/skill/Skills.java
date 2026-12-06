package com.tutien.skill;

import java.util.List;

public final class Skills {
    public static final List<Skill> ALL = List.of(
            new ChuThienTuCucTran(),
            new VanKiemQuyTong(),
            new PhatNoHoaLien(),
            new TatDauThanhBinh()
    );

    private Skills() {}
}
