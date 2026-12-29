package net.conczin.immersive_furniture.client.gui;

import net.conczin.immersive_furniture.Client;
import net.conczin.immersive_furniture.Common;
import net.conczin.immersive_furniture.client.PreviewParticleEngine;
import net.conczin.immersive_furniture.client.model.DynamicAtlas;
import net.conczin.immersive_furniture.config.Config;
import net.conczin.immersive_furniture.data.FurnitureData;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3x2f;
import org.joml.Vector3f;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

public abstract class ArtisansWorkstationScreen extends Screen {
    public static final Component TITLE = Component.translatable("item.immersive_furniture.artisans_workstation");

    public static final Identifier TEXTURE = Common.locate("textures/gui/gui.png");
    public static final int TEXTURE_SIZE = 256;

    protected Component error;
    protected long lastErrorTime = 0;
    protected long lastCriticalActionAttempt = 0;

    private static final int MIN_WINDOW_WIDTH = 280;
    private static final int MIN_WINDOW_HEIGHT = 180;
    private static final int HORIZONTAL_MARGIN = 64;
    private static final int VERTICAL_MARGIN = 48;
    private static final int TAB_SPACE = 24;

    protected enum WindowSize {
        ORIGINAL,
        LARGE,
        FULLSCREEN;

        WindowSize cycle() {
            return values()[(ordinal() + 1) % values().length];
        }
    }

    protected static WindowSize windowSize = WindowSize.LARGE;
    int windowWidth = MIN_WINDOW_WIDTH;
    int windowHeight = MIN_WINDOW_HEIGHT;
    int leftPos;
    int topPos;

    boolean nightMode = false;
    public int currentState = 0;

    public ArtisansWorkstationScreen() {
        super(TITLE);
    }

    protected void cycleWindowSize() {
        windowSize = windowSize.cycle();
    }

    protected int getWindowSizeButtonX() {
        return windowSize == WindowSize.FULLSCREEN ? leftPos + windowWidth - 19 : leftPos + windowWidth + 1;
    }

    protected Component getWindowSizeTooltip() {
        String name = switch (windowSize) {
            case ORIGINAL -> "Original size";
            case LARGE -> "Large";
            case FULLSCREEN -> "Fullscreen";
        };
        return Component.translatableWithFallback("gui.immersive_furniture.window_size." + windowSize.name().toLowerCase(Locale.ROOT), name);
    }

    protected void drawRectangle(GuiGraphicsExtractor graphics, int x, int y, int w, int h) {
        drawRectangle(graphics, x, y, w, h, 0, 0);
    }

