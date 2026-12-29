package net.conczin.immersive_furniture.client.gui.widgets;

import net.conczin.immersive_furniture.client.gui.GuiQuadRenderState;
import net.conczin.immersive_furniture.client.model.MaterialSource;
import net.conczin.immersive_furniture.utils.Utils;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.network.chat.Component;
import org.joml.Matrix3x2f;

import static net.conczin.immersive_furniture.client.gui.ArtisansWorkstationScreen.TEXTURE;
import static net.conczin.immersive_furniture.client.gui.ArtisansWorkstationScreen.TEXTURE_SIZE;

public class MaterialButton extends StateImageButton {
    MaterialSource material;

    public MaterialButton(int x, int y, int width, int height, int xTexStart, int yTexStart, OnPress onPress) {
        super(x, y, width, height, xTexStart, yTexStart, TEXTURE, TEXTURE_SIZE, TEXTURE_SIZE, onPress, Component.literal(""));
    }

    public MaterialSource getMaterial() {
        return material;
    }

    public void setMaterial(MaterialSource material) {
        this.material = material;
        if (material != null) {
            Component name = material.name();
            setMessage(name);

            Component namespaceTooltip = Component.literal(Utils.capitalize(material.location().getNamespace())).withStyle(ChatFormatting.GRAY);
            setTooltip(Tooltip.create(name.copy().append("\n").append(namespaceTooltip)));
        } else {
            setMessage(Component.literal(""));
            setTooltip(Tooltip.create(Component.literal("")));
        }
    }

    @Override
    public void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        if (material == null) {
            return;
        }

        super.extractContents(graphics, mouseX, mouseY, partialTick);

        TextureAtlasSprite up = material.up().sprite();
        TextureAtlasSprite north = material.north().sprite();
        TextureAtlasSprite east = material.east().sprite();

        float size = width * 0.4f * (mouseX > getX() && mouseX < getX() + width && mouseY > getY() && mouseY < getY() + height ? 1.1f : 1.0f);
        float x = getX() + width / 2.0f;
        float y = getY() + height / 2.0f - size / 4 * 2.5f;

        float lx = x - size;
        float rx = x + size;
        float py = y - size / 2;
        float cy = y + size / 2;
        float by = y + size / 4 * 5;
        float ry = y + size / 4 * 7;

        AbstractTexture tex = Minecraft.getInstance().getTextureManager().getTexture(up.atlasLocation());
        TextureSetup setup = TextureSetup.singleTexture(tex.getTextureView(), tex.getSampler());
        Matrix3x2f pose = new Matrix3x2f(graphics.pose());

        GuiQuadRenderState.submit(graphics, RenderPipelines.GUI_TEXTURED, setup, lx, py, rx, ry, builder -> {
            // Up
            builder.addVertexWith2DPose(pose, x, py).setUv(up.getU0(), up.getV1()).setColor(0xFFFFFFFF);
            builder.addVertexWith2DPose(pose, lx, y).setUv(up.getU1(), up.getV1()).setColor(0xFFFFFFFF);
            builder.addVertexWith2DPose(pose, x, cy).setUv(up.getU1(), up.getV0()).setColor(0xFFFFFFFF);
            builder.addVertexWith2DPose(pose, rx, y).setUv(up.getU0(), up.getV0()).setColor(0xFFFFFFFF);

            // North
            int nc = 0xFFCCCCCC;
            builder.addVertexWith2DPose(pose, rx, y).setUv(north.getU1(), north.getV0()).setColor(nc);
            builder.addVertexWith2DPose(pose, x, cy).setUv(north.getU0(), north.getV0()).setColor(nc);
            builder.addVertexWith2DPose(pose, x, ry).setUv(north.getU0(), north.getV1()).setColor(nc);
            builder.addVertexWith2DPose(pose, rx, by).setUv(north.getU1(), north.getV1()).setColor(nc);

            // East
            int ec = 0xFF999999;
            builder.addVertexWith2DPose(pose, x, cy).setUv(east.getU1(), east.getV0()).setColor(ec);
            builder.addVertexWith2DPose(pose, lx, y).setUv(east.getU0(), east.getV0()).setColor(ec);
            builder.addVertexWith2DPose(pose, lx, by).setUv(east.getU0(), east.getV1()).setColor(ec);
            builder.addVertexWith2DPose(pose, x, ry).setUv(east.getU1(), east.getV1()).setColor(ec);
        });
    }
}
