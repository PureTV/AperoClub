const COLORS = [
  { id: "RED", hex: "#c81d25" },
  { id: "BLUE", hex: "#1e78c8" },
  { id: "GREEN", hex: "#169c65" },
  { id: "YELLOW", hex: "#e6b325" },
  { id: "PURPLE", hex: "#8e35b8" },
  { id: "WHITE", hex: "#f0e9dc" }
];
const COLOR_FR = {
  RED: "Rouge",
  BLUE: "Bleu",
  GREEN: "Vert",
  YELLOW: "Jaune",
  PURPLE: "Violet",
  WHITE: "Blanc"
};
const COLOR_HEX = Object.fromEntries(COLORS.map((c) => [c.id, c.hex]));
const AVATARS = [
  "avatar_1", "avatar_2", "avatar_3", "avatar_4", "avatar_5", "avatar_6",
  "avatar_7", "avatar_8", "avatar_9", "avatar_10", "avatar_11"
];

const _selfieCache = {};
function playerAvatarSrc(p) {
  if (p && p.selfieBase64) {
    if (p.id) _selfieCache[p.id] = p.selfieBase64;
    return p.selfieBase64;
  }
  if (p && p.id && _selfieCache[p.id]) return _selfieCache[p.id];
  const id = p && p.avatar && p.avatar.startsWith("avatar_") ? p.avatar : "avatar_1";
  return `/tv/tex/${id}.jpg?v=5.8`;
}

let ws = null;
const demoPid = new URLSearchParams(location.search).get("demoPid");
let myPlayerId = demoPid || localStorage.getItem("partytv_pid") || null;
let savedColorLs = "RED";
let savedAvatarLs = "avatar_1";
let savedSelfieLs = null;
try {
  savedColorLs = localStorage.getItem("partytv_color") || "RED";
  savedAvatarLs = localStorage.getItem("partytv_avatar") || "avatar_1";
  savedSelfieLs = localStorage.getItem("partytv_selfie") || null;
} catch (_) {}
let selectedColor = savedColorLs;
let selectedAvatar = savedAvatarLs;
let selfieBase64 = savedSelfieLs;
let isHost = false;
let isEditingProfile = false;
window._isEditingProfile = () => isEditingProfile;
let currentLobbyPlayers = [];
let diceAnimTimer = null;
let mobileSfxEnabled = true;
let mobileSfxVolume = 0.28;
let lastTurnAlertSig = "";
let lastDrinkAlertSig = "";
let lastChoiceAlertSig = "";

function vibe(pattern) {
  if (navigator.vibrate) {
    try { navigator.vibrate(pattern); } catch (_) {}
  }
}

const mobileSfxCache = new Map();
function playMobileSfx(name, vol = 0.45) {
  if (!mobileSfxEnabled) return;
  try {
    let base = mobileSfxCache.get(name);
    if (!base) {
      base = new Audio(`/tv/sfx/${name}.wav`);
      base.preload = "auto";
      mobileSfxCache.set(name, base);
    }
    const a = base.cloneNode();
    a.volume = Math.max(0, Math.min(1, vol * (mobileSfxVolume / 0.45)));
    a.play().catch(() => {});
  } catch (_) {}
}

function syncAudioControls(sfxOn, musicOn, sfxVol, musicVol) {
  if (typeof sfxOn === "boolean") mobileSfxEnabled = sfxOn;
  if (typeof sfxVol === "number") {
    mobileSfxVolume = sfxVol * 0.6;
    const pct = Math.round(sfxVol * 100);
    if ($("slider-sfx")) $("slider-sfx").value = String(pct);
    if ($("val-sfx")) $("val-sfx").textContent = `${pct} %`;
  }
  if (typeof musicVol === "number") {
    const pct = Math.round(musicVol * 100);
    if ($("slider-music")) $("slider-music").value = String(pct);
    if ($("val-music")) $("val-music").textContent = `${pct} %`;
  }
}

const $ = (id) => document.getElementById(id);

function initPickers() {
  const cp = $("color-picker");
  if (cp) COLORS.forEach((c) => {
    const btn = document.createElement("div");
    btn.className = "color-dot" + (c.id === selectedColor ? " selected" : "");
    btn.style.background = c.hex;
    btn.dataset.color = c.id;
    btn.onclick = () => {
      if (btn.classList.contains("taken")) return;
      selectedColor = c.id;
      try { localStorage.setItem("partytv_color", c.id); } catch (_) {}
      document.querySelectorAll(".color-dot").forEach((d) => d.classList.remove("selected"));
      btn.classList.add("selected");
    };
    cp.appendChild(btn);
  });

  const ep = $("avatar-picker");
  $("selfie-preview").innerHTML = selfieBase64
    ? `<img src="${selfieBase64}" />`
    : `<img src="/tv/tex/${selectedAvatar}.jpg?v=5.8" />`;
  AVATARS.forEach((av) => {
    const btn = document.createElement("button");
    btn.type = "button";
    btn.className = "emoji-btn" + (!selfieBase64 && av === selectedAvatar ? " selected" : "");
    btn.style.padding = "0";
    btn.style.overflow = "hidden";
    btn.innerHTML = `<img src="/tv/tex/${av}.jpg?v=5.8" style="width:100%;height:100%;object-fit:cover;border-radius:10px" />`;
    btn.onclick = () => {
      selectedAvatar = av;
      selfieBase64 = null;
      try {
        localStorage.setItem("partytv_avatar", av);
        localStorage.removeItem("partytv_selfie");
      } catch (_) {}
      $("selfie-preview").innerHTML = `<img src="/tv/tex/${av}.jpg?v=5.8" />`;
      document.querySelectorAll(".emoji-btn").forEach((b) => b.classList.remove("selected"));
      btn.classList.add("selected");
    };
    ep.appendChild(btn);
  });

  let cropImg = null;
  let cropZoom = 1;
  let cropX = 0;
  let cropY = 0;
  let dragging = false;
  let lastX = 0;
  let lastY = 0;

  function drawCropPreview() {
    if (!cropImg) return;
    const canvas = $("crop-canvas");
    const S = canvas.width;
    const ctx = canvas.getContext("2d");
    ctx.clearRect(0, 0, S, S);
    const scale = Math.max(S / cropImg.width, S / cropImg.height) * cropZoom;
    const w = cropImg.width * scale;
    const h = cropImg.height * scale;
    const dx = (S - w) / 2 + cropX;
    const dy = (S - h) / 2 + cropY;
    ctx.drawImage(cropImg, dx, dy, w, h);
  }

  const vp = $("crop-viewport");
  if (vp) {
    vp.onpointerdown = (e) => {
      dragging = true;
      lastX = e.clientX;
      lastY = e.clientY;
      vp.setPointerCapture(e.pointerId);
    };
    vp.onpointermove = (e) => {
      if (!dragging) return;
      cropX += e.clientX - lastX;
      cropY += e.clientY - lastY;
      lastX = e.clientX;
      lastY = e.clientY;
      drawCropPreview();
    };
    vp.onpointerup = () => { dragging = false; };
  }

  if ($("crop-zoom")) $("crop-zoom").oninput = (e) => {
    cropZoom = parseFloat(e.target.value);
    drawCropPreview();
  };
  if ($("btn-crop-cancel")) $("btn-crop-cancel").onclick = () => {
    $("selfie-modal")?.classList.add("hidden");
  };
  if ($("btn-crop-save")) $("btn-crop-save").onclick = () => {
    const out = document.createElement("canvas");
    out.width = 256;
    out.height = 256;
    out.getContext("2d").drawImage($("crop-canvas"), 0, 0, 256, 256);
    selfieBase64 = out.toDataURL("image/jpeg", 0.80);
    try { localStorage.setItem("partytv_selfie", selfieBase64); } catch (_) {}
    $("selfie-preview").innerHTML = `<img src="${selfieBase64}" />`;
    document.querySelectorAll(".emoji-btn").forEach((b) => b.classList.remove("selected"));
    $("selfie-modal")?.classList.add("hidden");
  };

  if ($("input-selfie")) $("input-selfie").onchange = (ev) => {
    const file = ev.target.files && ev.target.files[0];
    ev.target.value = "";
    if (!file) return;
    const openCrop = (src, revokeUrl) => {
      const img = new Image();
      img.onload = () => {
        if (revokeUrl) URL.revokeObjectURL(revokeUrl);
        if (!$("selfie-modal") || !$("crop-canvas")) {
          const S = 256;
          const out = document.createElement("canvas");
          out.width = S;
          out.height = S;
          const ctx = out.getContext("2d");
          const scale = Math.max(S / img.width, S / img.height);
          const w = img.width * scale;
          const h = img.height * scale;
          ctx.drawImage(img, (S - w) / 2, (S - h) / 2, w, h);
          selfieBase64 = out.toDataURL("image/jpeg", 0.80);
          if ($("selfie-preview")) $("selfie-preview").innerHTML = `<img src="${selfieBase64}" />`;
          document.querySelectorAll(".emoji-btn").forEach((b) => b.classList.remove("selected"));
          return;
        }
        cropImg = img;
        cropZoom = 1;
        cropX = 0;
        cropY = 0;
        $("crop-zoom").value = "1";
        $("selfie-modal").classList.remove("hidden");
        drawCropPreview();
      };
      img.onerror = () => {
        if (revokeUrl) URL.revokeObjectURL(revokeUrl);
      };
      img.src = src;
    };
    if (typeof URL !== "undefined" && URL.createObjectURL) {
      const objUrl = URL.createObjectURL(file);
      openCrop(objUrl, objUrl);
    } else {
      const reader = new FileReader();
      reader.onload = (e) => openCrop(e.target.result, null);
      reader.readAsDataURL(file);
    }
  };
}

let lastWsMsgAt = Date.now();
let wsWatchdogStarted = false;

function connectWs() {
  if (ws && (ws.readyState === WebSocket.OPEN || ws.readyState === WebSocket.CONNECTING)) return;
  const proto = location.protocol === "https:" ? "wss:" : "ws:";
  ws = new WebSocket(`${proto}//${location.host}/ws`);
  if (!wsWatchdogStarted) {
    wsWatchdogStarted = true;
    setInterval(() => {
      if (ws && ws.readyState === WebSocket.OPEN) {
        if (Date.now() - lastWsMsgAt > 30000) {
          try { ws.close(); } catch {}
        } else {
          try { ws.send(JSON.stringify({ type: "ping" })); } catch {}
        }
      }
    }, 10000);
  }
  ws.onopen = () => {
    lastWsMsgAt = Date.now();
    if ($("conn-text")) $("conn-text").textContent = "Connecté";
    if ($("conn-badge")) $("conn-badge").classList.add("ok");
    if ($("be-conn-text")) $("be-conn-text").textContent = "Connecté";
    if ($("be-conn-badge")) $("be-conn-badge").classList.add("ok");
    const savedPid = myPlayerId || localStorage.getItem("partytv_pid");
    const savedName = localStorage.getItem("partytv_name");
    if (demoPid) {
      send({ type: "join", playerId: demoPid, ...(demoPid === "p1" ? { name: "Alex" } : {}) });
    } else if (savedPid) {
      send({
        type: "join",
        playerId: savedPid,
        name: savedName || $("input-name")?.value?.trim() || "Joueur",
        color: selectedColor || undefined,
        avatar: selectedAvatar || undefined,
        selfieBase64: selfieBase64 || undefined
      });
    }
  };
  ws.onclose = () => {
    if ($("conn-text")) $("conn-text").textContent = "Reconnexion...";
    if ($("conn-badge")) $("conn-badge").classList.remove("ok");
    if ($("be-conn-text")) $("be-conn-text").textContent = "Reconnexion...";
    if ($("be-conn-badge")) $("be-conn-badge").classList.remove("ok");
    setTimeout(connectWs, 1000);
  };
  ws.onerror = () => {
    try { ws.close(); } catch {}
  };
  ws.onmessage = (ev) => {
    lastWsMsgAt = Date.now();
    const data = JSON.parse(ev.data);
    if (data.type === "lobby_state") (window.handleLobbyState || handleLobbyState)(data);
    if (data.type === "game_state") (window.handleGameState || handleGameState)(data);
    if (data.type === "poker_state") (window.handlePokerState || handlePokerState)(data);
    if (data.type === "undercover_state") (window.handleUndercoverState || handleUndercoverState)(data);
    if (data.type === "solo_state") (window.handleSoloState || handleSoloState)(data);
    if (data.type === "soif_state") (window.handleSoifState || handleSoifState)(data.payload);
    if (data.type === "casse_state" && window.handleCasseState) window.handleCasseState(data);
    if (data.type === "blindtest_state" && window.handleBlindTestState) window.handleBlindTestState(data);
    if (data.type === "sans_gene_state" && window.handleSansGeneState) window.handleSansGeneState(data);
    if (data.type === "picasso_state" && window.handlePicassoState) window.handlePicassoState(data);
    if (data.type === "dix_cord_state" && window.handleDixCordState) window.handleDixCordState(data);
    if (data.type === "bancal_state") {
      window._lastBancalState = data;
      if (window.handleBancalState) window.handleBancalState(data);
    }
    if (data.type === "mieux_avant_state") {
      window._lastMieuxAvantState = data;
      if (window.handleMieuxAvantState) window.handleMieuxAvantState(data);
    }
    if (data.type === "bancal_attack_incoming" && window.BancalUI?.onAttackIncoming) {
      window.BancalUI.onAttackIncoming(data);
    }
    if (data.type === "rules_state" && window.handleRulesState) window.handleRulesState(data);
  };
}

let _screenWakeLock = null;
async function requestScreenWakeLock() {
  try {
    if ("wakeLock" in navigator && !document.hidden && !_screenWakeLock) {
      _screenWakeLock = await navigator.wakeLock.request("screen");
      _screenWakeLock.addEventListener("release", () => { _screenWakeLock = null; });
    }
  } catch (_) {}
}
document.addEventListener("pointerdown", () => { requestScreenWakeLock(); }, { passive: true });

function onPageWake() {
  if (document.hidden) return;
  requestScreenWakeLock();
  if (!ws || (ws.readyState !== WebSocket.OPEN && ws.readyState !== WebSocket.CONNECTING)) {
    connectWs();
  } else if (ws.readyState === WebSocket.OPEN && Date.now() - lastWsMsgAt > 4000) {
    try { ws.close(); } catch {}
    connectWs();
  } else if (myPlayerId && ws.readyState === WebSocket.OPEN) {
    const savedName = localStorage.getItem("partytv_name") || $("input-name")?.value?.trim();
    send({
      type: "join",
      playerId: myPlayerId,
      name: savedName || undefined,
      color: selectedColor || undefined,
      avatar: selectedAvatar || undefined,
      selfieBase64: selfieBase64 || undefined
    });
  }
}

document.addEventListener("visibilitychange", onPageWake);
window.addEventListener("pageshow", onPageWake);
window.addEventListener("online", onPageWake);

// Fallback polling every 1.5s to guarantee phone UI stays synced even if WebSocket is throttled
setInterval(async () => {
  try {
    const rSoif = await fetch("/api/soif/state");
    if (rSoif.ok) {
      const sData = await rSoif.json();
      if (sData && sData.type === "soif_state" && sData.payload) {
        handleSoifState(sData.payload);
        return;
      }
    }
  } catch (_) {}
  const pid = myPlayerId || localStorage.getItem("partytv_pid");
  if (!pid) return;
  try {
    const rRules = await fetch("/api/rules/state");
    if (rRules.ok) {
      const rData = await rRules.json();
      if (rData && rData.type === "rules_state" && rData.activeOnTv && window.handleRulesState) {
        window.handleRulesState(rData);
      }
    }
  } catch (_) {}
  try {
    const rPic = await fetch(`/api/picasso/state?pid=${encodeURIComponent(pid)}`);
    if (rPic.ok) {
      const pData = await rPic.json();
      if (pData && pData.type === "picasso_state" && window.handlePicassoState) {
        window.handlePicassoState(pData);
        return;
      }
    }
  } catch (_) {}
  try {
    const rDc = await fetch(`/api/dixcord/state?pid=${encodeURIComponent(pid)}`);
    if (rDc.ok) {
      const dcData = await rDc.json();
      if (dcData && dcData.type === "dix_cord_state" && window.handleDixCordState) {
        window.handleDixCordState(dcData);
        return;
      }
    }
  } catch (_) {}
  try {
    const rBc = await fetch(`/api/bancal/state?pid=${encodeURIComponent(pid)}`);
    if (rBc.ok) {
      const bcData = await rBc.json();
      if (bcData && bcData.type === "bancal_state" && window.handleBancalState) {
        window.handleBancalState(bcData);
        return;
      }
    }
  } catch (_) {}
  try {
    const r = await fetch("/api/drunkopoly/state");
    if (!r.ok) return;
    const data = await r.json();
    if (data && data.type === "game_state" && data.players?.some((p) => p.player?.id === pid)) {
      handleGameState(data);
    }
  } catch (_) {}
}, 1500);

function send(obj) {
  if (ws && ws.readyState === WebSocket.OPEN) {
    const payload = (!obj.playerId && myPlayerId) ? { ...obj, playerId: myPlayerId } : obj;
    ws.send(JSON.stringify(payload));
  }
}

const GAME_BODY_MODES = {
  "screen-poker": "poker-saloon-mode",
  "screen-undercover": "uc-noir-mode",
  "screen-solo": "solo-neon-mode",
  "screen-casse": "casse-heist-mode"
};

function showScreen(id) {
  const nextMode = GAME_BODY_MODES[id] || null;
  Object.values(GAME_BODY_MODES).forEach((cls) => {
    document.body.classList.toggle(cls, cls === nextMode);
  });
  document.querySelectorAll(".screen").forEach((s) => {
    s.classList.remove("active");
    s.classList.add("hidden");
  });
  const target = $(id);
  if (target) {
    target.classList.remove("hidden");
    target.classList.add("active");
  }
}

function syncUpdateControls(data) {
  const badge = $("ota-version-badge");
  const statusEl = $("ota-status-text");
  const progressWrap = $("ota-progress-wrap");
  const progressBar = $("ota-progress-bar");
  const btnCheck = $("btn-check-update");
  const btnInstall = $("btn-install-update");
  if (!badge || !statusEl || !btnCheck || !btnInstall) return;

  const cur = data.updateCurrentVersion || "0.1.2";
  const remote = data.updateRemoteVersion;
  const st = data.updateStatus || "IDLE";
  badge.textContent = remote ? `v${cur} → ${remote}` : `v${cur}`;

  const defaultMessages = {
    IDLE: "Vérifiez les nouvelles versions de l'application TV.",
    CHECKING: "Recherche de mise à jour sur GitHub...",
    AVAILABLE: `Nouvelle version ${remote || ""} disponible !`,
    UP_TO_DATE: `Vous utilisez déjà la dernière version (v${cur}).`,
    DOWNLOADING: `Téléchargement en cours (${data.updateProgress || 0} %)...`,
    READY_TO_INSTALL: "Téléchargement terminé. Confirmez l'installation sur la TV.",
    PERMISSION_REQUIRED: "Autorisez « Sources inconnues » sur la TV puis réessayez.",
    ERROR: "Impossible de vérifier la mise à jour."
  };
  statusEl.textContent = data.updateMessage || defaultMessages[st] || defaultMessages.IDLE;

  const isBusy = st === "CHECKING" || st === "DOWNLOADING";
  btnCheck.disabled = isBusy;
  btnCheck.textContent = isBusy ? "Vérification..." : "Vérifier les mises à jour";

  const canInstall = st === "AVAILABLE" || st === "READY_TO_INSTALL" || st === "PERMISSION_REQUIRED";
  btnInstall.classList.toggle("hidden", !canInstall);
  if (st === "READY_TO_INSTALL" || st === "PERMISSION_REQUIRED") {
    btnInstall.textContent = "Réessayer l'installation";
  } else {
    btnInstall.textContent = "Télécharger et installer";
  }

  if (progressWrap && progressBar) {
    const showProgress = st === "DOWNLOADING";
    progressWrap.classList.toggle("hidden", !showProgress);
    progressBar.style.width = `${Math.max(0, Math.min(100, data.updateProgress || 0))}%`;
  }
}

