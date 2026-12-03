package com.example.ysmbody.item;

import com.example.ysmbody.YsmBodyMod;
import com.example.ysmbody.data.RemoteEggData;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

public class RemoteVibratorEggItem extends Item {
    public RemoteVibratorEggItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.ysmbody.remote_egg_hint").withStyle(ChatFormatting.LIGHT_PURPLE));
        RemoteEggData data = stack.get(YsmBodyMod.REMOTE_EGG_DATA.get());
        if (data != null && data.isBound()) {
            String shortId = data.linkUuid().substring(0, Math.min(6, data.linkUuid().length()));
            tooltip.add(Component.translatable("tooltip.ysmbody.remote_bound_id", shortId).withStyle(ChatFormatting.AQUA));
            tooltip.add(Component.translatable(data.enabled() ? "tooltip.ysmbody.remote_state_on" : "tooltip.ysmbody.remote_state_off")
                    .withStyle(data.enabled() ? ChatFormatting.GREEN : ChatFormatting.GRAY));
            tooltip.add(Component.translatable("tooltip.ysmbody.remote_gear", data.clampedGear()).withStyle(ChatFormatting.YELLOW));
            if (data.locked()) {
                tooltip.add(Component.translatable("tooltip.ysmbody.remote_locked").withStyle(ChatFormatting.RED));
            }
            if (data.aphrodisiac()) {
                tooltip.add(Component.translatable("tooltip.ysmbody.remote_aphrodisiac_on").withStyle(ChatFormatting.DARK_PURPLE));
            }
        } else {
            tooltip.add(Component.translatable("tooltip.ysmbody.remote_unbound").withStyle(ChatFormatting.GRAY));
        }
    }
}
