package net.conczin.immersive_furniture.mixin.client;

import net.conczin.immersive_furniture.Client;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.ClickEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Screen.class)
public class ScreenMixin {
    @Inject(method = "defaultHandleGameClickEvent", at = @At("HEAD"), cancellable = true)
    private static void immersiveFurniture$handleClickEvent(ClickEvent event, Minecraft minecraft, Screen activeScreen, CallbackInfo ci) {
        if (event instanceof ClickEvent.RunCommand(String command)) {
            if (Client.ATLAS_REFRESH_COMMAND.equals(command)) {
                Client.refreshAtlas();
                ci.cancel();
            } else if (Client.ATLAS_INCREASE_COMMAND.equals(command)) {
                Client.increaseAtlasSize();
                ci.cancel();
            }
        }
    }
}
