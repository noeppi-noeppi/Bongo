package io.github.noeppi_noeppi.mods.bongo.config;

import net.neoforged.neoforge.common.ModConfigSpec;

public class ClientConfig {

    public static final ModConfigSpec CLIENT_CONFIG;
    private static final ModConfigSpec.Builder CLIENT_BUILDER = new ModConfigSpec.Builder();

    static {
        init(CLIENT_BUILDER);
        CLIENT_CONFIG = CLIENT_BUILDER.build();
    }

    public static ModConfigSpec.ConfigValue<Double> bongoMapScaleFactor;
    public static ModConfigSpec.ConfigValue<Boolean> bongoMapOnTheRight;
    public static ModConfigSpec.ConfigValue<Boolean> addItemTooltips;
    public static ModConfigSpec.ConfigValue<Boolean> modifyJeiBookamrks;

    public static void init(ModConfigSpec.Builder builder) {
        bongoMapScaleFactor = builder.comment("Controls the size of the bongo map.").define("bongo_map_scale_factor", 1d);
        bongoMapOnTheRight = builder.comment("Whether the bongo map should be moved to the right side of the screen instead of the left.").define("bongo_map_on_the_right", false);
        addItemTooltips = builder.comment("Whether bongo should add tooltips to items in the bingo card. This may cause a short spike of lagg when a game is created.").define("add_item_tooltips", true);
        modifyJeiBookamrks = builder.comment("Whether bongo should put all bingo items in the JEI bookmarks.").define("modify_jei_bookmarks", true);
    }
}
