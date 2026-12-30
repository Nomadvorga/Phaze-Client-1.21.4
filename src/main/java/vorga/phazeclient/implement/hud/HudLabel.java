package vorga.phazeclient.implement.hud;

import net.minecraft.text.CharacterVisitor;
import net.minecraft.text.OrderedText;

/** The 1.21.4 native renderer consumes the cached shaped stream synchronously. */
public final class HudLabel implements OrderedText {
    private final HudGlyphTint characters;
    HudLabel(OrderedText characters) { this.characters = new HudGlyphTint(characters); }
    @Override public boolean accept(CharacterVisitor visitor) { return characters.accept(visitor); }
}
