package vorga.phazeclient.implement.cosmetics;

import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.world.WorldCreator;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.world.Difficulty;
import org.lwjgl.opengl.GL11C;
import vorga.phazeclient.api.feature.module.setting.implement.BooleanSetting;
import vorga.phazeclient.implement.features.modules.client.Theme;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Optional isolated world run: actual player rendering, zoom, animated poses and 20/50/100-player cost. */
public final class CosmeticsCrowdClientTest implements FabricClientGameTest {
    private static final boolean BASELINE = Boolean.getBoolean("phaze.cosmetics.baseline");
    private static final int WARMUP_FRAMES = Integer.getInteger("phaze.cosmetics.warmupFrames", 32);
    private static final int MEASURE_FRAMES = Integer.getInteger("phaze.cosmetics.measureFrames", 128);
    private static final com.sun.management.ThreadMXBean ALLOCATIONS =
            (com.sun.management.ThreadMXBean) java.lang.management.ManagementFactory.getThreadMXBean();
    private int checks;
    private final List<OtherClientPlayerEntity> players = new ArrayList<>();
    private double normalProjection, normalLodDistance;
    private long parityInstances, parityDraws;

    @Override public void runTest(ClientGameTestContext context) {
        context.waitFor(client -> client.getOverlay() == null);
        context.getInput().resizeWindow(1280, 720);
        context.runOnClient(client -> {
            require(client.runDirectory.toPath().toAbsolutePath().getParent().getFileName().toString().equals("build"), "isolated game dir");
            client.options.getEnableVsync().setValue(false);
            client.options.getMaxFps().setValue(260);
            client.options.pauseOnLostFocus = false;
            client.options.getViewDistance().setValue(2);
            client.options.getFov().setValue(70);
            client.options.hudHidden = true;
            if (!BASELINE && !net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("sodium")) checkBulkVertices();
        });
        try (var world = context.worldBuilder().adjustSettings(creator -> {
            creator.setWorldName("Phaze cosmetics crowd verification");
            creator.setGameMode(WorldCreator.Mode.CREATIVE);
            creator.setDifficulty(Difficulty.PEACEFUL);
        }).create()) {
            world.getClientWorld().waitForChunksRender();
            context.runOnClient(client -> {
                client.setScreen(null);
                client.options.setPerspective(Perspective.FIRST_PERSON);
                client.player.setNoGravity(true);
                client.player.getAbilities().flying = true;
                client.player.setPosition(0, 200, 0);
                client.player.setVelocity(0, 0, 0);
                client.player.setYaw(0); client.player.setPitch(0);
                Theme.getInstance().hideAllOtherCosmetics.setValue(false);
            });
            context.waitTicks(400); // Let chunks and shaders settle for 20 seconds.
            if (!BASELINE) context.runOnClient(client -> {
                checkDistanceRendering(client);
                compareGpuPixels(client);
                checkGpuIndexRanges();
                parityInstances = ((Number) field(CosmeticsGpuRenderer.class, "instances")).longValue();
                parityDraws = ((Number) field(CosmeticsGpuRenderer.class, "draws")).longValue();
            });
            StringBuilder report = new StringBuilder("1280x720, 70 degree FOV, same world/camera; frame time includes glFinish; "
                    + WARMUP_FRAMES + " warmup + " + MEASURE_FRAMES + " measured frames per sample.\n");
            for (int count : new int[]{20, 50, 100}) {
                context.runOnClient(client -> spawn(client, count));
                context.waitTicks(40);
                // Interleave scenes, using the same entities, to avoid attributing player-render cost to cosmetics.
                double[] off = new double[5], on = new double[5];
                for (int round = 0; round < off.length; round++) {
                    boolean first = round % 2 == 0;
                    double a = context.computeOnClient(client -> measure(client, first));
                    double b = context.computeOnClient(client -> measure(client, !first));
                    on[round] = first ? a : b;
                    off[round] = first ? b : a;
                }
                String line = String.format(Locale.ROOT, "%d players: no cosmetics %.3f ms (%.0f FPS), cosmetics %.3f ms (%.0f FPS)%n",
                        count, median(off), 1000 / median(off), median(on), 1000 / median(on));
                report.append(line); System.out.print("COSMETICS_CROWD " + line);
                context.runOnClient(client -> {
                    Theme.getInstance().hideAllOtherCosmetics.setValue(false);
                    client.gameRenderer.render(RenderTickCounter.ZERO, true);
                    require(!CosmeticsRenderer.renderCostSnapshot().isEmpty(), "actual cosmetic emission observed");
                    checkPoseSharing();
                });
                context.waitTicks(3);
                System.out.println("Crowd screenshot: " + context.takeScreenshot("cosmetics-crowd-" + count));
            }
            if (!BASELINE) context.runOnClient(client -> {
                normalProjection = ((Number) field(CosmeticsRenderer.class, "frameProjectionScale")).doubleValue();
                normalLodDistance = ((Number) field(((Map<?, ?>) field(CosmeticsRenderer.class, "PLAYER_CONTEXTS")).get(100_004), "distanceSq")).doubleValue();
            });
            context.runOnClient(client -> client.options.getFov().setValue(30));
            context.waitTicks(10);
            if (!BASELINE) context.runOnClient(client -> {
                require(CosmeticsRenderer.effectiveAnimationTime(64, .123456) == .123456, "near animation remains continuous");
                // The resolved LOD of actual remote players changes through the final projection.
                Object contexts = field(CosmeticsRenderer.class, "PLAYER_CONTEXTS");
                int near = 0;
                for (Object entry : ((Map<?, ?>) contexts).values()) {
                    double distance = ((Number) field(entry, "distanceSq")).doubleValue();
                    if (distance < 256) near++;
                }
                require(near > 0, "zoom restores near LOD in actual world-render contexts");
                double projection = ((Number) field(CosmeticsRenderer.class, "frameProjectionScale")).doubleValue();
                double distance = ((Number) field(((Map<?, ?>) contexts).get(100_004), "distanceSq")).doubleValue();
                require(projection > normalProjection * 2 && distance < normalLodDistance / 4
                                && Math.abs(distance / normalLodDistance * Math.pow(projection / normalProjection, 2) - 1) < .03,
                        "the same rendered player's LOD follows the magnified world projection: " + normalProjection + " -> " + projection
                                + ", distanceSq " + normalLodDistance + " -> " + distance);
                checkPoseSharing();
            });
            System.out.println("Crowd zoom screenshot: " + context.takeScreenshot("cosmetics-crowd-100-zoom"));
            context.runOnClient(client -> client.options.getFov().setValue(70));
            context.waitTicks(10);
            if (!BASELINE && net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("logical_zoom")) {
                context.runOnClient(client -> logicalZoomKey().setPressed(true));
                try {
                    context.waitTicks(10);
                    context.runOnClient(client -> {
                        double projection = ((Number) field(CosmeticsRenderer.class, "frameProjectionScale")).doubleValue();
                        double distance = ((Number) field(((Map<?, ?>) field(CosmeticsRenderer.class, "PLAYER_CONTEXTS")).get(100_004), "distanceSq")).doubleValue();
                        require(projection > normalProjection * 4 && distance < normalLodDistance / 16,
                                "actual Logical Zoom restores detailed LOD for the same player");
                        System.out.println("Logical Zoom projection " + normalProjection + " -> " + projection
                                + ", same-player LOD distanceSq " + normalLodDistance + " -> " + distance);
                    });
                    System.out.println("Crowd mod zoom screenshot: " + context.takeScreenshot("cosmetics-crowd-logical-zoom"));
                } finally {
                    context.runOnClient(client -> logicalZoomKey().setPressed(false));
                }
                context.waitTicks(10);
            }
            if (!BASELINE) {
                context.runOnClient(client -> {
                    client.player.setStackInHand(net.minecraft.util.Hand.MAIN_HAND, new net.minecraft.item.ItemStack(net.minecraft.item.Items.SPYGLASS));
                    client.options.useKey.setPressed(true);
                });
                context.waitTicks(20);
                context.runOnClient(client -> {
                    require(client.player.isUsingSpyglass(), "vanilla spyglass is active");
                    double projection = ((Number) field(CosmeticsRenderer.class, "frameProjectionScale")).doubleValue();
                    require(projection > normalProjection * 5, "spyglass magnification reaches the same LOD projection");
                });
                System.out.println("Crowd spyglass screenshot: " + context.takeScreenshot("cosmetics-crowd-spyglass"));
                context.runOnClient(client -> {
                    client.options.useKey.setPressed(false);
                    client.player.stopUsingItem();
                    client.player.setStackInHand(net.minecraft.util.Hand.MAIN_HAND, net.minecraft.item.ItemStack.EMPTY);
                    client.player.setPosition(0, 200, 17);
                });
                context.waitTicks(20);
                System.out.println("Crowd close screenshot: " + context.takeScreenshot("cosmetics-crowd-close-animation-a"));
                context.waitTicks(12);
                System.out.println("Crowd close screenshot: " + context.takeScreenshot("cosmetics-crowd-close-animation-b"));
            }
            if (!BASELINE) context.runOnClient(client -> {
                inspectNativeGeometry();
                long before = ((Number) field(CosmeticsGpuRenderer.class, "instances")).longValue();
                try {
                    CosmeticsRenderer.class.getMethod("releaseRenderBuffers").invoke(null);
                } catch (ReflectiveOperationException error) {
                    throw new AssertionError("Cannot exercise cosmetic resource lifecycle", error);
                }
                require(((Map<?, ?>) field(CosmeticsGpuRenderer.class, "MESHES")).isEmpty(), "GPU meshes released at resource boundary");
                require(((Number) field(field(CosmeticsGpuRenderer.class, "BONES"), "capacity")).intValue() == 0,
                        "shared bone staging memory freed at resource boundary");
                client.gameRenderer.render(RenderTickCounter.ZERO, true);
                long after = ((Number) field(CosmeticsGpuRenderer.class, "instances")).longValue();
                if (before > 0) require(after > before, "GPU buffers recreated on the next world frame");
                require(GL11C.glGetError() == GL11C.GL_NO_ERROR, "world and recreated mesh buffers leave no OpenGL error");
            });
            context.runOnClient(client -> {
                client.player.setPosition(0, 200, 17);
                client.options.getFov().setValue(30);
            });
            context.waitTicks(20);
            double[] closeOff = new double[5], closeOn = new double[5];
            for (int round = 0; round < closeOff.length; round++) {
                boolean first = round % 2 == 0;
                double a = context.computeOnClient(client -> measure(client, first));
                double b = context.computeOnClient(client -> measure(client, !first));
                closeOn[round] = first ? a : b;
                closeOff[round] = first ? b : a;
            }
            String closeLine = String.format(Locale.ROOT, "100 players close/zoom: no cosmetics %.3f ms, cosmetics %.3f ms%n",
                    median(closeOff), median(closeOn));
            report.append(closeLine); System.out.print("COSMETICS_CROWD_CLOSE " + closeLine);
            if (!BASELINE) checkRemotePets(context);
            context.runOnClient(client -> {
                try {
                    var path = client.runDirectory.toPath().resolve("crowd-report.txt");
                    Files.writeString(path, report);
                    System.out.println("Cosmetics crowd report: " + path);
                } catch (Exception error) { throw new AssertionError(error); }
            });
        } finally {
            context.runOnClient(client -> {
                players.clear();
            });
        }
        System.out.println("Cosmetics crowd client checks passed: " + checks);
    }

