package vorga.phazeclient.implement.menu;

/** Stable Phaze key codes at the version-specific screen boundary. */
public record MenuKey(int key, int scancode, int modifiers) {
    public boolean hasCtrlOrCmd() { return (modifiers & (2 | 8)) != 0; }
    public boolean hasShift() { return (modifiers & 1) != 0; }
    public boolean hasAlt() { return (modifiers & 4) != 0; }
}
