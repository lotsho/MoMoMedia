package com.lotsho.momomedia;

import android.app.AlertDialog;
import android.graphics.Typeface;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import static com.lotsho.momomedia.Ui.*;

final class GeminiDialog {
    private final MainActivity a;
    private final Runnable onChanged;
    private final AlertDialog dialog;
    private final TextView badge, feedback;
    private final EditText input;
    private final ProgressBar busy;
    private final View testBtn, saveBtn, clearBtn;
    private boolean revealed;

    GeminiDialog(MainActivity owner, Runnable onChanged) {
        this.a = owner;
        this.onChanged = onChanged;

        LinearLayout body = new LinearLayout(a);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        body.setPadding(dp(a, 20), dp(a, 18), dp(a, 20), dp(a, 16));

        // Header
        LinearLayout head = new LinearLayout(a);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout iconWrap = new LinearLayout(a);
        iconWrap.setGravity(Gravity.CENTER);
        iconWrap.setBackground(gradientCard(a, INDIGO, 0xFF4338CA,
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR, 0x55A5B4FC, 12));
        iconWrap.addView(icon(a, R.drawable.ic_sparkle, 20, INK));
        head.addView(iconWrap, new LinearLayout.LayoutParams(dp(a, 40), dp(a, 40)));

        LinearLayout titles = new LinearLayout(a);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.setPadding(dp(a, 12), 0, dp(a, 12), 0);
        titles.addView(label(a, "إعدادات Gemini AI", 18, INK, true));
        badge = label(a, "", 12, MUTED, false);
        badge.setPadding(0, dp(a, 2), 0, 0);
        titles.addView(badge);
        head.addView(titles, new LinearLayout.LayoutParams(0, -2, 1));

        LinearLayout closeBtn = iconButton(a, R.drawable.ic_close, 36, 18,
                SURFACE_ELEVATED, BORDER, INK_SECONDARY, "إغلاق", () -> {});
        head.addView(closeBtn);
        body.addView(head);

        // Info text
        TextView info = label(a,
                "يمكنك لصق مفتاح Google AI Studio هنا لتفعيل شرح التفسير داخل التطبيق أو تحديث المفتاح الحالي. يُحفظ المفتاح محليًا على جهازك فقط.",
                13, INK_SECONDARY, false);
        info.setLineSpacing(dp(a, 3), 1.05f);
        info.setPadding(0, dp(a, 14), 0, dp(a, 12));
        body.addView(info);

        // Input container
        LinearLayout fieldRow = new LinearLayout(a);
        fieldRow.setOrientation(LinearLayout.HORIZONTAL);
        fieldRow.setGravity(Gravity.CENTER_VERTICAL);
        fieldRow.setBackground(card(a, SURFACE_INPUT, BORDER_STRONG, 1, 14));
        fieldRow.setPadding(dp(a, 12), dp(a, 4), dp(a, 6), dp(a, 4));

        input = new EditText(a);
        input.setSingleLine(true);
        input.setBackground(null);
        input.setTextColor(INK);
        input.setHintTextColor(MUTED);
        input.setHint("AIza... أو AQ....");
        input.setTextSize(14);
        input.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        input.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        input.setTypeface(Typeface.MONOSPACE);
        String existing = Quran.savedUserKey(a);
        if (existing != null) input.setText(existing);
        fieldRow.addView(input, new LinearLayout.LayoutParams(0, dp(a, 44), 1));

        TextView toggle = label(a, "إظهار", 12, CYAN, true);
        toggle.setPadding(dp(a, 10), dp(a, 8), dp(a, 10), dp(a, 8));
        toggle.setBackground(surfaceButton(a, 0x00000000, 0, 10));
        toggle.setOnClickListener(v -> {
            revealed = !revealed;
            input.setInputType(revealed
                    ? InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                    : InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            input.setTypeface(Typeface.MONOSPACE);
            input.setSelection(input.getText().length());
            toggle.setText(revealed ? "إخفاء" : "إظهار");
        });
        fieldRow.addView(toggle);
        body.addView(fieldRow);

        // Status / feedback row
        LinearLayout statusRow = new LinearLayout(a);
        statusRow.setOrientation(LinearLayout.HORIZONTAL);
        statusRow.setGravity(Gravity.CENTER_VERTICAL);
        statusRow.setPadding(0, dp(a, 12), 0, dp(a, 6));
        busy = spinner(a, 18, CYAN);
        busy.setVisibility(View.GONE);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(dp(a, 18), dp(a, 18));
        bp.setMarginEnd(dp(a, 8));
        statusRow.addView(busy, bp);
        feedback = label(a, "", 13, MUTED, false);
        feedback.setLineSpacing(dp(a, 2), 1.05f);
        statusRow.addView(feedback, new LinearLayout.LayoutParams(0, -2, 1));
        body.addView(statusRow);

        // Model info pill
        TextView modelNote = label(a, "النموذج: " + Quran.GEMINI_MODEL + " · لا يُرسل أي نص إلا عند طلب الشرح.", 12, MUTED, false);
        modelNote.setPadding(0, dp(a, 4), 0, dp(a, 16));
        body.addView(modelNote);

        // Action buttons
        LinearLayout actions = new LinearLayout(a);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.CENTER_VERTICAL);

        saveBtn = pillButton(a, R.drawable.ic_check, "حفظ", INK, INK,
                accentGradientButton(a, INDIGO, 0xFF0891B2, 12), this::save);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(0, -2, 1);
        sp.setMarginEnd(dp(a, 8));
        actions.addView(saveBtn, sp);

        testBtn = pillButton(a, R.drawable.ic_refresh, "اختبار", CYAN, CYAN,
                surfaceButton(a, SURFACE_ELEVATED, CYAN_BORDER, 12), this::test);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, -2, 1);
        actions.addView(testBtn, tp);
        body.addView(actions);

