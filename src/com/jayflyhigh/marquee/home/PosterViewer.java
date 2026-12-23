package com.jayflyhigh.marquee.home;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.graphics.RectF;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;

/** A fixed viewport: gestures move only the poster matrix, never the touch surface. */
final class PosterViewer {
    static void show(MainActivity activity, View origin, Movie movie, PosterImageLoader loader) {
        Dialog dialog = new Dialog(activity, android.R.style.Theme_Material_NoActionBar);
        dialog.getWindow().setBackgroundDrawable(new ColorDrawable(0));
        FrameLayout backdrop = new FrameLayout(activity);
        ColorDrawable shade = new ColorDrawable(0xff08090b);
        shade.setAlpha(0);
        backdrop.setBackground(shade);

        int[] location = new int[2];
        origin.getLocationOnScreen(location);
        RectF thumbnail = new RectF(location[0], location[1],
                location[0] + origin.getWidth(), location[1] + origin.getHeight());
        ZoomPoster image = new ZoomPoster(activity, dialog, shade, thumbnail);
        image.setContentDescription(movie.title + " poster. Pinch to zoom, swipe down to close.");
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER);
        int margin = Math.round(20 * activity.getResources().getDisplayMetrics().density);
        lp.setMargins(margin, margin, margin, margin);
        backdrop.addView(image, lp);
        dialog.setContentView(backdrop);
        backdrop.setOnClickListener(v -> image.close());
        dialog.setOnKeyListener((d, key, event) -> {
            if (key != KeyEvent.KEYCODE_BACK) return false;
            if (event.getAction() == KeyEvent.ACTION_UP) image.close();
            return true;
        });
        dialog.setOnDismissListener(d -> image.dispose());

