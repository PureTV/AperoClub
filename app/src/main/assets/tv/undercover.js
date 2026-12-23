(() => {
  const $ = (id) => document.getElementById(id);
  let ws = null;

  function avatarSrc(p) {
    if (p.selfieBase64) return p.selfieBase64;
    const id = p.avatar && p.avatar.startsWith("avatar_") ? p.avatar : "avatar_1";
    return `/tv/tex/${id}.jpg`;
  }

  function roleBadgeSrc(role) {
    if (role === "UNDERCOVER") return "/tv/tex/uc_badge_undercover.png";
    if (role === "MR_WHITE") return "/tv/tex/uc_badge_mrwhite.png";
    return "/tv/tex/uc_badge_civil.png";
  }

  function roleLabel(role) {
    if (role === "UNDERCOVER") return "UNDERCOVER";
    if (role === "MR_WHITE") return "MR. WHITE";
    return "CIVIL";
  }

  function roleClass(role) {
    if (role === "UNDERCOVER") return "undercover";
    if (role === "MR_WHITE") return "mrwhite";
    return "civil";
  }

  function render(state) {
    if (!state || state.type !== "undercover_state") return;

    $("uc-mission-round-pill").textContent = `MISSION #${state.missionNumber} • TOUR ${state.roundNumber}`;
    $("uc-status-banner").textContent = state.statusBanner || "";

    const pct = state.phaseMaxSec > 0 ? Math.max(0, Math.min(100, (state.phaseTimerSec / state.phaseMaxSec) * 100)) : 100;
    $("uc-timer-fill").style.width = `${pct}%`;

    const aliveCount = (state.players || []).filter((p) => p.alive).length;
    $("uc-alive-count").textContent = String(aliveCount);
    $("uc-intruders-count").textContent = String(state.aliveIntrudersEst || 0);

    const board = $("uc-board");
    board.innerHTML = (state.players || []).map((p, idx) => {
      const isSpeaker = state.phase === "CLUE_TURN" && state.activeSpeakerId === p.id;
      const cls = ["uc-card", idx % 2 === 0 ? "tilt-left" : "tilt-right"];
      if (isSpeaker) cls.push("active-speaker");
      if (!p.alive) cls.push("eliminated");

      const cluesHtml = (p.clues && p.clues.length > 0)
        ? p.clues.map((c) => `<div class="uc-clue-tag">${c}</div>`).join("")
        : `<div class="uc-clue-empty">${p.alive ? "En attente de déposition..." : "Éliminé(e)"}</div>`;

      const speakerRibbon = isSpeaker ? `<div class="uc-speaker-ribbon">EN DÉPOSITION</div>` : "";
      const waxReady = (state.phase === "BRIEFING" && p.ready)
        ? `<img class="uc-wax-ready" src="/tv/tex/uc_wax_seal.png" alt="Prêt" />`
        : "";
      const voteBadge = (p.votesReceived > 0) ? `<div class="uc-vote-badge">${p.votesReceived} vote${p.votesReceived > 1 ? "s" : ""}</div>` : "";
      const stamp = (!p.alive && p.revealedRole)
        ? `<div class="uc-card-stamp ${roleClass(p.revealedRole)}">${roleLabel(p.revealedRole)}</div>`
        : "";

      return `
        <div class="${cls.join(" ")}">
          ${speakerRibbon}
          ${waxReady}
          <div class="uc-polaroid">
            <img src="${avatarSrc(p)}" alt="${p.name}" />
          </div>
          <div class="uc-agent-name">${p.name}</div>
          <div class="uc-clues-list">${cluesHtml}</div>
          ${voteBadge}
          ${stamp}
        </div>
      `;
    }).join("");

    // Overlays
    $("uc-elim-overlay").classList.toggle("hidden", state.phase !== "ELIMINATION_REVEAL");
    if (state.phase === "ELIMINATION_REVEAL" && state.eliminatedPlayerId) {
      const elimP = (state.players || []).find((p) => p.id === state.eliminatedPlayerId);
      if (elimP) {
        $("uc-elim-avatar").src = avatarSrc(elimP);
        $("uc-elim-name").textContent = elimP.name;
      }
      const r = state.eliminatedRole || "CIVIL";
      $("uc-elim-badge").src = roleBadgeSrc(r);
      const st = $("uc-elim-stamp");
      st.textContent = roleLabel(r);
      st.className = `uc-stamp ${roleClass(r)}`;
    }

    $("uc-mrwhite-overlay").classList.toggle("hidden", state.phase !== "MR_WHITE_GUESS");
    if (state.phase === "MR_WHITE_GUESS") {
      const mwP = (state.players || []).find((p) => p.id === state.eliminatedPlayerId);
      $("uc-mw-name").textContent = mwP ? `${mwP.name} (Mr. White)` : "Mr. White";
      $("uc-mw-timer").textContent = `${state.phaseTimerSec}s`;
    }

    $("uc-gameover-overlay").classList.toggle("hidden", state.phase !== "GAME_OVER");
    if (state.phase === "GAME_OVER") {
      const camp = state.winnerCamp || "CIVILS";
      $("uc-go-badge").src = camp === "UNDERCOVER" ? "/tv/tex/uc_badge_undercover.png" : (camp === "MR_WHITE" ? "/tv/tex/uc_badge_mrwhite.png" : "/tv/tex/uc_badge_civil.png");
      $("uc-go-title").textContent = state.winnerTitle || "FIN DE MISSION";
      $("uc-go-sub").textContent = state.statusBanner || "";
      $("uc-go-civil-word").textContent = state.civilWordReveal || "—";
      $("uc-go-uc-word").textContent = state.undercoverWordReveal || "—";
      $("uc-go-agents").innerHTML = (state.players || []).map((p) => {
        const r = roleLabel(p.revealedRole || "CIVIL");
        return `<div class="uc-go-chip">${p.name} • ${r}</div>`;
      }).join("");
    }
  }

  function connect() {
    const proto = location.protocol === "https:" ? "wss:" : "ws:";
    ws = new WebSocket(`${proto}//${location.host}/ws`);
    ws.onopen = () => ws.send(JSON.stringify({ type: "tv_watch" }));
    ws.onclose = () => setTimeout(connect, 1500);
    ws.onmessage = (ev) => {
      try {
        const data = JSON.parse(ev.data);
        if (data.type === "undercover_state") render(data);
      } catch (_) {}
    };
  }

  connect();
})();