        clearBtn = pillButton(a, R.drawable.ic_trash, "حذف المفتاح المحفوظ", DANGER, DANGER,
                surfaceButton(a, DANGER_BG, 0x44F87171, 12), this::clear);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2);
        cp.setMargins(0, dp(a, 10), 0, 0);
        body.addView(clearBtn, cp);

        dialog = new AlertDialog.Builder(a, R.style.AppDialogTheme).setView(body).create();
        closeBtn.setOnClickListener(v -> dialog.dismiss());
        refreshState();
    }

    void show() {
        dialog.show();
        styleDialogWindow(dialog, a);
    }

    private void refreshState() {
        String source = Quran.keySource(a);
        if ("user".equals(source)) {
            badge.setText("● مفعّل · مفتاح محفوظ على الجهاز");
            badge.setTextColor(SUCCESS);
            clearBtn.setVisibility(View.VISIBLE);
        } else if ("bundled".equals(source)) {
            badge.setText("● مفعّل · مفتاح النسخة الخاصة");
            badge.setTextColor(CYAN);
            clearBtn.setVisibility(View.GONE);
        } else {
            badge.setText("● غير مفعّل · أضف مفتاحًا للتشغيل");
            badge.setTextColor(DANGER);
            clearBtn.setVisibility(View.GONE);
        }
    }

    private void setBusy(boolean loading) {
        busy.setVisibility(loading ? View.VISIBLE : View.GONE);
        testBtn.setEnabled(!loading);
        saveBtn.setEnabled(!loading);
        clearBtn.setEnabled(!loading);
    }

    private void save() {
        String key = input.getText().toString().trim();
        if (key.isEmpty()) {
            feedback.setText("أدخل المفتاح أولًا أو اضغط حذف لإزالة المفتاح المحفوظ.");
            feedback.setTextColor(DANGER);
            return;
        }
        if (!Quran.isValidKeyFormat(key)) {
            feedback.setText("صيغة المفتاح غير صحيحة. انسخ المفتاح الخام دون مسافات أو علامات اقتباس.");
            feedback.setTextColor(DANGER);
            return;
        }
        Quran.saveUserKey(a, key);
        feedback.setText("تم حفظ المفتاح بنجاح على الجهاز.");
        feedback.setTextColor(SUCCESS);
        refreshState();
        if (onChanged != null) onChanged.run();
    }

    private void clear() {
        Quran.clearUserKey(a);
        input.setText("");
        feedback.setText(Quran.bundledKey(a) != null
                ? "تم حذف المفتاح المخصص. سيعود التطبيق لاستخدام مفتاح النسخة الخاصة."
                : "تم حذف المفتاح المحفوظ.");
        feedback.setTextColor(INK_SECONDARY);
        refreshState();
        if (onChanged != null) onChanged.run();
    }

    private void test() {
        String entered = input.getText().toString().trim();
        String keyToTest = entered.isEmpty() ? Quran.activeKey(a) : entered;
        setBusy(true);
        feedback.setText("جارٍ اختبار الاتصال بـ Google Gemini…");
        feedback.setTextColor(INK_SECONDARY);
        a.fetch(() -> Quran.testGeminiKey(a, keyToTest), ok -> {
            setBusy(false);
            feedback.setText(ok);
            feedback.setTextColor(SUCCESS);
            if (!entered.isEmpty() && Quran.isValidKeyFormat(entered)) {
                Quran.saveUserKey(a, entered);
                refreshState();
                if (onChanged != null) onChanged.run();
            }
        }, err -> {
            setBusy(false);
            feedback.setText(err);
            feedback.setTextColor(DANGER);
        });
    }
}
