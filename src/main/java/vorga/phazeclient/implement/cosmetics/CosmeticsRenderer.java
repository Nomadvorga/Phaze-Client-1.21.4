package vorga.phazeclient.implement.cosmetics;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.RotationAxis;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.LongAdder;

/** Client-side renderer for the curated Blockbench wing and head-cosmetic catalog. */
public final class CosmeticsRenderer {
    private static final Logger LOG = LoggerFactory.getLogger("PhazeCosmetics");
    private static final Map<String, CachedModel> MODELS = new HashMap<>();
    private static final Map<String, CosmeticsState.CosmeticEntry> ENTRIES = new ConcurrentHashMap<>();
    private static final Set<String> FAILED_MODELS = ConcurrentHashMap.newKeySet();
    private static final boolean PROFILE_RENDER_COSTS = Boolean.getBoolean("phaze.cosmetics.performance");
    private static final Map<String, RenderCostCounter> RENDER_COSTS = new ConcurrentHashMap<>();
    private static final ThreadLocal<String> PREVIEW_SELECTION = new ThreadLocal<>();
    private static final ThreadLocal<Float> PREVIEW_ALPHA = new ThreadLocal<>();
    private static final ThreadLocal<Float> PREVIEW_BODY_YAW = new ThreadLocal<>();
    private static final Map<ModelKey, BlockbenchWingModel> PREWARMED_MODELS = new ConcurrentHashMap<>();
    private static final Set<String> PREWARM_IN_FLIGHT = ConcurrentHashMap.newKeySet();
    private static final ExecutorService PREWARM_EXECUTOR = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "phaze-cosmetics-prewarm");
        thread.setDaemon(true);
        return thread;
    });
    private static volatile long prewarmGeneration;

    static final CosmeticsPhysics.Pose STATIC_POSE =
            new CosmeticsPhysics.Pose(0.0F, 0.0F, 0.0F, 0.0F);

    private CosmeticsRenderer() { }

    public static void renderLocalPlayer(MatrixStack matrices, VertexConsumerProvider consumers,
                                         PlayerEntityRenderState state, int light,
                                         MatrixStack.Entry stableLightingEntry) {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity self = client.player;
        if (self == null || client.world == null) return;
        Entity entity = client.world.getEntityById(state.id);
        if (!(entity instanceof PlayerEntity player)) return;
        boolean local = player.getId() == self.getId();
        String preview = PREVIEW_SELECTION.get();
        if (preview != null) {
            if (local) renderBodySelection(matrices, consumers, state, light,
                    stableLightingEntry, player, preview, true);
            return;
        }
        if (local) {
            if (client.options.getPerspective().isFirstPerson()) return;
            CosmeticsState settings = CosmeticsState.getInstance();
            if (settings.isWingEquipped()) {
                renderBodySelection(matrices, consumers, state, light,
                        stableLightingEntry, player, settings.getSelectedWing(), false);
            }
        } else if (vorga.phazeclient.implement.features.modules.client.Theme.getInstance()
                .renderOtherPlayerCosmetics.isValue()) {
            String selection = CosmeticsSyncService.getInstance().wingSelectionFor(player.getUuid());
            if (selection != null) {
                renderBodySelection(matrices, consumers, state, light,
                        stableLightingEntry, player, selection, false);
            }
        }
    }

    public static void renderHeadCosmetic(MatrixStack matrices, VertexConsumerProvider consumers,
                                          PlayerEntityRenderState state, int light,
                                          MatrixStack.Entry stableLightingEntry) {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity self = client.player;
        if (self == null || client.world == null) return;
        Entity entity = client.world.getEntityById(state.id);
        if (!(entity instanceof PlayerEntity player)) return;
        boolean local = player.getId() == self.getId();
        String selection;
        String preview = PREVIEW_SELECTION.get();
        if (preview != null) {
            if (!local) return;
            selection = preview;
        } else if (local) {
            CosmeticsState settings = CosmeticsState.getInstance();
            if (!settings.isHatEquipped() || client.options.getPerspective().isFirstPerson()) return;
            selection = settings.getSelectedHat();
        } else {
            if (!vorga.phazeclient.implement.features.modules.client.Theme.getInstance()
                    .renderOtherPlayerCosmetics.isValue()) return;
            selection = CosmeticsSyncService.getInstance().hatSelectionFor(player.getUuid());
        }
        renderHeadSelection(matrices, consumers, light, stableLightingEntry, selection);
    }

    private static void renderBodySelection(MatrixStack matrices, VertexConsumerProvider consumers,
                                            PlayerEntityRenderState state, int light,
                                            MatrixStack.Entry stableLightingEntry,
                                            PlayerEntity player, String selection,
                                            boolean preview) {
        CosmeticsState.CosmeticEntry entry = resolve(selection);
        if (entry == null || entry.type() != CosmeticsState.CosmeticType.WING) return;
        BlockbenchWingModel model = model(entry);
        if (model == null) return;

        CosmeticsPhysics.Pose physics = CosmeticsPhysics.getInstance().sample(
                player, state, preview, CosmeticsState.getInstance().getWingMotion());
        matrices.push();
        try {
            // Normalize the authored vertical bounds around the same point on
            // the upper back: wing packs differ in how far their feathers
            // extend above/below their hinge.
            model.transformToAttachment(matrices, 0.0F,
                    model.attachmentYForVisualCenter(0.20F),
                    0.14F + entry.attachmentDepthAdjustment(),
                    1.0F, true, 0.0F);
            model.rotateAroundRootX(matrices, physics.rootPitch());
            model.rotateAroundRootY(matrices, physics.rootYaw());
            long started = PROFILE_RENDER_COSTS ? System.nanoTime() : 0L;
            try {
                model.render(matrices, consumers, light, physics, stableLightingEntry);
            } finally {
                if (PROFILE_RENDER_COSTS) recordRenderCost(entry.name(), started);
            }
        } finally {
            matrices.pop();
        }
    }

    private static void renderHeadSelection(MatrixStack matrices, VertexConsumerProvider consumers,
                                            int light, MatrixStack.Entry stableLightingEntry,
                                            String selection) {
        CosmeticsState.CosmeticEntry entry = resolve(selection);
        if (entry == null || entry.type() != CosmeticsState.CosmeticType.HAT) return;
        BlockbenchWingModel model = model(entry);
        if (model == null) return;
        matrices.push();
        try {
            // Blockbench cosmetics use either a player-rig base near Y=30 or an
            // origin-local head_attachment marker. Both pivots align with the
            // top of the vanilla head; placing them at the head origin drops
            // the hat over the eyes.
            model.transformToAttachment(matrices, 0.0F, -0.5F, 0.0F,
                    1.0F, true, 0.0F);
            long started = PROFILE_RENDER_COSTS ? System.nanoTime() : 0L;
            try {
                model.render(matrices, consumers, light, STATIC_POSE, stableLightingEntry);
            } finally {
                if (PROFILE_RENDER_COSTS) recordRenderCost(entry.name(), started);
            }
        } finally {
            matrices.pop();
        }
    }

    private static CosmeticsState.CosmeticEntry resolve(String selection) {
        if (selection == null || selection.isBlank()
                || CosmeticsState.NONE.equalsIgnoreCase(selection)) return null;
        CosmeticsState.CosmeticEntry cached = ENTRIES.get(selection);
        if (cached != null) return cached;
        CosmeticsState.CosmeticEntry resolved = CosmeticsState.getInstance().resolveEntry(selection);
        if (resolved != null) ENTRIES.put(selection, resolved);
        return resolved;
    }

    public static void renderPreview(String selection, float alpha, Runnable renderer) {
        renderPreview(selection, alpha, 0.0F, renderer);
    }

    /** Makes preview selection, alpha and GUI body yaw visible to renderer hooks. */
    public static void renderPreview(String selection, float alpha, float bodyYaw, Runnable renderer) {
        String oldSelection = PREVIEW_SELECTION.get();
        Float oldAlpha = PREVIEW_ALPHA.get();
        Float oldYaw = PREVIEW_BODY_YAW.get();
        PREVIEW_SELECTION.set(selection);
        PREVIEW_ALPHA.set(Math.max(0.0F, Math.min(1.0F, alpha)));
        PREVIEW_BODY_YAW.set(bodyYaw);
        try {
            renderer.run();
        } finally {
            if (oldSelection == null) PREVIEW_SELECTION.remove();
            else PREVIEW_SELECTION.set(oldSelection);
            if (oldAlpha == null) PREVIEW_ALPHA.remove();
            else PREVIEW_ALPHA.set(oldAlpha);
            if (oldYaw == null) PREVIEW_BODY_YAW.remove();
            else PREVIEW_BODY_YAW.set(oldYaw);
        }
    }

    public static float previewAlpha() {
        Float alpha = PREVIEW_ALPHA.get();
        return alpha == null ? 1.0F : alpha;
    }

    public static Float previewBodyYaw() {
        return PREVIEW_BODY_YAW.get();
    }

    public static boolean renderCatalogModel(DrawContext context, String selection,
                                             float x, float y, float width, float height,
                                             float alpha) {
        beginCatalogModelBatch(alpha);
        try {
            return renderCatalogWingBatched(context, selection, x, y, width, height);
        } finally {
            endCatalogModelBatch();
        }
    }

    public static void beginCatalogModelBatch(float alpha) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null) return;
        client.getBufferBuilders().getEntityVertexConsumers().draw();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F,
                Math.max(0.0F, Math.min(1.0F, alpha)));
    }

    /** Draws a cached static model in a catalog card; callers may batch several cards. */
    public static boolean renderCatalogWingBatched(DrawContext context, String selection,
                                                   float x, float y, float width, float height) {
        CosmeticsState.CosmeticEntry entry = resolve(selection);
        BlockbenchWingModel model = entry == null ? null : model(entry);
        MinecraftClient client = MinecraftClient.getInstance();
        if (model == null || client == null || width <= 1.0F || height <= 1.0F) return false;

        BlockbenchWingModel.Bounds bounds = model.bounds();
        float projectedWidth = bounds.frontIsXAxis() ? bounds.depth() : bounds.width();
        float scale = Math.min(width * 0.84F / projectedWidth,
                height * 0.84F / bounds.height());
        MatrixStack matrices = context.getMatrices();
        VertexConsumerProvider.Immediate consumers = client.getBufferBuilders().getEntityVertexConsumers();
        matrices.push();
        try {
            matrices.translate(x + width * 0.5F, y + height * 0.5F, 260.0F);
            matrices.scale(scale, -scale, scale);
            if (bounds.frontIsXAxis()) {
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(90.0F));
            } else {
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180.0F));
            }
            matrices.translate(-bounds.centerX(), -bounds.centerY(), -bounds.centerZ());
            if (!model.renderCatalogBuffers(matrices)) {
                model.renderCatalog(matrices, consumers, 0x00F000F0, matrices.peek());
            }
        } finally {
            matrices.pop();
        }
        return true;
    }

    public static void endCatalogModelBatch() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null) client.getBufferBuilders().getEntityVertexConsumers().draw();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.disableDepthTest();
        RenderSystem.disableBlend();
    }

    public static boolean isRenderingPreview() {
        return PREVIEW_SELECTION.get() != null;
    }

    private static void recordRenderCost(String selection, long started) {
        RenderCostCounter counter = RENDER_COSTS.computeIfAbsent(selection,
                ignored -> new RenderCostCounter());
        counter.calls.increment();
        counter.totalNanos.add(System.nanoTime() - started);
    }

    /** Test-only player-render profile, enabled only by the client benchmark. */
    public static void resetRenderCosts() {
        if (PROFILE_RENDER_COSTS) RENDER_COSTS.clear();
    }

    /** CPU time spent emitting each cosmetic during real player rendering. */
    public static Map<String, RenderCost> renderCostSnapshot() {
        if (!PROFILE_RENDER_COSTS) return Map.of();
        Map<String, RenderCost> snapshot = new HashMap<>();
        RENDER_COSTS.forEach((id, counter) -> snapshot.put(id,
                new RenderCost(counter.calls.sum(), counter.totalNanos.sum())));
        return Map.copyOf(snapshot);
    }

    /** Compatibility stubs while the native cape mixins are removed. */
    @Deprecated
    public static String capeSelectionFor(PlayerEntityRenderState state) { return null; }
    @Deprecated
    public static String capeSelectionFor(PlayerEntity player) { return null; }
    @Deprecated
    public static net.minecraft.util.Identifier capeTexture(String selection) { return null; }
    @Deprecated
    public static net.minecraft.util.Identifier capePreviewTexture(String selection) { return null; }

    private static synchronized BlockbenchWingModel model(CosmeticsState.CosmeticEntry entry) {
        try {
            CachedModel cached = MODELS.get(entry.name());
            if (cached != null) return cached.model;
            if (FAILED_MODELS.contains(entry.name())) return null;

            Path file = entry.file().toAbsolutePath().normalize();
            ModelKey key = key(entry, file);
            if (!Files.isRegularFile(file)) return null;

            BlockbenchWingModel prewarmed = PREWARMED_MODELS.remove(key);
            if (prewarmed != null) {
                try {
                    prewarmed.registerTextures(Integer.toUnsignedString(key.hashCode(), 16));
                    MODELS.put(entry.name(), new CachedModel(prewarmed));
                    return prewarmed;
                } catch (Throwable error) {
                    prewarmed.close();
                    FAILED_MODELS.add(entry.name());
                    throw error;
                }
            }
            BlockbenchWingModel loaded = null;
            try {
                loaded = BlockbenchWingModel.load(
                        file, key.textureVariant, key.type, key.attachmentGroup);
                loaded.registerTextures(Integer.toUnsignedString(key.hashCode(), 16));
                MODELS.put(entry.name(), new CachedModel(loaded));
                return loaded;
            } catch (Throwable error) {
                if (loaded != null) loaded.close();
                FAILED_MODELS.add(entry.name());
                LOG.error("Failed to load cosmetic '{}' from {}", entry.name(), file, error);
                return null;
            }
        } catch (Throwable error) {
            LOG.error("Failed to resolve cosmetic '{}'", entry.name(), error);
            return null;
        }
    }

    private static ModelKey key(CosmeticsState.CosmeticEntry entry, Path file) {
        String variant = entry.textureVariant() == null ? "" : entry.textureVariant();
        String attachment = entry.attachmentGroup() == null ? "" : entry.attachmentGroup();
        return new ModelKey(entry.name(), file, variant, entry.type(), attachment);
    }

    /** CPU decode/parse is performed by a daemon worker; GL work is deferred to uploadPrewarmed. */
    public static void prewarmCatalog(List<String> selections) {
        long generation = prewarmGeneration;
        for (String selection : selections) {
            if (selection == null || selection.isBlank()) continue;
            String normalized = selection.toLowerCase(Locale.ROOT);
            String flightKey = normalized + "#" + generation;
            if (!PREWARM_IN_FLIGHT.add(flightKey)) continue;
            PREWARM_EXECUTOR.execute(() -> {
                try {
                    prewarmOne(selection, generation);
                } catch (Throwable error) {
                    LOG.debug("Cosmetic prewarm skipped for '{}'", selection, error);
                } finally {
                    PREWARM_IN_FLIGHT.remove(flightKey);
                }
            });
        }
    }

    private static void prewarmOne(String selection, long generation) throws Exception {
        CosmeticsState.CosmeticEntry entry = resolve(selection);
        if (entry == null) return;
        Path file = entry.file().toAbsolutePath().normalize();
        if (!Files.isRegularFile(file)) return;
        ModelKey key = key(entry, file);
        synchronized (CosmeticsRenderer.class) {
            if (MODELS.containsKey(entry.name()) || PREWARMED_MODELS.containsKey(key)
                    || FAILED_MODELS.contains(entry.name())) return;
        }
        BlockbenchWingModel decoded = BlockbenchWingModel.load(
                file, key.textureVariant, key.type, key.attachmentGroup);
        BlockbenchWingModel duplicate;
        synchronized (CosmeticsRenderer.class) {
            if (generation != prewarmGeneration) {
                decoded.close();
                return;
            }
            duplicate = PREWARMED_MODELS.putIfAbsent(key, decoded);
        }
        if (duplicate != null) decoded.close();
    }

    /** Render-thread handoff for parsed textures and cached catalog VBOs. */
    public static synchronized int uploadPrewarmed(int budget) {
        if (MinecraftClient.getInstance() == null || budget <= 0) return 0;
        int uploaded = 0;
        for (ModelKey key : List.copyOf(PREWARMED_MODELS.keySet())) {
            if (uploaded >= budget) break;
            BlockbenchWingModel prewarmed = PREWARMED_MODELS.remove(key);
            if (prewarmed == null) continue;
            CachedModel existing = MODELS.get(key.id);
            if (existing != null) {
                prewarmed.close();
                continue;
            }
            try {
                prewarmed.registerTextures(Integer.toUnsignedString(key.hashCode(), 16));
                MODELS.put(key.id, new CachedModel(prewarmed));
                FAILED_MODELS.remove(key.id);
                uploaded++;
            } catch (Throwable error) {
                prewarmed.close();
                FAILED_MODELS.add(key.id);
                LOG.error("Failed to upload prewarmed cosmetic model {}", key.file, error);
            }
        }
        return uploaded;
    }

    /** Frees CPU-decoded textures which have not yet reached the render thread. */
    public static synchronized void discardPrewarmed() {
        prewarmGeneration++;
        for (BlockbenchWingModel prewarmed : PREWARMED_MODELS.values()) prewarmed.close();
        PREWARMED_MODELS.clear();
    }

    private record ModelKey(String id, Path file, String textureVariant,
                            CosmeticsState.CosmeticType type, String attachmentGroup) { }

    private record CachedModel(BlockbenchWingModel model) { }

    public record RenderCost(long calls, long totalNanos) { }

    private static final class RenderCostCounter {
        private final LongAdder calls = new LongAdder();
        private final LongAdder totalNanos = new LongAdder();
    }
}
