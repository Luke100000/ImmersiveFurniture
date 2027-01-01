package net.conczin.immersive_furniture.neoforge;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.conczin.immersive_furniture.Client;
import net.conczin.immersive_furniture.Common;
import net.conczin.immersive_furniture.block.entity.BlockEntityTypes;
import net.conczin.immersive_furniture.client.model.FurnitureBakedModelWrapper;
import net.conczin.immersive_furniture.client.renderer.FurnitureBlockEntityRenderer;
import net.conczin.immersive_furniture.client.renderer.FurnitureOutlineRenderer;
import net.conczin.immersive_furniture.client.renderer.SittingEntityRenderer;
import net.conczin.immersive_furniture.data.FurnitureDataManager;
import net.conczin.immersive_furniture.entity.Entities;
import net.conczin.immersive_furniture.neoforge.client.NeoForgeFurnitureBakedModelWrapper;
import net.conczin.immersive_furniture.network.Network;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.concurrent.CompletableFuture;

@Mod(value = Common.MOD_ID, dist = Dist.CLIENT)
@EventBusSubscriber(modid = Common.MOD_ID, value = Dist.CLIENT)
public final class ClientNeoForge {
    @SubscribeEvent
    public static void onEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(BlockEntityTypes.FURNITURE, FurnitureBlockEntityRenderer::new);
        event.registerEntityRenderer(Entities.SITTING, SittingEntityRenderer::new);
    }

    @SubscribeEvent
    public static void registerNetwork(final RegisterPayloadHandlersEvent event) {
        Network.registerClientSender(PacketDistributor::sendToServer);
    }

    @SubscribeEvent
    public static void onRegisterClientCommands(RegisterClientCommandsEvent event) {
        Client.registerCommands(event.getDispatcher());
    }

    @SubscribeEvent
    public static void onBlockHighlight(RenderHighlightEvent.Block event) {
        ClientLevel level = Minecraft.getInstance().level;
        BlockPos pos = event.getTarget().getBlockPos();
        if (level == null) return;

        // NeoForge fires this before vanilla decides whether there is anything to outline
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || !level.getWorldBorder().isWithinBounds(pos)) return;

        Vec3 camera = event.getCamera().getPosition();
        VertexConsumer consumer = event.getMultiBufferSource().getBuffer(RenderType.lines());
        if (FurnitureOutlineRenderer.render(event.getPoseStack(), consumer, event.getCamera().getEntity(), pos, state,
                camera.x, camera.y, camera.z)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onClientConnected(ClientPlayerNetworkEvent.LoggingIn event) {
        if (!Minecraft.getInstance().isLocalServer()) {
            FurnitureDataManager.setWorldRoot();
        }
    }

    @SubscribeEvent
    public static void onReload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((preparationBarrier, resourceManager, profilerFiller, profilerFiller1, backgroundExecutor, gameExecutor)
                -> CompletableFuture.supplyAsync(() -> null, backgroundExecutor)
                .thenCompose(preparationBarrier::wait)
                .thenRunAsync(Client::onResourceReload, gameExecutor));
    }

    static {
        FurnitureBakedModelWrapper.model = new NeoForgeFurnitureBakedModelWrapper();
    }
}
