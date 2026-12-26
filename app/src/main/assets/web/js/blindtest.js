(function () {
  window.bindBlindTestControls = function () {
    const buzzBtn = document.getElementById("btn-bt-buzz");
    if (buzzBtn && !buzzBtn.dataset.bound) {
      buzzBtn.dataset.bound = "1";
      buzzBtn.onclick = () => {
        if (navigator.vibrate) try { navigator.vibrate(45); } catch (_) {}
        send({ type: "blindtest_action", action: "buzz" });
      };
    }

    const typeForm = document.getElementById("bt-m-type-form");
    const typeInput = document.getElementById("bt-m-type-input");
    if (typeForm && !typeForm.dataset.bound) {
      typeForm.dataset.bound = "1";
      typeForm.onsubmit = (e) => {
        e.preventDefault();
        const val = typeInput?.value?.trim();
        if (!val) return;
        send({ type: "blindtest_action", action: "type", text: val });
      };
    }

    const yesBtn = document.getElementById("btn-bt-host-yes");
    const noBtn = document.getElementById("btn-bt-host-no");
    if (yesBtn && !yesBtn.dataset.bound) {
      yesBtn.dataset.bound = "1";
      yesBtn.onclick = () => send({ type: "blindtest_action", action: "validate_yes" });
    }
    if (noBtn && !noBtn.dataset.bound) {
      noBtn.dataset.bound = "1";
      noBtn.onclick = () => send({ type: "blindtest_action", action: "validate_no" });
    }

    const salonBtn = document.getElementById("btn-bt-return-lobby");
    const goLobbyBtn = document.getElementById("btn-bt-go-lobby");
    const backSetupBtn = document.getElementById("btn-bt-back-setup");
    const launchBtn = document.getElementById("btn-bt-launch");
    if (salonBtn && !salonBtn.dataset.bound) {
      salonBtn.dataset.bound = "1";
      salonBtn.onclick = () => send({ type: "return_lobby" });
    }
    if (goLobbyBtn && !goLobbyBtn.dataset.bound) {
      goLobbyBtn.dataset.bound = "1";
      goLobbyBtn.onclick = () => send({ type: "return_lobby" });
    }
    if (backSetupBtn && !backSetupBtn.dataset.bound) {
      backSetupBtn.dataset.bound = "1";
      backSetupBtn.onclick = () => send({ type: "blindtest_action", action: "back_to_setup" });
    }
    if (launchBtn && !launchBtn.dataset.bound) {
      launchBtn.dataset.bound = "1";
      launchBtn.onclick = () => send({ type: "blindtest_action", action: "launch" });
    }

    document.querySelectorAll("#bt-setup-themes [data-bttheme]").forEach((chip) => {
      if (!chip.dataset.bound) {
        chip.dataset.bound = "1";
        chip.onclick = () => send({ type: "blindtest_config", btTheme: chip.dataset.bttheme, btCustomQuery: "" });
      }
    });
    const btCustom = document.getElementById("bt-setup-query");
    if (btCustom && !btCustom.dataset.bound) {
      btCustom.dataset.bound = "1";
      btCustom.onchange = () => send({ type: "blindtest_config", btCustomQuery: btCustom.value.trim() });
    }
    ["show_tv", "qcm", "typing", "buzzer"].forEach((m) => {
      const b = document.getElementById(`btn-bt-mode-${m}`);
      if (b && !b.dataset.bound) {
        b.dataset.bound = "1";
        b.onclick = () => send({ type: "blindtest_config", btMode: m });
      }
    });
    [10, 15, 20, 30].forEach((r) => {
      const b = document.getElementById(`btn-bt-rounds-${r}`);
      if (b && !b.dataset.bound) {
        b.dataset.bound = "1";
        b.onclick = () => send({ type: "blindtest_config", btRoundCount: r });
      }
    });
    [5, 10, 15, 30].forEach((c) => {
      const b = document.getElementById(`btn-bt-clip-${c}`);
      if (b && !b.dataset.bound) {
        b.dataset.bound = "1";
        b.onclick = () => send({ type: "blindtest_config", btClipSeconds: c });
      }
    });
    ["easy", "balanced", "expert"].forEach((d) => {
      const b = document.getElementById(`btn-bt-diff-${d}`);
      if (b && !b.dataset.bound) {
        b.dataset.bound = "1";
        b.onclick = () => send({ type: "blindtest_config", btDifficulty: d });
      }
    });
    const btAp = document.getElementById("bt-toggle-apero");
    if (btAp && !btAp.dataset.bound) {
      btAp.dataset.bound = "1";
      btAp.onchange = () => send({ type: "blindtest_config", btAperoMode: btAp.checked });
    }
  };

  let lastQcmSignature = "";
  let lastRoundKey = "";

  function fmtPts(n) {
    return String(Math.round(n || 0)).replace(/\B(?=(\d{3})+(?!\d))/g, " ");
  }

  function renderRankingRows(container, players, myId, limit) {
    if (!container) return;
    const sorted = [...(players || [])].sort((a, b) => (b.score || 0) - (a.score || 0)).slice(0, limit);
    container.innerHTML = "";
    let currentRank = 1;
    sorted.forEach((p, idx) => {
      if (idx > 0 && (p.score || 0) < (sorted[idx - 1].score || 0)) {
        currentRank = idx + 1;
      }
      const row = document.createElement("div");
      row.className = "bt-go-row" + (currentRank === 1 ? " is-top1" : "") + (p.id === myId ? " is-me" : "");
      const left = document.createElement("span");
      left.className = "bt-go-left";
      const rank = document.createElement("span");
      rank.className = "bt-go-rank";
      rank.textContent = `#${currentRank}`;
      const av = document.createElement("img");
      av.className = "bt-go-av";
      av.alt = "";
      av.src = typeof playerAvatarSrc === "function" ? playerAvatarSrc(p) : "/tv/tex/avatar_1.jpg";
      const nm = document.createElement("span");
      nm.textContent = (p.name || "").toUpperCase();
      left.appendChild(rank);
      left.appendChild(av);
      left.appendChild(nm);

      const right = document.createElement("span");
      right.className = "bt-go-pts";
      const pts = p.score || 0;
      right.textContent = `${fmtPts(pts)} ${pts === 1 ? "PT" : "PTS"}`;
      row.appendChild(left);
      row.appendChild(right);
      container.appendChild(row);
    });
  }

  window.BlindTestUI = {
    update(st) {
      if (!st) return;
      const pid = st.myPlayerId || window.myPlayerId;
      const me = (st.players || []).find((p) => p.id === pid);

      const roundKey = `${st.round || 0}|${st.roundType || ""}|${st.phase || ""}`;
      if (st.phase === "ROUND_INTRO" && lastRoundKey !== roundKey) {
        const ti = document.getElementById("bt-m-type-input");
        if (ti) ti.value = "";
        lastQcmSignature = "";
        const qg = document.getElementById("bt-m-qcm-grid");
        if (qg) qg.innerHTML = "";
      }
      lastRoundKey = roundKey;

      if (me) {
        const av = document.getElementById("bt-m-avatar");
        if (av && typeof playerAvatarSrc === "function") av.src = playerAvatarSrc(me);
        if (av && me.colorHex) {
          av.style.borderColor = me.colorHex;
          av.style.boxShadow = `0 0 12px ${me.colorHex}`;
        }
        const nm = document.getElementById("bt-m-name");
        if (nm) nm.textContent = me.name || "JOUEUR";
        const sc = document.getElementById("bt-m-score");
        if (sc) {
          const pts = me.score || 0;
          sc.textContent = `${fmtPts(pts)} ${pts === 1 ? "PT" : "PTS"}`;
          sc.classList.toggle("hidden", st.phase === "SETUP");
        }
      }

      const roundEl = document.getElementById("bt-m-round-text");
      if (roundEl) {
        roundEl.textContent = st.phase === "SETUP" ? "SALON" : `${st.round || 1} / ${st.totalRounds || 15}`;
      }

      const hudLive = document.getElementById("bt-m-hud-live");
      if (hudLive) hudLive.classList.toggle("hidden", st.phase === "SETUP" || st.phase === "GAME_OVER");

      const hideRevealTimer = st.phase === "REVEAL" || st.phase === "ROUND_INTRO";
      const timerWrap = document.querySelector("#bt-m-hud-live .bt-m-timer-wrap");
      if (timerWrap) timerWrap.classList.toggle("hidden", hideRevealTimer);
      const timerFill = document.getElementById("bt-m-timer-fill");
      if (timerFill) {
        const pct = st.totalMs > 0 ? Math.max(0, Math.min(100, (st.remainingMs / st.totalMs) * 100)) : 0;
        timerFill.style.width = `${pct}%`;
      }
      const timerSec = document.getElementById("bt-m-timer-sec");
      const secText = `${Math.ceil((st.remainingMs || 0) / 1000)}s`;
      if (timerSec) {
        timerSec.textContent = secText;
        timerSec.classList.toggle("hidden", hideRevealTimer);
      }
      const vinylSec = document.getElementById("bt-m-vinyl-sec");
      if (vinylSec) vinylSec.textContent = secText;
      const themePill = document.getElementById("bt-m-theme-pill");
      if (themePill) {
        const modeMap = { QCM: "QCM", TYPING: "CLAVIER", BUZZER: "BUZZER" };
        themePill.textContent = `${st.themeLabel || "BLIND TEST"} • ${modeMap[st.roundType] || ""}`;
      }

      const isHost = !!(me && me.isHost);
      document.getElementById("btn-bt-return-lobby")?.classList.toggle("hidden", !isHost);

      const setupHostBox = document.getElementById("bt-m-setup-host");
      const setupGuestBox = document.getElementById("bt-m-setup-guest");
      const waitBox = document.getElementById("bt-m-wait");
      const buzzBox = document.getElementById("bt-m-buzzer-box");
      const qcmBox = document.getElementById("bt-m-qcm-box");
      const typeBox = document.getElementById("bt-m-type-box");
      const revBox = document.getElementById("bt-m-reveal-box");
      const goBox = document.getElementById("bt-m-gameover-box");
      [setupHostBox, setupGuestBox, waitBox, buzzBox, qcmBox, typeBox, revBox, goBox].forEach((b) => b?.classList.add("hidden"));

      if (st.phase === "SETUP") {
        if (isHost) {
          setupHostBox?.classList.remove("hidden");
          const th = st.configThemeId || "annees_90";
          const cqVal = st.configCustomQuery || "";
          document.querySelectorAll("#bt-setup-themes [data-bttheme]").forEach((c) => {
            c.classList.toggle("selected", c.dataset.bttheme === th && !cqVal.trim());
          });
          const cq = document.getElementById("bt-setup-query");
          if (cq && document.activeElement !== cq) cq.value = cqVal;
          ["show_tv", "qcm", "typing", "buzzer"].forEach((m) => {
            document.getElementById(`btn-bt-mode-${m}`)?.classList.toggle("active", (st.configMode || "show_tv") === m);
          });
          [10, 15, 20, 30].forEach((r) => {
            document.getElementById(`btn-bt-rounds-${r}`)?.classList.toggle("active", (st.configRoundCount || 15) === r);
          });
          [5, 10, 15, 30].forEach((c) => {
            document.getElementById(`btn-bt-clip-${c}`)?.classList.toggle("active", (st.configClipSeconds || 15) === c);
          });
          ["easy", "balanced", "expert"].forEach((d) => {
            document.getElementById(`btn-bt-diff-${d}`)?.classList.toggle("active", (st.configDifficulty || "balanced") === d);
          });
          const btAp = document.getElementById("bt-toggle-apero");
          if (btAp) btAp.checked = !!st.aperoMode;
        } else {
          setupGuestBox?.classList.remove("hidden");
          const gw = document.getElementById("bt-guest-wait-msg");
          if (gw) gw.textContent = `${st.hostName || "L'hôte"} prépare la playlist…`;
          const gs = document.getElementById("bt-guest-summary");
          if (gs) {
            const modeMap = { show_tv: "Mixte", qcm: "100% QCM", typing: "100% Clavier", buzzer: "100% Buzzer" };
            const diffMap = { easy: "Hits", balanced: "Équilibré", expert: "Expert" };
            gs.innerHTML = `<span class="bt-guest-badge">${st.themeLabel || "ANNÉES 90"}</span>
              <span class="bt-guest-badge" style="border-color:#ff2e93;background:rgba(255,46,147,0.16)">${modeMap[st.configMode] || "Mixte"}</span>
              <span class="bt-guest-badge" style="border-color:#ffd54f;background:rgba(255,213,79,0.16)">${st.configRoundCount || 15} manches • ${st.configClipSeconds || 15}s</span>
              <span class="bt-guest-badge" style="border-color:#c084fc;background:rgba(156,77,255,0.16)">${diffMap[st.configDifficulty] || "Équilibré"}</span>`;
          }
          const gp = document.getElementById("bt-guest-players");
          if (gp) {
            gp.innerHTML = (st.players || []).map((p) => {
              const av = typeof playerAvatarSrc === "function" ? playerAvatarSrc(p) : "/tv/tex/avatar_1.jpg";
              const col = p.colorHex || "#00e5ff";
              return `<div class="bt-guest-chip" style="border-color:${col}"><img src="${av}" alt="" /><span>${p.name}${p.isHost ? " (Hôte)" : ""}</span></div>`;
            }).join("");
          }
        }
      } else if (st.phase === "LOADING" || st.phase === "ROUND_INTRO" || st.phase === "ERROR") {
        waitBox?.classList.remove("hidden");
        const wt = document.getElementById("bt-m-wait-title");
        const ws = document.getElementById("bt-m-wait-sub");
        if (st.phase === "LOADING") {
          if (wt) wt.textContent = "CHARGEMENT DEEZER…";
          if (ws) ws.textContent = "Préparation des extraits musicaux";
        } else if (st.phase === "ERROR") {
          if (wt) wt.textContent = "ERREUR";
          if (ws) ws.textContent = st.errorMessage || "Impossible de lancer la playlist.";
        } else {
          if (wt) wt.textContent = st.questionPrompt || "PRÉPAREZ-VOUS…";
          if (ws) ws.textContent = `Manche ${st.round} / ${st.totalRounds}`;
        }
      } else if (st.phase === "REVEAL") {
        revBox?.classList.remove("hidden");
        const rev = st.reveal || {};
        const cov = document.getElementById("bt-m-reveal-cover");
        if (cov && rev.coverUrl) cov.src = rev.coverUrl;
        const rt = document.getElementById("bt-m-reveal-title");
        if (rt) rt.textContent = rev.title || "";
        const ra = document.getElementById("bt-m-reveal-artist");
        if (ra) ra.textContent = rev.artist || "";
        const rbadge = document.getElementById("bt-m-reveal-badge");
        if (rbadge) {
          if (me && me.roundDelta > 0) rbadge.textContent = "BONNE RÉPONSE !";
          else if (rev.winnerName) rbadge.textContent = `LE PLUS RAPIDE : ${rev.winnerName.toUpperCase()}`;
          else rbadge.textContent = "RÉVÉLATION DU MORCEAU";
        }
        const rd = document.getElementById("bt-m-reveal-delta");
        if (rd) {
          if (me && me.roundDelta > 0) {
            rd.textContent = `+${fmtPts(me.roundDelta)} PTS !`;
            rd.classList.remove("hidden");
          } else {
            rd.classList.add("hidden");
          }
        }
        renderRankingRows(document.getElementById("bt-m-reveal-standings"), st.players, pid, 4);
      } else if (st.phase === "GAME_OVER") {
        goBox?.classList.remove("hidden");
        const winEl = document.getElementById("bt-m-winner");
        if (winEl) {
          const wName = (st.winnerName || "Champion").toUpperCase();
          const verb = wName.includes(" & ") ? "REMPORTENT" : "REMPORTE";
          winEl.textContent = `${wName} ${verb} LA PARTIE !`;
        }
        renderRankingRows(document.getElementById("bt-m-go-podium"), st.players, pid, 4);
        const gageEl = document.getElementById("bt-m-gage");
        if (gageEl) {
          if (st.aperoGage) {
            gageEl.textContent = `GAGE APÉRO : ${st.aperoGage}`;
            gageEl.classList.remove("hidden");
          } else {
            gageEl.classList.add("hidden");
          }
        }
        document.getElementById("bt-m-go-host")?.classList.toggle("hidden", !isHost);
      } else if (st.roundType === "BUZZER") {
        buzzBox?.classList.remove("hidden");
        const buzzBtn = document.getElementById("btn-bt-buzz");
        const arbPanel = document.getElementById("bt-m-arb-panel");
        const arbStatus = document.getElementById("bt-m-arb-status");
        const buzzHint = document.getElementById("bt-m-buzz-hint");
        const isArb = !!st.myIsArbitrator;
        const canArbitrate = isArb || (isHost && !st.arbitratorId);
        const showBuzzBtns = canArbitrate && st.phase === "BUZZ_LOCKED";
        if (buzzBtn) {
          buzzBtn.classList.toggle("hidden", isArb);
          buzzBtn.disabled = st.phase !== "PLAYING" || !!st.myLockedOut || isArb;
        }
        if (buzzHint) {
          buzzHint.classList.toggle("hidden", isArb);
          if (!isArb) {
            if (st.phase === "BUZZ_LOCKED") {
              buzzHint.textContent = `${st.buzzedPlayerName || "Quelqu'un"} a buzzé !`;
            } else if (st.myLockedOut) {
              buzzHint.textContent = "Verrouillé pour cette manche…";
            } else {
              buzzHint.textContent = st.arbitratorName ? `Arbitre : ${st.arbitratorName} — Appuie dès que tu sais !` : "Appuie dès que tu sais !";
            }
          }
        }
        if (arbPanel) arbPanel.classList.toggle("hidden", !canArbitrate);
        if (arbStatus) {
          if (st.phase === "BUZZ_LOCKED") {
            arbStatus.textContent = `${(st.buzzedPlayerName || "Un joueur").toUpperCase()} A BUZZÉ — VÉRIFIE SA RÉPONSE À\u00A0L'ORAL\u00A0!`;
          } else {
            arbStatus.textContent = "Écoute bien l'extrait : dès qu'un joueur buzze, la réponse s'affichera ici.";
          }
        }
        const hostAns = document.getElementById("bt-m-host-answer");
        const hostBtns = document.getElementById("bt-m-host-buzz-btns");
        if (hostBtns) hostBtns.classList.toggle("hidden", !showBuzzBtns);
        if (hostAns) {
          if (showBuzzBtns && st.myHostAnswerHint) {
            hostAns.textContent = `Réponse : ${st.myHostAnswerHint}`;
            hostAns.classList.remove("hidden");
          } else {
            hostAns.classList.add("hidden");
          }
        }
      } else if (st.roundType === "QCM") {
        qcmBox?.classList.remove("hidden");
        const qp = document.getElementById("bt-m-qcm-prompt");
        if (qp) qp.textContent = st.questionPrompt || "QUI CHANTE ?";
        const grid = document.getElementById("bt-m-qcm-grid");
        if (grid) {
          const letters = ["A", "B", "C", "D"];
          const opts = st.qcmOptions || [];
          const sig = `${st.round}|${opts.map((o) => `${o.id}:${o.label}`).join("|")}`;
          if (lastQcmSignature !== sig || grid.children.length === 0) {
            lastQcmSignature = sig;
            grid.innerHTML = "";
            opts.forEach((opt, i) => {
              const b = document.createElement("button");
              b.type = "button";
              b.dataset.idx = String(i);
              b.dataset.optId = opt.id;
              b.className = "bt-qcm-btn";
              const letSpan = document.createElement("span");
              letSpan.className = "bt-qcm-letter";
              letSpan.textContent = letters[i] || "";
              const lblSpan = document.createElement("span");
              lblSpan.textContent = opt.label || "";
              b.appendChild(letSpan);
              b.appendChild(lblSpan);
              b.onclick = () => send({ type: "blindtest_action", action: "qcm", choice: opt.id });
              grid.appendChild(b);
            });
          }
          grid.querySelectorAll(".bt-qcm-btn").forEach((b) => {
            const optId = b.dataset.optId;
            b.classList.toggle("selected", st.mySelectedOptionId === optId);
            b.classList.toggle("correct", !!st.correctOptionId && st.correctOptionId === optId);
            b.disabled = !!st.mySelectedOptionId || st.phase !== "PLAYING";
          });
        }
      } else if (st.roundType === "TYPING") {
        typeBox?.classList.remove("hidden");
        const tp = document.getElementById("bt-m-type-prompt");
        if (tp) tp.textContent = st.questionPrompt || "QUEL EST LE TITRE ?";
        const fb = document.getElementById("bt-m-type-feedback");
        if (fb) {
          if (st.myTypingMessage) {
            fb.textContent = st.myTypingMessage;
            fb.className = "bt-type-feedback " + (st.myTypingFeedback || "").toLowerCase();
            fb.classList.remove("hidden");
          } else {
            fb.classList.add("hidden");
          }
        }
      }

      // Rotating arbitrator bar for BUZZ_LOCKED (fallback to host if single-player)
    }
  };
})();
