package com.example.ysmbody.network;

import com.example.ysmbody.YsmBodyMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record UpdateArmorStandPosePayload(int entityId, String animName, int frameTick, float yaw, boolean retrieve) implements CustomPacketPayload {
    public static final Type<UpdateArmorStandPosePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(YsmBodyMod.MODID, "update_armor_stand_pose"));

    public static final StreamCodec<RegistryFriendlyByteBuf, UpdateArmorStandPosePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.INT, UpdateArmorStandPosePayload::entityId,
            ByteBufCodecs.STRING_UTF8, UpdateArmorStandPosePayload::animName,
            ByteBufCodecs.INT, UpdateArmorStandPosePayload::frameTick,
            ByteBufCodecs.FLOAT, UpdateArmorStandPosePayload::yaw,
            ByteBufCodecs.BOOL, UpdateArmorStandPosePayload::retrieve,
            UpdateArmorStandPosePayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
