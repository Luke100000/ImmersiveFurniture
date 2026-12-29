package net.conczin.immersive_furniture.client.model;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;

public class RotatedMaterial {
    private final Identifier atlasLocation;
    private final Identifier texture;
    private final int rotation;

    public RotatedMaterial(String location) {
        this(TextureAtlas.LOCATION_BLOCKS, Identifier.parse(location), 0);
    }

    public RotatedMaterial(Identifier atlasLocation, Identifier texture, int rotation) {
        this.atlasLocation = atlasLocation;
        this.texture = texture;
        this.rotation = rotation;
    }

    public TextureAtlasSprite sprite() {
        AbstractTexture tex = Minecraft.getInstance().getTextureManager().getTexture(atlasLocation);
        if (tex instanceof TextureAtlas atlas) {
            return atlas.getSprite(texture);
        }
        return Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS).getSprite(texture);
    }

    public int getRotation() {
        return rotation;
    }
}
