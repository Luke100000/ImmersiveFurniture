package net.conczin.immersive_furniture.client.gui;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.conczin.immersive_furniture.client.model.CompositeBakedModel;
import net.conczin.immersive_furniture.client.model.DynamicAtlas;
import net.conczin.immersive_furniture.client.model.FurnitureModelBaker;
import net.conczin.immersive_furniture.client.model.TransparencyManager;
import net.conczin.immersive_furniture.client.renderer.FurnitureBlockEntityRenderer;
import net.conczin.immersive_furniture.data.FurnitureData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

public class FurnitureGuiRenderer extends PictureInPictureRenderer<FurnitureGuiRenderState> {
    private static CompositeBakedModel lastBakedModel = null;

    private static final float GRID_MARGIN = 0.25f;
    private static final float GRID_SPACING = 0.25f;
    private static final float GRID_SEGMENT = 1 / 16.0f;

    public FurnitureGuiRenderer(MultiBufferSource.BufferSource bufferSource) {
        super(bufferSource);
    }

    @Override
    public Class<FurnitureGuiRenderState> getRenderStateClass() {
        return FurnitureGuiRenderState.class;
    }

    @Override
    protected float getTranslateY(int height, int guiScale) {
        return height / 2.0F;
    }

    @Override
    protected String getTextureLabel() {
        return "immersive_furniture";
    }

    @Override
    protected void renderToTexture(FurnitureGuiRenderState state, PoseStack poseStack) {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.gameRenderer.getLighting().setupFor(Lighting.Entry.ENTITY_IN_UI);

        FurnitureData data = state.data();
        TransparencyManager.heySodiumImInUse(data);
        if (state.inEditor()) {
            TransparencyManager.prepare(data);
        }

        poseStack.pushPose();
        poseStack.mulPose(new Quaternionf().rotateX(state.pitch()).rotateY(state.yaw()));
        poseStack.scale(1.0f, -1.0f, 1.0f);
        poseStack.translate(-state.pivotOffset().x, -state.pivotOffset().y, -state.pivotOffset().z);

        FeatureRenderDispatcher featureRenderDispatcher = minecraft.gameRenderer.getFeatureRenderDispatcher();
        SubmitNodeCollector collector = featureRenderDispatcher.getSubmitNodeStorage();

        CompositeBakedModel bakedModel = FurnitureModelBaker.getAsyncModel(data, DynamicAtlas.SCRATCH, state.activeState());
        if (state.inEditor()) {
            if (bakedModel == null) {
                bakedModel = lastBakedModel;
            } else {
                lastBakedModel = bakedModel;
            }
        }

        int light = state.nightMode() ? data.lightLevel : 15;
        int packedLight = (light << 20) | (light << 4);

        if (bakedModel != null) {
            FurnitureBlockEntityRenderer.submitFurniture(
                    data, poseStack, collector, packedLight, OverlayTexture.NO_OVERLAY, bakedModel, DynamicAtlas.SCRATCH
            );
            FurnitureBlockEntityRenderer.submitExampleItems(
                    minecraft.getItemModelResolver(), minecraft.level, state.activeState(), poseStack, collector, packedLight, OverlayTexture.NO_OVERLAY, data
            );
        }

        if (state.showFloorGrid()) {
            renderFloorGrid(poseStack, collector, data.meshBoundingBox(), state.scale());
        }

        if (state.showCheckerPlane()) {
            submitCheckerPlane(poseStack, collector, data.size.x, data.size.z);
            if (state.backwardsCheckerPlane()) {
                poseStack.pushPose();
                poseStack.mulPose(new Quaternionf().rotateX((float) Math.PI / 2));
                poseStack.translate(0, data.size.z, 0);
                poseStack.scale(1, 1, -1);
                submitCheckerPlane(poseStack, collector, data.size.x, data.size.y);
                poseStack.popPose();
            }
        }

        // Particles
        long time = System.currentTimeMillis() / 50;
        float partialTicks = (System.currentTimeMillis() % 50) / 50.0f;
        if (time != data.lastTick) {
            data.lastTick = time;
            ClientLevel level = minecraft.level;
            LocalPlayer player = minecraft.player;
            if (level != null && player != null) {
                if (level.getRandom().nextFloat() < 0.2f) {
                    data.tick(level, player.getOnPos(), state.activeState(), null, level.getRandom(), ArtisansWorkstationScreen.getParticleEngine(data)::addParticle, true, state.inEditor());
                }
                ArtisansWorkstationScreen.getParticleEngine(data).tick();
            }
        }
        ArtisansWorkstationScreen.getParticleEngine(data).submitParticles(collector, state.yaw(), state.pitch(), partialTicks);

        featureRenderDispatcher.renderAllFeatures();
        poseStack.popPose();
    }

