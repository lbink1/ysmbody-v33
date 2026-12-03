package com.example.ysmbody.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public record RemoteEggData(
        String linkUuid,
        boolean enabled,
        boolean locked,
        int gear,          // 1, 2, or 3
        boolean aphrodisiac // 催情 mode
) {
    public static final Codec<RemoteEggData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.optionalFieldOf("link_uuid", "").forGetter(RemoteEggData::linkUuid),
            Codec.BOOL.optionalFieldOf("enabled", false).forGetter(RemoteEggData::enabled),
            Codec.BOOL.optionalFieldOf("locked", false).forGetter(RemoteEggData::locked),
            Codec.INT.optionalFieldOf("gear", 2).forGetter(RemoteEggData::gear),
            Codec.BOOL.optionalFieldOf("aphrodisiac", false).forGetter(RemoteEggData::aphrodisiac)
    ).apply(instance, RemoteEggData::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, RemoteEggData> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, RemoteEggData::linkUuid,
            ByteBufCodecs.BOOL, RemoteEggData::enabled,
            ByteBufCodecs.BOOL, RemoteEggData::locked,
            ByteBufCodecs.INT, RemoteEggData::gear,
            ByteBufCodecs.BOOL, RemoteEggData::aphrodisiac,
            RemoteEggData::new
    );

    public static RemoteEggData defaultUnbound() {
        return new RemoteEggData("", false, false, 2, false);
    }

    public boolean isBound() {
        return linkUuid != null && !linkUuid.isBlank();
    }

    public int clampedGear() {
        return Math.max(1, Math.min(3, gear));
    }

    public RemoteEggData withLink(String newUuid) {
        return new RemoteEggData(newUuid, enabled, locked, clampedGear(), aphrodisiac);
    }

    public RemoteEggData withEnabled(boolean newEnabled) {
        return new RemoteEggData(linkUuid, newEnabled, locked, clampedGear(), aphrodisiac);
    }

    public RemoteEggData withLocked(boolean newLocked) {
        return new RemoteEggData(linkUuid, enabled, newLocked, clampedGear(), aphrodisiac);
    }

    public RemoteEggData withGear(int newGear) {
        int g = Math.max(1, Math.min(3, newGear));
        return new RemoteEggData(linkUuid, enabled, locked, g, aphrodisiac);
    }

    public RemoteEggData withAphrodisiac(boolean newAphrodisiac) {
        return new RemoteEggData(linkUuid, enabled, locked, clampedGear(), newAphrodisiac);
    }
}
