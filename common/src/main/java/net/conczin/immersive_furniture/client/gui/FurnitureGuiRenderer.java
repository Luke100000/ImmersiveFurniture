package net.conczin.immersive_furniture.client.gui;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.conczin.immersive_furniture.client.Utils;
import net.conczin.immersive_furniture.client.gui.PreviewLighting.Lights;
import net.conczin.immersive_furniture.client.model.ClientModelUtils;
import net.conczin.immersive_furniture.client.model.CompositeBakedModel;
import net.conczin.immersive_furniture.client.model.DynamicAtlas;
import net.conczin.immersive_furniture.client.model.FurnitureModelBaker;
import net.conczin.immersive_furniture.client.model.TransparencyManager;
import net.conczin.immersive_furniture.client.renderer.FurnitureBlockEntityRenderer;
import net.conczin.immersive_furniture.data.FurnitureData;
import net.conczin.immersive_furniture.data.ModelUtils;
import net.conczin.immersive_furniture.mixin.client.GameRendererAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryStack;

import java.nio.ByteBuffer;
import java.util.List;

public class FurnitureGuiRenderer extends PictureInPictureRenderer<FurnitureGuiRenderState> {
    private static CompositeBakedModel lastBakedModel = null;

    private static final float GRID_MARGIN = 0.25f;
    private static final float GRID_SPACING = 0.25f;
    private static final float GRID_SEGMENT = 1 / 16.0f;

    private @Nullable GpuBuffer lightingBuffer;
    private @Nullable Lights uploadedLights;

    public FurnitureGuiRenderer(MultiBufferSource.BufferSource bufferSource) {
        super(bufferSource);
    }

    // 26.1.2 only takes UBO slices for shader lights, and none of its fixed Lighting entries matches 1.20.1's
    private GpuBufferSlice lighting(FurnitureGuiRenderState state) {
        Lights lights = state.inEditor()
                ? PreviewLighting.editor(state.yaw(), state.pitch())
                : PreviewLighting.gallery(state.pitch());

        GpuDevice device = RenderSystem.getDevice();
        if (this.lightingBuffer == null) {
            this.lightingBuffer = device.createBuffer(
                    () -> "Immersive Furniture lighting UBO",
                    GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST,
                    Lighting.UBO_SIZE);
            this.uploadedLights = null;
        }

        if (!lights.equals(this.uploadedLights)) {
            try (MemoryStack stack = MemoryStack.stackPush()) {
                ByteBuffer data = Std140Builder.onStack(stack, Lighting.UBO_SIZE)
                        .putVec3(lights.light0())
                        .putVec3(lights.light1())
                        .get();
                device.createCommandEncoder().writeToBuffer(this.lightingBuffer.slice(), data);
            }
            this.uploadedLights = lights;
        }

        return this.lightingBuffer.slice();
    }

