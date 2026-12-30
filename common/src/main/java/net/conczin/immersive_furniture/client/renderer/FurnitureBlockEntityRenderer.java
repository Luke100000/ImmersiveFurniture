package net.conczin.immersive_furniture.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.conczin.immersive_furniture.Common;
import net.conczin.immersive_furniture.block.BaseFurnitureBlock;
import net.conczin.immersive_furniture.block.entity.FurnitureBlockEntity;
import net.conczin.immersive_furniture.client.model.CompositeBakedModel;
import net.conczin.immersive_furniture.client.model.DynamicAtlas;
import net.conczin.immersive_furniture.client.model.FurnitureModelBaker;
import net.conczin.immersive_furniture.data.FurnitureData;
import net.conczin.immersive_furniture.data.ModelUtils;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class FurnitureBlockEntityRenderer<T extends FurnitureBlockEntity> implements BlockEntityRenderer<T, FurnitureBlockEntityRenderer.FurnitureRenderState> {
    private final ItemModelResolver itemModelResolver;

    public FurnitureBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
        this.itemModelResolver = context.itemModelResolver();
    }

    public record DisplayItem(FurnitureData.Element element, ItemStackRenderState renderState) {
    }

    public static class FurnitureRenderState extends BlockEntityRenderState {
        public @Nullable FurnitureData data;
        public @Nullable BlockState blockState;
        public boolean baked;
        public final List<DisplayItem> displayItems = new ArrayList<>();
    }

    @Override
    public FurnitureRenderState createRenderState() {
        return new FurnitureRenderState();
    }

    @Override
    public void extractRenderState(T blockEntity, FurnitureRenderState state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(blockEntity, state, partialTicks, cameraPosition, breakProgress);
        state.data = blockEntity.getData();
        state.blockState = blockEntity.getBlockState();
        state.displayItems.clear();
        if (state.data == null) {
            state.baked = false;
            return;
        }
        state.baked = DynamicAtlas.BAKED.knownFurniture.containsKey(state.data.getHash());

        int activeState = state.blockState.getValue(BaseFurnitureBlock.ACTIVE) ? 1 : 0;
        Level level = blockEntity.getLevel();
        int slot = 0;
        for (FurnitureData.Element element : state.data.elements) {
            if (element.type == FurnitureData.ElementType.SPRITE && element.sprite.item && element.isMasked(activeState)) {
                if (slot >= blockEntity.getItems().size()) {
                    break;
                }
                ItemStack itemStack = blockEntity.getItem(slot);
                if (!itemStack.isEmpty()) {
                    ItemStackRenderState itemState = new ItemStackRenderState();
                    itemModelResolver.updateForTopItem(itemState, itemStack, ItemDisplayContext.FIXED, level, null, slot);
                    state.displayItems.add(new DisplayItem(element, itemState));
                }
                slot++;
            }
        }
    }

    @Override
    public void submit(FurnitureRenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState camera) {
        Common.entityRendersTotal++;
        if (state.data == null || state.blockState == null) return;

        // Draw item slots
        if (!state.displayItems.isEmpty()) {
            poseStack.pushPose();
            rotate(state.blockState, poseStack);
            for (DisplayItem item : state.displayItems) {
                submitDisplayItem(item.element(), item.renderState(), poseStack, submitNodeCollector, state.lightCoords, OverlayTexture.NO_OVERLAY);
            }
            poseStack.popPose();
        }

        // If the texture has been baked, it is rendered via the block renderer
        if (state.baked) {
            return;
        }

        // Otherwise render it via entity renderer
        Common.entityRenders++;
        poseStack.pushPose();
        rotate(state.blockState, poseStack);
        submitFurniture(state.data, poseStack, submitNodeCollector, state.lightCoords, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();
    }

    private static void rotate(BlockState blockState, PoseStack poseStack) {
        if (blockState.getBlock() instanceof BaseFurnitureBlock) {
            float yaw = -blockState.getValue(BaseFurnitureBlock.FACING).getOpposite().toYRot();
            poseStack.translate(0.5F, 0.5F, 0.5F);
            poseStack.mulPose(Axis.YP.rotationDegrees(yaw));
            poseStack.translate(-0.5F, -0.5F, -0.5F);
        }
    }

    public static void submitDisplayItem(FurnitureData.Element element, ItemStackRenderState itemState, PoseStack poseStack, SubmitNodeCollector collector, int packedLight, int packedOverlay) {
        Vector3f center = element.getCenter();
        Quaternionf quaternion = ModelUtils.getElementRotation(element.getRotation());

        poseStack.pushPose();
        poseStack.translate(center.x / 16.0, center.y / 16.0, center.z / 16.0);
        poseStack.mulPose(quaternion);
        poseStack.scale(element.sprite.size, element.sprite.size, element.sprite.size);

        AABB box = itemState.getModelBoundingBox();
        if (element.sprite.align) {
            poseStack.translate(0.0, -0.5 - box.minY, 0);
        } else {
            poseStack.translate(0.0, 0, box.minZ);
        }

        itemState.submit(poseStack, collector, packedLight, packedOverlay, 0);
        poseStack.popPose();
    }

    public static void submitExampleItems(ItemModelResolver itemModelResolver, Level level, int activeState, PoseStack poseStack, SubmitNodeCollector collector, int packedLight, int packedOverlay, FurnitureData data) {
        int slot = 0;
        for (FurnitureData.Element element : data.elements) {
            if (element.type == FurnitureData.ElementType.SPRITE && element.sprite.item && element.isMasked(activeState)) {
                ItemStack itemStack = slot % 4 == 0 ? Items.APPLE.getDefaultInstance()
                        : slot % 4 == 1 ? Items.FURNACE.getDefaultInstance()
                        : slot % 4 == 2 ? Items.DIAMOND_PICKAXE.getDefaultInstance()
                        : Items.OAK_FENCE.getDefaultInstance();
                ItemStackRenderState itemState = new ItemStackRenderState();
                itemModelResolver.updateForTopItem(itemState, itemStack, ItemDisplayContext.FIXED, level, null, slot);
                submitDisplayItem(element, itemState, poseStack, collector, packedLight, packedOverlay);
                slot++;
            }
        }
    }

    public static void submitFurniture(FurnitureData data, PoseStack poseStack, SubmitNodeCollector collector, int packedLight, int packedOverlay) {
        submitFurniture(data, poseStack, collector, packedLight, packedOverlay, FurnitureModelBaker.getModel(data, DynamicAtlas.ENTITY), DynamicAtlas.ENTITY);
    }

    public static void submitFurniture(FurnitureData data, PoseStack poseStack, SubmitNodeCollector collector, int packedLight, int packedOverlay, CompositeBakedModel bakedModel, DynamicAtlas atlas) {
        for (int i = 0; i < 2; i++) {
            boolean blocksAtlas = i == 1;
            Identifier location = blocksAtlas ? TextureAtlas.LOCATION_BLOCKS : atlas.getLocation();
            for (Map.Entry<ChunkSectionLayer, QuadCollection> entry : bakedModel.getModels().entrySet()) {
                RenderType renderType = switch (entry.getKey()) {
                    case CUTOUT -> RenderTypes.entityCutout(location);
                    case TRANSLUCENT -> RenderTypes.entityTranslucent(location);
                    case SOLID -> RenderTypes.entitySolid(location);
                };
                QuadCollection collection = entry.getValue();
                collector.submitCustomGeometry(poseStack, renderType, (pose, consumer) ->
                        renderQuadList(pose, consumer, collection.getAll(), packedLight, packedOverlay, blocksAtlas));
            }
        }
    }

    public static void renderFurnitureImmediate(PoseStack poseStack, MultiBufferSource buffer, int packedLight, int packedOverlay, CompositeBakedModel bakedModel, DynamicAtlas atlas) {
        for (int i = 0; i < 2; i++) {
            boolean blocksAtlas = i == 1;
            Identifier location = blocksAtlas ? TextureAtlas.LOCATION_BLOCKS : atlas.getLocation();
            for (Map.Entry<ChunkSectionLayer, QuadCollection> entry : bakedModel.getModels().entrySet()) {
                RenderType renderType = switch (entry.getKey()) {
                    case CUTOUT -> RenderTypes.entityCutout(location);
                    case TRANSLUCENT -> RenderTypes.entityTranslucent(location);
                    case SOLID -> RenderTypes.entitySolid(location);
                };
                VertexConsumer consumer = buffer.getBuffer(renderType);
                renderQuadList(poseStack.last(), consumer, entry.getValue().getAll(), packedLight, packedOverlay, blocksAtlas);
            }
        }
    }

    private static void renderQuadList(PoseStack.Pose pose, VertexConsumer consumer, List<BakedQuad> quads, int packedLight, int packedOverlay, boolean blocksAtlas) {
        for (BakedQuad quad : quads) {
            Identifier atlasLocation = quad.materialInfo().sprite().atlasLocation();
            boolean isDynamic = atlasLocation.getNamespace().equals(Common.MOD_ID);
            if (isDynamic == blocksAtlas) continue;
            putBulkData(consumer, pose, quad, packedLight, packedOverlay);
        }
    }

    static void putBulkData(VertexConsumer consumer, PoseStack.Pose pose, BakedQuad quad, int packedLight, int packedOverlay) {
        Vec3i quadNormal = quad.direction().getUnitVec3i();
        Matrix4f poseMatrix = pose.pose();
        Matrix3f normalMatrix = pose.normal();

        int qnx = quadNormal.getX();
        int qny = quadNormal.getY();
        int qnz = quadNormal.getZ();
        float normalX = normalMatrix.m00() * qnx + normalMatrix.m10() * qny + normalMatrix.m20() * qnz;
        float normalY = normalMatrix.m01() * qnx + normalMatrix.m11() * qny + normalMatrix.m21() * qnz;
        float normalZ = normalMatrix.m02() * qnx + normalMatrix.m12() * qny + normalMatrix.m22() * qnz;

        int emission = quad.materialInfo().lightEmission();
        int quadLight = (emission << 20) | (emission << 4);
        int light = blend(packedLight, quadLight);

        for (int i = 0; i < BakedQuad.VERTEX_COUNT; i++) {
            Vector3fc pos = quad.position(i);
            float tx = poseMatrix.m00() * pos.x() + poseMatrix.m10() * pos.y() + poseMatrix.m20() * pos.z() + poseMatrix.m30();
            float ty = poseMatrix.m01() * pos.x() + poseMatrix.m11() * pos.y() + poseMatrix.m21() * pos.z() + poseMatrix.m31();
            float tz = poseMatrix.m02() * pos.x() + poseMatrix.m12() * pos.y() + poseMatrix.m22() * pos.z() + poseMatrix.m32();
            long packedUv = quad.packedUV(i);
            float u = UVPair.unpackU(packedUv);
            float v = UVPair.unpackV(packedUv);
            consumer.addVertex(tx, ty, tz, 0xFFFFFFFF, u, v, packedOverlay, light, normalX, normalY, normalZ);
        }
    }

    private static int blend(int worldLight, int vertexLight) {
        return Math.max(worldLight & 0xFFFF, vertexLight & 0xFFFF) | (Math.max((worldLight >> 16) & 0xFFFF, (vertexLight >> 16) & 0xFFFF) << 16);
    }
}
