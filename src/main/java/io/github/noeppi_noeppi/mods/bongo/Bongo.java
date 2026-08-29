package io.github.noeppi_noeppi.mods.bongo;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import io.github.noeppi_noeppi.mods.bongo.compat.jei.JeiIntegration;
import io.github.noeppi_noeppi.mods.bongo.config.ClientConfig;
import io.github.noeppi_noeppi.mods.bongo.data.Team;
import io.github.noeppi_noeppi.mods.bongo.data.TeamCompletion;
import io.github.noeppi_noeppi.mods.bongo.data.settings.GameSettings;
import io.github.noeppi_noeppi.mods.bongo.event.*;
import io.github.noeppi_noeppi.mods.bongo.network.BongoMessageType;
import io.github.noeppi_noeppi.mods.bongo.task.Task;
import io.github.noeppi_noeppi.mods.bongo.task.TaskType;
import io.github.noeppi_noeppi.mods.bongo.util.Highlight;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.neoforged.neoforge.common.NeoForge;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.*;
import java.util.concurrent.Callable;
import java.util.function.Predicate;
import java.util.stream.Stream;

public class Bongo extends SavedData {

    public static final String ID = BongoMod.getInstance().modid;
    private static final SavedData.Factory<Bongo> FACTORY = new SavedData.Factory<>(Bongo::new, Bongo::new);

    private static Bongo clientInstance;
    private static Minecraft mc = null;

    public static Bongo get(Level level) {
        if (!level.isClientSide) {
            //noinspection resource
            DimensionDataStorage storage = ((ServerLevel) level).getServer().overworld().getDataStorage();
            Bongo bongo = storage.computeIfAbsent(FACTORY, ID);
            bongo.level = ((ServerLevel) level).getServer().overworld();
            return bongo;
        } else {
            return clientInstance == null ? new Bongo() : clientInstance;
        }
    }

    public static void updateClient(Bongo bongo, BongoMessageType bongoMessageType) {
        clientInstance = bongo;
        if (mc == null) {
            mc = Minecraft.getInstance();
        }
        if (bongoMessageType == BongoMessageType.START || bongoMessageType == BongoMessageType.STOP || bongoMessageType == BongoMessageType.FORCE) {
            if (mc.player != null) {
                mc.player.refreshDisplayName();
            }
            if (ClientConfig.addItemTooltips.get()) {
                bongo.updateTooltipPredicate();
            }
            if (ClientConfig.modifyJeiBookamrks.get()) {
                if (bongo.running()) {
                    Set<ItemStack> stacks = new HashSet<>();
                    Set<ResourceLocation> advancements = new HashSet<>();
                    for (Task task : bongo.items) {
                        stacks.addAll(task.highlight().flatMap(Highlight::asItem).map(Highlight::element).toList());
                        advancements.addAll(task.highlight().flatMap(Highlight::asAdvancement).map(Highlight::element).toList());
                    }
                    JeiIntegration.setBookmarks(stacks, advancements);
                } else {
                    JeiIntegration.setBookmarks(ImmutableSet.of(), ImmutableSet.of());
                }
            }
        }
    }

    private ServerLevel level;

    private final Map<DyeColor, Team> teams;
    private final List<Task> items;
    private Predicate<ItemStack> tooltipPredicate;
    private final List<UUID> playersInTcMode = new ArrayList<>();
    private GameSettings settings = GameSettings.DEFAULT;
    private boolean active;
    private boolean running;
    private boolean teamWon;
    private long runningSince = 0;
    private long ranUntil = 0;
    private long runningUntil = 0;
    private long completionSequence = 0;
    private int taskAmountOutOfTime = -1;
    private DyeColor winningTeam;

    public Bongo() {
        level = null;
        
        ImmutableMap.Builder<DyeColor, Team> teamBuilder = ImmutableMap.builder();
        for (DyeColor dc : DyeColor.values()) {
            teamBuilder.put(dc, new Team(this, dc));
        }
        teams = teamBuilder.build();
        items = new ArrayList<>();
        resizeCard(5);
        tooltipPredicate = null;
        active = false;
        running = false;
        teamWon = false;
        winningTeam = null;
    }
    
