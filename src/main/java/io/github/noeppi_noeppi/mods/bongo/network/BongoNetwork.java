package io.github.noeppi_noeppi.mods.bongo.network;

import io.github.noeppi_noeppi.mods.bongo.Bongo;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;
import org.moddingx.libx.mod.ModX;
import org.moddingx.libx.network.NetworkX;

public class BongoNetwork extends NetworkX {

    public BongoNetwork(ModX mod) {
        super(mod);
        register(new BongoUpdateMessage.Handler());
        register(new AdvancementInfoUpdateMessage.Handler());
    }

    @Override
    protected String getVersion() {
        return "5";
    }

    public void updateBongo(Level level) {
        if (!level.isClientSide) {
            PacketDistributor.sendToAllPlayers(BongoUpdateMessage.create(Bongo.get(level), level.registryAccess()));
        }
    }

    public void updateBongo(Player player) {
        if (!player.getCommandSenderWorld().isClientSide) {
            Level level = player.getCommandSenderWorld();
            PacketDistributor.sendToPlayer((ServerPlayer) player, BongoUpdateMessage.create(Bongo.get(level), level.registryAccess()));
        }
    }

    public void updateBongo(Level level, BongoMessageType messageType) {
        if (!level.isClientSide) {
            PacketDistributor.sendToAllPlayers(BongoUpdateMessage.create(Bongo.get(level), level.registryAccess(), messageType));
        }
    }

    public void updateBongo(Player player, BongoMessageType messageType) {
        if (!player.getCommandSenderWorld().isClientSide) {
            Level level = player.getCommandSenderWorld();
            PacketDistributor.sendToPlayer((ServerPlayer) player, BongoUpdateMessage.create(Bongo.get(level), level.registryAccess(), messageType));
        }
    }

    public void syncAdvancement(AdvancementHolder advancement) {
        advancement.value().display().ifPresent(display -> PacketDistributor.sendToAllPlayers(getAdvancementMessage(advancement, display)));
    }

    public void syncAdvancementTo(AdvancementHolder advancement, ServerPlayer player) {
        advancement.value().display().ifPresent(display -> PacketDistributor.sendToPlayer(player, getAdvancementMessage(advancement, display)));
    }

    private static AdvancementInfoUpdateMessage getAdvancementMessage(AdvancementHolder advancement, DisplayInfo display) {
        return new AdvancementInfoUpdateMessage(advancement.id(), display.getIcon(), Advancement.name(advancement));
    }
}
