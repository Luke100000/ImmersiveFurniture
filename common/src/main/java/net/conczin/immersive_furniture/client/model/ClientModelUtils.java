package net.conczin.immersive_furniture.client.model;

import net.conczin.immersive_furniture.data.ElementRotation;
import net.conczin.immersive_furniture.data.FurnitureData;
import net.conczin.immersive_furniture.data.ModelUtils;
import net.minecraft.client.renderer.FaceInfo;
import net.minecraft.client.resources.model.cuboid.CuboidRotation;
import net.minecraft.core.Direction;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public class ClientModelUtils {
    public static float[] getShapeData(FurnitureData.Element element) {
        float[] fs = new float[Direction.values().length];
        fs[FaceInfo.Extent.MIN_X.ordinal()] = element.from.x() / 16.0f;
        fs[FaceInfo.Extent.MIN_Y.ordinal()] = element.from.y() / 16.0f;
        fs[FaceInfo.Extent.MIN_Z.ordinal()] = element.from.z() / 16.0f;
        fs[FaceInfo.Extent.MAX_X.ordinal()] = element.to.x() / 16.0f;
        fs[FaceInfo.Extent.MAX_Y.ordinal()] = element.to.y() / 16.0f;
        fs[FaceInfo.Extent.MAX_Z.ordinal()] = element.to.z() / 16.0f;
        return fs;
    }

    public static Vector3f getVertex(Direction facing, int vertex, float[] fs, ElementRotation rotation, Matrix4f transform) {
        FaceInfo.VertexInfo vertexInfo = FaceInfo.fromFacing(facing).getVertexInfo(vertex);
        Vector3f vec = new Vector3f(
                fs[vertexInfo.xFace().ordinal()],
                fs[vertexInfo.yFace().ordinal()],
                fs[vertexInfo.zFace().ordinal()]
        );

        if (rotation != null) {
            Quaternionf quaternionf = ModelUtils.getElementRotation(rotation);
            vec.sub(rotation.origin());
            quaternionf.transform(vec);
            vec.add(rotation.origin());
        }

        if (transform != null) {
            transform.transformProject(vec);
        }

        return vec;
    }

    public static Vector3f[] getVertices(FurnitureData.Element element, Direction facing, float[] fs, Matrix4f transform) {
        return new Vector3f[]{
                ClientModelUtils.getVertex(facing, 0, fs, element.getRotation(), transform),
                ClientModelUtils.getVertex(facing, 1, fs, element.getRotation(), transform),
                ClientModelUtils.getVertex(facing, 2, fs, element.getRotation(), transform),
                ClientModelUtils.getVertex(facing, 3, fs, element.getRotation(), transform)
        };
    }

    public static CuboidRotation toCuboidRotation(ElementRotation rotation) {
        if (rotation == null) return null;
        Vector3f angles = rotation.angles();
        CuboidRotation.RotationValue value;
        if (ModelUtils.isMultiAxis(angles)) {
            value = new CuboidRotation.EulerXYZRotation(angles.x, angles.y, angles.z);
        } else {
            ModelUtils.AxisAngle singleAxis = ModelUtils.toSingleAxis(angles, Direction.Axis.Y);
            value = new CuboidRotation.SingleAxisRotation(singleAxis.axis(), singleAxis.angle());
        }
        return new CuboidRotation(rotation.origin(), value, rotation.rescale());
    }
}
