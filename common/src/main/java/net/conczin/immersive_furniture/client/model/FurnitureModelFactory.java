package net.conczin.immersive_furniture.client.model;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.math.Quadrant;
import net.conczin.immersive_furniture.Common;
import net.conczin.immersive_furniture.client.gui.ArtisansWorkstationEditorScreen;
import net.conczin.immersive_furniture.data.FurnitureData;
import net.conczin.immersive_furniture.data.TransparencyType;
import net.conczin.immersive_furniture.mixin.client.SpriteContentsAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.cuboid.CuboidFace;
import net.minecraft.client.resources.model.cuboid.CuboidModelElement;
import net.minecraft.client.resources.model.cuboid.CuboidRotation;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import net.minecraft.data.AtlasIds;
import net.minecraft.util.ARGB;
import org.joml.Vector3f;
import org.joml.Vector3i;

import java.util.*;

public class FurnitureModelFactory {
    private final boolean inEditor;
    private final DynamicAtlas atlas;

    private final FurnitureData data;
    private final Set<Integer> solidStates;
    private final Map<Integer, Map<FurnitureData.Element, Map<Direction, CuboidFace>>> faces = new HashMap<>();
    private final List<FurnitureData.Element> elements = new LinkedList<>();
    private final FurnitureGeometryAnalyzer geometry;
    private final FurnitureFaceTextureBaker faceTextureBaker;
    private final Map<String, Material> textures = new HashMap<>();
    private final Map<FurnitureData.Element, Integer> elementToIndex = new HashMap<>();
    private final Map<Integer, FurnitureData.Element> indexToElement = new HashMap<>();

    private int zFightingCounter = 0;

    private FurnitureModelFactory(FurnitureData data, DynamicAtlas atlas, boolean storeTextures) {
        this.inEditor = atlas == DynamicAtlas.SCRATCH && Minecraft.getInstance().gui.screen() instanceof ArtisansWorkstationEditorScreen;
        this.atlas = atlas;
        this.data = data;
        this.solidStates = data.getUniqueSolidStates();

        splitSprites();
        geometry = new FurnitureGeometryAnalyzer(elements, data.size);
        faceTextureBaker = new FurnitureFaceTextureBaker(atlas, inEditor, storeTextures, elements);

        // Fetch all textures
        textures.put("0", new Material(Common.locate("block/furniture")));
        for (FurnitureData.Element element : elements) {
            if (element.type == FurnitureData.ElementType.SPRITE && element.color == -1) {
                textures.put(element.sprite.sprite.toString(), new Material(element.sprite.sprite));
            }
        }

        // Fetch all faces
        for (int state : solidStates) {
            Map<FurnitureData.Element, Map<Direction, CuboidFace>> stateFaces = new HashMap<>();
            for (FurnitureData.Element element : elements) {
                if (FurnitureGeometryAnalyzer.hasFaces(element) && element.isMasked(state)) {
                    stateFaces.put(element, getFaces(element, state));
                }
            }
            faces.put(state, stateFaces);
        }
    }

    private CuboidFace getFace(FurnitureData.Element element, Direction direction, int state) {
        if (geometry.isFaceFullyContained(element, direction, state)) return null;
        return faceTextureBaker.bake(
                element,
                direction,
                state,
                geometry.getCullDirection(element, direction),
                elementToIndex.get(element)
        );
    }

    private CuboidModelElement getElement(FurnitureData.Element element, int state) {
        Vector3f from = new Vector3f(element.from);
        Vector3f to = new Vector3f(element.to);

        Map<FurnitureData.Element, Map<Direction, CuboidFace>> stateFaces = faces.get(state);
        Map<Direction, CuboidFace> elementFaces = stateFaces.getOrDefault(element, Collections.emptyMap());

        // If that element causes Z-fighting with another element, offset it slightly
        if (!inEditor && geometry.mightZFight(element, elementFaces, stateFaces)) {
            zFightingCounter++;
            float offset = 0.01f * (zFightingCounter % 7);
            from.sub(offset, offset, offset);
            to.add(offset, offset, offset);
        }

        CuboidRotation rotation = ClientModelUtils.toCuboidRotation(element.getRotation());
        return new CuboidModelElement(from, to, elementFaces, rotation, null, element.emission);
    }