    private static void submitCheckerPlane(PoseStack poseStack, SubmitNodeCollector collector, float w, float h) {
        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(ArtisansWorkstationEditorScreen.TEXTURE_CHECKERPLANE), (pose, consumer) -> {
            Matrix4f matrix = pose.pose();
            int light = 0x00F000F0;
            int overlay = OverlayTexture.NO_OVERLAY;
            int color = 0x80FFFFFF;
            consumer.addVertex(matrix, 0.0f, 0.001f, 0.0f).setColor(color).setUv(0.0f, 0.0f).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
            consumer.addVertex(matrix, 0.0f, 0.001f, h).setColor(color).setUv(0.0f, h / 8.0f).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
            consumer.addVertex(matrix, w, 0.001f, h).setColor(color).setUv(w / 8.0f, h / 8.0f).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
            consumer.addVertex(matrix, w, 0.001f, 0.0f).setColor(color).setUv(w / 8.0f, 0.0f).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
            consumer.addVertex(matrix, w, 0.001f, 0.0f).setColor(color).setUv(w / 8.0f, 0.0f).setOverlay(overlay).setLight(light).setNormal(pose, 0, -1, 0);
            consumer.addVertex(matrix, w, 0.001f, h).setColor(color).setUv(w / 8.0f, h / 8.0f).setOverlay(overlay).setLight(light).setNormal(pose, 0, -1, 0);
            consumer.addVertex(matrix, 0.0f, 0.001f, h).setColor(color).setUv(0.0f, h / 8.0f).setOverlay(overlay).setLight(light).setNormal(pose, 0, -1, 0);
            consumer.addVertex(matrix, 0.0f, 0.001f, 0.0f).setColor(color).setUv(0.0f, 0.0f).setOverlay(overlay).setLight(light).setNormal(pose, 0, -1, 0);
        });
    }

    private static void renderFloorGrid(PoseStack poseStack, SubmitNodeCollector collector, AABB bounds, float scale) {
        float minX = (float) bounds.minX / 16.0f, maxX = (float) bounds.maxX / 16.0f;
        float minZ = (float) bounds.minZ / 16.0f, maxZ = (float) bounds.maxZ / 16.0f;
        float y = (float) bounds.minY / 16.0f - 0.002f;
        float halfWidth = 0.5f / Math.max(1.0f, scale);

        collector.submitCustomGeometry(poseStack, RenderTypes.lines(), (pose, consumer) -> {
            Matrix4f matrix = pose.pose();
            for (int axis = 0; axis < 2; axis++) {
                float lineMin = axis == 0 ? minX : minZ, lineMax = axis == 0 ? maxX : maxZ;
                float runMin = axis == 0 ? minZ : minX, runMax = axis == 0 ? maxZ : maxX;
                float first = (float) Math.ceil((lineMin - GRID_MARGIN) / GRID_SPACING) * GRID_SPACING;
                for (float line = first; line <= lineMax + GRID_MARGIN; line += GRID_SPACING) {
                    boolean blockLine = Math.abs(line - Math.round(line)) < 0.001f;
                    float alpha = blockLine ? 0.25f : 0.08f;
                    for (float run = runMin - GRID_MARGIN; run < runMax + GRID_MARGIN; run += GRID_SEGMENT) {
                        float next = Math.min(run + GRID_SEGMENT, runMax + GRID_MARGIN);
                        float a0 = alpha * getGridFade(line, lineMin, lineMax, run, runMin, runMax);
                        float a1 = alpha * getGridFade(line, lineMin, lineMax, next, runMin, runMax);
                        if (axis == 0) {
                            gridLine(consumer, pose, matrix, line, y, run, line, y, next, a0, a1);
                        } else {
                            gridLine(consumer, pose, matrix, run, y, line, next, y, line, a0, a1);
                        }
                    }
                }
            }
        });
    }

    private static float getGridFade(float line, float lineMin, float lineMax, float run, float runMin, float runMax) {
        float dx = Math.max(0, Math.max(lineMin - line, line - lineMax));
        float dz = Math.max(0, Math.max(runMin - run, run - runMax));
        return Math.max(0, 1 - (float) Math.sqrt(dx * dx + dz * dz) / GRID_MARGIN);
    }

    private static void gridLine(VertexConsumer consumer, PoseStack.Pose pose, Matrix4f matrix, float x0, float y0, float z0, float x1, float y1, float z1, float a0, float a1) {
        float nx = x1 - x0;
        float nz = z1 - z0;
        float len = (float) Math.sqrt(nx * nx + nz * nz);
        if (len > 0) {
            nx /= len;
            nz /= len;
        }
        consumer.addVertex(matrix, x0, y0, z0).setColor(1.0f, 1.0f, 1.0f, a0).setNormal(pose, nx, 0, nz).setLineWidth(1.0f);
        consumer.addVertex(matrix, x1, y1, z1).setColor(1.0f, 1.0f, 1.0f, a1).setNormal(pose, nx, 0, nz).setLineWidth(1.0f);
    }
}
