package com.rchotwheels.client;

import com.rchotwheels.network.ArenaConfirmOpenPayload;
import com.rchotwheels.network.ArenaConfirmResponsePayload;
import com.rchotwheels.world.ArenaSiteValidator;
import com.rchotwheels.world.ArenaType;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/**
 * Confirmation modal popup shown before an Arena Blueprint starts clearing terrain and building.
 * Displays exact footprint bounds and base/structure validation results with Cancel and Proceed options.
 */
public class ArenaBlueprintConfirmScreen extends Screen {
    private static final int PANEL_WIDTH = 340;
    private static final int DANGER_LOCK_TICKS = 30; // 1.5s anti-accidental-click guard on base warnings

    private final ArenaConfirmOpenPayload payload;
    private final ArenaType arenaType;
    private final ArenaSiteValidator.RiskLevel risk;
    private final List<Component> detailLines = new ArrayList<>();

    private Button cancelButton;
    private Button proceedButton;
    private int panelLeft;
    private int panelTop;
    private int panelHeight;
    private int dangerCooldownTicks;

    public ArenaBlueprintConfirmScreen(ArenaConfirmOpenPayload payload) {
        super(Component.translatable("screen.rchotwheels.arena_confirm.title"));
        this.payload = payload;
        this.arenaType = ArenaType.byId(payload.arenaTypeId());
        this.risk = payload.riskLevel();
        this.dangerCooldownTicks = (this.risk == ArenaSiteValidator.RiskLevel.DANGER) ? DANGER_LOCK_TICKS : 0;
        buildDetailLines();
    }

