package vorga.phazeclient.implement.menu;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.texture.TextureManager;
import net.minecraft.util.Identifier;

/** Legacy CubeMapRenderer samples six 2D textures; this registered owner closes them as a unit. */
final class PhazeCubeMapTexture extends AbstractTexture {
    private final TextureManager manager;
    private final Identifier[] ids = new Identifier[6];
    private boolean uploaded;

    PhazeCubeMapTexture(Identifier base, PanoramaFaces faces) {
        RenderSystem.assertOnRenderThread();
        manager = MinecraftClient.getInstance().getTextureManager();
        try {
            for (int i = 0; i < ids.length; i++) {
                Identifier id = base.withPath(base.getPath() + "_" + i + ".png");
                PanoramaTexture texture = PanoramaTexture.uploadBorrowed(id, faces.face(i), true);
                try {
                    manager.registerTexture(id, texture);
                    ids[i] = id;
                } catch (RuntimeException | Error failure) {
                    texture.close();
                    throw failure;
                }
            }
            uploaded = true;
        } catch (RuntimeException | Error failure) {
            close();
            throw failure;
        }
    }

    boolean isUploaded() { return uploaded; }

    @Override public void close() {
        uploaded = false;
        for (int i = 0; i < ids.length; i++) {
            Identifier id = ids[i];
            ids[i] = null;
            if (id != null) manager.destroyTexture(id);
        }
        clearGlId();
    }
}
