package net.conczin.immersive_furniture.client.gui;

import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Preview lighting matching 1.20.1. Preview poses mirror the model on Y, and with it the normals,
 * so the light directions are mirrored the same way to keep the 1.20.1 shading.
 */
public final class PreviewLighting {
    // 1.20.1's Lighting.DIFFUSE_LIGHT_0/1
    private static final Vector3f DIFFUSE_LIGHT_0 = new Vector3f(0.2f, 1.0f, -0.7f).normalize();
    private static final Vector3f DIFFUSE_LIGHT_1 = new Vector3f(-0.2f, 1.0f, 0.7f).normalize();

    // 1.20.1's Lighting.setupFor3DItems() diffuse light directions
    private static final Vector3f GALLERY_LIGHT_0 = galleryLight(DIFFUSE_LIGHT_0);
    private static final Vector3f GALLERY_LIGHT_1 = galleryLight(DIFFUSE_LIGHT_1);

    public record Lights(Vector3f light0, Vector3f light1) {
    }

    private PreviewLighting() {
    }

    public static Lights gallery(float pitch) {
        // Gallery lights stay fixed in screen space; the Y mirror commutes with the yaw rotation
        Matrix4f mirror = new Matrix4f().rotateX(pitch).scale(1, -1, 1).rotateX(-pitch);
        return new Lights(
                mirror.transformDirection(GALLERY_LIGHT_0, new Vector3f()),
                mirror.transformDirection(GALLERY_LIGHT_1, new Vector3f())
        );
    }

    public static Lights editor(float yaw, float pitch) {
        // 1.20.1 rotates the level lights with the editor camera
        Matrix4f rotation = new Matrix4f().rotateX(pitch).rotateY(yaw);
        return new Lights(
                rotation.transformDirection(DIFFUSE_LIGHT_0.x, -DIFFUSE_LIGHT_0.y, DIFFUSE_LIGHT_0.z, new Vector3f()),
                rotation.transformDirection(DIFFUSE_LIGHT_1.x, -DIFFUSE_LIGHT_1.y, DIFFUSE_LIGHT_1.z, new Vector3f())
        );
    }

    private static Vector3f galleryLight(Vector3f light) {
        Matrix4f pose = new Matrix4f()
                .rotationYXZ(1.0821041f, 3.2375858f, 0.0f)
                .rotateYXZ((float) -Math.PI / 8.0f, 2.3561945f, 0.0f);
        return pose.transformDirection(light, new Vector3f());
    }
}
