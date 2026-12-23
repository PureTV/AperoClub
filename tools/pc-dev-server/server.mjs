import http from "node:http";
import fs from "node:fs";
import path from "node:path";
import crypto from "node:crypto";
import { fileURLToPath } from "node:url";
import { PokerEngine } from "./poker-engine.mjs";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const ROOT = path.resolve(__dirname, "..", "..");
const WEB_DIR = path.join(ROOT, "app", "src", "main", "assets", "web");
const TV_DIR = path.join(ROOT, "app", "src", "main", "assets", "tv");
const PORT = 8090;

const TILES = [
  { index: 0, title: "DÉPART", subtitle: "Fin de manche", type: "DEPART", amount: 1, targetColors: [] },
  { index: 1, title: "Boire 1 coup", subtitle: "", type: "DRINK_SELF", amount: 1, targetColors: [] },
  { index: 2, title: "Boire 2 coups", subtitle: "", type: "DRINK_SELF", amount: 2, targetColors: [] },
  { index: 3, title: "CARTE", subtitle: "Piochez une carte", type: "CARD", amount: 1, targetColors: [] },
  { index: 4, title: "Bleu & Vert", subtitle: "ne boivent pas", type: "COLORS_EXEMPT", amount: 1, targetColors: ["BLUE", "GREEN"] },
  { index: 5, title: "Personne", subtitle: "ne boit", type: "NO_ONE_DRINKS", amount: 1, targetColors: [] },
  { index: 6, title: "Vert boit", subtitle: "1 coup", type: "COLORS_DRINK", amount: 1, targetColors: ["GREEN"] },
  { index: 7, title: "Violet boit", subtitle: "2 coups", type: "COLORS_DRINK", amount: 2, targetColors: ["PURPLE"] },
  { index: 8, title: "Retour", subtitle: "case Départ", type: "RETURN_DEPART", amount: 1, targetColors: [] },
  { index: 9, title: "AA", subtitle: "Alcooliques Anonymes (2 tours)", type: "AA", amount: 1, targetColors: [] },
  { index: 10, title: "Rouge boit", subtitle: "1 coup", type: "COLORS_DRINK", amount: 1, targetColors: ["RED"] },
  { index: 11, title: "Reculer", subtitle: "de 3 cases", type: "MOVE_BACK", amount: 3, targetColors: [] },
  { index: 12, title: "Donner", subtitle: "2 coups", type: "GIVE_DRINKS", amount: 2, targetColors: [] },
  { index: 13, title: "Blanc & Jaune", subtitle: "boivent", type: "COLORS_DRINK", amount: 1, targetColors: ["WHITE", "YELLOW"] },
  { index: 14, title: "CARTE", subtitle: "Piochez une carte", type: "CARD", amount: 1, targetColors: [] },
  { index: 15, title: "Boire 1 coup", subtitle: "et rejouer", type: "DRINK_AND_REPLAY", amount: 1, targetColors: [] },
  { index: 16, title: "Bleu boit", subtitle: "2 coups", type: "COLORS_DRINK", amount: 2, targetColors: ["BLUE"] },
  { index: 17, title: "Vos voisins", subtitle: "boivent", type: "NEIGHBORS_BOTH", amount: 1, targetColors: [] },
  { index: 18, title: "Bonne Descente", subtitle: "Vous: 2 | Autres: 3", type: "BONNE_DESCENTE", amount: 2, targetColors: [] },
  { index: 19, title: "Blanc & Violet", subtitle: "boivent", type: "COLORS_DRINK", amount: 1, targetColors: ["WHITE", "PURPLE"] },
  { index: 20, title: "Violet & Jaune", subtitle: "boivent 2 coups", type: "COLORS_DRINK", amount: 2, targetColors: ["PURPLE", "YELLOW"] },
  { index: 21, title: "Bleu & Vert", subtitle: "boivent", type: "COLORS_DRINK", amount: 1, targetColors: ["BLUE", "GREEN"] },
  { index: 22, title: "CARTE", subtitle: "Piochez une carte", type: "CARD", amount: 1, targetColors: [] },
  { index: 23, title: "Boire 1", subtitle: "verre entier", type: "DRINK_SELF", amount: 5, targetColors: [] },
  { index: 24, title: "Reculer", subtitle: "de 2 cases", type: "MOVE_BACK", amount: 2, targetColors: [] },
  { index: 25, title: "Dernière", subtitle: "position", type: "RETURN_LAST_POS", amount: 1, targetColors: [] },
  { index: 26, title: "Avancer", subtitle: "de 1 ou 6 cases", type: "MOVE_FORWARD_CHOICE", amount: 1, targetColors: [], choiceOptions: [1, 6] },
  { index: 27, title: "BISTRO", subtitle: "Pause au comptoir", type: "BISTRO", amount: 1, targetColors: [] },
  { index: 28, title: "Voisin droite", subtitle: "boit 2 coups", type: "NEIGHBOR_RIGHT", amount: 2, targetColors: [] },
  { index: 29, title: "CARTE", subtitle: "Piochez une carte", type: "CARD", amount: 1, targetColors: [] },
  { index: 30, title: "Jaune, Bleu, Violet", subtitle: "ne boivent pas", type: "COLORS_EXEMPT", amount: 1, targetColors: ["YELLOW", "BLUE", "PURPLE"] },
  { index: 31, title: "Tout le monde", subtitle: "boit sauf vous", type: "ALL_EXCEPT_SELF", amount: 1, targetColors: [] },
  { index: 32, title: "Rouge & Vert", subtitle: "boivent", type: "COLORS_DRINK", amount: 1, targetColors: ["RED", "GREEN"] },
  { index: 33, title: "Échanger place", subtitle: "avec le dernier", type: "SWAP_LAST", amount: 1, targetColors: [] },
  { index: 34, title: "Avancer de", subtitle: "2 ou 4 cases", type: "MOVE_FORWARD_CHOICE", amount: 1, targetColors: [], choiceOptions: [2, 4] },
  { index: 35, title: "Choisir avec qui", subtitle: "trinquer (2 coups)", type: "CHOOSE_TOAST", amount: 2, targetColors: [] }
];

