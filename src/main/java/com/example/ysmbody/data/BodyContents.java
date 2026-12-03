package com.example.ysmbody.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public record BodyContents(
        String bodyUuid,
        String modelId,
        String textureId,
        String modelDisplayName,
        String buyerName,
        String customName,
        boolean bindingCursed,
        int blackHoleMode, // 0 = off, 1 = small gravity (R=5), 2 = small black hole (R=5), 3 = large gravity (R=10), 4 = large black hole (R=10), 5 = mega black hole (R=20)
        boolean lewdSpeechActive,
        boolean hollowBody,
        List<ItemStack> storedSlots,
        ItemStack specialSlot
) {
    public static final int STORED_SIZE = 32;

    public static final Codec<BodyContents> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.optionalFieldOf("body_uuid", "").forGetter(BodyContents::bodyUuid),
            Codec.STRING.fieldOf("model_id").forGetter(BodyContents::modelId),
            Codec.STRING.optionalFieldOf("texture_id", "-").forGetter(BodyContents::textureId),
            Codec.STRING.fieldOf("model_display_name").forGetter(BodyContents::modelDisplayName),
            Codec.STRING.fieldOf("buyer_name").forGetter(BodyContents::buyerName),
            Codec.STRING.optionalFieldOf("custom_name", "").forGetter(BodyContents::customName),
            Codec.BOOL.optionalFieldOf("binding_cursed", false).forGetter(BodyContents::bindingCursed),
            Codec.INT.optionalFieldOf("black_hole_mode", 0).forGetter(BodyContents::blackHoleMode),
            Codec.BOOL.optionalFieldOf("lewd_speech_active", false).forGetter(BodyContents::lewdSpeechActive),
            Codec.BOOL.optionalFieldOf("hollow_body", false).forGetter(BodyContents::hollowBody),
            ItemStack.OPTIONAL_CODEC.listOf().optionalFieldOf("stored_slots", List.of()).forGetter(BodyContents::storedSlots),
            ItemStack.OPTIONAL_CODEC.optionalFieldOf("special_slot", ItemStack.EMPTY).forGetter(BodyContents::specialSlot)
    ).apply(instance, BodyContents::new));

    private static final StreamCodec<RegistryFriendlyByteBuf, List<ItemStack>> STACK_LIST_CODEC =
            ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list());

    public static final StreamCodec<RegistryFriendlyByteBuf, BodyContents> STREAM_CODEC = StreamCodec.of(
            (buf, data) -> {
                ByteBufCodecs.STRING_UTF8.encode(buf, data.bodyUuid());
                ByteBufCodecs.STRING_UTF8.encode(buf, data.modelId());
                ByteBufCodecs.STRING_UTF8.encode(buf, data.textureId());
                ByteBufCodecs.STRING_UTF8.encode(buf, data.modelDisplayName());
                ByteBufCodecs.STRING_UTF8.encode(buf, data.buyerName());
                ByteBufCodecs.STRING_UTF8.encode(buf, data.customName());
                buf.writeBoolean(data.bindingCursed());
                buf.writeVarInt(data.blackHoleMode());
                buf.writeBoolean(data.lewdSpeechActive());
                buf.writeBoolean(data.hollowBody());
                STACK_LIST_CODEC.encode(buf, data.storedSlots());
                ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, data.specialSlot());
            },
            buf -> new BodyContents(
                    ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf),
                    buf.readBoolean(),
                    buf.readVarInt(),
                    buf.readBoolean(),
                    buf.readBoolean(),
                    STACK_LIST_CODEC.decode(buf),
                    ItemStack.OPTIONAL_STREAM_CODEC.decode(buf)
            )
    );

    public static BodyContents createFresh(String modelId, String textureId, String modelDisplayName, String buyerName) {
        List<ItemStack> empty = new ArrayList<>(STORED_SIZE);
        for (int i = 0; i < STORED_SIZE; i++) {
            empty.add(ItemStack.EMPTY);
        }
        String tex = (textureId == null || textureId.isBlank()) ? "-" : textureId;
        return new BodyContents(UUID.randomUUID().toString(), modelId, tex, modelDisplayName, buyerName, "", false, 0, false, false, empty, ItemStack.EMPTY);
    }

    public boolean blackHoleActive() {
        return blackHoleMode > 0;
    }

    public String ensureUuid() {
        return (bodyUuid == null || bodyUuid.isBlank()) ? UUID.randomUUID().toString() : bodyUuid;
    }

    public String getEffectiveOverheadName() {
        if (customName != null && !customName.isBlank()) {
            return customName;
        }
        return buyerName;
    }

    public BodyContents withCustomName(String newCustomName) {
        return new BodyContents(ensureUuid(), modelId, textureId, modelDisplayName, buyerName, newCustomName == null ? "" : newCustomName, bindingCursed, blackHoleMode, lewdSpeechActive, hollowBody, storedSlots, specialSlot);
    }

    public BodyContents withBindingCursed(boolean cursed) {
        return new BodyContents(ensureUuid(), modelId, textureId, modelDisplayName, buyerName, customName, cursed, blackHoleMode, lewdSpeechActive, hollowBody, storedSlots, specialSlot);
    }

    public BodyContents withBlackHoleMode(int mode) {
        int clamped = Math.max(0, Math.min(5, mode));
        return new BodyContents(ensureUuid(), modelId, textureId, modelDisplayName, buyerName, customName, bindingCursed, clamped, lewdSpeechActive, hollowBody, storedSlots, specialSlot);
    }

    public BodyContents withBlackHoleActive(boolean active) {
        return withBlackHoleMode(active ? 4 : 0);
    }

    public BodyContents withLewdSpeechActive(boolean active) {
        return new BodyContents(ensureUuid(), modelId, textureId, modelDisplayName, buyerName, customName, bindingCursed, blackHoleMode, active, hollowBody, storedSlots, specialSlot);
    }

    public BodyContents withHollowBody(boolean hollow) {
        return new BodyContents(ensureUuid(), modelId, textureId, modelDisplayName, buyerName, customName, bindingCursed, blackHoleMode, lewdSpeechActive, hollow, storedSlots, specialSlot);
    }

    public BodyContents withStoredSlots(List<ItemStack> newSlots) {
        return new BodyContents(ensureUuid(), modelId, textureId, modelDisplayName, buyerName, customName, bindingCursed, blackHoleMode, lewdSpeechActive, hollowBody, newSlots, specialSlot);
    }

    public BodyContents withSpecialSlot(ItemStack newSpecial) {
        ItemStack safe = (newSpecial == null || newSpecial.isEmpty()) ? ItemStack.EMPTY : newSpecial.copy();
        return new BodyContents(ensureUuid(), modelId, textureId, modelDisplayName, buyerName, customName, bindingCursed, blackHoleMode, lewdSpeechActive, hollowBody, storedSlots, safe);
    }
}
