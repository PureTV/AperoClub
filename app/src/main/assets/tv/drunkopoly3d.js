(() => {
  const COLOR_MAP = {
    RED: "#c81d25",
    BLUE: "#1e78c8",
    GREEN: "#169c65",
    YELLOW: "#e6b325",
    PURPLE: "#8e35b8",
    WHITE: "#f0e9dc"
  };

  const SUIT_FR = { HEARTS: "♥ Cœur", SPADES: "♠ Pique", DIAMONDS: "♦ Carreau", CLUBS: "♣ Trèfle" };
  const RANK_FR = { A: "As", R: "Roi", D: "Dame", V: "Valet" };

  const isNativeAudio = new URLSearchParams(location.search).get("nativeAudio") === "1";
  let sfxEnabled = true;
  const sfxCache = new Map();
  function playSfx(name, rate = 1.0, vol = 0.72) {
    if (isNativeAudio || !sfxEnabled) return;
    try {
      let base = sfxCache.get(name);
      if (!base) {
        base = new Audio(`/tv/sfx/${name}.wav`);
        base.preload = "auto";
        sfxCache.set(name, base);
      }
      const a = base.cloneNode();
      a.volume = vol;
      a.playbackRate = rate;
      a.play().catch(() => {});
    } catch (_) {}
  }

  function tileGridPos(index) {
    if (index <= 9) return { col: 10 - index, row: 10 };
    if (index <= 18) return { col: 1, row: 19 - index };
    if (index <= 27) return { col: index - 17, row: 1 };
    return { col: 10, row: index - 26 };
  }

  function svgIcon(type) {
    const map = {
      CARD: `<svg viewBox="0 0 24 24" width="20" height="20" fill="#f3d078"><rect x="4" y="3" width="12" height="16" rx="2"/><rect x="8" y="5" width="12" height="16" rx="2" fill="#d4af37" opacity="0.85"/></svg>`,
      COLORS_EXEMPT: `<svg viewBox="0 0 24 24" width="20" height="20" fill="#38c172"><path d="M12 2L4 5v6c0 5.5 3.4 10.6 8 12 4.6-1.4 8-6.5 8-12V5l-8-3z"/></svg>`,
      NO_ONE_DRINKS: `<svg viewBox="0 0 24 24" width="20" height="20" fill="#38c172"><path d="M12 2L4 5v6c0 5.5 3.4 10.6 8 12 4.6-1.4 8-6.5 8-12V5l-8-3z"/></svg>`,
      MOVE_FORWARD_CHOICE: `<svg viewBox="0 0 24 24" width="20" height="20" fill="#f3d078"><path d="M5 17l7-5-7-5v10zm7 0l7-5-7-5v10z"/></svg>`,
      MOVE_BACK: `<svg viewBox="0 0 24 24" width="20" height="20" fill="#e07a5f"><path d="M19 7l-7 5 7 5V7zm-7 0l-7 5 7 5V7z"/></svg>`,
      RETURN_DEPART: `<svg viewBox="0 0 24 24" width="20" height="20" fill="#e07a5f"><path d="M12 5V1L7 6l5 5V7c3.3 0 6 2.7 6 6s-2.7 6-6 6-6-2.7-6-6H4c0 4.4 3.6 8 8 8s8-3.6 8-8-3.6-8-8-8z"/></svg>`,
      RETURN_LAST_POS: `<svg viewBox="0 0 24 24" width="20" height="20" fill="#e07a5f"><path d="M12 5V1L7 6l5 5V7c3.3 0 6 2.7 6 6s-2.7 6-6 6-6-2.7-6-6H4c0 4.4 3.6 8 8 8s8-3.6 8-8-3.6-8-8-8z"/></svg>`,
      SWAP_LAST: `<svg viewBox="0 0 24 24" width="20" height="20" fill="#f3d078"><path d="M16 17v-3H5v-2h11V9l5 4-5 4zM8 7v3h11v2H8v3L3 11l5-4z"/></svg>`,
      CHOOSE_TOAST: `<svg viewBox="0 0 24 24" width="20" height="20" fill="#f3d078"><path d="M7 2h10l-1 7c-.3 2-2 3.5-4 3.5S8.3 11 8 9L7 2zm4 11h2v7h3v2H8v-2h3v-7z"/></svg>`
    };
    return map[type] || `<svg viewBox="0 0 24 24" width="20" height="20" fill="#f3d078"><path d="M5 4h11v12a3 3 0 01-3 3H8a3 3 0 01-3-3V4zm11 3h2a2 2 0 012 2v4a2 2 0 01-2 2h-2V7z"/></svg>`;
  }

  const TILE_ART_BY_INDEX = {
    0: "v2_corner_depart.jpg",
    1: "v2_drink_pilsner.jpg",
    2: "v2_drink_amber_ale.jpg",
    3: "v2_tile_card.jpg",
    4: "v2_action_safe_water.jpg",
    5: "v2_safe_mocktail.jpg",
    6: "v2_drink_wine.jpg",
    7: "v2_drink_mojito.jpg",
    8: "v2_action_home_lantern.jpg",
    9: "v2_corner_aa.jpg",
    10: "v2_drink_stout.jpg",
    11: "v2_action_boots_back.jpg",
    12: "v2_action_dice_cup.jpg",
    13: "v2_drink_old_fashioned.jpg",
    14: "v2_tile_card_2.jpg",
    15: "v2_tile_replay.jpg",
    16: "v2_drink_cider.jpg",
    17: "v2_drink_cocktail_duo.jpg",
    18: "v2_corner_bonne_descente.jpg",
    19: "v2_drink_rose_wine.jpg",
    20: "v2_drink_gin_tonic.jpg",
    21: "v2_drink_spritz.jpg",
    22: "v2_tile_card_3.jpg",
    23: "v2_drink_tequila.jpg",
    24: "v2_action_arrow_back.jpg",
    25: "v2_action_rewind_clock.jpg",
    26: "v2_action_arrow_fwd.jpg",
    27: "v2_corner_bistro.jpg",
    28: "v2_drink_champagne.jpg",
    29: "v2_tile_card_4.jpg",
    30: "v2_safe_lemonade.jpg",
    31: "v2_drink_sangria.jpg",
    32: "v2_drink_shots.jpg",
    33: "v2_tile_swap.jpg",
    34: "v2_action_compass_fwd.jpg",
    35: "v2_drink_rum_punch.jpg"
  };

  const CORNER_TAGS = {
    0: "DÉPART",
    9: "A.A.",
    18: "DESCENTE",
    27: "BISTRO"
  };

  const TILE_SHORT_LABELS = {
    1: "1 COUP",
    2: "2 COUPS",
    3: "CARTE",
    4: "EXEMPTÉS",
    5: "PAUSE",
    6: "VERT • 1",
    7: "VIOLET • 2",
    8: "AU DÉPART",
    10: "ROUGE • 1",
    11: "-3 CASES",
    12: "DONNER 2",
    13: "1 COUP",
    14: "CARTE",
    15: "REJOUER",
    16: "BLEU • 2",
    17: "VOISINS",
    19: "1 COUP",
    20: "2 COUPS",
    21: "1 COUP",
    22: "CARTE",
    23: "VERRE SEC",
    24: "-2 CASES",
    25: "RETOUR",
    26: "+1 OU +6",
    28: "DROITE • 2",
    29: "CARTE",
    30: "EXEMPTÉS",
    31: "TOUS • 1",
    32: "1 COUP",
    33: "ÉCHANGE",
    34: "+2 OU +4",
    35: "TRINQUER"
  };

  function getTileArtworkName(tile) {
    return TILE_ART_BY_INDEX[tile.index] || "v2_drink_whisky.jpg";
  }

  // Preload avatar portraits to prevent black flashes
  ["avatar_1", "avatar_2", "avatar_3", "avatar_4", "avatar_5", "avatar_6"].forEach((id) => {
    const img = new Image();
    img.src = `/tv/tex/${id}.jpg`;
  });

  const grid = document.getElementById("board-grid");
  const tileEls = [];
  let tilesData = [];
  let lastStripSig = "";
  let lastState = null;

  fetch("/api/drunkopoly/tiles")
    .then((r) => r.json())
    .then((tiles) => {
      tilesData = tiles;
      tiles.forEach((tile) => {
        const { col, row } = tileGridPos(tile.index);

        // Main 2.5D Board Tile (Illustration-first, zero long rule text!)
        const el = document.createElement("div");
        el.className = "tile";
        if (tile.index % 9 === 0) el.classList.add(`corner-${tile.index}`);
        el.style.gridColumn = col;
        el.style.gridRow = row;
        el.style.backgroundImage = `url('/tv/tex/${getTileArtworkName(tile)}')`;

        const gemsHtml = (tile.targetColors || [])
          .map((c) => `<span class="gem" style="background-color:${COLOR_MAP[c] || "#fff"}"></span>`)
          .join("");

        const isCorner = tile.index % 9 === 0;
        const cornerTag = CORNER_TAGS[tile.index]
          ? `<div class="tile-corner-tag">${CORNER_TAGS[tile.index]}</div>`
          : "";
        const numBadge = !isCorner ? `<span class="tile-num">${tile.index}</span>` : "";
        const microLabel = !isCorner && TILE_SHORT_LABELS[tile.index]
          ? `<div class="tile-micro-label">${TILE_SHORT_LABELS[tile.index]}</div>`
          : "";

        const gemsBlock = gemsHtml ? `<div class="tile-gems">${gemsHtml}</div>` : "";
        el.innerHTML = `
          ${gemsBlock}
          ${numBadge}
          ${microLabel}
          ${cornerTag}
        `;
        grid.appendChild(el);
        tileEls[tile.index] = el;
      });
      if (lastState) {
        lastStripSig = "";
        applyGameState(lastState);
      }
    });

  const pawnEls = new Map();
  const prevPositions = new Map();
  let lastPhase = "";

  const DIE_ROTS = {
    1: "rotateX(-34deg) rotateY(32deg) rotateX(90deg)",
    2: "rotateX(-34deg) rotateY(32deg) rotateX(180deg)",
    3: "rotateX(-34deg) rotateY(32deg) rotateZ(90deg)",
    4: "rotateX(-34deg) rotateY(32deg) rotateZ(-90deg)",
    5: "rotateX(-34deg) rotateY(32deg)",
    6: "rotateX(-34deg) rotateY(32deg) rotateX(-90deg)"
  };

  function avatarSrc(player) {
    if (player.selfieBase64) return player.selfieBase64;
    const id = (player.avatar && player.avatar.startsWith("avatar_")) ? player.avatar : "avatar_1";
    return `/tv/tex/${id}.jpg`;
  }

  function updateCamera(state, activePs) {
    const cam = document.getElementById("camera-world");
    const diceWrap = document.getElementById("dice-wrapper");
    const showDice = state.phase === "WAITING_FOR_ROLL" || state.phase === "ROLLING_DICE" || !activePs;
    if (diceWrap) diceWrap.classList.toggle("cam-hidden", !showDice);
    const diceShadow = document.getElementById("dice-bar-shadow");
    if (diceShadow) diceShadow.classList.toggle("cam-hidden", !showDice);
    if (showDice) {
      cam.style.transform = "rotateX(13deg) scale(0.505) translate3d(0%, -0.2%, 0)";
      return;
    }

    const pos = activePs.position || 0;
    const { col, row } = tileGridPos(pos);
    let lookCol = col;
    let lookRow = row;
    if (pos < 9) lookCol = col - 0.9;
    else if (pos < 18) lookRow = row - 0.9;
    else if (pos < 27) lookCol = col + 0.9;
    else lookRow = row + 0.9;

    lookCol = Math.max(2.4, Math.min(8.6, lookCol));
    lookRow = Math.max(2.2, Math.min(7.8, lookRow));

    const tx = -((lookCol - 5.5) / 10) * 100;
    const ty = -((lookRow - 5.5) / 10) * 100;
    cam.style.transform = `rotateX(22deg) scale(0.92) translate3d(${tx.toFixed(2)}%, ${ty.toFixed(2)}%, 0)`;
  }

  function renderAffectedPlayers(state, activePs) {
    if (state.validations && state.validations.length > 0) {
      return state.validations.map((v) => {
        const ps = state.players.find((p) => p.player.id === v.playerId);
        const p = ps ? ps.player : (activePs ? activePs.player : null);
        const name = p ? p.name : "Joueur";
        const col = p ? (COLOR_MAP[p.color] || "#fff") : "#fff";
        const av = p ? avatarSrc(p) : "/tv/tex/avatar_1.jpg";
        const icon = v.validated ? `<span class="val-check"></span>` : `<span class="val-dot"></span>`;
        const label = v.validated ? "Validé" : "En attente";
        return `<div class="tz-player-chip ${v.validated ? "done" : ""}"><span class="tz-av" style="border-color:${col}"><img src="${av}"/></span><span>${name} • ${label}</span>${icon}</div>`;
      }).join("");
    }
    if (activePs) {
      const p = activePs.player;
      const col = COLOR_MAP[p.color] || "#fff";
      return `<div class="tz-player-chip"><span class="tz-av" style="border-color:${col}"><img src="${avatarSrc(p)}"/></span><span>${p.name}</span><span class="val-dot"></span></div>`;
    }
    return "";
  }

  const PIP_LAYOUTS = {
    "6": [[26, 18], [74, 18], [26, 50], [74, 50], [26, 82, 1], [74, 82, 1]],
    "7": [[26, 18], [74, 18], [50, 34], [26, 50], [74, 50], [26, 82, 1], [74, 82, 1]],
    "8": [[26, 18], [74, 18], [50, 34], [26, 50], [74, 50], [50, 66, 1], [26, 82, 1], [74, 82, 1]],
    "9": [[26, 16], [74, 16], [26, 38], [74, 38], [50, 50], [26, 62, 1], [74, 62, 1], [26, 84, 1], [74, 84, 1]],
    "10": [[26, 16], [74, 16], [50, 27], [26, 38], [74, 38], [26, 62, 1], [74, 62, 1], [50, 73, 1], [26, 84, 1], [74, 84, 1]]
  };

  function renderStandardCardCenter(rank, sym) {
    if (rank === "A") return `<div class="ace-suit-big">${sym}</div>`;
    if (rank === "R" || rank === "D" || rank === "V") {
      const artMap = { R: "card_court_roi.jpg", D: "card_court_dame.jpg", V: "card_court_valet.jpg" };
      return `<div class="court-frame"><img class="court-art-img" src="/tv/tex/${artMap[rank]}" alt="${RANK_FR[rank]}" /><span class="court-suit-badge">${sym}</span><span class="court-suit-badge bl">${sym}</span></div>`;
    }
    const pts = PIP_LAYOUTS[rank] || PIP_LAYOUTS["6"];
    return `<div class="pip-field">${pts.map(([x, y, fl]) => `<span class="card-pip${fl ? " flip" : ""}" style="left:${x}%;top:${y}%">${sym}</span>`).join("")}</div>`;
  }

  function applyGameState(state) {
    lastState = state;
    if (typeof state.sfxEnabled === "boolean") sfxEnabled = state.sfxEnabled;
    document.getElementById("round-badge").textContent = `Manche ${state.roundNumber || 1}`;

    const activePs = state.players && state.players[state.currentTurnIndex];
    const turnPill = document.getElementById("turn-pill");
    if (activePs) {
      turnPill.classList.remove("hidden");
      const pName = activePs.player.name || "";
      const deP = /^[aeiouyhàâéèêëîïôùûü]/i.test(pName) ? `d'${pName}` : `de ${pName}`;
      document.getElementById("turn-name").textContent = `Tour ${deP}`;
      const av = document.getElementById("turn-avatar");
      av.style.borderColor = COLOR_MAP[activePs.player.color] || "#fff8ee";
      const avSrc = avatarSrc(activePs.player);
      if (av.dataset.src !== avSrc) {
        av.dataset.src = avSrc;
        av.innerHTML = `<img src="${avSrc}" />`;
      }
    } else {
      turnPill.classList.add("hidden");
    }

    // Update Top Players Strip only when players/avatars change
    const strip = document.getElementById("players-strip");
    const stripSig = (state.players || []).map((ps) => `${ps.player.id}:${ps.player.color}:${avatarSrc(ps.player)}`).join("|");
    if (stripSig !== lastStripSig) {
      lastStripSig = stripSig;
      strip.innerHTML = (state.players || [])
        .map((ps) => `<div class="legend-chip"><span class="legend-dot" style="border-color:${COLOR_MAP[ps.player.color] || "#fff"}"><img src="${avatarSrc(ps.player)}"/></span><span>${ps.player.name}</span></div>`)
        .join("");

      // Update tile gems to reflect active players' colors
      const colorOrd = { RED: 0, BLUE: 1, GREEN: 2, YELLOW: 3, PURPLE: 4, WHITE: 5 };
      const pList = state.players || [];
      if (pList.length > 0 && tilesData.length > 0) {
        tilesData.forEach((tile) => {
          const el = tileEls[tile.index];
          if (!el || !tile.targetColors || tile.targetColors.length === 0) return;
          const mappedColors = [];
          const seenIds = new Set();
          tile.targetColors.forEach((c) => {
            const match = pList.find((ps) => ps.player.color === c) || pList[(colorOrd[c] || 0) % pList.length];
            if (match && !seenIds.has(match.player.id)) {
              seenIds.add(match.player.id);
              mappedColors.push(match.player.color);
            }
          });
          const gemsEl = el.querySelector(".tile-gems");
          if (gemsEl) {
            gemsEl.innerHTML = mappedColors
              .map((c) => `<span class="gem" style="background-color:${COLOR_MAP[c] || "#fff"}"></span>`)
              .join("");
          }
        });
      }
    }

    // Highlight active tile on main board
    const activeTileIdx = state.currentTile ? state.currentTile.index : (activePs ? activePs.position : -1);
    tileEls.forEach((el, idx) => {
      if (el) el.classList.toggle("active-tile", idx === activeTileIdx);
    });

    // Prune stale pawns
    const pawnsLayer = document.getElementById("pawns-layer");
    const activeIds = new Set((state.players || []).map((ps) => ps.player.id));

    for (const [pid, oldEl] of pawnEls.entries()) {
      if (!activeIds.has(pid)) {
        oldEl.remove();
        pawnEls.delete(pid);
        prevPositions.delete(pid);
      }
    }

    // Update Standing Billboard Pawns & Mini-Map Dots
    (state.players || []).forEach((ps) => {
      const isCurrent = activePs && activePs.player.id === ps.player.id;
      let anchor = pawnEls.get(ps.player.id);
      if (!anchor) {
        anchor = document.createElement("div");
        anchor.className = "pawn-anchor";
        anchor.innerHTML = `<div class="pawn-beacon"></div><div class="pawn-shadow"></div><div class="pawn-standee"><img src="${avatarSrc(ps.player)}" /></div>`;
        pawnsLayer.appendChild(anchor);
        pawnEls.set(ps.player.id, anchor);
      }
      anchor.style.setProperty("--pawn-color", COLOR_MAP[ps.player.color] || "#f3d078");
      anchor.classList.toggle("active-pawn", !!isCurrent);
      const isWaitingRoll = !!isCurrent && (state.phase === "WAITING_FOR_ROLL" || state.phase === "ROLLING_DICE");
      anchor.classList.toggle("waiting-roll", isWaitingRoll);
      const standee = anchor.querySelector(".pawn-standee");
      standee.style.borderColor = COLOR_MAP[ps.player.color] || "#fff";
      const img = standee.querySelector("img");
      const av = avatarSrc(ps.player);
      if (img && img.dataset.src !== av) {
        img.dataset.src = av;
        img.src = av;
      }

      const { col, row } = tileGridPos(ps.position);
      const sameTile = state.players.filter((p) => p.position === ps.position);
      const slot = sameTile.findIndex((p) => p.player.id === ps.player.id);
      const cols = sameTile.length >= 3 ? 3 : 2;
      const rows = Math.ceil(sameTile.length / cols);
      const cIdx = slot % cols;
      const rIdx = Math.floor(slot / cols);
      const isCrowdedStart = ps.position === 0 && sameTile.length >= 3;
      const offX = sameTile.length > 1 ? (cIdx - (cols - 1) / 2) * (isCrowdedStart ? 2.55 : 2.4) : 0;
      const offY = sameTile.length > 1
        ? (isCrowdedStart ? (rIdx - (rows - 1) / 2) * 1.4 - 1.6 : (rIdx - (rows - 1) / 2) * 1.65 - 0.55)
        : 0;
      anchor.classList.toggle("crowded-pawn", sameTile.length >= 3);

      const pw = pawnsLayer.clientWidth || 1;
      const ph = pawnsLayer.clientHeight || 1;
      const px = (((col - 0.5) * 10 + offX) / 100) * pw;
      const py = (((row - 0.5) * 10 + offY) / 100) * ph;
      anchor.style.transform = `translate3d(${px.toFixed(1)}px, ${py.toFixed(1)}px, 0)`;

      if (prevPositions.get(ps.player.id) !== ps.position) {
        prevPositions.set(ps.player.id, ps.position);
        anchor.classList.add("hopping");
        playSfx("pawn_step", 1.04, 0.75);
        setTimeout(() => anchor.classList.remove("hopping"), 220);
      }
    });

    // Update 2.5D Camera
    updateCamera(state, activePs);

    // Update 3D Die on Center Bar
    const tvDieImg = document.getElementById("tv-die-3d-img");
    if (tvDieImg) {
      const face = Math.max(1, Math.min(6, state.lastDiceRoll || 5));
      tvDieImg.src = `/tv/tex/die_3d_${face}.png`;
      if (state.phase === "ROLLING_DICE") {
        tvDieImg.classList.add("rolling");
        if (lastPhase !== "ROLLING_DICE") playSfx("dice_roll", 1.0, 0.8);
      } else {
        tvDieImg.classList.remove("rolling");
      }
    }

    // Zoom Carte / Card Reveal Overlay vs Bottom Status Toast
    const overlay = document.getElementById("zoom-overlay");
    const tileZoomCard = document.getElementById("tile-zoom-card");
    const cardRevealWrap = document.getElementById("card-reveal-wrap");
    const flipCard = document.getElementById("flip-card");
    const statusPill = document.getElementById("status-pill");

    if (state.drawnCard) {
      overlay.classList.remove("hidden");
      tileZoomCard.classList.add("hidden");
      cardRevealWrap.classList.remove("hidden");
      statusPill.classList.add("hidden");

      const isRed = state.drawnCard.suit === "HEARTS" || state.drawnCard.suit === "DIAMONDS";
      const front = flipCard.querySelector(".card-front");
      front.classList.toggle("red", isRed);
      const r = RANK_FR[state.drawnCard.rank] || state.drawnCard.rank;
      const s = SUIT_FR[state.drawnCard.suit] || state.drawnCard.suit;
      const sym = s.split(" ")[0];
      front.style.backgroundImage = "";
      const cornerHtml = `<span class="c-rank">${state.drawnCard.rank}</span><span class="c-suit">${sym}</span>`;
      document.getElementById("card-corner-top").innerHTML = cornerHtml;
      document.getElementById("card-corner-bottom").innerHTML = cornerHtml;
      document.getElementById("card-center-art").innerHTML = renderStandardCardCenter(state.drawnCard.rank, sym);
      document.getElementById("card-title-fr").textContent = `${r} de ${s.split(" ").slice(1).join(" ")}`;
      document.getElementById("card-rule-fr").textContent = state.drawnCard.ruleText || "";
      flipCard.classList.toggle("revealed", !!state.cardRevealed);
      document.getElementById("card-players").innerHTML = renderAffectedPlayers(state, activePs);
      if (state.cardRevealed && lastPhase !== "CARD_FLIP_REVEALED") {
        playSfx("card_flip", 1.0, 0.8);
      }
    } else if ((state.phase === "AWAITING_VALIDATIONS" || state.phase === "CHOICE_REQUIRED") && state.currentTile) {
      overlay.classList.remove("hidden");
      cardRevealWrap.classList.add("hidden");
      tileZoomCard.classList.remove("hidden");
      statusPill.classList.add("hidden");

      const t = state.currentTile;
      tileZoomCard.style.backgroundImage = `url('/tv/tex/${getTileArtworkName(t)}')`;
      document.getElementById("tz-gems").innerHTML = "";
      document.getElementById("tz-badge").textContent = t.index % 9 === 0 ? "COIN SPÉCIAL" : (state.phase === "CHOICE_REQUIRED" ? "CHOIX" : "ACTION");

      let titleText = t.type === "AA" ? "Alcooliques Anonymes" : t.title;
      let ruleText = t.subtitle || "";

      if (t.type === "NO_ONE_DRINKS") {
        titleText = "Personne ne boit !";
        ruleText = "Une petite pause bien méritée";
      } else if (t.type === "COLORS_DRINK") {
        titleText = state.statusBanner || t.title;
        const actor = activePs ? activePs.player.name : "";
        const targetsOther = state.validations && state.validations.length > 0 && activePs && !state.validations.some((v) => v.playerId === activePs.player.id);
        ruleText = targetsOther && actor ? `Case déclenchée par ${actor} • Validez sur votre téléphone` : "Validez sur votre téléphone";
      } else if (t.type === "COLORS_EXEMPT") {
        titleText = state.statusBanner || t.title;
        const c = t.amount === 1 ? "1 coup" : `${t.amount} coups`;
        ruleText = `Les autres boivent ${c} !`;
      } else if (t.type === "GIVE_DRINKS" || t.type === "CHOOSE_TOAST" || t.type === "CHOOSE_DRINKER_3") {
        titleText = state.statusBanner || t.title;
        ruleText = state.phase === "CHOICE_REQUIRED"
          ? "Sélection en cours sur le téléphone"
          : "Validez sur votre téléphone";
      } else if (state.choicePrompt && state.choicePrompt.title) {
        ruleText = state.choicePrompt.title;
      } else if (!ruleText) {
        if (t.type === "DRINK_SELF") {
          ruleText = t.amount >= 4 ? "Cul sec ! Finis ton verre comme un chef !" : (t.amount > 1 ? `Santé ! Prends ${t.amount} belles gorgées.` : "Santé ! Prends une bonne gorgée.");
        } else if (t.type === "DRINK_AND_REPLAY") {
          ruleText = "Prends une gorgée puis relance immédiatement le dé !";
        } else if (t.type === "MOVE_BACK") {
          ruleText = `Recule de ${t.amount} cases sur le plateau !`;
        } else if (t.type === "NEIGHBORS_BOTH") {
          ruleText = "Tes voisins de gauche et de droite trinquent à ta santé !";
        } else if (t.type === "NEIGHBOR_RIGHT") {
          ruleText = "Ton voisin de droite prend 2 gorgées !";
        } else if (t.type === "ALL_EXCEPT_SELF") {
          ruleText = "Tournée générale ! Tout le salon boit sauf toi !";
        } else if (t.type === "RETURN_DEPART") {
          ruleText = "Retour express jusqu'à la case Départ !";
        } else if (t.type === "RETURN_LAST_POS") {
          ruleText = "Retour immédiat sur ta case précédente !";
        } else if (t.type === "SWAP_LAST") {
          ruleText = "Échange ta place avec le joueur le plus en retard !";
        } else if (state.statusBanner) {
          ruleText = state.statusBanner;
        }
      }

      document.getElementById("tz-title").textContent = titleText;
      document.getElementById("tz-rule").textContent = ruleText;
      document.getElementById("tz-players").innerHTML = renderAffectedPlayers(state, activePs);
    } else if (state.phase === "ROUND_END") {
      overlay.classList.remove("hidden");
      cardRevealWrap.classList.add("hidden");
      tileZoomCard.classList.remove("hidden");
      statusPill.classList.add("hidden");

      tileZoomCard.style.backgroundImage = "url('/tv/tex/v2_corner_depart.jpg')";
      document.getElementById("tz-gems").innerHTML = "";
      document.getElementById("tz-badge").textContent = "FIN DE MANCHE";
      document.getElementById("tz-title").textContent = "Manche terminée !";
      document.getElementById("tz-rule").textContent = "Tout le monde est arrivé à la case Départ !";
      document.getElementById("tz-players").innerHTML = "";
    } else {
      overlay.classList.add("hidden");
      if (state.statusBanner) {
        statusPill.textContent = state.statusBanner;
        statusPill.classList.remove("hidden");
      } else {
        statusPill.classList.add("hidden");
      }
    }

    lastPhase = state.phase;
  }

  function connectObserver() {
    const proto = location.protocol === "https:" ? "wss:" : "ws:";
    const ws = new WebSocket(`${proto}//${location.host}/ws`);
    ws.onopen = () => ws.send(JSON.stringify({ type: "tv_watch" }));
    ws.onmessage = (ev) => {
      const data = JSON.parse(ev.data);
      if (data.type === "game_state") applyGameState(data);
    };
    ws.onclose = () => setTimeout(connectObserver, 1500);
  }
  connectObserver();
  window.addEventListener("resize", () => { if (lastState) applyGameState(lastState); });
})();
