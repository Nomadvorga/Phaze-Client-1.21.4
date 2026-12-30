package vorga.phazeclient.mixins;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.gui.widget.EntryListWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vorga.phazeclient.api.system.cursor.CursorManager;
import vorga.phazeclient.implement.features.modules.graphics.Animations;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

@Mixin(EntryListWidget.class)
public abstract class EntryListWidgetCursorMixin {

    private static Field phaze$hoveredField = null;
    private static boolean phaze$lookupDone = false;

    @Inject(method = "renderWidget", at = @At("TAIL"))
    private void phaze$cursorRequestHand(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (!vorga.phazeclient.api.system.cursor.CursorManager.ownsCursor(net.minecraft.client.MinecraftClient.getInstance().currentScreen)) {
            return;
        }
        EntryListWidget<?> self = (EntryListWidget<?>) (Object) this;
        if (!self.isMouseOver(mouseX, mouseY)) {
            return;
        }
        Field f = phaze$resolveField();
        if (f == null) {
            return;
        }
        try {
            Object entry = f.get(self);
            if (entry == null) {
                return;
            }
            if (phaze$isIconOnlyScreen() && !phaze$pointerOverIconColumn(self, mouseX, mouseY)) {
                return;
            }
            CursorManager.requestHand();
        } catch (Throwable ignored) {
        }
    }

    private static boolean phaze$isIconOnlyScreen() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null) {
            return false;
        }
        Screen s = mc.currentScreen;
        return s instanceof SelectWorldScreen || s instanceof MultiplayerScreen;
    }

    private static boolean phaze$pointerOverIconColumn(EntryListWidget<?> self, double mouseX, double mouseY) {
        try {
            int left = self.getRowLeft();
            return mouseX >= left && mouseX < left + ICON_COLUMN_WIDTH;
        } catch (Throwable t) {
            return false;
        }
    }

    private static final int ICON_COLUMN_WIDTH = 32;

    private static Field phaze$resolveField() {
        if (phaze$lookupDone) {
            return phaze$hoveredField;
        }
        phaze$lookupDone = true;
        Class<?> cls = EntryListWidget.class;

        try {
            Field f = cls.getDeclaredField("hoveredEntry");
            f.setAccessible(true);
            phaze$hoveredField = f;
            return f;
        } catch (NoSuchFieldException ignored) {
        }

        try {
            for (Field f : cls.getDeclaredFields()) {
                int mods = f.getModifiers();
                if (Modifier.isStatic(mods) || Modifier.isFinal(mods)) {
                    continue;
                }
                Class<?> t = f.getType();
                if (t.getDeclaringClass() != cls) {
                    continue;
                }
                if (!Modifier.isAbstract(t.getModifiers())) {
                    continue;
                }
                f.setAccessible(true);
                phaze$hoveredField = f;
                return f;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }
}