    private Map<Direction, CuboidFace> getFaces(FurnitureData.Element element, int state) {
        if (element.type == FurnitureData.ElementType.SPRITE) {
            TextureAtlas blockAtlas = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS);
            TextureAtlasSprite sprite = blockAtlas.getSprite(element.sprite.sprite);
            if (sprite.contents().name().equals(MissingTextureAtlasSprite.getLocation())) {
                return Map.of();
            }
            if (element.color != -1) {
                CuboidFace.UVs tintedUvs = bakeTintedSprite(sprite, element.color);
                if (tintedUvs != null) {
                    return Map.of(
                            Direction.NORTH, getTintedSpriteFace(element, true, tintedUvs),
                            Direction.SOUTH, getTintedSpriteFace(element, false, tintedUvs)
                    );
                }
            }
            return Map.of(
                    Direction.NORTH, getSpriteFace(element, true),
                    Direction.SOUTH, getSpriteFace(element, false)
            );
        } else {
            Map<Direction, CuboidFace> elementFaces = new EnumMap<>(Direction.class);
            for (Direction direction : Direction.values()) {
                CuboidFace face = getFace(element, direction, state);
                if (face != null) elementFaces.put(direction, face);
            }
            return elementFaces;
        }
    }

    private CuboidFace.UVs bakeTintedSprite(TextureAtlasSprite sprite, int tint) {
        NativeImage target = atlas.getPixels();
        if (target == null) return null;
        NativeImage source = ((SpriteContentsAccessor) sprite.contents()).getMipLevelData()[0];
        int w = sprite.contents().width();
        int h = sprite.contents().height();
        DynamicAtlas.Quad quad = atlas.allocate(w, h);
        if (quad.w() <= 0 || quad.h() <= 0) return null;

        int tr = ARGB.red(tint);
        int tg = ARGB.green(tint);
        int tb = ARGB.blue(tint);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int src = source.getPixel(x, y);
                int a = ARGB.alpha(src);
                int r = (ARGB.red(src) * tr) / 255;
                int g = (ARGB.green(src) * tg) / 255;
                int b = (ARGB.blue(src) * tb) / 255;
                target.setPixel(quad.x() + x, quad.y() + y, ARGB.color(a, r, g, b));
            }
        }
        atlas.setDirty();
        float uvScale = 16.0f / atlas.size;
        return new CuboidFace.UVs(
                quad.x() * uvScale,
                quad.y() * uvScale,
                (quad.x() + w) * uvScale,
                (quad.y() + h) * uvScale
        );
    }

    private CuboidFace getTintedSpriteFace(FurnitureData.Element element, boolean front, CuboidFace.UVs uvs) {
        boolean reversed = front == element.sprite.mirrored;
        int deg = front ? element.sprite.rotation : (360 - element.sprite.rotation) % 360;
        Quadrant rot = quadrantFromDegrees(deg);
        float minU = reversed ? uvs.maxU() : uvs.minU();
        float maxU = reversed ? uvs.minU() : uvs.maxU();
        return new CuboidFace(null, elementToIndex.get(element), "0", new CuboidFace.UVs(minU, uvs.minV(), maxU, uvs.maxV()), rot);
    }

    private CuboidFace getSpriteFace(FurnitureData.Element element, boolean front) {
        Vector3i size = element.getSize();
        boolean reversed = front == element.sprite.mirrored;
        int deg = front ? element.sprite.rotation : (360 - element.sprite.rotation) % 360;
        return new CuboidFace(
                null,
                elementToIndex.get(element),
                element.sprite.sprite.toString(),
                new CuboidFace.UVs(
                        reversed ? size.x / element.sprite.size : 0,
                        0,
                        reversed ? 0 : size.x / element.sprite.size,
                        size.y / element.sprite.size
                ),
                quadrantFromDegrees(deg)
        );
    }

    private static Quadrant quadrantFromDegrees(int degrees) {
        return switch (Math.floorMod(degrees, 360)) {
            case 90 -> Quadrant.R90;
            case 180 -> Quadrant.R180;
            case 270 -> Quadrant.R270;
            default -> Quadrant.R0;
        };
    }

    private List<CuboidModelElement> getElements(TransparencyType type, int state) {
        return elements.stream()
                .filter(FurnitureGeometryAnalyzer::hasFaces)
                .filter(e -> e.isMasked(state))
                .filter(e -> type == null || getTransparencyType(e) == type)
                .map(e -> getElement(e, state))
                .toList();
    }

    private Map<Integer, List<CuboidModelElement>> getModels(TransparencyType type) {
        Map<Integer, List<CuboidModelElement>> models = new HashMap<>();
        for (Integer state : solidStates) {
            models.put(state, getElements(type, state));
        }
        return models;
    }

    private void splitSprites() {
        int index = 0;
        for (FurnitureData.Element element : data.elements) {
            if (element.type == FurnitureData.ElementType.SPRITE && element.sprite.tiled) {
                Vector3i size = element.getSize();
                int px = Math.round(16 * element.sprite.size);
                for (int x = 0; x < size.x; x += px) {
                    for (int y = 0; y < size.y; y += px) {
                        FurnitureData.Element tiledElement = new FurnitureData.Element(element);

                        // Resize to chunk
                        float w = Math.min(size.x - x, px);
                        float h = Math.min(size.y - y, px);
                        tiledElement.from.add(x, y, 0);
                        tiledElement.to = new Vector3f(tiledElement.from).add(w, h, 0);

                        // Readjust position
                        Vector3f east = element.getGlobalDirectionNormal(Direction.EAST);
                        Vector3f up = element.getGlobalDirectionNormal(Direction.DOWN);
                        float hx = x + w / 2.0f - size.x / 2.0f;
                        float hy = y + h / 2.0f - size.y / 2.0f;
                        Vector3f offset = new Vector3f(
                                east.x * hx + up.x * hy,
                                east.y * hx + up.y * hy,
                                east.z * hx + up.z * hy
                        );
                        offset.add(element.getCenter().sub(tiledElement.getCenter()));
                        tiledElement.from.add(offset);
                        tiledElement.to.add(offset);

                        elements.add(tiledElement);
                        elementToIndex.put(tiledElement, index);
                    }
                }
            } else if (element.type != FurnitureData.ElementType.SPRITE || !element.sprite.item) {
                elements.add(element);
                elementToIndex.put(element, index);
            }
            indexToElement.put(index, element);
            index++;
        }
    }

    private TransparencyType getTransparencyType(FurnitureData.Element e) {
        return e.type == FurnitureData.ElementType.SPRITE ? TransparencyManager.fromSprite(e) : e.material.transparency;
    }

    public static CompositeBlockModel getModel(FurnitureData data, DynamicAtlas atlas) {
        return getModel(data, atlas, false);
    }

    public static boolean shouldReuseBakedTextures(FurnitureData.Element element) {
        return element.type == FurnitureData.ElementType.ELEMENT
                && !MaterialRegistry.INSTANCE.hasMaterial(element.material.source)
                && element.bakedTextures.matchesSize(element.getSize());
    }

    public static void bakeMissingTextures(FurnitureData data) {
        try (var ignored = DynamicAtlas.SCRATCH.bakeLock.acquire()) {
            DynamicAtlas.SCRATCH.clear();
            getModel(data, DynamicAtlas.SCRATCH, true);
        }
    }

    public static void bakeTextures(FurnitureData data) {
        try (var ignored = DynamicAtlas.SCRATCH.bakeLock.acquire()) {
            for (FurnitureData.Element element : data.elements) {
                if (element.type == FurnitureData.ElementType.ELEMENT && !shouldReuseBakedTextures(element)) {
                    element.bakedTextures.clear();
                }
            }
            DynamicAtlas.SCRATCH.clear();
            getModel(data, DynamicAtlas.SCRATCH, true);
        }
    }

    private static CompositeBlockModel getModel(FurnitureData data, DynamicAtlas atlas, boolean storeTextures) {
        FurnitureModelFactory factory = new FurnitureModelFactory(data, atlas, storeTextures);

        // Create a model for each chunk layer
        CompositeBlockModel composite = new CompositeBlockModel(factory.indexToElement, factory.textures);
        composite.addModel(ChunkSectionLayer.SOLID, factory.getModels(TransparencyType.SOLID));
        List<CuboidModelElement> empty = List.of();
        Map<Integer, List<CuboidModelElement>> cutout = new HashMap<>();
        Map<Integer, List<CuboidModelElement>> cutoutA = factory.getModels(TransparencyType.CUTOUT);
        Map<Integer, List<CuboidModelElement>> cutoutB = factory.getModels(TransparencyType.CUTOUT_MIPPED);
        for (int state : factory.solidStates) {
            List<CuboidModelElement> combined = new ArrayList<>();
            combined.addAll(cutoutA.getOrDefault(state, empty));
            combined.addAll(cutoutB.getOrDefault(state, empty));
            if (!combined.isEmpty()) cutout.put(state, combined);
        }
        composite.addModel(ChunkSectionLayer.CUTOUT, cutout);
        composite.addModel(ChunkSectionLayer.TRANSLUCENT, factory.getModels(TransparencyType.TRANSLUCENT));
        return composite;
    }
}