const MIME = {
  ".html": "text/html; charset=utf-8",
  ".css": "text/css; charset=utf-8",
  ".js": "application/javascript; charset=utf-8",
  ".json": "application/json; charset=utf-8",
  ".jpg": "image/jpeg",
  ".jpeg": "image/jpeg",
  ".png": "image/png",
  ".svg": "image/svg+xml",
  ".wav": "audio/wav",
  ".ogg": "audio/ogg"
};

const DEMO_PLAYERS = [
  { player: { id: "p1", name: "Alex", color: "RED", avatar: "avatar_1", isHost: true, isBot: false }, position: 0, previousPosition: 0, aaTurnsLeft: 0, finishedRound: false },
  { player: { id: "p2", name: "Bot 1", color: "BLUE", avatar: "avatar_3", isHost: false, isBot: true }, position: 2, previousPosition: 0, aaTurnsLeft: 0, finishedRound: false },
  { player: { id: "p3", name: "Bot 2", color: "GREEN", avatar: "avatar_4", isHost: false, isBot: true }, position: 5, previousPosition: 0, aaTurnsLeft: 0, finishedRound: false }
];

let currentMode = "lobby";
let pokerEngine = null;

const BOT_AVATARS = [
  { hat: "sheriff", hair: "short", hairColor: "#3a2414", skin: "#c9936b", shirt: "#a63c2b" },
  { hat: "bowler", hair: "wavy", hairColor: "#e0b75e", skin: "#f5d4bc", shirt: "#c74c5b" },
  { hat: "bandana", hair: "curly", hairColor: "#1d1a18", skin: "#8d5837", shirt: "#3a6b4c" },
  { hat: "cow", hair: "bun", hairColor: "#9c622c", skin: "#e8be9e", shirt: "#6a4c93" },
  { hat: "none", hair: "mohawk", hairColor: "#b84225", skin: "#f5d4bc", shirt: "#2f6f7e" },
  { hat: "sheriff", hair: "short", hairColor: "#1d1a18", skin: "#f5d4bc", shirt: "#2b3a4a" },
  { hat: "cowboy", hair: "wavy", hairColor: "#d8dce0", skin: "#e8be9e", shirt: "#8c5a2b" }
];

