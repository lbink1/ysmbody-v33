package com.example.ysmbody.client;

import com.example.ysmbody.YsmBodyMod;
import com.example.ysmbody.data.BodyContents;
import com.example.ysmbody.data.PlayerBodyAttachment;
import com.example.ysmbody.data.RemoteEggData;
import com.example.ysmbody.logic.BodyLogicHandler;
import com.example.ysmbody.logic.LewdSpeechData;
import com.example.ysmbody.logic.YsmBridge;
import com.example.ysmbody.network.OpenBodyMenuPayload;
import com.example.ysmbody.network.PurchaseBodyPayload;
import com.example.ysmbody.network.RequestShopStatePayload;
import com.example.ysmbody.network.SyncYsmModelsPayload;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.model.SlimeModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import com.example.ysmbody.entity.HollowBodyEntity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.minecraft.world.entity.Pose;
import net.neoforged.neoforge.client.event.ClientChatEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RenderArmEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

import java.util.Optional;

@EventBusSubscriber(modid = YsmBodyMod.MODID, value = Dist.CLIENT)
public class ClientEvents {
    private static final ResourceLocation SLIME_TEXTURE = ResourceLocation.withDefaultNamespace("textures/entity/slime/slime.png");
    private static SlimeModel<Slime> slimeOuterModel;
    private static SlimeModel<Slime> slimeInnerModel;

    private static Button ysmShopActionButton;
    private static Button invBodyButton;
    private static int clientLastEggGear = 0;
    private static int lastSyncedRevision = -1;
    private static boolean wasClimaxForcedSneak = false;
    private static float climaxVisualIntensity = 0.0F;
    private static boolean lastClimaxWasLevel2 = false;

    private static String selectedModelId = "";
    private static String selectedTextureId = "-";
    private static String selectedDisplayName = "";

    public static final KeyMapping KEY_BODY_MENU = new KeyMapping(
            "key.ysmbody.open_body_menu",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_B,
            "key.categories.ysmbody"
    );

    @EventBusSubscriber(modid = YsmBodyMod.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static class ModBusEvents {
        @SubscribeEvent
        public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerEntityRenderer(YsmBodyMod.BODY_ENTITY.get(), BodyEntityRenderer::new);
            event.registerEntityRenderer(YsmBodyMod.HOLLOW_BODY_ENTITY.get(), HollowBodyRenderer::new);
        }

        @SubscribeEvent
        public static void registerKeys(RegisterKeyMappingsEvent event) {
            event.register(KEY_BODY_MENU);
        }

        @SubscribeEvent
        public static void registerMenuScreens(RegisterMenuScreensEvent event) {
            event.register(YsmBodyMod.BODY_STATUS_MENU.get(), BodyStatusScreen::new);
        }
    }

    private static boolean isYsmMainOrPreviewScreen(Screen screen) {
        if (screen == null) return false;
        String name = screen.getClass().getName();
        return name.equals("com.elfmcys.yesstevemodel.O0o0Oo0Oo0Ooo0oO000o0OOO")
                || name.equals("com.elfmcys.yesstevemodel.OoO0O0O00OO00oooO0OOOoOO");
    }

    private static boolean isAnyYsmScreen(Screen screen) {
        if (screen == null) return false;
        String name = screen.getClass().getName();
        return name.startsWith("com.elfmcys.yesstevemodel.") && !name.contains("ysmbody");
    }

