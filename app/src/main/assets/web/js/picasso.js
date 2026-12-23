(function () {
  let canvas = null;
  let ctx = null;
  let isDrawing = false;
  let activePointerId = null;
  let currentColor = "#EF4444";
  let currentSize = 10;
  let isEraser = false;
  let undoStack = [];
  let lastTurnSig = "";
  let autoSubmittedTurnSig = "";
  let localTickInterval = null;
  let localTimerVal = 0;
  let localTimerMax = 60;
  let lastRandomApplied = "";

  const LOCAL_RANDOM_IDEAS = [
    "Un dinosaure qui fait du roller",
    "Un chat DJ en boîte de nuit",
    "Un vampire chez le dentiste",
    "Un soleil avec des lunettes de soleil",
    "Un poulpe qui joue de la batterie",
    "Le Père Noël coincé dans la cheminée",
    "Un astronaute qui promène son chien sur Mars",
    "Une pizza géante qui fait du surf"
  ];

  function esc(str) {
    return String(str || "")
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;");
  }

  function resizeCanvasPreserve() {
    if (!canvas) return;
    const shell = document.getElementById("pic-canvas-shell");
    if (!shell) return;
    const rect = shell.getBoundingClientRect();
    if (rect.width < 20 || rect.height < 20) return;

    const dpr = Math.min(window.devicePixelRatio || 1, 2);
    const targetW = Math.round(rect.width * dpr);
    const targetH = Math.round(rect.height * dpr);
    if (canvas.width === targetW && canvas.height === targetH) return;

    let prevCanvas = null;
    if (canvas.width > 0 && canvas.height > 0) {
      prevCanvas = document.createElement("canvas");
      prevCanvas.width = canvas.width;
      prevCanvas.height = canvas.height;
      prevCanvas.getContext("2d").drawImage(canvas, 0, 0);
    }

    canvas.width = targetW;
    canvas.height = targetH;
    ctx = canvas.getContext("2d");
    ctx.fillStyle = "#FAF9F5";
    ctx.fillRect(0, 0, canvas.width, canvas.height);
    if (prevCanvas) {
      ctx.drawImage(prevCanvas, 0, 0, canvas.width, canvas.height);
    }
  }

  function clearCanvas() {
    if (!canvas || !ctx) return;
    pushUndoSnapshot();
    ctx.fillStyle = "#FAF9F5";
    ctx.fillRect(0, 0, canvas.width, canvas.height);
  }

  function pushUndoSnapshot() {
    if (!canvas || !ctx || canvas.width <= 0 || canvas.height <= 0) return;
    try {
      const snap = ctx.getImageData(0, 0, canvas.width, canvas.height);
      undoStack.push(snap);
      if (undoStack.length > 20) undoStack.shift();
    } catch (_) {}
  }

  function performUndo() {
    if (!canvas || !ctx || undoStack.length === 0) return;
    const prev = undoStack.pop();
    if (prev) ctx.putImageData(prev, 0, 0);
  }

  function exportCompressedDrawing() {
    if (!canvas) return "";
    const maxDim = 640;
    const scale = Math.min(1, maxDim / Math.max(canvas.width || 1, canvas.height || 1));
    const outW = Math.max(1, Math.round((canvas.width || 480) * scale));
    const outH = Math.max(1, Math.round((canvas.height || 480) * scale));
    const out = document.createElement("canvas");
    out.width = outW;
    out.height = outH;
    const octx = out.getContext("2d");
    octx.fillStyle = "#FAF9F5";
    octx.fillRect(0, 0, outW, outH);
    octx.drawImage(canvas, 0, 0, outW, outH);

    let dataUrl = out.toDataURL("image/webp", 0.72);
    if (!dataUrl.startsWith("data:image/webp")) {
      dataUrl = out.toDataURL("image/jpeg", 0.78);
    }
    return dataUrl;
  }

  function initDrawingCanvas() {
    canvas = document.getElementById("pic-draw-canvas");
    if (!canvas) return;
    if (!canvas.dataset.bound) {
      canvas.dataset.bound = "1";
      ctx = canvas.getContext("2d");

      const getPos = (e) => {
        const r = canvas.getBoundingClientRect();
        const scaleX = canvas.width / Math.max(1, r.width);
        const scaleY = canvas.height / Math.max(1, r.height);
        return {
          x: (e.clientX - r.left) * scaleX,
          y: (e.clientY - r.top) * scaleY
        };
      };

      let lastPt = null;
      canvas.addEventListener("pointerdown", (e) => {
        e.preventDefault();
        resizeCanvasPreserve();
        pushUndoSnapshot();
        isDrawing = true;
        activePointerId = e.pointerId;
        try { canvas.setPointerCapture(e.pointerId); } catch (_) {}
        const pt = getPos(e);
        lastPt = pt;
        const dpr = Math.min(window.devicePixelRatio || 1, 2);
        const strokeW = (isEraser ? currentSize * 2.2 : currentSize) * dpr;
        ctx.fillStyle = isEraser ? "#FAF9F5" : currentColor;
        ctx.beginPath();
        ctx.arc(pt.x, pt.y, strokeW / 2, 0, Math.PI * 2);
        ctx.fill();
      });

      canvas.addEventListener("pointermove", (e) => {
        if (!isDrawing || e.pointerId !== activePointerId) return;
        e.preventDefault();
        const pt = getPos(e);
        if (!lastPt) lastPt = pt;
        const dpr = Math.min(window.devicePixelRatio || 1, 2);
        ctx.strokeStyle = isEraser ? "#FAF9F5" : currentColor;
        ctx.lineWidth = (isEraser ? currentSize * 2.2 : currentSize) * dpr;
        ctx.lineCap = "round";
        ctx.lineJoin = "round";
        ctx.beginPath();
        ctx.moveTo(lastPt.x, lastPt.y);
        ctx.lineTo(pt.x, pt.y);
        ctx.stroke();
        lastPt = pt;
      });

      const endDraw = (e) => {
        if (e.pointerId === activePointerId) {
          isDrawing = false;
          activePointerId = null;
          lastPt = null;
        }
      };
      canvas.addEventListener("pointerup", endDraw);
      canvas.addEventListener("pointercancel", endDraw);
      window.addEventListener("resize", resizeCanvasPreserve);
    }
    requestAnimationFrame(resizeCanvasPreserve);
  }

  function submitCurrentTurn(isAuto) {
    const st = window._lastPicassoState;
    if (!st || st.myHasSubmitted) return;
    const sig = `${st.phase}|${st.currentTurn}|${st.myRole}`;
    if (isAuto && autoSubmittedTurnSig === sig) return;
    autoSubmittedTurnSig = sig;

    if (st.myRole === "WRITE_PROMPT") {
      const inp = document.getElementById("pic-write-input");
      let txt = (inp?.value || "").trim();
      if (txt.length < 2) {
        if (!isAuto) {
          const err = document.getElementById("pic-write-err");
          if (err) {
            err.textContent = "Écris au moins 2 caractères ou clique sur Idée au hasard !";
            err.classList.remove("hidden");
          }
          return;
        }
        txt = LOCAL_RANDOM_IDEAS[Math.floor(Math.random() * LOCAL_RANDOM_IDEAS.length)];
      }
      send({ type: "picasso_action", action: "submit_prompt", text: txt });
    } else if (st.myRole === "DRAW") {
      const dataUrl = exportCompressedDrawing();
      if (dataUrl) {
        send({ type: "picasso_action", action: "submit_drawing", imageData: dataUrl });
      }
    } else if (st.myRole === "GUESS") {
      const inp = document.getElementById("pic-guess-input");
      const txt = (inp?.value || "").trim() || (isAuto ? "???" : "");
      if (!txt && !isAuto) return;
      send({ type: "picasso_action", action: "submit_guess", text: txt });
    }
  }

  function updateTimerDisplay(sec, maxSec, role) {
    const valEl = document.getElementById("pic-m-timer-val");
    const pillEl = document.getElementById("pic-m-timer-pill");
    const screenEl = document.getElementById("screen-picasso");
    const footerEl = document.getElementById("pic-m-footer");
    if (valEl) valEl.textContent = `${sec}s`;
    if (pillEl) {
      pillEl.classList.remove("green", "orange");
      const pct = maxSec > 0 ? sec / maxSec : 1;
      if (sec > 15 && pct > 0.5) pillEl.classList.add("green");
      else if (sec > 15) pillEl.classList.add("orange");
    }
    if (screenEl) {
      const urgent = sec > 0 && sec <= 10 && (role === "WRITE_PROMPT" || role === "DRAW" || role === "GUESS");
      screenEl.classList.toggle("pic-urgent-pulse", urgent);
    }
    if (footerEl) {
      if (role === "DRAW") {
        footerEl.textContent = "Dessine avec ton doigt • Envoi auto à 0s";
      } else if (role === "GUESS") {
        footerEl.textContent = "Tape ta réponse • Envoi auto à 0s";
      } else if (role === "WRITE_PROMPT") {
        footerEl.textContent = "Utilise Idée au hasard si tu sèches !";
      } else if (role === "VOTE_REVEAL") {
        footerEl.textContent = "Regarde la révélation sur la TV et vote !";
      } else if (role === "GAME_OVER") {
        footerEl.textContent = "Palmarès final • Bravo aux artistes !";
      } else {
        footerEl.textContent = "En attente des autres joueurs...";
      }
    }
  }

  window.bindPicassoControls = function () {
    initDrawingCanvas();

    document.querySelectorAll("#pic-color-dots .pic-cdot").forEach((dot) => {
      if (dot.dataset.bound) return;
      dot.dataset.bound = "1";
      dot.onclick = () => {
        currentColor = dot.dataset.col;
        isEraser = false;
        document.getElementById("btn-pic-eraser")?.classList.remove("active");
        document.querySelectorAll("#pic-color-dots .pic-cdot").forEach((d) => d.classList.remove("active"));
        dot.classList.add("active");
      };
    });

    document.querySelectorAll("#pic-size-dots .pic-sdot").forEach((dot) => {
      if (dot.dataset.bound) return;
      dot.dataset.bound = "1";
      dot.onclick = () => {
        currentSize = parseInt(dot.dataset.size || "10", 10);
        document.querySelectorAll("#pic-size-dots .pic-sdot").forEach((d) => d.classList.remove("active"));
        dot.classList.add("active");
      };
    });

    document.querySelectorAll(".pic-inspo-chip").forEach((chip) => {
      if (chip.dataset.bound) return;
      chip.dataset.bound = "1";
      chip.onclick = () => {
        const inp = document.getElementById("pic-write-input");
        if (inp) {
          inp.value = chip.dataset.idea || "";
          document.getElementById("pic-write-err")?.classList.add("hidden");
        }
      };
    });

    const eraserBtn = document.getElementById("btn-pic-eraser");
    if (eraserBtn && !eraserBtn.dataset.bound) {
      eraserBtn.dataset.bound = "1";
      eraserBtn.onclick = () => {
        isEraser = !isEraser;
        eraserBtn.classList.toggle("active", isEraser);
      };
    }

    const undoBtn = document.getElementById("btn-pic-undo");
    if (undoBtn && !undoBtn.dataset.bound) {
      undoBtn.dataset.bound = "1";
      undoBtn.onclick = performUndo;
    }

    const clearBtn = document.getElementById("btn-pic-clear");
    if (clearBtn && !clearBtn.dataset.bound) {
      clearBtn.dataset.bound = "1";
      clearBtn.onclick = clearCanvas;
    }

    const topSendBtn = document.getElementById("btn-pic-top-send");
    if (topSendBtn && !topSendBtn.dataset.bound) {
      topSendBtn.dataset.bound = "1";
      topSendBtn.onclick = () => {
        if (navigator.userActivation?.hasActivation && navigator.vibrate) try { navigator.vibrate(35); } catch (_) {}
        submitCurrentTurn(false);
      };
    }

    const promptBtn = document.getElementById("btn-pic-submit-prompt");
    if (promptBtn && !promptBtn.dataset.bound) {
      promptBtn.dataset.bound = "1";
      promptBtn.onclick = () => {
        if (navigator.userActivation?.hasActivation && navigator.vibrate) try { navigator.vibrate(35); } catch (_) {}
        submitCurrentTurn(false);
      };
    }

    const randomBtn = document.getElementById("btn-pic-random");
    if (randomBtn && !randomBtn.dataset.bound) {
      randomBtn.dataset.bound = "1";
      randomBtn.onclick = () => {
        const inp = document.getElementById("pic-write-input");
        if (inp) {
          inp.value = LOCAL_RANDOM_IDEAS[Math.floor(Math.random() * LOCAL_RANDOM_IDEAS.length)];
          document.getElementById("pic-write-err")?.classList.add("hidden");
        }
        send({ type: "picasso_action", action: "random_prompt" });
      };
    }

    const guessBtn = document.getElementById("btn-pic-submit-guess");
    if (guessBtn && !guessBtn.dataset.bound) {
      guessBtn.dataset.bound = "1";
      guessBtn.onclick = () => {
        if (navigator.userActivation?.hasActivation && navigator.vibrate) try { navigator.vibrate(35); } catch (_) {}
        submitCurrentTurn(false);
      };
    }

    const guessInp = document.getElementById("pic-guess-input");
    if (guessInp && !guessInp.dataset.bound) {
      guessInp.dataset.bound = "1";
      guessInp.onkeydown = (e) => {
        if (e.key === "Enter") {
          e.preventDefault();
          submitCurrentTurn(false);
        }
      };
    }

    const revNext = document.getElementById("btn-pic-rev-next");
    if (revNext && !revNext.dataset.bound) {
      revNext.dataset.bound = "1";
      revNext.onclick = () => send({ type: "picasso_action", action: "reveal_next" });
    }
    const revChain = document.getElementById("btn-pic-rev-chain");
    if (revChain && !revChain.dataset.bound) {
      revChain.dataset.bound = "1";
      revChain.onclick = () => send({ type: "picasso_action", action: "reveal_next_chain" });
    }
    const revAuto = document.getElementById("btn-pic-rev-auto");
    if (revAuto && !revAuto.dataset.bound) {
      revAuto.dataset.bound = "1";
      revAuto.onclick = () => send({ type: "picasso_action", action: "reveal_toggle_auto" });
    }
    const playAgainBtn = document.getElementById("btn-pic-play-again");
    if (playAgainBtn && !playAgainBtn.dataset.bound) {
      playAgainBtn.dataset.bound = "1";
      playAgainBtn.onclick = () => send({ type: "picasso_action", action: "play_again" });
    }
    const returnBtn = document.getElementById("btn-pic-return-lobby");
    if (returnBtn && !returnBtn.dataset.bound) {
      returnBtn.dataset.bound = "1";
      returnBtn.onclick = () => send({ type: "return_lobby" });
    }

    if (!localTickInterval) {
      localTickInterval = setInterval(() => {
        const st = window._lastPicassoState;
        if (!st) return;
        if (st.phase === "WRITING_INITIAL" || st.phase === "PLAYING_TURN") {
          if (localTimerVal > 0) {
            localTimerVal = Math.max(0, localTimerVal - 1);
            updateTimerDisplay(localTimerVal, localTimerMax, st.myRole);
            if (localTimerVal === 0) {
              submitCurrentTurn(true);
            }
          }
        }
      }, 1000);
    }
  };

  window.PicassoUI = {
    update(st) {
      if (!st) return;
      window._lastPicassoState = st;

      const me = (st.players || []).find((p) => p.id === st.myPlayerId);
      const myName = me ? me.name.toUpperCase() : "JOUEUR";
      const myPts = me ? me.score : (st.myScore || 0);

      const roundEl = document.getElementById("pic-m-round");
      const nameEl = document.getElementById("pic-m-name");
      const ptsEl = document.getElementById("pic-m-pts");
      if (roundEl) {
        if (st.phase === "GAME_OVER") roundEl.textContent = "PALMARÈS";
        else if (st.phase === "REVEALING") roundEl.textContent = "RÉVÉLATION";
        else roundEl.textContent = `MANCHE ${st.currentTurn || 1}`;
      }
      if (nameEl) nameEl.textContent = myName;
      const ptUnit = (n) => ((n || 0) <= 1 ? "PT" : "PTS");
      if (ptsEl) ptsEl.textContent = `(${myPts} ${ptUnit(myPts)})`;

      localTimerVal = st.timerRemainingSec || 0;
      localTimerMax = st.timerMaxSec || 60;
      updateTimerDisplay(localTimerVal, localTimerMax, st.myRole);

      if ((st.phase === "WRITING_INITIAL" || st.phase === "PLAYING_TURN") && localTimerVal === 0 && !st.myHasSubmitted) {
        submitCurrentTurn(true);
      }

      const turnSig = `${st.phase}|${st.currentTurn}|${st.myRole}`;
      if (turnSig !== lastTurnSig) {
        lastTurnSig = turnSig;
        if (st.myRole === "DRAW") {
          undoStack = [];
          requestAnimationFrame(() => {
            resizeCanvasPreserve();
            if (canvas && ctx) {
              ctx.fillStyle = "#FAF9F5";
              ctx.fillRect(0, 0, canvas.width, canvas.height);
            }
          });
        } else if (st.myRole === "GUESS") {
          const gi = document.getElementById("pic-guess-input");
          if (gi) gi.value = "";
        } else if (st.myRole === "WRITE_PROMPT") {
          const wi = document.getElementById("pic-write-input");
          if (wi) wi.value = "";
        }
      }

      if (st.myRandomSuggestion && st.myRandomSuggestion !== lastRandomApplied) {
        lastRandomApplied = st.myRandomSuggestion;
        const wi = document.getElementById("pic-write-input");
        if (wi) wi.value = st.myRandomSuggestion;
      }

      const topSendBtn = document.getElementById("btn-pic-top-send");
      if (topSendBtn) {
        topSendBtn.classList.toggle("hidden", st.myRole !== "DRAW" || st.myHasSubmitted);
      }

      const timerPill = document.getElementById("pic-m-timer-pill");
      if (timerPill) {
        timerPill.classList.toggle("hidden", st.phase === "REVEALING" || st.phase === "GAME_OVER");
      }

      const bannerLabel = document.getElementById("pic-m-banner-label");
      const bannerVal = document.getElementById("pic-m-banner-value");
      if (bannerLabel && bannerVal) {
        if (st.myRole === "WRITE_PROMPT") {
          bannerLabel.textContent = "MODE CLASSIQUE :";
          bannerVal.textContent = "Écris ton idée de départ";
        } else if (st.myRole === "DRAW") {
          bannerLabel.textContent = "À DESSINER :";
          bannerVal.textContent = `« ${st.myPromptText || "..."} »`;
        } else if (st.myRole === "GUESS") {
          bannerLabel.textContent = "";
          bannerVal.textContent = "QU'EST-CE QUE C'EST ?";
        } else if (st.myRole === "VOTE_REVEAL") {
          bannerLabel.textContent = `CHAÎNE ${(st.revealedChainIndex || 0) + 1}/${st.totalChains || 1} :`;
          bannerVal.textContent = `Par ${st.currentChain?.ownerName || "..."}`;
        } else if (st.myRole === "GAME_OVER") {
          bannerLabel.textContent = "PALMARÈS FINAL :";
          bannerVal.textContent = "Classement de la partie";
        } else {
          bannerLabel.textContent = "EN ATTENTE :";
          bannerVal.textContent = `${st.submittedCount || 0} / ${st.expectedCount || 0} prêts`;
        }
      }

      document.getElementById("pic-view-write")?.classList.toggle("hidden", st.myRole !== "WRITE_PROMPT");
      document.getElementById("pic-view-draw")?.classList.toggle("hidden", st.myRole !== "DRAW");
      document.getElementById("pic-view-guess")?.classList.toggle("hidden", st.myRole !== "GUESS");
      const showWait = st.myRole === "WAIT" || st.myRole === "VOTE_REVEAL" || st.myRole === "GAME_OVER";
      document.getElementById("pic-view-wait")?.classList.toggle("hidden", !showWait);

      if (st.myRole === "GUESS") {
        const authEl = document.getElementById("pic-guess-author");
        const imgEl = document.getElementById("pic-guess-img");
        if (authEl) authEl.textContent = `DESSIN DE ${(st.mySourceAuthorName || "UN ARTISTE").toUpperCase()}`;
        if (imgEl && st.mySourceDrawing) imgEl.src = st.mySourceDrawing;
      }

      if (showWait) {
        const wt = document.getElementById("pic-wait-title");
        const wsEl = document.getElementById("pic-wait-sub");
        const voteBox = document.getElementById("pic-reveal-vote-box");
        const standBox = document.getElementById("pic-standings-box");
        const hostRev = document.getElementById("pic-host-reveal-bar");
        const goBar = document.getElementById("pic-gameover-bar");
        const emblem = document.getElementById("pic-wait-emblem");
        const amHost = !!(me && me.isHost);

        voteBox?.classList.add("hidden");
        standBox?.classList.add("hidden");
        hostRev?.classList.add("hidden");
        goBar?.classList.add("hidden");

        const waitCardEl = document.querySelector(".pic-wait-card");
        if (waitCardEl) waitCardEl.classList.toggle("pic-wait-compact", st.myRole === "VOTE_REVEAL");
        if (st.myRole === "WAIT") {
          if (wt) wt.textContent = "Bien envoyé !";
          if (wsEl) wsEl.textContent = `En attente des autres joueurs (${st.submittedCount}/${st.expectedCount})...`;
        } else if (st.myRole === "VOTE_REVEAL") {
          if (wt) wt.textContent = "Vote Coup de Cœur !";
          if (wsEl) wsEl.textContent = "Vote pour ta carte préférée (hors phrase de départ et la tienne) :";
          if (voteBox && st.currentChain) {
            voteBox.classList.remove("hidden");
            const steps = (st.currentChain.steps || []).filter((s) => s.stepIndex > 0 && s.authorId !== st.myPlayerId);
            if (steps.length === 0) {
              voteBox.innerHTML = '<div style="text-align:center;color:#94a3b8;font-size:12px;">Révélation en cours sur la télé...</div>';
            } else {
              const brushIcon = `<svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="#f472b6" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="M18.37 2.63 14 7l-1.59-1.59a2 2 0 0 0-2.82 0L8 7l9 9 1.59-1.59a2 2 0 0 0 0-2.82L17 10l4.37-4.37a2.12 2.12 0 1 0-3-3Z"/><path d="M9 8c-2 3-4 3.5-7 4l8 10c2-1 6-5 6-7"/></svg>`;
              const quoteIcon = `<svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="#38bdf8" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"/></svg>`;
              voteBox.innerHTML = steps.map((s) => {
                const isVoted = st.myVotedStepIndex === s.stepIndex;
                const thumbUrl = `/api/picasso/img?c=${encodeURIComponent(st.revealedChainIndex || 0)}&s=${encodeURIComponent(s.stepIndex)}`;
                const icon = s.type === "DRAWING"
                  ? `<img class="pic-vote-thumb" src="${thumbUrl}" alt="" />`
                  : quoteIcon;
                const label = s.type === "DRAWING"
                  ? `Dessin de ${esc(s.authorName)}`
                  : `<strong>${esc(s.authorName)}</strong> · «&nbsp;${esc(s.text || "")}&nbsp;»`;
                return `<button type="button" class="pic-vote-step-btn ${isVoted ? "voted" : ""}" data-step="${s.stepIndex}">
                  <span class="pic-vote-step-left">${icon}<span>${label}</span></span>
                  <span>${isVoted ? `VOTÉ • ${s.voteCount || 0} ★` : `${s.voteCount || 0} ★`}</span>
                </button>`;
              }).join("");
              voteBox.querySelectorAll(".pic-vote-step-btn").forEach((b) => {
                b.onclick = () => {
                  send({ type: "picasso_action", action: "vote_step", choice: b.dataset.step });
                };
              });
            }
          }
          if (hostRev) {
            hostRev.classList.toggle("hidden", !amHost);
            const autoBtn = document.getElementById("btn-pic-rev-auto");
            if (autoBtn) autoBtn.textContent = `Défilement auto : ${st.autoPlayReveal ? "Actif" : "Arrêt"}`;
          }
        } else if (st.myRole === "GAME_OVER") {
          if (emblem) {
            emblem.innerHTML = `<svg width="26" height="26" viewBox="0 0 24 24" fill="none" stroke="#facc15" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="M6 9H4.5a2.5 2.5 0 0 1 0-5H6"/><path d="M18 9h1.5a2.5 2.5 0 0 0 0-5H18"/><path d="M4 22h16"/><path d="M18 2H6v7a6 6 0 0 0 12 0V2Z"/></svg>`;
          }
          const sorted = [...(st.players || [])].sort((a, b) => (b.score || 0) - (a.score || 0));
          const topScore = sorted[0]?.score ?? 0;
          const leaders = sorted.filter((p) => (p.score || 0) === topScore);
          if (wt) {
            if (leaders.length > 1) wt.textContent = "ÉGALITÉ AU SOMMET !";
            else wt.textContent = "PALMARÈS FINAL !";
          }
          if (wsEl) wsEl.textContent = st.statusBanner || "Découvrez le classement sur la TV !";
          if (standBox) {
            standBox.classList.remove("hidden");
            const podiumOrder = [sorted[1], sorted[0], sorted[2]].filter(Boolean);
            const medalRing = (r) => (r === 1 ? "#facc15" : (r === 2 ? "#e2e8f0" : "#fb923c"));
            const crownSvg = `<svg class="pic-podium-crown" width="24" height="18" viewBox="0 0 24 18" fill="none"><path d="M2 16L1 4l6.5 5.5L12 1l4.5 8.5L23 4l-1 12H2Z" fill="#facc15" stroke="#713f12" stroke-width="1.6" stroke-linejoin="round"/></svg>`;
            const podiumHtml = `<div class="pic-podium-trio">${podiumOrder.map((p) => {
              const rank = sorted.findIndex((x) => (x.score || 0) === (p.score || 0)) + 1;
              const avSrc = typeof playerAvatarSrc === "function" ? playerAvatarSrc(p) : `/tv/tex/${p.avatar || "avatar_1"}.jpg`;
              const cls = rank === 1 ? "r1" : (rank === 2 ? "r2" : "r3");
              return `<div class="pic-podium-col">
                ${rank === 1 ? crownSvg : '<div class="pic-podium-crown-spacer"></div>'}
                <img class="pic-podium-av" src="${esc(avSrc)}" style="border-color:${medalRing(rank)}" alt="" />
                <span class="pic-podium-name">${esc((p.name || "").toUpperCase())}</span>
                <div class="pic-podium-block ${cls}">
                  <span class="pic-podium-rank">#${rank}</span>
                  <span class="pic-podium-pts">${p.score || 0} ${(p.score || 0) <= 1 ? "PT" : "PTS"}</span>
                </div>
              </div>`;
            }).join("")}</div>`;
            const restHtml = sorted.slice(3, 6).map((p) => {
              const rank = sorted.findIndex((x) => (x.score || 0) === (p.score || 0)) + 1;
              const avSrc = typeof playerAvatarSrc === "function" ? playerAvatarSrc(p) : `/tv/tex/${p.avatar || "avatar_1"}.jpg`;
              return `<div class="pic-standing-row">
                <span class="pic-standing-left">
                  <span style="color:#94a3b8">#${rank}</span>
                  <img class="pic-standing-av" src="${esc(avSrc)}" style="border-color:${esc(p.colorHex || "#38bdf8")}" alt="" />
                  <span>${esc((p.name || "").toUpperCase())}</span>
                </span>
                <span class="pic-standing-pts">${p.score || 0} ${(p.score || 0) <= 1 ? "PT" : "PTS"}</span>
              </div>`;
            }).join("");
            standBox.innerHTML = podiumHtml + restHtml;
          }
          if (goBar) goBar.classList.toggle("hidden", !amHost);
        }
      }
    }
  };
})();
