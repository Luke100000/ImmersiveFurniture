package net.conczin.immersive_furniture.client.gui;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.conczin.immersive_furniture.Common;
import net.conczin.immersive_furniture.client.Utils;
import net.conczin.immersive_furniture.client.gui.components.*;
import net.conczin.immersive_furniture.client.gui.widgets.StateImageButton;
import net.conczin.immersive_furniture.client.model.ClientModelUtils;
import net.conczin.immersive_furniture.client.model.DynamicAtlas;
import net.conczin.immersive_furniture.client.model.MaterialRegistry;
import net.conczin.immersive_furniture.config.Config;
import net.conczin.immersive_furniture.data.FurnitureData;
import net.conczin.immersive_furniture.data.FurnitureDataManager;
import net.conczin.immersive_furniture.data.ModelUtils;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import org.joml.*;

import java.lang.Math;
import java.util.*;

public class ArtisansWorkstationEditorScreen extends ArtisansWorkstationScreen {
    public static final ResourceLocation TEXTURE_CHECKERPLANE = Common.locate("textures/gui/checkerplane.png");
    public static final int TOOLS_WIDTH = 100;

    private static final float MODEL_DEPTH = 1024.0f;
    private static final float CAMERA_DISTANCE = 5.0f;

    float camYaw = (float) Math.toRadians(-145.0);
    float camPitch = (float) (-Math.PI / 4);
    float camZoom = 100.0f;
    final Vector3f camOffset = new Vector3f();

    public FurnitureData data;
    public List<FurnitureData.Element> selectedElements = new LinkedList<>();
    public HoverResult hoverResult;
    private Matrix4f projection = new Matrix4f();

    final static int MAX_HISTORY_SIZE = 20;
    private String lastHistoryHash = "";
    private final Deque<CompoundTag> history = new ArrayDeque<>(MAX_HISTORY_SIZE);
    private List<CompoundTag> copiedElements = new LinkedList<>();

    private long lastAutosaveTime = 0;

    DraggingContext draggingContext;
    boolean isRotatingView;
    boolean isPanningView;

    int lastMouseX;
    int lastMouseY;

    int elementShift = 0;

    final MaterialsComponent materialsComponent = new MaterialsComponent(this);
    final ParticlesComponent particlesComponent = new ParticlesComponent(this);
    final SoundsComponent poundsComponent = new SoundsComponent(this);
    final ModelComponent modelComponent = new ModelComponent(this);
    final EffectsComponent effectsComponent = new EffectsComponent(this);
    final SettingsComponent settingsComponent = new SettingsComponent(this);
    final SpritesComponent spritesComponent = new SpritesComponent(this);

    Page currentPage = Page.MODEL;

    boolean backwardsCheckerPlane = true;

    public enum Page {
        MODEL,
        MATERIALS,
        PARTICLES,
        SOUNDS,
        EFFECTS,
        SETTINGS,
        SPRITES
    }

    public ArtisansWorkstationEditorScreen(FurnitureData data) {
        this.data = data;

        for (FurnitureData.Element element : data.elements) {
            if (!element.bakedTextures.isEmpty() && element.bakedTextures.getSize() == null) {
                element.bakedTextures.setSize(element.getSize());
            }
        }

        DynamicAtlas.SCRATCH.invalidateKnownFurniture();
    }

    public void clearBakedTextures(FurnitureData.Element element) {
        if (!element.bakedTextures.isEmpty()) {
            if (element.type == FurnitureData.ElementType.ELEMENT && !MaterialRegistry.INSTANCE.hasMaterial(element.material.source)) {
                setError("gui.immersive_furniture.material_unavailable");
            }
            element.bakedTextures.clear();
            DynamicAtlas.SCRATCH.invalidateKnownFurniture();
        }
    }

