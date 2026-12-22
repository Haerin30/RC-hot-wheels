package com.rchotwheels.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.rchotwheels.RcHotWheelsMod;
import com.rchotwheels.entity.CarVariant;
import com.rchotwheels.entity.MilitaryVariant;
import com.rchotwheels.entity.RcCarEntity;
import com.rchotwheels.entity.RcMilitaryEntity;
import com.rchotwheels.network.BattleHudPayload;
import com.rchotwheels.network.RaceHudPayload;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Pixelated street-racing HUD inspired by Need for Speed Unbound (with NO minimap so map mods fit cleanly):
 * - Top-Left (during race): Bold 01/04 position counter + pixelated live leaderboard with car icons & distance gaps
 * - Top-Right (during race): Bold % race progress + live MM:SS.cc stopwatch + lap counter
 * - Center (countdown): Bold pixelated 3-2-1-GO! flash
 * - Bottom-Right (while driving): Pixelated circular tachometer/speedometer + segmented Nitro arc + Gear + Nitro Battery
 */
public final class RcHudOverlay {
    private static final ResourceLocation TACH_BASE = RcHotWheelsMod.id("textures/gui/tachometer_base.png");
    private static final ResourceLocation NITRO_BATT = RcHotWheelsMod.id("textures/gui/nitro_battery.png");
    private static final ResourceLocation NITRO_BATT_BOOST = RcHotWheelsMod.id("textures/gui/nitro_battery_boost.png");

    private static final int NEON_LIME = 0xFFD8FF2A;
    private static final int NEON_CYAN = 0xFF28F0FF;
    private static final int REDLINE_RED = 0xFFFF3636;
    private static final int AMBER_WARN = 0xFFFFB703;

    private RcHudOverlay() {}

    public static void render(GuiGraphics gui, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) {
            return;
        }
        CardUnboxAnimation.renderHud(gui);

        Font font = mc.font;
        RaceHudPayload race = ClientRaceHudState.getCurrent();
        if (race != null && race.active()) {
            renderTopLeftLeaderboard(gui, font, race);
            renderTopRightProgressAndTimer(gui, font, race);
            renderCountdownSplash(gui, font, race);
        }

        BattleHudPayload battle = ClientBattleHudState.getCurrent();
        if (battle != null && battle.active()) {
            renderBattleHud(gui, font, battle);
        }

        RcCarEntity car = RcClientController.getActiveCar();
        if (car != null && !car.isRemoved()) {
            renderBottomRightTachometer(gui, font, mc, car);
        }