const lobbyState = {
  type: "lobby_state",
  phase: "LOBBY",
  players: [],
  hostId: null,
  selectedGameId: "poker",
  pokerFormat: "normal",
  availableGames: [
    { id: "drunkopoly", name: "Drunkopoly", description: "Plateau illustré, Dé 3D & Cartes", minPlayers: 2, maxPlayers: 6 },
    { id: "poker", name: "Poker Saloon", description: "Texas Hold'em 3D · Normal, Flash & Cash", minPlayers: 2, maxPlayers: 8 }
  ]
};

let gameState = {
  type: "game_state",
  gameId: "drunkopoly",
  phase: "WAITING_FOR_ROLL",
  players: JSON.parse(JSON.stringify(DEMO_PLAYERS)),
  currentTurnIndex: 0,
  lastDiceRoll: 5,
  currentTile: TILES[0],
  drawnCard: null,
  cardRevealed: false,
  statusBanner: "Au tour d'Alex de lancer le dé !",
  validations: [],
  choicePrompt: null,
  roundNumber: 1
};

function buildDemoState(phase) {
  const players = JSON.parse(JSON.stringify(DEMO_PLAYERS));
  if (phase === "dice") {
    return { ...gameState, phase: "ROLLING_DICE", players, currentTurnIndex: 0, lastDiceRoll: 4, currentTile: TILES[0], drawnCard: null, cardRevealed: false, statusBanner: "Alex lance le dé...", validations: [] };
  }
  if (phase === "move") {
    players[0].position = 3;
    return { ...gameState, phase: "MOVING_PAWN", players, currentTurnIndex: 0, lastDiceRoll: 3, currentTile: TILES[3], drawnCard: null, cardRevealed: false, statusBanner: "Alex fait 3 !", validations: [] };
  }
  if (phase === "zoom_tile") {
    players[0].position = 6;
    return {
      ...gameState,
      phase: "AWAITING_VALIDATIONS",
      players,
      currentTurnIndex: 0,
      lastDiceRoll: 6,
      currentTile: TILES[6],
      drawnCard: null,
      cardRevealed: false,
      statusBanner: "Bot 2 boit 1 coup !",
      validations: [{ playerId: "p3", message: "Bot 2 : bois 1 coup !", validated: false }]
    };
  }
  if (phase === "choice_give") {
    players[0].position = 12;
    return {
      ...gameState,
      phase: "CHOICE_REQUIRED",
      players,
      currentTurnIndex: 0,
      lastDiceRoll: 3,
      currentTile: TILES[12],
      drawnCard: null,
      cardRevealed: false,
      statusBanner: "Alex choisit à qui donner 2 coups...",
      validations: [],
      choicePrompt: {
        playerId: "p1",
        title: "À qui donnes-tu 2 coups ?",
        options: [
          { id: "p2", label: "Bot 1" },
          { id: "p3", label: "Bot 2" }
        ]
      }
    };
  }
  if (phase === "give_result") {
    players[1].position = 12;
    return {
      ...gameState,
      phase: "AWAITING_VALIDATIONS",
      players,
      currentTurnIndex: 1,
      lastDiceRoll: 4,
      currentTile: TILES[12],
      drawnCard: null,
      cardRevealed: false,
      statusBanner: "Bot 1 donne 2 coups à Alex !",
      validations: [{ playerId: "p1", message: "Bot 1 te donne 2 coups à boire !", validated: false }],
      choicePrompt: null
    };
  }
  if (phase === "zoom_card") {
    players[0].position = 3;
    return {
      ...gameState,
      phase: "AWAITING_VALIDATIONS",
      players,
      currentTurnIndex: 0,
      lastDiceRoll: 3,
      currentTile: TILES[3],
      drawnCard: { rank: "R", suit: "HEARTS", ruleText: "Choisir avec qui boire 1 coup" },
      cardRevealed: true,
      statusBanner: "R♥ — Choisir avec qui boire 1 coup",
      validations: [{ playerId: "p1", message: "Carte R♥ : Choisir avec qui boire 1 coup", validated: false }]
    };
  }
  return {
    ...gameState,
    phase: "WAITING_FOR_ROLL",
    players,
    currentTurnIndex: 0,
    lastDiceRoll: 5,
    currentTile: TILES[0],
    drawnCard: null,
    cardRevealed: false,
    statusBanner: "Au tour d'Alex de lancer le dé !",
    validations: []
  };
}

