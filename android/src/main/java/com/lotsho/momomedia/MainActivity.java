package com.lotsho.momomedia;

import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.media.*;
import android.net.Uri;
import android.os.*;
import android.provider.OpenableColumns;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;

public class MainActivity extends Activity {
    static final int BG = 0xff0b1020, PANEL = 0xff17243b, MINT = 0xff53e0d3,
            INK = 0xfff4f7ff, MUTED = 0xffaebfd6, GOLD = 0xffffda96;
    final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService workers = Executors.newFixedThreadPool(5);
    private MediaPlayer player;
    private AudioManager audio;
    private AudioFocusRequest focus;
    private boolean ready, pending, foreground, dragging, showingQuran = true;
    private int token, jumpMs, videoWidth, videoHeight;
    private TextView title, clock;
    private Button toggle, quranTab, filesTab;
    private SurfaceView video;
    private FrameLayout screen;
    private SeekBar seek;
    private QuranPane reader;
    private LinearLayout library, files;
    private final ArrayList<String> tracks = new ArrayList<>();
    private String currentFile;
    private SharedPreferences prefs;
    private boolean favoritesOnly;

    int dp(int n) { return Math.round(getResources().getDisplayMetrics().density * n); }

    LinearLayout box(boolean vertical) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(vertical ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        if (!vertical) l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    GradientDrawable rounded(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        return d;
    }

    TextView text(String label, int size, int color) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextColor(color);
        t.setTextSize(size);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(dp(8), dp(5), dp(8), dp(5));
        return t;
    }

    Button button(String label, Runnable action) {
        Button b = new Button(this);
        b.setAllCaps(false);
        b.setText(label);
        b.setTextSize(15);
        b.setMinWidth(0); b.setMinimumWidth(dp(44));
        b.setMinHeight(dp(44)); b.setMinimumHeight(dp(44));
        b.setTextColor(INK);
        b.setPadding(dp(8), dp(4), dp(8), dp(4));
        b.setBackground(rounded(PANEL, 12));
        b.setOnClickListener(v -> action.run());
        return b;
    }

    void accent(Button b, boolean selected) {
        b.setBackground(rounded(selected ? MINT : PANEL, 12));
        b.setTextColor(selected ? BG : INK);
    }

    void add(LinearLayout row, View v, float weight) {
        boolean column = row.getOrientation() == LinearLayout.VERTICAL;
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(column ? -1 : weight > 0 ? 0 : -2,
                column && weight > 0 ? 0 : -2, weight);
        p.setMargins(dp(3), dp(3), dp(3), dp(3));
        row.addView(v, p);
    }

    <T> void fetch(Callable<T> task, Consumer<T> success, Consumer<String> failure) {
        workers.execute(() -> {
            try {
                T data = task.call();
                ui.post(() -> { if (!isDestroyed() && !isFinishing()) success.accept(data); });
            } catch (Exception e) {
                String msg = e instanceof Quran.UserMessage ? e.getMessage() : "تعذّر التحميل. تحقق من الاتصال وأعد المحاولة.";
                ui.post(() -> { if (!isDestroyed() && !isFinishing()) failure.accept(msg); });
            }
        });
    }

