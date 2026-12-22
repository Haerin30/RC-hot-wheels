package com.rchotwheels.event;

import com.rchotwheels.entity.RcMilitaryEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Tactical armored combat brain for AI RC Tanks & SPAAs!
 * Replaces predictable circular patrolling with dynamic states:
 * - HUNT_FLANK: Picks a randomized flanking position near an enemy to secure a kill!
 * - TAKE_COVER: Retreats behind bunkers, ruined brick walls, or depots when damaged/reloading!
 * - AMBUSH_HOLD: Holds position (or reverses/kites if enemy gets too close) while firing accurately!
 * - ROAM_RANDOM: Picks unpredictable random tactical positions across the battlefield!
 * Includes proactive obstacle avoidance and automatic reverse-out recovery when blocked!
 */
public final class TankTacticalAi {
    public enum Posture {
        HUNT_FLANK,
        TAKE_COVER,
        AMBUSH_HOLD,
        ROAM_RANDOM
    }

    public static final class BrainState {
        public Posture posture = Posture.ROAM_RANDOM;
        public @Nullable Vec3 goal = null;
        public int decisionTicksLeft = 0;
        public int holdTicksLeft = 0;
        public boolean wasReversing = false;
    }

    private TankTacticalAi() {}

    public static void tick(ServerLevel level, RcMilitaryEntity vehicle, BrainState brain,
                            List<Vec3> coverSpots, List<RcMilitaryEntity> enemies) {
        if (vehicle.isKnockedOut()) {
            return;
        }
        RandomSource rand = level.random;

        // 1. Pick best target (prioritize weak enemies to finish kills, then closest visible threat!)
        RcMilitaryEntity target = pickBestTarget(vehicle, enemies);

        // 2. If we just finished a reverse-out maneuver, force a fresh goal so we don't ram the same obstacle!
        boolean reversingNow = vehicle.isAiReversingOut();
        if (brain.wasReversing && !reversingNow) {
            brain.goal = null;
            brain.decisionTicksLeft = 0;
        }
        brain.wasReversing = reversingNow;

        // 3. React immediately if freshly hit -> seek cover behind a bunker or flank!
        long now = level.getGameTime();
        boolean recentlyHit = (now - vehicle.getLastDamagedGameTime()) <= 25L && vehicle.getLastDamagedGameTime() > 0L;
        if (recentlyHit && brain.posture != Posture.TAKE_COVER && rand.nextFloat() < 0.65F) {
            brain.posture = Posture.TAKE_COVER;
            brain.goal = pickBestCoverSpot(vehicle, target, coverSpots, rand);
            brain.decisionTicksLeft = 65 + rand.nextInt(55);
            brain.holdTicksLeft = 0;
        }

        // 4. Re-evaluate tactical posture periodically or upon reaching goal
        brain.decisionTicksLeft--;
        boolean reachedGoal = brain.goal == null
                || Math.hypot(vehicle.getX() - brain.goal.x, vehicle.getZ() - brain.goal.z) < 3.0;

        if (brain.decisionTicksLeft <= 0 || (reachedGoal && brain.holdTicksLeft <= 0)) {
            chooseNextPosture(vehicle, target, brain, coverSpots, rand);
        }

        // 5. Aim turret independently at target & fire whenever we have a clear line of sight!
        float desiredTurretYaw = vehicle.getYRot();
        boolean fire = false;
        boolean hasClearShot = false;
        double targetDist = Double.MAX_VALUE;

        if (target != null && !target.isKnockedOut()) {
            double tdx = target.getX() - vehicle.getX();
            double tdz = target.getZ() - vehicle.getZ();
            targetDist = Math.hypot(tdx, tdz);
            // Slight lead compensation for moving enemies!
            Vec3 tVel = target.getDeltaMovement();
            double lead = Math.min(10.0, targetDist / Math.max(0.8, vehicle.getVariant().getProjectileSpeed()));
            double aimX = target.getX() + tVel.x * lead * 0.45 - vehicle.getX();
            double aimZ = target.getZ() + tVel.z * lead * 0.45 - vehicle.getZ();
            desiredTurretYaw = (float) (Mth.atan2(-aimX, aimZ) * Mth.RAD_TO_DEG);

            float aimDiff = Math.abs(Mth.wrapDegrees(desiredTurretYaw - vehicle.getTurretYaw()));
            hasClearShot = targetDist < 36.0 && vehicle.hasClearShotTo(target);
            if (hasClearShot && aimDiff < 14.0F) {
                fire = true;
            }
        }

        // 6. Compute hull movement (reverse-kite if too close, hold ambush when peeking, or navigate around obstacles!)
        float throttle = 0.0F;
        float steer = 0.0F;
        boolean boost = false;

        if (brain.holdTicksLeft > 0) {
            brain.holdTicksLeft--;
            // If an enemy rushes right up to us while we're hiding/holding, reverse away while firing!
            if (target != null && targetDist < 7.5 && hasClearShot) {
                double awayX = vehicle.getX() - target.getX();
                double awayZ = vehicle.getZ() - target.getZ();
                float faceEnemyYaw = (float) (Mth.atan2(awayX, -awayZ) * Mth.RAD_TO_DEG);
                steer = Mth.clamp(Mth.wrapDegrees(faceEnemyYaw - vehicle.getYRot()) / 28.0F, -0.8F, 0.8F);
                throttle = -0.78F;
            } else if (brain.posture == Posture.AMBUSH_HOLD && !hasClearShot) {
                // Lost sight of enemy -> break ambush and hunt/flank!
                brain.holdTicksLeft = 0;
                brain.decisionTicksLeft = 0;
            }
        } else if (brain.goal != null) {
            double dx = brain.goal.x - vehicle.getX();
            double dz = brain.goal.z - vehicle.getZ();
            double distToGoal = Math.hypot(dx, dz);

            if (distToGoal < 2.8) {
                // Reached cover or ambush point -> hold & peek for 1.5–3s!
                brain.holdTicksLeft = (brain.posture == Posture.TAKE_COVER)
                        ? (35 + rand.nextInt(45))
                        : (25 + rand.nextInt(35));
                throttle = 0.0F;
                steer = 0.0F;
            } else {
                float desiredMoveYaw = (float) (Mth.atan2(-dx, dz) * Mth.RAD_TO_DEG);
                float hullDiff = Mth.wrapDegrees(desiredMoveYaw - vehicle.getYRot());

                // Proactive front obstacle feelers (center, left +35°, right -35°) so tanks steer around bunkers!
                boolean blockedAhead = isBlockedInDirection(level, vehicle, vehicle.getYRot(), 2.4);
                boolean blockedLeft = isBlockedInDirection(level, vehicle, vehicle.getYRot() - 35.0F, 2.4);
                boolean blockedRight = isBlockedInDirection(level, vehicle, vehicle.getYRot() + 35.0F, 2.4);

                if (blockedAhead) {
                    if (blockedLeft && blockedRight) {
                        // Boxed in -> immediately trigger reverse-out maneuver!
                        vehicle.triggerAiReverse(20, rand.nextBoolean() ? 0.95F : -0.95F);
                        throttle = -0.85F;
                        steer = 0.9F;
                    } else {
                        steer = blockedLeft ? 1.0F : -1.0F;
                        throttle = 0.40F;
                    }
                } else {
                    steer = Mth.clamp(hullDiff / 22.0F, -1.0F, 1.0F);
                    if (Math.abs(hullDiff) > 135.0F && distToGoal < 7.0) {
                        // Target point is directly behind us at short range -> smoothly reverse into it!
                        throttle = -0.75F;
                        steer = -steer;
                    } else if (Math.abs(hullDiff) > 70.0F) {
                        // Pivot in place cleanly first so tanks don't wide-arc into walls!
                        throttle = 0.18F;
                    } else {
                        throttle = (brain.posture == Posture.TAKE_COVER) ? 0.92F : 0.80F;
                        boost = (brain.posture == Posture.TAKE_COVER && distToGoal > 7.0);
                    }
                }
            }
        }

        vehicle.applyAiInput(throttle, steer, desiredTurretYaw, fire, boost);
    }

