package net.conczin.immersive_furniture.client.gui;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.conczin.immersive_furniture.client.Utils;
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
import org.joml.Matrix4fStack;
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

        Matrix4f basePose = poseStack.last().pose();
        float cx = basePose.m30();
        float cy = basePose.m31();
        float physicalScale = basePose.m00();

        poseStack.pushPose();
        Matrix4fStack modelView = state.inEditor() ? RenderSystem.getModelViewStack() : null;
        if (modelView != null) {
            modelView.pushMatrix();
            modelView.mul(Utils.perspective(cx, cy, 0.0f, physicalScale * ArtisansWorkstationEditorScreen.CAMERA_DISTANCE));
        }

        try {
            // Cancel PictureInPictureRenderer.prepare()'s Z-flip so depth and face winding match 1.21.1
            poseStack.scale(1.0f, 1.0f, -1.0f);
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
            this.bufferSource.endBatch();
        } finally {
            if (modelView != null) {
                modelView.popMatrix();
            }
            poseStack.popPose();
        }
    }

    private static void submitCheckerPlane(PoseStack poseStack, SubmitNodeCollector collector, float w, float h) {
        collector.submitCustomGeometry(poseStack, RenderTypes.text(ArtisansWorkstationEditorScreen.TEXTURE_CHECKERPLANE), (pose, consumer) -> {
            Matrix4f matrix = pose.pose();
            int light = 0x00F000F0;
            int color = 0x80FFFFFF;
            consumer.addVertex(matrix, 0.0f, 0.001f, 0.0f).setColor(color).setUv(0.0f, 0.0f).setLight(light);
            consumer.addVertex(matrix, 0.0f, 0.001f, h).setColor(color).setUv(0.0f, h / 8.0f).setLight(light);
            consumer.addVertex(matrix, w, 0.001f, h).setColor(color).setUv(w / 8.0f, h / 8.0f).setLight(light);
            consumer.addVertex(matrix, w, 0.001f, 0.0f).setColor(color).setUv(w / 8.0f, 0.0f).setLight(light);
            consumer.addVertex(matrix, w, 0.001f, 0.0f).setColor(color).setUv(w / 8.0f, 0.0f).setLight(light);
            consumer.addVertex(matrix, w, 0.001f, h).setColor(color).setUv(w / 8.0f, h / 8.0f).setLight(light);
            consumer.addVertex(matrix, 0.0f, 0.001f, h).setColor(color).setUv(0.0f, h / 8.0f).setLight(light);
            consumer.addVertex(matrix, 0.0f, 0.001f, 0.0f).setColor(color).setUv(0.0f, 0.0f).setLight(light);
        });
    }

    private static void renderFloorGrid(PoseStack poseStack, SubmitNodeCollector collector, AABB bounds, float scale) {
        float minX = (float) bounds.minX / 16.0f, maxX = (float) bounds.maxX / 16.0f;
        float minZ = (float) bounds.minZ / 16.0f, maxZ = (float) bounds.maxZ / 16.0f;
        float y = (float) bounds.minY / 16.0f - 0.002f;
        float halfWidth = 0.5f / Math.max(1.0f, scale);

        collector.submitCustomGeometry(poseStack, RenderTypes.debugQuads(), (pose, consumer) -> {
            Matrix4f matrix = pose.pose();
            // Lines along the z-axis, then along the x-axis
            for (int axis = 0; axis < 2; axis++) {
                float lineMin = axis == 0 ? minX : minZ, lineMax = axis == 0 ? maxX : maxZ;
                float runMin = axis == 0 ? minZ : minX, runMax = axis == 0 ? maxZ : maxX;
                float first = (float) Math.ceil((lineMin - GRID_MARGIN) / GRID_SPACING) * GRID_SPACING;
                for (float line = first; line <= lineMax + GRID_MARGIN; line += GRID_SPACING) {
                    boolean blockLine = Math.abs(line - Math.round(line)) < 0.001f;
                    float alpha = blockLine ? 0.2f : 0.05f;
                    for (float run = runMin - GRID_MARGIN; run < runMax + GRID_MARGIN; run += GRID_SEGMENT) {
                        float next = Math.min(run + GRID_SEGMENT, runMax + GRID_MARGIN);
                        float a0 = alpha * getGridFade(line, lineMin, lineMax, run, runMin, runMax);
                        float a1 = alpha * getGridFade(line, lineMin, lineMax, next, runMin, runMax);
                        if (axis == 0) {
                            gridQuad(consumer, matrix, line - halfWidth, line + halfWidth, run, next, y, a0, a1, false);
                        } else {
                            gridQuad(consumer, matrix, run, next, line - halfWidth, line + halfWidth, y, a0, a1, true);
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

    private static void gridQuad(VertexConsumer consumer, Matrix4f matrix, float x0, float x1, float z0, float z1, float y, float a0, float a1, boolean runAlongX) {
        float[][] corners = {{x0, z0}, {x0, z1}, {x1, z1}, {x1, z0}};
        float[] alphas = runAlongX ? new float[]{a0, a0, a1, a1} : new float[]{a0, a1, a1, a0};
        for (int i = 0; i < 4; i++) {
            consumer.addVertex(matrix, corners[i][0], y, corners[i][1]).setColor(1.0f, 1.0f, 1.0f, alphas[i]);
        }
    }
}
