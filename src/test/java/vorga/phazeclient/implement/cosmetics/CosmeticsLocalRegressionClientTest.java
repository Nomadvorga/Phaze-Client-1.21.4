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

public final class CosmeticsLocalRegressionClientTest implements FabricClientGameTest {
    private static final boolean BASELINE = Boolean.getBoolean("phaze.cosmetics.baseline");
    private static final boolean SMALL_GROUP = Boolean.getBoolean("phaze.cosmetics.smallGroup");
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
                if (!SMALL_GROUP) client.player.setPosition(0, 200, 0);
                client.player.setVelocity(0, 0, 0);
                client.player.setYaw(0); client.player.setPitch(0);
                Theme.getInstance().hideAllOtherCosmetics.setValue(false);
            });
            context.waitTicks(400);
            if (!BASELINE) context.runOnClient(this::checkNativeBridgeOrder);
            if (SMALL_GROUP) context.runOnClient(this::compareGpuPixels);
            if (!BASELINE && !SMALL_GROUP) context.runOnClient(client -> {
                checkDistanceRendering(client);
                compareGpuPixels(client);
                checkGpuIndexRanges();
                parityInstances = ((Number) field(CosmeticsGpuRenderer.class, "instances")).longValue();
                parityDraws = ((Number) field(CosmeticsGpuRenderer.class, "draws")).longValue();
            });
            StringBuilder report = new StringBuilder("1280x720, 70 degree FOV, same world/camera; frame time includes glFinish; "
                    + WARMUP_FRAMES + " warmup + " + MEASURE_FRAMES + " measured frames per sample.\n");
            for (int count : SMALL_GROUP ? new int[]{1, 3, 5} : new int[]{20, 50, 100}) {
                context.runOnClient(client -> spawn(client, count));
                context.waitTicks(40);
                if (SMALL_GROUP) context.runOnClient(client -> players.forEach(owner ->
                        require(CosmeticsSyncService.getInstance().wingSelectionFor(owner.getUuid()) != null, "remote outfit loaded")));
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
                    if (SMALL_GROUP) {
                        require(CosmeticsRenderer.renderCostSnapshot().size() >= count * 5, "distinct outfits rendered");
                        require(GL11C.glGetError() == GL11C.GL_NO_ERROR, "small group draws without GL errors");
                    } else checkPoseSharing();
                });
                context.waitTicks(3);
                System.out.println("Crowd screenshot: " + context.takeScreenshot("cosmetics-crowd-" + count));
            }
            if (SMALL_GROUP) {
                System.out.println("Small group checks passed: " + checks);
                return;
            }
            if (!BASELINE) context.runOnClient(client -> {
                normalProjection = ((Number) field(CosmeticsRenderer.class, "frameProjectionScale")).doubleValue();
                normalLodDistance = ((Number) field(((Map<?, ?>) field(CosmeticsRenderer.class, "PLAYER_CONTEXTS")).get(100_004), "distanceSq")).doubleValue();
            });
            context.runOnClient(client -> client.options.getFov().setValue(30));
            context.waitTicks(10);
            if (!BASELINE) context.runOnClient(client -> {
                require(CosmeticsRenderer.effectiveAnimationTime(64, .123456) == .123456, "near animation remains continuous");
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
                var models = (CosmeticModelCache<BlockbenchWingModel>) field(CosmeticsRenderer.class, "MODELS");
                var resident = residentAssets(models);
                long before = ((Number) field(CosmeticsGpuRenderer.class, "instances")).longValue();
                try {
                    CosmeticsRenderer.class.getMethod("releaseRenderBuffers").invoke(null);
                } catch (ReflectiveOperationException error) {
                    throw new AssertionError("Cannot exercise cosmetic resource lifecycle", error);
                }
                require(((Map<?, ?>) field(CosmeticsGpuRenderer.class, "meshes")).isEmpty(), "GPU meshes released at resource boundary");
                require(((List<?>)field(CosmeticsGpuRenderer.class,"active")).isEmpty(), "shared bone staging memory freed at resource boundary");
                restoreResidentAssets(models, resident);
                require(((Number) field(CosmeticsGpuRenderer.class, "instances")).longValue() == before,
                        "Asset preparation does not emit GPU cosmetic instances");
                require(((Map<?, ?>) field(CosmeticsGpuRenderer.class, "meshes")).isEmpty(),
                        "Asset preparation leaves GPU meshes released");
                require(((List<?>) field(CosmeticsGpuRenderer.class, "active")).isEmpty(),
                        "Asset preparation leaves frame staging empty");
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
        System.out.println("Cosmetics local regression client checks passed: " + checks);
    }

    private Map<String, CosmeticModelCache.Version> residentAssets(CosmeticModelCache<BlockbenchWingModel> models) {
        var resident = new java.util.LinkedHashMap<String, CosmeticModelCache.Version>();
        for (Object key : ((Map<?, ?>) field(models, "installed")).keySet()) {
            String id = (String) key;
            var version = models.version(id);
            require(version != null && id.equals(version.entry().name()), "Resident model key matches its asset version");
            resident.put(id, version);
        }
        return Map.copyOf(resident);
    }

    private void restoreResidentAssets(CosmeticModelCache<BlockbenchWingModel> models,
                                       Map<String, CosmeticModelCache.Version> resident) {
        for (var asset : resident.entrySet()) {
            var version = asset.getValue();
            var entry = version.entry();
            BlockbenchWingModel model = null;
            try {
                require(asset.getKey().equals(entry.name()) && version.equals(CosmeticModelCache.Version.read(entry)),
                        "Resident asset identity remains unchanged across release");
                model = BlockbenchWingModel.load(entry.file(), entry.textureVariant(), entry.type(), entry.attachmentGroup());
                require(version.equals(CosmeticModelCache.Version.read(entry)), "Resident asset version stays stable during preparation");
                model.registerTextures(Integer.toUnsignedString(entry.hashCode(), 16));
                models.install(version, model);
            } catch (java.io.IOException failure) {
                throw new AssertionError("Cannot prepare resident cosmetic asset " + asset.getKey(), failure);
            } finally {
                if (model != null && models.get(asset.getKey()) != model) model.close();
            }
        }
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
            uuid = new UUID((uuid.getMostSignificantBits() & ~0xf000L) | 0x2000L, uuid.getLeastSignificantBits());
            var player = new OtherClientPlayerEntity(client.world, new GameProfile(uuid, "PhazeBench" + i));
            player.setId(100_000 + i);
            double x = SMALL_GROUP ? client.player.getX() + (i - (count - 1) * .5) * 2.4 : (i % 10 - 4.5) * 2.4;
            double y = SMALL_GROUP ? client.player.getY() : 200;
            double z = SMALL_GROUP ? client.player.getZ() + 6 : 22 + (i / 10) * 2.8;
            player.setPosition(x, y, z);
            player.lastRenderX = player.prevX = x;
            player.lastRenderY = player.prevY = y;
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
                case JACKET, PET, AURA, GLOVES, BOOTS, HAND_EFFECT, TAIL, NECK, HALO -> SMALL_GROUP
                        ? CosmeticsCatalog.entries().stream().filter(entry -> entry.type() == type).skip(index)
                        .findFirst().orElseThrow().id() : null;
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
        long uploads = BASELINE ? 0 : palettePages();
        var thread = java.lang.management.ManagementFactory.getThreadMXBean();
        var caps = org.lwjgl.opengl.GL.getCapabilities();
        boolean timer = caps.OpenGL33 || caps.GL_ARB_timer_query;
        int begin = timer ? org.lwjgl.opengl.GL15C.glGenQueries() : 0;
        int end = timer ? org.lwjgl.opengl.GL15C.glGenQueries() : 0;
        if (timer) org.lwjgl.opengl.GL33C.glQueryCounter(begin, org.lwjgl.opengl.GL33C.GL_TIMESTAMP);
        long cpuStart = thread.getCurrentThreadCpuTime();
        long uploadBytes = BASELINE ? 0 : paletteBytes();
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
        if (equipped && !BASELINE) System.out.printf(Locale.ROOT, "Crowd cosmetic palette allocations: %.1f pages/frame, %.1f KiB/frame%n",
                (palettePages() - uploads) / (double) MEASURE_FRAMES,
                (paletteBytes() - uploadBytes) / (MEASURE_FRAMES * 1024.0));
        if (equipped && !BASELINE) System.out.printf(Locale.ROOT, "Crowd render CPU %.3f ms/frame%n",
                cpuTime / (MEASURE_FRAMES * 1e6));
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
        for (Object cached : ((Map<?, ?>) field(field(CosmeticsRenderer.class, "MODELS"),"installed")).values()) {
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
        long gpuBytes=0,streamBytes=0;
        for(Object mesh:new java.util.HashSet<>(((Map<?,?>)field(CosmeticsGpuRenderer.class,"meshes")).values())){
            gpuBytes+=((Number)field(mesh,"indices")).longValue()/6*4*36+((Number)field(mesh,"indices")).longValue()*4;
            for(Object page:(List<?>)field(mesh,"pages"))streamBytes+=((java.nio.ByteBuffer)field(page,"data")).capacity();
        }
        System.out.println("Cosmetic native palette staging="+streamBytes+"; immutable GPU geometry="+gpuBytes);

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
            for (int quads : new int[]{1, 17, 257}) for (float reflection : new float[]{1, -1}) {
                float[] data = new float[quads * 23];
                for (int i = 0; i < data.length; i++) data[i] = (float) Math.sin(i * .71) * 2;
                MatrixStack matrices = new MatrixStack();
                matrices.translate(4.25, -1.5, .375);
                matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Y.rotationDegrees(37));
                matrices.scale(reflection * .75F, 1.2F, .3F);
                try (var a = new BufferAllocator(32); var b = new BufferAllocator(32)) {
                    var expected = new BufferBuilder(a, VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL);
                    var actual = new BufferBuilder(b, VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL);
                    VertexConsumer decorated = new ForwardingConsumer(expected);
                    for (int pass = 0; pass < 3; pass++) {
                        emit.invoke(null, data, decorated, matrices.peek(), 0x007000D0, 0x8F12AB34);
                        require(actual instanceof CosmeticsBatchWriter, "vanilla buffer exposes bulk vertex writing");
                        // Exercise the real bulk dispatch, including its reflected-winding scalar fallback.
                        if (reflection > 0) {
                            require(((CosmeticsBatchWriter) actual).phaze$writeCosmetics(data, matrices.peek(), 0x007000D0, 0x8F12AB34),
                                    "native entity batch accepted");
                        } else emit.invoke(null, data, actual, matrices.peek(), 0x007000D0, 0x8F12AB34);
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

    /** Actual normal entity boundary, independent of the matched-schedule geometry comparator. */
    private void checkNativeBridgeOrder(MinecraftClient client) {
        require(!vorga.phazeclient.api.system.hud.HudCapture.isActive()
                        && CosmeticsRenderer.activePreviewFramebuffer() == null && org.lwjgl.opengl.GL.getCapabilities().OpenGL32,
                "normal bridge starts outside caller captures on the actual native GL32 path");
        assertBridgeIdle("entry");
        Object world = field(CosmeticsRenderer.class, "WORLD");
        Object callerBuffers = field(world, "buffers");
        var main = client.getFramebuffer();
        byte[] mainPixels = vorga.phazeclient.testsupport.ClientGpu.readRgba(main);
        var entry = CosmeticsState.getInstance().resolveEntry("void_rings");
        try (var cosmeticState = CosmeticGpuScope.capture();
             var callerState = vorga.phazeclient.api.system.hud.Render2DState.capture()) {
            var model = BlockbenchWingModel.load(entry.file(), entry.textureVariant(), entry.type(), entry.attachmentGroup());
            try {
                model.registerTextures("normal-bridge-void-rings");
                var textures = (List<?>) field(model, "textures");
                require(textures.size() == 2, "normal bridge uses the exact two-texture void_rings scene");
                var vfx = (RenderLayer) field(textures.get(0), "layer");
                var surface = (RenderLayer) field(textures.get(1), "layer");
                var surfaceId = (net.minecraft.util.Identifier) field(textures.get(1), "id");
                require(vfx != surface && vfx.isTranslucent() && !surface.isTranslucent()
                                && !(boolean) field(textures.get(0), "binaryGlow"),
                        "normal bridge scene has partial-alpha VFX and a distinct native cutout surface");
                try (var expected = captureBridgeScene(client, model, surface, vfx, surfaceId, 0);
                     var reversed = captureBridgeScene(client, model, surface, vfx, surfaceId, 1);
                     var actual = captureBridgeScene(client, model, surface, vfx, surfaceId, 2)) {
                    int[] negative = bridgePixelDifference(expected, reversed);
                    int[] observed = bridgePixelDifference(expected, actual);
                    expected.writeTo(client.runDirectory.toPath().resolve("bridge-void-rings-reference.png"));
                    reversed.writeTo(client.runDirectory.toPath().resolve("bridge-void-rings-reversed.png"));
                    actual.writeTo(client.runDirectory.toPath().resolve("bridge-void-rings-actual.png"));
                    System.out.println("COSMETIC_NORMAL_BRIDGE reverse visible=" + negative[0] + ", changed>5=" + negative[1]
                            + "; actual visible=" + observed[0] + ", changed>5=" + observed[1]);
                    require(negative[0] > 100 && !(negative[1] < negative[0] * .015 + 8),
                            "normal bridge reversed-order image is rejected by the original pixel predicate");
                    require(observed[0] > 100 && observed[1] < observed[0] * .015 + 8,
                            "actual endEntityBatch matches independent reference97df surface-before-VFX pixels");
                }
            } finally { model.close(); }
        } catch (java.io.IOException error) { throw new AssertionError("Normal bridge pixel gate failed", error); }
        assertBridgeIdle("healthy exit");
        require(field(CosmeticsRenderer.class, "WORLD") == world
                        && (callerBuffers == null || field(world, "buffers") == callerBuffers),
                "normal bridge preserves the existing world provider and native buffers identity");
        require(client.getFramebuffer() == main
                        && Arrays.equals(mainPixels, vorga.phazeclient.testsupport.ClientGpu.readRgba(main)),
                "normal bridge leaves caller logical target and main pixels unchanged");
    }

    private net.minecraft.client.texture.NativeImage captureBridgeScene(MinecraftClient client, BlockbenchWingModel model,
            RenderLayer surface, RenderLayer vfx, net.minecraft.util.Identifier surfaceId, int pass) {
        assertBridgeIdle("pass " + pass);
        var target = vorga.phazeclient.testsupport.ClientGpu.framebuffer("normal cosmetic bridge " + pass, 1280, 720, true);
        try (var state = vorga.phazeclient.api.system.hud.Render2DState.capture();
             var capture = vorga.phazeclient.api.system.hud.HudCapture.begin(target);
             var allocator = new BufferAllocator(4096);
             var surfaceAllocator = new BufferAllocator(4096);
             var vfxAllocator = new BufferAllocator(4096)) {
            var projection = new org.joml.Matrix4f().setOrtho(-4, 4, -2.25F, 2.25F, -100, 100);
            com.mojang.blaze3d.systems.RenderSystem.disableScissor();
            com.mojang.blaze3d.systems.RenderSystem.setProjectionMatrix(projection,
                    com.mojang.blaze3d.systems.ProjectionType.ORTHOGRAPHIC);
            com.mojang.blaze3d.systems.RenderSystem.getModelViewStack().identity();
            com.mojang.blaze3d.systems.RenderSystem.setShaderColor(1, 1, 1, 1);
            com.mojang.blaze3d.systems.RenderSystem.setShaderFog(net.minecraft.client.render.Fog.DUMMY);
            net.minecraft.client.render.DiffuseLighting.enableForLevel();
            com.mojang.blaze3d.systems.RenderSystem.depthMask(true);
            com.mojang.blaze3d.systems.RenderSystem.colorMask(true, true, true, true);
            GL11C.glClearDepth(1);
            target.setClearColor(0, 0, 0, 1); target.clear(); target.beginWrite(true);
            require(client.getFramebuffer() == target, "normal bridge native MAIN target is the owned capture");
            model.animate("idle", .1875);
            MatrixStack matrices = new MatrixStack();
            matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Y.rotationDegrees(22));
            matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_X.rotationDegrees(-12));
            model.transformToAttachment(matrices, 0, 0, 0, 1, false, 0);
            matrices.translate(-.44, 0, 0);
            var source = net.minecraft.client.render.VertexConsumerProvider.immediate(allocator);
            if (pass == 2) {
                drawActualBridge(client, model, matrices, source, surfaceId, vfx, projection);
            } else {
                var surfaceLayers = new java.util.LinkedHashMap<RenderLayer, BufferAllocator>();
                var vfxLayers = new java.util.LinkedHashMap<RenderLayer, BufferAllocator>();
                surfaceLayers.put(surface, surfaceAllocator); vfxLayers.put(vfx, vfxAllocator);
                var surfaceCpu = net.minecraft.client.render.VertexConsumerProvider.immediate(surfaceLayers, allocator);
                var vfxCpu = net.minecraft.client.render.VertexConsumerProvider.immediate(vfxLayers, allocator);
                net.minecraft.client.render.VertexConsumerProvider reference = layer -> {
                    if (layer == surface) return surfaceCpu.getBuffer(layer);
                    if (layer == vfx) return vfxCpu.getBuffer(layer);
                    throw new AssertionError("Unknown independently expected void_rings layer: " + layer);
                };
                model.renderLimb("right_arm_attachment", matrices, reference, 0x00F000F0, false);
                if (pass == 0) { surfaceCpu.draw(); vfxCpu.draw(); }
                else { vfxCpu.draw(); surfaceCpu.draw(); }
            }
            require(GL11C.glGetError() == GL11C.GL_NO_ERROR, "normal bridge pass has no OpenGL error");
            capture.commit();
            GL11C.glFinish();
            return net.minecraft.client.util.ScreenshotRecorder.takeScreenshot(target);
        } finally { vorga.phazeclient.api.system.render.FramebufferDisposal.delete(target); }
    }

    private void drawActualBridge(MinecraftClient client, BlockbenchWingModel model, MatrixStack matrices,
            net.minecraft.client.render.VertexConsumerProvider.Immediate source,
            net.minecraft.util.Identifier surfaceId, RenderLayer vfx, org.joml.Matrix4f projection) {
        Object world = field(CosmeticsRenderer.class, "WORLD");
        Throwable first = null;
        boolean frame = false, batch = false, endAttempted = false;
        try {
            CosmeticsRenderer.beginWorldFrame(new org.joml.Matrix4f(), projection, client.gameRenderer.getCamera(), 0);
            frame = true;
            long instances = CosmeticsGpuRenderer.instances, draws = CosmeticsGpuRenderer.draws;
            CosmeticsRenderer.beginEntityBatch(source); batch = true;
            require(CosmeticsRenderer.batchingConsumers(source) == world,
                    "actual native entity source is routed through the existing WORLD bridge");
            model.renderLimb("right_arm_attachment", matrices, source, 0x00F000F0, false);
            var active = (List<?>) field(CosmeticsGpuRenderer.class, "active");
            require(active.size() == 1 && surfaceId.equals(field(active.getFirst(), "texture"))
                            && !(boolean) field(active.getFirst(), "trail") && ((Number) field(active.getFirst(), "count")).intValue() == 1,
                    "normal bridge submits exactly the known one-hand surface mesh");
            Object buffers = field(world, "buffers");
            require((boolean) field(world, "dirty") && buffers != null
                            && ((Map<?, ?>) field(buffers, "pending")).keySet().equals(java.util.Set.of(vfx)),
                    "normal bridge owns exactly the known partial-alpha VFX fallback work");
            endAttempted = true;
            CosmeticsRenderer.endEntityBatch();
            require(CosmeticsGpuRenderer.instances > instances && CosmeticsGpuRenderer.draws > draws,
                    "normal bridge positive control rasterizes the actual instanced backend");
            require(((Map<?, ?>) field(source, "pending")).isEmpty(), "normal entity source retains no unflushed fixture vertices");
        } catch (RuntimeException | Error failure) { first = failure; }
        finally {
            if (batch && !endAttempted) {
                try { CosmeticsRenderer.endEntityBatch(); }
                catch (RuntimeException | Error cleanup) { if (first == null) first = cleanup; else first.addSuppressed(cleanup); }
            }
            // Entry had no work and this task submitted only the pinned scene. Never retry the bridge after a GPU throw.
            // Drain only proven fixture-owned fallback under this still-owned capture, retaining the first failure.
            if (first != null && batch && (boolean) field(world, "dirty")) {
                try { ((CosmeticsWorldBatch) world).draw(); }
                catch (RuntimeException | Error cleanup) { first.addSuppressed(cleanup); }
            }
            if (frame) {
                try { CosmeticsRenderer.endWorldFrame(); }
                catch (RuntimeException | Error cleanup) { if (first == null) first = cleanup; else first.addSuppressed(cleanup); }
            }
        }
        if (first instanceof RuntimeException failure) throw failure;
        if (first instanceof Error failure) throw failure;
        assertBridgeIdle("actual bridge completed");
    }

    private void assertBridgeIdle(String where) {
        require(!(boolean) field(CosmeticsRenderer.class, "worldFrameActive")
                        && field(CosmeticsRenderer.class, "entitySource") == null
                        && ((ThreadLocal<?>) field(CosmeticsRenderer.class, "PREVIEW")).get() == null,
                "normal bridge runs between native frames without a caller entity/preview scope: " + where);
        require(!vorga.phazeclient.api.system.render.IrisCompat.isShaderPackInUse()
                        && !vorga.phazeclient.api.system.render.IrisCompat.isShadowPass(),
                "normal bridge GPU gate requires the ordinary non-Iris non-shadow world path");
        require(((List<?>) field(CosmeticsGpuRenderer.class, "active")).isEmpty()
                        && ((Number) field(CosmeticsGpuRenderer.class, "trailRunCount")).intValue() == 0,
                "normal bridge never consumes caller pending GPU/trail work: " + where);
        for (Object mesh : new java.util.HashSet<>(((Map<?, ?>) field(CosmeticsGpuRenderer.class, "meshes")).values())) {
            require(((Number) field(mesh, "count")).intValue() == 0, "normal bridge enters with empty mesh instances");
            for (Object page : (List<?>) field(mesh, "pages"))
                require(((java.nio.ByteBuffer) field(page, "data")).position() == 0, "normal bridge enters with empty palette pages");
        }
        for (String name : new String[]{"WORLD", "trailBuffers"}) {
            Object world = field(CosmeticsRenderer.class, name), buffers = field(world, "buffers");
            require(!(boolean) field(world, "dirty") && (buffers == null
                            || ((Map<?, ?>) field(buffers, "pending")).isEmpty() && field(buffers, "currentLayer") == null),
                    "normal bridge preserves caller native fallback queues: " + name + " " + where);
        }
    }

    private static int[] bridgePixelDifference(net.minecraft.client.texture.NativeImage expected,
                                               net.minecraft.client.texture.NativeImage actual) {
        int visible = 0, changed = 0;
        for (int y = 0; y < expected.getHeight(); y++) for (int x = 0; x < expected.getWidth(); x++) {
            int a = expected.getColorArgb(x, y), b = actual.getColorArgb(x, y);
            if ((a & 0x00FFFFFF) != 0 || (b & 0x00FFFFFF) != 0) visible++;
            int difference = 0;
            for (int shift = 0; shift < 32; shift += 8)
                difference = Math.max(difference, Math.abs((a >>> shift & 255) - (b >>> shift & 255)));
            if (difference > 5) changed++;
        }
        return new int[]{visible, changed};
    }


    private void compareGpuPixels(MinecraftClient client) {
        try (var saved = vorga.phazeclient.api.system.hud.Render2DState.capture()) {
            com.mojang.blaze3d.systems.RenderSystem.disableScissor();
            com.mojang.blaze3d.systems.RenderSystem.setProjectionMatrix(new org.joml.Matrix4f().setOrtho(-4, 4, -2.25F, 2.25F, -100, 100),
                    com.mojang.blaze3d.systems.ProjectionType.ORTHOGRAPHIC);
            com.mojang.blaze3d.systems.RenderSystem.getModelViewStack().identity();
            com.mojang.blaze3d.systems.RenderSystem.setShaderColor(1, 1, 1, 1);
            CosmeticsGpuRenderer.beginFrame();
            for (String name : SMALL_GROUP ? new String[]{"runic_wrist_rings", "glowing_blue_comet_tail", "void_rings", "glass_snowglobe_pet"}
                    : new String[]{"angel_wings", "butterfly_wings", "demon_wings", "frog", "red_dragon_wings", "abyssal_jellyfish_wings", "clockwork_brass_wings",
                    "snowflake_ice_crystal_wings", "stained_glass_sunburst_wings", "astral_constellation_wings", "emerald_peacock_fan_tail", "glass_snowglobe_pet",
                    "pastel_pink_pleated_hoodie", "pastel_blue_goth_mitts", "pastel_pink_platform_stockings", "void_rings"}) {
                var entry = CosmeticsState.getInstance().resolveEntry(name);
                var model = BlockbenchWingModel.load(entry.file(), entry.textureVariant(), entry.type(), entry.attachmentGroup());
                try {
                    model.registerTextures("gpu-pixel-check-" + name);
                    if (name.equals("angel_wings") && (boolean) field(CosmeticsGpuRenderer.class, "compatible")) {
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
                                var meshes = (Map<?, ?>) field(CosmeticsGpuRenderer.class, "meshes");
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
                        var phases = new java.util.LinkedHashMap<RenderLayer, Boolean>();
                        try (var gpu = captureModel(client, model, matrices, light, pose, true, scenario, entry.type(), phases);
                             var cpu = captureModel(client, model, matrices, light, pose, false, scenario, entry.type(), phases)) {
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
        var original = new BlockbenchWingModel.GeometryBatch(List.of(), 0, new float[46]);
        var alias = new BlockbenchWingModel.GeometryBatch(List.of(), 0, new float[46]);
        var trailMesh = new CosmeticsGpuRenderer.Mesh(List.of(original), net.minecraft.util.Identifier.ofVanilla("textures/misc/white.png"), true);
        try {
            require(Arrays.equals(trailMesh.selection(List.of(alias), List.of(alias)), new int[]{0, 1}),
                    "content-shared trail meshes resolve independently decoded batch selections");
        } finally { trailMesh.close(); }
        for(int quads:new int[]{16384,16385}){
            float[] geometry=new float[quads*23];
            for(int q=0;q<quads;q++)for(int v=0;v<4;v++){geometry[q*23+v*5]=q;geometry[q*23+v*5+1]=v;}
            var part=new BlockbenchWingModel.GeometryBatch(List.of(),0,geometry);
            var mesh=new CosmeticsGpuRenderer.Mesh(List.of(part),net.minecraft.util.Identifier.ofVanilla("textures/misc/white.png"),false);
            try {
                require(mesh.indices==quads*6,"large immutable mesh accepted");
                // This native backend always uses UINT32, which also preserves the 65535/65536 boundary.
                int previous=GL11C.glGetInteger(org.lwjgl.opengl.GL15C.GL_ARRAY_BUFFER_BINDING);
                org.lwjgl.opengl.GL15C.glBindBuffer(org.lwjgl.opengl.GL15C.GL_ARRAY_BUFFER,mesh.baseIndices);
                try(var stack=org.lwjgl.system.MemoryStack.stackPush()){
                    var tail=stack.malloc(24);org.lwjgl.opengl.GL15C.glGetBufferSubData(org.lwjgl.opengl.GL15C.GL_ARRAY_BUFFER,(quads-1L)*24,tail);
                    int v=(quads-1)*4;for(int expected:new int[]{v,v+1,v+2,v+2,v+3,v})require(tail.getInt()==expected,"last quad has no index truncation");
                }finally{org.lwjgl.opengl.GL15C.glBindBuffer(org.lwjgl.opengl.GL15C.GL_ARRAY_BUFFER,previous);}
            }finally{mesh.close();}
        }
        require(GL11C.glGetError()==GL11C.GL_NO_ERROR,"large index buffers release without OpenGL errors");
    }

    private static net.minecraft.client.texture.NativeImage captureModel(MinecraftClient client,BlockbenchWingModel model,MatrixStack matrices,
            int light,CosmeticsPhysics.Pose pose,boolean gpu,int scenario,CosmeticsState.CosmeticType type){
        return captureModel(client, model, matrices, light, pose, gpu, scenario, type, null);
    }

    private static net.minecraft.client.texture.NativeImage captureModel(MinecraftClient client,BlockbenchWingModel model,MatrixStack matrices,
            int light,CosmeticsPhysics.Pose pose,boolean gpu,int scenario,CosmeticsState.CosmeticType type, Map<RenderLayer, Boolean> phases){
        var target=client.getFramebuffer();target.setClearColor(0,0,0,1);com.mojang.blaze3d.systems.RenderSystem.depthMask(true);target.clear();target.beginWrite(true);
        var batch=new CosmeticsWorldBatch();long instances=CosmeticsGpuRenderer.instances;
        try(var allocator=new BufferAllocator(4096);
            var reference = gpu || phases == null || phases.isEmpty() ? null : new PixelPhaseReference(phases)){
            var cpu=net.minecraft.client.render.VertexConsumerProvider.immediate(allocator);
            CosmeticsGpuRenderer.beginFrame();
            net.minecraft.client.render.VertexConsumerProvider consumers=gpu?batch:reference == null?cpu::getBuffer:reference;
            emitScene(model,matrices,consumers,light,pose,scenario,type);
            if(!gpu) { if (reference == null) cpu.draw(); else reference.draw(); }
            else{
                if (phases != null) recordPixelPhases(model, batch, phases);
                int active=GL11C.glGetInteger(org.lwjgl.opengl.GL13C.GL_ACTIVE_TEXTURE);
                int vao=GL11C.glGetInteger(org.lwjgl.opengl.GL30C.GL_VERTEX_ARRAY_BINDING),array=GL11C.glGetInteger(org.lwjgl.opengl.GL15C.GL_ARRAY_BUFFER_BINDING),program=GL11C.glGetInteger(org.lwjgl.opengl.GL20C.GL_CURRENT_PROGRAM);
                com.mojang.blaze3d.platform.GlStateManager._activeTexture(org.lwjgl.opengl.GL13C.GL_TEXTURE3);
                int previous=GL11C.glGetInteger(org.lwjgl.opengl.GL31C.GL_TEXTURE_BINDING_BUFFER),previousBuffer=GL11C.glGetInteger(org.lwjgl.opengl.GL31C.GL_TEXTURE_BUFFER);
                int sentinel=GL11C.glGenTextures(),sentinelBuffer=org.lwjgl.opengl.GL15C.glGenBuffers();
                com.mojang.blaze3d.platform.GlStateManager._glBindBuffer(org.lwjgl.opengl.GL31C.GL_TEXTURE_BUFFER,sentinelBuffer);GL11C.glBindTexture(org.lwjgl.opengl.GL31C.GL_TEXTURE_BUFFER,sentinel);
                com.mojang.blaze3d.platform.GlStateManager._activeTexture(active);
                try{
                    CosmeticsGpuRenderer.draw(false);batch.draw();
                    if(GL11C.glGetInteger(org.lwjgl.opengl.GL13C.GL_ACTIVE_TEXTURE)!=active)throw new AssertionError("GPU changed active texture");
                    if(GL11C.glGetInteger(org.lwjgl.opengl.GL31C.GL_TEXTURE_BUFFER)!=sentinelBuffer)throw new AssertionError("GPU changed caller bone buffer");
                    if(GL11C.glGetInteger(org.lwjgl.opengl.GL30C.GL_VERTEX_ARRAY_BINDING)!=vao||GL11C.glGetInteger(org.lwjgl.opengl.GL15C.GL_ARRAY_BUFFER_BINDING)!=array||GL11C.glGetInteger(org.lwjgl.opengl.GL20C.GL_CURRENT_PROGRAM)!=program)throw new AssertionError("GPU changed caller vertex/program state");
                    com.mojang.blaze3d.platform.GlStateManager._activeTexture(org.lwjgl.opengl.GL13C.GL_TEXTURE3);
                    if(GL11C.glGetInteger(org.lwjgl.opengl.GL31C.GL_TEXTURE_BINDING_BUFFER)!=sentinel)throw new AssertionError("GPU changed caller bone texture");
                }finally{
                    com.mojang.blaze3d.platform.GlStateManager._activeTexture(org.lwjgl.opengl.GL13C.GL_TEXTURE3);GL11C.glBindTexture(org.lwjgl.opengl.GL31C.GL_TEXTURE_BUFFER,previous);GL11C.glDeleteTextures(sentinel);
                    com.mojang.blaze3d.platform.GlStateManager._glBindBuffer(org.lwjgl.opengl.GL31C.GL_TEXTURE_BUFFER,previousBuffer);org.lwjgl.opengl.GL15C.glDeleteBuffers(sentinelBuffer);com.mojang.blaze3d.platform.GlStateManager._activeTexture(active);
                }
                if((boolean)field(CosmeticsGpuRenderer.class,"compatible") && gpuEligible(model, scenario)
                        && CosmeticsGpuRenderer.instances<=instances)throw new AssertionError("GPU positive control emitted no instances");
            }
            if(GL11C.glGetError()!=GL11C.GL_NO_ERROR)throw new AssertionError("GPU palette rendering left OpenGL error");
            GL11C.glFinish();return net.minecraft.client.util.ScreenshotRecorder.takeScreenshot(target);
        }finally{CosmeticsGpuRenderer.resetFrame();batch.clear();}
    }


    // The successful production submissions classify phases only. CPU geometry is emitted independently.
    private static void recordPixelPhases(BlockbenchWingModel model, CosmeticsWorldBatch batch,
                                          Map<RenderLayer, Boolean> phases) {
        if (!phases.isEmpty()) throw new AssertionError("Pixel phase classification must be fresh");
        var layersByTexture = new java.util.HashMap<net.minecraft.util.Identifier, java.util.Set<RenderLayer>>();
        for (Object texture : (List<?>) field(model, "textures")) {
            var id = (net.minecraft.util.Identifier) field(texture, "id");
            var layer = (RenderLayer) field(texture, "layer");
            if (id != null && layer != null) layersByTexture.computeIfAbsent(id, ignored -> new java.util.HashSet<>()).add(layer);
        }
        var fallbackLayers = (Map<?, ?>) field(batch, "layers");
        var successful = (List<?>) field(CosmeticsGpuRenderer.class, "active");
        for (Object layer : fallbackLayers.keySet()) phases.put((RenderLayer) layer, false);
        boolean nativeSortsSuccessful = false;
        RenderLayer commonSuccessfulLayer = null;
        boolean sameSuccessfulLayer = true, singleUseMeshes = true;
        for (Object submitted : successful) {
            var mesh = (CosmeticsGpuRenderer.Mesh) submitted;
            var layers = layersByTexture.get(mesh.texture);
            if (mesh.trail || layers == null || layers.size() != 1)
                throw new AssertionError("Unknown or ambiguous submitted pixel layer: " + mesh.texture);
            RenderLayer layer = layers.iterator().next();
            nativeSortsSuccessful |= layer.isTranslucent();
            if (commonSuccessfulLayer == null) commonSuccessfulLayer = layer;
            else sameSuccessfulLayer &= commonSuccessfulLayer == layer;
            singleUseMeshes &= mesh.count == 1;
            if (Boolean.FALSE.equals(phases.putIfAbsent(layer, true)))
                throw new AssertionError("One pixel layer spans submitted and fallback phases");
        }
        // A repeated mesh or several native layers can regroup the original successful emission.
        // Single-use meshes on one identical nontranslucent layer retain their first-use order.
        // Native Immediate sorts translucent quads; the instanced base-index draw does not.
        boolean matchedSuccessfulOrder = successful.size() == 1
                || successful.size() > 1 && sameSuccessfulLayer && singleUseMeshes;
        if (!matchedSuccessfulOrder || fallbackLayers.isEmpty() || nativeSortsSuccessful) phases.clear();
    }

    private static final class PixelPhaseReference implements net.minecraft.client.render.VertexConsumerProvider, AutoCloseable {
        private final Map<RenderLayer, Boolean> phases;
        private final java.util.LinkedHashMap<RenderLayer, BufferAllocator> submitted = new java.util.LinkedHashMap<>();
        private final java.util.LinkedHashMap<RenderLayer, BufferAllocator> fallback = new java.util.LinkedHashMap<>();
        private final BufferAllocator spare = new BufferAllocator(256);
        private final net.minecraft.client.render.VertexConsumerProvider.Immediate first =
                net.minecraft.client.render.VertexConsumerProvider.immediate(submitted, spare);
        private final net.minecraft.client.render.VertexConsumerProvider.Immediate second =
                net.minecraft.client.render.VertexConsumerProvider.immediate(fallback, spare);
        PixelPhaseReference(Map<RenderLayer, Boolean> phases) { this.phases = Map.copyOf(phases); }
        @Override public VertexConsumer getBuffer(RenderLayer layer) {
            Boolean phase = phases.get(layer);
            if (phase == null) throw new AssertionError("CPU emitted an unclassified pixel layer: " + layer);
            var layers = phase ? submitted : fallback;
            layers.computeIfAbsent(layer, ignored -> new BufferAllocator(4096));
            return (phase ? first : second).getBuffer(layer);
        }
        void draw() { first.draw(); second.draw(); }
        @Override public void close() {
            try { submitted.values().forEach(BufferAllocator::close); }
            finally { try { fallback.values().forEach(BufferAllocator::close); } finally { spare.close(); } }
        }
    }

    private static void emitScene(BlockbenchWingModel model,MatrixStack matrices,net.minecraft.client.render.VertexConsumerProvider consumers,
            int light,CosmeticsPhysics.Pose pose,int scenario,CosmeticsState.CosmeticType type){
        if(type==CosmeticsState.CosmeticType.JACKET||type==CosmeticsState.CosmeticType.GLOVES||type==CosmeticsState.CosmeticType.BOOTS||type==CosmeticsState.CosmeticType.HAND_EFFECT){
            boolean legs=type==CosmeticsState.CosmeticType.BOOTS,slim=!legs&&(scenario&1)!=0;
            if(type==CosmeticsState.CosmeticType.JACKET)model.renderBodyAttachment("body_attachment",matrices,consumers,light);
            for(int side:new int[]{-1,1}){matrices.push();try{matrices.translate(side*(legs?.21:.44),0,0);model.renderLimb((side<0?"right":"left")+(legs?"_leg_attachment":"_arm_attachment"),matrices,consumers,light,slim);}finally{matrices.pop();}}
        }else if(scenario<4)model.render(matrices,consumers,light,pose,matrices.peek());
        else for(int i=0;i<24;i++){
            var tiled=new MatrixStack();tiled.translate((i%6-2.5)*1.1,(i/6-1.5)*.9,0);tiled.scale(.23F,.23F,.23F);tiled.peek().getPositionMatrix().mul(matrices.peek().getPositionMatrix());tiled.peek().getNormalMatrix().mul(matrices.peek().getNormalMatrix());
            model.animate("idle",.037*i+((scenario&1)==0?.1875:1.48));float threshold=(scenario&2)==0||i%3==0?0:.08F;
            if(scenario==9){float boundary=Math.scalb(1F,i%4-6);threshold=i%2==0?boundary:Math.nextUp(boundary);}
            model.render(tiled,consumers,i%2==0?light:0x004000A0,i%2==0?pose:new CosmeticsPhysics.Pose(i*.3F,-i*.25F),tiled.peek(),threshold);
        }
    }
    private static boolean gpuEligible(BlockbenchWingModel model, int scenario) {
        // Partial-alpha textures use vanilla ordering on this native backend.
        // Scenario zero renders the complete model, so at least one supported opaque batch must instance.
        if (scenario != 0) return false;
        var textures = (List<?>) field(model, "textures");
        var batches = (List<?>) field(model, "animatedBatchesByTexture");
        for (int i = 0; i < textures.size(); i++) {
            Object texture = textures.get(i);
            var parts = (List<?>) batches.get(i);
            if (!(boolean) field(texture, "translucent") || (boolean) field(texture, "binaryGlow")) {
                long bones = parts.stream().map(part -> List.of(field(part, "parents"), field(part, "emissive"))).distinct().count();
                if (!parts.isEmpty() && bones <= 170) return true;
            }
        }
        return false;
    }
    private static long palettePages(){long n=0;for(Object mesh:new java.util.HashSet<>(((Map<?,?>)field(CosmeticsGpuRenderer.class,"meshes")).values()))n+=((List<?>)field(mesh,"pages")).size();return n;}
    private static long paletteBytes(){long n=0;for(Object mesh:new java.util.HashSet<>(((Map<?,?>)field(CosmeticsGpuRenderer.class,"meshes")).values()))for(Object page:(List<?>)field(mesh,"pages"))n+=((java.nio.ByteBuffer)field(page,"data")).capacity();return n;}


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
