package com.rchotwheels.event;

import com.rchotwheels.block.RacePodiumBlockEntity;
import com.rchotwheels.entity.CarVariant;
import com.rchotwheels.entity.RcCarEntity;
import com.rchotwheels.item.RcControllerItem;
import com.rchotwheels.network.RaceHudPayload;
import com.rchotwheels.network.RaceLobbyActionPayload;
import com.rchotwheels.network.RaceLobbySyncPayload;
import com.rchotwheels.network.RcAutoControlPayload;
import com.rchotwheels.registry.ModEntities;
import com.rchotwheels.registry.ModItems;
import com.rchotwheels.registry.ModVillagers;
import com.rchotwheels.world.ArenaType;
import com.rchotwheels.world.GrandPrixArenaLayout;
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
import net.minecraft.util.Mth;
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
 * Manages Race Setup Popups, Multiplayer Race Lobbies, and Live Multi-Player / AI Grand Prix Races
 * triggered via an RC Race Organizer villager!
 * Features selectable modes (Grand Prix vs AI, Multiplayer PvP, Solo Time Trial), 1-10 lap selection,
 * live multiplayer lobby sync, 3-2-1-GO countdown, 5-second arena-wide fireworks, personalized racing HUDs,
 * and Emerald + 3D Trophy (Bronze / Gold / Diamond) podium payouts!
 */
public final class RaceEventManager {
    public static final int MIN_LAPS = 1;
    public static final int MAX_LAPS = 10;
    public static final int DEFAULT_LAPS = 3;
    public static final int MAX_LOBBY_PLAYERS = 8;

    private static final int COUNTDOWN_TICKS = 60; // 3 seconds
    private static final int POST_FINISH_GRACE_TICKS = 20 * 20; // 20s window for other human racers to finish
    private static final int LOBBY_IDLE_TIMEOUT_TICKS = 20 * 300; // 5 minutes idle timeout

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

    private static final class RaceLobby {
        final ServerLevel level;
        final UUID organizerUuid;
        final String arenaName;
        UUID hostUuid;
        RaceMode mode = RaceMode.GRAND_PRIX;
        int laps = DEFAULT_LAPS;
        final LinkedHashMap<UUID, LobbyMember> members = new LinkedHashMap<>();
        final Set<UUID> viewers = new HashSet<>();
        int idleTicks = 0;

        RaceLobby(ServerLevel level, UUID organizerUuid, String arenaName, UUID hostUuid) {
            this.level = level;
            this.organizerUuid = organizerUuid;
            this.arenaName = arenaName;
            this.hostUuid = hostUuid;
        }
    }

    private static final class RacerState {
        final @Nullable UUID playerUuid; // null for AI rival cars
        final UUID carUuid;
        final String displayName;
        final CarVariant variant;
        final float aiSkill;
        final float laneOffset;
        int lap = 1;
        int nextWaypoint = 1;
        boolean finished = false;
        boolean rewarded = false;
        int finishTick = Integer.MAX_VALUE;
        int finalRank = 0;

        RacerState(@Nullable UUID playerUuid, UUID carUuid, String displayName, CarVariant variant, float aiSkill, float laneOffset) {
            this.playerUuid = playerUuid;
            this.carUuid = carUuid;
            this.displayName = displayName;
            this.variant = variant;
            this.aiSkill = aiSkill;
            this.laneOffset = laneOffset;
        }

        boolean isHuman() {
            return this.playerUuid != null;
        }

        double progressScore(Vec3 carPos, List<Vec3> waypoints) {
            if (this.finished) {
                return 1_000_000.0 - this.finishTick;
            }
            Vec3 target = waypoints.get(this.nextWaypoint);
            double dist = Math.hypot(carPos.x - target.x, carPos.z - target.z);
            int completedWaypoints = (this.nextWaypoint == 0) ? waypoints.size() : this.nextWaypoint;
            return (this.lap * 10_000.0) + (completedWaypoints * 200.0) - dist;
        }

        int computeCompletionPercent(int totalWaypoints, int totalLaps) {
            if (this.finished) {
                return 100;
            }
            int wpInLap = (this.nextWaypoint == 0) ? totalWaypoints : Math.max(0, this.nextWaypoint - 1);
            int totalSteps = Math.max(1, totalLaps * totalWaypoints);
            int doneSteps = (this.lap - 1) * totalWaypoints + wpInLap;
            return Mth.clamp((int) Math.round((doneSteps * 100.0) / totalSteps), 0, 99);
        }
    }

    private static final class ActiveRace {
        final ServerLevel level;
        final UUID organizerUuid;
        final UUID hostUuid;
        final RaceMode mode;
        final int totalLaps;
        final int maxRaceTicks;
        final List<Vec3> waypoints;
        final double checkpointRadius;
        final List<RacerState> allRacers;
        int countdownTicks = COUNTDOWN_TICKS;
        int elapsedRaceTicks = 0;
        int finishedHumanCount = 0;
        int postFinishTicksRemaining = -1;
        boolean grandFinaleTriggered = false;

        ActiveRace(ServerLevel level, UUID organizerUuid, UUID hostUuid, RaceMode mode, int totalLaps,
                   List<Vec3> waypoints, double checkpointRadius, List<RacerState> allRacers) {
            this.level = level;
            this.organizerUuid = organizerUuid;
            this.hostUuid = hostUuid;
            this.mode = mode;
            this.totalLaps = totalLaps;
            this.maxRaceTicks = 20 * (60 * totalLaps + 60);
            this.waypoints = waypoints;
            this.checkpointRadius = checkpointRadius;
            this.allRacers = allRacers;
        }

        List<RacerState> humanRacers() {
            List<RacerState> humans = new ArrayList<>();
            for (RacerState r : allRacers) {
                if (r.isHuman()) {
                    humans.add(r);
                }
            }
            return humans;
        }

        @Nullable RacerState findHuman(UUID playerUuid) {
            for (RacerState r : allRacers) {
                if (playerUuid.equals(r.playerUuid)) {
                    return r;
                }
            }
            return null;
        }
    }

    private static final class FireworkShow {
        final ServerLevel level;
        final List<Vec3> spots;
        final boolean grandFinale;
        int ticksRemaining = 100; // Full 5-second arena-wide firework show!
        int waveIndex = 0;

        FireworkShow(ServerLevel level, List<Vec3> spots, boolean grandFinale) {
            this.level = level;
            this.spots = spots;
            this.grandFinale = grandFinale;
        }
    }

    private static final Map<UUID, RaceLobby> LOBBIES_BY_ORGANIZER = new ConcurrentHashMap<>();
    private static final Map<UUID, ActiveRace> ACTIVE_RACES_BY_ORGANIZER = new ConcurrentHashMap<>();
    private static final List<FireworkShow> ACTIVE_FIREWORK_SHOWS = new ArrayList<>();

