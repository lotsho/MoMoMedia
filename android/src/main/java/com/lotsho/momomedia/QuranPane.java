package com.lotsho.momomedia;

import android.app.*;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.*;
import android.text.style.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.function.IntConsumer;
import java.util.regex.*;
import org.json.*;
import static com.lotsho.momomedia.Ui.*;

final class QuranPane {
    private static final String BISMILLAH = "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ";
    private static final Pattern WORD = Pattern.compile("\\S*[\\u0621-\\u063a\\u0641-\\u064a\\u0671]\\S*");

    private final MainActivity a;
    final LinearLayout view;
    private final TextView surahLabel, reciterLabel, status, bannerTitle, bannerMeta, bannerNum, bismillah;
    private final ProgressBar loadingBar;
    private final LinearLayout bannerWrap;
    private final Switch sync;
    private final ListView verses;
    private final List<Quran.Reader> readers = new ArrayList<>();
    private Quran.Reader reader = new Quran.Reader("mishary-alafasy/r1", "مشاري العفاسي");
    private final String[] names = new String[114], english = new String[114];
    private final int[] counts = new int[114];
    private String[] lines = {};
    private JSONArray ayahs, words;
    private int chapterToken, timingToken, current, spoken;
    private final Map<Integer, Integer> wordCounts = new HashMap<>();
    int number = 1;
    boolean active;
    private boolean loading, loaded;

