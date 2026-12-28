package net.conczin.immersive_furniture.data;

import com.mojang.math.Axis;
import net.minecraft.core.Direction;
import org.joml.Matrix3d;
import org.joml.Quaterniond;
import org.joml.Quaternionf;
import org.joml.Vector2i;
import org.joml.Vector3f;
import org.joml.Vector3i;

public class ModelUtils {
    public static Vector2i getFaceDimensions(FurnitureData.Element element, Direction direction) {
        switch (direction) {
            case UP, DOWN -> {
                return new Vector2i(
                        (int) (element.to.x - element.from.x),
                        (int) (element.to.z - element.from.z)
                );
            }
            case NORTH, SOUTH -> {
                return new Vector2i(
                        (int) (element.to.x - element.from.x),
                        (int) (element.to.y - element.from.y)
                );
            }
            case WEST, EAST -> {
                return new Vector2i(
                        (int) (element.to.z - element.from.z),
                        (int) (element.to.y - element.from.y)
                );
            }
            default -> throw new IllegalArgumentException("Invalid direction: " + direction);
        }
    }

    public static Vector3i to3D(FurnitureData.Element element, Direction direction, int x, int y, Vector3i target) {
        switch (direction) {
            case UP -> {
                return target.set(
                        (int) element.from.x + x,
                        (int) element.to.y,
                        (int) element.from.z + y
                );
            }
            case DOWN -> {
                return target.set(
                        (int) element.from.x + x,
                        (int) element.from.y,
                        (int) element.to.z - y
                );
            }
            case NORTH -> {
                return target.set(
                        (int) element.to.x - x,
                        (int) element.to.y - y,
                        (int) element.from.z
                );
            }
            case SOUTH -> {
                return target.set(
                        (int) element.from.x + x,
                        (int) element.to.y - y,
                        (int) element.to.z
                );
            }
            case WEST -> {
                return target.set(
                        (int) element.from.x,
                        (int) element.to.y - y,
                        (int) element.from.z + x
                );
            }
            case EAST -> {
                return target.set(
                        (int) element.to.x,
                        (int) element.to.y - y,
                        (int) element.to.z - x
                );
            }
            default -> throw new IllegalArgumentException("Invalid direction: " + direction);
        }
    }

    public record AxisAngle(Direction.Axis axis, float angle) {
    }

    public static Quaternionf getElementRotation(ElementRotation rotation) {
        return getElementRotation(rotation.angles());
    }

    // Degrees, applied X, then Y, then Z, same as Minecraft 26.x
    public static Quaternionf getElementRotation(Vector3f angles) {
        Vector3f radians = new Vector3f(angles).mul((float) Math.PI / 180);
        return new Quaternionf().rotationZYX(radians.z, radians.y, radians.x);
    }

    // The global axis an element turns around when one of its angles changes
    public static Vector3f getRotationAxis(Vector3f angles, Direction.Axis axis) {
        Vector3f later = new Vector3f(angles);
        for (int i = 0; i <= axis.ordinal(); i++) {
            later.setComponent(i, 0.0f);
        }
        return getElementRotation(later).transform(new Vector3f().setComponent(axis.ordinal(), 1.0f));
    }

    public static boolean isMultiAxis(Vector3f angles) {
        return (angles.x != 0 ? 1 : 0) + (angles.y != 0 ? 1 : 0) + (angles.z != 0 ? 1 : 0) > 1;
    }

    // Closest single axis rotation, which is all vanilla and older versions support
    public static AxisAngle toSingleAxis(Vector3f angles, Direction.Axis unrotatedAxis) {
        if (!isMultiAxis(angles)) {
            Direction.Axis axis = angles.x != 0 ? Direction.Axis.X : angles.y != 0 ? Direction.Axis.Y : angles.z != 0 ? Direction.Axis.Z : unrotatedAxis;
            return new AxisAngle(axis, angles.get(axis.ordinal()));
        }

        Quaternionf rotation = getElementRotation(angles);
        Vector3f imaginary = new Vector3f(rotation.x, rotation.y, rotation.z);
        int axis = imaginary.maxComponent();
        float angle = (float) Math.toDegrees(2.0 * Math.atan2(imaginary.get(axis), rotation.w));
        return new AxisAngle(Direction.Axis.values()[axis], normalizeAngle(angle));
    }

