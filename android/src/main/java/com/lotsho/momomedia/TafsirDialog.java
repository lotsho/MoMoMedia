package com.lotsho.momomedia;

import android.app.*;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import static com.lotsho.momomedia.Ui.*;

final class TafsirDialog {
    private final MainActivity a;
    private final int surah;
    private final String[] verses;
    private final AlertDialog dialog;
    private final Spinner ayah, source;
    private final TextView commentary, explanation, verse, commentaryTitle, aiTitle;
    private final LinearLayout explainBtn, aiCard, aiKeyAction, commentaryLoading, copyBtn;
    private final ProgressBar aiSpinner;
    private final ScrollView scroll;
    private int token;
    private String selection = "";
    private String lastAnswer = "";

    TafsirDialog(MainActivity owner, String name, int n, String[] lines, int initial) {
        a = owner;
        surah = n;
        verses = lines;

        LinearLayout body = a.box(true);
        body.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        body.setPadding(dp(a, 18), dp(a, 16), dp(a, 18), dp(a, 14));

        // Header
        LinearLayout head = a.box(false);
        LinearLayout titleCol = a.box(true);
        titleCol.addView(label(a, "تفسير سورة " + name, 18, INK, true));
        titleCol.addView(label(a, "قراءة التفسير والتبسيط باستخدام Gemini", 11, MUTED, false));
        head.addView(titleCol, new LinearLayout.LayoutParams(0, -2, 1));

        LinearLayout refreshBtn = iconButton(a, R.drawable.ic_refresh, 36, 18,
                SURFACE_ELEVATED, BORDER, CYAN, "تحديث", () -> { selection = ""; load(); });
        LinearLayout.LayoutParams rfp = new LinearLayout.LayoutParams(dp(a, 36), dp(a, 36));
        rfp.setMarginEnd(dp(a, 8));
        head.addView(refreshBtn, rfp);

        LinearLayout closeBtn = iconButton(a, R.drawable.ic_close, 36, 18,
                SURFACE_ELEVATED, BORDER, INK_SECONDARY, "إغلاق", () -> {});
        head.addView(closeBtn);
        body.addView(head);

        // Selectors row
        LinearLayout actions = a.box(false);
        String[] options = new String[lines.length];
        for (int i = 0; i < lines.length; i++) options[i] = "آية " + (i + 1);
        ayah = spinner(options);
        ayah.setSelection(initial - 1);
        source = spinner(Quran.BOOKS);

        LinearLayout.LayoutParams ayLp = new LinearLayout.LayoutParams(0, dp(a, 44), 1);
        ayLp.setMarginEnd(dp(a, 8));
        actions.addView(ayah, ayLp);
        actions.addView(source, new LinearLayout.LayoutParams(0, dp(a, 44), 1.55f));
        LinearLayout.LayoutParams actLp = new LinearLayout.LayoutParams(-1, -2);
        actLp.setMargins(0, dp(a, 14), 0, dp(a, 10));
        body.addView(actions, actLp);

        // Prominent Gemini CTA
        explainBtn = pillButton(a, R.drawable.ic_sparkle, "بسّط التفسير باستخدام Gemini",
                INK, INK, accentGradientButton(a, INDIGO, 0xFF4338CA, 12), null);
        body.addView(explainBtn, new LinearLayout.LayoutParams(-1, -2));

        TextView disclaimer = label(a,
                "عند الطلب تُرسل الآية والتفسير إلى Google. راجع التفسير الأصلي أدناه للتحقق.",
                11, MUTED, false);
        disclaimer.setPadding(dp(a, 2), dp(a, 6), dp(a, 2), dp(a, 10));
        body.addView(disclaimer);

        // Scrollable content area
        scroll = new ScrollView(a);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout article = a.box(true);

        // Gemini AI Result Card
        aiCard = a.box(true);
        aiCard.setBackground(gradientCard(a, AI_BG, 0xFF151930,
                GradientDrawable.Orientation.TOP_BOTTOM, AI_BORDER, 16));
        aiCard.setPadding(dp(a, 14), dp(a, 12), dp(a, 14), dp(a, 14));
        aiCard.setVisibility(View.GONE);

        LinearLayout aiHead = a.box(false);
        ImageView aiIco = icon(a, R.drawable.ic_sparkle, 17, VIOLET);
        LinearLayout.LayoutParams aip = new LinearLayout.LayoutParams(dp(a, 17), dp(a, 17));
        aip.setMarginEnd(dp(a, 7));
        aiHead.addView(aiIco, aip);
        aiTitle = label(a, "Gemini · شرح مبسّط", 13, 0xFFD9D6FE, true);
        aiHead.addView(aiTitle, new LinearLayout.LayoutParams(0, -2, 1));
        aiSpinner = Ui.spinner(a, 16, VIOLET);
        aiSpinner.setVisibility(View.GONE);
        aiHead.addView(aiSpinner);
        copyBtn = iconButton(a, R.drawable.ic_copy, 32, 16,
                0x22FFFFFF, 0, INK_SECONDARY, "نسخ الشرح", () -> {
                    if (lastAnswer.isEmpty()) return;
                    ClipboardManager cm = (ClipboardManager) a.getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) {
                        cm.setPrimaryClip(ClipData.newPlainText("Gemini tafsir", lastAnswer));
                        a.note("تم نسخ الشرح.");
                    }
                });
        aiHead.addView(copyBtn);
        copyBtn.setVisibility(View.GONE);
        aiCard.addView(aiHead);

