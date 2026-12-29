package net.conczin.immersive_furniture.config;

import net.conczin.immersive_furniture.Common;

import java.util.LinkedList;
import java.util.List;

public final class Config extends JsonConfig {
    private static final Config INSTANCE = loadOrCreate(new Config(Common.MOD_ID), Config.class);

    public List<String> favorites = new LinkedList<>();
    public String immersiveLibraryUrl = "https://mca.conczin.net";


    public int maximumInteractDistance = 128;

    // How many times the same furniture needs to be placed before low-memory mode is activated.
    // That mode is limited to 1024 unique furniture and cannot be cleaned up again.
    // All other furniture is more expensive since they require a block entity.
    public int lowMemoryModeThreshold = 16;

    // Furniture data is somewhat large and not deduplicated by default.
    // Chunks therefore only store the hash, with the data kept in the world's immersive_furniture folder.
    // Disable to keep chunks self-contained, e.g. to copy them between worlds.
    // Structures and clients are handled automatically and not affected.
    public boolean saveAsHash = true;

    // Cost multiplier for furniture crafting costs.
    public float costMultiplier = 1.0f;

    // Required server permission level for crafting furniture. 0 allows everyone.
    public int requiredCraftingPermissionLevel = 0;

    // Interval in seconds between autosaves in the editor. Negative value disables autosave.
    public int autosaveInterval = 60;

    // The maximum number of mipmap levels supported (0 to disable, 3 for maximum quality).
    // Higher values reduce the maximum amount of unique furniture that can be rendered fast.
    // Lower values may lead to artifacts on steep view angles.
    public int maxMipLevel = 2;

    // Atlas sizes must be powers of two and at least 256; invalid values use their defaults.
    public int bakedAtlasSize = 1024;
    public int entityAtlasSize = 512;
    public int scratchAtlasSize = 512;

    // Caps initial sizes and growth. Graphics limits may reduce sizes further.
    public int maxAtlasSize = 8192;
    public boolean disableAtlasRefreshes = false;

    public Config(String name) {
        super(name);
    }

    public static Config getInstance() {
        return INSTANCE;
    }

    public int getBakedAtlasSize() {
        return Math.min(validAtlasSize(bakedAtlasSize, 1024), getMaxAtlasSize());
    }

    public int getEntityAtlasSize() {
        return Math.min(validAtlasSize(entityAtlasSize, 512), getMaxAtlasSize());
    }

    public int getScratchAtlasSize() {
        return Math.min(validAtlasSize(scratchAtlasSize, 512), getMaxAtlasSize());
    }

    public int getMaxAtlasSize() {
        return validAtlasSize(maxAtlasSize, 8192);
    }

    private static int validAtlasSize(int size, int fallback) {
        return size >= 256 && (size & (size - 1)) == 0 ? size : fallback;
    }

    @Override
    int getVersion() {
        return 2;
    }
}