    @Override
    public void init() {
        super.init();

        clearWidgets();

        minecraft = Minecraft.getInstance();

        switch (currentPage) {
            case MODEL -> modelComponent.init(leftPos, topPos, TOOLS_WIDTH, windowHeight);
            case MATERIALS -> materialsComponent.init(leftPos, topPos, TOOLS_WIDTH, windowHeight);
            case PARTICLES -> particlesComponent.init(leftPos, topPos, TOOLS_WIDTH, windowHeight);
            case SOUNDS -> poundsComponent.init(leftPos, topPos, TOOLS_WIDTH, windowHeight);
            case EFFECTS -> effectsComponent.init(leftPos, topPos, TOOLS_WIDTH, windowHeight);
            case SETTINGS -> settingsComponent.init(leftPos, topPos, TOOLS_WIDTH, windowHeight);
            case SPRITES -> spritesComponent.init(leftPos, topPos, TOOLS_WIDTH, windowHeight);
        }

        // Close
        MutableComponent text = Component.translatable("gui.immersive_furniture.tab.cancel");
        StateImageButton button = new StateImageButton(
                leftPos + 4, getTopControlY(), 26, 28,
                130, 56, TEXTURE, TEXTURE_SIZE, TEXTURE_SIZE,
                b -> cancel(), text);
        button.setTooltip(Tooltip.create(text));
        button.setEnabled(false);
        addRenderableWidget(button);

        // Page buttons
        int x = 16;
        addRenderableWidget(pagePageButton(Page.MODEL, x, 0));
        x += 26;
        if (isFirstElement(FurnitureData.ElementType.PARTICLE_EMITTER)) {
            addRenderableWidget(pagePageButton(Page.PARTICLES, x, 6 * 26));
            x += 26;
        } else if (isFirstElement(FurnitureData.ElementType.SOUND_EMITTER)) {
            addRenderableWidget(pagePageButton(Page.SOUNDS, x, 7 * 26));
            x += 26;
        } else if (isFirstElement(FurnitureData.ElementType.ELEMENT)) {
            addRenderableWidget(pagePageButton(Page.MATERIALS, x, 26));
            x += 26;
            addRenderableWidget(pagePageButton(Page.EFFECTS, x, 2 * 26));
            x += 26;
        } else if (isFirstElement(FurnitureData.ElementType.SPRITE) && getFirstElement().filter(e -> !e.sprite.item).isPresent()) {
            addRenderableWidget(pagePageButton(Page.SPRITES, x, 4 * 26));
            x += 26;
            addRenderableWidget(pagePageButton(Page.EFFECTS, x, 2 * 26));
            x += 26;
        }
        addRenderableWidget(pagePageButton(Page.SETTINGS, x, 3 * 26));

        // Help button
        MutableComponent helpText = Component.translatable("gui.immersive_furniture.tab.help");
        StateImageButton helpButton = new StateImageButton(
                leftPos + windowWidth - 30, getTopControlY(), 26, 28,
                8 * 26, 56, TEXTURE, TEXTURE_SIZE, TEXTURE_SIZE,
                b -> openHelp(),
                helpText
        );
        helpButton.setEnabled(false);
        helpButton.setTooltip(Tooltip.create(helpText));
        addRenderableWidget(helpButton);

        // Window size button
        sideButton(getWindowSizeTooltip(),
                topPos + windowHeight - 19, 160 + windowSize.ordinal() * 16, 224, false, b -> {
                    cycleWindowSize();
                    init();
                });

        // Night-mode button
        sideButton(nightMode ? "gui.immersive_furniture.nightmode" : "gui.immersive_furniture.daymode",
                topPos + windowHeight - 36, 208, 160, nightMode, b -> {
                    nightMode = !nightMode;
                    init();
                });

        // Backwards checker plane button
        sideButton("gui.immersive_furniture.backwards_checkerplane",
                topPos + windowHeight - 53, 224, 160, backwardsCheckerPlane, b -> {
                    backwardsCheckerPlane = !backwardsCheckerPlane;
                    init();
                });

        // Current state toggle button
        sideButton("gui.immersive_furniture.current_state",
                topPos + windowHeight - 70, 208 + currentState * 16, 224, false, b -> {
                    currentState = (currentState == 0) ? 1 : 0;
                    init();
                });

        addHistory();
    }

    private void sideButton(String tooltip, int y, int u, int v, boolean enabled, Button.OnPress action) {
        sideButton(Component.translatable(tooltip), y, u, v, enabled, action);
    }

    private void sideButton(Component text, int y, int u, int v, boolean enabled, Button.OnPress action) {
        StateImageButton state = new StateImageButton(
                getWindowSizeButtonX(), y, 16, 16,
                u, v, TEXTURE, TEXTURE_SIZE, TEXTURE_SIZE,
                action,
                text
        );
        state.setTooltip(Tooltip.create(text));
        state.setEnabled(enabled);
        addRenderableWidget(state);
    }