    public Bongo(CompoundTag nbt, HolderLookup.Provider registries) {
        this();
        this.load(nbt, registries);
    }
    

    public Team getTeam(DyeColor color) {
        return teams.get(color);
    }

    @Nullable
    public Team getTeam(Player player) {
        return getTeam(player.getGameProfile().getId());
    }

    @Nullable
    public Team getTeam(UUID uid) {
        for (Team team : teams.values()) {
            if (team.hasPlayer(uid))
                return team;
        }
        return null;
    }

    public Set<Team> getTeams() {
        return Set.copyOf(teams.values());
    }

    public boolean active() {
        return active;
    }

    public void activate() {
        this.active = true;
        this.running = false;
        this.teamWon = false;
        if (level != null) {
            for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
                player.refreshDisplayName();
                player.refreshTabListName();
            }
        }
        setDirty();
    }

    public boolean running() {
        return running;
    }

    public void start() {
        this.active = true;
        this.running = true;
        this.teamWon = false;
        this.runningSince = System.currentTimeMillis();
        this.ranUntil = 0;
        if (settings.game().time().limit().isPresent()) {
            this.runningUntil = System.currentTimeMillis() + (1000l * settings.game().time().limit().getAsInt());
        } else {
            this.runningUntil = 0;
        }
        this.taskAmountOutOfTime = -1;
        this.completionSequence = 0;
        Set<UUID> uids = new HashSet<>();
        for (Team team : teams.values()) {
            settings.equipment().equip(team, true);
            team.resetCompleted(true);
            team.resetLocked(true);
            team.teleportsLeft(getSettings().game().teleportsPerTeam());
            uids.addAll(team.getPlayers());
        }
        if (level != null) {
            BongoPickLevelEvent event = new BongoPickLevelEvent(this, level);
            NeoForge.EVENT_BUS.post(event);
            ServerLevel gameLevel = event.getLevel();
            NeoForge.EVENT_BUS.post(new BongoStartEvent.Level(this, gameLevel));
            level.getServer().getPlayerList().getPlayers().forEach(player -> {
                if (uids.contains(player.getGameProfile().getId())) {
                    NeoForge.EVENT_BUS.post(new BongoStartEvent.Player(this, gameLevel, player));
                }
            });
            Random random = new Random();
            for (Team team : getTeams()) {
                List<ServerPlayer> players = level.getServer().getPlayerList().getPlayers().stream().filter(team::hasPlayer).collect(ImmutableList.toImmutableList());
                if (!players.isEmpty()) {
                    settings.level().teleporter().teleportTeam(this, gameLevel, team, players, BlockPos.ZERO, settings.level().teleportRadius(), random);
                    NeoForge.EVENT_BUS.post(new BongoTeleportedEvent(this, gameLevel, team, settings.level().teleporter(), players));
                }
            }
        }
        setChanged(true);
        if (level != null) {
            BongoMod.getNetwork().updateBongo(level, BongoMessageType.START);
        }
    }
    
    public void stop() {
        Set<UUID> uids = new HashSet<>();
        for (Team team : teams.values()) {
            uids.addAll(team.getPlayers());
        }
        this.active = false;
        this.running = false;
        this.teamWon = false;
        this.winningTeam = null;
        this.settings = GameSettings.DEFAULT;
        playersInTcMode.clear();
        setChanged(true);
        if (level != null) {
            NeoForge.EVENT_BUS.post(new BongoStopEvent.Level(this, this.level));
            for (UUID uid : uids) {
                ServerPlayer player = level.getServer().getPlayerList().getPlayer(uid);
                if (player != null) {
                    NeoForge.EVENT_BUS.post(new BongoStopEvent.Player(this, player.serverLevel(), player));
                    updateMentions(player);
                    player.refreshDisplayName();
                    player.refreshTabListName();
                }
            }
            BongoMod.getNetwork().updateBongo(level, BongoMessageType.STOP);
        }
    }

    public boolean won() {
        return teamWon;
    }

    public Team winningTeam() {
        return teams.get(winningTeam);
    }

    @Nonnull
    @Override
    public CompoundTag save(@Nonnull CompoundTag compound, @Nonnull HolderLookup.Provider registries) {
        compound.putBoolean("active", active);
        compound.putBoolean("running", running);
        compound.putBoolean("teamWon", teamWon);
        compound.putLong("runningSince", runningSince);
        compound.putLong("ranUntil", ranUntil);
        compound.putLong("runningUntil", runningUntil);
        compound.putLong("completionSequence", completionSequence);
        compound.putInt("taskAmountOutOfTime", taskAmountOutOfTime);
        compound.putInt("cardSize", cardSize());

        if (winningTeam != null) {
            compound.putInt("winningTeam", winningTeam.ordinal());
        }

        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        safe(() -> GameSettings.CODEC.encodeStart(ops, settings).getOrThrow(IllegalStateException::new)).ifPresent(elem -> compound.put("settings", elem));

        for (DyeColor dc : DyeColor.values()) {
            compound.put("team_" + dc.getSerializedName(), getTeam(dc).serializeNBT(registries));
        }

        ListTag itemList = new ListTag();
        for (Task item : items) {
            itemList.add(safe(() -> Task.CODEC.encodeStart(ops, item).getOrThrow(IllegalStateException::new)).orElseGet(CompoundTag::new));
        }
        compound.put("items", itemList);

        ListTag tcPlayers = new ListTag();
        for (UUID uid : playersInTcMode) {
            CompoundTag playerNbt = new CompoundTag();
            playerNbt.putUUID("player", uid);
            tcPlayers.add(playerNbt);
        }
        compound.put("teamchat", tcPlayers);

        return compound;
    }

    public void load(@Nonnull CompoundTag nbt, @Nonnull HolderLookup.Provider registries) {
        active = nbt.getBoolean("active");
        running = nbt.getBoolean("running");
        teamWon = nbt.getBoolean("teamWon");
        runningSince = nbt.getLong("runningSince");
        ranUntil = nbt.getLong("ranUntil");
        runningUntil = nbt.getLong("runningUntil");
        completionSequence = nbt.getLong("completionSequence");
        taskAmountOutOfTime = nbt.getInt("taskAmountOutOfTime");
        
        if (nbt.contains("winningTeam")) {
            winningTeam = DyeColor.values()[nbt.getInt("winningTeam")];
        } else {
            winningTeam = null;
        }
        
        settings = GameSettings.DEFAULT;
        if (nbt.contains("settings")) {
            var ops = registries.createSerializationContext(NbtOps.INSTANCE);
            settings = safe(() -> GameSettings.mergeTo(GameSettings.DEFAULT).parse(ops, nbt.get("settings"))
                    .getOrThrow(IllegalStateException::new)).orElse(GameSettings.DEFAULT);
        }
        resizeCard(settings.game().size());
        
        for (DyeColor dc : DyeColor.values()) {
            if (nbt.contains("team_" + dc.getSerializedName(), Tag.TAG_COMPOUND)) {
                getTeam(dc).deserializeNBT(registries, nbt.getCompound("team_" + dc.getSerializedName()));
            }
        }

        if (nbt.contains("items", Tag.TAG_LIST)) {
            ListTag itemList = nbt.getList("items", Tag.TAG_COMPOUND);
            for (int i = 0; i < items.size(); i++) {
                if (i >= itemList.size()) {
                    items.set(i, Task.EMPTY);
                } else if (itemList.get(i) instanceof StringTag && "invalid".equals(itemList.getString(i))) {
                    items.set(i, Task.EMPTY);
                } else {
                    int idx = i;
                    var ops = registries.createSerializationContext(NbtOps.INSTANCE);
                    items.set(i, safe(() -> Task.CODEC.parse(ops, itemList.get(idx)).getOrThrow(IllegalStateException::new)).orElse(Task.EMPTY));
                }
            }
        } else {
            clearItems();
        }

        playersInTcMode.clear();
        if (nbt.contains("teamchat", Tag.TAG_LIST)) {
            ListTag tcPlayers = nbt.getList("teamchat", Tag.TAG_COMPOUND);
            for (int i = 0; i < tcPlayers.size(); i++) {
                CompoundTag playerNbt = tcPlayers.getCompound(i);
                UUID uid = playerNbt.getUUID("player");
                playersInTcMode.add(uid);
            }
        }
    }
    
    private static <T> Optional<T> safe(Callable<T> value) {
        try {
            return Optional.of(value.call());
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    public void reset() {
        for (Team team : teams.values()) {
            team.reset(true);
        }

        active = false;
        running = false;
        runningSince = 0;
        ranUntil = 0;
        completionSequence = 0;
        teamWon = false;
        winningTeam = null;
        settings = GameSettings.DEFAULT;
        resizeCard(settings.game().size());
        clearItems(true);
        playersInTcMode.clear();
        setDirty();
    }

    public GameSettings getSettings() {
        return settings == null ? GameSettings.DEFAULT : settings;
    }

    public void setSettings(GameSettings settings, boolean suppressBingoSync) {
        this.settings = settings == null ? GameSettings.DEFAULT : settings;
        resizeCard(this.settings.game().size());
        setChanged(suppressBingoSync);
    }

    public void clearItems() {
        clearItems(false);
    }

    public void clearItems(boolean suppressBingoSync) {
        items.replaceAll(t -> Task.EMPTY);
        setChanged(suppressBingoSync);
    }

    public Task task(int slot) {
        Task task = items.get(slot);
        if (task == null) {
            return Task.EMPTY;
        }
        return task;
    }

    public List<Task> tasks() {
        return Collections.unmodifiableList(items);
    }

    // Checks whether this player can complete tasks. This should be checked before for example looping
    // through evey item in the players inventory.
    public boolean canCompleteTasks(Player player) {
        return running() && getTeam(player) != null;
    }
    
    public <C> void checkCompleted(TaskType<C> type, Player player, C compare) {
        if (!running || player.level().isClientSide) return;
        Team team = getTeam(player);
        if (team != null && player instanceof ServerPlayer serverPlayer) {
            for (int i = 0; i < items.size(); i++) {
                if (!team.completed(i) && !team.locked(i) && task(i).getType() == type) {
                    Task.CompletionState state = items.get(i).shouldComplete(type, serverPlayer, compare);
                    if (state.shouldComplete) {
                        team.complete(i);
                        if (getSettings().game().consumeItems()) {
                            task(i).consume(type, serverPlayer, compare);
                        }
                        if (getSettings().game().lockout()) {
                            for (Team t : teams.values()) {
                                if (!t.completed(i)) {
                                    t.lock(i);
                                }
                            }
                        }
                        NeoForge.EVENT_BUS.post(new BongoTaskEvent(this, serverPlayer.serverLevel(), serverPlayer, task(i)));
                    } else if (state.shouldLock) {
                        team.lock(i);
                        // inverted tasks are completed for everyone if the first player fails it
                        if (getSettings().game().lockout()) {
                            for (Team t : teams.values()) {
                                if (!t.locked(i)) {
                                    t.complete(i);
                                }
                            }
                        }
                        NeoForge.EVENT_BUS.post(new BongoTaskEvent(this, serverPlayer.serverLevel(), serverPlayer, task(i)));
                    }
                }
            }
        }
        checkWin();
    }

    public void checkWin() {
        if (!running) return;

        List<Team> activeTeams = teams.values().stream().filter(team -> !team.isEmpty()).toList();
        if (activeTeams.isEmpty()) return;

        if (settings.game().time().limited() && System.currentTimeMillis() > runningUntil) {
            setWin(selectScoreWinner(activeTeams));
            return;
        }

        for (Team team : activeTeams) {
            boolean lockoutMajority = getSettings().game().lockout() && team.completedCount() > taskCount() / 2;
            if (lockoutMajority || getSettings().game().winCondition().won(team.completion(), cardSize())) {
                setWin(team);
                return;
            }
        }

        if (getSettings().game().lockout()) {
            Team scoreWinner = selectScoreWinner(activeTeams);
            if (!hasClaimableTasks(activeTeams) || isScoreWinnerGuaranteed(scoreWinner, activeTeams)) {
                setWin(scoreWinner);
            }
        }
    }

    private Team selectScoreWinner(List<Team> activeTeams) {
        return LockoutWinner.select(
                activeTeams,
                team -> team.completion().count(),
                Team::lastCompletionSequence,
                team -> team.color.ordinal()
        );
    }

    private boolean hasClaimableTasks(List<Team> activeTeams) {
        for (int slot = 0; slot < taskCount(); slot++) {
            if (task(slot) == Task.EMPTY) continue;
            for (Team team : activeTeams) {
                if (!team.completed(slot) && !team.locked(slot)) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean isScoreWinnerGuaranteed(Team scoreWinner, List<Team> activeTeams) {
        Map<Team, TeamCompletion> potential = new IdentityHashMap<>();
        activeTeams.forEach(team -> potential.put(team, TeamCompletion.potential(this, team)));
        return LockoutWinner.isGuaranteed(
                scoreWinner,
                activeTeams,
                team -> team.completion().count(),
                team -> potential.get(team).count(),
                team -> getSettings().game().winCondition().won(potential.get(team), cardSize())
        );
    }

    public long nextCompletionSequence() {
        completionSequence += 1;
        return completionSequence;
    }
    
    private void setWin(Team team) {
        running = false;
        teamWon = true;
        winningTeam = team.color;
        if (level != null) {
            NeoForge.EVENT_BUS.post(new BongoWinEvent(this, level, team));
        }
        ranUntil = System.currentTimeMillis();
        playersInTcMode.clear();
        setDirty();
    }

    public long runningSince() {
        return runningSince;
    }

    public long ranUntil() {
        return ranUntil;
    }

    public void setChanged(boolean suppressBingoSync) {
        super.setDirty();
        if (level != null && !suppressBingoSync) {
            BongoMod.getNetwork().updateBongo(level);
        }
    }

    public boolean toggleTeamChat(Player player) {
        return toggleTeamChat(player.getGameProfile().getId());
    }

    public boolean toggleTeamChat(UUID uid) {
        if (playersInTcMode.contains(uid)) {
            playersInTcMode.remove(uid);
            setDirty();
            return false;
        } else {
            playersInTcMode.add(uid);
            setDirty();
            return true;
        }
    }

    public boolean teamChat(Player player) {
        return teamChat(player.getGameProfile().getId());
    }

    public boolean teamChat(UUID uid) {
        return playersInTcMode.contains(uid);
    }

    @Override
    public void setDirty() {
        this.setChanged(false);
    }

    public void setTasks(List<Task> tasks) {
        if (tasks.size() != taskCount()) {
            throw new IllegalArgumentException("Expected " + taskCount() + " tasks, got " + tasks.size());
        }
        for (int i = 0; i < taskCount(); i++) {
            items.set(i, tasks.get(i));
            if (level != null) {
                tasks.get(i).sync(level.getServer(), null);
            }
        }
        updateTooltipPredicate();
        setChanged(true);
        if (level != null) {
            BongoMod.getNetwork().updateBongo(level, BongoMessageType.CREATE);
        }
    }

    private void updateTooltipPredicate() {
        if (level == null) {
            // We cache the predicates to reduce lag
            List<Predicate<ItemStack>> predicates = this.items.stream()
                    .flatMap(Task::highlight)
                    .flatMap(Highlight::asItem)
                    .map(Highlight.Item::predicate)
                    .toList();
            tooltipPredicate = stack -> {
                for (Predicate<ItemStack> predicate : predicates) {
                    if (predicate.test(stack))
                        return true;
                }
                return false;
            };
        }
    }

    public <T> Stream<T> getElementsOf(TaskType<T> type) {
        return items.stream().flatMap(task -> task.getElement(type).stream());
    }

    public boolean isTooltipStack(ItemStack stack) {
        if (tooltipPredicate == null) {
            updateTooltipPredicate();
        }
        return !stack.isEmpty() && tooltipPredicate.test(stack);
    }
    
    public void updateMentions(UUID player) {
        if (this.level != null) {
            ServerPlayer entity = this.level.getServer().getPlayerList().getPlayer(player);
            if (entity != null) {
                updateMentions(entity);
            }
        }
    }
    
    public void updateMentions(ServerPlayer player) {
    }
    
    public long runningUntil() {
        return runningUntil;
    }
    
    public int tasksForWin() {
        return taskAmountOutOfTime;
    }

    public int cardSize() {
        return getSettings().game().size();
    }

    public int taskCount() {
        return items.size();
    }

    private void resizeCard(int size) {
        int target = size * size;
        while (items.size() < target) items.add(Task.EMPTY);
        while (items.size() > target) items.remove(items.size() - 1);
    }
}
