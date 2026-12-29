package net.conczin.immersive_furniture.data;

import com.mojang.serialization.Codec;
import net.conczin.immersive_furniture.Common;
import net.conczin.immersive_furniture.config.Config;
import net.conczin.immersive_furniture.network.Network;
import net.conczin.immersive_furniture.network.s2c.FurnitureRegistryMessage;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.HashMap;
import java.util.Map;

public class ServerFurnitureRegistry {
    private static final Codec<FurnitureRegistrySavedData> CODEC = CompoundTag.CODEC.xmap(
            FurnitureRegistrySavedData::new,
            FurnitureRegistrySavedData::save
    );

    private static final SavedDataType<FurnitureRegistrySavedData> TYPE = new SavedDataType<>(
            Common.locate("immersive_furniture"),
            FurnitureRegistrySavedData::new,
            CODEC,
            null
    );

    public static FurnitureRegistrySavedData getData(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public static void increase(ServerLevel level, FurnitureData data) {
        String hash = data.getHash();
        FurnitureRegistrySavedData registry = getData(level);
        registry.usageCount.put(hash, registry.usageCount.getOrDefault(hash, 0) + 1);
        registry.setDirty();
    }

    public static int registerIdentifier(ServerLevel level, FurnitureData data, int from, int to) {
        String hash = data.getHash();
        FurnitureRegistrySavedData saveData = getData(level);

        // Already registered
        if (saveData.registry.hashToIdentifier.containsKey(hash)) {
            int identifier = saveData.registry.hashToIdentifier.get(hash);
            return identifier >= from && identifier <= to ? identifier : -1;
        }

        // Do not register if the hash is not used enough
        int count = saveData.usageCount.getOrDefault(hash, 0);
        if (count < Config.getInstance().lowMemoryModeThreshold) {
            return -1;
        }

        // Search for an available identifier
        for (int identifier = from; identifier <= to; identifier++) {
            if (!saveData.registry.identifierToHash.containsKey(identifier)) {
                // Register new identifier
                saveData.registry.hashToIdentifier.put(hash, identifier);
                saveData.registry.identifierToHash.put(identifier, hash);
                saveData.setDirty();

                // Sync with players
                FurnitureRegistryMessage message = new FurnitureRegistryMessage(Map.of(identifier, hash));
                for (ServerPlayer player : level.players()) {
                    Network.sendToPlayer(message, player);
                }

                return identifier;
            }
        }

        // The Registry is full
        return -1;
    }

    public static void syncWithPlayer(ServerPlayer player) {
        int chunkSize = 128;
        FurnitureRegistrySavedData savedData = getData(player.level());

        Map<Integer, String> subMap = new HashMap<>();
        for (String hash : savedData.registry.hashToIdentifier.keySet()) {
            int identifier = savedData.registry.hashToIdentifier.get(hash);
            subMap.put(identifier, hash);

            if (subMap.size() >= chunkSize) {
                FurnitureRegistryMessage message = new FurnitureRegistryMessage(subMap);
                Network.sendToPlayer(message, player);
                // The payload is encoded later on the network thread, so it must keep its own map
                subMap = new HashMap<>();
            }
        }

        if (!subMap.isEmpty()) {
            FurnitureRegistryMessage message = new FurnitureRegistryMessage(subMap);
            Network.sendToPlayer(message, player);
        }
    }

    public static class FurnitureRegistrySavedData extends SavedData {
        final Map<String, Integer> usageCount = new HashMap<>();
        final FurnitureRegistry registry = FurnitureRegistry.INSTANCE;

        public FurnitureRegistrySavedData() {
        }

        public FurnitureRegistrySavedData(CompoundTag nbt) {
            CompoundTag usageCountTag = nbt.getCompoundOrEmpty("usageCount");
            usageCountTag.keySet().forEach(key ->
                    usageCount.put(key, usageCountTag.getIntOr(key, 0)));

            CompoundTag hashToIdentifierTag = nbt.getCompoundOrEmpty("hashToIdentifier");
            hashToIdentifierTag.keySet().forEach(key -> {
                int id = hashToIdentifierTag.getIntOr(key, -1);
                if (id >= 0) {
                    registry.hashToIdentifier.put(key, id);
                    registry.identifierToHash.put(id, key);
                }
            });
        }

        public CompoundTag save() {
            CompoundTag nbt = new CompoundTag();
            CompoundTag usageCountTag = new CompoundTag();
            usageCount.forEach(usageCountTag::putInt);
            nbt.put("usageCount", usageCountTag);

            CompoundTag hashToIdentifierTag = new CompoundTag();
            registry.hashToIdentifier.forEach(hashToIdentifierTag::putInt);
            nbt.put("hashToIdentifier", hashToIdentifierTag);

            return nbt;
        }
    }
}
