package com.lotsho.momomedia;

import android.app.*;
import android.graphics.Typeface;
import android.text.*;
import android.text.style.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.regex.*;
import java.util.function.IntConsumer;
import org.json.*;
import static com.lotsho.momomedia.MainActivity.*;

final class QuranPane {
    private final MainActivity a;
    final LinearLayout view;
    private final Button surah, reciter, tafsir;
    private final TextView status;
    private final CheckBox sync;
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
        LinearLayout selectors = a.box(false);
        surah = a.button("اختيار السورة ▾", () -> {
            if (!loaded) { load(); return; }
            String[] options = new String[114];
            for (int i = 0; i < options.length; i++)
                options[i] = (i + 1) + "   " + names[i] + "   ·   " + english[i];
            choose("اختر سورة للاستماع", options, i -> select(i + 1, true));
        });
        surah.setTextColor(GOLD);
        reciter = a.button(reader + " ▾", () -> {});
        reciter.setOnClickListener(v -> {
            if (readers.isEmpty()) { loadReaders(); return; }
            List<Quran.Reader> snapshot = new ArrayList<>(readers);
            String[] options = new String[snapshot.size()];
            for (int i = 0; i < snapshot.size(); i++) options[i] = snapshot.get(i).name;
            choose("اختر القارئ", options, i -> {
                reader = snapshot.get(i);
                reciter.setText(reader.name + " ▾");
                play(0);
            });
        });
        reciter.setSingleLine(true);
        reciter.setEllipsize(TextUtils.TruncateAt.END);
        a.add(selectors, surah, 1); a.add(selectors, reciter, 1.25f);
        a.add(view, selectors, 0);
        LinearLayout tools = a.box(false);
        tafsir = a.button("تفسير الآية · Gemini", () -> openTafsir(Math.max(1, current)));
        tafsir.setBackground(a.rounded(0xff393770, 12));
        sync = new CheckBox(a);
        sync.setText("مزامنة");
        sync.setTextColor(MUTED);
        sync.setChecked(true);
        verses = new ListView(a);
        sync.setOnCheckedChangeListener((b, checked) -> {
            spoken = 0;
            verses.invalidateViews();
        });
        a.add(tools, tafsir, 1); a.add(tools, sync, 0);
        a.add(view, tools, 0);
        status = a.text("", 13, MUTED);
        status.setGravity(Gravity.CENTER);
        a.add(view, status, 0);
        verses.setBackground(a.rounded(0xff111c30, 16));
        verses.setDividerHeight(0);
        verses.setAdapter(adapter);
        a.add(view, verses, 1);
        status.setOnClickListener(v -> { if (!loaded) load(); else if (lines.length == 0) loadChapter(); });
    }

    private void choose(String title, String[] options, IntConsumer selected) {
        LinearLayout body = a.box(true);
        EditText search = new EditText(a);
        search.setSingleLine(true);
        search.setHint("بحث…");
        a.add(body, search, 0);
        ListView list = new ListView(a);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(a, android.R.layout.simple_list_item_1);
        list.setAdapter(adapter);
        ArrayList<Integer> ids = new ArrayList<>();
        Runnable filter = () -> {
            String key = search.getText().toString().trim().toLowerCase(Locale.ROOT);
            adapter.clear(); ids.clear();
            for (int i = 0; i < options.length; i++) {
                if (options[i].toLowerCase(Locale.ROOT).contains(key)) { adapter.add(options[i]); ids.add(i); }
            }
        };
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            public void onTextChanged(CharSequence s, int start, int before, int count) {}
            public void afterTextChanged(Editable s) { filter.run(); }
        });
        filter.run();
        body.addView(list, -1, (int) (a.getResources().getDisplayMetrics().heightPixels * .56f));
        AlertDialog dialog = new AlertDialog.Builder(a).setTitle(title).setView(body)
                .setNegativeButton("إغلاق", null).create();
        list.setOnItemClickListener((parent, v, i, id) -> { dialog.dismiss(); selected.accept(ids.get(i)); });
        dialog.show();
    }

    void load() {
        if (loading) return;
        loading = true;
        status.setText("جارٍ تحميل السور…");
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
        }, error -> { loading = false; status.setText(error + " اضغط للمحاولة."); });
        loadReaders();
    }

    private void loadReaders() {
        a.fetch(Quran::readers, data -> {
            readers.clear(); readers.addAll(data);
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
        surah.setText(n + " · " + names[n - 1] + " ▾");
        lines = new String[0];
        adapter.notifyDataSetChanged();
        status.setText("جارٍ تحميل الآيات…");
        a.fetch(() -> Quran.verses(n, counts[n - 1]), data -> {
            if (id != chapterToken) return;
            lines = data;
            adapter.notifyDataSetChanged();
            verses.setSelection(Math.max(0, current - 1));
            status.setText("اضغط على الآية للاستماع أو رقمها للتفسير");
        }, error -> { if (id == chapterToken) status.setText(error + " اضغط للمحاولة."); });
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
        String title = (loaded ? names[n - 1] : "سورة " + n) + " · " + reader.name;
        a.playSurah(title, () -> Quran.recording(path, n), 0);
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
            if (changed && sync.isChecked()) verses.smoothScrollToPositionFromTop(current - 1, 0, 240);
        }
    }

    private void refresh(int index) {
        View row = verses.getChildAt(index - verses.getFirstVisiblePosition());
        if (row != null && index < lines.length) bind((LinearLayout) row, index);
    }

    private static final Pattern WORD = Pattern.compile("\\S*[\\u0621-\\u063a\\u0641-\\u064a\\u0671]\\S*");
    private void bind(LinearLayout row, int index) {
        boolean on = sync.isChecked() && current == index + 1;
        row.setBackgroundColor(on ? 0xff19384a : 0x00000000);
        TextView label = (TextView) row.getChildAt(0);
        label.setTextColor(on ? GOLD : INK);
        SpannableString line = new SpannableString(lines[index]);
        if (on && spoken > 0) {
            Matcher matcher = WORD.matcher(line);
            int count = 0, start = -1, end = -1;
            while (matcher.find()) {
                if (++count == spoken) { start = matcher.start(); end = matcher.end(); }
            }
            if (start >= 0 && count == wordCounts.getOrDefault(index + 1, 0)) {
                line.setSpan(new BackgroundColorSpan(GOLD), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                line.setSpan(new ForegroundColorSpan(BG), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        }
        label.setText(line);
        label.setOnClickListener(v -> seek(index + 1));
        Button badge = (Button) row.getChildAt(1);
        badge.setText(String.valueOf(index + 1));
        badge.setContentDescription("تفسير الآية " + (index + 1));
        badge.setOnClickListener(v -> openTafsir(index + 1));
    }

    private final BaseAdapter adapter = new BaseAdapter() {
        public int getCount() { return lines.length; }
        public Object getItem(int i) { return lines[i]; }
        public long getItemId(int i) { return i; }
        public View getView(int i, View recycled, ViewGroup parent) {
            LinearLayout row = (LinearLayout) recycled;
            if (row == null) {
                row = a.box(false);
                row.setPadding(a.dp(4), a.dp(6), a.dp(4), a.dp(6));
                TextView text = a.text("", 23, INK);
                text.setGravity(Gravity.RIGHT);
                text.setLineSpacing(a.dp(6), 1.15f);
                text.setTypeface(Typeface.SERIF);
                a.add(row, text, 1);
                Button badge = a.button("", () -> {});
                badge.setTextColor(GOLD);
                a.add(row, badge, 0);
            }
            bind(row, i);
            return row;
        }
    };

    private void openTafsir(int ayah) {
        if (lines.length == 0) { a.note("انتظر تحميل الآيات."); return; }
        new TafsirDialog(a, names[number - 1], number, lines, ayah).show();
    }
}