const wsClients = new Map(); // socket -> { playerId: string | null }

function decodeWsFrames(buffer) {
  const messages = [];
  let offset = 0;
  while (offset + 2 <= buffer.length) {
    const firstByte = buffer[offset];
    const opcode = firstByte & 0x0f;
    if (opcode === 0x8) break; // close
    const secondByte = buffer[offset + 1];
    const masked = (secondByte & 0x80) !== 0;
    let payloadLen = secondByte & 0x7f;
    let cursor = offset + 2;
    if (payloadLen === 126) {
      if (cursor + 2 > buffer.length) break;
      payloadLen = buffer.readUInt16BE(cursor);
      cursor += 2;
    } else if (payloadLen === 127) {
      if (cursor + 8 > buffer.length) break;
      payloadLen = Number(buffer.readBigUInt64BE(cursor));
      cursor += 8;
    }
    const maskLen = masked ? 4 : 0;
    if (cursor + maskLen + payloadLen > buffer.length) break;
    let payload = buffer.subarray(cursor + maskLen, cursor + maskLen + payloadLen);
    if (masked) {
      const mask = buffer.subarray(cursor, cursor + 4);
      const unmasked = Buffer.alloc(payloadLen);
      for (let i = 0; i < payloadLen; i++) {
        unmasked[i] = payload[i] ^ mask[i % 4];
      }
      payload = unmasked;
    }
    if (opcode === 0x1) {
      messages.push(payload.toString("utf8"));
    }
    offset = cursor + maskLen + payloadLen;
  }
  return messages;
}

function sendToSocket(sock, obj) {
  if (!sock.destroyed) {
    sock.write(encodeWsFrame(JSON.stringify(obj)));
  }
}

function broadcastState() {
  for (const [sock, meta] of wsClients.entries()) {
    if (currentMode === "poker" && pokerEngine) {
      sendToSocket(sock, pokerEngine.getStateFor(meta.playerId));
    } else if (currentMode === "lobby") {
      sendToSocket(sock, { ...lobbyState, yourPlayerId: meta.playerId });
    } else {
      sendToSocket(sock, gameState);
    }
  }
}