    // Wraps to (-180, 180] and removes float noise
    public static float normalizeAngle(float degrees) {
        float angle = degrees % 360.0f;
        float rounded = Math.round(angle * 100.0f) / 100.0f;
        if (Math.abs(angle - rounded) < 1.0e-4f || Math.abs(angle) < 5.0e-4f) angle = rounded;
        if (angle > 180.0f) return angle - 360.0f;
        if (angle <= -180.0f) return angle + 360.0f;
        return angle + 0.0f;
    }

    // Turns a rotation around a global axis
    public static Vector3f turn(Vector3f angles, Direction.Axis axis, float degrees) {
        Vector3f turn = new Vector3f().setComponent(axis.ordinal(), degrees);
        return toEulerAngles(toPreciseRotation(turn).mul(toPreciseRotation(angles)));
    }

    private static Quaterniond toPreciseRotation(Vector3f angles) {
        return new Quaterniond().rotationZYX(Math.toRadians(angles.z), Math.toRadians(angles.y), Math.toRadians(angles.x));
    }

    // Inverse of getElementRotation, JOML 1.10.5 gets some of these wrong
    private static Vector3f toEulerAngles(Quaterniond rotation) {
        Matrix3d m = new Matrix3d().set(rotation);
        double cosY = Math.hypot(m.m00, m.m01);
        double y = Math.atan2(-m.m02, cosY);
        double x = 0.0;
        double z;
        if (cosY > 1.0e-4) {
            x = Math.atan2(m.m12, m.m22);
            z = Math.atan2(m.m01, m.m00);
        } else {
            // X and Z turn around the same axis here, so only Z is used
            z = Math.atan2(-m.m10, m.m11);
        }

        // Every rotation has two solutions, pick the smaller one
        Vector3f first = toNormalizedDegrees(x, y, z);
        Vector3f second = toNormalizedDegrees(x + Math.PI, Math.PI - y, z + Math.PI);
        return sumOfAbsolutes(first) <= sumOfAbsolutes(second) ? first : second;
    }

    private static Vector3f toNormalizedDegrees(double x, double y, double z) {
        return new Vector3f(
                normalizeAngle((float) Math.toDegrees(x)),
                normalizeAngle((float) Math.toDegrees(y)),
                normalizeAngle((float) Math.toDegrees(z))
        );
    }

    private static float sumOfAbsolutes(Vector3f vec) {
        return Math.abs(vec.x) + Math.abs(vec.y) + Math.abs(vec.z);
    }

    // Expects pos to be in voxel space (16 units per block)
    public static void applyElementRotation(Vector3f pos, ElementRotation rotation) {
        if (rotation == null) return;
        Quaternionf quaternionf = getElementRotation(rotation);
        pos.mul(1.0f / 16.0f);
        pos.sub(rotation.origin());
        quaternionf.transform(pos);
        pos.add(rotation.origin());
        pos.mul(16.0f);
    }

    public static void applyInverseElementRotation(Vector3f pos, ElementRotation rotation) {
        Quaternionf quaternionf = getElementRotation(rotation).conjugate();
        pos.sub(rotation.origin());
        quaternionf.transform(pos);
        pos.add(rotation.origin());
    }

    public static Vector3f[] getCorners(FurnitureData.Element element) {
        Vector3f[] corners = new Vector3f[8];
        corners[0] = new Vector3f(element.from.x(), element.from.y(), element.from.z());
        corners[1] = new Vector3f(element.from.x(), element.from.y(), element.to.z());
        corners[2] = new Vector3f(element.from.x(), element.to.y(), element.from.z());
        corners[3] = new Vector3f(element.from.x(), element.to.y(), element.to.z());
        corners[4] = new Vector3f(element.to.x(), element.from.y(), element.from.z());
        corners[5] = new Vector3f(element.to.x(), element.from.y(), element.to.z());
        corners[6] = new Vector3f(element.to.x(), element.to.y(), element.from.z());
        corners[7] = new Vector3f(element.to.x(), element.to.y(), element.to.z());

        ElementRotation rotation = element.getRotation();
        for (int i = 0; i < 8; i++) {
            applyElementRotation(corners[i], rotation);
        }

        return corners;
    }

    public static Vector3f rotate(Vector3f vec, Direction.Axis axis, float rotation) {
        switch (axis) {
            case X -> Axis.XP.rotationDegrees(rotation).transform(vec);
            case Y -> Axis.YP.rotationDegrees(rotation).transform(vec);
            case Z -> Axis.ZP.rotationDegrees(rotation).transform(vec);
        }
        return vec;
    }
}
