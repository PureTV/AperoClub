// Complete Texas Hold'em No-Limit Poker Engine for PartyTV PC Dev Server

const SUITS = ["SPADES", "HEARTS", "CLUBS", "DIAMONDS"];
const RANKS = [2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14]; // 11=J, 12=Q, 13=K, 14=A

const HAND_NAMES_FR = [
  "Carte Haute",
  "Paire",
  "Double Paire",
  "Brelan",
  "Suite",
  "Couleur",
  "Full",
  "Carré",
  "Quinte Flush",
  "Quinte Flush Royale"
];

export const POKER_FORMATS = {
  normal: { startStack: 1000, sb: 10, bb: 20, raiseEveryHands: 5, turnSeconds: 0, label: "TOURNOI NORMAL" },
  flash: { startStack: 500, sb: 25, bb: 50, raiseEveryHands: 2, turnSeconds: 30, label: "MODE FLASH" },
  cash: { startStack: 1000, sb: 10, bb: 20, raiseEveryHands: 0, turnSeconds: 0, label: "CASH GAME" }
};

function createDeck() {
  const deck = [];
  for (const suit of SUITS) {
    for (const rank of RANKS) {
      deck.push({ rank, suit });
    }
  }
  for (let i = deck.length - 1; i > 0; i--) {
    const j = Math.floor(Math.random() * (i + 1));
    [deck[i], deck[j]] = [deck[j], deck[i]];
  }
  return deck;
}

function compareScores(a, b) {
  if (a.rank !== b.rank) return a.rank - b.rank;
  const len = Math.max(a.tiebreakers.length, b.tiebreakers.length);
  for (let i = 0; i < len; i++) {
    const va = a.tiebreakers[i] || 0;
    const vb = b.tiebreakers[i] || 0;
    if (va !== vb) return va - vb;
  }
  return 0;
}

function evaluate5(cards) {
  const ranks = cards.map(c => c.rank).sort((a, b) => b - a);
  const suits = cards.map(c => c.suit);
  const isFlush = suits.every(s => s === suits[0]);

  const counts = {};
  for (const r of ranks) counts[r] = (counts[r] || 0) + 1;
  const groups = Object.entries(counts)
    .map(([r, c]) => ({ rank: Number(r), count: c }))
    .sort((a, b) => b.count - a.count || b.rank - a.rank);

  const uniqueRanks = [...new Set(ranks)];
  let isStraight = false;
  let straightHigh = 0;
  if (uniqueRanks.length === 5) {
    if (uniqueRanks[0] - uniqueRanks[4] === 4) {
      isStraight = true;
      straightHigh = uniqueRanks[0];
    } else if (uniqueRanks[0] === 14 && uniqueRanks[1] === 5 && uniqueRanks[4] === 2) {
      isStraight = true;
      straightHigh = 5;
    }
  }

  if (isFlush && isStraight) {
    const rank = straightHigh === 14 ? 9 : 8;
    return { rank, tiebreakers: [straightHigh], labelFr: HAND_NAMES_FR[rank] };
  }
  if (groups[0].count === 4) {
    return { rank: 7, tiebreakers: [groups[0].rank, groups[1].rank], labelFr: HAND_NAMES_FR[7] };
  }
  if (groups[0].count === 3 && groups[1].count === 2) {
    return { rank: 6, tiebreakers: [groups[0].rank, groups[1].rank], labelFr: HAND_NAMES_FR[6] };
  }
  if (isFlush) {
    return { rank: 5, tiebreakers: ranks, labelFr: HAND_NAMES_FR[5] };
  }
  if (isStraight) {
    return { rank: 4, tiebreakers: [straightHigh], labelFr: HAND_NAMES_FR[4] };
  }
  if (groups[0].count === 3) {
    const kickers = groups.slice(1).map(g => g.rank);
    return { rank: 3, tiebreakers: [groups[0].rank, ...kickers], labelFr: HAND_NAMES_FR[3] };
  }
  if (groups[0].count === 2 && groups[1].count === 2) {
    const highPair = Math.max(groups[0].rank, groups[1].rank);
    const lowPair = Math.min(groups[0].rank, groups[1].rank);
    return { rank: 2, tiebreakers: [highPair, lowPair, groups[2].rank], labelFr: HAND_NAMES_FR[2] };
  }
  if (groups[0].count === 2) {
    const kickers = groups.slice(1).map(g => g.rank);
    return { rank: 1, tiebreakers: [groups[0].rank, ...kickers], labelFr: HAND_NAMES_FR[1] };
  }
  return { rank: 0, tiebreakers: ranks, labelFr: HAND_NAMES_FR[0] };
}

