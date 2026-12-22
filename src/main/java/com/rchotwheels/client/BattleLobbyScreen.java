package com.rchotwheels.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.rchotwheels.entity.MilitaryVariant;
import com.rchotwheels.event.BattleEventManager;
import com.rchotwheels.event.BattleMode;
import com.rchotwheels.network.BattleLobbyActionPayload;
import com.rchotwheels.network.BattleLobbySyncPayload;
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
 * Tactical Military Battle Setup & Multiplayer Lobby popup opened via the RC Battle Organizer!
 */
public class BattleLobbyScreen extends Screen {
    private static final int PANEL_WIDTH = 348;
    private static final int PANEL_HEIGHT = 252;

    private BattleLobbySyncPayload state;
    private boolean closedByServer = false;
    private int panelLeft;
    private int panelTop;

    public BattleLobbyScreen(BattleLobbySyncPayload initial) {
        super(Component.translatable("screen.rchotwheels.battle_lobby.title"));
        this.state = initial;
    }

    public UUID getOrganizerUuid() {
        return this.state.organizerUuid();
    }

    public void updateState(BattleLobbySyncPayload newState) {
        this.state = newState;
        if (this.minecraft != null) this.rebuildWidgets();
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

        int ctrlY = y0 + 46;
        Button prevBtn = Button.builder(Component.literal("<"), b -> send(BattleLobbyActionPayload.ACTION_MODE_PREV))
                .bounds(x0 + 14, ctrlY, 20, 18).build();
        Button nextBtn = Button.builder(Component.literal(">"), b -> send(BattleLobbyActionPayload.ACTION_MODE_NEXT))
                .bounds(x0 + 216, ctrlY, 20, 18).build();
        prevBtn.active = isHost;
        nextBtn.active = isHost;
        addRenderableWidget(prevBtn);
        addRenderableWidget(nextBtn);

        int btnY = y0 + PANEL_HEIGHT - 28;
        if (isHost) {
            addRenderableWidget(Button.builder(
                            Component.translatable("screen.rchotwheels.race_lobby.cancel_lobby").withStyle(ChatFormatting.RED),
                            b -> send(BattleLobbyActionPayload.ACTION_CANCEL_LOBBY))
                    .bounds(x0 + 14, btnY, 102, 20).build());
            addRenderableWidget(Button.builder(
                            Component.translatable("screen.rchotwheels.race_lobby.close"),
                            b -> onClose())
                    .bounds(x0 + 124, btnY, 72, 20).build());
            Button startBtn = Button.builder(
                            Component.translatable("screen.rchotwheels.battle_lobby.start").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
                            b -> send(BattleLobbyActionPayload.ACTION_START_BATTLE))
                    .bounds(x0 + 204, btnY, 130, 20).build();
            startBtn.active = canHostStart();
            addRenderableWidget(startBtn);
        } else if (state.viewerJoined()) {
            addRenderableWidget(Button.builder(
                            Component.translatable("screen.rchotwheels.race_lobby.leave").withStyle(ChatFormatting.RED),
                            b -> send(BattleLobbyActionPayload.ACTION_LEAVE))
                    .bounds(x0 + 14, btnY, 96, 20).build());
            addRenderableWidget(Button.builder(
                            Component.translatable("screen.rchotwheels.race_lobby.close"),
                            b -> onClose())
                    .bounds(x0 + 118, btnY, 76, 20).build());
            Component readyLbl = state.viewerReady()
                    ? Component.translatable("screen.rchotwheels.race_lobby.unready").withStyle(ChatFormatting.YELLOW)
                    : Component.translatable("screen.rchotwheels.race_lobby.ready").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD);
            Button readyBtn = Button.builder(readyLbl, b -> send(BattleLobbyActionPayload.ACTION_TOGGLE_READY))
                    .bounds(x0 + 202, btnY, 132, 20).build();
            readyBtn.active = state.viewerHasVehicle() || state.viewerReady();
            addRenderableWidget(readyBtn);
        } else {
            addRenderableWidget(Button.builder(
                            Component.translatable("screen.rchotwheels.race_lobby.close"),
                            b -> onClose())
                    .bounds(x0 + 14, btnY, 130, 20).build());
            Button joinBtn = Button.builder(
                            Component.translatable("screen.rchotwheels.battle_lobby.join").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
                            b -> send(BattleLobbyActionPayload.ACTION_JOIN))
                    .bounds(x0 + 158, btnY, 176, 20).build();
            joinBtn.active = state.players().size() < BattleEventManager.MAX_LOBBY_PLAYERS;
            addRenderableWidget(joinBtn);
        }
    }

    private boolean canHostStart() {
        BattleMode mode = BattleMode.byId(state.modeId());
        if (!state.viewerHasVehicle()) return false;
        if (mode.isSoloOnly()) return true;
        int valid = 0;
        for (BattleLobbySyncPayload.LobbyEntry e : state.players()) {
            if (!e.hasVehicle()) continue;
            if (!e.isHost() && !e.ready()) return false;
            valid++;
        }
        return valid >= mode.getMinPlayers();
    }

    private void send(int action) {
        PacketDistributor.sendToServer(new BattleLobbyActionPayload(state.organizerUuid(), action));
    }

    @Override
    public void onClose() {
        if (!this.closedByServer) send(BattleLobbyActionPayload.ACTION_CLOSE_VIEW);
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, this.width, this.height, 0x80060906);
        int x0 = panelLeft, y0 = panelTop, x1 = x0 + PANEL_WIDTH, y1 = y0 + PANEL_HEIGHT;

        int olive = 0xFF66CC44;
        int amber = 0xFFFFB703;
        g.fill(x0 - 3, y0 - 3, x1 + 3, y1 + 3, 0xAA000000);
        g.fill(x0, y0, x1, y1, 0xF0121814);
        g.fill(x0, y0, x1, y0 + 2, olive);
        g.fill(x0, y1 - 2, x1, y1, amber);
        g.fill(x0, y0, x0 + 2, y1, olive);
        g.fill(x1 - 2, y0, x1, y1, amber);

        g.fill(x0 + 2, y0 + 2, x1 - 2, y0 + 30, 0xFF1A261E);
        g.fill(x0 + 10, y0 + 35, x0 + 242, y0 + 82, 0xAA0B100D);
        g.fill(x0 + 248, y0 + 35, x1 - 10, y0 + 82, 0xAA0B100D);

        int rTop = y0 + 88;
        int rBot = y0 + PANEL_HEIGHT - 54;
        g.fill(x0 + 10, rTop, x1 - 10, rBot, 0xBB0A0E0C);
        g.fill(x0 + 10, rTop, x1 - 10, rTop + 16, 0xFF1B281F);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        int x0 = panelLeft, y0 = panelTop, x1 = x0 + PANEL_WIDTH, cx = x0 + PANEL_WIDTH / 2;

        g.drawCenteredString(this.font,
                Component.translatable("screen.rchotwheels.battle_lobby.header").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
                cx, y0 + 6, 0xFFFFFF);
        g.drawCenteredString(this.font, Component.literal(state.arenaName()).withStyle(ChatFormatting.GOLD), cx, y0 + 18, 0xFFFFFF);

        BattleMode mode = BattleMode.byId(state.modeId());
        g.drawString(this.font, Component.literal("BATTLE MODE").withStyle(ChatFormatting.GRAY), x0 + 15, y0 + 37, 0xFFFFFF, true);
        g.drawCenteredString(this.font, getModeName(mode), x0 + 126, y0 + 51, 0xFFFFFF);

        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(x0 + 15, y0 + 70, 0);
        pose.scale(0.80F, 0.80F, 1.0F);
        g.drawString(this.font, getModeDesc(mode), 0, 0, 0xFFB8C8B8, false);
        pose.popPose();

        g.drawString(this.font, Component.literal("ARMOR").withStyle(ChatFormatting.GRAY), x0 + 256, y0 + 37, 0xFFFFFF, true);
        g.drawCenteredString(this.font, Component.literal("4 LIVES").withStyle(ChatFormatting.RED, ChatFormatting.BOLD), x0 + 293, y0 + 50, 0xFFFFFF);
        g.drawCenteredString(this.font, Component.literal("\u2665\u2665\u2665\u2665").withStyle(ChatFormatting.GREEN), x0 + 293, y0 + 65, 0xFFFFFF);

        int rTop = y0 + 88;
        List<BattleLobbySyncPayload.LobbyEntry> players = state.players();
        g.drawString(this.font, Component.literal("BATTLE LOBBY (" + players.size() + "/8)").withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD),
                x0 + 16, rTop + 4, 0xFFFFFF, true);

        int rowY = rTop + 20;
        for (int i = 0; i < players.size() && i < 8; i++) {
            BattleLobbySyncPayload.LobbyEntry e = players.get(i);
            g.fill(x0 + 13, rowY - 1, x1 - 13, rowY + 10, (i % 2 == 0) ? 0x6616221A : 0x44101A14);

            if (e.hasVehicle()) {
                MilitaryVariant mv = MilitaryVariant.byId(e.vehicleVariantId());
                pose.pushPose();
                pose.translate(x0 + 16, rowY - 1, 0);
                pose.scale(0.62F, 0.62F, 1.0F);
                g.renderItem(new ItemStack(mv.getVehicleItem()), 0, 0);
                pose.popPose();
            } else {
                g.drawString(this.font, Component.literal("!").withStyle(ChatFormatting.RED, ChatFormatting.BOLD), x0 + 19, rowY + 1, 0xFFFFFF, true);
            }

            String nm = e.playerName().length() > 14 ? e.playerName().substring(0, 13) + "." : e.playerName();
            Component nameComp = e.isHost()
                    ? Component.literal(nm).withStyle(ChatFormatting.WHITE).append(Component.literal(" [HOST]").withStyle(ChatFormatting.GOLD))
                    : Component.literal(nm).withStyle(ChatFormatting.WHITE);
            g.drawString(this.font, nameComp, x0 + 30, rowY + 1, 0xFFFFFF, true);

            if (e.hasVehicle()) {
                MilitaryVariant mv = MilitaryVariant.byId(e.vehicleVariantId());
                g.drawString(this.font, Component.literal(mv.getShortName()).withStyle(mv.getColor()), x0 + 178, rowY + 1, 0xFFFFFF, true);
            } else {
                g.drawString(this.font, Component.literal("No Tank/SPAA").withStyle(ChatFormatting.RED), x0 + 178, rowY + 1, 0xFFFFFF, true);
            }

            Component badge = !e.hasVehicle()
                    ? Component.literal("NO UNIT").withStyle(ChatFormatting.RED, ChatFormatting.BOLD)
                    : ((e.ready() || e.isHost())
                    ? Component.literal("READY").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD)
                    : Component.literal("WAIT").withStyle(ChatFormatting.YELLOW));
            g.drawString(this.font, badge, x1 - 17 - this.font.width(badge), rowY + 1, 0xFFFFFF, true);
            rowY += 12;
        }

        Component footer = !state.statusHint().isEmpty()
                ? Component.literal(state.statusHint()).withStyle(ChatFormatting.RED, ChatFormatting.BOLD)
                : (!state.viewerHasVehicle()
                ? Component.literal("Deploy & pair an RC Tank or SPAA nearby to fight!").withStyle(ChatFormatting.RED)
                : Component.literal("SPACE / Left-Click: Fire Cannon/AA  |  Last Standing Wins Trophies!").withStyle(ChatFormatting.GRAY));
        g.drawCenteredString(this.font, footer, cx, y0 + PANEL_HEIGHT - 46, 0xFFFFFF);
    }

    private static Component getModeName(BattleMode mode) {
        return switch (mode) {
            case SKIRMISH_AI -> Component.literal("Tank Skirmish (vs AI)").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD);
            case MULTIPLAYER_PVP -> Component.literal("Multiplayer PvP").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD);
            case SOLO_SURVIVAL -> Component.literal("Solo Survival (1v3 AI)").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
        };
    }

    private static String getModeDesc(BattleMode mode) {
        return switch (mode) {
            case SKIRMISH_AI -> "Players + AI fill to 4 | 4 Lives | Trophies";
            case MULTIPLAYER_PVP -> "Human commanders only (2-8) | 4 Lives";
            case SOLO_SURVIVAL -> "Solo vs 3 AI Tanks/SPAAs | 4 Lives";
        };
    }
}
