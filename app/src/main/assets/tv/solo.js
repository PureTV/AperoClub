(() => {
  const $ = (id) => document.getElementById(id);
  let ws = null;

  function avatarSrc(p) {
    if (p.selfieBase64) return p.selfieBase64;
    const id = p.avatar && p.avatar.startsWith("avatar_") ? p.avatar : "avatar_1";
    return `/tv/tex/${id}.jpg`;
  }

  function colorClass(c) {
    return (c || "RUBY").toLowerCase();
  }

  function colorLabel(c) {
    switch (c) {
      case "RUBY": return "ROUGE";
      case "SAPPHIRE": return "BLEU";
      case "EMERALD": return "VERT";
      case "AMBER": return "JAUNE";
      default: return "JOKER";
    }
  }

  function valueLabel(v) {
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

  function renderSeat(p, isTurn) {
    const soloBadge = p.cardCount === 1 ? `<div class="solo-badge-1">SOLO !</div>` : "";
    const fanCount = Math.min(5, Math.max(1, p.cardCount));
    const fanHtml = Array.from({ length: fanCount }, () => `<img class="solo-mini-back" src="/tv/tex/solo_card_back.jpg" alt="" />`).join("");
    return `
      <div class="solo-seat ${isTurn ? "active-turn" : ""}">
        ${soloBadge}
        <img class="solo-seat-av" src="${avatarSrc(p)}" alt="${p.name}" />
        <div class="solo-seat-info">
          <div class="solo-seat-name">${p.name}</div>
          <div class="solo-seat-cards">
            <div class="solo-mini-fan">${fanHtml}</div>
            <span>${p.cardCount} carte${p.cardCount > 1 ? "s" : ""}</span>
          </div>
        </div>
      </div>
    `;
  }

  function render(state) {
    if (!state || state.type !== "solo_state") return;

    $("solo-rule-pill").textContent = state.stackingEnabled ? "CUMUL +2/+4" : "CLASSIQUE";
    $("solo-status-banner").textContent = state.statusBanner || "";
    const pct = state.turnMaxSec > 0 ? Math.max(0, Math.min(100, (state.turnTimerSec / state.turnMaxSec) * 100)) : 100;
    $("solo-timer-fill").style.width = `${pct}%`;

    $("solo-dir-text").textContent = state.direction === 1 ? "HORAIRE" : "ANTI-HORAIRE";
    $("solo-dir-svg").style.transform = state.direction === 1 ? "scaleX(1)" : "scaleX(-1)";

    $("solo-draw-count").textContent = String(state.drawPileCount || 0);
    const stackBadge = $("solo-stack-badge");
    if (state.pendingDrawCount > 0) {
      stackBadge.textContent = `+${state.pendingDrawCount}`;
      stackBadge.classList.remove("hidden");
    } else {
      stackBadge.classList.add("hidden");
    }

    const activeClr = colorClass(state.activeColor);
    $("solo-neon-ring").className = `solo-neon-ring ${activeClr}`;
    $("solo-color-label").textContent = colorLabel(state.activeColor);

    const cardEl = $("solo-discard-card");
    const cName = (state.topCard?.color || "RUBY").toLowerCase();
    const vName = (state.topCard?.value || "N7").toLowerCase();
    const imgSrc = `/tv/tex/sc_${cName}_${vName}.jpg`;
    cardEl.className = `solo-card-lg glow-${activeClr}`;
    cardEl.innerHTML = `<img class="solo-card-img" src="${imgSrc}" alt="" />`;

    const players = state.players || [];
    const half = Math.ceil(players.length / 2);
    $("solo-players-top").innerHTML = players.slice(0, half).map((p) => renderSeat(p, p.id === state.currentTurnId)).join("");
    $("solo-players-bottom").innerHTML = players.slice(half).map((p) => renderSeat(p, p.id === state.currentTurnId)).join("");

    $("solo-gameover-overlay").classList.toggle("hidden", state.phase !== "GAME_OVER");
    if (state.phase === "GAME_OVER") {
      $("solo-go-title").textContent = `${state.winnerName || "Un joueur"} remporte la manche !`;
      const sorted = [...players].sort((a, b) => a.cardCount - b.cardCount);
      $("solo-go-ranking").innerHTML = sorted.map((p, i) => `<div class="solo-go-chip">#${i + 1} ${p.name} (${p.cardCount} cartes)</div>`).join("");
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
        if (data.type === "solo_state") render(data);
      } catch (_) {}
    };
  }

  connect();
})();