function handleWsMessage(sock, raw) {
  let msg;
  try {
    msg = JSON.parse(raw);
  } catch {
    return;
  }
  const meta = wsClients.get(sock);
  if (!meta) return;

  if (msg.type === "join") {
    const id = meta.playerId || `p_${crypto.randomUUID().slice(0, 6)}`;
    meta.playerId = id;
    const existing = lobbyState.players.find(p => p.id === id);
    const isHost = lobbyState.players.filter(p => !p.isBot).length === 0 || lobbyState.hostId === id;
    if (isHost) lobbyState.hostId = id;

    const playerObj = {
      id,
      name: (msg.name || "Joueur").slice(0, 16),
      color: msg.color || "RED",
      avatar: msg.avatar || "avatar_1",
      pokerAvatar: msg.pokerAvatar || { hat: "cowboy", hair: "wavy", hairColor: "#5c3317", skin: "#e8be9e", shirt: "#2e5d8a" },
      isHost,
      isBot: false
    };
    if (existing) {
      Object.assign(existing, playerObj);
    } else {
      lobbyState.players.push(playerObj);
    }
    broadcastState();
    return;
  }

  if (msg.type === "update_profile" && meta.playerId) {
    const p = lobbyState.players.find(pl => pl.id === meta.playerId);
    if (!p) return;
    if (msg.avatar) p.avatar = msg.avatar;
    if (msg.color) p.color = msg.color;
    if (msg.name) p.name = msg.name.slice(0, 16);
    if (msg.pokerAvatar) p.pokerAvatar = msg.pokerAvatar;
    broadcastState();
    return;
  }

  if (msg.type === "select_game" && meta.playerId === lobbyState.hostId) {
    if (msg.gameId === "drunkopoly" || msg.gameId === "poker") {
      lobbyState.selectedGameId = msg.gameId;
      broadcastState();
    }
    return;
  }

  if (msg.type === "select_poker_format" && meta.playerId === lobbyState.hostId) {
    if (["normal", "flash", "cash"].includes(msg.format)) {
      lobbyState.pokerFormat = msg.format;
      broadcastState();
    }
    return;
  }

  if (msg.type === "add_bot" && meta.playerId === lobbyState.hostId) {
    const maxP = lobbyState.selectedGameId === "poker" ? 12 : 6;
    if (lobbyState.players.length >= maxP) return;
    const botNum = lobbyState.players.filter(p => p.isBot).length + 1;
    const colors = ["BLUE", "GREEN", "YELLOW", "PURPLE", "WHITE", "RED"];
    lobbyState.players.push({
      id: `bot_${crypto.randomUUID().slice(0, 5)}`,
      name: `Bot ${botNum}`,
      color: colors[botNum % colors.length],
      avatar: `avatar_${(botNum % 6) + 1}`,
      pokerAvatar: BOT_AVATARS[(botNum - 1) % BOT_AVATARS.length],
      isHost: false,
      isBot: true
    });
    broadcastState();
    return;
  }

  if (msg.type === "remove_bot" && meta.playerId === lobbyState.hostId) {
    const idx = [...lobbyState.players].reverse().findIndex(p => p.isBot);
    if (idx !== -1) {
      lobbyState.players.splice(lobbyState.players.length - 1 - idx, 1);
      broadcastState();
    }
    return;
  }

  if (msg.type === "start_game" && meta.playerId === lobbyState.hostId) {
    if (lobbyState.players.length < 2) return;
    if (lobbyState.selectedGameId === "poker") {
      if (pokerEngine) pokerEngine.destroy();
      currentMode = "poker";
      pokerEngine = new PokerEngine(lobbyState.players, lobbyState.pokerFormat, () => broadcastState());
      broadcastState();
    } else {
      currentMode = "game";
      gameState = buildDemoState("overview");
      broadcastState();
    }
    return;
  }

  if (msg.type === "poker_action" && currentMode === "poker" && pokerEngine && meta.playerId) {
    pokerEngine.handleAction(meta.playerId, msg.action, msg.amount);
    return;
  }

  if (msg.type === "poker_rebuy" && currentMode === "poker" && pokerEngine && meta.playerId) {
    pokerEngine.rebuy(meta.playerId);
    return;
  }

  if (msg.type === "return_lobby" && meta.playerId === lobbyState.hostId) {
    if (pokerEngine) {
      pokerEngine.destroy();
      pokerEngine = null;
    }
    currentMode = "lobby";
    broadcastState();
  }
}

function encodeWsFrame(str) {
  const payload = Buffer.from(str, "utf8");
  const len = payload.length;
  let header;
  if (len < 126) {
    header = Buffer.alloc(2);
    header[0] = 0x81;
    header[1] = len;
  } else if (len < 65536) {
    header = Buffer.alloc(4);
    header[0] = 0x81;
    header[1] = 126;
    header.writeUInt16BE(len, 2);
  } else {
    header = Buffer.alloc(10);
    header[0] = 0x81;
    header[1] = 127;
    header.writeBigUInt64BE(BigInt(len), 2);
  }
  return Buffer.concat([header, payload]);
}

function broadcast(obj) {
  const frame = encodeWsFrame(JSON.stringify(obj));
  for (const sock of wsClients.keys()) {
    if (!sock.destroyed) sock.write(frame);
  }
}

function serveFile(res, filePath) {
  if (!fs.existsSync(filePath) || fs.statSync(filePath).isDirectory()) {
    res.writeHead(404);
    res.end("Not found");
    return;
  }
  const ext = path.extname(filePath).toLowerCase();
  res.writeHead(200, {
    "Content-Type": MIME[ext] || "application/octet-stream",
    "Cache-Control": "no-store"
  });
  fs.createReadStream(filePath).pipe(res);
}

