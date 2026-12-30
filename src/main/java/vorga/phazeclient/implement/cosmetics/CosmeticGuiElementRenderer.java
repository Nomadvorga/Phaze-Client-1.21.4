package vorga.phazeclient.implement.cosmetics;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import com.mojang.blaze3d.systems.RenderSystem;
import org.lwjgl.opengl.GL11C;
import java.util.*;
public final class CosmeticGuiElementRenderer implements AutoCloseable {
    private static final int EVICT_AFTER_FRAMES = 600;
    private static final int MAX_THUMBNAILS = 64;
    private static final Map<String, Thumbnail> thumbnails = new HashMap<>();
    private static int rendererCount;
    private static long frame;
    private static long submittedFrameId = Long.MIN_VALUE;
    private static long rasterFrame = Long.MIN_VALUE;
    private static int rastersThisFrame;
    private static long rasterCount, rasterNanos;
    private static long resourceRevision = Long.MIN_VALUE;
    private static long assetRevision = Long.MIN_VALUE;
    private final VertexConsumerProvider.Immediate vertexConsumers;
    private boolean closed;

    public CosmeticGuiElementRenderer(VertexConsumerProvider.Immediate vertexConsumers) {
        this.vertexConsumers = vertexConsumers;
        rendererCount++;
    }

    public static boolean hasCachedThumbnail(String selection) {
        if (rendererCount == 0 || selection == null) return false;
        if (resourceRevision != CosmeticPreviewResources.revision()
                || assetRevision != CosmeticsRenderer.previewAssetRevision()) return false;
        String prefix = selection.toLowerCase(Locale.ROOT) + "@";
        for (Map.Entry<String, Thumbnail> entry : thumbnails.entrySet()) {
            if (entry.getKey().startsWith(prefix) && entry.getValue().populated) return true;
        }
        return false;
    }



    public void render(CosmeticGuiElementState state, DrawContext context, int guiScale) {
        int width = (state.x2() - state.x1()) * guiScale;
        int height = (state.y2() - state.y1()) * guiScale;

        if (width <= 0 || height <= 0 || !state.isVisible()) return;

        invalidateChangedAssets();

        if (submittedFrameId != state.frameId()) {
            submittedFrameId = state.frameId();
            frame++;
            evictStale();
        }
        String key = state.selection().toLowerCase(Locale.ROOT) + "@" + width + "x" + height;
        Thumbnail thumbnail = thumbnails.get(key);
        if (thumbnail != null && !thumbnail.populated) {
            thumbnail.close();
            thumbnails.remove(key);
            thumbnail = null;
        }
        if (thumbnail == null || thumbnail.animationFrame != state.animationFrame()) {
            if (rasterFrame != state.frameId()) {
                rasterFrame = state.frameId();
                rastersThisFrame = 0;
            }
            if (rastersThisFrame >= CosmeticCatalogAnimation.RASTER_BUDGET) {
                vorga.phazeclient.api.system.animation.FrameRepaint.at(
                        (state.frameId() + 1) * CosmeticCatalogAnimation.BUDGET_NANOS);
                if (thumbnail == null) return;
            } else {
                if (CosmeticsRenderer.thumbnailModel(state.selection()) == null) return;
                rastersThisFrame++;
                if (thumbnail == null) {
                    evictOverflow();
                    thumbnail = new Thumbnail(width, height);
                    thumbnail.selection = state.selection();
                    thumbnail.asset = CosmeticsRenderer.previewAssetKey(state.selection());
                    thumbnails.put(key, thumbnail);
                }
                try {
                    long started = System.nanoTime();
                    rasterise(state, thumbnail, width, height);
                    thumbnail.animationFrame = state.animationFrame();
                    thumbnail.rasters++;
                    rasterCount++;
                    rasterNanos += System.nanoTime() - started;
                } catch (RuntimeException | Error error) {
                    thumbnails.remove(key);
                    thumbnail.close();
                    throw error;
                }
            }
        }
        thumbnail.lastUsedFrame = frame;
        if (!thumbnail.populated || state.alpha() <= 0.0F) return;

        thumbnail.target.draw(context, state.x1(),state.y1(),state.x2()-state.x1(),state.y2()-state.y1(),state.alpha(),1);
    }

    private void rasterise(CosmeticGuiElementState state, Thumbnail thumbnail, int width, int height) {
        thumbnail.target.raster(0,0,width,height,() -> {
            MatrixStack matrices=new MatrixStack();matrices.translate(width/2f,height/2f,0);
            if(!renderModel(state,matrices,width,height))return;
            vertexConsumers.draw();thumbnail.populated=true;
        });
    }

    static void rasteriseUnclipped(Runnable raster) { CosmeticScissorScope.run(raster); }

    private boolean renderModel(CosmeticGuiElementState state, MatrixStack matrices,
                              float width, float height) {
        return CosmeticsRenderer.renderCatalogMannequin(state.selection(), matrices, vertexConsumers, width, height,
                CosmeticCatalogAnimation.seconds(state.selection(), state.animationFrame()));
    }

    private static int premultipliedWhite(float alpha) {
        int channel = Math.round(Math.max(0.0F, Math.min(1.0F, alpha)) * 255.0F);
        return (channel << 24) | (channel << 16) | (channel << 8) | channel;
    }

    private void evictStale() {
        if ((frame & 63L) != 0L) return;
        Iterator<Map.Entry<String, Thumbnail>> iterator = thumbnails.entrySet().iterator();
        while (iterator.hasNext()) {
            Thumbnail thumbnail = iterator.next().getValue();
            if (frame - thumbnail.lastUsedFrame < EVICT_AFTER_FRAMES) continue;
            thumbnail.close();
            iterator.remove();
        }
    }

    private void invalidateChangedAssets() {
        long nextResources = CosmeticPreviewResources.revision();
        long nextAssets = CosmeticsRenderer.previewAssetRevision();
        if (resourceRevision == nextResources && assetRevision == nextAssets) return;
        Iterator<Thumbnail> iterator = thumbnails.values().iterator();
        while (iterator.hasNext()) {
            Thumbnail thumbnail = iterator.next();
            if (resourceRevision == nextResources
                    && thumbnail.asset == CosmeticsRenderer.previewAssetKey(thumbnail.selection)) continue;
            thumbnail.close();
            iterator.remove();
        }
        resourceRevision = nextResources;
        assetRevision = nextAssets;
    }

    private void evictOverflow() {
        if (thumbnails.size() < MAX_THUMBNAILS) return;
        String oldestKey = null;
        long oldestFrame = Long.MAX_VALUE;
        for (var entry : thumbnails.entrySet()) {
            if (entry.getValue().lastUsedFrame < oldestFrame) {
                oldestFrame = entry.getValue().lastUsedFrame;
                oldestKey = entry.getKey();
            }
        }
        if (oldestKey != null) thumbnails.remove(oldestKey).close();
    }



    @Override
    public void close() {
        if (closed) return;
        closed = true;
        if (--rendererCount == 0) {
            thumbnails.values().forEach(Thumbnail::close);
            thumbnails.clear();
            frame = 0;
            submittedFrameId = rasterFrame = resourceRevision = assetRevision = Long.MIN_VALUE;
        }


    }

    private static final class Thumbnail {
        private final CosmeticRenderTarget target;
        private boolean populated;
        private long lastUsedFrame;
        private String selection;
        private Object asset;
        private long animationFrame = Long.MIN_VALUE;
        private long rasters;

        private Thumbnail(int width,int height){target=new CosmeticRenderTarget(width,height);}
        private void close(){target.close();}

    }
}
