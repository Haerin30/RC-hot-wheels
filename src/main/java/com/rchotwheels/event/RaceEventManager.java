package com.rchotwheels.event;

import com.rchotwheels.block.RacePodiumBlockEntity;
import com.rchotwheels.entity.CarVariant;
import com.rchotwheels.entity.RcCarEntity;
import com.rchotwheels.item.RcControllerItem;
import com.rchotwheels.network.RaceHudPayload;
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
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages live 3-Lap Grand Prix Race Events triggered by right-clicking an RC Race Organizer villager!
 * Features starting grid alignment, 3-2-1-GO countdown, 3 competitive AI rival RC cars,
 * checkpoint guide particles, live race position telemetry, and Emerald podium payouts!
 */
public final class RaceEventManager {
    private static final int TOTAL_LAPS = 3;
    private static final int COUNTDOWN_TICKS = 60; // 3 seconds
    private static final int MAX_RACE_TICKS = 20 * 180; // 3-minute safety timeout

    private static final class RacerState {
        final UUID carUuid;
        final String displayName;
        final CarVariant variant;
        final boolean isPlayer;
        final float aiSkill;
        final float laneOffset;
        int lap = 1;
        int nextWaypoint = 1;
        boolean finished = false;
        int finishTick = Integer.MAX_VALUE;

        RacerState(UUID carUuid, String displayName, CarVariant variant, boolean isPlayer, float aiSkill, float laneOffset) {
            this.carUuid = carUuid;
            this.displayName = displayName;
            this.variant = variant;
            this.isPlayer = isPlayer;
            this.aiSkill = aiSkill;
            this.laneOffset = laneOffset;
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

        int computeCompletionPercent(int totalWaypoints) {
            if (this.finished) {
                return 100;
            }
            int wpInLap = (this.nextWaypoint == 0) ? totalWaypoints : Math.max(0, this.nextWaypoint - 1);
            int totalSteps = TOTAL_LAPS * totalWaypoints;
            int doneSteps = (this.lap - 1) * totalWaypoints + wpInLap;
            return Mth.clamp((int) Math.round((doneSteps * 100.0) / Math.max(1, totalSteps)), 0, 99);
        }
    }

    private static final class ActiveRace {
        final ServerLevel level;
        final UUID playerUuid;
        final List<Vec3> waypoints;
        final double checkpointRadius;
        final RacerState playerRacer;
        final List<RacerState> allRacers;
        int countdownTicks = COUNTDOWN_TICKS;
        int elapsedRaceTicks = 0;

        ActiveRace(ServerLevel level, UUID playerUuid, List<Vec3> waypoints, double checkpointRadius,
                   RacerState playerRacer, List<RacerState> allRacers) {
            this.level = level;
            this.playerUuid = playerUuid;
            this.waypoints = waypoints;
            this.checkpointRadius = checkpointRadius;
            this.playerRacer = playerRacer;
            this.allRacers = allRacers;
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

    private static final Map<UUID, ActiveRace> ACTIVE_RACES = new ConcurrentHashMap<>();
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

        ActiveRace existing = ACTIVE_RACES.get(player.getUUID());

        // Sneak + Right-Click: Cancel active race, OR open Race Organizer trade menu if idle!
        if (player.isShiftKeyDown()) {
            if (existing != null) {
                cancelRace(player, existing, true);
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.SUCCESS);
            }
            return;
        }

        // Normal Right-Click: Start a live 3-Lap Grand Prix Race!
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);

        if (existing != null) {
            player.displayClientMessage(
                    Component.translatable("message.rchotwheels.race_already_active").withStyle(ChatFormatting.YELLOW),
                    true
            );
            return;
        }

        startRace(player, villager);
    }