    private static boolean clientHasWonderTotem(Player player) {
        if (player == null) return false;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (player.getInventory().getItem(i).is(YsmBodyMod.WONDER_TOTEM.get())) {
                return true;
            }
        }
        return false;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onClientChat(ClientChatEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        String raw = event.getMessage();
        if (raw == null || raw.startsWith("/")) return;
        if (mc.player.hasEffect(YsmBodyMod.CLIMAX_EFFECT)) {
            int len = Math.max(1, raw.codePointCount(0, raw.length()));
            String transformed = BodyLogicHandler.buildClimaxMoanText(mc.player.getRandom(), len);
            event.setMessage(transformed);
        } else if (BodyLogicHandler.hasLewdSpeech(mc.player)) {
            event.setMessage(LewdSpeechData.getRandomLine(mc.player.getRandom()));
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onMovementInputUpdate(MovementInputUpdateEvent event) {
        if (event.getEntity() != null && !event.getEntity().isSpectator() && event.getEntity().hasEffect(YsmBodyMod.CLIMAX_EFFECT)) {
            event.getInput().shiftKeyDown = true;
        }
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        while (KEY_BODY_MENU.consumeClick()) {
            PacketDistributor.sendToServer(new OpenBodyMenuPayload());
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            if (mc.player.tickCount % 20 == 5) {
                java.util.Map<String, String> known = YsmBridge.getClientKnownModelsMap();
                int rev = YsmBridge.getClientModelsRevision();
                if (!known.isEmpty() && rev != lastSyncedRevision) {
                    lastSyncedRevision = rev;
                    PacketDistributor.sendToServer(new SyncYsmModelsPayload(known));
                }
            }
            if (HollowBodyEntity.isBrainwashBoots(mc.player.getItemBySlot(EquipmentSlot.FEET))) {
            mc.player.setSprinting(false);
            if (mc.options.keySprint.isDown()) {
                mc.options.keySprint.setDown(false);
            }
        }
        MobEffectInstance climaxInst = mc.player.isSpectator() ? null : mc.player.getEffect(YsmBodyMod.CLIMAX_EFFECT);
            if (mc.player.isSpectator()) {
                climaxVisualIntensity = 0.0F;
            }
            if (climaxInst != null) {
                climaxVisualIntensity = 1.0F;
                lastClimaxWasLevel2 = climaxInst.getAmplifier() >= 1;
                mc.player.setShiftKeyDown(true);
                mc.player.setPose(Pose.CROUCHING);
                if (mc.options != null && mc.screen == null) {
                    mc.options.keyShift.setDown(true);
                }
                wasClimaxForcedSneak = true;
            } else {
                if (climaxVisualIntensity > 0.0F) {
                    // Smooth ~2.25 second (45-tick) recovery fade from climax blur/FOV back to normal vision
                    climaxVisualIntensity = Math.max(0.0F, climaxVisualIntensity - (1.0F / 60.0F));
                }
                if (wasClimaxForcedSneak) {
                    wasClimaxForcedSneak = false;
                    if (mc.options != null) {
                        mc.options.keyShift.setDown(false);
                    }
                    mc.player.setShiftKeyDown(false);
                }
            }

            if (mc.level != null && climaxInst != null) {
                boolean climax2 = climaxInst.getAmplifier() >= 1;
                int spawnCount = climax2 ? 3 : (mc.player.tickCount % 2 == 0 ? 1 : 0);
                float yawRad = (float) Math.toRadians(mc.player.getYRot());
                double fwdX = -Math.sin(yawRad);
                double fwdZ = Math.cos(yawRad);
                double rightX = Math.cos(yawRad);
                double rightZ = Math.sin(yawRad);

                for (int k = 0; k < spawnCount; k++) {
                    double forwardDist = 0.50 + mc.player.getRandom().nextDouble() * 0.90;
                    double sideOffset = (mc.player.getRandom().nextDouble() - 0.5) * 1.25;
                    double yOffset = (mc.player.getRandom().nextDouble() - 0.35) * 0.80;

                    double px = mc.player.getX() + fwdX * forwardDist + rightX * sideOffset;
                    double py = mc.player.getEyeY() + yOffset;
                    double pz = mc.player.getZ() + fwdZ * forwardDist + rightZ * sideOffset;

                    mc.level.addParticle(ParticleTypes.HEART, px, py, pz, 0.0, climax2 ? 0.06 : 0.04, 0.0);
                }
            }

            // Lock client player's own YSM model to their actually possessed body
            PlayerBodyAttachment att = mc.player.getData(YsmBodyMod.PLAYER_BODY);
            int activeGear = 0;
            if (att.hasBody()) {
                BodyContents worn = att.getEquippedBody().get(YsmBodyMod.BODY_CONTENTS.get());
                if (worn != null) {
                    YsmBridge.enforceClientPlayerYsm(mc.player, worn.modelId(), worn.textureId());
                    if (!worn.specialSlot().isEmpty()) {
                        if (worn.specialSlot().is(YsmBodyMod.VIBRATOR_EGG.get())) {
                            activeGear = 2;
                        } else if (worn.specialSlot().is(YsmBodyMod.REMOTE_VIBRATOR_EGG.get())) {
                            RemoteEggData d = worn.specialSlot().get(YsmBodyMod.REMOTE_EGG_DATA.get());
                            if (d != null && d.enabled()) {
                                activeGear = d.clampedGear();
                            }
                        }
                    }
                }
            } else {
                YsmBridge.enforceClientPlayerYsm(mc.player, "default", "-");
            }

            // Centered uniform hum scaled by active gear (Gear 1 = 0.03F, Gear 2 = 0.09F, Gear 3 = 0.20F); stops immediately when off/unequipped or gear switches
            if (activeGear > 0) {
                boolean gearChanged = (activeGear != clientLastEggGear);
                if (gearChanged) {
                    mc.getSoundManager().stop(SoundEvents.BEE_LOOP.getLocation(), SoundSource.AMBIENT);
                    mc.getSoundManager().stop(SoundEvents.BEE_LOOP.getLocation(), SoundSource.PLAYERS);
                }
                clientLastEggGear = activeGear;
                if (gearChanged || mc.player.tickCount % 16 == 0) {
                    float vol = switch (activeGear) {
                        case 1 -> 0.03F;
                        case 3 -> 0.20F;
                        default -> 0.09F;
                    };
                    mc.getSoundManager().play(SimpleSoundInstance.forLocalAmbience(SoundEvents.BEE_LOOP, 0.45F, vol));
                }
            } else {
                if (clientLastEggGear != 0) {
                    clientLastEggGear = 0;
                    mc.getSoundManager().stop(SoundEvents.BEE_LOOP.getLocation(), SoundSource.AMBIENT);
                    mc.getSoundManager().stop(SoundEvents.BEE_LOOP.getLocation(), SoundSource.PLAYERS);
                } else if (mc.player.tickCount % 5 == 0) {
                    // Only stop local AMBIENT channel for wearer's own egg; leave PLAYERS channel open so nearby players/lying bodies can be heard!
                    mc.getSoundManager().stop(SoundEvents.BEE_LOOP.getLocation(), SoundSource.AMBIENT);
                }
            }
        }

        if (mc.player != null && isYsmMainOrPreviewScreen(mc.screen)) {
            YsmBridge.SelectedModelInfo subInfo = YsmBridge.extractFromPreviewSubScreen(mc.screen);
            if (subInfo != null) {
                selectedModelId = subInfo.modelId();
                selectedTextureId = subInfo.textureId();
                if (selectedDisplayName.isEmpty() || selectedDisplayName.equals(selectedModelId)) {
                    selectedDisplayName = formatModelName(subInfo.modelId());
                }
            } else {
                boolean stillVisible = false;
                YsmBridge.SelectedModelInfo firstVisible = null;
                for (GuiEventListener child : mc.screen.children()) {
                    YsmBridge.SelectedModelInfo info = YsmBridge.extractFromModelCardWidget(child);
                    if (info != null) {
                        YsmBridge.recordClientKnownModel(info.modelId(), info.textureId());
                        if (firstVisible == null) firstVisible = info;
                        if (info.modelId().equals(selectedModelId)) {
                            stillVisible = true;
                            break;
                        }
                    }
                }
                if (!stillVisible && firstVisible != null) {
                    selectedModelId = firstVisible.modelId();
                    selectedTextureId = firstVisible.textureId();
                    selectedDisplayName = firstVisible.displayName();
                }
            }
            updateYsmOverlayButton();
        }
    }

    private static float getHeartbeatPulse(float ageTicks) {
        // Double-thump heartbeat cycle every ~16 ticks (~0.8s, ~75-90 BPM elevated pulse)
        float cycle = (ageTicks % 16.0F) / 16.0F;
        // Primary beat ("lub") around cycle = 0.12
        float d1 = (cycle - 0.12F) / 0.065F;
        float beat1 = (float) Math.exp(-d1 * d1);
        // Secondary beat ("dub") around cycle = 0.30
        float d2 = (cycle - 0.30F) / 0.055F;
        float beat2 = 0.65F * (float) Math.exp(-d2 * d2);
        return Mth.clamp(beat1 + beat2, 0.0F, 1.15F);
    }

    private static float getSmoothedClimaxFactor(float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.isSpectator()) return 0.0F;
        if (mc.player.hasEffect(YsmBodyMod.CLIMAX_EFFECT)) {
            return 1.0F;
        }
        if (climaxVisualIntensity <= 0.0F) return 0.0F;
        float t = Mth.clamp(climaxVisualIntensity - (partialTick / 60.0F), 0.0F, 1.0F);
        // Smoothstep easing curve for gradual return to normal vision
        return t * t * (3.0F - 2.0F * t);
    }

    @SubscribeEvent
    public static void onComputeFov(ViewportEvent.ComputeFov event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        MobEffectInstance climax = mc.player.getEffect(YsmBodyMod.CLIMAX_EFFECT);
        float factor = getSmoothedClimaxFactor((float) event.getPartialTick());
        if (factor > 0.001F) {
            boolean level2 = (climax != null) ? (climax.getAmplifier() >= 1) : lastClimaxWasLevel2;
            float age = (mc.player.tickCount + (float) event.getPartialTick()) * (level2 ? 1.35F : 1.0F);
            float beat = getHeartbeatPulse(age);
            double baseFov = event.getFOV();
            event.setFOV(baseFov - beat * (level2 ? 8.5 : 3.2) * factor);
        }
    }

    @SubscribeEvent
    public static void onComputeCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        MobEffectInstance climax = mc.player.getEffect(YsmBodyMod.CLIMAX_EFFECT);
        float factor = getSmoothedClimaxFactor((float) event.getPartialTick());
        if (factor > 0.001F) {
            boolean level2 = (climax != null) ? (climax.getAmplifier() >= 1) : lastClimaxWasLevel2;
            float age = (mc.player.tickCount + (float) event.getPartialTick()) * (level2 ? 1.35F : 1.0F);
            float beat = getHeartbeatPulse(age);
            float mult = (level2 ? 2.4F : 1.0F) * factor;
            float pitchThrob = (-beat * 0.55F + Mth.sin(age * 0.24F) * 0.25F) * mult;
            float rollSway = (Mth.sin(age * 0.20F) * (0.42F + beat * 0.32F)) * mult;
            event.setPitch(event.getPitch() + pitchThrob);
            event.setRoll(event.getRoll() + rollSway);
        }
    }

