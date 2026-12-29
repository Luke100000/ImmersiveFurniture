package net.conczin.immersive_furniture.client.model;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import net.conczin.immersive_furniture.data.FurnitureData;
import net.minecraft.core.Direction;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

import static net.conczin.immersive_furniture.data.ModelUtils.getElementRotation;

public class AmbientOcclusion {
    private static final float RESOLUTION = 0.25f;
    private static final float CELL_HALF = 0.5f / RESOLUTION;
    private static final float BOUNDS_EPSILON = 0.0001f;
    private static final long COORDINATE_MASK = (1L << 20) - 1L;

    private static final class PrecomputedElement {
        private final FurnitureData.Element element;
        private final float originX;
        private final float originY;
        private final float originZ;
        private final float m00;
        private final float m01;
        private final float m02;
        private final float m10;
        private final float m11;
        private final float m12;
        private final float m20;
        private final float m21;
        private final float m22;
        private final float minX;
        private final float minY;
        private final float minZ;
        private final float maxX;
        private final float maxY;
        private final float maxZ;
        private final float opacity;

        private PrecomputedElement(FurnitureData.Element element, Quaternionf rotation, Vector3f origin, float opacity) {
            this.element = element;
            originX = origin.x;
            originY = origin.y;
            originZ = origin.z;

            float xx = rotation.x * rotation.x;
            float yy = rotation.y * rotation.y;
            float zz = rotation.z * rotation.z;
            float ww = rotation.w * rotation.w;
            float xy = rotation.x * rotation.y;
            float xz = rotation.x * rotation.z;
            float yz = rotation.y * rotation.z;
            float xw = rotation.x * rotation.w;
            float zw = rotation.z * rotation.w;
            float yw = rotation.y * rotation.w;
            float k = 1.0f / (xx + yy + zz + ww);

            m00 = (xx - yy - zz + ww) * k;
            m01 = 2.0f * (xy - zw) * k;
            m02 = 2.0f * (xz + yw) * k;
            m10 = 2.0f * (xy + zw) * k;
            m11 = (yy - xx - zz + ww) * k;
            m12 = 2.0f * (yz - xw) * k;
            m20 = 2.0f * (xz - yw) * k;
            m21 = 2.0f * (yz + xw) * k;
            m22 = (zz - xx - yy + ww) * k;

            minX = element.from.x + BOUNDS_EPSILON;
            minY = element.from.y + BOUNDS_EPSILON;
            minZ = element.from.z + BOUNDS_EPSILON;
            maxX = element.to.x - BOUNDS_EPSILON;
            maxY = element.to.y - BOUNDS_EPSILON;
            maxZ = element.to.z - BOUNDS_EPSILON;
            this.opacity = opacity;
        }

    }

    private final Long2ObjectOpenHashMap<ObjectOpenHashSet<PrecomputedElement>> placementCache = new Long2ObjectOpenHashMap<>();
    private final Long2ObjectOpenHashMap<PrecomputedElement[]> elementCache = new Long2ObjectOpenHashMap<>();
    private boolean prepared;

    private static final Vector3f[][] FACE_KERNELS = new Vector3f[Direction.values().length][];

    static {
        int radius = 4;
        List<Vector3f> kernel = new ArrayList<>();
        for (float x = -radius; x <= radius; x++) {
            for (float y = -radius; y <= radius; y++) {
                for (float z = -radius; z <= radius; z++) {
                    float distance = x * x + y * y + z * z;
                    if (distance > 0 && distance <= radius * radius) {
                        kernel.add(new Vector3f(x, y, z));
                    }
                }
            }
        }
        for (Direction direction : Direction.values()) {
            Vector3f normal = direction.step();
            List<Vector3f> faceOffsets = new ArrayList<>();
            for (Vector3f offset : kernel) {
                if (normal.dot(offset) > 0) {
                    faceOffsets.add(offset);
                }
            }
            FACE_KERNELS[direction.ordinal()] = faceOffsets.toArray(new Vector3f[0]);
        }
    }

    private static long packKey(int gx, int gy, int gz) {
        return ((long) gx & COORDINATE_MASK) << 40 |
               ((long) gy & COORDINATE_MASK) << 20 |
               ((long) gz & COORDINATE_MASK);
    }

    private static long getKey(float x, float y, float z) {
        return packKey(Math.round(x * RESOLUTION), Math.round(y * RESOLUTION), Math.round(z * RESOLUTION));
    }

    private void prepare() {
        if (prepared) return;

        for (Long2ObjectMap.Entry<ObjectOpenHashSet<PrecomputedElement>> entry : placementCache.long2ObjectEntrySet()) {
            elementCache.put(entry.getLongKey(), entry.getValue().toArray(new PrecomputedElement[0]));
        }
        placementCache.clear();
        prepared = true;
    }