function handleLobbyState(data) {
  window.lastLobbyState = data;
  syncAudioControls(data.sfxEnabled, data.musicEnabled, data.sfxVolume, data.musicVolume);
  syncUpdateControls(data);
  currentSelectedGameId = data.selectedGameId || "drunkopoly";
  if (data.yourPlayerId && !demoPid) {
    myPlayerId = data.yourPlayerId;
    localStorage.setItem("partytv_pid", myPlayerId);
  }
  currentLobbyPlayers = data.players || [];
  document.querySelectorAll(".color-dot").forEach((d) => {
    const takenByOther = currentLobbyPlayers.some((p) => p.color === d.dataset.color && p.id !== myPlayerId);
    d.classList.toggle("taken", takenByOther);
  });

  const me = currentLobbyPlayers.find((p) => p.id === myPlayerId);
  const reclaimCard = document.getElementById("reclaim-card");
  const reclaimList = document.getElementById("reclaim-list");
  if (!me) {
    isEditingProfile = false;
    $("btn-host-settings").classList.add("hidden");
    $("btn-join").disabled = false;
    $("btn-join").textContent = "Rejoindre le salon";
    $("btn-cancel-edit").classList.add("hidden");
    let errEl = document.getElementById("join-error-banner");
    if (!errEl) {
      errEl = document.createElement("div");
      errEl.id = "join-error-banner";
      errEl.className = "card hidden";
      errEl.style.cssText = "border-color:#ef4444;background:rgba(239,68,68,0.14);color:#fecaca;font-size:13px;font-weight:700;margin-bottom:10px;";
      const joinSec = document.getElementById("screen-join");
      if (joinSec) joinSec.insertBefore(errEl, joinSec.children[1] || null);
    }
    if (errEl) {
      if (data.error) {
        errEl.textContent = data.error;
        errEl.classList.remove("hidden");
      } else {
        errEl.classList.add("hidden");
      }
    }
    if (reclaimCard && reclaimList) {
      const disconnectedHumans = data.phase === "IN_GAME"
        ? currentLobbyPlayers.filter((p) => !p.isBot && !p.connected)
        : [];
      reclaimCard.classList.toggle("hidden", disconnectedHumans.length === 0);
      reclaimList.innerHTML = "";
      disconnectedHumans.forEach((p) => {
        const b = document.createElement("button");
        b.type = "button";
        b.className = "btn btn-secondary";
        b.style.cssText = "display:flex;align-items:center;gap:10px;width:100%;justify-content:flex-start;text-align:left;padding:10px 12px;";
        b.innerHTML = `<img class="mini-av" src="${playerAvatarSrc(p)}" /><span style="flex:1"><strong>${p.name}</strong></span><span class="color-chip-dot" style="background:${COLOR_HEX[p.color] || "#fff"}"></span>`;
        b.onclick = () => {
          myPlayerId = p.id;
          window.myPlayerId = p.id;
          try {
            localStorage.setItem("partytv_pid", p.id);
            localStorage.setItem("partytv_name", p.name);
          } catch (_) {}
          send({ type: "reclaim_player", playerId: p.id });
        };
        reclaimList.appendChild(b);
      });
    }
    showScreen("screen-join");
    return;
  }
  if (reclaimCard) reclaimCard.classList.add("hidden");
  isHost = me.isHost;
  window.isHost = me.isHost;
  $("btn-host-settings").classList.toggle("hidden", !isHost);

  if (data.phase === "LOBBY") {
    if (isEditingProfile) {
      showScreen("screen-join");
      return;
    }
    $("topbar-brand").innerHTML = '<img src="/tv/tex/logo_apero_club.png?v=5.4" alt="Apéro Club" class="brand-logo-img" />';
    showScreen("screen-lobby");
    if (!$("lobby-player-banner")) {
      window.showScreen?.("screen-lobby");
      return;
    }
    $("lobby-player-banner").innerHTML = `<img class="mini-av" src="${playerAvatarSrc(me)}" /><strong>${me.name}</strong>${me.isHost ? ' <span class="role-pill">HÔTE</span>' : ""}<button id="btn-edit-profile" type="button" class="btn-edit-profile"><svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 20h9"/><path d="M16.5 3.5a2.121 2.121 0 0 1 3 3L7 19l-4 1 1-4L16.5 3.5z"/></svg>Modifier</button>`;
    $("btn-edit-profile").onclick = () => {
      isEditingProfile = true;
      $("input-name").value = me.name;
      selectedColor = me.color;
      selectedAvatar = me.avatar || "avatar_1";
      selfieBase64 = me.selfieBase64 || null;
      $("selfie-preview").innerHTML = `<img src="${playerAvatarSrc(me)}" />`;
      document.querySelectorAll(".color-dot").forEach((d) => d.classList.toggle("selected", d.dataset.color === selectedColor));
      document.querySelectorAll(".emoji-btn").forEach((b, i) => b.classList.toggle("selected", !selfieBase64 && AVATARS[i] === selectedAvatar));
      $("btn-join").disabled = false;
      $("btn-join").textContent = "Enregistrer";
      $("btn-cancel-edit").classList.remove("hidden");
      showScreen("screen-join");
    };
    $("host-controls").classList.toggle("hidden", !me.isHost);
    $("guest-wait").classList.toggle("hidden", me.isHost);
    $("lobby-count").textContent = data.players.length;
    $("lobby-players").innerHTML = data.players
      .map((p) => {
        const badge = p.isHost ? '<span class="role-pill">HÔTE</span>' : (p.isBot ? '<span class="role-pill bot">BOT</span>' : "");
        return `<div class="player-item"><span style="display:flex;align-items:center;gap:8px;"><img class="mini-av" src="${playerAvatarSrc(p)}" /><strong>${p.name}</strong>${badge}</span><span class="color-chip"><span class="color-chip-dot" style="background:${COLOR_HEX[p.color] || "#fff"}"></span>${COLOR_FR[p.color] || p.color}</span></div>`;
      })
      .join("");
  } else {
    // Active game view is managed by each game's state handler
  }
}

let drunkTilesCache = null;
function ensureDrunkTiles() {
  if (drunkTilesCache) return;
  drunkTilesCache = {};
  fetch("/api/drunkopoly/tiles")
    .then((r) => (r.ok ? r.json() : []))
    .then((list) => {
      if (Array.isArray(list)) {
        list.forEach((t) => {
          drunkTilesCache[t.index] = t.subtitle ? `${t.title} ${t.subtitle}`.trim() : t.title;
        });
      }
    })
    .catch(() => {});
}

function cleanFrPunct(str) {
  return String(str || "").replace(/\s+([!?:;»])/g, "\u00A0$1");
}

const MOBILE_TILE_ART = {
  0: "v2_corner_depart.jpg", 1: "v2_drink_pilsner.jpg", 2: "v2_drink_amber_ale.jpg", 3: "v2_tile_card.jpg",
  4: "v2_action_safe_water.jpg", 5: "v2_safe_mocktail.jpg", 6: "v2_drink_wine.jpg", 7: "v2_drink_mojito.jpg",
  8: "v2_action_home_lantern.jpg", 9: "v2_corner_aa.jpg", 10: "v2_drink_stout.jpg", 11: "v2_action_boots_back.jpg",
  12: "v2_action_dice_cup.jpg", 13: "v2_drink_old_fashioned.jpg", 14: "v2_tile_card_2.jpg", 15: "v2_tile_replay.jpg",
  16: "v2_drink_cider.jpg", 17: "v2_drink_cocktail_duo.jpg", 18: "v2_corner_bonne_descente.jpg", 19: "v2_drink_rose_wine.jpg",
  20: "v2_drink_gin_tonic.jpg", 21: "v2_drink_spritz.jpg", 22: "v2_tile_card_3.jpg", 23: "v2_drink_tequila.jpg",
  24: "v2_action_arrow_back.jpg", 25: "v2_action_rewind_clock.jpg", 26: "v2_action_arrow_fwd.jpg", 27: "v2_corner_bistro.jpg",
  28: "v2_drink_champagne.jpg", 29: "v2_tile_card_4.jpg", 30: "v2_safe_lemonade.jpg", 31: "v2_drink_sangria.jpg",
  32: "v2_drink_shots.jpg", 33: "v2_tile_swap.jpg", 34: "v2_action_compass_fwd.jpg", 35: "v2_drink_rum_punch.jpg"
};

function hideAllGamePanels() {
  ["screen-solo", "screen-poker", "screen-undercover", "solo-game-area"].forEach((id) => {
    document.getElementById(id)?.classList.add("hidden");
  });
}

function handleGameState(state) {
  hideAllGamePanels();
  ensureDrunkTiles();
  syncAudioControls(state.sfxEnabled, state.musicEnabled, state.sfxVolume, state.musicVolume);
  isEditingProfile = false;
  $("topbar-brand").innerHTML = '<img src="/tv/tex/logo_apero_club.png" alt="Apéro Club" class="brand-logo-img" />';
  showScreen("screen-game");
  const gameEl = document.getElementById("screen-game");
  if (gameEl) gameEl.style.display = "";
  const meState = state.players.find((ps) => ps.player.id === myPlayerId);
  isHost = !!(meState && meState.player.isHost);
  $("btn-host-settings").classList.toggle("hidden", !isHost);
  if (!meState) {
    $("game-header").innerHTML = `<strong>Mode Spectateur</strong>`;
    $("wait-area").classList.remove("hidden");
    $("wait-msg").textContent = "Partie en cours... Tu pourras jouer à la prochaine partie !";
    return;
  }

  const activePlayer = state.players[state.currentTurnIndex]?.player;
  const isMyTurn = activePlayer && activePlayer.id === myPlayerId;
  const myColHex = COLOR_HEX[meState.player.color] || "#f0cd70";
  const myColName = (COLOR_FR[meState.player.color] || meState.player.color).toUpperCase();
  const turnBadge = isMyTurn
    ? '<span class="drunk-turn-pill active">C\'est ton tour !</span>'
    : `<span class="drunk-turn-pill">Tour de ${activePlayer ? activePlayer.name : "..."}</span>`;
  $("game-header").innerHTML = `<div class="drunk-player-card-row"><img class="drunk-av" src="${playerAvatarSrc(meState.player)}" style="border-color:${myColHex};box-shadow:0 0 12px ${myColHex}" alt="" /><div class="drunk-player-meta"><strong>${meState.player.name.toUpperCase()} (${myColName})</strong>${turnBadge}</div></div>`;

  const posEl = $("drunk-my-pos-text");
  if (posEl) {
    const tileLabel = (drunkTilesCache && drunkTilesCache[meState.position]) || (meState.position === 0 ? "DÉPART" : `Case ${meState.position}`);
    posEl.textContent = `Case ${meState.position} - ${tileLabel}`;
  }
  const posThumb = $("drunk-my-pos-thumb");
  if (posThumb) {
    posThumb.src = `/tv/tex/${MOBILE_TILE_ART[meState.position] || "v2_corner_depart.jpg"}`;
  }
  $("host-game-footer").classList.toggle("hidden", !isHost);

  if (meState.aaTurnsLeft > 0) {
    $("aa-banner").textContent = `Alcooliques Anonymes : encore ${meState.aaTurnsLeft} ${meState.aaTurnsLeft > 1 ? "tours" : "tour"} !`;
    $("aa-banner").classList.remove("hidden");
  } else {
    $("aa-banner").classList.add("hidden");
  }

  if (state.drawnCard && state.cardRevealed) {
    const SUIT_FR = { HEARTS: "♥ Cœur", SPADES: "♠ Pique", DIAMONDS: "♦ Carreau", CLUBS: "♣ Trèfle" };
    const RANK_FR = { A: "As", R: "Roi", D: "Dame", V: "Valet" };
    const r = RANK_FR[state.drawnCard.rank] || state.drawnCard.rank;
    const s = SUIT_FR[state.drawnCard.suit] || state.drawnCard.suit;
    $("game-card-title").textContent = `${r} de ${s}`;
    $("game-card-rule").textContent = state.drawnCard.ruleText;
    $("game-card-box").classList.remove("hidden");
  } else {
    $("game-card-box").classList.add("hidden");
  }

  $("dice-area").classList.add("hidden");
  $("choice-area").classList.add("hidden");
  $("validation-area").classList.add("hidden");
  $("wait-area").classList.add("hidden");
  $("round-end-area").classList.add("hidden");

  if (state.phase === "WAITING_FOR_ROLL" && isMyTurn) {
    $("dice-area").classList.remove("hidden");
    $("drunk-die-tap")?.classList.remove("rolling");
    const sig = `roll|${state.roundNumber}|${state.currentTurnIndex}`;
    if (sig !== lastTurnAlertSig) {
      lastTurnAlertSig = sig;
      vibe([45, 50, 70]);
      playMobileSfx("player_join");
    }
  } else if (state.phase === "ROLLING_DICE" && isMyTurn) {
    $("dice-area").classList.remove("hidden");
    $("drunk-die-tap")?.classList.add("rolling");
    const dieImg = $("drunk-die-img");
    if (dieImg) dieImg.src = `/dice/dice_${state.lastDiceRoll || 1}.webp`;
  } else if (state.phase === "CHOICE_REQUIRED" && state.choicePrompt?.playerId === myPlayerId) {
    $("choice-area").classList.remove("hidden");
    $("choice-title").textContent = state.choicePrompt.title;
    const cSig = `choice|${state.roundNumber}|${state.currentTurnIndex}|${state.choicePrompt.title}`;
    if (cSig !== lastChoiceAlertSig) {
      lastChoiceAlertSig = cSig;
      vibe([50, 40, 50]);
      playMobileSfx("player_join");
    }
    $("choice-buttons").innerHTML = "";
    state.choicePrompt.options.forEach((opt) => {
      const ps = (state.players || []).find((p) => p.player.id === opt.id);
      const b = document.createElement("button");
      b.type = "button";
      if (ps) {
        b.className = "btn-player-choice";
        const colHex = COLOR_HEX[ps.player.color] || "#fff8ee";
        const colName = COLOR_FR[ps.player.color] || ps.player.color;
        b.innerHTML = `<img class="choice-av" src="${playerAvatarSrc(ps.player)}" style="border-color:${colHex}" alt="" /><span class="choice-meta"><strong>${ps.player.name}</strong><small>${colName}</small></span><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#f3d078" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round"><polyline points="9 18 15 12 9 6"/></svg>`;
      } else {
        b.className = "btn btn-secondary";
        b.textContent = opt.label;
      }
      b.onclick = () => {
        vibe(40);
        playMobileSfx("validate_ok");
        send({ type: "game_action", action: "choose", choice: opt.id });
      };
      $("choice-buttons").appendChild(b);
    });
  } else if (state.canValidateAction || (state.phase === "AWAITING_VALIDATIONS")) {
    const myVal = (state.validations || []).find((v) => v.playerId === myPlayerId && !v.validated);
    if (myVal || (state.canValidateAction && isMyTurn)) {
      $("validation-area").classList.remove("hidden");
      const msgText = myVal ? myVal.message : (state.actionText || state.tileTitle || state.statusBanner || "");
      $("validation-msg").textContent = cleanFrPunct(msgText);
      const valBtn = $("btn-validate");
      if (valBtn) {
        valBtn.textContent = /(bois|boire|coup|gorgée|verre|trinque)/i.test(msgText)
          ? "Santé, c'est bu !"
          : "C'est fait !";
      }
      const valBadge = $("validation-badge");
      if (valBadge) {
        valBadge.textContent = state.drawnCard ? "CARTE" : `CASE ${meState.position}`;
      }
      const valImg = $("validation-art-img");
      if (valImg) {
        let art = state.currentTile ? (MOBILE_TILE_ART[state.currentTile.index] || "v2_drink_pilsner.jpg") : "v2_drink_pilsner.jpg";
        if (state.drawnCard) {
          const suitMap = { HEARTS: "card_suit_hearts.jpg", SPADES: "card_suit_spades.jpg", DIAMONDS: "card_suit_diamonds.jpg", CLUBS: "card_suit_clubs.jpg" };
          art = suitMap[state.drawnCard.suit] || art;
        }
        valImg.src = `/tv/tex/${art}`;
      }
      $("game-card-box").classList.add("hidden");
      $("drunk-my-pos-card")?.classList.add("hidden");
      const dSig = `val|${state.roundNumber}|${state.currentTurnIndex}|${msgText}`;
      if (dSig !== lastDrinkAlertSig) {
        lastDrinkAlertSig = dSig;
        vibe([90, 60, 90]);
        playMobileSfx("glass_clink");
      }
    } else {
      $("wait-area").classList.remove("hidden");
      $("wait-msg").textContent = "En attente de validation des autres joueurs...";
    }
  } else if (state.phase === "ROUND_END") {
    $("round-end-area").classList.remove("hidden");
    $("btn-next-round").classList.toggle("hidden", !isHost);
  } else {
    $("wait-area").classList.remove("hidden");
    $("wait-msg").textContent = state.statusBanner || "Regarde la télé...";
  }

  // Always show live action feed only when not already showing validation card
  if (state.validations && state.validations.length > 0 && $("validation-area").classList.contains("hidden")) {
    $("action-feed").classList.remove("hidden");
    $("action-feed-title").textContent = cleanFrPunct(state.statusBanner || "Actions en cours");
    $("action-feed-list").innerHTML = state.validations
      .map((v) => {
        const ps = state.players.find((p) => p.player.id === v.playerId);
        const pName = ps ? ps.player.name : "Joueur";
        const icon = v.validated ? '<span class="val-check-m"></span>' : '<span class="val-dot-m"></span>';
        return `<div class="player-item"><span><strong>${pName}</strong> : ${cleanFrPunct(v.message)}</span>${icon}</div>`;
      })
      .join("");
  } else {
    $("action-feed").classList.add("hidden");
  }
}

$("btn-join").onclick = () => {
  const btn = $("btn-join");
  if (btn.disabled) return;
  const name = $("input-name").value.trim() || "Joueur";
  try {
    localStorage.setItem("partytv_name", name);
    localStorage.setItem("partytv_color", selectedColor);
    localStorage.setItem("partytv_avatar", selectedAvatar);
    if (selfieBase64) localStorage.setItem("partytv_selfie", selfieBase64);
    else localStorage.removeItem("partytv_selfie");
    if (myPlayerId) localStorage.setItem("partytv_pid", myPlayerId);
  } catch (_) {}
  isEditingProfile = false;
  btn.disabled = true;
  btn.textContent = "Connexion au salon...";
  $("btn-cancel-edit").classList.add("hidden");
  send({
    type: "join",
    playerId: myPlayerId,
    name,
    color: selectedColor,
    avatar: selectedAvatar,
    selfieBase64,
    clearSelfie: !selfieBase64
  });
  setTimeout(() => {
    if ($("screen-join").classList.contains("active")) {
      btn.disabled = false;
      btn.textContent = "Rejoindre le salon";
    }
  }, 4000);
};

$("btn-cancel-edit").onclick = () => {
  isEditingProfile = false;
  $("btn-join").textContent = "Rejoindre le salon";
  $("btn-cancel-edit").classList.add("hidden");
  showScreen("screen-lobby");
};

let currentSelectedGameId = "drunkopoly";

if ($("btn-add-bot")) $("btn-add-bot").onclick = () => send({ type: "add_bot" });
if ($("btn-remove-bot")) $("btn-remove-bot").onclick = () => send({ type: "remove_bot" });
if ($("btn-start-drunkopoly")) $("btn-start-drunkopoly").onclick = () => send({ type: "start_game", gameId: currentSelectedGameId });
if ($("btn-return-lobby")) $("btn-return-lobby").onclick = () => send({ type: "return_lobby" });

if ($("btn-roll")) $("btn-roll").onclick = () => {
  vibe([30, 35, 30, 35, 50]);
  const dv = $("dice-visual") || $("drunk-die-img");
  if (dv) dv.classList.add("rolling");
  send({ type: "game_action", action: "roll_dice" });
};

if ($("btn-validate")) $("btn-validate").onclick = () => {
  vibe(35);
  playMobileSfx("validate_ok");
  send({ type: "game_action", action: "validate" });
};

if ($("btn-host-settings")) $("btn-host-settings").onclick = () => $("audio-modal")?.classList.remove("hidden");
if ($("btn-audio-close")) $("btn-audio-close").onclick = () => $("audio-modal")?.classList.add("hidden");
if ($("btn-next-music")) $("btn-next-music").onclick = () => {
  vibe(30);
  send({ type: "next_music" });
};
if ($("btn-check-update")) $("btn-check-update").onclick = () => {
  vibe(25);
  send({ type: "check_update" });
};
if ($("btn-install-update")) $("btn-install-update").onclick = () => {
  vibe(35);
  send({ type: "install_update" });
};

let audioSendTimer = null;
function pushAudioVolumes() {
  if (!$("slider-sfx") || !$("slider-music")) return;
  const s = parseInt($("slider-sfx").value, 10) / 100;
  const m = parseInt($("slider-music").value, 10) / 100;
  if ($("val-sfx")) $("val-sfx").textContent = `${Math.round(s * 100)} %`;
  if ($("val-music")) $("val-music").textContent = `${Math.round(m * 100)} %`;
  clearTimeout(audioSendTimer);
  audioSendTimer = setTimeout(() => {
    send({ type: "set_audio", sfxVolume: s, musicVolume: m });
  }, 60);
}
if ($("slider-sfx")) $("slider-sfx").oninput = pushAudioVolumes;
if ($("slider-music")) $("slider-music").oninput = pushAudioVolumes;
if ($("btn-next-round")) $("btn-next-round").onclick = () => send({ type: "game_action", action: "next_round" });

initPickers();
connectWs();

