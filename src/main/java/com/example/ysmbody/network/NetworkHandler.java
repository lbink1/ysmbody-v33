package com.example.ysmbody.network;

import com.example.ysmbody.YsmBodyMod;
import net.neoforged.fml.loading.FMLEnvironment;
import com.example.ysmbody.data.BodyContents;
import com.example.ysmbody.data.RemoteEggData;
import com.example.ysmbody.data.PlayerBodyAttachment;
import com.example.ysmbody.data.ShopSavedData;
import com.example.ysmbody.logic.BodyLogicHandler;
import com.example.ysmbody.logic.YsmModelCatalog;
import com.example.ysmbody.menu.BodyStatusMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public class NetworkHandler {
    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");

        registrar.playToClient(SyncBodyStatePayload.TYPE, SyncBodyStatePayload.STREAM_CODEC, (payload, ctx) -> {
            if (FMLEnvironment.dist.isClient()) ClientPayloadBridge.handleSyncBodyState(payload, ctx);
        });
        registrar.playToClient(SyncArmorStandPayload.TYPE, SyncArmorStandPayload.STREAM_CODEC, (payload, ctx) -> {
            if (FMLEnvironment.dist.isClient()) ClientPayloadBridge.handleSyncArmorStand(payload, ctx);
        });
        registrar.playToClient(OpenArmorStandPosePayload.TYPE, OpenArmorStandPosePayload.STREAM_CODEC, (payload, ctx) -> {
            if (FMLEnvironment.dist.isClient()) ClientPayloadBridge.handleOpenArmorStandPose(payload, ctx);
        });
        registrar.playToClient(SyncShopStatePayload.TYPE, SyncShopStatePayload.STREAM_CODEC, (payload, ctx) -> {
            if (FMLEnvironment.dist.isClient()) ClientPayloadBridge.handleSyncShopState(payload, ctx);
        });
        registrar.playToClient(OpenRemoteControllerPayload.TYPE, OpenRemoteControllerPayload.STREAM_CODEC, (payload, ctx) -> {
            if (FMLEnvironment.dist.isClient()) ClientPayloadBridge.handleOpenRemoteController(payload, ctx);
        });
        registrar.playToServer(RequestShopStatePayload.TYPE, RequestShopStatePayload.STREAM_CODEC, NetworkHandler::handleRequestShopState);
        registrar.playToServer(PurchaseBodyPayload.TYPE, PurchaseBodyPayload.STREAM_CODEC, NetworkHandler::handlePurchaseBody);
        registrar.playToServer(DetachBodyPayload.TYPE, DetachBodyPayload.STREAM_CODEC, NetworkHandler::handleDetachBody);
        registrar.playToServer(RestoreEquippedBodyPayload.TYPE, RestoreEquippedBodyPayload.STREAM_CODEC, NetworkHandler::handleRestoreEquippedBody);
        registrar.playToServer(UpdateArmorStandPosePayload.TYPE, UpdateArmorStandPosePayload.STREAM_CODEC, NetworkHandler::handleUpdateArmorStandPose);
        registrar.playToServer(OpenBodyMenuPayload.TYPE, OpenBodyMenuPayload.STREAM_CODEC, NetworkHandler::handleOpenBodyMenu);
        registrar.playToServer(UpdateRemoteControllerPayload.TYPE, UpdateRemoteControllerPayload.STREAM_CODEC, NetworkHandler::handleUpdateRemoteController);
        registrar.playToServer(SyncYsmModelsPayload.TYPE, SyncYsmModelsPayload.STREAM_CODEC, NetworkHandler::handleSyncYsmModels);
    }

    private static void handleSyncYsmModels(SyncYsmModelsPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (payload.models() != null && !payload.models().isEmpty()) {
                YsmModelCatalog.registerDiscoveredModels(payload.models());
            }
        });
    }

    private static void handleUpdateRemoteController(UpdateRemoteControllerPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer sender)) return;
            ItemStack controllerStack = payload.mainHand() ? sender.getMainHandItem() : sender.getOffhandItem();
            if (!controllerStack.is(YsmBodyMod.REMOTE_CONTROLLER.get())) return;
            RemoteEggData oldData = controllerStack.get(YsmBodyMod.REMOTE_EGG_DATA.get());
            if (oldData == null || !oldData.isBound()) return;

            RemoteEggData newData = new RemoteEggData(
                    oldData.linkUuid(),
                    payload.data().enabled(),
                    payload.data().locked(),
                    payload.data().clampedGear(),
                    payload.data().aphrodisiac()
            );
            controllerStack.set(YsmBodyMod.REMOTE_EGG_DATA.get(), newData);
            BodyLogicHandler.syncLinkedRemoteEggAcrossServer(sender.server, newData);
        });
    }

    private static void handleOpenBodyMenu(OpenBodyMenuPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                player.openMenu(new SimpleMenuProvider(
                        (containerId, playerInv, p) -> new BodyStatusMenu(containerId, playerInv),
                        Component.translatable("gui.ysmbody.body_menu_title")
                ));
            }
        });
    }

    private static void handleRequestShopState(RequestShopStatePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                BodyLogicHandler.syncShopState(player);
            }
        });
    }

    private static void handleRestoreEquippedBody(RestoreEquippedBodyPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                PlayerBodyAttachment att = player.getData(YsmBodyMod.PLAYER_BODY);
                if (att.hasBody()) {
                    BodyContents contents = att.getEquippedBody().get(YsmBodyMod.BODY_CONTENTS.get());
                    if (contents != null) {
                        BodyLogicHandler.applyBodyVisuals(player, contents);
                    }
                }
            }
        });
    }

    private static void handleUpdateArmorStandPose(UpdateArmorStandPosePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                BodyLogicHandler.handleArmorStandPoseUpdate(player, payload);
            }
        });
    }

    private static void handleDetachBody(DetachBodyPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                BodyLogicHandler.detachBodyToWorldEntity(player, player.position());
            }
        });
    }

    private static int findWonderTotemSlot(Inventory inv) {
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (inv.getItem(i).is(YsmBodyMod.WONDER_TOTEM.get())) {
                return i;
            }
        }
        return -1;
    }

    private static void handlePurchaseBody(PurchaseBodyPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            String modelId = payload.modelId();
            if (modelId == null || modelId.isBlank()) {
                player.displayClientMessage(Component.translatable("message.ysmbody.select_model_first").withStyle(ChatFormatting.YELLOW), true);
                return;
            }

            ShopSavedData shop = ShopSavedData.get(player.serverLevel());
            boolean alreadyOwned = shop.isPurchased(modelId);
            Inventory inv = player.getInventory();
            int totemSlot = -1;

            if (alreadyOwned) {
                if (!payload.useWonderTotem()) {
                    player.displayClientMessage(Component.translatable("message.ysmbody.already_purchased").withStyle(ChatFormatting.RED), true);
                    return;
                }
                totemSlot = findWonderTotemSlot(inv);
                if (totemSlot < 0) {
                    player.displayClientMessage(Component.translatable("message.ysmbody.already_purchased").withStyle(ChatFormatting.RED), true);
                    return;
                }
            }

            boolean isFree = !shop.hasClaimedFree(player.getUUID());
            int price = shop.getPriceForPlayer(player.getUUID());

            if (!isFree) {
                int emeraldCount = 0;
                for (int i = 0; i < inv.getContainerSize(); i++) {
                    ItemStack s = inv.getItem(i);
                    if (s.is(Items.EMERALD)) {
                        emeraldCount += s.getCount();
                    }
                }
                if (emeraldCount < price) {
                    player.displayClientMessage(Component.translatable("message.ysmbody.not_enough_emeralds", price).withStyle(ChatFormatting.RED), true);
                    return;
                }
            }

            boolean acquired;
            if (alreadyOwned) {
                shop.forceAcquireWithWonderTotem(modelId, player.getUUID(), player.getGameProfile().getName(), isFree);
                inv.getItem(totemSlot).shrink(1);
                acquired = true;
            } else {
                acquired = shop.tryAcquire(modelId, player.getUUID(), player.getGameProfile().getName(), isFree);
            }

            if (acquired) {
                if (!isFree) {
                    int remaining = price;
                    for (int i = 0; i < inv.getContainerSize() && remaining > 0; i++) {
                        ItemStack s = inv.getItem(i);
                        if (s.is(Items.EMERALD)) {
                            int take = Math.min(remaining, s.getCount());
                            s.shrink(take);
                            remaining -= take;
                        }
                    }
                }

                String displayName = (payload.modelDisplayName() == null || payload.modelDisplayName().isBlank())
                        ? modelId
                        : payload.modelDisplayName();

                ItemStack newBody = new ItemStack(YsmBodyMod.BODY_SHELL.get());
                BodyContents contents = BodyContents.createFresh(
                        modelId,
                        payload.textureId(),
                        displayName,
                        player.getGameProfile().getName()
                );
                newBody.set(YsmBodyMod.BODY_CONTENTS.get(), contents);
                newBody.set(DataComponents.CUSTOM_NAME, Component.literal(displayName).withStyle(ChatFormatting.LIGHT_PURPLE));

                inv.placeItemBackInInventory(newBody);
                player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1.0F, 1.2F);

                if (isFree) {
                    player.displayClientMessage(Component.translatable("message.ysmbody.free_claim_success", displayName).withStyle(ChatFormatting.AQUA), true);
                } else {
                    player.displayClientMessage(Component.translatable("message.ysmbody.purchase_success", displayName).withStyle(ChatFormatting.GREEN), true);
                }

                PlayerBodyAttachment att = player.getData(YsmBodyMod.PLAYER_BODY);
                if (att.hasBody()) {
                    BodyContents worn = att.getEquippedBody().get(YsmBodyMod.BODY_CONTENTS.get());
                    if (worn != null) BodyLogicHandler.applyBodyVisuals(player, worn);
                }

                for (ServerPlayer sp : player.server.getPlayerList().getPlayers()) {
                    BodyLogicHandler.syncShopState(sp);
                }
            }
        });
    }
}
