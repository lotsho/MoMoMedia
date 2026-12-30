package com.lotsho.momomedia;

import android.app.*;
import android.view.*;
import android.widget.*;
import static com.lotsho.momomedia.MainActivity.*;

final class TafsirDialog {
    private final MainActivity a;
    private final int surah;
    private final String[] verses;
    private final AlertDialog dialog;
    private final Spinner ayah, source;
    private final TextView commentary, explanation, verse;
    private final Button explain;
    private final ScrollView scroll;
    private int token;
    private String selection = "";

    TafsirDialog(MainActivity owner, String name, int n, String[] lines, int initial) {
        a = owner; surah = n; verses = lines;
        LinearLayout body = a.box(true);
        body.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        body.setPadding(a.dp(10), a.dp(8), a.dp(10), 0);
        LinearLayout actions = a.box(false);
        String[] options = new String[lines.length];
        for (int i = 0; i < lines.length; i++) options[i] = "آية " + (i + 1);
        ayah = spinner(options);
        ayah.setSelection(initial - 1);
        source = spinner(Quran.BOOKS);
        a.add(actions, ayah, 1); a.add(actions, source, 1.55f);
        a.add(body, actions, 0);
        explain = a.button("بسّط التفسير باستخدام Gemini", () -> {});
        explain.setBackground(a.rounded(0xff393770, 12));
        a.add(body, explain, 0);
        a.add(body, a.text("عند الطلب تُرسل الآية والتفسير إلى Google. قد يُخطئ الشرح وقد تُطبق رسوم.", 12, MUTED), 0);
        scroll = new ScrollView(a);
        LinearLayout article = a.box(true);
        explanation = a.text("", 17, MINT);
        verse = a.text("", 22, GOLD);
        commentary = a.text("", 17, INK);
        commentary.setLineSpacing(a.dp(5), 1.1f);
        commentary.setTextIsSelectable(true);
        a.add(article, explanation, 0); a.add(article, verse, 0); a.add(article, commentary, 0);
        scroll.addView(article);
        body.addView(scroll, -1, (int) (a.getResources().getDisplayMetrics().heightPixels * .48f));
        dialog = new AlertDialog.Builder(a).setTitle("تفسير " + name).setView(body)
                .setNegativeButton("إغلاق", null).setPositiveButton("تحديث", null).create();
        dialog.setOnDismissListener(d -> token++);
        AdapterView.OnItemSelectedListener listener = new AdapterView.OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parent, View v, int i, long id) { load(); }
            public void onNothingSelected(AdapterView<?> parent) {}
        };
        ayah.setOnItemSelectedListener(listener); source.setOnItemSelectedListener(listener);
    }

    void show() {
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> { selection = ""; load(); });
        load();
    }

    private Spinner spinner(String[] labels) {
        Spinner view = new Spinner(a);
        view.setAdapter(new ArrayAdapter<>(a, android.R.layout.simple_spinner_dropdown_item, labels));
        return view;
    }

    private void load() {
        int index = ayah.getSelectedItemPosition(), book = source.getSelectedItemPosition();
        if (!dialog.isShowing() || index < 0 || book < 0 || selection.equals(index + ":" + book)) return;
        selection = index + ":" + book;
        int id = ++token;
        String arabic = verses[index];
        verse.setText(arabic);
        explanation.setVisibility(View.GONE);
        commentary.setText("جارٍ تحميل التفسير…");
        explain.setEnabled(false);
        scroll.scrollTo(0, 0);
        a.fetch(() -> Quran.tafsir(surah, index + 1, book), text -> {
            if (token != id) return;
            commentary.setText(text);
            explain.setEnabled(true);
            explain.setOnClickListener(v -> {
                explain.setEnabled(false);
                explanation.setVisibility(View.VISIBLE);
                explanation.setText("جارٍ تبسيط التفسير…");
                scroll.scrollTo(0, 0);
                a.fetch(() -> Quran.explain(a, arabic, text), answer -> {
                    if (token == id) explanation.setText("Gemini  ·  شرح مبسّط\n" + answer);
                }, error -> {
                    if (token == id) { explanation.setText(error); explain.setEnabled(true); }
                });
            });
        }, error -> { if (token == id) commentary.setText(error); });
    }
}
