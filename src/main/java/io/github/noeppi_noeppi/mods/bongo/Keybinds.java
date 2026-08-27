package io.github.noeppi_noeppi.mods.bongo;

import net.minecraft.client.KeyMapping;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;

public class Keybinds {

    public static final KeyMapping BIG_OVERLAY = new KeyMapping("bongo.big_overlay", 'Y', "key.categories.ui");

    public static void registerKeyBinds(RegisterKeyMappingsEvent event) {
        event.register(BIG_OVERLAY);
    }
}