    private void buildDetailLines() {
        detailLines.clear();

        Direction facing = Direction.from2DDataValue(payload.facing2D());
        int minY = payload.stakePos().getY() - 1 + ArenaSiteValidator.SCAN_MIN_Y_OFFSET;
        int maxY = payload.stakePos().getY() - 1 + ArenaSiteValidator.SCAN_MAX_Y_OFFSET;

        detailLines.add(Component.translatable(
                "screen.rchotwheels.arena_confirm.bounds",
                payload.minX(), payload.maxX(), payload.minZ(), payload.maxZ()
        ).withStyle(ChatFormatting.GRAY));

        detailLines.add(Component.translatable(
                "screen.rchotwheels.arena_confirm.elevation",
                minY, maxY, facing.getName().toUpperCase()
        ).withStyle(ChatFormatting.DARK_GRAY));

        if (payload.containerBlocks() > 0) {
            detailLines.add(Component.translatable(
                    "screen.rchotwheels.arena_confirm.containers",
                    payload.containerBlocks()
            ).withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
        }
        if (payload.hasBeds()) {
            detailLines.add(Component.translatable("screen.rchotwheels.arena_confirm.beds")
                    .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
        }
        if (payload.hasExistingArena()) {
            detailLines.add(Component.translatable("screen.rchotwheels.arena_confirm.existing_arena")
                    .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
        }

        if (payload.structureBlocks() > 0) {
            ChatFormatting color = payload.structureBlocks() >= 25 ? ChatFormatting.RED : ChatFormatting.YELLOW;
            detailLines.add(Component.translatable(
                    "screen.rchotwheels.arena_confirm.structures",
                    payload.structureBlocks()
            ).withStyle(color));
        } else if (payload.containerBlocks() == 0 && !payload.hasBeds() && !payload.hasExistingArena()) {
            detailLines.add(Component.translatable("screen.rchotwheels.arena_confirm.no_structures")
                    .withStyle(ChatFormatting.GREEN));
        }

        if (payload.entityCount() > 0) {
            detailLines.add(Component.translatable(
                    "screen.rchotwheels.arena_confirm.entities",
                    payload.entityCount()
            ).withStyle(ChatFormatting.GOLD));
        }

        if (payload.unloadedChunks() > 0) {
            detailLines.add(Component.translatable(
                    "screen.rchotwheels.arena_confirm.unloaded",
                    payload.unloadedChunks()
            ).withStyle(ChatFormatting.YELLOW));
        }
    }

    @Override
    protected void init() {
        this.panelHeight = 128 + detailLines.size() * 13;
        this.panelLeft = (this.width - PANEL_WIDTH) / 2;
        this.panelTop = (this.height - this.panelHeight) / 2;

        int buttonY = this.panelTop + this.panelHeight - 30;
        int buttonW = 136;
        int gap = 14;
        int startX = this.panelLeft + (PANEL_WIDTH - (buttonW * 2 + gap)) / 2;

        this.cancelButton = Button.builder(
                        Component.translatable("screen.rchotwheels.arena_confirm.cancel"),
                        btn -> onCancelClicked()
                )
                .bounds(startX, buttonY, buttonW, 20)
                .build();

        this.proceedButton = Button.builder(
                        getProceedLabel(),
                        btn -> onProceedClicked()
                )
                .bounds(startX + buttonW + gap, buttonY, buttonW, 20)
                .build();

        this.proceedButton.active = (this.dangerCooldownTicks <= 0);

        addRenderableWidget(this.cancelButton);
        addRenderableWidget(this.proceedButton);
        // Focus Cancel by default so pressing Enter/Space cannot accidentally flatten a base
        setInitialFocus(this.cancelButton);
    }

    private Component getProceedLabel() {
        if (this.dangerCooldownTicks > 0) {
            int secs = (int) Math.ceil(this.dangerCooldownTicks / 20.0);
            return Component.translatable("screen.rchotwheels.arena_confirm.wait", secs)
                    .withStyle(ChatFormatting.GRAY);
        }
        if (this.risk == ArenaSiteValidator.RiskLevel.DANGER) {
            return Component.translatable("screen.rchotwheels.arena_confirm.proceed_danger")
                    .withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
        }
        return Component.translatable("screen.rchotwheels.arena_confirm.proceed")
                .withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.dangerCooldownTicks > 0) {
            this.dangerCooldownTicks--;
            if (this.proceedButton != null) {
                this.proceedButton.setMessage(getProceedLabel());
                if (this.dangerCooldownTicks <= 0) {
                    this.proceedButton.active = true;
                }
            }
        }
    }

    private void onCancelClicked() {
        if (this.minecraft != null && this.minecraft.player != null) {
            this.minecraft.player.displayClientMessage(
                    Component.translatable("message.rchotwheels.arena_cancelled").withStyle(ChatFormatting.GRAY),
                    true
            );
        }
        onClose();
    }

    private void onProceedClicked() {
        if (this.dangerCooldownTicks > 0) {
            return;
        }
        PacketDistributor.sendToServer(new ArenaConfirmResponsePayload(
                payload.stakePos(),
                payload.facing2D(),
                payload.arenaTypeId(),
                payload.mainHand()
        ));
        onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Light translucent scrim (no heavy blur) so the player can see the glowing arena perimeter particles behind the popup!
        graphics.fill(0, 0, this.width, this.height, 0x7A05070B);

        int accentColor = switch (this.risk) {
            case SAFE -> 0xFF2EE062;
            case CAUTION -> 0xFFFFBF26;
            case DANGER -> 0xFFFF3838;
        };
        int bannerBg = switch (this.risk) {
            case SAFE -> 0xD810381C;
            case CAUTION -> 0xD840300A;
            case DANGER -> 0xD84A1010;
        };

        int x0 = this.panelLeft;
        int y0 = this.panelTop;
        int x1 = x0 + PANEL_WIDTH;
        int y1 = y0 + this.panelHeight;

        // Outer drop shadow & crisp dark chassis
        graphics.fill(x0 - 3, y0 - 3, x1 + 3, y1 + 3, 0xAA000000);
        graphics.fill(x0, y0, x1, y1, 0xEE141821);

        // Colored outer border matching validation risk
        graphics.fill(x0, y0, x1, y0 + 2, accentColor);
        graphics.fill(x0, y1 - 2, x1, y1, accentColor);
        graphics.fill(x0, y0, x0 + 2, y1, accentColor);
        graphics.fill(x1 - 2, y0, x1, y1, accentColor);

        // Racing header bar
        graphics.fill(x0 + 2, y0 + 2, x1 - 2, y0 + 28, 0xFF1E2433);
        graphics.fill(x0 + 2, y0 + 28, x1 - 2, y0 + 29, 0x66FFFFFF);

        // Risk status banner
        graphics.fill(x0 + 10, y0 + 35, x1 - 10, y0 + 55, bannerBg);
        graphics.fill(x0 + 10, y0 + 35, x0 + 13, y0 + 55, accentColor);

        // Scan details inset box
        int detailsTop = y0 + 61;
        int detailsBottom = y1 - 54;
        graphics.fill(x0 + 10, detailsTop, x1 - 10, detailsBottom, 0x990B0E14);
        graphics.fill(x0 + 10, detailsTop, x1 - 10, detailsTop + 1, 0x33FFFFFF);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);

        int centerX = this.panelLeft + PANEL_WIDTH / 2;
        int x0 = this.panelLeft;
        int y0 = this.panelTop;

        // Header title & arena scale
        Component header = switch (this.arenaType) {
            case MEGA_CIRCUIT -> Component.translatable("screen.rchotwheels.arena_confirm.header_mega")
                    .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD);
            case BATTLE_ARENA -> Component.translatable("screen.rchotwheels.arena_confirm.header_battle")
                    .withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD);
            default -> Component.translatable("screen.rchotwheels.arena_confirm.header_gp")
                    .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
        };
        graphics.drawCenteredString(this.font, header, centerX, y0 + 11, 0xFFFFFF);

        // Risk status badge text
        Component statusText = switch (this.risk) {
            case SAFE -> Component.translatable("screen.rchotwheels.arena_confirm.status_safe")
                    .withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD);
            case CAUTION -> Component.translatable("screen.rchotwheels.arena_confirm.status_caution")
                    .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
            case DANGER -> Component.translatable("screen.rchotwheels.arena_confirm.status_danger")
                    .withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
        };
        graphics.drawCenteredString(this.font, statusText, centerX, y0 + 41, 0xFFFFFF);

        // Scan breakdown lines
        int lineY = y0 + 67;
        for (Component line : detailLines) {
            graphics.drawString(this.font, line, x0 + 17, lineY, 0xFFFFFF, true);
            lineY += 13;
        }

        // Bottom destruction reminder above buttons
        Component footerNote = (this.risk == ArenaSiteValidator.RiskLevel.DANGER)
                ? Component.translatable("screen.rchotwheels.arena_confirm.footer_danger")
                        .withStyle(ChatFormatting.RED)
                : Component.translatable("screen.rchotwheels.arena_confirm.footer_info")
                        .withStyle(ChatFormatting.GRAY);
        graphics.drawCenteredString(this.font, footerNote, centerX, y0 + this.panelHeight - 46, 0xFFFFFF);
    }
}