// ============================================================================
// APÉRO POKER — GAME SELECTOR & IN-GAME CONTROLLER
// ============================================================================
(() => {
  let pkCardsHidden = false;
  let pkHelperOn = false;
  let preAction = null; // null | "check_fold" | "call"
  let preActionBetSnapshot = 0;
  let lastPokerState = null;
  let timerInterval = null;
  let pkLastTurnSig = "";
  let pkSpecReveal = true;
  let pkLobbyArmed = false;
  let pkStateReceivedAt = Date.now();

  // Host Game Selector bindings
  const btnDrunk = document.getElementById("btn-select-drunkopoly");
  const btnPoker = document.getElementById("btn-select-poker");
  if (btnDrunk && btnPoker) {
    btnDrunk.onclick = () => send({ type: "select_game", gameId: "drunkopoly" });
    btnPoker.onclick = () => send({ type: "select_game", gameId: "poker" });
  }
  ["normal", "flash", "cash"].forEach(fmt => {
    const b = document.getElementById(`btn-fmt-${fmt}`);
    if (b) b.onclick = () => send({ type: "select_poker_format", format: fmt });
  });
  [0, 20, 30, 45, 60].forEach(sec => {
    const b = document.getElementById(`btn-tmr-${sec}`);
    if (b) b.onclick = () => send({ type: "select_poker_timer", turnSeconds: sec });
  });

  // Hook into lobby_state updates
  const origHandleLobby = window.handleLobbyState;
  window.handleLobbyState = function(st) {
    document.body.classList.remove("poker-saloon-mode");
    if (typeof origHandleLobby === "function") origHandleLobby(st);
    const isPoker = st.selectedGameId === "poker";
    currentSelectedGameId = isPoker ? "poker" : "drunkopoly";
    const maxEl = document.getElementById("lobby-max");
    if (maxEl) maxEl.textContent = isPoker ? "12" : "6";
    const thumbEl = document.getElementById("selected-game-thumb");
    if (thumbEl) thumbEl.src = isPoker ? "/tv/tex/cover_poker.jpg" : "/tv/tex/sign_drunkopoly.jpg";
    const drunkCard = document.getElementById("lobby-drunkopoly-avatar-card");
    const fmtBox = document.getElementById("poker-format-box");
    const titleEl = document.getElementById("selected-game-title");
    const descEl = document.getElementById("selected-game-desc");
    if (drunkCard) drunkCard.classList.toggle("hidden", isPoker);
    if (fmtBox) fmtBox.classList.toggle("hidden", !isPoker);
    if (btnDrunk && btnPoker) {
      btnDrunk.classList.toggle("selected", !isPoker);
      btnPoker.classList.toggle("selected", isPoker);
    }
    ["normal", "flash", "cash"].forEach(fmt => {
      const b = document.getElementById(`btn-fmt-${fmt}`);
      if (b) b.className = `btn btn-small ${st.pokerFormat === fmt ? "btn-primary" : "btn-outline"}`;
    });
    const tmrVal = typeof st.pokerTurnSeconds === "number" ? st.pokerTurnSeconds : 0;
    [0, 20, 30, 45, 60].forEach(sec => {
      const b = document.getElementById(`btn-tmr-${sec}`);
      if (b) b.className = `btn btn-small ${tmrVal === sec ? "btn-primary" : "btn-outline"}`;
    });
    if (titleEl && descEl) {
      titleEl.textContent = isPoker ? "Poker Royale" : "Drunkopoly";
      descEl.textContent = isPoker ? "2–12 joueurs • Tables 4K" : "2–6 joueurs • Plateau illustré, Dé 3D & Cartes";
    }
  };

  // Poker Screen Controls
  function setRaiseValue(val) {
    const raiseSlider = document.getElementById("pk-raise-slider");
    const raiseLabel = document.getElementById("pk-raise-label");
    const raiseBtn = document.getElementById("btn-pk-raise");
    const raiseBtnAmt = document.getElementById("pk-raise-amt");
    if (!raiseSlider) return;
    const min = Number(raiseSlider.min) || 0;
    const max = Number(raiseSlider.max) || 0;
    const v = Math.max(min, Math.min(max, Math.round(val)));
    raiseSlider.value = v;
    if (raiseLabel) raiseLabel.textContent = v.toLocaleString("fr-FR");
    if (raiseBtn && raiseBtn.firstElementChild) {
      if (v >= max && max > 0) raiseBtn.firstElementChild.textContent = "TAPIS";
      else if (lastPokerState && lastPokerState.currentBet === 0) raiseBtn.firstElementChild.textContent = "MISER";
      else raiseBtn.firstElementChild.textContent = "RELANCER";
    }
    if (raiseBtnAmt) raiseBtnAmt.textContent = v.toLocaleString("fr-FR");
  }

  function toggleHideCards() {
    pkCardsHidden = !pkCardsHidden;
    if (lastPokerState) renderPokerCards(lastPokerState);
  }

  function updatePreButtons() {
    const btnPreCF = document.getElementById("btn-pre-checkfold");
    const btnPreCall = document.getElementById("btn-pre-call");
    if (btnPreCF) btnPreCF.classList.toggle("selected-pre", preAction === "check_fold");
    if (btnPreCall) btnPreCall.classList.toggle("selected-pre", preAction === "call");
  }

  window.bindPokerControls = function() {
    const btnHide = document.getElementById("btn-pk-hide");
    const btnHelper = document.getElementById("btn-pk-helper");
    const raiseSlider = document.getElementById("pk-raise-slider");
    if (btnHide && !btnHide.dataset.bound) {
      btnHide.dataset.bound = "1";
      btnHide.onclick = toggleHideCards;
    }
    if (btnHelper && !btnHelper.dataset.bound) {
      btnHelper.dataset.bound = "1";
      btnHelper.onclick = () => {
        pkHelperOn = !pkHelperOn;
        btnHelper.classList.toggle("active", pkHelperOn);
        if (lastPokerState) renderPokerHelper(lastPokerState);
      };
    }
    if (raiseSlider && !raiseSlider.dataset.bound) {
      raiseSlider.dataset.bound = "1";
      raiseSlider.oninput = () => setRaiseValue(raiseSlider.value);
    }

    const bindClick = (id, fn) => {
      const el = document.getElementById(id);
      if (el && !el.dataset.bound) {
        el.dataset.bound = "1";
        el.addEventListener("click", fn);
      }
    };

    bindClick("btn-pk-minus", () => {
      const rs = document.getElementById("pk-raise-slider");
      const step = lastPokerState?.bb || 10;
      setRaiseValue(Number(rs?.value || 0) - step);
    });
    bindClick("btn-pk-plus", () => {
      const rs = document.getElementById("pk-raise-slider");
      const step = lastPokerState?.bb || 10;
      setRaiseValue(Number(rs?.value || 0) + step);
    });
    bindClick("btn-pk-min", () => setRaiseValue(document.getElementById("pk-raise-slider")?.min || 0));
    bindClick("btn-pk-2x", () => {
      const base = Math.max(lastPokerState?.currentBet || 0, lastPokerState?.bb || 20);
      setRaiseValue(base * 2);
    });
    bindClick("btn-pk-3x", () => {
      const base = Math.max(lastPokerState?.currentBet || 0, lastPokerState?.bb || 20);
      setRaiseValue(base * 3);
    });
    bindClick("btn-pk-pot", () => {
      if (!lastPokerState) return;
      const me = (lastPokerState.players || []).find(p => p.id === myPlayerId);
      const toCall = me ? Math.max(0, lastPokerState.currentBet - me.currentBet) : 0;
      setRaiseValue(lastPokerState.currentBet + toCall + (lastPokerState.pot || 0));
    });
    bindClick("btn-pk-allin", () => setRaiseValue(document.getElementById("pk-raise-slider")?.max || 0));

    bindClick("btn-pk-fold", () => { if (typeof vibe === "function") vibe(25); send({ type: "poker_action", action: "fold" }); });
    bindClick("btn-pk-call", () => {
      if (!lastPokerState) return;
      if (typeof vibe === "function") vibe(30);
      const me = lastPokerState.players.find(p => p.id === myPlayerId)
        || lastPokerState.players.find(p => p.id === lastPokerState.currentTurnId);
      const toCall = me ? Math.max(0, lastPokerState.currentBet - me.currentBet) : 0;
      send({ type: "poker_action", action: toCall === 0 ? "check" : "call" });
    });
    bindClick("btn-pk-raise", () => {
      if (typeof vibe === "function") vibe(40);
      const rs = document.getElementById("pk-raise-slider");
      send({ type: "poker_action", action: "raise", amount: Number(rs?.value || 0) });
    });

    bindClick("btn-pre-checkfold", () => {
      preAction = preAction === "check_fold" ? null : "check_fold";
      preActionBetSnapshot = lastPokerState ? lastPokerState.currentBet : 0;
      updatePreButtons();
    });
    bindClick("btn-pre-call", () => {
      preAction = preAction === "call" ? null : "call";
      preActionBetSnapshot = lastPokerState ? lastPokerState.currentBet : 0;
      updatePreButtons();
    });

    bindClick("btn-pk-rebuy", () => { if (typeof vibe === "function") vibe(35); send({ type: "poker_rebuy" }); });
    bindClick("btn-pk-show", () => { if (typeof vibe === "function") vibe(25); send({ type: "poker_action", action: "show_cards" }); });
    bindClick("btn-pk-muck", () => { if (typeof vibe === "function") vibe(25); send({ type: "poker_action", action: "muck_cards" }); });
    bindClick("btn-pk-spec-reveal", () => {
      pkSpecReveal = !pkSpecReveal;
      if (lastPokerState) renderSpectatorGallery(lastPokerState);
    });
    bindClick("btn-pk-return-lobby", () => {
      const btn = document.getElementById("btn-pk-return-lobby");
      if (!pkLobbyArmed) {
        pkLobbyArmed = true;
        if (btn) btn.textContent = "Confirmer ?";
        setTimeout(() => { pkLobbyArmed = false; if (btn) btn.textContent = "Salon"; }, 3000);
        return;
      }
      pkLobbyArmed = false;
      clearInterval(timerInterval);
      send({ type: "return_lobby" });
    });
    bindClick("btn-pk-replay", () => send({ type: "start_game", gameId: "poker" }));
    bindClick("btn-pk-go-lobby", () => { clearInterval(timerInterval); send({ type: "return_lobby" }); });
  };
  window.bindPokerControls();

  function pkPipCoords(rank) {
    const map = {
      2: [[50, 22, 0], [50, 78, 1]],
      3: [[50, 20, 0], [50, 50, 0], [50, 80, 1]],
      4: [[34, 22, 0], [66, 22, 0], [34, 78, 1], [66, 78, 1]],
      5: [[34, 22, 0], [66, 22, 0], [50, 50, 0], [34, 78, 1], [66, 78, 1]],
      6: [[34, 20, 0], [66, 20, 0], [34, 50, 0], [66, 50, 0], [34, 80, 1], [66, 80, 1]],
      7: [[34, 20, 0], [66, 20, 0], [50, 35, 0], [34, 50, 0], [66, 50, 0], [34, 80, 1], [66, 80, 1]],
      8: [[34, 20, 0], [66, 20, 0], [50, 35, 0], [34, 50, 0], [66, 50, 0], [50, 65, 1], [34, 80, 1], [66, 80, 1]],
      9: [[34, 18, 0], [66, 18, 0], [34, 39, 0], [66, 39, 0], [50, 50, 0], [34, 61, 1], [66, 61, 1], [34, 82, 1], [66, 82, 1]],
      10: [[34, 18, 0], [66, 18, 0], [50, 29, 0], [34, 39, 0], [66, 39, 0], [34, 61, 1], [66, 61, 1], [50, 71, 1], [34, 82, 1], [66, 82, 1]]
    };
    return map[rank] || [];
  }

  function renderPokerCardArt(rank, suitChar) {
    const courtImg = { 11: "/tv/tex/card_court_valet.jpg", 12: "/tv/tex/card_court_dame.jpg", 13: "/tv/tex/card_court_roi.jpg" }[rank];
    if (courtImg) return `<img src="${courtImg}" alt="${rank}" class="pk-court-img" />`;
    if (rank === 14) return `<div class="pk-ace-medallion"><span>${suitChar}</span></div>`;
    const coords = pkPipCoords(rank);
    if (!coords.length) return `<div class="pk-suit-center">${suitChar}</div>`;
    return `<div class="pk-pips-grid">${coords.map(([x, y, rot]) => `<span class="pk-pip ${rot ? "flip" : ""}" style="left:${x}%;top:${y}%">${suitChar}</span>`).join("")}</div>`;
  }

  function renderPokerCards(st) {
    const row = document.getElementById("pk-cards-row");
    const ribbonText = document.getElementById("pk-cards-ribbon-text");
    if (!row) return;
    const me = (st.players || []).find(p => p.id === myPlayerId);
    const isSpec = !!(me && me.stack <= 0 && me.folded);
    if (isSpec || st.phase === "GAME_OVER") {
      row.innerHTML = "";
      return;
    }
    if (!st.myCards || st.myCards.length === 0) {
      row.innerHTML = `<span class="muted">Distribution en cours...</span>`;
      if (ribbonText) ribbonText.textContent = "TES CARTES";
      return;
    }
    if (ribbonText) ribbonText.textContent = pkCardsHidden ? "CARTES CACHÉES" : "TES CARTES";

    if (pkCardsHidden) {
      row.innerHTML = [0, 1].map(i => `<div class="pk-card-back" style="transform:rotate(${i === 0 ? -6 : 6}deg)"></div>`).join("");
      row.onclick = toggleHideCards;
      return;
    }
    row.innerHTML = st.myCards.map((c, i) => {
      const isRed = c.suit === "HEARTS" || c.suit === "DIAMONDS";
      const col = isRed ? "#b81d18" : "#181818";
      const suitChar = { SPADES: "♠", HEARTS: "♥", CLUBS: "♣", DIAMONDS: "♦" }[c.suit] || "♠";
      const rankStr = { 11: "V", 12: "D", 13: "R", 14: "A" }[c.rank] || String(c.rank);
      const centerArt = renderPokerCardArt(c.rank, suitChar);
      return `<div class="pk-hole-card" style="color:${col};transform:rotate(${i === 0 ? -3 : 3}deg)">
        <div class="pk-card-idx">${rankStr}<br/><span>${suitChar}</span></div>
        ${centerArt}
        <div class="pk-card-idx bot">${rankStr}<br/><span>${suitChar}</span></div>
      </div>`;
    }).join("");
    row.onclick = toggleHideCards;
  }

  function renderPokerHelper(st) {
    const badge = document.getElementById("pk-helper-badge");
    if (!badge) return;
    if (!pkHelperOn || !st.myHandHint) {
      badge.classList.add("hidden");
    } else {
      badge.classList.remove("hidden");
      badge.innerHTML = `Aide : <span>${st.myHandHint}</span>`;
    }
  }

  function formatTourDe(name) {
    const clean = String(name || "").trim();
    if (!clean) return "En jeu";
    return /^[aeiouyhàâéèêîïôûù]/i.test(clean) ? `Tour d'${clean}` : `Tour de ${clean}`;
  }

  function renderMobileBoard(st) {
    const phaseEl = document.getElementById("pk-phase-badge");
    const feedEl = document.getElementById("pk-table-feed");
    const cardsEl = document.getElementById("pk-board-cards");
    if (!cardsEl) return;

    const PHASE_FR = { PREFLOP: "PRÉ-FLOP", FLOP: "FLOP", TURN: "TURN", RIVER: "RIVER", SHOWDOWN: "ABATTAGE", GAME_OVER: "FIN" };
    if (phaseEl) phaseEl.textContent = PHASE_FR[st.phase] || st.phase;

    function fmtPk(n) {
      return String(Math.round(Number(n) || 0)).replace(/\B(?=(\d{3})+(?!\d))/g, "\u00A0");
    }
    const turnP = st.players.find(p => p.id === st.currentTurnId);
    if (feedEl) {
      if ((st.phase === "SHOWDOWN" || st.phase === "GAME_OVER") && st.winners && st.winners.length > 0) {
        feedEl.textContent = `${st.winners[0].name} remporte ${fmtPk(st.winners[0].amount)} (${st.winners[0].handName})`;
      } else if (turnP) {
        feedEl.textContent = formatTourDe(turnP.name);
      } else {
        feedEl.textContent = `Main #${st.handNumber}`;
      }
    }

    const comm = st.communityCards || [];
    let html = "";
    for (let i = 0; i < 5; i++) {
      const c = comm[i];
      if (c) {
        const isRed = c.suit === "HEARTS" || c.suit === "DIAMONDS";
        const col = isRed ? "#b81d18" : "#181818";
        const suitChar = { SPADES: "♠", HEARTS: "♥", CLUBS: "♣", DIAMONDS: "♦" }[c.suit] || "♠";
        const rankStr = { 11: "V", 12: "D", 13: "R", 14: "A" }[c.rank] || String(c.rank);
        const courtMini = { 11: "/tv/tex/card_court_valet.jpg", 12: "/tv/tex/card_court_dame.jpg", 13: "/tv/tex/card_court_roi.jpg" }[c.rank];
        const centerMini = courtMini
          ? `<img src="${courtMini}" alt="${rankStr}" class="pk-mini-court" />`
          : `<div class="pk-mini-suit">${suitChar}</div>`;
        html += `<div class="pk-mini-card" style="color:${col}"><div class="pk-mini-rank">${rankStr}<span>${suitChar}</span></div>${centerMini}<div class="pk-mini-rank bot">${rankStr}<span>${suitChar}</span></div></div>`;
      } else {
        html += `<div class="pk-mini-slot"><span class="pk-slot-gem"></span></div>`;
      }
    }
    cardsEl.innerHTML = html;
  }

  function renderOpponentsStrip(st, me) {
    const strip = document.getElementById("pk-opponents-strip");
    if (!strip) return;
    const isSpectator = me && me.stack <= 0 && me.folded;
    const SUITS = { SPADES: "♠", HEARTS: "♥", CLUBS: "♣", DIAMONDS: "♦" };
    const RANKS = { 11: "V", 12: "D", 13: "R", 14: "A" };
    const femOpNames = new Set(["chloé", "sarah", "emma", "léa", "julie", "camille", "manon", "clara", "zoé", "alice", "laura", "marie", "lucie", "inès", "jade"]);
    strip.innerHTML = st.players
      .filter(p => !me || p.id !== me.id)
      .map(p => {
        const isT = p.id === st.currentTurnId;
        const posBadge = p.isDealer ? " (D)" : (p.isSB ? " (PB)" : (p.isBB ? " (GB)" : ""));
        const cardsTxt = (p.revealedCards && p.revealedCards.length === 2)
          ? " · " + p.revealedCards.map(c => `${RANKS[c.rank] || c.rank}${SUITS[c.suit] || ""}`).join(" ")
          : "";
        const isFem = femOpNames.has((p.name || "").trim().toLowerCase());
        const stackFr = Number(p.stack || 0).toLocaleString("fr-FR");
        const act = (p.stack <= 0 && p.folded)
          ? (isFem ? "Éliminée" : "Éliminé")
          : (p.folded ? "Couché" : `${stackFr}${p.lastAction ? " • " + p.lastAction : ""}${(!isSpectator && st.phase === "SHOWDOWN") ? cardsTxt : ""}`);
        return `<span class="pk-opp-chip ${isT ? "active" : ""}">${p.name}${posBadge} · ${act}</span>`;
      })
      .join("");
  }

  function renderSpectatorGallery(st) {
    const me = st.players.find(p => p.id === myPlayerId);
    const isSpectator = me && me.stack <= 0 && me.folded && st.phase !== "GAME_OVER";
    const box = document.getElementById("pk-spectator-box");
    const dock = document.getElementById("pk-cards-dock");
    const grid = document.getElementById("pk-spectator-grid");
    const btn = document.getElementById("btn-pk-spec-reveal");
    if (dock) dock.classList.toggle("hidden", !!isSpectator || st.phase === "GAME_OVER");
    if (!box || !grid) return;
    box.classList.toggle("hidden", !isSpectator);
    if (!isSpectator) return;
    if (btn) btn.textContent = pkSpecReveal ? "Cacher" : "Découvrir";
    const SUITS = { SPADES: "♠", HEARTS: "♥", CLUBS: "♣", DIAMONDS: "♦" };
    const RANKS = { 11: "V", 12: "D", 13: "R", 14: "A" };
    const contenders = (st.players || []).filter(p => !p.folded && p.cardsCount > 0);
    if (contenders.length === 0) {
      grid.innerHTML = `<div class="muted" style="text-align:center;font-size:12px;">Nouvelle main en préparation...</div>`;
      return;
    }
    grid.innerHTML = contenders.map(p => {
      const hasCards = pkSpecReveal && p.revealedCards && p.revealedCards.length === 2;
      const cardsHtml = hasCards
        ? p.revealedCards.map(c => {
            const isRed = c.suit === "HEARTS" || c.suit === "DIAMONDS";
            const r = RANKS[c.rank] || c.rank;
            const s = SUITS[c.suit] || "♠";
            return `<span class="pk-spec-card ${isRed ? "red" : "blk"}">${r}${s}</span>`;
          }).join("")
        : `<span class="pk-spec-card back">?</span><span class="pk-spec-card back">?</span>`;
      return `<div class="pk-spec-row ${p.id === st.currentTurnId ? "active" : ""}"><div class="pk-spec-who"><strong>${p.name}</strong><small>${Number(p.stack || 0).toLocaleString("fr-FR")} jetons</small></div><div class="pk-spec-cards">${cardsHtml}</div></div>`;
    }).join("");
  }

  function updateTimerBar(st, isMyTurn) {
    const turnLabel = document.getElementById("pk-turn-label");
    const timerFill = document.getElementById("pk-timer-fill");
    const clockBadge = document.getElementById("pk-clock-badge");
    clearInterval(timerInterval);
    const hasTimer = typeof st.turnRemainingMs === "number" && st.turnRemainingMs >= 0;
    if (clockBadge) clockBadge.classList.toggle("hidden", !hasTimer);

    const getRemSec = () => {
      if (!hasTimer) return 0;
      const elapsed = Date.now() - pkStateReceivedAt;
      return Math.max(0, Math.ceil((st.turnRemainingMs - elapsed) / 1000));
    };

    if (!isMyTurn) {
      const turnP = st.players.find(p => p.id === st.currentTurnId);
      const baseLabel = st.isPaused ? "TABLE EN PAUSE" : (turnP ? `TOUR DE ${turnP.name.toUpperCase()}` : (st.phase === "SHOWDOWN" ? "FIN DE LA MAIN" : (st.phase === "GAME_OVER" ? "PARTIE TERMINÉE" : "EN ATTENTE")));
      const refreshWait = () => {
        if (hasTimer && !st.isPaused && (turnP || st.phase === "SHOWDOWN")) {
          const rem = getRemSec();
          if (turnLabel) turnLabel.textContent = `${baseLabel} • ${rem}s`;
          if (timerFill) timerFill.style.width = `${Math.min(100, Math.max(6, (rem / (st.turnSeconds || 10)) * 100))}%`;
        } else {
          if (turnLabel) turnLabel.textContent = baseLabel;
          if (timerFill) timerFill.style.width = "0%";
        }
      };
      refreshWait();
      if (hasTimer && !st.isPaused && (turnP || st.phase === "SHOWDOWN")) timerInterval = setInterval(refreshWait, 250);
      return;
    }
    const totalSec = st.turnSeconds > 0 ? st.turnSeconds : 30;
    const refresh = () => {
      if (hasTimer) {
        const rem = getRemSec();
        if (turnLabel) turnLabel.textContent = `À TON TOUR • ${rem}s`;
        if (timerFill) timerFill.style.width = `${Math.min(100, Math.max(6, (rem / totalSec) * 100))}%`;
      } else {
        if (turnLabel) turnLabel.textContent = "À TON TOUR";
        if (timerFill) timerFill.style.width = "100%";
      }
    };
    refresh();
    if (hasTimer) timerInterval = setInterval(refresh, 250);
  }

  window.handlePokerState = function(st) {
    lastPokerState = st;
    pkStateReceivedAt = Date.now();
    document.body.classList.add("poker-saloon-mode");
    if (typeof showScreen === "function") showScreen("screen-poker");

    const me = st.players.find(p => p.id === myPlayerId);
    if (!me) return;
    function fmtPkVal(n) {
      return String(Math.round(Number(n) || 0)).replace(/\B(?=(\d{3})+(?!\d))/g, "\u00A0");
    }
    document.getElementById("pk-stack").textContent = me ? fmtPkVal(me.stack) : "0";
    document.getElementById("pk-pot").textContent = fmtPkVal(st.pot);
    document.getElementById("pk-blinds").textContent = `${st.sb} / ${st.bb}`;
    const livePill = document.getElementById("pk-live-pill");
    if (livePill) livePill.classList.toggle("hidden", st.phase === "GAME_OVER");
    const subInfo = document.getElementById("pk-sub-info");
    if (subInfo && me) subInfo.textContent = st.phase === "GAME_OVER" ? `PARTIE TERMINÉE • ${me.name.toUpperCase()}` : `${st.formatLabel || "POKER ROYALE"} • ${me.name.toUpperCase()}`;
    const roleSub = document.getElementById("pk-role-sub");
    if (roleSub && me) {
      const isWinner = (st.winners || []).some(w => w.playerId === me.id);
      if (me.stack <= 0 && st.phase !== "SHOWDOWN") roleSub.textContent = "Éliminé (Spectateur)";
      else if (me.stack <= 0) roleSub.textContent = "Tapis réglé (0)";
      else if (st.phase === "SHOWDOWN" && isWinner) roleSub.textContent = "Vainqueur !";
      else if (me.folded) roleSub.textContent = "Couché";
      else if (st.phase !== "SHOWDOWN" && me.allIn) roleSub.textContent = "Tapis !";
      else if (me.isDealer && me.isSB) roleSub.textContent = "Donneur • PB";
      else if (me.isDealer) roleSub.textContent = "Donneur (D)";
      else if (me.isSB) roleSub.textContent = "Petite Blinde";
      else if (me.isBB) roleSub.textContent = "Grosse Blinde";
      else roleSub.textContent = "En jeu";
    }

    const isMyTurn = me && st.currentTurnId === me.id && !me.folded && !st.isPaused;
    const turnSig = isMyTurn ? `${st.handNumber}_${st.phase}_${st.currentBet}` : "";
    const isFreshTurn = isMyTurn && turnSig !== pkLastTurnSig;
    if (isFreshTurn && typeof vibe === "function") vibe(30);
    pkLastTurnSig = turnSig;

    renderMobileBoard(st);
    renderOpponentsStrip(st, me);
    updateTimerBar(st, isMyTurn);
    renderPokerCards(st);
    renderSpectatorGallery(st);
    renderPokerHelper(st);

    const turnBox = document.getElementById("pk-turn-controls");
    const preBox = document.getElementById("pk-pre-controls");
    const rebuyBox = document.getElementById("pk-rebuy-box");
    const pauseBox = document.getElementById("pk-pause-box");
    const hostFooter = document.getElementById("btn-pk-return-lobby");
    const toCallLabel = document.getElementById("pk-to-call-label");

    const isOver = st.phase === "GAME_OVER";
    const isSpectator = !!(me && me.stack <= 0 && me.folded && !isOver);
    if (hostFooter) hostFooter.classList.toggle("hidden", !isHost || isOver);
    document.querySelector(".pk-dual-stats")?.classList.toggle("hidden", isOver);
    document.getElementById("pk-opponents-strip")?.classList.toggle("hidden", isOver);
    document.getElementById("pk-turn-bar")?.classList.toggle("hidden", isOver);
    document.getElementById("pk-board-tray")?.classList.toggle("hidden", isOver);
    document.getElementById("pk-cards-dock")?.classList.toggle("hidden", isOver || isSpectator);
    if (pauseBox) {
      pauseBox.classList.toggle("hidden", !st.isPaused || isOver);
      const pm = document.getElementById("pk-pause-msg");
      if (pm && st.isPaused) pm.textContent = `En attente de : ${(st.disconnectedPlayers || []).join(", ")}`;
    }
    if (rebuyBox) rebuyBox.classList.toggle("hidden", !(st.format === "cash" && me && me.stack === 0 && (me.folded || st.phase === "GAME_OVER")));
    const showdownBox = document.getElementById("pk-showdown-box");
    const canShowMuck = !!st.canChooseShowMuck;
    if (showdownBox) {
      showdownBox.classList.toggle("hidden", !canShowMuck);
      if (canShowMuck) {
        document.getElementById("btn-pk-show")?.classList.toggle("selected-pre", st.myShowChoice === true);
        document.getElementById("btn-pk-muck")?.classList.toggle("selected-pre", st.myShowChoice === false);
        const sSub = document.getElementById("pk-showdown-sub");
        if (sSub) sSub.textContent = st.myShowChoice === true ? "Cartes visibles sur la TV !" : (st.myShowChoice === false ? "Cartes gardées secrètes" : "Tu remportes le pot — Montrer tes cartes ?");
      }
    }
    const goBox = document.getElementById("pk-gameover-box");
    const goTitle = document.getElementById("pk-go-title");
    const goSub = document.getElementById("pk-go-sub");
    const goHost = document.getElementById("pk-go-host");
    const goWait = document.getElementById("pk-go-wait");
    const goChampWrap = document.getElementById("pk-go-champ-wrap");
    const goRanking = document.getElementById("pk-go-ranking");
    if (goBox) goBox.classList.toggle("hidden", !isOver);
    if (isOver) {
      const champ = st.winners && st.winners[0];
      const ranked = [...(st.players || [])].sort((a, b) => (b.stack || 0) - (a.stack || 0));
      const champP = (champ && st.players.find(p => p.id === champ.playerId)) || ranked[0];
      if (goChampWrap && champP) {
        const av = champP.selfieBase64 ? `data:image/jpeg;base64,${champP.selfieBase64}` : `/tv/tex/${(champP.avatar || "avatar_1")}.jpg`;
        goChampWrap.innerHTML = `<img src="${av}" alt="" style="width:100%;height:100%;object-fit:cover;display:block;" />`;
      }
      if (goTitle) goTitle.textContent = champ ? `${champ.name} remporte la table\u00A0!` : "Partie terminée\u00A0!";
      if (goSub) goSub.textContent = champ ? `${champ.handName} • ${fmtPkVal(champ.amount)} jetons` : "";
      if (goRanking) {
        const femNames = new Set(["chloé", "sarah", "emma", "léa", "julie", "camille", "manon", "clara", "zoé", "alice", "laura", "marie", "lucie", "inès", "jade"]);
        goRanking.innerHTML = ranked.map((p, idx) => {
          const av = p.selfieBase64 ? `data:image/jpeg;base64,${p.selfieBase64}` : `/tv/tex/${(p.avatar || "avatar_1")}.jpg`;
          const elimWord = femNames.has((p.name || "").trim().toLowerCase()) ? "Éliminée" : "Éliminé";
          const stTxt = p.stack > 0 ? `${fmtPkVal(p.stack)} jetons` : elimWord;
          return `<div class="pk-go-rank-row ${idx === 0 ? "champ" : ""}">
            <span class="pk-go-rank-num">#${idx + 1}</span>
            <img class="pk-go-rank-av" src="${av}" alt="" />
            <span class="pk-go-rank-name">${p.name}</span>
            <span class="pk-go-rank-stack">${stTxt}</span>
          </div>`;
        }).join("");
      }
      if (goHost) goHost.classList.toggle("hidden", !isHost);
      if (goWait) goWait.classList.toggle("hidden", isHost);
    }

    if (preAction && st.currentBet > preActionBetSnapshot) {
      preAction = null;
      updatePreButtons();
    }

    const toCall = me ? Math.max(0, st.currentBet - me.currentBet) : 0;
    const hideToCall = st.phase === "SHOWDOWN" || st.phase === "GAME_OVER" || !me || me.folded || me.allIn || me.stack <= 0 || st.isPaused;
    if (toCallLabel) {
      toCallLabel.classList.toggle("hidden", hideToCall);
      if (!hideToCall) {
        toCallLabel.textContent = toCall === 0 ? "PAROLE POSSIBLE" : `À SUIVRE : ${toCall.toLocaleString("fr-FR")}`;
      }
    }

    if (isMyTurn) {
      turnBox.classList.remove("hidden");
      preBox.classList.add("hidden");
      const callBtn = document.getElementById("btn-pk-call");
      const callAmt = document.getElementById("pk-call-amt");
      if (callBtn && callAmt) {
        if (toCall >= me.stack && me.stack > 0) {
          callBtn.firstElementChild.textContent = "TAPIS";
          callAmt.textContent = me.stack.toLocaleString("fr-FR");
        } else if (toCall === 0) {
          callBtn.firstElementChild.textContent = "PAROLE";
          callAmt.textContent = "";
        } else {
          callBtn.firstElementChild.textContent = "SUIVRE";
          callAmt.textContent = toCall.toLocaleString("fr-FR");
        }
      }
      const raiseBtn = document.getElementById("btn-pk-raise");
      if (raiseBtn) {
        const canRaise = me.stack > toCall;
        raiseBtn.disabled = !canRaise;
        raiseBtn.style.opacity = canRaise ? "1" : "0.45";
      }

      const raiseSlider = document.getElementById("pk-raise-slider");
      const minR = Math.min(me.currentBet + me.stack, st.currentBet + st.minRaise);
      const maxR = me.currentBet + me.stack;
      if (raiseSlider) {
        raiseSlider.min = minR;
        raiseSlider.max = maxR;
        raiseSlider.step = Math.max(5, st.sb || 10);
        setRaiseValue(isFreshTurn ? minR : Math.max(minR, Number(raiseSlider.value) || minR));
      }

      if (preAction) {
        const act = preAction;
        preAction = null;
        updatePreButtons();
        setTimeout(() => {
          if (act === "check_fold") send({ type: "poker_action", action: toCall === 0 ? "check" : "fold" });
          else if (act === "call") send({ type: "poker_action", action: toCall === 0 ? "check" : "call" });
        }, 300);
      }
    } else {
      turnBox.classList.add("hidden");
      const canPre = !st.isPaused && me && !me.folded && !me.allIn && me.stack > 0 && st.phase !== "SHOWDOWN" && st.phase !== "GAME_OVER";
      preBox.classList.toggle("hidden", !canPre);
      updatePreButtons();
    }
  };
})();

