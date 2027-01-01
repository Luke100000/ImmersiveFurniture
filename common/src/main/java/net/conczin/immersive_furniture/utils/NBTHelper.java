package net.conczin.immersive_furniture.utils;

import net.minecraft.nbt.*;
import net.minecraft.resources.Identifier;
import org.joml.Vector3f;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Helper class for working with NBT data.
 * Provides getOrDefault methods for common data types.
 */
@SuppressWarnings("ALL")
public class NBTHelper {

    public static String getString(CompoundTag tag, String key, String defaultValue) {
        return tag.getStringOr(key, defaultValue);
    }

    public static int getInt(CompoundTag tag, String key, int defaultValue) {
        return tag.getIntOr(key, defaultValue);
    }

    public static float getFloat(CompoundTag tag, String key, float defaultValue) {
        return tag.getFloatOr(key, defaultValue);
    }

    public static double getDouble(CompoundTag tag, String key, double defaultValue) {
        return tag.getDoubleOr(key, defaultValue);
    }

    public static boolean getBoolean(CompoundTag tag, String key, boolean defaultValue) {
        return tag.getBooleanOr(key, defaultValue);
    }

    public static byte getByte(CompoundTag tag, String key, byte defaultValue) {
        return tag.getByteOr(key, defaultValue);
    }

    public static short getShort(CompoundTag tag, String key, short defaultValue) {
        return tag.getShortOr(key, defaultValue);
    }

    public static long getLong(CompoundTag tag, String key, long defaultValue) {
        return tag.getLongOr(key, defaultValue);
    }

    public static Identifier getResourceLocation(CompoundTag tag, String key, Identifier defaultValue) {
        if (!tag.contains(key)) {
            return defaultValue;
        }
        Identifier location = Identifier.tryParse(tag.getStringOr(key, ""));
        return location == null ? defaultValue : location;
    }

    public static <E extends Enum<E>> E getEnum(CompoundTag tag, Class<E> enumClass, String key, E defaultValue) {
        try {
            return Enum.valueOf(enumClass, tag.getStringOr(key, "").toUpperCase());
        } catch (IllegalArgumentException | NullPointerException e) {
            return defaultValue;
        }
    }

    public static ListTag getFloatList(Vector3f vec) {
        ListTag listTag = new ListTag();
        listTag.add(FloatTag.valueOf(vec.x));
        listTag.add(FloatTag.valueOf(vec.y));
        listTag.add(FloatTag.valueOf(vec.z));
        return listTag;
    }

    public static Vector3f getVector3f(ListTag listTag) {
        return new Vector3f(
                listTag.getFloatOr(0, 0.0f),
                listTag.getFloatOr(1, 0.0f),
                listTag.getFloatOr(2, 0.0f)
        );
    }

    public static ListTag getStringList(Set<String> stringSet) {
        ListTag listTag = new ListTag();
        for (String str : stringSet) {
            listTag.add(StringTag.valueOf(str));
        }
        return listTag;
    }

    public static Set<String> getStringSet(ListTag listTag) {
        Set<String> stringSet = new LinkedHashSet<>();
        for (Tag tag : listTag) {
            if (tag instanceof StringTag stringTag) {
                stringTag.asString().ifPresent(stringSet::add);
            }
        }
        return stringSet;
    }
}
