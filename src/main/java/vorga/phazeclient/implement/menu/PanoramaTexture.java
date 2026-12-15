package vorga.phazeclient.implement.menu;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;

final class PanoramaTexture extends NativeImageBackedTexture {
    PanoramaTexture(NativeImage image) {
        super(image);
        if (RenderSystem.isOnRenderThread()) setImage(null);
        else RenderSystem.recordRenderCall(() -> setImage(null));
    }

    @Override
    public void close() {
        super.close();
        clearGlId();
    }
}
