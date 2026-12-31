package net.conczin.immersive_furniture;

import net.conczin.immersive_furniture.network.ClientHandler;
import net.minecraft.resources.ResourceLocation;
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

    public static Logger logger = LogManager.getLogger(MOD_ID);

    public static int delayedRendersChecks = 0;
    public static int delayedRenders = 0;
    public static int entityRendersTotal = 0;
    public static int entityRendersTotalLast = 0;
    public static int entityRenders = 0;
    public static int entityRendersLast = 0;

    public static ResourceLocation locate(String path) {
        return new ResourceLocation(MOD_ID, path);
    }

    public interface RegisterHelper<T> {
        void register(ResourceLocation name, T value);
    }
}
