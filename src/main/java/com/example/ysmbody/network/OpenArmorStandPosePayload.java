package com.example.ysmbody.network;

import com.example.ysmbody.YsmBodyMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record OpenArmorStandPosePayload(
        int entityId,
        String modelId,
        String textureId,
        String animName,
        int frameTick,
        float yaw
) implements CustomPacketPayload {
    public static final Type<OpenArmorStandPosePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(YsmBodyMod.MODID, "open_armor_stand_pose"));

    public static final StreamCodec<RegistryFriendlyByteBuf, OpenArmorStandPosePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.INT, OpenArmorStandPosePayload::entityId,
            ByteBufCodecs.STRING_UTF8, OpenArmorStandPosePayload::modelId,
            ByteBufCodecs.STRING_UTF8, OpenArmorStandPosePayload::textureId,
            ByteBufCodecs.STRING_UTF8, OpenArmorStandPosePayload::animName,
            ByteBufCodecs.INT, OpenArmorStandPosePayload::frameTick,
            ByteBufCodecs.FLOAT, OpenArmorStandPosePayload::yaw,
            OpenArmorStandPosePayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
