(function () {
  let latestDcState = null;
  let selectedCardPlayerId = null;

  function cleanFr(str) {
    return String(str || "").replace(/week-end/gi, (m) => m.replace("-", "\u2011"));
  }

  function esc(str) {
    return cleanFr(str)
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;");
  }

  function avatarSrc(p) {
    if (p && p.selfieBase64) return p.selfieBase64;
    const av = p && p.avatar && String(p.avatar).startsWith("avatar_") ? p.avatar : "avatar_1";
    return `/tv/tex/${av}.jpg?v=5.8`;
  }

  const SCALE_COLORS = [
    "#e11d48", "#f43f5e", "#c026d3", "#7c3aed", "#3b82f6",
    "#06b6d4", "#14b8a6", "#84cc16", "#f59e0b", "#facc15"
  ];

  function levelGuideFr(n, minLabel, maxLabel) {
    const num = Number(n) || 5;
    const minTxt = String(minLabel || "le minimum").replace(/\s*\(1\)$/, "");
    const maxTxt = String(maxLabel || "le maximum").replace(/\s*\(10\)$/, "");
    if (num <= 2) return `Ton niveau est ${num} : tout près de «\u00A0${minTxt}\u00A0» (bas de l'échelle).`;
    if (num <= 4) return `Ton niveau est ${num} : plutôt du côté de «\u00A0${minTxt}\u00A0».`;
    if (num === 5) return `Ton niveau est 5 : juste au milieu, légèrement côté «\u00A0${minTxt}\u00A0».`;
    if (num === 6) return `Ton niveau est 6 : juste au milieu, légèrement côté «\u00A0${maxTxt}\u00A0».`;
    if (num <= 8) return `Ton niveau est ${num} : plutôt proche de «\u00A0${maxTxt}\u00A0».`;
    return `Ton niveau est ${num} : tout près du sommet «\u00A0${maxTxt}\u00A0»\u00A0!`;
  }

  function renderHeartSvg(alive) {
    if (alive) {
      return `<svg width="13" height="13" viewBox="0 0 24 24" fill="#ef4444" stroke="#fca5a5" stroke-width="1.5" aria-hidden="true"><path d="M12 21s-7.5-4.8-9.6-9.1C.8 8.6 2.7 5 6.4 5c2.1 0 3.7 1.1 5.6 3.1C13.9 6.1 15.5 5 17.6 5c3.7 0 5.6 3.6 4 6.9C19.5 16.2 12 21 12 21z"/></svg>`;
    }
    return `<svg width="13" height="13" viewBox="0 0 24 24" fill="rgba(15,23,42,0.85)" stroke="#94a3b8" stroke-width="1.7" aria-hidden="true"><path d="M12 21s-7.5-4.8-9.6-9.1C.8 8.6 2.7 5 6.4 5c2.1 0 3.7 1.1 5.6 3.1C13.9 6.1 15.5 5 17.6 5c3.7 0 5.6 3.6 4 6.9C19.5 16.2 12 21 12 21z"/><path d="M12 8l-2 4.5 3.5 3-1.5 4" fill="none" stroke="#f87171" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round"/></svg>`;
  }

  function showOnlySubview(id) {
    ["dc-view-write", "dc-view-wait", "dc-view-capten-wait", "dc-view-capten-pick", "dc-view-result"].forEach((vid) => {
      const el = document.getElementById(vid);
      if (el) el.classList.toggle("hidden", vid !== id);
    });
  }

  function renderDixCord(st) {
    latestDcState = st;
    if (!st) return;
    const pid = (typeof myPlayerId !== "undefined" && myPlayerId) || window.myPlayerId;
    const me = (st.players || []).find((p) => p.id === pid);
    const isHostUser = !!(me && me.isHost);

    // Topbar identity + avatar color sync with TV
    const avEl = document.getElementById("dc-m-avatar");
    if (avEl && me) {
      avEl.src = avatarSrc(me);
      if (me.colorHex) avEl.style.borderColor = me.colorHex;
    }
    const nameEl = document.getElementById("dc-m-name");
    if (nameEl) nameEl.textContent = (me ? me.name : "JOUEUR").toUpperCase();
    const subEl = document.getElementById("dc-m-subrole");
    if (subEl) subEl.textContent = st.myIsCapTen ? "CAP'TEN" : `${me ? me.score : 0} PTS`;

    const salonBtn = document.getElementById("btn-dc-salon");
    if (salonBtn) salonBtn.classList.toggle("hidden", !isHostUser);

    // Timer vs Hearts vs Team Score (GAME_OVER) in top-right
    const timerBox = document.getElementById("dc-m-timer-box");
    const timerVal = document.getElementById("dc-m-timer-val");
    const livesBox = document.getElementById("dc-m-lives-box");
    const heartsEl = document.getElementById("dc-m-lives-hearts");
    const teamBox = document.getElementById("dc-m-team-box");
    const teamVal = document.getElementById("dc-m-team-val");

    if (st.phase === "GAME_OVER") {
      timerBox?.classList.add("hidden");
      livesBox?.classList.add("hidden");
      teamBox?.classList.remove("hidden");
      if (teamVal) teamVal.textContent = `${st.teamScore || 0} PTS`;
    } else if (st.phase === "WRITING" && !st.myIsCapTen && st.timerMaxSec > 0) {
      teamBox?.classList.add("hidden");
      timerBox?.classList.remove("hidden");
      livesBox?.classList.add("hidden");
      if (timerVal) timerVal.textContent = `${st.timerRemainingSec}s`;
    } else {
      teamBox?.classList.add("hidden");
      timerBox?.classList.add("hidden");
      livesBox?.classList.remove("hidden");
      const livesLbl = document.getElementById("dc-m-lives-lbl");
      const maxL = st.maxLives || 4;
      const curL = st.lives ?? maxL;
      if (livesLbl) livesLbl.textContent = `VIES ${curL}/${maxL}`;
      if (heartsEl) {
        let html = "";
        for (let i = 0; i < maxL; i++) {
          html += renderHeartSvg(i < curL);
        }
        heartsEl.innerHTML = html;
      }
    }

    // Subviews by phase & role
    if (st.phase === "WRITING") {
      if (st.myIsCapTen) {
        showOnlySubview("dc-view-capten-wait");
        const rbEl = document.getElementById("dc-capten-round-badge");
        if (rbEl) rbEl.textContent = `MANCHE ${st.roundNumber} / ${st.totalRounds}`;
        const tEl = document.getElementById("dc-capten-wait-theme");
        if (tEl) tEl.textContent = `«\u00A0${cleanFr(st.theme)}\u00A0»`;
        const eEl = document.getElementById("dc-capten-wait-extremes");
        if (eEl) eEl.textContent = `1 = ${st.minLabel}  •  10 = ${st.maxLabel}`;
        const cEl = document.getElementById("dc-capten-wait-counter");
        if (cEl) cEl.textContent = `${st.submittedCount || 0} / ${st.expectedCount || 0} réponses reçues`;
        const wtEl = document.getElementById("dc-capten-wait-timer");
        if (wtEl) {
          if (st.timerMaxSec > 0) {
            wtEl.textContent = `${st.timerRemainingSec}s`;
            wtEl.classList.remove("hidden");
          } else {
            wtEl.classList.add("hidden");
          }
        }
        const rEl = document.getElementById("dc-capten-wait-roster");
        if (rEl) {
          rEl.innerHTML = (st.cards || []).map((c) =>
            `<span class="dc-roster-chip ${c.hasSubmitted ? "ready" : ""}">${esc(c.playerName)}${c.hasSubmitted ? "\u00A0✓" : "…"}</span>`
          ).join("");
        }
      } else if (!st.myHasSubmitted) {
        showOnlySubview("dc-view-write");
        const num = st.mySecretNumber || 5;
        const kick = document.getElementById("dc-secret-kicker");
        if (kick) kick.textContent = `MANCHE ${st.roundNumber} • TON NUMÉRO SECRET EST :`;
        const numEl = document.getElementById("dc-secret-num");
        if (numEl) numEl.textContent = String(num);
        const plateEl = document.getElementById("dc-gold-plate");
        const badgeEl = document.getElementById("dc-write-scale-badge");
        const lvlCol = SCALE_COLORS[Math.max(0, Math.min(9, num - 1))];
        if (plateEl) plateEl.style.setProperty("--dc-lvl-col", lvlCol);
        if (badgeEl) {
          badgeEl.textContent = `CASE ${num} SUR L'ÉCHELLE`;
          badgeEl.style.setProperty("--dc-lvl-col", lvlCol);
        }
        const thEl = document.getElementById("dc-write-theme");
        if (thEl) thEl.textContent = `«\u00A0${cleanFr(st.theme)}\u00A0»`;
        const minEl = document.getElementById("dc-write-min");
        if (minEl) minEl.textContent = `1 = ${String(st.minLabel || "").replace(/\s*\(1\)$/, "")}`;
        const maxEl = document.getElementById("dc-write-max");
        if (maxEl) maxEl.textContent = `10 = ${String(st.maxLabel || "").replace(/\s*\(10\)$/, "")}`;
        const gEl = document.getElementById("dc-write-level-guide");
        if (gEl) gEl.textContent = levelGuideFr(num, st.minLabel, st.maxLabel);
        const inLbl = document.getElementById("dc-input-label");
        if (inLbl) inLbl.textContent = `TA RÉPONSE (NIVEAU ${num}) :`;
        const inEl = document.getElementById("dc-answer-input");
        const clrBtn = document.getElementById("btn-dc-clear-input");
        if (clrBtn) clrBtn.classList.toggle("hidden", !(inEl && inEl.value.length > 0));
        const tipEl = document.getElementById("dc-write-tip");
        if (tipEl) tipEl.innerHTML = `<strong>Conseil :</strong> Sois bien à la hauteur de ton ${num} !`;
        const errEl = document.getElementById("dc-write-error");
        if (errEl) {
          if (st.errorMessage) {
            errEl.textContent = st.errorMessage;
            errEl.classList.remove("hidden");
          } else {
            errEl.classList.add("hidden");
          }
        }
      } else {
        renderWaitSubview(st, false);
      }
      return;
    }

    if (st.phase === "REVEALING") {
      if (st.myIsCapTen) {
        showOnlySubview("dc-view-capten-pick");
        renderCapTenPick(st);
      } else {
        renderWaitSubview(st, true);
      }
      return;
    }

    // ROUND_RESULT or GAME_OVER
    showOnlySubview("dc-view-result");
    const isGameOver = st.phase === "GAME_OVER";
    const trophyEl = document.getElementById("dc-res-trophy");
    const trophyImgEl = document.getElementById("dc-res-trophy-img");
    if (trophyEl) trophyEl.classList.toggle("hidden", !isGameOver);
    if (isGameOver && trophyImgEl) {
      const sortedAll = [...(st.players || [])].sort((a, b) => (b.score - a.score) || String(a.name || "").localeCompare(String(b.name || ""), "fr"));
      let myRank = 99;
      let rCursor = 1;
      sortedAll.forEach((p, idx) => {
        if (idx > 0 && p.score < sortedAll[idx - 1].score) rCursor = idx + 1;
        if (p.id === pid) myRank = rCursor;
      });
      if (myRank === 1) trophyImgEl.src = "/tv/tex/dixcord_trophy_emblem.jpg";
      else if (myRank === 2) trophyImgEl.src = "/tv/tex/dixcord_silver_medal.jpg";
      else if (myRank === 3) trophyImgEl.src = "/tv/tex/dixcord_bronze_medal.jpg";
      else trophyImgEl.src = "/tv/tex/rules_dixcord_stage.jpg";
    }
    const badge = document.getElementById("dc-res-badge");
    if (badge) badge.textContent = isGameOver ? "FIN DE PARTIE" : `FIN DE MANCHE ${st.roundNumber} / ${st.totalRounds}`;
    const title = document.getElementById("dc-res-title");
    if (title) title.textContent = isGameOver ? "CLASSEMENT FINAL !" : (st.statusBanner || "MANCHE TERMINÉE");
    const scorePill = document.getElementById("dc-res-score-pill");
    if (scorePill) {
      scorePill.textContent = isGameOver
        ? `SCORE COOPÉRATIF ÉQUIPE : ${st.teamScore} PTS`
        : `+${st.roundPointsEarned} PTS ÉQUIPE • TOTAL : ${st.teamScore} PTS`;
    }
    const sub = document.getElementById("dc-res-sub");
    if (sub) {
      const rawSub = isGameOver
        ? "Podium individuel (bonus MVP) • Bravo à toute l'équipe\u00A0!"
        : String(st.subStatusBanner || "").replace(/Préparez-vous/g, "Préparez\u2011vous");
      sub.textContent = rawSub;
    }

    const sumEl = document.getElementById("dc-res-cards-summary");
    if (sumEl) {
      if (isGameOver) {
        const sortedP = [...(st.players || [])].sort((a, b) => (b.score - a.score) || String(a.name || "").localeCompare(String(b.name || ""), "fr"));
        let curRank = 1;
        sumEl.innerHTML = sortedP.map((p, idx) => {
          if (idx > 0 && p.score < sortedP[idx - 1].score) curRank = idx + 1;
          const tied = sortedP.filter((x) => x.score === p.score).length > 1;
          const rankCls = curRank === 1 ? "rank-1" : (curRank === 2 ? "rank-2" : (curRank === 3 ? "rank-3" : "rank-rest"));
          const rankLbl = tied ? `#${curRank} ex-æquo` : `#${curRank}`;
          return `<div class="dc-feed-row">
            <span class="dc-feed-left">
              <img class="dc-feed-av" src="${avatarSrc(p)}" style="border-color:${esc(p.colorHex || "#facc15")}" alt="" />
              <span><strong>${rankLbl} · ${esc(p.name)}</strong></span>
            </span>
            <span class="dc-feed-num ${rankCls}">${p.score}\u00A0${p.score <= 1 ? "pt" : "pts"}</span>
          </div>`;
        }).join("");
      } else {
        const sortedC = [...(st.cards || [])].sort((a, b) => (a.secretNumber || 99) - (b.secretNumber || 99));
        sumEl.innerHTML = sortedC.map((c) => {
          const unranked = c.revealOrder == null;
          const ord = c.revealOrder ? `Tour ${c.revealOrder} · ` : "";
          const mark = unranked ? "—" : (c.isError ? "✗" : "✓");
          const badgeCls = unranked ? "unranked" : (c.isError ? "err" : "");
          return `<div class="dc-feed-row">
            <span class="dc-feed-left">
              <img class="dc-feed-av" src="${avatarSrc(c)}" style="border-color:${esc(c.colorHex || "#facc15")}" alt="" />
              <span><strong>${ord}${esc(c.playerName)} :</strong> ${esc(c.answerText)}</span>
            </span>
            <span class="dc-feed-num ${badgeCls}">${c.secretNumber ?? "?"}\u00A0${mark}</span>
          </div>`;
        }).join("");
      }
    }
    const resScaleEl = document.getElementById("dc-res-scale-strip");
    const resLegendEl = document.getElementById("dc-res-scale-legend");
    if (resScaleEl) {
      if (isGameOver) {
        resScaleEl.classList.add("hidden");
        if (resLegendEl) resLegendEl.classList.add("hidden");
      } else {
        const hitSet = new Set((st.cards || []).map((c) => Number(c.secretNumber)).filter((n) => n >= 1 && n <= 10));
        resScaleEl.innerHTML = SCALE_COLORS.map((col, idx) => {
          const n = idx + 1;
          const lit = hitSet.has(n);
          const textCol = n >= 8 ? "color:#0f172a;text-shadow:none;" : "";
          return `<span class="${lit ? "lit" : "dim"}" style="background:linear-gradient(180deg, rgba(255,255,255,0.22) 0%, transparent 45%, rgba(0,0,0,0.26) 100%), ${col};${textCol}">${n}</span>`;
        }).join("");
        resScaleEl.classList.remove("hidden");
        if (resLegendEl) {
          const minTxt = String(st.minLabel || "Minimum").replace(/\s*\(1\)$/, "");
          const maxTxt = String(st.maxLabel || "Maximum").replace(/\s*\(10\)$/, "");
          resLegendEl.innerHTML = `<span>1 = ${esc(minTxt)}</span><span>10 = ${esc(maxTxt)}</span>`;
          resLegendEl.classList.remove("hidden");
        }
      }
    }

    const personalCard = document.getElementById("dc-res-personal-card");
    if (personalCard) {
      if (isGameOver) {
        const sortedAll = [...(st.players || [])].sort((a, b) => (b.score - a.score) || String(a.name || "").localeCompare(String(b.name || ""), "fr"));
        let rCur = 1;
        let myRank = 1;
        sortedAll.forEach((p, idx) => {
          if (idx > 0 && p.score < sortedAll[idx - 1].score) rCur = idx + 1;
          if (p.id === pid) myRank = rCur;
        });
        const isTied = sortedAll.filter((x) => sortedAll.find((y) => y.id === pid)?.score === x.score).length > 1;
        const verdict = st.teamScore >= (st.totalRounds || 3) * 80
          ? "LÉGENDES ABSOLUES DU 1 À 10 !"
          : (st.teamScore >= (st.totalRounds || 3) * 50
            ? "ÉQUIPE SUR LA MÊME LONGUEUR D'ONDE !"
            : "BEL EFFORT D'ÉQUIPE !");
        personalCard.innerHTML = `
          <div class="dc-res-personal-kicker">${verdict}</div>
          <div class="dc-res-personal-body">Ton rang final\u00A0: <strong>#${myRank}${isTied ? "\u00A0ex-æquo" : ""}</strong> avec <span style="white-space:nowrap"><strong>${me ? me.score : 0}\u00A0pts</strong></span><br>${st.totalRounds}\u00A0manches jouées à\u00A0<span style="white-space:nowrap"><strong>${(st.players || []).length}\u00A0joueurs</strong></span></div>
        `;
        personalCard.classList.remove("hidden");
      } else if (st.myIsCapTen) {
        const validCnt = (st.cards || []).filter((c) => c.revealed && c.revealOrder != null && !c.isError).length;
        const totalCnt = (st.cards || []).length;
        const capGain = validCnt * 2;
        const capGainTxt = st.perfectRound
          ? `+${capGain}\u00A0${capGain <= 1 ? "pt" : "pts"} + 3\u00A0bonus Grand\u00A0Chelem`
          : `+${capGain}\u00A0${capGain <= 1 ? "pt" : "pts"}`;
        personalCard.innerHTML = `
          <div class="dc-res-personal-kicker">TON BILAN CAP'TEN</div>
          <div class="dc-res-personal-body"><strong>${validCnt}\u00A0/\u00A0${totalCnt}</strong> cartes bien classées ce tour (${capGainTxt})<br><span style="white-space:nowrap">Ton total\u00A0: <strong>${me ? me.score : 0}\u00A0${(me?.score || 0) <= 1 ? "pt" : "pts"}</strong></span></div>
          <div class="dc-res-lives-chip">Vies conservées\u00A0: <strong>${st.lives}\u00A0/\u00A0${st.maxLives}</strong></div>
        `;
        personalCard.classList.remove("hidden");
      } else {
        const myCard = (st.cards || []).find((c) => c.playerId === pid);
        const cardLine = myCard
          ? (myCard.isError
            ? `Ta carte <strong>#${myCard.secretNumber}</strong> a coûté une vie (+0\u00A0pt)`
            : (myCard.revealOrder != null
              ? `Ta carte <strong>#${myCard.secretNumber}</strong> validée\u00A0✓ (+3\u00A0pts${st.perfectRound ? " +3\u00A0bonus" : ""})`
              : `Ta carte <strong>#${myCard.secretNumber}</strong> non retournée avant la fin (+0\u00A0pt)`))
          : "Manche terminée";
        personalCard.innerHTML = `
          <div class="dc-res-personal-kicker">TON BILAN INDIVIDUEL</div>
          <div class="dc-res-personal-body">${cardLine}<br><span style="white-space:nowrap">Ton total\u00A0: <strong>${me ? me.score : 0}\u00A0${(me?.score || 0) <= 1 ? "pt" : "pts"}</strong></span></div>
          <div class="dc-res-lives-chip">Vies conservées\u00A0: <strong>${st.lives}\u00A0/\u00A0${st.maxLives}</strong></div>
        `;
        personalCard.classList.remove("hidden");
      }
    }

    const hostBox = document.getElementById("dc-res-host-actions");
    const btnNext = document.getElementById("btn-dc-next-round");
    const btnAgain = document.getElementById("btn-dc-play-again");
    const btnLobby = document.getElementById("btn-dc-go-lobby");
    if (hostBox) hostBox.classList.toggle("hidden", !isHostUser);
    if (btnNext) {
      btnNext.classList.toggle("hidden", isGameOver);
      btnNext.textContent = st.roundNumber >= st.totalRounds ? "VOIR LE CLASSEMENT FINAL →" : "MANCHE SUIVANTE →";
    }
    if (btnAgain) btnAgain.classList.toggle("hidden", !isGameOver);
    if (btnLobby) btnLobby.classList.toggle("hidden", !isGameOver);
  }

  function renderWaitSubview(st, isRevealing) {
    showOnlySubview("dc-view-wait");
    const badge = document.getElementById("dc-wait-badge");
    if (badge) {
      badge.textContent = isRevealing
        ? `RÉVÉLATION • MANCHE ${st.roundNumber} / ${st.totalRounds}`
        : `RÉPONSE ENVOYÉE • MANCHE ${st.roundNumber} / ${st.totalRounds}`;
    }
    const numEl = document.getElementById("dc-wait-num");
    if (numEl) numEl.textContent = String(st.mySecretNumber ?? "?");
    const ansEl = document.getElementById("dc-wait-answer");
    if (ansEl) ansEl.textContent = st.myAnswerText ? `« ${st.myAnswerText} »` : "—";
    const subEl = document.getElementById("dc-wait-sub");
    if (subEl) {
      subEl.textContent = isRevealing
        ? `${st.capTenName} tente de classer les cartes sur la TV...`
        : `En attente des autres joueurs (${st.submittedCount}/${st.expectedCount})...`;
    }
    const wThemeEl = document.getElementById("dc-wait-theme");
    if (wThemeEl) wThemeEl.textContent = `«\u00A0${cleanFr(st.theme)}\u00A0»`;
    const wExtEl = document.getElementById("dc-wait-extremes");
    if (wExtEl) wExtEl.textContent = `1 = ${st.minLabel}  •  10 = ${st.maxLabel}`;
    const rEl = document.getElementById("dc-wait-roster");
    if (rEl) {
      rEl.classList.toggle("hidden", isRevealing);
      if (!isRevealing) {
        rEl.innerHTML = (st.cards || []).map((c) =>
          `<span class="dc-roster-chip ${c.hasSubmitted ? "ready" : ""}">${esc(c.playerName)}${c.hasSubmitted ? "\u00A0✓" : "…"}</span>`
        ).join("");
      }
    }
    const feedBox = document.getElementById("dc-wait-reveal-feed");
    const feedList = document.getElementById("dc-wait-reveal-list");
    const waitGuide = document.getElementById("dc-wait-writing-guide");
    const revealed = (st.cards || []).filter((c) => c.revealed).sort((a, b) => (a.revealOrder || 0) - (b.revealOrder || 0));
    if (waitGuide) {
      waitGuide.classList.toggle("hidden", isRevealing && revealed.length > 0);
    }
    if (feedBox && feedList) {
      feedBox.classList.toggle("hidden", !isRevealing || revealed.length === 0);
      feedList.innerHTML = revealed.map((c) =>
        `<div class="dc-feed-row"><span><strong>${esc(c.playerName)} :</strong> ${esc(c.answerText)}</span><span class="dc-feed-num ${c.isError ? "err" : ""}">${c.secretNumber ?? "?"}</span></div>`
      ).join("");
    }
  }

  function renderCapTenPick(st) {
    const themeEl = document.getElementById("dc-cap-theme-text");
    if (themeEl) themeEl.textContent = `«\u00A0${cleanFr(st.theme)}\u00A0»`;

    const revealed = (st.cards || []).filter((c) => c.revealed).sort((a, b) => (a.revealOrder || 0) - (b.revealOrder || 0));
    const remaining = (st.cards || []).filter((c) => !c.revealed);

    if (!remaining.some((c) => c.playerId === selectedCardPlayerId)) {
      selectedCardPlayerId = st.focusedCardPlayerId && remaining.some((c) => c.playerId === st.focusedCardPlayerId)
        ? st.focusedCardPlayerId
        : (remaining[0]?.playerId || null);
    }

    const histEl = document.getElementById("dc-already-revealed");
    if (histEl) {
      if (revealed.length === 0) {
        histEl.textContent = "Déjà révélé : Aucune carte encore retournée";
      } else {
        const prefix = revealed.length === 1 ? "Déjà révélé : " : "Déjà révélés : ";
        histEl.textContent = prefix + revealed.map((c) => `${c.secretNumber} (${c.answerText})`).join(" → ") + "\u00A0✓";
      }
    }

    const nextPromptEl = document.getElementById("dc-cap-next-prompt");
    if (nextPromptEl) {
      if (st.lastRevealedNumber >= 10) {
        nextPromptEl.innerHTML = "Le <strong>10</strong> (maximum) est déjà révélé&#160;! Choisis la carte la moins haute restante :";
      } else if (st.lastRevealedNumber === 1) {
        nextPromptEl.innerHTML = "Le <strong>1</strong> (minimum) est validé&#160;! Choisis la plus petite carte restante :";
      } else if (st.lastRevealedNumber > 1) {
        nextPromptEl.innerHTML = `Dernier validé : <strong>${st.lastRevealedNumber}</strong> — Choisis une carte &gt; ${st.lastRevealedNumber} (ou la plus proche) :`;
      } else {
        nextPromptEl.innerHTML = "Sélectionne la réponse la plus basse (proche de <strong>1</strong>) :";
      }
    }

    const warnEl = document.getElementById("dc-cap-warn-text");
    if (warnEl) {
      warnEl.textContent = st.lastRevealedNumber >= 10
        ? "Le 10 étant le maximum, limite les dégâts en prenant la carte la plus proche restante\u00A0!"
        : (st.lastRevealedNumber === 1
          ? "Aucune carte ne peut être sous 1 : vise simplement la plus petite réponse restante\u00A0!"
          : (st.lastRevealedNumber > 1
            ? `Si la carte révélée est inférieure à ${st.lastRevealedNumber}, l'équipe perd 1\u00A0vie\u00A0!`
            : "Essaie de démarrer par le plus petit chiffre possible\u00A0!"));
    }

    const listEl = document.getElementById("dc-cap-cards-list");
    if (listEl) {
      listEl.innerHTML = remaining.map((c) => {
        const sel = c.playerId === selectedCardPlayerId;
        const askLabel = st.lastRevealedNumber >= 10
          ? "Comparée au 10"
          : (st.lastRevealedNumber === 1 ? "Est-ce la plus basse restante\u00A0?" : `À comparer au ${st.lastRevealedNumber}`);
        const askChip = (sel && st.lastRevealedNumber > 0)
          ? `<div class="dc-cap-card-ask">${askLabel}</div>`
          : "";
        const selPill = sel
          ? `<span class="dc-cap-card-sel-pill">CHOISIE ✓</span>`
          : `<span class="dc-cap-card-pick-pill">CHOISIR</span>`;
        return `
          <button type="button" class="dc-cap-card-btn ${sel ? "selected" : ""}" data-pid="${esc(c.playerId)}">
            <span class="dc-cap-radio" aria-hidden="true"></span>
            <img class="dc-cap-card-av" src="${avatarSrc(c)}" style="border-color:${esc(c.colorHex || "#facc15")}" alt="" />
            <div class="dc-cap-card-body">
              <div class="dc-cap-card-name" style="color:${esc(c.colorHex || "#facc15")}">${esc(c.playerName.toUpperCase())}</div>
              <div class="dc-cap-card-txt">${esc(c.answerText)}</div>
              ${askChip}
            </div>
            ${selPill}
          </button>
        `;
      }).join("");

      listEl.querySelectorAll(".dc-cap-card-btn").forEach((btn) => {
        btn.onclick = () => {
          const targetId = btn.dataset.pid;
          selectedCardPlayerId = targetId;
          if (typeof vibe === "function") vibe(18);
          send({ type: "dix_cord_action", action: "hover_card", targetId });
          renderCapTenPick(latestDcState);
        };
      });
    }

    const chosen = remaining.find((c) => c.playerId === selectedCardPlayerId);
    const btnReveal = document.getElementById("btn-dc-reveal-card");
    const btnLbl = document.getElementById("btn-dc-reveal-label");
    if (btnReveal && btnLbl) {
      btnReveal.disabled = !chosen;
      btnLbl.textContent = chosen ? `RÉVÉLER : ${chosen.playerName.toUpperCase()}` : "SÉLECTIONNE UNE CARTE";
    }
  }

  window.bindDixCordControls = function () {
    const submitBtn = document.getElementById("btn-dc-submit");
    const ansInput = document.getElementById("dc-answer-input");
    const clearBtn = document.getElementById("btn-dc-clear-input");
    if (clearBtn && !clearBtn.dataset.bound) {
      clearBtn.dataset.bound = "1";
      clearBtn.onclick = () => {
        if (ansInput) {
          ansInput.value = "";
          ansInput.focus();
        }
        clearBtn.classList.add("hidden");
      };
    }
    if (ansInput && !ansInput.dataset.boundClear) {
      ansInput.dataset.boundClear = "1";
      ansInput.addEventListener("input", () => {
        if (clearBtn) clearBtn.classList.toggle("hidden", ansInput.value.length === 0);
      });
    }
    if (submitBtn && !submitBtn.dataset.bound) {
      submitBtn.dataset.bound = "1";
      const doSubmit = () => {
        const val = ansInput ? ansInput.value.trim() : "";
        if (!val) {
          const err = document.getElementById("dc-write-error");
          if (err) {
            err.textContent = "Écris une réponse avant d'envoyer !";
            err.classList.remove("hidden");
          }
          return;
        }
        if (typeof vibe === "function") vibe(35);
        send({ type: "dix_cord_action", action: "submit_answer", text: val });
        if (ansInput) ansInput.value = "";
        if (clearBtn) clearBtn.classList.add("hidden");
      };
      submitBtn.onclick = doSubmit;
      if (ansInput && !ansInput.dataset.boundEnter) {
        ansInput.dataset.boundEnter = "1";
        ansInput.addEventListener("keydown", (e) => {
          if (e.key === "Enter") {
            e.preventDefault();
            doSubmit();
          }
        });
      }
    }

    const revealBtn = document.getElementById("btn-dc-reveal-card");
    if (revealBtn && !revealBtn.dataset.bound) {
      revealBtn.dataset.bound = "1";
      revealBtn.onclick = () => {
        if (!selectedCardPlayerId) return;
        if (typeof vibe === "function") vibe(40);
        send({ type: "dix_cord_action", action: "reveal_card", targetId: selectedCardPlayerId });
      };
    }

    const nextBtn = document.getElementById("btn-dc-next-round");
    if (nextBtn && !nextBtn.dataset.bound) {
      nextBtn.dataset.bound = "1";
      nextBtn.onclick = () => send({ type: "dix_cord_action", action: "next_round" });
    }

    const againBtn = document.getElementById("btn-dc-play-again");
    if (againBtn && !againBtn.dataset.bound) {
      againBtn.dataset.bound = "1";
      againBtn.onclick = () => send({ type: "dix_cord_action", action: "play_again" });
    }

    const lobbyBtn = document.getElementById("btn-dc-go-lobby");
    if (lobbyBtn && !lobbyBtn.dataset.bound) {
      lobbyBtn.dataset.bound = "1";
      lobbyBtn.onclick = () => send({ type: "return_lobby" });
    }

    const salonBtn = document.getElementById("btn-dc-salon");
    if (salonBtn && !salonBtn.dataset.bound) {
      salonBtn.dataset.bound = "1";
      let armed = false;
      salonBtn.onclick = () => {
        if (!armed) {
          armed = true;
          salonBtn.textContent = "Confirmer ?";
          setTimeout(() => { armed = false; salonBtn.textContent = "Salon"; }, 3000);
          return;
        }
        armed = false;
        send({ type: "return_lobby" });
      };
    }
  };

  window.DixCordUI = {
    update(st) {
      window._lastDixCordState = st;
      renderDixCord(st);
    }
  };
})();
