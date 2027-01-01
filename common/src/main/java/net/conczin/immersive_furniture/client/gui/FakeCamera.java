package net.conczin.immersive_furniture.client.gui;

import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

public class FakeCamera extends Camera {
    public void setupPreview(Level level, Entity entity, float yaw, float pitch) {
        setPosition(0.0, 1024.0, 0.0);
        // Not setRotation(), mods hook it and expect a camera with a level
        rotation().rotationYXZ(-yaw, pitch, 0.0f);
    }
}
