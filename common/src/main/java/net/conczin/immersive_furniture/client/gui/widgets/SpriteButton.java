package net.conczin.immersive_furniture.client.gui.widgets;

import net.conczin.immersive_furniture.client.gui.GuiQuadRenderState;
import net.conczin.immersive_furniture.utils.Utils;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3x2f;

import static net.conczin.immersive_furniture.client.gui.ArtisansWorkstationScreen.TEXTURE;
import static net.conczin.immersive_furniture.client.gui.ArtisansWorkstationScreen.TEXTURE_SIZE;

public class SpriteButton extends StateImageButton {
    private Identifier spriteLocation;
    private TextureAtlasSprite sprite;

    public SpriteButton(int x, int y, int width, int height, int xTexStart, int yTexStart, OnPress onPress) {
        super(x, y, width, height, xTexStart, yTexStart, TEXTURE, TEXTURE_SIZE, TEXTURE_SIZE, onPress, Component.literal(""));
    }

    public Identifier getSpriteLocation() {
        return spriteLocation;
    }

    public void setSpriteLocation(Identifier spriteLocation) {
        this.spriteLocation = spriteLocation;
        if (spriteLocation != null) {
            MutableComponent message = Component.literal(Utils.capitalize(spriteLocation));
            setMessage(message);

            Component namespaceTooltip = Component.literal(Utils.capitalize(spriteLocation.getNamespace())).withStyle(ChatFormatting.GRAY);
            setTooltip(Tooltip.create(message.copy().append("\n").append(namespaceTooltip)));
        }
    }

    public void setSprite(TextureAtlasSprite sprite) {
        this.sprite = sprite;
    }

    @Override
    public void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        if (sprite == null) {
            return;
        }

        AbstractTexture tex = Minecraft.getInstance().getTextureManager().getTexture(this.sprite.atlasLocation());
        TextureAtlasSprite currentSprite = tex instanceof TextureAtlas atlas
                ? atlas.getSprite(this.sprite.contents().name())
                : this.sprite;

        super.extractContents(graphics, mouseX, mouseY, partialTick);

        float size = width * 0.8f * (isHovered ? 1.1f : 1.0f);
        float x = getX() + width / 2.0f - size / 2.0f;
        float y = getY() + height / 2.0f - size / 2.0f;

        TextureSetup setup = TextureSetup.singleTexture(tex.getTextureView(), tex.getSampler());
        Matrix3x2f pose = new Matrix3x2f(graphics.pose());

        GuiQuadRenderState.submit(graphics, RenderPipelines.GUI_TEXTURED, setup, x, y, x + size, y + size, builder -> {
            builder.addVertexWith2DPose(pose, x, y).setUv(currentSprite.getU0(), currentSprite.getV0()).setColor(0xFFFFFFFF);
            builder.addVertexWith2DPose(pose, x, y + size).setUv(currentSprite.getU0(), currentSprite.getV1()).setColor(0xFFFFFFFF);
            builder.addVertexWith2DPose(pose, x + size, y + size).setUv(currentSprite.getU1(), currentSprite.getV1()).setColor(0xFFFFFFFF);
            builder.addVertexWith2DPose(pose, x + size, y).setUv(currentSprite.getU1(), currentSprite.getV0()).setColor(0xFFFFFFFF);
        });
    }
}