export function evaluateBestHand(cards) {
  if (!cards || cards.length < 2) return { rank: 0, tiebreakers: [], labelFr: "—" };
  if (cards.length < 5) {
    const r0 = cards[0].rank;
    const r1 = cards[1].rank;
    if (r0 === r1) return { rank: 1, tiebreakers: [r0], labelFr: "Paire" };
    return { rank: 0, tiebreakers: [Math.max(r0, r1), Math.min(r0, r1)], labelFr: "Carte Haute" };
  }
  let best = null;
  const n = cards.length;
  for (let a = 0; a < n - 4; a++) {
    for (let b = a + 1; b < n - 3; b++) {
      for (let c = b + 1; c < n - 2; c++) {
        for (let d = c + 1; d < n - 1; d++) {
          for (let e = d + 1; e < n; e++) {
            const score = evaluate5([cards[a], cards[b], cards[c], cards[d], cards[e]]);
            if (!best || compareScores(score, best) > 0) best = score;
          }
        }
      }
    }
  }
  return best;
}

export class PokerEngine {
  constructor(players, format = "normal", onUpdate = () => {}) {
    this.format = POKER_FORMATS[format] ? format : "normal";
    this.cfg = POKER_FORMATS[this.format];
    this.onUpdate = onUpdate;

    this.players = players.slice(0, 12).map((p, idx) => ({
      id: p.id,
      name: p.name,
      isBot: !!p.isBot,
      isHost: !!p.isHost,
      pokerAvatar: p.pokerAvatar || { hat: "cowboy", hair: "short", hairColor: "#5c3317", skin: "#e8be9e", shirt: "#2e5d8a" },
      seatIndex: idx,
      stack: this.cfg.startStack,
      currentBet: 0,
      totalHandBet: 0,
      folded: false,
      allIn: false,
      cards: [],
      lastAction: "",
      hasActedThisRound: false,
      isDealer: false,
      isSB: false,
      isBB: false
    }));

    this.handNumber = 0;
    this.dealerIndex = -1;
    this.sb = this.cfg.sb;
    this.bb = this.cfg.bb;
    this.deck = [];
    this.communityCards = [];
    this.pot = 0;
    this.currentBet = 0;
    this.minRaise = this.bb;
    this.phase = "PREFLOP"; // PREFLOP, FLOP, TURN, RIVER, SHOWDOWN, GAME_OVER
    this.currentTurnIndex = 0;
    this.turnDeadline = null;
    this.winners = [];
    this.eventSeq = 0;
    this.recentEvents = [];
    this.turnTimer = null;
    this.botTimer = null;
    this.nextHandTimer = null;

    this.startNewHand();
  }

  destroy() {
    clearTimeout(this.turnTimer);
    clearTimeout(this.botTimer);
    clearTimeout(this.nextHandTimer);
  }

  pushEvent(type, payload = {}) {
    this.eventSeq += 1;
    this.recentEvents.push({ seq: this.eventSeq, type, ...payload });
    if (this.recentEvents.length > 25) this.recentEvents.shift();
  }

  activeInGame() {
    return this.players.filter(p => p.stack > 0 || p.totalHandBet > 0);
  }

  eligibleToAct() {
    return this.players.filter(p => !p.folded && !p.allIn && p.stack > 0);
  }

  nextOccupiedIndex(fromIdx, predicate) {
    const n = this.players.length;
    for (let i = 1; i <= n; i++) {
      const idx = (fromIdx + i) % n;
      if (predicate(this.players[idx])) return idx;
    }
    return -1;
  }

