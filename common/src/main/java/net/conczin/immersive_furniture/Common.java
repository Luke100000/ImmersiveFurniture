package net.conczin.immersive_furniture;

import net.conczin.immersive_furniture.network.ClientHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

public final class Common {
    public static final String MOD_ID = "immersive_furniture";

    public static String modVersion = "unknown";
    public static String loader = "unknown";

    public static final Executor EXECUTOR =
            Executors.newSingleThreadExecutor(r -> {
                Thread t = new Thread(r);
                t.setDaemon(true);
                t.setPriority(Thread.MIN_PRIORITY);
                return t;
            });

    public static ClientHandler clientHandler = new ClientHandler() {
    };

    // Protection mods veto through the loader's left-click event, which the mallet's own packet would skip
    public static LeftClickCheck leftClickCheck = (player, pos, face) -> true;

    public static Logger logger = LogManager.getLogger(MOD_ID);

    public static int delayedRendersChecks = 0;
    public static int delayedRenders = 0;
    public static int entityRendersTotal = 0;
    public static int entityRendersTotalLast = 0;
    public static int entityRenders = 0;
    public static int entityRendersLast = 0;

    public static ResourceLocation locate(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    public interface LeftClickCheck {
        boolean isAllowed(ServerPlayer player, BlockPos pos, Direction face);
    }

    public interface RegisterHelper<T> {
        void register(ResourceLocation name, T value);
    }
}
