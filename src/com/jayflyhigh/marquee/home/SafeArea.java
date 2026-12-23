package com.jayflyhigh.marquee.home;

import android.app.Activity;
import android.graphics.Insets;
import android.os.Build;
import android.view.DisplayCutout;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowMetrics;

/** Keep visible controls within stable system bars, display cutouts and the keyboard. */
final class SafeArea {
    static void configure(Window window) {
        if (Build.VERSION.SDK_INT >= 30) {
            // All modern versions follow the same explicit inset policy.
            window.setDecorFitsSystemWindows(false);
        }
    }

    static void attach(View container, View content) {
        if (Build.VERSION.SDK_INT < 30) return; // Older decor already fits system windows.
        container.setOnApplyWindowInsetsListener((view, insets) -> {
            Insets safe = safeInsets(insets);
            Insets ime = insets.getInsets(WindowInsets.Type.ime());
            content.setPadding(safe.left, safe.top, safe.right, Math.max(safe.bottom, ime.bottom));
            return insets;
        });
    }

    private static Insets safeInsets(WindowInsets insets) {
        Insets bars = insets.getInsetsIgnoringVisibility(
                WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
        DisplayCutout cutout = insets.getDisplayCutout();
        if (cutout == null) return bars;
        return Insets.of(Math.max(bars.left, cutout.getSafeInsetLeft()),
                Math.max(bars.top, cutout.getSafeInsetTop()),
                Math.max(bars.right, cutout.getSafeInsetRight()),
                Math.max(bars.bottom, cutout.getSafeInsetBottom()));
    }

    static int contentWidth(Activity activity) {
        if (Build.VERSION.SDK_INT >= 30) {
            WindowMetrics metrics = activity.getWindowManager().getCurrentWindowMetrics();
            Insets safe = safeInsets(metrics.getWindowInsets());
            return Math.max(1, metrics.getBounds().width() - safe.left - safe.right);
        }
        return activity.getResources().getDisplayMetrics().widthPixels;
    }
}