  startNewHand() {
    clearTimeout(this.turnTimer);
    clearTimeout(this.botTimer);
    clearTimeout(this.nextHandTimer);

    const alive = this.players.filter(p => p.stack > 0);
    if (alive.length < 2) {
      this.phase = "GAME_OVER";
      this.winners = alive.map(p => ({ playerId: p.id, name: p.name, amount: p.stack, handName: "Champion de la table" }));
      this.onUpdate();
      return;
    }

    this.handNumber += 1;
    if (this.cfg.raiseEveryHands > 0 && this.handNumber > 1 && (this.handNumber - 1) % this.cfg.raiseEveryHands === 0) {
      this.sb *= 2;
      this.bb *= 2;
    }

    this.deck = createDeck();
    this.communityCards = [];
    this.pot = 0;
    this.currentBet = 0;
    this.minRaise = this.bb;
    this.winners = [];
    this.phase = "PREFLOP";

    for (const p of this.players) {
      p.currentBet = 0;
      p.totalHandBet = 0;
      p.folded = p.stack <= 0;
      p.allIn = false;
      p.cards = [];
      p.lastAction = p.stack <= 0 ? "Éliminé" : "";
      p.hasActedThisRound = false;
      p.isDealer = false;
      p.isSB = false;
      p.isBB = false;
    }

    this.dealerIndex = this.nextOccupiedIndex(this.dealerIndex, p => !p.folded);
    this.players[this.dealerIndex].isDealer = true;

    const sbIdx = alive.length === 2
      ? this.dealerIndex
      : this.nextOccupiedIndex(this.dealerIndex, p => !p.folded);
    const bbIdx = this.nextOccupiedIndex(sbIdx, p => !p.folded);

    this.players[sbIdx].isSB = true;
    this.players[bbIdx].isBB = true;

    this.postBlind(this.players[sbIdx], this.sb, "PB");
    this.postBlind(this.players[bbIdx], this.bb, "GB");
    this.currentBet = Math.max(this.players[sbIdx].currentBet, this.players[bbIdx].currentBet);

    for (const p of this.players) {
      if (!p.folded) {
        p.cards = [this.deck.pop(), this.deck.pop()];
      }
    }

    this.pushEvent("deal_hand", { handNumber: this.handNumber });

    const firstIdx = this.nextOccupiedIndex(bbIdx, p => !p.folded && !p.allIn && p.stack > 0);
    if (firstIdx === -1) {
      this.runOutBoard();
      return;
    }
    this.currentTurnIndex = firstIdx;
    this.scheduleTurn();
    this.onUpdate();
  }

  postBlind(player, amount, label) {
    const paid = Math.min(player.stack, amount);
    player.stack -= paid;
    player.currentBet += paid;
    player.totalHandBet += paid;
    this.pot += paid;
    if (player.stack === 0) player.allIn = true;
    player.lastAction = `${label} ${paid}`;
    this.pushEvent("chips_bet", { playerId: player.id, amount: paid });
  }

  scheduleTurn() {
    clearTimeout(this.turnTimer);
    clearTimeout(this.botTimer);
    const player = this.players[this.currentTurnIndex];
    if (!player) return;

    if (this.cfg.turnSeconds > 0) {
      this.turnDeadline = Date.now() + this.cfg.turnSeconds * 1000;
      this.turnTimer = setTimeout(() => {
        const toCall = this.currentBet - player.currentBet;
        this.handleAction(player.id, toCall === 0 ? "check" : "fold");
      }, this.cfg.turnSeconds * 1000);
    } else {
      this.turnDeadline = null;
    }

    if (player.isBot) {
      const delay = this.format === "flash" ? 550 : 950;
      this.botTimer = setTimeout(() => this.playBotTurn(player), delay);
    }
  }

  playBotTurn(bot) {
    if (this.phase === "SHOWDOWN" || this.phase === "GAME_OVER") return;
    if (this.players[this.currentTurnIndex]?.id !== bot.id) return;

    const toCall = this.currentBet - bot.currentBet;
    const score = evaluateBestHand([...bot.cards, ...this.communityCards]);
    const r = Math.random();

    if (toCall === 0) {
      if (score.rank >= 2 && r < 0.45 && bot.stack > this.bb) {
        this.handleAction(bot.id, "raise", bot.currentBet + this.bb * 2);
      } else {
        this.handleAction(bot.id, "check");
      }
      return;
    }

    if (toCall > bot.stack * 0.65 && score.rank < 1 && r < 0.7) {
      this.handleAction(bot.id, "fold");
    } else if (score.rank >= 2 && r < 0.25 && bot.stack > toCall + this.bb) {
      this.handleAction(bot.id, "raise", this.currentBet + this.bb);
    } else if (toCall <= this.bb * 3 || score.rank >= 1 || r < 0.45) {
      this.handleAction(bot.id, "call");
    } else {
      this.handleAction(bot.id, "fold");
    }
  }