    private void checkRemotePets(ClientGameTestContext context) {
        context.runOnClient(client -> {
            Theme.getInstance().hideAllOtherCosmetics.setValue(false);
            client.options.getFov().setValue(70);
            for (int index : new int[]{4, 5}) sendPet(index, "cute_arctic_penguin_pet");
        });
        context.waitTicks(6);
        context.runOnClient(client -> {
            var contexts = (Map<?, ?>) field(CosmeticsRenderer.class, "PLAYER_CONTEXTS");
            Object a = field(contexts.get(100_004), "pet"), b = field(contexts.get(100_005), "pet");
            require(a != null && b != null && a != b, "two remote owners use independent companion poses");
        });
        // Keep the owner moving through the sample even when the client renders few frames per tick.
        for (int tick = 0; tick < 5; tick++) {
            context.runOnClient(client -> {
                var owner = players.get(4);
                owner.setPosition(owner.getX() + .25, owner.getY(), owner.getZ());
            });
            context.waitTicks(1);
        }
        context.runOnClient(client -> {
            var contexts = (Map<?, ?>) field(CosmeticsRenderer.class, "PLAYER_CONTEXTS");
            Object a = field(contexts.get(100_004), "pet"), b = field(contexts.get(100_005), "pet");
            require((float) field(a, "walkWeight") > .1F && (float) field(b, "walkWeight") < .01F,
                    "only the penguin of the moving remote player starts walking: " + field(a, "walkWeight") + ", " + field(b, "walkWeight"));
        });
        System.out.println("Companions: " + context.takeScreenshot("cosmetics-remote-companions"));
        context.runOnClient(client -> {
            sendPet(4, "tiny_fluffy_cloud_dragon_pet");
            sendPet(5, CosmeticsState.NONE);
        });
        context.waitTicks(3);
        Object dragon = context.computeOnClient(client -> {
            var contexts = (Map<?, ?>) field(CosmeticsRenderer.class, "PLAYER_CONTEXTS");
            Object motion = field(contexts.get(100_004), "pet");
            require(((CosmeticsState.CosmeticEntry) field(motion, "active")).name().equals("tiny_fluffy_cloud_dragon_pet")
                    && (float) field(motion, "walkWeight") == 0, "changing a remote pet resets its gait");
            require(field(contexts.get(100_005), "pet") == null, "unequipping releases the other player's pet");
            Theme.getInstance().hideAllOtherCosmetics.setValue(true);
            return motion;
        });
        context.waitTicks(3);
        long lastVisible = context.computeOnClient(client -> {
            long last = (long) field(dragon, "lastFrame");
            require(last < (long) field(CosmeticsRenderer.class, "worldFrame"), "remote cosmetics switch hides pets");
            ((BooleanSetting) Theme.getInstance().get("Hide Pets")).setValue(true);
            Theme.getInstance().hideAllOtherCosmetics.setValue(false);
            return last;
        });
        context.waitTicks(3);
        context.runOnClient(client -> {
            var contexts = (Map<?, ?>) field(CosmeticsRenderer.class, "PLAYER_CONTEXTS");
            require(field(contexts.get(100_004), "pet") == null, "Hide Pets releases the remote pet");
            ((BooleanSetting) Theme.getInstance().get("Hide Pets")).setValue(false);
        });
        context.waitTicks(3);
        context.runOnClient(client -> {
            var contexts = (Map<?, ?>) field(CosmeticsRenderer.class, "PLAYER_CONTEXTS");
            Object pet = field(contexts.get(100_004), "pet");
            require(pet != null && (long) field(pet, "lastFrame") > lastVisible, "visible pets resume following");
        });
    }

