package com.tutien;

import com.tutien.fx.Timelines;
import com.tutien.item.ModComponents;
import com.tutien.item.ModItems;
import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class TuTienMod implements ModInitializer {
    public static final String MOD_ID = "tutien";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        ModComponents.init();
        ModSounds.init();
        ModItems.init();
        Timelines.init();
        LOGGER.info("Tu Tien mod loaded");
    }
}
