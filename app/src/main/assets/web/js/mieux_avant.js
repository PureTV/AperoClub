(function () {
  function sendWs(payload) {
    if (typeof window.send === "function") {
      window.send(payload);
    } else if (window.ws && window.ws.readyState === WebSocket.OPEN) {
      window.ws.send(JSON.stringify(payload));
    }
  }

  function esc(str) {
    return String(str || "")
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;");
  }

  window.bindMieuxAvantControls = function () {
    const btnValidate = document.getElementById("ma-btn-validate");
    if (btnValidate && !btnValidate.dataset.bound) {
      btnValidate.dataset.bound = "1";
      btnValidate.onclick = () => {
        sendWs({ type: "mieux_avant_vote" });
      };
    }

    const btnSkip = document.getElementById("ma-btn-skip");
    if (btnSkip && !btnSkip.dataset.bound) {
      btnSkip.dataset.bound = "1";
      btnSkip.onclick = () => {
        const phase = window._lastMieuxAvantPhase;
        if (phase === "LISTENING") sendWs({ type: "mieux_avant_skip_track" });
        else if (phase === "VOTING" || phase === "FINALE_VOTE") sendWs({ type: "mieux_avant_skip_vote" });
        else if (phase === "YEAR_REVEAL") sendWs({ type: "mieux_avant_skip_reveal" });
      };
    }

    const btnSalon = document.getElementById("btn-ma-back-salon");
    if (btnSalon && !btnSalon.dataset.bound) {
      btnSalon.dataset.bound = "1";
      btnSalon.onclick = () => sendWs({ type: "return_lobby" });
    }
  };

  window.MieuxAvantUI = {
    update(state) {
      if (!state) return;
      window._lastMieuxAvantPhase = state.phase;

      const me = (state.players || []).find((p) => p.id === state.yourPlayerId) || (state.players || []).find((p) => p.id === window.myPlayerId) || (state.players || [])[0];
      const avEl = document.getElementById("ma-player-avatar");
      if (avEl && me) {
        const avSrc = me.selfieBase64 || `/tv/tex/${esc(me.avatar || "avatar_1")}.jpg`;
        avEl.innerHTML = `<img src="${avSrc}" alt="${esc(me.name)}" />`;
      }
      const nameEl = document.getElementById("ma-player-name");
      if (nameEl && me) nameEl.textContent = me.name;
      const btnSalon = document.getElementById("btn-ma-back-salon");
      if (btnSalon) btnSalon.classList.toggle("hidden", !(me && me.isHost));

      const subEl = document.getElementById("ma-subtitle-decade");
      if (subEl) subEl.textContent = `${state.decadeLabel || "ANNÉES 80"} • ${state.currentYear || ""}`;

      const secLeft = Math.max(0, Math.ceil((state.remainingMs || 0) / 1000));
      const timerEl = document.getElementById("ma-timer-val");
      if (timerEl) timerEl.textContent = `0:${String(secLeft).padStart(2, "0")}`;

      const yearCounterEl = document.getElementById("ma-year-counter");
      if (yearCounterEl) {
        yearCounterEl.textContent = state.phase === "FINALE_VOTE"
          ? "FINALE"
          : `ANNÉE ${(state.yearIndex || 0) + 1} / ${state.totalYears || 10}`;
      }

      const bannerTitle = document.getElementById("ma-banner-title");
      const bannerSub = document.getElementById("ma-banner-sub");
      if (bannerTitle && bannerSub) {
        if (state.phase === "LOADING") {
          bannerTitle.textContent = `CHARGEMENT DE ${state.currentYear || ""}...`;
          bannerSub.textContent = "Préparation des 10 vinyles en cours";
        } else if (state.phase === "ERROR") {
          bannerTitle.textContent = "OUPS !";
          bannerSub.textContent = state.errorMessage || "Erreur lors du chargement des extraits.";
        } else if (state.phase === "FINALE_VOTE") {
          bannerTitle.textContent = "GRANDE FINALE DE LA DÉCENNIE !";
          bannerSub.textContent = "Élis le Tube Ultime parmi les 10 hits sauvés";
        } else if (state.phase === "YEAR_REVEAL") {
          bannerTitle.textContent = `RÉSULTAT ${state.currentYear}`;
          bannerSub.textContent = "Regarde la TV pour découvrir le hit sauvé !";
        } else if (state.phase === "GAME_OVER") {
          bannerTitle.textContent = "FIN DE PARTIE !";
          bannerSub.textContent = "Le Tube de la Décennie a été élu !";
        } else {
          bannerTitle.textContent = `SAUVE TA CHANSON DE ${state.currentYear} !`;
          bannerSub.textContent = "Quel hit mérite d'être sauvé de l'oubli ? (Choisis-en UN\u00A0SEUL)";
        }
      }

      const hostBar = document.getElementById("ma-host-bar");
      const skipLabel = document.getElementById("ma-skip-label");
      if (hostBar && skipLabel) {
        hostBar.classList.toggle("hidden", !state.canSkip);
        if (state.phase === "LISTENING") skipLabel.textContent = "Passer le titre";
        else if (state.phase === "VOTING" || state.phase === "FINALE_VOTE") skipLabel.textContent = "Clôturer le vote";
        else if (state.phase === "YEAR_REVEAL") skipLabel.textContent = "Année suivante";
      }

      const gridEl = document.getElementById("ma-tracks-grid");
      const revealEl = document.getElementById("ma-reveal-card");
      const goEl = document.getElementById("ma-gameover-card");
      const actionsBar = document.getElementById("ma-actions-bar");

      const isVotingPhase = state.phase === "LISTENING" || state.phase === "VOTING" || state.phase === "FINALE_VOTE";
      if (gridEl) gridEl.classList.toggle("hidden", !isVotingPhase);
      if (actionsBar) actionsBar.classList.toggle("hidden", !isVotingPhase);
      if (revealEl) revealEl.classList.toggle("hidden", state.phase !== "YEAR_REVEAL");
      if (goEl) goEl.classList.toggle("hidden", state.phase !== "GAME_OVER");

      if (isVotingPhase && gridEl) {
        const items = state.phase === "FINALE_VOTE" ? (state.savedPlaylist || []) : (state.tracks || []);
        const selectedIdx = state.yourSelectedIndex;
        const lockedIdx = state.yourLockedIndex;
        const activeIdx = lockedIdx != null ? lockedIdx : selectedIdx;

        gridEl.innerHTML = items.map((item, idx) => {
          const isSel = activeIdx === idx;
          const isPlaying = state.phase === "LISTENING" && item.status === "PLAYING";
          const cls = `ma-track-card${isPlaying ? " playing" : ""}${isSel ? " selected" : ""}`;
          const badge = isSel
            ? (lockedIdx != null ? "VOTÉ" : "SÉLECTIONNÉ")
            : (isPlaying ? "EN ÉCOUTE" : "");
          const labelPrefix = state.phase === "FINALE_VOTE" ? `${item.year} • ` : `${idx + 1}. `;
          const thumb = item.coverUrl ? `<img class="ma-track-thumb" src="${esc(item.coverUrl)}" alt="" />` : "";
          return `
            <button type="button" class="${cls}" data-idx="${idx}" ${lockedIdx != null ? "disabled" : ""}>
              ${thumb}
              <div class="ma-track-info">
                <div class="ma-track-title">${labelPrefix}${esc(item.title)}</div>
                <div class="ma-track-artist">${esc(item.artist)}</div>
                ${badge ? `<div class="ma-track-badge">${badge}</div>` : ""}
              </div>
            </button>
          `;
        }).join("");

        if (lockedIdx == null) {
          gridEl.querySelectorAll(".ma-track-card").forEach((btn) => {
            btn.onclick = () => {
              const idx = parseInt(btn.getAttribute("data-idx"), 10);
              sendWs({ type: "mieux_avant_select", maTrackIndex: idx });
            };
          });
        }

        const btnVal = document.getElementById("ma-btn-validate");
        const btnConf = document.getElementById("ma-btn-confirmed");
        const confTxt = document.getElementById("ma-confirmed-text");
        if (btnVal && btnConf) {
          if (lockedIdx != null) {
            btnVal.classList.add("hidden");
            btnConf.classList.remove("hidden");
            const chosen = items[lockedIdx];
            if (confTxt) confTxt.textContent = chosen ? `VOTE ENREGISTRÉ (${chosen.title})` : "VOTE ENREGISTRÉ !";
          } else {
            btnVal.classList.remove("hidden");
            btnConf.classList.add("hidden");
            btnVal.disabled = selectedIdx == null;
            const chosen = selectedIdx != null ? items[selectedIdx] : null;
            btnVal.textContent = chosen ? `VALIDER (${chosen.title})` : "VALIDER MON VOTE";
          }
        }
      }

      if (state.phase === "YEAR_REVEAL" && revealEl) {
        const win = (state.tracks || [])[state.yearWinnerTrackIndex || 0];
        revealEl.innerHTML = win
          ? `<div style="color:#22c55e;font-weight:900;font-size:13px;">HIT SAUVÉ DE ${state.currentYear}</div>
             <div style="color:#f3d27a;font-weight:900;font-size:18px;margin-top:6px;">${esc(win.title)}</div>
             <div style="color:#f6eed9;font-size:14px;margin-top:2px;">${esc(win.artist)}</div>`
          : "";
      }

      if (state.phase === "GAME_OVER" && goEl) {
        const win = (state.savedPlaylist || [])[state.finaleWinnerIndex || 0];
        const sorted = [...(state.players || [])].sort((a, b) => b.score - a.score);
        let rank = 1;
        const ranksHtml = sorted.map((p, i) => {
          if (i > 0 && p.score !== sorted[i - 1].score) rank = i + 1;
          const tied = (i > 0 && p.score === sorted[i - 1].score) || (i + 1 < sorted.length && p.score === sorted[i + 1].score);
          const ord = rank === 1 ? "1er" : `${rank}e`;
          const ex = tied ? ` <span class="ma-ex-aequo">EX-ÆQUO</span>` : "";
          const isMe = p.id === state.yourPlayerId;
          return `<div class="ma-rank-row${isMe ? " me" : ""}"><span><strong>${ord}</strong>${ex} ${esc(p.name)}</span><span>${p.score} pts</span></div>`;
        }).join("");
        const hostActions = me && me.isHost
          ? `<div class="ma-end-actions">
               <button type="button" id="ma-btn-replay" class="ma-btn-validate">REJOUER</button>
               <button type="button" id="ma-btn-end-salon" class="ma-skip-btn">RETOUR AU SALON</button>
             </div>`
          : "";
        goEl.innerHTML = `
          <div style="color:#f3d27a;font-weight:900;font-size:16px;">TUBE DE LA DÉCENNIE</div>
          ${win ? `<div style="font-size:17px;font-weight:900;color:#fff;margin-top:6px;">${esc(win.title)} — ${esc(win.artist)} (${win.year})</div>` : ""}
          <div class="ma-standings-list">${ranksHtml}</div>
          ${hostActions}
        `;
        document.getElementById("ma-btn-replay")?.addEventListener("click", () => sendWs({ type: "start_game" }));
        document.getElementById("ma-btn-end-salon")?.addEventListener("click", () => sendWs({ type: "return_lobby" }));
      }

      const waitEl = document.getElementById("ma-wait-status");
      if (waitEl) {
        const showWait = isVotingPhase;
        waitEl.classList.toggle("hidden", !showWait);
        if (showWait) {
          const total = (state.players || []).length;
          const voted = (state.players || []).filter((p) => p.hasVoted).length;
          waitEl.textContent = `Attente des autres joueurs (${voted}/${total} ont voté)...`;
        }
      }
      const tipEl = document.querySelector(".ma-footer-tip");
      if (tipEl) {
        tipEl.textContent = state.phase === "GAME_OVER"
          ? "Merci d'avoir joué à C'était Mieux Avant !"
          : (state.phase === "YEAR_REVEAL"
            ? "Prochaine année dans quelques instants..."
            : "Regarde la TV pour voir quel tube sera sauvé !");
      }
    }
  };
})();
