package net.conczin.immersive_furniture.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.conczin.immersive_furniture.block.BaseFurnitureBlock;
import net.conczin.immersive_furniture.block.FurnitureProxyBlock;
import net.conczin.immersive_furniture.data.FurnitureData;
import net.conczin.immersive_furniture.item.FurnitureItem;
import net.conczin.immersive_furniture.utils.SubBlockGrid;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.BlockOutlineRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Matrix4f;

public final class FurnitureOutlineRenderer {
    public static boolean render(PoseStack poseStack, SubmitNodeCollector submitNodeCollector, LevelRenderState levelRenderState) {
        Minecraft minecraft = Minecraft.getInstance();
        BlockOutlineRenderState state = levelRenderState.blockOutlineRenderState;
        if (minecraft.player == null || minecraft.level == null || state == null) return false;

        // The geometry is only drawn later, so whether it replaces the vanilla outline has to be decided now
        if (getPlacementShape(minecraft.player) == null && !isFurniture(minecraft.level.getBlockState(state.pos()))) {
            return false;
        }

        Vec3 camera = levelRenderState.cameraRenderState.pos;
        if (state.highContrast()) {
            submit(poseStack, submitNodeCollector, RenderTypes.secondaryBlockOutline(), state.pos(), camera, 7.0F);
        }
        float lineWidth = minecraft.gameRenderer.gameRenderState().windowRenderState.appropriateLineWidth;
        // Only these blend the outline colour, same choice as vanilla
        RenderType lines = minecraft.gameRenderer.useImprovedTransparency()
                ? RenderTypes.linesTranslucentNoDepthWrite()
                : RenderTypes.linesTranslucent();
        submit(poseStack, submitNodeCollector, lines, state.pos(), camera, lineWidth);
        return true;
    }

    private static void submit(PoseStack poseStack, SubmitNodeCollector submitNodeCollector, RenderType renderType,
                               BlockPos pos, Vec3 camera, float lineWidth) {
        submitNodeCollector.submitCustomGeometry(poseStack, renderType, (pose, consumer) -> {
            PoseStack localPose = new PoseStack();
            localPose.last().set(pose);
            render(localPose, consumer, pos, camera, lineWidth);
        });
    }

    private static void render(PoseStack poseStack, VertexConsumer consumer, BlockPos pos, Vec3 camera, float lineWidth) {
        Minecraft minecraft = Minecraft.getInstance();

        // Placement preview
        if (minecraft.hitResult instanceof BlockHitResult blockHitResult
            && renderPlacementPreview(poseStack, consumer, minecraft.player, blockHitResult, camera.x, camera.y, camera.z, lineWidth)) {
            return;
        }

        // Regular outline for placed furniture
        renderPlacedOutline(poseStack, consumer, minecraft.level, minecraft.player, pos, minecraft.level.getBlockState(pos),
                camera.x, camera.y, camera.z, lineWidth);
    }

    /** The shape of the furniture held for placement, null if there is none or it is still being computed */
    private static VoxelShape getPlacementShape(Player player) {
        ItemStack stack = player.getMainHandItem();
        if (stack.isEmpty() || !(stack.getItem() instanceof FurnitureItem)) {
            return null;
        }

        FurnitureData data = FurnitureItem.getData(stack);
        if (data == null) {
            return null;
        }

        return data.getShapeLazy(player.getDirection().getOpposite());
    }

