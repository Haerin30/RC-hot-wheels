package com.rchotwheels.event;

import com.rchotwheels.block.BattlePodiumBlockEntity;
import com.rchotwheels.entity.MilitaryVariant;
import com.rchotwheels.entity.RcMilitaryEntity;
import com.rchotwheels.item.RcControllerItem;
import com.rchotwheels.network.BattleHudPayload;
import com.rchotwheels.network.BattleLobbyActionPayload;
import com.rchotwheels.network.BattleLobbySyncPayload;
import com.rchotwheels.network.RcAutoControlPayload;
import com.rchotwheels.registry.ModEntities;
import com.rchotwheels.registry.ModItems;
import com.rchotwheels.registry.ModVillagers;
import com.rchotwheels.world.BattleArenaLayout;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages RC Military Battle Setup Popups, Multiplayer Battle Lobbies (up to 8 players),
 * and Live 4-Life Tank & SPAA Combat Events triggered via the RC Battle Organizer villager!
 */
public final class BattleEventManager {
    public static final int MAX_LOBBY_PLAYERS = 8;
    private static final int COUNTDOWN_TICKS = 60; // 3 seconds
    private static final int MAX_BATTLE_TICKS = 20 * 240; // 4 minutes
    private static final int LOBBY_IDLE_TIMEOUT = 20 * 300;

    private static final class LobbyMember {
        final UUID playerUuid;
        String playerName;
        boolean ready;

        LobbyMember(UUID playerUuid, String playerName, boolean ready) {
            this.playerUuid = playerUuid;
            this.playerName = playerName;
            this.ready = ready;
        }
    }

    private static final class BattleLobby {
        final ServerLevel level;
        final UUID organizerUuid;
        final String arenaName;
        UUID hostUuid;
        BattleMode mode = BattleMode.SKIRMISH_AI;
        final LinkedHashMap<UUID, LobbyMember> members = new LinkedHashMap<>();
        final Set<UUID> viewers = new HashSet<>();
        int idleTicks = 0;

        BattleLobby(ServerLevel level, UUID organizerUuid, String arenaName, UUID hostUuid) {
            this.level = level;
            this.organizerUuid = organizerUuid;
            this.arenaName = arenaName;
            this.hostUuid = hostUuid;
        }
    }

    private static final class Combatant {
        final @Nullable UUID playerUuid;
        final UUID vehicleUuid;
        final String name;
        final MilitaryVariant variant;
        int patrolIdx;
        int kills = 0;
        boolean knockedOut = false;
        int eliminationOrder = 0; // higher = survived longer

        Combatant(@Nullable UUID playerUuid, UUID vehicleUuid, String name, MilitaryVariant variant, int patrolIdx) {
            this.playerUuid = playerUuid;
            this.vehicleUuid = vehicleUuid;
            this.name = name;
            this.variant = variant;
            this.patrolIdx = patrolIdx;
        }

        boolean isHuman() {
            return playerUuid != null;
        }
    }

    private static final class ActiveBattle {
        final ServerLevel level;
        final UUID organizerUuid;
        final UUID hostUuid;
        final BlockPos arenaCenter;
        final List<Vec3> patrolPoints;
        final List<Combatant> combatants;
        int countdownTicks = COUNTDOWN_TICKS;
        int elapsedTicks = 0;
        int eliminationsSoFar = 0;

        ActiveBattle(ServerLevel level, UUID organizerUuid, UUID hostUuid, BlockPos arenaCenter,
                     List<Vec3> patrolPoints, List<Combatant> combatants) {
            this.level = level;
            this.organizerUuid = organizerUuid;
            this.hostUuid = hostUuid;
            this.arenaCenter = arenaCenter;
            this.patrolPoints = patrolPoints;
            this.combatants = combatants;
        }

        List<Combatant> humans() {
            List<Combatant> out = new ArrayList<>();
            for (Combatant c : combatants) {
                if (c.isHuman()) out.add(c);
            }
            return out;
        }

        @Nullable Combatant findHuman(UUID pid) {
            for (Combatant c : combatants) {
                if (pid.equals(c.playerUuid)) return c;
            }
            return null;
        }

        @Nullable Combatant findByVehicle(UUID vid) {
            for (Combatant c : combatants) {
                if (vid.equals(c.vehicleUuid)) return c;
            }
            return null;
        }
    }

    private static final class BattleFireworks {
        final ServerLevel level;
        final List<Vec3> spots;
        int ticksRemaining = 100;
        int wave = 0;

        BattleFireworks(ServerLevel level, List<Vec3> spots) {
            this.level = level;
            this.spots = spots;
        }
    }

    private static final Map<UUID, BattleLobby> LOBBIES = new ConcurrentHashMap<>();
    private static final Map<UUID, ActiveBattle> ACTIVE_BATTLES = new ConcurrentHashMap<>();
    private static final List<BattleFireworks> FIREWORKS = new ArrayList<>();

