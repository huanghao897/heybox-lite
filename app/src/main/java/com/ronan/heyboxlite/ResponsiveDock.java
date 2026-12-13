package com.ronan.heyboxlite;

final class ResponsiveDock {
    private static final float RECTANGULAR_WIDTH_RATIO = 0.40f;
    private static final float ROUND_WIDTH_RATIO = 0.38f;
    private static final float HEIGHT_TO_WIDTH_RATIO = 0.34f;
    private static final float RECTANGULAR_BOTTOM_MARGIN_RATIO = 0.01f;
    private static final float ROUND_BOTTOM_MARGIN_RATIO = 0.022f;

    private ResponsiveDock() {}

    /** The painted island scales; the two adjacent finger targets do not shrink below 36dp. */
    static Dimensions forDisplay(android.util.DisplayMetrics metrics, boolean round, float scale) {
        int shortEdge = Math.min(metrics.widthPixels, metrics.heightPixels);
        Dimensions preferred = fromScreen(metrics.widthPixels, metrics.heightPixels, round, scale);
        int touch = Math.round(36 * metrics.density);
        int width = Math.min(Math.max(1, shortEdge - 2), Math.max(preferred.width, 2 * touch));
        int height = Math.max(preferred.height, touch);
        int margin = round ? Math.max(preferred.marginBottom, chordInset(shortEdge, width))
                : preferred.marginBottom;
        int face = Math.min(height, Math.max(preferred.height,
                Math.round((18 + 12 * Math.max(0.5f, scale)) * metrics.density)));
        int inset = Math.max(1, Math.round(face * 0.07f));
        int icon = Math.max(preferred.iconSize, Math.round(face * 0.57f));
        return new Dimensions(width, height, margin, inset,
                (height - face) / 2 + inset, inset, icon);
    }

    static Dimensions fromScreen(int widthPixels, int heightPixels) {
        return fromScreen(widthPixels, heightPixels, false);
    }

    static Dimensions fromScreen(int widthPixels, int heightPixels,
                                 boolean roundScreen) {
        return fromScreen(widthPixels, heightPixels, roundScreen, 1.0f);
    }

    static Dimensions fromScreen(int widthPixels, int heightPixels,
                                 boolean roundScreen, float uiScale) {
        int shortEdge = Math.max(1, Math.min(widthPixels, heightPixels));
        float scale = Float.isNaN(uiScale) || Float.isInfinite(uiScale)
                ? 1.0f : Math.max(0.5f, Math.min(1.6f, uiScale));
        float widthRatio = roundScreen ? ROUND_WIDTH_RATIO : RECTANGULAR_WIDTH_RATIO;
        int width = Math.min(Math.max(1, shortEdge - 2),
                scaled(shortEdge, widthRatio * scale));
        int height = scaled(width, HEIGHT_TO_WIDTH_RATIO);
        int marginBottom = scaled(shortEdge, (roundScreen
                ? ROUND_BOTTOM_MARGIN_RATIO : RECTANGULAR_BOTTOM_MARGIN_RATIO) * scale);
        if (roundScreen) {
            // Keep the whole hit area inside the lower chord, including pixel-aligned centering.
            marginBottom = Math.max(marginBottom, chordInset(shortEdge, width));
        }
        int paddingHorizontal = Math.max(1, Math.round(height * 0.08f));
        int paddingVertical = Math.max(1, Math.round(height * 0.05f));
        int itemMargin = Math.max(1, Math.round(height * 0.05f));
        int iconSize = Math.min(scaled(height, 0.52f), Math.max(1, height - 2));
        return new Dimensions(width, height, marginBottom, paddingHorizontal,
                paddingVertical, itemMargin, iconSize);
    }

    private static int chordInset(int diameter, int width) {
        double radius = diameter / 2.0;
        // CENTER_HORIZONTAL truncates the leading inset, even for odd screen diameters.
        double halfWidth = radius - Math.floor((diameter - width) / 2.0);
        return (int) Math.ceil(radius - Math.sqrt(radius * radius - halfWidth * halfWidth));
    }

    private static int scaled(int extent, float ratio) {
        return Math.max(1, Math.round(extent * ratio));
    }

    static final class Dimensions {
        final int width;
        final int height;
        final int marginBottom;
        final int paddingHorizontal;
        final int paddingVertical;
        final int itemMargin;
        final int iconSize;

        Dimensions(int width, int height, int marginBottom, int paddingHorizontal,
                   int paddingVertical, int itemMargin, int iconSize) {
            this.width = width;
            this.height = height;
            this.marginBottom = marginBottom;
            this.paddingHorizontal = paddingHorizontal;
            this.paddingVertical = paddingVertical;
            this.itemMargin = itemMargin;
            this.iconSize = iconSize;
        }
    }
}