    private int getTopControlY() {
        return topPos - 24;
    }

    private void cancel() {
        if (lastCriticalActionAttempt + 5000 > System.currentTimeMillis()) {
            Minecraft.getInstance().setScreen(new ArtisansWorkstationLibraryScreen());
        } else {
            // Ask for confirmation
            lastCriticalActionAttempt = System.currentTimeMillis();
            setError("gui.immersive_furniture.cancel_confirm");
        }
    }

    private StateImageButton pagePageButton(Page page, int x, int u) {
        MutableComponent text = Component.translatable("gui.immersive_furniture.tab." + page.name().toLowerCase(Locale.ROOT));
        StateImageButton button = new StateImageButton(
                TOOLS_WIDTH + (windowWidth - TOOLS_WIDTH - 26 * Page.values().length) / 2 + leftPos + x, getTopControlY(), 26, 28,
                u, 56, TEXTURE, TEXTURE_SIZE, TEXTURE_SIZE,
                b -> {
                    currentPage = page;
                    init();
                }, text);
        button.setTooltip(Tooltip.create(text));
        button.setEnabled(currentPage == page);
        return button;
    }

    private void openHelp() {
        try {
            Util.getPlatform().openUri("https://github.com/Luke100000/immersiveFurniture/wiki/Help");
        } catch (Exception e) {
            Common.logger.error(e);
        }
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        super.renderBackground(graphics, mouseX, mouseY, delta);

        // Background
        drawRectangle(graphics, leftPos, topPos, TOOLS_WIDTH, windowHeight);
        drawRectangle(graphics, leftPos + TOOLS_WIDTH, topPos, windowWidth - TOOLS_WIDTH, windowHeight);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        super.render(graphics, mouseX, mouseY, delta);

        // Recompute hash
        data.dirty();

        // Model
        graphics.enableScissor(leftPos + TOOLS_WIDTH + 3, topPos + 3, leftPos + windowWidth - 3, topPos + windowHeight - 3);
        drawModel(graphics, data, getRightPaneCenterX(), topPos + windowHeight / 2, getPreviewZoom(), camYaw, camPitch, mouseX, mouseY);
        graphics.disableScissor();

        graphics.pose().translate(0, 0, 2048.0f);

        switch (currentPage) {
            case MODEL -> modelComponent.render(graphics);
            case MATERIALS -> materialsComponent.render(graphics);
            case PARTICLES -> particlesComponent.render(graphics);
            case SOUNDS -> poundsComponent.render(graphics);
            case SETTINGS -> settingsComponent.render(graphics);
            case SPRITES -> spritesComponent.render(graphics);
        }

        renderError(graphics, topPos + windowHeight - 16);
    }

    @Override
    protected void renderError(GuiGraphics graphics, int y) {
        if (error == null) return;

        graphics.drawCenteredString(font, error, getRightPaneCenterX(), y, 0xFF5555);

        if (System.currentTimeMillis() - lastErrorTime > 5000) {
            clearError();
        }
    }