    void note(String msg) { Toast.makeText(this, msg, Toast.LENGTH_LONG).show(); }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("library", MODE_PRIVATE);
        audio = getSystemService(AudioManager.class);
        focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setOnAudioFocusChangeListener(change -> { if (change < 0) pause(); }).build();
        LinearLayout root = box(true);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        if (Build.VERSION.SDK_INT >= 30) getWindow().setDecorFitsSystemWindows(false);
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            v.setPadding(dp(10) + insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                    dp(10) + insets.getSystemWindowInsetRight(), dp(6) + insets.getSystemWindowInsetBottom());
            return insets;
        });
        LinearLayout header = box(false);
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.launcher);
        header.addView(logo, dp(36), dp(36));
        TextView brand = text("MoMoMedia", 20, INK);
        brand.setTypeface(Typeface.DEFAULT_BOLD);
        add(header, brand, 1);
        add(root, header, 0);
        LinearLayout tabs = box(false);
        quranTab = button("القرآن الكريم", () -> showTab(true));
        filesTab = button("Media", () -> showTab(false));
        add(tabs, quranTab, 1); add(tabs, filesTab, 1);
        add(root, tabs, 0);

        reader = new QuranPane(this);
        add(root, reader.view, 1);
        createLibrary();
        add(root, library, 1);
        LinearLayout deck = box(true);
        deck.setBackground(rounded(0xff111c31, 18));
        deck.setPadding(dp(5), dp(3), dp(5), dp(5));
        LinearLayout details = box(false);
        title = text("اختر سورة للاستماع", 15, INK);
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        clock = text("0:00 / 0:00", 12, MUTED);
        add(details, title, 1); add(details, clock, 0);
        add(deck, details, 0);
        seek = new SeekBar(this);
        seek.setEnabled(false);
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar b, int n, boolean user) {
                if (user) clock.setText(time(n) + " / " + time(b.getMax()));
            }
            public void onStartTrackingTouch(SeekBar b) { dragging = true; }
            public void onStopTrackingTouch(SeekBar b) {
                dragging = false;
                if (ready) player.seekTo(b.getProgress(), MediaPlayer.SEEK_CLOSEST);
            }
        });
        add(deck, seek, 0);
        LinearLayout controls = box(false);
        toggle = button("▶", this::toggle);
        toggle.setContentDescription("Play or pause");
        accent(toggle, true);
        add(controls, button("◀◀", () -> step(-1)), 1);
        add(controls, button("−10", () -> skip(-10000)), 1);
        add(controls, toggle, 1.4f);
        add(controls, button("+10", () -> skip(10000)), 1);
        add(controls, button("▶▶", () -> step(1)), 1);
        add(deck, controls, 0);
        add(root, deck, 0);
        root.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            boolean shortScreen = b - t - v.getPaddingTop() - v.getPaddingBottom() < dp(470);
            header.setVisibility(shortScreen ? View.GONE : View.VISIBLE);
            details.setVisibility(shortScreen ? View.GONE : View.VISIBLE);
        });
        setContentView(root);
        showTab(true);
        reader.load();
    }

    private void showTab(boolean quran) {
        showingQuran = quran;
        reader.view.setVisibility(quran ? View.VISIBLE : View.GONE);
        library.setVisibility(quran ? View.GONE : View.VISIBLE);
        accent(quranTab, quran);
        accent(filesTab, !quran);
    }

    private void createLibrary() {
        library = box(true);
        LinearLayout actions = box(false);
        add(actions, button("+ Files", this::pick), 1);
        add(actions, button("+ URL", this::urlDialog), 1);
        Button stars = button("★ Saved", () -> {});
        stars.setOnClickListener(v -> {
            favoritesOnly = !favoritesOnly; accent(stars, favoritesOnly); drawFiles();
        });
        add(actions, stars, 1);
        add(library, actions, 0);
        screen = new FrameLayout(this);
        screen.setBackgroundColor(Color.BLACK);
        screen.setVisibility(View.GONE);
        video = new SurfaceView(this);
        screen.addView(video, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
        screen.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob) -> fitVideo());
        video.getHolder().addCallback(new SurfaceHolder.Callback() {
            public void surfaceCreated(SurfaceHolder h) { if (player != null) player.setDisplay(h); }
            public void surfaceDestroyed(SurfaceHolder h) { if (player != null) player.setDisplay(null); }
            public void surfaceChanged(SurfaceHolder h, int format, int w, int height) {}
        });
        add(library, screen, 2);
        ScrollView scroll = new ScrollView(this);
        files = box(true);
        scroll.addView(files);
        add(library, scroll, 1);
        tracks.addAll(prefs.getStringSet("tracks", Collections.emptySet()));
        drawFiles();
    }

    private void fitVideo() {
        if (videoWidth <= 0 || videoHeight <= 0 || screen.getWidth() == 0 || screen.getHeight() == 0) return;
        float scale = Math.min((float) screen.getWidth() / videoWidth, (float) screen.getHeight() / videoHeight);
        int w = Math.round(scale * videoWidth), h = Math.round(scale * videoHeight);
        if (video.getLayoutParams().width != w || video.getLayoutParams().height != h)
            video.setLayoutParams(new FrameLayout.LayoutParams(w, h, Gravity.CENTER));
    }

    private void drawFiles() {
        files.removeAllViews();
        for (String url : tracks) {
            boolean star = prefs.getBoolean("star:" + url, false);
            if (favoritesOnly && !star) continue;
            LinearLayout row = box(false);
            Button track = button(name(url), () -> playFile(url));
            track.setSingleLine(true);
            track.setEllipsize(android.text.TextUtils.TruncateAt.END);
            track.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            if (url.equals(currentFile)) track.setTextColor(MINT);
            add(row, track, 1);
            Button favorite = button(star ? "★" : "☆", () -> {
                prefs.edit().putBoolean("star:" + url, !star).apply(); drawFiles();
            });
            favorite.setTextColor(GOLD);
            add(row, favorite, 0);
            add(row, button("×", () -> {
                tracks.remove(url);
                prefs.edit().remove("name:" + url).remove("star:" + url)
                        .putStringSet("tracks", new HashSet<>(tracks)).apply();
                if (url.startsWith("content:")) {
                    try { getContentResolver().releasePersistableUriPermission(Uri.parse(url), 1); }
                    catch (SecurityException ignored) {}
                }
                drawFiles();
            }), 0);
            add(files, row, 0);
        }
        if (files.getChildCount() == 0) {
            TextView hint = text(favoritesOnly ? "Star a track to see it here." :
                    "Your media library\n\nChoose audio or video with Files, or add a direct HTTPS stream.", 17, MUTED);
            hint.setGravity(Gravity.CENTER);
            hint.setPadding(dp(18), dp(48), dp(18), dp(18));
            add(files, hint, 0);
        }
    }

    private String name(String url) { return prefs.getString("name:" + url, "Media"); }

    private void pick() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType("*/*").putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"audio/*","video/*"})
                .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        startActivityForResult(i, 5);
    }

    @Override protected void onActivityResult(int req, int result, Intent data) {
        super.onActivityResult(req, result, data);
        if (req != 5 || result != RESULT_OK || data == null) return;
        ClipData clip = data.getClipData();
        for (int i = 0; i < (clip == null ? 1 : clip.getItemCount()); i++) {
            Uri uri = clip == null ? data.getData() : clip.getItemAt(i).getUri();
            if (uri == null || !"content".equals(uri.getScheme())) continue;
            try {
                getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                try (Cursor cursor = getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
                    save(uri.toString(), cursor != null && cursor.moveToFirst() ? cursor.getString(0) : uri.getLastPathSegment());
                }
            } catch (RuntimeException e) { note("Unable to open this file."); }
        }
        drawFiles();
    }

    private void save(String uri, String label) {
        if (!tracks.contains(uri)) tracks.add(uri);
        prefs.edit().putString("name:" + uri, label).putStringSet("tracks", new HashSet<>(tracks)).apply();
    }

    private void urlDialog() {
        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        input.setHint("https://…");
        new AlertDialog.Builder(this).setTitle("Direct media URL").setView(input)
                .setNegativeButton("Cancel", null).setPositiveButton("Play", (d, i) -> {
                    String url = input.getText().toString().trim();
                    Uri uri = Uri.parse(url);
                    if (!"https".equals(uri.getScheme()) || uri.getHost() == null || uri.getUserInfo() != null) {
                        note("Enter a valid HTTPS media link."); return;
                    }
                    save(url, uri.getLastPathSegment() == null ? uri.getHost() : uri.getLastPathSegment());
                    playFile(url);
                }).show();
    }

    private void playFile(String url) {
        reader.stop();
        currentFile = url;
        drawFiles();
        start(name(url), () -> url, 0);
    }

    void playSurah(String name, Callable<String> source, int ms) {
        currentFile = null;
        drawFiles();
        start(name, source, ms);
    }

    private void start(String label, Callable<String> source, int ms) {
        release();
        int id = token;
        title.setText(label);
        pending = true;
        jumpMs = ms;
        toggle.setText("…");
        fetch(source, url -> {
            if (id != token) return;
            MediaPlayer p = new MediaPlayer();
            player = p;
            p.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build());
            p.setOnErrorListener((mp, what, extra) -> { if (id == token) fail(); return true; });
            p.setOnVideoSizeChangedListener((mp, w, h) -> {
                if (id != token || w <= 0 || h <= 0) return;
                videoWidth = w; videoHeight = h;
                screen.setVisibility(View.VISIBLE);
                fitVideo();
            });
            p.setOnPreparedListener(mp -> {
                if (id != token) return;
                ready = true;
                seek.setMax(Math.max(0, mp.getDuration()));
                seek.setEnabled(mp.getDuration() > 0);
                if (jumpMs > 0) mp.seekTo(jumpMs, MediaPlayer.SEEK_CLOSEST);
                if (pending && foreground) resume(); else toggle.setText("▶");
            });
            p.setOnCompletionListener(mp -> {
                if (id != token) return;
                if (currentFile == null && reader.number < 114) step(1);
                else if (currentFile != null && tracks.indexOf(currentFile) + 1 < tracks.size()) step(1);
                else { pause(); mp.seekTo(0); }
            });
            try {
                if (video.getHolder().getSurface().isValid()) p.setDisplay(video.getHolder());
                p.setDataSource(this, Uri.parse(url));
                p.prepareAsync();
            } catch (Exception e) { fail(); }
        }, error -> { if (id == token) fail(); });
    }

    private void fail() {
        release();
        note(currentFile == null ? "تعذّر تشغيل التلاوة. أعد المحاولة أو اختر قارئًا آخر." : "Unable to play this source.");
    }

    boolean hasSource() { return player != null || pending; }

    void goTo(int ms) {
        jumpMs = ms;
        if (ready) { player.seekTo(ms, MediaPlayer.SEEK_CLOSEST); resume(); }
        else pending = true;
    }

    private void toggle() {
        if (ready) { if (player.isPlaying()) pause(); else resume(); }
        else if (pending) { pending = false; toggle.setText("▶"); }
        else if (player != null) { pending = true; toggle.setText("…"); }
        else if (showingQuran) reader.play(0);
        else if (currentFile != null) playFile(currentFile);
        else if (!tracks.isEmpty()) playFile(tracks.get(0));
        else pick();
    }

    private void step(int direction) {
        if (currentFile == null && (reader.active || showingQuran)) reader.select(reader.number + direction, true);
        else if (!tracks.isEmpty()) {
            int i = tracks.indexOf(currentFile);
            playFile(tracks.get(Math.floorMod(i + direction, tracks.size())));
        }
    }

    private void skip(int delta) {
        if (ready && player.getDuration() > 0)
            player.seekTo(Math.max(0, Math.min(player.getDuration(), player.getCurrentPosition() + delta)), MediaPlayer.SEEK_CLOSEST);
    }

    private void resume() {
        if (!ready || !foreground) return;
        if (audio.requestAudioFocus(focus) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            pending = false;
            toggle.setText("▶");
            note("Audio is in use. Try again.");
            return;
        }
        player.start();
        pending = false;
        toggle.setText("Ⅱ");
        ui.removeCallbacks(tick);
        ui.post(tick);
    }

    private void pause() {
        pending = false;
        if (ready && player.isPlaying()) player.pause();
        toggle.setText("▶");
        audio.abandonAudioFocusRequest(focus);
        ui.removeCallbacks(tick);
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!ready) return;
            int pos = player.getCurrentPosition();
            if (!dragging) {
                seek.setProgress(pos);
                clock.setText(time(pos) + " / " + time(player.getDuration()));
            }
            if (reader.active) reader.highlight(pos);
            ui.postDelayed(this, 90);
        }
    };

    private String time(int ms) {
        int seconds = Math.max(0, ms / 1000);
        return String.format(Locale.US, "%d:%02d", seconds / 60, seconds % 60);
    }

    private void release() {
        token++;
        ready = pending = false;
        ui.removeCallbacks(tick);
        audio.abandonAudioFocusRequest(focus);
        if (player != null) { player.release(); player = null; }
        seek.setProgress(0);
        seek.setEnabled(false);
        clock.setText("0:00 / 0:00");
        toggle.setText("▶");
        screen.setVisibility(View.GONE);
    }

    @Override protected void onStart() { super.onStart(); foreground = true; }
    @Override protected void onStop() { foreground = false; pause(); super.onStop(); }
    @Override protected void onDestroy() {
        release();
        workers.shutdownNow();
        ui.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