    QuranPane(MainActivity activity) {
        a = activity;
        view = a.box(true);
        view.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        // Top Selector Row (Surah + Reciter)
        LinearLayout selectors = a.box(false);
        LinearLayout surahBtn = makeSelector("اختيار السورة", GOLD, GOLD_SOFT, GOLD_BORDER, () -> {
            if (!loaded) { load(); return; }
            String[] primary = new String[114];
            String[] secondary = new String[114];
            String[] badges = new String[114];
            for (int i = 0; i < 114; i++) {
                badges[i] = String.valueOf(i + 1);
                primary[i] = names[i];
                secondary[i] = english[i] + "  ·  " + counts[i] + " آية";
            }
            choose("اختر سورة للاستماع", badges, primary, secondary, true, i -> select(i + 1, true));
        });
        surahLabel = (TextView) surahBtn.getChildAt(0);

        LinearLayout reciterBtn = makeSelector(reader.name, INK, SURFACE_ELEVATED, BORDER, null);
        reciterLabel = (TextView) reciterBtn.getChildAt(0);
        reciterBtn.setOnClickListener(v -> {
            if (readers.isEmpty()) { loadReaders(); return; }
            List<Quran.Reader> snapshot = new ArrayList<>(readers);
            String[] primary = new String[snapshot.size()];
            for (int i = 0; i < snapshot.size(); i++) primary[i] = snapshot.get(i).name;
            choose("اختر القارئ", null, primary, null, false, i -> {
                reader = snapshot.get(i);
                reciterLabel.setText(reader.name);
                play(0);
            });
        });

        LinearLayout.LayoutParams s1 = new LinearLayout.LayoutParams(0, -2, 1f);
        s1.setMarginEnd(dp(a, 6));
        selectors.addView(surahBtn, s1);
        selectors.addView(reciterBtn, new LinearLayout.LayoutParams(0, -2, 1.15f));
        LinearLayout.LayoutParams selLp = new LinearLayout.LayoutParams(-1, -2);
        selLp.setMargins(0, 0, 0, dp(a, 6));
        view.addView(selectors, selLp);

        // Action row: Tafsir Gemini CTA + Sync Switch
        LinearLayout tools = a.box(false);
        LinearLayout tafsirBtn = pillButton(a, R.drawable.ic_sparkle, "تفسير الآية · Gemini",
                INK, INK, accentGradientButton(a, INDIGO, 0xFF4338CA, 12),
                () -> openTafsir(Math.max(1, current)));
        LinearLayout.LayoutParams tfLp = new LinearLayout.LayoutParams(0, -2, 1);
        tfLp.setMarginEnd(dp(a, 8));
        tools.addView(tafsirBtn, tfLp);

        LinearLayout syncWrap = a.box(false);
        syncWrap.setBackground(card(a, SURFACE, BORDER, 1, 12));
        syncWrap.setPadding(dp(a, 10), dp(a, 4), dp(a, 8), dp(a, 4));
        syncWrap.setMinimumHeight(dp(a, 44));
        TextView syncLbl = label(a, "مزامنة", 13, INK_SECONDARY, true);
        syncLbl.setPaddingRelative(0, 0, dp(a, 6), 0);
        sync = new Switch(a);
        sync.setChecked(true);
        sync.setThumbTintList(ColorStateList.valueOf(CYAN));
        sync.setTrackTintList(new ColorStateList(
                new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}},
                new int[]{0x6622D3EE, 0xFF2B3950}));
        syncWrap.addView(syncLbl);
        syncWrap.addView(sync);
        tools.addView(syncWrap);

        LinearLayout.LayoutParams toolLp = new LinearLayout.LayoutParams(-1, -2);
        toolLp.setMargins(0, 0, 0, dp(a, 6));
        view.addView(tools, toolLp);

        // Status strip with optional progress spinner
        LinearLayout statusRow = a.box(false);
        statusRow.setGravity(Gravity.CENTER);
        statusRow.setPadding(dp(a, 8), dp(a, 2), dp(a, 8), dp(a, 4));
        loadingBar = spinner(a, 14, CYAN);
        loadingBar.setVisibility(View.GONE);
        LinearLayout.LayoutParams lbp = new LinearLayout.LayoutParams(dp(a, 14), dp(a, 14));
        lbp.setMarginEnd(dp(a, 6));
        statusRow.addView(loadingBar, lbp);
        status = label(a, "", 12, MUTED, false);
        status.setGravity(Gravity.CENTER);
        statusRow.addView(status);
        statusRow.setOnClickListener(v -> {
            if (!loaded) load();
            else if (lines.length == 0) loadChapter();
        });
        view.addView(statusRow, new LinearLayout.LayoutParams(-1, -2));

        // Elevated Mushaf Reader Container
        LinearLayout mushafCard = a.box(true);
        mushafCard.setBackground(gradientCard(a, 0xFF0E1627, 0xFF0B111F,
                GradientDrawable.Orientation.TOP_BOTTOM, BORDER, 20));
        mushafCard.setClipToOutline(true);

        verses = new ListView(a);
        sync.setOnCheckedChangeListener((b, checked) -> {
            spoken = 0;
            verses.invalidateViews();
        });
        verses.setDividerHeight(0);
        verses.setSelector(android.R.color.transparent);
        verses.setVerticalScrollBarEnabled(false);
        verses.setPadding(dp(a, 4), dp(a, 2), dp(a, 4), dp(a, 10));
        verses.setClipToPadding(false);

        // Ornamental Surah Header Card (scrolls with verses)
        bannerWrap = a.box(true);
        bannerWrap.setPadding(dp(a, 10), dp(a, 10), dp(a, 10), dp(a, 6));
        LinearLayout banner = a.box(true);
        banner.setGravity(Gravity.CENTER);
        banner.setBackground(gradientCard(a, GOLD_SOFT, 0xFF151F2E,
                GradientDrawable.Orientation.TL_BR, GOLD_BORDER, 16));
        banner.setPadding(dp(a, 16), dp(a, 12), dp(a, 16), dp(a, 12));

        bannerNum = label(a, "", 11, GOLD, true);
        bannerNum.setPadding(dp(a, 10), dp(a, 2), dp(a, 10), dp(a, 2));
        bannerNum.setBackground(card(a, 0x26F2D48C, GOLD_BORDER, 1, 99));
        banner.addView(bannerNum);

        bannerTitle = label(a, "القرآن الكريم", 24, GOLD, false);
        bannerTitle.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
        bannerTitle.setPadding(0, dp(a, 6), 0, dp(a, 2));
        bannerTitle.setGravity(Gravity.CENTER);
        banner.addView(bannerTitle);

        bannerMeta = label(a, "", 12, MUTED, false);
        bannerMeta.setGravity(Gravity.CENTER);
        banner.addView(bannerMeta);

        bismillah = label(a, BISMILLAH, 19, 0xFFEAD9AE, false);
        bismillah.setTypeface(Typeface.SERIF);
        bismillah.setGravity(Gravity.CENTER);
        bismillah.setPadding(0, dp(a, 10), 0, dp(a, 2));
        bismillah.setVisibility(View.GONE);
        banner.addView(bismillah);

        bannerWrap.addView(banner, new LinearLayout.LayoutParams(-1, -2));
        bannerWrap.setVisibility(View.GONE);
        verses.addHeaderView(bannerWrap, null, false);
        verses.setAdapter(adapter);

        mushafCard.addView(verses, new LinearLayout.LayoutParams(-1, -1));
        view.addView(mushafCard, new LinearLayout.LayoutParams(-1, 0, 1));
    }

    private LinearLayout makeSelector(String text, int textColor, int fill, int stroke, Runnable action) {
        LinearLayout row = a.box(false);
        row.setMinimumHeight(dp(a, 44));
        row.setPadding(dp(a, 12), dp(a, 8), dp(a, 8), dp(a, 8));
        row.setBackground(surfaceButton(a, fill, stroke, 12));
        row.setClickable(true);
        row.setFocusable(true);
        TextView tv = label(a, text, 14, textColor, true);
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        row.addView(tv, new LinearLayout.LayoutParams(0, -2, 1));
        ImageView chev = icon(a, R.drawable.ic_chevron_down, 18, MUTED);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(dp(a, 18), dp(a, 18));
        cp.setMarginStart(dp(a, 4));
        row.addView(chev, cp);
        if (action != null) row.setOnClickListener(v -> action.run());
        return row;
    }

    private void choose(String title, String[] badges, String[] primary, String[] secondary,
                        boolean goldBadge, IntConsumer selected) {
        LinearLayout body = a.box(true);
        body.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        body.setPadding(dp(a, 18), dp(a, 16), dp(a, 18), dp(a, 12));

        LinearLayout head = a.box(false);
        head.addView(label(a, title, 17, INK, true), new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout close = iconButton(a, R.drawable.ic_close, 36, 18,
                SURFACE_ELEVATED, BORDER, INK_SECONDARY, "إغلاق", () -> {});
        head.addView(close);
        body.addView(head);

        // Styled search box
        LinearLayout searchRow = a.box(false);
        searchRow.setBackground(card(a, SURFACE_INPUT, BORDER_STRONG, 1, 12));
        searchRow.setPadding(dp(a, 12), dp(a, 4), dp(a, 12), dp(a, 4));
        ImageView sIco = icon(a, R.drawable.ic_search, 18, MUTED);
        LinearLayout.LayoutParams sip = new LinearLayout.LayoutParams(dp(a, 18), dp(a, 18));
        sip.setMarginEnd(dp(a, 8));
        searchRow.addView(sIco, sip);
        EditText search = new EditText(a);
        search.setSingleLine(true);
        search.setBackground(null);
        search.setHint("بحث…");
        search.setTextColor(INK);
        search.setHintTextColor(MUTED);
        search.setTextSize(14);
        searchRow.addView(search, new LinearLayout.LayoutParams(0, dp(a, 40), 1));
        LinearLayout.LayoutParams srp = new LinearLayout.LayoutParams(-1, -2);
        srp.setMargins(0, dp(a, 12), 0, dp(a, 8));
        body.addView(searchRow, srp);

        ListView list = new ListView(a);
        list.setDividerHeight(0);
        list.setSelector(android.R.color.transparent);
        ArrayList<Integer> ids = new ArrayList<>();
        BaseAdapter pickerAdapter = new BaseAdapter() {
            public int getCount() { return ids.size(); }
            public Object getItem(int i) { return ids.get(i); }
            public long getItemId(int i) { return ids.get(i); }
            public View getView(int pos, View recycled, ViewGroup parent) {
                int idx = ids.get(pos);
                LinearLayout row = (LinearLayout) recycled;
                if (row == null) {
                    row = a.box(false);
                    row.setPadding(dp(a, 10), dp(a, 10), dp(a, 10), dp(a, 10));
                    row.setBackground(ripple(a, card(a, 0x00000000, 0, 0, 12), 0x2622D3EE, 12));
                    TextView b = label(a, "", 12, goldBadge ? GOLD : CYAN, true);
                    b.setGravity(Gravity.CENTER);
                    b.setBackground(card(a, goldBadge ? GOLD_SOFT : SURFACE_ELEVATED,
                            goldBadge ? GOLD_BORDER : BORDER, 1, 10));
                    LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(dp(a, 34), dp(a, 34));
                    bp.setMarginEnd(dp(a, 12));
                    row.addView(b, bp);
                    LinearLayout col = a.box(true);
                    TextView p = label(a, "", 15, INK, true);
                    TextView s = label(a, "", 12, MUTED, false);
                    col.addView(p);
                    col.addView(s);
                    row.addView(col, new LinearLayout.LayoutParams(0, -2, 1));
                }
                TextView badge = (TextView) row.getChildAt(0);
                LinearLayout col = (LinearLayout) row.getChildAt(1);
                TextView p = (TextView) col.getChildAt(0);
                TextView s = (TextView) col.getChildAt(1);
                if (badges != null) {
                    badge.setVisibility(View.VISIBLE);
                    badge.setText(badges[idx]);
                } else {
                    badge.setVisibility(View.GONE);
                }
                p.setText(primary[idx]);
                if (secondary != null) {
                    s.setVisibility(View.VISIBLE);
                    s.setText(secondary[idx]);
                } else {
                    s.setVisibility(View.GONE);
                }
                return row;
            }
        };
        list.setAdapter(pickerAdapter);

        Runnable filter = () -> {
            String key = search.getText().toString().trim().toLowerCase(Locale.ROOT);
            ids.clear();
            for (int i = 0; i < primary.length; i++) {
                String hay = (badges != null ? badges[i] + " " : "")
                        + primary[i] + " " + (secondary != null ? secondary[i] : "");
                if (hay.toLowerCase(Locale.ROOT).contains(key)) ids.add(i);
            }
            pickerAdapter.notifyDataSetChanged();
        };
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            public void onTextChanged(CharSequence s, int start, int before, int count) {}
            public void afterTextChanged(Editable s) { filter.run(); }
        });
        filter.run();

        body.addView(list, new LinearLayout.LayoutParams(-1,
                (int) (a.getResources().getDisplayMetrics().heightPixels * .52f)));
        AlertDialog dialog = new AlertDialog.Builder(a, R.style.AppDialogTheme).setView(body).create();
        close.setOnClickListener(v -> dialog.dismiss());
        list.setOnItemClickListener((parent, v, i, id) -> {
            dialog.dismiss();
            selected.accept(ids.get(i));
        });
        dialog.show();
        styleDialogWindow(dialog, a);
    }

    private void setStatus(String text, boolean spin) {
        loadingBar.setVisibility(spin ? View.VISIBLE : View.GONE);
        status.setText(text);
    }

    void load() {
        if (loading) return;
        loading = true;
        setStatus("جارٍ تحميل قائمة السور…", true);
        a.fetch(() -> {
            JSONArray data = Quran.get(Quran.TEXT + "quran/surahs").getJSONArray("surahs");
            if (data.length() != 114) throw new JSONException("Incomplete list");
            for (int i = 0; i < 114; i++) {
                JSONObject s = data.getJSONObject(i);
                int index = s.getInt("number") - 1;
                names[index] = s.getString("name_arabic");
                english[index] = s.getString("name_english");
                counts[index] = s.getInt("verses_count");
            }
            return true;
        }, done -> {
            loaded = true;
            loading = false;
            loadChapter();
        }, error -> {
            loading = false;
            setStatus(error + " اضغط للمحاولة.", false);
        });
        loadReaders();
    }

    private void loadReaders() {
        a.fetch(Quran::readers, data -> {
            readers.clear();
            readers.addAll(data);
        }, error -> a.note("تعذّر تحميل القرّاء. يمكنك الاستماع بصوت مشاري العفاسي."));
    }

    void select(int n, boolean autoplay) {
        if (n < 1 || n > 114) return;
        number = n;
        if (loaded) loadChapter();
        if (autoplay) play(0);
    }

    private void loadChapter() {
        int n = number, id = ++chapterToken;
        surahLabel.setText(n + " · " + names[n - 1]);
        bannerNum.setText("سورة رقم " + n);
        bannerTitle.setText(names[n - 1]);
        bannerMeta.setText(english[n - 1] + "  ·  " + counts[n - 1] + " آية");
        bismillah.setVisibility(n == 1 || n == 9 ? View.GONE : View.VISIBLE);
        bannerWrap.setVisibility(View.VISIBLE);

        lines = new String[0];
        adapter.notifyDataSetChanged();
        setStatus("جارٍ تحميل الآيات…", true);
        a.fetch(() -> Quran.verses(n, counts[n - 1]), data -> {
            if (id != chapterToken) return;
            lines = data;
            adapter.notifyDataSetChanged();
            verses.setSelection(Math.max(0, current));
            setStatus("اضغط على الآية للاستماع · أو رقمها للتفسير", false);
        }, error -> {
            if (id == chapterToken) setStatus(error + " اضغط للمحاولة.", false);
        });
    }

    void stop() {
        timingToken++;
        wordCounts.clear();
        active = false;
        ayahs = words = null;
        current = spoken = 0;
        verses.invalidateViews();
    }

    void play(int target) {
        stop();
        active = true;
        int id = timingToken, n = number;
        String path = Quran.path(reader.code, n);
        String surahTitle = loaded ? names[n - 1] : "سورة " + n;
        a.playSurah(surahTitle, reader.name, () -> Quran.recording(path, n), 0);
        a.fetch(() -> Quran.get(path + "/ayah-timings").getJSONArray("ayahs"), data -> {
            if (id != timingToken) return;
            ayahs = data;
            if (target > 0) seek(target);
        }, error -> { if (id == timingToken) a.note("توقيت الآيات غير متاح لهذه التلاوة."); });
        a.fetch(() -> Quran.get(path + "/word-timings").getJSONArray("words"), data -> {
            if (id != timingToken) return;
            for (int i = 0; i < data.length(); i++) {
                JSONArray row = data.optJSONArray(i);
                if (row != null) wordCounts.merge(row.optInt(0), row.optInt(1), Math::max);
            }
            words = data;
        }, error -> {});
    }

    private void seek(int ayah) {
        if (!active || !a.hasSource()) { play(ayah); return; }
        if (ayahs == null) { a.note("توقيت الآيات غير متاح بعد."); return; }
        for (int i = 0; i < ayahs.length(); i++) {
            JSONArray t = ayahs.optJSONArray(i);
            if (t != null && t.optInt(0) == ayah) { a.goTo(t.optInt(1)); return; }
        }
    }

    private static JSONArray find(JSONArray times, int pos, int column) {
        if (times == null) return null;
        int lo = 0, hi = times.length() - 1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            JSONArray row = times.optJSONArray(mid);
            if (row == null) return null;
            if (pos < row.optInt(column)) hi = mid - 1;
            else if (pos >= row.optInt(column + 1)) lo = mid + 1;
            else return row;
        }
        return null;
    }

    void highlight(int ms) {
        JSONArray row = find(ayahs, ms, 1);
        int ayah = row == null ? 0 : row.optInt(0);
        JSONArray hit = sync.isChecked() ? find(words, ms, 2) : null;
        int word = hit != null && hit.optInt(0) == ayah ? hit.optInt(1) : 0;
        if (current == ayah && spoken == word) return;
        boolean changed = current != ayah;
        int previous = current;
        current = ayah;
        spoken = word;
        if (previous > 0) refresh(previous - 1);
        if (current > 0 && current <= lines.length) {
            refresh(current - 1);
            if (changed && sync.isChecked()) {
                int pos = current - 1 + verses.getHeaderViewsCount();
                verses.smoothScrollToPositionFromTop(pos, dp(a, 12), 260);
            }
        }
    }

    private void refresh(int index) {
        int listPos = index + verses.getHeaderViewsCount();
        View row = verses.getChildAt(listPos - verses.getFirstVisiblePosition());
        if (row != null && row.getTag() instanceof Holder && index < lines.length) {
            bind((Holder) row.getTag(), index);
        }
    }

    private static class Holder {
        final LinearLayout root;
        final View accent;
        final TextView text, badge;
        Holder(LinearLayout root, View accent, TextView text, TextView badge) {
            this.root = root; this.accent = accent; this.text = text; this.badge = badge;
        }
    }

    private void bind(Holder h, int index) {
        boolean on = sync.isChecked() && current == index + 1;
        h.root.setBackground(on
                ? ripple(a, card(a, 0xFF142B3E, CYAN_BORDER, 1, 14), 0x2622D3EE, 14)
                : ripple(a, card(a, 0x00000000, 0, 0, 14), 0x18FFFFFF, 14));
        h.accent.setBackground(card(a, on ? CYAN : 0x00000000, 0, 0, 99));
        h.text.setTextColor(on ? 0xFFFFF4D2 : INK);

        SpannableString line = new SpannableString(lines[index]);
        if (on && spoken > 0) {
            Matcher matcher = WORD.matcher(line);
            int count = 0, start = -1, end = -1;
            while (matcher.find()) {
                if (++count == spoken) { start = matcher.start(); end = matcher.end(); }
            }
            if (start >= 0 && count == wordCounts.getOrDefault(index + 1, 0)) {
                line.setSpan(new BackgroundColorSpan(GOLD), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                line.setSpan(new ForegroundColorSpan(BG_DEEP), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        }
        h.text.setText(line);
        h.text.setOnClickListener(v -> seek(index + 1));

        h.badge.setText(String.valueOf(index + 1));
        h.badge.setTextColor(on ? BG_DEEP : GOLD);
        h.badge.setBackground(rippleCircle(a,
                circle(a, on ? GOLD : GOLD_SOFT, on ? GOLD : GOLD_BORDER, 1), 0x33F2D48C));
        h.badge.setContentDescription("تفسير الآية " + (index + 1));
        h.badge.setOnClickListener(v -> openTafsir(index + 1));
    }

    private final BaseAdapter adapter = new BaseAdapter() {
        public int getCount() { return lines.length; }
        public Object getItem(int i) { return lines[i]; }
        public long getItemId(int i) { return i; }
        public View getView(int i, View recycled, ViewGroup parent) {
            View wrapper = recycled;
            Holder h;
            if (wrapper == null) {
                LinearLayout outer = a.box(true);
                outer.setPadding(dp(a, 6), dp(a, 2), dp(a, 6), dp(a, 2));

                LinearLayout row = a.box(false);
                row.setPadding(dp(a, 10), dp(a, 12), dp(a, 10), dp(a, 12));

                View accent = new View(a);
                LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(dp(a, 3), dp(a, 28));
                ap.setMarginEnd(dp(a, 8));
                row.addView(accent, ap);

                TextView text = new TextView(a);
                text.setTextSize(23);
                text.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
                text.setLineSpacing(dp(a, 8), 1.18f);
                text.setTypeface(Typeface.SERIF);
                text.setPadding(dp(a, 4), dp(a, 2), dp(a, 10), dp(a, 2));
                row.addView(text, new LinearLayout.LayoutParams(0, -2, 1));

                TextView badge = label(a, "", 12, GOLD, true);
                badge.setGravity(Gravity.CENTER);
                badge.setClickable(true);
                badge.setFocusable(true);
                row.addView(badge, new LinearLayout.LayoutParams(dp(a, 36), dp(a, 36)));

                outer.addView(row, new LinearLayout.LayoutParams(-1, -2));
                View div = divider(a, 0xFF172336);
                LinearLayout.LayoutParams dvp = new LinearLayout.LayoutParams(-1, Math.max(1, dp(a, 1)));
                dvp.setMargins(dp(a, 18), 0, dp(a, 18), 0);
                outer.addView(div, dvp);

                h = new Holder(row, accent, text, badge);
                outer.setTag(h);
                wrapper = outer;
            } else {
                h = (Holder) wrapper.getTag();
            }
            bind(h, i);
            return wrapper;
        }
    };

    private void openTafsir(int ayah) {
        if (lines.length == 0) { a.note("انتظر تحميل الآيات."); return; }
        new TafsirDialog(a, names[number - 1], number, lines, ayah).show();
    }
}