    @Override
    public void close() {
        super.close();
        if (this.lightingBuffer != null) {
            this.lightingBuffer.close();
            this.lightingBuffer = null;
        }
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
    public void prepare(FurnitureGuiRenderState state, GuiRenderState guiRenderState, int guiScale) {
        // GUI rendering binds a white UI lightmap, so sample the level lightmap to keep preview light levels working
        GameRendererAccessor gameRenderer = (GameRendererAccessor) Minecraft.getInstance().gameRenderer;
        boolean useUiLightmap = gameRenderer.immersiveFurniture$useUiLightmap();
        gameRenderer.immersiveFurniture$setUseUiLightmap(false);
        try {
            super.prepare(state, guiRenderState, guiScale);
        } finally {
            gameRenderer.immersiveFurniture$setUseUiLightmap(useUiLightmap);
        }
    }

    @Override
    protected void renderToTexture(FurnitureGuiRenderState state, PoseStack poseStack) {
        Minecraft minecraft = Minecraft.getInstance();
        GpuBufferSlice previousLights = RenderSystem.getShaderLights();
        RenderSystem.setShaderLights(lighting(state));

        FurnitureData data = state.data();
        TransparencyManager.heySodiumImInUse(data);
        if (state.inEditor()) {
            TransparencyManager.prepare(data);
        }

        Matrix4f basePose = poseStack.last().pose();
        float cx = basePose.m30();
        float cy = basePose.m31();
        float physicalScale = basePose.m00();
        float guiScale = physicalScale / Math.max(1e-5f, state.scale());
        Matrix4f perspective = state.inEditor()
                ? Utils.perspective(cx, cy, 0.0f, physicalScale * ArtisansWorkstationEditorScreen.CAMERA_DISTANCE)
                : null;

        poseStack.pushPose();
        Matrix4fStack modelView = perspective != null ? RenderSystem.getModelViewStack() : null;
        if (modelView != null) {
            modelView.pushMatrix();
            modelView.mul(perspective);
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

            if (perspective != null && !state.outlines().isEmpty()) {
                submitOutlines(poseStack.last().pose(), perspective, collector, state.outlines(), guiScale, physicalScale);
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
            RenderSystem.setShaderLights(previousLights);
        }
    }

    private static void submitOutlines(Matrix4f modelPose, Matrix4f perspective, SubmitNodeCollector collector, List<FurnitureGuiRenderState.Outline> outlines, float guiScale, float physicalScale) {
        Matrix4f pipProjection = perspective.mul(modelPose, new Matrix4f());
        Matrix4f invPerspective = new Matrix4f(perspective).invert();
        float zBias = Math.min(2.0f * guiScale, physicalScale * 0.02f);

        collector.submitCustomGeometry(new PoseStack(), RenderTypes.debugQuads(), (pose, consumer) -> {
            Matrix4f identity = pose.pose();
            for (FurnitureGuiRenderState.Outline outline : outlines) {
                FurnitureData.Element element = outline.element();
                if (!isInFront(pipProjection, ModelUtils.getCorners(element))) continue;

                float[] fs = ClientModelUtils.getShapeData(element);
                for (Direction facing : Direction.values()) {
                    Vector3f[] vertices = ClientModelUtils.getVertices(element, facing, fs, pipProjection);
                    float adjustedWidth = element.type == FurnitureData.ElementType.PLAYER_POSE && facing == Direction.NORTH
                            ? (1.5f + outline.width() * 0.5f)
                            : outline.width();
                    float halfW = adjustedWidth * guiScale * 0.5f;
                    for (int i = 0; i < 4; i++) {
                        Vector3f v0 = vertices[i];
                        Vector3f v1 = vertices[(i + 1) % 4];
                        float dx = v1.x - v0.x;
                        float dy = v1.y - v0.y;
                        float length = (float) Math.sqrt(dx * dx + dy * dy);
                        if (length < 1e-5f) continue;

                        float nx = dy / length * halfW;
                        float ny = -dx / length * halfW;
                        Vector3f p0 = invPerspective.transformProject(new Vector3f(v1.x - nx, v1.y - ny, v1.z + zBias));
                        Vector3f p1 = invPerspective.transformProject(new Vector3f(v1.x + nx, v1.y + ny, v1.z + zBias));
                        Vector3f p2 = invPerspective.transformProject(new Vector3f(v0.x + nx, v0.y + ny, v0.z + zBias));
                        Vector3f p3 = invPerspective.transformProject(new Vector3f(v0.x - nx, v0.y - ny, v0.z + zBias));
                        consumer.addVertex(identity, p0.x, p0.y, p0.z).setColor(0.0f, 0.0f, 0.0f, 1.0f);
                        consumer.addVertex(identity, p1.x, p1.y, p1.z).setColor(0.0f, 0.0f, 0.0f, 1.0f);
                        consumer.addVertex(identity, p2.x, p2.y, p2.z).setColor(0.0f, 0.0f, 0.0f, 1.0f);
                        consumer.addVertex(identity, p3.x, p3.y, p3.z).setColor(0.0f, 0.0f, 0.0f, 1.0f);
                    }
                }
            }
        });
    }

    private static boolean isInFront(Matrix4f pipProjection, Vector3f... positions) {
        for (Vector3f position : positions) {
            Vector4f projected = pipProjection.transform(new Vector4f(new Vector3f(position).div(16.0f), 1.0f));
            if (projected.w < 0.1f) return false;
        }
        return true;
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