    private BattleEventManager() {}

    public static boolean isBattleActiveNear(ServerLevel level, BlockPos center) {
        for (ActiveBattle b : ACTIVE_BATTLES.values()) {
            if (b.level == level && b.arenaCenter.distSqr(center) <= 90.0 * 90.0) {
                return true;
            }
        }
        return false;
    }

    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getLevel().isClientSide) return;
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!(event.getTarget() instanceof Villager villager)) return;
        if (villager.getVillagerData().getProfession() != ModVillagers.BATTLE_ORGANIZER.get()) return;

        UUID orgUuid = villager.getUUID();
        ActiveBattle playerBattle = findBattleForPlayer(player.getUUID());
        ActiveBattle orgBattle = ACTIVE_BATTLES.get(orgUuid);

        if (player.isShiftKeyDown()) {
            if (playerBattle != null && (player.getUUID().equals(playerBattle.hostUuid) || playerBattle.humans().size() <= 1)) {
                cancelBattle(playerBattle, true);
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.SUCCESS);
                return;
            }
            BattleLobby lobby = LOBBIES.get(orgUuid);
            if (lobby != null && player.getUUID().equals(lobby.hostUuid)) {
                closeLobby(lobby, Component.translatable("message.rchotwheels.battle_lobby_cancelled").withStyle(ChatFormatting.GRAY));
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.SUCCESS);
            }
            return;
        }

        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);

        if (playerBattle != null || orgBattle != null) {
            player.displayClientMessage(
                    Component.translatable("message.rchotwheels.battle_already_active").withStyle(ChatFormatting.YELLOW),
                    true
            );
            return;
        }

        openOrJoinLobby(player, villager);
    }

    private static void openOrJoinLobby(ServerPlayer player, Villager organizer) {
        ServerLevel level = player.serverLevel();
        UUID orgUuid = organizer.getUUID();
        BattleLobby lobby = LOBBIES.get(orgUuid);

        if (lobby == null) {
            removeFromOtherLobbies(player.getUUID(), orgUuid);
            BattlePodiumBlockEntity podium = findNearbyPodium(level, organizer);
            String arenaName = (podium != null && podium.hasArenaData()) ? "Military Battleground (57x57)" : "Custom Battleground";
            lobby = new BattleLobby(level, orgUuid, arenaName, player.getUUID());
            boolean hasVeh = findPlayerMilitary(level, player, Set.of()) != null;
            lobby.members.put(player.getUUID(), new LobbyMember(player.getUUID(), player.getGameProfile().getName(), hasVeh));
            lobby.viewers.add(player.getUUID());
            LOBBIES.put(orgUuid, lobby);

            level.playSound(null, organizer.blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 0.9F, 1.0F);
            Component announce = Component.translatable(
                    "message.rchotwheels.battle_lobby_opened",
                    player.getGameProfile().getName()
            ).withStyle(ChatFormatting.GREEN);
            for (ServerPlayer nearby : level.getPlayers(p -> !p.getUUID().equals(player.getUUID())
                    && p.distanceToSqr(organizer) <= 72.0 * 72.0)) {
                nearby.sendSystemMessage(announce);
            }
            syncLobbyToAll(lobby, "");
        } else {
            lobby.idleTicks = 0;
            lobby.viewers.add(player.getUUID());
            LobbyMember m = lobby.members.get(player.getUUID());
            if (m != null) {
                m.playerName = player.getGameProfile().getName();
                if (findPlayerMilitary(level, player, Set.of()) == null) m.ready = false;
            }
            syncLobbyToPlayer(lobby, player, "");
        }
    }

    public static void handleLobbyAction(ServerPlayer player, UUID orgUuid, int actionId) {
        BattleLobby lobby = LOBBIES.get(orgUuid);
        if (lobby == null) {
            PacketDistributor.sendToPlayer(player, BattleLobbySyncPayload.closed(orgUuid));
            return;
        }
        lobby.idleTicks = 0;
        UUID pid = player.getUUID();
        boolean isHost = pid.equals(lobby.hostUuid);

        switch (actionId) {
            case BattleLobbyActionPayload.ACTION_CLOSE_VIEW -> lobby.viewers.remove(pid);
            case BattleLobbyActionPayload.ACTION_JOIN -> {
                if (findBattleForPlayer(pid) != null) {
                    syncLobbyToPlayer(lobby, player, "Already in an active battle!");
                    return;
                }
                if (lobby.members.containsKey(pid)) {
                    syncLobbyToPlayer(lobby, player, "");
                    return;
                }
                if (lobby.members.size() >= MAX_LOBBY_PLAYERS) {
                    syncLobbyToPlayer(lobby, player, "Battle lobby is full (8/8)!");
                    return;
                }
                removeFromOtherLobbies(pid, orgUuid);
                boolean hasVeh = findPlayerMilitary(lobby.level, player, Set.of()) != null;
                lobby.members.put(pid, new LobbyMember(pid, player.getGameProfile().getName(), hasVeh));
                lobby.viewers.add(pid);
                syncLobbyToAll(lobby, "");
                if (!hasVeh) syncLobbyToPlayer(lobby, player, "Deploy & pair an RC Tank or SPAA first!");
            }
            case BattleLobbyActionPayload.ACTION_LEAVE -> {
                lobby.members.remove(pid);
                lobby.viewers.remove(pid);
                PacketDistributor.sendToPlayer(player, BattleLobbySyncPayload.closed(orgUuid));
                if (lobby.members.isEmpty()) {
                    closeLobby(lobby, null);
                } else {
                    if (isHost) lobby.hostUuid = lobby.members.keySet().iterator().next();
                    syncLobbyToAll(lobby, "");
                }
            }
            case BattleLobbyActionPayload.ACTION_TOGGLE_READY -> {
                LobbyMember m = lobby.members.get(pid);
                if (m == null) return;
                boolean hasVeh = findPlayerMilitary(lobby.level, player, Set.of()) != null;
                if (!m.ready && !hasVeh) {
                    syncLobbyToPlayer(lobby, player, "Deploy & pair an RC Tank or SPAA first!");
                    return;
                }
                m.ready = !m.ready;
                syncLobbyToAll(lobby, "");
            }
            case BattleLobbyActionPayload.ACTION_MODE_NEXT -> {
                if (!isHost) return;
                lobby.mode = lobby.mode.next();
                syncLobbyToAll(lobby, "");
            }
            case BattleLobbyActionPayload.ACTION_MODE_PREV -> {
                if (!isHost) return;
                lobby.mode = lobby.mode.prev();
                syncLobbyToAll(lobby, "");
            }
            case BattleLobbyActionPayload.ACTION_CANCEL_LOBBY -> {
                if (!isHost) return;
                closeLobby(lobby, Component.translatable("message.rchotwheels.battle_lobby_cancelled").withStyle(ChatFormatting.GRAY));
            }
            case BattleLobbyActionPayload.ACTION_START_BATTLE -> {
                if (!isHost) return;
                tryStartBattle(lobby, player);
            }
            default -> {}
        }
    }

    private static void tryStartBattle(BattleLobby lobby, ServerPlayer host) {
        ServerLevel level = lobby.level;
        Entity orgEnt = level.getEntity(lobby.organizerUuid);
        if (!(orgEnt instanceof Villager organizer) || organizer.isRemoved()) {
            closeLobby(lobby, null);
            return;
        }

        record Entry(ServerPlayer player, RcMilitaryEntity vehicle) {}
        List<Entry> entries = new ArrayList<>();
        Set<UUID> claimed = new HashSet<>();

        for (LobbyMember m : lobby.members.values()) {
            if (lobby.mode.isSoloOnly() && !m.playerUuid.equals(lobby.hostUuid)) continue;
            ServerPlayer sp = getPlayer(level, m.playerUuid);
            if (sp == null) continue;
            RcMilitaryEntity veh = findPlayerMilitary(level, sp, claimed);
            if (veh == null) {
                if (m.playerUuid.equals(lobby.hostUuid)) {
                    syncLobbyToPlayer(lobby, host, "Deploy & pair an RC Tank or SPAA first!");
                    return;
                }
                continue;
            }
            if (!m.playerUuid.equals(lobby.hostUuid) && !m.ready) {
                syncLobbyToPlayer(lobby, host, "Waiting for " + sp.getGameProfile().getName() + " to Ready Up!");
                return;
            }
            claimed.add(veh.getUUID());
            entries.add(new Entry(sp, veh));
        }

        if (entries.size() < lobby.mode.getMinPlayers()) {
            String msg = lobby.mode == BattleMode.MULTIPLAYER_PVP
                    ? "Multiplayer PvP needs 2+ commanders with Tanks/SPAAs!"
                    : "Need at least 1 commander with a Tank/SPAA!";
            syncLobbyToPlayer(lobby, host, msg);
            return;
        }

        // Close lobby screen for all viewers
        LOBBIES.remove(lobby.organizerUuid);
        for (UUID vid : lobby.viewers) {
            ServerPlayer vp = getPlayer(level, vid);
            if (vp != null) PacketDistributor.sendToPlayer(vp, BattleLobbySyncPayload.closed(lobby.organizerUuid));
        }

        BattlePodiumBlockEntity podium = findNearbyPodium(level, organizer);
        BlockPos center = (podium != null && podium.hasArenaData()) ? podium.getArenaCenter() : organizer.blockPosition();
        Direction facing = (podium != null && podium.hasArenaData()) ? podium.getArenaFacing() : organizer.getDirection();
        List<Vec3> spawns = BattleArenaLayout.getBattleSpawnPoints(center, facing);
        List<Vec3> patrol = BattleArenaLayout.getPatrolPoints(center, facing);

        List<Combatant> combatants = new ArrayList<>();
        int slot = 0;

        for (Entry ep : entries) {
            Vec3 sp = spawns.get(slot % spawns.size());
            float yaw = (float) (Math.atan2(-(center.getX() + 0.5 - sp.x), (center.getZ() + 0.5 - sp.z)) * (180.0 / Math.PI));
            ep.vehicle().placeOnBattleSpawn(sp, yaw);
            ep.vehicle().setInOfficialBattle(true);
            ep.vehicle().setBattleFrozen(true);
            combatants.add(new Combatant(
                    ep.player().getUUID(),
                    ep.vehicle().getUUID(),
                    ep.player().getGameProfile().getName(),
                    ep.vehicle().getVariant(),
                    slot % patrol.size()
            ));
            slot++;
        }

        // Spawn AI Military rivals (Tanks & SPAAs!) to fill to 4 combatants in Skirmish / Solo Survival
        if (lobby.mode.fillsWithAi() && combatants.size() < 4) {
            int aiCount = 4 - combatants.size();
            MilitaryVariant[] pool = MilitaryVariant.values();
            String[] aiNames = {"Alpha-1", "Bravo-2", "Viper-3", "Hammer-4"};
            for (int i = 0; i < aiCount; i++) {
                RcMilitaryEntity ai = ModEntities.RC_MILITARY.get().create(level);
                if (ai == null) continue;
                MilitaryVariant mv = pool[(slot + i) % pool.length];
                Vec3 sp = spawns.get(slot % spawns.size());
                float yaw = (float) (Math.atan2(-(center.getX() + 0.5 - sp.x), (center.getZ() + 0.5 - sp.z)) * (180.0 / Math.PI));

                ai.setVariant(mv);
                ai.setAiControlled(true);
                ai.setInOfficialBattle(true);
                ai.setCustomName(Component.literal(aiNames[i % aiNames.length]).withStyle(mv.getColor()));
                ai.setCustomNameVisible(true);
                ai.placeOnBattleSpawn(sp, yaw);
                ai.setBattleFrozen(true);
                level.addFreshEntity(ai);

                combatants.add(new Combatant(null, ai.getUUID(), aiNames[i % aiNames.length], mv, (slot * 2) % patrol.size()));
                slot++;
            }
        }

        ActiveBattle battle = new ActiveBattle(level, lobby.organizerUuid, lobby.hostUuid, center, patrol, combatants);
        ACTIVE_BATTLES.put(lobby.organizerUuid, battle);
        pushHudToHumans(battle);
        for (Combatant h : battle.humans()) {
            ServerPlayer sp = getPlayer(level, h.playerUuid);
            RcMilitaryEntity veh = getVehicle(level, h.vehicleUuid);
            if (sp != null && veh != null) {
                PacketDistributor.sendToPlayer(sp, new RcAutoControlPayload(veh.getId(), true, true));
            }
        }
        level.playSound(null, organizer.blockPosition(), SoundEvents.VILLAGER_CELEBRATE, SoundSource.NEUTRAL, 0.95F, 1.0F);
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        tickFireworks();
        tickLobbies();
        if (ACTIVE_BATTLES.isEmpty()) return;

        Iterator<Map.Entry<UUID, ActiveBattle>> it = ACTIVE_BATTLES.entrySet().iterator();
        while (it.hasNext()) {
            ActiveBattle battle = it.next().getValue();
            if (!tickBattle(battle)) {
                cleanupBattle(battle);
                clearHudForHumans(battle);
                it.remove();
            }
        }
    }

    private static boolean tickBattle(ActiveBattle battle) {
        ServerLevel level = battle.level;

        // Countdown phase
        if (battle.countdownTicks > 0) {
            if (battle.countdownTicks == 60 || battle.countdownTicks == 40 || battle.countdownTicks == 20) {
                int num = battle.countdownTicks / 20;
                float pitch = 0.75F + (3 - num) * 0.22F;
                for (Combatant h : battle.humans()) {
                    ServerPlayer sp = getPlayer(level, h.playerUuid);
                    if (sp != null) {
                        level.playSound(null, sp.blockPosition(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 0.9F, pitch);
                        sp.displayClientMessage(Component.literal("BATTLE IN " + num + "...").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), true);
                    }
                }
                pushHudToHumans(battle);
            }
            battle.countdownTicks--;
            if (battle.countdownTicks == 0) {
                for (Combatant c : battle.combatants) {
                    RcMilitaryEntity v = getVehicle(level, c.vehicleUuid);
                    if (v != null) v.setBattleFrozen(false);
                }
                for (Combatant h : battle.humans()) {
                    ServerPlayer sp = getPlayer(level, h.playerUuid);
                    if (sp != null) {
                        level.playSound(null, sp.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.7F, 1.5F);
                        sp.displayClientMessage(Component.literal("FIGHT!! (4 LIVES)").withStyle(ChatFormatting.RED, ChatFormatting.BOLD), true);
                    }
                }
                FIREWORKS.add(new BattleFireworks(level, battle.patrolPoints));
                pushHudToHumans(battle);
            }
            return true;
        }

        battle.elapsedTicks++;
        if (battle.elapsedTicks > MAX_BATTLE_TICKS) {
            finishBattle(battle);
            return false;
        }

        int aliveTotal = 0;
        int aliveHumans = 0;
        for (Combatant c : battle.combatants) {
            RcMilitaryEntity v = getVehicle(level, c.vehicleUuid);
            boolean ko = (v == null || v.isKnockedOut());
            if (ko && !c.knockedOut) {
                c.knockedOut = true;
                battle.eliminationsSoFar++;
                c.eliminationOrder = battle.eliminationsSoFar;
                if (v != null && v.getLastHitByVehicleUuid() != null) {
                    Combatant killer = battle.findByVehicle(v.getLastHitByVehicleUuid());
                    if (killer != null) killer.kills++;
                }
                Component koMsg = Component.translatable("message.rchotwheels.battle_ko", c.name).withStyle(ChatFormatting.RED);
                for (Combatant h : battle.humans()) {
                    ServerPlayer sp = getPlayer(level, h.playerUuid);
                    if (sp != null) sp.sendSystemMessage(koMsg);
                }
            }
            if (!c.knockedOut) {
                aliveTotal++;
                if (c.isHuman()) aliveHumans++;
            }
        }

        // Drive & shoot AI Tanks / SPAAs!
        int patrolCount = battle.patrolPoints.size();
        for (Combatant c : battle.combatants) {
            if (c.isHuman() || c.knockedOut) continue;
            RcMilitaryEntity v = getVehicle(level, c.vehicleUuid);
            if (v == null) continue;

            Vec3 goal = battle.patrolPoints.get(Math.floorMod(c.patrolIdx, patrolCount));
            if (Math.hypot(v.getX() - goal.x, v.getZ() - goal.z) < 5.0) {
                c.patrolIdx = (c.patrolIdx + 1) % patrolCount;
                goal = battle.patrolPoints.get(c.patrolIdx);
            }

            // Pick nearest living enemy vehicle
            RcMilitaryEntity target = null;
            double bestDist = Double.MAX_VALUE;
            for (Combatant other : battle.combatants) {
                if (other == c || other.knockedOut) continue;
                RcMilitaryEntity ov = getVehicle(level, other.vehicleUuid);
                if (ov == null) continue;
                double d2 = v.distanceToSqr(ov);
                if (d2 < bestDist) {
                    bestDist = d2;
                    target = ov;
                }
            }
            BattlePodiumBlockEntity.driveAndFightAi(v, goal, target);
        }

        // End battle if <= 1 combatant survives OR all human commanders are knocked out!
        if (aliveTotal <= 1 || aliveHumans == 0) {
            finishBattle(battle);
            return false;
        }

        if (battle.elapsedTicks % 4 == 0) {
            pushHudToHumans(battle);
        }
        return true;
    }

    private static void finishBattle(ActiveBattle battle) {
        List<Combatant> ranked = new ArrayList<>(battle.combatants);
        ranked.sort((a, b) -> {
            if (a.knockedOut != b.knockedOut) return a.knockedOut ? 1 : -1;
            if (!a.knockedOut) {
                RcMilitaryEntity va = getVehicle(battle.level, a.vehicleUuid);
                RcMilitaryEntity vb = getVehicle(battle.level, b.vehicleUuid);
                int la = va != null ? va.getArmorPips() : 0;
                int lb = vb != null ? vb.getArmorPips() : 0;
                if (la != lb) return Integer.compare(lb, la);
            } else if (a.eliminationOrder != b.eliminationOrder) {
                return Integer.compare(b.eliminationOrder, a.eliminationOrder);
            }
            return Integer.compare(b.kills, a.kills);
        });

        for (int i = 0; i < ranked.size(); i++) {
            Combatant c = ranked.get(i);
            if (!c.isHuman()) continue;
            ServerPlayer sp = getPlayer(battle.level, c.playerUuid);
            if (sp == null) continue;

            int rank = i + 1;
            int emeralds = switch (rank) {
                case 1 -> 12;
                case 2 -> 6;
                case 3 -> 3;
                default -> 1;
            };
            ItemStack prize = new ItemStack(Items.EMERALD, emeralds);
            if (!sp.getInventory().add(prize)) sp.drop(prize, false);

            ItemStack trophy = switch (rank) {
                case 1 -> new ItemStack(ModItems.DIAMOND_TROPHY.get(), 1);
                case 2 -> new ItemStack(ModItems.GOLD_TROPHY.get(), 1);
                case 3 -> new ItemStack(ModItems.BRONZE_TROPHY.get(), 1);
                default -> ItemStack.EMPTY;
            };
            if (!trophy.isEmpty() && !sp.getInventory().add(trophy)) sp.drop(trophy, false);

            ChatFormatting col = rank == 1 ? ChatFormatting.AQUA : (rank == 2 ? ChatFormatting.YELLOW : ChatFormatting.GOLD);
            String ord = switch (rank) {
                case 1 -> "1st";
                case 2 -> "2nd";
                case 3 -> "3rd";
                default -> rank + "th";
            };
            String msg = !trophy.isEmpty()
                    ? "BATTLE COMPLETE! " + sp.getGameProfile().getName() + " finished " + ord + " (" + c.kills + " KOs) — Won " + emeralds + " Emeralds + " + trophy.getHoverName().getString() + "!"
                    : "BATTLE COMPLETE! " + sp.getGameProfile().getName() + " finished " + ord + " (" + c.kills + " KOs) — Won " + emeralds + " Emeralds!";
            sp.sendSystemMessage(Component.literal(msg).withStyle(col, ChatFormatting.BOLD));
            sp.displayClientMessage(Component.literal(ord + " PLACE! (" + c.kills + " KOs) +" + emeralds + " Emeralds!").withStyle(col, ChatFormatting.BOLD), true);
            battle.level.playSound(null, sp.blockPosition(),
                    rank == 1 ? SoundEvents.UI_TOAST_CHALLENGE_COMPLETE : SoundEvents.PLAYER_LEVELUP,
                    SoundSource.PLAYERS, 0.95F, 1.1F);
        }

        FIREWORKS.add(new BattleFireworks(battle.level, battle.patrolPoints));
    }

    private static void pushHudToHumans(ActiveBattle battle) {
        int alive = 0;
        for (Combatant c : battle.combatants) {
            if (!c.knockedOut) alive++;
        }
        for (Combatant h : battle.humans()) {
            ServerPlayer sp = getPlayer(battle.level, h.playerUuid);
            if (sp == null) continue;
            List<BattleHudPayload.CombatantEntry> list = new ArrayList<>(battle.combatants.size());
            for (Combatant c : battle.combatants) {
                RcMilitaryEntity v = getVehicle(battle.level, c.vehicleUuid);
                int lives = (v != null && !c.knockedOut) ? v.getLivesRemaining() : 0;
                list.add(new BattleHudPayload.CombatantEntry(c.name, c.variant.getId(), lives, c.kills, c == h));
            }
            PacketDistributor.sendToPlayer(sp, new BattleHudPayload(
                    true, battle.countdownTicks, battle.elapsedTicks, alive, battle.combatants.size(), list
            ));
        }
    }

    private static void clearHudForHumans(ActiveBattle battle) {
        for (Combatant h : battle.humans()) {
            ServerPlayer sp = getPlayer(battle.level, h.playerUuid);
            if (sp != null) {
                PacketDistributor.sendToPlayer(sp, BattleHudPayload.inactive());
                PacketDistributor.sendToPlayer(sp, new RcAutoControlPayload(-1, false, false));
            }
        }
    }

    private static void cancelBattle(ActiveBattle battle, boolean notify) {
        cleanupBattle(battle);
        ACTIVE_BATTLES.remove(battle.organizerUuid);
        for (Combatant h : battle.humans()) {
            ServerPlayer sp = getPlayer(battle.level, h.playerUuid);
            if (sp != null) {
                PacketDistributor.sendToPlayer(sp, BattleHudPayload.inactive());
                PacketDistributor.sendToPlayer(sp, new RcAutoControlPayload(-1, false, false));
                if (notify) {
                    sp.displayClientMessage(Component.translatable("message.rchotwheels.battle_cancelled").withStyle(ChatFormatting.GRAY), true);
                }
            }
        }
    }

    private static void cleanupBattle(ActiveBattle battle) {
        for (Combatant c : battle.combatants) {
            RcMilitaryEntity v = getVehicle(battle.level, c.vehicleUuid);
            if (v == null) continue;
            v.setBattleFrozen(false);
            v.setInOfficialBattle(false);
            if (!c.isHuman() && v.isAiControlled()) {
                battle.level.sendParticles(ParticleTypes.POOF, v.getX(), v.getY() + 0.35, v.getZ(), 8, 0.25, 0.15, 0.25, 0.04);
                v.discard();
            } else {
                // Repair player's Tank/SPAA cleanly back to 4/4 lives after the match!
                v.resetToFullLives();
            }
        }
    }

    private static void tickLobbies() {
        for (BattleLobby lobby : new ArrayList<>(LOBBIES.values())) {
            lobby.idleTicks++;
            Entity org = lobby.level.getEntity(lobby.organizerUuid);
            if (!(org instanceof Villager v) || v.isRemoved() || lobby.idleTicks > LOBBY_IDLE_TIMEOUT) {
                closeLobby(lobby, null);
                continue;
            }
            if (lobby.idleTicks % 40 == 0) {
                boolean changed = lobby.members.entrySet().removeIf(e -> getPlayer(lobby.level, e.getKey()) == null);
                if (lobby.members.isEmpty()) {
                    closeLobby(lobby, null);
                    continue;
                }
                if (changed && !lobby.members.containsKey(lobby.hostUuid)) {
                    lobby.hostUuid = lobby.members.keySet().iterator().next();
                }
                if (!lobby.viewers.isEmpty()) syncLobbyToAll(lobby, "");
            }
        }
    }

    private static void tickFireworks() {
        Iterator<BattleFireworks> it = FIREWORKS.iterator();
        while (it.hasNext()) {
            BattleFireworks fw = it.next();
            if (fw.ticksRemaining <= 0 || fw.spots.isEmpty()) {
                it.remove();
                continue;
            }
            if (fw.ticksRemaining % 5 == 0) {
                for (int r = 0; r < 2; r++) {
                    Vec3 spot = fw.spots.get((fw.wave * 2 + r) % fw.spots.size());
                    ItemStack stack = new ItemStack(Items.FIREWORK_ROCKET);
                    FireworkExplosion exp = new FireworkExplosion(
                            FireworkExplosion.Shape.LARGE_BALL,
                            IntList.of(0x52D017, 0xFFD700),
                            IntList.of(0xFFFFFF, 0xFF6A00),
                            true, true
                    );
                    stack.set(DataComponents.FIREWORKS, new Fireworks(1 + (r % 2), List.of(exp)));
                    fw.level.addFreshEntity(new FireworkRocketEntity(fw.level, spot.x, spot.y + 3.5, spot.z, stack));
                }
                fw.wave++;
            }
            fw.ticksRemaining--;
        }
    }

    private static void syncLobbyToAll(BattleLobby lobby, String hint) {
        Iterator<UUID> it = lobby.viewers.iterator();
        while (it.hasNext()) {
            ServerPlayer sp = getPlayer(lobby.level, it.next());
            if (sp == null) {
                it.remove();
                continue;
            }
            syncLobbyToPlayer(lobby, sp, hint);
        }
    }

    private static void syncLobbyToPlayer(BattleLobby lobby, ServerPlayer viewer, String hint) {
        List<BattleLobbySyncPayload.LobbyEntry> roster = new ArrayList<>();
        Set<UUID> claimed = new HashSet<>();
        for (LobbyMember m : lobby.members.values()) {
            ServerPlayer sp = getPlayer(lobby.level, m.playerUuid);
            RcMilitaryEntity veh = sp != null ? findPlayerMilitary(lobby.level, sp, claimed) : null;
            boolean hasVeh = veh != null;
            if (veh != null) claimed.add(veh.getUUID());
            else m.ready = false;
            roster.add(new BattleLobbySyncPayload.LobbyEntry(
                    m.playerUuid,
                    sp != null ? sp.getGameProfile().getName() : m.playerName,
                    hasVeh ? veh.getVariant().getId() : MilitaryVariant.ABRAMS_TANK.getId(),
                    hasVeh,
                    m.ready,
                    m.playerUuid.equals(lobby.hostUuid)
            ));
        }
        UUID vid = viewer.getUUID();
        LobbyMember self = lobby.members.get(vid);
        boolean viewerHasVeh = findPlayerMilitary(lobby.level, viewer, Set.of()) != null;
        PacketDistributor.sendToPlayer(viewer, new BattleLobbySyncPayload(
                true, lobby.organizerUuid, lobby.arenaName, lobby.mode.getId(),
                vid.equals(lobby.hostUuid), self != null, self != null && self.ready,
                viewerHasVeh, hint == null ? "" : hint, roster
        ));
    }

    private static void closeLobby(BattleLobby lobby, @Nullable Component msg) {
        LOBBIES.remove(lobby.organizerUuid);
        Set<UUID> all = new HashSet<>(lobby.viewers);
        all.addAll(lobby.members.keySet());
        for (UUID uid : all) {
            ServerPlayer sp = getPlayer(lobby.level, uid);
            if (sp != null) {
                PacketDistributor.sendToPlayer(sp, BattleLobbySyncPayload.closed(lobby.organizerUuid));
                if (msg != null) sp.displayClientMessage(msg, true);
            }
        }
    }

    private static void removeFromOtherLobbies(UUID pid, @Nullable UUID keepOrg) {
        for (BattleLobby lobby : new ArrayList<>(LOBBIES.values())) {
            if (lobby.organizerUuid.equals(keepOrg)) continue;
            boolean removed = lobby.members.remove(pid) != null;
            lobby.viewers.remove(pid);
            if (removed) {
                if (lobby.members.isEmpty()) closeLobby(lobby, null);
                else {
                    if (pid.equals(lobby.hostUuid)) lobby.hostUuid = lobby.members.keySet().iterator().next();
                    syncLobbyToAll(lobby, "");
                }
            }
        }
    }

    private static @Nullable RcMilitaryEntity findPlayerMilitary(ServerLevel level, ServerPlayer player, Set<UUID> excluded) {
        for (ItemStack stack : List.of(player.getMainHandItem(), player.getOffhandItem())) {
            RcMilitaryEntity m = RcControllerItem.findLinkedMilitary(level, player, stack);
            if (m != null && !m.isAiControlled() && !excluded.contains(m.getUUID())) return m;
        }
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack inv = player.getInventory().getItem(i);
            if (inv.getItem() instanceof RcControllerItem) {
                RcMilitaryEntity m = RcControllerItem.findLinkedMilitary(level, player, inv);
                if (m != null && !m.isAiControlled() && !excluded.contains(m.getUUID())) return m;
            }
        }
        AABB box = player.getBoundingBox().inflate(80.0);
        return level.getEntitiesOfClass(RcMilitaryEntity.class, box,
                        m -> !m.isRemoved() && !m.isAiControlled() && !excluded.contains(m.getUUID()))
                .stream()
                .min(Comparator
                        .comparing((RcMilitaryEntity m) -> !player.getUUID().equals(m.getOwnerUuid()))
                        .thenComparingDouble(m -> m.distanceToSqr(player)))
                .orElse(null);
    }

    private static @Nullable BattlePodiumBlockEntity findNearbyPodium(ServerLevel level, Villager organizer) {
        Optional<GlobalPos> jobSite = organizer.getBrain().getMemory(MemoryModuleType.JOB_SITE);
        if (jobSite.isPresent() && jobSite.get().dimension().equals(level.dimension())) {
            BlockEntity be = level.getBlockEntity(jobSite.get().pos());
            if (be instanceof BattlePodiumBlockEntity p) return p;
        }
        BlockPos o = organizer.blockPosition();
        for (BlockPos p : BlockPos.betweenClosed(o.offset(-12, -4, -12), o.offset(12, 4, 12))) {
            if (level.getBlockEntity(p) instanceof BattlePodiumBlockEntity pod) return pod;
        }
        return null;
    }

    public static boolean isPlayerInBattleWith(UUID playerUuid, UUID vehicleUuid) {
        ActiveBattle b = findBattleForPlayer(playerUuid);
        if (b == null) return false;
        Combatant h = b.findHuman(playerUuid);
        return h != null && vehicleUuid.equals(h.vehicleUuid);
    }

    private static @Nullable ActiveBattle findBattleForPlayer(UUID pid) {
        for (ActiveBattle b : ACTIVE_BATTLES.values()) {
            if (b.findHuman(pid) != null) return b;
        }
        return null;
    }

    private static @Nullable RcMilitaryEntity getVehicle(ServerLevel level, UUID id) {
        Entity e = level.getEntity(id);
        return (e instanceof RcMilitaryEntity m && !m.isRemoved()) ? m : null;
    }

    private static @Nullable ServerPlayer getPlayer(ServerLevel level, @Nullable UUID id) {
        if (id == null) return null;
        Entity e = level.getEntity(id);
        return (e instanceof ServerPlayer sp && !sp.isRemoved()) ? sp : null;
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        handleLeave(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onDimChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        handleLeave(event.getEntity().getUUID());
    }

    private static void handleLeave(UUID pid) {
        removeFromOtherLobbies(pid, null);
        ActiveBattle b = findBattleForPlayer(pid);
        if (b != null) {
            Combatant h = b.findHuman(pid);
            if (h != null) {
                RcMilitaryEntity v = getVehicle(b.level, h.vehicleUuid);
                if (v != null) {
                    v.setBattleFrozen(false);
                    v.setInOfficialBattle(false);
                    v.resetToFullLives();
                }
                b.combatants.remove(h);
            }
            if (b.humans().isEmpty()) {
                cleanupBattle(b);
                ACTIVE_BATTLES.remove(b.organizerUuid);
            }
        }
    }
}
