package com.tutien.fx;

import com.tutien.TuTienMod;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public final class Timelines {
    private static final List<Timeline> ACTIVE = new ArrayList<>();

    public static void add(Timeline timeline) {
        ACTIVE.add(timeline);
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            Iterator<Timeline> it = ACTIVE.iterator();
            while (it.hasNext()) {
                Timeline tl = it.next();
                try {
                    if (tl.tick()) it.remove();
                } catch (Exception e) {
                    TuTienMod.LOGGER.error("Timeline error", e);
                    it.remove();
                }
            }
        });
    }

    private Timelines() {}
}
