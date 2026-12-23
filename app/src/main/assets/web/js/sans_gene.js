(function () {
  let selectedCardId = null;
  let freeModeSelected = false;
  let selectedSubmissionId = null;
  let lastRoundKey = "";

  function esc(str) {
    return String(str || "")
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;");
  }

  function applyFrenchSpaces(str) {
    return esc(str)
      .replace(/ :/g, "&nbsp;:")
      .replace(/ \?/g, "&nbsp;?")
      .replace(/ !/g, "&nbsp;!")
      .replace(/ ;/g, "&nbsp;;")
      .replace(/« /g, "«&nbsp;")
      .replace(/ »/g, "&nbsp;»")
      .replace(/\b(la|le|de|du|un|une|en|à|au) (\d+)/gi, "$1&nbsp;$2")
      .replace(/rendez-vous/gi, "rendez&#8209;vous");
  }

  function formatPromptForMobile(text, filledAnswer) {
    if (filledAnswer) {
      const parts = String(text || "").split("______");
      if (parts.length >= 2) {
        const prefix = applyFrenchSpaces(parts[0]);
        const suffix = applyFrenchSpaces(parts.slice(1).join("______"));
        return `${prefix}<span class="sg-m-black-fill">${esc(filledAnswer)}</span>${suffix}`;
      }
    }
    return applyFrenchSpaces(text)
      .replace(/(\S+)\s+______/g, "$1&nbsp;_____")
      .replace(/______/g, "_____");
  }

  function renderIvoryCardButton({ attrName, attrVal, text, selected, kicker }) {
    const pickedSvg = `<svg width="10" height="10" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3" stroke-linecap="round" stroke-linejoin="round"><polyline points="20 6 9 17 4 12"/></svg>`;
    return `<button type="button" class="sg-m-white-card ${selected ? "selected" : ""}" ${attrName}="${esc(attrVal)}">
      <div class="sg-m-card-inner">
        ${kicker ? `<span class="sg-m-card-kicker">${esc(kicker)}</span>` : ""}
        <span class="sg-m-card-txt">${esc(text)}</span>
        <span class="sg-m-card-picked-pill">${pickedSvg} CHOISIE</span>
      </div>
    </button>`;
  }

  window.bindSansGeneControls = function () {
    const primaryBtn = document.getElementById("btn-sg-primary");
    if (primaryBtn && !primaryBtn.dataset.bound) {
      primaryBtn.dataset.bound = "1";
      primaryBtn.onclick = () => {
        const st = window._lastSansGeneState;
        if (!st) return;
        if (navigator.vibrate) try { navigator.vibrate(35); } catch (_) {}

        if (st.phase === "CHOOSING" && !st.myIsPatron && !st.myHasSubmitted) {
          if (freeModeSelected) {
            const inp = document.getElementById("sg-m-free-input");
            const txt = (inp?.value || "").trim();
            if (txt.length < 2) {
              const err = document.getElementById("sg-m-free-err");
              if (err) {
                err.textContent = "Écris au moins 2 caractères !";
                err.classList.remove("hidden");
              }
              return;
            }
            send({ type: "sans_gene_action", action: "submit_free", text: txt });
          } else if (selectedCardId) {
            send({ type: "sans_gene_action", action: "submit_card", cardId: selectedCardId });
          }
        } else if (st.phase === "PATRON_PICKING" && st.myIsPatron && selectedSubmissionId) {
          send({ type: "sans_gene_action", action: "patron_pick", choice: selectedSubmissionId });
        }
      };
    }

    const freeToggle = document.getElementById("btn-sg-free-toggle");
    if (freeToggle && !freeToggle.dataset.bound) {
      freeToggle.dataset.bound = "1";
      freeToggle.onclick = () => {
        freeModeSelected = !freeModeSelected;
        if (freeModeSelected) selectedCardId = null;
        window.SansGeneUI.update(window._lastSansGeneState);
        if (freeModeSelected) document.getElementById("sg-m-free-input")?.focus();
      };
    }

    const freeBack = document.getElementById("btn-sg-free-back");
    if (freeBack && !freeBack.dataset.bound) {
      freeBack.dataset.bound = "1";
      freeBack.onclick = () => {
        freeModeSelected = false;
        window.SansGeneUI.update(window._lastSansGeneState);
      };
    }

    const freeInput = document.getElementById("sg-m-free-input");
    if (freeInput && !freeInput.dataset.bound) {
      freeInput.dataset.bound = "1";
      freeInput.oninput = () => {
        const btn = document.getElementById("btn-sg-primary");
        if (btn && freeModeSelected) {
          btn.disabled = freeInput.value.trim().length < 2;
        }
        const cntEl = document.getElementById("sg-m-free-count");
        if (cntEl) cntEl.textContent = `${freeInput.value.length} / 85`;
        document.getElementById("sg-m-free-err")?.classList.add("hidden");
      };
    }

    const nextBtn = document.getElementById("btn-sg-next-round");
    if (nextBtn && !nextBtn.dataset.bound) {
      nextBtn.dataset.bound = "1";
      nextBtn.onclick = () => send({ type: "sans_gene_action", action: "next_round" });
    }

    const playAgainBtn = document.getElementById("btn-sg-play-again");
    if (playAgainBtn && !playAgainBtn.dataset.bound) {
      playAgainBtn.dataset.bound = "1";
      playAgainBtn.onclick = () => send({ type: "sans_gene_action", action: "play_again" });
    }

    const salonBtn = document.getElementById("btn-sg-return-lobby");
    if (salonBtn && !salonBtn.dataset.bound) {
      salonBtn.dataset.bound = "1";
      let confirmSalonTimer = null;
      salonBtn.onclick = () => {
        if (salonBtn.dataset.confirm === "1") {
          clearTimeout(confirmSalonTimer);
          salonBtn.dataset.confirm = "0";
          salonBtn.textContent = "Salon";
          send({ type: "return_lobby" });
        } else {
          salonBtn.dataset.confirm = "1";
          salonBtn.textContent = "Sûr ?";
          clearTimeout(confirmSalonTimer);
          confirmSalonTimer = setTimeout(() => {
            salonBtn.dataset.confirm = "0";
            salonBtn.textContent = "Salon";
          }, 3000);
        }
      };
    }

    const goLobbyBtn = document.getElementById("btn-sg-go-lobby");
    if (goLobbyBtn && !goLobbyBtn.dataset.bound) {
      goLobbyBtn.dataset.bound = "1";
      goLobbyBtn.onclick = () => send({ type: "return_lobby" });
    }
  };

  function renderRosterChips(containerId, st) {
    const el = document.getElementById(containerId);
    if (!el) return;
    const nonPatrons = (st.players || []).filter((p) => !p.isPatron);
    if (st.phase !== "CHOOSING") {
      el.innerHTML = "";
      el.classList.add("hidden");
      return;
    }
    el.classList.remove("hidden");
    el.innerHTML = nonPatrons.map((p) => {
      const avSrc = typeof playerAvatarSrc === "function" ? playerAvatarSrc(p) : `/tv/tex/${p.avatar || "avatar_1"}.jpg`;
      const done = !!p.hasSubmitted;
      const badge = done ? `<span class="sg-m-chip-check">✓</span>` : `<span class="sg-m-chip-dot"></span>`;
      return `<span class="sg-m-roster-chip ${done ? "done" : ""}"><img src="${esc(avSrc)}" alt="" /><span>${esc(p.name)}</span>${badge}</span>`;
    }).join("");
  }

  function renderMiniScores(st) {
    const el = document.getElementById("sg-m-mini-scores");
    if (!el) return;
    const sorted = [...(st.players || [])].sort((a, b) => (b.score || 0) - (a.score || 0));
    const topScore = sorted[0]?.score || 0;
    const rows = sorted.map((p) => {
      const avSrc = typeof playerAvatarSrc === "function" ? playerAvatarSrc(p) : `/tv/tex/${p.avatar || "avatar_1"}.jpg`;
      const sc = p.score || 0;
      const ptLabel = sc <= 1 ? "PT" : "PTS";
      const isLead = sc > 0 && sc === topScore;
      return `<div class="sg-m-mini-item ${isLead ? "lead" : ""}"><span class="sg-m-mini-left"><img src="${esc(avSrc)}" alt="" /><span>${esc(p.name)}</span></span><span style="color:#f6dc86;flex-shrink:0;">${sc} ${ptLabel}</span></div>`;
    }).join("");
    el.innerHTML = `<div class="sg-m-mini-head"><span>CLASSEMENT EN COURS</span><span>OBJECTIF ${st.targetScore || 7} PTS</span></div><div class="sg-m-mini-grid">${rows}</div>`;
    el.classList.remove("hidden");
  }

  window.SansGeneUI = {
    update(st) {
      if (!st) return;
      window._lastSansGeneState = st;

      const rKey = `${st.roundNumber}|${st.phase}`;
      if (rKey !== lastRoundKey) {
        lastRoundKey = rKey;
        const stageEl = document.getElementById("sg-m-stage");
        if (stageEl) stageEl.scrollTop = 0;
        if (st.phase === "CHOOSING") {
          selectedCardId = null;
          freeModeSelected = false;
          const inp = document.getElementById("sg-m-free-input");
          if (inp) inp.value = "";
          const cntEl = document.getElementById("sg-m-free-count");
          if (cntEl) cntEl.textContent = "0 / 85";
        }
        if (st.phase === "PATRON_PICKING") {
          selectedSubmissionId = null;
        }
      }

      const pid = st.myPlayerId || window.myPlayerId;
      const me = (st.players || []).find((p) => p.id === pid);
      if (me) {
        const av = document.getElementById("sg-m-avatar");
        if (av && typeof playerAvatarSrc === "function") av.src = playerAvatarSrc(me);
        const nm = document.getElementById("sg-m-name");
        if (nm) nm.textContent = me.name || "JOUEUR";
        const sc = document.getElementById("sg-m-score");
        if (sc) sc.textContent = `${me.score || 0} / ${st.targetScore || 7} PTS`;
      }

      document.getElementById("sg-m-patron-tag")?.classList.toggle("hidden", !st.myIsPatron);

      const roundEl = document.getElementById("sg-m-round-pill");
      if (roundEl) roundEl.textContent = `MANCHE ${st.roundNumber || 1}`;

      const timerEl = document.getElementById("sg-m-timer-pill");
      if (timerEl) {
        const showTimer = (st.phaseTimerSec || 0) > 0 && (st.phase === "CHOOSING" || st.phase === "PATRON_PICKING");
        timerEl.classList.toggle("hidden", !showTimer);
        if (showTimer) {
          timerEl.textContent = `${st.phaseTimerSec}s`;
          timerEl.classList.toggle("urgent", st.phaseTimerSec <= 10);
        }
      }

      const isHost = !!(me && me.isHost);
      document.getElementById("btn-sg-return-lobby")?.classList.toggle("hidden", !isHost);

      const blackCardWrap = document.getElementById("sg-m-black-card");
      if (blackCardWrap) blackCardWrap.classList.toggle("hidden", st.phase === "GAME_OVER");
      const blackText = document.getElementById("sg-m-black-text");
      const winSubForBlack = st.phase === "ROUND_RESULT" ? (st.submissions || []).find((s) => s.isWinner) : null;
      if (blackText) blackText.innerHTML = formatPromptForMobile(st.blackCardText || "", winSubForBlack ? winSubForBlack.text : null);

      const guidance = document.getElementById("sg-m-guidance");
      const guidanceCrown = document.getElementById("sg-m-guidance-crown");
      const guidanceText = document.getElementById("sg-m-guidance-text");
      const freeToggle = document.getElementById("btn-sg-free-toggle");
      const handWrap = document.getElementById("sg-m-hand-wrap");
      const freeBox = document.getElementById("sg-m-free-box");
      const patronWait = document.getElementById("sg-m-patron-wait");
      const waitCard = document.getElementById("sg-m-wait-card");
      const pickWrap = document.getElementById("sg-m-patron-pick-wrap");
      const resultCard = document.getElementById("sg-m-result-card");
      const goCard = document.getElementById("sg-m-gameover-card");
      const miniScores = document.getElementById("sg-m-mini-scores");
      const stageEl = document.getElementById("sg-m-stage");
      const footer = document.getElementById("sg-m-footer");
      const primaryBtn = document.getElementById("btn-sg-primary");

      [handWrap, freeBox, patronWait, waitCard, pickWrap, resultCard, goCard, guidance, freeToggle, miniScores].forEach((el) => el?.classList.add("hidden"));
      stageEl?.classList.remove("has-list");
      guidanceCrown?.classList.add("hidden");
      footer?.classList.add("hidden");

      if (st.phase === "CHOOSING") {
        if (st.myIsPatron) {
          patronWait?.classList.remove("hidden");
          const pTitle = patronWait?.querySelector(".sg-m-status-title");
          if (pTitle) pTitle.textContent = "TU ES LE PATRON !";
          const sub = document.getElementById("sg-m-patron-wait-sub");
          if (sub) sub.textContent = "Lis la phrase noire à voix haute pendant que les autres choisissent !";
          const cnt = document.getElementById("sg-m-patron-counter");
          if (cnt) cnt.textContent = `${st.submittedCount || 0} / ${st.expectedSubmissions || 0} cartes reçues`;
          renderRosterChips("sg-m-patron-roster", st);
          renderMiniScores(st);
        } else if (st.myHasSubmitted) {
          waitCard?.classList.remove("hidden");
          const badge = waitCard?.querySelector(".sg-m-status-badge");
          if (badge) badge.textContent = "CARTE ENVOYÉE";
          const prev = document.getElementById("sg-m-my-played");
          if (prev) prev.textContent = st.mySubmittedText || "Carte secrète";
          const sub = document.getElementById("sg-m-wait-sub");
          if (sub) sub.textContent = `En attente des autres (${st.submittedCount || 0}/${st.expectedSubmissions || 0})…`;
          renderRosterChips("sg-m-wait-roster", st);
          renderMiniScores(st);
        } else {
          const cards = st.myHand || [];
          footer?.classList.remove("hidden");

          if (freeModeSelected) {
            freeBox?.classList.remove("hidden");
            const inp = document.getElementById("sg-m-free-input");
            if (primaryBtn) {
              primaryBtn.textContent = "ENVOYER MA CARTE LIBRE";
              primaryBtn.disabled = !(inp && inp.value.trim().length >= 2);
            }
          } else {
            guidance?.classList.remove("hidden");
            if (guidanceText) guidanceText.textContent = `TA MAIN (${cards.length} CARTES)`;
            if (st.myFreeCardAvailable && freeToggle) {
              freeToggle.classList.remove("hidden");
              freeToggle.classList.remove("active");
            }
            stageEl?.classList.add("has-list");
            handWrap?.classList.remove("hidden");
            handWrap.innerHTML = cards.map((c) => renderIvoryCardButton({
              attrName: "data-sg-card",
              attrVal: c.id,
              text: c.text,
              selected: selectedCardId === c.id,
              kicker: null
            })).join("");

            handWrap.querySelectorAll("[data-sg-card]").forEach((btn) => {
              btn.onclick = () => {
                selectedCardId = btn.dataset.sgCard;
                freeModeSelected = false;
                window.SansGeneUI.update(window._lastSansGeneState);
              };
            });

            if (primaryBtn) {
              primaryBtn.textContent = "ENVOYER LA CARTE";
              primaryBtn.disabled = !selectedCardId;
            }
          }

          if (st.errorMessage) {
            const err = document.getElementById("sg-m-free-err");
            if (err) {
              err.textContent = st.errorMessage;
              err.classList.remove("hidden");
            }
          }
        }
      } else if (st.phase === "REVEALING") {
        patronWait?.classList.remove("hidden");
        const title = patronWait?.querySelector(".sg-m-status-title");
        if (title) title.textContent = "RÉVÉLATION SUR LA TV !";
        const sub = document.getElementById("sg-m-patron-wait-sub");
        if (sub) sub.textContent = st.myIsPatron
          ? "Découvre les propositions anonymes sur la télé…"
          : `${st.patronName || "Le Patron"} découvre vos cartes sur la télé…`;
        const revealedCount = (st.submissions || []).filter((s) => s.revealed).length;
        const cnt = document.getElementById("sg-m-patron-counter");
        if (cnt) cnt.textContent = `${revealedCount} / ${(st.submissions || []).length} révélées`;
        renderRosterChips("sg-m-patron-roster", st);
        renderMiniScores(st);
      } else if (st.phase === "PATRON_PICKING") {
        if (st.myIsPatron) {
          const subs = st.submissions || [];
          guidance?.classList.remove("hidden");
          guidanceCrown?.classList.remove("hidden");
          if (guidanceText) guidanceText.textContent = `VERDICT DU PATRON · ${subs.length} PROPOSITIONS`;
          pickWrap?.classList.remove("hidden");
          footer?.classList.remove("hidden");
          pickWrap.innerHTML = subs.map((s, idx) => renderIvoryCardButton({
            attrName: "data-sg-sub",
            attrVal: s.submissionId,
            text: s.text,
            selected: selectedSubmissionId === s.submissionId,
            kicker: s.isCustom ? `CARTE LIBRE • PROPOSITION N° ${idx + 1}` : `PROPOSITION N° ${idx + 1}`
          })).join("");
          pickWrap.querySelectorAll("[data-sg-sub]").forEach((btn) => {
            btn.onclick = () => {
              selectedSubmissionId = btn.dataset.sgSub;
              send({ type: "sans_gene_action", action: "patron_focus", choice: selectedSubmissionId });
              window.SansGeneUI.update(window._lastSansGeneState);
            };
          });
          if (primaryBtn) {
            primaryBtn.textContent = "DÉSIGNER LE VAINQUEUR";
            primaryBtn.disabled = !selectedSubmissionId;
          }
        } else {
          patronWait?.classList.remove("hidden");
          const title = patronWait?.querySelector(".sg-m-status-title");
          if (title) title.textContent = `${(st.patronName || "LE PATRON").toUpperCase()} DÉLIBÈRE…`;
          const sub = document.getElementById("sg-m-patron-wait-sub");
          if (sub) sub.textContent = "Suspense maximal ! Qui va décrocher le point de la manche ?";
          const cnt = document.getElementById("sg-m-patron-counter");
          if (cnt) cnt.textContent = `${st.phaseTimerSec || 0}s restantes`;
          renderRosterChips("sg-m-patron-roster", st);
          renderMiniScores(st);
        }
      } else if (st.phase === "ROUND_RESULT") {
        resultCard?.classList.remove("hidden");
        renderMiniScores(st);
        const winSub = (st.submissions || []).find((s) => s.isWinner);
        const winPlayer = (st.players || []).find((p) => p.id === st.roundWinnerId);
        const resAv = document.getElementById("sg-m-result-avatar");
        if (resAv && winPlayer && typeof playerAvatarSrc === "function") resAv.src = playerAvatarSrc(winPlayer);
        const wEl = document.getElementById("sg-m-result-winner");
        if (wEl) wEl.textContent = `${(st.roundWinnerName || "VAINQUEUR").toUpperCase()} (+1 PT)`;
        const kEl = document.getElementById("sg-m-result-kicker");
        if (kEl) kEl.textContent = winSub && winSub.isCustom ? "CARTE LIBRE GAGNANTE" : "CARTE GAGNANTE";
        const tEl = document.getElementById("sg-m-result-text");
        if (tEl) tEl.textContent = winSub ? winSub.text : "";
        document.getElementById("btn-sg-next-round")?.classList.toggle("hidden", !(isHost || st.myIsPatron));
      } else if (st.phase === "GAME_OVER") {
        goCard?.classList.remove("hidden");
        const sorted = [...(st.players || [])].sort((a, b) => (b.score || 0) - (a.score || 0));
        const champ = sorted[0];
        const goAv = document.getElementById("sg-m-go-avatar");
        if (goAv && champ && typeof playerAvatarSrc === "function") goAv.src = playerAvatarSrc(champ);
        const goTitle = document.getElementById("sg-m-go-title");
        if (goTitle) {
          goTitle.innerHTML = `${esc((st.gameWinnerName || "CHAMPION").toUpperCase())}<br/><span style="font-size:17px;">REMPORTE LA PARTIE&nbsp;!</span>`;
        }
        const standingsEl = document.getElementById("sg-m-go-standings");
        if (standingsEl) {
          standingsEl.innerHTML = sorted.map((p, idx) => {
            const sc = p.score || 0;
            const ptLabel = sc <= 1 ? "PT" : "PTS";
            const avSrc = typeof playerAvatarSrc === "function" ? playerAvatarSrc(p) : `/tv/tex/${p.avatar || "avatar_1"}.jpg`;
            return `<div class="sg-m-standing-row ${idx === 0 ? "champ" : ""}"><span class="sg-m-standing-left"><span style="color:${idx === 0 ? "#f6dc86" : "#bcae98"}">#${idx + 1}</span><img class="sg-m-standing-av" src="${esc(avSrc)}" alt="" /><span>${esc((p.name || "").toUpperCase())}</span></span><span style="color:#f6dc86">${sc} ${ptLabel}</span></div>`;
          }).join("");
        }
        document.getElementById("sg-m-go-host-actions")?.classList.toggle("hidden", !isHost);
      }
    }
  };
})();
