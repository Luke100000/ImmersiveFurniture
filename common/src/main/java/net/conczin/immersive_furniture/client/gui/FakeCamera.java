package net.conczin.immersive_furniture.client.gui;

import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

public class FakeCamera extends Camera {
    public void setupPreview(Level level, Entity entity, float yaw, float pitch) {
        setPosition(0.0, 1024.0, 0.0);
        setRotation((float) (yaw * 180.0 / Math.PI + 180), (float) (-pitch * 180.0 / Math.PI));
    }
}