  handleAction(playerId, action, raiseToAmount = 0) {
    if (this.phase === "SHOWDOWN" || this.phase === "GAME_OVER") return false;
    const player = this.players[this.currentTurnIndex];
    if (!player || player.id !== playerId) return false;

    clearTimeout(this.turnTimer);
    clearTimeout(this.botTimer);

    const toCall = Math.max(0, this.currentBet - player.currentBet);

    if (action === "fold") {
      player.folded = true;
      player.lastAction = "Couché";
      player.hasActedThisRound = true;
      this.pushEvent("fold", { playerId: player.id });
    } else if (action === "check") {
      if (toCall > 0) return false;
      player.lastAction = "Parole";
      player.hasActedThisRound = true;
    } else if (action === "call") {
      const paid = Math.min(player.stack, toCall);
      player.stack -= paid;
      player.currentBet += paid;
      player.totalHandBet += paid;
      this.pot += paid;
      if (player.stack === 0) player.allIn = true;
      player.lastAction = player.allIn ? `Tapis ${paid}` : `Suit ${paid}`;
      player.hasActedThisRound = true;
      this.pushEvent("chips_bet", { playerId: player.id, amount: paid });
    } else if (action === "raise" || action === "allin") {
      const targetBet = action === "allin"
        ? player.currentBet + player.stack
        : Math.max(this.currentBet + this.minRaise, Math.min(player.currentBet + player.stack, Number(raiseToAmount) || (this.currentBet + this.minRaise)));
      const paid = Math.min(player.stack, Math.max(0, targetBet - player.currentBet));
      if (paid <= 0) return false;

      const prevBet = this.currentBet;
      player.stack -= paid;
      player.currentBet += paid;
      player.totalHandBet += paid;
      this.pot += paid;
      if (player.stack === 0) player.allIn = true;

      if (player.currentBet > prevBet) {
        this.minRaise = Math.max(this.bb, player.currentBet - prevBet);
        this.currentBet = player.currentBet;
        for (const other of this.players) {
          if (other.id !== player.id) other.hasActedThisRound = false;
        }
      }
      player.lastAction = player.allIn ? `TAPIS !` : `Relance ${player.currentBet}`;
      player.hasActedThisRound = true;
      this.pushEvent("chips_bet", { playerId: player.id, amount: paid });
    } else {
      return false;
    }

    const remaining = this.players.filter(p => !p.folded);
    if (remaining.length === 1) {
      this.awardSingleWinner(remaining[0]);
      return true;
    }

    if (this.isBettingRoundComplete()) {
      this.advanceStreet();
    } else {
      const nextIdx = this.nextOccupiedIndex(this.currentTurnIndex, p => !p.folded && !p.allIn && p.stack > 0);
      if (nextIdx === -1) {
        this.runOutBoard();
      } else {
        this.currentTurnIndex = nextIdx;
        this.scheduleTurn();
      }
    }
    this.onUpdate();
    return true;
  }

  isBettingRoundComplete() {
    const canAct = this.players.filter(p => !p.folded && !p.allIn && p.stack > 0);
    if (canAct.length === 0) return true;
    return canAct.every(p => p.hasActedThisRound && p.currentBet === this.currentBet);
  }

  advanceStreet() {
    for (const p of this.players) {
      p.currentBet = 0;
      p.hasActedThisRound = false;
      if (!p.folded && !p.allIn) p.lastAction = "";
    }
    this.currentBet = 0;
    this.minRaise = this.bb;
    this.pushEvent("collect_pot", { pot: this.pot });

    if (this.phase === "PREFLOP") {
      this.phase = "FLOP";
      this.communityCards.push(this.deck.pop(), this.deck.pop(), this.deck.pop());
      this.pushEvent("community_cards", { phase: "FLOP", count: 3 });
    } else if (this.phase === "FLOP") {
      this.phase = "TURN";
      this.communityCards.push(this.deck.pop());
      this.pushEvent("community_cards", { phase: "TURN", count: 4 });
    } else if (this.phase === "TURN") {
      this.phase = "RIVER";
      this.communityCards.push(this.deck.pop());
      this.pushEvent("community_cards", { phase: "RIVER", count: 5 });
    } else if (this.phase === "RIVER") {
      this.resolveShowdown();
      return;
    }

    const canAct = this.players.filter(p => !p.folded && !p.allIn && p.stack > 0);
    if (canAct.length <= 1) {
      this.runOutBoard();
      return;
    }

    this.currentTurnIndex = this.nextOccupiedIndex(this.dealerIndex, p => !p.folded && !p.allIn && p.stack > 0);
    this.scheduleTurn();
  }

  runOutBoard() {
    while (this.communityCards.length < 5) {
      this.communityCards.push(this.deck.pop());
    }
    this.resolveShowdown();
  }