    public Vector3f quantVector(Vector3f normal, float offset, boolean quantize) {
        normal.mul(offset);

        float stepSize = quantize ? 4.0f : 1.0f;
        normal.x = (float) Math.floor(normal.x * stepSize + 0.5f) / stepSize;
        normal.y = (float) Math.floor(normal.y * stepSize + 0.5f) / stepSize;
        normal.z = (float) Math.floor(normal.z * stepSize + 0.5f) / stepSize;

        return normal;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (isRotatingView) {
            camYaw += (float) (dragX * 0.015f);
            camPitch -= (float) (dragY * 0.015f);
            return true;
        }

        if (isPanningView) {
            panCamera(dragX, dragY);
            return true;
        }

        if (draggingContext != null) {
            float offset = draggingContext.getOffset(mouseX, mouseY);
            Vector3f local = quantVector(draggingContext.direction.step(), offset, false);
            Vector3f global = quantVector(draggingContext.getNormal(), offset, hasControlDown() && !draggingContext.resize);

            for (FurnitureData.Element element : selectedElements) {
                if (!draggingContext.originalFrom.containsKey(element)) continue;

                Vector3f originalFrom = draggingContext.originalFrom.get(element);
                Vector3f originalTo = draggingContext.originalTo.get(element);

                Vector3f normal;
                Vector3f normal2;
                if (!draggingContext.resize) {
                    // Offset the object by global axis
                    normal = global;
                    normal2 = global;
                } else if (hasShiftDown()) {
                    // Offset into both directions
                    normal = local;
                    normal2 = local.negate(new Vector3f());
                } else {
                    // Offset one face, but move the object to negate the origin offset, depending on its rotation
                    float length = local.dot(draggingContext.direction.step());
                    Vector3f shift = element.getGlobalDirectionNormal(draggingContext.direction).mul(-length).add(local);
                    Vector3f o = quantVector(shift, 0.5f, true);
                    normal = new Vector3f(local).sub(o);
                    normal2 = o.negate();
                }

                if (draggingContext.direction == Direction.DOWN || draggingContext.direction == Direction.WEST || draggingContext.direction == Direction.NORTH) {
                    element.from.x = Math.min(element.to.x, originalFrom.x + normal.x);
                    element.from.y = Math.min(element.to.y, originalFrom.y + normal.y);
                    element.from.z = Math.min(element.to.z, originalFrom.z + normal.z);

                    element.to.x = Math.max(element.from.x, originalTo.x + normal2.x);
                    element.to.y = Math.max(element.from.y, originalTo.y + normal2.y);
                    element.to.z = Math.max(element.from.z, originalTo.z + normal2.z);
                } else {
                    element.to.x = Math.max(element.from.x, originalTo.x + normal.x);
                    element.to.y = Math.max(element.from.y, originalTo.y + normal.y);
                    element.to.z = Math.max(element.from.z, originalTo.z + normal.z);

                    element.from.x = Math.min(element.to.x, originalFrom.x + normal2.x);
                    element.from.y = Math.min(element.to.y, originalFrom.y + normal2.y);
                    element.from.z = Math.min(element.to.z, originalFrom.z + normal2.z);
                }

                element.sanityCheck();
            }

            if (currentPage == Page.MODEL) {
                modelComponent.update();
            }

            return true;
        }

        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if ((button == 0 || button == 1) && hoverResult != null) {
            boolean doubleClick = lastMouseX == (int) mouseX && lastMouseY == (int) mouseY;
            if (button == 0 && hasShiftDown() && selectedElements.contains(hoverResult.element)) {
                selectedElements.remove(hoverResult.element);
            } else {
                selectElement(hoverResult.element(), hasShiftDown() || (selectedElements.size() > 1 && !doubleClick));
            }

            if (currentPage == Page.MATERIALS || currentPage == Page.SOUNDS || currentPage == Page.PARTICLES || currentPage == Page.SPRITES) {
                if (isFirstElement(FurnitureData.ElementType.ELEMENT)) {
                    currentPage = Page.MATERIALS;
                } else if (isFirstElement(FurnitureData.ElementType.SOUND_EMITTER)) {
                    currentPage = Page.SOUNDS;
                } else if (isFirstElement(FurnitureData.ElementType.PARTICLE_EMITTER)) {
                    currentPage = Page.PARTICLES;
                } else if (isFirstElement(FurnitureData.ElementType.SPRITE)) {
                    currentPage = Page.SPRITES;
                }
            }

            draggingContext = new DraggingContext(hoverResult.element(), hoverResult.direction(), hoverResult.point(), mouseX, mouseY, button == 1);
            isRotatingView = false;
            isPanningView = false;
            init();
        } else if (isOverRightWindow(mouseX, mouseY)) {
            isPanningView = button == 1 || ((button == 0 || button == 2) && hasShiftDown());
            isRotatingView = !isPanningView && (button == 0 || button == 2);
        } else {
            isRotatingView = false;
            isPanningView = false;
        }

        lastMouseX = (int) mouseX;
        lastMouseY = (int) mouseY;

        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (draggingContext != null) {
            draggingContext = null;
        }
        isRotatingView = false;
        isPanningView = false;

        boolean stationaryClick = lastMouseX == (int) mouseX && lastMouseY == (int) mouseY && isOverRightWindow(mouseX, mouseY);
        if (stationaryClick) {
            if (button == 2) {
                camOffset.zero();
            } else if (button == 0 && !selectedElements.isEmpty() && hoverResult == null && !hasShiftDown()) {
                selectedElements.clear();
                init();
            }
        }

        addHistory();

        return super.mouseReleased(mouseX, mouseY, button);
    }

