package com.lotsho.momomedia;

import android.app.AlertDialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

final class Ui {
    static final int BG_DEEP = 0xFF080C15;
    static final int BG_TOP = 0xFF0F192E;
    static final int SURFACE = 0xFF111827;
    static final int SURFACE_ELEVATED = 0xFF172235;
    static final int SURFACE_INPUT = 0xFF0C1220;
    static final int DOCK = 0xFF0E1525;
    static final int BORDER = 0xFF223047;
    static final int BORDER_STRONG = 0xFF314563;
    static final int CYAN = 0xFF22D3EE;
    static final int CYAN_SOFT = 0x2422D3EE;
    static final int CYAN_BORDER = 0x5522D3EE;
    static final int INDIGO = 0xFF6366F1;
    static final int VIOLET = 0xFF818CF8;
    static final int AI_BG = 0xFF191D38;
    static final int AI_BORDER = 0xFF4F46E5;
    static final int GOLD = 0xFFF2D48C;
    static final int GOLD_SOFT = 0xFF231F16;
    static final int GOLD_BORDER = 0xFF4F4126;
    static final int INK = 0xFFF8FAFC;
    static final int INK_SECONDARY = 0xFFCBD5E1;
    static final int MUTED = 0xFF7E93B0;
    static final int SUCCESS = 0xFF34D399;
    static final int DANGER = 0xFFF87171;
    static final int DANGER_BG = 0xFF28151A;

    private Ui() {}

    static int dp(Context ctx, int n) {
        return Math.round(ctx.getResources().getDisplayMetrics().density * n);
    }

    static GradientDrawable card(Context ctx, int fill, int stroke, int strokeDp, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(ctx, radiusDp));
        if (stroke != 0 && strokeDp > 0) d.setStroke(dp(ctx, strokeDp), stroke);
        return d;
    }

    static GradientDrawable gradientCard(Context ctx, int start, int end,
                                         GradientDrawable.Orientation dir,
                                         int stroke, int radiusDp) {
        GradientDrawable d = new GradientDrawable(dir, new int[]{start, end});
        d.setCornerRadius(dp(ctx, radiusDp));
        if (stroke != 0) d.setStroke(dp(ctx, 1), stroke);
        return d;
    }

    static GradientDrawable circle(Context ctx, int fill, int stroke, int strokeDp) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(fill);
        if (stroke != 0 && strokeDp > 0) d.setStroke(dp(ctx, strokeDp), stroke);
        return d;
    }

    static RippleDrawable ripple(Context ctx, Drawable content, int rippleColor, int radiusDp) {
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(Color.WHITE);
        mask.setCornerRadius(radiusDp < 0 ? 9999 : dp(ctx, radiusDp));
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), content, mask);
    }

    static RippleDrawable rippleCircle(Context ctx, Drawable content, int rippleColor) {
        GradientDrawable mask = new GradientDrawable();
        mask.setShape(GradientDrawable.OVAL);
        mask.setColor(Color.WHITE);
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), content, mask);
    }

    static RippleDrawable surfaceButton(Context ctx, int fill, int stroke, int radiusDp) {
        return ripple(ctx, card(ctx, fill, stroke, stroke == 0 ? 0 : 1, radiusDp), 0x33FFFFFF, radiusDp);
    }

    static RippleDrawable accentGradientButton(Context ctx, int start, int end, int radiusDp) {
        GradientDrawable bg = gradientCard(ctx, start, end,
                GradientDrawable.Orientation.TL_BR, 0x33FFFFFF, radiusDp);
        return ripple(ctx, bg, 0x44FFFFFF, radiusDp);
    }

    static ImageView icon(Context ctx, int resId, int sizeDp, int tint) {
        ImageView iv = new ImageView(ctx);
        iv.setImageResource(resId);
        iv.setColorFilter(tint);
        int px = dp(ctx, sizeDp);
        iv.setLayoutParams(new LinearLayout.LayoutParams(px, px));
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        return iv;
    }

    static LinearLayout iconButton(Context ctx, int resId, int btnSizeDp, int iconSizeDp,
                                   int fill, int stroke, int tint, String desc, Runnable action) {
        LinearLayout box = new LinearLayout(ctx);
        box.setGravity(Gravity.CENTER);
        box.setBackground(rippleCircle(ctx, circle(ctx, fill, stroke, stroke == 0 ? 0 : 1), 0x3322D3EE));
        box.setContentDescription(desc);
        box.setClickable(true);
        box.setFocusable(true);
        ImageView iv = icon(ctx, resId, iconSizeDp, tint);
        box.addView(iv);
        int px = dp(ctx, btnSizeDp);
        box.setLayoutParams(new LinearLayout.LayoutParams(px, px));
        if (action != null) box.setOnClickListener(v -> action.run());
        return box;
    }

    static LinearLayout pillButton(Context ctx, int iconRes, String label, int iconTint,
                                   int textColor, Drawable bg, Runnable action) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        row.setPadding(dp(ctx, 14), dp(ctx, 9), dp(ctx, 14), dp(ctx, 9));
        row.setMinimumHeight(dp(ctx, 44));
        row.setBackground(bg);
        row.setClickable(true);
        row.setFocusable(true);
        if (iconRes != 0) {
            ImageView iv = icon(ctx, iconRes, 17, iconTint);
            LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(ctx, 17), dp(ctx, 17));
            ip.setMarginEnd(dp(ctx, 7));
            row.addView(iv, ip);
        }
        TextView tv = new TextView(ctx);
        tv.setText(label);
        tv.setTextColor(textColor);
        tv.setTextSize(14);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        tv.setSingleLine(true);
        tv.setEllipsize(android.text.TextUtils.TruncateAt.END);
        row.addView(tv);
        if (action != null) row.setOnClickListener(v -> action.run());
        return row;
    }

    static ProgressBar spinner(Context ctx, int sizeDp, int tint) {
        ProgressBar pb = new ProgressBar(ctx);
        pb.setIndeterminate(true);
        pb.setIndeterminateTintList(ColorStateList.valueOf(tint));
        int px = dp(ctx, sizeDp);
        pb.setLayoutParams(new LinearLayout.LayoutParams(px, px));
        return pb;
    }

    static TextView label(Context ctx, String text, int sizeSp, int color, boolean medium) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextSize(sizeSp);
        tv.setTextColor(color);
        if (medium) tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return tv;
    }

    static void styleDialogWindow(AlertDialog dialog, Context ctx) {
        if (dialog.getWindow() == null) return;
        dialog.getWindow().setBackgroundDrawable(card(ctx, SURFACE, BORDER_STRONG, 1, 20));
    }

    static View divider(Context ctx, int color) {
        View v = new View(ctx);
        v.setBackgroundColor(color);
        v.setLayoutParams(new LinearLayout.LayoutParams(-1, Math.max(1, dp(ctx, 1))));
        return v;
    }
}
