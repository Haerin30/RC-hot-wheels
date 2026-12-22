package com.rchotwheels.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.rchotwheels.entity.CarVariant;
import com.rchotwheels.event.RaceEventManager;
import com.rchotwheels.event.RaceMode;
import com.rchotwheels.network.RaceLobbyActionPayload;
import com.rchotwheels.network.RaceLobbySyncPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.UUID;

/**
 * Interactive Race Setup & Multiplayer Lobby popup opened when right-clicking an RC Race Organizer.
 * Allows selecting Race Mode (Grand Prix vs AI, Multiplayer PvP, Solo Time Trial), Lap Count (1-10),
 * and managing live multiplayer lobby players (Join, Ready, Leave, Start Race, Cancel).
 */
public class RaceLobbyScreen extends Screen {
    private static final int PANEL_WIDTH = 348;
    private static final int PANEL_HEIGHT = 256;

    private RaceLobbySyncPayload state;
    private boolean closedByServer = false;

    private int panelLeft;
    private int panelTop;

    private Button modePrevBtn;
    private Button modeNextBtn;
    private Button lapsDecBtn;
    private Button lapsIncBtn;

    public RaceLobbyScreen(RaceLobbySyncPayload initialState) {
        super(Component.translatable("screen.rchotwheels.race_lobby.title"));
        this.state = initialState;
    }

    public UUID getOrganizerUuid() {
        return this.state.organizerUuid();
    }

    public void updateState(RaceLobbySyncPayload newState) {
        this.state = newState;
        if (this.minecraft != null) {
            this.rebuildWidgets();
        }
    }

    public void closeFromServer() {
        this.closedByServer = true;
        onClose();
    }

