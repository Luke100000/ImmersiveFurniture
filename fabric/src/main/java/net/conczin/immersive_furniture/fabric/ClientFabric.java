package net.conczin.immersive_furniture.fabric;

import net.conczin.immersive_furniture.Client;
import net.conczin.immersive_furniture.Common;
import net.conczin.immersive_furniture.block.entity.BlockEntityTypes;
import net.conczin.immersive_furniture.client.gui.FurnitureGuiRenderer;
import net.conczin.immersive_furniture.client.model.FurnitureBakedModelWrapper;
import net.conczin.immersive_furniture.client.renderer.FurnitureBlockEntityRenderer;
import net.conczin.immersive_furniture.client.renderer.FurnitureOutlineRenderer;
import net.conczin.immersive_furniture.client.renderer.FurnitureSpecialModelRenderer;
import net.conczin.immersive_furniture.client.renderer.SittingEntityRenderer;
import net.conczin.immersive_furniture.data.FurnitureDataManager;
import net.conczin.immersive_furniture.entity.Entities;
import net.conczin.immersive_furniture.fabric.client.FabricFurnitureBakedModelWrapper;
import net.conczin.immersive_furniture.mixin.client.SpecialModelRenderersAccessor;
import net.conczin.immersive_furniture.network.Network;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.PictureInPictureRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.server.packs.PackType;

import java.util.concurrent.CompletableFuture;

public final class ClientFabric implements ClientModInitializer {
    private static boolean warned = false;

    @Override
    public void onInitializeClient() {
        Network.registerClientSender(ClientPlayNetworking::send);

        ClientLifecycleEvents.CLIENT_STARTED.register(event -> Client.postLoad());
        ClientTickEvents.START_CLIENT_TICK.register(event -> Client.tick());

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.level != null && client.player != null && !warned) {
                warned = true;

                if (!FabricLoader.getInstance().isModLoaded("ferritecore")) {
                    Client.dependencyWarn(client.player, "ferritecore");
                }

                if (!FabricLoader.getInstance().isModLoaded("packetfixer")) {
                    Client.dependencyWarn(client.player, "packetfixer");
                }
            }
        });

        ResourceLoader.get(PackType.CLIENT_RESOURCES).registerReloadListener(
                Common.locate("on_level_load"),
                (sharedState, taskExecutor, preparationBarrier, reloadExecutor) ->
                        CompletableFuture.supplyAsync(() -> null, taskExecutor)
                                .thenCompose(preparationBarrier::wait)
                                .thenRunAsync(Client::onResourceReload, reloadExecutor)
        );

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            if (!client.isLocalServer()) {
                FurnitureDataManager.setWorldRoot();
            }
        });

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> Client.registerCommands(dispatcher));

        LevelRenderEvents.BEFORE_BLOCK_OUTLINE.register((context, outline) -> !FurnitureOutlineRenderer.render(
                context.poseStack(), context.bufferSource(), context.levelState()));

        BlockEntityRenderers.register(BlockEntityTypes.FURNITURE, FurnitureBlockEntityRenderer::new);
        EntityRenderers.register(Entities.SITTING, SittingEntityRenderer::new);
        SpecialModelRenderersAccessor.getIdMapper().put(Common.locate("furniture"), FurnitureSpecialModelRenderer.Unbaked.MAP_CODEC);
        PictureInPictureRendererRegistry.register(ctx -> new FurnitureGuiRenderer(ctx.bufferSource()));
    }

    static {
        FurnitureBakedModelWrapper.model = new FabricFurnitureBakedModelWrapper();
    }
}
