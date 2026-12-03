package com.example.ysmbody.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

public class AphrodisiacCharmItem extends Item {
    private final int climaxLevel; // 1 or 2
    private final boolean forced;

    public AphrodisiacCharmItem(int climaxLevel, boolean forced, Properties properties) {
        super(properties);
        this.climaxLevel = climaxLevel;
        this.forced = forced;
    }

    public int getClimaxLevel() {
        return climaxLevel;
    }

    public boolean isForced() {
        return forced;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        if (forced) {
            tooltip.add(Component.translatable("tooltip.ysmbody.forced_aphrodisiac_charm_hint", climaxLevel).withStyle(ChatFormatting.DARK_PURPLE));
        } else {
            tooltip.add(Component.translatable("tooltip.ysmbody.aphrodisiac_charm_hint", climaxLevel).withStyle(ChatFormatting.LIGHT_PURPLE));
        }
    }
}
