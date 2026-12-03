package com.example.ysmbody.data;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class ShopSavedData extends SavedData {
    private static final String DATA_NAME = "ysmbody_global_shop_v8";

    private final Map<String, String> purchasedOwners = new HashMap<>();
    private final Set<String> claimedFreePlayers = new HashSet<>();
    private final Map<String, Integer> playerPurchaseCounts = new HashMap<>();

    public ShopSavedData() {
    }

    public static ShopSavedData get(ServerLevel level) {
        ServerLevel overworld = level.getServer().overworld();
        return overworld.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(ShopSavedData::new, ShopSavedData::load, null),
                DATA_NAME
        );
    }

    public static ShopSavedData load(CompoundTag tag, HolderLookup.Provider provider) {
        ShopSavedData data = new ShopSavedData();
        CompoundTag mapTag = tag.getCompound("PurchasedOwners");
        for (String key : mapTag.getAllKeys()) {
            data.purchasedOwners.put(key, mapTag.getString(key));
        }
        ListTag freeList = tag.getList("ClaimedFreePlayers", Tag.TAG_STRING);
        for (int i = 0; i < freeList.size(); i++) {
            data.claimedFreePlayers.add(freeList.getString(i));
        }
        CompoundTag countTag = tag.getCompound("PlayerPurchaseCounts");
        for (String key : countTag.getAllKeys()) {
            data.playerPurchaseCounts.put(key, countTag.getInt(key));
        }
        // Migrate legacy players who already claimed free in older saves so their count is at least 1
        for (String uuidStr : data.claimedFreePlayers) {
            data.playerPurchaseCounts.putIfAbsent(uuidStr, 1);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        CompoundTag mapTag = new CompoundTag();
        for (Map.Entry<String, String> entry : purchasedOwners.entrySet()) {
            mapTag.putString(entry.getKey(), entry.getValue());
        }
        tag.put("PurchasedOwners", mapTag);

        ListTag freeList = new ListTag();
        for (String uuidStr : claimedFreePlayers) {
            freeList.add(StringTag.valueOf(uuidStr));
        }
        tag.put("ClaimedFreePlayers", freeList);

        CompoundTag countTag = new CompoundTag();
        for (Map.Entry<String, Integer> entry : playerPurchaseCounts.entrySet()) {
            countTag.putInt(entry.getKey(), entry.getValue());
        }
        tag.put("PlayerPurchaseCounts", countTag);
        return tag;
    }

    public boolean isPurchased(String modelId) {
        return purchasedOwners.containsKey(modelId);
    }

    public String getOwner(String modelId) {
        return purchasedOwners.getOrDefault(modelId, "");
    }

    public int getPlayerPurchaseCount(UUID playerUuid) {
        String key = playerUuid.toString();
        if (playerPurchaseCounts.containsKey(key)) {
            return Math.max(0, playerPurchaseCounts.get(key));
        }
        return claimedFreePlayers.contains(key) ? 1 : 0;
    }

    public boolean hasClaimedFree(UUID playerUuid) {
        return getPlayerPurchaseCount(playerUuid) > 0;
    }

    // 1st purchase (count == 0): 0 (free)
    // 2nd purchase (count == 1): 64
    // 3rd purchase (count == 2): 128
    // 4th+ purchase (count >= 3): 192
    public int getPriceForPlayer(UUID playerUuid) {
        int count = getPlayerPurchaseCount(playerUuid);
        if (count == 0) return 0;
        if (count == 1) return 64;
        if (count == 2) return 128;
        return 192;
    }

    public boolean tryAcquire(String modelId, UUID playerUuid, String playerName, boolean isFreeClaim) {
        if (purchasedOwners.containsKey(modelId)) {
            return false;
        }
        int prevCount = getPlayerPurchaseCount(playerUuid);
        if (isFreeClaim && prevCount > 0) {
            return false;
        }
        claimedFreePlayers.add(playerUuid.toString());
        playerPurchaseCounts.put(playerUuid.toString(), prevCount + 1);
        purchasedOwners.put(modelId, playerName);
        setDirty();
        return true;
    }

    public void forceAcquireWithWonderTotem(String modelId, UUID playerUuid, String playerName, boolean isFreeClaim) {
        int prevCount = getPlayerPurchaseCount(playerUuid);
        claimedFreePlayers.add(playerUuid.toString());
        playerPurchaseCounts.put(playerUuid.toString(), prevCount + 1);
        purchasedOwners.put(modelId, playerName);
        setDirty();
    }

    public Map<String, String> getPurchasedOwners() {
        return Map.copyOf(purchasedOwners);
    }
}