    protected void drawRectangle(GuiGraphicsExtractor graphics, int x, int y, int w, int h, int originY, int originX) {
        //corners
        graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x, y, originX, originY, 16, 16, TEXTURE_SIZE, TEXTURE_SIZE);
        graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x + w - 16, y, originX + 32, originY, 16, 16, TEXTURE_SIZE, TEXTURE_SIZE);
        graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x + w - 16, y + h - 16, originX + 32, originY + 32, 16, 16, TEXTURE_SIZE, TEXTURE_SIZE);
        graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x, y + h - 16, originX, originY + 32, 16, 16, TEXTURE_SIZE, TEXTURE_SIZE);

        //edges
        graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x + 16, y, originX + 16, originY, w - 32, 16, 16, 16, TEXTURE_SIZE, TEXTURE_SIZE);
        graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x + 16, y + h - 16, originX + 16, originY + 32, w - 32, 16, 16, 16, TEXTURE_SIZE, TEXTURE_SIZE);
        graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x, y + 16, originX, originY + 16, 16, h - 32, 16, 16, TEXTURE_SIZE, TEXTURE_SIZE);
        graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x + w - 16, y + 16, originX + 32, originY + 16, 16, h - 32, 16, 16, TEXTURE_SIZE, TEXTURE_SIZE);

        //center
        graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x + 16, y + 16, originX + 16, originY + 16, w - 32, h - 32, 16, 16, TEXTURE_SIZE, TEXTURE_SIZE);
    }

    @Override
    public void removed() {
        super.removed();

        // The scratch atlas only serves these screens, shrink it back and drop their previews
        DynamicAtlas.tryResizeScratch(Config.getInstance().getScratchAtlasSize());
    }

    void renderModel(GuiGraphicsExtractor graphics, FurnitureData data, double x, double y, double width, double height, float yaw, float pitch, boolean anyPitch) {
        // Library content is unchecked, refuse absurd models instead of growing the atlas for them
        long maxPixels = (long) Client.getMaxAtlasSize() * Client.getMaxAtlasSize() / 10;
        if (data.getAtlasPixels() > maxPixels) return;

        AABB bounds = data.meshBoundingBox();
        double footprintRadius = Math.hypot(bounds.getXsize(), bounds.getZsize()) / 32.0;
        double halfMeshHeight = bounds.getYsize() / 32.0;
        double halfHeight = anyPitch
                ? Math.hypot(halfMeshHeight, footprintRadius)
                : halfMeshHeight * Math.abs(Math.cos(pitch)) + footprintRadius * Math.abs(Math.sin(pitch));
        float scale = (float) Math.min(
                width * 0.45 / Math.max(1.0, footprintRadius),
                height * 0.45 / Math.max(1.0, halfHeight)
        );
        Vec3 center = bounds.getCenter();
        Vector3f pivot = new Vector3f((float) (center.x / 16.0), (float) (center.y / 16.0), (float) (center.z / 16.0));

        int x0 = (int) Math.floor(x - width / 2.0);
        int y0 = (int) Math.floor(y - height / 2.0);
        int x1 = (int) Math.ceil(x + width / 2.0);
        int y1 = (int) Math.ceil(y + height / 2.0);
        if (x1 <= x0 || y1 <= y0) return;

        var accessor = (GuiGraphicsExtractorAccess) graphics;
        accessor.immersiveFurniture$getGuiRenderState().addPicturesInPictureState(new FurnitureGuiRenderState(
                data, currentState, nightMode, false,
                true, false, false,
                yaw, pitch, pivot,
                x0, y0, x1, y1, scale,
                accessor.immersiveFurniture$peekScissorStack()
        ));
    }

    void line(GuiGraphicsExtractor graphics, float x0, float y0, float x1, float y1, float width, float r, float g, float b, float a) {
        float length = (float) Math.sqrt((x1 - x0) * (x1 - x0) + (y1 - y0) * (y1 - y0));
        if (length < 1e-5f) return;
        float nx = (y1 - y0) / length * width * 0.5f;
        float ny = (x0 - x1) / length * width * 0.5f;

        float minX = Math.min(x0, x1) - Math.abs(nx);
        float minY = Math.min(y0, y1) - Math.abs(ny);
        float maxX = Math.max(x0, x1) + Math.abs(nx);
        float maxY = Math.max(y0, y1) + Math.abs(ny);
        int color = net.minecraft.util.ARGB.colorFromFloat(a, r, g, b);
        Matrix3x2f pose = new Matrix3x2f(graphics.pose());

        GuiQuadRenderState.submit(graphics, RenderPipelines.GUI, TextureSetup.noTexture(), minX, minY, maxX, maxY, builder -> {
            builder.addVertexWith2DPose(pose, x1 - nx + 0.5f, y1 - ny + 0.5f).setColor(color);
            builder.addVertexWith2DPose(pose, x1 + nx + 0.5f, y1 + ny + 0.5f).setColor(color);
            builder.addVertexWith2DPose(pose, x0 + nx + 0.5f, y0 + ny + 0.5f).setColor(color);
            builder.addVertexWith2DPose(pose, x0 - nx + 0.5f, y0 - ny + 0.5f).setColor(color);
        });
    }

    @Override
    protected void init() {
        clearWidgets();

        super.init();

        switch (windowSize) {
            case ORIGINAL -> {
                this.windowWidth = MIN_WINDOW_WIDTH;
                this.windowHeight = MIN_WINDOW_HEIGHT;
            }
            case LARGE -> {
                this.windowWidth = Math.max(MIN_WINDOW_WIDTH, this.width - HORIZONTAL_MARGIN * 2);
                this.windowHeight = Math.max(MIN_WINDOW_HEIGHT, this.height - VERTICAL_MARGIN * 2);
            }
            case FULLSCREEN -> {
                this.windowWidth = this.width;
                this.windowHeight = this.height - TAB_SPACE;
                this.leftPos = 0;
                this.topPos = TAB_SPACE;
                return;
            }
        }
        this.leftPos = (this.width - this.windowWidth) / 2;
        this.topPos = (this.height - this.windowHeight) / 2;
    }

    @Override
    public <T extends GuiEventListener & Renderable & NarratableEntry> T addRenderableWidget(T widget) {
        return super.addRenderableWidget(widget);
    }

    private static final Map<Object, PreviewParticleEngine> objectToParticleEngine =
            Collections.synchronizedMap(new LinkedHashMap<>(30, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<Object, PreviewParticleEngine> eldest) {
                    return size() > 30;
                }
            });

    public static PreviewParticleEngine getParticleEngine(FurnitureData data) {
        return objectToParticleEngine.computeIfAbsent(data, d -> new PreviewParticleEngine());
    }

    public boolean hasError() {
        return error != null;
    }

    public void clearError() {
        this.error = null;
    }

    public void setError(String text) {
        this.error = Component.translatable(text);
        this.lastErrorTime = System.currentTimeMillis();
    }

    protected void renderError(GuiGraphicsExtractor graphics, int y) {
        if (error == null) return;

        graphics.fill(width / 2 - 80, y - 3, width / 2 + 80, y + 10, 0x80000000);
        graphics.centeredText(font, error, width / 2, y, 0xFFFF0000);

        if (System.currentTimeMillis() - lastErrorTime > 5000) {
            clearError();
        }
    }
}
