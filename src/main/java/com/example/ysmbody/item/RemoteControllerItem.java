package com.example.ysmbody.item;

import com.example.ysmbody.YsmBodyMod;
import com.example.ysmbody.data.RemoteEggData;
import com.example.ysmbody.network.OpenRemoteControllerPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.UUID;

public class RemoteControllerItem extends Item {
    public RemoteControllerItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            RemoteEggData data = stack.get(YsmBodyMod.REMOTE_EGG_DATA.get());

            // Sneak + right-click or unbound right-click tries to bind to an unbound Remote Vibrator Egg in inventory
            if (data == null || !data.isBound() || serverPlayer.isShiftKeyDown()) {
                if (data == null || !data.isBound()) {
                    ItemStack targetEgg = findUnboundRemoteEgg(serverPlayer.getInventory());
                    if (!targetEgg.isEmpty()) {
                        String newUuid = UUID.randomUUID().toString();
                        RemoteEggData bound = RemoteEggData.defaultUnbound().withLink(newUuid);
                        stack.set(YsmBodyMod.REMOTE_EGG_DATA.get(), bound);
                        targetEgg.set(YsmBodyMod.REMOTE_EGG_DATA.get(), bound);
                        String shortId = newUuid.substring(0, 6);
                        serverPlayer.displayClientMessage(Component.translatable("message.ysmbody.remote_bind_success", shortId).withStyle(ChatFormatting.GREEN), true);
                        level.playSound(null, serverPlayer.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.8F, 1.4F);
                        return InteractionResultHolder.sidedSuccess(stack, false);
                    } else {
                        serverPlayer.displayClientMessage(Component.translatable("message.ysmbody.remote_bind_fail").withStyle(ChatFormatting.RED), true);
                        return InteractionResultHolder.fail(stack);
                    }
                }
            }

            // Open Remote Controller GUI on client
            boolean mainHand = (hand == InteractionHand.MAIN_HAND);
            PacketDistributor.sendToPlayer(serverPlayer, new OpenRemoteControllerPayload(mainHand, data));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    private static ItemStack findUnboundRemoteEgg(Inventory inv) {
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.is(YsmBodyMod.REMOTE_VIBRATOR_EGG.get())) {
                RemoteEggData d = s.get(YsmBodyMod.REMOTE_EGG_DATA.get());
                if (d == null || !d.isBound()) {
                    return s;
                }
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        RemoteEggData data = stack.get(YsmBodyMod.REMOTE_EGG_DATA.get());
        if (data != null && data.isBound()) {
            String shortId = data.linkUuid().substring(0, Math.min(6, data.linkUuid().length()));
            tooltip.add(Component.translatable("tooltip.ysmbody.remote_bound_id", shortId).withStyle(ChatFormatting.AQUA));
            tooltip.add(Component.translatable(data.enabled() ? "tooltip.ysmbody.remote_state_on" : "tooltip.ysmbody.remote_state_off")
                    .withStyle(data.enabled() ? ChatFormatting.GREEN : ChatFormatting.GRAY));
            tooltip.add(Component.translatable("tooltip.ysmbody.remote_gear", data.clampedGear()).withStyle(ChatFormatting.YELLOW));
            tooltip.add(Component.translatable(data.locked() ? "tooltip.ysmbody.remote_locked" : "tooltip.ysmbody.remote_unlocked")
                    .withStyle(data.locked() ? ChatFormatting.RED : ChatFormatting.GREEN));
            tooltip.add(Component.translatable(data.aphrodisiac() ? "tooltip.ysmbody.remote_aphrodisiac_on" : "tooltip.ysmbody.remote_aphrodisiac_off")
                    .withStyle(data.aphrodisiac() ? ChatFormatting.DARK_PURPLE : ChatFormatting.GRAY));
            tooltip.add(Component.translatable("tooltip.ysmbody.controller_use_hint").withStyle(ChatFormatting.GRAY));
        } else {
            tooltip.add(Component.translatable("tooltip.ysmbody.controller_bind_hint").withStyle(ChatFormatting.YELLOW));
        }
    }
}
