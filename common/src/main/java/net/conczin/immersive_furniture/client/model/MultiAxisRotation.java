package net.conczin.immersive_furniture.client.model;

import org.joml.Quaternionf;

/**
 * Vanilla's BlockElementRotation only has one axis, this one carries a full rotation.
 */
public interface MultiAxisRotation {
    void immersiveFurniture$setRotation(Quaternionf rotation);

    Quaternionf immersiveFurniture$getRotation();
}