    private static void chooseNextPosture(RcMilitaryEntity vehicle, @Nullable RcMilitaryEntity target,
                                          BrainState brain, List<Vec3> coverSpots, RandomSource rand) {
        if (coverSpots.isEmpty()) {
            brain.posture = Posture.AMBUSH_HOLD;
            brain.holdTicksLeft = 40;
            brain.decisionTicksLeft = 40;
            return;
        }

        // Low lives or reloading heavy tank -> strongly prefer hiding behind cover!
        boolean lowHealth = vehicle.getLivesRemaining() <= 2;
        boolean hasShot = target != null && !target.isKnockedOut()
                && vehicle.distanceTo(target) < 24.0
                && vehicle.hasClearShotTo(target);

        float roll = rand.nextFloat();
        if (lowHealth && roll < 0.48F) {
            brain.posture = Posture.TAKE_COVER;
            brain.goal = pickBestCoverSpot(vehicle, target, coverSpots, rand);
            brain.decisionTicksLeft = 75 + rand.nextInt(60);
            brain.holdTicksLeft = 0;
        } else if (hasShot && roll < 0.42F) {
            // Stop and take a clean aimed kill shot instead of blindly driving away!
            brain.posture = Posture.AMBUSH_HOLD;
            brain.goal = vehicle.position();
            brain.holdTicksLeft = 32 + rand.nextInt(38);
            brain.decisionTicksLeft = brain.holdTicksLeft + 10;
        } else if (target != null && roll < 0.78F) {
            // Hunt & flank: pick a cover/flank spot at optimal fighting distance (8..18 blocks) from target!
            brain.posture = Posture.HUNT_FLANK;
            brain.goal = pickFlankSpot(vehicle, target, coverSpots, rand);
            brain.decisionTicksLeft = 70 + rand.nextInt(60);
            brain.holdTicksLeft = 0;
        } else {
            // Unpredictable random tactical reposition across the battlefield!
            brain.posture = Posture.ROAM_RANDOM;
            brain.goal = pickRandomFarSpot(vehicle, coverSpots, rand);
            brain.decisionTicksLeft = 80 + rand.nextInt(60);
            brain.holdTicksLeft = 0;
        }
    }

