(function () {
  const APP_VERSION = "5.9";
  let currentViewName = "LOGIN";
  let loadingViewName = null;
  let latestState = null;

  // Preserve legacy handlers so they run AFTER the view HTML is injected into #game-viewport
  if (typeof window.handleGameState === "function") {
    window._legacyHandleGameState = window.handleGameState;
  }
  if (typeof window.handleLobbyState === "function") {
    window._legacyHandleLobbyState = window.handleLobbyState;
  }
  if (typeof window.handleSoloState === "function") {
    window._legacyHandleSoloState = window.handleSoloState;
  }
  if (typeof window.handlePokerState === "function") {
    window._legacyHandlePokerState = window.handlePokerState;
  }
  if (typeof window.handleUndercoverState === "function") {
    window._legacyHandleUndercoverState = window.handleUndercoverState;
  }
  if (typeof window.handleCasseState === "function") {
    window._legacyHandleCasseState = window.handleCasseState;
  }
  if (typeof window.handleAperoState === "function") {
    window._legacyHandleAperoState = window.handleAperoState;
  }
  if (typeof window.handleSoifState === "function") {
    window._legacyHandleSoifState = window.handleSoifState;
  }

  async function switchView(targetView, state) {
    latestState = state;
    if (targetView !== "DRUNKOPOLY") {
      document.body.classList.remove("drunk-be-active");
    }
    if (targetView !== "POKER") {
      document.body.classList.remove("poker-saloon-mode");
    }
    document.body.classList.toggle("solo-neon-mode", targetView === "SOLO");
    document.body.classList.toggle("uc-noir-mode", targetView === "UNDERCOVER");
    document.body.classList.toggle("casse-heist-mode", targetView === "CASSE");
    document.body.classList.toggle("soif-full-mode", targetView === "SOIF");
    document.body.classList.toggle("blindtest-full-mode", targetView === "BLINDTEST");
    document.body.classList.toggle("sansgene-full-mode", targetView === "SANS_GENE");
    document.body.classList.toggle("picasso-full-mode", targetView === "PICASSO");
    document.body.classList.toggle("dixcord-full-mode", targetView === "DIX_CORD");
    document.body.classList.toggle("bancal-full-mode", targetView === "BANCAL");
    document.body.classList.toggle("mieux-avant-full-mode", targetView === "MIEUX_AVANT");
    if (targetView !== "BANCAL") {
      window.BancalUI?.stop?.();
    }
    const joinEl = document.getElementById("screen-join");
    const viewport = document.getElementById("game-viewport");
    if (!viewport) return;

    if (targetView === "LOGIN") {
      currentViewName = "LOGIN";
      viewport.innerHTML = "";
      viewport.classList.add("hidden");
      if (joinEl) {
        joinEl.classList.remove("hidden");
        joinEl.classList.add("active");
      }
      return;
    }

    if (currentViewName === targetView) {
      if (joinEl) {
        joinEl.classList.add("hidden");
        joinEl.classList.remove("active");
      }
      viewport.classList.remove("hidden");
      applyStateToView(targetView, latestState);
      return;
    }

    if (loadingViewName === targetView) {
      return;
    }

    loadingViewName = targetView;
    try {
      const resp = await fetch(`views/${targetView.toLowerCase()}.html?v=${APP_VERSION}`);
      if (!resp.ok) throw new Error(`HTTP ${resp.status}`);
      const html = await resp.text();
      if (loadingViewName !== targetView) return;
      if (joinEl) {
        joinEl.classList.add("hidden");
        joinEl.classList.remove("active");
      }
      viewport.classList.remove("hidden");
      viewport.innerHTML = html;
      viewport.querySelectorAll(".screen").forEach((s) => {
        s.classList.remove("hidden");
        s.classList.add("active");
      });
      currentViewName = targetView;
      loadingViewName = null;
      applyStateToView(targetView, latestState);
    } catch (err) {
      console.error("Failed to load view:", targetView, err);
      loadingViewName = null;
      setTimeout(() => {
        if (currentViewName !== targetView && latestState) switchView(targetView, latestState);
      }, 300);
    }
  }

  function applyStateToView(viewName, state) {
    if (!state) return;
    if (viewName === "LOBBY") {
      if (typeof window._legacyHandleLobbyState === "function") {
        window._legacyHandleLobbyState(state);
      }
      const gid = state.selectedGameId || "drunkopoly";
      document.getElementById("btn-select-drunkopoly")?.classList.toggle("selected", gid === "drunkopoly");
      document.getElementById("btn-select-poker")?.classList.toggle("selected", gid === "poker");
      document.getElementById("btn-select-undercover")?.classList.toggle("selected", gid === "undercover");
      document.getElementById("btn-select-solo")?.classList.toggle("selected", gid === "solo");
      document.getElementById("btn-select-casse-royal")?.classList.toggle("selected", gid === "casse_royal");
      document.getElementById("btn-select-soif")?.classList.toggle("selected", gid === "soif_de_pouvoir");
      document.getElementById("btn-select-blindtest")?.classList.toggle("selected", gid === "blindtest");
      document.getElementById("btn-select-sans-gene")?.classList.toggle("selected", gid === "sans_gene");
      document.getElementById("btn-select-picasso")?.classList.toggle("selected", gid === "picasso");
      document.getElementById("btn-select-dix-cord")?.classList.toggle("selected", gid === "dix_cord");
      document.getElementById("btn-select-bancal")?.classList.toggle("selected", gid === "bancal");
      document.getElementById("btn-select-mieux-avant")?.classList.toggle("selected", gid === "mieux_avant");
      const activeTile = document.querySelector(".mobile-game-tile.selected");
      if (activeTile && window._lastCenteredGameId !== gid) {
        window._lastCenteredGameId = gid;
        activeTile.scrollIntoView({ behavior: "auto", block: "nearest", inline: "center" });
      }
      const drunkBox = document.getElementById("drunk-config-box");
      if (drunkBox) drunkBox.classList.toggle("hidden", gid !== "drunkopoly");
      const drunkAlco = document.getElementById("drunk-toggle-alcootest");
      if (drunkAlco && typeof state.drunkAlcootest === "boolean") drunkAlco.checked = state.drunkAlcootest;
      const rulesToggleRow = document.getElementById("lobby-rules-toggle-row");
      if (rulesToggleRow) rulesToggleRow.classList.toggle("hidden", gid === "poker");
      const showRulesChk = document.getElementById("lobby-toggle-show-rules");
      if (showRulesChk && typeof state.showRulesOnStart === "boolean") showRulesChk.checked = state.showRulesOnStart;
      const soifBox = document.getElementById("soif-config-box");
      if (soifBox) soifBox.classList.toggle("hidden", gid !== "soif_de_pouvoir");
      const sMode = state.soifMode || "turbo";
      ["turbo", "vip_rush", "classic"].forEach((m) => {
        const b = document.getElementById(`btn-soif-mode-${m}`);
        if (b) b.className = `btn btn-small ${sMode === m ? "btn-primary" : "btn-outline"}`;
      });
      bindLobbyButtons();
      renderLobbyColorPicker(state);
      const GAME_MAX_PLAYERS = {
        drunkopoly: 6, soif_de_pouvoir: 6,
        solo: 8, casse_royal: 8, bancal: 8,
        dix_cord: 11,
        poker: 12, undercover: 12, blindtest: 12, sans_gene: 12, picasso: 12, mieux_avant: 12
      };
      const connectedCount = (state.players || []).filter((p) => p.connected !== false).length;
      const maxP = GAME_MAX_PLAYERS[gid] || 12;
      const startBtn = document.getElementById("btn-start-drunkopoly");
      let warnEl = document.getElementById("lobby-max-players-warn");
      if (!warnEl && startBtn && startBtn.parentElement) {
        warnEl = document.createElement("div");
        warnEl.id = "lobby-max-players-warn";
        warnEl.className = "hidden";
        warnEl.style.cssText = "margin-top:8px;padding:8px 10px;border-radius:10px;border:1px solid #f59e0b;background:rgba(245,158,11,0.16);color:#fde68a;font-size:12px;font-weight:700;text-align:center;";
        startBtn.parentElement.insertAdjacentElement("afterend", warnEl);
      }
      if (connectedCount > maxP) {
        if (startBtn) {
          startBtn.disabled = true;
          startBtn.textContent = "Trop de joueurs";
        }
        if (warnEl) {
          warnEl.textContent = `Trop de joueurs connectés (${connectedCount} / ${maxP} max pour ce jeu) — choisis un autre jeu ou retire des joueurs.`;
          warnEl.classList.remove("hidden");
        }
      } else {
        if (startBtn) {
          startBtn.disabled = false;
          startBtn.textContent = "Lancer !";
        }
        if (warnEl) {
          if (state.error) {
            warnEl.textContent = state.error;
            warnEl.classList.remove("hidden");
          } else {
            warnEl.classList.add("hidden");
          }
        }
      }
    } else if (viewName === "SOLO") {
      window.bindSoloControls?.();
      window.SoloUI?.update(state);
    } else if (viewName === "DRUNKOPOLY") {
      window.DrunkopolyUI?.update(state);
    } else if (viewName === "POKER") {
      window.bindPokerControls?.();
      window._legacyHandlePokerState?.(state);
    } else if (viewName === "UNDERCOVER") {
      window.bindUndercoverControls?.();
      window._legacyHandleUndercoverState?.(state);
    } else if (viewName === "CASSE") {
      window.bindCasseControls?.();
      window.CasseUI?.update(state);
    } else if (viewName === "APERO") {
      window._legacyHandleAperoState?.(state);
    } else if (viewName === "SOIF") {
      window._legacyHandleSoifState?.(state);
    } else if (viewName === "BLINDTEST") {
      window.bindBlindTestControls?.();
      window.BlindTestUI?.update(state);
    } else if (viewName === "SANS_GENE") {
      window.bindSansGeneControls?.();
      window.SansGeneUI?.update(state);
    } else if (viewName === "PICASSO") {
      window.bindPicassoControls?.();
      window.PicassoUI?.update(state);
    } else if (viewName === "DIX_CORD") {
      window.bindDixCordControls?.();
      window.DixCordUI?.update(state);
    } else if (viewName === "BANCAL") {
      window.bindBancalControls?.();
      window.BancalUI?.update(state);
    } else if (viewName === "MIEUX_AVANT") {
      window.bindMieuxAvantControls?.();
      window.MieuxAvantUI?.update(state);
    }
  }

  function bindLobbyButtons() {
    const addBot = document.getElementById("btn-add-bot");
    const remBot = document.getElementById("btn-remove-bot");
    const startBtn = document.getElementById("btn-start-drunkopoly");
    const btnDrunk = document.getElementById("btn-select-drunkopoly");
    const btnPoker = document.getElementById("btn-select-poker");
    const btnUc = document.getElementById("btn-select-undercover");
    const btnSolo = document.getElementById("btn-select-solo");
    const btnCasse = document.getElementById("btn-select-casse-royal");

    if (addBot && !addBot.dataset.bound) {
      addBot.dataset.bound = "1";
      addBot.onclick = () => send({ type: "add_bot" });
    }
    if (remBot && !remBot.dataset.bound) {
      remBot.dataset.bound = "1";
      remBot.onclick = () => send({ type: "remove_bot" });
    }
    if (startBtn && !startBtn.dataset.bound) {
      startBtn.dataset.bound = "1";
      startBtn.onclick = () => {
        const gid = (typeof currentSelectedGameId !== "undefined" && currentSelectedGameId) || window.currentSelectedGameId || "drunkopoly";
        send({ type: "start_game", gameId: gid });
      };
    }
    if (btnDrunk && !btnDrunk.dataset.bound) {
      btnDrunk.dataset.bound = "1";
      btnDrunk.onclick = () => send({ type: "select_game", gameId: "drunkopoly" });
    }
    if (btnPoker && !btnPoker.dataset.bound) {
      btnPoker.dataset.bound = "1";
      btnPoker.onclick = () => send({ type: "select_game", gameId: "poker" });
    }
    if (btnUc && !btnUc.dataset.bound) {
      btnUc.dataset.bound = "1";
      btnUc.onclick = () => send({ type: "select_game", gameId: "undercover" });
    }
    if (btnSolo && !btnSolo.dataset.bound) {
      btnSolo.dataset.bound = "1";
      btnSolo.onclick = () => send({ type: "select_game", gameId: "solo" });
    }
    if (btnCasse && !btnCasse.dataset.bound) {
      btnCasse.dataset.bound = "1";
      btnCasse.onclick = () => send({ type: "select_game", gameId: "casse_royal" });
    }
    const btnSoif = document.getElementById("btn-select-soif");
    if (btnSoif && !btnSoif.dataset.bound) {
      btnSoif.dataset.bound = "1";
      btnSoif.onclick = () => send({ type: "select_game", gameId: "soif_de_pouvoir" });
    }
    const btnBt = document.getElementById("btn-select-blindtest");
    if (btnBt && !btnBt.dataset.bound) {
      btnBt.dataset.bound = "1";
      btnBt.onclick = () => send({ type: "select_game", gameId: "blindtest" });
    }
    const btnSg = document.getElementById("btn-select-sans-gene");
    if (btnSg && !btnSg.dataset.bound) {
      btnSg.dataset.bound = "1";
      btnSg.onclick = () => send({ type: "select_game", gameId: "sans_gene" });
    }
    const btnPic = document.getElementById("btn-select-picasso");
    if (btnPic && !btnPic.dataset.bound) {
      btnPic.dataset.bound = "1";
      btnPic.onclick = () => send({ type: "select_game", gameId: "picasso" });
    }
    const btnDc = document.getElementById("btn-select-dix-cord");
    if (btnDc && !btnDc.dataset.bound) {
      btnDc.dataset.bound = "1";
      btnDc.onclick = () => send({ type: "select_game", gameId: "dix_cord" });
    }
    const btnBc = document.getElementById("btn-select-bancal");
    if (btnBc && !btnBc.dataset.bound) {
      btnBc.dataset.bound = "1";
      btnBc.onclick = () => send({ type: "select_game", gameId: "bancal" });
    }
    const btnMa = document.getElementById("btn-select-mieux-avant");
    if (btnMa && !btnMa.dataset.bound) {
      btnMa.dataset.bound = "1";
      btnMa.onclick = () => send({ type: "select_game", gameId: "mieux_avant" });
    }
    [1960, 1970, 1980, 1990, 2000, 2010].forEach((dec) => {
      const b = document.getElementById(`btn-ma-dec-${dec}`);
      if (b && !b.dataset.bound) {
        b.dataset.bound = "1";
        b.onclick = () => send({ type: "mieux_avant_config", maDecade: dec });
      }
    });
    [10, 15, 20].forEach((sec) => {
      const b = document.getElementById(`btn-ma-sec-${sec}`);
      if (b && !b.dataset.bound) {
        b.dataset.bound = "1";
        b.onclick = () => send({ type: "mieux_avant_config", maClipSeconds: sec });
      }
    });
    ["race30", "survival"].forEach((m) => {
      const b = document.getElementById(`btn-bc-mode-${m}`);
      if (b && !b.dataset.bound) {
        b.dataset.bound = "1";
        b.onclick = () => send({ type: "bancal_config", bancalMode: m });
      }
    });
    ["normal", "unstable"].forEach((d) => {
      const b = document.getElementById(`btn-bc-diff-${d}`);
      if (b && !b.dataset.bound) {
        b.dataset.bound = "1";
        b.onclick = () => send({ type: "bancal_config", bancalDifficulty: d });
      }
    });
    const btnBcAtk = document.getElementById("btn-bc-atk-on");
    if (btnBcAtk && !btnBcAtk.dataset.bound) {
      btnBcAtk.dataset.bound = "1";
      btnBcAtk.onclick = () => send({ type: "bancal_config", bancalAttacks: !(window.lastLobbyState && window.lastLobbyState.bancalAttacks) });
    }
    [3, 5, 7].forEach((r) => {
      const b = document.getElementById(`btn-dc-rounds-${r}`);
      if (b && !b.dataset.bound) {
        b.dataset.bound = "1";
        b.onclick = () => send({ type: "dix_cord_config", dixCordRounds: r });
      }
    });
    [0, 45, 60, 90].forEach((sec) => {
      const b = document.getElementById(`btn-dc-sec-${sec}`);
      if (b && !b.dataset.bound) {
        b.dataset.bound = "1";
        b.onclick = () => send({ type: "dix_cord_config", dixCordWriteSeconds: sec });
      }
    });
    [3, 4, 5].forEach((lv) => {
      const b = document.getElementById(`btn-dc-lives-${lv}`);
      if (b && !b.dataset.bound) {
        b.dataset.bound = "1";
        b.onclick = () => send({ type: "dix_cord_config", dixCordLives: lv });
      }
    });
    ["classique", "facile", "moyen", "difficile"].forEach((diff) => {
      const b = document.getElementById(`btn-pic-diff-${diff}`);
      if (b && !b.dataset.bound) {
        b.dataset.bound = "1";
        b.onclick = () => send({ type: "picasso_config", picassoDifficulty: diff });
      }
    });
    [30, 45, 60, 90, 120].forEach((sec) => {
      const b = document.getElementById(`btn-pic-sec-${sec}`);
      if (b && !b.dataset.bound) {
        b.dataset.bound = "1";
        b.onclick = () => send({ type: "picasso_config", picassoDrawSeconds: sec });
      }
    });
    [5, 7, 10].forEach((pts) => {
      const b = document.getElementById(`btn-sg-pts-${pts}`);
      if (b && !b.dataset.bound) {
        b.dataset.bound = "1";
        b.onclick = () => send({ type: "sans_gene_config", sgTargetScore: pts });
      }
    });
    ["famille", "adulte", "mixte"].forEach((mode) => {
      const b = document.getElementById(`btn-sg-mode-${mode}`);
      if (b && !b.dataset.bound) {
        b.dataset.bound = "1";
        b.onclick = () => send({ type: "sans_gene_config", sgMode: mode });
      }
    });
    const btnSgFreeOn = document.getElementById("btn-sg-free-on");
    if (btnSgFreeOn && !btnSgFreeOn.dataset.bound) {
      btnSgFreeOn.dataset.bound = "1";
      btnSgFreeOn.onclick = () => send({ type: "sans_gene_config", sgFreeCard: true });
    }
    const btnSgFreeOff = document.getElementById("btn-sg-free-off");
    if (btnSgFreeOff && !btnSgFreeOff.dataset.bound) {
      btnSgFreeOff.dataset.bound = "1";
      btnSgFreeOff.onclick = () => send({ type: "sans_gene_config", sgFreeCard: false });
    }
    ["turbo", "vip_rush", "classic"].forEach((m) => {
      const b = document.getElementById(`btn-soif-mode-${m}`);
      if (b && !b.dataset.bound) {
        b.dataset.bound = "1";
        b.onclick = () => send({ type: "select_soif_mode", soifMode: m });
      }
    });

    // Poker pre-game rules
    ["normal", "flash", "cash"].forEach((fmt) => {
      const b = document.getElementById(`btn-fmt-${fmt}`);
      if (b && !b.dataset.bound) {
        b.dataset.bound = "1";
        b.onclick = () => send({ type: "select_poker_format", format: fmt });
      }
    });
    [0, 20, 30, 45, 60].forEach((sec) => {
      const b = document.getElementById(`btn-tmr-${sec}`);
      if (b && !b.dataset.bound) {
        b.dataset.bound = "1";
        b.onclick = () => send({ type: "select_poker_timer", turnSeconds: sec });
      }
    });

    // Undercover pre-game rules
    const ucCountLbl = document.getElementById("uc-packs-count-label");
    const updateUcPackLabel = () => {
      if (!ucCountLbl) return;
      const n = document.querySelectorAll("#uc-packs-grid .uc-pack-chip.selected").length;
      ucCountLbl.textContent = window._ucSinglePackMode
        ? `Thème unique (${n} sélectionné — touche un thème)`
        : `Thèmes actifs (${n}/6)`;
    };
    const ucAllBtn = document.getElementById("btn-uc-packs-all");
    if (ucAllBtn && !ucAllBtn.dataset.bound) {
      ucAllBtn.dataset.bound = "1";
      ucAllBtn.onclick = () => {
        window._ucSinglePackMode = false;
        const singleBtn = document.getElementById("btn-uc-packs-single");
        if (singleBtn) singleBtn.className = "btn btn-outline btn-small";
        send({ type: "uc_config", packs: ["classique", "food", "pop", "voyage", "sport"] });
      };
    }
    const ucSingleBtn = document.getElementById("btn-uc-packs-single");
    if (ucSingleBtn && !ucSingleBtn.dataset.bound) {
      ucSingleBtn.dataset.bound = "1";
      ucSingleBtn.onclick = () => {
        window._ucSinglePackMode = !window._ucSinglePackMode;
        ucSingleBtn.className = `btn btn-small ${window._ucSinglePackMode ? "btn-primary" : "btn-outline"}`;
        updateUcPackLabel();
      };
    }
    updateUcPackLabel();
    document.querySelectorAll("#uc-packs-grid .uc-pack-chip").forEach((chip) => {
      if (!chip.dataset.bound) {
        chip.dataset.bound = "1";
        chip.onclick = () => {
          const p = chip.dataset.pack;
          if (window._ucSinglePackMode) {
            send({ type: "uc_config", packs: [p] });
            return;
          }
          const selected = Array.from(document.querySelectorAll("#uc-packs-grid .uc-pack-chip.selected"))
            .map((c) => c.dataset.pack);
          let next;
          if (selected.includes(p)) {
            if (selected.length <= 1) return;
            next = selected.filter((x) => x !== p);
          } else {
            next = [...selected, p];
          }
          send({ type: "uc_config", packs: next });
        };
      }
    });
    const ucMrWhite = document.getElementById("uc-toggle-mrwhite");
    if (ucMrWhite && !ucMrWhite.dataset.bound) {
      ucMrWhite.dataset.bound = "1";
      ucMrWhite.onchange = () => send({ type: "uc_config", mrWhite: ucMrWhite.checked });
    }
    const ucReset = document.getElementById("btn-uc-reset-words");
    if (ucReset && !ucReset.dataset.bound) {
      ucReset.dataset.bound = "1";
      ucReset.onclick = () => send({ type: "uc_reset_words" });
    }

    // Solo pre-game rules
    const soloStack = document.getElementById("solo-toggle-stacking");
    if (soloStack && !soloStack.dataset.bound) {
      soloStack.dataset.bound = "1";
      soloStack.onchange = () => send({ type: "solo_config", soloStacking: soloStack.checked });
    }
    const soloZeroSeven = document.getElementById("solo-toggle-zeroseven");
    if (soloZeroSeven && !soloZeroSeven.dataset.bound) {
      soloZeroSeven.dataset.bound = "1";
      soloZeroSeven.onchange = () => send({ type: "solo_config", soloZeroSeven: soloZeroSeven.checked });
    }

    // Casse Royal pre-game rules
    const casseApero = document.getElementById("casse-toggle-apero");
    if (casseApero && !casseApero.dataset.bound) {
      casseApero.dataset.bound = "1";
      casseApero.onchange = () => send({ type: "set_casse_apero", casseAperoMode: casseApero.checked });
    }

    // Drunkopoly pre-game rules
    const drunkAlco = document.getElementById("drunk-toggle-alcootest");
    if (drunkAlco && !drunkAlco.dataset.bound) {
      drunkAlco.dataset.bound = "1";
      drunkAlco.onchange = () => send({ type: "drunk_config", drunkAlcootest: drunkAlco.checked });
    }

    // Illustrated launch rules toggle
    const showRulesChk = document.getElementById("lobby-toggle-show-rules");
    if (showRulesChk && !showRulesChk.dataset.bound) {
      showRulesChk.dataset.bound = "1";
      showRulesChk.onchange = () => send({ type: "rules_config", showRulesOnStart: showRulesChk.checked });
    }
  }

  function renderLobbyColorPicker(state) {
    const el = document.getElementById("lobby-color-picker");
    if (!el || !state) return;
    const pid = (typeof myPlayerId !== "undefined" && myPlayerId) || window.myPlayerId;
    const players = state.players || [];
    const me = players.find((p) => p.id === pid);
    const palette = [
      { id: "RED", pawn: "red", fr: "Rouge", hex: "#e53935" },
      { id: "BLUE", pawn: "blue", fr: "Bleu", hex: "#1e88e5" },
      { id: "GREEN", pawn: "green", fr: "Vert", hex: "#43a047" },
      { id: "YELLOW", pawn: "yellow", fr: "Jaune", hex: "#fdd835" },
      { id: "PURPLE", pawn: "purple", fr: "Violet", hex: "#8e24aa" },
      { id: "WHITE", pawn: "white", fr: "Blanc", hex: "#f5f5f5" }
    ];
    el.innerHTML = palette.map((c) => {
      const taken = players.some((p) => p.color === c.id && p.id !== pid);
      const sel = me && me.color === c.id;
      return `<button type="button" class="color-dot pawn-swatch ${sel ? "selected" : ""} ${taken ? "taken" : ""}" data-color="${c.id}" style="--ring-col:${c.hex}" title="${c.fr}"><img src="/pawns/pawn_${c.pawn}_cam_0.webp" alt="${c.fr}" /></button>`;
    }).join("");
    el.querySelectorAll(".color-dot").forEach((b) => {
      b.onclick = () => {
        if (b.classList.contains("taken")) return;
        send({ type: "update_profile", color: b.dataset.color });
      };
    });
  }

  window.showScreen = function (id) {
    if (id === "screen-join") {
      switchView("LOGIN", latestState);
    } else if (id === "screen-lobby" && latestState && currentViewName !== "LOBBY") {
      switchView("LOBBY", latestState);
    }
  };

  window.handleLobbyState = function (data) {
    if (data && data.yourPlayerId) {
      window.myPlayerId = data.yourPlayerId;
      if (typeof myPlayerId !== "undefined") myPlayerId = data.yourPlayerId;
      try { localStorage.setItem("partytv_pid", data.yourPlayerId); } catch (_) {}
    }
    const pid = (typeof myPlayerId !== "undefined" && myPlayerId) || window.myPlayerId;
    const me = pid && data && Array.isArray(data.players) ? data.players.find((p) => p.id === pid) : null;
    if (!pid || !me) {
      if (typeof window._legacyHandleLobbyState === "function") {
        window._legacyHandleLobbyState(data);
      }
      switchView("LOGIN", data);
      return;
    }
    if (data.phase === "IN_GAME") {
      if (typeof window._legacyHandleLobbyState === "function") {
        window._legacyHandleLobbyState(data);
      }
      return;
    }
    if (typeof window.hideRulesModal === "function") {
      window.hideRulesModal();
    }
    if (typeof window._isEditingProfile === "function" && window._isEditingProfile()) {
      switchView("LOGIN", data);
      return;
    }
    switchView("LOBBY", data);
  };

  window.handleGameState = function (state) {
    switchView("DRUNKOPOLY", state);
  };

  window.handleSoloState = function (state) {
    switchView("SOLO", state);
  };

  window.handlePokerState = function (state) {
    switchView("POKER", state);
  };

  window.handleUndercoverState = function (state) {
    switchView("UNDERCOVER", state);
  };

  window.handleCasseState = function (state) {
    switchView("CASSE", state);
  };

  window.handleAperoState = function (state) {
    switchView("APERO", state);
  };

  window.handleSoifState = function (state) {
    switchView("SOIF", state);
  };

  window.handleBlindTestState = function (state) {
    switchView("BLINDTEST", state);
  };

  window.handleSansGeneState = function (state) {
    switchView("SANS_GENE", state);
  };

  window.handlePicassoState = function (state) {
    switchView("PICASSO", state);
  };

  window.handleDixCordState = function (state) {
    switchView("DIX_CORD", state);
  };

  window.handleBancalState = function (state) {
    switchView("BANCAL", state);
  };
  window.handleMieuxAvantState = function (state) {
    switchView("MIEUX_AVANT", state);
  };

  // Replay any state that arrived over WebSocket before js/app.js finished loading
  if (window.lastLobbyState && window.lastLobbyState.phase === "LOBBY") {
    window.handleLobbyState(window.lastLobbyState);
  } else if (window._lastPicassoState) {
    window.handlePicassoState(window._lastPicassoState);
  } else if (window._lastDixCordState) {
    window.handleDixCordState(window._lastDixCordState);
  } else if (window._lastBancalState) {
    window.handleBancalState(window._lastBancalState);
  }
})();
