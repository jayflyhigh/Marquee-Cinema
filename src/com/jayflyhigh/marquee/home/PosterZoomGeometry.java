package com.jayflyhigh.marquee.home;

/** Poster-space transform in an unchanging, unpadded viewport. No Android dependencies. */
final class PosterZoomGeometry {
    static final float MAX_ZOOM = 4f;
    float width, height, imageWidth, imageHeight, fit, zoom = 1f, left, top;

    void fit(float width, float height, float imageWidth, float imageHeight) {
        this.width = width;
        this.height = height;
        this.imageWidth = imageWidth;
        this.imageHeight = imageHeight;
        fit = Math.min(width / imageWidth, height / imageHeight);
        zoom = 1f;
        left = (width - imageWidth * fit) / 2f;
        top = (height - imageHeight * fit) / 2f;
    }

    float scale() { return fit * zoom; }
    float drawnWidth() { return imageWidth * scale(); }
    float drawnHeight() { return imageHeight * scale(); }

    /** Keep the same image point under the moving midpoint of the two fingers. */
    void pinch(float factor, float oldX, float oldY, float newX, float newY) {
        if (!(factor > 0f) || !Float.isFinite(factor)) return;
        float next = Math.max(1f, Math.min(MAX_ZOOM, zoom * factor));
        float applied = next / zoom;
        left = newX - (oldX - left) * applied;
        top = newY - (oldY - top) * applied;
        zoom = next;
        constrain();
    }

    void pan(float dx, float dy) {
        left += dx;
        top += dy;
        constrain();
    }

    boolean contains(float x, float y) {
        return x >= left && x <= left + drawnWidth() &&
               y >= top && y <= top + drawnHeight();
    }

    private void constrain() {
        left = constrainAxis(left, width, drawnWidth());
        top = constrainAxis(top, height, drawnHeight());
    }

    private static float constrainAxis(float offset, float viewport, float content) {
        if (content <= viewport) return (viewport - content) / 2f;
        return Math.max(viewport - content, Math.min(0f, offset));
    }
}
