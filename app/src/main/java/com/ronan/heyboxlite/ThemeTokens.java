package com.ronan.heyboxlite;

import android.graphics.Color;
import androidx.core.graphics.ColorUtils;

final class ThemeTokens {
    final boolean dark;
    final int primary;
    final int secondary;
    final int background;
    final int panel;
    final int panelElevated;
    final int text;
    final int muted;
    final int subtle;
    final int hairline;
    final int accent;
    final int link;
    final int glassStroke;
    final int onPrimary;
    /** Text/icon colour that sits on top of {@link #accent}. */
    final int onAccent;

    private ThemeTokens(boolean dark, int primary, int secondary, boolean defaultPalette) {
        this.dark = dark;
        this.primary = primary;
        this.secondary = secondary;
        background = pageBackground(dark);
        panel = dark ? 0xFF161719 : Color.WHITE;
        panelElevated = dark ? 0xFF282A2E : 0xFFE9EBEF;
        text = dark ? 0xFFF5F6F7 : 0xFF151619;
        muted = dark ? 0xFFBEC1C7 : 0xFF50535A;
        subtle = dark ? 0xFF9DA1A9 : 0xFF62656E;
        hairline = dark ? 0xFF34363B : 0xFFDADDE2;
        accent = defaultPalette ? brandAccent(dark) : readableAccent(secondary, panelElevated, text);
        link = dark ? 0xFF72BCFF : 0xFF005D9B;
        glassStroke = blend(hairline, text, dark ? 0.06f : 0.04f);
        onPrimary = contrast(primary);
        onAccent = contrast(accent);
    }

    static int pageBackground(boolean dark) {
        return dark ? Color.BLACK : 0xFFF2F3F5;
    }

    static ThemeTokens of(boolean dark, int primary, int secondary) {
        int defaultPrimary = dark ? Color.WHITE : Color.rgb(20, 21, 23);
        int defaultSecondary = dark ? Color.rgb(196, 198, 201) : Color.rgb(87, 91, 96);
        int normalizedPrimary = primary != 0 ? primary : defaultPrimary;
        int normalizedSecondary = secondary != 0 ? secondary : defaultSecondary;
        boolean defaultPalette = normalizedPrimary == defaultPrimary
                && normalizedSecondary == defaultSecondary;
        return new ThemeTokens(dark, normalizedPrimary, normalizedSecondary, defaultPalette);
    }

    /** Warm brand accent used while no palette has been picked in settings. */
    static int brandAccent(boolean dark) {
        return dark ? 0xFFFF8954 : 0xFFAC3A08;
    }

    // The selected swatch stays unchanged in preferences. Only adapt ink for small labels.
    static int readableAccent(int color, int surface, int ink) {
        int result = color | 0xFF000000;
        for (int step = 1; step <= 10 && ColorUtils.calculateContrast(result, surface) < 4.5; step++) {
            result = blend(color, ink, step / 10f);
        }
        return result;
    }

    int softAccent() {
        return blend(panel, accent, dark ? 0.18f : 0.12f);
    }

    int faintAccent() {
        return blend(panel, accent, dark ? 0.08f : 0.05f);
    }

    int pressedSurface() {
        return blend(panel, text, dark ? 0.09f : 0.04f);
    }

    int dockSurface() {
        return dark ? 0xFF222326 : 0xFFE7E9ED;
    }

    int navSelection() {
        return dark ? 0x23FFFFFF : 0x20000000;
    }

    static int contrast(int color) {
        return ColorUtils.calculateLuminance(color) > 0.179 ? Color.BLACK : Color.WHITE;
    }

    static int blend(int base, int overlay, float amount) {
        float value = Math.max(0f, Math.min(1f, amount));
        float keep = 1f - value;
        return Color.rgb(
                Math.round(Color.red(base) * keep + Color.red(overlay) * value),
                Math.round(Color.green(base) * keep + Color.green(overlay) * value),
                Math.round(Color.blue(base) * keep + Color.blue(overlay) * value));
    }
}
