package dev.koth.render;

import dev.koth.config.MsdfGlyph;

@FunctionalInterface
public interface GlyphVisitor {
    boolean visit(int codePoint, MsdfGlyph glyph);
}
