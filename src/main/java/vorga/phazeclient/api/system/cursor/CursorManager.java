package vorga.phazeclient.api.system.cursor;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import org.lwjgl.glfw.GLFW;
import vorga.phazeclient.implement.menu.ItemPickerScreen;
import vorga.phazeclient.implement.menu.MainMenuScreen;
import vorga.phazeclient.implement.menu.MenuScreen;

public final class CursorManager {
    public static final int SHAPE_ARROW = GLFW.GLFW_ARROW_CURSOR;
    public static final int SHAPE_HAND = GLFW.GLFW_HAND_CURSOR;
    public static final int SHAPE_BEAM = GLFW.GLFW_IBEAM_CURSOR;
    public static final int SHAPE_NOT_ALLOWED = GLFW.GLFW_NOT_ALLOWED_CURSOR;
    public static final int SHAPE_MOVE = GLFW.GLFW_RESIZE_ALL_CURSOR;
    public static final int SHAPE_VRESIZE = GLFW.GLFW_VRESIZE_CURSOR;
    public static final int SHAPE_HRESIZE = GLFW.GLFW_HRESIZE_CURSOR;

    private static final long SCROLL_OVERRIDE_NANOS = 150L * 1_000_000L;
    private static Screen owner;
    private static boolean frameActive;
    private static int requestedShape = SHAPE_ARROW;
    private static int requestedPriority;
    private static int scrollOverrideShape;
    private static long scrollOverrideUntilNanos;
    private static int dragOverrideShape;

    private CursorManager() {}

    public static boolean ownsCursor(Screen screen) {
        return screen != null && (screen.getClass() == MenuScreen.class
                || screen.getClass() == MainMenuScreen.class || screen.getClass() == ItemPickerScreen.class);
    }

    public static void beginFrame(Screen screen) {
        if (!ownsCursor(screen) || screen != currentScreen()) {
            reset();
            return;
        }
        if (owner != screen) reset();
        owner = screen;
        requestedShape = SHAPE_ARROW;
        requestedPriority = 0;
        frameActive = true;
    }

    public static void requestHand() { requestShape(SHAPE_HAND, 1); }
    public static void requestBeam() { requestShape(SHAPE_BEAM, 5); }
    public static void requestNotAllowed() { requestShape(SHAPE_NOT_ALLOWED, 4); }
    public static void requestMove() { requestShape(SHAPE_MOVE, 3); }
    public static void requestHorizontalResize() { requestShape(SHAPE_HRESIZE, 2); }
    public static void requestVerticalResize() { requestShape(SHAPE_VRESIZE, 2); }

    public static int requestedShape() { return requestedShape; }
    public static int requestedPriority() { return requestedPriority; }

    public static void replayRequest(int shape, int priority) {
        requestShape(shape, priority);
    }

    public static void beginDrag(int shape) {
        if (!hasOwner()) return;
        dragOverrideShape = shape;
    }

    public static void endDrag() {
        dragOverrideShape = 0;
    }

    public static void notifyScroll(double horizontal, double vertical) {
        if (!hasOwner()) return;
        double absH = Math.abs(horizontal);
        double absV = Math.abs(vertical);
        if (absH == 0.0 && absV == 0.0) return;
        scrollOverrideShape = absV >= absH ? SHAPE_VRESIZE : SHAPE_HRESIZE;
        scrollOverrideUntilNanos = System.nanoTime() + SCROLL_OVERRIDE_NANOS;
    }

    public static void endFrame(Screen screen, DrawContext context) {
        if (!frameActive || owner != screen || !hasOwner()) return;
        frameActive = false;
        int shape;
        if (dragOverrideShape != 0) {
            shape = dragOverrideShape;
        } else if (scrollOverrideShape != 0 && System.nanoTime() < scrollOverrideUntilNanos) {
            shape = scrollOverrideShape;
        } else {
            scrollOverrideShape = 0;
            scrollOverrideUntilNanos = 0L;
            if (requestedPriority == 0) return;
            shape = requestedShape;
        }
        applyShape(shape);
    }