    private static Vec3 pickBestCoverSpot(RcMilitaryEntity self, @Nullable RcMilitaryEntity enemy,
                                          List<Vec3> spots, RandomSource rand) {
        Vec3 best = spots.get(rand.nextInt(spots.size()));
        double bestScore = -1e9;
        for (Vec3 s : spots) {
            double selfDist = Math.hypot(s.x - self.getX(), s.z - self.getZ());
            if (selfDist < 4.0) continue; // Don't pick the spot we're already getting shot at!
            double score = -selfDist * 0.4 + rand.nextDouble() * 6.0;
            if (enemy != null) {
                double enemyDist = Math.hypot(s.x - enemy.getX(), s.z - enemy.getZ());
                // Prefer spots further from the enemy (12..26 blocks away)
                score += Math.min(22.0, enemyDist) * 0.9;
                // Bonus if cover breaks direct line of sight from enemy!
                Vec3 from = enemy.position().add(0.0, 0.52, 0.0);
                Vec3 to = s.add(0.0, 0.45, 0.0);
                if (self.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, self))
                        .getType() != HitResult.Type.MISS) {
                    score += 14.0;
                }
            }
            if (score > bestScore) {
                bestScore = score;
                best = s;
            }
        }
        return best;
    }

    private static Vec3 pickFlankSpot(RcMilitaryEntity self, RcMilitaryEntity enemy,
                                      List<Vec3> spots, RandomSource rand) {
        Vec3 best = spots.get(rand.nextInt(spots.size()));
        double bestScore = -1e9;
        for (Vec3 s : spots) {
            double selfDist = Math.hypot(s.x - self.getX(), s.z - self.getZ());
            double enemyDist = Math.hypot(s.x - enemy.getX(), s.z - enemy.getZ());
            if (selfDist < 3.5) continue;
            // Ideal engagement distance: ~10..17 blocks from enemy with randomness so tanks flank unpredictably!
            double idealPenalty = Math.abs(enemyDist - 13.0);
            double score = 20.0 - idealPenalty * 1.1 - selfDist * 0.25 + rand.nextDouble() * 9.0;
            if (score > bestScore) {
                bestScore = score;
                best = s;
            }
        }
        return best;
    }

    private static Vec3 pickRandomFarSpot(RcMilitaryEntity self, List<Vec3> spots, RandomSource rand) {
        for (int attempt = 0; attempt < 6; attempt++) {
            Vec3 candidate = spots.get(rand.nextInt(spots.size()));
            if (Math.hypot(candidate.x - self.getX(), candidate.z - self.getZ()) > 9.0) {
                return candidate;
            }
        }
        return spots.get(rand.nextInt(spots.size()));
    }

    private static @Nullable RcMilitaryEntity pickBestTarget(RcMilitaryEntity self, List<RcMilitaryEntity> enemies) {
        RcMilitaryEntity best = null;
        double bestScore = -1e9;
        for (RcMilitaryEntity e : enemies) {
            if (e == null || e == self || e.isRemoved() || e.isKnockedOut()) continue;
            double dist = self.distanceTo(e);
            // Favor wounded enemies (finish kills!) and visible enemies
            double score = 40.0 - dist + (4 - e.getLivesRemaining()) * 6.0;
            if (dist < 32.0 && self.hasClearShotTo(e)) {
                score += 12.0;
            }
            if (score > bestScore) {
                bestScore = score;
                best = e;
            }
        }
        return best;
    }

    private static boolean isBlockedInDirection(ServerLevel level, RcMilitaryEntity vehicle, float yawDeg, double dist) {
        float rad = yawDeg * Mth.DEG_TO_RAD;
        double dx = -Mth.sin(rad) * dist;
        double dz = Mth.cos(rad) * dist;
        Vec3 from = vehicle.position().add(0.0, 0.45, 0.0);
        Vec3 to = from.add(dx, 0.0, dz);
        HitResult hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, vehicle));
        if (hit.getType() != HitResult.Type.MISS) {
            return true;
        }
        BlockPos probe = BlockPos.containing(to.x, vehicle.getY() + 0.2, to.z);
        return !level.getBlockState(probe).getCollisionShape(level, probe).isEmpty();
    }
}
