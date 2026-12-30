package vorga.phazeclient.api.system.shape.implement;

import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL12C;

public final class BlurSamplerProbe implements AutoCloseable {
    private final BlurSampler.Binding binding;

    public BlurSamplerProbe(int source, int secondary) {
        binding = BlurSampler.bindTextures(source, secondary);
    }

    @Override public void close() { binding.close(); }

    public static void verifyTextureFallback() {
        int original = GL11C.glGetInteger(GL11C.GL_TEXTURE_BINDING_2D);
        int first = GL11C.glGenTextures();
        int second = GL11C.glGenTextures();
        try {
            for (int texture : new int[]{ first, second }) {
                GL11C.glBindTexture(GL11C.GL_TEXTURE_2D, texture);
                GL11C.glTexParameteri(GL11C.GL_TEXTURE_2D, GL11C.GL_TEXTURE_MIN_FILTER, GL11C.GL_NEAREST);
                GL11C.glTexParameteri(GL11C.GL_TEXTURE_2D, GL11C.GL_TEXTURE_MAG_FILTER, GL11C.GL_NEAREST);
            }
            for (int secondary : new int[]{ first, second }) {
                try (var ignored = new BlurSamplerProbe(first, secondary)) {
                    requireBound(second);
                    checkTexture(first, GL11C.GL_LINEAR, GL12C.GL_CLAMP_TO_EDGE);
                    checkTexture(secondary, GL11C.GL_LINEAR, GL12C.GL_CLAMP_TO_EDGE);
                }
                requireBound(secondary);
                checkTexture(first, GL11C.GL_NEAREST, GL11C.GL_REPEAT);
                checkTexture(second, GL11C.GL_NEAREST, GL11C.GL_REPEAT);
            }
        } finally {
            GL11C.glBindTexture(GL11C.GL_TEXTURE_2D, original);
            GL11C.glDeleteTextures(first);
            GL11C.glDeleteTextures(second);
        }
    }

    private static void requireBound(int expected) {
        if (GL11C.glGetInteger(GL11C.GL_TEXTURE_BINDING_2D) != expected) throw new AssertionError("Blur changed texture binding");
    }

    private static void checkTexture(int texture, int filter, int wrap) {
        GL11C.glBindTexture(GL11C.GL_TEXTURE_2D, texture);
        if (GL11C.glGetTexParameteri(GL11C.GL_TEXTURE_2D, GL11C.GL_TEXTURE_MIN_FILTER) != filter
                || GL11C.glGetTexParameteri(GL11C.GL_TEXTURE_2D, GL11C.GL_TEXTURE_MAG_FILTER) != filter
                || GL11C.glGetTexParameteri(GL11C.GL_TEXTURE_2D, GL11C.GL_TEXTURE_WRAP_S) != wrap
                || GL11C.glGetTexParameteri(GL11C.GL_TEXTURE_2D, GL11C.GL_TEXTURE_WRAP_T) != wrap) {
            throw new AssertionError("Incorrect blur texture parameters for " + texture);
        }
    }
}
