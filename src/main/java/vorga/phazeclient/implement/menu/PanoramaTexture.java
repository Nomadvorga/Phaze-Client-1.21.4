package vorga.phazeclient.implement.menu;

import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.util.Identifier;

/** GPU-only owner; decoded pixels remain borrowed from PanoramaJobs. */
final class PanoramaTexture extends AbstractTexture {
    private boolean uploaded;

    private PanoramaTexture(Identifier id, NativeImage image, boolean linear) {
        try {
            java.util.Objects.requireNonNull(id, "id");
            TextureUtil.prepareImage(getGlId(), image.getWidth(), image.getHeight());
            setFilter(linear, false);
            image.upload(0, 0, 0, false);
            uploaded = true;
        } catch (RuntimeException | Error failure) {
            close();
            throw failure;
        }
    }

    boolean isUploaded() { return uploaded; }

    static PanoramaTexture upload(Identifier id, NativeImage image) {
        try (image) { return uploadBorrowed(id, image); }
    }

    static PanoramaTexture uploadBorrowed(Identifier id, NativeImage image) {
        return uploadBorrowed(id, image, false);
    }

    static PanoramaTexture uploadBorrowed(Identifier id, NativeImage image, boolean linear) {
        RenderSystem.assertOnRenderThread();
        return new PanoramaTexture(id, image, linear);
    }

    @Override public void close() {
        uploaded = false;
        clearGlId();
    }
}
