(function () {
  let tvRulesState = null;
  let localBundle = null;
  let localPageIdx = 0;
  let isLocalOpen = false;

  function currentPid() {
    return (typeof myPlayerId !== "undefined" && myPlayerId) || window.myPlayerId || localStorage.getItem("partytv_pid");
  }

  function isHostUser() {
    const pid = currentPid();
    const st = window.lastLobbyState;
    if (!pid || !st || !Array.isArray(st.players)) return false;
    return st.players.some((p) => p.id === pid && p.isHost);
  }

  function esc(str) {
    return String(str || "")
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;");
  }

  function hexAlpha(hex, alpha) {
    const m = /^#?([a-f\d]{2})([a-f\d]{2})([a-f\d]{2})$/i.exec(String(hex || "").trim());
    if (!m) return `rgba(243,210,122,${alpha})`;
    return `rgba(${parseInt(m[1], 16)},${parseInt(m[2], 16)},${parseInt(m[3], 16)},${alpha})`;
  }

  function sendNav(action, pageIndex, gameId) {
    if (typeof window.send === "function") {
      window.send({
        type: "rules_nav",
        rulesNavAction: action,
        rulesPageIndex: typeof pageIndex === "number" ? pageIndex : undefined,
        rulesGameId: gameId || undefined
      });
    }
  }

  function getRoot() {
    return document.getElementById("rules-modal-root");
  }

  function hideRulesModal() {
    isLocalOpen = false;
    localBundle = null;
    const root = getRoot();
    if (root) {
      root.classList.add("hidden");
      root.innerHTML = "";
    }
  }

  function renderGameLogo(bundle) {
    const gid = bundle.gameId;
    if (gid === "solo") {
      return `<div class="rules-brand-plaque rules-brand-solo"><span>SO</span><span class="solo-pink">LO</span></div>`;
    }
    if (gid === "sans_gene") {
      return `<div class="rules-brand-plaque rules-brand-sg">SANS GÊNE</div>`;
    }
    if (gid === "casse_royal") {
      return `<div class="rules-brand-plaque rules-brand-casse">CASSE&nbsp;<span style="color:#ffd54f">ROYAL</span></div>`;
    }
    if (gid === "undercover") {
      return `<div class="rules-brand-plaque rules-brand-uc">UNDER<span style="color:#ff4d6d">COVER</span></div>`;
    }
    if (gid === "soif_de_pouvoir") {
      return `<div class="rules-brand-plaque rules-brand-soif">SOIF DE POUVOIR</div>`;
    }
    if (gid === "blindtest") {
      return `<div class="rules-brand-plaque rules-brand-bt">BLIND TEST</div>`;
    }
    if (gid === "drunkopoly") {
      return `<div class="rules-brand-plaque rules-brand-drunk">DRUNKOPOLY</div>`;
    }
    if (gid === "picasso") {
      return `<div class="rules-brand-plaque rules-brand-picasso"><span>PICASSO&nbsp;</span><span class="pic-pink">DE WISH</span></div>`;
    }
    if (gid === "dix_cord") {
      return `<img src="/tv/tex/logo_dix_cord_cutout.png" alt="Dix-Cord" style="height:26px;width:auto;display:block;filter:drop-shadow(0 0 8px rgba(56,189,248,0.4));" />`;
    }
    if (gid === "bancal") {
      return `<img src="/tv/tex/logo_bancal_cutout.png" alt="Bancal !" style="height:28px;width:auto;display:block;filter:drop-shadow(0 2px 4px rgba(0,0,0,0.45));" />`;
    }
    return `<span class="rules-game-pill">${esc(bundle.gameTitle)}</span>`;
  }

  function renderBespokeCard(a) {
    const col = a.badgeColor || "#f3d27a";
    if (a.kind === "uc_dossier") {
      return `
        <div class="rules-bespoke-box rules-bespoke-uc" style="border-color:${hexAlpha(col, 0.55)};">
          <span class="rules-bespoke-stamp">CONFIDENTIEL</span>
          <strong class="rules-bespoke-role" style="color:${esc(col)};">${esc(a.path)}</strong>
          <span class="rules-bespoke-hint">${esc(a.sublabel)}</span>
        </div>
      `;
    }
    if (a.kind === "sg_black" || a.kind === "sg_white") {
      const cls = a.kind === "sg_black" ? "rules-bespoke-sg-black" : "rules-bespoke-sg-white";
      return `
        <div class="rules-bespoke-box ${cls}">
          <span class="rules-sg-kicker">${a.kind === "sg_black" ? "CARTE NOIRE" : "CARTE BLANCHE"}</span>
          <strong class="rules-sg-quote">${esc(a.path).replace(/\n/g, " ")}</strong>
        </div>
      `;
    }
    if (a.kind === "sg_patron") {
      return `
        <div class="rules-bespoke-box rules-bespoke-sg-patron">
          <svg width="26" height="26" viewBox="0 0 24 24" fill="#f6dc86" aria-hidden="true"><path d="M3 18h18v2H3v-2zm0-2L2 7l5.5 4.5L12 4l4.5 7.5L22 7l-1 9H3z"/></svg>
          <strong style="color:#f6dc86;font-size:10.5px;">TIRÉ AU SORT</strong>
          <span style="color:#cbd5e1;font-size:9px;">Manche 1</span>
        </div>
      `;
    }
    if (a.kind === "bt_buzzer") {
      return `
        <div class="rules-bespoke-box rules-bespoke-bt-buzz">
          <div class="rules-buzz-circle">BUZZ</div>
          <span style="color:#00e5ff;font-size:9.5px;font-weight:800;">À TOUR DE RÔLE</span>
        </div>
      `;
    }
    if (a.kind === "dc_secret_plate") {
      return `
        <div class="rules-bespoke-box rules-bespoke-dc-plate">
          <span style="color:#cbd5e1;font-size:8.5px;font-weight:800;">CHIFFRE SECRET</span>
          <div class="rules-dc-gold-plate">${esc(a.path)}</div>
          <span style="color:#7dd3fc;font-size:8.5px;font-weight:800;">GARDE-LE CACHÉ !</span>
        </div>
      `;
    }
    if (a.kind === "dc_scale_range") {
      const cells = [
        [1,"#e11d48"],[2,"#f43f5e"],[3,"#c026d3"],[4,"#7c3aed"],[5,"#3b82f6"],
        [6,"#06b6d4"],[7,"#14b8a6"],[8,"#84cc16"],[9,"#f59e0b"],[10,"#facc15"]
      ].map(([n,c]) => `<span style="background:${c};${n>=9?"color:#1e1b4b":""}">${n}</span>`).join("");
      return `
        <div class="rules-bespoke-box rules-bespoke-dc-scale">
          <span style="color:#7dd3fc;font-size:8.5px;font-weight:800;">GRADUATION 1 → 10</span>
          <div class="rules-dc-mini-bar">${cells}</div>
          <div style="display:flex;justify-content:space-between;width:100%;font-size:8.5px;font-weight:800;">
            <span style="color:#fca5a5;">1 = PIRE</span><span style="color:#fde047;">10 = TOP</span>
          </div>
        </div>
      `;
    }
    if (a.kind === "dc_reveal_order") {
      return `
        <div class="rules-bespoke-box rules-bespoke-dc-order">
          <span style="color:#86efac;font-size:8.5px;font-weight:800;">ORDRE CROISSANT</span>
          <div class="rules-dc-cards-mini">
            <span>1<b>✓</b></span><span>3<b>✓</b></span><span>7<b>✓</b></span>
          </div>
        </div>
      `;
    }
    if (a.kind === "dc_lives_card") {
      return `
        <div class="rules-bespoke-box rules-bespoke-dc-lives">
          <span style="color:#fda4af;font-size:8.5px;font-weight:800;">FAUX ORDRE = -1 VIE</span>
          <div style="display:flex;gap:3px;align-items:center;">
            <svg width="13" height="13" viewBox="0 0 24 24" fill="#ef4444"><path d="M12 21s-7.5-4.8-9.6-9.1C.8 8.6 2.7 5 6.4 5c2.1 0 3.7 1.1 5.6 3.1C13.9 6.1 15.5 5 17.6 5c3.7 0 5.6 3.6 4 6.9C19.5 16.2 12 21 12 21z"/></svg>
            <svg width="13" height="13" viewBox="0 0 24 24" fill="#ef4444"><path d="M12 21s-7.5-4.8-9.6-9.1C.8 8.6 2.7 5 6.4 5c2.1 0 3.7 1.1 5.6 3.1C13.9 6.1 15.5 5 17.6 5c3.7 0 5.6 3.6 4 6.9C19.5 16.2 12 21 12 21z"/></svg>
            <svg width="13" height="13" viewBox="0 0 24 24" fill="#ef4444"><path d="M12 21s-7.5-4.8-9.6-9.1C.8 8.6 2.7 5 6.4 5c2.1 0 3.7 1.1 5.6 3.1C13.9 6.1 15.5 5 17.6 5c3.7 0 5.6 3.6 4 6.9C19.5 16.2 12 21 12 21z"/></svg>
            <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="#94a3b8" stroke-width="2"><path d="M12 21s-7.5-4.8-9.6-9.1C.8 8.6 2.7 5 6.4 5c2.1 0 3.7 1.1 5.6 3.1C13.9 6.1 15.5 5 17.6 5c3.7 0 5.6 3.6 4 6.9C19.5 16.2 12 21 12 21z"/><line x1="12" y1="8" x2="10" y2="15"/></svg>
          </div>
          <span class="rules-dc-pill-err">7 → 5 = -1 CŒUR</span>
        </div>
      `;
    }
    return null;
  }

  const preloadedUrls = new Set();
  function preloadBundleImages(bundle) {
    if (!bundle || !Array.isArray(bundle.pages)) return;
    bundle.pages.forEach((p) => {
      (p.assets || []).forEach((a) => {
        [a.path, a.secondaryPath].forEach((raw) => {
          if (!raw) return;
          const src = raw.startsWith("/") ? raw : `/${raw}`;
          if (preloadedUrls.has(src)) return;
          preloadedUrls.add(src);
          const im = new Image();
          im.src = src;
        });
      });
    });
  }

  function render() {
    const root = getRoot();
    if (!root) return;

    const tvSynced = !!(tvRulesState && tvRulesState.activeOnTv && tvRulesState.bundle);
    const activeBundle = isLocalOpen ? localBundle : (tvSynced ? tvRulesState.bundle : null);
    if (!activeBundle || !Array.isArray(activeBundle.pages) || activeBundle.pages.length === 0) {
      root.classList.add("hidden");
      root.innerHTML = "";
      return;
    }
    preloadBundleImages(activeBundle);

    const pages = activeBundle.pages;
    const rawIdx = isLocalOpen ? localPageIdx : (tvRulesState.pageIndex || 0);
    const idx = Math.max(0, Math.min(pages.length - 1, rawIdx));
    const page = pages[idx];
    const isLast = idx >= pages.length - 1;
    const host = isHostUser();
    const blockingStart = !!(tvSynced && tvRulesState.blockingStart);

    const assetsList = (page.assets || []).slice(0, 4);
    const assetsCls = assetsList.length >= 4 ? "rules-assets-row cols-4" : "rules-assets-row";
    const assetsHtml = assetsList.map((a) => {
      const col = a.badgeColor || activeBundle.accentHex || "#f3d27a";
      const bespoke = renderBespokeCard(a);
      if (bespoke) {
        return `
          <div class="rules-asset-card kind-bespoke" style="border-color:${hexAlpha(col, 0.52)};">
            ${bespoke}
            <div class="rules-asset-label" style="color:${esc(col)};margin-top:5px;">${esc(a.label)}</div>
          </div>
        `;
      }
      const src = a.path.startsWith("/") ? a.path : `/${a.path}`;
      let mediaHtml = `<img src="${esc(src)}" alt="${esc(a.label)}" />`;
      if (a.kind === "double_die") {
        const src2 = a.secondaryPath ? (a.secondaryPath.startsWith("/") ? a.secondaryPath : `/${a.secondaryPath}`) : src;
        mediaHtml = `<div class="rules-double-die-pair"><img src="${esc(src)}" alt="${esc(a.label)}" /><img src="${esc(src2)}" alt="" /></div>`;
      }
      return `
        <div class="rules-asset-card kind-${esc(a.kind || "card")}" style="border-color:${hexAlpha(col, 0.55)};">
          <div class="rules-asset-img-wrap">
            ${mediaHtml}
          </div>
          <div class="rules-asset-text">
            <div class="rules-asset-label" style="color:${esc(col)};">${esc(a.label)}</div>
            ${a.sublabel ? `<div class="rules-asset-sub">${esc(a.sublabel)}</div>` : ""}
          </div>
        </div>
      `;
    }).join("");

    const stepsHtml = (page.steps || []).map((s) => {
      const col = s.accentHex || activeBundle.accentHex || "#f3d27a";
      return `
        <div class="rules-step-item" style="border-color:${hexAlpha(col, 0.42)};">
          <span class="rules-step-badge" style="color:${esc(col)};background:${hexAlpha(col, 0.16)};border:1px solid ${hexAlpha(col, 0.55)};">${esc(s.badge)}</span>
          <div class="rules-step-title">${esc(s.title)}</div>
          <div class="rules-step-body">${esc(s.body)}</div>
        </div>
      `;
    }).join("");

    const dotsHtml = pages.length > 1 ? `
      <div class="rules-dots">
        ${pages.map((_, i) => `<button type="button" class="rules-dot ${i === idx ? "active" : ""}" data-rules-dot="${i}" aria-label="Page ${i + 1}"></button>`).join("")}
      </div>
    ` : "";

    let navButtonsHtml = "";
    if (!isLocalOpen && tvSynced && host) {
      navButtonsHtml = `
        <div class="rules-nav-row">
          ${idx > 0
            ? `<button id="btn-rules-prev" class="rules-btn-sec" type="button">Précédent</button>`
            : (blockingStart ? `<button id="btn-rules-skip" class="rules-btn-sec" type="button">Passer</button>` : `<button id="btn-rules-skip" class="rules-btn-sec" type="button">Fermer</button>`)}
          <button id="btn-rules-next" class="rules-btn-pri" type="button">${isLast ? (blockingStart ? "Commencer\u00A0!" : "Fermer sur la TV") : "Suivant"}</button>
        </div>
        ${idx > 0 && !isLast && blockingStart ? `<button id="btn-rules-skip-all" class="rules-btn-tv" type="button">Passer les règles et démarrer</button>` : ""}
      `;
    } else {
      navButtonsHtml = `
        <div class="rules-nav-row">
          ${idx > 0
            ? `<button id="btn-rules-prev" class="rules-btn-sec" type="button">Précédent</button>`
            : `<button id="btn-rules-close" class="rules-btn-sec" type="button">Fermer</button>`}
          ${!isLast
            ? `<button id="btn-rules-next" class="rules-btn-pri" type="button">Suivant</button>`
            : `<button id="btn-rules-close" class="rules-btn-pri" type="button">C'est compris\u00A0!</button>`}
        </div>
        ${isLocalOpen && host ? `<button id="btn-rules-project-tv" class="rules-btn-tv" type="button">Afficher ces règles sur la TV (Pause)</button>` : ""}
      `;
    }

    root.innerHTML = `
      <div class="rules-sheet" data-theme="${esc(activeBundle.themeStyle || "solo")}">
        <div class="rules-sheet-head">
          <div class="rules-head-left">
            ${renderGameLogo(activeBundle)}
            <span class="rules-kicker">${esc(page.kicker)}</span>
          </div>
          ${tvSynced && !isLocalOpen
            ? `<span class="rules-tv-sync-pill">AFFICHÉ SUR LA TV</span>`
            : `<button id="btn-rules-x" class="rules-close-x" type="button" aria-label="Fermer">✕</button>`}
        </div>
        <div class="rules-body-wrap" id="rules-body-wrap">
          <div class="rules-sheet-body" id="rules-sheet-body">
            <h3 class="rules-headline">${esc(page.headline)}</h3>
            <p class="rules-summary">${esc(page.summary)}</p>
            ${assetsHtml ? `<div class="${assetsCls}">${assetsHtml}</div>` : ""}
            ${stepsHtml ? `<div class="rules-steps-list">${stepsHtml}</div>` : ""}
            ${page.footerTip ? `<div class="rules-tip-box"><span class="rules-tip-dot"></span><span>${esc(page.footerTip)}</span></div>` : ""}
          </div>
          <div class="rules-scroll-fade" aria-hidden="true"></div>
        </div>
        <div class="rules-sheet-foot">
          ${dotsHtml}
          ${navButtonsHtml}
        </div>
      </div>
    `;
    root.classList.remove("hidden");

    const bodyWrap = document.getElementById("rules-body-wrap");
    const sheetBody = document.getElementById("rules-sheet-body");
    if (bodyWrap && sheetBody) {
      const updateFade = () => {
        const more = sheetBody.scrollHeight > sheetBody.clientHeight + 6 &&
          (sheetBody.scrollTop + sheetBody.clientHeight < sheetBody.scrollHeight - 8);
        bodyWrap.classList.toggle("can-scroll-more", more);
      };
      sheetBody.addEventListener("scroll", updateFade, { passive: true });
      requestAnimationFrame(updateFade);
    }

    const prevBtn = document.getElementById("btn-rules-prev");
    const nextBtn = document.getElementById("btn-rules-next");
    const skipBtn = document.getElementById("btn-rules-skip");
    const skipAllBtn = document.getElementById("btn-rules-skip-all");
    const closeBtn = document.getElementById("btn-rules-close");
    const closeX = document.getElementById("btn-rules-x");
    const projTv = document.getElementById("btn-rules-project-tv");

    if (!isLocalOpen && tvSynced && host) {
      if (prevBtn) prevBtn.onclick = () => sendNav("prev");
      if (nextBtn) nextBtn.onclick = () => sendNav("next");
      if (skipBtn) skipBtn.onclick = () => sendNav(blockingStart ? "skip" : "close_tv");
      if (skipAllBtn) skipAllBtn.onclick = () => sendNav("skip");
      root.querySelectorAll("[data-rules-dot]").forEach((dot) => {
        dot.onclick = () => sendNav("set_page", parseInt(dot.dataset.rulesDot, 10));
      });
    } else {
      if (prevBtn) prevBtn.onclick = () => { localPageIdx = Math.max(0, idx - 1); isLocalOpen = true; localBundle = activeBundle; render(); };
      if (nextBtn) nextBtn.onclick = () => { localPageIdx = Math.min(pages.length - 1, idx + 1); isLocalOpen = true; localBundle = activeBundle; render(); };
      if (closeBtn) closeBtn.onclick = hideRulesModal;
      if (closeX) closeX.onclick = hideRulesModal;
      root.querySelectorAll("[data-rules-dot]").forEach((dot) => {
        dot.onclick = () => {
          localPageIdx = parseInt(dot.dataset.rulesDot, 10) || 0;
          isLocalOpen = true;
          localBundle = activeBundle;
          render();
        };
      });
      if (projTv) {
        projTv.onclick = () => {
          const gId = activeBundle.gameId;
          isLocalOpen = false;
          sendNav("open_tv", idx, gId);
        };
      }
    }
  }

  async function openLocalRules(gameId) {
    try {
      const url = gameId ? `/api/rules/bundle?gameId=${encodeURIComponent(gameId)}` : "/api/rules/bundle";
      const resp = await fetch(url);
      if (!resp.ok) return;
      const data = await resp.json();
      if (!data || data.type === "none" || !Array.isArray(data.pages) || data.pages.length === 0) return;
      localBundle = data;
      localPageIdx = 0;
      isLocalOpen = true;
      render();
    } catch (_) {}
  }

  window.handleRulesState = function (st) {
    tvRulesState = st;
    if (st && st.activeOnTv && st.bundle) {
      isLocalOpen = false;
      localPageIdx = st.pageIndex || 0;
      render();
    } else if (!isLocalOpen) {
      hideRulesModal();
    }
  };

  window.openLocalRules = openLocalRules;
  window.hideRulesModal = hideRulesModal;

  document.addEventListener("click", (ev) => {
    const btn = ev.target && ev.target.closest ? ev.target.closest("[data-rules-game]") : null;
    if (btn) {
      ev.preventDefault();
      openLocalRules(btn.getAttribute("data-rules-game"));
    }
  });
})();