// Demo preview helper for QA mobile screenshots (?demo_poker=1 or ?demo_poker=wait)
const demoPokerMode = new URLSearchParams(location.search).get("demo_poker");
if (demoPokerMode === "1" || demoPokerMode === "wait") {
  myPlayerId = "p1";
  isHost = true;
  const isWait = demoPokerMode === "wait";
  if (typeof window.handlePokerState === "function") {
    window.handlePokerState({
      type: "poker_state",
      gameId: "poker",
      format: "flash",
      formatLabel: "MODE FLASH",
      handNumber: 2,
      sb: 25,
      bb: 50,
      pot: 350,
      currentBet: 100,
      minRaise: 50,
      phase: "FLOP",
      communityCards: [
        { rank: 14, suit: "DIAMONDS" },
        { rank: 10, suit: "SPADES" },
        { rank: 7, suit: "HEARTS" }
      ],
      currentTurnId: isWait ? "bot_3" : "p1",
      turnSeconds: 30,
      turnDeadline: Date.now() + 24000,
      players: [
        { id: "p1", name: "Alex", stack: 450, currentBet: 50, folded: false, allIn: false, isDealer: true, avatar: "avatar_1", lastAction: "Suit 50" },
        { id: "bot_1", name: "Maxime", stack: 475, currentBet: 50, folded: false, allIn: false, isSB: true, lastAction: "PB 25" },
        { id: "bot_2", name: "Chloé", stack: 450, currentBet: 50, folded: false, allIn: false, isBB: true, lastAction: "GB 50" },
        { id: "bot_3", name: "Lucas", stack: 400, currentBet: 100, folded: false, allIn: false, lastAction: "Relance 100" }
      ],
      myCards: [{ rank: 14, suit: "SPADES" }, { rank: 13, suit: "HEARTS" }],
      myHandHint: "Paire d'As (avec ta main + tapis)"
    });
  }
}