    @Override
    protected void init() {
        this.panelLeft = (this.width - PANEL_WIDTH) / 2;
        this.panelTop = (this.height - PANEL_HEIGHT) / 2;

        int x0 = this.panelLeft;
        int y0 = this.panelTop;
        boolean isHost = state.viewerIsHost();

        // Top controls row: Mode selector (left) & Lap selector (right)
        int controlsY = y0 + 46;

        this.modePrevBtn = Button.builder(Component.literal("<"), b -> sendAction(RaceLobbyActionPayload.ACTION_MODE_PREV))
                .bounds(x0 + 14, controlsY, 18, 18)
                .build();
        this.modeNextBtn = Button.builder(Component.literal(">"), b -> sendAction(RaceLobbyActionPayload.ACTION_MODE_NEXT))
                .bounds(x0 + 188, controlsY, 18, 18)
                .build();
        this.modePrevBtn.active = isHost;
        this.modeNextBtn.active = isHost;

        this.lapsDecBtn = Button.builder(Component.literal("-"), b -> sendAction(RaceLobbyActionPayload.ACTION_LAPS_DEC))
                .bounds(x0 + 224, controlsY, 20, 18)
                .build();
        this.lapsIncBtn = Button.builder(Component.literal("+"), b -> sendAction(RaceLobbyActionPayload.ACTION_LAPS_INC))
                .bounds(x0 + 314, controlsY, 20, 18)
                .build();
        this.lapsDecBtn.active = isHost && state.laps() > RaceEventManager.MIN_LAPS;
        this.lapsIncBtn.active = isHost && state.laps() < RaceEventManager.MAX_LAPS;

        addRenderableWidget(this.modePrevBtn);
        addRenderableWidget(this.modeNextBtn);
        addRenderableWidget(this.lapsDecBtn);
        addRenderableWidget(this.lapsIncBtn);

        // Bottom action buttons depend on whether the viewer is Host, Joined Guest, or Unjoined Guest
        int btnY = y0 + PANEL_HEIGHT - 28;
        if (isHost) {
            Button cancelBtn = Button.builder(
                            Component.translatable("screen.rchotwheels.race_lobby.cancel_lobby").withStyle(ChatFormatting.RED),
                            b -> sendAction(RaceLobbyActionPayload.ACTION_CANCEL_LOBBY))
                    .bounds(x0 + 14, btnY, 102, 20)
                    .build();

            Button closeBtn = Button.builder(
                            Component.translatable("screen.rchotwheels.race_lobby.close"),
                            b -> onClose())
                    .bounds(x0 + 124, btnY, 72, 20)
                    .build();

            Button startBtn = Button.builder(
                            Component.translatable("screen.rchotwheels.race_lobby.start_race")
                                    .withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
                            b -> sendAction(RaceLobbyActionPayload.ACTION_START_RACE))
                    .bounds(x0 + 204, btnY, 130, 20)
                    .build();
            startBtn.active = canHostStart();

            addRenderableWidget(cancelBtn);
            addRenderableWidget(closeBtn);
            addRenderableWidget(startBtn);
        } else if (state.viewerJoined()) {
            Button leaveBtn = Button.builder(
                            Component.translatable("screen.rchotwheels.race_lobby.leave").withStyle(ChatFormatting.RED),
                            b -> sendAction(RaceLobbyActionPayload.ACTION_LEAVE))
                    .bounds(x0 + 14, btnY, 96, 20)
                    .build();

            Button closeBtn = Button.builder(
                            Component.translatable("screen.rchotwheels.race_lobby.close"),
                            b -> onClose())
                    .bounds(x0 + 118, btnY, 76, 20)
                    .build();

            Component readyLabel = state.viewerReady()
                    ? Component.translatable("screen.rchotwheels.race_lobby.unready").withStyle(ChatFormatting.YELLOW)
                    : Component.translatable("screen.rchotwheels.race_lobby.ready").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD);
            Button readyBtn = Button.builder(readyLabel, b -> sendAction(RaceLobbyActionPayload.ACTION_TOGGLE_READY))
                    .bounds(x0 + 202, btnY, 132, 20)
                    .build();
            readyBtn.active = state.viewerHasCar() || state.viewerReady();

            addRenderableWidget(leaveBtn);
            addRenderableWidget(closeBtn);
            addRenderableWidget(readyBtn);
        } else {
            Button closeBtn = Button.builder(
                            Component.translatable("screen.rchotwheels.race_lobby.close"),
                            b -> onClose())
                    .bounds(x0 + 14, btnY, 130, 20)
                    .build();

            Button joinBtn = Button.builder(
                            Component.translatable("screen.rchotwheels.race_lobby.join").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                            b -> sendAction(RaceLobbyActionPayload.ACTION_JOIN))
                    .bounds(x0 + 158, btnY, 176, 20)
                    .build();
            joinBtn.active = state.players().size() < RaceEventManager.MAX_LOBBY_PLAYERS;

            addRenderableWidget(closeBtn);
            addRenderableWidget(joinBtn);
        }
    }

    private boolean canHostStart() {
        RaceMode mode = RaceMode.byId(state.modeId());
        if (!state.viewerHasCar()) {
            return false;
        }
        if (mode.isSoloOnly()) {
            return true;
        }
        int validReady = 0;
        for (RaceLobbySyncPayload.LobbyPlayerEntry entry : state.players()) {
            if (!entry.hasCar()) {
                continue;
            }
            if (!entry.isHost() && !entry.ready()) {
                return false;
            }
            validReady++;
        }
        return validReady >= mode.getMinPlayers();
    }

    private void sendAction(int actionId) {
        PacketDistributor.sendToServer(new RaceLobbyActionPayload(state.organizerUuid(), actionId));
    }

    @Override
    public void onClose() {
        if (!this.closedByServer) {
            sendAction(RaceLobbyActionPayload.ACTION_CLOSE_VIEW);
        }
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, this.width, this.height, 0x8006080D);

        int x0 = this.panelLeft;
        int y0 = this.panelTop;
        int x1 = x0 + PANEL_WIDTH;
        int y1 = y0 + PANEL_HEIGHT;

        int accent = 0xFFFFB703; // Championship Gold
        int cyanAccent = 0xFF28F0FF;

        // Outer shadow & dark motorsport chassis
        graphics.fill(x0 - 3, y0 - 3, x1 + 3, y1 + 3, 0xAA000000);
        graphics.fill(x0, y0, x1, y1, 0xF0121620);

        // Crisp border
        graphics.fill(x0, y0, x1, y0 + 2, accent);
        graphics.fill(x0, y1 - 2, x1, y1, cyanAccent);
        graphics.fill(x0, y0, x0 + 2, y1, accent);
        graphics.fill(x1 - 2, y0, x1, y1, cyanAccent);

        // Header bar
        graphics.fill(x0 + 2, y0 + 2, x1 - 2, y0 + 30, 0xFF1C2333);
        graphics.fill(x0 + 2, y0 + 30, x1 - 2, y0 + 31, 0x55FFFFFF);

        // Mode & Lap selector inset cards
        graphics.fill(x0 + 10, y0 + 35, x0 + 210, y0 + 82, 0xAA0B0E15);
        graphics.fill(x0 + 216, y0 + 35, x1 - 10, y0 + 82, 0xAA0B0E15);

        // Multiplayer Roster box
        int rosterTop = y0 + 88;
        int rosterBottom = y0 + PANEL_HEIGHT - 54;
        graphics.fill(x0 + 10, rosterTop, x1 - 10, rosterBottom, 0xBB0A0D14);
        graphics.fill(x0 + 10, rosterTop, x1 - 10, rosterTop + 16, 0xFF1A2130);
        graphics.fill(x0 + 10, rosterTop + 16, x1 - 10, rosterTop + 17, 0x44FFFFFF);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);

        int x0 = this.panelLeft;
        int y0 = this.panelTop;
        int x1 = x0 + PANEL_WIDTH;
        int centerX = x0 + PANEL_WIDTH / 2;

        // Header title & circuit name
        graphics.drawCenteredString(this.font,
                Component.translatable("screen.rchotwheels.race_lobby.header").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                centerX, y0 + 6, 0xFFFFFF);
        graphics.drawCenteredString(this.font,
                Component.literal(state.arenaName()).withStyle(ChatFormatting.AQUA),
                centerX, y0 + 18, 0xFFFFFF);

        // Mode section
        RaceMode mode = RaceMode.byId(state.modeId());
        graphics.drawString(this.font,
                Component.translatable("screen.rchotwheels.race_lobby.mode_label").withStyle(ChatFormatting.GRAY),
                x0 + 15, y0 + 37, 0xFFFFFF, true);
        Component modeName = getModeName(mode);
        graphics.drawCenteredString(this.font, modeName, x0 + 110, y0 + 51, 0xFFFFFF);

        // Compact mode description
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(x0 + 14, y0 + 70, 0);
        pose.scale(0.80F, 0.80F, 1.0F);
        graphics.drawString(this.font, getModeDesc(mode), 0, 0, 0xFFB8C4D8, false);
        pose.popPose();

        // Laps section
        graphics.drawString(this.font,
                Component.translatable("screen.rchotwheels.race_lobby.laps_label").withStyle(ChatFormatting.GRAY),
                x0 + 224, y0 + 37, 0xFFFFFF, true);
        String lapsText = state.laps() + (state.laps() == 1 ? " LAP" : " LAPS");
        graphics.drawCenteredString(this.font,
                Component.literal(lapsText).withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD),
                x0 + 279, y0 + 51, 0xFFFFFF);

        pose.pushPose();
        pose.translate(x0 + 224, y0 + 70, 0);
        pose.scale(0.80F, 0.80F, 1.0F);
        graphics.drawString(this.font, Component.translatable("screen.rchotwheels.race_lobby.laps_hint"), 0, 0, 0xFF8C9BB2, false);
        pose.popPose();

        // Roster header
        int rosterTop = y0 + 88;
        List<RaceLobbySyncPayload.LobbyPlayerEntry> players = state.players();
        graphics.drawString(this.font,
                Component.translatable("screen.rchotwheels.race_lobby.roster_header", players.size(), RaceEventManager.MAX_LOBBY_PLAYERS)
                        .withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD),
                x0 + 16, rosterTop + 4, 0xFFFFFF, true);

        pose.pushPose();
        pose.translate(x0 + 178, rosterTop + 5, 0);
        pose.scale(0.78F, 0.78F, 1.0F);
        graphics.drawString(this.font,
                Component.translatable("screen.rchotwheels.race_lobby.invite_tip"),
                0, 0, 0xFF7CE8FF, false);
        pose.popPose();

        // Roster rows (up to 8 players, crisp 12px rows)
        int rowY = rosterTop + 20;
        for (int i = 0; i < players.size() && i < RaceEventManager.MAX_LOBBY_PLAYERS; i++) {
            RaceLobbySyncPayload.LobbyPlayerEntry entry = players.get(i);
            int rowBg = (i % 2 == 0) ? 0x66161C28 : 0x44101520;
            graphics.fill(x0 + 13, rowY - 1, x1 - 13, rowY + 10, rowBg);

            // Mini RC car icon
            if (entry.hasCar()) {
                CarVariant variant = CarVariant.byId(entry.carVariantId());
                ItemStack icon = new ItemStack(variant.getLooseCarItem());
                pose.pushPose();
                pose.translate(x0 + 16, rowY - 1, 0);
                pose.scale(0.62F, 0.62F, 1.0F);
                graphics.renderItem(icon, 0, 0);
                pose.popPose();
            } else {
                graphics.drawString(this.font, Component.literal("!").withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
                        x0 + 19, rowY + 1, 0xFFFFFF, true);
            }

            // Player name + [HOST]
            String nameLabel = entry.playerName();
            if (nameLabel.length() > 14) {
                nameLabel = nameLabel.substring(0, 13) + ".";
            }
            Component nameComp = entry.isHost()
                    ? Component.literal(nameLabel).withStyle(ChatFormatting.WHITE)
                            .append(Component.literal(" [HOST]").withStyle(ChatFormatting.GOLD))
                    : Component.literal(nameLabel).withStyle(ChatFormatting.WHITE);
            graphics.drawString(this.font, nameComp, x0 + 30, rowY + 1, 0xFFFFFF, true);

            // Car casting label
            if (entry.hasCar()) {
                CarVariant variant = CarVariant.byId(entry.carVariantId());
                Component carComp = Component.literal(formatCarShort(variant)).withStyle(variant.getRarityColor());
                graphics.drawString(this.font, carComp, x0 + 178, rowY + 1, 0xFFFFFF, true);
            } else {
                graphics.drawString(this.font,
                        Component.translatable("screen.rchotwheels.race_lobby.no_car_short").withStyle(ChatFormatting.RED),
                        x0 + 178, rowY + 1, 0xFFFFFF, true);
            }

            // Ready status badge on right
            Component badge;
            if (!entry.hasCar()) {
                badge = Component.literal("NO CAR").withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
            } else if (entry.ready() || entry.isHost()) {
                badge = Component.literal("READY").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD);
            } else {
                badge = Component.literal("WAIT").withStyle(ChatFormatting.YELLOW);
            }
            int bw = this.font.width(badge);
            graphics.drawString(this.font, badge, x1 - 17 - bw, rowY + 1, 0xFFFFFF, true);

            rowY += 12;
        }

        // Bottom info / status hint line just above buttons
        int statusY = y0 + PANEL_HEIGHT - 46;
        Component statusLine = resolveFooterStatus(mode, players);
        graphics.drawCenteredString(this.font, statusLine, centerX, statusY, 0xFFFFFF);
    }

    private Component resolveFooterStatus(RaceMode mode, List<RaceLobbySyncPayload.LobbyPlayerEntry> players) {
        if (!state.statusHint().isEmpty()) {
            return Component.literal(state.statusHint()).withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
        }
        if (!state.viewerHasCar()) {
            return Component.translatable("screen.rchotwheels.race_lobby.hint_need_car").withStyle(ChatFormatting.RED);
        }
        if (mode == RaceMode.MULTIPLAYER_VERSUS && players.size() < 2) {
            return Component.translatable("screen.rchotwheels.race_lobby.hint_need_pvp").withStyle(ChatFormatting.GOLD);
        }
        if (mode == RaceMode.GRAND_PRIX) {
            int aiFill = Math.max(0, 4 - players.size());
            if (aiFill > 0) {
                return Component.translatable("screen.rchotwheels.race_lobby.hint_ai_fill", players.size(), aiFill)
                        .withStyle(ChatFormatting.GRAY);
            }
            return Component.translatable("screen.rchotwheels.race_lobby.hint_full_players", players.size())
                    .withStyle(ChatFormatting.GREEN);
        }
        if (mode == RaceMode.TIME_TRIAL) {
            return Component.translatable("screen.rchotwheels.race_lobby.hint_time_trial").withStyle(ChatFormatting.AQUA);
        }
        return Component.translatable("screen.rchotwheels.race_lobby.hint_pvp_ready", players.size())
                .withStyle(ChatFormatting.GREEN);
    }

    private static Component getModeName(RaceMode mode) {
        return switch (mode) {
            case GRAND_PRIX -> Component.translatable("screen.rchotwheels.race_lobby.mode.grand_prix")
                    .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
            case MULTIPLAYER_VERSUS -> Component.translatable("screen.rchotwheels.race_lobby.mode.pvp")
                    .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD);
            case TIME_TRIAL -> Component.translatable("screen.rchotwheels.race_lobby.mode.time_trial")
                    .withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD);
        };
    }

    private static Component getModeDesc(RaceMode mode) {
        return switch (mode) {
            case GRAND_PRIX -> Component.translatable("screen.rchotwheels.race_lobby.mode.grand_prix_desc");
            case MULTIPLAYER_VERSUS -> Component.translatable("screen.rchotwheels.race_lobby.mode.pvp_desc");
            case TIME_TRIAL -> Component.translatable("screen.rchotwheels.race_lobby.mode.time_trial_desc");
        };
    }

    private static String formatCarShort(CarVariant variant) {
        return switch (variant) {
            case FLAME_RUNNER -> "Flame Runner";
            case MCLAREN -> "McLaren P1";
            case PORSCHE_GT -> "Porsche GT3";
            case LAMBORGHINI -> "Lamborghini";
            case F1_RACER -> "Formula 1";
            case BUGATTI -> "Bugatti";
        };
    }
}
