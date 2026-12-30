package net.conczin.immersive_furniture.client.renderer;

import net.conczin.immersive_furniture.entity.SittingEntity;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;

public class SittingEntityRenderer extends EntityRenderer<SittingEntity, EntityRenderState> {
    public SittingEntityRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public EntityRenderState createRenderState() {
        return new EntityRenderState();
    }

    @Override
    public boolean shouldRender(SittingEntity entity, Frustum camera, double camX, double camY, double camZ, float partialTicks) {
        return false;
    }
}
