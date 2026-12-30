(() => {
  "use strict";

  const appFrame = document.getElementById("appFrame");
  const media = document.getElementById("mediaElement");
  const youtubeFrame = document.getElementById("youtubeFrame");
  const videoStageWrap = document.getElementById("videoStageWrap");
  const videoStage = document.getElementById("videoStage");

  const playlistList = document.getElementById("playlistList");
  const emptyState = document.getElementById("emptyState");
  const playlistCount = document.getElementById("playlistCount");
  const nextUpList = document.getElementById("nextUpList");

  const viewHeading = document.getElementById("viewHeading");
  const viewSubheading = document.getElementById("viewSubheading");
  const settingsPanel = document.getElementById("settingsPanel");
  const quranView = document.getElementById("quranView");
  const quranSearchInput = document.getElementById("quranSearchInput");
  const surahList = document.getElementById("surahList");
  const ayahList = document.getElementById("ayahList");
  const selectedSurahName = document.getElementById("selectedSurahName");
  const selectedSurahNumber = document.getElementById("selectedSurahNumber");
  const selectedSurahMeta = document.getElementById("selectedSurahMeta");
  const surahCount = document.getElementById("surahCount");
  const prevSurahBtn = document.getElementById("prevSurahBtn");
  const nextSurahBtn = document.getElementById("nextSurahBtn");
  const readerProgress = document.getElementById("readerProgress");
  const quranReciter = document.getElementById("quranReciter");
  const playSurahBtn = document.getElementById("playSurahBtn");
  const syncAyahs = document.getElementById("syncAyahs");
  const ayahStatus = document.getElementById("ayahStatus");
  const quranMessage = document.getElementById("quranMessage");
  const retryQuranBtn = document.getElementById("retryQuranBtn");
  const searchInput = document.getElementById("searchInput");

  // Right & Bottom Now-Playing UI
  const rightCoverImg = document.getElementById("rightCoverImg");
  const coverFallback = document.getElementById("coverFallback");
  const rightTitle = document.getElementById("rightTitle");
  const rightArtist = document.getElementById("rightArtist");
  const rightSourceTag = document.getElementById("rightSourceTag");
  const rightMetaLine = document.getElementById("rightMetaLine");
  const vizCanvas = document.getElementById("visualizerCanvas");
  const vizCtx = vizCanvas.getContext("2d");

  const barThumbImg = document.getElementById("barThumbImg");
  const barThumbIcon = document.getElementById("barThumbIcon");
  const barTitle = document.getElementById("barTitle");
  const barArtist = document.getElementById("barArtist");
  const favBtn = document.getElementById("favBtn");

  // Controls
  const playPauseBtn = document.getElementById("playPauseBtn");
  const prevBtn = document.getElementById("prevBtn");
  const nextBtn = document.getElementById("nextBtn");
  const stagePlayBtn = document.getElementById("stagePlayBtn");
  const stagePrevBtn = document.getElementById("stagePrevBtn");
  const stageNextBtn = document.getElementById("stageNextBtn");
  const stageTimeEl = document.getElementById("stageTimeEl");
  const stageSeekFill = document.getElementById("stageSeekFill");
  const stageSeekSlider = document.getElementById("stageSeekSlider");
  const shuffleBtn = document.getElementById("shuffleBtn");
  const repeatBtn = document.getElementById("repeatBtn");
  const seekSlider = document.getElementById("seekSlider");
  const seekProgress = document.getElementById("seekProgress");
  const seekKnob = document.getElementById("seekKnob");
  const currentTimeEl = document.getElementById("currentTimeEl");
  const durationTimeEl = document.getElementById("durationTimeEl");
  const volumeSlider = document.getElementById("volumeSlider");
  const muteBtn = document.getElementById("muteBtn");

  const qualityWrap = document.getElementById("qualityWrap");
  const qualityBtn = document.getElementById("qualityBtn");
  const qualityBtnLabel = document.getElementById("qualityBtnLabel");
  const qualityMenu = document.getElementById("qualityMenu");
  const qualityOptions = document.getElementById("qualityOptions");
  const qualityBadge = document.getElementById("qualityBadge");

  const speedWrap = document.getElementById("speedWrap");
  const speedBtn = document.getElementById("speedBtn");
  const speedBtnLabel = document.getElementById("speedBtnLabel");
  const speedMenu = document.getElementById("speedMenu");

  const pipBtn = document.getElementById("pipBtn");
  const fullscreenBtn = document.getElementById("fullscreenBtn");
  const collapseVideoBtn = document.getElementById("collapseVideoBtn");
  const toggleRightBtn = document.getElementById("toggleRightBtn");

  const pickFilesBtn = document.getElementById("pickFilesBtn");
  const fileInput = document.getElementById("fileInput");
  const rescanBtn = document.getElementById("rescanBtn");
  const settingsRescanBtn = document.getElementById("settingsRescanBtn");
  const dropZone = document.getElementById("dropZone");
  const toastEl = document.getElementById("toast");

  // Import Modal
  const importModal = document.getElementById("importModal");
  const openImportModalBtn = document.getElementById("openImportModalBtn");
  const emptyImportBtn = document.getElementById("emptyImportBtn");
  const closeImportModal = document.getElementById("closeImportModal");
  const cancelImportModal = document.getElementById("cancelImportModal");
  const importForm = document.getElementById("importForm");

  const state = {
    playlist: [
      {
        id: "demo-hls-bbb",
        title: "Big Buck Bunny (Adaptive HLS)",
        artist: "Blender Foundation • Multi-Quality",
        kind: "video",
        streamType: "hls",
        src: "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
        duration: "09:56",
        sourceLabel: "HLS Stream",
      },
    ],
    favorites: new Set(),
    currentIndex: 0,
    view: "playlists",
    filter: "all",
    search: "",
    shuffle: false,
    repeat: "off",
    hls: null,
    hlsFailed: false,
    activeQualityIndex: -1,
    vizMode: "bars",
    importTab: "youtube",
    isSeeking: false,
    selectedSurah: 1,
  };

  // Browsing another view must not change what Next, Previous or Repeat plays.
  let activeQueue = state.playlist;
  let audioCtx = null;
  let analyser = null;
  let sourceNode = null;
  let dataArray = null;
  let animId = null;
  let toastTimer = null;

  function showToast(msg) {
    toastEl.textContent = msg;
    toastEl.classList.add("show");
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => toastEl.classList.remove("show"), 2200);
  }

  function formatTime(sec) {
    if (!Number.isFinite(sec) || sec < 0) return "0:00";
    const h = Math.floor(sec / 3600);
    const m = Math.floor((sec % 3600) / 60);
    const s = Math.floor(sec % 60);
    return h > 0
      ? `${h}:${String(m).padStart(2, "0")}:${String(s).padStart(2, "0")}`
      : `${m}:${String(s).padStart(2, "0")}`;
  }

  function escapeHtml(str) {
    return String(str || "")
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;");
  }

  function getCurrentTrack() {
    return activeQueue[state.currentIndex] || null;
  }

  // ---------- Visualizer ----------
  function initVisualizer() {
    if (audioCtx) {
      if (audioCtx.state === "suspended") audioCtx.resume().catch(() => {});
      return;
    }
    const Ctx = window.AudioContext || window.webkitAudioContext;
    if (!Ctx) return;
    try {
      audioCtx = new Ctx();
      analyser = audioCtx.createAnalyser();
      analyser.fftSize = 128;
      sourceNode = audioCtx.createMediaElementSource(media);
      sourceNode.connect(analyser);
      analyser.connect(audioCtx.destination);
      dataArray = new Uint8Array(analyser.frequencyBinCount);
    } catch {
      analyser = null;
    }
  }

  function startVisualizer() {
    if (animId) return;
    const draw = () => {
      animId = requestAnimationFrame(draw);
      const w = vizCanvas.width;
      const h = vizCanvas.height;
      vizCtx.clearRect(0, 0, w, h);
      const playing = !media.paused && !media.ended;

      if (analyser && dataArray) {
        if (state.vizMode === "wave") {
          analyser.getByteTimeDomainData(dataArray);
          vizCtx.lineWidth = 2.5;
          vizCtx.strokeStyle = "#22d3ee";
          vizCtx.beginPath();
          const slice = w / dataArray.length;
          for (let i = 0; i < dataArray.length; i++) {
            const y = ((dataArray[i] / 128.0) * h) / 2;
            if (i === 0) vizCtx.moveTo(0, y);
            else vizCtx.lineTo(i * slice, y);
          }
          vizCtx.stroke();
          return;
        }
        analyser.getByteFrequencyData(dataArray);
        const bars = 32;
        const step = Math.max(1, Math.floor(dataArray.length / bars));
        const bw = w / bars - 3;
        for (let i = 0; i < bars; i++) {
          const v = playing ? dataArray[i * step] : 10;
          const bh = Math.max(4, (v / 255) * (h - 8));
          const grad = vizCtx.createLinearGradient(0, h - bh, 0, h);
          grad.addColorStop(0, "#22d3ee");
          grad.addColorStop(1, "#818cf8");
          vizCtx.fillStyle = grad;
          vizCtx.fillRect(i * (bw + 3), h - bh, bw, bh);
        }
      } else {
        const bars = 32;
        const bw = w / bars - 3;
        const t = performance.now() * 0.004;
        for (let i = 0; i < bars; i++) {
          const bh = playing ? (Math.sin(t + i * 0.5) * 0.5 + 0.5) * (h - 16) + 6 : 6;
          vizCtx.fillStyle = "rgba(34, 211, 238, 0.55)";
          vizCtx.fillRect(i * (bw + 3), h - bh, bw, bh);
        }
      }
    };
    draw();
  }

  // ---------- Quality Switching ----------
  function destroyHls() {
    if (state.hls) {
      state.hls.destroy();
      state.hls = null;
    }
  }

  function renderQualityMenu(options, activeValue, onSelect) {
    qualityOptions.innerHTML = "";
    options.forEach((opt) => {
      const btn = document.createElement("button");
      btn.type = "button";
      btn.className = `menu-option${opt.value === activeValue ? " active" : ""}`;
      btn.innerHTML = `<span>${opt.label}</span><span>${opt.meta || ""}</span>`;
      btn.addEventListener("click", () => {
        onSelect(opt.value);
        qualityMenu.hidden = true;
      });
      qualityOptions.appendChild(btn);
    });
  }

  function setupHlsQualityMenu() {
    if (!state.hls) return;
    const levels = state.hls.levels || [];
    const options = [{ value: -1, label: "Auto", meta: "Adaptive" }];
    levels
      .map((l, idx) => ({ idx, height: l.height || 0, bitrate: l.bitrate || 0 }))
      .sort((a, b) => b.height - a.height)
      .forEach((l) => {
        options.push({
          value: l.idx,
          label: l.height ? `${l.height}p` : `Level ${l.idx + 1}`,
          meta: l.bitrate ? `${(l.bitrate / 1_000_000).toFixed(1)} Mbps` : "",
        });
      });

    renderQualityMenu(options, state.activeQualityIndex, (val) => {
      if (!state.hls) return;
      state.activeQualityIndex = val;
      state.hls.currentLevel = val;
      const lbl = val === -1 ? "Auto" : `${state.hls.levels[val]?.height || "?"}p`;
      qualityBtnLabel.textContent = lbl;
      qualityBadge.textContent = val === -1 ? "HLS Auto" : lbl;
      showToast(`Quality: ${lbl}`);
      setupHlsQualityMenu();
    });
  }

  function switchMultiQuality(track, idx) {
    if (!track.sources?.[idx] || idx === state.activeQualityIndex) return;
    const chosen = track.sources[idx];
    const savedTime = media.currentTime || 0;
    const wasPlaying = !media.paused && !media.ended;
    const savedRate = media.playbackRate || 1;

    state.activeQualityIndex = idx;
    media.src = chosen.src;
    const onMeta = () => {
      media.removeEventListener("loadedmetadata", onMeta);
      if (savedTime > 0 && savedTime < media.duration) media.currentTime = savedTime;
      media.playbackRate = savedRate;
      if (wasPlaying) playMedia();
    };
    media.addEventListener("loadedmetadata", onMeta);
    qualityBtnLabel.textContent = chosen.label;
    qualityBadge.textContent = chosen.label;
    showToast(`Switched quality to ${chosen.label}`);
    setupMultiQualityMenu(track);
  }

  function setupMultiQualityMenu(track) {
    const opts = track.sources.map((s, idx) => ({
      value: idx,
      label: s.label,
      meta: s.meta || "Manual",
    }));
    renderQualityMenu(opts, state.activeQualityIndex, (idx) => switchMultiQuality(track, idx));
  }

  // ---------- Track Loading ----------
  function updateCoverUI(track) {
    const art = track.cover || "";
    if (art) {
      rightCoverImg.src = art;
      rightCoverImg.hidden = false;
      coverFallback.hidden = true;
      barThumbImg.src = art;
      barThumbImg.hidden = false;
      barThumbIcon.hidden = true;
    } else {
      rightCoverImg.hidden = true;
      coverFallback.hidden = false;
      barThumbImg.hidden = true;
      barThumbIcon.hidden = false;
      barThumbIcon.textContent = track.kind === "video" ? "▶" : "♫";
    }
    rightTitle.textContent = track.title;
    rightArtist.textContent = track.artist || "Unknown Artist";
    rightSourceTag.textContent = track.sourceLabel || (track.kind === "video" ? "Video" : "Audio");
    rightMetaLine.textContent = track.artist || "Ready to play";
    barTitle.textContent = track.title;
    barArtist.textContent = track.artist || "Unknown Artist";
    favBtn.classList.toggle("active", state.favorites.has(track.id));
  }

  function loadTrack(index, autoPlay = false, queue = state.playlist, startAyah = 0) {
    if (index < 0 || index >= queue.length) return;
    stopVersePlayback();
    activeQueue = queue;
    state.currentIndex = index;
    const track = queue[index];
    shuffleBtn.disabled = !!track.surah;
    shuffleBtn.classList.toggle("active", !track.surah && state.shuffle);
    if (track.surah) {
      quranReciter.value = String(track.reciter);
      selectSurah(track.surah);
    }
    updateVerseHighlight();

    destroyHls();
    state.hlsFailed = false;
    qualityMenu.hidden = true;
    speedMenu.hidden = true;
    updateCoverUI(track);

    if (track.streamType === "youtube") {
      media.pause();
      media.removeAttribute("src");
      media.load();
      videoStageWrap.hidden = false;
      media.hidden = true;
      youtubeFrame.hidden = false;
      youtubeFrame.src = `https://www.youtube.com/embed/${track.youtubeId}?autoplay=${autoPlay ? 1 : 0}&rel=0`;
      qualityWrap.hidden = true;
      qualityBadge.hidden = false;
      qualityBadge.textContent = "YouTube";
      renderPlaylist();
      renderNextUp();
      return;
    }

    youtubeFrame.hidden = true;
    youtubeFrame.src = "";
    media.hidden = false;

    const isVideo = track.kind === "video";
    videoStageWrap.hidden = !isVideo;
    qualityWrap.hidden = !isVideo;
    qualityBadge.hidden = !isVideo;

    media.removeAttribute("src");
    media.load();

    if (track.surah) {
      startTimedSurah(track, startAyah, autoPlay);
    } else if (track.streamType === "hls" && window.Hls && window.Hls.isSupported()) {
      const hls = new window.Hls({ enableWorker: true });
      state.hls = hls;
      state.activeQualityIndex = -1;
      hls.on(window.Hls.Events.ERROR, (_, data) => {
        if (state.hls !== hls || !data.fatal) return;
        state.hlsFailed = true;
        destroyHls();
        updatePlayUI();
        showToast(data.type === window.Hls.ErrorTypes.NETWORK_ERROR
          ? "Stream unavailable. Check your connection and press Play to retry."
          : "Unable to decode this stream. Press Play to retry.");
      });
      hls.loadSource(track.src);
      hls.attachMedia(media);
      hls.on(window.Hls.Events.MANIFEST_PARSED, () => {
        qualityBtnLabel.textContent = "Auto";
        qualityBadge.textContent = "HLS Auto";
        setupHlsQualityMenu();
        if (autoPlay) playMedia();
      });
      hls.on(window.Hls.Events.LEVEL_SWITCHED, (_, data) => {
        const lvl = hls.levels[data.level];
        if (state.activeQualityIndex === -1 && lvl?.height) {
          qualityBtnLabel.textContent = `Auto (${lvl.height}p)`;
          qualityBadge.textContent = `HLS Auto • ${lvl.height}p`;
        }
      });
    } else if (track.streamType === "multi" && track.sources?.length) {
      state.activeQualityIndex = 0;
      media.src = track.sources[0].src;
      qualityBtnLabel.textContent = track.sources[0].label;
      qualityBadge.textContent = track.sources[0].label;
      setupMultiQualityMenu(track);
      if (autoPlay) playMedia();
    } else {
      state.activeQualityIndex = 0;
      media.src = track.src;
      if (isVideo) {
        qualityBtnLabel.textContent = "Original";
        qualityBadge.textContent = "Original";
        renderQualityMenu([{ value: 0, label: "Original", meta: "Source" }], 0, () => {});
      }
      if (autoPlay) playMedia();
    }

    startVisualizer();
    renderPlaylist();
    renderNextUp();
    updatePlayUI();
  }

  function updatePlayUI() {
    const playing = isPlaybackActive();
    const inReader = state.view === "quran";
    const recitationPlaying = selectedRecitationIsCurrent() && playing;
    playSurahBtn.disabled = !surahs.length || !reciters.length;
    playSurahBtn.textContent = recitationPlaying ? "⏸ إيقاف مؤقت" : "▶ استمع";
    playPauseBtn.disabled = inReader && playSurahBtn.disabled;
    playPauseBtn.textContent = (inReader ? recitationPlaying : playing) ? "⏸" : "▶";
    stagePlayBtn.textContent = playing ? "⏸ Pause" : "▶ Continue";
  }

  async function playMedia() {
    const track = getCurrentTrack();
    try {
      await media.play();
    } catch (err) {
      // A new source or Pause can cancel a pending play request.
      if (err.name === "AbortError" || track !== getCurrentTrack() || state.hlsFailed) return;
      if (media.error) return; // The media error event reports the specific cause.
      updatePlayUI();
      showToast(err.name === "NotAllowedError"
        ? "Playback was blocked. Press Play to start."
        : "Could not start playback. Check the file or stream URL.");
    }
  }

  function togglePlay() {
    // The reader can be showing a different Surah or reciter from the active queue.
    if (state.view === "quran" && !selectedRecitationIsCurrent()) {
      if (!playSurahBtn.disabled) startRecitation();
      return;
    }
    const track = getCurrentTrack();
    if (!track) return;
    if (track.streamType === "youtube") {
      showToast("Use YouTube player controls in the video stage");
      return;
    }
    initVisualizer();
    if (verseSession?.pending) {
      verseSession.autoPlay = !verseSession.autoPlay;
      updatePlayUI();
    } else if (state.hlsFailed || media.error) loadTrack(state.currentIndex, true, activeQueue);
    else if (media.paused || media.ended) playMedia();
    else media.pause();
  }

  function playNext(fromEnded = false) {
    if (!activeQueue.length) return;
    if (fromEnded && state.repeat === "one") {
      media.currentTime = 0;
      playMedia();
      return;
    }
    let nextIdx;
    if (state.shuffle && activeQueue === state.playlist && activeQueue.length > 1) {
      do {
        nextIdx = Math.floor(Math.random() * activeQueue.length);
      } while (nextIdx === state.currentIndex);
    } else {
      nextIdx = state.currentIndex + 1;
      if (nextIdx >= activeQueue.length) {
        if (fromEnded && state.repeat === "off") return;
        nextIdx = 0;
      }
    }
    loadTrack(nextIdx, true, activeQueue);
  }

  function playPrev() {
    if (!activeQueue.length) return;
    if (media.currentTime > 3) {
      media.currentTime = 0;
      return;
    }
    const prevIdx = (state.currentIndex - 1 + activeQueue.length) % activeQueue.length;
    loadTrack(prevIdx, true, activeQueue);
  }

  // ---------- Rendering ----------
  function getFilteredItems() {
    const q = state.search.trim().toLowerCase();
    return state.playlist
      .map((item, idx) => ({ item, idx }))
      .filter(({ item }) => {
        if (state.view === "videos" && item.kind !== "video") return false;
        if (state.filter === "audio" && item.kind !== "audio") return false;
        if (state.filter === "video" && item.kind !== "video") return false;
        if (state.filter === "favorites" && !state.favorites.has(item.id)) return false;
        if (q) {
          const hay = `${item.title} ${item.artist || ""} ${item.sourceLabel || ""}`.toLowerCase();
          if (!hay.includes(q)) return false;
        }
        return true;
      });
  }

  function renderPlaylist() {
    const rows = getFilteredItems();
    playlistCount.textContent = `${rows.length} ${rows.length === 1 ? "track" : "tracks"}`;
    playlistList.innerHTML = "";
    emptyState.hidden = rows.length > 0;

    rows.forEach(({ item, idx }, pos) => {
      const row = document.createElement("div");
      const current = item === getCurrentTrack();
      row.className = `track-row${current ? " active" : ""}`;
      row.setAttribute("role", "listitem");

      const thumbHtml = item.cover
        ? `<img loading="lazy" src="${escapeHtml(item.cover)}" alt="" />`
        : `<span>${item.kind === "video" ? "▶" : "♫"}</span>`;

      row.innerHTML = `
        <span class="row-num">${pos + 1}.</span>
        <div class="row-thumb">${thumbHtml}</div>
        <div class="row-title">${escapeHtml(item.title)}</div>
        <div class="row-artist">${escapeHtml(item.artist || item.sourceLabel || "Local Media")}</div>
        <div class="row-dur">${escapeHtml(item.duration || item.badge || "")}</div>
        <div class="row-play-dot">${current && !media.paused ? "⏸" : "▶"}</div>
      `;
      row.addEventListener("click", () => loadTrack(idx, true));
      playlistList.appendChild(row);
    });
  }

  function renderNextUp() {
    nextUpList.innerHTML = "";
    const queue = activeQueue;
    if (queue.length <= 1) return;
    for (let offset = 1; offset <= Math.min(4, queue.length - 1); offset++) {
      const idx = (state.currentIndex + offset) % queue.length;
      const item = queue[idx];
      const el = document.createElement("div");
      el.className = "next-item";
      el.innerHTML = `
        <div class="next-thumb">${item.cover ? `<img src="${escapeHtml(item.cover)}" alt="" />` : "♫"}</div>
        <div class="next-text">
          <div>${escapeHtml(item.title)}</div>
          <span>${escapeHtml(item.artist || item.sourceLabel || "")}</span>
        </div>
      `;
      el.addEventListener("click", () => loadTrack(idx, true, queue));
      nextUpList.appendChild(el);
    }
  }

  // ---------- PC, YouTube & Google Import ----------
  async function loadServerLibrary(notify = false) {
    if (rescanBtn.disabled) return;
    rescanBtn.disabled = settingsRescanBtn.disabled = true;
    let added = 0;
    try {
      const res = await fetch("/api/media");
      if (!res.ok || !res.body) throw new Error("Scan unavailable");
      const reader = res.body.pipeThrough(new TextDecoderStream()).getReader();
      const existing = new Set(state.playlist.map((t) => t.src));
      let indexed = state.playlist.length;
      let pending = "";
      while (true) {
        const { value, done } = await reader.read();
        if (done) break;
        // Include any files manually imported while this scan was in progress.
        while (indexed < state.playlist.length) existing.add(state.playlist[indexed++].src);
        const lines = (pending + value).split("\n");
        pending = lines.pop();
        for (const line of lines) {
          const item = JSON.parse(line);
          if (existing.has(item.src)) continue;
          existing.add(item.src);
          state.playlist.push(item);
          indexed++;
          added++;
          if (added === 25) {
            renderPlaylist();
            renderNextUp();
          }
        }
      }
      if (pending) throw new Error("Incomplete library response");
      if (notify) {
        showToast(added > 0 ? `Imported ${added} media file(s) from PC` : "PC media library is up to date");
      }
    } catch {
      showToast("PC scan interrupted. Select Rescan to try again.");
    } finally {
      rescanBtn.disabled = settingsRescanBtn.disabled = false;
      if (added > 0) {
        renderPlaylist();
        renderNextUp();
      }
    }
  }

  function addBrowserFiles(fileList) {
    const files = Array.from(fileList || []);
    if (!files.length) return;
    let firstIdx = -1;
    files.forEach((file) => {
      const url = URL.createObjectURL(file);
      const isAudio = file.type.startsWith("audio/") || /\.(mp3|wav|ogg|flac|m4a|aac|wma)$/i.test(file.name);
      state.playlist.push({
        id: `local-${file.name}-${file.size}-${file.lastModified}`,
        title: file.name.replace(/\.[^/.]+$/, ""),
        artist: `PC File • ${(file.size / (1024 * 1024)).toFixed(1)} MB`,
        kind: isAudio ? "audio" : "video",
        streamType: /\.m3u8$/i.test(file.name) ? "hls" : "single",
        src: url,
        sourceLabel: "PC Import",
      });
      if (firstIdx === -1) firstIdx = state.playlist.length - 1;
    });
    renderPlaylist();
    if (firstIdx !== -1) loadTrack(firstIdx, true);
    showToast(`Added ${files.length} file(s)`);
  }

  function extractYouTubeId(urlStr) {
    try {
      const u = new URL(urlStr);
      if (u.hostname.includes("youtu.be")) return u.pathname.replace("/", "").split("/")[0];
      if (u.searchParams.get("v")) return u.searchParams.get("v");
      const parts = u.pathname.split("/").filter(Boolean);
      const idx = parts.findIndex((p) => p === "shorts" || p === "embed" || p === "live");
      if (idx !== -1 && parts[idx + 1]) return parts[idx + 1];
    } catch {}
    return null;
  }

  function normalizeGoogleUrl(rawUrl) {
    try {
      const u = new URL(rawUrl);
      if (u.hostname.includes("drive.google.com")) {
        const m = u.pathname.match(/\/file\/d\/([^/]+)/);
        const id = m ? m[1] : u.searchParams.get("id");
        if (id) return `https://drive.google.com/uc?export=download&id=${id}`;
      }
    } catch {}
    return rawUrl;
  }

  async function importYouTubeUrl(url) {
    const vid = extractYouTubeId(url);
    if (!vid) {
      showToast("Enter a valid YouTube URL");
      return false;
    }
    let title = `YouTube Video (${vid})`;
    let artist = "YouTube";
    let cover = `https://i.ytimg.com/vi/${vid}/hqdefault.jpg`;

    try {
      const res = await fetch(`/api/youtube-info?url=${encodeURIComponent(url)}`);
      if (res.ok) {
        const data = await res.json();
        if (data.title) title = data.title;
        if (data.author_name) artist = `${data.author_name} • YouTube`;
        if (data.thumbnail_url) cover = data.thumbnail_url;
      }
    } catch {}

    state.playlist.push({
      id: `yt-${vid}`,
      title,
      artist,
      kind: "video",
      streamType: "youtube",
      youtubeId: vid,
      src: url,
      cover,
      sourceLabel: "YouTube",
    });
    renderPlaylist();
    loadTrack(state.playlist.length - 1, true);
    showToast("Imported from YouTube");
    return true;
  }

  // ---------- Events ----------
  playPauseBtn.addEventListener("click", togglePlay);
  prevBtn.addEventListener("click", playPrev);
  nextBtn.addEventListener("click", () => playNext(false));
  stagePlayBtn.addEventListener("click", togglePlay);
  stagePrevBtn.addEventListener("click", playPrev);
  stageNextBtn.addEventListener("click", () => playNext(false));
  media.addEventListener("click", togglePlay);
  media.addEventListener("error", () => {
    if (!media.error || state.hlsFailed || getCurrentTrack()?.streamType === "youtube") return;
    const messages = {
      2: "Connection lost. Press Play to retry.",
      3: "Cannot decode this track. Check the file or codec.",
      4: "File unavailable or format unsupported. Check the source.",
    };
    updatePlayUI();
    if (getCurrentTrack()?.surah && media.error.code !== 1) {
      if (verseSession) verseSession.pending = false;
      updatePlayUI();
      updateVerseHighlight();
      showToast("تعذّر تشغيل التلاوة. أعد المحاولة أو اختر قارئًا آخر.");
      return;
    }
    if (media.error.code !== 1) showToast(messages[media.error.code] || "Playback failed");
  });
  media.addEventListener("play", () => {
    initVisualizer();
    updatePlayUI();
    if (!verseSession) renderPlaylist();
  });
  media.addEventListener("pause", () => {
    updatePlayUI();
    if (!verseSession) renderPlaylist();
  });
  media.addEventListener("playing", followPlayback);
  media.addEventListener("seeked", () => updateVerseHighlight(true));
  media.addEventListener("ended", () => {
    if (!media.ended) return;
    updatePlayUI();
    updateVerseHighlight();
    playNext(true);
  });

  media.addEventListener("timeupdate", () => {
    if (verseSession) updateVerseHighlight(true);
    if (state.isSeeking) return;
    const dur = media.duration || 0;
    const cur = media.currentTime || 0;
    const pct = dur > 0 ? (cur / dur) * 100 : 0;
    seekSlider.value = pct;
    seekProgress.style.width = `${pct}%`;
    seekKnob.style.left = `${pct}%`;
    stageSeekSlider.value = pct;
    stageSeekFill.style.width = `${pct}%`;
    currentTimeEl.textContent = formatTime(cur);
    durationTimeEl.textContent = formatTime(dur);
    stageTimeEl.textContent = `${formatTime(cur)} / ${formatTime(dur)}`;
  });

  stageSeekSlider.addEventListener("input", () => {
    state.isSeeking = true;
    const pct = Number(stageSeekSlider.value);
    stageSeekFill.style.width = `${pct}%`;
    seekProgress.style.width = `${pct}%`;
    seekKnob.style.left = `${pct}%`;
  });
  stageSeekSlider.addEventListener("change", () => {
    if (Number.isFinite(media.duration)) {
      media.currentTime = (Number(stageSeekSlider.value) / 100) * media.duration;
    }
    state.isSeeking = false;
  });

  seekSlider.addEventListener("input", () => {
    state.isSeeking = true;
    const pct = Number(seekSlider.value);
    seekProgress.style.width = `${pct}%`;
    seekKnob.style.left = `${pct}%`;
  });
  seekSlider.addEventListener("change", () => {
    if (Number.isFinite(media.duration)) {
      media.currentTime = (Number(seekSlider.value) / 100) * media.duration;
    }
    state.isSeeking = false;
  });

  volumeSlider.addEventListener("input", () => {
    media.volume = Number(volumeSlider.value);
    media.muted = media.volume === 0;
    muteBtn.textContent = media.muted ? "🔇" : "🔊";
  });
  muteBtn.addEventListener("click", () => {
    media.muted = !media.muted;
    muteBtn.textContent = media.muted ? "🔇" : "🔊";
  });

  shuffleBtn.addEventListener("click", () => {
    state.shuffle = !state.shuffle;
    shuffleBtn.classList.toggle("active", state.shuffle);
  });
  repeatBtn.addEventListener("click", () => {
    const order = ["off", "all", "one"];
    state.repeat = order[(order.indexOf(state.repeat) + 1) % order.length];
    repeatBtn.classList.toggle("active", state.repeat !== "off");
    showToast(`Repeat: ${state.repeat}`);
  });

  async function syncFavorites(ids) {
    const response = await fetch("/api/favorites", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(ids),
    });
    if (!response.ok) throw new Error("Favorites unavailable");
    state.favorites = new Set(ids ?? await response.json());
    favBtn.classList.toggle("active", state.favorites.has(getCurrentTrack()?.id));
    renderPlaylist();
  }

  async function loadFavorites() {
    favBtn.disabled = true;
    try {
      await syncFavorites(null);
      favBtn.disabled = false;
    } catch {
      showToast("Could not load favorites. Saving is disabled to protect your list.");
    }
  }

  favBtn.addEventListener("click", async () => {
    const track = getCurrentTrack();
    if (!track) return;
    const next = new Set(state.favorites);
    if (next.has(track.id)) next.delete(track.id);
    else next.add(track.id);
    favBtn.disabled = true;
    try {
      await syncFavorites([...next]);
    } catch {
      showToast("Could not save favorites");
    } finally {
      favBtn.disabled = false;
    }
  });

  // ---------- Quran Reader ----------
  let surahs = [];
  let reciters = [];
  let loadingQuran = false;
  let verseRequest = null;
  let displayedSurah = null;
  let verseSession = null;
  let activeAyah = null;
  let activeWord = null;
  let followFrame = 0;

  function isPlaybackActive() {
    return verseSession?.pending ? verseSession.autoPlay : !media.paused && !media.ended;
  }

  function stopVersePlayback() {
    verseSession?.controller.abort();
    verseSession = null;
    cancelAnimationFrame(followFrame);
    followFrame = 0;
  }

  // Find the latest interval starting at or before the playback position.
  // Repeated words have separate rows, and gaps between intervals stay unlit.
  function intervalAt(rows, ms, start) {
    let low = 0, high = rows.length;
    while (low < high) {
      const mid = (low + high) >>> 1;
      if (rows[mid][start] <= ms) low = mid + 1;
      else high = mid;
    }
    const row = rows[low - 1];
    return row && ms < row[start + 1] ? row : null;
  }

  function followPlayback() {
    if (followFrame || !verseSession || media.paused || media.ended || quranView.hidden || !syncAyahs.checked) return;
    updateVerseHighlight(true);
    followFrame = requestAnimationFrame(() => {
      followFrame = 0;
      followPlayback();
    });
  }

  function updateVerseHighlight(follow = false) {
    const session = verseSession;
    const visible = session && selectedRecitationIsCurrent() && syncAyahs.checked;
    const ms = media.currentTime * 1000;
    const row = visible && !media.ended && !media.error && !session.pending
      ? intervalAt(session.ayahs, ms, 1) : null;
    const number = row?.[0] || 0;
    const next = number && displayedSurah === session.track.surah
      ? ayahList.children[number - 1] : null;
    let word = null;
    if (next) {
      const hit = intervalAt(session.words, ms, 2);
      if (hit?.[0] === number && session.counts.get(number) === next.children.length - 1) {
        word = next.children[hit[1] - 1] || null;
      }
    }
    const message = !visible ? "" : session.loading ? "جارٍ تحميل التوقيت…"
      : session.unavailable ? "التوقيت غير متاح لهذه التلاوة. يستمر تشغيل السورة."
      : number ? `الآية ${number} من ${session.track.verseCount} · اضغط على آية للانتقال إليها` : "";
    if (ayahStatus.textContent !== message) {
      ayahStatus.hidden = !message;
      ayahStatus.textContent = message;
    }
    if (activeAyah === next && activeWord === word) return;
    if (activeAyah !== next) {
      activeAyah?.removeAttribute("aria-current");
      activeAyah = next;
      next?.setAttribute("aria-current", "true");
      if (session) barTitle.textContent = number ? `${session.track.title} · الآية ${number}` : session.track.title;
    }
    activeWord?.classList.remove("spoken");
    activeWord = word;
    word?.classList.add("spoken");
    if (!next || !follow || quranView.hidden) return;
    const box = ayahList.getBoundingClientRect();
    const line = (word || next).getBoundingClientRect();
    if (line.top < box.top || line.bottom > box.bottom) {
      ayahList.scrollBy({
        top: line.top - box.top - Math.max(0, (box.height - line.height) / 2),
        behavior: matchMedia("(prefers-reduced-motion: reduce)").matches ? "instant" : "smooth",
      });
    }
  }

  function resolveAyahJump(session) {
    if (session !== verseSession || !session.pending || session.loading || media.readyState < 1) return;
    session.pending = false;
    const row = session.ayahs.find(item => item[0] === session.jump);
    if (row) {
      media.currentTime = row[1] / 1000;
      if (session.autoPlay) playMedia();
    } else showToast("توقيت هذه الآية غير متاح");
    updatePlayUI();
    updateVerseHighlight(true);
  }

  function startTimedSurah(track, jump, autoPlay) {
    const controller = new AbortController();
    const session = {
      track, controller, jump, pending: !!jump, autoPlay, loading: true,
      ayahs: [], words: [], counts: new Map(),
    };
    verseSession = session;
    const params = `?surah=${track.surah}&reciter=${track.reciter}`;
    media.addEventListener("loadedmetadata", () => resolveAyahJump(session),
      { once: true, signal: controller.signal });
    media.src = track.src;
    if (!jump && autoPlay) playMedia();
    updateVerseHighlight();
    quranData("timings" + params, controller.signal).then(rows => {
      session.ayahs = rows.filter(([n, start, end]) =>
        Number.isInteger(n) && n > 0 && n <= track.verseCount && start >= 0 && end > start
      ).sort((a, b) => a[1] - b[1]);
    }).catch(() => {
      session.ayahs = [];
    }).finally(() => {
      if (session !== verseSession) return;
      session.loading = false;
      session.unavailable = !session.ayahs.length;
      resolveAyahJump(session);
      updateVerseHighlight(true);
    });
    quranData("words" + params, controller.signal).then(rows => {
      if (session !== verseSession) return;
      session.words = rows.filter(([n, pos, start, end]) =>
        n > 0 && pos > 0 && start >= 0 && end > start
      ).sort((a, b) => a[2] - b[2]);
      for (const [n, pos] of session.words) {
        session.counts.set(n, Math.max(pos, session.counts.get(n) || 0));
      }
      updateVerseHighlight(true);
    }).catch(() => {
      // Some recordings only have Ayah timings.
    });
  }

  async function quranData(endpoint, signal) {
    const response = await fetch(`/api/quran/${endpoint}`, { signal });
    if (!response.ok) {
      const message = {
        401: "تحقق من مفتاح UmmahAPI أو استخدم الخدمة بدون مفتاح.",
        403: "تعذّر الوصول إلى UmmahAPI. تحقق من صلاحية المفتاح.",
        429: "تم بلوغ حد الطلبات. يرجى المحاولة لاحقًا.",
      };
      throw new Error(message[response.status] || "تعذّر الاتصال بخدمة القرآن. تحقق من اتصالك بالإنترنت.");
    }
    const data = await response.json();
    if (!Array.isArray(data) || !data.length) throw new Error("لم تتوفر بيانات القرآن.");
    if (endpoint === "surahs" && (data.length !== 114 || data.some(s =>
      !Number.isInteger(s.number) || !s.name_arabic || !s.name_english))) {
      throw new Error("قائمة السور غير مكتملة.");
    }
    if (endpoint === "reciters" && data.some(r => !Number.isInteger(r.id) || !r.name)) {
      throw new Error("تعذّر قراءة قائمة القرّاء.");
    }
    return data;
  }

  function showQuranStatus(text, retry = false) {
    quranMessage.textContent = text;
    quranMessage.parentElement.hidden = !text;
    retryQuranBtn.hidden = !retry;
  }

  async function loadQuran() {
    if (loadingQuran || (surahs.length && reciters.length)) return;
    loadingQuran = true;
    showQuranStatus("جارٍ تحميل السور والقرّاء…");
    const [chapters, readers] = await Promise.allSettled([
      surahs.length ? surahs : quranData("surahs"),
      reciters.length ? reciters : quranData("reciters"),
    ]);
    loadingQuran = false;
    if (readers.status === "fulfilled" && !reciters.length) {
      reciters = readers.value;
      quranReciter.replaceChildren(...reciters.map(r =>
        new Option(`${r.name} — ${r.style} · ${r.code.split("/").pop()}`, String(r.id))
      ));
      quranReciter.disabled = false;
    }
    if (chapters.status === "fulfilled" && !surahs.length) {
      surahs = chapters.value.sort((a, b) => a.number - b.number);
      renderSurahList();
      selectSurah(state.selectedSurah);
    }
    if (chapters.status === "rejected") {
      ayahList.textContent = "";
      showQuranStatus(chapters.reason.message, true);
    } else if (readers.status === "rejected") {
      showQuranStatus("تعذّر تحميل القرّاء. " + readers.reason.message, true);
    } else {
      showQuranStatus("");
    }
    updatePlayUI();
  }

  function normalizeSurah(value) {
    return value.toLowerCase().normalize("NFD")
      .replace(/[\u064b-\u065f\u0670ـ]/g, "")
      .replace(/ٱ/g, "ا")
      .replace(/[٠-٩]/g, digit => String(digit.charCodeAt(0) - 0x660))
      .replace(/[\s'’-]/g, "");
  }

  function renderSurahList() {
    const query = normalizeSurah(quranSearchInput.value);
    const filtered = surahs.filter(s =>
      String(s.number) === query || normalizeSurah(s.name_arabic).includes(query) ||
      normalizeSurah(s.name_english).includes(query)
    );
    surahCount.textContent = filtered.length;
    surahList.replaceChildren();
    for (const surah of filtered) {
      const button = document.createElement("button");
      button.type = "button";
      button.className = "surah-item";
      button.dataset.number = surah.number;
      button.setAttribute("role", "option");
      button.innerHTML = `
        <span class="surah-number">${Number(surah.number)}</span>
        <span class="surah-item-text"><strong>${escapeHtml(surah.name_arabic)}</strong><small>${escapeHtml(surah.name_english)} • ${Number(surah.verses_count)} آية</small></span>
        <span class="surah-item-ar">${surah.revelation_place === "makkah" ? "م" : "د"}</span>`;
      button.addEventListener("click", () => startRecitation(0, surah.number));
      surahList.appendChild(button);
    }
    if (!filtered.length) {
      surahList.innerHTML = '<div class="quran-empty">لا توجد سورة مطابقة للبحث</div>';
    }
    highlightSurah();
  }

  function highlightSurah() {
    for (const button of surahList.querySelectorAll(".surah-item")) {
      const selected = Number(button.dataset.number) === state.selectedSurah;
      button.classList.toggle("active", selected);
      button.setAttribute("aria-selected", String(selected));
    }
  }

  async function selectSurah(number) {
    const surah = surahs.find(item => item.number === number);
    if (!surah) return;
    state.selectedSurah = number;
    openTafsir.disabled = false;
    selectedSurahName.textContent = surah.name_arabic;
    selectedSurahNumber.textContent = `السورة ${number}`;
    const type = surah.revelation_place === "makkah" ? "مكية" : "مدنية";
    selectedSurahMeta.textContent = `${type} • ${surah.verses_count} آية`;
    readerProgress.textContent = `${number} / ${surahs.length}`;
    document.querySelector(".reader-bismillah").hidden = !surah.bismillah_pre;
    prevSurahBtn.disabled = number === 1;
    nextSurahBtn.disabled = number === surahs.length;
    highlightSurah();
    updatePlayUI();
    updateVerseHighlight();
    if (displayedSurah === number) return;
    displayedSurah = null;
    verseRequest?.abort();
    const controller = new AbortController();
    verseRequest = controller;
    ayahList.textContent = "جارٍ تحميل الآيات…";
    ayahList.scrollTop = 0;
    try {
      const verses = await quranData(`surah?surah=${number}`, controller.signal);
      if (controller.signal.aborted) return;
      const fragment = document.createDocumentFragment();
      for (const verse of verses) {
        const span = document.createElement("span");
        span.className = "ayah";
        span.dataset.ayah = verse.ayah;
        span.tabIndex = 0;
        span.setAttribute("role", "button");
        span.title = `استمع إلى الآية ${verse.ayah}`;
        // Preserve the Uthmani text, including whitespace and standalone pause signs.
        for (const token of verse.arabic.split(/(\s+)/u)) {
          if (!/[\u0621-\u063a\u0641-\u064a\u0671]/u.test(token)) {
            span.append(token);
            continue;
          }
          const word = document.createElement("span");
          word.textContent = token;
          span.appendChild(word);
        }
        const marker = document.createElement("span");
        marker.className = "ayah-number";
        marker.title = `تفسير الآية ${verse.ayah}`;
        marker.textContent = verse.ayah;
        span.appendChild(marker);
        fragment.append(span, " ");
      }
      ayahList.replaceChildren(fragment);
      displayedSurah = number;
      updateVerseHighlight(true);
    } catch (error) {
      if (controller.signal.aborted) return;
      const retry = document.createElement("button");
      retry.className = "quran-nav-btn";
      retry.textContent = "إعادة المحاولة";
      retry.onclick = () => selectSurah(number);
      ayahList.replaceChildren(error.message + " ", retry);
    }
  }

  function selectedRecitationIsCurrent() {
    const track = getCurrentTrack();
    return track?.surah === state.selectedSurah && track.reciter === Number(quranReciter.value);
  }

  function startRecitation(startAyah = 0, surahNumber = state.selectedSurah) {
    const reciter = reciters.find(r => r.id === Number(quranReciter.value));
    // Keep the text available if only the reciters request failed.
    if (!reciter) return selectSurah(surahNumber);
    const queue = surahs.map(s => ({
      id: `mp3quran-${reciter.id}-${s.number}`,
      title: s.name_arabic,
      artist: reciter.name_arabic || reciter.name,
      kind: "audio",
      streamType: "single",
      sourceLabel: "القرآن الكريم",
      src: `/api/quran/stream?surah=${s.number}&reciter=${reciter.id}`,
      surah: s.number,
      verseCount: s.verses_count,
      reciter: reciter.id,
    }));
    initVisualizer();
    loadTrack(queue.findIndex(t => t.surah === surahNumber), true, queue, startAyah);
  }

  playSurahBtn.addEventListener("click", togglePlay);
  ayahList.addEventListener("click", (event) => {
    const verse = event.target.closest("[data-ayah]");
    if (!verse || window.getSelection()?.toString()) return;
    if (event.target.closest(".ayah-number")) return showTafsir(verse.dataset.ayah);
    if (!reciters.length) return;
    syncAyahs.checked = true;
    const number = Number(verse.dataset.ayah);
    if (selectedRecitationIsCurrent() && verseSession && !media.error) {
      const session = verseSession;
      session.jump = number;
      session.pending = true;
      session.autoPlay = true;
      media.pause();
      resolveAyahJump(session);
      return;
    }
    startRecitation(number);
  });
  ayahList.addEventListener("keydown", (event) => {
    if (!event.target.matches("[data-ayah]") || !["Enter", " "].includes(event.key)) return;
    event.stopPropagation();
    event.preventDefault();
    event.target.click();
  });
  const openTafsir = document.getElementById("openTafsir");
  const tafsirDialog = document.getElementById("tafsirDialog");
  const tafsirAyah = document.getElementById("tafsirAyah");
  const tafsirSource = document.getElementById("tafsirSource");
  const tafsirStatus = document.getElementById("tafsirStatus");
  const tafsirContent = document.getElementById("tafsirContent");
  const retryTafsir = document.getElementById("retryTafsir");
  const explainTafsir = document.getElementById("explainTafsir");
  const aiResult = document.getElementById("aiResult");
  const tafsirScroll = tafsirDialog.querySelector(".tafsir-scroll");
  const explanation = document.getElementById("explanation");
  let tafsirRequest;

  async function explainPassage(id, signal) {
    explainTafsir.disabled = true;
    aiResult.hidden = false;
    tafsirScroll.scrollTop = 0;
    explanation.textContent = "جارٍ تبسيط التفسير…";
    try {
      const response = await fetch(`/api/quran/explain?passage=${id}`, {
        method: "POST", headers: { "X-MoMoMedia-Action": "explain" }, signal
      });
      if (!response.ok) throw new Error(String(response.status));
      const data = await response.json();
      if (signal.aborted) return;
      explanation.textContent = data.explanation;
      tafsirScroll.scrollTop = 0;
    } catch (error) {
      if (signal.aborted) return;
      const messages = {
        403: "رفض Gemini الطلب. تحقق من المفتاح وصلاحياته.",
        409: "هناك طلب قيد التنفيذ. انتظر قليلًا ثم حاول مجددًا.",
        410: "أعد فتح التفسير لتحديث النص.",
        429: "بلغت حد طلبات Gemini. حاول لاحقًا.",
        503: "هذه النسخة لا تتضمن مفتاح Gemini. شغّل ‎build.cmd -Private‎ وأدخل المفتاح، ثم افتح النسخة الخاصة من ‎target\\private\\release‎."
      };
      explanation.textContent = messages[error.message] || "تعذّر تبسيط التفسير. حاول لاحقًا.";
      tafsirScroll.scrollTop = 0;
      explainTafsir.disabled = false;
    }
  }

  function showTafsir(ayah) {
    const surah = surahs.find(s => s.number === state.selectedSurah);
    if (!surah) return;
    // Playback can advance while the reader stays on this passage.
    tafsirDialog.dataset.surah = surah.number;
    document.getElementById("tafsirTitle").textContent = `تفسير ${surah.name_arabic}`;
    tafsirAyah.replaceChildren(...Array.from({ length: surah.verses_count },
      (_, i) => new Option(i + 1, i + 1)));
    tafsirAyah.value = ayah;
    tafsirDialog.showModal();
    loadTafsir();
  }

  async function loadTafsir() {
    tafsirRequest?.abort();
    tafsirRequest = new AbortController();
    const { signal } = tafsirRequest;
    const query = new URLSearchParams({
      surah: tafsirDialog.dataset.surah, ayah: tafsirAyah.value, source: tafsirSource.value
    });
    tafsirContent.hidden = retryTafsir.hidden = aiResult.hidden = true;
    explanation.textContent = "";
    explainTafsir.disabled = true;
    explainTafsir.onclick = null;
    tafsirStatus.textContent = "جارٍ تحميل التفسير…";
    tafsirScroll.scrollTop = 0;
    try {
      const response = await fetch(`/api/quran/tafsir?${query}`, { signal });
      if (!response.ok) throw new Error(String(response.status));
      const passage = await response.json();
      if (signal.aborted) return;
      document.getElementById("tafsirVerse").textContent = passage.verse;
      document.getElementById("tafsirAuthor").textContent = passage.author;
      document.getElementById("tafsirText").textContent = passage.text;
      explainTafsir.onclick = () => explainPassage(passage.id, signal);
      explainTafsir.disabled = false;
      tafsirStatus.textContent = "";
      tafsirContent.hidden = false;
    } catch (error) {
      if (signal.aborted) return;
      tafsirStatus.textContent = error.message === "429" ? "بلغت حد الطلبات. حاول لاحقًا."
        : ["401", "403"].includes(error.message) ? "تحقق من مفتاح UmmahAPI."
        : "تعذّر تحميل التفسير. جرّب مصدرًا آخر أو أعد المحاولة.";
      retryTafsir.hidden = false;
    }
  }

  openTafsir.addEventListener("click", () => showTafsir(activeAyah?.dataset.ayah || 1));
  tafsirAyah.addEventListener("change", loadTafsir);
  tafsirSource.addEventListener("change", loadTafsir);
  retryTafsir.addEventListener("click", loadTafsir);
  tafsirDialog.addEventListener("close", () => tafsirRequest?.abort());

  syncAyahs.addEventListener("change", () => {
    updateVerseHighlight(true);
    followPlayback();
  });

  retryQuranBtn.addEventListener("click", loadQuran);
  quranReciter.addEventListener("change", () => {
    updatePlayUI();
    updateVerseHighlight(true);
  });
  quranSearchInput.addEventListener("input", renderSurahList);
  prevSurahBtn.addEventListener("click", () => selectSurah(state.selectedSurah - 1));
  nextSurahBtn.addEventListener("click", () => selectSurah(state.selectedSurah + 1));

  // Navigation & Filters
  document.querySelectorAll(".nav-item[data-view]").forEach((btn) => {
    btn.addEventListener("click", () => {
      const view = btn.dataset.view;
      if (view === "import") {
        importModal.hidden = false;
        return;
      }
      document.querySelectorAll(".nav-item").forEach((n) => n.classList.remove("active"));
      btn.classList.add("active");
      state.view = view;
      settingsPanel.hidden = view !== "settings";
      quranView.hidden = view !== "quran";
      const isQuran = view === "quran";
      updatePlayUI();
      document.querySelector(".view-header").hidden = isQuran;
      document.querySelector(".track-list-wrap").hidden = isQuran || view === "settings";
      viewHeading.textContent = btn.textContent.trim();
      if (view === "search") searchInput.focus();
      if (isQuran) {
        loadQuran();
        updateVerseHighlight(true);
        followPlayback();
      } else {
        renderPlaylist();
      }
    });
  });

  document.querySelectorAll(".filter-chips .chip").forEach((chip) => {
    chip.addEventListener("click", () => {
      document.querySelectorAll(".filter-chips .chip").forEach((c) => c.classList.remove("active"));
      chip.classList.add("active");
      state.filter = chip.dataset.filter;
      renderPlaylist();
    });
  });

  searchInput.addEventListener("input", () => {
    state.search = searchInput.value;
    renderPlaylist();
  });

  // Menus & Stage actions
  qualityBtn.addEventListener("click", (e) => {
    e.stopPropagation();
    speedMenu.hidden = true;
    qualityMenu.hidden = !qualityMenu.hidden;
  });
  speedBtn.addEventListener("click", (e) => {
    e.stopPropagation();
    qualityMenu.hidden = true;
    speedMenu.hidden = !speedMenu.hidden;
  });
  speedMenu.querySelectorAll(".menu-option").forEach((b) => {
    b.addEventListener("click", () => {
      const rate = Number(b.dataset.speed);
      media.defaultPlaybackRate = rate;
      media.playbackRate = rate;
      speedBtnLabel.textContent = `${rate}x`;
      speedMenu.querySelectorAll(".menu-option").forEach((x) => x.classList.remove("active"));
      b.classList.add("active");
      speedMenu.hidden = true;
    });
  });
  document.addEventListener("click", (e) => {
    if (!qualityWrap.contains(e.target)) qualityMenu.hidden = true;
    if (!speedWrap.contains(e.target)) speedMenu.hidden = true;
  });

  pipBtn.addEventListener("click", () => {
    if (document.pictureInPictureElement) document.exitPictureInPicture().catch(() => {});
    else media.requestPictureInPicture().catch(() => {});
  });
  fullscreenBtn.addEventListener("click", () => {
    if (!document.fullscreenElement) videoStage.requestFullscreen().catch(() => {});
    else document.exitFullscreen().catch(() => {});
  });
  collapseVideoBtn.addEventListener("click", () => {
    videoStageWrap.hidden = true;
  });
  toggleRightBtn.addEventListener("click", () => {
    appFrame.classList.toggle("hide-right");
  });

  // Settings viz toggle
  document.querySelectorAll(".viz-toggle .chip").forEach((btn) => {
    btn.addEventListener("click", () => {
      document.querySelectorAll(".viz-toggle .chip").forEach((c) => c.classList.remove("active"));
      btn.classList.add("active");
      state.vizMode = btn.dataset.viz;
    });
  });

  // PC file picking & rescan
  pickFilesBtn.addEventListener("click", async () => {
    try {
      const res = await fetch("/api/pick-files");
      if (res.ok) {
        const picked = await res.json();
        if (Array.isArray(picked) && picked.length > 0) {
          const existing = new Set(state.playlist.map((t) => t.src));
          let firstNew = -1;
          picked.forEach((item) => {
            if (!existing.has(item.src)) {
              state.playlist.push(item);
              if (firstNew === -1) firstNew = state.playlist.length - 1;
            }
          });
          renderPlaylist();
          if (firstNew !== -1) loadTrack(firstNew, true);
          showToast(`Imported ${picked.length} PC file(s)`);
          return;
        }
      }
    } catch {}
    fileInput.click();
  });

  fileInput.addEventListener("change", () => {
    addBrowserFiles(fileInput.files);
    fileInput.value = "";
  });

  rescanBtn.addEventListener("click", () => loadServerLibrary(true));
  settingsRescanBtn.addEventListener("click", () => loadServerLibrary(true));

  ["dragenter", "dragover"].forEach((ev) => {
    dropZone.addEventListener(ev, (e) => { e.preventDefault(); dropZone.classList.add("drag-over"); });
  });
  ["dragleave", "drop"].forEach((ev) => {
    dropZone.addEventListener(ev, (e) => { e.preventDefault(); dropZone.classList.remove("drag-over"); });
  });
  dropZone.addEventListener("drop", (e) => addBrowserFiles(e.dataTransfer.files));

  // Import Modal
  [openImportModalBtn, emptyImportBtn].forEach((btn) =>
    btn.addEventListener("click", () => { importModal.hidden = false; })
  );
  [closeImportModal, cancelImportModal].forEach((btn) =>
    btn.addEventListener("click", () => { importModal.hidden = true; })
  );

  document.querySelectorAll(".import-tabs .chip").forEach((tab) => {
    tab.addEventListener("click", () => {
      document.querySelectorAll(".import-tabs .chip").forEach((t) => t.classList.remove("active"));
      tab.classList.add("active");
      state.importTab = tab.dataset.importTab;
      document.getElementById("tabYoutube").hidden = state.importTab !== "youtube";
      document.getElementById("tabGoogle").hidden = state.importTab !== "google";
      document.getElementById("tabMulti").hidden = state.importTab !== "multi";
    });
  });

  async function openSearch(provider, fallback) {
    const q = document.getElementById("ytSearchQuery").value.trim() || fallback;
    const params = new URLSearchParams({ provider, q });
    try {
      const response = await fetch(`/api/search?${params}`, { method: "POST" });
      if (response.ok) return;
    } catch {}
    showToast("Could not open the search in your browser");
  }

  document.getElementById("openYtSearchBtn").addEventListener("click", () =>
    openSearch("youtube", "chill vibes music")
  );
  document.getElementById("openGoogleSearchBtn").addEventListener("click", () =>
    openSearch("google", "mp3 song download")
  );

  async function streamId(urls) {
    // Keep signed URLs and access tokens out of the saved favorites file.
    const bytes = new TextEncoder().encode(JSON.stringify(urls));
    const hash = await crypto.subtle.digest("SHA-256", bytes);
    return "stream-" + btoa(String.fromCharCode(...new Uint8Array(hash)));
  }

  importForm.addEventListener("submit", async (e) => {
    e.preventDefault();
    if (state.importTab === "youtube") {
      const ok = await importYouTubeUrl(document.getElementById("ytUrlInput").value.trim());
      if (ok) { importForm.reset(); importModal.hidden = true; }
    } else if (state.importTab === "google") {
      const rawUrl = document.getElementById("googleUrlInput").value.trim();
      if (!rawUrl) { showToast("Enter a Google Drive or media URL"); return; }
      const src = normalizeGoogleUrl(rawUrl);
      const title = document.getElementById("googleTitleInput").value.trim() || "Google / Web Media";
      const kind = document.getElementById("googleKindSelect").value;
      state.playlist.push({
        id: await streamId([src]),
        title,
        artist: rawUrl.includes("drive.google.com") ? "Google Drive" : "Web Stream",
        kind,
        streamType: /\.m3u8/i.test(src) ? "hls" : "single",
        src,
        sourceLabel: "Google / Web",
      });
      renderPlaylist();
      loadTrack(state.playlist.length - 1, true);
      importForm.reset();
      importModal.hidden = true;
      showToast("Added from Google / Web URL");
    } else {
      const title = document.getElementById("mqTitleInput").value.trim() || "Multi-Quality Video";
      const sources = [];
      [["1080p", "mq1080"], ["720p", "mq720"], ["480p", "mq480"]].forEach(([label, id]) => {
        const v = document.getElementById(id).value.trim();
        if (v) sources.push({ label, src: v, meta: "URL" });
      });
      if (!sources.length) { showToast("Add at least one quality URL"); return; }
      state.playlist.push({
        id: await streamId(sources.map((source) => source.src)),
        title,
        artist: `Multi-Quality (${sources.map((s) => s.label).join("/")})`,
        kind: "video",
        streamType: "multi",
        sources,
        badge: `${sources.length} Qualities`,
        sourceLabel: "Multi-Quality",
      });
      renderPlaylist();
      loadTrack(state.playlist.length - 1, true);
      importForm.reset();
      importModal.hidden = true;
    }
  });

  // Keyboard shortcuts
  document.addEventListener("keydown", (e) => {
    if (tafsirDialog.open || e.target === openTafsir) return;
    if (["INPUT", "TEXTAREA", "SELECT"].includes(document.activeElement?.tagName)) return;
    if (e.code === "Space") { e.preventDefault(); togglePlay(); }
    else if (e.key === "ArrowRight") media.currentTime = Math.min(media.duration || 0, media.currentTime + 5);
    else if (e.key === "ArrowLeft") media.currentTime = Math.max(0, media.currentTime - 5);
    else if (e.key.toLowerCase() === "m") muteBtn.click();
  });

  renderPlaylist();
  loadTrack(0, false);
  loadFavorites();
  loadServerLibrary(false);
})();
