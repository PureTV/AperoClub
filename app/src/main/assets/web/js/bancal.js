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
      g.addColorStop(1, fillDark);
      ctx.fillStyle = g;
      ctx.fillRect(rx, ry, cs, cs);

      ctx.strokeStyle = "rgba(35, 20, 10, 0.22)";
      ctx.lineWidth = 1;
      ctx.strokeRect(rx + 0.5, ry + 0.5, cs - 1, cs - 1);

      if (status === "ice") {
        ctx.fillStyle = "rgba(255,255,255,0.6)";
        ctx.beginPath();
        ctx.moveTo(rx + cs * 0.16, ry + cs * 0.14);
        ctx.lineTo(rx + cs * 0.52, ry + cs * 0.14);
        ctx.lineTo(rx + cs * 0.22, ry + cs * 0.48);
        ctx.closePath();
        ctx.fill();
      } else if (status === "heavy") {
        ctx.strokeStyle = "rgba(255,255,255,0.18)";
        ctx.lineWidth = 1.2;
        ctx.beginPath();
        ctx.moveTo(rx + cs * 0.2, ry + cs * 0.22);
        ctx.lineTo(rx + cs * 0.8, ry + cs * 0.22);
        ctx.stroke();
      } else {
        ctx.strokeStyle = "rgba(42, 22, 10, 0.2)";
        ctx.lineWidth = 1.1;
        for (let gIdx = 0; gIdx < 2; gIdx++) {
          const gy = ry + cs * (0.34 + gIdx * 0.34);
          ctx.beginPath();
          ctx.moveTo(rx + cs * 0.14, gy);
          ctx.quadraticCurveTo(rx + cs * 0.5, gy + ((idx + gIdx) % 2 === 0 ? -1.5 : 1.5) * scale, rx + cs * 0.86, gy);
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
    if (!c) return;
    const nctx = c.getContext("2d");
    nctx.clearRect(0, 0, c.width, c.height);
    const status = pendingStatuses.length > 0 ? pendingStatuses[0] : "normal";
    drawProceduralBlock(nctx, c.width / 2, c.height / 2 + 1, 0, nextPieceType, status, 0.33);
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

  function initPhysicsWorld(restoreBlocks) {
    stopPhysicsWorld();
    if (typeof Matter === "undefined") return;

    engine = Matter.Engine.create({
      gravity: { x: 0, y: 0.72, scale: 0.001 }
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

    if (Array.isArray(restoreBlocks) && restoreBlocks.length > 0) {
      restoreBlocks.forEach((b) => {
        if (b.status === "falling") return;
        const body = createTetrominoBody(b.type, b.x, b.y, b.angle || 0, b.status || "normal");
        settledBlocks.push(body);
        Matter.Composite.add(engine.world, body);
      });
      recomputeHeight();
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

    nextPieceType = TYPES[Math.floor(Math.random() * TYPES.length)];
    drawNextPreview();
    if (playerState !== "ELIMINATED" && lives > 0) {
      spawnNextPiece();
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
      if (navigator.vibrate) try { navigator.vibrate([45, 25, 45]); } catch (_) {}
    } else if (navigator.vibrate) {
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
      if (b.position.y < 15) {
        const speed = Math.hypot(b.velocity.x, b.velocity.y);
        if (speed < 3.6) {
          minTop = Math.min(minTop, b.bounds.min.y);
        }
      }
    });
    const m = Math.max(0, (-minTop) / UNITS_PER_METER);
    heightMeters = Math.round(m * 10) / 10;
    const hEl = document.getElementById("bc-m-height-val");
    if (hEl) {
      const hDisp = heightMeters % 1 === 0 ? heightMeters.toFixed(0) : heightMeters.toFixed(1);
      hEl.textContent = gameMode === "survival" ? `${hDisp}m` : `${hDisp}m / ${TARGET_METERS}m`;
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

    // Apply hold arrow movement
    if (moveHoldDir !== 0 && activePiece && !pieceLanded) {
      const nextX = Math.max(-135, Math.min(135, activePiece.position.x + moveHoldDir * 2.7));
      Matter.Body.setPosition(activePiece, { x: nextX, y: activePiece.position.y });
    }

    // Controlled descent before landing
    if (activePiece && !pieceLanded) {
      const vy = fastDrop ? 8.4 : (difficulty === "unstable" ? 1.85 : 1.5);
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
      if (b.position.y > 145 || Math.abs(b.position.x) > 320) {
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
      if (navigator.vibrate) try { navigator.vibrate([60, 40, 60]); } catch (_) {}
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
      blocksDto.push({
        type: activePiece.bancalType || "T",
        x: Math.round(activePiece.position.x * 10) / 10,
        y: Math.round(activePiece.position.y * 10) / 10,
        angle: Math.round(activePiece.angle * 1000) / 1000,
        status: "falling"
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

    // Compute scale so 300 canonical units fit cleanly with ruler on left
    const scale = Math.min(cw / 315, 1.35);
    const originX = cw * 0.53;
    const targetCamY = Math.min(-115, -(heightMeters * UNITS_PER_METER) - 105);
    camY += (targetCamY - camY) * 0.1;

    let shakeX = 0, shakeY = 0;
    if (now < localShakeUntilMs) {
      shakeX = Math.sin(now * 0.08) * 5;
      shakeY = Math.cos(now * 0.07) * 4;
    }

    // World->Screen transform
    const worldToScreenY = (wy) => ch * 0.60 + (wy - camY) * scale;

    ctx.save();
    ctx.translate(shakeX, shakeY);

    // 30m Finish Line in world space
    if (gameMode !== "survival") {
      const finishScreenY = worldToScreenY(-TARGET_METERS * UNITS_PER_METER);
      if (finishScreenY > 10 && finishScreenY < ch - 10) {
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

    // Stone platform
    const platTopY = worldToScreenY(0);
    const platW = PLATFORM_W * scale;
    const px0 = originX - platW / 2;
    const pg = ctx.createLinearGradient(px0, platTopY, px0, platTopY + 34 * scale);
    pg.addColorStop(0, "#b8a68e");
    pg.addColorStop(1, "#6b5a49");
    ctx.beginPath();
    ctx.moveTo(px0 + 6, platTopY);
    ctx.lineTo(px0 + platW - 6, platTopY);
    ctx.lineTo(px0 + platW, platTopY + 10);
    ctx.lineTo(px0 + platW - 12, platTopY + 32 * scale);
    ctx.lineTo(px0 + 12, platTopY + 32 * scale);
    ctx.lineTo(px0, platTopY + 10);
    ctx.closePath();
    ctx.fillStyle = pg;
    ctx.fill();
    ctx.strokeStyle = "#35261a";
    ctx.lineWidth = 2.5;
    ctx.stroke();
    ctx.fillStyle = "#c89b62";
    ctx.fillRect(px0 - 2, platTopY - 3, platW + 4, 8);
    ctx.strokeRect(px0 - 2, platTopY - 3, platW + 4, 8);

    // Drop vertical alignment guides for active piece
    if (activePiece && !pieceLanded) {
      const ax = originX + activePiece.position.x * scale;
      const ay = worldToScreenY(activePiece.position.y);
      const halfW = (activePiece.bounds.max.x - activePiece.bounds.min.x) * 0.5 * scale;
      ctx.save();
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
    if (now < iceFxUntilMs) {
      const t = now / 1000;
      for (let b = 0; b < 8; b++) {
        const bx = 50 + ((b * 43 + Math.sin(t * 2 + b) * 18) % Math.max(80, cw - 70));
        const by = ch - ((t * 55 + b * 48) % Math.max(100, ch - 30));
        ctx.beginPath();
        ctx.arc(bx, by, 5 + (b % 3) * 2, 0, Math.PI * 2);
        ctx.fillStyle = "rgba(186, 230, 253, 0.45)";
        ctx.fill();
        ctx.strokeStyle = "rgba(56, 189, 248, 0.85)";
        ctx.lineWidth = 1.4;
        ctx.stroke();
      }
    }

    ctx.restore(); // end shake

    // Left vertical wooden height ruler
    const rulerX = 10;
    const rulerTop = 34;
    const rulerH = ch - 52;
    ctx.fillStyle = "#e6cfa4";
    ctx.strokeStyle = "#4d311a";
    ctx.lineWidth = 2;
    ctx.fillRect(rulerX, rulerTop, 22, rulerH);
    ctx.strokeRect(rulerX, rulerTop, 22, rulerH);
    for (let m = 0; m <= 36; m += 2) {
      const sy = worldToScreenY(-m * UNITS_PER_METER);
      if (sy > rulerTop + 4 && sy < rulerTop + rulerH - 4) {
        ctx.beginPath();
        ctx.moveTo(rulerX + 12, sy);
        ctx.lineTo(rulerX + 22, sy);
        ctx.stroke();
      }
    }
    // Current height pointer badge on ruler
    const ptrY = Math.max(rulerTop + 14, Math.min(rulerTop + rulerH - 14, worldToScreenY(-heightMeters * UNITS_PER_METER)));
    ctx.fillStyle = "#6b4222";
    ctx.strokeStyle = "#2c1c12";
    ctx.beginPath();
    ctx.moveTo(rulerX + 2, ptrY - 10);
    ctx.lineTo(rulerX + 36, ptrY - 10);
    ctx.lineTo(rulerX + 44, ptrY);
    ctx.lineTo(rulerX + 36, ptrY + 10);
    ctx.lineTo(rulerX + 2, ptrY + 10);
    ctx.closePath();
    ctx.fill();
    ctx.stroke();
    ctx.fillStyle = "#fff9eb";
    ctx.font = "900 10px 'Trebuchet MS', sans-serif";
    ctx.textAlign = "center";
    ctx.textBaseline = "middle";
    ctx.fillText(`${Math.round(heightMeters)}m`, rulerX + 21, ptrY);

    // Eliminated banner on canvas
    if (playerState === "ELIMINATED" || lives <= 0) {
      ctx.fillStyle = "rgba(153, 27, 27, 0.88)";
      ctx.fillRect(20, ch * 0.44 - 24, cw - 40, 48);
      ctx.strokeStyle = "#fde047";
      ctx.lineWidth = 2.5;
      ctx.strokeRect(20, ch * 0.44 - 24, cw - 40, 48);
      ctx.fillStyle = "#ffffff";
      ctx.font = "900 17px 'Trebuchet MS', sans-serif";
      ctx.textAlign = "center";
      ctx.fillText("TOUR EFFONDRÉE ! ATTENDS LA MANCHE...", cw / 2, ch * 0.44);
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
    const disabled = remMs > 0 || playerState === "ELIMINATED" || lives <= 0;
    ["wind", "ice", "heavy"].forEach((k) => {
      const btn = document.getElementById(`btn-bc-atk-${k}`);
      const cd = document.getElementById(`bc-cd-${k}`);
      if (btn) btn.disabled = disabled;
      if (cd) {
        cd.classList.toggle("hidden", remMs <= 0);
        if (remMs > 0) cd.textContent = `${remSec}s`;
      }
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
      const hmLeader = Math.round((leader.height || 0) * 10) / 10;
      let html = `
        <button class="bc-target-btn leader" type="button" data-target-id="${leader.id}">
          <div class="bc-target-top">
            <svg width="13" height="13" viewBox="0 0 24 24" fill="#b45309" stroke="#78350f" stroke-width="1.5"><polygon points="12 2 15.09 8.26 22 9.27 17 14.14 18.18 21.02 12 17.77 5.82 21.02 7 14.14 2 9.27 8.91 8.26 12 2"/></svg>
            <span>LEADER</span>
          </div>
          <div class="bc-target-h">${escHtml(leader.name).slice(0, 9)} - ${hmLeader}m</div>
        </button>
      `;
      others.forEach((p) => {
        const hm = Math.round((p.height || 0) * 10) / 10;
        html += `
          <button class="bc-target-btn" type="button" data-target-id="${p.id}">
            <div class="bc-target-top">
              <img class="bc-target-av" src="${avatarSrc(p)}" alt="" />
              <span>${escHtml(p.name).toUpperCase().slice(0, 8)}</span>
            </div>
            <div class="bc-target-h">(${hm}m)</div>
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
          if (navigator.vibrate) try { navigator.vibrate(25); } catch (_) {}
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
    }, 3000);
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

    const toast = document.getElementById("bc-attack-toast");
    if (toast && label) {
      toast.textContent = label;
      toast.classList.remove("hidden");
      setTimeout(() => toast.classList.add("hidden"), 2600);
    }
    if (navigator.vibrate) try { navigator.vibrate([40, 20, 40]); } catch (_) {}
  }

  function bindControls() {
    if (controlsBound && document.getElementById("btn-bc-rotate")?.dataset.bound) return;
    controlsBound = true;

    const rotateBtn = document.getElementById("btn-bc-rotate");
    if (rotateBtn) {
      rotateBtn.dataset.bound = "1";
      rotateBtn.onclick = () => {
        if (activePiece && !pieceLanded) {
          Matter.Body.rotate(activePiece, Math.PI / 2);
        }
      };
    }

    const bindMoveBtn = (id, dir) => {
      const btn = document.getElementById(id);
      if (!btn) return;
      const start = (e) => {
        e.preventDefault();
        moveHoldDir = dir;
        if (activePiece && !pieceLanded) {
          const nx = Math.max(-135, Math.min(135, activePiece.position.x + dir * 10));
          Matter.Body.setPosition(activePiece, { x: nx, y: activePiece.position.y });
        }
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
        const scale = Math.min(rect.width / 315, 1.35) || 1;
        const nx = Math.max(-135, Math.min(135, activePiece.position.x + dx / scale));
        Matter.Body.setPosition(activePiece, { x: nx, y: activePiece.position.y });
        if (e.clientY - startY > 46) {
          fastDrop = true;
        }
      };
      canvas.onpointerup = (e) => {
        if (!pointerDown) return;
        pointerDown = false;
        const dt = performance.now() - downAt;
        if (movedDist < 9 && dt < 260 && activePiece && !pieceLanded) {
          Matter.Body.rotate(activePiece, Math.PI / 2);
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
    latestState = st;
    difficulty = st.difficulty || "normal";
    gameMode = st.mode || "race30";
    bindControls();

    const pid = getPid();
    const me = (st.players || []).find((p) => p.id === pid);
    const isHostUser = !!(me && me.isHost);

    const avEl = document.getElementById("bc-m-avatar");
    if (avEl && me) avEl.src = avatarSrc(me);
    const nameEl = document.getElementById("bc-m-name");
    if (nameEl) nameEl.textContent = (me ? me.name : "JOUEUR").toUpperCase();
    const roundEl = document.getElementById("bc-m-round-chip");
    if (roundEl) roundEl.textContent = `MANCHE ${st.round || 1}/${st.totalRounds || 3}`;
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
        atkBtn.textContent = st.attacksEnabled ? "Attaques : ON" : "Attaques : OFF";
      }
      const startBtn = document.getElementById("btn-bc-start-round");
      if (startBtn) startBtn.disabled = (st.players || []).length < 2;
      updateHeartsUi();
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
        updateHeartsUi();
        initPhysicsWorld(me && Array.isArray(me.blocks) ? me.blocks : null);
      } else if (me && me.activeAttackSeq && me.activeAttackSeq > lastSeenAttackSeq && me.activeAttack) {
        handleIncomingAttack({
          seq: me.activeAttackSeq,
          toId: me.id,
          attackType: me.activeAttack,
          fromName: "Un rival"
        });
      }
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
      const sorted = [...(st.players || [])].sort((a, b) => (isFinal ? b.score - a.score : a.rank - b.rank));
      const winner = sorted[0];
      if (endSub && winner) {
        endSub.textContent = isFinal
          ? `${winner.name} remporte la partie avec ${winner.score} pts !`
          : `${winner.name} gagne la manche !`;
      }
      const listEl = document.getElementById("bc-end-standings");
      if (listEl) {
        listEl.innerHTML = sorted.map((p, idx) => {
          const hm = Math.round((p.height || 0) * 10) / 10;
          const badge = p.id === st.wobbliestPlayerId ? " · Tour la plus bancale !" : "";
          return `
            <div class="bc-rank-row ${p.id === pid ? "me" : ""}">
              <span>#${idx + 1} ${escHtml(p.name)}${badge}</span>
              <span>${hm}m • ${p.score} pts</span>
            </div>
          `;
        }).join("");
      }
      const hostBox = document.getElementById("bc-end-host-actions");
      if (hostBox) hostBox.classList.toggle("hidden", !isHostUser);
      const nextBtn = document.getElementById("btn-bc-next-round");
      if (nextBtn) {
        nextBtn.textContent = (st.round || 1) < (st.totalRounds || 3) ? "MANCHE SUIVANTE ▶" : "VOIR LE PODIUM FINAL ▶";
        if (isFinal) {
          nextBtn.textContent = "REJOUER UNE PARTIE";
          nextBtn.onclick = () => wsSend({ type: "bancal_action", action: "restart" });
        } else {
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
