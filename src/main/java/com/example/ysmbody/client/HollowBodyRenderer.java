package com.example.ysmbody.client;

import com.example.ysmbody.YsmBodyMod;
import com.example.ysmbody.data.BodyContents;
import com.example.ysmbody.entity.HollowBodyEntity;
import com.example.ysmbody.logic.YsmBridge;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class HollowBodyRenderer extends EntityRenderer<HollowBodyEntity> {
    private static final Map<UUID, String[]> RESOLVED_ENTITY_SKINS = new ConcurrentHashMap<>();
    private static final Set<String> FAILED_MODEL_IDS = ConcurrentHashMap.newKeySet();

    public HollowBodyRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.5F;
    }

    @Override
    protected boolean shouldShowName(HollowBodyEntity entity) {
        return false;
    }

    @Override
    public void render(HollowBodyEntity entity, float entityYaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        ItemStack stack = entity.getBodyStack();
        BodyContents contents = stack.isEmpty() ? null : stack.get(YsmBodyMod.BODY_CONTENTS.get());
        if (contents == null) {
            contents = BodyContents.createFresh("default", "-", "空体怪", "空体怪");
        }

        UUID uuid = entity.getUUID();
        if (RESOLVED_ENTITY_SKINS.size() > 256) {
            RESOLVED_ENTITY_SKINS.clear();
        }

        String[] resolved = RESOLVED_ENTITY_SKINS.get(uuid);
        if (resolved != null) {
            contents = BodyContents.createFresh(resolved[0], resolved[1], resolved[0], "空体怪");
        } else {
            Map<String, String> knownMap = YsmBridge.getClientKnownModelsMap();
            String mId = contents.modelId();
            if ("default".equals(mId) || FAILED_MODEL_IDS.contains(mId)) {
                List<String> validKeys = new ArrayList<>();
                for (String k : knownMap.keySet()) {
                    if (!"default".equals(k) && !FAILED_MODEL_IDS.contains(k)) {
                        validKeys.add(k);
                    }
                }
                if (!validKeys.isEmpty()) {
                    int idx = Math.floorMod(uuid.hashCode(), validKeys.size());
                    String picked = validKeys.get(idx);
                    String tex = knownMap.getOrDefault(picked, "-");
                    contents = BodyContents.createFresh(picked, tex, picked, "空体怪");
                }
            } else if ("-".equals(contents.textureId()) || contents.textureId().isBlank()) {
                String tex = knownMap.getOrDefault(mId, "-");
                contents = BodyContents.createFresh(mId, tex, contents.modelDisplayName(), contents.buyerName());
            }
        }

        float bodyYaw = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
        float headYaw = Mth.rotLerp(partialTick, entity.yHeadRotO, entity.yHeadRot);
        float headYawOffset = Mth.wrapDegrees(headYaw - bodyYaw);
        float headPitch = Mth.lerp(partialTick, entity.xRotO, entity.getXRot());
        float walkSpd = entity.walkAnimation.speed(partialTick);
        float walkPos = entity.walkAnimation.position(partialTick);
        boolean moving = walkSpd > 0.02F || entity.getDeltaMovement().horizontalDistanceSqr() > 0.0002;
        String anim = moving ? "walk" : "idle";

        boolean loadedRealSkin = YsmDummyRenderer.renderYsmModelWithWalk(
                "hollow_" + entity.getId(),
                contents,
                bodyYaw,
                headYawOffset,
                headPitch,
                false,
                anim,
                false,
                0,
                Math.max(walkSpd, moving ? 0.65F : 0.0F),
                walkPos,
                partialTick,
                poseStack,
                buffer,
                packedLight
        );

        if (loadedRealSkin && !"default".equals(contents.modelId())) {
            RESOLVED_ENTITY_SKINS.put(uuid, new String[]{contents.modelId(), contents.textureId()});
        } else if (!"default".equals(contents.modelId())) {
            FAILED_MODEL_IDS.add(contents.modelId());
            RESOLVED_ENTITY_SKINS.remove(uuid);
        }
    }

    @Override
    public ResourceLocation getTextureLocation(HollowBodyEntity entity) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
