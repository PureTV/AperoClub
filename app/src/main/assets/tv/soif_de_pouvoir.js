(() => {
  let boardTiles = [];
  const feedHistory = [
    "Départ : 1 500 € par joueur",
    "En attente du premier lancer"
  ];
  let lastEventKey = "";
  let prevDiceKey = "";
  let prevRollSeq = null;
  let diceAnimTimer = null;
  const pawnEls = {};
  const prevPositions = {};
  const prevCash = {};
  const prevProps = {};
  const cashDeltasToSpawn = {};

  let currentAngleIdx = 0;
  let orbitTimer = null;
  let zoomDelayTimer = null;
  let lastStateSnapshot = null;

  const ANGLES = [
    { src: "soif_de_pouvoir/board_000_bas.webp", deg: 0, card: true },
    { src: "soif_de_pouvoir/board_315_bas_gauche.webp", deg: -45, card: false },
    { src: "soif_de_pouvoir/board_270_gauche.webp", deg: -90, card: true },
    { src: "soif_de_pouvoir/board_225_haut_gauche.webp", deg: -135, card: false },
    { src: "soif_de_pouvoir/board_180_haut.webp", deg: 180, card: true },
    { src: "soif_de_pouvoir/board_135_haut_droite.webp", deg: 135, card: false },
    { src: "soif_de_pouvoir/board_090_droite.webp", deg: 90, card: true },
    { src: "soif_de_pouvoir/board_045_bas_droite.webp", deg: 45, card: false }
  ];

  ANGLES.forEach(a => { const im = new Image(); im.src = a.src; });

  function getAngleIdxForPos(pos) {
    const p = ((pos % 40) + 40) % 40;
    if (p <= 7) return 0;
    if (p <= 12) return 1;
    if (p <= 17) return 2;
    if (p <= 22) return 3;
    if (p <= 27) return 4;
    if (p <= 32) return 5;
    if (p <= 37) return 6;
    return 7;
  }

  const GROUP_COLORS = {
    BROWN: "#8D5524",
    LIGHT_BLUE: "#38BDF8",
    PINK: "#F472B6",
    ORANGE: "#FB923C",
    RED: "#EF4444",
    YELLOW: "#FACC15",
    GREEN: "#22C55E",
    DARK_BLUE: "#3B82F6"
  };

  // Ordered purchasable tile indices for the 22-cell Mini Empire Grid (2 rows x 11 cols)
  const EMPIRE_ORDER = [
    1, 3, 6, 8, 9, 11, 13, 14, 16, 18, 19,
    21, 23, 24, 26, 27, 29, 31, 32, 34, 37, 39
  ];

  // Logical (u, v) at true [0, 1]^2 tile centers (13:8 Monopoly ratio)
  function getLogicalTileUV(pos) {
    const idx = ((pos % 40) + 40) % 40;
    const C = 13 / 98;
    const S = 8 / 98;
    const M = C * 0.5;
    if (idx === 0)  return { u: 1 - M, v: 1 - M };
    if (idx < 10)   return { u: 1 - C - (idx - 0.5) * S, v: 1 - M };
    if (idx === 10) return { u: M, v: 1 - M };
    if (idx < 20)   return { u: M, v: 1 - C - (idx - 10 - 0.5) * S };
    if (idx === 20) return { u: M, v: M };
    if (idx < 30)   return { u: C + (idx - 20 - 0.5) * S, v: M };
    if (idx === 30) return { u: 1 - M, v: M };
    return { u: 1 - M, v: C + (idx - 30 - 0.5) * S };
  }

  // Exact normalized selfie cutout coordinates from assets/pawns/pawn_layout.json (512x640 sprite)
  const PAWN_CAM_SELFIE = {
    0: { x: 50.0, y: 43.44, w: 48.32, h: 38.66 },
    1: { x: 50.0, y: 43.43, w: 41.69, h: 33.35 },
    2: { x: 50.0, y: 43.44, w: 48.32, h: 38.66 },
    3: { x: 50.0, y: 43.43, w: 46.74, h: 37.39 }
  };

  // Solve 2D projective homography mapping unit square [0,1]^2 -> quad [p00, p10, p11, p01]
  function solveUnitSquareHomography(p00, p10, p11, p01) {
    const dx1 = p10.x - p11.x, dx2 = p01.x - p11.x;
    const dy1 = p10.y - p11.y, dy2 = p01.y - p11.y;
    const sx = p00.x - p10.x + p11.x - p01.x;
    const sy = p00.y - p10.y + p11.y - p01.y;
    const det = dx1 * dy2 - dx2 * dy1;
    const g = (sx * dy2 - dx2 * sy) / det;
    const h = (dx1 * sy - sx * dy1) / det;
    const a = p10.x - p00.x + g * p10.x;
    const b = p01.x - p00.x + h * p01.x;
    const c = p00.x;
    const d = p10.y - p00.y + g * p10.y;
    const e = p01.y - p00.y + h * p01.y;
    const f = p00.y;
    return (u, v) => {
      const w = g * u + h * v + 1;
      return { x: (a * u + b * v + c) / w, y: (d * u + e * v + f) / w };
    };
  }

  const CARDINAL_PROJECT = solveUnitSquareHomography(
    { x: 29.25, y: 20.15 },
    { x: 70.75, y: 20.15 },
    { x: 81.41, y: 75.56 },
    { x: 18.54, y: 75.56 }
  );
  // Diagonal diamond outer gold corners after scale(1.13) translateY(-7.2%)
  const DIAG_PROJECT = solveUnitSquareHomography(
    { x: 14.35, y: 42.75 },
    { x: 50.00, y: 13.80 },
    { x: 85.20, y: 42.75 },
    { x: 50.00, y: 94.95 }
  );

  // Rotate (u, v) around (0.5, 0.5) by angleDeg, apply camera-space edge inset so pawns stay strictly inside board edges, and project via 2D homography
  function projectUV(u, v, angleDeg) {
    const isCard = (Math.abs(angleDeg) % 90) === 0;
    const snapDeg = isCard ? angleDeg : angleDeg + 45;
    const rad = (snapDeg * Math.PI) / 180;
    const dx = u - 0.5;
    const dy = v - 0.5;
    let ru = 0.5 + dx * Math.cos(rad) - dy * Math.sin(rad);
    let rv = 0.5 + dx * Math.sin(rad) + dy * Math.cos(rad);
    if (isCard) {
      const inMidU = ru >= 0.15 && ru <= 0.85;
      const inMidV = rv >= 0.15 && rv <= 0.85;
      if (ru < 0.15) ru = inMidV ? 0.110 : ((rv > 0.85) ? 0.080 : 0.095);
      else if (ru > 0.85) ru = inMidV ? 0.890 : ((rv > 0.85) ? 0.920 : 0.905);
      if (rv > 0.85) rv = inMidU ? 0.888 : 0.945;
      else if (rv < 0.15) rv = 0.114;
    } else {
      const inMidU = ru >= 0.15 && ru <= 0.85;
      const inMidV = rv >= 0.15 && rv <= 0.85;
      if (ru < 0.15) ru = inMidV ? 0.106 : 0.088;
      else if (ru > 0.85) ru = inMidV ? 0.894 : 0.912;
      if (rv < 0.15) rv = 0.106;
      else if (rv > 0.85) rv = inMidU ? 0.888 : 0.945;
    }
    return isCard ? CARDINAL_PROJECT(ru, rv) : DIAG_PROJECT(ru, rv);
  }

  function getScreenPosForTile(pos, angleDeg) {
    const { u, v } = getLogicalTileUV(pos);
    return projectUV(u, v, angleDeg);
  }

  function getTargetRingPosForTile(pos, angleDeg) {
    const idx = ((pos % 40) + 40) % 40;
    const CV = 0.138;
    const SV = (1 - 2 * CV) / 9;
    let u = 0.5, v = 0.5;
    if (idx === 0)       { u = 1 - CV * 0.5; v = 1 - CV * 0.5; }
    else if (idx < 10)   { u = 1 - CV - (idx - 0.5) * SV; v = 0.916; }
    else if (idx === 10) { u = CV * 0.5; v = 1 - CV * 0.5; }
    else if (idx < 20)   { u = 0.088; v = 1 - CV - (idx - 10 - 0.5) * SV; }
    else if (idx === 20) { u = CV * 0.5; v = CV * 0.5; }
    else if (idx < 30)   { u = CV + (idx - 20 - 0.5) * SV; v = 0.095; }
    else if (idx === 30) { u = 1 - CV * 0.5; v = CV * 0.5; }
    else                 { u = 0.914; v = CV + (idx - 30 - 0.5) * SV; }
    const isCard = (Math.abs(angleDeg) % 90) === 0;
    const snapDeg = isCard ? angleDeg : angleDeg + 45;
    const rad = (snapDeg * Math.PI) / 180;
    const ru = 0.5 + (u - 0.5) * Math.cos(rad) - (v - 0.5) * Math.sin(rad);
    const rv = 0.5 + (u - 0.5) * Math.sin(rad) + (v - 0.5) * Math.cos(rad);
    return isCard ? CARDINAL_PROJECT(ru, rv) : DIAG_PROJECT(ru, rv);
  }

  window.initSoifBoard = function (tiles) {
    boardTiles = tiles || [];
  };

  window.updateSoifState = function (state) {
    if (!state) return;

    const modeMap = { turbo: "MODE TURBO", vip_rush: "RUÉE VIP", classic: "SOIRÉE CLASSIQUE" };
    document.getElementById("mode-badge").innerHTML =
      `<svg width="10" height="10" viewBox="0 0 24 24" fill="#fde68a"><path d="M13 2L3 14h9l-1 8 10-12h-9l1-8z"/></svg> ` +
      (modeMap[state.mode] || "SOIF DE POUVOIR");
    const mLabel = document.getElementById("manche-label");
    if (mLabel) mLabel.textContent = `• MANCHE ${state.turnNumber || 1}`;
    const bStars = document.getElementById("bank-stars");
    if (bStars && state.bankStars != null) bStars.textContent = String(state.bankStars);
    const bCrowns = document.getElementById("bank-crowns");
    if (bCrowns && state.bankCrowns != null) bCrowns.textContent = String(state.bankCrowns);

    lastStateSnapshot = state;
    const activePlayer = (state.players || []).find(p => p.id === state.currentPlayerId);

    const fmtEur = (n) => String(Math.round(n || 0)).replace(/\B(?=(\d{3})+(?!\d))/g, " ") + " €";

    // Event card + FIL D'ACTU (display previous turns in feed without repeating current top event)
    if (state.lastEventTitle) {
      document.getElementById("event-title").textContent = state.lastEventTitle;
      document.getElementById("event-desc").textContent = (state.lastEventDesc || "").replace(/ (à|de|du|des) /gi, " $1\u00A0");
      const key = state.lastEventTitle + "|" + state.lastEventDesc;
      const ownedPropsCount = (state.properties || []).filter(pr => pr.ownerId).length;
      const hasMidgameActivity = !!state.lastDice || ownedPropsCount > 0 || (state.turnNumber || 1) > 1;
      if ((state.turnNumber || 1) <= 1 && state.lastEventTitle === "DÉBUT DE PARTIE") {
        feedHistory.length = 0;
        feedHistory.push("Départ : 1 500 € par joueur", "En attente du premier lancer");
      } else {
        if (hasMidgameActivity && feedHistory.includes("En attente du premier lancer")) {
          feedHistory.length = 0;
          feedHistory.push(
            `${ownedPropsCount} lieu${ownedPropsCount > 1 ? "x" : ""} acquis sur le plateau`,
            `Banque : ${state.bankStars ?? 32} ★ • ${state.bankCrowns ?? 12} VIP`
          );
        }
        if (lastEventKey && key !== lastEventKey) {
          const [prevT, prevD] = lastEventKey.split("|");
          if (prevT !== "SOIF DE POUVOIR" && prevT !== "DÉBUT DE PARTIE" && prevT !== "TERRAIN LIBRE" && prevT !== "COUP D'ÉCLAIR") {
            feedHistory.unshift(`${prevT} — ${prevD}`);
            if (feedHistory.length > 2) feedHistory.pop();
          }
        }
      }
      lastEventKey = key;
      document.getElementById("feed-list").innerHTML = feedHistory.map(item => `<li>• ${item}</li>`).join("");
    }

    // Uniform White 3D Dice + Red Speed Die with 3D Tumble-Bounce roll animation
    const trayEl = document.getElementById("dice-tray");
    if (trayEl) trayEl.classList.toggle("hidden", !state.lastDice);
    if (state.lastDice) {
      const d1 = state.lastDice.die1 || 6;
      const d2 = state.lastDice.die2 || 4;
      const sd = state.lastDice.speedDie;
      const hasSpeedDie = state.mode === "turbo" && !!sd;
      const sMap = { "1": "1", "2": "2", "3": "3", "ECLAIR": "eclair", "BUS": "bus" };
      const d1El = document.getElementById("die-1-img");
      const d2El = document.getElementById("die-2-img");
      const dsEl = document.getElementById("die-speed-img");
      const dsSlotEl = document.getElementById("die-speed-slot");
      const resBadgeEl = document.getElementById("dice-result-badge");
      if (dsEl) dsEl.classList.toggle("hidden", !hasSpeedDie);
      if (dsSlotEl) dsSlotEl.classList.toggle("hidden", !hasSpeedDie);
      if (resBadgeEl) {
        const isTripleRoll = hasSpeedDie && d1 === d2 && sd === String(d1);
        let badgeTxt = String(state.lastDice.totalMove || (d1 + d2));
        if (isTripleRoll) badgeTxt = `TRIPLE ${d1} !`;
        else if (hasSpeedDie && sd === "BUS") badgeTxt = `${d1 + d2} + BUS`;
        else if (hasSpeedDie && sd === "ECLAIR") badgeTxt = `${d1 + d2} + ÉCLAIR`;
        else if (state.lastDice.isDouble) badgeTxt = `${badgeTxt} • DOUBLE !`;
        resBadgeEl.textContent = badgeTxt;
      }

      const rollSeq = typeof state.rollSeq === "number" ? state.rollSeq : null;
      const diceKey = `${d1}|${d2}|${sd || "none"}`;
      const isNewRoll = rollSeq != null
        ? ((prevRollSeq !== null && rollSeq !== prevRollSeq) || (prevRollSeq === null && rollSeq > 0 && state.lastSfx === "soif_dice_roll"))
        : (diceKey !== prevDiceKey && (prevDiceKey !== "" || state.lastSfx === "soif_dice_roll"));
      if (rollSeq != null) prevRollSeq = rollSeq;
      prevDiceKey = diceKey;
      window._soifLastDiceRollTs = isNewRoll ? Date.now() : (window._soifLastDiceRollTs || 0);
      if (isNewRoll && trayEl) {
        if (diceAnimTimer) clearInterval(diceAnimTimer);
        trayEl.classList.remove("rolling");
        void trayEl.offsetWidth;
        trayEl.classList.add("rolling");
        let ticks = 0;
        const speedPool = ["1", "2", "3", "eclair", "bus"];
        diceAnimTimer = setInterval(() => {
          ticks++;
          if (ticks >= 7) {
            clearInterval(diceAnimTimer);
            diceAnimTimer = null;
            d1El.src = `soif_de_pouvoir/dice/white_${d1}.webp`;
            d2El.src = `soif_de_pouvoir/dice/white_${d2}.webp`;
            if (dsEl && hasSpeedDie) dsEl.src = `soif_de_pouvoir/dice/speed_${sMap[sd] || "eclair"}.webp`;
            setTimeout(() => trayEl.classList.remove("rolling"), 120);
          } else {
            d1El.src = `soif_de_pouvoir/dice/white_${(ticks % 6) + 1}.webp`;
            d2El.src = `soif_de_pouvoir/dice/white_${((ticks + 2) % 6) + 1}.webp`;
            if (dsEl && hasSpeedDie) dsEl.src = `soif_de_pouvoir/dice/speed_${speedPool[ticks % 5]}.webp`;
          }
        }, 85);
      } else {
        d1El.src = `soif_de_pouvoir/dice/white_${d1}.webp`;
        d2El.src = `soif_de_pouvoir/dice/white_${d2}.webp`;
        if (dsEl && hasSpeedDie) dsEl.src = `soif_de_pouvoir/dice/speed_${sMap[sd] || "eclair"}.webp`;
      }
    }

    // 8-Angle Board Camera with Smooth Step-by-Step Orbit
    let angleObj = ANGLES[currentAngleIdx] || ANGLES[0];
    if (activePlayer) {
      const targetIdx = getAngleIdxForPos(activePlayer.position);
      if (targetIdx !== currentAngleIdx) {
        orbitToAngle(targetIdx);
      }
      angleObj = ANGLES[currentAngleIdx] || ANGLES[0];
      updateDeedCard(activePlayer.position, state);
    }

    // Trigger purchase/upgrade celebration effects cleanly (board remains uncluttered without owner badges)
    const propsLayer = document.getElementById("props-layer");
    if (propsLayer) {
      propsLayer.innerHTML = "";
      (state.properties || []).forEach(pr => {
        if (!pr.ownerId) return;
        const idx = pr.tileIndex;
        const prevPr = prevProps[idx];
        if (prevPr && (prevPr.ownerId !== pr.ownerId || prevPr.level < pr.level)) {
          spawnTileCelebration(idx, angleObj.deg);
        }
        prevProps[idx] = { ownerId: pr.ownerId, level: pr.level };
      });
    }

    // Persistent 3D Pedestal Pawns with compact contact shadow, step-by-step hop animation, Zap burst & Jail bars
    const pawnsLayer = document.getElementById("pawns-layer");
    const activeIds = new Set();

    const posCounts = {};
    (state.players || []).forEach(p => { if (!p.bankrupt) posCounts[p.position] = (posCounts[p.position] || 0) + 1; });
    const seenAtPos = {};

    (state.players || []).forEach((p, idx) => {
      if (prevCash[p.id] != null && prevCash[p.id] !== p.cash) {
        cashDeltasToSpawn[p.id] = p.cash - prevCash[p.id];
      }
      prevCash[p.id] = p.cash;

      if (p.bankrupt) {
        if (pawnEls[p.id]) { pawnEls[p.id].remove(); delete pawnEls[p.id]; }
        return;
      }
      activeIds.add(p.id);
      const count = posCounts[p.position] || 1;
      const slot = seenAtPos[p.position] || 0;
      seenAtPos[p.position] = slot + 1;
      const offsetX = count === 1 ? 0 : ((slot % 2) === 0 ? -1 : 1) * 1.15;
      const offsetY = count <= 2 ? 0 : (Math.floor(slot / 2) === 0 ? -1 : 1) * 0.85;
      const isAct = p.id === state.currentPlayerId;

      const camIdx = ((Math.floor(angleObj.deg / 90) % 4) + 4) % 4;
      const camGeo = PAWN_CAM_SELFIE[camIdx] || PAWN_CAM_SELFIE[0];
      const pawnColor = p.colorKey || ["red", "blue", "green", "yellow", "purple", "white"][idx % 6];
      let pawn = pawnEls[p.id];
      if (!pawn) {
        pawn = document.createElement("div");
        pawn.innerHTML = `
          <div class="pawn-ground-shadow"></div>
          <img class="pawn-selfie" src="${p.avatarUrl || `tex/avatar_${(idx % 6) + 1}.jpg`}" alt="${p.name}" />
          <img class="pawn-frame" src="../pawns/pawn_${pawnColor}_cam_${camIdx}.webp" alt="" />
          <div class="jail-bars-overlay hidden"></div>
        `;
        pawnsLayer.appendChild(pawn);
        pawnEls[p.id] = pawn;
      } else {
        const frameImg = pawn.querySelector(".pawn-frame");
        const targetFrame = `../pawns/pawn_${pawnColor}_cam_${camIdx}.webp`;
        if (frameImg && !frameImg.src.endsWith(targetFrame.replace("..", ""))) frameImg.src = targetFrame;
      }
      const selfieEl = pawn.querySelector(".pawn-selfie");
      if (selfieEl) {
        selfieEl.style.left = `${camGeo.x}%`;
        selfieEl.style.top = `${camGeo.y}%`;
        selfieEl.style.width = `${camGeo.w}%`;
        selfieEl.style.height = `${camGeo.h}%`;
      }
      pawn.className = "board-pawn" + (isAct ? " active" : "") + (p.inJail ? " in-jail" : "");
      const bars = pawn.querySelector(".jail-bars-overlay");
      if (bars) bars.classList.toggle("hidden", !p.inJail);

      const oldPos = prevPositions[p.id];
      prevPositions[p.id] = p.position;
      const finalPt = getScreenPosForTile(p.position, angleObj.deg);
      const fx = finalPt.x + offsetX;
      const fy = finalPt.y + offsetY;

      if (oldPos != null && oldPos !== p.position) {
        const diff = (p.position - oldPos + 40) % 40;
        if (state.lastSfx === "soif_zap" || p.inJail || diff > 15) {
          spawnZapBurst(oldPos, angleObj.deg);
          spawnZapBurst(p.position, angleObj.deg);
          pawn.style.left = `${fx}%`;
          pawn.style.top = `${fy}%`;
          pawn.style.zIndex = String(Math.round(fy * 10));
        } else {
          stepAnimatePawn(pawn, oldPos, diff, offsetX, offsetY, angleObj.deg);
        }
      } else {
        pawn.style.left = `${fx}%`;
        pawn.style.top = `${fy}%`;
        pawn.style.zIndex = String(Math.round(fy * 10));
      }
    });
    Object.keys(pawnEls).forEach(id => {
      if (!activeIds.has(id)) { pawnEls[id].remove(); delete pawnEls[id]; }
    });

    // Dynamic GPU Camera Zoom onto the active landed tile (waits briefly if pawn is hopping)
    const tvRoot = document.getElementById("tv-root");
    const rig = document.getElementById("camera-rig");
    const zoomTray = document.getElementById("dice-tray");
    if (rig && activePlayer) {
      const shouldZoom = state.phase === "ACTION" || state.phase === "AUCTION" || state.phase === "CHOOSE_BUS";
      if (zoomDelayTimer) { clearTimeout(zoomDelayTimer); zoomDelayTimer = null; }
      const applyZoom = () => {
        const curAngle = ANGLES[currentAngleIdx] || ANGLES[0];
        if (tvRoot) tvRoot.classList.toggle("is-zooming", shouldZoom);
        if (shouldZoom) {
          const focusIdx = (state.phase === "AUCTION" && state.activeAuction) ? state.activeAuction.tileIndex : activePlayer.position;
          const fpt = getScreenPosForTile(focusIdx, curAngle.deg);
          const z = 1.40;
          const tx = Math.max(-19, Math.min(12, 46 - fpt.x));
          const ty = Math.max(-14, Math.min(14, 45 - fpt.y - 6 / z));
          rig.style.transform = `scale(${z}) translate(${tx.toFixed(2)}%, ${ty.toFixed(2)}%)`;
        } else {
          rig.style.transform = "scale(1) translate(0%, 0%)";
        }
        if (zoomTray) zoomTray.style.opacity = "1";
      };
      const sinceRoll = Date.now() - (window._soifLastDiceRollTs || 0);
      if (shouldZoom && (document.querySelector(".board-pawn.hopping") || sinceRoll < 2000)) {
        const waitMs = Math.max(700, 2000 - sinceRoll);
        zoomDelayTimer = setTimeout(applyZoom, waitMs);
      } else {
        applyZoom();
      }
    }

    // Highlight live Triple-target tile on full unzoomed TV board
    const targetRing = document.getElementById("triple-target-ring");
    if (targetRing) {
      if (state.phase === "CHOOSE_TRIPLE" && state.triplePreviewTile != null) {
        const curDeg = (ANGLES[currentAngleIdx] || ANGLES[0]).deg;
        const tpt = getTargetRingPosForTile(state.triplePreviewTile, curDeg);
        targetRing.style.left = `${tpt.x}%`;
        targetRing.style.top = `${tpt.y}%`;
        targetRing.classList.remove("hidden");
        updateDeedCard(state.triplePreviewTile, state);
      } else {
        targetRing.classList.add("hidden");
      }
    }

    // Bottom Players Bar with Real Portraits & 22-Cell Empire Grid
    const maxNet = Math.max(...(state.players || []).map(p => p.netWorth), 0);
    const leaderCount = (state.players || []).filter(p => p.netWorth === maxNet).length;
    const bar = document.getElementById("players-bar");
    bar.innerHTML = "";

    const propMap = {};
    (state.properties || []).forEach(pr => { propMap[pr.tileIndex] = pr; });

    (state.players || []).forEach((p, idx) => {
      const isLeader = p.netWorth === maxNet && maxNet > 0 && leaderCount === 1;
      let ownedCount = 0;
      const cellsHtml = EMPIRE_ORDER.map(tileIdx => {
        const tile = boardTiles[tileIdx];
        const col = (tile && tile.colorGroup && GROUP_COLORS[tile.colorGroup]) || "#64748b";
        const pr = propMap[tileIdx];
        const owned = pr && pr.ownerId === p.id;
        if (owned) ownedCount++;
        const style = owned
          ? `background:${col}; color:${col};`
          : `background:${col}33; border:1px solid ${col}99;`;
        const empStar = '<svg width="6.5" height="6.5" viewBox="0 0 24 24" fill="#fffbeb"><path d="M12 2l2.9 6.26L22 9.27l-5 4.87 1.18 6.88L12 17.77l-6.18 3.25L7 14.14 2 9.27l7.1-1.01L12 2z"/></svg>';
        const starHtml = owned && pr.level > 0
          ? (pr.level >= 5 ? `<img src="soif_de_pouvoir/couronne.png" alt="VIP"/>` : empStar.repeat(Math.min(4, pr.level)))
          : "";
        return `<div class="emp-cell${owned ? " owned" : ""}" style="${style}">${starHtml}</div>`;
      }).join("");

      const card = document.createElement("div");
      card.className = "p-card" + (p.id === state.currentPlayerId ? " active" : "") + (p.bankrupt ? " bankrupt" : "");
      card.innerHTML = `
        <svg class="svg-corner tl" viewBox="0 0 40 40"><path d="M2 38 L2 10 Q2 2 10 2 L38 2" fill="none" stroke="#e5b84b" stroke-width="1.5"/></svg>
        <svg class="svg-corner tr" viewBox="0 0 40 40"><path d="M38 38 L38 10 Q38 2 30 2 L2 2" fill="none" stroke="#e5b84b" stroke-width="1.5"/></svg>
        <div class="p-top">
          <div class="p-avatar" style="border-color:${p.colorHex};">
            <img src="${p.avatarUrl || `tex/avatar_${(idx % 6) + 1}.jpg`}" alt="${p.name}" />
          </div>
          <div class="p-info">
            <div class="p-name-row">
              <span class="p-name">${p.name}</span>
              ${isLeader ? `<img src="soif_de_pouvoir/couronne.png" class="p-crown" alt="1er"/>` : ""}
            </div>
            <div class="p-money-row">
              <span class="p-cash">${fmtEur(p.cash)}</span>
              <span class="p-net">Patrimoine : ${fmtEur(p.netWorth)}</span>
            </div>
          </div>
        </div>
        <div class="p-empire-grid">${cellsHtml}</div>
        <div class="p-footer-pills">
          <span class="p-pill">${(() => { const tot = (state.properties || []).filter(pr => pr.ownerId === p.id).length; return tot > ownedCount ? `BIENS : ${tot} (${ownedCount}/22)` : `LIEUX POSSÉDÉS : ${ownedCount} / 22`; })()}</span>
          ${(!p.bankrupt && state.phase !== "GAME_OVER" && p.id === state.currentPlayerId) ? `<span class="p-turn-tag">À SON TOUR</span>` : ""}
        </div>
      `;
      bar.appendChild(card);
      if (cashDeltasToSpawn[p.id]) {
        const d = cashDeltasToSpawn[p.id];
        delete cashDeltasToSpawn[p.id];
        const badge = document.createElement("div");
        badge.className = "cash-float " + (d >= 0 ? "pos" : "neg");
        badge.textContent = (d >= 0 ? "+" : "") + d.toLocaleString("fr-FR") + " €";
        card.appendChild(badge);
        setTimeout(() => badge.remove(), 1550);
      }
    });

    // Auction Overlay
    const aucOverlay = document.getElementById("auction-overlay");
    if (state.phase === "AUCTION" && state.activeAuction) {
      aucOverlay.classList.remove("hidden");
      const auc = state.activeAuction;
      const aucTile = boardTiles[auc.tileIndex];
      const aucCol = (aucTile && aucTile.colorGroup && GROUP_COLORS[aucTile.colorGroup]) || "#6d28d9";
      const aucBanner = document.getElementById("auction-tile-banner");
      if (aucBanner) {
        aucBanner.style.background = `repeating-radial-gradient(circle at 0 50%, rgba(255,255,255,0.06) 0, rgba(255,255,255,0.06) 2px, transparent 2px, transparent 10px), linear-gradient(135deg, ${aucCol}, color-mix(in srgb, ${aucCol} 38%, #090f1b))`;
      }
      document.getElementById("auction-tile-name").textContent = auc.tileName;
      const aucMeta = document.getElementById("auction-tile-meta");
      if (aucMeta) {
        aucMeta.textContent = aucTile && aucTile.price > 0
          ? `RUE DE LA SOIF • VALEUR ${fmtEur(aucTile.price)}`
          : "RUE DE LA SOIF • TITRE AUX ENCHÈRES";
      }
      document.getElementById("auction-bid").textContent = fmtEur(auc.currentBid);
      document.getElementById("auction-bidder").textContent =
        auc.highestBidderName ? `Meneur actuel : ${auc.highestBidderName}` : "Aucune offre enregistrée";
      const biddersRow = document.getElementById("auction-bidders-row");
      if (biddersRow) {
        biddersRow.innerHTML = (state.players || []).filter(p => !p.bankrupt).map(p => {
          const isLead = auc.highestBidderId ? auc.highestBidderId === p.id : (auc.highestBidderName === p.name);
          return `<span class="auc-bidder-pill${isLead ? " leading" : ""}">
            <span class="auc-bidder-dot" style="background:${p.colorHex || "#f3d27a"}"></span>
            <span>${p.name}${isLead ? " • MENEUR" : ""}</span>
          </span>`;
        }).join("");
      }
      document.getElementById("auction-timer").textContent = `${auc.secondsLeft}s`;
    } else {
      aucOverlay.classList.add("hidden");
    }

    // Winner Overlay
    const winOverlay = document.getElementById("winner-overlay");
    if (state.phase === "GAME_OVER" && state.winnerName) {
      winOverlay.classList.remove("hidden");
      const ranked = [...(state.players || [])].sort((a, b) => {
        if (a.bankrupt !== b.bankrupt) return a.bankrupt ? 1 : -1;
        return (b.netWorth || 0) - (a.netWorth || 0);
      });
      const champ = ranked[0] || (state.players || []).find(p => p.name === state.winnerName);
      const winAv = document.getElementById("winner-avatar");
      if (winAv && champ) {
        winAv.src = champ.avatarUrl || "tex/avatar_1.jpg";
        if (winAv.parentElement && champ.colorHex) winAv.parentElement.style.borderColor = champ.colorHex;
      }
      document.getElementById("winner-name").textContent = (state.winnerName || "").toUpperCase();
      document.getElementById("winner-desc").textContent =
        champ ? `Dernier survivant • Patrimoine : ${fmtEur(champ.netWorth)}` : (state.lastEventDesc || "");
      const standEl = document.getElementById("winner-standings");
      if (standEl) {
        standEl.innerHTML = ranked.map((p, rIdx) => {
          const ownedCnt = (state.properties || []).filter(pr => pr.ownerId === p.id).length;
          const statusTxt = p.bankrupt ? "Faillite" : `${ownedCnt} lieu${ownedCnt > 1 ? "x" : ""} • Cash : ${fmtEur(p.cash)}`;
          return `<div class="winner-row${rIdx === 0 ? " first" : ""}">
            <div class="winner-row-left">
              <span class="winner-rank-pill">#${rIdx + 1}</span>
              <img class="winner-row-av" src="${p.avatarUrl || `tex/avatar_${(rIdx % 6) + 1}.jpg`}" style="border-color:${p.colorHex || "#f3d27a"}" alt="" />
              <div>
                <div class="winner-row-name">${p.name}</div>
                <div class="winner-row-sub">${statusTxt}</div>
              </div>
            </div>
            <div class="winner-row-worth">${fmtEur(p.netWorth)}</div>
          </div>`;
        }).join("");
      }
    } else {
      winOverlay.classList.add("hidden");
    }
  };

  function updateDeedCard(tileIndex, state) {
    const tile = boardTiles[tileIndex];
    if (!tile) return;

    const isStart = tileIndex === 0;
    const subLabelMap = {
      BROWN: "QUARTIER POPULAIRE", LIGHT_BLUE: "QUARTIER POPULAIRE",
      PINK: "QUARTIER BRANCHÉ", ORANGE: "QUARTIER BRANCHÉ",
      RED: "QUARTIER FESTIF", YELLOW: "QUARTIER FESTIF",
      GREEN: "QUARTIER PRESTIGE", DARK_BLUE: "QUARTIER PRESTIGE"
    };
    const tileDistrictSub = isStart
      ? "CASE DÉPART"
      : tile.type === "STATION"
        ? "TRANSPORT NOCTURNE"
        : tile.type === "UTILITY"
          ? "SERVICE DE SOIRÉE"
          : (tile.colorGroup && subLabelMap[tile.colorGroup]) || "CASE SPÉCIALE";
    document.getElementById("deed-name").textContent = tile.name.replace(/ (à|de|du|des|d') /gi, " $1\u00A0");
    document.getElementById("deed-sub").textContent = tileDistrictSub;

    const banner = document.getElementById("deed-banner");
    const col = (tile.colorGroup && GROUP_COLORS[tile.colorGroup]) || (isStart ? "#9a6b06" : "#1e3a5f");
    const col2 = (tile.colorGroup && !isStart) ? `color-mix(in srgb, ${col} 42%, #090f1b)` : (isStart ? "#452b02" : "#0b1629");
    banner.style.background = `repeating-radial-gradient(circle at 0 50%, rgba(255,255,255,0.06) 0, rgba(255,255,255,0.06) 2px, transparent 2px, transparent 10px), linear-gradient(135deg, ${col}, ${col2})`;

    const propBody = document.getElementById("deed-property-body");
    const specBody = document.getElementById("deed-special-body");
    const prState = (state.properties || []).find(pr => pr.tileIndex === tileIndex);
    const ownerObj = prState && prState.ownerId ? (state.players || []).find(p => p.id === prState.ownerId) : null;

    if (tile.price > 0) {
      propBody.classList.remove("hidden");
      specBody.classList.add("hidden");
      const rents = (tile.rentLevels && tile.rentLevels.length >= 6)
        ? tile.rentLevels
        : [tile.baseRent, tile.baseRent * 2, tile.baseRent * 4, tile.baseRent * 6, tile.baseRent * 8, tile.baseRent * 12];
      const curRent = prState ? rents[Math.min(5, prState.level)] : rents[0];
      document.getElementById("deed-value").textContent = ownerObj
        ? `PROPRIO : ${ownerObj.name.toUpperCase()} • LOYER ${curRent}\u00A0€`
        : `TITRE • VALEUR ${tile.price}\u00A0€ • LIBRE`;
      document.getElementById("r-base").textContent = `${rents[0]} €`;
      document.getElementById("r-1").textContent = `${rents[1]} €`;
      document.getElementById("r-2").textContent = `${rents[2]} €`;
      document.getElementById("r-3").textContent = `${rents[3]} €`;
      document.getElementById("r-4").textContent = `${rents[4]} €`;
      document.getElementById("r-5").textContent = `${rents[5]} €`;
      document.getElementById("c-house").textContent = tile.houseCost ? `${tile.houseCost} €` : "—";
      document.getElementById("c-mort").textContent = `${Math.floor(tile.price / 2)} €`;
    } else {
      propBody.classList.add("hidden");
      specBody.classList.remove("hidden");
      document.getElementById("deed-value").textContent = "CASE SPÉCIALE";
      document.getElementById("special-pot-val").textContent = `${state.freeParkingPot || 0} €`;
    }

    const pName = (state.currentPlayerName || "").toUpperCase();
    document.getElementById("deed-status").textContent =
      state.phase === "GAME_OVER" ? "PARTIE TERMINÉE" :
      state.phase === "DEBT" ? "DETTE EN COURS..." :
      state.phase === "AUCTION" ? "ENCHÈRES EN COURS..." :
      state.phase === "ACTION" ? "EN ATTENTE DE DÉCISION..." : `À ${pName} DE JOUER`;
  }

  function clearPawnHopTimers(el) {
    if (el && Array.isArray(el._hopTimers)) {
      el._hopTimers.forEach(t => clearTimeout(t));
      el._hopTimers = [];
    }
  }

  function stepAnimatePawn(el, startPos, steps, ox, oy, angleDeg) {
    clearPawnHopTimers(el);
    el._hopTimers = [];
    let step = 0;
    const runStep = () => {
      step++;
      const curPos = (startPos + step) % 40;
      const pt = getScreenPosForTile(curPos, angleDeg);
      el.classList.remove("hopping");
      void el.offsetWidth;
      el.classList.add("hopping");
      el.style.left = `${pt.x + ox}%`;
      el.style.top = `${pt.y + oy}%`;
      el.style.zIndex = String(Math.round((pt.y + oy) * 10));
      if (step < steps) {
        el._hopTimers.push(setTimeout(runStep, 140));
      } else {
        el._hopTimers.push(setTimeout(() => el.classList.remove("hopping"), 160));
      }
    };
    el._hopTimers.push(setTimeout(runStep, 480));
  }

  function spawnZapBurst(tileIndex, angleDeg) {
    const fx = document.getElementById("fx-layer");
    if (!fx) return;
    const pt = getScreenPosForTile(tileIndex, angleDeg);
    const z = document.createElement("div");
    z.className = "zap-burst";
    z.style.left = `${pt.x}%`;
    z.style.top = `${pt.y}%`;
    fx.appendChild(z);
    setTimeout(() => z.remove(), 700);
  }

  function spawnTileCelebration(tileIndex, angleDeg) {
    const fx = document.getElementById("fx-layer");
    if (!fx) return;
    const pt = getScreenPosForTile(tileIndex, angleDeg);
    const bills = ["100 euros.png", "500 euros.png", "50 euros.png"];
    for (let i = 0; i < 6; i++) {
      const img = document.createElement("img");
      img.className = "fx-bill";
      img.src = `soif_de_pouvoir/billets/${bills[i % bills.length]}`;
      img.style.left = `${pt.x}%`;
      img.style.top = `${pt.y}%`;
      img.style.setProperty("--dx", `${Math.round((Math.random() - 0.5) * 90)}px`);
      img.style.setProperty("--dy", `${Math.round(-30 - Math.random() * 55)}px`);
      img.style.setProperty("--rot", `${Math.round((Math.random() - 0.5) * 70)}deg`);
      fx.appendChild(img);
      setTimeout(() => img.remove(), 1200);
    }
  }
  function orbitToAngle(targetIdx) {
    if (orbitTimer) { clearInterval(orbitTimer); orbitTimer = null; }
    const stepOrbit = () => {
      if (currentAngleIdx === targetIdx) {
        if (orbitTimer) { clearInterval(orbitTimer); orbitTimer = null; }
        return;
      }
      const cw = (targetIdx - currentAngleIdx + 8) % 8;
      const ccw = (currentAngleIdx - targetIdx + 8) % 8;
      currentAngleIdx = (cw <= ccw) ? (currentAngleIdx + 1) % 8 : (currentAngleIdx + 7) % 8;
      const aObj = ANGLES[currentAngleIdx] || ANGLES[0];
      const stage = document.getElementById("board-stage");
      if (stage) stage.classList.toggle("diag-view", !aObj.card);
      const img = document.getElementById("board-img");
      const prev = document.getElementById("board-img-prev");
      if (img && prev && !img.src.endsWith(aObj.src)) {
        prev.src = img.src;
        prev.style.opacity = "1";
        img.style.opacity = "0";
        img.src = aObj.src;
        requestAnimationFrame(() => {
          img.style.opacity = "1";
          prev.style.opacity = "0";
        });
      }
      if (lastStateSnapshot) window.updateSoifState(lastStateSnapshot);
      if (currentAngleIdx === targetIdx && orbitTimer) {
        clearInterval(orbitTimer);
        orbitTimer = null;
      }
    };
    stepOrbit();
    if (currentAngleIdx !== targetIdx) {
      orbitTimer = setInterval(stepOrbit, 190);
    }
  }
})();
