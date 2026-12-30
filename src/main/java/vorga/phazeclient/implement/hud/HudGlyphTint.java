package vorga.phazeclient.implement.hud;

import net.minecraft.text.CharacterVisitor;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Style;
import java.util.ArrayList;

/** Color-independent shaped character stream for the native immediate text renderer. */
final class HudGlyphTint implements OrderedText {
    private record Glyph(int index, Style style, int codepoint) { }
    private final Glyph[] glyphs;
    HudGlyphTint(OrderedText text) {
        var values = new ArrayList<Glyph>();
        text.accept((index, style, codepoint) -> { values.add(new Glyph(index, style, codepoint)); return true; });
        glyphs = values.toArray(Glyph[]::new);
    }
    @Override public boolean accept(CharacterVisitor visitor) {
        for (var glyph : glyphs) if (!visitor.accept(glyph.index(), glyph.style(), glyph.codepoint())) return false;
        return true;
    }
}
