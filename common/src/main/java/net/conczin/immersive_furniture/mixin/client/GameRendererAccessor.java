package net.conczin.immersive_furniture.mixin.client;

import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(GameRenderer.class)
public interface GameRendererAccessor {
    @Accessor("useUiLightmap")
    boolean immersiveFurniture$useUiLightmap();

    @Accessor("useUiLightmap")
    void immersiveFurniture$setUseUiLightmap(boolean value);
}
