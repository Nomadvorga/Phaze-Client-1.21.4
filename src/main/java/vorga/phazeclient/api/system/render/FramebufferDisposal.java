package vorga.phazeclient.api.system.render;

import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.gl.Framebuffer;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL30C;

/** Retires legacy framebuffer storage without unbinding unrelated caller targets. */
public final class FramebufferDisposal {
    private FramebufferDisposal() {}

    public static void delete(Framebuffer target) {
        if (target == null) return;
        int retiredFramebuffer = target.fbo;
        int retiredColor = target.getColorAttachment();
        int retiredDepth = target.getDepthAttachment();
        // Empty native fixtures can implement deletion without a graphics context.
        if (retiredFramebuffer < 0 && retiredColor <= 0 && retiredDepth <= 0) {
            target.delete();
            return;
        }
        int draw = GL11C.glGetInteger(GL30C.GL_DRAW_FRAMEBUFFER_BINDING);
        int read = GL11C.glGetInteger(GL30C.GL_READ_FRAMEBUFFER_BINDING);
        int texture = GL11C.glGetInteger(GL11C.GL_TEXTURE_BINDING_2D);
        try {
            target.delete();
        } finally {
            // A deleted target cannot be restored; external live targets retain independent bindings.
            GlStateManager._glBindFramebuffer(GL30C.GL_DRAW_FRAMEBUFFER,
                    draw == retiredFramebuffer ? 0 : draw);
            GlStateManager._glBindFramebuffer(GL30C.GL_READ_FRAMEBUFFER,
                    read == retiredFramebuffer ? 0 : read);
            GlStateManager._bindTexture(texture == retiredColor || texture == retiredDepth ? 0 : texture);
        }
    }
}
