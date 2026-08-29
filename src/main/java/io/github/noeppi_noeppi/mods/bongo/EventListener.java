package io.github.noeppi_noeppi.mods.bongo;

import io.github.noeppi_noeppi.mods.bongo.config.ClientConfig;
import io.github.noeppi_noeppi.mods.bongo.data.Team;
import io.github.noeppi_noeppi.mods.bongo.data.settings.GameSettings;
import io.github.noeppi_noeppi.mods.bongo.data.task.GameTasks;
import io.github.noeppi_noeppi.mods.bongo.network.BongoMessageType;
import io.github.noeppi_noeppi.mods.bongo.task.*;
import io.github.noeppi_noeppi.mods.bongo.util.StatAndValue;
import io.github.noeppi_noeppi.mods.bongo.util.TagWithCount;
import io.github.noeppi_noeppi.mods.bongo.util.Util;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.stats.ServerStatsCounter;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.ServerChatEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.AdvancementEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;

import javax.annotation.Nonnull;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

public class EventListener {

    @SubscribeEvent(priority = EventPriority.LOW) // We need to run after JEA
    public void playerJoin(PlayerEvent.PlayerLoggedInEvent event) {
        BongoMod.getNetwork().updateBongo(event.getEntity());
        Level level = event.getEntity().getCommandSenderWorld();
        if (!level.isClientSide && level instanceof ServerLevel && event.getEntity() instanceof ServerPlayer) {
            Bongo bongo = Bongo.get(level);
            if (bongo.running() && bongo.getSettings().server().preventJoiningDuringGame()) {
                boolean playerFound = false;
                for (Team team : bongo.getTeams()) {
                    if (team.hasPlayer(event.getEntity())) {
                        playerFound = true;
                    }
                }
                if (!playerFound && !event.getEntity().hasPermissions(2)) {
                    ((ServerPlayer) event.getEntity()).connection.disconnect(Component.translatable("bongo.disconnect"));
                    return;
                }
            }
            for (Task task : bongo.tasks()) {
                if (task != null)
                    task.sync(level.getServer(), (ServerPlayer) event.getEntity());
            }
            BongoMod.getNetwork().updateBongo(event.getEntity(), BongoMessageType.FORCE);
        }
    }

    @SubscribeEvent
    public void playerChangeDim(PlayerEvent.PlayerChangedDimensionEvent event) {
        BongoMod.getNetwork().updateBongo(event.getEntity());
    }

    @SubscribeEvent
    public void advancementGrant(AdvancementEvent.AdvancementEarnEvent event) {
        Level level = event.getEntity().getCommandSenderWorld();
        if (!level.isClientSide) {
            Bongo.get(level).checkCompleted(TaskTypeAdvancement.INSTANCE, event.getEntity(), event.getAdvancement().id());
        }
    }

    @SubscribeEvent
    public void potionAdd(MobEffectEvent.Added event) {
        if (event.getEntity() instanceof Player player) {
            Level level = player.getCommandSenderWorld();
            if (!level.isClientSide) {
                Bongo.get(level).checkCompleted(TaskTypeEffect.INSTANCE, player, event.getEffectInstance().getEffect().value());
            }
        }
    }

