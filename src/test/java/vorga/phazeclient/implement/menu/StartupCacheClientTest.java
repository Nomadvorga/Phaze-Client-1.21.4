package vorga.phazeclient.implement.menu;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.SplashOverlay;
import net.minecraft.client.gui.screen.world.WorldCreator;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.resource.ResourceReload;
import net.minecraft.util.Identifier;
import net.minecraft.world.Difficulty;
import vorga.phazeclient.api.feature.module.ModuleCategory;
import vorga.phazeclient.api.system.cache.ClientAssetCache;
import vorga.phazeclient.implement.menu.loading.StartupPreloader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.lwjgl.opengl.GL11C.*;

public final class StartupCacheClientTest implements FabricClientGameTest {
    private static int checks;

    @Override
    public void runTest(ClientGameTestContext context) {
        context.waitFor(client -> client.getOverlay() == null);
        verifyTextureLifetime(context);
        var saved = context.computeOnClient(client -> client.currentScreen);
        var cache = ClientAssetCache.get();
        context.runOnClient(client -> {
            check(StartupPreloader.isComplete(), "preloading finishes before the main menu is released");
            check(StartupPreloader.failures() == 0, "all startup preparation stages succeeded");
            check(StartupPreloader.generation() == 1, "preparation has run once for this process");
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
            long pixelBytes = 0;
            int previousTexture = glGetInteger(GL_TEXTURE_BINDING_2D);
            try {
                for (PanoramaState texture : panoramaTextures()) {
                    check(texture.image() == null, "decoded panorama pixels are released: " + texture.id());
                    check(glIsTexture(texture.glId()), "prewarmed panorama stays on the GPU: " + texture.id());
                    texture.texture().bindTexture();
                    int width = glGetTexLevelParameteri(GL_TEXTURE_2D, 0, GL_TEXTURE_WIDTH);
                    int height = glGetTexLevelParameteri(GL_TEXTURE_2D, 0, GL_TEXTURE_HEIGHT);
                    check(width > 0 && height > 0, "panorama keeps its GPU dimensions: " + texture.id());
                    pixelBytes += (long) width * height * 4;
                }
            } finally {
                com.mojang.blaze3d.systems.RenderSystem.bindTexture(previousTexture);
            }
            System.out.println("[Phaze startup check] panorama pixel bytes resident on GPU, not retained on CPU=" + pixelBytes);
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
            verifyWorldReloads(context);
            System.out.println("Startup/DashLoader compatibility checks passed: " + checks);
            return;
        }

        // Later overlays must keep vanilla's lifecycle and never restart process-wide preparation.
        boolean customLoading = MenuUiSettings.isCustomLoadingScreenEnabled();
        try {
            for (boolean custom : new boolean[]{true, false}) {
                AtomicInteger callbacks = new AtomicInteger();
                int generation = StartupPreloader.generation();
                context.runOnClient(client -> {
                    MenuUiSettings.syncCustomLoadingScreenEnabled(custom);
                    check(StartupPreloader.isComplete() && StartupPreloader.generation() == generation,
                            "later loading screens retain the completed startup state");
                    ResourceReload complete = new ResourceReload() {
                        public CompletableFuture<?> whenComplete() { return CompletableFuture.completedFuture(null); }
                        public float getProgress() { return 1; }
                        public boolean isComplete() { return true; }
                        public void throwException() { }
                    };
                    var overlay = new SplashOverlay(client, complete, failure -> {
                        check(failure.isEmpty(), "preparation reload succeeds");
                        callbacks.incrementAndGet();
                    }, false);
                    check(!startupOverlay(overlay), "a later overlay cannot show startup phases");
                    client.setOverlay(overlay);
                });
                context.waitFor(client -> client.getOverlay() == null);
                context.runOnClient(client -> {
                    check(StartupPreloader.isComplete() && StartupPreloader.generation() == generation,
                            "later overlays do not rerun preparation with custom loading " + custom);
                    check(callbacks.get() == 1, "preparation keeps exactly one reload completion callback");
                    client.setScreen(saved);
                });
            }
        } finally {
            context.runOnClient(client -> MenuUiSettings.syncCustomLoadingScreenEnabled(customLoading));
        }
        verifyWorldReloads(context);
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

    private record PanoramaState(Identifier id, NativeImageBackedTexture texture, NativeImage image, int glId) { }

    private static void verifyTextureLifetime(ClientGameTestContext context) {
        context.runOnClient(client -> {
            NativeImage image = new NativeImage(8, 8, false);
            for (int y = 0; y < 8; y++) for (int x = 0; x < 8; x++) image.setColorArgb(x, y, 0xFF112233);
            var texture = new PanoramaTexture(image);
            int id = texture.getGlId();
            try {
                check(texture.getImage() == null && image.pointer == 0, "upload frees the native pixel allocation");
                check(glIsTexture(id), "freeing CPU pixels keeps the GPU texture alive");
                texture.bindTexture();
                int alignment = glGetInteger(GL_PACK_ALIGNMENT);
                int packBuffer = glGetInteger(org.lwjgl.opengl.GL21C.GL_PIXEL_PACK_BUFFER_BINDING);
                try (var stack = org.lwjgl.system.MemoryStack.stackPush()) {
                    org.lwjgl.opengl.GL15C.glBindBuffer(org.lwjgl.opengl.GL21C.GL_PIXEL_PACK_BUFFER, 0);
                    glPixelStorei(GL_PACK_ALIGNMENT, 1);
                    var pixels = stack.malloc(8 * 8 * 4);
                    glGetTexImage(GL_TEXTURE_2D, 0, GL_RGBA, GL_UNSIGNED_BYTE, pixels);
                    boolean exact = true;
                    for (int index = 0; index < pixels.capacity(); index += 4) {
                        exact &= (pixels.get(index) & 255) == 0x11 && (pixels.get(index + 1) & 255) == 0x22
                                && (pixels.get(index + 2) & 255) == 0x33 && (pixels.get(index + 3) & 255) == 255;
                    }
                    check(exact, "GPU pixels remain exact after freeing their CPU copy");
                } finally {
                    glPixelStorei(GL_PACK_ALIGNMENT, alignment);
                    org.lwjgl.opengl.GL15C.glBindBuffer(org.lwjgl.opengl.GL21C.GL_PIXEL_PACK_BUFFER, packBuffer);
                }
            } finally {
                texture.close();
            }
            check(!glIsTexture(id), "closing a GPU-only texture releases its GL allocation");
            texture.close();
            check(!glIsTexture(id), "repeated closing is safe");
        });
        NativeImage deferredImage = new NativeImage(4, 4, true);
        var deferred = CompletableFuture.supplyAsync(() -> new PanoramaTexture(deferredImage));
        context.waitFor(client -> deferred.isDone() && deferred.join().getImage() == null);
        context.runOnClient(client -> {
            var texture = deferred.join();
            int id = texture.getGlId();
            check(deferredImage.pointer == 0 && glIsTexture(id), "queued uploads release pixels only after reaching the GPU");
            Identifier key = Identifier.of("phaze", "panorama-memory-regression");
            client.getTextureManager().registerTexture(key, texture);
            client.getTextureManager().destroyTexture(key);
            check(!glIsTexture(id), "TextureManager destruction releases a GPU-only panorama");
            check(glGetError() == GL_NO_ERROR, "CPU pixel release and texture disposal leave no GL errors");
        });
    }

    private static void verifyWorldReloads(ClientGameTestContext context) {
        var cache = ClientAssetCache.get();
        boolean customLoading = MenuUiSettings.isCustomLoadingScreenEnabled();
        try (var world = context.worldBuilder().adjustSettings(creator -> {
            creator.setWorldName("Phaze In-World Resource Reload");
            creator.setGameMode(WorldCreator.Mode.CREATIVE);
            creator.setDifficulty(Difficulty.PEACEFUL);
        }).create()) {
            context.waitFor(client -> client.world != null && client.player != null);
            context.waitTicks(20);
            Object originalWorld = context.computeOnClient(client -> client.world);
            var timings = StartupPreloader.timings();
            var categories = StartupPreloader.warmedCategories();
            int generation = StartupPreloader.generation();
            long reads = cache.hits() + cache.misses(), writes = cache.writes();
            Map<String, String> files = cachedFiles();
            List<PanoramaState> textures = context.computeOnClient(client -> panoramaTextures());
            check(textures.size() >= 7, "startup panorama faces and previews are tracked across in-world reloads");
            context.runOnClient(client -> {
                Path pack = client.getResourcePackDir().resolve("phaze-reload-regression");
                Files.createDirectories(pack);
                Files.writeString(pack.resolve("pack.mcmeta"),
                        "{\"pack\":{\"pack_format\":46,\"description\":\"Phaze in-world reload regression\"}}");
                Path marker = pack.resolve("assets/phaze/reload-regression.txt");
                Files.createDirectories(marker.getParent());
                Files.writeString(marker, "resource-pack-active");
                Path stone = pack.resolve("assets/minecraft/textures/block/stone.png");
                Files.createDirectories(stone.getParent());
                try (NativeImage image = new NativeImage(16, 16, false)) {
                    for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) image.setColorArgb(x, y, 0xFF448866);
                    image.writeTo(stone);
                }
                client.getResourcePackManager().scanPacks();
            });
            for (int pass = 0; pass < 3; pass++) {
                int reloadPass = pass;
                AtomicBoolean sawOverlay = new AtomicBoolean();
                CompletableFuture<Void> reloaded = context.computeOnClient(client -> {
                    MenuUiSettings.syncCustomLoadingScreenEnabled(reloadPass != 1);
                    if (reloadPass == 0) client.getResourcePackManager().enable("file/phaze-reload-regression");
                    if (reloadPass == 1) client.getResourcePackManager().disable("file/phaze-reload-regression");
                    return client.reloadResources();
                });
                context.waitFor(client -> {
                    if (client.getOverlay() instanceof SplashOverlay overlay) {
                        sawOverlay.set(true);
                        if (startupOverlay(overlay)) throw new AssertionError("In-world reload must use the normal loading screen");
                    }
                    return reloaded.isDone() && client.getOverlay() == null;
                });
                reloaded.join();
                if (Boolean.getBoolean("phaze.startupCache.dashCompat")) {
                    context.waitFor(client -> dashCacheSaved());
                }
                context.waitTicks(10);
                context.runOnClient(client -> {
                    check(sawOverlay.get(), "in-world reload displayed its ordinary overlay");
                    check(client.world == originalWorld && client.player != null, "world survives resource reload " + reloadPass);
                    check(StartupPreloader.generation() == generation && StartupPreloader.isComplete(),
                            "in-world reload does not restart the startup queue");
                    check(StartupPreloader.timings().equals(timings) && StartupPreloader.warmedCategories().equals(categories),
                            "in-world reload does not rerender startup categories or panorama tasks");
                    check(cache.hits() + cache.misses() == reads && cache.writes() == writes,
                            "in-world reload does not read or rewrite the startup asset cache");
                    check(cachedFiles().equals(files), "in-world reload leaves cached files and timestamps unchanged");
                    check(client.getResourceManager().getResource(Identifier.of("phaze", "reload-regression.txt")).isPresent()
                                    == (reloadPass == 0), "resource-pack changes really reach the active resource manager");
                    for (PanoramaState state : textures) {
                        check(client.getTextureManager().getTexture(state.id()) == state.texture()
                                        && state.texture().getImage() == state.image() && state.texture().getGlId() == state.glId(),
                                "external panorama texture is retained: " + state.id());
                    }
                    check(glGetError() == GL_NO_ERROR, "in-world resource reload leaves no GL errors");
                    MenuScreen.INSTANCE.openGui();
                });
                context.waitFor(client -> MenuScreen.INSTANCE.getAnimation().isDone());
                context.runOnClient(client -> {
                    var draw = new DrawContext(client, client.getBufferBuilders().getEntityVertexConsumers());
                    for (ModuleCategory category : new ModuleCategory[]{ModuleCategory.ALL, ModuleCategory.HUD,
                            ModuleCategory.UTILITIES, ModuleCategory.OTHER}) {
                        MenuScreen.INSTANCE.setCategory(category);
                        MenuScreen.INSTANCE.render(draw, -10000, -10000, 0);
                        draw.draw();
                    }
                    glFinish();
                    check(glGetError() == GL_NO_ERROR, "all GUI categories remain renderable after pack reload");
                    client.setScreen(null);
                });
                System.out.println("[Phaze startup check] in-world RP reload " + reloadPass
                        + " passed; retained dynamic panorama textures=" + textures.size());
            }
            context.takeScreenshot("startup-once-after-world-resource-reloads");
        } catch (Exception error) {
            throw new AssertionError("In-world resource reload regression failed", error);
        } finally {
            context.runOnClient(client -> MenuUiSettings.syncCustomLoadingScreenEnabled(customLoading));
        }
    }

    private static List<PanoramaState> panoramaTextures() {
        List<PanoramaState> result = new ArrayList<>();
        for (var panorama : MenuPanoramaRegistry.getAllPresets()) {
            if (!panorama.isCustom()) continue;
            var preview = (NativeImageBackedTexture) field(panorama, "previewTexture");
            result.add(new PanoramaState(panorama.previewTexture(), preview, preview.getImage(), preview.getGlId()));
            var ids = (Identifier[]) field(panorama, "faceTextureIds");
            var faces = (NativeImageBackedTexture[]) field(panorama, "faceTextures");
            for (int index = 0; index < 6; index++) {
                var face = faces[index];
                result.add(new PanoramaState(ids[index], face, face.getImage(), face.getGlId()));
            }
        }
        return result;
    }

    private static Map<String, String> cachedFiles() {
        Path directory = ClientAssetCache.get().directory();
        Map<String, String> result = new LinkedHashMap<>();
        try (var paths = Files.walk(directory)) {
            for (Path file : paths.filter(Files::isRegularFile).sorted().toList()) {
                result.put(directory.relativize(file).toString(),
                        vorga.phazeclient.api.system.cache.StartupCache.hash(Files.readAllBytes(file))
                                + ":" + Files.getLastModifiedTime(file).toMillis());
            }
        } catch (java.io.IOException error) {
            throw new AssertionError(error);
        }
        return result;
    }

    private static Object field(Object target, String name) {
        try {
            var field = target.getClass().getDeclaredField(name);
            field.setAccessible(true);
            return field.get(target);
        } catch (ReflectiveOperationException error) {
            throw new AssertionError(error);
        }
    }

    private static boolean startupOverlay(SplashOverlay overlay) {
        return (Boolean) field(overlay, "phaze$startupOverlay");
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
