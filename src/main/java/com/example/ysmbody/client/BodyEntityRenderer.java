package com.example.ysmbody.client;

import com.example.ysmbody.YsmBodyMod;
import com.example.ysmbody.data.BodyContents;
import com.example.ysmbody.entity.BodyEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;

public class BodyEntityRenderer extends EntityRenderer<BodyEntity> {
    public BodyEntityRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    protected boolean shouldShowName(BodyEntity entity) {
        return false;
    }

    @Override
    public void render(BodyEntity entity, float entityYaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        ItemStack stack = entity.getBodyStack();
        if (stack.isEmpty()) return;

        BodyContents contents = stack.get(YsmBodyMod.BODY_CONTENTS.get());
        int variant = Math.floorMod(entity.getPoseVariant(), BodyEntity.POSE_COUNT);

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - entity.getYRot()));

        float headYaw = 0.0F;
        float headPitch = 0.0F;

        // ONLY supine (正躺), side-lying (侧躺), and prone (趴着) limp poses!
        switch (variant) {
            case 0 -> {
                // 0: 趴着 (Prone face-down flat on ground)
                poseStack.translate(0.0, 0.12, -0.82);
                poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
                headYaw = 40.0F;
            }
            case 1 -> {
                // 1: 正躺 (Supine face-up flat on ground)
                poseStack.translate(0.0, 0.12, 0.82);
                poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
                headYaw = -30.0F;
            }
            case 2 -> {
                // 2: 左侧躺 (Left-side flat lying)
                poseStack.translate(-0.14, 0.16, -0.78);
                poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
                poseStack.mulPose(Axis.ZP.rotationDegrees(85.0F));
                headYaw = 20.0F;
                headPitch = 12.0F;
            }
            case 3 -> {
                // 3: 右侧躺 (Right-side flat lying)
                poseStack.translate(0.14, 0.16, -0.78);
                poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
                poseStack.mulPose(Axis.ZP.rotationDegrees(-85.0F));
                headYaw = -20.0F;
                headPitch = 12.0F;
            }
            case 4 -> {
                // 4: 斜趴着 (Diagonal sprawled face-down)
                poseStack.mulPose(Axis.YP.rotationDegrees(35.0F));
                poseStack.translate(0.0, 0.12, -0.82);
                poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
                headYaw = -45.0F;
            }
            default -> {
                // 5: 斜正躺 (Diagonal supine face-up)
                poseStack.mulPose(Axis.YP.rotationDegrees(-40.0F));
                poseStack.translate(0.0, 0.12, 0.82);
                poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
                headYaw = 28.0F;
            }
        }

        boolean renderedYsm = false;
        if (contents != null) {
            renderedYsm = YsmDummyRenderer.renderYsmModel(
                    "ground_" + entity.getId(),
                    contents,
                    0.0F,
                    headYaw,
                    headPitch,
                    false,
                    "",
                    true,
                    0,
                    0.0F,
                    poseStack,
                    buffer,
                    packedLight
            );
        }
        if (!renderedYsm) {
            poseStack.scale(1.5F, 1.5F, 1.5F);
            Minecraft.getInstance().getItemRenderer().renderStatic(
                    stack, ItemDisplayContext.FIXED, packedLight, OverlayTexture.NO_OVERLAY, poseStack, buffer, entity.level(), entity.getId()
            );
        }
        poseStack.popPose();

        if (contents != null && this.entityRenderDispatcher.distanceToSqr(entity) < 4096.0) {
            renderSingleNameTag(entity, Component.literal(contents.getEffectiveOverheadName()), poseStack, buffer, packedLight);
        }
    }

    private void renderSingleNameTag(BodyEntity entity, Component text, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();
        poseStack.translate(0.0, 0.85, 0.0);
        poseStack.mulPose(this.entityRenderDispatcher.cameraOrientation());
        poseStack.scale(0.025F, -0.025F, 0.025F);

        Matrix4f matrix4f = poseStack.last().pose();
        float bgOpacity = Minecraft.getInstance().options.getBackgroundOpacity(0.25F);
        int bgColor = (int) (bgOpacity * 255.0F) << 24;
        Font font = this.getFont();
        float xOffset = (float) (-font.width(text) / 2);

        font.drawInBatch(text, xOffset, 0.0F, 553648127, false, matrix4f, buffer, Font.DisplayMode.SEE_THROUGH, bgColor, packedLight);
        font.drawInBatch(text, xOffset, 0.0F, -1, false, matrix4f, buffer, Font.DisplayMode.NORMAL, 0, packedLight);
        poseStack.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(BodyEntity entity) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
