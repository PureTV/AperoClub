(() => {
  const tableBgEl = document.getElementById("table-bg-image");
  const commCardsEl = document.getElementById("community-cards-layer");
  const potChipsEl = document.getElementById("pot-chips-layer");
  const seatsEl = document.getElementById("seats-layer");

  const potPlaque = document.getElementById("svg-pot-plaque");
  const potValueEl = document.getElementById("pot-value");
  const modePlaque = document.getElementById("svg-mode-plaque");
  const modeLabelEl = document.getElementById("mode-label");
  const blindsLabelEl = document.getElementById("blinds-label");
  const bottomStatusEl = document.getElementById("bottom-status-text");
  const winnerBanner = document.getElementById("winner-banner");
  const winnerTitleEl = document.getElementById("winner-title");
  const winnerSubEl = document.getElementById("winner-sub");
  const waitingOverlay = document.getElementById("waiting-overlay");

  // --- REALISTIC POKER AUDIO SFX (Web Audio API) ---
  let audioCtx = null;
  function getAudioCtx() {
    if (!audioCtx) {
      const Ctx = window.AudioContext || window.webkitAudioContext;
      if (Ctx) audioCtx = new Ctx();
    }
    if (audioCtx && audioCtx.state === "suspended") audioCtx.resume().catch(() => {});
    return audioCtx;
  }

  function playCardDeal(count = 1) {
    const ctx = getAudioCtx();
    if (!ctx) return;
    for (let i = 0; i < count; i++) {
      const t = ctx.currentTime + i * 0.085;
      const bufSize = Math.floor(ctx.sampleRate * 0.065);
      const buf = ctx.createBuffer(1, bufSize, ctx.sampleRate);
      const data = buf.getChannelData(0);
      for (let s = 0; s < bufSize; s++) {
        data[s] = (Math.random() * 2 - 1) * Math.exp(-s / (bufSize * 0.25));
      }
      const src = ctx.createBufferSource();
      src.buffer = buf;
      const filter = ctx.createBiquadFilter();
      filter.type = "bandpass";
      filter.frequency.setValueAtTime(1900 + Math.random() * 400, t);
      filter.Q.value = 1.4;
      const gain = ctx.createGain();
      gain.gain.setValueAtTime(0.22, t);
      gain.gain.exponentialRampToValueAtTime(0.001, t + 0.065);
      src.connect(filter).connect(gain).connect(ctx.destination);
      src.start(t);
    }
  }

  function playChipClink(delaySec = 0, vol = 0.16) {
    const ctx = getAudioCtx();
    if (!ctx) return;
    const t = ctx.currentTime + delaySec;
    [2450, 4120, 6280].forEach((freq, idx) => {
      const osc = ctx.createOscillator();
      osc.type = "triangle";
      osc.frequency.setValueAtTime(freq + Math.random() * 140, t);
      const gain = ctx.createGain();
      gain.gain.setValueAtTime(vol / (idx + 1), t);
      gain.gain.exponentialRampToValueAtTime(0.0008, t + 0.055);
      osc.connect(gain).connect(ctx.destination);
      osc.start(t);
      osc.stop(t + 0.06);
    });
  }

  function playChipBet() {
    playChipClink(0, 0.18);
    playChipClink(0.045, 0.14);
  }

  function playChipWinCascade() {
    for (let i = 0; i < 10; i++) playChipClink(i * 0.055, 0.15);
  }

  // --- 4K PAINTED CASINO CHIP STACKS ---
  const CHIP_SPRITES = [
    "/tv/tex/poker_chip_500.png",
    "/tv/tex/poker_chip_100.png",
    "/tv/tex/poker_chip_25.png",
    "/tv/tex/poker_chip_5.png"
  ];

  function renderChipClusterSVG(amount, cx, cy, seed = 0, scale = 1) {
    if (amount <= 0) return "";
    const piles = [];
    let rem = amount;
    if (rem >= 500) {
      const p500 = Math.min(4, Math.floor(rem / 500));
      piles.push({ idx: 0, count: Math.max(2, p500 + 1) });
      rem %= 500;
      if (rem === 0) { piles.push({ idx: 1, count: 3 }); piles.push({ idx: 2, count: 2 }); }
    }
    const p100 = Math.min(6, Math.floor(rem / 100));
    if (p100 > 0) { piles.push({ idx: 1, count: p100 }); rem %= 100; }
    const p25 = Math.min(6, Math.floor(rem / 25));
    if (p25 > 0) { piles.push({ idx: 2, count: p25 }); rem %= 25; }
    if (rem > 0 || piles.length === 0) {
      piles.push({ idx: 3, count: Math.max(1, Math.min(6, Math.ceil(rem / 5))) });
    }
    if (amount >= 50 && amount < 100 && piles.length === 1) {
      piles.push({ idx: 3, count: 2 + (seed % 2) });
    }
    if (amount === 475) piles.push({ idx: 3, count: 3 });

    let out = `<g filter="url(#objShadow)" transform="translate(${cx}, ${cy}) scale(${scale})">`;
    const ordered = (seed % 2 === 1 && piles.length > 1) ? [...piles].reverse() : piles;
    ordered.forEach((pile, p) => {
      const jitterX = ((seed * 13 + p * 17) % 15) - 7;
      const jitterY = ((seed * 19 + p * 7) % 11) - 5;
      const px = (p - (ordered.length - 1) / 2) * 28 + jitterX;
      const py = (p % 2 === 0 ? 5 : -5) + jitterY;
      const sprite = CHIP_SPRITES[pile.idx];
      const count = pile.count + (p === 0 && seed % 3 === 0 ? 1 : 0);
      for (let h = 0; h < count; h++) {
        const y = py - h * 5.2;
        out += `<image href="${sprite}" x="${px - 15}" y="${y - 15}" width="30" height="30" preserveAspectRatio="xMidYMid meet" />`;
      }
    });
    out += `</g>`;
    return out;
  }

  function renderCardSVG(card, x, y, rot = 0, scale = 1, faceUp = true) {
    if (!faceUp || !card) {
      return `
        <g transform="translate(${x}, ${y}) rotate(${rot}) scale(${scale})" filter="url(#objShadow)">
          <image href="/tv/tex/poker_card_back_red.jpg" x="-23" y="-33" width="46" height="66" preserveAspectRatio="xMidYMid slice" clip-path="url(#holeCardClip)" />
        </g>
      `;
    }
    const isRed = card.suit === "HEARTS" || card.suit === "DIAMONDS";
    const col = isRed ? "#b81d18" : "#181818";
    const suit = { SPADES: "♠", HEARTS: "♥", CLUBS: "♣", DIAMONDS: "♦" }[card.suit] || "♠";
    const rank = { 11: "V", 12: "D", 13: "R", 14: "A" }[card.rank] || String(card.rank);
    const courtImg = { 11: "/tv/tex/card_court_valet.jpg", 12: "/tv/tex/card_court_dame.jpg", 13: "/tv/tex/card_court_roi.jpg" }[card.rank];
    const centerArt = courtImg
      ? `<image href="${courtImg}" x="-22" y="-30" width="44" height="60" preserveAspectRatio="xMidYMid slice" /><rect x="-22" y="-30" width="44" height="60" fill="none" stroke="#c99642" stroke-width="1.2" />`
      : `<text x="0" y="20" text-anchor="middle" font-size="44" fill="${col}">${suit}</text>`;
    return `
      <g transform="translate(${x}, ${y}) rotate(${rot}) scale(${scale})" filter="url(#objShadow)">
        <rect x="-40" y="-56" width="80" height="112" rx="7" fill="url(#cardWhite)" stroke="#d4a853" stroke-width="1.8" />
        <text x="-31" y="-33" font-size="20" font-weight="900" fill="${col}">${rank}</text>
        <text x="-31" y="-15" font-size="17" fill="${col}">${suit}</text>
        ${centerArt}
        <g transform="rotate(180)">
          <text x="-31" y="-33" font-size="20" font-weight="900" fill="${col}">${rank}</text>
          <text x="-31" y="-15" font-size="17" fill="${col}">${suit}</text>
        </g>
      </g>
    `;
  }

  // --- AUDIO STATE TRACKING ---
  let prevHandNumber = 0;
  let prevCommCount = 0;
  let prevPot = 0;
  let prevPhase = "";
  let receivedPokerState = false;

  function renderPokerState(st) {
    if (!st || st.type !== "poker_state") {
      waitingOverlay.classList.remove("hidden");
      potPlaque.classList.add("hidden");
      modePlaque.classList.add("hidden");
      winnerBanner.classList.add("hidden");
      return;
    }

    receivedPokerState = true;
    waitingOverlay.classList.add("hidden");
    potPlaque.classList.remove("hidden");
    modePlaque.classList.remove("hidden");

    if (st.handNumber !== prevHandNumber) {
      playCardDeal(st.players.filter(p => !p.folded).length * 2);
      prevHandNumber = st.handNumber;
      prevCommCount = 0;
      prevPot = st.pot;
    } else {
      if (st.communityCards.length > prevCommCount) {
        playCardDeal(st.communityCards.length - prevCommCount);
        prevCommCount = st.communityCards.length;
      }
      if (st.pot > prevPot) {
        playChipBet();
        prevPot = st.pot;
      }
    }
    if (st.phase === "SHOWDOWN" && prevPhase !== "SHOWDOWN") playChipWinCascade();
    prevPhase = st.phase;

    potValueEl.textContent = `POT TOTAL : ${st.pot.toLocaleString("fr-FR")}`;
    modeLabelEl.textContent = `${st.formatLabel || "POKER"} • ${st.players.length} / 12 JOUEURS`;
    blindsLabelEl.textContent = `Main #${st.handNumber} • Blindes ${st.sb} / ${st.bb}`;

    const turnPlayer = st.players.find(p => p.id === st.currentTurnId);
    bottomStatusEl.textContent = turnPlayer
      ? `Au tour de ${turnPlayer.name.toUpperCase()} • ${st.players.length} joueurs à table`
      : `Poker • Main #${st.handNumber}`;

    if (st.phase === "SHOWDOWN" && st.winners && st.winners.length > 0) {
      winnerBanner.classList.remove("hidden");
      winnerTitleEl.textContent = st.winners.map(w => `${w.name} gagne ${w.amount} !`).join(" · ");
      winnerSubEl.textContent = st.winners[0].handName || "";
    } else {
      winnerBanner.classList.add("hidden");
    }

    // Community Cards (aligned inside the 5 board slots)
    commCardsEl.innerHTML = st.communityCards
      .map((c, idx) => renderCardSVG(c, 764 + idx * 98, 517, 0, 1, true))
      .join("");

    // Center Pot Chips below the board
    potChipsEl.innerHTML = st.pot > 0 ? renderChipClusterSVG(st.pot, 960, 686, 99, 1.05) : "";

    // 3 Emerald-Green Table Variants (2-4 Round, 5-6 Hexagonal, 7-12 Grand Oval)
    const total = st.players.length;
    const tbl = total <= 4
      ? {
          src: "/tv/tex/poker_table_green_round.jpg", cy: 540,
          plRx: 525, plRy: 405, cdRx: 295, cdRy: 245, stRx: 270, stRy: 220, btRx: 210, btRy: 190
        }
      : total <= 6
      ? {
          src: "/tv/tex/poker_table_green_6p.jpg", cy: 540,
          plRx: 625, plRy: 405, cdRx: 375, cdRy: 272, stRx: 335, stRy: 240, btRx: 265, btRy: 215
        }
      : {
          src: "/tv/tex/poker_table_green_oval.jpg", cy: 540,
          plRx: 735, plRy: 410, cdRx: 465, cdRy: 275, stRx: 410, stRy: 240, btRx: 315, btRy: 210
        };

    if (tableBgEl && tableBgEl.getAttribute("href") !== tbl.src) {
      tableBgEl.setAttribute("href", tbl.src);
    }

    const compactScale = total >= 9 ? 0.82 : 1.0;
    let seatsHtml = "";

    st.players.forEach((p, idx) => {
      const angle = Math.PI / 2 + (idx / total) * Math.PI * 2;
      const isTurn = p.id === st.currentTurnId;
      const tx = -Math.sin(angle);
      const tz = Math.cos(angle);

      // Hole cards (fanned crimson-red backs inside felt)
      if (!p.folded && p.cardsCount > 0) {
        const hx = 960 + Math.cos(angle) * tbl.cdRx;
        const hy = tbl.cy + Math.sin(angle) * tbl.cdRy;
        const rotBase = (angle * 180) / Math.PI - 90;
        for (let c = 0; c < 2; c++) {
          const rev = p.revealedCards && p.revealedCards[c];
          seatsHtml += renderCardSVG(rev || null, hx + (c === 0 ? -13 : 13), hy, rotBase + (c === 0 ? -9 : 9), rev ? 0.65 : 0.95, !!rev);
        }
      }

      // Proportional player chip stack beside their cards
      if (p.stack > 0) {
        const sx = 960 + Math.cos(angle) * tbl.stRx + tx * 78;
        const sy = tbl.cy + Math.sin(angle) * tbl.stRy + tz * 68;
        seatsHtml += renderChipClusterSVG(p.stack, sx, sy, idx + 1, 0.78);
      }

      // Current bet chips + gold pill
      if (p.currentBet > 0) {
        const bx = 960 + Math.cos(angle) * tbl.btRx;
        const by = tbl.cy + Math.sin(angle) * tbl.btRy;
        seatsHtml += renderChipClusterSVG(p.currentBet, bx, by, idx + 10, 0.72);
        seatsHtml += `
          <g transform="translate(${bx}, ${by + 24})" filter="url(#objShadow)">
            <rect x="-30" y="-12" width="60" height="24" rx="12" fill="url(#betPillGrad)" stroke="#e5be63" stroke-width="1.5" />
            <text x="0" y="5" text-anchor="middle" font-size="15" font-weight="800" fill="#f7cf73">${p.currentBet}</text>
          </g>
        `;
      }

      // Round antique-gold Dealer (D) puck
      if (p.isDealer) {
        const dx = 960 + Math.cos(angle) * (tbl.cdRx - 20) - tx * 76;
        const dy = tbl.cy + Math.sin(angle) * (tbl.cdRy - 14) - tz * 66;
        seatsHtml += `
          <g transform="translate(${dx}, ${dy})" filter="url(#objShadow)">
            <circle cx="0" cy="0" r="19" fill="url(#pbChipGrad)" stroke="#fff0bd" stroke-width="2" />
            <circle cx="0" cy="0" r="14" fill="none" stroke="#5c4108" stroke-width="1.2" stroke-dasharray="4 3" />
            <text x="0" y="6" text-anchor="middle" font-family="Georgia, serif" font-size="18" font-weight="900" fill="#1c1303">D</text>
          </g>
        `;
      }

      // Portrait Medallion + Attached Mahogany Nameplate
      const mx = Math.max(170, Math.min(1650, 960 + Math.cos(angle) * tbl.plRx));
      const my = Math.max(135, Math.min(935, tbl.cy + Math.sin(angle) * tbl.plRy));
      const portraitSrc = p.selfieBase64 || `/tv/tex/${(p.avatar && p.avatar.startsWith("avatar_")) ? p.avatar : "avatar_1"}.jpg`;

      const actionText = isTurn ? "★ À TOI DE JOUER ★" : (p.lastAction ? p.lastAction.toUpperCase() : "");
      const sbBadge = p.isSB ? `<g transform="translate(178, -22)"><circle cx="0" cy="0" r="13" fill="url(#pbChipGrad)" stroke="#5c4108" stroke-width="1.5" /><text x="0" y="4" text-anchor="middle" font-size="10" font-weight="900" fill="#1c1303">PB</text></g>` : "";
      const bbBadge = p.isBB ? `<g transform="translate(178, -22)"><circle cx="0" cy="0" r="13" fill="url(#gbChipGrad)" stroke="#f5d7d5" stroke-width="1.5" /><text x="0" y="4" text-anchor="middle" font-size="10" font-weight="900" fill="#fff">GB</text></g>` : "";

      const actionPill = actionText ? `
        <g transform="translate(88, 52)">
          <rect x="-88" y="-13" width="176" height="26" rx="13" fill="${isTurn ? "url(#goldRibbon)" : "rgba(22,10,6,0.94)"}" stroke="#e5be63" stroke-width="1.4" />
          <text x="0" y="5" text-anchor="middle" font-size="13" font-weight="800" fill="${isTurn ? "#1c1004" : "#f7cf73"}">${actionText}</text>
        </g>
      ` : "";

      seatsHtml += `
        <g transform="translate(${mx - 60}, ${my}) scale(${compactScale})" class="${p.folded ? "folded-seat" : ""}" filter="${isTurn ? "url(#turnGlow)" : "url(#objShadow)"}">
          <rect x="0" y="-42" width="202" height="84" rx="14" fill="url(#mahoganyPlaque)" stroke="${isTurn ? "#ffe79e" : "#c99642"}" stroke-width="${isTurn ? "2.8" : "1.8"}" />
          <text x="58" y="-8" font-size="20" font-weight="800" fill="#fff8ee">${p.name.toUpperCase()}</text>
          <text x="58" y="24" font-size="24" font-weight="900" fill="#f7cf73">${p.stack.toLocaleString("fr-FR")}</text>
          ${sbBadge}${bbBadge}
          ${actionPill}
          <g transform="translate(0, 0)">
            <circle cx="0" cy="0" r="47" fill="#1a0c06" stroke="url(#medallionGold)" stroke-width="4" />
            <image href="${portraitSrc}" x="-44" y="-44" width="88" height="88" preserveAspectRatio="xMidYMid slice" clip-path="url(#portraitClip)" />
          </g>
        </g>
      `;
    });

    seatsEl.innerHTML = seatsHtml;
  }

  function connectWs() {
    const proto = location.protocol === "https:" ? "wss:" : "ws:";
    const ws = new WebSocket(`${proto}//${location.host}/ws`);
    ws.onopen = () => {
      ws.send(JSON.stringify({ type: "tv_watch" }));
      setTimeout(() => {
        if (!receivedPokerState && ws.readyState === 1) ws.send(JSON.stringify({ type: "tv_watch" }));
      }, 800);
    };
    ws.onmessage = (ev) => {
      try {
        const data = JSON.parse(ev.data);
        if (data.type === "poker_state") renderPokerState(data);
        else if (data.type === "lobby_state") renderPokerState(null);
      } catch {}
    };
    ws.onclose = () => setTimeout(connectWs, 1500);
  }
  connectWs();
})();