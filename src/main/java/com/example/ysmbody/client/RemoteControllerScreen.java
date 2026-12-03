package com.example.ysmbody.client;

import com.example.ysmbody.data.RemoteEggData;
import com.example.ysmbody.network.UpdateRemoteControllerPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

public class RemoteControllerScreen extends Screen {
    private final boolean mainHand;
    private RemoteEggData data;

    private Button powerBtn;
    private Button lockBtn;
    private Button gearBtn;
    private Button aphrodisiacBtn;

    public RemoteControllerScreen(boolean mainHand, RemoteEggData data) {
        super(Component.translatable("gui.ysmbody.remote_controller_title"));
        this.mainHand = mainHand;
        this.data = data;
    }

    @Override
    protected void init() {
        super.init();
        int panelW = 210;
        int panelH = 156;
        int left = (this.width - panelW) / 2;
        int top = (this.height - panelH) / 2;

        powerBtn = Button.builder(Component.empty(), b -> {
            data = data.withEnabled(!data.enabled());
            sendUpdate();
            refreshButtons();
        }).bounds(left + 20, top + 34, 170, 20).build();

        gearBtn = Button.builder(Component.empty(), b -> {
            int nextGear = (data.clampedGear() % 3) + 1;
            data = data.withGear(nextGear);
            sendUpdate();
            refreshButtons();
        }).bounds(left + 20, top + 60, 170, 20).build();

        lockBtn = Button.builder(Component.empty(), b -> {
            data = data.withLocked(!data.locked());
            sendUpdate();
            refreshButtons();
        }).bounds(left + 20, top + 86, 170, 20).build();

        aphrodisiacBtn = Button.builder(Component.empty(), b -> {
            data = data.withAphrodisiac(!data.aphrodisiac());
            sendUpdate();
            refreshButtons();
        }).bounds(left + 20, top + 112, 170, 20).build();

        this.addRenderableWidget(powerBtn);
        this.addRenderableWidget(gearBtn);
        this.addRenderableWidget(lockBtn);
        this.addRenderableWidget(aphrodisiacBtn);
        refreshButtons();
    }

    private void refreshButtons() {
        powerBtn.setMessage(Component.literal(data.enabled() ? "§a开关状态: 已开启" : "§7开关状态: 已关闭"));
        String gearDesc = switch (data.clampedGear()) {
            case 1 -> "一档 (低频)";
            case 3 -> "三档 (强力持续)";
            default -> "二档 (标准)";
        };
        gearBtn.setMessage(Component.literal("§e档位调节: " + gearDesc));
        lockBtn.setMessage(Component.literal(data.locked() ? "§c取出锁定: 已上锁 (禁止自取)" : "§a取出锁定: 未上锁"));
        aphrodisiacBtn.setMessage(Component.literal(data.aphrodisiac() ? "§d§l催情模式: 已激活" : "§7催情模式: 关闭"));
    }

    private void sendUpdate() {
        PacketDistributor.sendToServer(new UpdateRemoteControllerPayload(mainHand, data));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics, mouseX, mouseY, partialTick);
        int panelW = 210;
        int panelH = 156;
        int left = (this.width - panelW) / 2;
        int top = (this.height - panelH) / 2;

        graphics.fill(left, top, left + panelW, top + panelH, 0xEE181C26);
        graphics.renderOutline(left, top, panelW, panelH, 0xFFE582B5);

        String shortId = data.linkUuid().substring(0, Math.min(6, data.linkUuid().length()));
        graphics.drawCenteredString(this.font, "§d§l跳蛋遥控器 §7[#" + shortId + "]", this.width / 2, top + 12, 0xFFFFFF);

        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
