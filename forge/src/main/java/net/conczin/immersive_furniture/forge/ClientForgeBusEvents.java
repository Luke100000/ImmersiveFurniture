package net.conczin.immersive_furniture.forge;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.conczin.immersive_furniture.Client;
import net.conczin.immersive_furniture.Common;
import net.conczin.immersive_furniture.client.renderer.FurnitureOutlineRenderer;
import net.conczin.immersive_furniture.data.FurnitureDataManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderHighlightEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;


@Mod.EventBusSubscriber(modid = Common.MOD_ID, value = Dist.CLIENT)
public class ClientForgeBusEvents {
    public static boolean firstLoad = true;

    @SubscribeEvent
    public static void onClientStart(TickEvent.ClientTickEvent event) {
        //forge decided to be funny and won't trigger the client load event
        if (firstLoad) {
            Client.postLoad();
            firstLoad = false;
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent event) {
        if (event.type == TickEvent.Type.CLIENT && event.phase == TickEvent.Phase.START) {
            Client.tick();
        }
    }

    private static boolean warned = false;

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level != null && mc.player != null && !warned) {
                warned = true;
                ModList modList = ModList.get();

                if (!modList.isLoaded("ferritecore")) {
                    Client.dependencyWarn(mc.player, "ferritecore");
                }

                if (!modList.isLoaded("packetfixer")) {
                    Client.dependencyWarn(mc.player, "packetfixer");
                }
            }
        }
    }

    @SubscribeEvent
    public static void onBlockHighlight(RenderHighlightEvent.Block event) {
        ClientLevel level = Minecraft.getInstance().level;
        BlockPos pos = event.getTarget().getBlockPos();
        if (level == null) return;

        // Forge fires this before vanilla decides whether there is anything to outline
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
}
