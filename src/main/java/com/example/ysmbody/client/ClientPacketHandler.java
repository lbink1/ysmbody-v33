package com.example.ysmbody.client;

import com.example.ysmbody.YsmBodyMod;
import com.example.ysmbody.data.BodyContents;
import com.example.ysmbody.data.PlayerBodyAttachment;
import com.example.ysmbody.logic.YsmBridge;
import com.example.ysmbody.network.OpenArmorStandPosePayload;
import com.example.ysmbody.network.OpenRemoteControllerPayload;
import com.example.ysmbody.network.SyncArmorStandPayload;
import com.example.ysmbody.network.SyncBodyStatePayload;
import com.example.ysmbody.network.SyncShopStatePayload;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.lwjgl.glfw.GLFW;

import java.lang.reflect.Constructor;
import java.util.HashMap;
import java.util.Map;

public class ClientPacketHandler {
    public record StandRenderInfo(ItemStack bodyStack, String animName, int frameTick) {}

    public static int clientCurrentPrice = 32;
    public static boolean clientHasFreeQuota = true;
    public static Map<String, String> clientPurchasedOwners = new HashMap<>();
    public static final Map<Integer, StandRenderInfo> armorStandData = new HashMap<>();

    public static int editingArmorStandId = -1;
    public static String editingStandModelId = "";
    public static String editingStandTextureId = "-";
    public static String editingStandInitialAnim = "idle";
    public static float editingStandYaw = 0.0F;
    public static int editingStandStartTick = 0;

    public static void handleSyncBodyState(SyncBodyStatePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level != null) {
                Entity entity = mc.level.getEntity(payload.entityId());
                if (entity instanceof Player player) {
                    PlayerBodyAttachment att = player.getData(YsmBodyMod.PLAYER_BODY);
                    att.setEquippedBody(payload.bodyStack());
                    player.refreshDisplayName();
                    if (!payload.bodyStack().isEmpty()) {
                        BodyContents contents = payload.bodyStack().get(YsmBodyMod.BODY_CONTENTS.get());
                        if (contents != null) {
                            YsmBridge.updateClientPlayerYsm(player, contents.modelId(), contents.textureId(), "", 0.0F, false);
                        }
                    }
                }
            }
        });
    }

    public static void handleSyncArmorStand(SyncArmorStandPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (payload.bodyStack().isEmpty()) {
                armorStandData.remove(payload.entityId());
            } else {
                armorStandData.put(payload.entityId(), new StandRenderInfo(payload.bodyStack(), payload.animName(), payload.frameTick()));
            }
        });
    }

    public static void handleOpenArmorStandPose(OpenArmorStandPosePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null) return;
            editingArmorStandId = payload.entityId();
            editingStandModelId = payload.modelId();
            editingStandTextureId = payload.textureId();
            editingStandInitialAnim = (payload.animName() == null || payload.animName().isBlank()) ? "idle" : payload.animName();
            editingStandYaw = payload.yaw();
            editingStandStartTick = mc.player.tickCount;

            YsmBridge.enforceClientPlayerYsm(mc.player, editingStandModelId, editingStandTextureId);
            openNativeYsmWheelScreen(mc);
        });
    }

    private static void openNativeYsmWheelScreen(Minecraft mc) {
        // 1. Try direct YSM animation wheel screen classes (distinct from main model screen O0o0Oo0Oo0Ooo0oO000o0OOO)
        String[] wheelClasses = {
                "com.elfmcys.yesstevemodel.oo0ooo000oO0ooooooOO0o0o",
                "com.elfmcys.yesstevemodel.Oo00oOO0OOOo0O0oooO0oOoo"
        };
        for (String clsName : wheelClasses) {
            try {
                Class<?> cls = Class.forName(clsName);
                if (!Screen.class.isAssignableFrom(cls)) continue;
                for (Constructor<?> ctor : cls.getDeclaredConstructors()) {
                    ctor.setAccessible(true);
                    if (ctor.getParameterCount() == 0) {
                        Screen s = (Screen) ctor.newInstance();
                        mc.setScreen(s);
                        if (mc.screen != null) return;
                    } else if (ctor.getParameterCount() == 1) {
                        Class<?> paramType = ctor.getParameterTypes()[0];
                        if (Screen.class.isAssignableFrom(paramType)) {
                            Screen s = (Screen) ctor.newInstance((Object) null);
                            mc.setScreen(s);
                            if (mc.screen != null) return;
                        }
                    }
                }
            } catch (Throwable ignored) {
            }
        }

        // 2. Fallback: simulate clicking YSM's registered animation wheel keymapping (default Z key)
        if (mc.options != null) {
            for (KeyMapping km : mc.options.keyMappings) {
                String name = km.getName().toLowerCase();
                if ((name.contains("ysm") || name.contains("yes_steve_model") || name.contains("yesstevemodel"))
                        && (name.contains("extra") || name.contains("anim") || name.contains("wheel") || name.contains("roulette") || name.contains("action"))) {
                    KeyMapping.click(km.getKey());
                    return;
                }
            }
            KeyMapping.click(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_Z));
        }
    }

    public static void handleSyncShopState(SyncShopStatePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            clientCurrentPrice = payload.currentPrice();
            clientHasFreeQuota = payload.hasFreeQuota();
            clientPurchasedOwners = new HashMap<>(payload.purchasedOwners());
        });
    }

    public static void handleOpenRemoteController(OpenRemoteControllerPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Minecraft.getInstance().setScreen(new RemoteControllerScreen(payload.mainHand(), payload.data()));
        });
    }
}