        dialog.show();
        dialog.getWindow().setLayout(-1, -1);
        image.animateTo(0, 0, 0, 238, 180, false);
        int size = activity.getResources().getDisplayMetrics().widthPixels;
        loader.load(image, movie.poster, Math.max(size, 1080), Math.max(size * 3 / 2, 1600));
    }

    private static final class ZoomPoster extends ImageView {
        private final Dialog dialog;
        private final ColorDrawable shade;
        private final RectF thumbnail;
        private final PosterZoomGeometry geometry = new PosterZoomGeometry();
        private final Matrix matrix = new Matrix();
        private final int touchSlop;
        private final float dismissDistance;
        private final int[] screenLocation = new int[2];

        private ValueAnimator animation;
        private boolean ready, entered, closing, multiple, moved;
        private int first = -1, second = -1;
        private float lastX, lastY, lastSpan, downX, downY, swipe;
        private float displayedScale, displayedX, displayedY;

        ZoomPoster(Context context, Dialog dialog, ColorDrawable shade, RectF thumbnail) {
            super(context);
            this.dialog = dialog;
            this.shade = shade;
            this.thumbnail = thumbnail;
            touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
            dismissDistance = 100f * getResources().getDisplayMetrics().density;
            setScaleType(ScaleType.MATRIX);
        }

        @Override public void setImageBitmap(Bitmap bitmap) {
            super.setImageBitmap(bitmap);
            prepare();
        }

        @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            prepare();
        }

        private void prepare() {
            Drawable drawable = getDrawable();
            if (geometry == null || drawable == null || getWidth() <= 0 || getHeight() <= 0
                    || drawable.getIntrinsicWidth() <= 0 || drawable.getIntrinsicHeight() <= 0
                    || closing) return;
            cancelAnimation();
            geometry.fit(getWidth(), getHeight(), drawable.getIntrinsicWidth(), drawable.getIntrinsicHeight());
            ready = true;
            swipe = 0;
            if (!entered && first == -1) {
                entered = true;
                getLocationOnScreen(screenLocation);
                float scale = thumbnailScale();
                render(scale, thumbnailX(scale), thumbnailY(scale));
                animateTo(geometry.scale(), geometry.left, geometry.top, 238, 240, false);
            } else {
                entered = true;
                renderGeometry();
            }
        }

        private float thumbnailScale() {
            return Math.max(.001f, Math.min(thumbnail.width() / geometry.imageWidth,
                    thumbnail.height() / geometry.imageHeight));
        }
        private float thumbnailX(float scale) {
            return thumbnail.centerX() - screenLocation[0] - geometry.imageWidth * scale / 2f;
        }
        private float thumbnailY(float scale) {
            return thumbnail.centerY() - screenLocation[1] - geometry.imageHeight * scale / 2f;
        }

        private void render(float scale, float x, float y) {
            displayedScale = scale;
            displayedX = x;
            displayedY = y;
            matrix.setScale(scale, scale);
            matrix.postTranslate(x, y);
            setImageMatrix(matrix);
        }

        private void renderGeometry() {
            render(geometry.scale(), geometry.left, geometry.top + swipe);
            shade.setAlpha(Math.round(238 * (1f - Math.min(.5f, swipe / Math.max(1f, getHeight())))));
        }

        private void cancelAnimation() {
            if (animation == null) return;
            animation.removeAllListeners();
            animation.removeAllUpdateListeners();
            animation.cancel();
            animation = null;
        }

        private void animateTo(float scale, float x, float y, int alpha, long duration, boolean dismiss) {
            cancelAnimation();
            final float startScale = displayedScale, startX = displayedX, startY = displayedY;
            final int startAlpha = shade.getAlpha();
            animation = ValueAnimator.ofFloat(0f, 1f);
            animation.setDuration(duration);
            animation.setInterpolator(new DecelerateInterpolator());
            animation.addUpdateListener(a -> {
                float f = (float) a.getAnimatedValue();
                if (ready) render(startScale + (scale - startScale) * f,
                        startX + (x - startX) * f, startY + (y - startY) * f);
                shade.setAlpha(Math.round(startAlpha + (alpha - startAlpha) * f));
            });
            animation.addListener(new AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(Animator a) {
                    animation = null;
                    if (dismiss) dialog.dismiss();
                }
            });
            animation.start();
        }

        private void close() {
            if (closing) return;
            closing = true;
            if (ready) {
                getLocationOnScreen(screenLocation);
                float scale = thumbnailScale();
                animateTo(scale, thumbnailX(scale), thumbnailY(scale), 0, 210, true);
            } else {
                animateTo(0, 0, 0, 0, 150, true);
            }
        }

        private void dispose() {
            closing = true;
            cancelAnimation();
            // Invalidate any in-flight loader callback after the dialog closes.
            setTag(null);
        }

        // Pick surviving pointer IDs and rebase every time the pointer count changes.
        // In particular, lifting either pinch finger cannot create a stale pan delta.
        private void rebase(MotionEvent e, int excluded) {
            first = second = -1;
            int a = -1, b = -1;
            for (int i = 0; i < e.getPointerCount(); i++) {
                if (i == excluded) continue;
                if (a < 0) { a = i; first = e.getPointerId(i); }
                else { b = i; second = e.getPointerId(i); break; }
            }
            if (a < 0) return;
            lastX = e.getX(a);
            lastY = e.getY(a);
            if (b >= 0) {
                lastX = (lastX + e.getX(b)) / 2f;
                lastY = (lastY + e.getY(b)) / 2f;
                lastSpan = span(e, a, b);
            }
        }

        private static float span(MotionEvent e, int a, int b) {
            return (float) Math.hypot(e.getX(a) - e.getX(b), e.getY(a) - e.getY(b));
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            if (closing) return true;
            int action = e.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                if (ready) {
                    cancelAnimation();
                    swipe = 0;
                    renderGeometry();
                }
                multiple = moved = false;
                rebase(e, -1);
                downX = lastX;
                downY = lastY;
                return true;
            }
            if (action == MotionEvent.ACTION_POINTER_DOWN || action == MotionEvent.ACTION_POINTER_UP) {
                multiple = moved = true;
                swipe = 0;
                if (ready) renderGeometry();
                rebase(e, action == MotionEvent.ACTION_POINTER_UP ? e.getActionIndex() : -1);
                return true;
            }
            if (action == MotionEvent.ACTION_MOVE && ready) {
                int a = e.findPointerIndex(first), b = e.findPointerIndex(second);
                if (a < 0) { rebase(e, -1); return true; }
                if (b >= 0 && b != a) {
                    float x = (e.getX(a) + e.getX(b)) / 2f;
                    float y = (e.getY(a) + e.getY(b)) / 2f;
                    float currentSpan = span(e, a, b);
                    if (lastSpan > 1f && currentSpan > 1f)
                        geometry.pinch(currentSpan / lastSpan, lastX, lastY, x, y);
                    lastX = x;
                    lastY = y;
                    lastSpan = currentSpan;
                    renderGeometry();
                } else {
                    float x = e.getX(a), y = e.getY(a);
                    float dx = x - downX, dy = y - downY;
                    if (Math.abs(dx) > touchSlop || Math.abs(dy) > touchSlop) moved = true;
                    if (geometry.zoom > 1f) {
                        geometry.pan(x - lastX, y - lastY);
                        renderGeometry();
                    } else if (!multiple && moved) {
                        swipe = dy > 0 && dy > Math.abs(dx) ? dy : 0f;
                        renderGeometry();
                    }
                    lastX = x;
                    lastY = y;
                }
                return true;
            }
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                if (action == MotionEvent.ACTION_UP && !multiple) {
                    if (ready && geometry.zoom == 1f && swipe > dismissDistance) {
                        close();
                        return true;
                    }
                    if (!moved && (!ready || !geometry.contains(e.getX(), e.getY()))) {
                        performClick();
                        close();
                        return true;
                    }
                }
                if (ready && swipe != 0f) {
                    swipe = 0;
                    animateTo(geometry.scale(), geometry.left, geometry.top, 238, 150, false);
                }
                first = second = -1;
                return true;
            }
            return true;
        }

        @Override public boolean performClick() {
            super.performClick();
            return true;
        }
    }
}