  awardSingleWinner(winner) {
    winner.stack += this.pot;
    this.phase = "SHOWDOWN";
    this.turnDeadline = null;
    this.winners = [{ playerId: winner.id, name: winner.name, amount: this.pot, handName: "Adversaires couchés" }];
    this.pushEvent("win_pot", { winners: this.winners });
    this.onUpdate();
    this.scheduleNextHand();
  }

  resolveShowdown() {
    this.phase = "SHOWDOWN";
    this.turnDeadline = null;

    const contenders = this.players.filter(p => !p.folded);
    const scored = contenders.map(p => ({
      player: p,
      score: evaluateBestHand([...p.cards, ...this.communityCards])
    }));

    let bestScore = scored[0].score;
    for (const s of scored) {
      if (compareScores(s.score, bestScore) > 0) bestScore = s.score;
    }

    const winners = scored.filter(s => compareScores(s.score, bestScore) === 0);
    const share = Math.floor(this.pot / winners.length);
    let remainder = this.pot - share * winners.length;

    this.winners = winners.map(w => {
      const bonus = remainder > 0 ? 1 : 0;
      if (remainder > 0) remainder -= 1;
      const won = share + bonus;
      w.player.stack += won;
      return {
        playerId: w.player.id,
        name: w.player.name,
        amount: won,
        handName: w.score.labelFr
      };
    });

    this.pushEvent("win_pot", { winners: this.winners });
    this.onUpdate();
    this.scheduleNextHand();
  }

  scheduleNextHand() {
    clearTimeout(this.nextHandTimer);
    const delay = this.format === "flash" ? 3200 : 4800;
    this.nextHandTimer = setTimeout(() => this.startNewHand(), delay);
  }

  rebuy(playerId) {
    if (this.format !== "cash") return false;
    const p = this.players.find(pl => pl.id === playerId);
    if (!p || p.stack > 0) return false;
    p.stack = this.cfg.startStack;
    p.lastAction = "Recave +1000";
    this.onUpdate();
    return true;
  }

  rankNameFr(r) {
    if (r === 14) return "As";
    if (r === 13) return "Roi";
    if (r === 12) return "Dame";
    if (r === 11) return "Valet";
    return String(r);
  }

  rankPluralFr(r) {
    if (r === 14) return "d'As";
    if (r === 13) return "de Rois";
    if (r === 12) return "de Dames";
    if (r === 11) return "de Valets";
    return `de ${r}`;
  }