    private void sendPet(int index, String id) {
        JsonObject event = new JsonObject();
        event.addProperty("playerUuid", players.get(index).getUuidAsString());
        event.addProperty("cosmetic", CosmeticIds.encode(type -> type == CosmeticsState.CosmeticType.PET ? id : null));
        event.addProperty("equipped", !CosmeticsState.NONE.equals(id));
        event.addProperty("updatedAt", System.currentTimeMillis());
        CosmeticsSyncService.getInstance().acceptEvent(event);
    }

    private void spawn(MinecraftClient client, int count) {
        for (var player : players) client.world.removeEntity(player.getId(), Entity.RemovalReason.DISCARDED);
        players.clear();
        String[] wings = {"angel_wings", "demon_wings", "red_dragon_wings", "butterfly_wings", "snowflake_ice_crystal_wings",
                "midnight_crow_feather_wings", "stained_glass_sunburst_wings", "autumn_maple_leaf_wings"};
        String[] hats = {"frog", "gold_crown", "cat_headphones", "angel", "fur_ushanka_earflap_hat", "astronomer_wizard_hat",
                "oak_acorn_cap_hat", "wrapped_gift_box_hat"};
        for (int i = 0; i < count; i++) {
            UUID uuid = UUID.nameUUIDFromBytes(("phaze-cosmetics-bench-" + i).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            var player = new OtherClientPlayerEntity(client.world, new GameProfile(uuid, "PhazeBench" + i));
            player.setId(100_000 + i);
            double x = (i % 10 - 4.5) * 2.4;
            double z = 22 + (i / 10) * 2.8;
            player.setPosition(x, 200, z);
            player.lastRenderX = player.prevX = x;
            player.lastRenderY = player.prevY = 200;
            player.lastRenderZ = player.prevZ = z;
            player.setNoGravity(true); player.setOnGround(true);
            player.setYaw(0); player.setHeadYaw(0); player.setBodyYaw(0);
            client.world.addEntity(player);
            players.add(player);
            JsonObject event = new JsonObject();
            event.addProperty("playerUuid", uuid.toString());
            int index = i;
            event.addProperty("cosmetic", CosmeticIds.encode(type -> switch (type) {
                case WING -> wings[index % wings.length];
                case HAT -> hats[index % hats.length];
                default -> null;
            }));
            event.addProperty("equipped", true);
            event.addProperty("updatedAt", System.currentTimeMillis());
            CosmeticsSyncService.getInstance().acceptEvent(event);
        }
    }

    private static double measure(MinecraftClient client, boolean equipped) {
        Theme.getInstance().hideAllOtherCosmetics.setValue(!equipped);
        CosmeticsRenderer.resetRenderCosts();
        for (int frame = 0; frame < WARMUP_FRAMES; frame++) client.gameRenderer.render(RenderTickCounter.ZERO, true);
        GL11C.glFinish();
        vorga.phazeclient.api.system.shape.batched.GuiDrawStats.reset();
        long meshDraws = BASELINE ? 0 : ((Number) field(CosmeticsGpuRenderer.class, "draws")).longValue();
        long uploads = BASELINE ? 0 : ((Number) field(CosmeticsGpuRenderer.class, "uploads")).longValue();
        long uploadTime = BASELINE ? 0 : ((Number) field(CosmeticsGpuRenderer.class, "uploadNanos")).longValue();
        var thread = java.lang.management.ManagementFactory.getThreadMXBean();
        var caps = org.lwjgl.opengl.GL.getCapabilities();
        boolean timer = caps.OpenGL33 || caps.GL_ARB_timer_query;
        int begin = timer ? org.lwjgl.opengl.GL15C.glGenQueries() : 0;
        int end = timer ? org.lwjgl.opengl.GL15C.glGenQueries() : 0;
        if (timer) org.lwjgl.opengl.GL33C.glQueryCounter(begin, org.lwjgl.opengl.GL33C.GL_TIMESTAMP);
        long cpuStart = thread.getCurrentThreadCpuTime();
        long uploadBytes = BASELINE ? 0 : ((Number) field(CosmeticsGpuRenderer.class, "uploadBytes")).longValue();
        long allocated = ALLOCATIONS.getThreadAllocatedBytes(Thread.currentThread().threadId());
        long started = System.nanoTime();
        for (int frame = 0; frame < MEASURE_FRAMES; frame++) client.gameRenderer.render(RenderTickCounter.ZERO, true);
        if (timer) org.lwjgl.opengl.GL33C.glQueryCounter(end, org.lwjgl.opengl.GL33C.GL_TIMESTAMP);
        GL11C.glFinish();
        double elapsed = (System.nanoTime() - started) / (MEASURE_FRAMES * 1_000_000.0D);
        long cpuTime = thread.getCurrentThreadCpuTime() - cpuStart;
        long frameAllocations = ALLOCATIONS.getThreadAllocatedBytes(Thread.currentThread().threadId()) - allocated;
        if (timer) {
            long gpuElapsed = org.lwjgl.opengl.GL33C.glGetQueryObjectui64(end, org.lwjgl.opengl.GL15C.GL_QUERY_RESULT)
                    - org.lwjgl.opengl.GL33C.glGetQueryObjectui64(begin, org.lwjgl.opengl.GL15C.GL_QUERY_RESULT);
            org.lwjgl.opengl.GL15C.glDeleteQueries(begin);
            org.lwjgl.opengl.GL15C.glDeleteQueries(end);
            System.out.printf(Locale.ROOT, "Crowd GPU timeline cosmetics=%s: %.3f ms/frame%n", equipped, gpuElapsed / (MEASURE_FRAMES * 1e6));
        }
        long emission = CosmeticsRenderer.renderCostSnapshot().values().stream().mapToLong(CosmeticsRenderer.RenderCost::totalNanos).sum();
        long addedDraws = BASELINE ? 0 : ((Number) field(CosmeticsGpuRenderer.class, "draws")).longValue() - meshDraws;
        System.out.printf(Locale.ROOT, "Crowd sample cosmetics=%s: %.3f ms, %.1f vanilla + %.1f cosmetic mesh draws/frame%n", equipped, elapsed,
                vorga.phazeclient.api.system.shape.batched.GuiDrawStats.bufferDraws / (double) MEASURE_FRAMES, addedDraws / (double) MEASURE_FRAMES);
        if (equipped) System.out.printf(Locale.ROOT, "Crowd cosmetic CPU emission: %.3f ms/frame%n", emission / ((WARMUP_FRAMES + MEASURE_FRAMES) * 1_000_000.0D));
        System.out.printf(Locale.ROOT, "Crowd render-thread allocations cosmetics=%s: %.1f KiB/frame%n", equipped,
                frameAllocations / (MEASURE_FRAMES * 1024.0));
        if (equipped && !BASELINE) System.out.printf(Locale.ROOT, "Crowd cosmetic GPU uploads: %.1f calls/frame, %.1f KiB/frame%n",
                (((Number) field(CosmeticsGpuRenderer.class, "uploads")).longValue() - uploads) / (double) MEASURE_FRAMES,
                (((Number) field(CosmeticsGpuRenderer.class, "uploadBytes")).longValue() - uploadBytes) / (MEASURE_FRAMES * 1024.0));
        if (equipped && !BASELINE) System.out.printf(Locale.ROOT, "Crowd render CPU %.3f ms/frame, stream submission %.3f ms/frame%n",
                cpuTime / (MEASURE_FRAMES * 1e6), (((Number) field(CosmeticsGpuRenderer.class, "uploadNanos")).longValue() - uploadTime) / (MEASURE_FRAMES * 1e6));
        return elapsed;
    }

    private void checkPoseSharing() {
        if (BASELINE) return;
        long instances = ((Number) field(CosmeticsGpuRenderer.class, "instances")).longValue() - parityInstances;
        long draws = ((Number) field(CosmeticsGpuRenderer.class, "draws")).longValue() - parityDraws;
        if (instances > 0) {
            require(instances > draws * 2, "GPU reuses mesh geometry across players");
            System.out.println("Cosmetic GPU mesh batches: instances=" + instances + ", draws=" + draws);
            return;
        }
        long builds = 0, hits = 0;
        for (Object cached : ((Map<?, ?>) field(CosmeticsRenderer.class, "MODELS")).values()) {
            Object model = field(cached, "model");
            builds += ((Number) field(model, "sharedPoseBuilds")).longValue();
            hits += ((Number) field(model, "sharedPoseHits")).longValue();
        }
        require(builds > 0 && hits > builds, "crowd reuses more animated batches than it bakes");
        System.out.println("Cosmetic shared pose batches: built=" + builds + ", reused=" + hits);
    }

    private void inspectNativeGeometry() {
        long original = 0, retained = 0;
        long geometryBytes = 0, unsharedBytes = 0;
        for (var entry : CosmeticsState.getInstance().getCatalog()) {
            try {
                var source = com.google.gson.JsonParser.parseString(Files.readString(entry.file())).getAsJsonObject();
                long faces = 0;
                for (var raw : source.getAsJsonArray("elements")) {
                    var cube = raw.getAsJsonObject();
                    if (cube.has("faces")) faces += cube.getAsJsonObject("faces").size();
                }
                var model = BlockbenchWingModel.load(entry.file(), entry.textureVariant(), entry.type(), entry.attachmentGroup());
                long quads = 0;
                for (Object texture : (List<?>) field(model, "staticBatchesByTexture")) for (Object batch : (List<?>) texture) {
                    quads += ((float[]) field(batch, "vertices")).length / 23;
                }
                var unique = new java.util.IdentityHashMap<float[], Boolean>();
                for (String batches : new String[]{"animatedBatchesByTexture", "staticBatchesByTexture"}) {
                    for (Object texture : (List<?>) field(model, batches)) for (Object batch : (List<?>) texture) {
                        float[] data = (float[]) field(batch, "vertices");
                        unsharedBytes += (long) data.length * Float.BYTES;
                        if (unique.put(data, Boolean.TRUE) == null) geometryBytes += (long) data.length * Float.BYTES;
                    }
                }
                model.close();
                require(quads > 0 && quads <= faces, "native loader keeps a valid optimized mesh for " + entry.name());
                if (entry.type() == CosmeticsState.CosmeticType.WING) {
                    System.out.println("Cosmetic native geometry " + entry.name() + ": " + faces + " -> " + quads + " quads");
                }
                original += faces; retained += quads;
            } catch (Exception error) { throw new AssertionError("Native model load failed: " + entry.name(), error); }
        }
        System.out.println("Cosmetic native catalog geometry: " + original + " -> " + retained + " quads");
        System.out.println("Cosmetic immutable geometry RAM: " + geometryBytes + " bytes (two independent sets: " + unsharedBytes + ")");
        long nativeBytes = ((Number) field(field(CosmeticsGpuRenderer.class, "BONES"), "capacity")).longValue();
        nativeBytes += ((Number) field(field(CosmeticsGpuRenderer.class, "INSTANCES"), "capacity")).longValue() * 16;
        long gpuBytes = 0;
        long streamBytes = ((Number) field(field(CosmeticsGpuRenderer.class, "INSTANCES"), "capacity")).longValue() * 16 * 3;
        for (int bytes : (int[]) field(field(CosmeticsGpuRenderer.class, "BONES"), "sizes")) streamBytes += bytes;
        System.out.println("Cosmetic GPU stream storage: " + streamBytes + " bytes");
        for (Object mesh : new java.util.HashSet<>(((Map<?, ?>) field(CosmeticsGpuRenderer.class, "MESHES")).values())) {
            long indices = ((Number) field(mesh, "indices")).longValue();
            long capacity = ((Number) field(mesh, "capacity")).longValue();
            nativeBytes += capacity * 16;
            gpuBytes += indices / 6 * 4 * 36 + indices * (((Number) field(mesh, "indexType")).intValue() == GL11C.GL_UNSIGNED_SHORT ? 2 : 4);
        }
        System.out.println("Cosmetic GPU staging native RAM: " + nativeBytes + " bytes; immutable GPU geometry: " + gpuBytes + " bytes");
        System.out.println("Cosmetic stream hard limit: " + field(CosmeticsGpuRenderer.class, "paletteLimit") + " bytes");
    }

    private void checkDistanceRendering(MinecraftClient client) {
        var camera = client.gameRenderer.getCamera();
        var pos = camera.getPos();
        CosmeticsRenderer.beginWorldFrame(new org.joml.Matrix4f(),
                new org.joml.Matrix4f().perspective((float) Math.PI / 2, 1, .1F, 100), camera, 0);
        try {
            require(CosmeticsRenderer.visibleWorld(pos.x + 10.5, pos.y, pos.z - 10, 1), "keep intersecting bounds");
            require(!CosmeticsRenderer.visibleWorld(pos.x + 13, pos.y, pos.z - 10, 1), "reject outside bounds");
            require(!CosmeticsRenderer.visibleWorld(pos.x, pos.y, pos.z + 20, 12), "reject behind camera");
        } finally { CosmeticsRenderer.endWorldFrame(); }
        for (int distance : new int[]{24, 48}) {
            var player = new OtherClientPlayerEntity(client.world, new GameProfile(UUID.randomUUID(), "PhysicsTest"));
            var state = new net.minecraft.client.render.entity.state.PlayerEntityRenderState();
            state.limbAmplitudeMultiplier = 1;
            player.setOnGround(true);
            var physics = CosmeticsPhysics.getInstance();
            long step = 1_000_000_000L / (distance == 24 ? 30 : 15);
            long start = 1_000_000_000L;
            double d = distance * distance;
            float a = physics.sampleWorld(player, state, 0, d, start).segmentPitch();
            float b = physics.sampleWorld(player, state, 0, d, start + step / 2).segmentPitch();
            float c = physics.sampleWorld(player, state, 0, d, start + step).segmentPitch();
            require(c > a && Math.abs(b - (a + c) / 2) < (c - a) * .001F, "distant spring interpolates at " + distance);
        }
    }

    private void checkBulkVertices() {
        try {
            var emit = BlockbenchWingModel.class.getDeclaredMethod("emitBatch", float[].class, VertexConsumer.class,
                    MatrixStack.Entry.class, int.class, int.class);
            emit.setAccessible(true);
            for (int quads : new int[]{1, 17, 257}) {
                float[] data = new float[quads * 23];
                for (int i = 0; i < data.length; i++) data[i] = (float) Math.sin(i * .71) * 2;
                MatrixStack matrices = new MatrixStack();
                matrices.translate(4.25, -1.5, .375);
                matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Y.rotationDegrees(37));
                matrices.scale(-.75F, 1.2F, .3F);
                try (var a = new BufferAllocator(32); var b = new BufferAllocator(32)) {
                    var expected = new BufferBuilder(a, VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL);
                    var actual = new BufferBuilder(b, VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL);
                    VertexConsumer decorated = new ForwardingConsumer(expected);
                    for (int pass = 0; pass < 3; pass++) {
                        emit.invoke(null, data, decorated, matrices.peek(), 0x007000D0, 0x8F12AB34);
                        require(actual instanceof CosmeticsBatchWriter, "vanilla buffer exposes bulk vertex writing");
                        require(((CosmeticsBatchWriter) actual).phaze$writeCosmetics(data, matrices.peek(), 0x007000D0, 0x8F12AB34),
                                "native entity batch accepted");
                        // Ordinary vertices can follow a bulk batch and precede another one, even after reallocations.
                        for (int vertex = 0; vertex < 4; vertex++) {
                            expected.vertex(.1F, .2F, .3F).color(0x87654321).texture(.4F, .5F).overlay(2, 3).light(4, 5).normal(0, 1, 0);
                            actual.vertex(.1F, .2F, .3F).color(0x87654321).texture(.4F, .5F).overlay(2, 3).light(4, 5).normal(0, 1, 0);
                        }
                    }
                    try (var before = expected.end(); var after = actual.end()) {
                        var x = before.getBuffer(); var y = after.getBuffer();
                        require(before.getDrawParameters().vertexCount() == after.getDrawParameters().vertexCount(), "bulk vertex count matches vanilla");
                        require(x.remaining() == y.remaining(), "bulk buffer size matches vanilla");
                        for (int i = 0; i < x.remaining(); i++) if (i % 36 != 35) {
                            require(x.get(x.position() + i) == y.get(y.position() + i),
                                    "bulk position/color/UV/overlay/light/normal matches vanilla at byte " + i);
                        }
                    }
                }
            }
        } catch (ReflectiveOperationException error) { throw new AssertionError("Bulk vertex verification failed", error); }
    }

