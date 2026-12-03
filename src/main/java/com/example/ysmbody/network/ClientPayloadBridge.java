package com.example.ysmbody.network;

import com.example.ysmbody.client.ClientPacketHandler;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public class ClientPayloadBridge {
    public static void handleSyncBodyState(SyncBodyStatePayload payload, IPayloadContext context) {
        ClientPacketHandler.handleSyncBodyState(payload, context);
    }

    public static void handleSyncArmorStand(SyncArmorStandPayload payload, IPayloadContext context) {
        ClientPacketHandler.handleSyncArmorStand(payload, context);
    }

    public static void handleOpenArmorStandPose(OpenArmorStandPosePayload payload, IPayloadContext context) {
        ClientPacketHandler.handleOpenArmorStandPose(payload, context);
    }

    public static void handleSyncShopState(SyncShopStatePayload payload, IPayloadContext context) {
        ClientPacketHandler.handleSyncShopState(payload, context);
    }

    public static void handleOpenRemoteController(OpenRemoteControllerPayload payload, IPayloadContext context) {
        ClientPacketHandler.handleOpenRemoteController(payload, context);
    }
}
