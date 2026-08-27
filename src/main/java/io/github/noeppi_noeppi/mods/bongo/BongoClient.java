package io.github.noeppi_noeppi.mods.bongo;

import io.github.noeppi_noeppi.mods.bongo.render.CrownRenderer;
import io.github.noeppi_noeppi.mods.bongo.render.RenderOverlay;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;

import javax.annotation.Nonnull;

@OnlyIn(Dist.CLIENT)
public final class BongoClient {

    private BongoClient() {
    }

    public static void init(IEventBus modEventBus) {
        modEventBus.addListener(BongoClient::registerGuiLayers);
        modEventBus.addListener(BongoClient::reloadClientResources);
        modEventBus.addListener(Keybinds::registerKeyBinds);
        NeoForge.EVENT_BUS.addListener(RenderOverlay::renderGuiPart);
    }

    private static void registerGuiLayers(RegisterGuiLayersEvent event) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("bongo", "bingo");
        event.registerAbove(VanillaGuiLayers.BOSS_OVERLAY, id, RenderOverlay.INSTANCE::render);
    }

    private static void reloadClientResources(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(new SimplePreparableReloadListener<Void>() {
            @Nonnull
            @Override
            protected Void prepare(@Nonnull ResourceManager resourceManager, @Nonnull ProfilerFiller profiler) {
                return null;
            }

            @Override
            protected void apply(@Nonnull Void value, @Nonnull ResourceManager resourceManager, @Nonnull ProfilerFiller profiler) {
                CrownRenderer.register();
            }
        });
    }
}
