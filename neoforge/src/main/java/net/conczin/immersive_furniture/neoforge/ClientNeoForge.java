package net.conczin.immersive_furniture.neoforge;

import net.conczin.immersive_furniture.Client;
import net.conczin.immersive_furniture.Common;
import net.conczin.immersive_furniture.block.entity.BlockEntityTypes;
import net.conczin.immersive_furniture.client.gui.FurnitureGuiRenderState;
import net.conczin.immersive_furniture.client.gui.FurnitureGuiRenderer;
import net.conczin.immersive_furniture.client.model.FurnitureBakedModelWrapper;
import net.conczin.immersive_furniture.client.renderer.FurnitureBlockEntityRenderer;
import net.conczin.immersive_furniture.client.renderer.FurnitureOutlineRenderer;
import net.conczin.immersive_furniture.client.renderer.FurnitureSpecialModelRenderer;
import net.conczin.immersive_furniture.client.renderer.SittingEntityRenderer;
import net.conczin.immersive_furniture.data.FurnitureDataManager;
import net.conczin.immersive_furniture.entity.Entities;
import net.conczin.immersive_furniture.neoforge.client.NeoForgeFurnitureBakedModelWrapper;
import net.conczin.immersive_furniture.network.Network;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ExtractBlockOutlineRenderStateEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RegisterPictureInPictureRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterSpecialModelRendererEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.concurrent.CompletableFuture;

@Mod(value = Common.MOD_ID, dist = Dist.CLIENT)
@EventBusSubscriber(modid = Common.MOD_ID, value = Dist.CLIENT)
public final class ClientNeoForge {
    public ClientNeoForge() {
        Network.registerClientSender(ClientPacketDistributor::sendToServer);
    }

    @SubscribeEvent
    public static void onEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(BlockEntityTypes.FURNITURE, FurnitureBlockEntityRenderer::new);
        event.registerEntityRenderer(Entities.SITTING, SittingEntityRenderer::new);
    }

    @SubscribeEvent
    public static void onSpecialModelRenderers(RegisterSpecialModelRendererEvent event) {
        event.register(Common.locate("furniture"), FurnitureSpecialModelRenderer.Unbaked.MAP_CODEC);
    }

    @SubscribeEvent
    public static void onPictureInPictureRenderers(RegisterPictureInPictureRenderersEvent event) {
        event.register(FurnitureGuiRenderState.class, FurnitureGuiRenderer::new);
    }

    @SubscribeEvent
    public static void onRegisterClientCommands(RegisterClientCommandsEvent event) {
        Client.registerCommands(event.getDispatcher());
    }

    @SubscribeEvent
    public static void onExtractBlockOutline(ExtractBlockOutlineRenderStateEvent event) {
        event.addCustomRenderer((state, bufferSource, poseStack, translucentPass, levelRenderState) -> {
            // Called in both passes, vanilla only draws in the matching one
            if (translucentPass != state.isTranslucent()) return false;
            if (!FurnitureOutlineRenderer.render(poseStack, bufferSource, levelRenderState)) return false;

            bufferSource.endLastBatch();
            return true;
        });
    }

    @SubscribeEvent
    public static void onClientConnected(ClientPlayerNetworkEvent.LoggingIn event) {
        if (!Minecraft.getInstance().isLocalServer()) {
            FurnitureDataManager.setWorldRoot();
        }
    }

    @SubscribeEvent
    public static void onReload(AddClientReloadListenersEvent event) {
        event.addListener(
                Common.locate("on_level_load"),
                (sharedState, taskExecutor, preparationBarrier, reloadExecutor) ->
                        CompletableFuture.supplyAsync(() -> null, taskExecutor)
                                .thenCompose(preparationBarrier::wait)
                                .thenRunAsync(Client::onResourceReload, reloadExecutor)
        );
    }

    static {
        FurnitureBakedModelWrapper.model = new NeoForgeFurnitureBakedModelWrapper();
    }
}
