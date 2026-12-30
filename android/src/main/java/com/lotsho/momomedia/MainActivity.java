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
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;
import static com.lotsho.momomedia.Ui.*;

public class MainActivity extends Activity {
    static final int BG = BG_DEEP, PANEL = SURFACE_ELEVATED, MINT = CYAN,
            INK = Ui.INK, MUTED = Ui.MUTED, GOLD = Ui.GOLD;

    final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService workers = Executors.newFixedThreadPool(5);
    private MediaPlayer player;
    private AudioManager audio;
    private AudioFocusRequest focus;
    private boolean ready, pending, foreground, dragging, showingQuran = true;
    private int token, jumpMs, videoWidth, videoHeight;
    private TextView title, subtitle, clockNow, clockTotal;
    private ImageView playIcon;
    private ProgressBar playBusy;
    private LinearLayout toggle, quranTab, filesTab, keyBtn;
    private View keyDot;
    private SurfaceView video;
    private FrameLayout screen;
    private SeekBar seek;
    private QuranPane reader;
    private LinearLayout library, files;
    private final ArrayList<String> tracks = new ArrayList<>();
    private String currentFile, currentSubtitle = "جاهز للتشغيل";
    private SharedPreferences prefs;
    private boolean favoritesOnly;

    int dp(int n) { return Ui.dp(this, n); }

    LinearLayout box(boolean vertical) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(vertical ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        if (!vertical) l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    GradientDrawable rounded(int color, int radius) {
        return card(this, color, 0, 0, radius);
    }

    TextView text(String label, int size, int color) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextColor(color);
        t.setTextSize(size);
        t.setGravity(Gravity.CENTER_VERTICAL);
        return t;
    }

