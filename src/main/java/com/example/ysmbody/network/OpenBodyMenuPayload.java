package com.example.ysmbody.network;

import com.example.ysmbody.YsmBodyMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record OpenBodyMenuPayload() implements CustomPacketPayload {
    public static final Type<OpenBodyMenuPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(YsmBodyMod.MODID, "open_body_menu"));

    public static final StreamCodec<RegistryFriendlyByteBuf, OpenBodyMenuPayload> STREAM_CODEC =
            StreamCodec.unit(new OpenBodyMenuPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
