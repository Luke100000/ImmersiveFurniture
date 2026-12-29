package net.conczin.immersive_furniture.client.gui.components;

import net.conczin.immersive_furniture.client.gui.ArtisansWorkstationEditorScreen;
import net.conczin.immersive_furniture.client.gui.widgets.BoundedIntSliderButton;
import net.conczin.immersive_furniture.client.gui.widgets.HSVColorPicker;
import net.conczin.immersive_furniture.data.FurnitureData;

import java.util.function.ObjIntConsumer;
import java.util.function.ToDoubleFunction;

public class EffectsComponent extends ScreenComponent {
    public EffectsComponent(ArtisansWorkstationEditorScreen screen) {
        super(screen);
    }

    @Override
    public void init(int leftPos, int topPos, int width, int height) {
        super.init(leftPos, topPos, width, height);

        FurnitureData.Element firstElement = screen.getFirstElement().orElse(null);
        if (firstElement == null) return;

        int y = topPos + 6;
        y = initLightGUI(screen, leftPos, y, width);

        if (firstElement.type == FurnitureData.ElementType.SPRITE) {
            HSVColorPicker colorSelector = new HSVColorPicker(leftPos + 6, y, width - 12, 60, firstElement.color,
                    c -> screen.selectedElements.forEach(e -> e.color = c));
            colorSelector.getWidgets().forEach(screen::addRenderableWidget);
            y += 66;
        }

        // Emission
        BoundedIntSliderButton emissionSlider = new BoundedIntSliderButton(leftPos + 6, y, width - 12, 20,
                "gui.immersive_furniture.emission",
                firstElement.emission, 0, 15);
        emissionSlider.setCallback(i -> screen.selectedElements.forEach(e -> e.emission = i));
        screen.addRenderableWidget(emissionSlider);
    }

    public int initLightGUI(ArtisansWorkstationEditorScreen screen, int x, int y, int width) {
        FurnitureData.Element firstElement = screen.getFirstElement().orElse(null);
        if (firstElement == null) return y;
        if (firstElement.type != FurnitureData.ElementType.ELEMENT) return y;

        y = addEffectSlider(x, y, width, "gui.immersive_furniture.roundness", firstElement, e -> e.roundness, (e, v) -> e.roundness = v);
        y = addEffectSlider(x, y, width, "gui.immersive_furniture.brightness", firstElement, e -> e.brightness, (e, v) -> e.brightness = v);
        y = addEffectSlider(x, y, width, "gui.immersive_furniture.contrast", firstElement, e -> e.contrast, (e, v) -> e.contrast = v);
        y = addEffectSlider(x, y, width, "gui.immersive_furniture.hue", firstElement, e -> e.hue, (e, v) -> e.hue = v);
        y = addEffectSlider(x, y, width, "gui.immersive_furniture.saturation", firstElement, e -> e.saturation, (e, v) -> e.saturation = v);
        y = addEffectSlider(x, y, width, "gui.immersive_furniture.value", firstElement, e -> e.value, (e, v) -> e.value = v);

        return y;
    }

    private int addEffectSlider(
            int x, int y, int width, String key,
            FurnitureData.Element first,
            ToDoubleFunction<FurnitureData.LightMaterialEffect> getter,
            ObjIntConsumer<FurnitureData.LightMaterialEffect> setter
    ) {
        BoundedIntSliderButton slider = new BoundedIntSliderButton(
                x + 6, y, width - 12, 20, key,
                (int) getter.applyAsDouble(first.material.lightEffect), -100, 100
        );
        slider.setCallback(value -> {
            for (FurnitureData.Element element : screen.selectedElements) {
                if (getter.applyAsDouble(element.material.lightEffect) != value) {
                    setter.accept(element.material.lightEffect, value);
                    screen.clearBakedTextures(element);
                }
            }
        });
        screen.addRenderableWidget(slider);
        return y + 22;
    }
}
