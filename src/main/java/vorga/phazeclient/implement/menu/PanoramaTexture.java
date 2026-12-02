package vorga.phazeclient.implement.menu;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;

/** Immutable panorama pixels live on the GPU after their initial upload. */
final class PanoramaTexture extends NativeImageBackedTexture {
    PanoramaTexture(NativeImage image) {
        super(image);
        // The superclass queues its upload when created away from the render thread.
        // Release pixels after that upload, never before it has consumed the image.
        if (RenderSystem.isOnRenderThread()) setImage(null);
        else RenderSystem.recordRenderCall(() -> setImage(null));
    }

    @Override
    public void close() {
        super.close();
        // Vanilla only clears the GL id when an image is still present.
        // Our image has already been released, but the GPU allocation still needs closing.
        clearGlId();
    }
}