  computeHandHint(hole, board) {
    if (!hole || hole.length < 2) return "—";
    if (!board || board.length === 0) {
      const [r0, r1] = [hole[0].rank, hole[1].rank];
      if (r0 === r1) return `Paire ${this.rankPluralFr(r0)} en main !`;
      const hi = Math.max(r0, r1), lo = Math.min(r0, r1);
      const suited = hole[0].suit === hole[1].suit ? " · Même couleur" : "";
      const conn = (hi - lo === 1 || (hi === 14 && lo === 2)) ? " · Cartes qui se suivent" : "";
      return `Carte haute : ${this.rankNameFr(hi)} (en main)${suited}${conn}`;
    }

    const all = [...hole, ...board];
    const full = evaluateBestHand(all);
    const boardOnly = board.length === 5 ? evaluateBestHand(board) : null;
    const holeRanks = hole.map(c => c.rank);
    const holeMax = Math.max(...holeRanks);
    const boardMax = Math.max(...board.map(c => c.rank));
    const tb = full.tiebreakers || [];

    let msg = "";
    if (full.rank === 0) {
      msg = holeMax > boardMax
        ? `Rien combiné · Ta carte haute : ${this.rankNameFr(holeMax)} (en main)`
        : `Rien en main (carte haute : ${this.rankNameFr(boardMax)} sur le tapis)`;
    } else if (full.rank === 1) {
      const pr = tb[0] || 0;
      const cnt = holeRanks.filter(r => r === pr).length;
      if (cnt === 2) msg = `Paire ${this.rankPluralFr(pr)} (en main)`;
      else if (cnt === 1) msg = `Paire ${this.rankPluralFr(pr)} (avec ta main + tapis)`;
      else msg = `Paire ${this.rankPluralFr(pr)} sur le tapis uniquement (rien en main)`;
    } else if (full.rank === 2) {
      const [p1 = 0, p2 = 0] = tb;
      msg = holeRanks.some(r => r === p1 || r === p2)
        ? `Double Paire (${this.rankNameFr(p1)} et ${this.rankNameFr(p2)} avec ta main)`
        : `Double Paire sur le tapis uniquement (rien en main)`;
    } else if (full.rank === 3) {
      const tr = tb[0] || 0;
      msg = holeRanks.includes(tr)
        ? `Brelan ${this.rankPluralFr(tr)} (avec ta main)`
        : `Brelan ${this.rankPluralFr(tr)} sur le tapis uniquement`;
    } else if (full.rank === 4) {
      const hi = tb[0] || 0;
      msg = (boardOnly && compareScores(boardOnly, full) === 0)
        ? `Suite au ${this.rankNameFr(hi)} (sur le tapis uniquement)`
        : `Suite au ${this.rankNameFr(hi)} (avec ta main !)`;
    } else if (full.rank === 5) {
      const hi = tb[0] || 0;
      msg = (boardOnly && compareScores(boardOnly, full) === 0)
        ? `Couleur sur le tapis uniquement`
        : `Couleur au ${this.rankNameFr(hi)} (avec ta main !)`;
    } else if (full.rank === 6) {
      const [tr = 0, pr = 0] = tb;
      msg = (boardOnly && compareScores(boardOnly, full) === 0)
        ? `Full sur le tapis uniquement`
        : `Full aux ${this.rankNameFr(tr)} par les ${this.rankNameFr(pr)} !`;
    } else if (full.rank === 7) {
      const qr = tb[0] || 0;
      msg = holeRanks.includes(qr) ? `Carré ${this.rankPluralFr(qr)} !` : `Carré ${this.rankPluralFr(qr)} sur le tapis uniquement`;
    } else {
      msg = (boardOnly && compareScores(boardOnly, full) === 0)
        ? `${full.labelFr} (sur le tapis uniquement)`
        : `${full.labelFr} !`;
    }

    if (board.length === 3 || board.length === 4) {
      if (full.rank < 5) {
        const suitCounts = {};
        all.forEach(c => { suitCounts[c.suit] = (suitCounts[c.suit] || 0) + 1; });
        const flushDraw = Object.entries(suitCounts).some(([s, cnt]) => cnt === 4 && hole.some(c => c.suit === s));
        if (flushDraw) msg += " · Tirage Couleur";
      }
      if (full.rank < 4) {
        const uniq = new Set(all.map(c => c.rank));
        if (uniq.has(14)) uniq.add(1);
        const holeSet = new Set(holeRanks);
        if (holeSet.has(14)) holeSet.add(1);
        let hasStraightDraw = false;
        for (let start = 1; start <= 10; start++) {
          const w = [start, start + 1, start + 2, start + 3, start + 4].filter(r => uniq.has(r));
          if (w.length === 4 && w.some(r => holeSet.has(r))) { hasStraightDraw = true; break; }
        }
        if (hasStraightDraw) msg += " · Tirage Suite";
      }
    }
    return msg;
  }

  getStateFor(playerId = null) {
    const me = playerId ? this.players.find(p => p.id === playerId) : null;
    const currentTurnPlayer = this.players[this.currentTurnIndex];

    return {
      type: "poker_state",
      gameId: "poker",
      format: this.format,
      formatLabel: this.cfg.label,
      handNumber: this.handNumber,
      sb: this.sb,
      bb: this.bb,
      pot: this.pot,
      currentBet: this.currentBet,
      minRaise: this.minRaise,
      phase: this.phase,
      communityCards: this.communityCards,
      currentTurnId: (this.phase !== "SHOWDOWN" && this.phase !== "GAME_OVER" && currentTurnPlayer) ? currentTurnPlayer.id : null,
      turnDeadline: this.turnDeadline,
      winners: this.winners,
      recentEvents: this.recentEvents,
      players: this.players.map(p => ({
        id: p.id,
        name: p.name,
        isBot: p.isBot,
        seatIndex: p.seatIndex,
        pokerAvatar: p.pokerAvatar,
        stack: p.stack,
        currentBet: p.currentBet,
        folded: p.folded,
        allIn: p.allIn,
        lastAction: p.lastAction,
        isDealer: p.isDealer,
        isSB: p.isSB,
        isBB: p.isBB,
        cardsCount: p.cards.length,
        revealedCards: (this.phase === "SHOWDOWN" && !p.folded) ? p.cards : null
      })),
      myCards: me ? me.cards : [],
      myHandHint: me && me.cards.length === 2 ? this.computeHandHint(me.cards, this.communityCards) : null
    };
  }
}
