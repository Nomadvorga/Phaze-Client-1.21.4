package vorga.phazeclient.api.system.shape.implement;

import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL12C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.opengl.GL33C;

/** Source blur uses a linear clamp sampler independently of the input texture's filtering. */
final class BlurSampler implements AutoCloseable {
    private int sampler;

    Binding bind(int... units) {
        if (sampler == 0) {
            sampler = GL33C.glGenSamplers();
            GL33C.glSamplerParameteri(sampler, GL11C.GL_TEXTURE_MIN_FILTER, GL11C.GL_LINEAR);
            GL33C.glSamplerParameteri(sampler, GL11C.GL_TEXTURE_MAG_FILTER, GL11C.GL_LINEAR);
            GL33C.glSamplerParameteri(sampler, GL11C.GL_TEXTURE_WRAP_S, GL12C.GL_CLAMP_TO_EDGE);
            GL33C.glSamplerParameteri(sampler, GL11C.GL_TEXTURE_WRAP_T, GL12C.GL_CLAMP_TO_EDGE);
        }
        int[] previous = new int[units.length];
        for (int i = 0; i < units.length; i++) {
            previous[i] = GL30C.glGetIntegeri(GL33C.GL_SAMPLER_BINDING, units[i]);
            GL33C.glBindSampler(units[i], sampler);
        }
        return new Binding(units, previous);
    }

    @Override public void close() {
        int old = sampler;
        sampler = 0;
        if (old != 0) GL33C.glDeleteSamplers(old);
    }

    record Binding(int[] units, int[] previous) implements AutoCloseable {
        @Override public void close() {
            for (int i = 0; i < units.length; i++) GL33C.glBindSampler(units[i], previous[i]);
        }
    }
}