// ============================================================================
// UNDERCOVER — GAME SELECTOR & IN-GAME CONTROLLER
// ============================================================================
(() => {
  let ucPacksState = ["classique", "food", "pop", "voyage", "sport"];
  let ucWordVisible = false;
  let lastUcState = null;

  const btnDrunk = document.getElementById("btn-select-drunkopoly");
  const btnPoker = document.getElementById("btn-select-poker");
  const btnUc = document.getElementById("btn-select-undercover");
  if (btnUc) {
    btnUc.onclick = () => send({ type: "select_game", gameId: "undercover" });
  }

  document.querySelectorAll("#uc-packs-grid .uc-pack-chip").forEach((chip) => {
    chip.onclick = () => {
      const p = chip.dataset.pack;
      if (ucPacksState.includes(p)) {
        if (ucPacksState.length <= 1) return;
        ucPacksState = ucPacksState.filter((x) => x !== p);
      } else {
        ucPacksState = [...ucPacksState, p];
      }
      send({ type: "uc_config", packs: ucPacksState });
    };
  });

  const ucMrWhiteToggle = document.getElementById("uc-toggle-mrwhite");
  if (ucMrWhiteToggle) {
    ucMrWhiteToggle.onchange = () => send({ type: "uc_config", mrWhite: ucMrWhiteToggle.checked });
  }
  const ucResetBtn = document.getElementById("btn-uc-reset-words");
  if (ucResetBtn) {
    ucResetBtn.onclick = () => send({ type: "uc_reset_words" });
  }

  const prevHandleLobby = window.handleLobbyState;
  window.handleLobbyState = function(st) {
    if (typeof prevHandleLobby === "function") prevHandleLobby(st);
    const gid = st.selectedGameId || "drunkopoly";
    currentSelectedGameId = gid;
    const isPoker = gid === "poker";
    const isUc = gid === "undercover";

    const maxEl = document.getElementById("lobby-max");
    if (maxEl) maxEl.textContent = (isPoker || isUc) ? "12" : "6";

    const thumbEl = document.getElementById("selected-game-thumb");
    if (thumbEl && isUc) thumbEl.src = "/tv/tex/cover_undercover.jpg";

    const drunkCard = document.getElementById("lobby-drunkopoly-avatar-card");
    const fmtBox = document.getElementById("poker-format-box");
    const ucBox = document.getElementById("undercover-config-box");
    const titleEl = document.getElementById("selected-game-title");
    const descEl = document.getElementById("selected-game-desc");

    if (drunkCard) drunkCard.classList.toggle("hidden", isPoker || isUc);
    if (fmtBox) fmtBox.classList.toggle("hidden", !isPoker);
    if (ucBox) ucBox.classList.toggle("hidden", !isUc);

    if (btnDrunk) btnDrunk.classList.toggle("selected", gid === "drunkopoly");
    if (btnPoker) btnPoker.classList.toggle("selected", isPoker);
    if (btnUc) btnUc.classList.toggle("selected", isUc);

    if (isUc && titleEl && descEl) {
      titleEl.textContent = "Undercover";
      descEl.textContent = "3–12 joueurs • Bluff, Indices & Votes";
    }

    if (Array.isArray(st.ucPacks)) {
      ucPacksState = st.ucPacks;
      document.querySelectorAll("#uc-packs-grid .uc-pack-chip").forEach((chip) => {
        chip.classList.toggle("selected", ucPacksState.includes(chip.dataset.pack));
      });
      const ucCountLbl = document.getElementById("uc-packs-count-label");
      if (ucCountLbl) {
        ucCountLbl.textContent = window._ucSinglePackMode
          ? `Thème unique (${ucPacksState.length} sélectionné — touche un thème)`
          : `Thèmes actifs (${ucPacksState.length}/6)`;
      }
    }
    const mrWhiteToggleEl = document.getElementById("uc-toggle-mrwhite");
    if (mrWhiteToggleEl && typeof st.ucMrWhite === "boolean") {
      mrWhiteToggleEl.checked = st.ucMrWhite;
    }
    const ucCounter = document.getElementById("uc-words-counter");
    if (ucCounter && typeof st.ucTotalWords === "number") {
      ucCounter.textContent = `${st.ucRemainingWords} / ${st.ucTotalWords} mots inédits`;
    }
    const ucHint = document.getElementById("uc-min-players-hint");
    if (ucHint) {
      ucHint.classList.toggle("hidden", !isUc || (st.players && st.players.length >= 3));
    }
  };

  // Hold-to-Reveal Secret Word Card
  const secretCard = document.getElementById("uc-secret-card");
  function setSecretVisible(vis) {
    ucWordVisible = vis;
    const cardEl = document.getElementById("uc-secret-card");
    const valEl = document.getElementById("uc-secret-value");
    const hintEl = document.getElementById("uc-secret-hint");
    if (cardEl) cardEl.classList.toggle("revealed", vis);
    if (!valEl || !hintEl || !lastUcState) return;
    if (vis) {
      valEl.classList.remove("hidden");
      valEl.textContent = lastUcState.myIsMrWhite ? "TU ES MR. WHITE" : (lastUcState.myWord || "—");
      hintEl.textContent = lastUcState.myIsMrWhite
        ? "Tu n'as aucun mot. Écoute les autres et improvise !"
        : "Relâche pour masquer ton mot secret";
    } else {
      valEl.classList.add("hidden");
      hintEl.textContent = "Maintiens appuyé sur le sceau pour révéler ton mot";
    }
  }
  window.bindUndercoverControls = function() {
    const secretCard = document.getElementById("uc-secret-card");
    if (secretCard && !secretCard.dataset.bound) {
      secretCard.dataset.bound = "1";
      secretCard.addEventListener("pointerdown", (e) => { e.preventDefault(); setSecretVisible(true); });
      secretCard.addEventListener("pointerup", () => setSecretVisible(false));
      secretCard.addEventListener("pointerleave", () => setSecretVisible(false));
      secretCard.addEventListener("pointercancel", () => setSecretVisible(false));
    }

    const bindUcClick = (id, fn) => {
      const el = document.getElementById(id);
      if (el && !el.dataset.bound) {
        el.dataset.bound = "1";
        el.addEventListener("click", fn);
      }
    };
    bindUcClick("btn-uc-ready", () => {
      vibe(35);
      playMobileSfx("validate_ok");
      send({ type: "uc_action", action: "ready" });
    });
    bindUcClick("btn-uc-send-clue", () => {
      const inp = document.getElementById("uc-clue-input");
      const txt = inp ? inp.value.trim() : "";
      vibe(40);
      send({ type: "uc_action", action: "submit_clue", text: txt });
    });
    bindUcClick("btn-uc-send-mw", () => {
      const inp = document.getElementById("uc-mw-input");
      const txt = inp ? inp.value.trim() : "";
      if (inp) inp.value = "";
      vibe(45);
      send({ type: "uc_action", action: "mr_white_guess", text: txt });
    });
    bindUcClick("btn-uc-next-mission", () => {
      send({ type: "uc_action", action: "next_mission" });
    });
    bindUcClick("btn-uc-return-lobby", () => send({ type: "return_lobby" }));
    bindUcClick("btn-uc-go-lobby", () => send({ type: "return_lobby" }));
  };
  window.bindUndercoverControls();

  let lastUcVoteSig = "";

  window.handleUndercoverState = function(st) {
    lastUcState = st;
    window._lastUndercoverState = st;
    isEditingProfile = false;
    showScreen("screen-undercover");

    const me = (st.players || []).find((p) => p.id === myPlayerId);
    isHost = !!(me && me.isHost);
    $("btn-host-settings").classList.toggle("hidden", !isHost);
    document.getElementById("btn-uc-return-lobby")?.classList.toggle("hidden", !isHost);

    const subEl = document.getElementById("uc-m-sub");
    if (subEl) subEl.textContent = `DOSSIER AGENT • MISSION #${st.missionNumber} • TOUR ${st.roundNumber}`;

    const secretCard = document.getElementById("uc-secret-card");
    if (secretCard) secretCard.classList.toggle("hidden", st.phase === "GAME_OVER");
    setSecretVisible(st.phase !== "GAME_OVER" && ucWordVisible);

    const briefingBox = document.getElementById("uc-m-briefing");
    const clueBox = document.getElementById("uc-m-clue-box");
    const voteBox = document.getElementById("uc-m-vote-box");
    const mwBox = document.getElementById("uc-m-mrwhite-box");
    const waitBox = document.getElementById("uc-m-wait");
    const goBox = document.getElementById("uc-m-gameover");

    [briefingBox, clueBox, voteBox, mwBox, waitBox, goBox].forEach((el) => el?.classList.add("hidden"));

    if (!st.clueError && (st.phase !== "CLUE_TURN" || st.activeSpeakerId !== myPlayerId)) {
      const clueInp = document.getElementById("uc-clue-input");
      if (clueInp) clueInp.value = "";
    }

    if (!me) {
      waitBox?.classList.remove("hidden");
      document.getElementById("uc-m-wait-msg").textContent = "Partie en cours... Tu pourras jouer à la prochaine mission !";
    } else if (st.phase === "GAME_OVER") {
      goBox?.classList.remove("hidden");
      const badgeEl = document.getElementById("uc-m-go-badge");
      if (badgeEl) {
        badgeEl.textContent = st.winnerCamp === "UNDERCOVER" ? "VICTOIRE UNDERCOVER" : (st.winnerCamp === "MR_WHITE" ? "VICTOIRE MR. WHITE" : "VICTOIRE DES CIVILS");
      }
      document.getElementById("uc-m-go-title").textContent = st.winnerTitle || "Fin de mission";
      const wordsEl = document.getElementById("uc-m-go-words");
      if (wordsEl) {
        wordsEl.innerHTML = "";
        const cCard = document.createElement("div");
        cCard.className = "uc-go-word-box is-civil";
        cCard.innerHTML = "<small>MOT DES CIVILS</small>";
        const cw = document.createElement("strong");
        cw.textContent = st.civilWordReveal || "—";
        cCard.appendChild(cw);
        const uCard = document.createElement("div");
        uCard.className = "uc-go-word-box is-uc";
        uCard.innerHTML = "<small>MOT DE L'UNDERCOVER</small>";
        const uw = document.createElement("strong");
        uw.textContent = st.undercoverWordReveal || "—";
        uCard.appendChild(uw);
        wordsEl.appendChild(cCard);
        wordsEl.appendChild(uCard);
      }
      const rolesEl = document.getElementById("uc-m-go-roles");
      if (rolesEl) {
        rolesEl.innerHTML = "";
        (st.players || []).forEach((p) => {
          const pill = document.createElement("div");
          const r = p.revealedRole || "CIVIL";
          pill.className = `uc-go-role-pill role-${r.toLowerCase()}`;
          const img = document.createElement("img");
          img.src = playerAvatarSrc(p);
          img.alt = "";
          const txt = document.createElement("span");
          const rLabel = r === "UNDERCOVER" ? "UNDERCOVER" : (r === "MR_WHITE" ? "MR. WHITE" : "CIVIL");
          txt.textContent = `${(p.name || "").toUpperCase()} • ${rLabel}`;
          pill.appendChild(img);
          pill.appendChild(txt);
          rolesEl.appendChild(pill);
        });
      }
      document.getElementById("uc-m-go-host-actions")?.classList.toggle("hidden", !isHost);
    } else if (!me.alive && st.phase !== "MR_WHITE_GUESS") {
      waitBox?.classList.remove("hidden");
      document.getElementById("uc-m-wait-msg").textContent = "Tu es éliminé(e). Observe la fin de la mission sur la télé !";
    } else if (st.phase === "BRIEFING") {
      if (!me.ready) {
        briefingBox?.classList.remove("hidden");
      } else {
        waitBox?.classList.remove("hidden");
        document.getElementById("uc-m-wait-msg").textContent = "En attente des autres agents...";
      }
    } else if (st.phase === "CLUE_TURN") {
      if (st.activeSpeakerId === myPlayerId) {
        clueBox?.classList.remove("hidden");
        const errEl = document.getElementById("uc-clue-error");
        if (errEl) {
          errEl.textContent = st.clueError || "";
          errEl.classList.toggle("hidden", !st.clueError);
        }
      } else {
        waitBox?.classList.remove("hidden");
        const sp = (st.players || []).find((p) => p.id === st.activeSpeakerId);
        document.getElementById("uc-m-wait-msg").textContent = sp
          ? `${sp.name} est en train d'écrire son indice...`
          : "Tour d'indices en cours...";
      }
    } else if (st.phase === "DISCUSSION_VOTE") {
      if (!st.myVotedTargetId) {
        voteBox?.classList.remove("hidden");
        const listEl = document.getElementById("uc-vote-list");
        if (listEl) {
          const candidates = (st.players || []).filter((p) => p.alive && p.id !== myPlayerId);
          const vSig = `${st.missionNumber}|${st.roundNumber}|${candidates.map((p) => `${p.id}:${(p.clues || []).slice(-1)[0] || ""}`).join("|")}`;
          if (lastUcVoteSig !== vSig) {
            lastUcVoteSig = vSig;
            listEl.innerHTML = "";
            candidates.forEach((p) => {
              const b = document.createElement("button");
              b.type = "button";
              b.className = "btn-player-choice";
              const img = document.createElement("img");
              img.className = "choice-av";
              img.src = playerAvatarSrc(p);
              img.style.borderColor = COLOR_HEX[p.color] || "#fff8ee";
              img.alt = "";
              const meta = document.createElement("span");
              meta.className = "choice-meta";
              const nm = document.createElement("strong");
              nm.textContent = p.name;
              const sm = document.createElement("small");
              sm.textContent = (p.clues || []).slice(-1)[0] || "Aucun indice";
              meta.appendChild(nm);
              meta.appendChild(sm);
              b.appendChild(img);
              b.appendChild(meta);
              b.insertAdjacentHTML("beforeend", `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#f3d078" stroke-width="2.5"><polyline points="9 18 15 12 9 6"/></svg>`);
              b.onclick = () => {
                vibe(40);
                playMobileSfx("validate_ok");
                send({ type: "uc_action", action: "vote", targetId: p.id });
              };
              listEl.appendChild(b);
            });
          }
        }
      } else {
        waitBox?.classList.remove("hidden");
        document.getElementById("uc-m-wait-msg").textContent = "Vote enregistré ! En attente des autres agents...";
      }
    } else if (st.phase === "MR_WHITE_GUESS") {
      if (st.eliminatedPlayerId === myPlayerId) {
        mwBox?.classList.remove("hidden");
      } else {
        waitBox?.classList.remove("hidden");
        document.getElementById("uc-m-wait-msg").textContent = "Mr. White tente de deviner le mot des Civils...";
      }
    } else {
      waitBox?.classList.remove("hidden");
      document.getElementById("uc-m-wait-msg").textContent = st.statusBanner || "Regarde la télé...";
    }

    const cluesList = document.getElementById("uc-m-clues-list");
    if (cluesList) {
      cluesList.innerHTML = "";
      (st.players || []).forEach((p) => {
        const item = document.createElement("div");
        item.className = "player-item";
        const left = document.createElement("span");
        left.style.cssText = "display:flex;align-items:center;gap:8px;";
        const img = document.createElement("img");
        img.className = "mini-av";
        img.src = playerAvatarSrc(p);
        img.alt = "";
        const strong = document.createElement("strong");
        strong.textContent = p.name;
        left.appendChild(img);
        left.appendChild(strong);
        if (!p.alive) {
          const femSet = new Set(["chloé", "sarah", "emma", "léa", "julie", "camille", "manon", "clara", "zoé", "alice", "laura", "marie", "lucie", "inès", "jade"]);
          const stSpan = document.createElement("span");
          stSpan.textContent = femSet.has((p.name || "").trim().toLowerCase()) ? " (Éliminée)" : " (Éliminé)";
          stSpan.style.color = "#ff8a90";
          stSpan.style.fontSize = "11px";
          left.appendChild(stSpan);
        }
        item.appendChild(left);
        if (p.clues && p.clues.length > 0) {
          const chip = document.createElement("span");
          chip.className = "uc-m-clue-chip";
          chip.textContent = p.clues.join(" · ");
          item.appendChild(chip);
        } else {
          const empty = document.createElement("span");
          empty.style.cssText = "color:#9e9587;font-size:12px;";
          empty.textContent = "—";
          item.appendChild(empty);
        }
        cluesList.appendChild(item);
      });
    }
  };
})();


