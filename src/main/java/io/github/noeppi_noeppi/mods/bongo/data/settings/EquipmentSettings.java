package io.github.noeppi_noeppi.mods.bongo.data.settings;

import com.mojang.serialization.Codec;
import io.github.noeppi_noeppi.mods.bongo.BongoMod;
import io.github.noeppi_noeppi.mods.bongo.data.Team;
import io.github.noeppi_noeppi.mods.bongo.util.StackTagReader;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.moddingx.libx.annotation.api.Codecs;
import org.moddingx.libx.annotation.codec.Param;
import org.moddingx.libx.annotation.codec.PrimaryConstructor;

import java.util.List;

@PrimaryConstructor
public record EquipmentSettings(
        @Param(value = StackTagReader.class, field = "SAFE_STACK_CODEC") List<ItemStack> inventory,
        @Param(value = StackTagReader.class, field = "SAFE_STACK_CODEC") ItemStack head,
        @Param(value = StackTagReader.class, field = "SAFE_STACK_CODEC") ItemStack chest,
        @Param(value = StackTagReader.class, field = "SAFE_STACK_CODEC") ItemStack legs,
        @Param(value = StackTagReader.class, field = "SAFE_STACK_CODEC") ItemStack feet,
        @Param(value = StackTagReader.class, field = "SAFE_STACK_CODEC") ItemStack offhand,
        @Param(value = StackTagReader.class, field = "SAFE_STACK_CODEC") List<ItemStack> backpack,
        @Param(value = StackTagReader.class, field = "SAFE_STACK_CODEC") List<ItemStack> emergency
) {
    
    public static final Codec<EquipmentSettings> CODEC = Codecs.get(BongoMod.class, EquipmentSettings.class);

    public static final EquipmentSettings DEFAULT = new EquipmentSettings(
            List.of(),
            ItemStack.EMPTY,
            ItemStack.EMPTY,
            ItemStack.EMPTY,
            ItemStack.EMPTY,
            ItemStack.EMPTY,
            List.of(),
            List.of()
    );
    
    public void equip(Team team, boolean suppressBingoSync) {
        team.clearBackPack(true);
        for (int slot = 0 ; slot < Math.min(backpack().size(), 27); slot++) {
            team.getBackPack().setStackInSlot(slot, backpack().get(slot).copy());
        }
        team.setChanged(suppressBingoSync);
    }
    
    public void equip(ServerPlayer player) {
        player.getInventory().clearContent();
        for (int slot = 0 ; slot < Math.min(inventory().size(), player.getInventory().items.size()); slot++) {
            player.getInventory().items.set(slot, inventory().get(slot).copy());
        }
        player.getInventory().offhand.set(0, offhand().copy());
        player.getInventory().armor.set(0, feet().copy());
        player.getInventory().armor.set(1, legs().copy());
        player.getInventory().armor.set(2, chest().copy());
        player.getInventory().armor.set(3, head().copy());
    }
    
    public boolean hasEmergencyItems() {
        return !this.emergency().isEmpty();
    }
    
    public void giveEmergencyItems(ServerPlayer player) {
        for (ItemStack stack : this.emergency()) {
            if (!player.getInventory().add(stack.copy())) {
                player.drop(stack.copy(), false);
            }
        }
    }
}