    private static boolean renderPlacementPreview(PoseStack poseStack, VertexConsumer consumer, Entity entity, BlockHitResult blockHitResult,
                                                  double camX, double camY, double camZ, float lineWidth) {
        if (!(entity instanceof Player player)) {
            return false;
        }

        VoxelShape shape = getPlacementShape(player);
        if (shape == null) {
            return false;
        }

        BlockPos clickedPos = new BlockPlaceContext(
                new UseOnContext(player, InteractionHand.MAIN_HAND, blockHitResult)).getClickedPos();

        double renderX = (double) clickedPos.getX() - camX;
        double renderY = (double) clickedPos.getY() - camY;
        double renderZ = (double) clickedPos.getZ() - camZ;

        if (Minecraft.getInstance().hasShiftDown()) {
            Vec3 hitLocation = blockHitResult.getLocation();
            Direction.Axis fixedAxis = blockHitResult.getDirection().getAxis();
            double offsetX = fixedAxis == Direction.Axis.X ? 0.0D : getRenderOffset(hitLocation.x - clickedPos.getX());
            double offsetY = fixedAxis == Direction.Axis.Y ? 0.0D : getRenderOffset(hitLocation.y - clickedPos.getY());
            double offsetZ = fixedAxis == Direction.Axis.Z ? 0.0D : getRenderOffset(hitLocation.z - clickedPos.getZ());

            renderX = clickedPos.getX() + offsetX - camX;
            renderY = clickedPos.getY() + offsetY - camY;
            renderZ = clickedPos.getZ() + offsetZ - camZ;

            CachedShapeRenderer.renderShape(poseStack, consumer, shape, renderX, renderY, renderZ, 0.0F, 1.0F, 0.0F, 0.4F, lineWidth);
            renderSubBlockGrid(poseStack, consumer, clickedPos, blockHitResult.getDirection().getOpposite(), camX, camY, camZ, lineWidth);
        } else {
            CachedShapeRenderer.renderShape(poseStack, consumer, shape, renderX, renderY, renderZ, 0.0F, 0.0F, 0.0F, 0.4F, lineWidth);
        }

        return true;
    }

    private static double getRenderOffset(double coordinate) {
        return Math.max(-0.5D, Math.min(0.5D, SubBlockGrid.snapCoordinateToGrid(coordinate) - 0.5D));
    }

    private static boolean renderPlacedOutline(PoseStack poseStack, VertexConsumer consumer, ClientLevel level,
                                               Entity entity, BlockPos pos, BlockState state,
                                               double camX, double camY, double camZ, float lineWidth) {
        if (!isFurniture(state)) {
            return false;
        }

        VoxelShape shape = state.getShape(level, pos, CollisionContext.of(entity));
        CachedShapeRenderer.renderShape(
                poseStack,
                consumer,
                shape,
                (double) pos.getX() - camX,
                (double) pos.getY() - camY,
                (double) pos.getZ() - camZ,
                0.0F,
                0.0F,
                0.0F,
                0.4F,
                lineWidth
        );
        return true;
    }

    private static boolean isFurniture(BlockState state) {
        // In theory, it works on all blocks, but let's not touch other blocks
        return state.getBlock() instanceof BaseFurnitureBlock || state.getBlock() instanceof FurnitureProxyBlock;
    }

    private static void renderSubBlockGrid(PoseStack poseStack, VertexConsumer consumer,
                                           BlockPos blockPos, Direction face,
                                           double camX, double camY, double camZ, float lineWidth) {
        PoseStack.Pose pose = poseStack.last();
        Matrix4f poseMatrix = pose.pose();

        float red = 0.0F;
        float green = 1.0F;
        float blue = 0.0F;
        float alpha = 0.4F;
        float normalX = (float) face.getStepX();
        float normalY = (float) face.getStepY();
        float normalZ = (float) face.getStepZ();

        GridPlane plane = GridPlane.from(blockPos, face);
        for (int i = 0; i <= SubBlockGrid.GRID_RESOLUTION; i++) {
            double offset = i * SubBlockGrid.GRID_CELL_SIZE;
            double[] lineA = plane.lineAlongFirstAxis(offset);
            emitGridLine(consumer, pose, poseMatrix, camX, camY, camZ,
                    lineA[0], lineA[1], lineA[2], lineA[3], lineA[4], lineA[5],
                    red, green, blue, alpha, normalX, normalY, normalZ, lineWidth);

            double[] lineB = plane.lineAlongSecondAxis(offset);
            emitGridLine(consumer, pose, poseMatrix, camX, camY, camZ,
                    lineB[0], lineB[1], lineB[2], lineB[3], lineB[4], lineB[5],
                    red, green, blue, alpha, normalX, normalY, normalZ, lineWidth);
        }
    }

