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
    return state.playlist[state.currentIndex] || null;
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

  function loadTrack(index, autoPlay = false) {
    if (index < 0 || index >= state.playlist.length) return;
    state.currentIndex = index;
    const track = state.playlist[index];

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

    if (track.streamType === "hls" && window.Hls && window.Hls.isSupported()) {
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
    const playing = !media.paused && !media.ended;
    playPauseBtn.textContent = playing ? "⏸" : "▶";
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
    const track = getCurrentTrack();
    if (!track) return;
    if (track.streamType === "youtube") {
      showToast("Use YouTube player controls in the video stage");
      return;
    }
    initVisualizer();
    if (state.hlsFailed || media.error) loadTrack(state.currentIndex, true);
    else if (media.paused || media.ended) playMedia();
    else media.pause();
  }

  function playNext(fromEnded = false) {
    if (!state.playlist.length) return;
    if (fromEnded && state.repeat === "one") {
      media.currentTime = 0;
      playMedia();
      return;
    }
    let nextIdx;
    if (state.shuffle && state.playlist.length > 1) {
      do {
        nextIdx = Math.floor(Math.random() * state.playlist.length);
      } while (nextIdx === state.currentIndex);
    } else {
      nextIdx = state.currentIndex + 1;
      if (nextIdx >= state.playlist.length) {
        if (fromEnded && state.repeat === "off") return;
        nextIdx = 0;
      }
    }
    loadTrack(nextIdx, true);
  }

  function playPrev() {
    if (!state.playlist.length) return;
    if (media.currentTime > 3) {
      media.currentTime = 0;
      return;
    }
    const prevIdx = (state.currentIndex - 1 + state.playlist.length) % state.playlist.length;
    loadTrack(prevIdx, true);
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
      row.className = `track-row${idx === state.currentIndex ? " active" : ""}`;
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
        <div class="row-play-dot">${idx === state.currentIndex ? "⏸" : "▶"}</div>
      `;
      row.addEventListener("click", () => loadTrack(idx, true));
      playlistList.appendChild(row);
    });
  }

  function renderNextUp() {
    nextUpList.innerHTML = "";
    if (state.playlist.length <= 1) return;
    for (let offset = 1; offset <= Math.min(4, state.playlist.length - 1); offset++) {
      const idx = (state.currentIndex + offset) % state.playlist.length;
      const item = state.playlist[idx];
      const el = document.createElement("div");
      el.className = "next-item";
      el.innerHTML = `
        <div class="next-thumb">${item.cover ? `<img src="${escapeHtml(item.cover)}" alt="" />` : "♫"}</div>
        <div class="next-text">
          <div>${escapeHtml(item.title)}</div>
          <span>${escapeHtml(item.artist || item.sourceLabel || "")}</span>
        </div>
      `;
      el.addEventListener("click", () => loadTrack(idx, true));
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
    if (media.error.code !== 1) showToast(messages[media.error.code] || "Playback failed");
  });
  media.addEventListener("play", () => { initVisualizer(); updatePlayUI(); renderPlaylist(); });
  media.addEventListener("pause", () => { updatePlayUI(); renderPlaylist(); });
  media.addEventListener("ended", () => { updatePlayUI(); playNext(true); });

  media.addEventListener("timeupdate", () => {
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

  // ---------- Quran Reader UI ----------
  // UI preview data only. Quran API integration is intentionally kept separate.
  const surahs = [
    { number: 1, name: "الفاتحة", english: "Al-Fatihah", type: "مكية", verses: 7 },
    { number: 2, name: "البقرة", english: "Al-Baqarah", type: "مدنية", verses: 286 },
    { number: 3, name: "آل عمران", english: "Ali 'Imran", type: "مدنية", verses: 200 },
    { number: 4, name: "النساء", english: "An-Nisa", type: "مدنية", verses: 176 },
    { number: 5, name: "المائدة", english: "Al-Ma'idah", type: "مدنية", verses: 120 },
    { number: 6, name: "الأنعام", english: "Al-An'am", type: "مكية", verses: 165 },
    { number: 7, name: "الأعراف", english: "Al-A'raf", type: "مكية", verses: 206 },
    { number: 8, name: "الأنفال", english: "Al-Anfal", type: "مدنية", verses: 75 },
    { number: 9, name: "التوبة", english: "At-Tawbah", type: "مدنية", verses: 129 },
    { number: 10, name: "يونس", english: "Yunus", type: "مكية", verses: 109 }
  ];

  const alFatihah = [
    "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ",
    "الْحَمْدُ لِلَّهِ رَبِّ الْعَالَمِينَ",
    "الرَّحْمَٰنِ الرَّحِيمِ",
    "مَالِكِ يَوْمِ الدِّينِ",
    "إِيَّاكَ نَعْبُدُ وَإِيَّاكَ نَسْتَعِينُ",
    "اهْدِنَا الصِّرَاطَ الْمُسْتَقِيمَ",
    "صِرَاطَ الَّذِينَ أَنْعَمْتَ عَلَيْهِمْ غَيْرِ الْمَغْضُوبِ عَلَيْهِمْ وَلَا الضَّالِّينَ"
  ];

  function renderSurahList() {
    const query = (quranSearchInput?.value || "").trim().toLowerCase();
    const filtered = surahs.filter(s =>
      s.name.includes(query) || s.english.toLowerCase().includes(query) || String(s.number) === query
    );
    surahCount.textContent = filtered.length;
    surahList.innerHTML = "";
    filtered.forEach(surah => {
      const button = document.createElement("button");
      button.type = "button";
      button.className = `surah-item${surah.number === state.selectedSurah ? " active" : ""}`;
      button.setAttribute("role", "option");
      button.setAttribute("aria-selected", String(surah.number === state.selectedSurah));
      button.innerHTML = `
        <span class="surah-number">${surah.number}</span>
        <span class="surah-item-text"><strong>${escapeHtml(surah.name)}</strong><small>${escapeHtml(surah.english)} • ${surah.verses} آية</small></span>
        <span class="surah-item-ar">${surah.type === "مكية" ? "م" : "د"}</span>`;
      button.addEventListener("click", () => selectSurah(surah.number));
      surahList.appendChild(button);
    });
    if (!filtered.length) {
      surahList.innerHTML = '<div class="quran-empty">لا توجد سورة مطابقة للبحث</div>';
    }
  }

  function selectSurah(number) {
    const surah = surahs.find(item => item.number === number);
    if (!surah) return;
    state.selectedSurah = number;
    selectedSurahName.textContent = surah.name;
    selectedSurahNumber.textContent = `السورة ${number}`;
    selectedSurahMeta.textContent = `${surah.type} • ${surah.verses} آية`;
    readerProgress.textContent = `${number} / ١١٤`;
    renderSurahList();

    if (number === 1) {
      ayahList.innerHTML = alFatihah.map((ayah, index) =>
        `<span class="ayah">${escapeHtml(ayah)}<span class="ayah-number">${index + 1}</span></span>`
      ).join(" ");
    } else {
      ayahList.innerHTML = `<div class="quran-empty">واجهة القراءة جاهزة.<br>سيتم تحميل آيات سورة ${escapeHtml(surah.name)} عند ربط خدمة القرآن.</div>`;
    }
    prevSurahBtn.disabled = number === 1;
    nextSurahBtn.disabled = number === 10;
    prevSurahBtn.style.opacity = number === 1 ? ".45" : "1";
    nextSurahBtn.style.opacity = number === 10 ? ".45" : "1";
  }

  quranSearchInput?.addEventListener("input", renderSurahList);
  prevSurahBtn?.addEventListener("click", () => selectSurah(Math.max(1, state.selectedSurah - 1)));
  nextSurahBtn?.addEventListener("click", () => selectSurah(Math.min(10, state.selectedSurah + 1)));
  renderSurahList();
  selectSurah(1);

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
      document.querySelector(".view-header").hidden = isQuran;
      document.querySelector(".track-list-wrap").hidden = isQuran || view === "settings";
      viewHeading.textContent = btn.textContent.trim();
      if (view === "search") searchInput.focus();
      if (isQuran) {
        renderSurahList();
        selectSurah(state.selectedSurah);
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