    private RaceEventManager() {}

    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getLevel().isClientSide) {
            return;
        }
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (!(event.getTarget() instanceof Villager villager)) {
            return;
        }
        if (villager.getVillagerData().getProfession() != ModVillagers.RACE_ORGANIZER.get()) {
            return;
        }

        UUID organizerUuid = villager.getUUID();
        ActiveRace playerRace = findActiveRaceForPlayer(player.getUUID());
        ActiveRace organizerRace = ACTIVE_RACES_BY_ORGANIZER.get(organizerUuid);

        // Sneak + Right-Click: Cancel active race / hosted lobby, OR open Race Organizer trade menu if idle!
        if (player.isShiftKeyDown()) {
            if (playerRace != null && (player.getUUID().equals(playerRace.hostUuid) || playerRace.humanRacers().size() <= 1)) {
                cancelRace(playerRace, true);
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.SUCCESS);
                return;
            }
            RaceLobby hostedLobby = LOBBIES_BY_ORGANIZER.get(organizerUuid);
            if (hostedLobby != null && player.getUUID().equals(hostedLobby.hostUuid)) {
                closeLobby(hostedLobby, Component.translatable("message.rchotwheels.lobby_cancelled").withStyle(ChatFormatting.GRAY));
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.SUCCESS);
            }
            return;
        }

        // Normal Right-Click: Open the Race Setup & Multiplayer Lobby popup!
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);

        if (playerRace != null || organizerRace != null) {
            player.displayClientMessage(
                    Component.translatable("message.rchotwheels.race_already_active").withStyle(ChatFormatting.YELLOW),
                    true
            );
            return;
        }

        openOrJoinLobbyPopup(player, villager);
    }

    private static void openOrJoinLobbyPopup(ServerPlayer player, Villager organizer) {
        ServerLevel level = player.serverLevel();
        UUID organizerUuid = organizer.getUUID();
        RaceLobby lobby = LOBBIES_BY_ORGANIZER.get(organizerUuid);

        if (lobby == null) {
            // Remove player from any previous lobby they were in at a different organizer
            removePlayerFromOtherLobbies(player.getUUID(), organizerUuid);

            String arenaName = resolveArenaDisplayName(level, organizer);
            lobby = new RaceLobby(level, organizerUuid, arenaName, player.getUUID());
            boolean hostHasCar = findPlayerCar(level, player) != null;
            lobby.members.put(player.getUUID(), new LobbyMember(player.getUUID(), player.getGameProfile().getName(), hostHasCar));
            lobby.viewers.add(player.getUUID());
            LOBBIES_BY_ORGANIZER.put(organizerUuid, lobby);

            level.playSound(null, organizer.blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 0.9F, 1.1F);

            // Announce to nearby multiplayer friends so they know they can right-click the Organizer to join!
            Component announce = Component.translatable(
                    "message.rchotwheels.lobby_opened_broadcast",
                    player.getGameProfile().getName(),
                    arenaName
            ).withStyle(ChatFormatting.GOLD);
            for (ServerPlayer nearby : level.getPlayers(p -> !p.getUUID().equals(player.getUUID())
                    && p.distanceToSqr(organizer) <= 72.0 * 72.0)) {
                nearby.sendSystemMessage(announce);
            }
            syncLobbyToAllViewers(lobby, "");
        } else {
            lobby.idleTicks = 0;
            lobby.viewers.add(player.getUUID());
            // Refresh member display name & auto-ready check for existing members
            LobbyMember existing = lobby.members.get(player.getUUID());
            if (existing != null) {
                existing.playerName = player.getGameProfile().getName();
                if (findPlayerCar(level, player) == null) {
                    existing.ready = false;
                }
            }
            level.playSound(null, organizer.blockPosition(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.5F, 1.15F);
            syncLobbyToPlayer(lobby, player, "");
        }
    }

    public static void handleLobbyAction(ServerPlayer player, UUID organizerUuid, int actionId) {
        RaceLobby lobby = LOBBIES_BY_ORGANIZER.get(organizerUuid);
        if (lobby == null) {
            PacketDistributor.sendToPlayer(player, RaceLobbySyncPayload.closed(organizerUuid));
            return;
        }
        lobby.idleTicks = 0;
        UUID pid = player.getUUID();
        boolean isHost = pid.equals(lobby.hostUuid);

        switch (actionId) {
            case RaceLobbyActionPayload.ACTION_CLOSE_VIEW -> {
                lobby.viewers.remove(pid);
            }
            case RaceLobbyActionPayload.ACTION_JOIN -> {
                if (findActiveRaceForPlayer(pid) != null) {
                    syncLobbyToPlayer(lobby, player, "You are already in an active race!");
                    return;
                }
                if (lobby.members.containsKey(pid)) {
                    syncLobbyToPlayer(lobby, player, "");
                    return;
                }
                if (lobby.members.size() >= MAX_LOBBY_PLAYERS) {
                    syncLobbyToPlayer(lobby, player, "Lobby is full (8/8 racers)!");
                    return;
                }
                removePlayerFromOtherLobbies(pid, organizerUuid);
                boolean hasCar = findPlayerCar(lobby.level, player) != null;
                lobby.members.put(pid, new LobbyMember(pid, player.getGameProfile().getName(), hasCar));
                lobby.viewers.add(pid);
                lobby.level.playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.7F, 1.3F);
                String hint = hasCar ? "" : "Place & pair an RC Car before racing!";
                syncLobbyToAllViewers(lobby, "");
                if (!hint.isEmpty()) {
                    syncLobbyToPlayer(lobby, player, hint);
                }
            }
            case RaceLobbyActionPayload.ACTION_LEAVE -> {
                lobby.members.remove(pid);
                lobby.viewers.remove(pid);
                PacketDistributor.sendToPlayer(player, RaceLobbySyncPayload.closed(organizerUuid));
                if (lobby.members.isEmpty()) {
                    closeLobby(lobby, null);
                } else {
                    if (isHost) {
                        // Promote next player in roster to host
                        lobby.hostUuid = lobby.members.keySet().iterator().next();
                    }
                    syncLobbyToAllViewers(lobby, "");
                }
            }
            case RaceLobbyActionPayload.ACTION_TOGGLE_READY -> {
                LobbyMember member = lobby.members.get(pid);
                if (member == null) {
                    return;
                }
                boolean hasCar = findPlayerCar(lobby.level, player) != null;
                if (!member.ready && !hasCar) {
                    syncLobbyToPlayer(lobby, player, "Place & pair an RC Car first!");
                    return;
                }
                member.ready = !member.ready;
                lobby.level.playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_PLING.value(),
                        SoundSource.PLAYERS, 0.55F, member.ready ? 1.4F : 0.85F);
                syncLobbyToAllViewers(lobby, "");
            }
            case RaceLobbyActionPayload.ACTION_MODE_NEXT -> {
                if (!isHost) return;
                lobby.mode = lobby.mode.next();
                syncLobbyToAllViewers(lobby, "");
            }
            case RaceLobbyActionPayload.ACTION_MODE_PREV -> {
                if (!isHost) return;
                lobby.mode = lobby.mode.prev();
                syncLobbyToAllViewers(lobby, "");
            }
            case RaceLobbyActionPayload.ACTION_LAPS_INC -> {
                if (!isHost) return;
                lobby.laps = Mth.clamp(lobby.laps + 1, MIN_LAPS, MAX_LAPS);
                syncLobbyToAllViewers(lobby, "");
            }
            case RaceLobbyActionPayload.ACTION_LAPS_DEC -> {
                if (!isHost) return;
                lobby.laps = Mth.clamp(lobby.laps - 1, MIN_LAPS, MAX_LAPS);
                syncLobbyToAllViewers(lobby, "");
            }
            case RaceLobbyActionPayload.ACTION_CANCEL_LOBBY -> {
                if (!isHost) return;
                closeLobby(lobby, Component.translatable("message.rchotwheels.lobby_cancelled").withStyle(ChatFormatting.GRAY));
            }
            case RaceLobbyActionPayload.ACTION_START_RACE -> {
                if (!isHost) return;
                tryStartRaceFromLobby(lobby, player);
            }
            default -> {}
        }
    }

    private static void tryStartRaceFromLobby(RaceLobby lobby, ServerPlayer host) {
        ServerLevel level = lobby.level;
        Entity orgEntity = level.getEntity(lobby.organizerUuid);
        if (!(orgEntity instanceof Villager organizer) || organizer.isRemoved()) {
            closeLobby(lobby, Component.literal("Race Organizer is no longer available.").withStyle(ChatFormatting.RED));
            return;
        }
        if (ACTIVE_RACES_BY_ORGANIZER.containsKey(lobby.organizerUuid)) {
            syncLobbyToPlayer(lobby, host, "A race is already running in this arena!");
            return;
        }

        // Gather eligible human racers with distinct RC Cars
        record EntryPair(ServerPlayer player, RcCarEntity car) {}
        List<EntryPair> entries = new ArrayList<>();
        Set<UUID> claimedCars = new HashSet<>();

        for (LobbyMember m : lobby.members.values()) {
            if (lobby.mode.isSoloOnly() && !m.playerUuid.equals(lobby.hostUuid)) {
                continue;
            }
            Entity pe = level.getEntity(m.playerUuid);
            if (!(pe instanceof ServerPlayer sp) || sp.isRemoved()) {
                continue;
            }
            RcCarEntity car = findPlayerCar(level, sp, claimedCars);
            if (car == null) {
                if (m.playerUuid.equals(lobby.hostUuid)) {
                    syncLobbyToPlayer(lobby, host, "Place & pair your RC Car first!");
                    level.playSound(null, organizer.blockPosition(), SoundEvents.VILLAGER_NO, SoundSource.NEUTRAL, 0.9F, 1.0F);
                    return;
                }
                continue;
            }
            if (!m.playerUuid.equals(lobby.hostUuid) && !m.ready) {
                syncLobbyToPlayer(lobby, host, "Waiting for " + sp.getGameProfile().getName() + " to click Ready!");
                return;
            }
            claimedCars.add(car.getUUID());
            entries.add(new EntryPair(sp, car));
        }

        if (entries.size() < lobby.mode.getMinPlayers()) {
            String msg = (lobby.mode == RaceMode.MULTIPLAYER_VERSUS)
                    ? "Multiplayer PvP needs at least 2 players with RC Cars!"
                    : "Need at least 1 player with an RC Car to start!";
            syncLobbyToPlayer(lobby, host, msg);
            level.playSound(null, organizer.blockPosition(), SoundEvents.VILLAGER_NO, SoundSource.NEUTRAL, 0.9F, 1.0F);
            return;
        }

        // Close lobby screen for every viewer and launch!
        LOBBIES_BY_ORGANIZER.remove(lobby.organizerUuid);
        for (UUID viewerId : lobby.viewers) {
            Entity ve = level.getEntity(viewerId);
            if (ve instanceof ServerPlayer vp) {
                PacketDistributor.sendToPlayer(vp, RaceLobbySyncPayload.closed(lobby.organizerUuid));
            }
        }

        // Resolve arena circuit waypoints
        RacePodiumBlockEntity podium = findNearbyPodium(level, organizer);
        List<Vec3> waypoints;
        double checkpointRadius;
        if (podium != null && podium.hasArenaData() && podium.getArenaType() != null) {
            ArenaType type = podium.getArenaType();
            waypoints = type.getRaceWaypoints(podium.getArenaCenter(), podium.getArenaFacing());
            checkpointRadius = (type == ArenaType.MEGA_CIRCUIT) ? 8.5 : 6.8;
        } else {
            waypoints = buildFallbackOval(organizer.blockPosition(), organizer.getDirection());
            checkpointRadius = 6.5;
        }

        Vec3 startLine = waypoints.get(0);
        Vec3 firstTarget = waypoints.get(1);
        double dirX = firstTarget.x - startLine.x;
        double dirZ = firstTarget.z - startLine.z;
        double dirLen = Math.max(0.001, Math.hypot(dirX, dirZ));
        dirX /= dirLen;
        dirZ /= dirLen;
        double rightX = -dirZ;
        double rightZ = dirX;
        float startYaw = (float) (Mth.atan2(-dirX, dirZ) * Mth.RAD_TO_DEG);

        List<RacerState> allRacers = new ArrayList<>();
        int gridSlot = 0;

        // Place all human players onto the staggered 2x2 F1 starting grid
        for (EntryPair ep : entries) {
            Vec3 gridPos = computeGridPos(startLine, dirX, dirZ, rightX, rightZ, gridSlot);
            ep.car().placeOnStartingGrid(gridPos, startYaw);
            ep.car().setInRaceMode(true);
            ep.car().setRaceFrozen(true);

            allRacers.add(new RacerState(
                    ep.player().getUUID(),
                    ep.car().getUUID(),
                    ep.player().getGameProfile().getName(),
                    ep.car().getVariant(),
                    1.0F,
                    0.0F
            ));
            gridSlot++;
        }

        // Fill remaining slots up to 4 with AI rivals in Grand Prix mode!
        if (lobby.mode.fillsWithAi() && allRacers.size() < 4) {
            int aiNeeded = 4 - allRacers.size();
            CarVariant hostVariant = entries.get(0).car().getVariant();
            CarVariant[] aiPool = buildRivalLineup(hostVariant);
            float[] aiSkills = {0.78F, 0.85F, 0.91F};
            float[] laneOffsets = {-1.1F, 0.0F, 1.1F};

            for (int i = 0; i < aiNeeded; i++) {
                RcCarEntity aiCar = ModEntities.RC_CAR.get().create(level);
                if (aiCar == null) {
                    continue;
                }
                CarVariant rivalVariant = aiPool[i % aiPool.length];
                String aiLabel = formatShortName(rivalVariant);
                aiCar.setVariant(rivalVariant);
                aiCar.setAiRacer(true);
                aiCar.setCustomName(Component.literal(aiLabel).withStyle(rivalVariant.getRarityColor()));
                aiCar.setCustomNameVisible(true);

                Vec3 spawnPos = computeGridPos(startLine, dirX, dirZ, rightX, rightZ, gridSlot);
                aiCar.placeOnStartingGrid(spawnPos, startYaw);
                aiCar.setInRaceMode(true);
                aiCar.setRaceFrozen(true);
                level.addFreshEntity(aiCar);

                allRacers.add(new RacerState(
                        null,
                        aiCar.getUUID(),
                        aiLabel,
                        rivalVariant,
                        aiSkills[i % aiSkills.length],
                        laneOffsets[i % laneOffsets.length]
                ));
                gridSlot++;
            }
        }

        ActiveRace newRace = new ActiveRace(
                level, lobby.organizerUuid, lobby.hostUuid, lobby.mode, lobby.laps,
                waypoints, checkpointRadius, allRacers
        );
        ACTIVE_RACES_BY_ORGANIZER.put(lobby.organizerUuid, newRace);

        for (RacerState hr : newRace.humanRacers()) {
            ServerPlayer sp = getPlayer(level, hr.playerUuid);
            if (sp != null) {
                sendHudUpdate(sp, hr, newRace);
                RcCarEntity car = getCar(level, hr.carUuid);
                if (car != null) {
                    PacketDistributor.sendToPlayer(sp, new RcAutoControlPayload(car.getId(), true, true));
                }
            }
        }
        level.playSound(null, organizer.blockPosition(), SoundEvents.VILLAGER_CELEBRATE, SoundSource.NEUTRAL, 0.95F, 1.1F);
    }

    private static Vec3 computeGridPos(Vec3 startLine, double dirX, double dirZ, double rightX, double rightZ, int slot) {
        int row = slot / 2;
        double back = -2.0 - (row * 2.4);
        double side = (slot % 2 == 0) ? -1.1 : 1.1;
        return new Vec3(
                startLine.x + dirX * back + rightX * side,
                startLine.y + 0.1,
                startLine.z + dirZ * back + rightZ * side
        );
    }

    private static void syncLobbyToAllViewers(RaceLobby lobby, String hint) {
        Iterator<UUID> it = lobby.viewers.iterator();
        while (it.hasNext()) {
            UUID viewerId = it.next();
            ServerPlayer viewer = getPlayer(lobby.level, viewerId);
            if (viewer == null) {
                it.remove();
                continue;
            }
            syncLobbyToPlayer(lobby, viewer, hint);
        }
    }

    private static void syncLobbyToPlayer(RaceLobby lobby, ServerPlayer viewer, String hint) {
        List<RaceLobbySyncPayload.LobbyPlayerEntry> roster = new ArrayList<>(lobby.members.size());
        Set<UUID> claimed = new HashSet<>();
        for (LobbyMember m : lobby.members.values()) {
            ServerPlayer sp = getPlayer(lobby.level, m.playerUuid);
            RcCarEntity car = (sp != null) ? findPlayerCar(lobby.level, sp, claimed) : null;
            boolean hasCar = car != null;
            if (car != null) {
                claimed.add(car.getUUID());
            } else {
                m.ready = false;
            }
            String variantId = hasCar ? car.getVariant().getId() : CarVariant.FLAME_RUNNER.getId();
            roster.add(new RaceLobbySyncPayload.LobbyPlayerEntry(
                    m.playerUuid,
                    sp != null ? sp.getGameProfile().getName() : m.playerName,
                    variantId,
                    hasCar,
                    m.ready,
                    m.playerUuid.equals(lobby.hostUuid)
            ));
        }

        UUID vid = viewer.getUUID();
        LobbyMember self = lobby.members.get(vid);
        boolean viewerJoined = self != null;
        boolean viewerReady = self != null && self.ready;
        boolean viewerHasCar = findPlayerCar(lobby.level, viewer) != null;

        PacketDistributor.sendToPlayer(viewer, new RaceLobbySyncPayload(
                true,
                lobby.organizerUuid,
                lobby.arenaName,
                lobby.mode.getId(),
                lobby.laps,
                vid.equals(lobby.hostUuid),
                viewerJoined,
                viewerReady,
                viewerHasCar,
                hint == null ? "" : hint,
                roster
        ));
    }

    private static void closeLobby(RaceLobby lobby, @Nullable Component notifyMsg) {
        LOBBIES_BY_ORGANIZER.remove(lobby.organizerUuid);
        Set<UUID> targets = new HashSet<>(lobby.viewers);
        targets.addAll(lobby.members.keySet());
        for (UUID uid : targets) {
            ServerPlayer sp = getPlayer(lobby.level, uid);
            if (sp != null) {
                PacketDistributor.sendToPlayer(sp, RaceLobbySyncPayload.closed(lobby.organizerUuid));
                if (notifyMsg != null) {
                    sp.displayClientMessage(notifyMsg, true);
                }
            }
        }
        lobby.viewers.clear();
        lobby.members.clear();
    }

    private static void removePlayerFromOtherLobbies(UUID playerUuid, @Nullable UUID keepOrganizerUuid) {
        for (RaceLobby lobby : new ArrayList<>(LOBBIES_BY_ORGANIZER.values())) {
            if (lobby.organizerUuid.equals(keepOrganizerUuid)) {
                continue;
            }
            boolean removedMember = lobby.members.remove(playerUuid) != null;
            lobby.viewers.remove(playerUuid);
            if (removedMember) {
                if (lobby.members.isEmpty()) {
                    closeLobby(lobby, null);
                } else {
                    if (playerUuid.equals(lobby.hostUuid)) {
                        lobby.hostUuid = lobby.members.keySet().iterator().next();
                    }
                    syncLobbyToAllViewers(lobby, "");
                }
            }
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (!ACTIVE_FIREWORK_SHOWS.isEmpty()) {
            tickFireworkShows();
        }
        if (!LOBBIES_BY_ORGANIZER.isEmpty()) {
            tickLobbies();
        }
        if (ACTIVE_RACES_BY_ORGANIZER.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<UUID, ActiveRace>> it = ACTIVE_RACES_BY_ORGANIZER.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, ActiveRace> entry = it.next();
            ActiveRace race = entry.getValue();
            if (!tickRace(race)) {
                cleanupRaceEntities(race);
                clearHudForAllHumans(race);
                it.remove();
            }
        }
    }

    private static void tickLobbies() {
        for (RaceLobby lobby : new ArrayList<>(LOBBIES_BY_ORGANIZER.values())) {
            lobby.idleTicks++;
            Entity org = lobby.level.getEntity(lobby.organizerUuid);
            if (!(org instanceof Villager v) || v.isRemoved() || lobby.idleTicks > LOBBY_IDLE_TIMEOUT_TICKS) {
                closeLobby(lobby, Component.translatable("message.rchotwheels.lobby_expired").withStyle(ChatFormatting.GRAY));
                continue;
            }
            // Periodically refresh car/online state every 2 seconds while players have the screen open
            if (lobby.idleTicks % 40 == 0) {
                boolean changed = lobby.members.entrySet().removeIf(e -> getPlayer(lobby.level, e.getKey()) == null);
                if (lobby.members.isEmpty()) {
                    closeLobby(lobby, null);
                    continue;
                }
                if (changed && !lobby.members.containsKey(lobby.hostUuid)) {
                    lobby.hostUuid = lobby.members.keySet().iterator().next();
                }
                if (!lobby.viewers.isEmpty()) {
                    syncLobbyToAllViewers(lobby, "");
                }
            }
        }
    }

    private static void tickFireworkShows() {
        Iterator<FireworkShow> it = ACTIVE_FIREWORK_SHOWS.iterator();
        while (it.hasNext()) {
            FireworkShow show = it.next();
            if (show.ticksRemaining <= 0 || show.spots.isEmpty()) {
                it.remove();
                continue;
            }
            // Launch waves across the entire arena every 5 ticks for a full 5 seconds (100 ticks)!
            if (show.ticksRemaining % 5 == 0) {
                int rocketsPerWave = show.grandFinale ? 3 : 2;
                for (int r = 0; r < rocketsPerWave; r++) {
                    int idx = (show.waveIndex * rocketsPerWave + r) % show.spots.size();
                    Vec3 spot = show.spots.get(idx);
                    spawnSingleFirework(show.level, spot, show.waveIndex + r, show.grandFinale);
                }
                show.waveIndex++;
            }
            show.ticksRemaining--;
        }
    }

    private static boolean tickRace(ActiveRace race) {
        ServerLevel level = race.level;
        List<RacerState> humans = race.humanRacers();

        // Check that at least one human player + car is still active
        int activeHumans = 0;
        for (RacerState hr : humans) {
            ServerPlayer sp = getPlayer(level, hr.playerUuid);
            RcCarEntity car = getCar(level, hr.carUuid);
            if (sp != null && car != null) {
                activeHumans++;
            }
        }
        if (activeHumans == 0) {
            return false;
        }

        // Phase 1: F1 3-2-1-GO! Countdown
        if (race.countdownTicks > 0) {
            if (race.countdownTicks == 60 || race.countdownTicks == 40 || race.countdownTicks == 20) {
                int num = race.countdownTicks / 20;
                float pitch = 0.75F + (3 - num) * 0.22F;
                for (RacerState hr : humans) {
                    ServerPlayer sp = getPlayer(level, hr.playerUuid);
                    RcCarEntity car = getCar(level, hr.carUuid);
                    if (sp != null) {
                        level.playSound(null, sp.blockPosition(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 0.9F, pitch);
                        sendHudUpdate(sp, hr, race);
                    }
                    if (car != null) {
                        level.playSound(null, car.blockPosition(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 0.8F, pitch);
                    }
                }
            }
            race.countdownTicks--;
            if (race.countdownTicks == 0) {
                for (RacerState r : race.allRacers) {
                    RcCarEntity c = getCar(level, r.carUuid);
                    if (c != null) {
                        c.setRaceFrozen(false);
                    }
                }
                for (RacerState hr : humans) {
                    ServerPlayer sp = getPlayer(level, hr.playerUuid);
                    RcCarEntity car = getCar(level, hr.carUuid);
                    if (sp != null) {
                        level.playSound(null, sp.blockPosition(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 1.0F, 1.85F);
                        sendHudUpdate(sp, hr, race);
                    }
                    if (car != null) {
                        level.playSound(null, car.blockPosition(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 1.0F, 1.4F);
                    }
                }
                // Trigger a full 5-second arena-wide fireworks display across the entire circuit!
                startArenaFireworkShow(level, race.waypoints, false);
            }
            return true;
        }

        // Phase 2: Live Race!
        race.elapsedRaceTicks++;
        if (race.elapsedRaceTicks > race.maxRaceTicks) {
            for (RacerState hr : humans) {
                ServerPlayer sp = getPlayer(level, hr.playerUuid);
                if (sp != null) {
                    sp.displayClientMessage(
                            Component.translatable("message.rchotwheels.race_timeout").withStyle(ChatFormatting.RED),
                            true
                    );
                }
            }
            return false;
        }

        // Update AI rival drivers & checkpoint progression for every car
        for (RacerState racer : race.allRacers) {
            RcCarEntity car = getCar(level, racer.carUuid);
            if (car == null) {
                continue;
            }
            if (racer.finished) {
                if (!racer.isHuman()) {
                    car.applyAiInput(0.0F, 0.0F, false, false);
                }
                continue;
            }

            Vec3 target = race.waypoints.get(racer.nextWaypoint);
            if (!racer.isHuman()) {
                driveAiCar(car, racer, target);
            }

            double dist = Math.hypot(car.getX() - target.x, car.getZ() - target.z);
            if (dist <= race.checkpointRadius) {
                ServerPlayer owner = racer.isHuman() ? getPlayer(level, racer.playerUuid) : null;
                advanceCheckpoint(race, racer, owner);
            }
        }

        // Spawn glowing checkpoint guide beacon at each unfinished human racer's next waypoint!
        if (race.elapsedRaceTicks % 5 == 0) {
            Set<Integer> spawnedWps = new HashSet<>();
            for (RacerState hr : humans) {
                if (!hr.finished && spawnedWps.add(hr.nextWaypoint)) {
                    Vec3 nextWp = race.waypoints.get(hr.nextWaypoint);
                    var particle = (hr.nextWaypoint == 0) ? ParticleTypes.END_ROD : ParticleTypes.HAPPY_VILLAGER;
                    level.sendParticles(particle, nextWp.x, nextWp.y + 1.4, nextWp.z, 4, 0.6, 0.8, 0.6, 0.02);
                }
            }
        }

        // Reward any human player who just finished!
        for (RacerState hr : humans) {
            if (hr.finished && !hr.rewarded) {
                hr.rewarded = true;
                race.finishedHumanCount++;
                ServerPlayer sp = getPlayer(level, hr.playerUuid);
                RcCarEntity car = getCar(level, hr.carUuid);
                if (sp != null) {
                    PacketDistributor.sendToPlayer(sp, RaceHudPayload.inactive());
                    PacketDistributor.sendToPlayer(sp, new RcAutoControlPayload(-1, false, false));
                    finishRacerWithRewards(race, hr, sp, car);
                }
                if (race.postFinishTicksRemaining < 0 && humans.size() > 1) {
                    race.postFinishTicksRemaining = POST_FINISH_GRACE_TICKS;
                }
            }
        }

        // Check if all online human players finished
        boolean anyUnfinishedHuman = false;
        for (RacerState hr : humans) {
            if (!hr.finished && getPlayer(level, hr.playerUuid) != null && getCar(level, hr.carUuid) != null) {
                anyUnfinishedHuman = true;
                break;
            }
        }
        if (!anyUnfinishedHuman) {
            return false;
        }

        // Post-first-finisher grace timer for multiplayer races
        if (race.postFinishTicksRemaining > 0) {
            race.postFinishTicksRemaining--;
            if (race.postFinishTicksRemaining == 0) {
                // Award remaining unfinished racers their current standing & wrap up
                for (RacerState hr : humans) {
                    if (!hr.rewarded) {
                        hr.rewarded = true;
                        ServerPlayer sp = getPlayer(level, hr.playerUuid);
                        RcCarEntity car = getCar(level, hr.carUuid);
                        if (sp != null) {
                            PacketDistributor.sendToPlayer(sp, RaceHudPayload.inactive());
                            finishRacerWithRewards(race, hr, sp, car);
                        }
                    }
                }
                return false;
            }
        }

        // Stream crisp personalized live leaderboard, % progress, and timer to each unfinished human racer every 3 ticks!
        if (race.elapsedRaceTicks % 3 == 0) {
            for (RacerState hr : humans) {
                if (!hr.finished) {
                    ServerPlayer sp = getPlayer(level, hr.playerUuid);
                    if (sp != null) {
                        sendHudUpdate(sp, hr, race);
                    }
                }
            }
        }

        return true;
    }

    private static void sendHudUpdate(ServerPlayer player, RacerState self, ActiveRace race) {
        RcCarEntity playerCar = getCar(race.level, self.carUuid);
        Vec3 playerPos = playerCar != null ? playerCar.position() : race.waypoints.get(0);

        List<RacerState> sorted = getSortedStandings(race);

        int playerRank = 1;
        List<RaceHudPayload.RacerEntry> entries = new ArrayList<>(sorted.size());
        for (int i = 0; i < sorted.size(); i++) {
            RacerState r = sorted.get(i);
            int rank = i + 1;
            boolean isSelf = r == self;
            if (isSelf) {
                playerRank = rank;
            }
            int gap = 0;
            if (!isSelf) {
                RcCarEntity c = getCar(race.level, r.carUuid);
                if (c != null) {
                    gap = (int) Math.round(Math.hypot(c.getX() - playerPos.x, c.getZ() - playerPos.z));
                }
            }
            entries.add(new RaceHudPayload.RacerEntry(rank, r.displayName, r.variant.getId(), gap, isSelf));
        }

        int pct = self.computeCompletionPercent(race.waypoints.size(), race.totalLaps);
        PacketDistributor.sendToPlayer(player, new RaceHudPayload(
                true,
                race.countdownTicks,
                self.lap,
                race.totalLaps,
                pct,
                race.elapsedRaceTicks,
                playerRank,
                entries
        ));
    }

    private static List<RacerState> getSortedStandings(ActiveRace race) {
        List<RacerState> sorted = new ArrayList<>(race.allRacers);
        sorted.sort(Comparator.comparingDouble((RacerState r) -> {
            RcCarEntity c = getCar(race.level, r.carUuid);
            Vec3 pos = c != null ? c.position() : race.waypoints.get(0);
            return -r.progressScore(pos, race.waypoints);
        }));
        return sorted;
    }

    private static void driveAiCar(RcCarEntity car, RacerState racer, Vec3 wp) {
        double dx = (wp.x + racer.laneOffset) - car.getX();
        double dz = (wp.z + racer.laneOffset) - car.getZ();
        float desiredYaw = (float) (Mth.atan2(-dx, dz) * Mth.RAD_TO_DEG);
        float yawDiff = Mth.wrapDegrees(desiredYaw - car.getYRot());

        float steer = Mth.clamp(yawDiff / 26.0F, -1.0F, 1.0F);
        boolean drift = Math.abs(yawDiff) > 28.0F && car.getSyncedSpeed() > 0.35F;
        boolean boost = Math.abs(yawDiff) < 12.0F && car.getBoostEnergy() > 50.0F && car.tickCount % 45 < 16;
        float throttle = (Math.abs(yawDiff) > 65.0F) ? 0.55F * racer.aiSkill : racer.aiSkill;

        car.applyAiInput(throttle, steer, drift, boost);
    }

    private static void advanceCheckpoint(ActiveRace race, RacerState racer, @Nullable ServerPlayer player) {
        int wpCount = race.waypoints.size();
        if (racer.nextWaypoint == 0) {
            if (racer.lap >= race.totalLaps) {
                racer.finished = true;
                racer.finishTick = race.elapsedRaceTicks;
                return;
            }
            racer.lap++;
            racer.nextWaypoint = 1;
            if (player != null) {
                String lapMsg = (racer.lap == race.totalLaps)
                        ? "FINAL LAP! (" + race.totalLaps + "/" + race.totalLaps + ")"
                        : "LAP " + racer.lap + "/" + race.totalLaps + "!";
                player.displayClientMessage(Component.literal(lapMsg).withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD), true);
                race.level.playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP,
                        SoundSource.PLAYERS, 0.9F, racer.lap == race.totalLaps ? 1.55F : 1.25F);
            }
        } else {
            racer.nextWaypoint = (racer.nextWaypoint + 1) % wpCount;
        }
    }

    private static void finishRacerWithRewards(ActiveRace race, RacerState racer, ServerPlayer player, @Nullable RcCarEntity playerCar) {
        List<RacerState> sorted = getSortedStandings(race);
        int rank = Math.max(1, sorted.indexOf(racer) + 1);
        racer.finalRank = rank;

        String timeStr = formatTime(racer.finished ? racer.finishTick : race.elapsedRaceTicks);

        if (race.mode == RaceMode.TIME_TRIAL) {
            int emeralds = Math.min(8, 1 + race.totalLaps);
            ItemStack prize = new ItemStack(Items.EMERALD, emeralds);
            if (!player.getInventory().add(prize)) {
                player.drop(prize, false);
            }
            player.sendSystemMessage(Component.translatable(
                    "message.rchotwheels.time_trial_finish",
                    race.totalLaps,
                    timeStr,
                    emeralds
            ).withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
            player.displayClientMessage(
                    Component.literal("TIME TRIAL COMPLETE! (" + timeStr + ") +" + emeralds + " Emeralds!")
                            .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                    true
            );
        } else {
            int emeralds = switch (rank) {
                case 1 -> 12;
                case 2 -> 6;
                case 3 -> 3;
                default -> 1;
            };

            ItemStack prize = new ItemStack(Items.EMERALD, emeralds);
            if (!player.getInventory().add(prize)) {
                player.drop(prize, false);
            }

            // Award placeable 3D Grand Prix Trophy for podium finishes (1st = Diamond, 2nd = Gold, 3rd = Bronze)!
            ItemStack trophy = switch (rank) {
                case 1 -> new ItemStack(ModItems.DIAMOND_TROPHY.get(), 1);
                case 2 -> new ItemStack(ModItems.GOLD_TROPHY.get(), 1);
                case 3 -> new ItemStack(ModItems.BRONZE_TROPHY.get(), 1);
                default -> ItemStack.EMPTY;
            };
            if (!trophy.isEmpty() && !player.getInventory().add(trophy)) {
                player.drop(trophy, false);
            }

            ChatFormatting color = (rank == 1) ? ChatFormatting.AQUA : (rank == 2 ? ChatFormatting.YELLOW : ChatFormatting.GOLD);
            Component broadcastMsg = !trophy.isEmpty()
                    ? Component.translatable(
                            "message.rchotwheels.race_finish_trophy_named",
                            player.getGameProfile().getName(),
                            formatOrdinal(rank),
                            timeStr,
                            emeralds,
                            trophy.getHoverName()
                    ).withStyle(color, ChatFormatting.BOLD)
                    : Component.translatable(
                            "message.rchotwheels.race_finish_named",
                            player.getGameProfile().getName(),
                            formatOrdinal(rank),
                            timeStr,
                            emeralds
                    ).withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD);

            for (RacerState hr : race.humanRacers()) {
                ServerPlayer participant = getPlayer(race.level, hr.playerUuid);
                if (participant != null) {
                    participant.sendSystemMessage(broadcastMsg);
                }
            }

            String actionBar = !trophy.isEmpty()
                    ? formatOrdinal(rank) + " PLACE! (" + timeStr + ") +" + emeralds + " Emeralds + " + trophy.getHoverName().getString() + "!"
                    : formatOrdinal(rank) + " PLACE! (" + timeStr + ") +" + emeralds + " Emeralds!";
            player.displayClientMessage(Component.literal(actionBar).withStyle(color, ChatFormatting.BOLD), true);
        }

        race.level.playSound(null, player.blockPosition(),
                rank == 1 ? SoundEvents.UI_TOAST_CHALLENGE_COMPLETE : SoundEvents.PLAYER_LEVELUP,
                SoundSource.PLAYERS, 0.95F, 1.1F);
        if (playerCar != null) {
            race.level.sendParticles(ParticleTypes.FIREWORK,
                    playerCar.getX(), playerCar.getY() + 1.0, playerCar.getZ(),
                    24, 1.2, 0.8, 1.2, 0.1);
        }

        // Trigger the 5-second grand finale firework show across the entire arena on the first finisher!
        if (!race.grandFinaleTriggered) {
            race.grandFinaleTriggered = true;
            startArenaFireworkShow(race.level, race.waypoints, true);
        }
    }

    private static void startArenaFireworkShow(ServerLevel level, List<Vec3> waypoints, boolean grandFinale) {
        if (waypoints.isEmpty()) {
            return;
        }
        List<Vec3> spots = new ArrayList<>(waypoints.size() + 2);
        double sumX = 0.0;
        double sumY = 0.0;
        double sumZ = 0.0;
        for (Vec3 wp : waypoints) {
            spots.add(wp);
            sumX += wp.x;
            sumY += wp.y;
            sumZ += wp.z;
        }
        Vec3 center = new Vec3(sumX / waypoints.size(), sumY / waypoints.size(), sumZ / waypoints.size());
        spots.add(center);
        ACTIVE_FIREWORK_SHOWS.add(new FireworkShow(level, spots, grandFinale));
    }

    private static void spawnSingleFirework(ServerLevel level, Vec3 spot, int seed, boolean grandFinale) {
        int[][] palettes = {
                {0xFF6A00, 0xFFE028}, // Hot Wheels Orange & Yellow
                {0xE01C1C, 0xFF8800}, // Flame Red & Amber
                {0x28F0FF, 0xFFFFFF}, // Electric Nitro Cyan & White
                {0xD8FF2A, 0xFFD700}  // Neon Lime & Championship Gold
        };
        FireworkExplosion.Shape[] shapes = grandFinale
                ? new FireworkExplosion.Shape[]{FireworkExplosion.Shape.STAR, FireworkExplosion.Shape.LARGE_BALL, FireworkExplosion.Shape.BURST}
                : new FireworkExplosion.Shape[]{FireworkExplosion.Shape.LARGE_BALL, FireworkExplosion.Shape.BURST};

        double offsetX = (level.random.nextDouble() - 0.5) * 6.0;
        double offsetZ = (level.random.nextDouble() - 0.5) * 6.0;
        double fx = spot.x + offsetX;
        double fy = spot.y + 3.5;
        double fz = spot.z + offsetZ;

        int[] colors = palettes[Math.floorMod(seed, palettes.length)];
        FireworkExplosion.Shape shape = shapes[Math.floorMod(seed, shapes.length)];
        int flight = 1 + (seed % 2);

        ItemStack rocketStack = new ItemStack(Items.FIREWORK_ROCKET);
        FireworkExplosion explosion = new FireworkExplosion(
                shape,
                IntList.of(colors[0], colors[1]),
                IntList.of(0xFFFFFF, 0xFFD93D),
                true,
                grandFinale
        );
        rocketStack.set(DataComponents.FIREWORKS, new Fireworks(flight, List.of(explosion)));

        FireworkRocketEntity rocket = new FireworkRocketEntity(level, fx, fy, fz, rocketStack);
        level.addFreshEntity(rocket);
    }

    private static void cancelRace(ActiveRace race, boolean notify) {
        cleanupRaceEntities(race);
        ACTIVE_RACES_BY_ORGANIZER.remove(race.organizerUuid);
        for (RacerState hr : race.humanRacers()) {
            ServerPlayer sp = getPlayer(race.level, hr.playerUuid);
            if (sp != null) {
                PacketDistributor.sendToPlayer(sp, RaceHudPayload.inactive());
                PacketDistributor.sendToPlayer(sp, new RcAutoControlPayload(-1, false, false));
                if (notify) {
                    sp.displayClientMessage(
                            Component.translatable("message.rchotwheels.race_cancelled").withStyle(ChatFormatting.GRAY),
                            true
                    );
                }
            }
        }
    }

    private static void clearHudForAllHumans(ActiveRace race) {
        for (RacerState hr : race.humanRacers()) {
            ServerPlayer sp = getPlayer(race.level, hr.playerUuid);
            if (sp != null) {
                PacketDistributor.sendToPlayer(sp, RaceHudPayload.inactive());
                PacketDistributor.sendToPlayer(sp, new RcAutoControlPayload(-1, false, false));
            }
        }
    }

    private static void cleanupRaceEntities(ActiveRace race) {
        for (RacerState r : race.allRacers) {
            RcCarEntity car = getCar(race.level, r.carUuid);
            if (car == null) {
                continue;
            }
            car.setRaceFrozen(false);
            car.setInRaceMode(false);
            if (!r.isHuman() && car.isAiRacer()) {
                race.level.sendParticles(ParticleTypes.POOF, car.getX(), car.getY() + 0.3, car.getZ(), 8, 0.25, 0.15, 0.25, 0.04);
                car.discard();
            }
        }
    }

    public static boolean isPlayerInRaceWith(UUID playerUuid, UUID carUuid) {
        ActiveRace race = findActiveRaceForPlayer(playerUuid);
        if (race == null) return false;
        RacerState hr = race.findHuman(playerUuid);
        return hr != null && carUuid.equals(hr.carUuid);
    }

    private static @Nullable ActiveRace findActiveRaceForPlayer(UUID playerUuid) {
        for (ActiveRace race : ACTIVE_RACES_BY_ORGANIZER.values()) {
            if (race.findHuman(playerUuid) != null) {
                return race;
            }
        }
        return null;
    }

    /**
     * Returns true if an official race is currently active near the given arena center,
     * so ambient villager RC cars smoothly clear the track during official races.
     */
    public static boolean isRaceActiveNear(ServerLevel level, BlockPos center) {
        for (ActiveRace race : ACTIVE_RACES_BY_ORGANIZER.values()) {
            if (race.level == level && !race.waypoints.isEmpty()) {
                Vec3 start = race.waypoints.get(0);
                double dx = start.x - (center.getX() + 0.5);
                double dz = start.z - (center.getZ() + 0.5);
                if (dx * dx + dz * dz <= 90.0 * 90.0) {
                    return true;
                }
            }
        }
        return false;
    }

    private static String resolveArenaDisplayName(ServerLevel level, Villager organizer) {
        RacePodiumBlockEntity podium = findNearbyPodium(level, organizer);
        if (podium != null && podium.hasArenaData() && podium.getArenaType() != null) {
            return (podium.getArenaType() == ArenaType.MEGA_CIRCUIT)
                    ? "Mega Circuit (101x101)"
                    : "Grand Prix Circuit (55x47)";
        }
        return "Custom Circuit";
    }

    private static @Nullable RcCarEntity findPlayerCar(ServerLevel level, ServerPlayer player) {
        return findPlayerCar(level, player, Set.of());
    }

    private static @Nullable RcCarEntity findPlayerCar(ServerLevel level, ServerPlayer player, Set<UUID> excludedCars) {
        // 1. Check held or inventory RC Controller for paired car
        for (ItemStack stack : List.of(player.getMainHandItem(), player.getOffhandItem())) {
            RcCarEntity linked = RcControllerItem.findLinkedCar(level, player, stack);
            if (linked != null && !linked.isAiRacer() && !excludedCars.contains(linked.getUUID())) {
                return linked;
            }
        }
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack inv = player.getInventory().getItem(i);
            if (inv.getItem() instanceof RcControllerItem) {
                RcCarEntity linked = RcControllerItem.findLinkedCar(level, player, inv);
                if (linked != null && !linked.isAiRacer() && !excludedCars.contains(linked.getUUID())) {
                    return linked;
                }
            }
        }
        // 2. Fallback: nearest non-AI RC car within 80 blocks (preferring player-owned)
        AABB box = player.getBoundingBox().inflate(80.0);
        return level.getEntitiesOfClass(RcCarEntity.class, box,
                        c -> !c.isRemoved() && !c.isAiRacer() && !excludedCars.contains(c.getUUID()))
                .stream()
                .min(Comparator
                        .comparing((RcCarEntity c) -> !player.getUUID().equals(c.getOwnerUuid()))
                        .thenComparingDouble(c -> c.distanceToSqr(player)))
                .orElse(null);
    }

    private static @Nullable RacePodiumBlockEntity findNearbyPodium(ServerLevel level, Villager organizer) {
        Optional<GlobalPos> jobSite = organizer.getBrain().getMemory(MemoryModuleType.JOB_SITE);
        if (jobSite.isPresent() && jobSite.get().dimension().equals(level.dimension())) {
            BlockEntity be = level.getBlockEntity(jobSite.get().pos());
            if (be instanceof RacePodiumBlockEntity podium) {
                return podium;
            }
        }
        BlockPos origin = organizer.blockPosition();
        for (BlockPos p : BlockPos.betweenClosed(origin.offset(-12, -4, -12), origin.offset(12, 4, 12))) {
            if (level.getBlockEntity(p) instanceof RacePodiumBlockEntity podium) {
                return podium;
            }
        }
        return null;
    }

    private static List<Vec3> buildFallbackOval(BlockPos origin, Direction facing) {
        double[][] oval = {
                {  0, -10}, { 10, -10}, { 14, -4}, { 14,  6},
                { 10,  12}, {  0,  12}, {-10, 12}, {-14,  6},
                {-14,  -4}, {-10, -10}
        };
        List<Vec3> pts = new ArrayList<>(oval.length);
        for (double[] o : oval) {
            BlockPos bp = GrandPrixArenaLayout.toWorld(origin, (int) o[0], 0, (int) o[1], facing);
            pts.add(new Vec3(bp.getX() + 0.5, bp.getY() + 0.1, bp.getZ() + 0.5));
        }
        return pts;
    }

    private static CarVariant[] buildRivalLineup(CarVariant playerVariant) {
        List<CarVariant> pool = new ArrayList<>();
        for (CarVariant v : CarVariant.values()) {
            if (v != playerVariant) {
                pool.add(v);
            }
        }
        java.util.Collections.shuffle(pool);
        return new CarVariant[]{
                pool.get(0 % pool.size()),
                pool.get(1 % pool.size()),
                pool.get(2 % pool.size())
        };
    }

    private static String formatShortName(CarVariant variant) {
        return variant.getShortName();
    }

    private static String formatOrdinal(int rank) {
        return switch (rank) {
            case 1 -> "1st";
            case 2 -> "2nd";
            case 3 -> "3rd";
            default -> rank + "th";
        };
    }

    private static String formatTime(int ticks) {
        int totalTenths = (ticks * 10) / 20;
        int minutes = totalTenths / 600;
        int seconds = (totalTenths % 600) / 10;
        int tenths = totalTenths % 10;
        return String.format("%d:%02d.%d", minutes, seconds, tenths);
    }

    private static @Nullable RcCarEntity getCar(ServerLevel level, UUID uuid) {
        Entity e = level.getEntity(uuid);
        return (e instanceof RcCarEntity car && !car.isRemoved()) ? car : null;
    }

    private static @Nullable ServerPlayer getPlayer(ServerLevel level, @Nullable UUID uuid) {
        if (uuid == null) {
            return null;
        }
        Entity e = level.getEntity(uuid);
        return (e instanceof ServerPlayer sp && !sp.isRemoved()) ? sp : null;
    }

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        handlePlayerDeparture(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        handlePlayerDeparture(event.getEntity().getUUID());
    }

    private static void handlePlayerDeparture(UUID playerUuid) {
        removePlayerFromOtherLobbies(playerUuid, null);

        ActiveRace race = findActiveRaceForPlayer(playerUuid);
        if (race != null) {
            RacerState hr = race.findHuman(playerUuid);
            if (hr != null) {
                RcCarEntity car = getCar(race.level, hr.carUuid);
                if (car != null) {
                    car.setRaceFrozen(false);
                    car.setInRaceMode(false);
                }
                race.allRacers.remove(hr);
            }
            if (race.humanRacers().isEmpty()) {
                cleanupRaceEntities(race);
                ACTIVE_RACES_BY_ORGANIZER.remove(race.organizerUuid);
            }
        }
    }
}
