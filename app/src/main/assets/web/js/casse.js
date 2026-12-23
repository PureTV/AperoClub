(function () {
  const COLOR_HEX = {
    RED: "#e53935",
    BLUE: "#1e88e5",
    GREEN: "#43a047",
    YELLOW: "#fdd835",
    PURPLE: "#8e24aa",
    WHITE: "#f5f5f5"
  };

  const GREEN_IMGS = [
    "/tv/tex/casse_card_green_lock.jpg",
    "/tv/tex/casse_card_green_lock_2.jpg",
    "/tv/tex/casse_card_green_lock_3.jpg"
  ];
  const WIRE_IMGS = [
    "/tv/tex/casse_card_false_wire.jpg",
    "/tv/tex/casse_card_false_wire_2.jpg",
    "/tv/tex/casse_card_false_wire_3.jpg",
    "/tv/tex/casse_card_false_wire_4.jpg",
    "/tv/tex/casse_card_false_wire_5.jpg"
  ];

  let casseAssetsPreloaded = false;
  function preloadCasseAssets() {
    if (casseAssetsPreloaded) return;
    casseAssetsPreloaded = true;
    const urls = [
      "/tv/tex/casse_card_back.jpg",
      "/tv/tex/casse_card_red_alarm.jpg",
      "/tv/tex/casse_role_braqueur.jpg",
      "/tv/tex/casse_role_taupe.jpg",
      "/tv/tex/casse_decryptor.png",
      ...GREEN_IMGS,
      ...WIRE_IMGS
    ];
    for (let i = 1; i <= 11; i++) urls.push(`/tv/tex/avatar_${i}.jpg`);
    urls.forEach((u) => {
      try {
        const im = new Image();
        im.decoding = "async";
        im.src = u;
      } catch (_) {}
    });
  }
  preloadCasseAssets();

  let lastPlayersSig = "";
  let lastMyCardsSig = "";
  let lastTargetsSig = "";
  let lastGoRolesSig = "";
  let lobbyConfirmTimer = null;

  function esc(str) {
    return String(str || "")
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;");
  }

  function avatarSrc(p) {
    if (p && p.selfieBase64) return `data:image/jpeg;base64,${p.selfieBase64}`;
    const av = p && p.avatar && p.avatar.startsWith("avatar_") ? p.avatar : "avatar_1";
    return `/tv/tex/${av}.jpg`;
  }

  function artFor(type, variant) {
    const v = Math.abs(variant || 0);
    if (type === "GREEN_LOCK") return GREEN_IMGS[v % GREEN_IMGS.length];
    if (type === "FALSE_WIRE") return WIRE_IMGS[v % WIRE_IMGS.length];
    if (type === "RED_ALARM") return "/tv/tex/casse_card_red_alarm.jpg";
    return "/tv/tex/casse_card_back.jpg";
  }

  function labelFor(type) {
    if (type === "GREEN_LOCK") return "VERROU";
    if (type === "FALSE_WIRE") return "LEURRE";
    if (type === "RED_ALARM") return "ALARME";
    return "CÂBLE";
  }

  window.bindCasseControls = function () {
    const btnRole = document.getElementById("btn-casse-role");
    const roleModal = document.getElementById("casse-role-badge");
    const btnClose = document.getElementById("btn-casse-role-close");
    if (btnRole && roleModal && !btnRole.dataset.bound) {
      btnRole.dataset.bound = "1";
      btnRole.addEventListener("click", () => {
        roleModal.classList.toggle("hidden");
      });
      roleModal.addEventListener("click", (e) => {
        if (e.target === roleModal) roleModal.classList.add("hidden");
      });
      if (btnClose) {
        btnClose.addEventListener("click", () => roleModal.classList.add("hidden"));
      }
    }

    const btnReturnLobby = document.getElementById("btn-casse-return-lobby");
    if (btnReturnLobby && !btnReturnLobby.dataset.bound) {
      btnReturnLobby.dataset.bound = "1";
      btnReturnLobby.onclick = () => {
        if (!btnReturnLobby.dataset.armed) {
          btnReturnLobby.dataset.armed = "1";
          btnReturnLobby.textContent = "Confirmer ?";
          if (lobbyConfirmTimer) clearTimeout(lobbyConfirmTimer);
          lobbyConfirmTimer = setTimeout(() => {
            delete btnReturnLobby.dataset.armed;
            btnReturnLobby.textContent = "Salon";
          }, 2600);
          return;
        }
        delete btnReturnLobby.dataset.armed;
        btnReturnLobby.textContent = "Salon";
        if (lobbyConfirmTimer) clearTimeout(lobbyConfirmTimer);
        send({ type: "return_lobby" });
      };
    }

    const btnGoLobby = document.getElementById("btn-casse-go-lobby");
    if (btnGoLobby && !btnGoLobby.dataset.bound) {
      btnGoLobby.dataset.bound = "1";
      btnGoLobby.onclick = () => send({ type: "return_lobby" });
    }

    const btnReplay = document.getElementById("btn-casse-replay");
    if (btnReplay && !btnReplay.dataset.bound) {
      btnReplay.dataset.bound = "1";
      btnReplay.onclick = () => send({ type: "start_game", gameId: "casse_royal" });
    }

    const btnResume = document.getElementById("btn-casse-force-resume");
    if (btnResume && !btnResume.dataset.bound) {
      btnResume.dataset.bound = "1";
      btnResume.onclick = () => send({ type: "casse_force_resume" });
    }
  };

  function update(st) {
    if (!st) return;
    const isOver = st.phase === "GAME_OVER";
    const isHost = typeof st.myIsHost === "boolean"
      ? st.myIsHost
      : !!(window.lastLobbyState && window.lastLobbyState.players &&
        window.lastLobbyState.players.some((p) => p.id === st.myPlayerId && p.isHost));

    const btnReturnLobby = document.getElementById("btn-casse-return-lobby");
    if (btnReturnLobby) btnReturnLobby.classList.toggle("hidden", !isHost || isOver);

    const roleWrap = document.getElementById("casse-role-wrap");
    if (roleWrap) roleWrap.classList.toggle("hidden", isOver);
    const playersBox = document.getElementById("casse-players-box");
    if (playersBox) playersBox.classList.toggle("hidden", isOver);
    const myCardsBox = document.getElementById("casse-my-cards-box");
    if (myCardsBox) myCardsBox.classList.toggle("hidden", isOver);
    const statusBox = document.getElementById("casse-status-box");
    if (statusBox) statusBox.classList.toggle("hidden", isOver || !!st.isPaused);

    const timerPill = document.getElementById("casse-m-timer-pill");
    if (timerPill) {
      const showTimer = st.phase === "ACTION" && !st.isPaused;
      timerPill.classList.toggle("hidden", !showTimer);
      if (showTimer) {
        const sec = Math.max(0, st.actionRemainingSec ?? 25);
        timerPill.textContent = `${sec}s`;
        timerPill.classList.toggle("urgent", sec <= 6);
      }
    }

    const roundEl = document.getElementById("casse-m-round");
    if (roundEl) {
      roundEl.textContent = `MANCHE ${st.round}/${st.maxRounds} • VERROUS ${st.greenLocksFound}/${st.totalGreenLocks}`;
    }
    const progressFill = document.getElementById("casse-m-progress-fill");
    if (progressFill) {
      const pct = Math.round(((st.greenLocksFound || 0) / Math.max(1, st.totalGreenLocks || 1)) * 100);
      progressFill.style.width = `${Math.max(0, Math.min(100, pct))}%`;
    }

    // Role overlay dialog content
    const roleDialog = document.getElementById("casse-role-dialog");
    const roleArt = document.getElementById("casse-role-art");
    const roleEmblem = document.getElementById("casse-role-emblem");
    const roleTitle = document.getElementById("casse-role-title");
    const roleDesc = document.getElementById("casse-role-desc");
    if (roleDialog && roleTitle && roleDesc) {
      const isTaupe = st.myRole === "TAUPE";
      roleDialog.classList.toggle("taupe", isTaupe);
      if (roleArt) roleArt.src = isTaupe ? "/tv/tex/casse_role_taupe.jpg" : "/tv/tex/casse_role_braqueur.jpg";
      if (roleEmblem) roleEmblem.src = isTaupe ? "/tv/tex/casse_badge_taupes.png" : "/tv/tex/casse_badge_braqueurs.png";
      roleTitle.textContent = isTaupe ? "AGENT INFILTRÉ (TAUPE)" : "MEMBRE DU GANG (BRAQUEUR)";
      roleDesc.textContent = isTaupe
        ? "Sabote le casse ! Attire les piratages sur l'Alarme Rouge ou fais perdre du temps."
        : "Débloque tous les Verrous Verts avant la fin de la 4e\u00A0manche !";
    }

    // Observation timer
    const obsBox = document.getElementById("casse-obs-box");
    const obsSec = document.getElementById("casse-obs-sec");
    const obsBar = document.getElementById("casse-obs-bar");
    if (obsBox && obsSec && obsBar) {
      const isObs = st.phase === "OBSERVATION";
      obsBox.classList.toggle("hidden", !isObs);
      if (isObs) {
        const obsMax = Math.max(1, st.observationMaxSec || 15);
        obsSec.textContent = `${st.observationRemainingSec}s`;
        obsBar.style.width = `${Math.max(0, Math.min(100, (st.observationRemainingSec / obsMax) * 100))}%`;
      }
    }

    // Disconnect pause
    const pauseBox = document.getElementById("casse-pause-box");
    if (pauseBox) {
      pauseBox.classList.toggle("hidden", !st.isPaused || isOver);
      if (st.isPaused && !isOver) {
        const pm = document.getElementById("casse-pause-msg");
        const dc = st.disconnectedPlayers || [];
        const offTxt = dc.length > 1 ? "sont hors ligne" : "est hors ligne";
        if (pm) pm.textContent = `${dc.join(", ")} ${offTxt}`;
        document.getElementById("btn-casse-force-resume")?.classList.toggle("hidden", !isHost);
      }
    }

    // Status
    const statusEl = document.getElementById("casse-m-status");
    const decImg = document.getElementById("casse-status-decryptor");
    if (statusEl) {
      const holder = (st.players || []).find((p) => p.id === st.decryptorPlayerId);
      const holderName = holder ? holder.name : "un joueur";
      const myTurn = !st.isPaused && st.phase === "ACTION" && st.myPlayerId === st.decryptorPlayerId;
      if (decImg) decImg.classList.toggle("hidden", !myTurn);
      if (st.isPaused) {
        statusEl.textContent = "Braquage en pause...";
      } else if (st.phase === "OBSERVATION") {
        statusEl.textContent = "Mémorise tes câbles avant le brouillage !";
      } else if (st.phase === "ACTION") {
        statusEl.textContent = myTurn
          ? "Tu tiens le Décrypteur ! Choisis un câble."
          : `Discussion — ${holderName} tient le Décrypteur.`;
      } else if (st.phase === "HACK_SUSPENSE") {
        statusEl.textContent = "Piratage du terminal en cours...";
      } else if (st.phase === "ROUND_END") {
        statusEl.textContent = "Fin de manche ! Remélange des cartes...";
      } else {
        statusEl.textContent = st.winnerTitle || "Partie terminée";
      }
    }

    // Players strip (DOM-diffed)
    const turnsHint = document.getElementById("casse-m-turns-hint");
    if (turnsHint) {
      turnsHint.textContent = `${st.turnsRemainingInRound || 0}/${st.totalTurnsInRound || 0} tours`;
    }
    const playersStrip = document.getElementById("casse-players-strip");
    if (playersStrip) {
      const pSig = (st.players || [])
        .map((p) => `${p.id}:${p.connected ? 1 : 0}:${p.hasDecryptor ? 1 : 0}:${p.unrevealedCount}:${(p.revealedCards || []).join(",")}`)
        .join("|");
      if (pSig !== lastPlayersSig) {
        lastPlayersSig = pSig;
        playersStrip.innerHTML = (st.players || []).map((p) => {
          const pCol = COLOR_HEX[p.color] || "#d4af37";
          const revPills = (() => {
            const gCnt = (p.revealedCards || []).filter((c) => c === "GREEN_LOCK").length;
            const wCnt = (p.revealedCards || []).filter((c) => c === "FALSE_WIRE").length;
            const rCnt = (p.revealedCards || []).filter((c) => c === "RED_ALARM").length;
            let out = "";
            if (gCnt > 0) out += `<span class="casse-rev-badge green">${gCnt} Verrou</span>`;
            if (wCnt > 0) out += `<span class="casse-rev-badge wire">${wCnt} Leurre</span>`;
            if (rCnt > 0) out += `<span class="casse-rev-badge red">${rCnt} Alarme</span>`;
            return out;
          })();
          const offPill = !p.connected ? `<span class="casse-offline-tag">HORS LIGNE</span>` : "";
          const decBadge = p.hasDecryptor
            ? `<img src="/tv/tex/casse_decryptor.png" class="casse-pill-dec" alt="Décrypteur" />`
            : "";
          return `<div class="casse-player-pill ${p.hasDecryptor ? "has-dec" : ""} ${!p.connected ? "offline" : ""}">
            <div class="casse-player-top">
              <img src="${avatarSrc(p)}" class="casse-player-av" style="border-color:${pCol}" alt="" />
              <div class="casse-player-name">${esc(p.id === st.myPlayerId ? `${p.name} (Toi)` : p.name)}</div>
              ${decBadge}
            </div>
            <div class="casse-player-stats">${offPill || `<span>${p.unrevealedCount} cachés</span>${revPills}`}</div>
          </div>`;
        }).join("");
      }
    }

    // My cards / terminals (no misleading #1..#5 post-shuffle numbers)
    const myCardsEl = document.getElementById("casse-my-cards");
    const myHintEl = document.getElementById("casse-my-cards-hint");
    const mySumEl = document.getElementById("casse-my-cards-summary");
    if (myHintEl) {
      myHintEl.textContent = st.phase === "OBSERVATION"
        ? "Mémorise tes câbles"
        : "Câbles mélangés après observation";
    }
    if (myCardsEl) {
      const mSig = `${st.phase}|` + (st.myCards || []).map((c) => `${c.index}:${c.revealed ? 1 : 0}:${c.type || "N"}:${c.variant || 0}`).join(",");
      if (mSig !== lastMyCardsSig) {
        lastMyCardsSig = mSig;
        const myCards = st.myCards || [];
        if (mySumEl) {
          if (st.phase !== "OBSERVATION") {
            const gCnt = myCards.filter((c) => c.type === "GREEN_LOCK" && !c.revealed).length;
            const rCnt = myCards.filter((c) => c.type === "RED_ALARM" && !c.revealed).length;
            const revCnt = myCards.filter((c) => c.revealed).length;
            const unrevCnt = myCards.length - revCnt;
            mySumEl.classList.remove("hidden");
            mySumEl.innerHTML = `<span class="casse-sum-pill green">${unrevCnt} ${unrevCnt > 1 ? "câbles actifs" : "câble actif"}</span>` +
              (revCnt > 0 ? `<span class="casse-sum-pill">${revCnt} déjà ${revCnt > 1 ? "piratés" : "piraté"}</span>` : "") +
              (gCnt + rCnt > 0 && st.phase === "GAME_OVER" ? `<span class="casse-sum-pill red">${rCnt} alarme</span>` : "");
          } else {
            const gCnt = myCards.filter((c) => c.type === "GREEN_LOCK").length;
            const rCnt = myCards.filter((c) => c.type === "RED_ALARM").length;
            const wCnt = myCards.filter((c) => c.type === "FALSE_WIRE").length;
            mySumEl.classList.remove("hidden");
            mySumEl.innerHTML = `<span class="casse-sum-pill green">${gCnt} Verrou${gCnt > 1 ? "s" : ""}</span>` +
              `<span class="casse-sum-pill">${wCnt} Leurre${wCnt > 1 ? "s" : ""}</span>` +
              (rCnt > 0 ? `<span class="casse-sum-pill red">1 Alarme</span>` : "");
          }
        }
        myCardsEl.innerHTML = myCards.map((c) => {
          const typeCls = c.type === "GREEN_LOCK" ? "green" : (c.type === "RED_ALARM" ? "red" : (c.type === "FALSE_WIRE" ? "wire" : ""));
          const lbl = c.type ? labelFor(c.type) : "Brouillé";
          return `<div class="casse-card-chip ${typeCls} ${c.revealed ? "revealed" : ""}">
            <img src="${artFor(c.type, c.variant)}" class="casse-card-art" alt="${esc(lbl)}" />
            <span class="casse-card-lbl">${esc(lbl)}</span>
            ${c.revealed ? '<span class="casse-card-stamp">PIRATÉ</span>' : ""}
          </div>`;
        }).join("");
      }
    }

    // Action targets when holding Decryptor (DOM-diffed so 1Hz timers don't eat taps!)
    const actionBox = document.getElementById("casse-action-box");
    const targetsList = document.getElementById("casse-targets-list");
    if (actionBox && targetsList) {
      const canAct = !st.isPaused && st.phase === "ACTION" && st.myPlayerId === st.decryptorPlayerId;
      actionBox.classList.toggle("hidden", !canAct);
      if (canAct) {
        const tSig = `${st.decryptorPlayerId}:${st.round}|` + (st.players || [])
          .filter((p) => p.id !== st.myPlayerId && p.unrevealedCount > 0)
          .map((p) => `${p.id}:${(p.terminals || []).map((t) => (t.revealed ? "R" : "H")).join("")}`)
          .join("|");
        if (tSig !== lastTargetsSig) {
          lastTargetsSig = tSig;
          targetsList.innerHTML = "";
          const LETTERS = ["A", "B", "C", "D", "E"];
          (st.players || []).forEach((p) => {
            if (p.id === st.myPlayerId || p.unrevealedCount <= 0) return;
            const pCol = COLOR_HEX[p.color] || "#d4af37";
            const row = document.createElement("div");
            row.className = "casse-target-row";

            const head = document.createElement("div");
            head.className = "casse-target-head";
            head.innerHTML = `<img src="${avatarSrc(p)}" class="casse-player-av" style="border-color:${pCol}" alt="" />` +
              `<span class="casse-target-name">${esc(p.name)}</span>` +
              `<span class="casse-m-section-hint" style="margin-left:auto">${p.unrevealedCount} ${p.unrevealedCount > 1 ? "terminaux" : "terminal"}</span>`;
            row.appendChild(head);

            const termsDiv = document.createElement("div");
            termsDiv.className = "casse-target-terms";
            let hiddenNum = 0;
            (p.terminals || []).forEach((t, tIdx) => {
              if (t.revealed) return;
              const letter = LETTERS[hiddenNum] || String(hiddenNum + 1);
              hiddenNum++;
              const btn = document.createElement("button");
              btn.type = "button";
              btn.className = "casse-term-btn";
              btn.innerHTML = `<img src="/tv/tex/casse_card_back.jpg" class="casse-term-back" alt="" /><span>Câble ${letter}</span>`;
              btn.onclick = () => send({ type: "casse_hack", targetId: p.id, terminalIndex: tIdx });
              termsDiv.appendChild(btn);
            });
            row.appendChild(termsDiv);
            targetsList.appendChild(row);
          });
        }
      } else {
        lastTargetsSig = "";
      }
    }

    // Game Over
    const goBox = document.getElementById("casse-gameover-box");
    if (goBox) {
      goBox.classList.toggle("hidden", !isOver);
      if (isOver) {
        const goBadge = document.getElementById("casse-go-badge");
        const goCamp = document.getElementById("casse-go-camp");
        const goTitle = document.getElementById("casse-go-title");
        const goReason = document.getElementById("casse-go-reason");
        const goGage = document.getElementById("casse-go-gage");
        const goRoles = document.getElementById("casse-go-roles");
        const isBraq = st.winnerCamp === "BRAQUEURS";
        goBox.classList.toggle("taupe", !isBraq);
        goBox.classList.toggle("braq", isBraq);
        if (goBadge) goBadge.src = isBraq ? "/tv/tex/casse_badge_braqueurs.png" : "/tv/tex/casse_badge_taupes.png";
        if (goCamp) {
          goCamp.textContent = isBraq ? "VICTOIRE DES BRAQUEURS" : "VICTOIRE DES TAUPES";
          goCamp.classList.toggle("taupe", !isBraq);
        }
        if (goTitle) {
          goTitle.textContent = st.winnerTitle || "FIN DU BRAQUAGE";
          goTitle.style.color = isBraq ? "#00e676" : "#ff5252";
        }
        if (goReason) goReason.textContent = st.winnerReason || "";
        if (goGage) {
          goGage.classList.toggle("hidden", !st.aperoGage);
          goGage.textContent = st.aperoGage ? `MODE APÉRO : ${st.aperoGage}` : "";
        }
        if (goRoles) {
          const rSig = (st.players || []).map((p) => `${p.id}:${p.role}`).join("|");
          if (rSig !== lastGoRolesSig) {
            lastGoRolesSig = rSig;
            goRoles.innerHTML = (st.players || []).map((p) => {
              const pCol = COLOR_HEX[p.color] || "#d4af37";
              const isT = p.role === "TAUPE";
              return `<div class="casse-go-role-item ${isT ? "taupe" : ""}">
                <img src="${avatarSrc(p)}" class="casse-player-av" style="border-color:${pCol}" alt="" />
                <div class="casse-go-role-info">
                  <div class="casse-go-role-name">${esc(p.name)}</div>
                  <div class="casse-go-role-tag">${isT ? "TAUPE" : "BRAQUEUR"}</div>
                </div>
              </div>`;
            }).join("");
          }
        }
        document.getElementById("casse-go-host")?.classList.toggle("hidden", !isHost);
        document.getElementById("casse-go-wait")?.classList.toggle("hidden", isHost);
      } else {
        lastGoRolesSig = "";
      }
    }
  }

  window.CasseUI = { update };
})();
