package com.rchotwheels.client;

import com.rchotwheels.entity.RcCarEntity;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

public final class RcHudOverlay {
    private RcHudOverlay() {}

    public static void render(GuiGraphics gui, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) {
            return;
        }
        CardUnboxAnimation.renderHud(gui);

        RcCarEntity car = RcClientController.getActiveCar();
        if (car == null || car.isRemoved()) {
            return;
        }

        int screenW = gui.guiWidth();
        int screenH = gui.guiHeight();
        Font font = mc.font;

        int panelW = 174;
        int panelH = 44;
        int x = (screenW - panelW) / 2;
        int y = screenH - 78;

        // Semi-transparent dark racing panel with variant-colored top accent border
        int accentBorder = 0xFF000000 | car.getVariant().getPrimaryColor();
        gui.fill(x, y, x + panelW, y + panelH, 0xB8101218);
        gui.fill(x, y, x + panelW, y + 2, accentBorder);
        gui.fill(x, y + panelH - 1, x + panelW, y + panelH, 0x66FFFFFF);

        // Speedometer readout
        int kmh = car.getDisplayKmh();
        int speedColor = car.isBoosting() ? 0xFFFFB703 : 0xFFFFFFFF;
        String speedText = kmh + " KM/H";
        gui.drawString(font, speedText, x + 7, y + 6, speedColor, true);

        // Distance & camera badge on the right
        int dist = Math.round(car.distanceTo(mc.player));
        String camBadge = RcClientController.isRcCameraEnabled() ? "RC CAM" : "PLAYER CAM";
        int camColor = RcClientController.isRcCameraEnabled() ? 0xFF38BDF8 : 0xFFB0B8C8;
        String rightText = camBadge + " | " + dist + "m";
        int rightW = font.width(rightText);
        gui.drawString(font, rightText, x + panelW - rightW - 7, y + 6, camColor, true);

        // Boost gauge bar
        int barX = x + 7;
        int barY = y + 19;
        int barW = panelW - 14;
        int barH = 7;
        float boostFrac = Mth.clamp(car.getBoostEnergy() / RcCarEntity.MAX_BOOST_ENERGY, 0.0F, 1.0F);

        gui.fill(barX, barY, barX + barW, barY + barH, 0xFF232733);
        int fillW = Math.round(barW * boostFrac);
        if (fillW > 0) {
            int boostColor = car.isBoosting() ? 0xFF00E5FF : 0xFFFF7B00;
            gui.fill(barX, barY, barX + fillW, barY + barH, boostColor);
        }

        // Drift charge sub-bar / range warning / compact control hint
        if (car.isAtRangeLimit()) {
            String warn = "MAX RENDER RANGE! TURN BACK OR [R] RECALL";
            gui.pose().pushPose();
            gui.pose().translate(x + 7, y + 31, 0);
            gui.pose().scale(0.74F, 0.74F, 1.0F);
            gui.drawString(font, warn, 0, 0, 0xFFFF5555, true);
            gui.pose().popPose();
        } else if (car.isDrifting()) {
            float charge = Mth.clamp(car.getDriftCharge(), 0.0F, 1.0F);
            int driftColor = charge >= 0.95F ? 0xFF38BDF8 : (charge >= 0.55F ? 0xFFFFB703 : 0xFFE2E8F0);
            String driftLabel = charge >= 0.95F ? "MAX DRIFT!" : (charge >= 0.55F ? "DRIFT TURBO READY" : "DRIFTING...");
            gui.drawString(font, driftLabel, x + 7, y + 30, driftColor, true);

            int dBarX = x + panelW - 58;
            int dBarY = y + 32;
            gui.fill(dBarX, dBarY, dBarX + 51, dBarY + 5, 0xFF232733);
            gui.fill(dBarX, dBarY, dBarX + Math.round(51 * charge), dBarY + 5, driftColor);
        } else {
            String hint = "WASD Drive  SPC Drift  SHFT Boost  V Cam  R Recall";
            gui.pose().pushPose();
            gui.pose().translate(x + 6, y + 31, 0);
            gui.pose().scale(0.68F, 0.68F, 1.0F);
            gui.drawString(font, hint, 0, 0, 0xFFA0AEC0, false);
            gui.pose().popPose();
        }
    }
}
