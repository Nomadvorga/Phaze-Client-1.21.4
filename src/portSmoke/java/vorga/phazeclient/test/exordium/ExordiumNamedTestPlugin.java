package vorga.phazeclient.test.exordium;

import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import java.util.List;
import java.util.Set;

/** Belongs to the test source set, never to the release artifact. */
public final class ExordiumNamedTestPlugin implements IMixinConfigPlugin {
    static boolean enabled(boolean development, boolean exordium, String namespace) {
        return development && exordium && "named".equals(namespace);
    }
    @Override public boolean shouldApplyMixin(String target, String mixin) {
        FabricLoader loader = FabricLoader.getInstance();
        return enabled(loader.isDevelopmentEnvironment(), loader.isModLoaded("exordium"),
                loader.getMappingResolver().getCurrentRuntimeNamespace());
    }
    @Override public void onLoad(String mixinPackage) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> mine, Set<String> others) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
    @Override public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
}
