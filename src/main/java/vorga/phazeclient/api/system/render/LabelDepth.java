package vorga.phazeclient.api.system.render;

import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.gl.Framebuffer;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import vorga.phazeclient.api.system.hud.Render2DState;

/** Render-thread depth snapshot taken before cosmetics and reused by all label streams. */
final class LabelDepth implements AutoCloseable {
    private DepthFramebuffer copy;
    private Framebuffer capturedFrom;
    void beginFrame() { capturedFrom = null; }
    void capture(Framebuffer source) {
        if (source == null || source.textureWidth <= 0 || source.textureHeight <= 0) return;
        if (capturedFrom == source && copy != null && copy.textureWidth == source.textureWidth
                && copy.textureHeight == source.textureHeight) return;
        capturedFrom = null;
        int read = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int draw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        try {
            // Native allocation/resize clears its target and unbinds to FBO 0. Preserve the
            // caller before allocation as well as before the blit, including viewport/texture state.
            if (copy == null || copy.textureWidth != source.textureWidth || copy.textureHeight != source.textureHeight) {
                try (var allocation = Render2DState.capture()) {
                    // Retain the owner before native initialization, so partial allocation is releasable.
                    if (copy == null) copy = new DepthFramebuffer();
                    copy.resize(source.textureWidth, source.textureHeight);
                }
            }
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, source.fbo);
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, copy.fbo);
            GL30.glBlitFramebuffer(0, 0, source.textureWidth, source.textureHeight, 0, 0,
                    source.textureWidth, source.textureHeight, GL11.GL_DEPTH_BUFFER_BIT, GL11.GL_NEAREST);
            capturedFrom = source;
        } catch (RuntimeException | Error failure) {
            try { close(); } catch (RuntimeException | Error cleanup) { failure.addSuppressed(cleanup); }
            throw failure;
        } finally {
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, read);
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, draw);
        }
    }
    int bindForPass() {
        if (capturedFrom == null || GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING) != capturedFrom.fbo) return -1;
        int previous = GL30.glGetFramebufferAttachmentParameteri(GL30.GL_DRAW_FRAMEBUFFER,
                GL30.GL_DEPTH_ATTACHMENT, GL30.GL_FRAMEBUFFER_ATTACHMENT_OBJECT_NAME);
        GL30.glFramebufferTexture2D(GL30.GL_DRAW_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT,
                GL11.GL_TEXTURE_2D, copy.getDepthAttachment(), 0);
        return previous;
    }
    void restore(int previous) {
        if (previous >= 0) GL30.glFramebufferTexture2D(GL30.GL_DRAW_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT,
                GL11.GL_TEXTURE_2D, previous, 0);
    }
    @Override public void close() {
        DepthFramebuffer owned = copy;
        copy = null;
        capturedFrom = null;
        if (owned != null) {
            int read = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
            int draw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
            int deleted = owned.fbo;
            try { owned.delete(); }
            finally {
                // Deleting a private target must not unbind the caller's unrelated target.
                GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, read == deleted ? 0 : read);
                GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, draw == deleted ? 0 : draw);
            }
        }
    }
    /** Same native depth target as SimpleFramebuffer, initialized only after ownership is retained. */
    private static final class DepthFramebuffer extends Framebuffer {
        DepthFramebuffer() { super(true); }
    }
}