        explanation = label(a, "", 16, INK, false);
        explanation.setLineSpacing(dp(a, 6), 1.15f);
        explanation.setPadding(0, dp(a, 10), 0, 0);
        explanation.setTextIsSelectable(true);
        aiCard.addView(explanation);

        aiKeyAction = pillButton(a, R.drawable.ic_key, "إعداد مفتاح Gemini",
                CYAN, CYAN, surfaceButton(a, SURFACE_ELEVATED, CYAN_BORDER, 10), null);
        aiKeyAction.setVisibility(View.GONE);
        LinearLayout.LayoutParams kp = new LinearLayout.LayoutParams(-2, -2);
        kp.setMargins(0, dp(a, 12), 0, 0);
        aiCard.addView(aiKeyAction, kp);

        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(-1, -2);
        cardLp.setMargins(0, 0, 0, dp(a, 12));
        article.addView(aiCard, cardLp);

        // Golden Verse Card
        LinearLayout verseCard = a.box(true);
        verseCard.setBackground(gradientCard(a, GOLD_SOFT, 0xFF151C2B,
                GradientDrawable.Orientation.TL_BR, GOLD_BORDER, 16));
        verseCard.setPadding(dp(a, 16), dp(a, 14), dp(a, 16), dp(a, 14));
        verse = label(a, "", 22, GOLD, false);
        verse.setTypeface(Typeface.SERIF);
        verse.setGravity(Gravity.CENTER);
        verse.setLineSpacing(dp(a, 8), 1.18f);
        verse.setTextIsSelectable(true);
        verseCard.addView(verse);
        LinearLayout.LayoutParams vp = new LinearLayout.LayoutParams(-1, -2);
        vp.setMargins(0, 0, 0, dp(a, 12));
        article.addView(verseCard, vp);

        // Commentary Card
        LinearLayout commCard = a.box(true);
        commCard.setBackground(card(a, SURFACE_INPUT, BORDER, 1, 16));
        commCard.setPadding(dp(a, 16), dp(a, 14), dp(a, 16), dp(a, 16));
        commentaryTitle = label(a, "", 12, CYAN, true);
        commentaryTitle.setPadding(0, 0, 0, dp(a, 8));
        commCard.addView(commentaryTitle);

        commentaryLoading = a.box(false);
        commentaryLoading.setGravity(Gravity.CENTER_VERTICAL);
        commentaryLoading.addView(Ui.spinner(a, 18, CYAN));
        TextView loadingTxt = label(a, "جارٍ تحميل التفسير…", 14, MUTED, false);
        loadingTxt.setPaddingRelative(dp(a, 10), 0, 0, 0);
        commentaryLoading.addView(loadingTxt);
        commCard.addView(commentaryLoading);

        commentary = label(a, "", 16, INK_SECONDARY, false);
        commentary.setLineSpacing(dp(a, 6), 1.16f);
        commentary.setTextIsSelectable(true);
        commCard.addView(commentary);
        article.addView(commCard, new LinearLayout.LayoutParams(-1, -2));

        scroll.addView(article);
        body.addView(scroll, new LinearLayout.LayoutParams(-1,
                (int) (a.getResources().getDisplayMetrics().heightPixels * .52f)));

        dialog = new AlertDialog.Builder(a, R.style.AppDialogTheme).setView(body).create();
        closeBtn.setOnClickListener(v -> dialog.dismiss());
        dialog.setOnDismissListener(d -> token++);