    @SubscribeEvent
    public void playerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (!player.getCommandSenderWorld().isClientSide && player.tickCount % 20 == 0 && player instanceof ServerPlayer) {
            Bongo bongo = Bongo.get(player.level());
            if (bongo.canCompleteTasks(player)) {
                Map<ItemStack, Integer> stacks = new HashMap<>();
                bongo.getElementsOf(TaskTypeItem.INSTANCE)
                        .forEach(stack -> stacks.put(stack, 0));
                
                Map<TagWithCount, Integer> tags = new HashMap<>();
                bongo.getElementsOf(TaskTypeTag.INSTANCE)
                        .forEach(tag -> tags.put(tag, 0));
                
                for (ItemStack stack : player.getInventory().items) {
                    if (!stack.isEmpty()) {
                        for (Map.Entry<ItemStack, Integer> entry : stacks.entrySet()) {
                            ItemStack test = entry.getKey();
                            if (ItemStack.isSameItem(stack, test) && Util.matchesComponents(test, stack)) {
                                entry.setValue(entry.getValue() + stack.getCount());
                            }
                        }
                        for (Map.Entry<TagWithCount, Integer> entry : tags.entrySet()) {
                            if (entry.getKey().contains(stack.getItem())) {
                                entry.setValue(entry.getValue() + stack.getCount());
                            }
                        }
                    }
                }
                
                stacks.forEach((stack, count) -> {
                    ItemStack test = stack.copy();
                    test.setCount(count);
                    bongo.checkCompleted(TaskTypeItem.INSTANCE, player, test);
                });
                
                tags.forEach((tag, count) -> bongo.checkCompleted(TaskTypeTag.INSTANCE, player, tag.withCount(count)));
                
                // This is a bit hacky but it works
                try {
                    ResourceLocation biomeKey = player.level().registryAccess().registryOrThrow(Registries.BIOME).getKey(player.level().getBiome(player.blockPosition()).value());
                    bongo.checkCompleted(TaskTypeBiome.INSTANCE, player, biomeKey);
                } catch (Exception e) {
                    // In case of unbound values
                    e.printStackTrace();
                }
                
                if (bongo.getSettings().game().keepFoodAndAir()) {
                    player.getFoodData().setFoodLevel(20);
                    player.setAirSupply(player.getMaxAirSupply());
                }

                ServerStatsCounter mgr = ((ServerPlayer) player).serverLevel().getServer().getPlayerList().getPlayerStats(player);
                bongo.getElementsOf(TaskTypeStat.INSTANCE)
                        .map(value -> new StatAndValue(value.stat(), mgr.getValue(value.stat())))
                        .forEach(value -> bongo.checkCompleted(TaskTypeStat.INSTANCE, player, value));
            }
        }
    }

    @SubscribeEvent
    public void serverStart(ServerStartedEvent event) {
        GameTasks.validateAllTasks(event.getServer());
    }
    
    @SubscribeEvent
    public void resourcesReload(AddReloadListenerEvent event) {
        event.addListener(new SimplePreparableReloadListener<>() {
            
            @Nonnull
            @Override
            protected Object prepare(@Nonnull ResourceManager resourceManager, @Nonnull ProfilerFiller profiler) {
                return new Object();
            }

            @Override
            protected void apply(@Nonnull Object object, @Nonnull ResourceManager resourceManager, @Nonnull ProfilerFiller profiler) {
                try {
                    GameTasks.loadGameTasks(resourceManager);
                    GameSettings.loadGameSettings(resourceManager);
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
            }
        });
    }
    
    @SubscribeEvent
    public void resourcesReloaded(OnDatapackSyncEvent event) {
        if (event.getPlayer() == null) {
            GameTasks.validateAllTasks(event.getPlayerList().getServer());
        }
    }

    @SubscribeEvent
    public void damage(LivingIncomingDamageEvent event) {
        handleCommonDamageEvent(event, event.getSource(), () -> event.setAmount(0));
    }

    private void handleCommonDamageEvent(LivingEvent event, DamageSource source, Runnable setDamageToZero) {
        if (!event.getEntity().level().isClientSide && event.getEntity() instanceof Player player && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            Bongo bongo = Bongo.get(player.level());
            Team team = bongo.getTeam(player);
            if (bongo.running() && team != null) {
                if (source.getEntity() instanceof Player damageSourcePlayer) {
                    if (!bongo.getSettings().game().pvp()) {
                        cancelDamage(event, player, source, setDamageToZero);
                    } else if (team.hasPlayer(damageSourcePlayer)) {
                        if (!bongo.getSettings().game().friendlyFire()) {
                            cancelDamage(event, player, source, setDamageToZero);
                        }
                    }
                } else if (bongo.getSettings().game().invulnerable()) {
                    cancelDamage(event, player, source, setDamageToZero);
                }
            }
        }
    }

    private static void cancelDamage(LivingEvent event, Player player, DamageSource source, Runnable setDamageToZero) {
        if (player.isDamageSourceBlocked(source)) {
            setDamageToZero.run();
        } else {
            if (event instanceof LivingIncomingDamageEvent incomingDamageEvent) {
                incomingDamageEvent.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    @OnlyIn(Dist.CLIENT)
    public void addTooltip(ItemTooltipEvent event) {
        if (ClientConfig.addItemTooltips.get()) {
            ItemStack stack = event.getItemStack();
            if (stack.isEmpty() || event.getEntity() == null)
                return;
            Bongo bongo = Bongo.get(event.getEntity().level());
            if (bongo.active() && bongo.isTooltipStack(stack)) {
                event.getToolTip().add(Util.REQUIRED_ITEM);
            }
        }
    }

    @SubscribeEvent
    public void playerName(PlayerEvent.NameFormat event) {
        Player player = event.getEntity();
        Bongo bongo = Bongo.get(player.level());
        if (bongo.active()) {
            Team team = bongo.getTeam(player);
            if (team != null) {
                Component tc = event.getDisplayname();
                if (tc instanceof MutableComponent) {
                    tc = ((MutableComponent) tc).withStyle(team.getFormatting());
                } else {
                    tc = Component.literal(event.getEntity().getScoreboardName()).withStyle(team.getFormatting());
                }
                event.setDisplayname(tc);
            }
        }
    }
    
    @SubscribeEvent
    public void tablistName(PlayerEvent.TabListNameFormat event) {
        Player player = event.getEntity();
        Bongo bongo = Bongo.get(player.level());
        if (bongo.active()) {
            Team team = bongo.getTeam(player);
            if (team != null) {
                Component tc = event.getDisplayName();
                if (tc instanceof MutableComponent) {
                    tc = ((MutableComponent) tc).withStyle(team.getFormatting());
                } else {
                    tc = Component.literal(event.getEntity().getScoreboardName()).withStyle(team.getFormatting());
                }
                event.setDisplayName(tc);
            }
        }
    }

    @SubscribeEvent
    public void entityDie(LivingDeathEvent event) {
        if (event.getSource().getEntity() instanceof Player player) {
            Bongo bongo = Bongo.get(player.level());
            bongo.checkCompleted(TaskTypeEntity.INSTANCE, player, event.getEntity().getType());
        }
        if (event.getEntity() instanceof Player player && !event.getEntity().level().isClientSide) {
            Bongo bongo = Bongo.get(player.level());
            Util.handleTaskLocking(bongo, player);
        }
    }

    @SubscribeEvent
    public void serverChat(ServerChatEvent event) {
        if (event.getPlayer() != null) {
            Bongo bongo = Bongo.get(event.getPlayer().level());
            if (bongo.teamChat(event.getPlayer())) {
                Team team = bongo.getTeam(event.getPlayer());
                if (team != null) {
                    event.setCanceled(true);
                    MutableComponent tc = Component.literal("[");
                    tc.append(team.getName());
                    tc.append(Component.literal("] ").withStyle(ChatFormatting.RESET));
                    tc.append(event.getMessage());
                    Util.broadcastTeam(event.getPlayer().level(), team, tc);
                }
            }
        }
    }
}