    private static void emitGridLine(VertexConsumer consumer, PoseStack.Pose pose, Matrix4f poseMatrix,
                                     double camX, double camY, double camZ,
                                     double startX, double startY, double startZ,
                                     double endX, double endY, double endZ,
                                     float red, float green, float blue, float alpha,
                                     float normalX, float normalY, float normalZ, float lineWidth) {
        consumer.addVertex(poseMatrix, (float) (startX - camX), (float) (startY - camY), (float) (startZ - camZ))
                .setColor(red, green, blue, alpha)
                .setNormal(pose, normalX, normalY, normalZ)
                .setLineWidth(lineWidth);
        consumer.addVertex(poseMatrix, (float) (endX - camX), (float) (endY - camY), (float) (endZ - camZ))
                .setColor(red, green, blue, alpha)
                .setNormal(pose, normalX, normalY, normalZ)
                .setLineWidth(lineWidth);
    }

    private record GridPlane(
            double fixed,
            Direction.Axis fixedAxis,
            Direction.Axis firstAxis,
            Direction.Axis secondAxis,
            double firstMin,
            double firstMax,
            double secondMin,
            double secondMax) {
        private static final double EPSILON = 0.002;

        static GridPlane from(BlockPos blockPos, Direction face) {
            Direction.Axis fixedAxis = face.getAxis();
            Direction.Axis firstAxis = getFirstGridAxis(fixedAxis);
            Direction.Axis secondAxis = getSecondGridAxis(fixedAxis);
            double fixed = fixedCoordinate(blockPos, face);

            return new GridPlane(
                    fixed,
                    fixedAxis,
                    firstAxis,
                    secondAxis,
                    coordinate(blockPos, firstAxis),
                    coordinate(blockPos, firstAxis) + 1.0D,
                    coordinate(blockPos, secondAxis),
                    coordinate(blockPos, secondAxis) + 1.0D);
        }

        double[] lineAlongFirstAxis(double secondOffset) {
            double second = secondMin + secondOffset;
            return newLine(firstMin, second, firstMax, second);
        }

        double[] lineAlongSecondAxis(double firstOffset) {
            double first = firstMin + firstOffset;
            return newLine(first, secondMin, first, secondMax);
        }

        private double[] newLine(double startFirst, double startSecond, double endFirst, double endSecond) {
            double[] start = newPoint(startFirst, startSecond);
            double[] end = newPoint(endFirst, endSecond);
            return new double[]{start[0], start[1], start[2], end[0], end[1], end[2]};
        }

        private double[] newPoint(double first, double second) {
            double[] point = new double[3];
            point[index(fixedAxis)] = fixed;
            point[index(firstAxis)] = first;
            point[index(secondAxis)] = second;
            return point;
        }

        private static double fixedCoordinate(BlockPos blockPos, Direction face) {
            double coordinate = coordinate(blockPos, face.getAxis());
            return face.getAxisDirection() == Direction.AxisDirection.POSITIVE
                    ? coordinate + 1.0D + EPSILON
                    : coordinate - EPSILON;
        }

        private static Direction.Axis getFirstGridAxis(Direction.Axis fixedAxis) {
            return fixedAxis == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
        }

        private static Direction.Axis getSecondGridAxis(Direction.Axis fixedAxis) {
            return fixedAxis == Direction.Axis.Y ? Direction.Axis.Z : Direction.Axis.Y;
        }

        private static double coordinate(BlockPos blockPos, Direction.Axis axis) {
            return switch (axis) {
                case X -> blockPos.getX();
                case Y -> blockPos.getY();
                case Z -> blockPos.getZ();
            };
        }

        private static int index(Direction.Axis axis) {
            return switch (axis) {
                case X -> 0;
                case Y -> 1;
                case Z -> 2;
            };
        }
    }
}
