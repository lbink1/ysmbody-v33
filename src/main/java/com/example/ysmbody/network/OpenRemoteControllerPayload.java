package com.example.ysmbody.network;

import com.example.ysmbody.YsmBodyMod;
import com.example.ysmbody.data.RemoteEggData;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record OpenRemoteControllerPayload(boolean mainHand, RemoteEggData data) implements CustomPacketPayload {
    public static final Type<OpenRemoteControllerPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(YsmBodyMod.MODID, "open_remote_controller"));

    public static final StreamCodec<RegistryFriendlyByteBuf, OpenRemoteControllerPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, OpenRemoteControllerPayload::mainHand,
            RemoteEggData.STREAM_CODEC, OpenRemoteControllerPayload::data,
            OpenRemoteControllerPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