    void add(LinearLayout row, View v, float weight) {
        boolean column = row.getOrientation() == LinearLayout.VERTICAL;
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                column ? -1 : weight > 0 ? 0 : -2,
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
                String msg = e instanceof Quran.UserMessage
                        ? e.getMessage()
                        : "تعذّر التحميل. تحقق من الاتصال وأعد المحاولة.";
                ui.post(() -> { if (!isDestroyed() && !isFinishing()) failure.accept(msg); });
            }
        });
    }

    void note(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
    }

    void openGeminiSettings(Runnable onChanged) {
        new GeminiDialog(this, () -> {
            refreshKeyBadge();
            if (onChanged != null) onChanged.run();
        }).show();
    }

    private void refreshKeyBadge() {
        if (keyDot == null) return;
        boolean ok = Quran.hasKey(this);
        keyDot.setBackground(circle(this, ok ? SUCCESS : DANGER, DOCK, 2));
        if (keyBtn != null) {
            keyBtn.setContentDescription(ok ? "Gemini key configured" : "Configure Gemini key");
        }
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("library", MODE_PRIVATE);
        audio = getSystemService(AudioManager.class);
        focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setOnAudioFocusChangeListener(change -> { if (change < 0) pause(); }).build();

        LinearLayout root = box(true);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{BG_TOP, BG_DEEP, BG_DEEP}));
        if (Build.VERSION.SDK_INT >= 30) getWindow().setDecorFitsSystemWindows(false);
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            v.setPadding(dp(12) + insets.getSystemWindowInsetLeft(),
                    dp(6) + insets.getSystemWindowInsetTop(),
                    dp(12) + insets.getSystemWindowInsetRight(),
                    dp(10) + insets.getSystemWindowInsetBottom());
            return insets;
        });

        // Header
        LinearLayout header = box(false);
        header.setPadding(dp(4), dp(4), dp(4), dp(8));

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.launcher);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(40), dp(40));
        lp.setMarginEnd(dp(10));
        header.addView(logo, lp);

        LinearLayout brandStack = box(true);
        TextView brand = text("MoMoMedia", 19, INK);
        brand.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        brand.setLetterSpacing(-0.02f);
        TextView tagline = text("QURAN  &  MEDIA", 10, CYAN);
        tagline.setLetterSpacing(0.14f);
        tagline.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        brandStack.addView(brand);
        brandStack.addView(tagline);
        header.addView(brandStack, new LinearLayout.LayoutParams(0, -2, 1));

        // Gemini Key Settings button with live status dot
        FrameLayout keyWrap = new FrameLayout(this);
        keyBtn = iconButton(this, R.drawable.ic_sparkle, 40, 20,
                AI_BG, AI_BORDER, VIOLET, "Gemini AI settings", () -> openGeminiSettings(null));
        keyWrap.addView(keyBtn, new FrameLayout.LayoutParams(dp(40), dp(40)));
        keyDot = new View(this);
        FrameLayout.LayoutParams dotLp = new FrameLayout.LayoutParams(dp(10), dp(10), Gravity.TOP | Gravity.END);
        dotLp.setMargins(0, dp(2), dp(2), 0);
        keyWrap.addView(keyDot, dotLp);
        header.addView(keyWrap);
        root.addView(header, new LinearLayout.LayoutParams(-1, -2));

        // Modern segmented tab bar
        LinearLayout tabsOuter = box(false);
        tabsOuter.setBackground(card(this, SURFACE, BORDER, 1, 16));
        tabsOuter.setPadding(dp(4), dp(4), dp(4), dp(4));
        quranTab = makeTab(R.drawable.ic_quran, "القرآن الكريم", () -> showTab(true));
        filesTab = makeTab(R.drawable.ic_music, "المكتبة", () -> showTab(false));
        LinearLayout.LayoutParams t1 = new LinearLayout.LayoutParams(0, -2, 1);
        t1.setMarginEnd(dp(3));
        tabsOuter.addView(quranTab, t1);
        LinearLayout.LayoutParams t2 = new LinearLayout.LayoutParams(0, -2, 1);
        t2.setMarginStart(dp(3));
        tabsOuter.addView(filesTab, t2);
        LinearLayout.LayoutParams tabsLp = new LinearLayout.LayoutParams(-1, -2);
        tabsLp.setMargins(0, 0, 0, dp(8));
        root.addView(tabsOuter, tabsLp);

        // Main content panes
        reader = new QuranPane(this);
        root.addView(reader.view, new LinearLayout.LayoutParams(-1, 0, 1));
        createLibrary();
        root.addView(library, new LinearLayout.LayoutParams(-1, 0, 1));

        // Floating Player Dock
        LinearLayout deck = createPlayerDock();
        LinearLayout.LayoutParams deckLp = new LinearLayout.LayoutParams(-1, -2);
        deckLp.setMargins(0, dp(8), 0, 0);
        root.addView(deck, deckLp);

        LinearLayout infoRow = (LinearLayout) deck.getChildAt(0);
        root.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            boolean shortScreen = b - t - v.getPaddingTop() - v.getPaddingBottom() < dp(470);
            header.setVisibility(shortScreen ? View.GONE : View.VISIBLE);
            infoRow.setVisibility(shortScreen ? View.GONE : View.VISIBLE);
        });

        setContentView(root);
        refreshKeyBadge();
        showTab(true);
        reader.load();
    }

    private LinearLayout makeTab(int iconRes, String label, Runnable action) {
        LinearLayout tab = box(false);
        tab.setGravity(Gravity.CENTER);
        tab.setMinimumHeight(dp(42));
        tab.setPadding(dp(10), dp(8), dp(10), dp(8));
        tab.setClickable(true);
        tab.setFocusable(true);
        ImageView iv = icon(this, iconRes, 18, MUTED);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(18), dp(18));
        ip.setMarginEnd(dp(8));
        tab.addView(iv, ip);
        TextView tv = label(this, label, 14, MUTED, true);
        tab.addView(tv);
        tab.setOnClickListener(v -> action.run());
        return tab;
    }

    private void styleTab(LinearLayout tab, boolean selected) {
        tab.setBackground(selected
                ? ripple(this, gradientCard(this, 0xFF1A2F4A, 0xFF172740,
                        GradientDrawable.Orientation.LEFT_RIGHT, CYAN_BORDER, 12), 0x3322D3EE, 12)
                : ripple(this, rounded(0x00000000, 12), 0x22FFFFFF, 12));
        ImageView iv = (ImageView) tab.getChildAt(0);
        TextView tv = (TextView) tab.getChildAt(1);
        iv.setColorFilter(selected ? CYAN : MUTED);
        tv.setTextColor(selected ? INK : MUTED);
    }

    private LinearLayout createPlayerDock() {
        LinearLayout deck = box(true);
        deck.setBackground(gradientCard(this, 0xFF111A2E, DOCK,
                GradientDrawable.Orientation.TOP_BOTTOM, BORDER_STRONG, 22));
        deck.setPadding(dp(14), dp(10), dp(14), dp(12));
        deck.setElevation(dp(8));

        // Track title + subtitle + dot indicator
        LinearLayout info = box(false);
        LinearLayout titleCol = box(true);
        title = text("اختر سورة للاستماع", 15, INK);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        subtitle = text(currentSubtitle, 12, MUTED);
        subtitle.setSingleLine(true);
        subtitle.setEllipsize(TextUtils.TruncateAt.END);
        subtitle.setPadding(0, dp(1), 0, 0);
        titleCol.addView(title);
        titleCol.addView(subtitle);
        info.addView(titleCol, new LinearLayout.LayoutParams(0, -2, 1));
        deck.addView(info, new LinearLayout.LayoutParams(-1, -2));

        // SeekBar + timestamps
        seek = new SeekBar(this);
        seek.setEnabled(false);
        seek.setProgressDrawable(getDrawable(R.drawable.seekbar_track));
        seek.setThumb(getDrawable(R.drawable.seekbar_thumb));
        seek.setSplitTrack(false);
        seek.setPadding(dp(6), dp(8), dp(6), dp(4));
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar b, int n, boolean user) {
                if (user) clockNow.setText(time(n));
            }
            public void onStartTrackingTouch(SeekBar b) { dragging = true; }
            public void onStopTrackingTouch(SeekBar b) {
                dragging = false;
                if (ready) player.seekTo(b.getProgress(), MediaPlayer.SEEK_CLOSEST);
            }
        });
        deck.addView(seek, new LinearLayout.LayoutParams(-1, dp(28)));

        LinearLayout times = box(false);
        times.setPadding(dp(4), 0, dp(4), dp(6));
        clockNow = text("0:00", 11, MUTED);
        clockNow.setFontFeatureSettings("tnum");
        clockTotal = text("0:00", 11, MUTED);
        clockTotal.setFontFeatureSettings("tnum");
        times.addView(clockNow, new LinearLayout.LayoutParams(0, -2, 1));
        times.addView(clockTotal);
        deck.addView(times, new LinearLayout.LayoutParams(-1, -2));

        // Controls row
        LinearLayout controls = box(false);
        controls.setGravity(Gravity.CENTER);

        LinearLayout prevBtn = iconButton(this, R.drawable.ic_prev, 44, 22,
                0x00000000, 0, INK_SECONDARY, "Previous", () -> step(-1));
        LinearLayout back10 = iconButton(this, R.drawable.ic_replay_10, 44, 22,
                0x00000000, 0, MUTED, "Back 10 seconds", () -> skip(-10000));

        // Hero circular Play / Pause button with gradient
        toggle = box(false);
        toggle.setGravity(Gravity.CENTER);
        toggle.setBackground(rippleCircle(this,
                new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                        new int[]{CYAN, 0xFF38BDF8, INDIGO}), 0x44FFFFFF));
        toggle.setElevation(dp(6));
        toggle.setClickable(true);
        toggle.setFocusable(true);
        toggle.setContentDescription("Play or pause");
        playIcon = icon(this, R.drawable.ic_play, 26, BG_DEEP);
        playBusy = spinner(this, 24, BG_DEEP);
        playBusy.setVisibility(View.GONE);
        toggle.addView(playIcon);
        toggle.addView(playBusy);
        toggle.setOnClickListener(v -> toggle());

        LinearLayout fwd10 = iconButton(this, R.drawable.ic_forward_10, 44, 22,
                0x00000000, 0, MUTED, "Forward 10 seconds", () -> skip(10000));
        LinearLayout nextBtn = iconButton(this, R.drawable.ic_next, 44, 22,
                0x00000000, 0, INK_SECONDARY, "Next", () -> step(1));

        controls.addView(prevBtn, controlParams(6));
        controls.addView(back10, controlParams(10));
        LinearLayout.LayoutParams heroLp = new LinearLayout.LayoutParams(dp(56), dp(56));
        heroLp.setMargins(dp(12), 0, dp(12), 0);
        controls.addView(toggle, heroLp);
        controls.addView(fwd10, controlParams(10));
        controls.addView(nextBtn, controlParams(6));
        deck.addView(controls, new LinearLayout.LayoutParams(-1, -2));

        return deck;
    }

    private LinearLayout.LayoutParams controlParams(int marginH) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(44), dp(44));
        p.setMargins(dp(marginH), 0, dp(marginH), 0);
        return p;
    }

    private void setPlayVisual(boolean loading, boolean playing) {
        playBusy.setVisibility(loading ? View.VISIBLE : View.GONE);
        playIcon.setVisibility(loading ? View.GONE : View.VISIBLE);
        if (!loading) {
            playIcon.setImageResource(playing ? R.drawable.ic_pause : R.drawable.ic_play);
        }
    }

    private void showTab(boolean quran) {
        showingQuran = quran;
        reader.view.setVisibility(quran ? View.VISIBLE : View.GONE);
        library.setVisibility(quran ? View.GONE : View.VISIBLE);
        styleTab(quranTab, quran);
        styleTab(filesTab, !quran);
    }

    private void createLibrary() {
        library = box(true);
        LinearLayout actions = box(false);
        actions.setPadding(0, dp(2), 0, dp(8));

        LinearLayout addFiles = pillButton(this, R.drawable.ic_add, "Files", CYAN, INK,
                surfaceButton(this, SURFACE_ELEVATED, CYAN_BORDER, 14), this::pick);
        LinearLayout addUrl = pillButton(this, R.drawable.ic_link, "URL", INK_SECONDARY, INK,
                surfaceButton(this, SURFACE_ELEVATED, BORDER, 14), this::urlDialog);
        LinearLayout stars = pillButton(this, R.drawable.ic_star_outline, "Saved", GOLD, INK_SECONDARY,
                surfaceButton(this, SURFACE_ELEVATED, BORDER, 14), null);
        stars.setOnClickListener(v -> {
            favoritesOnly = !favoritesOnly;
            ImageView iv = (ImageView) stars.getChildAt(0);
            TextView tv = (TextView) stars.getChildAt(1);
            iv.setImageResource(favoritesOnly ? R.drawable.ic_star_filled : R.drawable.ic_star_outline);
            iv.setColorFilter(favoritesOnly ? BG_DEEP : GOLD);
            tv.setTextColor(favoritesOnly ? BG_DEEP : INK_SECONDARY);
            stars.setBackground(favoritesOnly
                    ? ripple(this, rounded(GOLD, 14), 0x33000000, 14)
                    : surfaceButton(this, SURFACE_ELEVATED, BORDER, 14));
            drawFiles();
        });

        LinearLayout.LayoutParams a1 = new LinearLayout.LayoutParams(0, -2, 1);
        a1.setMarginEnd(dp(6));
        LinearLayout.LayoutParams a2 = new LinearLayout.LayoutParams(0, -2, 1);
        a2.setMarginEnd(dp(6));
        actions.addView(addFiles, a1);
        actions.addView(addUrl, a2);
        actions.addView(stars, new LinearLayout.LayoutParams(0, -2, 1));
        library.addView(actions, new LinearLayout.LayoutParams(-1, -2));

        // Rounded video container
        screen = new FrameLayout(this);
        screen.setBackground(card(this, Color.BLACK, BORDER_STRONG, 1, 16));
        screen.setClipToOutline(true);
        screen.setVisibility(View.GONE);
        video = new SurfaceView(this);
        screen.addView(video, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
        screen.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> fitVideo());
        video.getHolder().addCallback(new SurfaceHolder.Callback() {
            public void surfaceCreated(SurfaceHolder h) { if (player != null) player.setDisplay(h); }
            public void surfaceDestroyed(SurfaceHolder h) { if (player != null) player.setDisplay(null); }
            public void surfaceChanged(SurfaceHolder h, int format, int w, int height) {}
        });
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, 0, 2);
        sp.setMargins(0, 0, 0, dp(8));
        library.addView(screen, sp);

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        files = box(true);
        files.setPadding(0, dp(2), 0, dp(8));
        scroll.addView(files);
        library.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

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

    private boolean isVideoName(String s) {
        String lower = s.toLowerCase(Locale.ROOT);
        return lower.endsWith(".mp4") || lower.endsWith(".mkv") || lower.endsWith(".webm")
                || lower.endsWith(".mov") || lower.endsWith(".avi") || lower.endsWith(".m4v");
    }

    private String sourceLabel(String url) {
        if (url.startsWith("https://")) {
            String host = Uri.parse(url).getHost();
            return host == null ? "HTTPS Stream" : host;
        }
        return "Local file";
    }

    private void drawFiles() {
        files.removeAllViews();
        for (String url : tracks) {
            boolean star = prefs.getBoolean("star:" + url, false);
            if (favoritesOnly && !star) continue;
            boolean active = url.equals(currentFile);
            String label = name(url);
            boolean vid = isVideoName(label);

            LinearLayout row = box(false);
            row.setPadding(dp(12), dp(10), dp(6), dp(10));
            row.setBackground(active
                    ? ripple(this, card(this, 0xFF152A3E, CYAN_BORDER, 1, 16), 0x3322D3EE, 16)
                    : ripple(this, card(this, SURFACE, BORDER, 1, 16), 0x22FFFFFF, 16));
            row.setClickable(true);
            row.setFocusable(true);
            row.setOnClickListener(v -> playFile(url));

            LinearLayout iconWrap = box(false);
            iconWrap.setGravity(Gravity.CENTER);
            iconWrap.setBackground(card(this,
                    active ? CYAN_SOFT : (vid ? 0x26818CF8 : 0x1F22D3EE),
                    active ? CYAN_BORDER : 0, 1, 12));
            iconWrap.addView(icon(this, vid ? R.drawable.ic_video : R.drawable.ic_music,
                    20, active ? CYAN : (vid ? VIOLET : CYAN)));
            LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(42), dp(42));
            ip.setMarginEnd(dp(12));
            row.addView(iconWrap, ip);

            LinearLayout col = box(true);
            TextView tv = text(label, 14, active ? CYAN : INK);
            tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            tv.setSingleLine(true);
            tv.setEllipsize(TextUtils.TruncateAt.END);
            TextView sub = text(sourceLabel(url), 12, MUTED);
            sub.setSingleLine(true);
            sub.setPadding(0, dp(2), 0, 0);
            col.addView(tv);
            col.addView(sub);
            row.addView(col, new LinearLayout.LayoutParams(0, -2, 1));

            LinearLayout starBtn = iconButton(this,
                    star ? R.drawable.ic_star_filled : R.drawable.ic_star_outline,
                    38, 19, 0x00000000, 0, star ? GOLD : MUTED, "Toggle favorite", () -> {
                        prefs.edit().putBoolean("star:" + url, !star).apply();
                        drawFiles();
                    });
            row.addView(starBtn);

            LinearLayout delBtn = iconButton(this, R.drawable.ic_close,
                    38, 17, 0x00000000, 0, MUTED, "Remove track", () -> {
                        tracks.remove(url);
                        prefs.edit().remove("name:" + url).remove("star:" + url)
                                .putStringSet("tracks", new HashSet<>(tracks)).apply();
                        if (url.startsWith("content:")) {
                            try { getContentResolver().releasePersistableUriPermission(Uri.parse(url), 1); }
                            catch (SecurityException ignored) {}
                        }
                        drawFiles();
                    });
            row.addView(delBtn);

            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2);
            rp.setMargins(0, 0, 0, dp(8));
            files.addView(row, rp);
        }

        if (files.getChildCount() == 0) {
            LinearLayout empty = box(true);
            empty.setGravity(Gravity.CENTER);
            empty.setBackground(card(this, SURFACE, BORDER, 1, 20));
            empty.setPadding(dp(24), dp(42), dp(24), dp(42));

            LinearLayout badge = box(false);
            badge.setGravity(Gravity.CENTER);
            badge.setBackground(circle(this, SURFACE_ELEVATED, BORDER_STRONG, 1));
            badge.addView(icon(this, favoritesOnly ? R.drawable.ic_star_outline : R.drawable.ic_music,
                    28, favoritesOnly ? GOLD : CYAN));
            empty.addView(badge, new LinearLayout.LayoutParams(dp(64), dp(64)));

            TextView heading = label(this,
                    favoritesOnly ? "No Saved Tracks" : "Your Media Library", 17, INK, true);
            heading.setGravity(Gravity.CENTER);
            heading.setPadding(0, dp(16), 0, dp(6));
            empty.addView(heading);

            TextView hint = label(this,
                    favoritesOnly
                            ? "Tap the star on any track to keep it handy here."
                            : "Import local audio or video using Files, or add a direct HTTPS stream URL.",
                    13, MUTED, false);
            hint.setGravity(Gravity.CENTER);
            hint.setLineSpacing(dp(3), 1.05f);
            empty.addView(hint);

            if (!favoritesOnly) {
                LinearLayout cta = pillButton(this, R.drawable.ic_add, "Choose Files", BG_DEEP, BG_DEEP,
                        accentGradientButton(this, CYAN, 0xFF38BDF8, 12), this::pick);
                LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-2, -2);
                cp.setMargins(0, dp(18), 0, 0);
                empty.addView(cta, cp);
            }

            LinearLayout.LayoutParams ep = new LinearLayout.LayoutParams(-1, -2);
            ep.setMargins(0, dp(12), 0, 0);
            files.addView(empty, ep);
        }
    }

    private String name(String url) { return prefs.getString("name:" + url, "Media"); }

    private void pick() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType("*/*").putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"audio/*", "video/*"})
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
        LinearLayout body = box(true);
        body.setPadding(dp(20), dp(18), dp(20), dp(16));

        LinearLayout head = box(false);
        head.addView(label(this, "Add Direct Stream URL", 17, INK, true), new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout close = iconButton(this, R.drawable.ic_close, 36, 18,
                SURFACE_ELEVATED, BORDER, INK_SECONDARY, "Close", () -> {});
        head.addView(close);
        body.addView(head);

        TextView noteTxt = label(this, "Enter a direct HTTPS link to an audio or video stream.", 13, MUTED, false);
        noteTxt.setPadding(0, dp(8), 0, dp(12));
        body.addView(noteTxt);

        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        input.setHint("https://example.com/audio.mp3");
        input.setTextColor(INK);
        input.setHintTextColor(MUTED);
        input.setBackground(card(this, SURFACE_INPUT, BORDER_STRONG, 1, 12));
        input.setPadding(dp(14), dp(12), dp(14), dp(12));
        body.addView(input, new LinearLayout.LayoutParams(-1, -2));

        AlertDialog d = new AlertDialog.Builder(this, R.style.AppDialogTheme).setView(body).create();
        close.setOnClickListener(v -> d.dismiss());

        LinearLayout playBtn = pillButton(this, R.drawable.ic_play, "Play Stream", BG_DEEP, BG_DEEP,
                accentGradientButton(this, CYAN, 0xFF38BDF8, 12), () -> {
                    String url = input.getText().toString().trim();
                    Uri uri = Uri.parse(url);
                    if (!"https".equals(uri.getScheme()) || uri.getHost() == null || uri.getUserInfo() != null) {
                        note("Enter a valid HTTPS media link.");
                        return;
                    }
                    d.dismiss();
                    save(url, uri.getLastPathSegment() == null ? uri.getHost() : uri.getLastPathSegment());
                    playFile(url);
                });
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, -2);
        bp.setMargins(0, dp(14), 0, 0);
        body.addView(playBtn, bp);

        d.show();
        styleDialogWindow(d, this);
    }

    private void playFile(String url) {
        reader.stop();
        currentFile = url;
        drawFiles();
        start(name(url), sourceLabel(url), () -> url, 0);
    }

    void playSurah(String surahName, String reciterName, Callable<String> source, int ms) {
        currentFile = null;
        drawFiles();
        start(surahName, reciterName, source, ms);
    }

    private void start(String label, String sub, Callable<String> source, int ms) {
        release();
        int id = token;
        title.setText(label);
        currentSubtitle = sub;
        subtitle.setText(sub);
        pending = true;
        jumpMs = ms;
        setPlayVisual(true, false);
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
                int dur = Math.max(0, mp.getDuration());
                seek.setMax(dur);
                seek.setEnabled(dur > 0);
                clockTotal.setText(time(dur));
                if (jumpMs > 0) mp.seekTo(jumpMs, MediaPlayer.SEEK_CLOSEST);
                if (pending && foreground) resume();
                else setPlayVisual(false, false);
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
        else if (pending) { pending = false; setPlayVisual(false, false); }
        else if (player != null) { pending = true; setPlayVisual(true, false); }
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
            player.seekTo(Math.max(0, Math.min(player.getDuration(), player.getCurrentPosition() + delta)),
                    MediaPlayer.SEEK_CLOSEST);
    }

    private void resume() {
        if (!ready || !foreground) return;
        if (audio.requestAudioFocus(focus) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            pending = false;
            setPlayVisual(false, false);
            note("Audio is in use. Try again.");
            return;
        }
        player.start();
        pending = false;
        setPlayVisual(false, true);
        ui.removeCallbacks(tick);
        ui.post(tick);
    }

    private void pause() {
        pending = false;
        if (ready && player.isPlaying()) player.pause();
        setPlayVisual(false, false);
        audio.abandonAudioFocusRequest(focus);
        ui.removeCallbacks(tick);
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!ready) return;
            int pos = player.getCurrentPosition();
            if (!dragging) {
                seek.setProgress(pos);
                clockNow.setText(time(pos));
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
        clockNow.setText("0:00");
        clockTotal.setText("0:00");
        setPlayVisual(false, false);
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
