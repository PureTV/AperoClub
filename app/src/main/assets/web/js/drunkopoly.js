(function () {
  const COLOR_MAP = {
    RED: { name: "red", hex: "#EB5757", fr: "Rouge" },
    BLUE: { name: "blue", hex: "#2F80ED", fr: "Bleu" },
    GREEN: { name: "green", hex: "#27AE60", fr: "Vert" },
    YELLOW: { name: "yellow", hex: "#F2C94C", fr: "Jaune" },
    PURPLE: { name: "purple", hex: "#9B51E0", fr: "Violet" },
    WHITE: { name: "white", hex: "#E0E0E0", fr: "Blanc" }
  };

  function bindOnce() {
    // Preload figure sprites so first card flip renders instantly
    ["char_valet.png", "char_dame.png", "char_roi.png", "char_joker.png"].forEach((f) => {
      const img = new Image();
      img.src = `/cards_kit/sprites/${f}`;
    });

    const bind = (id, fn) => {
      const el = document.getElementById(id);
      if (el && !el.dataset.bound) {
        el.dataset.bound = "1";
        el.onclick = fn;
      }
    };

    const doRoll = () => {
      if (typeof vibe === "function") vibe([30, 35, 30]);
      document.getElementById("be-dice-img")?.classList.add("rolling");
      if (typeof send === "function") send({ type: "game_action", action: "roll_dice" });
    };

    bind("be-btn-roll", doRoll);
    bind("be-dice-medallion", doRoll);
    bind("be-btn-validate", () => {
      if (typeof vibe === "function") vibe(40);
      if (typeof send === "function") send({ type: "game_action", action: "validate" });
    });
    let currentCardStep = 0;
    const advanceCardStep = () => {
      if (!window._isMyDrunkTurn) return;
      if (currentCardStep === 0) {
        if (typeof vibe === "function") vibe([25, 35]);
        if (typeof send === "function") send({ type: "game_action", action: "CARD_REVEALED" });
      } else if (currentCardStep === 1) {
        if (typeof vibe === "function") vibe([25, 35]);
        if (typeof send === "function") send({ type: "game_action", action: "CARD_RULE_SHOWN" });
      }
    };
    bind("be-flip-scene", advanceCardStep);
    bind("be-btn-flip", () => {
      if (typeof vibe === "function") vibe([25, 35]);
      if (typeof send === "function") send({ type: "game_action", action: "CARD_REVEALED" });
    });
    bind("be-btn-rule", () => {
      if (typeof vibe === "function") vibe([25, 35]);
      if (typeof send === "function") send({ type: "game_action", action: "CARD_RULE_SHOWN" });
    });
    window._setDrunkCardStep = (s) => { currentCardStep = s; };
    bind("be-btn-card-ok", () => {
      if (typeof vibe === "function") vibe(30);
      if (typeof send === "function") send({ type: "game_action", action: "validate" });
    });
    bind("be-btn-new-game", () => {
      if (typeof send === "function") send({ type: "game_action", action: "new_game" });
    });
    bind("be-btn-next-round", () => {
      if (typeof send === "function") send({ type: "game_action", action: "next_round" });
    });
    bind("be-btn-round-end-lobby", () => {
      if (typeof send === "function") send({ type: "return_lobby" });
    });
    bind("be-btn-mute", () => {
      if (typeof send === "function") send({ type: "toggle_mute" });
    });
    let skipConfirmArmed = false;
    bind("be-btn-skip-turn", () => {
      const btn = document.getElementById("be-btn-skip-turn");
      if (!skipConfirmArmed) {
        skipConfirmArmed = true;
        if (btn) btn.textContent = "Confirmer ?";
        setTimeout(() => { skipConfirmArmed = false; if (btn) btn.textContent = "Passer tour"; }, 3000);
        return;
      }
      skipConfirmArmed = false;
      if (btn) btn.textContent = "Passer tour";
      if (typeof send === "function") send({ type: "game_action", action: "skip_turn" });
    });
    let quitConfirmArmed = false;
    bind("be-btn-quit", () => {
      const btn = document.getElementById("be-btn-quit");
      if (!quitConfirmArmed) {
        quitConfirmArmed = true;
        if (btn) btn.style.borderColor = "#ef4444";
        setTimeout(() => { quitConfirmArmed = false; if (btn) btn.style.borderColor = ""; }, 3000);
        return;
      }
      quitConfirmArmed = false;
      if (typeof send === "function") send({ type: "return_lobby" });
    });
  }

  function escHtml(str) {
    return String(str ?? "").replace(/[&<>"']/g, (m) => ({
      "&": "&amp;", "<": "&lt;", ">": "&gt;", "\"": "&quot;", "'": "&#39;"
    }[m]));
  }

  function showStage(id) {
    ["be-state-roll", "be-state-action", "be-state-card", "be-state-choice", "be-state-wait", "be-state-round-end", "be-state-pause"].forEach((s) => {
      const el = document.getElementById(s);
      if (el) el.classList.toggle("hidden", s !== id);
    });
  }

  function showCtas(visibleIds) {
    ["be-btn-roll", "be-btn-validate", "be-btn-flip", "be-btn-rule", "be-btn-card-ok", "be-btn-new-game", "be-btn-next-round", "be-btn-round-end-lobby"].forEach((id) => {
      const el = document.getElementById(id);
      if (el) el.classList.toggle("hidden", !visibleIds.includes(id));
    });
  }

  const SVG_NO_DRINK = `<svg width="56" height="56" viewBox="0 0 24 24" fill="none" stroke="#34D399" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"><path d="M8 22h8"/><path d="M12 15v7"/><path d="M5 3h14l-1.5 8.5a5.5 5.5 0 0 1-11 0L5 3z"/><line x1="3" y1="3" x2="21" y2="21" stroke="#34D399" stroke-width="1.7"/></svg>`;
  const SVG_DRINK = `<svg width="56" height="56" viewBox="0 0 24 24" fill="none" stroke="#E6C26E" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"><path d="M8 22h8"/><path d="M12 15v7"/><path d="M5 3h14l-1.5 8.5a5.5 5.5 0 0 1-11 0L5 3z"/></svg>`;
  const SVG_MOVE = `<svg width="56" height="56" viewBox="0 0 24 24" fill="none" stroke="#E6C26E" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"><polyline points="9 14 4 9 9 4"/><path d="M20 20v-7a4 4 0 0 0-4-4H4"/></svg>`;

  window.DrunkopolyUI = {
    update(state) {
      document.body.classList.add("drunk-be-active");
      bindOnce();
      const myId = typeof myPlayerId !== "undefined" ? myPlayerId : window.myPlayerId;
      const players = state.players || [];
      const me = players.find((p) => p.player.id === myId);
      const current = players[state.currentTurnIndex || 0];
      const isMyTurn = !!(me && current && me.player.id === current.player.id);
      window._isMyDrunkTurn = isMyTurn;

      // Player Cartouche (Zone B)
      if (me) {
        const col = COLOR_MAP[me.player.color] || COLOR_MAP.RED;
        const nameEl = document.getElementById("be-player-name");
        const dotEl = document.getElementById("be-player-dot");
        const avWrapEl = document.getElementById("be-player-av-wrap");
        const subEl = document.getElementById("be-player-sub");
        const pawnEl = document.getElementById("be-pawn-sprite");
        const selfieEl = document.getElementById("be-pawn-selfie");
        if (nameEl) nameEl.textContent = me.player.name;
        if (dotEl) {
          dotEl.style.background = col.hex;
          dotEl.style.color = col.hex;
        }
        if (avWrapEl) avWrapEl.style.borderColor = col.hex;
        if (subEl) {
          const sips = me.drinksCount || 0;
          const sipLabel = sips <= 1 ? `${sips} gorgée` : `${sips} gorgées`;
          const aaTxt = me.aaTurnsLeft > 0 ? " • AA" : "";
          const curseTxt = me.curseTurnsLeft > 0 ? ` • Malédiction (${me.curseTurnsLeft})` : "";
          subEl.textContent = `Case ${me.position} • ${sipLabel}${aaTxt}${curseTxt}`;
        }
        const bacPill = document.getElementById("be-alcootest-pill");
        if (bacPill) {
          const showBac = !!state.alcootestMode;
          bacPill.classList.toggle("hidden", !showBac);
          if (showBac) {
            const bac = Number(me.bacLevel || 0);
            const bacFmt = (Math.round((bac + 1e-6) * 100) / 100).toFixed(2).replace(".", ",");
            bacPill.textContent = `${bacFmt} g/L`;
            bacPill.classList.toggle("is-warn", bac >= 0.6 && bac < 1.2);
            bacPill.classList.toggle("is-high", bac >= 1.2);
          }
        }
        const quitBtn = document.getElementById("be-btn-quit");
        if (quitBtn) quitBtn.classList.toggle("hidden", !me.player.isHost);
        const skipBtn = document.getElementById("be-btn-skip-turn");
        if (skipBtn) skipBtn.classList.toggle("hidden", !(me.player.isHost && !isMyTurn && state.phase !== "ROUND_END" && state.phase !== "CARD_FLIP"));
        const muteBtn = document.getElementById("be-btn-mute");
        if (muteBtn) {
          muteBtn.classList.toggle("hidden", !me.player.isHost);
          const isOn = state.sfxEnabled !== false || state.musicEnabled !== false;
          muteBtn.title = isOn ? "Son activé (couper)" : "Son coupé (activer)";
          muteBtn.innerHTML = isOn
            ? `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><polygon points="11 5 6 9 2 9 2 15 6 15 11 19 11 5"/><path d="M15.54 8.46a5 5 0 0 1 0 7.07"/><path d="M19.07 4.93a10 10 0 0 1 0 14.14"/></svg>`
            : `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#EF4444" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><polygon points="11 5 6 9 2 9 2 15 6 15 11 19 11 5"/><line x1="23" y1="9" x2="17" y2="15"/><line x1="17" y1="9" x2="23" y2="15"/></svg>`;
        }
        const footerPos = document.getElementById("be-footer-pos");
        if (footerPos) {
          let tileFull = "";
          if (state.phase === "CHOICE_REQUIRED") {
            tileFull = isMyTurn ? "Fais ton choix" : "Choix en cours";
          } else if (state.phase === "CARD_FLIP") {
            tileFull = "Carte tirée";
          } else if (state.currentTile && state.currentTile.index === me.position) {
            const t = (state.currentTile.title || "").trim();
            const sub = (state.currentTile.subtitle || "").trim();
            if (!sub || t.toLowerCase().includes(sub.toLowerCase())) {
              tileFull = t;
            } else {
              const lowerSub = sub.toLowerCase();
              tileFull = /^(ne\s|boit\b|boivent\b|bois\b)/.test(lowerSub) ? `${t} ${sub}` : `${t} — ${sub}`;
            }
          }
          footerPos.textContent = tileFull ? `Case ${me.position} • ${tileFull}` : `Case ${me.position}`;
        }
        if (pawnEl) pawnEl.src = `/pawns/pawn_${col.name}_cam_0.webp`;
        if (selfieEl) {
          selfieEl.src = me.player.selfieBase64 || `/tv/tex/${me.player.avatar || "avatar_1"}.jpg`;
        }
      }

      const turnPill = document.getElementById("be-turn-pill");
      if (turnPill) {
        if (state.phase === "ROUND_END") {
          turnPill.textContent = "MANCHE TERMINÉE";
          turnPill.classList.add("my-turn");
        } else {
          turnPill.textContent = isMyTurn ? "C'EST TON TOUR" : `TOUR DE ${current ? current.player.name.toUpperCase() : "..."}`;
          turnPill.classList.toggle("my-turn", isMyTurn);
        }
      }

      const diceImg = document.getElementById("be-dice-img");
      if (diceImg) {
        const spriteFace = Math.min(6, Math.max(1, state.lastDiceRoll || 1));
        diceImg.src = `/tv/tex/die_3d_${spriteFace}.png`;
        if (state.phase !== "ROLLING_DICE") diceImg.classList.remove("rolling");
      }

      // Master -> Slave punish button
      const mySlave = players.find((p) => p.slaveMasterId && p.slaveMasterId === myId);
      const slavePanel = document.getElementById("be-slave-panel");
      if (slavePanel) {
        slavePanel.classList.toggle("hidden", !mySlave);
        if (mySlave) {
          const lbl = document.getElementById("be-slave-label");
          const btn = document.getElementById("be-btn-slave-punish");
          if (lbl) lbl.textContent = `Ton esclave : ${mySlave.player.name}`;
          if (btn) {
            btn.textContent = `REFUS D'ORDRE (${mySlave.player.name.toUpperCase()}) : +4 GORGÉES`;
            btn.onclick = () => {
              if (typeof vibe === "function") vibe([40, 30, 40]);
              if (typeof send === "function") send({ type: "game_action", action: "slave_punish", choice: mySlave.player.id });
            };
          }
        }
      }

      // Central Interactive Stage
      const myVal = (state.validations || []).find((v) => v.playerId === myId && !v.validated);

      if (state.isPaused) {
        showStage("be-state-pause");
        showCtas([]);
        const disc = players.filter((p) => !p.player.isBot && !p.player.connected && p.player.id !== myId);
        const msgEl = document.getElementById("be-pause-msg");
        const actEl = document.getElementById("be-pause-actions");
        if (msgEl) {
          const names = (state.disconnectedPlayers && state.disconnectedPlayers.length)
            ? state.disconnectedPlayers.join(", ")
            : disc.map((p) => p.player.name).join(", ");
          msgEl.textContent = `En attente de reconnexion : ${names || "Joueur"}`;
        }
        if (actEl) {
          actEl.innerHTML = "";
          if (me && me.player.isHost) {
            disc.forEach((p) => {
              const b = document.createElement("button");
              b.type = "button";
              b.className = "drunk-be-btn-gold";
              b.textContent = `DISQUALIFIER ${p.player.name.toUpperCase()}`;
              let armed = false;
              b.onclick = () => {
                if (!armed) {
                  armed = true;
                  b.textContent = `CONFIRMER (${p.player.name.toUpperCase()}) ?`;
                  setTimeout(() => {
                    armed = false;
                    b.textContent = `DISQUALIFIER ${p.player.name.toUpperCase()}`;
                  }, 3000);
                  return;
                }
                armed = false;
                if (typeof send === "function") send({ type: "disqualify_player", choice: p.player.id });
              };
              actEl.appendChild(b);
            });
          }
        }
      } else if (state.phase === "ROUND_END") {
        showStage("be-state-round-end");
        const isHost = !!(me && me.player.isHost);
        showCtas(isHost ? ["be-btn-new-game", "be-btn-next-round", "be-btn-round-end-lobby"] : []);
        const rankEl = document.getElementById("be-round-ranking");
        if (rankEl) {
          const sorted = [...players].sort((a, b) => (b.drinksCount || 0) - (a.drinksCount || 0));
          rankEl.innerHTML = sorted.map((p, i) => {
            const col = COLOR_MAP[p.player.color] || COLOR_MAP.RED;
            const sips = p.drinksCount || 0;
            const safeName = escHtml(p.player.name);
            const avSrc = p.player.selfieBase64 || `/tv/tex/${p.player.avatar || "avatar_1"}.jpg`;
            const rankClass = i === 0 ? " leader" : (i === 1 ? " silver" : (i === 2 ? " bronze" : ""));
            const bacVal = (Math.round((Number(p.bacLevel || 0) + 1e-6) * 100) / 100).toFixed(2).replace(".", ",");
            const bacHtml = state.alcootestMode ? `<span class="drunk-be-rank-bac">${bacVal} g/L</span>` : "";
            return `<div class="drunk-be-rank-row${rankClass}"><div class="drunk-be-rank-left"><span class="drunk-be-rank-num">#${i + 1}</span><img class="drunk-be-rank-av" src="${avSrc}" style="border-color:${col.hex}" alt="" /><div style="min-width:0;text-align:left"><div style="font-weight:800;color:#fff;white-space:nowrap;overflow:hidden;text-overflow:ellipsis">${safeName}</div>${bacHtml}</div></div><strong>${sips} ${sips <= 1 ? "gorgée" : "gorgées"}</strong></div>`;
          }).join("");
        }
      } else if ((state.phase === "WAITING_FOR_ROLL" || state.phase === "ROLLING_DICE") && isMyTurn) {
        showStage("be-state-roll");
        showCtas(["be-btn-roll"]);
      } else if (state.phase === "CARD_FLIP" && state.drawnCard) {
        showStage("be-state-card");
        const cardCaseBadge = document.getElementById("be-card-case-badge");
        if (cardCaseBadge) {
          const posIdx = state.currentTile ? state.currentTile.index : (current ? current.position : 0);
          cardCaseBadge.textContent = `CARTES • CASE ${posIdx}`;
        }
        const suitMap = { HEARTS: "coeur", DIAMONDS: "carreau", CLUBS: "trefle", SPADES: "pique" };
        const rawRank = String(state.drawnCard.rank || "A").toUpperCase();
        const rankMap = { J: "V", Q: "D", K: "R", V: "V", D: "D", R: "R", A: "A", JOKER: "J" };
        const normRank = rankMap[rawRank] || rawRank;
        const rankFile = `rank_${normRank}.png`;
        const suitFile = `suit_${suitMap[state.drawnCard.suit] || "pique"}.png`;
        const charMap = { V: "char_valet.png", D: "char_dame.png", R: "char_roi.png", J: "char_joker.png" };
        const charFile = charMap[normRank] || null;

        const rEl = document.getElementById("be-card-rank");
        const csEl = document.getElementById("be-card-corner-suit");
        const rBrEl = document.getElementById("be-card-rank-br");
        const csBrEl = document.getElementById("be-card-corner-suit-br");
        const cEl = document.getElementById("be-card-char");
        const pipsEl = document.getElementById("be-card-pips");
        const rrEl = document.getElementById("be-rule-rank");
        const rsEl = document.getElementById("be-rule-suit");
        const artLayer = document.getElementById("be-card-art-layer");
        const ruleFace = document.getElementById("be-card-rule-face");
        const ruleInline = document.getElementById("be-card-rule-inline");
        const flipCard = document.getElementById("be-flip-card");
        const promptEl = document.getElementById("be-card-prompt");
        const flipBtn = document.getElementById("be-btn-flip");
        const ruleBtn = document.getElementById("be-btn-rule");
        const okBtn = document.getElementById("be-btn-card-ok");

        const rankSrc = `/cards_kit/sprites/${rankFile}`;
        const suitSrc = `/cards_kit/sprites/${suitFile}`;
        if (rEl) rEl.src = rankSrc;
        if (rBrEl) rBrEl.src = rankSrc;
        if (csEl) { csEl.src = suitSrc; csEl.classList.toggle("hidden", normRank === "J"); }
        if (csBrEl) { csBrEl.src = suitSrc; csBrEl.classList.toggle("hidden", normRank === "J"); }
        if (rrEl) rrEl.src = rankSrc;
        if (rsEl) rsEl.src = suitSrc;

        const PIP_LAYOUTS = {
          "1": [[0.5, 0.5, false]],
          "A": [[0.5, 0.5, false]],
          "2": [[0.5, 0.22, false], [0.5, 0.78, true]],
          "3": [[0.5, 0.20, false], [0.5, 0.50, false], [0.5, 0.80, true]],
          "4": [[0.30, 0.22, false], [0.70, 0.22, false], [0.30, 0.78, true], [0.70, 0.78, true]],
          "5": [[0.30, 0.22, false], [0.70, 0.22, false], [0.50, 0.50, false], [0.30, 0.78, true], [0.70, 0.78, true]],
          "6": [[0.30, 0.20, false], [0.70, 0.20, false], [0.30, 0.50, false], [0.70, 0.50, false], [0.30, 0.80, true], [0.70, 0.80, true]],
          "7": [[0.30, 0.20, false], [0.70, 0.20, false], [0.50, 0.35, false], [0.30, 0.50, false], [0.70, 0.50, false], [0.30, 0.80, true], [0.70, 0.80, true]],
          "8": [[0.30, 0.20, false], [0.70, 0.20, false], [0.50, 0.35, false], [0.30, 0.50, false], [0.70, 0.50, false], [0.50, 0.65, true], [0.30, 0.80, true], [0.70, 0.80, true]],
          "9": [[0.30, 0.16, false], [0.70, 0.16, false], [0.30, 0.38, false], [0.70, 0.38, false], [0.50, 0.50, false], [0.30, 0.62, true], [0.70, 0.62, true], [0.30, 0.84, true], [0.70, 0.84, true]],
          "10": [[0.30, 0.16, false], [0.70, 0.16, false], [0.50, 0.27, false], [0.30, 0.38, false], [0.70, 0.38, false], [0.30, 0.62, true], [0.70, 0.62, true], [0.50, 0.73, true], [0.30, 0.84, true], [0.70, 0.84, true]]
        };

        if (cEl && pipsEl) {
          if (charFile) {
            cEl.src = `/cards_kit/sprites/${charFile}`;
            cEl.classList.remove("hidden");
            pipsEl.innerHTML = "";
          } else {
            cEl.src = "";
            cEl.classList.add("hidden");
            const coords = PIP_LAYOUTS[normRank] || PIP_LAYOUTS["A"];
            const isAce = normRank === "A" || normRank === "1";
            const sizePct = isAce ? 46 : 20;
            pipsEl.innerHTML = coords.map(([nx, ny, flipped]) =>
              `<img src="${suitSrc}" alt="" style="position:absolute;left:${nx * 100}%;top:${ny * 100}%;width:${sizePct}%;aspect-ratio:1/1;object-fit:contain;transform:translate(-50%,-50%)${flipped ? ' rotate(180deg)' : ''};" />`
            ).join("");
          }
        }
        if (ruleInline) {
          ruleInline.textContent = (state.drawnCard.ruleText || "")
            .replace(/(\d+)\s+(coup|coups|gorgée|gorgées|tour|tours|case|cases)/g, "$1\u00A0$2");
        }

        const step = state.cardStep || (state.cardRevealed ? 1 : 0);
        if (typeof window._setDrunkCardStep === "function") window._setDrunkCardStep(step);

        if (flipCard) flipCard.classList.toggle("is-flipped", step >= 1);
        if (artLayer) artLayer.classList.toggle("hidden", step >= 2);
        if (ruleFace) ruleFace.classList.toggle("hidden", step < 2);

        if (promptEl) {
          promptEl.classList.toggle("hidden", step >= 2);
          if (isMyTurn) {
            promptEl.textContent = step === 0 ? "Appuie pour retourner" : "Appuie pour lire la règle";
          } else {
            const pName = current ? current.player.name : "Le joueur";
            promptEl.textContent = step === 0 ? `${pName} retourne sa carte...` : `${pName} lit la règle...`;
          }
        }
        const cardCtas = [];
        if (isMyTurn) {
          if (step === 0) cardCtas.push("be-btn-flip");
          else if (step === 1) cardCtas.push("be-btn-rule");
          else cardCtas.push("be-btn-card-ok");
        }
        showCtas(cardCtas);
      } else if (state.phase === "CHOICE_REQUIRED" && state.choicePrompt && state.choicePrompt.playerId === myId) {
        showStage("be-state-choice");
        showCtas([]);
        const titleEl = document.getElementById("be-choice-title");
        const listEl = document.getElementById("be-choice-list");
        if (titleEl) titleEl.textContent = state.choicePrompt.title || "CHOISIR";
        if (listEl) {
          listEl.innerHTML = "";
          (state.choicePrompt.options || []).forEach((opt) => {
            const ps = players.find((p) => p.player.id === opt.id);
            const b = document.createElement("button");
            b.type = "button";
            b.className = "drunk-be-choice-btn";
            if (ps) {
              const col = COLOR_MAP[ps.player.color] || COLOR_MAP.RED;
              const avSrc = ps.player.selfieBase64 || `/tv/tex/${ps.player.avatar || "avatar_1"}.jpg`;
              const aaTag = ps.aaTurnsLeft > 0 ? "AUX AA (IMMUNISÉ)" : "";
              const isSelf = ps.player.id === myId;
              const selfBadge = isSelf ? `<span class="drunk-be-self-pill">TOI</span>` : "";
              b.innerHTML = `<img class="drunk-be-choice-av" src="${avSrc}" style="border-color:${col.hex}" alt="" /><div style="flex:1;min-width:0;"><div style="display:flex;align-items:center;gap:6px;color:#fff;font-size:15px;"><span>${escHtml(ps.player.name)}</span><span style="width:8px;height:8px;border-radius:50%;background:${col.hex};display:inline-block;"></span>${selfBadge}</div>${aaTag ? `<div style="color:${col.hex};font-size:10.5px;letter-spacing:0.08em;margin-top:2px">${aaTag}</div>` : ""}</div><span style="color:#E6C26E;font-size:18px;font-weight:900">›</span>`;
            } else {
              b.textContent = opt.label;
            }
            b.onclick = () => {
              if (typeof vibe === "function") vibe(35);
              if (typeof send === "function") send({ type: "game_action", action: "choose", choice: opt.id });
            };
            listEl.appendChild(b);
          });
        }
      } else if (myVal || (state.currentTile && (state.phase === "AWAITING_VALIDATIONS" || state.canValidateAction))) {
        showStage("be-state-action");
        const tile = state.currentTile;
        const actionCardEl = document.getElementById("be-action-card");
        const iconEl = document.getElementById("be-case-icon");
        const badgeEl = document.getElementById("be-case-badge");
        const titleEl = document.getElementById("be-case-title");
        const colorsEl = document.getElementById("be-case-colors");
        const actionEl = document.getElementById("be-case-action");
        const valBtn = document.getElementById("be-btn-validate");

        const rawMsg = (myVal && myVal.message) || state.actionText || (tile && tile.subtitle) || state.statusBanner || "";
        const lowerMsg = rawMsg.toLowerCase();
        const hasPersonalDrinks = !!(myVal && Number(myVal.drinks || 0) > 0);
        const textLooksExempt = /(personne ne boit|ne boit pas|ne boivent pas|ne bois pas|aucun joueur)/.test(lowerMsg);
        const isExempt = !hasPersonalDrinks && textLooksExempt;
        const isDrink = hasPersonalDrinks || (!textLooksExempt && /(boivent|boit|bois|boire|coup|gorgée|verre|trinque)/.test(lowerMsg));

        if (actionCardEl) {
          actionCardEl.classList.toggle("is-exempt", isExempt);
          actionCardEl.classList.toggle("is-drink", isDrink);
        }
        if (iconEl) {
          const artMap = isExempt
            ? "/tv/tex/v2_action_safe_water.jpg"
            : (!isDrink
              ? (tile && tile.type === "MOVE_BACK" ? "/tv/tex/v2_action_arrow_back.jpg" : "/tv/tex/v2_action_arrow_fwd.jpg")
              : (tile && (tile.type === "ALL_DRINK" || tile.type === "ALL_EXCEPT_SELF" || tile.type === "NEIGHBORS_BOTH")
                ? "/tv/tex/v2_drink_shots.jpg"
                : "/tv/tex/v2_drink_whisky.jpg"));
          const imgEl = document.getElementById("be-case-art-img");
          if (imgEl) {
            imgEl.src = artMap;
          } else {
            iconEl.innerHTML = `<img id="be-case-art-img" class="drunk-be-case-art" src="${artMap}" alt="" />`;
          }
        }
        if (badgeEl) badgeEl.textContent = `CASE ${tile ? tile.index : (me ? me.position : 0)}`;
        const rawTitle = state.tileTitle || (tile ? tile.title : "ACTION");
        const avoidDup = tile && (rawMsg.toLowerCase().includes(rawTitle.toLowerCase()) || (tile.type === "DRINK_SELF" && lowerMsg.includes("coup")));
        if (titleEl) titleEl.textContent = avoidDup ? (isDrink ? "PÉNALITÉ GORGÉE" : "ACTION DE CASE") : rawTitle;
        if (actionEl) {
          actionEl.textContent = rawMsg.replace(/(\d+)\s+(coup|coups|gorgée|gorgées|tour|tours|case|cases)/g, "$1\u00A0$2");
        }

        if (colorsEl) {
          colorsEl.innerHTML = "";
          const targetCols = (tile && tile.targetColors) || [];
          targetCols.forEach((c) => {
            const info = COLOR_MAP[c] || { hex: "#D4AF37", fr: c };
            const pill = document.createElement("span");
            pill.className = "drunk-be-color-tag";
            pill.style.border = `1px solid ${info.hex}`;
            pill.innerHTML = `<span style="width:8px;height:8px;border-radius:50%;background:${info.hex};display:inline-block;"></span>${escHtml(info.fr)}`;
            colorsEl.appendChild(pill);
          });
        }
        const canVal = !!(myVal || state.canValidateAction);
        showCtas(canVal ? ["be-btn-validate"] : []);
        if (valBtn) {
          valBtn.textContent = isDrink ? "C'EST BU !" : "CONTINUER";
        }
      } else {
        showStage("be-state-wait");
        showCtas([]);
        const waitEl = document.getElementById("be-wait-msg");
        const waitBadge = document.getElementById("be-wait-badge");
        const waitDice = document.getElementById("be-wait-dice-img");
        if (waitBadge && current) waitBadge.textContent = `TOUR DE ${current.player.name.toUpperCase()}`;
        if (waitDice) {
          const spriteFace = Math.min(6, Math.max(1, state.lastDiceRoll || 1));
          waitDice.src = `/tv/tex/die_3d_${spriteFace}.png`;
        }
        if (waitEl) waitEl.textContent = state.statusBanner || "En attente du tour en cours...";
      }
    }
  };
})();