    private boolean isOverRightWindow(double mouseX, double mouseY) {
        return mouseX > leftPos + TOOLS_WIDTH && mouseX < leftPos + windowWidth && mouseY > topPos && mouseY < topPos + windowHeight;
    }

    public int getRightPaneCenterX() {
        return leftPos + TOOLS_WIDTH + (windowWidth - TOOLS_WIDTH) / 2;
    }

    private float getPreviewZoom() {
        float widthScale = (windowWidth - TOOLS_WIDTH) / 180.0f;
        float heightScale = windowHeight / 180.0f;
        return camZoom * Math.min(widthScale, heightScale);
    }

    private void panCamera(double dragX, double dragY) {
        // Dragging the mouse moves the focal plane 1:1 on screen, converted back into model space
        Vector3f pan = new Vector3f((float) -dragX, (float) -dragY, 0.0f).div(getPreviewZoom());
        new Quaternionf().rotateX(camPitch).rotateY(camYaw).conjugate().transform(pan);
        pan.y = -pan.y;
        camOffset.add(pan);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (isCopy(keyCode)) {
            // Copy
            copiedElements = selectedElements.stream().map(FurnitureData.Element::toTag).toList();
        } else if (isCut(keyCode)) {
            // Cut
            if (!selectedElements.isEmpty()) {
                copiedElements = selectedElements.stream().map(FurnitureData.Element::toTag).toList();
                data.elements.removeAll(selectedElements);
                selectedElements.clear();
                init();
            }
        } else if (isPaste(keyCode)) {
            // Paste
            if (!copiedElements.isEmpty()) {
                selectedElements.clear();
                for (CompoundTag copiedElement : copiedElements) {
                    FurnitureData.Element element = new FurnitureData.Element(copiedElement);
                    data.elements.add(element);
                    selectedElements.add(element);
                }
                init();
            }
        } else if (keyCode == 261) {
            // Delete
            if (!selectedElements.isEmpty() && isOverRightWindow(lastMouseX, lastMouseY)) {
                data.elements.removeAll(selectedElements);
                selectedElements.clear();
                init();
            }
        } else if (keyCode == 68 && hasControlDown() && !hasShiftDown() && !hasAltDown()) {
            // Duplicate
            modelComponent.duplicateElements();
        } else if (keyCode == 65 && hasControlDown() && !hasShiftDown() && !hasAltDown()) {
            // Select all
            selectedElements.clear();
            selectedElements.addAll(data.elements);
            init();
        } else if (keyCode == 77 && hasControlDown() && !hasShiftDown() && !hasAltDown()) {
            // Paste material
            if (!selectedElements.isEmpty() && !copiedElements.isEmpty()) {
                FurnitureData.Element element = new FurnitureData.Element(copiedElements.get(0));
                for (FurnitureData.Element selectedElement : selectedElements) {
                    selectedElement.material = new FurnitureData.Material(element.material);
                    selectedElement.color = element.color;
                    selectedElement.emission = element.emission;
                    clearBakedTextures(selectedElement);
                }
                init();
            }
        } else if (isUndo(keyCode)) {
            // Undo
            if (!history.isEmpty() && lastHistoryHash.equals(data.getHash())) {
                history.removeFirst();
            }
            if (!history.isEmpty()) {
                CompoundTag oldData = history.removeFirst();
                if (oldData != null) {
                    data = new FurnitureData(oldData);
                    DynamicAtlas.SCRATCH.invalidateKnownFurniture();
                    selectedElements.clear();
                    init();
                }
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    public static boolean isUndo(int keyCode) {
        return (keyCode == 89 || keyCode == 90) && hasControlDown() && !hasShiftDown() && !hasAltDown();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (currentPage == Page.MODEL && modelComponent.mouseScrolled(mouseX, mouseY, scrollY)) {
            return true;
        }

        if (hasShiftDown()) {
            elementShift += (int) Math.signum(scrollY);
        } else {
            camZoom = Math.max(20.0f, Math.min(120.0f, camZoom + (float) scrollY * 0.1f * camZoom));
        }

        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void mouseMoved(double mouseX, double mouseY) {
        super.mouseMoved(mouseX, mouseY);

        elementShift = 0;
    }

    final class DraggingContext {
        private final FurnitureData.Element element;
        private Direction direction;
        private boolean autoDirectionLock;
        private final Vector3f point;
        private final double x;
        private final double y;
        private final boolean resize;

        private final Map<FurnitureData.Element, Vector3f> originalFrom = new HashMap<>();
        private final Map<FurnitureData.Element, Vector3f> originalTo = new HashMap<>();

        private final boolean isFlat;

        DraggingContext(FurnitureData.Element element, Direction direction, Vector3f point, double x, double y, boolean resize) {
            this.element = element;
            this.direction = direction;
            this.point = point;
            this.x = x;
            this.y = y;
            this.resize = resize;

            for (FurnitureData.Element e : selectedElements) {
                this.originalFrom.put(e, new Vector3f(e.from));
                this.originalTo.put(e, new Vector3f(e.to));
            }

            this.isFlat = element.isFlat();
        }

        public float getOffset(double mouseX, double mouseY) {
            Vector2f drag = new Vector2f((float) (mouseX - x), (float) (mouseY - y));

            // Use the move axis rather than face for flat elements
            if ((isFlat || hasAltDown()) && drag.lengthSquared() > 2.0f) {
                Direction bestDirection = direction;
                float bestDot = 0.0f;
                for (Direction value : Direction.values()) {
                    if (autoDirectionLock && value != direction && value != direction.getOpposite()) continue;
                    float dot = Utils.screenStep(projection, point, element.getGlobalDirectionNormal(value)).dot(drag);
                    if (dot > bestDot) {
                        bestDirection = value;
                        bestDot = dot;
                    }
                }

                // TODO: Check on what side of the face the mouse initially grabbed
                direction = bestDirection;
                autoDirectionLock = true;
            }

            return Utils.dragDistance(projection, point, getNormal(), drag, getPreviewZoom() * 0.1f) * 16.0f;
        }

        private Vector3f getNormal() {
            return element.getGlobalDirectionNormal(direction);
        }
    }

    public record HoverResult(FurnitureData.Element element, Direction direction, float depth, Vector3f point) {
    }

    protected void drawModel(GuiGraphics graphics, FurnitureData data, int x, int y, float size, float yaw, float pitch, int mouseX, int mouseY) {
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, MODEL_DEPTH);
        graphics.pose().scale(size, size, size);
        graphics.pose().mulPose(new Quaternionf().rotateX(pitch).rotateY(yaw));
        graphics.pose().scale(1, -1, 1);
        graphics.pose().translate(-data.size.x / 2.0f - camOffset.x, -data.size.y / 2.0f - camOffset.y, -data.size.z / 2.0f - camOffset.z);

        PreviewLighting.Lights lights = PreviewLighting.editor(yaw, pitch);
        RenderSystem.setShaderLights(lights.light0(), lights.light1());

        // Goes on the model view stack, the GUI pose would lose the perspective
        Matrix4f perspective = Utils.perspective(x, y, MODEL_DEPTH, size * CAMERA_DISTANCE);
        graphics.flush();
        Matrix4fStack modelView = RenderSystem.getModelViewStack();
        modelView.pushMatrix();
        modelView.mul(perspective);
        RenderSystem.applyModelViewMatrix();

        // Render the model
        renderModel(graphics, data, yaw, pitch, true);

        Lighting.setupFor3DItems();

        // Render the checker plane
        graphics.pose().pushPose();
        checkerPlane(graphics, data.size.x, data.size.z);
        graphics.pose().mulPose(new Quaternionf().rotateX((float) Math.PI / 2));
        graphics.pose().translate(0, data.size.z, 0);
        graphics.pose().scale(1, 1, -1);
        if (backwardsCheckerPlane) {
            checkerPlane(graphics, data.size.x, data.size.y);
        }
        graphics.pose().popPose();

        graphics.flush();
        modelView.popMatrix();
        RenderSystem.applyModelViewMatrix();

        projection = perspective.mul(graphics.pose().last().pose(), new Matrix4f());

        graphics.pose().popPose();

        // Perform a proper raycast to get the hovered element
        List<HoverResult> results = new LinkedList<>();

        // Raycast against each element
        for (FurnitureData.Element element : data.elements) {
            if (!element.isMasked(currentState) || !isInFront(ModelUtils.getCorners(element))) continue;
            Utils.Ray ray = Utils.inverseTransformRay(mouseX, mouseY, MODEL_DEPTH, projection, element);

            Utils.RaycastResult raycastResult = Utils.raycast(ray, element);
            if (raycastResult != null) {
                // The hit is in the unrotated space of the element
                Vector3f point = new Vector3f(raycastResult.intersection()).mul(16.0f);
                ModelUtils.applyElementRotation(point, element.getRotation());
                results.add(new HoverResult(element, raycastResult.face(), raycastResult.distance(), point.div(16.0f)));
            }
        }

        if (results.isEmpty() || !isOverRightWindow(mouseX, mouseY)) {
            hoverResult = null;
        } else {
            results.sort((a, b) -> Float.compare(b.depth, a.depth));

            int index = 0;
            if (!selectedElements.isEmpty() && !(hasShiftDown() && selectedElements.size() > 1)) {
                for (int i = 0; i < results.size(); i++) {
                    if (selectedElements.contains(results.get(i).element())) {
                        index = i;
                        break;
                    }
                }
            }

            hoverResult = results.get(Math.floorMod(index + elementShift, results.size()));

            // Highlight the hovered element
            float selectionWidth = selectedElements.contains(hoverResult.element()) ? 1.25f : 1.0f;
            drawSelection(graphics, hoverResult.element(), projection, selectionWidth, false);
        }

        graphics.flush();

        // Highlight the selected element
        for (FurnitureData.Element selectedElement : selectedElements) {
            drawSelection(graphics, selectedElement, projection, 0.6f, true);
        }

        // Highlight all non-solid elements
        for (FurnitureData.Element element : data.elements) {
            if (element.isMasked(currentState) && element.type != FurnitureData.ElementType.ELEMENT && element.type != FurnitureData.ElementType.SPRITE) {
                drawSelection(graphics, element, projection, 0.4f, true);
            }
        }

        drawActiveAxis(graphics);

        // Draw the remaining outlines now
        graphics.flush();
    }

    // Anything behind the camera would show up mirrored
    private boolean isInFront(Vector3f... positions) {
        for (Vector3f position : positions) {
            Vector4f projected = projection.transform(new Vector4f(new Vector3f(position).div(16.0f), 1.0f));
            if (projected.w < 0.1f) return false;
        }
        return true;
    }

    // The drag axis while dragging, otherwise a fainter rotation axis
    private void drawActiveAxis(GuiGraphics graphics) {
        if (draggingContext != null) {
            drawAxis(graphics, List.of(draggingContext.element), draggingContext.getNormal(), 1.0f);
        } else if (currentPage == Page.MODEL && !selectedElements.isEmpty()) {
            FurnitureData.Element first = selectedElements.get(0);
            // Groups turn around a global axis, a single element around its own tilted one
            Vector3f direction = selectedElements.size() > 1
                    ? new Vector3f().setComponent(first.axis.ordinal(), 1.0f)
                    : ModelUtils.getRotationAxis(first.rotation, first.axis);
            drawAxis(graphics, selectedElements, direction, 0.5f);
        }
    }

    private void drawAxis(GuiGraphics graphics, List<FurnitureData.Element> elements, Vector3f direction, float alpha) {
        Vector3f center = new Vector3f();
        elements.forEach(e -> center.add(e.getCenter()));
        center.div(elements.size());

        // Long enough to stick out of all elements
        float radius = 0.0f;
        for (FurnitureData.Element element : elements) {
            radius = Math.max(radius, center.distance(element.getCenter()) + element.from.distance(element.to) / 2.0f);
        }
        Vector3f half = new Vector3f(direction).mul(radius + 4.0f);

        Vector3f from = new Vector3f(center).sub(half);
        Vector3f to = new Vector3f(center).add(half);

        // Flush the outlines first, so only the axis draws through the model
        graphics.bufferSource().endBatch();
        if (isInFront(from, to)) {
            Vector3f start = projection.transformProject(from.div(16.0f));
            Vector3f end = projection.transformProject(to.div(16.0f));
            line(graphics, start.x, start.y, start.z, end.x, end.y, end.z, 0.75f, true, 0.37f, 0.54f, 0.85f, alpha);
        }
        graphics.flush();
    }

    void checkerPlane(GuiGraphics graphics, float w, float h) {
        RenderSystem.setShaderTexture(0, TEXTURE_CHECKERPLANE);
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        Matrix4f matrix4f = graphics.pose().last().pose();
        BufferBuilder builder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        builder.addVertex(matrix4f, 0.0f, 0.001f, 0.0f).setUv(0.0f, 0.0f).setColor(1.0f, 1.0f, 1.0f, 0.5f);
        builder.addVertex(matrix4f, 0.0f, 0.001f, h).setUv(0.0f, h / 8.0f).setColor(1.0f, 1.0f, 1.0f, 0.5f);
        builder.addVertex(matrix4f, w, 0.001f, h).setUv(w / 8.0f, h / 8.0f).setColor(1.0f, 1.0f, 1.0f, 0.5f);
        builder.addVertex(matrix4f, w, 0.001f, 0.0f).setUv(w / 8.0f, 0.0f).setColor(1.0f, 1.0f, 1.0f, 0.5f);
        BufferUploader.drawWithShader(builder.buildOrThrow());
        RenderSystem.disableBlend();
        RenderSystem.enableCull();
    }

    void drawSelection(GuiGraphics graphics, FurnitureData.Element element, Matrix4f pose, float width, boolean overlay) {
        if (!isInFront(ModelUtils.getCorners(element))) return;

        float[] fs = ClientModelUtils.getShapeData(element);
        for (Direction facing : Direction.values()) {
            Vector3f[] vertices = ClientModelUtils.getVertices(element, facing, fs, pose);
            for (int i = 0; i < 4; i++) {
                Vector3f vertex = vertices[i];
                Vector3f nextVertex = vertices[(i + 1) % 4];
                float adjustedWidth = element.type == FurnitureData.ElementType.PLAYER_POSE && facing == Direction.NORTH ? (1.5f + width * 0.5f) : width;
                line(graphics, vertex.x(), vertex.y(), vertex.z(), nextVertex.x(), nextVertex.y(), nextVertex.z(), adjustedWidth, overlay, 0.0f, 0.0f, 0.0f, 1.0f);
            }
        }
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    public void addHistory() {
        String hash = data.getHash();
        if (!lastHistoryHash.equals(hash)) {
            for (FurnitureData.Element element : data.elements) {
                if (element.type == FurnitureData.ElementType.ELEMENT && !element.bakedTextures.matchesSize(element.getSize())) {
                    clearBakedTextures(element);
                }
            }
            lastHistoryHash = hash;
            if (history.size() >= MAX_HISTORY_SIZE) {
                history.removeLast();
            }
            history.addFirst(data.toTag());

            // Autosave functionality
            int autosaveInterval = Config.getInstance().autosaveInterval;
            if (autosaveInterval >= 0) {
                long currentTime = System.currentTimeMillis();
                if (currentTime - lastAutosaveTime > autosaveInterval * 1000L) {
                    FurnitureData snapshot;
                    try (var ignored = DynamicAtlas.SCRATCH.bakeLock.acquire()) {
                        snapshot = new FurnitureData(data.toTag());
                    }
                    settingsComponent.finish(snapshot);
                    FurnitureDataManager.save(snapshot, ResourceLocation.fromNamespaceAndPath("local", "autosave"));
                    lastAutosaveTime = currentTime;
                }
            }
        }
    }

    public Optional<FurnitureData.Element> getFirstElement() {
        return selectedElements.isEmpty()
                ? Optional.empty()
                : Optional.of(selectedElements.get(0));
    }

    public boolean isFirstElement(FurnitureData.ElementType type) {
        return getFirstElement().filter(e -> e.type == type).isPresent();
    }

    public void selectElement(FurnitureData.Element element, boolean add) {
        if (!add) {
            selectedElements.clear();
        }
        if (!selectedElements.contains(element)) {
            selectedElements.add(element);
        }
    }
}
