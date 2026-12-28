package net.conczin.immersive_furniture.client.model;

import org.joml.Quaternionf;

/**
 * Lets a vanilla BlockElementRotation, which only knows a single axis, carry any rotation.
 */
public interface MultiAxisRotation {
    void immersiveFurniture$setRotation(Quaternionf rotation);

    Quaternionf immersiveFurniture$getRotation();
}