    private record ForwardingConsumer(VertexConsumer target) implements VertexConsumer {
        @Override public VertexConsumer vertex(float x, float y, float z) { target.vertex(x, y, z); return this; }
        @Override public VertexConsumer color(int r, int g, int b, int a) { target.color(r, g, b, a); return this; }
        @Override public VertexConsumer texture(float u, float v) { target.texture(u, v); return this; }
        @Override public VertexConsumer overlay(int u, int v) { target.overlay(u, v); return this; }
        @Override public VertexConsumer light(int u, int v) { target.light(u, v); return this; }
        @Override public VertexConsumer normal(float x, float y, float z) { target.normal(x, y, z); return this; }
        @Override public void vertex(float x, float y, float z, int color, float u, float v, int overlay, int light, float nx, float ny, float nz) {
            target.vertex(x, y, z, color, u, v, overlay, light, nx, ny, nz);
        }
    }

    private void compareGpuPixels(MinecraftClient client) {
        try (var saved = vorga.phazeclient.api.system.hud.Render2DState.capture()) {
            com.mojang.blaze3d.systems.RenderSystem.disableScissor();
            com.mojang.blaze3d.systems.RenderSystem.setProjectionMatrix(new org.joml.Matrix4f().setOrtho(-4, 4, -2.25F, 2.25F, -100, 100),
                    com.mojang.blaze3d.systems.ProjectionType.ORTHOGRAPHIC);
            com.mojang.blaze3d.systems.RenderSystem.getModelViewStack().identity();
            com.mojang.blaze3d.systems.RenderSystem.setShaderColor(1, 1, 1, 1);
            for (String name : new String[]{"angel_wings", "butterfly_wings", "demon_wings", "frog", "red_dragon_wings", "abyssal_jellyfish_wings", "clockwork_brass_wings",
                    "snowflake_ice_crystal_wings", "stained_glass_sunburst_wings", "astral_constellation_wings", "emerald_peacock_fan_tail", "glass_snowglobe_pet",
                    "pastel_pink_pleated_hoodie", "pastel_blue_goth_mitts", "pastel_pink_platform_stockings", "void_rings"}) {
                var entry = CosmeticsState.getInstance().resolveEntry(name);
                var model = BlockbenchWingModel.load(entry.file(), entry.textureVariant(), entry.type(), entry.attachmentGroup());
                try {
                    model.registerTextures("gpu-pixel-check-" + name);
                    if (name.equals("angel_wings") && (boolean) field(CosmeticsGpuRenderer.class, "enabled")) {
                        var copy = BlockbenchWingModel.load(entry.file(), entry.textureVariant(), entry.type(), entry.attachmentGroup());
                        Object first = ((List<?>) field(model, "textures")).getFirst();
                        var id = (net.minecraft.util.Identifier) field(first, "id");
                        int glId = client.getTextureManager().getTexture(id).getGlId();
                        try {
                            copy.registerTextures("duplicate-" + name);
                            require(id.equals(field(((List<?>) field(copy, "textures")).getFirst(), "id")), "identical images share their texture");
                            var matrices = new MatrixStack();
                            model.animate("idle", .1875);
                            copy.animate("idle", .1875);
                            try (var original = captureModel(client, model, matrices, 0x00F000F0, CosmeticsRenderer.STATIC_POSE, true, 0, entry.type());
                                 var duplicate = captureModel(client, copy, matrices, 0x00F000F0, CosmeticsRenderer.STATIC_POSE, true, 0, entry.type())) {
                                var meshes = (Map<?, ?>) field(CosmeticsGpuRenderer.class, "MESHES");
                                require(meshes.size() > new java.util.HashSet<>(meshes.values()).size(), "identical models reuse a GPU mesh");
                            }
                        } finally { copy.close(); }
                        require(GL11C.glIsTexture(glId), "closing one texture owner preserves the other");
                    }
                    for (int scenario = 0; scenario < 10; scenario++) {
                        double time = (scenario & 1) == 0 ? .1875 : 1.48;
                        int light = scenario < 2 ? 0x00F000F0 : 0x007000D0;
                        model.animate("idle", time);
                        MatrixStack matrices = new MatrixStack();
                        matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Y.rotationDegrees(22));
                        matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_X.rotationDegrees(-12));
                        if (scenario >= 2) matrices.scale(-.8F, 1.25F, .6F);
                        model.transformToAttachment(matrices, 0, 0, 0, 1, false, 0);
                        var pose = switch (scenario) {
                            case 0, 1 -> CosmeticsRenderer.STATIC_POSE;
                            case 2, 3 -> new CosmeticsPhysics.Pose(4.5F, -8.25F, .6F, .2F, 0);
                            case 4, 5 -> new CosmeticsPhysics.Pose(-6, 2, 0, 0, .55F);
                            case 6, 7 -> new CosmeticsPhysics.Pose(6, -4, 0, 0, 1);
                            default -> new CosmeticsPhysics.Pose(4.5F, -8.25F);
                        };
                        try (var cpu = captureModel(client, model, matrices, light, pose, false, scenario, entry.type());
                             var gpu = captureModel(client, model, matrices, light, pose, true, scenario, entry.type())) {
                            int visible = 0, changed = 0;
                            for (int y = 0; y < cpu.getHeight(); y++) for (int x = 0; x < cpu.getWidth(); x++) {
                                int a = cpu.getColorArgb(x, y), b = gpu.getColorArgb(x, y);
                                if ((a & 0x00FFFFFF) != 0 || (b & 0x00FFFFFF) != 0) visible++;
                                int difference = 0;
                                for (int shift = 0; shift < 32; shift += 8) difference = Math.max(difference,
                                        Math.abs((a >>> shift & 255) - (b >>> shift & 255)));
                                if (difference > 5) changed++;
                            }
                            System.out.println("Cosmetic GPU pixel parity " + name + " scenario " + scenario + ": visible=" + visible + ", changed>5=" + changed);
                            cpu.writeTo(client.runDirectory.toPath().resolve("parity-" + name + "-" + scenario + "-cpu.png"));
                            gpu.writeTo(client.runDirectory.toPath().resolve("parity-" + name + "-" + scenario + "-gpu.png"));
                            require(visible > 100 && changed < visible * .015 + 8, "GPU geometry, UV and light match CPU output: " + name);
                        }
                    }
                } finally {
                    var ids = new ArrayList<Integer>();
                    try {
                        for (Object texture : (List<?>) field(model, "textures")) {
                            var id = (net.minecraft.util.Identifier) field(texture, "id");
                            if (id != null) ids.add(client.getTextureManager().getTexture(id).getGlId());
                        }
                    } finally { model.close(); }
                    for (int id : ids) require(!GL11C.glIsTexture(id), "closing a model frees its uploaded textures");
                }
            }
        } catch (java.io.IOException error) { throw new AssertionError("GPU pixel comparison failed", error); }
    }

    private void checkGpuIndexRanges() {
        System.out.println("Cosmetics GL: " + GL11C.glGetString(GL11C.GL_RENDERER) + " / "
                + GL11C.glGetString(GL11C.GL_VERSION) + ", base instance=" + field(CosmeticsGpuRenderer.class, "baseInstance"));
        CosmeticsGpuRenderer.begin();
        if (CosmeticsGpuRenderer.consumer(RenderLayer.getEntityCutoutNoCull(net.minecraft.util.Identifier.ofVanilla("textures/misc/white.png"))) == null) return;
        for (int quads : new int[]{16384, 16385}) {
            float[] geometry = new float[quads * 23];
            for (int quad = 0; quad < quads; quad++) for (int vertex = 0; vertex < 4; vertex++) {
                int offset = quad * 23 + vertex * 5;
                geometry[offset] = quad;
                geometry[offset + 1] = vertex;
            }
            var layer = RenderLayer.getEntityCutoutNoCull(net.minecraft.util.Identifier.ofVanilla("textures/misc/white.png"));
            try {
                var consumer = (CosmeticsGpuRenderer.Consumer) CosmeticsGpuRenderer.consumer(layer);
                require(consumer.phaze$writeCosmetics(geometry, new MatrixStack().peek(), 0x00F000F0, -1), "large immutable mesh accepted");
                Object mesh = ((Map<?, ?>) field(CosmeticsGpuRenderer.class, "MESHES")).get(geometry);
                int expected = quads == 16384 ? GL11C.GL_UNSIGNED_SHORT : GL11C.GL_UNSIGNED_INT;
                require(((Number) field(mesh, "indexType")).intValue() == expected, "GPU chooses an index type that preserves every vertex");
                int previous = GL11C.glGetInteger(org.lwjgl.opengl.GL15C.GL_ARRAY_BUFFER_BINDING);
                com.mojang.blaze3d.platform.GlStateManager._glBindBuffer(org.lwjgl.opengl.GL15C.GL_ARRAY_BUFFER,
                        ((Number) field(mesh, "elements")).intValue());
                try (var stack = org.lwjgl.system.MemoryStack.stackPush()) {
                    var tail = stack.malloc(6 * (expected == GL11C.GL_UNSIGNED_SHORT ? 2 : 4));
                    org.lwjgl.opengl.GL15C.glGetBufferSubData(org.lwjgl.opengl.GL15C.GL_ARRAY_BUFFER,
                            ((long) quads - 1) * tail.capacity(), tail);
                    int base = (quads - 1) * 4;
                    for (int vertex : new int[]{base, base + 1, base + 2, base + 2, base + 3, base}) {
                        int actual = expected == GL11C.GL_UNSIGNED_SHORT ? Short.toUnsignedInt(tail.getShort()) : tail.getInt();
                        require(actual == vertex, "the last quad has no index truncation");
                    }
                } finally {
                    com.mojang.blaze3d.platform.GlStateManager._glBindBuffer(org.lwjgl.opengl.GL15C.GL_ARRAY_BUFFER, previous);
                }
            } finally { CosmeticsGpuRenderer.release(geometry); }
        }
        CosmeticsGpuRenderer.draw();
        require(GL11C.glGetError() == GL11C.GL_NO_ERROR, "large index buffers release without an OpenGL error");
    }

    private static net.minecraft.client.texture.NativeImage captureModel(MinecraftClient client, BlockbenchWingModel model, MatrixStack matrices,
                                                                        int light, CosmeticsPhysics.Pose pose, boolean gpu, int scenario,
                                                                        CosmeticsState.CosmeticType type) {
        var framebuffer = client.getFramebuffer();
        framebuffer.setClearColor(0, 0, 0, 1);
        com.mojang.blaze3d.systems.RenderSystem.depthMask(true);
        framebuffer.clear(); framebuffer.beginWrite(true);
        try (var allocator = new BufferAllocator(4096)) {
            var cpu = net.minecraft.client.render.VertexConsumerProvider.immediate(allocator);
            // Both arms must submit opaque geometry before either arm's translucent rings.
            boolean worldCpu = !gpu && type == CosmeticsState.CosmeticType.HAND_EFFECT;
            if (worldCpu) {
                Object enabled = field(CosmeticsGpuRenderer.class, "enabled");
                setField(CosmeticsGpuRenderer.class, "enabled", false);
                try { CosmeticsWorldBatch.begin(cpu); }
                finally { setField(CosmeticsGpuRenderer.class, "enabled", enabled); }
            } else if (gpu) CosmeticsWorldBatch.begin(cpu);
            int paletteLimit = gpu ? ((Number) field(CosmeticsGpuRenderer.class, "paletteLimit")).intValue() : 0;
            if (gpu && scenario == 8) setField(CosmeticsGpuRenderer.class, "paletteLimit", 2048);
            net.minecraft.client.render.VertexConsumerProvider consumers = cpu;
            if (type == CosmeticsState.CosmeticType.JACKET || type == CosmeticsState.CosmeticType.GLOVES
                    || type == CosmeticsState.CosmeticType.BOOTS || type == CosmeticsState.CosmeticType.HAND_EFFECT) {
                boolean legs = type == CosmeticsState.CosmeticType.BOOTS;
                boolean slim = !legs && (scenario & 1) != 0;
                if (type == CosmeticsState.CosmeticType.JACKET) model.renderBodyAttachment("body_attachment", matrices, consumers, light);
                for (int side : new int[]{-1, 1}) {
                    matrices.push();
                    matrices.translate(side * (legs ? .21 : .44), 0, 0);
                    String marker = (side < 0 ? "right" : "left") + (legs ? "_leg_attachment" : "_arm_attachment");
                    model.renderLimb(marker, matrices, consumers, light, slim);
                    matrices.pop();
                }
            } else if (scenario < 4) {
                model.render(matrices, consumers, light, pose, matrices.peek());
            } else {
                // Different poses and LOD masks share one draw, across native-buffer reallocations.
                // The next capture/frame must also reset the palette and instance counters.
                for (int instance = 0; instance < 24; instance++) {
                    MatrixStack tiled = new MatrixStack();
                    tiled.translate((instance % 6 - 2.5) * 1.1, (instance / 6 - 1.5) * .9, 0);
                    tiled.scale(.23F, .23F, .23F);
                    tiled.peek().getPositionMatrix().mul(matrices.peek().getPositionMatrix());
                    tiled.peek().getNormalMatrix().mul(matrices.peek().getNormalMatrix());
                    model.animate("idle", .037 * instance + ((scenario & 1) == 0 ? .1875 : 1.48));
                    float threshold = (scenario & 2) == 0 || instance % 3 == 0 ? 0 : .08F;
                    if (scenario == 9) {
                        float boundary = Math.scalb(1.0F, instance % 4 - 6);
                        threshold = instance % 2 == 0 ? boundary : Math.nextUp(boundary);
                    }
                    var perPlayerPose = instance % 2 == 0 ? pose : new CosmeticsPhysics.Pose(instance * .3F, -instance * .25F);
                    model.render(tiled, consumers, instance % 2 == 0 ? light : 0x004000A0,
                            perPlayerPose, tiled.peek(), threshold);
                }
            }
            cpu.draw();
            if (worldCpu) CosmeticsWorldBatch.end();
            if (gpu) {
                int active = GL11C.glGetInteger(org.lwjgl.opengl.GL13C.GL_ACTIVE_TEXTURE);
                com.mojang.blaze3d.platform.GlStateManager._activeTexture(org.lwjgl.opengl.GL13C.GL_TEXTURE3);
                int previous = GL11C.glGetInteger(org.lwjgl.opengl.GL31C.GL_TEXTURE_BINDING_BUFFER);
                int sentinel = GL11C.glGenTextures();
                int previousBuffer = GL11C.glGetInteger(org.lwjgl.opengl.GL31C.GL_TEXTURE_BUFFER);
                int sentinelBuffer = org.lwjgl.opengl.GL15C.glGenBuffers();
                com.mojang.blaze3d.platform.GlStateManager._glBindBuffer(org.lwjgl.opengl.GL31C.GL_TEXTURE_BUFFER, sentinelBuffer);
                GL11C.glBindTexture(org.lwjgl.opengl.GL31C.GL_TEXTURE_BUFFER, sentinel);
                com.mojang.blaze3d.platform.GlStateManager._activeTexture(active);
                try {
                    CosmeticsWorldBatch.end();
                    if (GL11C.glGetInteger(org.lwjgl.opengl.GL13C.GL_ACTIVE_TEXTURE) != active) throw new AssertionError("GPU changed active texture");
                    if (GL11C.glGetInteger(org.lwjgl.opengl.GL31C.GL_TEXTURE_BUFFER) != sentinelBuffer) throw new AssertionError("GPU changed caller's bone buffer");
                    com.mojang.blaze3d.platform.GlStateManager._activeTexture(org.lwjgl.opengl.GL13C.GL_TEXTURE3);
                    if (GL11C.glGetInteger(org.lwjgl.opengl.GL31C.GL_TEXTURE_BINDING_BUFFER) != sentinel) throw new AssertionError("GPU changed caller's bone texture");
                } finally {
                    if (scenario == 8) setField(CosmeticsGpuRenderer.class, "paletteLimit", paletteLimit);
                    com.mojang.blaze3d.platform.GlStateManager._activeTexture(org.lwjgl.opengl.GL13C.GL_TEXTURE3);
                    GL11C.glBindTexture(org.lwjgl.opengl.GL31C.GL_TEXTURE_BUFFER, previous);
                    GL11C.glDeleteTextures(sentinel);
                    com.mojang.blaze3d.platform.GlStateManager._glBindBuffer(org.lwjgl.opengl.GL31C.GL_TEXTURE_BUFFER, previousBuffer);
                    org.lwjgl.opengl.GL15C.glDeleteBuffers(sentinelBuffer);
                    com.mojang.blaze3d.platform.GlStateManager._activeTexture(active);
                }
                if (GL11C.glGetError() != GL11C.GL_NO_ERROR) throw new AssertionError("GPU palette rendering left an OpenGL error");
            }
            GL11C.glFinish();
            return net.minecraft.client.util.ScreenshotRecorder.takeScreenshot(framebuffer);
        }
    }

    private static Object field(Object target, String name) {
        try {
            Class<?> type = target instanceof Class<?> clazz ? clazz : target.getClass();
            Field field = type.getDeclaredField(name);
            field.setAccessible(true);
            return field.get(target instanceof Class<?> ? null : target);
        } catch (Exception error) { throw new AssertionError(error); }
    }

    private static void setField(Object target, String name, Object value) {
        try {
            Class<?> type = target instanceof Class<?> clazz ? clazz : target.getClass();
            Field field = type.getDeclaredField(name);
            field.setAccessible(true);
            field.set(target instanceof Class<?> ? null : target, value);
        } catch (Exception error) { throw new AssertionError(error); }
    }

    private static net.minecraft.client.option.KeyBinding logicalZoomKey() {
        try {
            return (net.minecraft.client.option.KeyBinding) field(Class.forName("com.logicalgeekboy.logical_zoom.LogicalZoom"), "keyBinding");
        } catch (ClassNotFoundException error) {
            throw new AssertionError("Loaded zoom mod could not be inspected", error);
        }
    }

    private static double median(double[] values) { double[] sorted = values.clone(); Arrays.sort(sorted); return sorted[sorted.length / 2]; }
    private void require(boolean condition, String message) { checks++; if (!condition) throw new AssertionError(message); }
}
