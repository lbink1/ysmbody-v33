package com.example.ysmbody.network;

import com.example.ysmbody.YsmBodyMod;
import com.example.ysmbody.data.RemoteEggData;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record UpdateRemoteControllerPayload(boolean mainHand, RemoteEggData data) implements CustomPacketPayload {
    public static final Type<UpdateRemoteControllerPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(YsmBodyMod.MODID, "update_remote_controller"));

    public static final StreamCodec<RegistryFriendlyByteBuf, UpdateRemoteControllerPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, UpdateRemoteControllerPayload::mainHand,
            RemoteEggData.STREAM_CODEC, UpdateRemoteControllerPayload::data,
            UpdateRemoteControllerPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