    public void place(FurnitureData.Element element, float opacity) {
        if (prepared) throw new IllegalStateException("Cannot place elements after AO sampling has started");

        Vector3f center = element.getCenter();
        Quaternionf rotation = getElementRotation(element.getRotation());
        PrecomputedElement precomputed = new PrecomputedElement(
                element,
                new Quaternionf(rotation).conjugate(),
                center,
                opacity
        );
        if (precomputed.minX >= precomputed.maxX || precomputed.minY >= precomputed.maxY || precomputed.minZ >= precomputed.maxZ) {
            return;
        }

        float hx = (element.to.x - element.from.x) * 0.5f;
        float hy = (element.to.y - element.from.y) * 0.5f;
        float hz = (element.to.z - element.from.z) * 0.5f;

        // m stores the inverse rotation (world -> local), so columns of m are rows of R
        float worldHalfX = Math.abs(precomputed.m00) * hx + Math.abs(precomputed.m10) * hy + Math.abs(precomputed.m20) * hz;
        float worldHalfY = Math.abs(precomputed.m01) * hx + Math.abs(precomputed.m11) * hy + Math.abs(precomputed.m21) * hz;
        float worldHalfZ = Math.abs(precomputed.m02) * hx + Math.abs(precomputed.m12) * hy + Math.abs(precomputed.m22) * hz;

        int minGx = Math.round((center.x - worldHalfX - BOUNDS_EPSILON) * RESOLUTION);
        int maxGx = Math.round((center.x + worldHalfX + BOUNDS_EPSILON) * RESOLUTION);
        int minGy = Math.round((center.y - worldHalfY - BOUNDS_EPSILON) * RESOLUTION);
        int maxGy = Math.round((center.y + worldHalfY + BOUNDS_EPSILON) * RESOLUTION);
        int minGz = Math.round((center.z - worldHalfZ - BOUNDS_EPSILON) * RESOLUTION);
        int maxGz = Math.round((center.z + worldHalfZ + BOUNDS_EPSILON) * RESOLUTION);

        // Local-space half-extents of a world grid cell (rows of m)
        float localHalfX = CELL_HALF * (Math.abs(precomputed.m00) + Math.abs(precomputed.m01) + Math.abs(precomputed.m02)) + BOUNDS_EPSILON;
        float localHalfY = CELL_HALF * (Math.abs(precomputed.m10) + Math.abs(precomputed.m11) + Math.abs(precomputed.m12)) + BOUNDS_EPSILON;
        float localHalfZ = CELL_HALF * (Math.abs(precomputed.m20) + Math.abs(precomputed.m21) + Math.abs(precomputed.m22)) + BOUNDS_EPSILON;

        for (int gx = minGx; gx <= maxGx; gx++) {
            float dx = gx / RESOLUTION - precomputed.originX;
            for (int gy = minGy; gy <= maxGy; gy++) {
                float dy = gy / RESOLUTION - precomputed.originY;
                for (int gz = minGz; gz <= maxGz; gz++) {
                    float dz = gz / RESOLUTION - precomputed.originZ;

                    float localX = precomputed.m00 * dx + (precomputed.m01 * dy + precomputed.m02 * dz) + precomputed.originX;
                    if (localX + localHalfX < precomputed.minX || localX - localHalfX > precomputed.maxX) continue;

                    float localY = precomputed.m10 * dx + (precomputed.m11 * dy + precomputed.m12 * dz) + precomputed.originY;
                    if (localY + localHalfY < precomputed.minY || localY - localHalfY > precomputed.maxY) continue;

                    float localZ = precomputed.m20 * dx + (precomputed.m21 * dy + precomputed.m22 * dz) + precomputed.originZ;
                    if (localZ + localHalfZ < precomputed.minZ || localZ - localHalfZ > precomputed.maxZ) continue;

                    placementCache.computeIfAbsent(packKey(gx, gy, gz), ignored -> new ObjectOpenHashSet<>()).add(precomputed);
                }
            }
        }
    }

    private float is(float x, float y, float z, FurnitureData.Element ignored) {
        PrecomputedElement[] elements = elementCache.get(getKey(x, y, z));
        if (elements == null) return 0.0f;

        float opacity = 0.0f;
        for (PrecomputedElement p : elements) {
            if (p.element == ignored) continue;

            float localX = x - p.originX;
            float localY = y - p.originY;
            float localZ = z - p.originZ;

            float transformedX = p.m00 * localX + (p.m01 * localY + p.m02 * localZ) + p.originX;
            if (!(transformedX > p.minX && transformedX < p.maxX)) continue;

            float transformedY = p.m10 * localX + (p.m11 * localY + p.m12 * localZ) + p.originY;
            if (!(transformedY > p.minY && transformedY < p.maxY)) continue;

            float transformedZ = p.m20 * localX + (p.m21 * localY + p.m22 * localZ) + p.originZ;
            if (transformedZ > p.minZ && transformedZ < p.maxZ) {
                opacity = Math.max(opacity, p.opacity);
                if (opacity >= 1.0f) return 1.0f;
            }
        }
        return opacity;
    }

    Sampler createSampler(FurnitureData.Element element, Direction direction, Quaternionf rotation) {
        prepare();

        Vector3f[] base = FACE_KERNELS[direction.ordinal()];
        Vector3f[] offsets;
        if (rotation.x == 0.0f && rotation.y == 0.0f && rotation.z == 0.0f) {
            offsets = base;
        } else {
            offsets = new Vector3f[base.length];
            for (int i = 0; i < base.length; i++) {
                offsets[i] = rotation.transform(new Vector3f(base[i]));
            }
        }
        return new Sampler(element, offsets);
    }

    final class Sampler {
        private final FurnitureData.Element element;
        private final Vector3f[] offsets;

        private Sampler(FurnitureData.Element element, Vector3f[] offsets) {
            this.element = element;
            this.offsets = offsets;
        }

        float sample(Vector3f pos) {
            float value = 0.0f;
            for (Vector3f offset : offsets) {
                value += is(pos.x + offset.x, pos.y + offset.y, pos.z + offset.z, element);
            }
            return value / offsets.length;
        }
    }
}