        AdapterView.OnItemSelectedListener listener = new AdapterView.OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parent, View v, int i, long id) { load(); }
            public void onNothingSelected(AdapterView<?> parent) {}
        };
        ayah.setOnItemSelectedListener(listener);
        source.setOnItemSelectedListener(listener);
    }

    void show() {
        dialog.show();
        styleDialogWindow(dialog, a);
        load();
    }

    private Spinner spinner(String[] labels) {
        Spinner view = new Spinner(a);
        view.setBackground(card(a, SURFACE_ELEVATED, BORDER, 1, 12));
        view.setPadding(dp(a, 10), 0, dp(a, 10), 0);
        ArrayAdapter<String> arr = new ArrayAdapter<String>(a, android.R.layout.simple_spinner_item, labels) {
            @Override public View getView(int position, View convertView, ViewGroup parent) {
                TextView tv = (TextView) super.getView(position, convertView, parent);
                tv.setTextColor(INK);
                tv.setTextSize(14);
                tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
                return tv;
            }
            @Override public View getDropDownView(int position, View convertView, ViewGroup parent) {
                TextView tv = (TextView) super.getDropDownView(position, convertView, parent);
                tv.setBackgroundColor(SURFACE_ELEVATED);
                tv.setTextColor(INK);
                tv.setTextSize(14);
                tv.setPadding(dp(a, 16), dp(a, 12), dp(a, 16), dp(a, 12));
                return tv;
            }
        };
        view.setAdapter(arr);
        return view;
    }

    private void load() {
        int index = ayah.getSelectedItemPosition(), book = source.getSelectedItemPosition();
        if (!dialog.isShowing() || index < 0 || book < 0 || selection.equals(index + ":" + book)) return;
        selection = index + ":" + book;
        int id = ++token;
        lastAnswer = "";
        String arabic = verses[index];
        verse.setText(arabic);
        commentaryTitle.setText(Quran.BOOKS[book]);
        aiCard.setVisibility(View.GONE);
        aiKeyAction.setVisibility(View.GONE);
        aiSpinner.setVisibility(View.GONE);
        copyBtn.setVisibility(View.GONE);
        commentaryLoading.setVisibility(View.VISIBLE);
        commentary.setText("");
        commentary.setTextColor(INK_SECONDARY);
        explainBtn.setEnabled(false);
        explainBtn.setAlpha(0.55f);
        scroll.scrollTo(0, 0);

        a.fetch(() -> Quran.tafsir(surah, index + 1, book), text -> {
            if (token != id) return;
            commentaryLoading.setVisibility(View.GONE);
            commentary.setText(text);
            explainBtn.setEnabled(true);
            explainBtn.setAlpha(1f);
            Runnable runExplain = () -> {
                if (!Quran.hasKey(a)) {
                    aiCard.setVisibility(View.VISIBLE);
                    aiSpinner.setVisibility(View.GONE);
                    aiTitle.setText("يلزم إعداد مفتاح Gemini");
                    explanation.setText("لتبسيط التفسير باستخدام Gemini، أضف مفتاح Google AI Studio الخاص بك من الإعدادات.");
                    explanation.setTextColor(INK_SECONDARY);
                    aiKeyAction.setVisibility(View.VISIBLE);
                    scroll.scrollTo(0, 0);
                    return;
                }
                explainBtn.setEnabled(false);
                explainBtn.setAlpha(0.6f);
                aiCard.setVisibility(View.VISIBLE);
                aiKeyAction.setVisibility(View.GONE);
                copyBtn.setVisibility(View.GONE);
                aiSpinner.setVisibility(View.VISIBLE);
                aiTitle.setText("Gemini · جارٍ التبسيط…");
                explanation.setText("يتم تلخيص التفسير بلغة عربية مبسّطة…");
                explanation.setTextColor(INK_SECONDARY);
                lastAnswer = "";
                scroll.scrollTo(0, 0);

                a.fetch(() -> Quran.explain(a, arabic, text), answer -> {
                    if (token != id) return;
                    aiSpinner.setVisibility(View.GONE);
                    aiTitle.setText("Gemini · شرح مبسّط");
                    explanation.setText(answer);
                    explanation.setTextColor(INK);
                    lastAnswer = answer;
                    copyBtn.setVisibility(View.VISIBLE);
                    explainBtn.setEnabled(true);
                    explainBtn.setAlpha(1f);
                }, error -> {
                    if (token != id) return;
                    aiSpinner.setVisibility(View.GONE);
                    aiTitle.setText("تعذّر تشغيل Gemini");
                    explanation.setText(error);
                    explanation.setTextColor(DANGER);
                    aiKeyAction.setVisibility(View.VISIBLE);
                    explainBtn.setEnabled(true);
                    explainBtn.setAlpha(1f);
                });
            };
            explainBtn.setOnClickListener(v -> runExplain.run());
            aiKeyAction.setOnClickListener(v -> a.openGeminiSettings(() -> {
                if (token == id && Quran.hasKey(a)) runExplain.run();
            }));
        }, error -> {
            if (token != id) return;
            commentaryLoading.setVisibility(View.GONE);
            commentary.setText(error);
            commentary.setTextColor(DANGER);
        });
    }
}
