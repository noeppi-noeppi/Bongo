package io.github.noeppi_noeppi.mods.bongo.data;

import io.github.noeppi_noeppi.mods.bongo.Bongo;
import io.github.noeppi_noeppi.mods.bongo.util.Util;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

public class Team {

    private final Bongo bongo;
    public final DyeColor color;

    private final BitSet completed;
    private final BitSet locked;
    private int teleportsLeft;
    private boolean redeemedEmergency;
    private final List<UUID> players;
    private final ItemStackHandler backpack;
    private long lastCompletionSequence = Long.MAX_VALUE;
    
    private TeamCompletion completion = null;
    
    public Team(Bongo bongo, DyeColor color) {
        this.bongo = bongo;
        this.color = color;
        this.completed = new BitSet();
        this.locked = new BitSet();
        teleportsLeft = 0;
        this.players = new ArrayList<>();
        this.backpack = new ItemStackHandler(27);
    }

    public MutableComponent getName() {
        return Component.translatable("bongo.team." + color.getSerializedName()).withStyle(Util.getTextFormatting(color));
    }

    public Style getFormatting() {
        return Util.getTextFormatting(color);
    }

    public boolean completed(int slot) {
        return completed.get(slot);
    }

    public int completedCount() {
        return completed.cardinality();
    }

    public void complete(int slot) {
        if (!completed.get(slot)) {
            completed.set(slot);
            lastCompletionSequence = bongo.nextCompletionSequence();
            this.completion = null;
            bongo.setDirty();
        }
    }

    public long lastCompletionSequence() {
        return lastCompletionSequence;
    }
    
    public boolean locked(int slot) {
        return locked.get(slot);
    }

    public void lock(int slot) {
        locked.set(slot);
        this.completion = null;
        bongo.setDirty();
    }

    public TeamCompletion completion() {
        if (this.completion == null) {
            this.completion = new TeamCompletion(this.bongo, this);
        }
        return this.completion;
    }

    public boolean isEmpty() {
        return players.isEmpty();
    }
    
    public List<UUID> getPlayers() {
        return Collections.unmodifiableList(players);
    }

    public boolean hasPlayer(UUID uid) {
        return players.contains(uid);
    }

    public boolean hasPlayer(Player player) {
        return players.contains(player.getGameProfile().getId());
    }

    private void addPlayer(UUID uid) {
        for (Team team : bongo.getTeams()) {
            team.removePlayer(uid);
        }
        players.add(uid);
        bongo.setDirty();
    }

    public void addPlayer(Player player) {
        addPlayer(player.getGameProfile().getId());
        if (player instanceof ServerPlayer) this.bongo.updateMentions((ServerPlayer) player);
        player.refreshDisplayName();
        if (player instanceof ServerPlayer) {
            ((ServerPlayer) player).refreshTabListName();
        }
    }

    private void removePlayer(UUID uid) {
        players.remove(uid);
        bongo.setDirty();
    }

    public void removePlayer(Player player) {
        removePlayer(player.getGameProfile().getId());
        if (player instanceof ServerPlayer) this.bongo.updateMentions((ServerPlayer) player);
        player.refreshDisplayName();
        if (player instanceof ServerPlayer) {
            ((ServerPlayer) player).refreshTabListName();
        }
    }

    /**
     * IMPORTANT: You must mark the team dirty afterwards.
     */
    public IItemHandlerModifiable getBackPack() {
        return backpack;
    }

    public void openBackPack(Player player) {
        if (!player.getCommandSenderWorld().isClientSide) {
            player.openMenu(new BackpackContainerProvider(getName(), backpack, bongo::setDirty));
        }
    }

    public int teleportsLeft() {
        return teleportsLeft;
    }

    public void teleportsLeft(int teleportsLeft) {
        this.teleportsLeft = teleportsLeft;
        bongo.setDirty();
    }
    
    public boolean redeemedEmergency() {
        return redeemedEmergency;
    }
    
    public void redeemedEmergency(boolean redeemedEmergency) {
        this.redeemedEmergency = redeemedEmergency;
        setDirty();
    }

    public boolean consumeTeleport() {
        if (teleportsLeft < 0) {
            return true;
        } else if (teleportsLeft > 0) {
            teleportsLeft -= 1;
            setDirty();
            return true;
        } else {
            return false;
        }
    }

