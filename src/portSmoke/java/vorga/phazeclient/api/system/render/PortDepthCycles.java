package vorga.phazeclient.api.system.render;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.SimpleFramebuffer;
import vorga.phazeclient.api.system.hud.Render2DState;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/** Real native GL depth ownership checks, using only a private disposable framebuffer. */
public final class PortDepthCycles {
    private PortDepthCycles() {}
    private static int depthAttachment() {
        return GL30.glGetFramebufferAttachmentParameteri(GL30.GL_DRAW_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT,
                GL30.GL_FRAMEBUFFER_ATTACHMENT_OBJECT_NAME);
    }
    public static void verify(MinecraftClient client) {
        try (var restore = Render2DState.capture(); var depth = new LabelDepth()) {
            var source = new SimpleFramebuffer(128, 96, true);
            try {
                for (int i = 0; i < 64; i++) {
                    source.beginWrite(false);
                    int ownedByCaller = source.getDepthAttachment();
                    depth.beginFrame();
                    if (depth.bindForPass() != -1 || depthAttachment() != ownedByCaller)
                        throw new AssertionError("Previous frame depth escaped");
                    depth.capture(source);
                    int previous = depth.bindForPass(), copy = depthAttachment();
                    if (previous != ownedByCaller || copy == ownedByCaller || !GL11.glIsTexture(copy))
                        throw new AssertionError("Missing depth snapshot");
                    depth.restore(previous);
                    depth.capture(source);
                    previous = depth.bindForPass();
                    if (depthAttachment() != copy) throw new AssertionError("Repeated capture allocated another copy");
                    depth.restore(previous);
                    depth.beginFrame();
                    if (depth.bindForPass() != -1 || depthAttachment() != ownedByCaller)
                        throw new AssertionError("Stale occlusion after frame reset");
                    source.resize(128 + ((i + 1) & 1), 96);
                    source.beginWrite(false);
                    ownedByCaller = source.getDepthAttachment();
                    depth.capture(source);
                    previous = depth.bindForPass();
                    int resized = depthAttachment();
                    if (previous != ownedByCaller || resized == ownedByCaller || !GL11.glIsTexture(resized))
                        throw new AssertionError("Bad resize ownership");
                    GL11.glBindTexture(GL11.GL_TEXTURE_2D, resized);
                    if (GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH) != source.textureWidth
                            || GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT) != source.textureHeight)
                        throw new AssertionError("Depth snapshot did not resize");
                    depth.restore(previous);
                    depth.close(); depth.close();
                    if (GL11.glIsTexture(resized) || !GL11.glIsTexture(ownedByCaller)
                            || depth.bindForPass() != -1 || depthAttachment() != ownedByCaller)
                        throw new AssertionError("Depth release leaked or closed the source attachment");
                }
            } finally { source.delete(); }
        }
    }
}