    private static void startRace(ServerPlayer player, Villager organizer) {
        ServerLevel level = player.serverLevel();

        // 1. Find the player's RC Car (via held/inventory paired controller, or nearest owned car)
        RcCarEntity playerCar = findPlayerCar(level, player);
        if (playerCar == null) {
            player.displayClientMessage(
                    Component.translatable("message.rchotwheels.race_no_car").withStyle(ChatFormatting.RED),
                    true
            );
            level.playSound(null, organizer.blockPosition(), SoundEvents.VILLAGER_NO, SoundSource.NEUTRAL, 0.9F, 1.0F);
            return;
        }

        // 2. Resolve the Arena's Race Control Podium & exact curved spline waypoints
        RacePodiumBlockEntity podium = findNearbyPodium(level, organizer);
        List<Vec3> waypoints;
        double checkpointRadius;
        if (podium != null && podium.hasArenaData() && podium.getArenaType() != null) {
            ArenaType type = podium.getArenaType();
            waypoints = type.getRaceWaypoints(podium.getArenaCenter(), podium.getArenaFacing());
            checkpointRadius = (type == ArenaType.MEGA_CIRCUIT) ? 8.5 : 6.8;
        } else {
            // Custom player-built arena fallback: neat 12-waypoint 28x28 loop right in front of the Organizer!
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

        // 3. Place player's RC car on Pole Position (P1) just behind the Start/Finish line!
        Vec3 p1Pos = new Vec3(startLine.x - dirX * 2.0 - rightX * 1.1, startLine.y + 0.1, startLine.z - dirZ * 2.0 - rightZ * 1.1);
        playerCar.placeOnStartingGrid(p1Pos, startYaw);
        playerCar.setInRaceMode(true);
        playerCar.setRaceFrozen(true);

        // 4. Spawn 3 competitive AI Rival RC Cars on P2, P3, P4!
        CarVariant[] aiPool = buildRivalLineup(playerCar.getVariant());
        double[][] gridOffsets = {
                {-2.0,  1.1}, // P2 (front right)
                {-4.2, -1.1}, // P3 (row 2 left)
                {-4.2,  1.1}  // P4 (row 2 right)
        };
        float[] aiSkills = {0.78F, 0.85F, 0.91F};
        float[] laneOffsets = {-1.1F, 0.0F, 1.1F};

        RacerState playerRacer = new RacerState(
                playerCar.getUUID(),
                player.getGameProfile().getName(),
                playerCar.getVariant(),
                true, 1.0F, 0.0F);
        List<RacerState> allRacers = new ArrayList<>(4);
        allRacers.add(playerRacer);

        for (int i = 0; i < 3; i++) {
            RcCarEntity aiCar = ModEntities.RC_CAR.get().create(level);
            if (aiCar == null) {
                continue;
            }
            CarVariant rivalVariant = aiPool[i];
            String aiLabel = formatShortName(rivalVariant);
            aiCar.setVariant(rivalVariant);
            aiCar.setAiRacer(true);
            aiCar.setCustomName(Component.literal(aiLabel).withStyle(rivalVariant.getRarityColor()));
            aiCar.setCustomNameVisible(true);

            double back = gridOffsets[i][0];
            double side = gridOffsets[i][1];
            Vec3 spawnPos = new Vec3(
                    startLine.x + dirX * back + rightX * side,
                    startLine.y + 0.1,
                    startLine.z + dirZ * back + rightZ * side
            );
            aiCar.placeOnStartingGrid(spawnPos, startYaw);
            aiCar.setInRaceMode(true);
            aiCar.setRaceFrozen(true);
            level.addFreshEntity(aiCar);
            allRacers.add(new RacerState(aiCar.getUUID(), aiLabel, rivalVariant, false, aiSkills[i], laneOffsets[i]));
        }

        ActiveRace newRace = new ActiveRace(level, player.getUUID(), waypoints, checkpointRadius, playerRacer, allRacers);
        ACTIVE_RACES.put(player.getUUID(), newRace);
        sendHudUpdate(player, newRace);

        level.playSound(null, organizer.blockPosition(), SoundEvents.VILLAGER_CELEBRATE, SoundSource.NEUTRAL, 0.95F, 1.1F);
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (!ACTIVE_FIREWORK_SHOWS.isEmpty()) {
            tickFireworkShows();
        }
        if (ACTIVE_RACES.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<UUID, ActiveRace>> it = ACTIVE_RACES.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, ActiveRace> entry = it.next();
            ActiveRace race = entry.getValue();
            if (!tickRace(race)) {
                cleanupRaceEntities(race);
                it.remove();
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
        Entity playerEntity = level.getEntity(race.playerUuid);
        if (!(playerEntity instanceof ServerPlayer player) || player.isRemoved()) {
            return false;
        }

        RcCarEntity playerCar = getCar(level, race.playerRacer.carUuid);
        if (playerCar == null) {
            player.displayClientMessage(
                    Component.translatable("message.rchotwheels.race_cancelled").withStyle(ChatFormatting.RED),
                    true
            );
            return false;
        }

        // Phase 1: F1 3-2-1-GO! Countdown
        if (race.countdownTicks > 0) {
            if (race.countdownTicks == 60 || race.countdownTicks == 40 || race.countdownTicks == 20) {
                int num = race.countdownTicks / 20;
                float pitch = 0.75F + (3 - num) * 0.22F;
                level.playSound(null, playerCar.blockPosition(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 0.9F, pitch);
                level.playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 0.9F, pitch);
                sendHudUpdate(player, race);
            }
            race.countdownTicks--;
            if (race.countdownTicks == 0) {
                for (RacerState r : race.allRacers) {
                    RcCarEntity c = getCar(level, r.carUuid);
                    if (c != null) {
                        c.setRaceFrozen(false);
                    }
                }
                level.playSound(null, playerCar.blockPosition(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 1.0F, 1.4F);
                level.playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 1.0F, 1.85F);
                // Trigger a full 5-second arena-wide fireworks display across the entire circuit!
                startArenaFireworkShow(level, race.waypoints, false);
                sendHudUpdate(player, race);
            }
            return true;
        }

        // Phase 2: Live 3-Lap Race!
        race.elapsedRaceTicks++;
        if (race.elapsedRaceTicks > MAX_RACE_TICKS) {
            player.displayClientMessage(
                    Component.translatable("message.rchotwheels.race_timeout").withStyle(ChatFormatting.RED),
                    true
            );
            PacketDistributor.sendToPlayer(player, RaceHudPayload.inactive());
            return false;
        }

        // Update AI rival drivers & checkpoint progression for every car
        for (RacerState racer : race.allRacers) {
            RcCarEntity car = getCar(level, racer.carUuid);
            if (car == null) {
                continue;
            }
            if (racer.finished) {
                if (!racer.isPlayer) {
                    car.applyAiInput(0.0F, 0.0F, false, false);
                }
                continue;
            }

            Vec3 target = race.waypoints.get(racer.nextWaypoint);
            if (!racer.isPlayer) {
                driveAiCar(car, racer, target);
            }

            double dist = Math.hypot(car.getX() - target.x, car.getZ() - target.z);
            if (dist <= race.checkpointRadius) {
                advanceCheckpoint(race, racer, player, car);
            }
        }

        // Spawn glowing checkpoint guide beacon at the player's next waypoint!
        if (race.elapsedRaceTicks % 5 == 0 && !race.playerRacer.finished) {
            Vec3 nextWp = race.waypoints.get(race.playerRacer.nextWaypoint);
            var particle = (race.playerRacer.nextWaypoint == 0) ? ParticleTypes.END_ROD : ParticleTypes.HAPPY_VILLAGER;
            level.sendParticles(particle, nextWp.x, nextWp.y + 1.4, nextWp.z, 4, 0.6, 0.8, 0.6, 0.02);
        }

        // Check if player finished all 3 laps!
        if (race.playerRacer.finished) {
            PacketDistributor.sendToPlayer(player, RaceHudPayload.inactive());
            finishRaceWithRewards(race, player, playerCar);
            return false;
        }

        // Stream crisp live leaderboard, % progress, and timer to the client's pixelated racing HUD every 3 ticks!
        if (race.elapsedRaceTicks % 3 == 0) {
            sendHudUpdate(player, race);
        }

        return true;
    }

    private static void sendHudUpdate(ServerPlayer player, ActiveRace race) {
        RcCarEntity playerCar = getCar(race.level, race.playerRacer.carUuid);
        Vec3 playerPos = playerCar != null ? playerCar.position() : race.waypoints.get(0);

        List<RacerState> sorted = new ArrayList<>(race.allRacers);
        sorted.sort(Comparator.comparingDouble((RacerState r) -> {
            RcCarEntity c = getCar(race.level, r.carUuid);
            Vec3 pos = c != null ? c.position() : race.waypoints.get(0);
            return -r.progressScore(pos, race.waypoints);
        }));

        int playerRank = 1;
        List<RaceHudPayload.RacerEntry> entries = new ArrayList<>(sorted.size());
        for (int i = 0; i < sorted.size(); i++) {
            RacerState r = sorted.get(i);
            int rank = i + 1;
            if (r.isPlayer) {
                playerRank = rank;
            }
            int gap = 0;
            if (!r.isPlayer) {
                RcCarEntity c = getCar(race.level, r.carUuid);
                if (c != null) {
                    gap = (int) Math.round(Math.hypot(c.getX() - playerPos.x, c.getZ() - playerPos.z));
                }
            }
            entries.add(new RaceHudPayload.RacerEntry(rank, r.displayName, r.variant.getId(), gap, r.isPlayer));
        }

        int pct = race.playerRacer.computeCompletionPercent(race.waypoints.size());
        PacketDistributor.sendToPlayer(player, new RaceHudPayload(
                true,
                race.countdownTicks,
                race.playerRacer.lap,
                TOTAL_LAPS,
                pct,
                race.elapsedRaceTicks,
                playerRank,
                entries
        ));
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

    private static void advanceCheckpoint(ActiveRace race, RacerState racer, ServerPlayer player, RcCarEntity car) {
        int wpCount = race.waypoints.size();
        if (racer.nextWaypoint == 0) {
            // Crossed the Start/Finish Line after completing the full loop!
            if (racer.lap >= TOTAL_LAPS) {
                racer.finished = true;
                racer.finishTick = race.elapsedRaceTicks;
                return;
            }
            racer.lap++;
            racer.nextWaypoint = 1;
            if (racer.isPlayer) {
                String lapMsg = (racer.lap == TOTAL_LAPS) ? "FINAL LAP! (" + TOTAL_LAPS + "/" + TOTAL_LAPS + ")" : "LAP " + racer.lap + "/" + TOTAL_LAPS + "!";
                player.displayClientMessage(Component.literal(lapMsg).withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD), true);
                race.level.playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.9F, racer.lap == TOTAL_LAPS ? 1.55F : 1.25F);
            }
        } else {
            racer.nextWaypoint = (racer.nextWaypoint + 1) % wpCount;
        }
    }

    private static void finishRaceWithRewards(ActiveRace race, ServerPlayer player, RcCarEntity playerCar) {
        int rank = computePlayerRank(race);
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

        // Award a placeable 3D Grand Prix Trophy for podium finishes (1st = Diamond, 2nd = Gold, 3rd = Bronze)!
        ItemStack trophy = switch (rank) {
            case 1 -> new ItemStack(ModItems.DIAMOND_TROPHY.get(), 1);
            case 2 -> new ItemStack(ModItems.GOLD_TROPHY.get(), 1);
            case 3 -> new ItemStack(ModItems.BRONZE_TROPHY.get(), 1);
            default -> ItemStack.EMPTY;
        };
        if (!trophy.isEmpty() && !player.getInventory().add(trophy)) {
            player.drop(trophy, false);
        }

        String timeStr = formatTime(race.elapsedRaceTicks);
        ChatFormatting color = (rank == 1) ? ChatFormatting.AQUA : (rank == 2 ? ChatFormatting.YELLOW : ChatFormatting.GOLD);
        if (!trophy.isEmpty()) {
            player.sendSystemMessage(Component.translatable(
                    "message.rchotwheels.race_finish_trophy",
                    formatOrdinal(rank),
                    timeStr,
                    emeralds,
                    trophy.getHoverName()
            ).withStyle(color, ChatFormatting.BOLD));
            player.displayClientMessage(
                    Component.literal(formatOrdinal(rank) + " PLACE! (" + timeStr + ") +" + emeralds + " Emeralds + " + trophy.getHoverName().getString() + "!")
                            .withStyle(color, ChatFormatting.BOLD),
                    true
            );
        } else {
            player.sendSystemMessage(Component.translatable(
                    "message.rchotwheels.race_finish",
                    formatOrdinal(rank),
                    timeStr,
                    emeralds
            ).withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
            player.displayClientMessage(
                    Component.literal(formatOrdinal(rank) + " PLACE! (" + timeStr + ") +" + emeralds + " Emeralds!")
                            .withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
                    true
            );
        }

        race.level.playSound(null, player.blockPosition(),
                rank == 1 ? SoundEvents.UI_TOAST_CHALLENGE_COMPLETE : SoundEvents.PLAYER_LEVELUP,
                SoundSource.PLAYERS, 0.95F, 1.1F);
        race.level.sendParticles(ParticleTypes.FIREWORK,
                playerCar.getX(), playerCar.getY() + 1.0, playerCar.getZ(),
                24, 1.2, 0.8, 1.2, 0.1);
        // Trigger a 5-second grand finale firework show erupting across the entire arena!
        startArenaFireworkShow(race.level, race.waypoints, true);
    }

    private static void startArenaFireworkShow(ServerLevel level, List<Vec3> waypoints, boolean grandFinale) {
        if (waypoints.isEmpty()) {
            return;
        }
        // Build launch spots covering the entire circuit perimeter + center infield!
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
        double fy = spot.y + 3.5; // Launch safely above ground/arch level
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

    private static int computePlayerRank(ActiveRace race) {
        List<RacerState> sorted = new ArrayList<>(race.allRacers);
        sorted.sort(Comparator.comparingDouble((RacerState r) -> {
            RcCarEntity c = getCar(race.level, r.carUuid);
            Vec3 pos = c != null ? c.position() : race.waypoints.get(0);
            return -r.progressScore(pos, race.waypoints);
        }));
        for (int i = 0; i < sorted.size(); i++) {
            if (sorted.get(i).isPlayer) {
                return i + 1;
            }
        }
        return sorted.size();
    }

    private static void cancelRace(ServerPlayer player, ActiveRace race, boolean notify) {
        cleanupRaceEntities(race);
        ACTIVE_RACES.remove(player.getUUID());
        PacketDistributor.sendToPlayer(player, RaceHudPayload.inactive());
        if (notify) {
            player.displayClientMessage(
                    Component.translatable("message.rchotwheels.race_cancelled").withStyle(ChatFormatting.GRAY),
                    true
            );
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
            if (!r.isPlayer && car.isAiRacer()) {
                race.level.sendParticles(ParticleTypes.POOF, car.getX(), car.getY() + 0.3, car.getZ(), 8, 0.25, 0.15, 0.25, 0.04);
                car.discard();
            }
        }
    }

    private static @Nullable RcCarEntity findPlayerCar(ServerLevel level, ServerPlayer player) {
        // 1. Check held or inventory RC Controller for paired car
        for (ItemStack stack : List.of(player.getMainHandItem(), player.getOffhandItem())) {
            RcCarEntity linked = RcControllerItem.findLinkedCar(level, player, stack);
            if (linked != null && !linked.isAiRacer()) {
                return linked;
            }
        }
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack inv = player.getInventory().getItem(i);
            if (inv.getItem() instanceof RcControllerItem) {
                RcCarEntity linked = RcControllerItem.findLinkedCar(level, player, inv);
                if (linked != null && !linked.isAiRacer()) {
                    return linked;
                }
            }
        }
        // 2. Fallback: nearest non-AI RC car within 80 blocks (preferring player-owned)
        AABB box = player.getBoundingBox().inflate(80.0);
        return level.getEntitiesOfClass(RcCarEntity.class, box, c -> !c.isRemoved() && !c.isAiRacer())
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
        return new CarVariant[]{
                pool.get(0 % pool.size()),
                pool.get(2 % pool.size()),
                pool.get(4 % pool.size())
        };
    }

    private static String formatShortName(CarVariant variant) {
        return switch (variant) {
            case FLAME_RUNNER -> "Flame Runner";
            case MCLAREN -> "McLaren";
            case PORSCHE_GT -> "Porsche";
            case LAMBORGHINI -> "Lambo";
            case F1_RACER -> "F1 Racer";
            case BUGATTI -> "Bugatti";
        };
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

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        ActiveRace race = ACTIVE_RACES.remove(event.getEntity().getUUID());
        if (race != null) {
            cleanupRaceEntities(race);
        }
    }

    @SubscribeEvent
    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        ActiveRace race = ACTIVE_RACES.remove(event.getEntity().getUUID());
        if (race != null) {
            cleanupRaceEntities(race);
        }
    }
}