const server = http.createServer((req, res) => {
  const u = new URL(req.url, `http://localhost:${PORT}`);
  const p = decodeURIComponent(u.pathname);

  if (p === "/api/drunkopoly/tiles") {
    res.writeHead(200, { "Content-Type": "application/json; charset=utf-8", "Cache-Control": "no-store" });
    res.end(JSON.stringify(TILES));
    return;
  }
  if (p === "/api/demo") {
    const phase = u.searchParams.get("phase") || "overview";
    if (phase === "poker_demo") {
      if (pokerEngine) pokerEngine.destroy();
      const demoPokerPlayers = [
        { id: "p1", name: "Alex", isHost: true, isBot: false, pokerAvatar: { hat: "cowboy", hair: "wavy", hairColor: "#5c3317", skin: "#e8be9e", shirt: "#2e5d8a" } },
        ...BOT_AVATARS.slice(0, 5).map((av, i) => ({
          id: `bot_${i + 1}`,
          name: ["Maxime", "Chloé", "Lucas", "Sarah", "Théo"][i],
          isHost: false,
          isBot: true,
          pokerAvatar: av
        }))
      ];
      currentMode = "poker";
      pokerEngine = new PokerEngine(demoPokerPlayers, u.searchParams.get("format") || "flash", () => broadcastState());
      broadcastState();
      res.writeHead(200, { "Content-Type": "application/json; charset=utf-8", "Cache-Control": "no-store" });
      res.end(JSON.stringify({ ok: true, phase }));
      return;
    }
    if (phase === "lobby" || phase === "lobby_host") {
      currentMode = "lobby";
      const st = phase === "lobby_host"
        ? {
            ...lobbyState,
            players: DEMO_PLAYERS.map((ps) => ps.player),
            hostId: "p1",
            yourPlayerId: "p1",
            sfxVolume: 0.45,
            musicVolume: 0.65
          }
        : lobbyState;
      broadcast(st);
      res.writeHead(200, { "Content-Type": "application/json; charset=utf-8", "Cache-Control": "no-store" });
      res.end(JSON.stringify({ ok: true, phase }));
      return;
    }
    currentMode = "game";
    gameState = buildDemoState(phase);
    broadcast(gameState);
    res.writeHead(200, { "Content-Type": "application/json; charset=utf-8", "Cache-Control": "no-store" });
    res.end(JSON.stringify({ ok: true, phase }));
    return;
  }
  if (p === "/health") {
    res.writeHead(200, { "Content-Type": "text/plain" });
    res.end("OK");
    return;
  }
  if (p === "/tv/poker") {
    serveFile(res, path.join(TV_DIR, "poker.html"));
    return;
  }
  if (p.startsWith("/tv/")) {
    const rel = p.slice(4);
    serveFile(res, path.join(TV_DIR, rel));
    return;
  }
  const webRel = p === "/" ? "index.html" : p.slice(1);
  serveFile(res, path.join(WEB_DIR, webRel));
});

server.on("upgrade", (req, socket) => {
  const key = req.headers["sec-websocket-key"];
  if (!key) { socket.destroy(); return; }
  const accept = crypto.createHash("sha1").update(key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").digest("base64");
  socket.write(
    "HTTP/1.1 101 Switching Protocols\r\n" +
    "Upgrade: websocket\r\n" +
    "Connection: Upgrade\r\n" +
    `Sec-WebSocket-Accept: ${accept}\r\n\r\n`
  );
  wsClients.set(socket, { playerId: null });
  if (currentMode === "poker" && pokerEngine) {
    sendToSocket(socket, pokerEngine.getStateFor(null));
  } else if (currentMode === "lobby") {
    sendToSocket(socket, lobbyState);
  } else {
    sendToSocket(socket, gameState);
  }
  socket.on("data", (chunk) => {
    const msgs = decodeWsFrames(chunk);
    for (const m of msgs) handleWsMessage(socket, m);
  });
  socket.on("close", () => wsClients.delete(socket));
  socket.on("error", () => wsClients.delete(socket));
});

server.listen(PORT, () => {
  console.log(`PartyTV PC Dev Server listening on http://localhost:${PORT}`);
});