        RcMilitaryEntity mil = RcClientController.getActiveMilitary();
        if (mil != null && !mil.isRemoved()) {
            renderBottomRightMilitaryHud(gui, font, mil);
            if (RcClientController.isRcCameraEnabled()) {
                renderTankAimReticle(gui, mil);
            }
        } else if (car == null && RcClientController.isHoldingPairedStandbyController()) {
            renderStandbyHint(gui, font);
        }
    }

    private static void renderStandbyHint(GuiGraphics gui, Font font) {
        String text = "RC STANDBY • Right-Click to Start";
        int w = font.width(text) + 12;
        int x = gui.guiWidth() - w - 14;
        int y = gui.guiHeight() - 28;
        gui.fill(x, y, x + w, y + 16, 0xB810141C);
        gui.fill(x, y, x + 2, y + 16, 0xFF28F0FF);
        gui.drawString(font, text, x + 6, y + 4, 0xFFE6EEF8, true);
    }

    private static void renderTankAimReticle(GuiGraphics gui, RcMilitaryEntity mil) {
        int cx = gui.guiWidth() / 2;
        int cy = gui.guiHeight() / 2 - 12;
        int col = mil.getReloadTicks() <= 0 ? 0xCC52FF5A : 0xCCFFBF26;
        gui.fill(cx - 9, cy, cx - 3, cy + 1, col);
        gui.fill(cx + 4, cy, cx + 10, cy + 1, col);
        gui.fill(cx, cy - 9, cx + 1, cy - 3, col);
        gui.fill(cx, cy + 4, cx + 1, cy + 10, col);
        gui.fill(cx, cy, cx + 1, cy + 1, 0xFFFFFFFF);
    }

    private static void renderBattleHud(GuiGraphics gui, Font font, BattleHudPayload battle) {
        int x = 14;
        int y = 12;
        int rowW = 128;

        gui.fill(x - 3, y - 2, x + rowW, y + 16, 0xCC111A14);
        gui.fill(x - 3, y - 2, x - 1, y + 16, 0xFF66CC44);
        gui.drawString(font, "ARMOR BATTLE  " + battle.aliveCount() + "/" + battle.totalCount(), x + 2, y + 3, 0xFF8CFF66, true);

        int rowY = y + 20;
        for (BattleHudPayload.CombatantEntry e : battle.entries()) {
            int bg = e.isSelf() ? 0xDDE6F2E8 : 0xA0101712;
            int txt = e.isSelf() ? 0xFF101812 : 0xFFE6EEE8;
            gui.fill(x - 2, rowY, x + rowW, rowY + 12, bg);
            if (e.isSelf()) gui.fill(x - 4, rowY, x - 2, rowY + 12, 0xFF66CC44);

            MilitaryVariant mv = MilitaryVariant.byId(e.variantId());
            PoseStack pose = gui.pose();
            pose.pushPose();
            pose.translate(x + 1, rowY + 1, 0);
            pose.scale(0.62F, 0.62F, 1.0F);
            gui.renderItem(new ItemStack(mv.getVehicleItem()), 0, 0);
            pose.popPose();

            String nm = e.name().length() > 10 ? e.name().substring(0, 9) + "." : e.name();
            gui.drawString(font, nm, x + 15, rowY + 2, txt, !e.isSelf());

            String hearts = e.lives() <= 0 ? "KO" : "\u2665".repeat(Math.min(4, e.lives()));
            int hCol = e.lives() <= 0 ? 0xFFFF4444 : (e.lives() == 1 ? 0xFFFF8822 : 0xFF44EE55);
            gui.drawString(font, hearts, x + rowW - font.width(hearts) - 3, rowY + 2, hCol, true);
            rowY += 14;
        }
    }

    private static void renderBottomRightMilitaryHud(GuiGraphics gui, Font font, RcMilitaryEntity mil) {
        int boxW = 132;
        int boxH = 62;
        int x = gui.guiWidth() - boxW - 14;
        int y = gui.guiHeight() - boxH - 14;

        gui.fill(x, y, x + boxW, y + boxH, 0xCC111814);
        gui.fill(x, y, x + boxW, y + 2, 0xFF66CC44);
        gui.fill(x, y + boxH - 1, x + boxW, y + boxH, 0x66FFFFFF);

        MilitaryVariant mv = mil.getVariant();
        gui.drawString(font, mv.getShortName(), x + 6, y + 5, 0xFF9EFF7A, true);

        int lives = mil.getLivesRemaining();
        String livesStr = lives <= 0 ? "KNOCKED OUT" : ("\u2665".repeat(lives) + "\u2661".repeat(Math.max(0, 4 - lives)) + "  " + lives + "/4");
        int livesCol = lives <= 0 ? 0xFFFF4444 : (lives == 1 ? 0xFFFF8822 : 0xFF4CFF55);
        gui.drawString(font, livesStr, x + 6, y + 17, livesCol, true);

        // Reload progress bar
        int reload = mil.getReloadTicks();
        int maxReload = Math.max(1, mv.getReloadTicks());
        float readyFrac = 1.0F - Mth.clamp(reload / (float) maxReload, 0.0F, 1.0F);
        int barW = boxW - 12;
        gui.fill(x + 6, y + 30, x + 6 + barW, y + 36, 0xFF202824);
        int fillW = Math.round(barW * readyFrac);
        gui.fill(x + 6, y + 30, x + 6 + fillW, y + 36, reload <= 0 ? 0xFF52E048 : 0xFFFFB703);

        String fireHint = reload <= 0 ? "SPACE/L-CLK: FIRE!" : "RELOADING...";
        gui.drawString(font, fireHint, x + 6, y + 40, reload <= 0 ? 0xFFFFE066 : 0xFFAAB4AE, true);
        gui.drawString(font, "MOUSE: AIM TURRET", x + 6, y + 51, 0xFF88D8FF, true);
    }

    /**
     * Top-Left: Chunky "04/04" rank header + crisp pixelated leaderboard rows (player row highlighted bright!).
     */
    private static void renderTopLeftLeaderboard(GuiGraphics gui, Font font, RaceHudPayload race) {
        int x = 14;
        int y = 12;
        PoseStack pose = gui.pose();

        String rankStr = String.format("%02d", race.playerRank());
        String totalStr = String.format("%02d", Math.max(1, race.entries().size()));

        // Subtle pixel backing ribbon behind the big rank number
        gui.fill(x - 3, y - 2, x + 56, y + 21, 0x8810141E);
        gui.fill(x - 3, y - 2, x - 1, y + 21, NEON_LIME);

        // Big chunky "04"
        pose.pushPose();
        pose.translate(x + 1, y + 1, 0);
        pose.scale(2.1F, 2.1F, 1.0F);
        gui.drawString(font, rankStr, 0, 0, 0xFFFFFFFF, true);
        pose.popPose();

        // Neon yellow-lime "/" divider
        pose.pushPose();
        pose.translate(x + 29, y + 2, 0);
        pose.scale(1.6F, 1.6F, 1.0F);
        gui.drawString(font, "/", 0, 0, NEON_LIME, true);
        pose.popPose();

        // Smaller "/04" total count
        pose.pushPose();
        pose.translate(x + 39, y + 2, 0);
        pose.scale(1.05F, 1.05F, 1.0F);
        gui.drawString(font, totalStr, 0, 0, 0xFFD0D8E8, true);
        pose.popPose();

        // Leaderboard rows right below
        List<RaceHudPayload.RacerEntry> entries = race.entries();
        int rowY = y + 26;
        int rowW = 114;
        int rowH = 12;

        for (RaceHudPayload.RacerEntry entry : entries) {
            boolean isPlayer = entry.isPlayer();
            int bg = isPlayer ? 0xDDE6EDF5 : 0x9E10131C;
            int border = isPlayer ? 0xFFFFFFFF : 0x553A4458;
            int textCol = isPlayer ? 0xFF10141C : 0xFFE8EEF6;
            int rankCol = isPlayer ? 0xFF10141C : (entry.rank() == 1 ? NEON_LIME : 0xFFFFFFFF);

            // Pixelated row box + left accent
            gui.fill(x - 2, rowY, x + rowW, rowY + rowH, bg);
            gui.fill(x - 2, rowY, x + rowW, rowY + 1, border);
            gui.fill(x - 2, rowY + rowH - 1, x + rowW, rowY + rowH, border);
            if (isPlayer) {
                gui.fill(x - 4, rowY, x - 2, rowY + rowH, NEON_LIME);
            }

            // Rank "01"
            String rNum = String.format("%02d", entry.rank());
            gui.drawString(font, rNum, x + 1, rowY + 2, rankCol, !isPlayer);

            // Miniature pixelated casting icon!
            CarVariant variant = CarVariant.byId(entry.variantId());
            ItemStack icon = new ItemStack(variant.getLooseCarItem());
            pose.pushPose();
            pose.translate(x + 15, rowY + 1, 0);
            pose.scale(0.62F, 0.62F, 1.0F);
            gui.renderItem(icon, 0, 0);
            pose.popPose();

            // Racer name (trimmed cleanly)
            String name = entry.name();
            if (name.length() > 11) {
                name = name.substring(0, 10) + ".";
            }
            pose.pushPose();
            pose.translate(x + 28, rowY + 3, 0);
            pose.scale(0.82F, 0.82F, 1.0F);
            gui.drawString(font, name, 0, 0, textCol, !isPlayer);
            pose.popPose();

            // Distance gap on the right (e.g., "18m", "4m")
            if (!isPlayer && entry.gapMeters() > 0) {
                String gapStr = entry.gapMeters() + "m";
                int gw = Math.round(font.width(gapStr) * 0.78F);
                pose.pushPose();
                pose.translate(x + rowW - gw - 3, rowY + 3, 0);
                pose.scale(0.78F, 0.78F, 1.0F);
                gui.drawString(font, gapStr, 0, 0, 0xFFBCC6D8, true);
                pose.popPose();
            }

            rowY += rowH + 2;
        }
    }

    /**
     * Top-Right: Bold pixelated completion "%" + live MM:SS.cc stopwatch + compact LAP indicator!
     */
    private static void renderTopRightProgressAndTimer(GuiGraphics gui, Font font, RaceHudPayload race) {
        int boxW = 74;
        int boxH = 44;
        int x = gui.guiWidth() - boxW - 14;
        int y = 12;
        PoseStack pose = gui.pose();

        // Translucent dark pixel card with crisp pixel borders & neon right accent
        gui.fill(x, y, x + boxW, y + boxH, 0xA810141E);
        gui.fill(x, y, x + boxW, y + 1, 0x77FFFFFF);
        gui.fill(x, y + boxH - 1, x + boxW, y + boxH, 0x55FFFFFF);
        gui.fill(x + boxW - 2, y, x + boxW, y + boxH, NEON_LIME);

        // Big bold completion percentage (e.g. "24%")
        String pctNum = String.valueOf(race.progressPercent());
        pose.pushPose();
        pose.translate(x + 8, y + 4, 0);
        pose.scale(2.0F, 2.0F, 1.0F);
        gui.drawString(font, pctNum, 0, 0, 0xFFFFFFFF, true);
        pose.popPose();

        int pctOffset = Math.round(font.width(pctNum) * 2.0F) + 10;
        gui.drawString(font, "%", x + pctOffset, y + 5, NEON_LIME, true);

        // Thin pixel divider
        gui.fill(x + 5, y + 23, x + boxW - 6, y + 24, 0x66FFFFFF);

        // Live MM:SS.cc digital stopwatch (e.g. "00:41.16")
        double sec = ClientRaceHudState.getSmoothElapsedSeconds();
        int mins = (int) (sec / 60.0);
        int wholeSec = (int) (sec % 60.0);
        int centis = (int) ((sec * 100.0) % 100.0);
        String timerStr = String.format("%02d:%02d.%02d", mins, wholeSec, centis);
        int tw = font.width(timerStr);
        gui.drawString(font, timerStr, x + (boxW - tw) / 2, y + 26, 0xFFFFFFFF, true);

        // Compact LAP 1/3 tag right underneath
        String lapStr = "LAP " + race.lap() + "/" + race.totalLaps();
        int lw = Math.round(font.width(lapStr) * 0.75F);
        pose.pushPose();
        pose.translate(x + (boxW - lw) / 2.0F, y + 36, 0);
        pose.scale(0.75F, 0.75F, 1.0F);
        gui.drawString(font, lapStr, 0, 0, race.lap() == race.totalLaps() ? AMBER_WARN : 0xFFA8B8D0, true);
        pose.popPose();
    }

    /**
     * Bold pixelated F1 3-2-1-GO! center splash during race start!
     */
    private static void renderCountdownSplash(GuiGraphics gui, Font font, RaceHudPayload race) {
        String text = null;
        int color = NEON_LIME;
        if (race.countdownTicks() > 0) {
            int num = (race.countdownTicks() + 19) / 20;
            text = String.valueOf(Mth.clamp(num, 1, 3));
            color = (num == 1) ? REDLINE_RED : AMBER_WARN;
        } else if (race.elapsedTicks() < 22) {
            text = "GO!!";
            color = NEON_LIME;
        }
        if (text == null) {
            return;
        }

        int cx = gui.guiWidth() / 2;
        int cy = Math.round(gui.guiHeight() * 0.28F);
        float scale = 3.2F;
        int w = Math.round(font.width(text) * scale);

        gui.fill(cx - w / 2 - 10, cy - 6, cx + w / 2 + 10, cy + 32, 0xB810131C);
        gui.fill(cx - w / 2 - 10, cy - 6, cx + w / 2 + 10, cy - 4, color);

        PoseStack pose = gui.pose();
        pose.pushPose();
        pose.translate(cx - w / 2.0F, cy, 0);
        pose.scale(scale, scale, 1.0F);
        gui.drawString(font, text, 0, 0, color, true);
        pose.popPose();
    }

    /**
     * Bottom-Right: Pixelated circular Tachometer / Speedometer + Nitro Arc + Gear Box + Pulsing Nitro Battery!
     * (Leaves Bottom-Left completely free for the player's map mod!)
     */
    private static void renderBottomRightTachometer(GuiGraphics gui, Font font, Minecraft mc, RcCarEntity car) {
        int dialSize = 76;
        int x = gui.guiWidth() - dialSize - 14;
        int y = gui.guiHeight() - dialSize - 12;
        float cx = x + dialSize / 2.0F;
        float cy = y + dialSize / 2.0F;
        PoseStack pose = gui.pose();

        // 1. Render crisp 64x64 pixel-art circular dial base scaled cleanly to 76x76
        RenderSystem.enableBlend();
        gui.blit(TACH_BASE, x, y, dialSize, dialSize, 0.0F, 0.0F, 64, 64, 64, 64);

        // 2. Pixelated segmented RPM / Speed Arc along the dial (135 deg -> 405 deg = 270 deg sweep!)
        float maxNormal = car.getVariant().getMaxNormalSpeed();
        float maxBoost = car.getVariant().getMaxBoostSpeed();
        float absSpeed = Math.abs(car.getSyncedSpeed());
        float rpmFrac = Mth.clamp(absSpeed / Math.max(0.1F, maxBoost), 0.0F, 1.0F);

        int totalSegs = 28;
        int litSegs = Math.round(totalSegs * rpmFrac);
        float rpmRadius = 29.0F;
        for (int i = 0; i < totalSegs; i++) {
            float t = i / (float) (totalSegs - 1);
            double deg = 135.0 + t * 270.0;
            double rad = Math.toRadians(deg);
            int px = Math.round(cx + (float) Math.cos(rad) * rpmRadius);
            int py = Math.round(cy + (float) Math.sin(rad) * rpmRadius);

            int col;
            if (i < litSegs) {
                if (t >= 0.78F) {
                    col = REDLINE_RED;
                } else if (t >= 0.55F) {
                    col = AMBER_WARN;
                } else {
                    col = 0xFFFFFFFF;
                }
            } else {
                col = (t >= 0.78F) ? 0x6688181E : 0x44364054;
            }
            // Crisp 3x3 pixelated LED blocks around the circular gauge!
            gui.fill(px - 1, py - 1, px + 2, py + 2, col);
        }

        // 3. Outer Left-Side Pixelated Neon Nitro/Boost Arc (matching NFS Unbound's glowing lime-yellow outer arc!)
        float boostFrac = Mth.clamp(car.getBoostEnergy() / RcCarEntity.MAX_BOOST_ENERGY, 0.0F, 1.0F);
        int nitroSegs = 16;
        int litNitro = Math.round(nitroSegs * boostFrac);
        float nitroRadius = 35.5F;
        for (int i = 0; i < nitroSegs; i++) {
            float t = i / (float) (nitroSegs - 1);
            // Sweeps from lower-left (130 deg) up the left rim to top-left (240 deg)
            double deg = 130.0 + t * 110.0;
            double rad = Math.toRadians(deg);
            int px = Math.round(cx + (float) Math.cos(rad) * nitroRadius);
            int py = Math.round(cy + (float) Math.sin(rad) * nitroRadius);

            int col;
            if (i < litNitro) {
                col = car.isBoosting() ? NEON_CYAN : (t > 0.6F ? NEON_LIME : AMBER_WARN);
            } else {
                col = 0x44222834;
            }
            gui.fill(px - 1, py - 1, px + 2, py + 2, col);
        }

        // 4. Center "RPM" tiny label + Big Chunky Speed Readout + "KM/H" + Gear Number!
        pose.pushPose();
        pose.translate(cx - 8.5F, y + 17, 0);
        pose.scale(0.62F, 0.62F, 1.0F);
        gui.drawString(font, "RPM", 0, 0, 0xFF98A6BE, false);
        pose.popPose();

        int kmh = car.getDisplayKmh();
        String speedStr = String.valueOf(kmh);
        int speedCol = car.isBoosting() ? NEON_CYAN : (kmh >= Math.round(maxNormal * 115.0F) ? NEON_LIME : 0xFFFFFFFF);
        float speedScale = speedStr.length() >= 3 ? 1.55F : 1.75F;
        int sw = Math.round(font.width(speedStr) * speedScale);
        pose.pushPose();
        pose.translate(cx - sw / 2.0F, y + 25, 0);
        pose.scale(speedScale, speedScale, 1.0F);
        gui.drawString(font, speedStr, 0, 0, speedCol, true);
        pose.popPose();

        pose.pushPose();
        pose.translate(cx - 8.0F, y + 40, 0);
        pose.scale(0.65F, 0.65F, 1.0F);
        gui.drawString(font, "KM/H", 0, 0, 0xFFB0BCD0, false);
        pose.popPose();

        // Simulated 6-speed arcade gear indicator inside the pixel gear box!
        String gearStr = computeGear(car.getSyncedSpeed(), maxBoost);
        int gw = font.width(gearStr);
        gui.drawString(font, gearStr, Math.round(cx - gw / 2.0F), y + 51, car.isBoosting() ? NEON_CYAN : 0xFFFFFFFF, true);

        // 5. Crisp Pixelated Nitro Battery Icon sitting right in the bottom notch!
        ResourceLocation battTex = car.isBoosting() ? NITRO_BATT_BOOST : NITRO_BATT;
        gui.blit(battTex, Math.round(cx - 7), y + dialSize - 13, 14, 14, 0.0F, 0.0F, 16, 16, 16, 16);

        // 6. Status / Drift / Range-Limit Compact Pill tucked neatly right above the tachometer
        int pillY = y - 15;
        if (car.isAtRangeLimit()) {
            String warn = "MAX RANGE! [R] RECALL";
            int ww = Math.round(font.width(warn) * 0.72F);
            int px = gui.guiWidth() - ww - 18;
            gui.fill(px - 3, pillY, gui.guiWidth() - 14, pillY + 11, 0xCC2A0B0E);
            pose.pushPose();
            pose.translate(px, pillY + 2.5F, 0);
            pose.scale(0.72F, 0.72F, 1.0F);
            gui.drawString(font, warn, 0, 0, 0xFFFF5555, true);
            pose.popPose();
        } else if (car.isDrifting()) {
            float charge = Mth.clamp(car.getDriftCharge(), 0.0F, 1.0F);
            int driftCol = charge >= 0.95F ? NEON_CYAN : (charge >= 0.55F ? NEON_LIME : 0xFFE2E8F0);
            String dLabel = charge >= 0.95F ? "MAX DRIFT!" : (charge >= 0.55F ? "TURBO READY" : "DRIFTING");
            int dw = Math.round(font.width(dLabel) * 0.75F);
            int px = x + (dialSize - dw) / 2;
            gui.fill(x + 4, pillY, x + dialSize - 4, pillY + 11, 0xB810141E);
            gui.fill(x + 4, pillY + 9, x + 4 + Math.round((dialSize - 8) * charge), pillY + 11, driftCol);
            pose.pushPose();
            pose.translate(px, pillY + 2, 0);
            pose.scale(0.75F, 0.75F, 1.0F);
            gui.drawString(font, dLabel, 0, 0, driftCol, true);
            pose.popPose();
        } else {
            int dist = Math.round(car.distanceTo(mc.player));
            String camTag = (RcClientController.isRcCameraEnabled() ? "RC CAM" : "CAM [V]") + " | " + dist + "m";
            int cw = Math.round(font.width(camTag) * 0.72F);
            int px = x + (dialSize - cw) / 2;
            gui.fill(px - 3, pillY, px + cw + 3, pillY + 10, 0x9910141E);
            pose.pushPose();
            pose.translate(px, pillY + 2, 0);
            pose.scale(0.72F, 0.72F, 1.0F);
            gui.drawString(font, camTag, 0, 0, RcClientController.isRcCameraEnabled() ? NEON_CYAN : 0xFFB8C4D8, true);
            pose.popPose();
        }
    }

    private static String computeGear(float signedSpeed, float maxBoost) {
        if (signedSpeed < -0.02F) {
            return "R";
        }
        float abs = Math.abs(signedSpeed);
        if (abs < 0.02F) {
            return "N";
        }
        float frac = Mth.clamp(abs / Math.max(0.1F, maxBoost), 0.0F, 1.0F);
        int gear = Mth.clamp(1 + (int) Math.floor(frac * 5.6F), 1, 6);
        return String.valueOf(gear);
    }
}
