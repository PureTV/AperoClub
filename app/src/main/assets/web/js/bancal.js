(function () {
  const CELL = 24;
  const UNITS_PER_METER = 18;
  const PLATFORM_W = 192;
  const TARGET_METERS = 30;
  const TYPES = ["I", "O", "T", "L", "J", "S", "Z"];

  const SHAPES = {
    I: { color: "#36b6d3", light: "#7ee0f4", dark: "#1d7a91", cells: [[-1.5, 0], [-0.5, 0], [0.5, 0], [1.5, 0]] },
    O: { color: "#eab32a", light: "#fde073", dark: "#a3740d", cells: [[-0.5, -0.5], [0.5, -0.5], [-0.5, 0.5], [0.5, 0.5]] },
    T: { color: "#9d5ec2", light: "#c896e8", dark: "#633282", cells: [[-1, -0.25], [0, -0.25], [1, -0.25], [0, 0.75]] },
    L: { color: "#ea7b28", light: "#ffaa63", dark: "#9c470b", cells: [[-0.25, -1.25], [-0.25, -0.25], [-0.25, 0.75], [0.75, 0.75]] },
    J: { color: "#2d78c8", light: "#6cb0f5", dark: "#184b85", cells: [[0.25, -1.25], [0.25, -0.25], [0.25, 0.75], [-0.75, 0.75]] },
    S: { color: "#5cb848", light: "#92e37d", dark: "#327a23", cells: [[0, -0.5], [1, -0.5], [-1, 0.5], [0, 0.5]] },
    Z: { color: "#d93e3e", light: "#ff7878", dark: "#8c1d1d", cells: [[-1, -0.5], [0, -0.5], [0, 0.5], [1, 0.5]] }
  };

  let latestState = null;
  let currentRoundKey = "";
  let controlsBound = false;

  // Physics world state
  let engine = null;
  let platformBody = null;
  let settledBlocks = [];
  let activePiece = null;
  let pieceLanded = false;
  let fastDrop = false;
  let nextPieceType = "T";
  let spawnTimeoutId = null;

  let lives = 3;
  let heightMeters = 0;
  let playerState = "BUILDING";
  let difficulty = "normal";
  let gameMode = "race30";

  // Attack timers & incoming FX
  let pendingStatuses = [];
  let windUntilMs = 0;
  let iceFxUntilMs = 0;
  let lastSeenAttackSeq = 0;
  let localShakeUntilMs = 0;
  let dustParticles = [];

  // Outgoing attack popup & cooldown
  let attackCooldownUntilMs = 0;
  let selectedAttackType = null;
  let popupAutoCloseTimer = null;

  // Camera & canvas loop
  let camY = -120;
  let rafId = null;
  let lastFrameMs = 0;
  let accumulatorMs = 0;
  let lastPushMs = 0;
  let moveHoldDir = 0;
  let moveHoldTimer = null;

  function getPid() {
    return (typeof myPlayerId !== "undefined" && myPlayerId) || window.myPlayerId || null;
  }

  function wsSend(obj) {
    if (typeof window.send === "function") {
      window.send(obj);
    } else if (window._bancalWs && window._bancalWs.readyState === WebSocket.OPEN) {
      window._bancalWs.send(JSON.stringify(obj));
    }
  }

  function avatarSrc(p) {
    if (p && p.selfieBase64) return p.selfieBase64;
    const av = p && p.avatar && String(p.avatar).startsWith("avatar_") ? p.avatar : "avatar_1";
    return `/tv/tex/${av}.jpg?v=5.8`;
  }

  function renderHeartSvg(alive) {
    if (alive) {
      return `<svg width="14" height="14" viewBox="0 0 24 24" fill="#ef4444" stroke="#7f1d1d" stroke-width="1.6" aria-hidden="true"><path d="M12 21s-7.5-4.8-9.6-9.1C.8 8.6 2.7 5 6.4 5c2.1 0 3.7 1.1 5.6 3.1C13.9 6.1 15.5 5 17.6 5c3.7 0 5.6 3.6 4 6.9C19.5 16.2 12 21 12 21z"/></svg>`;
    }
    return `<svg width="14" height="14" viewBox="0 0 24 24" fill="rgba(15,23,42,0.45)" stroke="#cbd5e1" stroke-width="1.6" aria-hidden="true"><path d="M12 21s-7.5-4.8-9.6-9.1C.8 8.6 2.7 5 6.4 5c2.1 0 3.7 1.1 5.6 3.1C13.9 6.1 15.5 5 17.6 5c3.7 0 5.6 3.6 4 6.9C19.5 16.2 12 21 12 21z"/></svg>`;
  }

  function fmtM(m) {
    const v = Math.round((Number(m) || 0) * 10) / 10;
    return (v % 1 === 0 ? v.toFixed(0) : v.toFixed(1).replace(".", ",")) + "m";
  }

  function drawProceduralBlock(ctx, x, y, angle, type, status, scale) {
    const def = SHAPES[type] || SHAPES.T;
    const cs = CELL * scale;
    let fillMain = def.color;
    let fillLight = def.light;
    let fillDark = def.dark;
    let outline = "#2a1a10";

    if (status === "ice") {
      fillMain = "#67c8f7";
      fillLight = "#d7f4ff";
      fillDark = "#2a84b8";
      outline = "#18466b";
    } else if (status === "heavy") {
      fillMain = "#464d59";
      fillLight = "#788294";
      fillDark = "#232830";
      outline = "#101318";
    }

    ctx.save();
    ctx.translate(x, y);
    ctx.rotate(angle);

    ctx.strokeStyle = outline;
    ctx.lineWidth = Math.max(3, 4.5 * scale);
    ctx.lineJoin = "round";
    def.cells.forEach(([cx, cy]) => {
      ctx.strokeRect(cx * cs - cs / 2, cy * cs - cs / 2, cs, cs);
    });

    def.cells.forEach(([cx, cy], idx) => {
      const rx = cx * cs - cs / 2;
      const ry = cy * cs - cs / 2;
      const g = ctx.createLinearGradient(rx, ry, rx, ry + cs);
      g.addColorStop(0, fillLight);
      g.addColorStop(0.24, fillMain);
      g.addColorStop(0.84, fillMain);
      g.addColorStop(1, fillDark);
      ctx.fillStyle = g;
      ctx.fillRect(rx, ry, cs, cs);

      // Tactile top highlight & bottom bevel shadows
      ctx.fillStyle = "rgba(255, 255, 255, 0.24)";
      ctx.fillRect(rx + 1, ry + 1, cs - 2, Math.max(1.5, cs * 0.14));
      ctx.fillStyle = "rgba(0, 0, 0, 0.18)";
      ctx.fillRect(rx + 1, ry + cs - Math.max(1.5, cs * 0.12), cs - 2, Math.max(1.5, cs * 0.12));

      ctx.strokeStyle = "rgba(35, 20, 10, 0.26)";
      ctx.lineWidth = 1;
      ctx.strokeRect(rx + 0.5, ry + 0.5, cs - 1, cs - 1);

      if (status === "ice") {
        ctx.fillStyle = "rgba(255,255,255,0.65)";
        ctx.beginPath();
        ctx.moveTo(rx + cs * 0.15, ry + cs * 0.14);
        ctx.lineTo(rx + cs * 0.56, ry + cs * 0.14);
        ctx.lineTo(rx + cs * 0.22, ry + cs * 0.52);
        ctx.closePath();
        ctx.fill();
      } else if (status === "heavy") {
        ctx.fillStyle = "rgba(15, 23, 42, 0.36)";
        ctx.fillRect(rx + 2, ry + cs * 0.42, cs - 4, cs * 0.16);
        ctx.strokeStyle = "rgba(255,255,255,0.22)";
        ctx.lineWidth = 1.2;
        ctx.beginPath();
        ctx.moveTo(rx + 2, ry + cs * 0.42);
        ctx.lineTo(rx + cs - 2, ry + cs * 0.42);
        ctx.stroke();
      } else {
        ctx.strokeStyle = "rgba(42, 22, 10, 0.22)";
        ctx.lineWidth = 1.1;
        for (let gIdx = 0; gIdx < 2; gIdx++) {
          const gy = ry + cs * (0.34 + gIdx * 0.34);
          ctx.beginPath();
          ctx.moveTo(rx + cs * 0.14, gy);
          ctx.quadraticCurveTo(rx + cs * 0.5, gy + ((idx + gIdx) % 2 === 0 ? -1.8 : 1.8) * scale, rx + cs * 0.86, gy);
          ctx.stroke();
        }
        if (idx === 0 || idx === 3) {
          ctx.strokeStyle = "rgba(58, 37, 21, 0.18)";
          ctx.beginPath();
          ctx.moveTo(rx + cs * 0.15, ry + cs * 0.85);
          ctx.lineTo(rx + cs * 0.85, ry + cs * 0.15);
          ctx.stroke();
        }
      }

      const rOff = cs * 0.17;
      const rRad = Math.max(1.2, 1.7 * scale);
      ctx.fillStyle = status === "heavy" ? "#94a3b8" : (status === "ice" ? "#e0f2fe" : "#3a2515");
      [[rx + rOff, ry + rOff], [rx + cs - rOff, ry + rOff], [rx + rOff, ry + cs - rOff], [rx + cs - rOff, ry + cs - rOff]].forEach(([px, py]) => {
        ctx.beginPath();
        ctx.arc(px, py, rRad, 0, Math.PI * 2);
        ctx.fill();
      });
    });

    ctx.restore();
  }

  function drawNextPreview() {
    const c = document.getElementById("bc-next-canvas");
    const pill = document.querySelector(".bc-m-next-pill");
    const labelSpan = pill ? pill.querySelector("span") : null;
    if (!c) return;
    const isOut = playerState === "ELIMINATED" || lives <= 0;
    if (pill) {
      pill.classList.remove("hidden");
      pill.style.opacity = "1";
    }
    if (labelSpan) {
      labelSpan.textContent = isOut ? "HORS-JEU" : "SUIV.";
      labelSpan.style.color = isOut ? "#991b1b" : "";
    }
    c.classList.toggle("hidden", isOut);
    const banner = document.querySelector(".bc-arena-banner");
    if (banner) {
      banner.textContent = isOut
        ? "MANCHE EN COURS — EN ATTENTE DES RIVAUX"
        : "GLISSE POUR PLACER • TOUCHE POUR PIVOTER";
    }
    const nctx = c.getContext("2d");
    nctx.clearRect(0, 0, c.width, c.height);
    if (isOut) return;
    const status = pendingStatuses.length > 0 ? pendingStatuses[0] : "normal";
    const def = SHAPES[nextPieceType] || SHAPES.T;
    let minX = 9, maxX = -9, minY = 9, maxY = -9;
    def.cells.forEach(([cx, cy]) => {
      minX = Math.min(minX, cx - 0.5); maxX = Math.max(maxX, cx + 0.5);
      minY = Math.min(minY, cy - 0.5); maxY = Math.max(maxY, cy + 0.5);
    });
    const spanW = (maxX - minX) * CELL;
    const spanH = (maxY - minY) * CELL;
    const fitScale = Math.min((c.width - 8) / spanW, (c.height - 6) / spanH, 0.30);
    const midX = ((minX + maxX) * 0.5) * CELL * fitScale;
    const midY = ((minY + maxY) * 0.5) * CELL * fitScale;
    drawProceduralBlock(nctx, c.width / 2 - midX, c.height / 2 - midY, 0, nextPieceType, status, fitScale);
  }

  function createTetrominoBody(type, x, y, angle, status) {
    const def = SHAPES[type] || SHAPES.T;
    const isIce = status === "ice";
    const isHeavy = status === "heavy";
    const baseFriction = difficulty === "unstable" ? 0.42 : 0.68;
    const friction = isIce ? 0.02 : baseFriction;
    const frictionStatic = isIce ? 0.02 : (baseFriction + 0.18);
    const restitution = isIce ? 0.12 : 0.04;
    const density = isHeavy ? 0.006 : 0.002;

    const parts = def.cells.map(([cx, cy]) =>
      Matter.Bodies.rectangle(x + cx * CELL, y + cy * CELL, CELL, CELL, {
        friction,
        frictionStatic,
        restitution,
        density,
        slop: 0.01
      })
    );
    const body = Matter.Body.create({
      parts,
      friction,
      frictionStatic,
      restitution,
      frictionAir: 0.025
    });
    Matter.Body.setDensity(body, density);
    if (angle) Matter.Body.setAngle(body, angle);
    body.bancalType = type;
    body.bancalStatus = status || "normal";
    return body;
  }

  let arenaToastTimer = null;
  function showArenaToast(text, bgCss, durationMs, borderCss, textCss) {
    const toast = document.getElementById("bc-attack-toast");
    const banner = document.querySelector(".bc-arena-banner");
    if (!toast || !text) return;
    if (arenaToastTimer) clearTimeout(arenaToastTimer);
    toast.textContent = text;
    toast.style.background = bgCss || "";
    toast.style.borderColor = borderCss || "";
    toast.style.color = textCss || "";
    toast.classList.remove("hidden");
    banner?.classList.add("hidden");
    arenaToastTimer = setTimeout(() => {
      toast.classList.add("hidden");
      toast.style.background = "";
      toast.style.borderColor = "";
      toast.style.color = "";
      banner?.classList.remove("hidden");
      arenaToastTimer = null;
    }, durationMs || 2600);
  }

  function initPhysicsWorld(restoreBlocks, restoreNextType) {
    stopPhysicsWorld();
    if (typeof Matter === "undefined") return;

    engine = Matter.Engine.create({
      gravity: { x: 0, y: 0.65, scale: 0.001 },
      positionIterations: 10,
      velocityIterations: 8
    });

    platformBody = Matter.Bodies.rectangle(0, 18, PLATFORM_W, 36, {
      isStatic: true,
      friction: 0.88,
      frictionStatic: 1.0,
      restitution: 0.03
    });
    platformBody.isPlatform = true;
    Matter.Composite.add(engine.world, platformBody);

    settledBlocks = [];
    activePiece = null;
    pieceLanded = false;
    fastDrop = false;
    dustParticles = [];
    camY = -120;

    let restoredFalling = null;
    if (Array.isArray(restoreBlocks) && restoreBlocks.length > 0) {
      restoreBlocks.forEach((b) => {
        if (b.status && String(b.status).startsWith("falling")) {
          restoredFalling = b;
          return;
        }
        const body = createTetrominoBody(b.type, b.x, b.y, b.angle || 0, b.status || "normal");
        settledBlocks.push(body);
        Matter.Composite.add(engine.world, body);
      });
      recomputeHeight();
      showArenaToast(
        playerState !== "ELIMINATED" && lives > 0
          ? "Reconnexion réussie — Tour restaurée !"
          : "Reconnexion réussie — En attente",
        "linear-gradient(180deg, #f8eed9 0%, #e5cfa6 100%)",
        3000,
        "#3a2515",
        "#2b190d"
      );
    }

    Matter.Events.on(engine, "collisionStart", (ev) => {
      if (!activePiece || pieceLanded) return;
      for (const pair of ev.pairs) {
        const aParent = pair.bodyA.parent || pair.bodyA;
        const bParent = pair.bodyB.parent || pair.bodyB;
        if (aParent === activePiece || bParent === activePiece) {
          onActivePieceLanded();
          break;
        }
      }
    });

    const hasValidNext = restoreNextType && TYPES.includes(restoreNextType);
    nextPieceType = hasValidNext ? restoreNextType : TYPES[Math.floor(Math.random() * TYPES.length)];
    if (restoredFalling && playerState !== "ELIMINATED" && lives > 0) {
      const topWorldY = -(heightMeters * UNITS_PER_METER);
      const startY = Math.min(topWorldY - 125, -140);
      const st = restoredFalling.status === "falling_heavy"
        ? "heavy"
        : (restoredFalling.status === "falling_ice" ? "ice" : "normal");
      activePiece = createTetrominoBody(restoredFalling.type || nextPieceType, restoredFalling.x || 0, startY, restoredFalling.angle || 0, st);
      Matter.Composite.add(engine.world, activePiece);
      pieceLanded = false;
      fastDrop = false;
      drawNextPreview();
    } else {
      drawNextPreview();
      if (playerState !== "ELIMINATED" && lives > 0) {
        spawnNextPiece();
      }
    }
    startLoop();
  }

  function stopPhysicsWorld() {
    if (rafId) {
      cancelAnimationFrame(rafId);
      rafId = null;
    }
    if (spawnTimeoutId) {
      clearTimeout(spawnTimeoutId);
      spawnTimeoutId = null;
    }
    if (engine) {
      Matter.Events.off(engine);
      Matter.World.clear(engine.world, false);
      Matter.Engine.clear(engine);
      engine = null;
    }
    settledBlocks = [];
    activePiece = null;
  }

  function spawnNextPiece() {
    if (!engine || playerState === "ELIMINATED" || lives <= 0) return;
    if (latestState && latestState.phase !== "PLAYING") return;
    const type = nextPieceType;
    nextPieceType = TYPES[Math.floor(Math.random() * TYPES.length)];
    const status = pendingStatuses.length > 0 ? pendingStatuses.shift() : "normal";
    drawNextPreview();

    const highestWorldY = -(heightMeters * UNITS_PER_METER);
    const spawnY = Math.min(-210, highestWorldY - 175);
    activePiece = createTetrominoBody(type, 0, spawnY, 0, status);
    pieceLanded = false;
    fastDrop = false;
    Matter.Composite.add(engine.world, activePiece);
  }

  function onActivePieceLanded() {
    if (!activePiece || pieceLanded) return;
    pieceLanded = true;
    fastDrop = false;
    if (activePiece.bancalStatus === "heavy") {
      localShakeUntilMs = performance.now() + 550;
      for (let i = 0; i < 12; i++) {
        dustParticles.push({
          x: activePiece.position.x + (Math.random() - 0.5) * 44,
          y: activePiece.position.y + 16,
          vx: (Math.random() - 0.5) * 70,
          vy: -15 - Math.random() * 45,
          life: 0.55
        });
      }
      if (navigator.vibrate && navigator.userActivation?.hasBeenActive) try { navigator.vibrate([45, 25, 45]); } catch (_) {}
    } else if (navigator.vibrate && navigator.userActivation?.hasBeenActive) {
      try { navigator.vibrate(14); } catch (_) {}
    }
    settledBlocks.push(activePiece);
    activePiece = null;

    if (spawnTimeoutId) clearTimeout(spawnTimeoutId);
    spawnTimeoutId = setTimeout(() => {
      spawnTimeoutId = null;
      spawnNextPiece();
    }, 430);
  }

  function recomputeHeight() {
    let minTop = 0;
    settledBlocks.forEach((b) => {
      if (b.position.y < 15 && Math.abs(b.position.x) < 220 && Math.abs(b.velocity.y) < 7.5) {
        minTop = Math.min(minTop, b.bounds.min.y);
      }
    });
    const m = Math.max(0, (-minTop) / UNITS_PER_METER);
    heightMeters = Math.round(m * 10) / 10;
    const hEl = document.getElementById("bc-m-height-val");
    if (hEl) {
      const hDisp = fmtM(heightMeters);
      hEl.textContent = gameMode === "survival" ? hDisp : `${hDisp}/${TARGET_METERS}m`;
    }
  }

  function updateHeartsUi() {
    const el = document.getElementById("bc-m-hearts");
    if (!el) return;
    let html = "";
    for (let i = 0; i < 3; i++) html += renderHeartSvg(i < lives);
    el.innerHTML = html;
  }

  function stepPhysics(dtMs, now) {
    if (!engine) return;

    // Apply hold arrow movement with collision guard
    if (moveHoldDir !== 0 && activePiece && !pieceLanded) {
      tryMoveActivePiece(moveHoldDir * 2.6);
    }

    // Controlled descent before landing
    if (activePiece && !pieceLanded) {
      const vy = fastDrop ? 6.6 : (difficulty === "unstable" ? 1.65 : 1.35);
      Matter.Body.setVelocity(activePiece, { x: 0, y: vy });
      Matter.Body.setAngularVelocity(activePiece, 0);
    }

    // Active wind attack force
    if (now < windUntilMs) {
      const windWave = Math.sin(now / 260) * 0.65 + 0.55; // alternating gusts
      const dir = Math.sin(now / 1400) >= 0 ? 1 : -1;
      const forceScale = difficulty === "unstable" ? 0.00072 : 0.00052;
      settledBlocks.forEach((b) => {
        if (b.position.y < -35) {
          Matter.Body.applyForce(b, b.position, { x: dir * windWave * forceScale * b.mass, y: 0 });
        }
      });
      if (activePiece && !pieceLanded) {
        Matter.Body.setPosition(activePiece, {
          x: Math.max(-135, Math.min(135, activePiece.position.x + dir * 0.65)),
          y: activePiece.position.y
        });
      }
    }

    Matter.Engine.update(engine, dtMs);

    // Check blocks fallen off platform
    const surviving = [];
    let lostLife = false;
    settledBlocks.forEach((b) => {
      if (b.position.y > 58 || Math.abs(b.position.x) > 250) {
        Matter.Composite.remove(engine.world, b);
        if (lives > 0 && playerState !== "ELIMINATED") {
          lives = Math.max(0, lives - 1);
          lostLife = true;
          localShakeUntilMs = now + 500;
          if (lives === 0) {
            playerState = "ELIMINATED";
            if (activePiece) {
              Matter.Composite.remove(engine.world, activePiece);
              activePiece = null;
            }
          }
        }
      } else {
        surviving.push(b);
      }
    });
    settledBlocks = surviving;

    if (lostLife) {
      updateHeartsUi();
      if (navigator.vibrate && navigator.userActivation?.hasBeenActive) try { navigator.vibrate([60, 40, 60]); } catch (_) {}
      pushStateNow(true);
    }

    recomputeHeight();
    if (gameMode === "race30" && heightMeters >= TARGET_METERS && playerState === "BUILDING") {
      playerState = "WON";
      pushStateNow(true);
    }
  }

  function pushStateNow(force) {
    const pid = getPid();
    if (!pid || !latestState || latestState.phase !== "PLAYING") return;
    const now = performance.now();
    if (!force && now - lastPushMs < 78) return; // ~12.8 Hz
    lastPushMs = now;

    const blocksDto = settledBlocks.slice(-55).map((b) => ({
      type: b.bancalType || "T",
      x: Math.round(b.position.x * 10) / 10,
      y: Math.round(b.position.y * 10) / 10,
      angle: Math.round(b.angle * 1000) / 1000,
      status: b.bancalStatus || "normal"
    }));
    if (activePiece) {
      const fStat = activePiece.bancalStatus === "heavy"
        ? "falling_heavy"
        : (activePiece.bancalStatus === "ice" ? "falling_ice" : "falling");
      blocksDto.push({
        type: activePiece.bancalType || "T",
        x: Math.round(activePiece.position.x * 10) / 10,
        y: Math.round(activePiece.position.y * 10) / 10,
        angle: Math.round(activePiece.angle * 1000) / 1000,
        status: fStat
      });
    }

    wsSend({
      type: "bancal_push",
      playerId: pid,
      height: heightMeters,
      lives,
      state: playerState,
      nextType: nextPieceType,
      blocks: blocksDto
    });
  }

  function renderArenaCanvas(now) {
    const canvas = document.getElementById("bancal-play-canvas");
    if (!canvas) return;
    const rect = canvas.getBoundingClientRect();
    if (rect.width < 10 || rect.height < 10) return;

    const dpr = Math.min(window.devicePixelRatio || 1, 2);
    const targetW = Math.round(rect.width * dpr);
    const targetH = Math.round(rect.height * dpr);
    if (canvas.width !== targetW || canvas.height !== targetH) {
      canvas.width = targetW;
      canvas.height = targetH;
    }

    const ctx = canvas.getContext("2d");
    const cw = rect.width;
    const ch = rect.height;
    ctx.save();
    ctx.scale(dpr, dpr);
    ctx.clearRect(0, 0, cw, ch);

    // Soft auto-fit scale keeps the FULL tower, stone masonry base & wooden dock visible from 0m to 30m!
    const baseScale = Math.min(cw / 352, 1.12);
    const towerSpanWorld = Math.max(225, heightMeters * UNITS_PER_METER + 135);
    const fitScale = (ch - 92) / towerSpanWorld;
    const scale = Math.min(baseScale, Math.max(0.54, fitScale));
    const originX = cw * 0.56;
    const desiredBottomScreenY = ch - 52;
    const targetCamY = -(desiredBottomScreenY - ch * 0.55) / scale;
    camY += (targetCamY - camY) * 0.22;

    let shakeX = 0, shakeY = 0;
    if (now < localShakeUntilMs) {
      shakeX = Math.sin(now * 0.08) * 5;
      shakeY = Math.cos(now * 0.07) * 4;
    }

    // World->Screen transform
    const worldToScreenY = (wy) => ch * 0.55 + (wy - camY) * scale;

    // 1. Illustrated Sky Backdrop, Paper Texture Grain, Soft Clouds & Corner Pennants matching TV
    const skyG = ctx.createLinearGradient(0, 0, 0, ch);
    skyG.addColorStop(0, "#6d98b0");
    skyG.addColorStop(0.55, "#b7cdd4");
    skyG.addColorStop(0.84, "#edd4ac");
    skyG.addColorStop(1, "#e2bf8b");
    ctx.fillStyle = skyG;
    ctx.fillRect(0, 0, cw, ch);

    // Subtle sunlit horizon bloom
    const sunG = ctx.createRadialGradient(cw * 0.58, ch * 0.78, 12, cw * 0.58, ch * 0.78, cw * 0.68);
    sunG.addColorStop(0, "rgba(255, 245, 214, 0.42)");
    sunG.addColorStop(1, "rgba(255, 245, 214, 0)");
    ctx.fillStyle = sunG;
    ctx.fillRect(0, 0, cw, ch);

    // Soft illustrated clouds drifting across sky (TV style)
    const tSec = now / 1000;
    [
      { bx: cw * 0.34, y: ch * 0.20, s: 0.42, spd: 3.5 },
      { bx: cw * 0.80, y: ch * 0.32, s: 0.38, spd: -2.8 },
      { bx: cw * 0.28, y: ch * 0.52, s: 0.34, spd: 2.2 }
    ].forEach((cl) => {
      const cxCloud = ((cl.bx + tSec * cl.spd) % (cw + 120)) - 40;
      ctx.save();
      ctx.translate(cxCloud, cl.y);
      ctx.scale(cl.s, cl.s);
      ctx.beginPath();
      ctx.moveTo(-78, 22);
      ctx.bezierCurveTo(-96, 22, -98, -4, -72, -10);
      ctx.bezierCurveTo(-66, -42, -22, -52, 4, -30);
      ctx.bezierCurveTo(28, -50, 68, -36, 70, -8);
      ctx.bezierCurveTo(96, -2, 92, 22, 68, 22);
      ctx.closePath();
      ctx.fillStyle = "rgba(253, 247, 234, 0.84)";
      ctx.fill();
      ctx.strokeStyle = "rgba(104, 88, 70, 0.38)";
      ctx.lineWidth = 2.6;
      ctx.stroke();
      ctx.restore();
    });

    // Top-right corner festive bunting string
    ctx.save();
    ctx.strokeStyle = "#4d3520";
    ctx.lineWidth = 1.6;
    ctx.beginPath();
    ctx.moveTo(cw * 0.62, 0);
    ctx.quadraticCurveTo(cw * 0.82, 24, cw, 10);
    ctx.stroke();
    const flagCols = ["#d93e3e", "#eab32a", "#36b6d3", "#ea7b28"];
    for (let fi = 0; fi < 5; fi++) {
      const u = 0.14 + fi * 0.18;
      const fx = cw * 0.62 + (cw * 0.38) * u;
      const fy = (2 * (1 - u) * u * 24) + (u * u * 10);
      ctx.beginPath();
      ctx.moveTo(fx - 6, fy);
      ctx.lineTo(fx + 6, fy + 2);
      ctx.lineTo(fx - 1, fy + 13);
      ctx.closePath();
      ctx.fillStyle = flagCols[fi % flagCols.length];
      ctx.fill();
      ctx.strokeStyle = "#3a2515";
      ctx.lineWidth = 1;
      ctx.stroke();
    }
    ctx.restore();

    ctx.save();
    ctx.translate(shakeX, shakeY);

    // 30m Finish Line in world space (kept cleanly below top toast/banner strip!)
    if (gameMode !== "survival") {
      const finishScreenY = worldToScreenY(-TARGET_METERS * UNITS_PER_METER);
      if (finishScreenY > 42 && finishScreenY < ch - 26) {
        ctx.save();
        ctx.setLineDash([10, 7]);
        ctx.strokeStyle = "#8b5b32";
        ctx.lineWidth = 2.5;
        ctx.beginPath();
        ctx.moveTo(42, finishScreenY);
        ctx.lineTo(cw - 10, finishScreenY);
        ctx.stroke();
        ctx.setLineDash([]);
        ctx.fillStyle = "#5c391c";
        ctx.font = "900 12px 'Trebuchet MS', sans-serif";
        ctx.textAlign = "right";
        ctx.fillText("ARRIVÉE • 30m", cw - 14, finishScreenY - 6);
        ctx.restore();
      }
    }

    // Bottom wooden scaffolding floor plank matching TV stage deck
    const deckTopY = ch - 22;
    const deckGrad = ctx.createLinearGradient(0, deckTopY, 0, ch);
    deckGrad.addColorStop(0, "#c28c56");
    deckGrad.addColorStop(1, "#7d4c26");
    ctx.fillStyle = deckGrad;
    ctx.fillRect(0, deckTopY, cw, 22);
    ctx.strokeStyle = "#2d1a0d";
    ctx.lineWidth = 2;
    ctx.beginPath();
    ctx.moveTo(0, deckTopY); ctx.lineTo(cw, deckTopY);
    ctx.stroke();
    for (let sx = 28; sx < cw; sx += 44) {
      ctx.strokeStyle = "rgba(45, 26, 13, 0.36)";
      ctx.beginPath();
      ctx.moveTo(sx, deckTopY); ctx.lineTo(sx - 6, ch);
      ctx.stroke();
    }

    // Grounded timber support legs + cross diagonal brace + Stone platform masonry
    const platTopY = worldToScreenY(0);
    const platW = PLATFORM_W * scale;
    const px0 = originX - platW / 2;
    const legH = Math.max(0, deckTopY - (platTopY + 24 * scale));
    if (legH > 1) {
      const legOff = platW * 0.34;
      ctx.fillStyle = "#7a4c26";
      ctx.strokeStyle = "#2d1a0d";
      ctx.lineWidth = 2;
      [originX - legOff, originX + legOff].forEach((lx) => {
        ctx.fillRect(lx - 5, platTopY + 22 * scale, 10, legH + 2);
        ctx.strokeRect(lx - 5, platTopY + 22 * scale, 10, legH + 2);
      });
      if (legH > 10) {
        ctx.strokeStyle = "#4d2f16";
        ctx.lineWidth = 2.2;
        ctx.beginPath();
        ctx.moveTo(originX - legOff + 4, platTopY + 24 * scale);
        ctx.lineTo(originX + legOff - 4, deckTopY - 1);
        ctx.moveTo(originX + legOff - 4, platTopY + 24 * scale);
        ctx.lineTo(originX - legOff + 4, deckTopY - 1);
        ctx.stroke();
      }
    }
    const pg = ctx.createLinearGradient(px0, platTopY, px0, platTopY + 34 * scale);
    pg.addColorStop(0, "#c2b097");
    pg.addColorStop(0.5, "#938068");
    pg.addColorStop(1, "#625343");
    ctx.beginPath();
    ctx.moveTo(px0 + 6, platTopY);
    ctx.lineTo(px0 + platW - 6, platTopY);
    ctx.lineTo(px0 + platW, platTopY + 10);
    ctx.lineTo(px0 + platW - 12, platTopY + 30 * scale);
    ctx.lineTo(px0 + 12, platTopY + 30 * scale);
    ctx.lineTo(px0, platTopY + 10);
    ctx.closePath();
    ctx.fillStyle = pg;
    ctx.fill();
    ctx.strokeStyle = "#35261a";
    ctx.lineWidth = 2.5;
    ctx.stroke();
    ctx.strokeStyle = "rgba(40, 26, 15, 0.34)";
    ctx.lineWidth = 1.4;
    ctx.beginPath();
    ctx.moveTo(px0 + 4, platTopY + 15 * scale);
    ctx.lineTo(px0 + platW - 4, platTopY + 15 * scale);
    [0.28, 0.54, 0.78].forEach((f) => {
      ctx.moveTo(px0 + platW * f, platTopY + 6);
      ctx.lineTo(px0 + platW * f, platTopY + 15 * scale);
    });
    ctx.stroke();
    ctx.fillStyle = "#c89b62";
    ctx.strokeStyle = "#35261a";
    ctx.fillRect(px0 - 2, platTopY - 3, platW + 4, 8);
    ctx.strokeRect(px0 - 2, platTopY - 3, platW + 4, 8);

    // Timber crane boom + trolley pulley wheel + iron hook gripping active falling piece
    if (activePiece && !pieceLanded) {
      const ax = originX + activePiece.position.x * scale;
      const ay = worldToScreenY(activePiece.position.y);
      const topOffset = computeBlockTopOffsetPx(activePiece, scale);
      const pieceTopY = ay + topOffset;
      const halfW = (activePiece.bounds.max.x - activePiece.bounds.min.x) * 0.5 * scale;
      const jibY = 24;
      ctx.save();
      // Left crane jib beam extending to trolley above active piece
      const beamEndX = Math.max(originX + 40, ax + 18);
      ctx.fillStyle = "#a56d3d";
      ctx.strokeStyle = "#2d1a0d";
      ctx.lineWidth = 2;
      ctx.beginPath();
      ctx.moveTo(0, jibY - 4);
      ctx.lineTo(beamEndX, jibY + 2);
      ctx.lineTo(beamEndX, jibY + 10);
      ctx.lineTo(0, jibY + 8);
      ctx.closePath();
      ctx.fill();
      ctx.stroke();

      // Pulley trolley block on crane jib
      ctx.fillStyle = "#64748b";
      ctx.fillRect(ax - 7, jibY + 3, 14, 9);
      ctx.strokeRect(ax - 7, jibY + 3, 14, 9);

      // Braided cable + iron hook
      const hookEndY = Math.max(jibY + 16, pieceTopY - 3);
      ctx.strokeStyle = "#2d1a0d";
      ctx.lineWidth = 3.2;
      ctx.beginPath();
      ctx.moveTo(ax, jibY + 12);
      ctx.lineTo(ax, hookEndY);
      ctx.stroke();
      ctx.strokeStyle = "#e2ab62";
      ctx.lineWidth = 1.2;
      ctx.beginPath();
      ctx.moveTo(ax, jibY + 12);
      ctx.lineTo(ax, hookEndY);
      ctx.stroke();

      ctx.beginPath();
      ctx.arc(ax, hookEndY + 3.5, 4.8, 0, Math.PI * 1.45);
      ctx.strokeStyle = "#1f2937";
      ctx.lineWidth = 2.6;
      ctx.stroke();
      ctx.setLineDash([5, 5]);
      ctx.strokeStyle = "rgba(37, 99, 235, 0.35)";
      ctx.lineWidth = 1.5;
      ctx.beginPath();
      ctx.moveTo(ax - halfW, ay + 10);
      ctx.lineTo(ax - halfW, platTopY);
      ctx.moveTo(ax + halfW, ay + 10);
      ctx.lineTo(ax + halfW, platTopY);
      ctx.stroke();
      ctx.restore();
    }

    // Settled blocks
    settledBlocks.forEach((b) => {
      drawProceduralBlock(
        ctx,
        originX + b.position.x * scale,
        worldToScreenY(b.position.y),
        b.angle,
        b.bancalType || "T",
        b.bancalStatus || "normal",
        scale
      );
    });

    // Active falling piece
    if (activePiece) {
      drawProceduralBlock(
        ctx,
        originX + activePiece.position.x * scale,
        worldToScreenY(activePiece.position.y),
        activePiece.angle,
        activePiece.bancalType || "T",
        activePiece.bancalStatus || "normal",
        scale
      );
    }

    // Dust impact particles
    dustParticles.forEach((dp) => {
      ctx.fillStyle = `rgba(214, 198, 168, ${Math.max(0, dp.life * 1.4)})`;
      ctx.beginPath();
      ctx.arc(originX + dp.x * scale, worldToScreenY(dp.y), 5 * scale, 0, Math.PI * 2);
      ctx.fill();
    });

    // Active incoming wind / ice FX on mobile canvas
    if (now < windUntilMs) {
      const t = now / 1000;
      ctx.save();
      for (let i = 0; i < 6; i++) {
        const gy = 55 + ((i * 68) % Math.max(120, ch - 80));
        const gx = ((t * 280 + i * 95) % (cw + 80)) - 60;
        ctx.strokeStyle = "rgba(255,255,255,0.68)";
        ctx.lineWidth = 2.6;
        ctx.lineCap = "round";
        ctx.beginPath();
        ctx.moveTo(gx - 38, gy);
        ctx.quadraticCurveTo(gx, gy - 8, gx + 28, gy);
        ctx.stroke();
      }
      ctx.restore();
    }
    if (now < iceFxUntilMs && playerState !== "ELIMINATED" && lives > 0) {
      const t = now / 1000;
      ctx.save();
      for (let b = 0; b < 9; b++) {
        const fx = 50 + ((b * 43 + Math.sin(t * 2 + b) * 18) % Math.max(80, cw - 70));
        const fy = 40 + ((t * 48 + b * 46) % Math.max(100, ch - 72));
        const sr = 6.5 + (b % 3) * 2.2;
        ctx.save();
        ctx.translate(fx, fy);
        ctx.rotate(t * 0.9 + b);
        ctx.strokeStyle = "#0284c7";
        ctx.lineWidth = 3.0;
        ctx.lineCap = "round";
        for (let k = 0; k < 3; k++) {
          ctx.rotate(Math.PI / 3);
          ctx.beginPath();
          ctx.moveTo(-sr, 0); ctx.lineTo(sr, 0);
          ctx.stroke();
        }
        ctx.strokeStyle = "#e0f2fe";
        ctx.lineWidth = 1.5;
        for (let k = 0; k < 3; k++) {
          ctx.rotate(Math.PI / 3);
          ctx.beginPath();
          ctx.moveTo(-sr, 0); ctx.lineTo(sr, 0);
          ctx.moveTo(-sr * 0.52, -2.2); ctx.lineTo(-sr * 0.28, 0); ctx.lineTo(-sr * 0.52, 2.2);
          ctx.moveTo(sr * 0.52, -2.2); ctx.lineTo(sr * 0.28, 0); ctx.lineTo(sr * 0.52, 2.2);
          ctx.stroke();
        }
        ctx.fillStyle = "#ffffff";
        ctx.beginPath();
        ctx.arc(0, 0, 2, 0, Math.PI * 2);
        ctx.fill();
        ctx.restore();
      }
      ctx.restore();
    }

    ctx.restore(); // end shake

    function computeBlockTopOffsetPx(piece, sc) {
      const def = SHAPES[piece.bancalType] || SHAPES.T;
      const ang = piece.angle || 0;
      const c = Math.cos(ang), s = Math.sin(ang);
      let minRy = 0;
      for (const [cx, cy] of def.cells) {
        const ry = (cx * s + cy * c) * CELL - CELL * 0.52;
        if (ry < minRy) minRy = ry;
      }
      return minRy * sc;
    }

    // Riveted wooden carpenter's height ruler on left
    const rulerX = 10;
    const rulerW = 26;
    const rulerTop = 34;
    const rulerH = ch - 60;
    const rGrad = ctx.createLinearGradient(rulerX, rulerTop, rulerX + rulerW, rulerTop);
    rGrad.addColorStop(0, "#f2dfb9");
    rGrad.addColorStop(1, "#d9bd8c");
    ctx.fillStyle = rGrad;
    ctx.strokeStyle = "#4d311a";
    ctx.lineWidth = 2.2;
    ctx.fillRect(rulerX, rulerTop, rulerW, rulerH);
    ctx.strokeRect(rulerX, rulerTop, rulerW, rulerH);
    // Top/bottom metal rivets on ruler
    [[rulerX + 5, rulerTop + 5], [rulerX + rulerW - 5, rulerTop + 5], [rulerX + 5, rulerTop + rulerH - 5], [rulerX + rulerW - 5, rulerTop + rulerH - 5]].forEach(([rx, ry]) => {
      ctx.beginPath();
      ctx.arc(rx, ry, 2.2, 0, Math.PI * 2);
      ctx.fillStyle = "#646d7a";
      ctx.fill();
      ctx.strokeStyle = "#241911";
      ctx.lineWidth = 1;
      ctx.stroke();
    });
    for (let m = 0; m <= 36; m += 2) {
      const sy = worldToScreenY(-m * UNITS_PER_METER);
      if (sy > rulerTop + 4 && sy < rulerTop + rulerH - 4) {
        const isMajor = m > 0 && m % 5 === 0;
        ctx.beginPath();
        ctx.moveTo(rulerX + (isMajor ? 16 : 19), sy);
        ctx.lineTo(rulerX + rulerW, sy);
        ctx.stroke();
        if (isMajor && sy > rulerTop + 10 && sy < rulerTop + rulerH - 10) {
          ctx.fillStyle = "#5c3a1e";
          ctx.font = "800 8px 'Trebuchet MS', sans-serif";
          ctx.textAlign = "center";
          ctx.textBaseline = "middle";
          ctx.fillText(`${m}`, rulerX + 8.5, sy);
        }
      }
    }
    // Current height pointer badge positioned right of graduated numbers so 5/10/15/20/25/30 NEVER get occluded
    const hBadgeTxt = fmtM(heightMeters);
    const ptrY = Math.max(rulerTop + 14, Math.min(rulerTop + rulerH - 14, worldToScreenY(-heightMeters * UNITS_PER_METER)));
    const badgeStart = rulerX + rulerW - 1;
    ctx.fillStyle = "#6b4222";
    ctx.strokeStyle = "#2c1c12";
    ctx.lineWidth = 1.8;
    ctx.beginPath();
    ctx.moveTo(badgeStart - 5, ptrY);
    ctx.lineTo(badgeStart + 4, ptrY - 10);
    ctx.lineTo(badgeStart + 44, ptrY - 10);
    ctx.quadraticCurveTo(badgeStart + 48, ptrY - 10, badgeStart + 48, ptrY - 6);
    ctx.lineTo(badgeStart + 48, ptrY + 6);
    ctx.quadraticCurveTo(badgeStart + 48, ptrY + 10, badgeStart + 44, ptrY + 10);
    ctx.lineTo(badgeStart + 4, ptrY + 10);
    ctx.closePath();
    ctx.fill();
    ctx.stroke();
    ctx.fillStyle = "#fff9eb";
    ctx.font = "900 9.5px 'Trebuchet MS', sans-serif";
    ctx.textAlign = "center";
    ctx.textBaseline = "middle";
    ctx.fillText(hBadgeTxt, badgeStart + 25, ptrY);

    // Eliminated banner on canvas (riveted crimson wood plank — never a flat rectangle)
    if (playerState === "ELIMINATED" || lives <= 0) {
      const boxW = Math.min(cw - 32, 326);
      const bx = (cw - boxW) / 2;
      const by = ch * 0.43 - 34;
      const bh = 68;
      const rr = 12;
      ctx.save();
      ctx.shadowColor = "rgba(20, 8, 2, 0.55)";
      ctx.shadowBlur = 12;
      ctx.shadowOffsetY = 4;
      ctx.beginPath();
      ctx.moveTo(bx + rr, by);
      ctx.lineTo(bx + boxW - rr, by);
      ctx.quadraticCurveTo(bx + boxW, by, bx + boxW, by + rr);
      ctx.lineTo(bx + boxW, by + bh - rr);
      ctx.quadraticCurveTo(bx + boxW, by + bh, bx + boxW - rr, by + bh);
      ctx.lineTo(bx + rr, by + bh);
      ctx.quadraticCurveTo(bx, by + bh, bx, by + bh - rr);
      ctx.lineTo(bx, by + rr);
      ctx.quadraticCurveTo(bx, by, bx + rr, by);
      ctx.closePath();
      const bgGrad = ctx.createLinearGradient(bx, by, bx, by + bh);
      bgGrad.addColorStop(0, "#b91c1c");
      bgGrad.addColorStop(1, "#7f1d1d");
      ctx.fillStyle = bgGrad;
      ctx.fill();
      ctx.restore();

      ctx.save();
      ctx.lineWidth = 3;
      ctx.strokeStyle = "#3a2515";
      ctx.stroke();
      ctx.lineWidth = 1.6;
      ctx.strokeStyle = "#fde047";
      ctx.stroke();
      [[bx + 9, by + 9], [bx + boxW - 9, by + 9], [bx + 9, by + bh - 9], [bx + boxW - 9, by + bh - 9]].forEach(([rx, ry]) => {
        ctx.beginPath();
        ctx.arc(rx, ry, 3, 0, Math.PI * 2);
        ctx.fillStyle = "#94a3b8";
        ctx.fill();
        ctx.strokeStyle = "#241911";
        ctx.lineWidth = 1.2;
        ctx.stroke();
      });
      ctx.fillStyle = "#ffffff";
      ctx.font = "900 16px 'BancalDisplay', 'Trebuchet MS', sans-serif";
      ctx.textAlign = "center";
      ctx.textBaseline = "middle";
      ctx.fillText("TOUR EFFONDRÉE !", cw / 2, by + 24);
      ctx.fillStyle = "#fef08a";
      ctx.font = "800 12.5px 'Trebuchet MS', sans-serif";
      ctx.fillText("Attends la prochaine manche...", cw / 2, by + 47);
      ctx.restore();
    }

    ctx.restore();
  }

  function startLoop() {
    if (rafId) cancelAnimationFrame(rafId);
    lastFrameMs = performance.now();
    accumulatorMs = 0;

    function tick(now) {
      const elapsed = Math.min(50, now - lastFrameMs);
      lastFrameMs = now;
      accumulatorMs += elapsed;

      while (accumulatorMs >= 16.666) {
        stepPhysics(16.666, now);
        dustParticles.forEach((dp) => {
          dp.x += dp.vx * 0.016;
          dp.y += dp.vy * 0.016;
          dp.vy += 120 * 0.016;
          dp.life -= 0.016;
        });
        dustParticles = dustParticles.filter((dp) => dp.life > 0);
        accumulatorMs -= 16.666;
      }

      renderArenaCanvas(now);
      updateAttackCooldownUi(now);
      pushStateNow(false);

      if (latestState && latestState.phase === "PLAYING") {
        rafId = requestAnimationFrame(tick);
      } else {
        rafId = null;
      }
    }
    rafId = requestAnimationFrame(tick);
  }

  function updateAttackCooldownUi(now) {
    const remMs = Math.max(0, attackCooldownUntilMs - now);
    const remSec = Math.ceil(remMs / 1000);
    const isOut = playerState === "ELIMINATED" || lives <= 0;
    const disabled = remMs > 0 || isOut;
    ["wind", "ice", "heavy"].forEach((k) => {
      const btn = document.getElementById(`btn-bc-atk-${k}`);
      const cd = document.getElementById(`bc-cd-${k}`);
      if (btn) btn.disabled = disabled;
      if (cd) {
        cd.classList.toggle("hidden", remMs <= 0 || isOut);
        if (remMs > 0 && !isOut) cd.textContent = `${remSec}s`;
      }
    });
    ["btn-bc-left", "btn-bc-rotate", "btn-bc-right", "btn-bc-drop"].forEach((id) => {
      const el = document.getElementById(id);
      if (el) el.disabled = isOut;
    });
  }

  function openAttackPopup(type, anchorRatio) {
    if (!latestState || !latestState.attacksEnabled) return;
    if (performance.now() < attackCooldownUntilMs) return;
    if (playerState === "ELIMINATED" || lives <= 0) return;

    selectedAttackType = type;
    const popup = document.getElementById("bc-attack-popup");
    const titleEl = document.getElementById("bc-popup-title");
    const listEl = document.getElementById("bc-popup-targets");
    if (!popup || !listEl) return;

    popup.style.setProperty("--arrow-left", anchorRatio);
    const labelMap = { WIND: "VENT", ICE: "GLISSADE", HEAVY: "POIDS LOURD" };
    if (titleEl) titleEl.textContent = `ENVOYER ${labelMap[type] || type} À :`;

    const pid = getPid();
    const others = (latestState.players || [])
      .filter((p) => p.id !== pid && p.state !== "ELIMINATED" && p.lives > 0)
      .sort((a, b) => (b.height || 0) - (a.height || 0));

    if (others.length === 0) {
      listEl.innerHTML = `<div style="font-size:12px;font-weight:800;padding:6px;">Aucun adversaire actif !</div>`;
    } else {
      const leader = others[0];
      let html = `
        <button class="bc-target-btn leader" type="button" data-target-id="${leader.id}">
          <div class="bc-target-top">
            <img class="bc-target-av" src="${avatarSrc(leader)}" alt="" />
            <svg width="13" height="13" viewBox="0 0 24 24" fill="#b45309" stroke="#78350f" stroke-width="1.5"><polygon points="12 2 15.09 8.26 22 9.27 17 14.14 18.18 21.02 12 17.77 5.82 21.02 7 14.14 2 9.27 8.91 8.26 12 2"/></svg>
            <span>RIVAL N°1</span>
          </div>
          <div class="bc-target-h">${escHtml(leader.name).toUpperCase().slice(0, 9)} (${fmtM(leader.height || 0)})</div>
        </button>
      `;
      others.filter((p) => p.id !== leader.id).forEach((p) => {
        html += `
          <button class="bc-target-btn" type="button" data-target-id="${p.id}">
            <div class="bc-target-top">
              <img class="bc-target-av" src="${avatarSrc(p)}" alt="" />
              <span>${escHtml(p.name).toUpperCase().slice(0, 8)}</span>
            </div>
            <div class="bc-target-h">(${fmtM(p.height || 0)})</div>
          </button>
        `;
      });
      listEl.innerHTML = html;

      listEl.querySelectorAll(".bc-target-btn").forEach((btn) => {
        btn.onclick = () => {
          const targetId = btn.dataset.targetId;
          if (!targetId || !selectedAttackType) return;
          wsSend({
            type: "sendAttack",
            from: getPid(),
            to: targetId,
            attackType: selectedAttackType
          });
          attackCooldownUntilMs = performance.now() + 6500;
          if (navigator.vibrate && navigator.userActivation?.hasBeenActive) try { navigator.vibrate(25); } catch (_) {}
          closeAttackPopup();
        };
      });
    }

    popup.classList.remove("hidden");
    resetPopupAutoClose();
  }

  function resetPopupAutoClose() {
    if (popupAutoCloseTimer) clearTimeout(popupAutoCloseTimer);
    popupAutoCloseTimer = setTimeout(() => {
      closeAttackPopup();
    }, 4800);
  }

  function closeAttackPopup() {
    if (popupAutoCloseTimer) {
      clearTimeout(popupAutoCloseTimer);
      popupAutoCloseTimer = null;
    }
    selectedAttackType = null;
    document.getElementById("bc-attack-popup")?.classList.add("hidden");
  }

  function escHtml(s) {
    return String(s || "").replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;");
  }

  function handleIncomingAttack(ev) {
    const pid = getPid();
    if (!ev || (ev.toId && pid && ev.toId !== pid)) return;
    if (playerState === "ELIMINATED" || lives <= 0) return;
    if (ev.seq && ev.seq <= lastSeenAttackSeq) return;
    if (ev.seq) lastSeenAttackSeq = ev.seq;

    const atk = (ev.attackType || "").toUpperCase();
    const now = performance.now();
    let label = "";
    if (atk === "WIND") {
      windUntilMs = now + 4800;
      label = `${ev.fromName || "Un rival"} souffle du VENT !`;
    } else if (atk === "ICE") {
      iceFxUntilMs = now + 6000;
      pendingStatuses.push("ice", "ice", "ice");
      // Also freeze top 2 settled blocks
      settledBlocks.slice(-2).forEach((b) => {
        b.bancalStatus = "ice";
        b.parts.forEach((part) => {
          part.friction = 0.02;
          part.frictionStatic = 0.02;
          part.restitution = 0.12;
        });
      });
      drawNextPreview();
      label = `${ev.fromName || "Un rival"} envoie GLISSADE !`;
    } else if (atk === "HEAVY") {
      pendingStatuses.unshift("heavy");
      drawNextPreview();
      label = `${ev.fromName || "Un rival"} lâche un POIDS LOURD !`;
    }

    if (label) {
      const atkBg = atk === "WIND"
        ? "linear-gradient(180deg, #fee2e2 0%, #fecaca 100%)"
        : (atk === "ICE"
          ? "linear-gradient(180deg, #e0f2fe 0%, #bae6fd 100%)"
          : "linear-gradient(180deg, #e2e8f0 0%, #cbd5e1 100%)");
      const atkBorder = atk === "WIND" ? "#991b1b" : (atk === "ICE" ? "#0369a1" : "#334155");
      const atkText = atk === "WIND" ? "#991b1b" : (atk === "ICE" ? "#0369a1" : "#1e293b");
      showArenaToast(label, atkBg, 2600, atkBorder, atkText);
    }
    if (navigator.vibrate && navigator.userActivation?.hasBeenActive) try { navigator.vibrate([40, 20, 40]); } catch (_) {}
  }

  function tryMoveActivePiece(dx) {
    if (!activePiece || pieceLanded || !engine) return false;
    const prevX = activePiece.position.x;
    const nextX = Math.max(-106, Math.min(106, prevX + dx));
    Matter.Body.setPosition(activePiece, { x: nextX, y: activePiece.position.y });
    if (settledBlocks.length > 0 && Matter.Query.collides(activePiece, settledBlocks).length > 0) {
      Matter.Body.setPosition(activePiece, { x: prevX, y: activePiece.position.y });
      return false;
    }
    return true;
  }

  function tryRotateActivePiece() {
    if (!activePiece || pieceLanded || !engine) return false;
    Matter.Body.rotate(activePiece, Math.PI / 2);
    if (settledBlocks.length > 0 && Matter.Query.collides(activePiece, settledBlocks).length > 0) {
      Matter.Body.rotate(activePiece, -Math.PI / 2);
      return false;
    }
    return true;
  }

  function bindControls() {
    if (controlsBound && document.getElementById("btn-bc-rotate")?.dataset.bound) return;
    controlsBound = true;

    const rotateBtn = document.getElementById("btn-bc-rotate");
    if (rotateBtn) {
      rotateBtn.dataset.bound = "1";
      rotateBtn.onclick = () => {
        tryRotateActivePiece();
      };
    }

    const bindMoveBtn = (id, dir) => {
      const btn = document.getElementById(id);
      if (!btn) return;
      const start = (e) => {
        e.preventDefault();
        moveHoldDir = dir;
        tryMoveActivePiece(dir * 10);
      };
      const stop = () => { if (moveHoldDir === dir) moveHoldDir = 0; };
      btn.onpointerdown = start;
      btn.onpointerup = stop;
      btn.onpointercancel = stop;
      btn.onpointerleave = stop;
    };
    bindMoveBtn("btn-bc-left", -1);
    bindMoveBtn("btn-bc-right", 1);

    const dropBtn = document.getElementById("btn-bc-drop");
    if (dropBtn) {
      dropBtn.onpointerdown = (e) => {
        e.preventDefault();
        if (activePiece && !pieceLanded) fastDrop = true;
      };
    }

    // Direct touch drag & tap-to-rotate on canvas
    const canvas = document.getElementById("bancal-play-canvas");
    if (canvas && !canvas.dataset.bound) {
      canvas.dataset.bound = "1";
      let pointerDown = false;
      let startX = 0, startY = 0, lastX = 0, movedDist = 0, downAt = 0;
      canvas.onpointerdown = (e) => {
        pointerDown = true;
        startX = lastX = e.clientX;
        startY = e.clientY;
        movedDist = 0;
        downAt = performance.now();
        try { canvas.setPointerCapture(e.pointerId); } catch (_) {}
      };
      canvas.onpointermove = (e) => {
        if (!pointerDown || !activePiece || pieceLanded) return;
        const dx = e.clientX - lastX;
        lastX = e.clientX;
        movedDist += Math.abs(dx) + Math.abs(e.clientY - startY) * 0.2;
        const rect = canvas.getBoundingClientRect();
        const scale = Math.min(rect.width / 315, 1.25) || 1;
        tryMoveActivePiece(dx / scale);
        if (e.clientY - startY > 46) {
          fastDrop = true;
        }
      };
      canvas.onpointerup = () => {
        if (!pointerDown) return;
        pointerDown = false;
        const dt = performance.now() - downAt;
        if (movedDist < 9 && dt < 260) {
          tryRotateActivePiece();
        }
      };
      canvas.onpointercancel = () => { pointerDown = false; };
    }

    // Attack buttons
    document.getElementById("btn-bc-atk-wind")?.addEventListener("click", () => openAttackPopup("WIND", "17%"));
    document.getElementById("btn-bc-atk-ice")?.addEventListener("click", () => openAttackPopup("ICE", "50%"));
    document.getElementById("btn-bc-atk-heavy")?.addEventListener("click", () => openAttackPopup("HEAVY", "83%"));
    document.getElementById("btn-bc-popup-close")?.addEventListener("click", closeAttackPopup);
    document.getElementById("bc-popup-targets")?.addEventListener("scroll", resetPopupAutoClose);

    // Lobby & End buttons
    document.getElementById("btn-bc-m-race")?.addEventListener("click", () => wsSend({ type: "bancal_config", bancalMode: "race30" }));
    document.getElementById("btn-bc-m-surv")?.addEventListener("click", () => wsSend({ type: "bancal_config", bancalMode: "survival" }));
    document.getElementById("btn-bc-d-norm")?.addEventListener("click", () => wsSend({ type: "bancal_config", bancalDifficulty: "normal" }));
    document.getElementById("btn-bc-d-inst")?.addEventListener("click", () => wsSend({ type: "bancal_config", bancalDifficulty: "unstable" }));
    document.getElementById("btn-bc-atk-tog")?.addEventListener("click", () => {
      const next = !(latestState && latestState.attacksEnabled);
      wsSend({ type: "bancal_config", bancalAttacks: next });
    });
    document.getElementById("btn-bc-start-round")?.addEventListener("click", () => wsSend({ type: "bancal_action", action: "start_round" }));
    document.getElementById("btn-bc-next-round")?.addEventListener("click", () => wsSend({ type: "bancal_action", action: "next_round" }));
    document.getElementById("btn-bc-back-salon")?.addEventListener("click", () => wsSend({ type: "return_lobby" }));
    document.getElementById("btn-bc-salon")?.addEventListener("click", () => wsSend({ type: "return_lobby" }));
  }

  function update(st) {
    if (!st) return;
    if (!document.getElementById("screen-bancal")) {
      window._lastBancalState = st;
      return;
    }
    latestState = st;
    difficulty = st.difficulty || "normal";
    gameMode = st.mode || "race30";
    bindControls();

    const pid = getPid();
    const me = (st.players || []).find((p) => p.id === pid);
    const isHostUser = !!(me && me.isHost);
    const isPlaying = st.phase === "PLAYING";
    document.body.classList.toggle("bancal-playing-ui", isPlaying);

    const avEl = document.getElementById("bc-m-avatar");
    if (avEl && me) avEl.src = avatarSrc(me);
    const nameEl = document.getElementById("bc-m-name");
    if (nameEl) nameEl.textContent = (me ? me.name : "JOUEUR").toUpperCase();
    const roundEl = document.getElementById("bc-m-round-chip");
    if (roundEl) {
      roundEl.textContent = st.phase === "LOBBY"
        ? "SALON PRÊT"
        : (st.phase === "GAME_OVER" ? "PODIUM FINAL" : `MANCHE ${st.round || 1}/${st.totalRounds || 3}`);
    }
    const heartsWrap = document.getElementById("bc-m-hearts");
    if (heartsWrap) heartsWrap.classList.toggle("hidden", !isPlaying);
    const salonBtn = document.getElementById("btn-bc-salon");
    if (salonBtn) salonBtn.classList.toggle("hidden", !isHostUser);

    const tVal = document.getElementById("bc-m-timer-val");
    const tPill = document.getElementById("bc-m-timer-pill");
    const sec = st.timeRemainingSec ?? 120;
    if (tVal) {
      tVal.textContent = `${String(Math.floor(sec / 60)).padStart(2, "0")}:${String(sec % 60).padStart(2, "0")}`;
    }
    if (tPill) tPill.classList.toggle("panic", !!st.panicMode);

    const viewPlay = document.getElementById("bc-view-play");
    const playDeck = document.getElementById("bc-play-deck");
    const viewLobby = document.getElementById("bc-view-lobby");
    const viewEnd = document.getElementById("bc-view-end");
    document.querySelector(".bc-m-height-pill")?.classList.toggle("hidden", !isPlaying);
    document.querySelector(".bc-m-next-row")?.classList.toggle("hidden", !isPlaying);

    if (st.phase === "LOBBY") {
      stopPhysicsWorld();
      closeAttackPopup();
      currentRoundKey = "";
      viewPlay?.classList.add("hidden");
      playDeck?.classList.add("hidden");
      viewEnd?.classList.add("hidden");
      viewLobby?.classList.remove("hidden");

      const lp = document.getElementById("bc-lobby-players");
      if (lp) {
        lp.innerHTML = (st.players || []).map((p) => `
          <div class="bc-lobby-chip">
            <img src="${avatarSrc(p)}" alt="" />
            <span>${escHtml(p.name)}</span>
          </div>
        `).join("");
      }
      document.getElementById("bc-lobby-host-box")?.classList.toggle("hidden", !isHostUser);
      document.getElementById("bc-lobby-guest-wait")?.classList.toggle("hidden", isHostUser);
      document.getElementById("btn-bc-m-race")?.classList.toggle("selected", st.mode !== "survival");
      document.getElementById("btn-bc-m-surv")?.classList.toggle("selected", st.mode === "survival");
      document.getElementById("btn-bc-d-norm")?.classList.toggle("selected", st.difficulty !== "unstable");
      document.getElementById("btn-bc-d-inst")?.classList.toggle("selected", st.difficulty === "unstable");
      const atkBtn = document.getElementById("btn-bc-atk-tog");
      if (atkBtn) {
        atkBtn.classList.toggle("selected", !!st.attacksEnabled);
        atkBtn.textContent = st.attacksEnabled ? "Attaques : OUI" : "Attaques : NON";
      }
      const startBtn = document.getElementById("btn-bc-start-round");
      if (startBtn) startBtn.disabled = (st.players || []).length < 2;
    } else if (st.phase === "PLAYING") {
      viewLobby?.classList.add("hidden");
      viewEnd?.classList.add("hidden");
      viewPlay?.classList.remove("hidden");
      playDeck?.classList.remove("hidden");
      document.getElementById("bc-attack-row")?.classList.toggle("hidden", !st.attacksEnabled);

      const roundKey = `${st.round}`;
      if (currentRoundKey !== roundKey) {
        currentRoundKey = roundKey;
        lives = me ? me.lives : 3;
        heightMeters = me ? (me.height || 0) : 0;
        playerState = me && me.lives <= 0 ? "ELIMINATED" : "BUILDING";
        pendingStatuses = [];
        windUntilMs = 0;
        iceFxUntilMs = 0;
        attackCooldownUntilMs = 0;
        initPhysicsWorld(me && Array.isArray(me.blocks) ? me.blocks : null, me ? me.nextType : null);
      } else if (me && playerState !== "ELIMINATED" && lives > 0 && me.activeAttackSeq && me.activeAttackSeq > lastSeenAttackSeq && me.activeAttack) {
        handleIncomingAttack({
          seq: me.activeAttackSeq,
          toId: me.id,
          attackType: me.activeAttack,
          fromName: "Un rival"
        });
      }
      updateHeartsUi();
      drawNextPreview();
      recomputeHeight();
    } else {
      // ROUND_END or GAME_OVER
      stopPhysicsWorld();
      closeAttackPopup();
      currentRoundKey = "";
      viewLobby?.classList.add("hidden");
      viewPlay?.classList.add("hidden");
      playDeck?.classList.add("hidden");
      viewEnd?.classList.remove("hidden");

      const isFinal = st.phase === "GAME_OVER";
      const endTitle = document.getElementById("bc-end-title");
      const endSub = document.getElementById("bc-end-sub");
      if (endTitle) endTitle.textContent = isFinal ? "PODIUM FINAL !" : `MANCHE ${st.round || 1} TERMINÉE !`;
      const sorted = [...(st.players || [])].sort((a, b) =>
        isFinal
          ? ((b.score - a.score) || (a.rank - b.rank) || ((b.height || 0) - (a.height || 0)))
          : ((a.rank - b.rank) || ((b.height || 0) - (a.height || 0)))
      );
      const winner = sorted[0];
      const runnerUp = sorted[1];
      const coLead = !!(winner && runnerUp && (isFinal ? winner.score === runnerUp.score : (winner.rank && winner.rank === runnerUp.rank)));
      if (endSub && winner) {
        endSub.textContent = coLead
          ? (isFinal ? `Égalité en tête avec ${winner.score} pts !` : "Égalité en tête de la manche !")
          : (isFinal ? `${winner.name} remporte la partie avec ${winner.score} pts !` : `${winner.name} gagne la manche !`);
      }
      const listEl = document.getElementById("bc-end-standings");
      if (listEl) {
        let compRank = 1;
        const ranks = sorted.map((p, idx) => {
          if (idx > 0) {
            const prev = sorted[idx - 1];
            const tied = isFinal ? (p.score === prev.score) : (p.rank && prev.rank && p.rank === prev.rank);
            if (!tied) compRank = idx + 1;
          }
          return compRank;
        });
        listEl.innerHTML = sorted.map((p, idx) => {
          const r = ranks[idx];
          const isTied = ranks.filter((x) => x === r).length > 1;
          const medalCls = r === 1 ? "r1" : (r === 2 ? "r2" : (r === 3 ? "r3" : ""));
          const medalTxt = r === 1 ? "1er" : `${r}e`;
          const exHtml = isTied ? `<span class="bc-ex-aequo-pill">EX-ÆQUO</span>` : "";
          const wobbleHtml = p.id === st.wobbliestPlayerId
            ? `<span class="bc-wobble-pill">Bancale !</span>`
            : "";
          const hTxt = isFinal ? `M${st.round || st.totalRounds || 3} : ${fmtM(p.height || 0)}` : fmtM(p.height || 0);
          return `
            <div class="bc-rank-row ${p.id === pid ? "me" : ""}">
              <div class="bc-rank-left">
                <span class="bc-rank-medal ${medalCls}">${medalTxt}</span>
                <img class="bc-rank-av" src="${avatarSrc(p)}" alt="" />
                <span>${escHtml(p.name)}</span>
                ${exHtml}
                ${wobbleHtml}
              </div>
              <span>${hTxt} • ${p.score} pts</span>
            </div>
          `;
        }).join("");
      }
      const hostBox = document.getElementById("bc-end-host-actions");
      if (hostBox) hostBox.classList.toggle("hidden", !isHostUser);
      const nextBtn = document.getElementById("btn-bc-next-round");
      if (nextBtn) {
        if (isFinal) {
          nextBtn.textContent = "REJOUER UNE PARTIE";
          nextBtn.onclick = () => wsSend({ type: "bancal_action", action: "restart" });
        } else {
          nextBtn.textContent = (st.round || 1) < (st.totalRounds || 3) ? "MANCHE SUIVANTE" : "VOIR LE PODIUM FINAL";
          nextBtn.onclick = () => wsSend({ type: "bancal_action", action: "next_round" });
        }
      }
    }
  }

  window.bindBancalControls = bindControls;
  window.BancalUI = {
    update,
    onAttackIncoming: handleIncomingAttack,
    stop: stopPhysicsWorld
  };

  if (window._lastBancalState) {
    update(window._lastBancalState);
  }
})();
