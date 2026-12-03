package com.example.ysmbody.menu;

import com.example.ysmbody.YsmBodyMod;
import com.example.ysmbody.data.BodyContents;
import com.example.ysmbody.data.PlayerBodyAttachment;
import com.example.ysmbody.data.RemoteEggData;
import com.example.ysmbody.item.AphrodisiacCharmItem;
import com.example.ysmbody.logic.BodyLogicHandler;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public class BodyStatusMenu extends AbstractContainerMenu {
    private final Player player;
    private final SimpleContainer specialContainer;

    public BodyStatusMenu(int containerId, Inventory playerInv) {
        super(YsmBodyMod.BODY_STATUS_MENU.get(), containerId);
        this.player = playerInv.player;
        this.specialContainer = new SimpleContainer(1) {
            @Override
            public void setChanged() {
                super.setChanged();
                saveSpecialSlotToBody();
            }
        };

        PlayerBodyAttachment att = player.getData(YsmBodyMod.PLAYER_BODY);
        if (att.hasBody()) {
            BodyContents contents = att.getEquippedBody().get(YsmBodyMod.BODY_CONTENTS.get());
            if (contents != null && !contents.specialSlot().isEmpty()) {
                this.specialContainer.setItem(0, contents.specialSlot().copy());
            }
        }

        // Slot 0: Special accessory slot inside the Body GUI (centered at x=112, y=68 in 240x194 panel)
        this.addSlot(new Slot(this.specialContainer, 0, 112, 68) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                PlayerBodyAttachment curAtt = player.getData(YsmBodyMod.PLAYER_BODY);
                if (!curAtt.hasBody() || BodyLogicHandler.isWearingHollowBody(player)) return false;
                return isSpecialAccessory(stack);
            }

            @Override
            public boolean mayPickup(Player p) {
                PlayerBodyAttachment curAtt = p.getData(YsmBodyMod.PLAYER_BODY);
                if (!curAtt.hasBody()) return false;
                return !isSpecialSlotLocked(p, this.getItem());
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });

        // Player Inventory (3 rows of 9) -> aligned at x=40, y=112 in 240x194 panel
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInv, col + row * 9 + 9, 40 + col * 18, 112 + row * 18));
            }
        }

        // Player Hotbar (9 slots) -> aligned at x=40, y=170
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInv, col, 40 + col * 18, 170));
        }
    }

    public static boolean isSpecialAccessory(ItemStack stack) {
        return !stack.isEmpty() && (stack.is(YsmBodyMod.VIBRATOR_EGG.get())
                || stack.is(YsmBodyMod.REMOTE_VIBRATOR_EGG.get())
                || stack.getItem() instanceof AphrodisiacCharmItem);
    }

    public static boolean isSpecialSlotLocked(Player p, ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (p != null && BodyLogicHandler.isWearingHollowBody(p)) {
            return true;
        }
        if (stack.is(YsmBodyMod.REMOTE_VIBRATOR_EGG.get())) {
            RemoteEggData data = stack.get(YsmBodyMod.REMOTE_EGG_DATA.get());
            return data != null && data.locked();
        }
        if (stack.getItem() instanceof AphrodisiacCharmItem charm && charm.isForced()) {
            // Forced aphrodisiac charm can only be removed by self if holding Mystic Totem in offhand
            return p == null || !p.getOffhandItem().is(YsmBodyMod.MYSTIC_TOTEM.get());
        }
        return false;
    }

    public void refreshFromAttachment() {
        PlayerBodyAttachment att = player.getData(YsmBodyMod.PLAYER_BODY);
        if (att.hasBody()) {
            BodyContents contents = att.getEquippedBody().get(YsmBodyMod.BODY_CONTENTS.get());
            ItemStack latest = (contents != null) ? contents.specialSlot().copy() : ItemStack.EMPTY;
            if (!ItemStack.matches(this.specialContainer.getItem(0), latest)) {
                this.specialContainer.setItem(0, latest);
            }
        } else if (!this.specialContainer.getItem(0).isEmpty()) {
            this.specialContainer.setItem(0, ItemStack.EMPTY);
        }
    }

    private void saveSpecialSlotToBody() {
        PlayerBodyAttachment att = player.getData(YsmBodyMod.PLAYER_BODY);
        if (!att.hasBody()) return;
        ItemStack body = att.getEquippedBody();
        BodyContents contents = body.get(YsmBodyMod.BODY_CONTENTS.get());
        if (contents == null) return;

        ItemStack currentSpecial = this.specialContainer.getItem(0).copy();
        if (!ItemStack.matches(contents.specialSlot(), currentSpecial)) {
            ItemStack updatedBody = body.copy();
            updatedBody.set(YsmBodyMod.BODY_CONTENTS.get(), contents.withSpecialSlot(currentSpecial));
            att.setEquippedBody(updatedBody);
            if (player instanceof ServerPlayer serverPlayer) {
                BodyLogicHandler.syncPlayerState(serverPlayer);
            }
        }
    }

    @Override
    public void removed(Player player) {
        saveSpecialSlotToBody();
        super.removed(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack itemstack = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack slotStack = slot.getItem();
            itemstack = slotStack.copy();
            PlayerBodyAttachment att = player.getData(YsmBodyMod.PLAYER_BODY);
            if (index == 0) {
                if (isSpecialSlotLocked(player, slotStack)) {
                    return ItemStack.EMPTY;
                }
                if (!this.moveItemStackTo(slotStack, 1, 37, true)) {
                    return ItemStack.EMPTY;
                }
            } else {
                if (!att.hasBody() || !isSpecialAccessory(slotStack)) {
                    return ItemStack.EMPTY;
                }
                if (!this.moveItemStackTo(slotStack, 0, 1, false)) {
                    return ItemStack.EMPTY;
                }
            }

            if (slotStack.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
        }
        return itemstack;
    }

    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        PlayerBodyAttachment att = player.getData(YsmBodyMod.PLAYER_BODY);
        if (slotId == 0) {
            if (!att.hasBody()) {
                return;
            }
            ItemStack currentSlot0 = this.specialContainer.getItem(0);
            if (isSpecialSlotLocked(player, currentSlot0)) {
                return;
            }
            if (clickType == ClickType.SWAP) {
                ItemStack swapTarget = (button == 40) ? player.getOffhandItem() : player.getInventory().getItem(button);
                if (!swapTarget.isEmpty() && !isSpecialAccessory(swapTarget)) {
                    return;
                }
            }
        }
        if (!att.hasBody() && slotId >= 1 && slotId <= 27) {
            return;
        }
        super.clicked(slotId, button, clickType, player);
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        if (slot.index == 0) {
            if (!player.getData(YsmBodyMod.PLAYER_BODY).hasBody() || isSpecialSlotLocked(player, slot.getItem())) {
                return false;
            }
        }
        return super.canTakeItemForPickAll(stack, slot);
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }
}
