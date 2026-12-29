package net.conczin.immersive_furniture.client.model;

import net.conczin.immersive_furniture.data.FurnitureData;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.resources.model.cuboid.CuboidModelElement;
import net.minecraft.client.resources.model.sprite.Material;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class CompositeBlockModel {
    // The tint index stores the mapping to the original element id.
    public final Map<Integer, FurnitureData.Element> indexToElement;
    public final Map<String, Material> textures;

    // For each state and each chunk layer a separate list of cuboid elements
    public final Map<Integer, Map<ChunkSectionLayer, List<CuboidModelElement>>> models = new LinkedHashMap<>();

    public CompositeBlockModel(Map<Integer, FurnitureData.Element> indexToElement, Map<String, Material> textures) {
        this.indexToElement = indexToElement;
        this.textures = textures;
    }

    public void addModel(ChunkSectionLayer layer, Map<Integer, List<CuboidModelElement>> model) {
        for (Map.Entry<Integer, List<CuboidModelElement>> entry : model.entrySet()) {
            if (!entry.getValue().isEmpty()) {
                models.computeIfAbsent(
                        entry.getKey(),
                        k -> new LinkedHashMap<>()
                ).put(layer, entry.getValue());
            }
        }
    }

    public FurnitureData.Element getElement(int index) {
        return indexToElement.get(index);
    }
}