    public static void reset() {
        owner = null;
        frameActive = false;
        requestedShape = SHAPE_ARROW;
        requestedPriority = 0;
        scrollOverrideShape = 0;
        scrollOverrideUntilNanos = 0L;
        dragOverrideShape = 0;
    }

    private static boolean hasOwner() {
        if (owner != null && ownsCursor(owner) && owner == currentScreen()) return true;
        reset();
        return false;
    }

    private static void requestShape(int shape, int priority) {
        if (!frameActive || !hasOwner() || priority < requestedPriority) return;
        if (priority == requestedPriority && requestedShape == SHAPE_BEAM && shape != SHAPE_BEAM) return;
        requestedShape = shape;
        requestedPriority = priority;
    }

    private static long arrowCursor = 0L;
    private static long handCursor = 0L;
    private static long beamCursor = 0L;
    private static long notAllowedCursor = 0L;
    private static long moveCursor = 0L;
    private static long vResizeCursor = 0L;
    private static long hResizeCursor = 0L;

    private static long cursorFor(int shape) {
        return switch (shape) {
            case SHAPE_HAND -> {
                if (handCursor == 0L) {
                    handCursor = GLFW.glfwCreateStandardCursor(SHAPE_HAND);
                }
                yield handCursor;
            }
            case SHAPE_BEAM -> {
                if (beamCursor == 0L) {
                    beamCursor = GLFW.glfwCreateStandardCursor(SHAPE_BEAM);
                }
                yield beamCursor;
            }
            case SHAPE_NOT_ALLOWED -> {
                if (notAllowedCursor == 0L) {
                    notAllowedCursor = GLFW.glfwCreateStandardCursor(SHAPE_NOT_ALLOWED);
                }
                yield notAllowedCursor;
            }
            case SHAPE_MOVE -> {
                if (moveCursor == 0L) {
                    moveCursor = GLFW.glfwCreateStandardCursor(SHAPE_MOVE);
                }
                yield moveCursor;
            }
            case SHAPE_VRESIZE -> {
                if (vResizeCursor == 0L) {
                    vResizeCursor = GLFW.glfwCreateStandardCursor(SHAPE_VRESIZE);
                }
                yield vResizeCursor;
            }
            case SHAPE_HRESIZE -> {
                if (hResizeCursor == 0L) {
                    hResizeCursor = GLFW.glfwCreateStandardCursor(SHAPE_HRESIZE);
                }
                yield hResizeCursor;
            }
            default -> {
                if (arrowCursor == 0L) {
                    arrowCursor = GLFW.glfwCreateStandardCursor(SHAPE_ARROW);
                }
                yield arrowCursor;
            }
        };
    }

    private static int lastAppliedShape = SHAPE_ARROW;
    private static long cursorSubmissions;
    private static void applyShape(int shape) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.getWindow() != null) {
            GLFW.glfwSetCursor(client.getWindow().getHandle(), cursorFor(shape));
            lastAppliedShape = shape;
            cursorSubmissions++;
        }
    }
    public static void cleanup() {
        reset();
        for (long cursor : new long[]{arrowCursor,handCursor,beamCursor,notAllowedCursor,moveCursor,vResizeCursor,hResizeCursor})
            if (cursor != 0) GLFW.glfwDestroyCursor(cursor);
        arrowCursor=handCursor=beamCursor=notAllowedCursor=moveCursor=vResizeCursor=hResizeCursor=0;
    }
    /** Compatibility for the target frame mixin; ownership remains screen scoped. */
    public static void beginFrame() { beginFrame(currentScreen()); }
    public static void endFrame(boolean dynamicEnabled) {
        if (!dynamicEnabled) { forceArrow(); return; }
        if (!frameActive || !hasOwner()) return;
        frameActive = false;
        if (dragOverrideShape != 0) applyShape(dragOverrideShape);
        else if (scrollOverrideShape != 0 && System.nanoTime() < scrollOverrideUntilNanos) applyShape(scrollOverrideShape);
        else applyShape(requestedShape);
    }
    public static void forceArrow() { if (owner != null) applyShape(SHAPE_ARROW); reset(); }
    private static Screen currentScreen() {
        MinecraftClient client = MinecraftClient.getInstance();
        return client == null ? null : client.currentScreen;
    }
}
