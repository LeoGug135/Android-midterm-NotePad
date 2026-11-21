package com.example.android.notepad;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;

/** Keeps gesture progress continuous across dragging, release, and reversal. */
final class RowReveal {
    private final View card;
    private final ViewGroup actions;
    private final boolean overlay;
    final float distance;
    private float progress;
    private ValueAnimator animator;

    RowReveal(View card, ViewGroup actions, boolean overlay, float distance) {
        this.card = card; this.actions = actions;
        this.overlay = overlay; this.distance = Math.max(1, distance);
    }

    float progress() { return progress; }
    void cancel() {
        if (animator != null) { animator.removeAllListeners(); animator.cancel(); animator = null; }
    }
    void drag(float value) { cancel(); apply(value); }
    void reset(float value) { cancel(); apply(value); }

    private void apply(float value) {
        progress = Math.max(overlay ? 0 : -100f, Math.min(1, value));
        float reveal = Math.max(0, progress);
        actions.setVisibility(reveal > .001f ? View.VISIBLE : overlay ? View.GONE : View.INVISIBLE);
        actions.setAlpha(reveal);
        actions.setTranslationX((1 - reveal) * Math.min(distance, 36));
        for (int i = 0; i < actions.getChildCount(); i++)
            actions.getChildAt(i).setEnabled(reveal >= .99f);
        card.setVisibility(overlay && reveal >= .999f ? View.INVISIBLE : View.VISIBLE);
        card.setAlpha(overlay ? 1 - reveal : 1);
        card.setTranslationX(-progress * (overlay ? 28 : distance));
    }

    void settle(final float target) {
        cancel();
        if (Math.abs(progress - target) < .001f) { apply(target); return; }
        animator = ValueAnimator.ofFloat(progress, target);
        animator.setDuration(420);
        animator.setInterpolator(new DecelerateInterpolator(1.5f));
        animator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator animation) {
                apply((Float) animation.getAnimatedValue());
            }
        });
        animator.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) { apply(target); animator = null; }
        });
        animator.start();
    }

    static RowReveal from(View row) {
        return row != null && row.getTag() instanceof RowReveal ? (RowReveal) row.getTag() : null;
    }
}