// ============================================================================
// SOLO — GAME SELECTOR & IN-GAME CONTROLLER (Néon Club 2026)
// ============================================================================
(() => {
  const COLOR_ORDER = { RUBY: 0, SAPPHIRE: 1, EMERALD: 2, AMBER: 3, WILD: 4 };
  const VALUE_ORDER = { N0: 0, N1: 1, N2: 2, N3: 3, N4: 4, N5: 5, N6: 6, N7: 7, N8: 8, N9: 9, SKIP: 10, REVERSE: 11, DRAW2: 12, WILD: 13, WILD4: 14 };
  const escSoloHtml = (s) => String(s || "").replace(/[&<>"']/g, (m) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[m]));
  let soloSortMode = "color"; // "custom" | "color" | "value" | "playable"
  let soloCustomOrder = [];
  let soloArrangeMode = false;
  let soloArrangePickId = null;
  let lastSoloState = null;
  let lastRenderedHandSig = "";
  let lastSoloTopSrc = "";
  let lastSoloMiniSig = "";
  let lastSoloSwapSig = "";

  const btnSolo = document.getElementById("btn-select-solo");
  if (btnSolo) {
    btnSolo.onclick = () => send({ type: "select_game", gameId: "solo" });
  }

  const stackToggle = document.getElementById("solo-toggle-stacking");
  const zsToggle = document.getElementById("solo-toggle-zeroseven");
  if (stackToggle) {
    stackToggle.onchange = () => send({ type: "solo_config", soloStacking: stackToggle.checked });
  }
  if (zsToggle) {
    zsToggle.onchange = () => send({ type: "solo_config", soloZeroSeven: zsToggle.checked });
  }

  const prevLobby = window.handleLobbyState;
  window.handleLobbyState = function(st) {
    document.body.classList.remove("solo-neon-mode");
    if (typeof prevLobby === "function") prevLobby(st);
    const gid = st.selectedGameId || "drunkopoly";
    const isSolo = gid === "solo";

    const maxEl = document.getElementById("lobby-max");
    if (maxEl && isSolo) maxEl.textContent = "8";

    const thumbEl = document.getElementById("selected-game-thumb");
    if (thumbEl && isSolo) thumbEl.src = "/tv/tex/cover_solo.jpg";

    const drunkCard = document.getElementById("lobby-drunkopoly-avatar-card");
    const soloBox = document.getElementById("solo-config-box");
    const titleEl = document.getElementById("selected-game-title");
    const descEl = document.getElementById("selected-game-desc");

    if (drunkCard && isSolo) drunkCard.classList.add("hidden");
    if (soloBox) soloBox.classList.toggle("hidden", !isSolo);
    if (btnSolo) btnSolo.classList.toggle("selected", isSolo);

    if (isSolo && titleEl && descEl) {
      titleEl.textContent = "Solo";
      descEl.textContent = "2–8 joueurs • Néon Club & Cumul +2/+4";
    }
    const stackEl = document.getElementById("solo-toggle-stacking");
    const zsEl = document.getElementById("solo-toggle-zeroseven");
    if (stackEl && typeof st.soloStacking === "boolean") stackEl.checked = st.soloStacking;
    if (zsEl && typeof st.soloZeroSeven === "boolean") zsEl.checked = st.soloZeroSeven;
  };

  function soloValLabel(v) {
    if (!v) return "?";
    if (v.startsWith("N")) return v.slice(1);
    switch (v) {
      case "SKIP": return "Ø";
      case "REVERSE": return "⇄";
      case "DRAW2": return "+2";
      case "WILD": return "★";
      case "WILD4": return "+4";
      default: return v;
    }
  }

  function soloColorFr(c) {
    switch (c) {
      case "RUBY": return "ROUGE";
      case "SAPPHIRE": return "BLEU";
      case "EMERALD": return "VERT";
      case "AMBER": return "JAUNE";
      case "WILD": return "JOKER";
      default: return "CHOIX";
    }
  }

  window.bindSoloControls = function() {
    const bindSoloClick = (id, fn) => {
      const el = document.getElementById(id);
      if (el && !el.dataset.bound) {
        el.dataset.bound = "1";
        el.addEventListener("click", fn);
      }
    };
    bindSoloClick("btn-solo-draw", () => {
      vibe(35);
      send({ type: "solo_action", action: "draw" });
    });
    bindSoloClick("btn-solo-pass", () => {
      vibe(25);
      send({ type: "solo_action", action: "pass_after_draw" });
    });
    bindSoloClick("btn-solo-call", () => {
      vibe([40, 30, 40]);
      playMobileSfx("bonus_jingle");
      send({ type: "solo_action", action: "call_solo" });
    });
    bindSoloClick("btn-solo-catch", () => {
      vibe([60, 40, 60]);
      send({ type: "solo_action", action: "catch_solo" });
    });
    document.querySelectorAll(".solo-color-btn").forEach((b) => {
      if (!b.dataset.bound) {
        b.dataset.bound = "1";
        b.addEventListener("click", () => {
          vibe(35);
          send({ type: "solo_action", action: "choose_color", soloColor: b.dataset.color });
        });
      }
    });
    bindSoloClick("btn-solo-next", () => {
      send({ type: "solo_action", action: "next_match" });
    });
    bindSoloClick("btn-solo-force-resume", () => {
      send({ type: "solo_action", action: "force_resume" });
    });
    bindSoloClick("btn-solo-return-lobby", () => send({ type: "return_lobby" }));
    bindSoloClick("btn-solo-go-lobby", () => send({ type: "return_lobby" }));
    bindSoloClick("btn-solo-sort-color", () => {
      soloArrangeMode = false; soloArrangePickId = null; soloSortMode = "color";
      updateSortButtons();
      if (lastSoloState) renderSoloHand(lastSoloState);
    });
    bindSoloClick("btn-solo-sort-value", () => {
      soloArrangeMode = false; soloArrangePickId = null; soloSortMode = "value";
      updateSortButtons();
      if (lastSoloState) renderSoloHand(lastSoloState);
    });
    bindSoloClick("btn-solo-sort-playable", () => {
      soloArrangeMode = false; soloArrangePickId = null; soloSortMode = "playable";
      updateSortButtons();
      if (lastSoloState) renderSoloHand(lastSoloState);
    });
    bindSoloClick("btn-solo-arrange", () => {
      soloArrangeMode = !soloArrangeMode;
      soloArrangePickId = null;
      updateSortButtons();
      if (lastSoloState) renderSoloHand(lastSoloState);
    });
  };
  window.bindSoloControls();

  function updateSortButtons() {
    document.getElementById("btn-solo-sort-color")?.classList.toggle("active", !soloArrangeMode && soloSortMode === "color");
    document.getElementById("btn-solo-sort-value")?.classList.toggle("active", !soloArrangeMode && soloSortMode === "value");
    document.getElementById("btn-solo-sort-playable")?.classList.toggle("active", !soloArrangeMode && soloSortMode === "playable");
    document.getElementById("btn-solo-arrange")?.classList.toggle("active", soloArrangeMode);
    document.getElementById("solo-arrange-hint")?.classList.toggle("hidden", !soloArrangeMode);
  }

  function renderSoloHand(st) {
    const rawHand = st.myHand || [];
    const playableSet = new Set(st.playableCardIds || []);
    const handMap = new Map(rawHand.map((c) => [c.id, c]));

    // Reconcile custom order
    soloCustomOrder = soloCustomOrder.filter((id) => handMap.has(id));
    rawHand.forEach((c) => {
      if (!soloCustomOrder.includes(c.id)) soloCustomOrder.push(c.id);
    });

    let ordered = soloCustomOrder.map((id) => handMap.get(id)).filter(Boolean);
    if (soloSortMode === "color") {
      ordered.sort((a, b) => (COLOR_ORDER[a.color] ?? 9) - (COLOR_ORDER[b.color] ?? 9) || (VALUE_ORDER[a.value] ?? 99) - (VALUE_ORDER[b.value] ?? 99));
      soloCustomOrder = ordered.map((c) => c.id);
    } else if (soloSortMode === "value") {
      ordered.sort((a, b) => (VALUE_ORDER[a.value] ?? 99) - (VALUE_ORDER[b.value] ?? 99) || (COLOR_ORDER[a.color] ?? 9) - (COLOR_ORDER[b.color] ?? 9));
      soloCustomOrder = ordered.map((c) => c.id);
    } else if (soloSortMode === "playable") {
      ordered.sort((a, b) => {
        const pa = playableSet.has(a.id) ? 0 : 1;
        const pb = playableSet.has(b.id) ? 0 : 1;
        if (pa !== pb) return pa - pb;
        return (COLOR_ORDER[a.color] ?? 9) - (COLOR_ORDER[b.color] ?? 9) || (VALUE_ORDER[a.value] ?? 99) - (VALUE_ORDER[b.value] ?? 99);
      });
      soloCustomOrder = ordered.map((c) => c.id);
    }

    const countEl = document.getElementById("solo-m-hand-count");
    if (countEl) countEl.textContent = String(ordered.length);

    const isMyTurnNow = st.currentTurnId === myPlayerId && (st.phase === "PLAYING" || st.phase === "DRAWN_DECISION");
    const handSig = [
      st.phase,
      st.currentTurnId || "",
      isMyTurnNow ? "1" : "0",
      soloSortMode,
      soloArrangeMode ? "A1" : "A0",
      soloArrangePickId || "",
      ordered.map((c) => c.id).join(","),
      (st.playableCardIds || []).join(",")
    ].join("|");
    const handEl = document.getElementById("solo-m-hand");
    if (!handEl) return;
    if (handEl.children.length > 0 && handSig === lastRenderedHandSig) return;
    lastRenderedHandSig = handSig;
    handEl.classList.toggle("dense", ordered.length >= 10);
    handEl.innerHTML = "";
    ordered.forEach((c) => {
      const canPlay = playableSet.has(c.id);
      const cName = (c.color || "RUBY").toLowerCase();
      const vName = (c.value || "N0").toLowerCase();
      const btn = document.createElement("button");
      btn.type = "button";
      const isPicked = soloArrangeMode && soloArrangePickId === c.id;
      btn.className = `solo-m-card-btn ${soloArrangeMode ? (isPicked ? "arrange-selected" : "") : (canPlay ? "playable" : "disabled")}`;
      btn.innerHTML = `<img class="solo-m-card-img" src="/tv/tex/sc_${cName}_${vName}.jpg" alt="" />`;
      btn.disabled = !soloArrangeMode && !canPlay;
      btn.onclick = () => {
        if (soloArrangeMode) {
          vibe(20);
          if (!soloArrangePickId) {
            soloArrangePickId = c.id;
          } else if (soloArrangePickId === c.id) {
            soloArrangePickId = null;
          } else {
            const fromIdx = soloCustomOrder.indexOf(soloArrangePickId);
            const toIdx = soloCustomOrder.indexOf(c.id);
            if (fromIdx >= 0 && toIdx >= 0) {
              const [moved] = soloCustomOrder.splice(fromIdx, 1);
              soloCustomOrder.splice(toIdx, 0, moved);
              soloSortMode = "custom";
              updateSortButtons();
            }
            soloArrangePickId = null;
          }
          renderSoloHand(st);
          return;
        }
        if (!canPlay) return;
        vibe(30);
        playMobileSfx("card_flip");
        send({ type: "solo_action", action: "play_card", cardId: c.id });
      };
      handEl.appendChild(btn);
    });
  }

  window.handleSoloState = function(st) {
    lastSoloState = st;
    isEditingProfile = false;
    showScreen("screen-solo");

    const me = (st.players || []).find((p) => p.id === myPlayerId);
    isHost = !!(me && me.isHost);
    $("btn-host-settings").classList.toggle("hidden", !isHost);
    document.getElementById("btn-solo-return-lobby")?.classList.toggle("hidden", !isHost);

    const activeColorLower = (st.activeColor || "RUBY").toLowerCase();
    const pill = document.getElementById("solo-m-color-pill");
    if (pill) {
      pill.textContent = soloColorFr(st.activeColor);
      pill.className = `solo-m-color-pill ${activeColorLower}`;
    }

    const dirTextEl = document.getElementById("solo-m-dir-text");
    const dirSvgEl = document.getElementById("solo-m-dir-svg");
    if (dirTextEl) {
      dirTextEl.textContent = st.direction === -1 ? "ANTI-HORAIRE" : "HORAIRE";
    }
    if (dirSvgEl) {
      dirSvgEl.style.transform = st.direction === -1 ? "scaleX(-1)" : "";
    }

    const topImg = document.getElementById("solo-m-top-card");
    const topWrap = document.getElementById("solo-m-top-wrap");
    if (topImg && st.topCard) {
      const tc = (st.topCard.color || "RUBY").toLowerCase();
      const tv = (st.topCard.value || "N0").toLowerCase();
      const nextTopSrc = `/tv/tex/sc_${tc}_${tv}.jpg`;
      if (nextTopSrc !== lastSoloTopSrc) {
        lastSoloTopSrc = nextTopSrc;
        topImg.src = nextTopSrc;
      }
    }
    if (topWrap) {
      topWrap.className = `solo-m-top-wrap ${activeColorLower}`;
    }

    const COLOR_BORDER = { RED: "#e53935", BLUE: "#1e88e5", GREEN: "#43a047", YELLOW: "#fdd835", PURPLE: "#8e24aa", WHITE: "#f5f5f5" };
    const oppMini = document.getElementById("solo-m-players-mini");
    const miniSig = (st.players || []).map((p) => `${p.id}:${p.color}:${p.cardCount}:${p.id === st.currentTurnId ? 1 : 0}:${p.calledSolo ? 1 : 0}`).join("|");
    if (oppMini && miniSig !== lastSoloMiniSig) {
      lastSoloMiniSig = miniSig;
      oppMini.innerHTML = "";
      (st.players || []).forEach((p) => {
        const chip = document.createElement("span");
        const activeTurn = p.id === st.currentTurnId;
        chip.className = `solo-mini-player${activeTurn ? " turn" : ""}${p.id === myPlayerId ? " me" : ""}`;
        const dot = document.createElement("span");
        dot.className = "solo-mini-dot";
        dot.style.background = COLOR_BORDER[p.color] || "#00d9ff";
        const lbl = document.createElement("span");
        lbl.className = "solo-mini-lbl";
        lbl.textContent = `${p.id === myPlayerId ? "Toi" : p.name}\u00A0: ${p.cardCount}`;
        chip.appendChild(dot);
        chip.appendChild(lbl);
        oppMini.appendChild(chip);
      });
    }

    const tFill = document.getElementById("solo-m-timer-fill");
    const tSec = document.getElementById("solo-m-timer-sec");
    if (tFill && tSec) {
      const maxS = Math.max(1, st.turnMaxSec || 30);
      const curS = Math.max(0, st.turnTimerSec ?? maxS);
      const pct = Math.min(100, Math.max(0, (curS / maxS) * 100));
      tFill.style.width = `${pct.toFixed(1)}%`;
      tSec.textContent = `${curS}s`;
    }

    const isColorPick = st.currentTurnId === myPlayerId && st.phase === "CHOOSE_COLOR";
    const isSwapPick = st.currentTurnId === myPlayerId && st.phase === "CHOOSE_SWAP_TARGET";
    const isDrawnDecision = st.currentTurnId === myPlayerId && st.phase === "DRAWN_DECISION";
    const isMyTurn = st.currentTurnId === myPlayerId && (st.phase === "PLAYING" || isDrawnDecision);
    const statusEl = document.getElementById("solo-m-status");
    if (statusEl) {
      if (st.isPaused) {
        statusEl.textContent = "Partie en pause";
      } else if (isColorPick) {
        statusEl.textContent = "Choisis la nouvelle couleur !";
      } else if (isSwapPick) {
        statusEl.textContent = "Choisis avec qui échanger ta main !";
      } else if (isDrawnDecision) {
        statusEl.textContent = "Carte piochée jouable ! Joue-la ou passe.";
      } else if (isMyTurn) {
        statusEl.textContent = st.pendingDrawCount > 0
          ? `À TON TOUR ! +2/+4 ou pioche ${st.pendingDrawCount}`
          : "C'est à ton tour !";
      } else {
        statusEl.textContent = st.statusBanner || "Regarde la télé...";
      }
    }
    if (tFill) tFill.className = `solo-m-timer-fill ${activeColorLower}`;

    const drawBtn = document.getElementById("btn-solo-draw");
    const drawLbl = document.getElementById("solo-m-draw-label");
    const canDraw = !st.isPaused && st.currentTurnId === myPlayerId && st.phase === "PLAYING";
    if (drawBtn) {
      drawBtn.disabled = !canDraw;
      drawBtn.classList.toggle("active-turn", canDraw);
      drawBtn.closest(".solo-m-pile-col")?.classList.toggle("draw-disabled", !canDraw);
    }
    const passBtn = document.getElementById("btn-solo-pass");
    if (passBtn) {
      passBtn.classList.toggle("hidden", !(!st.isPaused && isDrawnDecision));
    }
    if (drawLbl) {
      drawLbl.textContent = (canDraw && st.pendingDrawCount > 0)
        ? `PIOCHER +${st.pendingDrawCount}`
        : (canDraw ? `PIOCHER (${st.drawPileCount ?? 0})` : `PIOCHE (${st.drawPileCount ?? 0})`);
    }

    const callBtn = document.getElementById("btn-solo-call");
    if (callBtn) {
      const canCall = !st.isPaused && me && me.cardCount === 1 && !me.calledSolo && st.phase !== "GAME_OVER";
      callBtn.classList.toggle("hidden", !canCall);
    }

    const catchBtn = document.getElementById("btn-solo-catch");
    if (catchBtn) {
      const canCatch = !st.isPaused && st.vulnerableSoloId && st.vulnerableSoloId !== myPlayerId && st.phase !== "GAME_OVER";
      catchBtn.classList.toggle("hidden", !canCatch);
    }

    const colorBox = document.getElementById("solo-m-color-box");
    if (colorBox) {
      colorBox.classList.toggle("hidden", !(!st.isPaused && st.phase === "CHOOSE_COLOR" && st.currentTurnId === myPlayerId));
    }

    const swapBox = document.getElementById("solo-m-swap-box");
    if (swapBox) {
      const showSwap = !st.isPaused && st.phase === "CHOOSE_SWAP_TARGET" && st.currentTurnId === myPlayerId;
      swapBox.classList.toggle("hidden", !showSwap);
      if (showSwap) {
        const swapSig = (st.players || []).filter((p) => p.id !== myPlayerId).map((p) => `${p.id}:${p.cardCount}`).join("|");
        const listEl = document.getElementById("solo-m-swap-list");
        if (listEl && swapSig !== lastSoloSwapSig) {
          lastSoloSwapSig = swapSig;
          listEl.innerHTML = "";
          (st.players || []).filter((p) => p.id !== myPlayerId).forEach((p) => {
            const pCol = COLOR_BORDER[p.color] || "#00d9ff";
            const avSrc = p.selfieBase64 ? `data:image/jpeg;base64,${p.selfieBase64}` : `/tv/tex/${(p.avatar || "avatar_1")}.jpg`;
            const cardsTxt = `${p.cardCount} carte${p.cardCount > 1 ? "s" : ""}`;
            const b = document.createElement("button");
            b.type = "button";
            b.className = "solo-swap-target-btn";
            b.style.setProperty("--swap-accent", pCol);
            b.innerHTML = `
              <span class="solo-swap-left">
                <span class="solo-swap-bar" style="background:${pCol}"></span>
                <img class="solo-swap-av" src="${avSrc}" alt="" style="border-color:${pCol}" />
                <span class="solo-swap-meta">
                  <span class="solo-swap-name">${escSoloHtml(p.name)}</span>
                  <span class="solo-swap-count">${cardsTxt}</span>
                </span>
              </span>
              <span class="solo-swap-icon" aria-hidden="true">
                <svg width="20" height="20" viewBox="0 0 24 24" fill="none">
                  <path d="M4 8h13l-3.5-3.5M20 16H7l3.5 3.5" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"/>
                </svg>
              </span>`;
            b.onclick = () => {
              vibe(30);
              send({ type: "solo_action", action: "choose_swap", targetId: p.id });
            };
            listEl.appendChild(b);
          });
        }
      } else {
        lastSoloSwapSig = "";
      }
    }

    const pauseBox = document.getElementById("solo-m-pause-box");
    if (pauseBox) {
      pauseBox.classList.toggle("hidden", !st.isPaused || st.phase === "GAME_OVER");
      if (st.isPaused) {
        const pm = document.getElementById("solo-m-pause-msg");
        if (pm) pm.textContent = `Joueur déconnecté : ${(st.disconnectedPlayers || []).join(", ")}`;
        document.getElementById("btn-solo-force-resume")?.classList.toggle("hidden", !isHost);
      }
    }

    const statusCardEl = document.getElementById("solo-m-status-card");
    if (statusCardEl) statusCardEl.classList.toggle("hidden", st.phase === "GAME_OVER");
    const hdrLobbyBtn = document.getElementById("btn-solo-return-lobby");
    if (hdrLobbyBtn) hdrLobbyBtn.classList.toggle("hidden", !isHost || st.phase === "GAME_OVER");
    const pillsEl = document.querySelector("#screen-solo .solo-m-pills");
    if (pillsEl) pillsEl.classList.toggle("hidden", st.phase === "GAME_OVER");
    const screenSoloEl = document.getElementById("screen-solo");
    if (screenSoloEl) screenSoloEl.classList.toggle("is-gameover", st.phase === "GAME_OVER");

    const goBox = document.getElementById("solo-m-gameover");
    if (goBox) {
      goBox.classList.toggle("hidden", st.phase !== "GAME_OVER");
      if (st.phase === "GAME_OVER") {
        document.getElementById("solo-m-go-title").textContent = `${st.winnerName || "Un joueur"} remporte la manche\u00A0!`;
        document.getElementById("solo-m-go-host")?.classList.toggle("hidden", !isHost);
        document.getElementById("solo-m-go-wait")?.classList.toggle("hidden", isHost);
        const rankEl = document.getElementById("solo-m-ranking");
        if (rankEl) {
          const sorted = [...(st.players || [])].sort((a, b) => (a.cardCount || 0) - (b.cardCount || 0));
          let effRank = 0;
          rankEl.innerHTML = sorted.map((p, idx) => {
            if (idx > 0 && (p.cardCount || 0) > (sorted[idx - 1].cardCount || 0)) effRank = idx;
            const av = p.selfieBase64 ? `data:image/jpeg;base64,${p.selfieBase64}` : `/tv/tex/${(p.avatar || "avatar_1")}.jpg`;
            const pCol = COLOR_BORDER[p.color] || "#00d9ff";
            const rankCls = effRank === 0 ? "leader" : (effRank === 1 ? "silver" : (effRank === 2 ? "bronze" : "slate"));
            const cardsTxt = p.cardCount === 0 ? "VAINQUEUR" : `${p.cardCount} carte${p.cardCount > 1 ? "s" : ""}`;
            return `<div class="solo-m-rank-row ${rankCls}"><div class="solo-m-rank-left"><span class="solo-m-rank-num">#${effRank + 1}</span><img class="solo-m-rank-av" style="border-color:${pCol}" src="${av}" alt="" /><span class="solo-m-rank-name">${escSoloHtml(p.name)}</span></div><span class="solo-m-rank-cards">${cardsTxt}</span></div>`;
          }).join("");
        }
      }
    }
    const handWrapEl = document.querySelector(".solo-m-hand-wrap");
    if (handWrapEl) handWrapEl.classList.toggle("hidden", st.phase === "GAME_OVER");

    updateSortButtons();
    renderSoloHand(st);
  };
})();

// === DRUNKOPOLY BLACK EDITION MOBILE HOOKS ===
(function () {
  const dieTap = document.getElementById("drunk-die-tap");
  if (dieTap) {
    dieTap.addEventListener("click", () => {
      document.getElementById("btn-roll")?.click();
    });
  }
  const btnRules = document.getElementById("btn-drunk-rules");
  const modalRules = document.getElementById("drunk-rules-modal");
  const btnCloseRules = document.getElementById("btn-close-drunk-rules");
  if (btnRules && modalRules) {
    btnRules.addEventListener("click", () => modalRules.classList.remove("hidden"));
  }
  if (btnCloseRules && modalRules) {
    btnCloseRules.addEventListener("click", () => modalRules.classList.add("hidden"));
  }
  const btnToast = document.getElementById("btn-drunk-toast");
  if (btnToast) {
    btnToast.addEventListener("click", () => {
      vibe([40, 30, 40]);
      playMobileSfx("glass_clink");
      const orig = btnToast.innerHTML;
      btnToast.textContent = "Santé !";
      setTimeout(() => { btnToast.innerHTML = orig; }, 1200);
    });
  }
  const btnCards = document.getElementById("btn-drunk-cards");
  if (btnCards && modalRules) {
    btnCards.addEventListener("click", () => modalRules.classList.remove("hidden"));
  }
})();


// === CASSE ROYAL MOBILE CONTROLLER ===
(function initCasseRoyalMobile() {
  const btnSelectCasse = document.getElementById("btn-select-casse-royal");
  if (btnSelectCasse) {
    btnSelectCasse.onclick = () => send({ type: "select_game", gameId: "casse_royal" });
  }
  const btnSelectSoif = document.getElementById("btn-select-soif");
  if (btnSelectSoif) {
    btnSelectSoif.onclick = () => send({ type: "select_game", gameId: "soif_de_pouvoir" });
  }

  const aperoToggle = document.getElementById("casse-toggle-apero");
  if (aperoToggle) {
    aperoToggle.onchange = () => send({ type: "set_casse_apero", casseAperoMode: aperoToggle.checked });
  }

  const prevLobbyCasse = window.handleLobbyState;
  window.handleLobbyState = function(st) {
    if (typeof prevLobbyCasse === "function") prevLobbyCasse(st);
    const gid = st.selectedGameId || "drunkopoly";
    const isCasse = gid === "casse_royal";
    const isSoif = gid === "soif_de_pouvoir";
    const isBlindTest = gid === "blindtest";
    const isSansGene = gid === "sans_gene";
    const isPicasso = gid === "picasso";
    const isDixCord = gid === "dix_cord";
    const isBancal = gid === "bancal";
    const isMieuxAvant = gid === "mieux_avant";

    const maxEl = document.getElementById("lobby-max");
    if (maxEl && isCasse) maxEl.textContent = "8";
    if (maxEl && isSoif) maxEl.textContent = "6";
    if (maxEl && isBlindTest) maxEl.textContent = "12";
    if (maxEl && isSansGene) maxEl.textContent = "12";
    if (maxEl && isPicasso) maxEl.textContent = "12";
    if (maxEl && isDixCord) maxEl.textContent = "11";
    if (maxEl && isBancal) maxEl.textContent = "8";
    if (maxEl && isMieuxAvant) maxEl.textContent = "12";

    const thumbEl = document.getElementById("selected-game-thumb");
    if (thumbEl && isCasse) thumbEl.src = "/tv/tex/cover_casse_royal.jpg";
    if (thumbEl && isSoif) thumbEl.src = "/tv/tex/cover_soif_de_pouvoir.jpg";
    if (thumbEl && isBlindTest) thumbEl.src = "/tv/tex/cover_blindtest.jpg";
    if (thumbEl && isSansGene) thumbEl.src = "/tv/tex/cover_sans_gene.jpg";
    if (thumbEl && isPicasso) thumbEl.src = "/tv/tex/cover_picasso.jpg";
    if (thumbEl && isDixCord) thumbEl.src = "/tv/tex/cover_dix_cord.jpg";
    if (thumbEl && isBancal) thumbEl.src = "/tv/tex/cover_bancal.jpg";
    if (thumbEl && isMieuxAvant) thumbEl.src = "/tv/tex/cover_mieux_avant.jpg";

    const drunkCard = document.getElementById("lobby-drunkopoly-avatar-card");
    const casseBox = document.getElementById("casse-config-box");
    const titleEl = document.getElementById("selected-game-title");
    const descEl = document.getElementById("selected-game-desc");

    if (drunkCard && (isCasse || isSoif || isBlindTest || isSansGene || isPicasso || isDixCord || isBancal)) drunkCard.classList.add("hidden");
    if (casseBox) casseBox.classList.toggle("hidden", !isCasse);
    const soifBox = document.getElementById("soif-config-box");
    if (soifBox) soifBox.classList.toggle("hidden", !isSoif);
    const btBox = document.getElementById("blindtest-config-box");
    if (btBox) btBox.classList.toggle("hidden", !isBlindTest);
    const sgBox = document.getElementById("sans-gene-config-box");
    if (sgBox) sgBox.classList.toggle("hidden", !isSansGene);
    const picBox = document.getElementById("picasso-config-box");
    if (picBox) picBox.classList.toggle("hidden", !isPicasso);
    const dcBox = document.getElementById("dix-cord-config-box");
    if (dcBox) dcBox.classList.toggle("hidden", !isDixCord);
    const bcBox = document.getElementById("bancal-config-box");
    if (bcBox) bcBox.classList.toggle("hidden", !isBancal);
    const maBox = document.getElementById("mieux-avant-config-box");
    if (maBox) maBox.classList.toggle("hidden", !isMieuxAvant);
    if (isMieuxAvant) {
      const dec = st.maDecade || 1980;
      [1960, 1970, 1980, 1990, 2000, 2010].forEach((d) => {
        const b = document.getElementById(`btn-ma-dec-${d}`);
        if (b) b.className = `btn btn-small ${dec === d ? "btn-primary" : "btn-outline"}`;
      });
      const sec = st.maClipSeconds || 20;
      [10, 15, 20].forEach((s) => {
        const b = document.getElementById(`btn-ma-sec-${s}`);
        if (b) b.className = `btn btn-small ${sec === s ? "btn-primary" : "btn-outline"}`;
      });
    }
    if (btnSelectCasse) btnSelectCasse.classList.toggle("selected", isCasse);
    if (btnSelectSoif) btnSelectSoif.classList.toggle("selected", isSoif);
    document.getElementById("btn-select-blindtest")?.classList.toggle("selected", isBlindTest);
    const sgTile = document.getElementById("btn-select-sans-gene");
    sgTile?.classList.toggle("selected", isSansGene);
    const picTile = document.getElementById("btn-select-picasso");
    picTile?.classList.toggle("selected", isPicasso);
    const dcTile = document.getElementById("btn-select-dix-cord");
    dcTile?.classList.toggle("selected", isDixCord);
    const bcTile = document.getElementById("btn-select-bancal");
    bcTile?.classList.toggle("selected", isBancal);
    if (isSansGene && sgTile) {
      sgTile.scrollIntoView({ behavior: "smooth", block: "nearest", inline: "center" });
    }
    if (isPicasso && picTile) {
      picTile.scrollIntoView({ behavior: "smooth", block: "nearest", inline: "center" });
    }
    if (isDixCord && dcTile) {
      dcTile.scrollIntoView({ behavior: "smooth", block: "nearest", inline: "center" });
    }
    if (isBancal && bcTile) {
      bcTile.scrollIntoView({ behavior: "smooth", block: "nearest", inline: "center" });
    }
    const bcMode = st.bancalMode || "race30";
    ["race30", "survival"].forEach((m) => {
      const b = document.getElementById(`btn-bc-mode-${m}`);
      if (b) b.className = `btn btn-small ${bcMode === m ? "btn-primary" : "btn-outline"}`;
    });
    const bcDiff = st.bancalDifficulty || "normal";
    ["normal", "unstable"].forEach((d) => {
      const b = document.getElementById(`btn-bc-diff-${d}`);
      if (b) b.className = `btn btn-small ${bcDiff === d ? "btn-primary" : "btn-outline"}`;
    });
    const bcAtkBtn = document.getElementById("btn-bc-atk-on");
    if (bcAtkBtn) {
      const on = st.bancalAttacks !== false;
      bcAtkBtn.className = `btn btn-small ${on ? "btn-primary" : "btn-outline"}`;
      bcAtkBtn.textContent = on ? "Attaques : OUI" : "Attaques : NON";
    }
    const bcHint = document.getElementById("bc-min-players-hint");
    if (bcHint) bcHint.classList.toggle("hidden", !isBancal || (st.players && st.players.length >= 2));
    const dcRounds = st.dixCordRounds || 5;
    [3, 5, 7].forEach((r) => {
      const b = document.getElementById(`btn-dc-rounds-${r}`);
      if (b) b.className = `btn btn-small ${dcRounds === r ? "btn-primary" : "btn-outline"}`;
    });
    const dcSec = typeof st.dixCordWriteSeconds === "number" ? st.dixCordWriteSeconds : 60;
    [0, 45, 60, 90].forEach((sec) => {
      const b = document.getElementById(`btn-dc-sec-${sec}`);
      if (b) b.className = `btn btn-small ${dcSec === sec ? "btn-primary" : "btn-outline"}`;
    });
    const dcLives = st.dixCordLives || 4;
    [3, 4, 5].forEach((lv) => {
      const b = document.getElementById(`btn-dc-lives-${lv}`);
      if (b) b.className = `btn btn-small ${dcLives === lv ? "btn-primary" : "btn-outline"}`;
    });
    const dcHint = document.getElementById("dc-min-players-hint");
    if (dcHint) dcHint.classList.toggle("hidden", !isDixCord || (st.players && st.players.length >= 3));
    const picDiff = st.picassoDifficulty || "classique";
    ["classique", "facile", "moyen", "difficile"].forEach((diff) => {
      const b = document.getElementById(`btn-pic-diff-${diff}`);
      if (b) b.className = `btn btn-small ${picDiff === diff ? "btn-primary" : "btn-outline"}`;
    });
    const picSec = st.picassoDrawSeconds || 60;
    [30, 45, 60, 90, 120].forEach((sec) => {
      const b = document.getElementById(`btn-pic-sec-${sec}`);
      if (b) b.className = `btn btn-small ${picSec === sec ? "btn-primary" : "btn-outline"}`;
    });
    const picHint = document.getElementById("pic-min-players-hint");
    if (picHint) picHint.classList.toggle("hidden", !isPicasso || (st.players && st.players.length >= 2));
    const sgPts = st.sgTargetScore || 7;
    [5, 7, 10].forEach((pts) => {
      const b = document.getElementById(`btn-sg-pts-${pts}`);
      if (b) b.className = `btn btn-small ${sgPts === pts ? "btn-primary" : "btn-outline"}`;
    });
    const sgMode = st.sgMode || "mixte";
    ["famille", "adulte", "mixte"].forEach((mode) => {
      const b = document.getElementById(`btn-sg-mode-${mode}`);
      if (b) b.className = `btn btn-small ${sgMode === mode ? "btn-primary" : "btn-outline"}`;
    });
    const sgFree = st.sgFreeCard !== false;
    const btnFreeOn = document.getElementById("btn-sg-free-on");
    const btnFreeOff = document.getElementById("btn-sg-free-off");
    if (btnFreeOn) btnFreeOn.className = `btn btn-small ${sgFree ? "btn-primary" : "btn-outline"}`;
    if (btnFreeOff) btnFreeOff.className = `btn btn-small ${!sgFree ? "btn-primary" : "btn-outline"}`;
    const sgHint = document.getElementById("sg-min-players-hint");
    if (sgHint) sgHint.classList.toggle("hidden", !isSansGene || (st.players && st.players.length >= 3));
    const aperoEl = document.getElementById("casse-toggle-apero");
    if (aperoEl && typeof st.casseAperoMode === "boolean") {
      aperoEl.checked = st.casseAperoMode;
    }

    if (isCasse && titleEl && descEl) {
      titleEl.textContent = "Casse Royal";
      descEl.textContent = "4–8 joueurs • Braquage, Bluff & Verrous";
    }
    if (isSoif && titleEl && descEl) {
      titleEl.textContent = "Soif de Pouvoir";
      descEl.textContent = "2–6 joueurs • Plateau 4K, Dé de Rapidité & Enchères";
    }
    if (isBlindTest && titleEl && descEl) {
      titleEl.textContent = "Blind Test";
      descEl.textContent = "2–12 joueurs • QCM, Clavier & Buzzer Live";
    }
    if (isSansGene && titleEl && descEl) {
      titleEl.textContent = "Sans Gêne";
      descEl.textContent = "3–12 joueurs • Famille / +18";
    }
    if (isPicasso && titleEl && descEl) {
      titleEl.textContent = "Picasso de Wish";
      descEl.textContent = "2–12 joueurs • Téléphone arabe";
    }
    if (isDixCord && titleEl && descEl) {
      titleEl.textContent = "Dix-Cord";
      descEl.textContent = "3–11 joueurs • Coopératif 1 à 10";
    }
    if (isBancal && titleEl && descEl) {
      titleEl.textContent = "Bancal !";
      descEl.textContent = "2–8 joueurs • Tours en bois & attaques";
    }
  };
})();

function handleSoifState(state) {
  if (!state) return;
  window.lastSoifState = state;
  const screen = document.getElementById("soif-screen");
  if (!screen) return;

  const returnBtn = document.getElementById("btn-soif-return-lobby");
  if (returnBtn) {
    returnBtn.classList.toggle("hidden", !isHost);
    if (!returnBtn.dataset.bound) {
      returnBtn.dataset.bound = "1";
      let armed = false;
      returnBtn.onclick = () => {
        if (!armed) {
          armed = true;
          returnBtn.textContent = "Quitter ?";
          returnBtn.style.borderColor = "#ef4444";
          setTimeout(() => { armed = false; returnBtn.textContent = "Salon"; returnBtn.style.borderColor = ""; }, 3000);
          return;
        }
        armed = false;
        send({ type: "return_lobby" });
      };
    }
  }

  function renderMiniDieSvg(val, isRed) {
    let imgSrc = "";
    let altTxt = String(val || "1");
    if (isRed) {
      const upper = String(val || "1").toUpperCase();
      const key = upper === "ECLAIR" ? "eclair" : (upper === "BUS" ? "bus" : String(Math.max(1, Math.min(3, parseInt(val, 10) || 1))));
      imgSrc = `/tv/soif_de_pouvoir/dice/speed_${key}.webp`;
    } else {
      const n = Math.max(1, Math.min(6, parseInt(val, 10) || 1));
      imgSrc = `/tv/soif_de_pouvoir/dice/white_${n}.webp`;
    }
    return `<span class="soif-svg-die${isRed ? " red" : ""}"><img src="${imgSrc}" alt="${altTxt}" /></span>`;
  }

  const dicePill = document.getElementById("soif-dice-pill");
  if (dicePill) {
    if (state.lastDice && state.phase !== "GAME_OVER") {
      const d = state.lastDice;
      const hasSpd = state.mode === "turbo" && !!d.speedDie;
      const isTriple = hasSpd && d.die1 === d.die2 && d.speedDie === String(d.die1);
      const tag = isTriple ? "TRIPLE !" : (d.isDouble ? "DOUBLE !" : `${d.totalMove} cases`);
      const spdHtml = hasSpd ? renderMiniDieSvg(d.speedDie, true) : "";
      dicePill.innerHTML = `${renderMiniDieSvg(d.die1, false)}${renderMiniDieSvg(d.die2, false)}${spdHtml}<span class="soif-dice-total">${tag}</span>`;
      dicePill.classList.remove("hidden");
    } else {
      dicePill.classList.add("hidden");
    }
  }

  const modeMap = { turbo: "MODE TURBO", vip_rush: "RUÉE VIP", classic: "SOIRÉE CLASSIQUE" };
  const modeChrono = document.getElementById("soif-mode-chrono");
  if (modeChrono) {
    modeChrono.textContent = `${modeMap[state.mode] || "MODE TURBO"} • MANCHE ${state.turnNumber || 1}`;
  }
  if (!window.soifTiles && !window._soifTilesFetching) {
    window._soifTilesFetching = true;
    window.soifTiles = [];
    fetch("/api/soif/tiles").then(r => r.json()).then(t => {
      window.soifTiles = t || [];
      if (window.lastSoifState) handleSoifState(window.lastSoifState);
    }).catch(() => { window._soifTilesFetching = false; });
  }

  const me = (state.players || []).find(p => p.id === myPlayerId) || (state.players || [])[0];
  const myId = me ? me.id : "";
  const isMyTurn = state.currentPlayerId === myId;

  function formatEur(n) {
    return String(Math.round(n || 0)).replace(/\B(?=(\d{3})+(?!\d))/g, " ") + " €";
  }

  if (me) {
    const avImg = document.getElementById("soif-avatar-img");
    if (avImg) {
      avImg.src = me.avatarUrl && me.avatarUrl.startsWith("data:") ? me.avatarUrl : `/tv/${me.avatarUrl || "tex/avatar_1.jpg"}`;
      if (avImg.parentElement && me.colorHex) avImg.parentElement.style.borderColor = me.colorHex;
    }
    document.getElementById("soif-p-name").textContent = me.name;
    document.getElementById("soif-cash").textContent = formatEur(me.cash);
    document.getElementById("soif-net").textContent = `Patrimoine : ${formatEur(me.netWorth)}`;
  }

  const isGameOver = state.phase === "GAME_OVER";
  const banner = document.getElementById("soif-turn-banner");
  if (banner) {
    banner.classList.toggle("hidden", isGameOver);
    banner.textContent = isGameOver
      ? "Partie terminée"
      : (me && me.bankrupt)
        ? "Vous êtes en faillite (spectateur)"
        : isMyTurn
          ? (state.phase === "ROLL" ? "C'est à ton tour — Lance les dés !" : "C'est à ton tour — Décision requise")
          : `Tour de ${state.currentPlayerName}`;
    banner.className = "soif-turn-banner" + (isGameOver ? " hidden" : "") + (isMyTurn && !isGameOver && !(me && me.bankrupt) ? " my-turn" : "");
  }

  // Update Property Deed card on phone with real current tile (tucked away during Triple / Game Over)
  const deedCardEl = document.getElementById("soif-deed-card");
  if (deedCardEl) {
    deedCardEl.classList.toggle("hidden", isGameOver || (isMyTurn && state.phase === "CHOOSE_TRIPLE"));
  }
  const quickGridEl = document.querySelector(".soif-quick-grid");
  if (quickGridEl) quickGridEl.classList.toggle("hidden", isGameOver);
  const empFooterEl = document.querySelector(".soif-empire-footer");
  if (empFooterEl) empFooterEl.classList.toggle("hidden", isGameOver);
  const deedName = document.getElementById("soif-deed-name");
  const deedSub = document.getElementById("soif-deed-sub");
  const deedMeta = document.getElementById("soif-deed-meta");
  const deedRents = document.getElementById("soif-deed-rents");
  const deedBanner = document.getElementById("soif-deed-banner");
  if (deedName) {
    const tName = state.currentTileName || "L'APÉRO COMMENCE";
    const isStart = tName.toUpperCase().includes("APÉRO COMMENCE");
    const curPos = (state.players || []).find(p => p.id === state.currentPlayerId)?.position;
    const curTileObj = curPos != null && window.soifTiles ? window.soifTiles[curPos] : null;
    const mobSubMap = {
      BROWN: "QUARTIER POPULAIRE", LIGHT_BLUE: "QUARTIER POPULAIRE",
      PINK: "QUARTIER BRANCHÉ", ORANGE: "QUARTIER BRANCHÉ",
      RED: "QUARTIER FESTIF", YELLOW: "QUARTIER FESTIF",
      GREEN: "QUARTIER PRESTIGE", DARK_BLUE: "QUARTIER PRESTIGE"
    };
    const mobSub = isStart
      ? "CASE DÉPART"
      : curTileObj?.type === "STATION"
        ? "TRANSPORT NOCTURNE"
        : curTileObj?.type === "UTILITY"
          ? "SERVICE DE SOIRÉE"
          : (curTileObj?.colorGroup && mobSubMap[curTileObj.colorGroup]) || (state.currentTilePrice > 0 ? "TITRE DE PROPRIÉTÉ" : "CASE SPÉCIALE");
    deedName.textContent = tName;
    deedSub.textContent = mobSub;
    if (deedBanner) {
      if (state.currentTilePrice > 0 && state.currentTileColorHex) {
        const c = state.currentTileColorHex;
        deedBanner.style.background = `repeating-radial-gradient(circle at 0 50%, rgba(255,255,255,0.05) 0, rgba(255,255,255,0.05) 2px, transparent 2px, transparent 10px), linear-gradient(135deg, ${c}, color-mix(in srgb, ${c} 42%, #090f1b))`;
      } else if (isStart) {
        deedBanner.style.background = `repeating-radial-gradient(circle at 0 50%, rgba(255,255,255,0.05) 0, rgba(255,255,255,0.05) 2px, transparent 2px, transparent 10px), linear-gradient(135deg, #8a5d07, #452b02)`;
      } else {
        deedBanner.style.background = `repeating-radial-gradient(circle at 0 50%, rgba(255,255,255,0.05) 0, rgba(255,255,255,0.05) 2px, transparent 2px, transparent 10px), linear-gradient(135deg, #1e3a5f, #0b1629)`;
      }
    }
    if (state.currentTilePrice > 0) {
      const curPr = curPos != null ? (state.properties || []).find(pr => pr.tileIndex === curPos) : null;
      const ownerObj = curPr && curPr.ownerId ? (state.players || []).find(p => p.id === curPr.ownerId) : null;
      const b = state.currentTileBaseRent || 10;
      const rents = (state.currentTileRents && state.currentTileRents.length >= 6)
        ? state.currentTileRents
        : [b, b * 2, b * 4, b * 6, b * 8, b * 12];
      const curRent = curPr ? rents[Math.min(5, curPr.level)] : rents[0];
      deedMeta.textContent = ownerObj
        ? `PROPRIO : ${ownerObj.name.toUpperCase()} • LOYER ${curRent} €`
        : `TITRE DE PROPRIÉTÉ • VALEUR ${state.currentTilePrice} €`;
      const hc = state.currentTileHouseCost || 0;
      const mort = Math.floor(state.currentTilePrice / 2);
      if (hc > 0) {
        const starGoldSvg = '<svg width="9.5" height="9.5" viewBox="0 0 24 24" fill="#f3d27a" style="vertical-align:-1px"><path d="M12 2l2.9 6.26L22 9.27l-5 4.87 1.18 6.88L12 17.77l-6.18 3.25L7 14.14 2 9.27l7.1-1.01L12 2z"/></svg>';
        const crownGoldSvg = '<svg width="11" height="11" viewBox="0 0 24 24" fill="#f3d27a" style="vertical-align:-1px"><path d="M2 18h20l-2-10-4.5 4L12 5l-3.5 7L4 8l-2 10z"/></svg>';
        deedRents.innerHTML = `<div>Loyer base : <strong>${rents[0]} €</strong> • 1${starGoldSvg} : ${rents[1]} € • 2${starGoldSvg} : ${rents[2]} €</div><div>3${starGoldSvg} : ${rents[3]} € • 4${starGoldSvg} : ${rents[4]} € • VIP ${crownGoldSvg} : ${rents[5]} €</div><div style="margin-top:3px;color:#94a3b8;font-size:10.5px;">Étoile : ${hc} € • Hypothèque : ${mort} €</div>`;
      } else {
        deedRents.innerHTML = `<div>Loyer base : <strong>${rents[0]} €</strong> • Non constructible</div><div style="margin-top:3px;color:#94a3b8;font-size:10.5px;">Étoile : — • Hypothèque : ${mort} €</div>`;
      }
    } else if (isStart) {
      deedMeta.textContent = "CASE DÉPART • SALAIRE DOUBLE";
      deedRents.innerHTML = `<div>Passage : <strong>+200 €</strong> • Arrêt exact : <strong>+300 €</strong></div><div>Salaire versé automatiquement au passage.</div>`;
    } else {
      deedMeta.textContent = "PLATEAU • CASE SPÉCIALE";
      deedRents.innerHTML = `<div>Cagnotte Vestiaire : <strong>${formatEur(state.freeParkingPot || 0)}</strong></div><div>Applique l'effet de la case sur le plateau.</div>`;
    }
  }

  const inboxEl = document.getElementById("soif-trades-inbox");
  if (inboxEl && me) {
    const myOffers = (state.pendingTrades || []).filter(t => t.toPlayerId === me.id);
    const inboxSig = JSON.stringify(myOffers);
    if (window._soifInboxSig !== inboxSig) {
      window._soifInboxSig = inboxSig;
      if (myOffers.length > 0) {
        inboxEl.classList.remove("hidden");
        inboxEl.innerHTML = myOffers.map(t => {
          const offNames = (t.offeredTileIndices || []).map(i => (window.soifTiles?.[i]?.name || `#${i}`)).join(", ") || "Aucun bien";
          const reqNames = (t.requestedTileIndices || []).map(i => (window.soifTiles?.[i]?.name || `#${i}`)).join(", ") || "Aucun bien";
          return `<div class="soif-trade-offer">
            <div><strong>Offre de ${t.fromPlayerName}</strong></div>
            <div style="font-size:11px;color:#cbd5e1;margin:4px 0;">Il offre : ${offNames} + ${t.offeredCash} €<br/>Il demande : ${reqNames} + ${t.requestedCash} €</div>
            <div class="soif-prop-btns">
              <button onclick="sendSoifAction('trade_accept', 0, '${t.id}')">ACCEPTER</button>
              <button onclick="sendSoifAction('trade_decline', 0, '${t.id}')">REFUSER</button>
            </div>
          </div>`;
        }).join("");
      } else {
        inboxEl.classList.add("hidden");
        inboxEl.innerHTML = "";
      }
    }
  }

  const actionsEl = document.getElementById("soif-actions");
  if (actionsEl) {
    const actionSig = JSON.stringify({
      phase: state.phase,
      cur: state.currentPlayerId,
      my: myId,
      host: isHost,
      debtId: state.debtPlayerId,
      debtAmt: state.debtAmount,
      cash: me ? me.cash : 0,
      jail: me ? me.inJail : false,
      jailCards: me ? me.jailCards : 0,
      bus: state.busChoices || [],
      buyIdx: state.canBuyTileIndex,
      buyPrice: state.canBuyPrice,
      tilesLen: (window.soifTiles || []).length,
      win: state.winnerName
    });
    if (window._soifActionSig !== actionSig) {
      window._soifActionSig = actionSig;
      actionsEl.innerHTML = "";
      if (state.phase === "DEBT" && state.debtPlayerId === myId) {
        const canPay = me && me.cash >= (state.debtAmount || 0);
        actionsEl.innerHTML += `<div class="soif-debt-box">
          <div style="font-weight:800;color:#fca5a5;">DETTE À PAYER : ${formatEur(state.debtAmount || 0)}</div>
          <div style="font-size:11px;color:#cbd5e1;margin:4px 0 8px;">Vendez des étoiles ou hypothéquez vos biens pour réunir la somme.</div>
          <div class="soif-prop-btns">
            ${canPay ? `<button onclick="sendSoifAction('pay_debt')">PAYER ${formatEur(state.debtAmount || 0)}</button>` : ""}
            <button onclick="sendSoifAction('declare_bankrupt')">DÉCLARER FAILLITE</button>
          </div>
        </div>`;
      } else if (state.phase === "GAME_OVER") {
        const ranked = [...(state.players || [])].sort((a, b) => {
          if (a.bankrupt !== b.bankrupt) return a.bankrupt ? 1 : -1;
          return (b.netWorth || 0) - (a.netWorth || 0);
        });
        const champ = ranked[0];
        const champAv = champ ? (champ.avatarUrl && champ.avatarUrl.startsWith("data:") ? champ.avatarUrl : `/tv/${champ.avatarUrl || "tex/avatar_1.jpg"}`) : "/tv/tex/avatar_1.jpg";
        const rowsHtml = ranked.map((p, rIdx) => `
          <div class="soif-go-row${rIdx === 0 ? " first" : ""}">
            <span class="soif-go-rank">#${rIdx + 1}</span>
            <span class="soif-go-name">${p.name}${p.bankrupt ? " • Faillite" : ""}</span>
            <span class="soif-go-worth">${formatEur(p.netWorth)}</span>
          </div>
        `).join("");
        const goLobbyBtn = isHost
          ? `<button class="soif-btn gold" style="margin-top:12px;padding:11px;width:100%;" onclick="send({type:'return_lobby'})">RETOUR AU SALON</button>`
          : `<div style="font-size:11.5px;color:#94a3b8;margin-top:10px;">En attente de l'hôte...</div>`;
        actionsEl.innerHTML += `<div class="soif-gameover-card">
          <div class="soif-go-kicker">PALMARÈS FINAL</div>
          <img class="soif-go-av" src="${champAv}" style="border-color:${champ?.colorHex || "#f3d27a"}" alt="" />
          <div class="soif-go-champ">${(state.winnerName || "").toUpperCase()}</div>
          <div class="soif-go-sub">${champ ? `Dernier survivant • Patrimoine : ${formatEur(champ.netWorth)}` : (state.lastEventDesc || "")}</div>
          <div class="soif-go-list">${rowsHtml}</div>
          ${goLobbyBtn}
        </div>`;
      } else if (isMyTurn && state.phase === "ROLL") {
        actionsEl.innerHTML += `<button class="soif-btn gold" onclick="this.disabled=true;sendSoifAction('roll')"><svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="#1c1304" stroke-width="2"><rect x="3" y="3" width="18" height="18" rx="4"/><circle cx="8.5" cy="8.5" r="1.3" fill="#1c1304"/><circle cx="15.5" cy="8.5" r="1.3" fill="#1c1304"/><circle cx="12" cy="12" r="1.3" fill="#1c1304"/><circle cx="8.5" cy="15.5" r="1.3" fill="#1c1304"/><circle cx="15.5" cy="15.5" r="1.3" fill="#1c1304"/></svg> LANCER LES DÉS</button>`;
        if (me && me.inJail && (me.cash >= 50 || me.jailCards > 0)) {
          actionsEl.innerHTML += `<button class="soif-btn dark" onclick="this.disabled=true;sendSoifAction('pay_bail')">SORTIR DE CELLULE (${me.jailCards > 0 ? "Pass VIP" : "50 €"})</button>`;
        }
      } else if (isMyTurn && state.phase === "CHOOSE_BUS" && state.busChoices) {
        actionsEl.innerHTML += (state.busChoices || []).map(steps => {
          const destIdx = ((me?.position || 0) + steps) % 40;
          const destName = window.soifTiles?.[destIdx]?.name || `Case #${destIdx}`;
          return `<button class="soif-btn gold" onclick="this.disabled=true;sendSoifAction('bus_move', ${steps})">+${steps} CASES → ${destName.toUpperCase()}</button>`;
        }).join("");
      } else if (isMyTurn && state.phase === "CHOOSE_TRIPLE") {
        const tiles = (window.soifTiles && window.soifTiles.length === 40) ? window.soifTiles : [];
        const selIdx = (typeof window._soifTripleSel === "number" && window._soifTripleSel >= 0 && window._soifTripleSel < 40)
          ? window._soifTripleSel
          : (typeof state.triplePreviewTile === "number" ? state.triplePreviewTile : ((me?.position || 0) + 1) % 40);
        window._soifTripleSel = selIdx;
        const gridCoord = (i) => {
          if (i <= 10) return { row: 11, col: 11 - i };
          if (i <= 20) return { row: 11 - (i - 10), col: 1 };
          if (i <= 30) return { row: 1, col: (i - 20) + 1 };
          return { row: (i - 30) + 1, col: 11 };
        };
        const grpCols = { BROWN: "#8D5524", LIGHT_BLUE: "#38BDF8", PINK: "#F472B6", ORANGE: "#FB923C", RED: "#EF4444", YELLOW: "#FACC15", GREEN: "#22C55E", DARK_BLUE: "#3B82F6" };
        const propByIdx = {};
        (state.properties || []).forEach(pr => { propByIdx[pr.tileIndex] = pr; });
        const ownerColorByPlayer = {};
        (state.players || []).forEach(pl => { ownerColorByPlayer[pl.id] = pl.colorHex || "#f3d27a"; });
        const cornerShort = { 0: "DÉP", 10: "CEL", 20: "VEST", 30: "POL" };
        const cellsHtml = Array.from({ length: 40 }, (_, i) => {
          const { row, col } = gridCoord(i);
          const t = tiles[i] || { index: i, name: `Case #${i}`, type: "SPECIAL", price: 0 };
          const barCol = (t.colorGroup && grpCols[t.colorGroup]) || (cornerShort[i] ? "#d4af37" : "#334155");
          const pr = propByIdx[i];
          const ownerDot = pr && pr.ownerId ? `<span class="soif-tb-owner" style="background:${ownerColorByPlayer[pr.ownerId] || "#fff"}"></span>` : "";
          const meDot = me && me.position === i ? `<span class="soif-tb-me"></span>` : "";
          const cLbl = cornerShort[i] ? `<span class="soif-tb-corner-lbl">${cornerShort[i]}</span>` : "";
          return `<button type="button" class="soif-tb-cell${selIdx === i ? " selected" : ""}" data-tile="${i}" style="grid-row:${row};grid-column:${col};">
            <span class="soif-tb-bar" style="background:${barCol};"></span>${cLbl}${ownerDot}${meDot}
          </button>`;
        }).join("");
        const selTile = tiles[selIdx] || { name: `Case #${selIdx}`, price: 0 };
        const selProp = propByIdx[selIdx];
        const selOwner = selProp && selProp.ownerId ? (state.players || []).find(p => p.id === selProp.ownerId) : null;
        const selMeta = selTile.price > 0
          ? (selOwner ? `Appartient à ${selOwner.name} • Loyer` : `Libre • ${selTile.price} €`)
          : "Case spéciale du plateau";
        actionsEl.innerHTML += `<div class="soif-triple-wrap">
          <div class="soif-triple-head">TRIPLE ! TOUCHE LA CASE OÙ ALLER</div>
          <div class="soif-triple-board">
            ${cellsHtml}
            <div class="soif-tb-center">
              <div id="soif-tb-sel-name" class="soif-tb-sel-name">${selTile.name}</div>
              <div id="soif-tb-sel-meta" class="soif-tb-sel-meta">${selMeta}</div>
              <button id="btn-soif-triple-go" class="soif-btn gold" style="padding:9px 14px;font-size:13px;width:100%;" onclick="this.disabled=true;sendSoifAction('triple_tile', window._soifTripleSel)">TÉLÉPORTER ICI</button>
            </div>
          </div>
        </div>`;
        actionsEl.querySelectorAll(".soif-tb-cell").forEach(btn => {
          btn.onclick = () => {
            const idx = parseInt(btn.dataset.tile || "0", 10);
            window._soifTripleSel = idx;
            actionsEl.querySelectorAll(".soif-tb-cell").forEach(c => c.classList.toggle("selected", parseInt(c.dataset.tile || "-1", 10) === idx));
            const tObj = tiles[idx] || { name: `Case #${idx}`, price: 0 };
            const prObj = propByIdx[idx];
            const ownObj = prObj && prObj.ownerId ? (state.players || []).find(p => p.id === prObj.ownerId) : null;
            const nEl = document.getElementById("soif-tb-sel-name");
            const mEl = document.getElementById("soif-tb-sel-meta");
            if (nEl) nEl.textContent = tObj.name;
            if (mEl) mEl.textContent = tObj.price > 0 ? (ownObj ? `Appartient à ${ownObj.name} • Loyer` : `Libre • ${tObj.price} €`) : "Case spéciale du plateau";
            sendSoifAction("triple_preview", idx);
          };
        });
      } else if (isMyTurn && state.phase === "ACTION" && state.canBuyTileIndex != null) {
        actionsEl.innerHTML += `<button class="soif-btn gold" onclick="this.disabled=true;sendSoifAction('buy')">ACHETER — ${state.canBuyPrice} €</button>`;
        actionsEl.innerHTML += `<button class="soif-btn dark" onclick="this.disabled=true;sendSoifAction('decline')">ENCHÈRES / PASSER</button>`;
      }
    }
  }

  const aucBox = document.getElementById("soif-auction-box");
  if (aucBox) {
    if (state.phase === "AUCTION" && state.activeAuction) {
      aucBox.classList.remove("hidden");
      const aucKey = `${state.activeAuction.tileIndex}|${state.activeAuction.currentBid}|${state.activeAuction.highestBidderName || ""}`;
      if (window._soifAucKey !== aucKey || !aucBox.querySelector("#soif-auc-sec")) {
        window._soifAucKey = aucKey;
        aucBox.innerHTML = `
          <div class="soif-auc-title">ENCHÈRES ÉCLAIR : ${state.activeAuction.tileName}</div>
          <div class="soif-auc-bid">${state.activeAuction.currentBid} € (<span id="soif-auc-sec">${state.activeAuction.secondsLeft}s</span>)</div>
          <div class="soif-auc-btns">
            <button class="soif-btn gold" onclick="sendSoifAction('bid', 10)">+10 €</button>
            <button class="soif-btn gold" onclick="sendSoifAction('bid', 50)">+50 €</button>
            <button class="soif-btn gold" onclick="sendSoifAction('bid', 100)">+100 €</button>
          </div>
        `;
      } else {
        const secEl = document.getElementById("soif-auc-sec");
        if (secEl) secEl.textContent = `${state.activeAuction.secondsLeft}s`;
      }
    } else {
      window._soifAucKey = "";
      aucBox.classList.add("hidden");
    }
  }

  // Empire Color Grid (2 rows x 11 cols = 22 properties, matching TV)
  const empGrid = document.getElementById("soif-empire-grid");
  if (empGrid && me) {
    const groups = ["#8D5524","#38BDF8","#F472B6","#FB923C","#EF4444","#FACC15","#22C55E","#3B82F6"];
    const empGroups = [0,0, 1,1,1, 2,2,2, 3,3,3, 4,4,4, 5,5,5, 6,6,6, 7,7];
    const order = [1,3,6,8,9,11,13,14,16,18,19,21,23,24,26,27,29,31,32,34,37,39];
    const propMap = {};
    (state.properties || []).forEach(pr => { propMap[pr.tileIndex] = pr; });
    empGrid.innerHTML = order.map((idx, i) => {
      const pr = propMap[idx];
      const owned = pr && pr.ownerId === me.id;
      const col = groups[empGroups[i] ?? 0];
      const st = owned ? `background:${col}; border-color:#fde68a; box-shadow:0 0 6px ${col};` : `background:${col}44; border-color:${col}80;`;
      const mobileStar = `<svg width="6.5" height="6.5" viewBox="0 0 24 24" fill="#fffbeb"><path d="M12 2l2.9 6.26L22 9.27l-5 4.87 1.18 6.88L12 17.77l-6.18 3.25L7 14.14 2 9.27l7.1-1.01L12 2z"/></svg>`;
      const star = owned && pr.level > 0
        ? (pr.level >= 5
          ? `<svg width="10" height="10" viewBox="0 0 24 24" fill="#fffbeb" stroke="#78350f" stroke-width="1.5"><path d="M2 18h20l-2-10-4.5 4L12 5l-3.5 7L4 8l-2 10z"/></svg>`
          : mobileStar.repeat(Math.min(4, pr.level)))
        : "";
      return `<div class="soif-emp-cell${owned ? " owned" : ""}" style="${st}display:flex;align-items:center;justify-content:center;gap:1px;">${star}</div>`;
    }).join("");
  }

  const drawerEl = document.getElementById("soif-drawer");
  const propsEl = document.getElementById("soif-props-list");
  if (propsEl && me) {
    const tab = window.soifSubTab || "props";
    document.querySelectorAll(".soif-dtab").forEach(tb => tb.classList.toggle("active", tb.dataset.tab === tab));
    const myProps = (state.properties || []).filter(pr => pr.ownerId === me.id);
    const tileObj = idx => window.soifTiles?.[idx] || null;
    const tileName = idx => (tileObj(idx)?.name || `Case #${idx}`);
    const grpHexMap = { BROWN: "#8D5524", LIGHT_BLUE: "#38BDF8", PINK: "#F472B6", ORANGE: "#FB923C", RED: "#EF4444", YELLOW: "#FACC15", GREEN: "#22C55E", DARK_BLUE: "#3B82F6" };
    const tileColor = idx => {
      const g = tileObj(idx)?.colorGroup;
      return (g && grpHexMap[g]) || "#d4af37";
    };
    const isDrawerOpen = drawerEl && !drawerEl.classList.contains("hidden");
    const propsSig = isDrawerOpen ? JSON.stringify({
      tab,
      props: state.properties || [],
      stars: state.bankStars,
      crowns: state.bankCrowns,
      bankrupt: me.bankrupt,
      phase: state.phase,
      others: (state.players || []).filter(p => p.id !== me.id).map(p => `${p.id}:${p.cash}:${p.bankrupt}`)
    }) : "closed";
    if (isDrawerOpen && window._soifPropsSig !== propsSig) {
      window._soifPropsSig = propsSig;
      if (tab === "build") {
        const header = `<div class="soif-subpanel-header"><span>BANQUE : ★ ${state.bankStars ?? 32}/32</span><span>VIP ${state.bankCrowns ?? 12}/12</span></div>`;
        propsEl.innerHTML = header + (myProps.length === 0
          ? `<div class="soif-empty">Aucune propriété à améliorer.</div>`
          : myProps.map(pr => {
              const t = tileObj(pr.tileIndex);
              const lvlTxt = pr.level >= 5 ? "VIP" : `${pr.level}★`;
              return `<div class="soif-prop-card">
                <span class="soif-prop-bar" style="background:${tileColor(pr.tileIndex)}"></span>
                <div><strong>${tileName(pr.tileIndex)}</strong><div style="font-size:10.5px;color:#94a3b8">${lvlTxt}${t?.houseCost ? ` • Étoile : ${t.houseCost} €` : ""}</div></div>
                <div class="soif-prop-btns">
                  <button onclick="sendSoifAction('upgrade', ${pr.tileIndex})">+Étoile</button>
                  ${pr.level > 0 ? `<button onclick="sendSoifAction('sell_upgrade', ${pr.tileIndex})">-Vendre</button>` : ""}
                </div>
              </div>`;
            }).join(""));
      } else if (tab === "trade") {
        const others = (state.players || []).filter(p => p.id !== me.id && !p.bankrupt);
        if (!window._soifTradeDraft) {
          window._soifTradeDraft = { targetId: others[0]?.id || "", offTile: -1, reqTile: -1, offCash: "0", reqCash: "0" };
        }
        const draft = window._soifTradeDraft;
        if (!others.some(o => o.id === draft.targetId)) draft.targetId = others[0]?.id || "";
        const targetProps = (state.properties || []).filter(pr => pr.ownerId === draft.targetId);
        if (draft.reqTile >= 0 && !targetProps.some(pr => pr.tileIndex === draft.reqTile)) draft.reqTile = -1;
        if (draft.offTile >= 0 && !myProps.some(pr => pr.tileIndex === draft.offTile)) draft.offTile = -1;

        const playerChips = others.map(o => `<button type="button" class="soif-chip${o.id === draft.targetId ? " selected" : ""}" data-tid="${o.id}"><span class="soif-chip-dot" style="background:${o.colorHex || "#f3d27a"}"></span><span>${o.name} (${formatEur(o.cash)})</span></button>`).join("");
        const myChips = myProps.length === 0
          ? `<span style="font-size:11px;color:#94a3b8;">Aucun bien possédé</span>`
          : myProps.map(pr => `<button type="button" class="soif-chip${draft.offTile === pr.tileIndex ? " selected" : ""}" data-off="${pr.tileIndex}"><span class="soif-chip-dot" style="background:${tileColor(pr.tileIndex)}"></span><span>${tileName(pr.tileIndex)}</span></button>`).join("");
        const reqChips = targetProps.length === 0
          ? `<span style="font-size:11px;color:#94a3b8;">Ce joueur n'a aucun bien</span>`
          : targetProps.map(pr => `<button type="button" class="soif-chip${draft.reqTile === pr.tileIndex ? " selected" : ""}" data-req="${pr.tileIndex}"><span class="soif-chip-dot" style="background:${tileColor(pr.tileIndex)}"></span><span>${tileName(pr.tileIndex)}</span></button>`).join("");

        propsEl.innerHTML = `<div class="soif-trade-sec-lbl">1. PARTENAIRE D'ÉCHANGE</div>
          <div class="soif-chip-row" id="soif-tr-players">${playerChips || '<span style="font-size:11px;color:#94a3b8">Aucun autre joueur actif</span>'}</div>
          <div class="soif-trade-sec-lbl">2. TU OFFRES</div>
          <div class="soif-chip-row" id="soif-tr-off">${myChips}</div>
          <label class="soif-trade-sub" for="soif-trade-off-cash">Montant offert (€)</label>
          <div class="soif-input-wrap">
            <input id="soif-trade-off-cash" class="soif-input" type="number" min="0" value="${draft.offCash}" placeholder="0" />
            <span class="soif-input-unit">€</span>
          </div>
          <div class="soif-trade-sec-lbl">3. TU DEMANDES</div>
          <div class="soif-chip-row" id="soif-tr-req">${reqChips}</div>
          <label class="soif-trade-sub" for="soif-trade-req-cash">Montant demandé (€)</label>
          <div class="soif-input-wrap">
            <input id="soif-trade-req-cash" class="soif-input" type="number" min="0" value="${draft.reqCash}" placeholder="0" />
            <span class="soif-input-unit">€</span>
          </div>
          <button class="soif-btn gold" style="padding:11px;margin-top:8px;width:100%;" onclick="submitSoifTrade()">ENVOYER L'OFFRE</button>
          <div id="soif-trade-feedback" style="font-size:11px;color:#34d399;text-align:center;margin-top:4px;"></div>`;

        propsEl.querySelectorAll("#soif-tr-players .soif-chip").forEach(c => {
          c.onclick = () => {
            window._soifTradeDraft.targetId = c.dataset.tid;
            window._soifTradeDraft.reqTile = -1;
            window._soifPropsSig = "";
            handleSoifState(window.lastSoifState);
          };
        });
        propsEl.querySelectorAll("#soif-tr-off .soif-chip").forEach(c => {
          c.onclick = () => {
            const v = parseInt(c.dataset.off, 10);
            window._soifTradeDraft.offTile = (window._soifTradeDraft.offTile === v) ? -1 : v;
            propsEl.querySelectorAll("#soif-tr-off .soif-chip").forEach(x => x.classList.toggle("selected", parseInt(x.dataset.off, 10) === window._soifTradeDraft.offTile));
          };
        });
        propsEl.querySelectorAll("#soif-tr-req .soif-chip").forEach(c => {
          c.onclick = () => {
            const v = parseInt(c.dataset.req, 10);
            window._soifTradeDraft.reqTile = (window._soifTradeDraft.reqTile === v) ? -1 : v;
            propsEl.querySelectorAll("#soif-tr-req .soif-chip").forEach(x => x.classList.toggle("selected", parseInt(x.dataset.req, 10) === window._soifTradeDraft.reqTile));
          };
        });
        const offCashIn = document.getElementById("soif-trade-off-cash");
        if (offCashIn) offCashIn.oninput = () => { window._soifTradeDraft.offCash = offCashIn.value; };
        const reqCashIn = document.getElementById("soif-trade-req-cash");
        if (reqCashIn) reqCashIn.oninput = () => { window._soifTradeDraft.reqCash = reqCashIn.value; };
      } else if (tab === "mortgage") {
        propsEl.innerHTML = myProps.length === 0
          ? `<div class="soif-empty">Aucune propriété.</div>`
          : myProps.map(pr => `<div class="soif-prop-card">
              <span class="soif-prop-bar" style="background:${tileColor(pr.tileIndex)}"></span>
              <div><strong>${tileName(pr.tileIndex)}</strong> ${pr.mortgaged ? "(Hypothéqué)" : ""}</div>
              <div class="soif-prop-btns">
                <button onclick="sendSoifAction('${pr.mortgaged ? "unmortgage" : "mortgage"}', ${pr.tileIndex})">${pr.mortgaged ? "Racheter" : "Hypothéquer"}</button>
              </div>
            </div>`).join("");
      } else {
        const surrenderBtn = (me && !me.bankrupt && state.phase !== "GAME_OVER")
          ? `<div style="margin-top:8px;text-align:center;"><button id="btn-soif-surrender" class="soif-btn dark" style="padding:8px 12px;font-size:11px;border-color:#ef4444;color:#fca5a5;" onclick="confirmSoifBankrupt()">DÉCLARER FAILLITE / ABANDONNER</button></div>`
          : "";
        propsEl.innerHTML = (myProps.length === 0
          ? `<div class="soif-empty">Aucune propriété pour l'instant.</div>`
          : myProps.map(pr => `<div class="soif-prop-card">
              <span class="soif-prop-bar" style="background:${tileColor(pr.tileIndex)}"></span>
              <div><strong>${tileName(pr.tileIndex)}</strong> • ${pr.level >= 5 ? "VIP" : pr.level + "★"} ${pr.mortgaged ? "(Hypothéqué)" : ""}</div>
              <div class="soif-prop-btns">
                <button onclick="sendSoifAction('upgrade', ${pr.tileIndex})">+Étoile</button>
                <button onclick="sendSoifAction('${pr.mortgaged ? "unmortgage" : "mortgage"}', ${pr.tileIndex})">${pr.mortgaged ? "Racheter" : "Hypothéquer"}</button>
              </div>
            </div>`).join("")) + surrenderBtn;
      }
    }
  }
}

window.closeSoifDrawer = function() {
  const drawer = document.getElementById("soif-drawer");
  if (drawer) drawer.classList.add("hidden");
  window._soifPropsSig = "";
};

window.toggleSoifSubpanel = function(tab, forceOpen) {
  const drawer = document.getElementById("soif-drawer");
  if (!drawer) return;
  if (!forceOpen && !drawer.classList.contains("hidden") && window.soifSubTab === tab) {
    drawer.classList.add("hidden");
  } else {
    window.soifSubTab = tab || "props";
    window._soifPropsSig = "";
    drawer.classList.remove("hidden");
    if (window.lastSoifState) handleSoifState(window.lastSoifState);
  }
};

window.submitSoifTrade = function() {
  if (!ws || ws.readyState !== WebSocket.OPEN) return;
  const draft = window._soifTradeDraft || {};
  const targetId = draft.targetId || document.getElementById("soif-trade-target")?.value;
  if (!targetId) return;
  const offTile = typeof draft.offTile === "number" ? draft.offTile : -1;
  const reqTile = typeof draft.reqTile === "number" ? draft.reqTile : -1;
  const offeredCash = parseInt(document.getElementById("soif-trade-off-cash")?.value || draft.offCash || "0", 10) || 0;
  const requestedCash = parseInt(document.getElementById("soif-trade-req-cash")?.value || draft.reqCash || "0", 10) || 0;
  const payload = {
    type: "soif_action",
    action: "trade_propose",
    targetId,
    offeredTiles: offTile >= 0 ? [offTile] : [],
    requestedTiles: reqTile >= 0 ? [reqTile] : [],
    offeredCash,
    requestedCash
  };
  if (typeof myPlayerId !== "undefined" && myPlayerId) payload.playerId = myPlayerId;
  ws.send(JSON.stringify(payload));
  const fb = document.getElementById("soif-trade-feedback");
  if (fb) fb.textContent = "Offre envoyée !";
};

window.confirmSoifBankrupt = function() {
  const btn = document.getElementById("btn-soif-surrender");
  if (!btn) return;
  if (btn.dataset.confirm === "1") {
    window.sendSoifAction("declare_bankrupt");
  } else {
    btn.dataset.confirm = "1";
    btn.textContent = "CONFIRMER LA FAILLITE ?";
  }
};

window.sendSoifAction = function(action, amount, targetId) {
  if (!ws || ws.readyState !== WebSocket.OPEN) return;
  ws.send(JSON.stringify({ type: "soif_action", action, amount: amount || 0, targetId: targetId || null }));
};
