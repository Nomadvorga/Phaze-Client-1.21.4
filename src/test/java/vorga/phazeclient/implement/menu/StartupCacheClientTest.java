package vorga.phazeclient.implement.menu;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.SplashOverlay;
import net.minecraft.resource.ResourceReload;
import vorga.phazeclient.api.feature.module.ModuleCategory;
import vorga.phazeclient.api.system.cache.ClientAssetCache;
import vorga.phazeclient.implement.menu.loading.StartupPreloader;

import java.nio.file.Files;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

import static org.lwjgl.opengl.GL11C.*;

public final class StartupCacheClientTest implements FabricClientGameTest {
    private static int checks;

    @Override
    public void runTest(ClientGameTestContext context) {
        context.waitFor(client -> client.getOverlay() == null);
        var saved = context.computeOnClient(client -> client.currentScreen);
        var cache = ClientAssetCache.get();
        context.runOnClient(client -> {
            check(StartupPreloader.isComplete(), "preloading finishes before the main menu is released");
            check(StartupPreloader.failures() == 0, "all startup preparation stages succeeded");
            check(StartupPreloader.timings().keySet().containsAll(Set.of("Font Loading", "Icon Loading",
                    "Module Loading", "Panorama Loading", "GUI Loading", "Cache Finalizing")), "real preparation phases ran");
            check(StartupPreloader.warmedCategories().containsAll(Set.of(ModuleCategory.ALL, ModuleCategory.HUD,
                    ModuleCategory.UTILITIES, ModuleCategory.OTHER)), "all four categories were rendered before the first open");
            check(cache.directory().endsWith(java.nio.file.Path.of("Phaze", "cache")), "cache is inside the game folder");
            if (Boolean.getBoolean("phaze.startupCache.expectWarm")) {
                check(cache.hits() >= 8, "repeat launch restores fonts, atlas pixels and module order");
                check(cache.writes() == 0, "unchanged launch does not rewrite cached assets");
            } else check(cache.writes() >= 8, "cold launch builds the compact asset cache");
            var panorama = MenuPanoramaRegistry.findById("custom:startup-check.zip");
            check(panorama.isCustom() && panorama.hasPreviewTexture(), "local panorama preview is ready");
            try {
                var field = panorama.getClass().getDeclaredField("facesLoaded");
                field.setAccessible(true);
                check(field.getBoolean(panorama), "all six panorama faces were uploaded before opening GUI");
            } catch (ReflectiveOperationException error) { throw new AssertionError(error); }
            MenuScreen.INSTANCE.openGui();
            check(MenuScreen.INSTANCE.getAnimation().getOutputFloat() < 0.25F,
                    "first opening starts its animation after startup warmup");
        });
        context.waitFor(client -> MenuScreen.INSTANCE.getAnimation().getOutputFloat() > 0.1F);
        context.runOnClient(client -> check(MenuScreen.INSTANCE.getAnimation().getOutputFloat() < 1.0F,
                "first opening has intermediate animation frames"));
        context.waitFor(client -> MenuScreen.INSTANCE.getAnimation().isDone());
        context.runOnClient(client -> {
            long reads = cache.hits() + cache.misses();
            long begin = System.nanoTime();
            var draw = new DrawContext(client, client.getBufferBuilders().getEntityVertexConsumers());
            MenuScreen.INSTANCE.render(draw, -10000, -10000, 0);
            draw.draw();
            glFinish();
            check(cache.hits() + cache.misses() == reads, "first GUI open needs no new asset preparation");
            check(glGetError() == GL_NO_ERROR, "prewarmed GUI renders without GL errors");
            System.out.println("[Phaze startup check] first GUI open+draw+GPU drain ms=" + (System.nanoTime() - begin) / 1_000_000.0
                    + "; hits=" + cache.hits() + "; misses=" + cache.misses() + "; writes=" + cache.writes());
            for (ModuleCategory category : new ModuleCategory[]{ModuleCategory.HUD, ModuleCategory.UTILITIES,
                    ModuleCategory.OTHER, ModuleCategory.ALL}) {
                long switchBegin = System.nanoTime();
                MenuScreen.INSTANCE.setCategory(category);
                MenuScreen.INSTANCE.render(draw, -10000, -10000, 0);
                draw.draw();
                glFinish();
                check(cache.hits() + cache.misses() == reads, "first category switch needs no asset parsing: " + category);
                check(glGetError() == GL_NO_ERROR, "first category switch renders cleanly: " + category);
                System.out.println("[Phaze startup check] first category " + category + " draw+GPU drain ms="
                        + (System.nanoTime() - switchBegin) / 1_000_000.0);
            }
        });
        context.takeScreenshot("startup-prewarmed-first-gui");
        context.runOnClient(client -> {
            client.setScreen(saved);
            MenuScreen.INSTANCE.openGui();
            check(MenuScreen.INSTANCE.getAnimation().getOutputFloat() < 0.25F,
                    "reopening starts a fresh animation too");
            client.setScreen(saved);
        });

        if (Boolean.getBoolean("phaze.startupCache.dashCompat")) {
            // Wait through the game's test scheduler, keeping the render thread available to the cache writer.
            context.waitFor(client -> dashCacheSaved());
            check(dashCacheSaved(), "DashLoader's vanilla completion hook finishes saving its metadata");
            System.out.println("Startup/DashLoader compatibility checks passed: " + checks);
            return;
        }

        // Exercise the same generation reset with both custom and vanilla loading screens.
        boolean customLoading = MenuUiSettings.isCustomLoadingScreenEnabled();
        try {
            for (boolean custom : new boolean[]{true, false}) {
                AtomicInteger callbacks = new AtomicInteger();
                int generation = StartupPreloader.generation();
                context.runOnClient(client -> {
                    MenuUiSettings.syncCustomLoadingScreenEnabled(custom);
                    StartupPreloader.invalidate();
                    check(!StartupPreloader.isComplete() && StartupPreloader.generation() == generation + 1,
                            "resource changes invalidate in-memory preparation");
                    ResourceReload complete = new ResourceReload() {
                        public CompletableFuture<?> whenComplete() { return CompletableFuture.completedFuture(null); }
                        public float getProgress() { return 1; }
                        public boolean isComplete() { return true; }
                        public void throwException() { }
                    };
                    client.setOverlay(new SplashOverlay(client, complete, failure -> {
                        check(failure.isEmpty(), "preparation reload succeeds");
                        callbacks.incrementAndGet();
                    }, false));
                });
                context.waitFor(client -> client.getOverlay() == null);
                context.runOnClient(client -> {
                    check(StartupPreloader.isComplete() && StartupPreloader.failures() == 0,
                            "reload generation is prewarmed with custom loading " + custom);
                    check(callbacks.get() == 1, "preparation keeps exactly one reload completion callback");
                    client.setScreen(saved);
                });
            }
        } finally {
            context.runOnClient(client -> MenuUiSettings.syncCustomLoadingScreenEnabled(customLoading));
        }
        try (var paths = Files.walk(cache.directory())) {
            long size = paths.filter(Files::isRegularFile).mapToLong(path -> {
                try { return Files.size(path); } catch (java.io.IOException error) { throw new RuntimeException(error); }
            }).sum();
            check(size <= vorga.phazeclient.api.system.cache.StartupCache.DEFAULT_BUDGET, "complete disk cache stays bounded");
            System.out.println("[Phaze startup check] cache bytes=" + size);
        } catch (java.io.IOException error) { throw new AssertionError(error); }
        System.out.println("Startup cache client checks passed: " + checks);
    }

    private static void check(boolean result, String message) {
        if (!result) throw new AssertionError(message);
        checks++;
    }

    private static boolean dashCacheSaved() {
        try {
            Object cache = Class.forName("dev.notalpha.dashloader.client.DashLoaderClient").getField("CACHE").get(null);
            var directory = (java.nio.file.Path) cache.getClass().getMethod("getDir").invoke(cache);
            Object status = cache.getClass().getMethod("getStatus").invoke(cache);
            return status.toString().equals("IDLE") && Files.isRegularFile(directory.resolve("metadata.bin"));
        } catch (ReflectiveOperationException error) {
            throw new AssertionError(error);
        }
    }
}
