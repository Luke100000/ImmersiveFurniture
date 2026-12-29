package net.conczin.immersive_furniture.client.gui;

import net.conczin.immersive_furniture.data.FurnitureData;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import org.joml.Matrix3x2f;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

public record FurnitureGuiRenderState(
        FurnitureData data,
        int activeState,
        boolean nightMode,
        boolean inEditor,
        boolean showFloorGrid,
        boolean showCheckerPlane,
        boolean backwardsCheckerPlane,
        float yaw,
        float pitch,
        Vector3f pivotOffset,
        int x0,
        int y0,
        int x1,
        int y1,
        float scale,
        @Nullable ScreenRectangle scissorArea,
        @Nullable ScreenRectangle bounds
) implements PictureInPictureRenderState {
    public FurnitureGuiRenderState(
            FurnitureData data,
            int activeState,
            boolean nightMode,
            boolean inEditor,
            boolean showFloorGrid,
            boolean showCheckerPlane,
            boolean backwardsCheckerPlane,
            float yaw,
            float pitch,
            Vector3f pivotOffset,
            int x0,
            int y0,
            int x1,
            int y1,
            float scale,
            @Nullable ScreenRectangle scissorArea
    ) {
        this(
                data, activeState, nightMode, inEditor,
                showFloorGrid, showCheckerPlane, backwardsCheckerPlane,
                yaw, pitch, pivotOffset,
                x0, y0, x1, y1, scale, scissorArea,
                PictureInPictureRenderState.getBounds(x0, y0, x1, y1, scissorArea)
        );
    }

    @Override
    public Matrix3x2f pose() {
        return IDENTITY_POSE;
    }
}
