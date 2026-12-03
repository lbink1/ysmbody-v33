package com.example.ysmbody.client;

import com.example.ysmbody.YsmBodyMod;
import com.example.ysmbody.data.BodyContents;
import com.example.ysmbody.data.PlayerBodyAttachment;
import com.example.ysmbody.menu.BodyStatusMenu;
import com.example.ysmbody.network.DetachBodyPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

public class BodyStatusScreen extends AbstractContainerScreen<BodyStatusMenu> {
    private Button detachBtn;

    public BodyStatusScreen(BodyStatusMenu menu, Inventory playerInv, Component title) {
        super(menu, playerInv, title);
        this.imageWidth = 240;
        this.imageHeight = 194;
    }

    @Override
    protected void init() {
        super.init();
        int left = this.leftPos;
        int top = this.topPos;

        detachBtn = Button.builder(Component.literal("脱离身体 (留在原地)"), b -> {
            PacketDistributor.sendToServer(new DetachBodyPayload());
            this.onClose();
        }).bounds(left + 20, top + 88, 200, 18).build();
        this.addRenderableWidget(detachBtn);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int left = this.leftPos;
        int top = this.topPos;

        // Main container panel
        graphics.fill(left, top, left + this.imageWidth, top + this.imageHeight, 0xEE181C26);
        graphics.renderOutline(left, top, this.imageWidth, this.imageHeight, 0xFF6B7BA4);

        // Equipped body icon preview box
        int bodySlotX = left + 20;
        int bodySlotY = top + 24;
        graphics.fill(bodySlotX, bodySlotY, bodySlotX + 20, bodySlotY + 20, 0xFF2D3548);
        graphics.renderOutline(bodySlotX, bodySlotY, 20, 20, 0xFF99B2E6);

        // Special accessory slot frame (aligned with Slot 0 at x=112, y=68)
        int spX = left + 111;
        int spY = top + 67;
        graphics.fill(spX, spY, spX + 18, spY + 18, 0xFF262D3F);
        graphics.renderOutline(spX, spY, 18, 18, 0xFFE5B567);

        // Player inventory & hotbar slot backgrounds
        for (int i = 1; i < this.menu.slots.size(); i++) {
            Slot s = this.menu.slots.get(i);
            int sx = left + s.x - 1;
            int sy = top + s.y - 1;
            graphics.fill(sx, sy, sx + 18, sy + 18, 0xFF232836);
            graphics.renderOutline(sx, sy, 18, 18, 0xFF4A5572);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawCenteredString(this.font, "§b§l当前身体状态", this.imageWidth / 2, 8, 0xFFFFFF);
        graphics.drawCenteredString(this.font, "§6特殊装备栏", this.imageWidth / 2, 56, 0xE5B567);

        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            PlayerBodyAttachment att = mc.player.getData(YsmBodyMod.PLAYER_BODY);
            ItemStack body = att.getEquippedBody();
            int bodySlotX = 20;
            int bodySlotY = 24;

            if (!body.isEmpty()) {
                graphics.renderItem(body, bodySlotX + 2, bodySlotY + 2);
                BodyContents contents = body.get(YsmBodyMod.BODY_CONTENTS.get());
                if (contents != null) {
                    graphics.drawString(this.font, "§f模型: §e" + contents.modelDisplayName(), bodySlotX + 28, bodySlotY + 2, 0xFFFFFF);
                    graphics.drawString(this.font, "§f署名: §6" + contents.getEffectiveOverheadName(), bodySlotX + 28, bodySlotY + 13, 0xFFFFFF);

                    if (mc.player.hasEffect(YsmBodyMod.SOUL_BINDING_EFFECT)) {
                        detachBtn.setMessage(Component.literal("§c我无法离开这具身体"));
                        detachBtn.active = false;
                    } else if (contents.bindingCursed()) {
                        detachBtn.setMessage(Component.literal("§c此身体已被诅咒，无法脱离附身"));
                        detachBtn.active = false;
                    } else {
                        detachBtn.setMessage(Component.literal("脱离身体 (留在原地)"));
                        detachBtn.active = true;
                    }
                }
            } else {
                graphics.drawString(this.font, "§7当前状态: §a史莱姆灵魂形态", bodySlotX + 28, bodySlotY + 2, 0xAAAAAA);
                graphics.drawString(this.font, "§7右键地上的身体或盔甲架进入", bodySlotX + 28, bodySlotY + 13, 0x888888);
                detachBtn.setMessage(Component.literal("当前未穿戴身体"));
                detachBtn.active = false;
            }
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);

        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && !mc.player.getData(YsmBodyMod.PLAYER_BODY).hasBody()) {
            // Lock special accessory slot and main inventory slots while in slime form
            Slot spSlot = this.menu.slots.get(0);
            graphics.fill(this.leftPos + spSlot.x, this.topPos + spSlot.y, this.leftPos + spSlot.x + 16, this.topPos + spSlot.y + 16, 0xCC3A1010);
            graphics.drawCenteredString(this.font, "§c×", this.leftPos + spSlot.x + 8, this.topPos + spSlot.y + 4, 0xFF5555);

            for (int i = 1; i <= 27; i++) {
                Slot s = this.menu.slots.get(i);
                graphics.fill(this.leftPos + s.x, this.topPos + s.y, this.leftPos + s.x + 16, this.topPos + s.y + 16, 0xCC3A1010);
                graphics.drawCenteredString(this.font, "§c×", this.leftPos + s.x + 8, this.topPos + s.y + 4, 0xFF5555);
            }
        }

        this.renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