    @SubscribeEvent
    public static void onRenderGuiPost(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        MobEffectInstance climax = mc.player.getEffect(YsmBodyMod.CLIMAX_EFFECT);
        float pt = event.getPartialTick().getGameTimeDeltaPartialTick(true);
        float factor = getSmoothedClimaxFactor(pt);
        boolean wearingBrainwashHelmet = HollowBodyEntity.isBrainwashHelmet(mc.player.getItemBySlot(EquipmentSlot.HEAD));
        if (wearingBrainwashHelmet && factor <= 0.001F) {
            GuiGraphics graphics = event.getGuiGraphics();
            int w = graphics.guiWidth();
            int h = graphics.guiHeight();
            float age = mc.player.tickCount + pt;
            float time = age * 0.36F;
            float pulse = 0.5F + 0.5F * Mth.sin(time);

            // 粉色视野模糊（比高潮状态的白色模糊更轻，但持续存在）
            int pinkHazeAlpha = Mth.clamp((int) (68 + 18 * pulse), 0, 105);
            int pinkHazeColor = (pinkHazeAlpha << 24) | 0xFF99CC;
            graphics.fill(0, 0, w, h, pinkHazeColor);

            int hBarCount = 18;
            int hBarHeight = Math.max(1, h / hBarCount);
            for (int i = 0; i < hBarCount; i++) {
                float wave = Mth.sin(time * 1.4F + i * 0.72F);
                int stripAlpha = Mth.clamp((int) (22 + 20 * Math.abs(wave)), 0, 72);
                int stripColor = (stripAlpha << 24) | 0xFFB6D9;
                int offset = (int) (wave * 10);
                graphics.fill(Math.max(0, offset), i * hBarHeight, Math.min(w, w + offset), (i + 1) * hBarHeight + 1, stripColor);
            }

            int vBarCount = 24;
            int vBarWidth = Math.max(1, w / vBarCount);
            for (int j = 0; j < vBarCount; j++) {
                float wave = Mth.cos(time * 1.15F + j * 0.65F);
                int stripAlpha = Mth.clamp((int) (18 + 16 * Math.abs(wave)), 0, 62);
                int stripColor = (stripAlpha << 24) | 0xFF8EC6;
                int offsetY = (int) (wave * 9);
                graphics.fill(j * vBarWidth, Math.max(0, offsetY), (j + 1) * vBarWidth + 1, Math.min(h, h + offsetY), stripColor);
            }
        }
        if (factor > 0.001F) {
            boolean level2 = (climax != null) ? (climax.getAmplifier() >= 1) : lastClimaxWasLevel2;
            GuiGraphics graphics = event.getGuiGraphics();
            int w = graphics.guiWidth();
            int h = graphics.guiHeight();
            float age = (mc.player.tickCount + pt) * (level2 ? 1.35F : 1.0F);
            float time = age * 0.42F;
            float beat = getHeartbeatPulse(age);
            float pulse = 0.5F + 0.5F * Mth.sin(time);

            int baseAlphaOffset = level2 ? 142 : 125;
            int rawHazeAlpha = Mth.clamp((int) (baseAlphaOffset + 32 * pulse + (level2 ? 48 : 45) * beat), 0, 212);
            int baseHazeAlpha = Mth.clamp((int) (rawHazeAlpha * factor), 0, 212);
            int baseHazeColor = (baseHazeAlpha << 24) | (level2 ? 0xF7E8F2 : 0xF5F0F6);
            graphics.fill(0, 0, w, h, baseHazeColor);

            float ampScale = (level2 ? 1.18F : 1.0F) + beat * (level2 ? 0.78F : 0.65F);
            int hBarCount = 18;
            int hBarHeight = Math.max(1, h / hBarCount);
            for (int i = 0; i < hBarCount; i++) {
                float wave = Mth.sin(time * 1.6F + i * 0.72F);
                int stripAlpha = Mth.clamp((int) ((46 + 38 * Math.abs(wave)) * ampScale * factor), 0, 175);
                int stripColor = (stripAlpha << 24) | 0xFFFFFF;
                int offset = (int) (wave * 16 * ampScale * factor);
                graphics.fill(Math.max(0, offset), i * hBarHeight, Math.min(w, w + offset), (i + 1) * hBarHeight + 1, stripColor);
            }

            int vBarCount = 24;
            int vBarWidth = Math.max(1, w / vBarCount);
            for (int j = 0; j < vBarCount; j++) {
                float wave = Mth.cos(time * 1.3F + j * 0.65F);
                int stripAlpha = Mth.clamp((int) ((35 + 30 * Math.abs(wave)) * ampScale * factor), 0, 155);
                int stripColor = (stripAlpha << 24) | 0xEFE8F2;
                int offsetY = (int) (wave * 14 * ampScale * factor);
                graphics.fill(j * vBarWidth, Math.max(0, offsetY), (j + 1) * vBarWidth + 1, Math.min(h, h + offsetY), stripColor);
            }
        }
    }

    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && !mc.player.getData(YsmBodyMod.PLAYER_BODY).hasBody()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRenderArm(RenderArmEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && !mc.player.getData(YsmBodyMod.PLAYER_BODY).hasBody()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRenderPlayerPre(RenderPlayerEvent.Pre event) {
        Player player = event.getEntity();
        PlayerBodyAttachment att = player.getData(YsmBodyMod.PLAYER_BODY);
        MobEffectInstance climax = player.isSpectator() ? null : player.getEffect(YsmBodyMod.CLIMAX_EFFECT);
        if (climax != null) {
            boolean level2 = climax.getAmplifier() >= 1;
            float t = player.tickCount + event.getPartialTick();
            // Strider-style shivering (rapid Y-axis yaw oscillation like StriderRenderer.isShaking)
            float shakeDeg = (float) (Math.cos((double) t * 3.25) * (level2 ? 4.8 : 2.8));
            event.getPoseStack().mulPose(Axis.YP.rotationDegrees(shakeDeg));
        }
        if (!att.hasBody()) {
            event.setCanceled(true);
            Minecraft mc = Minecraft.getInstance();
            if (slimeOuterModel == null) {
                slimeOuterModel = new SlimeModel<>(mc.getEntityModels().bakeLayer(ModelLayers.SLIME_OUTER));
                slimeInnerModel = new SlimeModel<>(mc.getEntityModels().bakeLayer(ModelLayers.SLIME));
            }

            PoseStack poseStack = event.getPoseStack();
            poseStack.pushPose();
            float yaw = player.yBodyRot;
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
            poseStack.scale(-0.45F, -0.45F, 0.45F);
            poseStack.translate(0.0, -1.501, 0.0);

            VertexConsumer innerVc = event.getMultiBufferSource().getBuffer(RenderType.entityCutoutNoCull(SLIME_TEXTURE));
            slimeInnerModel.renderToBuffer(poseStack, innerVc, event.getPackedLight(), OverlayTexture.NO_OVERLAY);

            VertexConsumer outerVc = event.getMultiBufferSource().getBuffer(RenderType.entityTranslucent(SLIME_TEXTURE));
            slimeOuterModel.renderToBuffer(poseStack, outerVc, event.getPackedLight(), OverlayTexture.NO_OVERLAY);

            poseStack.popPose();
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onClientInteractArmorStandSpecific(PlayerInteractEvent.EntityInteractSpecific event) {
        if (event.getLevel().isClientSide && event.getTarget() instanceof ArmorStand stand) {
            if (ClientPacketHandler.armorStandData.containsKey(stand.getId())) {
                event.setCancellationResult(InteractionResult.SUCCESS);
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onClientInteractArmorStandGeneral(PlayerInteractEvent.EntityInteract event) {
        if (event.getLevel().isClientSide && event.getTarget() instanceof ArmorStand stand) {
            if (ClientPacketHandler.armorStandData.containsKey(stand.getId())) {
                event.setCancellationResult(InteractionResult.SUCCESS);
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    public static void onRenderLivingPre(RenderLivingEvent.Pre<?, ?> event) {
        if (event.getEntity() instanceof ArmorStand stand) {
            ClientPacketHandler.StandRenderInfo info = ClientPacketHandler.armorStandData.get(stand.getId());
            if (info != null && !info.bodyStack().isEmpty()) {
                BodyContents contents = info.bodyStack().get(YsmBodyMod.BODY_CONTENTS.get());
                if (contents != null) {
                    event.setCanceled(true);
                    String animName = info.animName();
                    int frameTick = info.frameTick();
                    boolean crouch = "sneak".equals(animName);
                    float headYaw = stand.getHeadPose().getY();
                    float headPitch = stand.getHeadPose().getX();

                    YsmDummyRenderer.renderYsmModel(
                            "stand_" + stand.getId(),
                            contents,
                            stand.getYRot(),
                            headYaw,
                            headPitch,
                            crouch,
                            animName,
                            true,
                            frameTick,
                            0.0F,
                            event.getPoseStack(),
                            event.getMultiBufferSource(),
                            event.getPackedLight()
                    );

                    // Render overhead body name above the ArmorStand
                    Minecraft mc = Minecraft.getInstance();
                    if (mc.getEntityRenderDispatcher().distanceToSqr(stand) < 4096.0) {
                        String overheadName = contents.getEffectiveOverheadName();
                        if (overheadName != null && !overheadName.isBlank()) {
                            PoseStack ps = event.getPoseStack();
                            ps.pushPose();
                            ps.translate(0.0, stand.getBbHeight() + 0.35, 0.0);
                            ps.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
                            ps.scale(0.025F, -0.025F, 0.025F);
                            Matrix4f matrix4f = ps.last().pose();
                            float bgOpacity = mc.options.getBackgroundOpacity(0.25F);
                            int bgColor = (int) (bgOpacity * 255.0F) << 24;
                            Font font = mc.font;
                            Component nameComp = Component.literal(overheadName);
                            float xOffset = (float) (-font.width(nameComp) / 2);
                            font.drawInBatch(nameComp, xOffset, 0.0F, 553648127, false, matrix4f, event.getMultiBufferSource(), Font.DisplayMode.SEE_THROUGH, bgColor, event.getPackedLight());
                            font.drawInBatch(nameComp, xOffset, 0.0F, -1, false, matrix4f, event.getMultiBufferSource(), Font.DisplayMode.NORMAL, 0, event.getPackedLight());
                            ps.popPose();
                        }
                    }
                }
            }
        }
    }

    private static void triggerPurchaseAction() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || selectedModelId == null || selectedModelId.isEmpty()) return;

        boolean alreadyOwned = ClientPacketHandler.clientPurchasedOwners.containsKey(selectedModelId);
        boolean hasWonder = clientHasWonderTotem(mc.player);

        if (!alreadyOwned || hasWonder) {
            String nameToUse = selectedDisplayName.isEmpty() ? formatModelName(selectedModelId) : selectedDisplayName;
            PacketDistributor.sendToServer(new PurchaseBodyPayload(selectedModelId, selectedTextureId, nameToUse, alreadyOwned && hasWonder));
        }
    }

    @SubscribeEvent
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        Screen screen = event.getScreen();
        invBodyButton = null;
        ysmShopActionButton = null;

        if (screen instanceof InventoryScreen invScreen) {
            int left = invScreen.getGuiLeft();
            int top = invScreen.getGuiTop();
            // Place "身体" button directly above the player portrait/head (left + 36, top - 16) so it NEVER collides with any inventory/recipe/offhand UI!
            invBodyButton = Button.builder(Component.literal("身体"), b ->
                    PacketDistributor.sendToServer(new OpenBodyMenuPayload())
            ).bounds(left + 36, Math.max(2, top - 16), 30, 15).build();

            event.addListener(invBodyButton);
        } else if (isYsmMainOrPreviewScreen(screen)) {
            PacketDistributor.sendToServer(new RequestShopStatePayload());

            for (GuiEventListener child : screen.children()) {
                YsmBridge.SelectedModelInfo info = YsmBridge.extractFromModelCardWidget(child);
                if (info != null) {
                    YsmBridge.recordClientKnownModel(info.modelId(), info.textureId());
                    if (selectedModelId.isEmpty()) {
                        selectedModelId = info.modelId();
                        selectedTextureId = info.textureId();
                        selectedDisplayName = info.displayName();
                    }
                }
            }
            java.util.Map<String, String> knownNow = YsmBridge.getClientKnownModelsMap();
            if (!knownNow.isEmpty()) {
                lastSyncedRevision = YsmBridge.getClientModelsRevision();
                PacketDistributor.sendToServer(new SyncYsmModelsPayload(knownNow));
            }

            int btnW = 152;
            int btnX = screen.width - btnW - 8;
            int btnY = 6;
            ysmShopActionButton = Button.builder(Component.literal("§b§l★ 免费领取此身体"), b -> triggerPurchaseAction())
                    .bounds(btnX, btnY, btnW, 20)
                    .build();
            event.addListener(ysmShopActionButton);
            updateYsmOverlayButton();
        }
    }

    @SubscribeEvent
    public static void onScreenClose(ScreenEvent.Closing event) {
        if (isAnyYsmScreen(event.getScreen())) {
            ysmShopActionButton = null;
        }
    }

    private static String formatModelName(String rawId) {
        if (rawId == null || rawId.isEmpty()) return "未选择模型";
        int idx = rawId.lastIndexOf('/');
        if (idx < 0) idx = rawId.lastIndexOf(':');
        return idx >= 0 ? rawId.substring(idx + 1) : rawId;
    }

    private static void updateYsmOverlayButton() {
        if (ysmShopActionButton == null) return;
        if (selectedModelId == null || selectedModelId.isEmpty()) {
            ysmShopActionButton.setMessage(Component.literal("§7请点击左侧模型卡片"));
            ysmShopActionButton.active = false;
            return;
        }
        String owner = ClientPacketHandler.clientPurchasedOwners.get(selectedModelId);
        Minecraft mc = Minecraft.getInstance();
        boolean hasWonder = clientHasWonderTotem(mc.player);

        if (owner != null && !owner.isEmpty()) {
            if (hasWonder) {
                if (ClientPacketHandler.clientHasFreeQuota) {
                    ysmShopActionButton.setMessage(Component.literal("§d§l★ 免费领取此身体 (首具免费)"));
                } else {
                    ysmShopActionButton.setMessage(Component.literal("§d§l购买此身体 (" + ClientPacketHandler.clientCurrentPrice + " 绿宝石)"));
                }
                ysmShopActionButton.active = true;
            } else {
                ysmShopActionButton.setMessage(Component.literal("§c该身体已有主人"));
                ysmShopActionButton.active = false;
            }
        } else if (ClientPacketHandler.clientHasFreeQuota) {
            ysmShopActionButton.setMessage(Component.literal("§b§l★ 免费领取此身体 (首具免费)"));
            ysmShopActionButton.active = true;
        } else {
            ysmShopActionButton.setMessage(Component.literal("§a§l购买此身体 (" + ClientPacketHandler.clientCurrentPrice + " 绿宝石)"));
            ysmShopActionButton.active = true;
        }
    }

    @SubscribeEvent
    public static void onScreenRenderPost(ScreenEvent.Render.Post event) {
        Screen screen = event.getScreen();
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        GuiGraphics graphics = event.getGuiGraphics();

        if (isYsmMainOrPreviewScreen(screen)) {
            int barW = 240;
            int barX = screen.width - barW - 166;
            if (barX < 4) barX = 4;
            graphics.fill(barX, 6, barX + barW, 26, 0xDD121622);
            graphics.renderOutline(barX, 6, barW, 20, 0xFF55AAFF);

            String modelLabel = selectedDisplayName.isEmpty() ? formatModelName(selectedModelId) : selectedDisplayName;
            String priceText = ClientPacketHandler.clientHasFreeQuota
                    ? "§b首具免费"
                    : ("§a" + ClientPacketHandler.clientCurrentPrice + "绿宝石");
            graphics.drawString(mc.font, "§f选中: §e" + modelLabel + " §7| " + priceText, barX + 6, 12, 0xFFFFFF);

            if (ysmShopActionButton != null) {
                ysmShopActionButton.render(graphics, event.getMouseX(), event.getMouseY(), event.getPartialTick());
            }
        } else if (screen instanceof InventoryScreen invScreen) {
            int left = invScreen.getGuiLeft();
            int top = invScreen.getGuiTop();
            if (invBodyButton != null) {
                // Keep button synced with recipe book toggle (which shifts guiLeft)
                invBodyButton.setX(left + 36);
                invBodyButton.setY(Math.max(2, top - 16));
                invBodyButton.render(graphics, event.getMouseX(), event.getMouseY(), event.getPartialTick());
            }

            PlayerBodyAttachment att = mc.player.getData(YsmBodyMod.PLAYER_BODY);
            if (!att.hasBody()) {
                for (Slot slot : invScreen.getMenu().slots) {
                    if (slot.container == mc.player.getInventory()) {
                        int slotIdx = slot.getContainerSlot();
                        // Slots 9..39 are main bag & armor (locked); slot 40 is offhand (unlocked for slime!)
                        if (slotIdx >= 9 && slotIdx < 40) {
                            int sx = left + slot.x;
                            int sy = top + slot.y;
                            graphics.fill(sx, sy, sx + 16, sy + 16, 0xCC3A1010);
                            graphics.drawCenteredString(mc.font, "§c×", sx + 8, sy + 4, 0xFF5555);
                        }
                    }
                }
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onMouseClick(ScreenEvent.MouseButtonPressed.Pre event) {
        Screen screen = event.getScreen();
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        if (isAnyYsmScreen(screen) && event.getButton() == 0) {
            double mx = event.getMouseX();
            double my = event.getMouseY();

            if (ysmShopActionButton != null && ysmShopActionButton.active
                    && mx >= ysmShopActionButton.getX() && mx <= ysmShopActionButton.getX() + ysmShopActionButton.getWidth()
                    && my >= ysmShopActionButton.getY() && my <= ysmShopActionButton.getY() + ysmShopActionButton.getHeight()) {
                mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                triggerPurchaseAction();
                event.setCanceled(true);
                return;
            }

            Optional<GuiEventListener> clickedChild = screen.getChildAt(mx, my);
            if (clickedChild.isPresent()) {
                YsmBridge.SelectedModelInfo info = YsmBridge.extractFromModelCardWidget(clickedChild.get());
                if (info != null) {
                    selectedModelId = info.modelId();
                    selectedTextureId = info.textureId();
                    selectedDisplayName = info.displayName();
                    updateYsmOverlayButton();
                }
            }
        } else if (screen instanceof AbstractContainerScreen<?> containerScreen && !(screen instanceof BodyStatusScreen)) {
            PlayerBodyAttachment att = mc.player.getData(YsmBodyMod.PLAYER_BODY);
            if (!att.hasBody()) {
                Slot hovered = containerScreen.getSlotUnderMouse();
                if (hovered != null && hovered.container == mc.player.getInventory() && hovered.getContainerSlot() >= 9 && hovered.getContainerSlot() < 40) {
                    event.setCanceled(true);
                }
            }
        }
    }
}
