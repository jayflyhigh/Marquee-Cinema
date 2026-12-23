package com.jayflyhigh.marquee.home;

public final class PosterZoomGeometryTest {
    private static void near(float expected, float actual) {
        if (Math.abs(expected - actual) > .01f)
            throw new AssertionError("expected " + expected + ", got " + actual);
    }
    private static void check(boolean condition) {
        if (!condition) throw new AssertionError("Unexpected poster bounds");
    }
    public static void main(String[] args) {
        PosterZoomGeometry g = new PosterZoomGeometry();
        g.fit(400, 800, 600, 900);
        near(400, g.drawnWidth());
        near(600, g.drawnHeight());
        near(0, g.left);
        near(100, g.top);
        check(g.contains(200, 400));
        check(!g.contains(200, 50));

        // Pinching away from the center keeps the image point under the fingers.
        g.pinch(2, 100, 300, 120, 320);
        near(2, g.zoom);
        near(-80, g.left);
        near(-80, g.top);
        // Moving both fingers without changing their span also pans.
        g.pinch(1, 120, 320, 140, 350);
        near(-60, g.left);
        near(-50, g.top);
        // No blank space beyond the actual poster edges.
        g.pan(-10000, -10000);
        near(-400, g.left);
        near(-400, g.top);
        g.pan(10000, 10000);
        near(0, g.left);
        near(0, g.top);

        g.pinch(100, 200, 400, 200, 400);
        near(4, g.zoom);
        g.pinch(.001f, 200, 400, 200, 400);
        near(1, g.zoom);
        near(0, g.left);
        near(100, g.top);
        g.pinch(Float.NaN, 0, 0, 0, 0);
        near(1, g.zoom);

        // Wide artwork stays centered along the axis that can't scroll.
        g.fit(400, 800, 1200, 600);
        g.pinch(2, 200, 400, 200, 400);
        near(800, g.drawnWidth());
        near(400, g.drawnHeight());
        near(200, g.top);
        g.pan(100, -500);
        near(200, g.top);
        near(-100, g.left);

        // Repeated small zooms around a point must not drift.
        g.fit(400, 800, 400, 800);
        for (int n = 0; n < 100; n++) {
            g.pinch(1.03f, 140, 320, 140, 320);
            g.pinch(1 / 1.03f, 140, 320, 140, 320);
        }
        near(1, g.zoom);
        near(0, g.left);
        near(0, g.top);
        System.out.println("PosterZoomGeometryTest passed");
    }
}