    public CompoundTag serializeNBT(net.minecraft.core.HolderLookup.Provider registries) {
        CompoundTag nbt = new CompoundTag();
        nbt.putLongArray("completed_bits", completed.toLongArray());
        nbt.putLongArray("locked_bits", locked.toLongArray());
        nbt.putInt("teleportsLeft", teleportsLeft);
        nbt.putBoolean("redeemedEmergency", redeemedEmergency);
        nbt.putLong("lastCompletionSequence", lastCompletionSequence);

        ListTag playerList = new ListTag();
        for (UUID uuid : players) {
            CompoundTag uuidTag = new CompoundTag();
            uuidTag.putUUID("player", uuid);
            playerList.add(uuidTag);
        }
        nbt.put("players", playerList);
        nbt.put("backpack", backpack.serializeNBT(registries));
        return nbt;
    }

    public void deserializeNBT(net.minecraft.core.HolderLookup.Provider registries, CompoundTag nbt) {
        completed.clear();
        locked.clear();
        if (nbt.contains("completed_bits")) completed.or(BitSet.valueOf(nbt.getLongArray("completed_bits")));
        else completed.or(BitSet.valueOf(new long[]{Integer.toUnsignedLong(nbt.getInt("completed"))}));
        if (nbt.contains("locked_bits")) locked.or(BitSet.valueOf(nbt.getLongArray("locked_bits")));
        else locked.or(BitSet.valueOf(new long[]{Integer.toUnsignedLong(nbt.getInt("locked"))}));
        teleportsLeft = nbt.getInt("teleportsLeft");
        redeemedEmergency = nbt.getBoolean("redeemedEmergency");
        lastCompletionSequence = nbt.contains("lastCompletionSequence", Tag.TAG_LONG)
                ? nbt.getLong("lastCompletionSequence")
                : (completed.isEmpty() ? Long.MAX_VALUE : 0);

        if (nbt.contains("players", Tag.TAG_LIST)) {
            ListTag playerList = nbt.getList("players", Tag.TAG_COMPOUND);
            players.clear();
            for (int i = 0;i < playerList.size(); i++) {
                players.add(playerList.getCompound(i).getUUID("player"));
            }
        }

        if (nbt.contains("backpack", Tag.TAG_COMPOUND)) {
            backpack.deserializeNBT(registries, nbt.getCompound("backpack"));
        } else {
            backpack.deserializeNBT(registries, new CompoundTag());
        }
        
        this.completion = null;
    }

    public void reset(boolean suppressBingoSync) {
        completed.clear();
        locked.clear();
        players.forEach(bongo::updateMentions);
        players.clear();
        teleportsLeft = 0;
        redeemedEmergency = false;
        lastCompletionSequence = Long.MAX_VALUE;
        clearBackPack(true);
        this.completion = null;
        bongo.setChanged(suppressBingoSync);
    }

    public void reset() {
        reset(false);
    }

    public void resetCompleted(boolean suppressBingoSync) {
        completed.clear();
        lastCompletionSequence = Long.MAX_VALUE;
        this.completion = null;
        bongo.setChanged(suppressBingoSync);
    }

    public void resetLocked(boolean suppressBingoSync) {
        locked.clear();
        this.completion = null;
        bongo.setChanged(suppressBingoSync);
    }

    public boolean lockRandomTask() {
        return lockRandomTasks(1);
    }
    
    public boolean lockRandomTasks(int amount) {
        ArrayList<Integer> lockableTasks = IntStream.range(0, bongo.taskCount()).boxed()
                .filter(i -> !completed(i) && !locked((i)))
                .collect(Collectors.toCollection(ArrayList::new));
        if (lockableTasks.size() < amount) {
            return false;
        } else {
            Random random = new Random();
            for (int i = 0; i < amount; i++) {
                int lockIdx = random.nextInt(lockableTasks.size());
                int taskId = lockableTasks.remove(lockIdx);
                lock(taskId);
            }
            return true;
        }
    }

    public void clearBackPack(boolean suppressBingoSync) {
        for (int slot = 0; slot < backpack.getSlots(); slot++) {
            backpack.setStackInSlot(slot, ItemStack.EMPTY);
        }
        bongo.setChanged(suppressBingoSync);
    }

    public void clearBackPack() {
        clearBackPack(false);
    }

    public void clearPlayers() {
        players.clear();
        bongo.setDirty();
    }

    public void resetCompleted() {
        resetCompleted(false);
    }

    public void resetLocked() {
        resetLocked(false);
    }
    
    public void setChanged(boolean suppressBingoSync) {
        bongo.setChanged(suppressBingoSync);
    }
    
    public void setDirty() {
        bongo.setDirty();
    }
}
