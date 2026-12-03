package com.example.ysmbody.item;

import com.example.ysmbody.YsmBodyMod;
import com.example.ysmbody.data.BodyContents;
import com.example.ysmbody.data.PlayerBodyAttachment;
import com.example.ysmbody.data.TotemBindingData;
import com.example.ysmbody.logic.BodyLogicHandler;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public class BlackHoleTotemItem extends Item {
    public BlackHoleTotemItem(Properties properties) {
        super(properties);
    }

    public static int getTotemMode(ItemStack totemStack) {
        if (totemStack == null || totemStack.isEmpty()) return 1;
        int m = totemStack.getOrDefault(YsmBodyMod.BLACK_HOLE_TOTEM_MODE.get(), 1);
        return (m >= 1 && m <= 5) ? m : 1;
    }

    public static void setTotemMode(ItemStack totemStack, int mode) {
        int clamped = (mode >= 1 && mode <= 5) ? mode : 1;
        totemStack.set(YsmBodyMod.BLACK_HOLE_TOTEM_MODE.get(), clamped);
    }

    public static String getModeLangKey(int mode) {
        return switch (mode) {
            case 2 -> "item.ysmbody.black_hole_totem.mode.small_black_hole";
            case 3 -> "item.ysmbody.black_hole_totem.mode.large_gravity";
            case 4 -> "item.ysmbody.black_hole_totem.mode.large_black_hole";
            case 5 -> "item.ysmbody.black_hole_totem.mode.mega_black_hole";
            default -> "item.ysmbody.black_hole_totem.mode.small_gravity";
        };
    }

    public static void updateTotemDisplayName(ItemStack totemStack, TotemBindingData binding) {
        int mode = getTotemMode(totemStack);
        Component modeComp = Component.translatable(getModeLangKey(mode));
        ChatFormatting color = switch (mode) {
            case 5 -> ChatFormatting.RED;
            case 2, 4 -> ChatFormatting.DARK_PURPLE;
            default -> ChatFormatting.LIGHT_PURPLE;
        };
        if (binding != null && binding.isBound()) {
            totemStack.set(DataComponents.CUSTOM_NAME,
                    Component.translatable("item.ysmbody.black_hole_totem.bound", modeComp, binding.boundBodyLabel())
                            .withStyle(color));
        } else {
            totemStack.set(DataComponents.CUSTOM_NAME,
                    Component.translatable("item.ysmbody.black_hole_totem.unbound_mode", modeComp)
                            .withStyle(color));
        }
    }

    public static ItemStack tryToggleBlackHoleOnBodyStack(ServerPlayer user, ItemStack totemStack, ItemStack bodyStack) {
        if (totemStack == null || !totemStack.is(YsmBodyMod.BLACK_HOLE_TOTEM.get())) return null;
        if (bodyStack == null || bodyStack.isEmpty()) return null;
        BodyContents contents = bodyStack.get(YsmBodyMod.BODY_CONTENTS.get());
        if (contents == null) return null;

        String bodyUuid = contents.ensureUuid();
        TotemBindingData totemData = totemStack.get(YsmBodyMod.TOTEM_BINDING.get());
        boolean totemIsBound = totemData != null && totemData.isBound();
        int mode = getTotemMode(totemStack);

        if (!totemIsBound) {
            if (contents.blackHoleActive()) {
                return null;
            }
            String bodyLabel = contents.getEffectiveOverheadName() + " - " + contents.modelDisplayName();
            ItemStack updatedBody = bodyStack.copy();
            updatedBody.set(YsmBodyMod.BODY_CONTENTS.get(), contents.withBlackHoleMode(mode));

            TotemBindingData newBinding = new TotemBindingData(bodyUuid, bodyLabel);
            totemStack.set(YsmBodyMod.TOTEM_BINDING.get(), newBinding);
            updateTotemDisplayName(totemStack, newBinding);
            return updatedBody;
        } else {
            if (!totemData.boundBodyUuid().equals(bodyUuid)) {
                return null;
            }
            ItemStack updatedBody = bodyStack.copy();
            updatedBody.set(YsmBodyMod.BODY_CONTENTS.get(), contents.withBlackHoleMode(0));

            totemStack.remove(YsmBodyMod.TOTEM_BINDING.get());
            updateTotemDisplayName(totemStack, null);
            return updatedBody;
        }
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (hand != InteractionHand.OFF_HAND) {
            return InteractionResult.PASS;
        }
        if (target instanceof ServerPlayer targetPlayer && player instanceof ServerPlayer serverUser) {
            PlayerBodyAttachment att = targetPlayer.getData(YsmBodyMod.PLAYER_BODY);
            if (att.hasBody()) {
                ItemStack updated = tryToggleBlackHoleOnBodyStack(serverUser, stack, att.getEquippedBody());
                if (updated != null) {
                    att.setEquippedBody(updated);
                    BodyLogicHandler.syncPlayerState(targetPlayer);
                    return InteractionResult.SUCCESS;
                }
            }
        }
        return super.interactLivingEntity(stack, player, target, hand);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand != InteractionHand.OFF_HAND) {
            return InteractionResultHolder.pass(stack);
        }
        ItemStack mainHand = player.getMainHandItem();
        if (mainHand.is(YsmBodyMod.BODY_SHELL.get())) {
            if (!level.isClientSide && player instanceof ServerPlayer serverUser) {
                ItemStack updated = tryToggleBlackHoleOnBodyStack(serverUser, stack, mainHand);
                if (updated != null) {
                    serverUser.setItemInHand(InteractionHand.MAIN_HAND, updated);
                }
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        if (!level.isClientSide && player instanceof ServerPlayer serverUser) {
            if (serverUser.isShiftKeyDown()) {
                PlayerBodyAttachment att = serverUser.getData(YsmBodyMod.PLAYER_BODY);
                if (att.hasBody()) {
                    ItemStack updated = tryToggleBlackHoleOnBodyStack(serverUser, stack, att.getEquippedBody());
                    if (updated != null) {
                        att.setEquippedBody(updated);
                        BodyLogicHandler.syncPlayerState(serverUser);
                        return InteractionResultHolder.sidedSuccess(stack, false);
                    }
                }
            }
            // Cycle through 5 gears: 1 -> 2 -> 3 -> 4 -> 5 -> 1
            int cur = getTotemMode(stack);
            int nextMode = (cur % 5) + 1;
            setTotemMode(stack, nextMode);
            TotemBindingData binding = stack.get(YsmBodyMod.TOTEM_BINDING.get());
            updateTotemDisplayName(stack, binding);
            if (binding != null && binding.isBound()) {
                BodyLogicHandler.syncBoundBlackHoleModeAcrossServer(serverUser.server, binding.boundBodyUuid(), nextMode);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
