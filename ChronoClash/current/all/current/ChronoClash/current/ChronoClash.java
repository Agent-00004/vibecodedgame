package ChronoClash.current;

import javax.sound.sampled.*;
import javax.swing.*;
import javax.swing.border.*;

import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.util.*;

public class ChronoClash extends JFrame {

    // ==================== EXPANDED GAME CONSTANTS ====================
    static final int MAX_HP = 40;
    static final int MAX_MANA = 10;
    static final int MAX_BOARD = 6;
    static final int START_HAND = 4;
    static final int MAX_HAND = 8;
    static final int DECK_SIZE = 40;
    static final int MAX_COPIES = 4;
    static final String DECK_FILE = "chronoclash_deck40.txt";

    // ==================== STRONGLY-TYPED COLLECTIONS ====================
    static class CardList extends ArrayList<Card> {
        CardList() { super(); }
    }

    static class StringList extends ArrayList<String> {
        StringList() { super(); }
        static StringList fromSplit(String str, String regex) {
            StringList list = new StringList();
            if (str != null && !str.isEmpty()) {
                Collections.addAll(list, str.split(regex));
            }
            return list;
        }
        static StringList fromSplitLimit(String str, String regex, int limit) {
            StringList list = new StringList();
            if (str != null && !str.isEmpty()) {
                Collections.addAll(list, str.split(regex, limit));
            }
            return list;
        }
        Object[] toObjArray() {
            return this.toArray();
        }
    }

    static class IntList extends ArrayList<Integer> {
        IntList() { super(); }
        void fillZeros(int size) {
            clear();
            for (int i = 0; i < size; i++) add(0);
        }
        int getInt(int index) {
            return super.get(index);
        }
        void setInt(int index, int val) {
            super.set(index, val);
        }
        int sum() {
            int total = 0;
            for (int i = 0; i < size(); i++) total += getInt(i);
            return total;
        }
    }

    static class LabelList extends ArrayList<JLabel> {
        LabelList() { super(); }
    }

    // ==================== MODELS ====================
    enum CardType { CREATURE, SPELL }
    enum Ability { NONE, TAUNT, RUSH, LIFESTEAL, POISON }
    enum Difficulty { EASY, NORMAL, HARD }

    static String getAbilityDefinition(Ability ability) {
        switch (ability) {
            case TAUNT:
                return "TAUNT: Enemies must attack this creature before attacking your hero or non-Taunt creatures.";
            case RUSH:
                return "RUSH: Can attack enemy creatures on the exact turn it is summoned (cannot hit hero until next turn).";
            case LIFESTEAL:
                return "LIFESTEAL: Damage dealt by this creature restores an equal amount of HP to your hero.";
            case POISON:
                return "POISON: Any amount of combat damage dealt by this creature instantly destroys the target creature.";
            default:
                return "Standard unit with no special keyword effects.";
        }
    }

    static class Card implements Serializable {
        final String name;
        final CardType type;
        final Ability ability;
        final int cost;
        final int attack;
        int health;
        boolean canAttack;
        boolean summonedThisTurn;

        Card(String name, CardType type, Ability ability, int cost, int attack, int health) {
            this.name = name;
            this.type = type;
            this.ability = ability;
            this.cost = cost;
            this.attack = attack;
            this.health = health;
            this.canAttack = false;
            this.summonedThisTurn = false;
        }

        Card copy() {
            return new Card(name, type, ability, cost, attack, health);
        }

        String serialize() {
            return name + ";" + type + ";" + ability + ";" + cost + ";" + attack + ";" + health + ";" + canAttack + ";" + summonedThisTurn;
        }

        static Card deserialize(String s) {
            StringList p = StringList.fromSplit(s, ";");
            Card c = new Card(
                p.get(0),
                CardType.valueOf(p.get(1)),
                Ability.valueOf(p.get(2)),
                Integer.parseInt(p.get(3)),
                Integer.parseInt(p.get(4)),
                Integer.parseInt(p.get(5))
            );
            c.canAttack = Boolean.parseBoolean(p.get(6));
            c.summonedThisTurn = Boolean.parseBoolean(p.get(7));
            return c;
        }

        String buildHoverHtml(String extraNote) {
            StringBuilder sb = new StringBuilder("<html><div style='width:240px; padding:4px; font-family:SansSerif;'>");
            sb.append("<b style='font-size:13px; color:#F1C40F;'>").append(name).append("</b> ");
            sb.append("<span style='color:#5DADE2;'>(").append(cost).append(" Mana)</span><br>");
            if (type == CardType.CREATURE) {
                sb.append("<b>Type:</b> Creature &nbsp;|&nbsp; <b>ATK:</b> ").append(attack).append(" &nbsp;|&nbsp; <b>HP:</b> ").append(health).append("<br><br>");
                sb.append("<span style='color:#A9DFBF;'>").append(getAbilityDefinition(ability)).append("</span>");
            } else {
                sb.append("<b>Type:</b> Instant Spell<br><br>");
                if (attack > 0) {
                    sb.append("<span style='color:#F5B7B1;'>SPELL EFFECT: Deals ").append(attack).append(" direct damage to the enemy hero.</span>");
                } else {
                    sb.append("<span style='color:#A9DFBF;'>SPELL EFFECT: Restores ").append(health).append(" HP to your hero (up to ").append(MAX_HP).append(").</span>");
                }
            }
            if (extraNote != null && !extraNote.isEmpty()) {
                sb.append("<br><br><b style='color:#F39C12;'>").append(extraNote).append("</b>");
            }
            sb.append("</div></html>");
            return sb.toString();
        }
    }

    static CardList getCardCatalog() {
        CardList list = new CardList();
        // Early Game (1-3 Mana)
        list.add(new Card("Chrono Imp", CardType.CREATURE, Ability.NONE, 1, 2, 1));
        list.add(new Card("Venom Fang", CardType.CREATURE, Ability.POISON, 1, 1, 1));
        list.add(new Card("Brass Golem", CardType.CREATURE, Ability.TAUNT, 2, 1, 4));
        list.add(new Card("Rift Hound", CardType.CREATURE, Ability.RUSH, 2, 3, 2));
        list.add(new Card("Shadow Viper", CardType.CREATURE, Ability.POISON, 2, 1, 3));
        list.add(new Card("Arcane Bolt", CardType.SPELL, Ability.NONE, 2, 3, 0));
        list.add(new Card("Time Mend", CardType.SPELL, Ability.NONE, 2, 0, 4));
        list.add(new Card("Solar Knight", CardType.CREATURE, Ability.RUSH, 3, 4, 3));
        list.add(new Card("Aegis Guard", CardType.CREATURE, Ability.TAUNT, 3, 2, 5));
        list.add(new Card("Vampire Bat", CardType.CREATURE, Ability.LIFESTEAL, 3, 3, 2));

        // Mid Game (4-6 Mana)
        list.add(new Card("Storm Wyvern", CardType.CREATURE, Ability.RUSH, 4, 5, 4));
        list.add(new Card("Crystal Warden", CardType.CREATURE, Ability.TAUNT, 4, 3, 6));
        list.add(new Card("Chrono Blast", CardType.SPELL, Ability.NONE, 4, 5, 0));
        list.add(new Card("Blood Wyvern", CardType.CREATURE, Ability.LIFESTEAL, 5, 4, 5));
        list.add(new Card("Starfall", CardType.SPELL, Ability.NONE, 5, 6, 0));
        list.add(new Card("Time Titan", CardType.CREATURE, Ability.TAUNT, 6, 6, 7));
        list.add(new Card("Dread Stalker", CardType.CREATURE, Ability.POISON, 6, 5, 6));
        list.add(new Card("Vitality Surge", CardType.SPELL, Ability.NONE, 6, 0, 10));

        // Endgame Powerhouses (7-10 Mana)
        list.add(new Card("Chrono Leviathan", CardType.CREATURE, Ability.RUSH, 7, 8, 7));
        list.add(new Card("Abyssal Reaper", CardType.CREATURE, Ability.LIFESTEAL, 8, 7, 8));
        list.add(new Card("Cataclysm", CardType.SPELL, Ability.NONE, 8, 9, 0));
        list.add(new Card("Eternity Colossal", CardType.CREATURE, Ability.TAUNT, 9, 8, 12));
        list.add(new Card("Apocalypse Ray", CardType.SPELL, Ability.NONE, 9, 11, 0));
        list.add(new Card("Omega Singularity", CardType.CREATURE, Ability.RUSH, 10, 12, 12));
        return list;
    }

    static CardList buildDefaultDeck() {
        CardList catalog = getCardCatalog();
        CardList deck = new CardList();
        // 10 distinct cards x 4 copies each = 40 cards
        IntList starterIndices = new IntList();
        Collections.addAll(starterIndices, 0, 2, 3, 5, 7, 8, 9, 10, 15, 18);
        for (int i = 0; i < starterIndices.size(); i++) {
            int idx = starterIndices.getInt(i);
            for (int c = 0; c < MAX_COPIES; c++) {
                deck.add(catalog.get(idx).copy());
            }
        }
        return deck;
    }

    static CardList buildHardComDeck() {
        CardList catalog = getCardCatalog();
        CardList deck = new CardList();
        IntList hardIndices = new IntList();
        Collections.addAll(hardIndices, 1, 2, 3, 5, 8, 10, 13, 18, 19, 23);
        for (int i = 0; i < hardIndices.size(); i++) {
            int idx = hardIndices.getInt(i);
            for (int c = 0; c < MAX_COPIES; c++) {
                deck.add(catalog.get(idx).copy());
            }
        }
        return deck;
    }

    static CardList buildStoryDeck(int... indices) {
        CardList catalog = getCardCatalog();
        CardList deck = new CardList();
        for (int idx : indices) {
            for (int copy = 0; copy < MAX_COPIES; copy++) {
                deck.add(catalog.get(idx).copy());
            }
        }
        return deck;
    }

    static void saveDeckToFile(CardList deck) {
        try {
            StringList lines = new StringList();
            for (Card c : deck) lines.add(c.name);
            Files.write(Paths.get(DECK_FILE), lines);
        } catch (IOException ignored) {}
    }

    static CardList loadDeckFromFile() {
        try {
Path path = Paths.get(DECK_FILE);
if (!Files.exists(path)) return null;
StringList lines = new StringList();
lines.addAll(Files.readAllLines(path));
CardList catalog = getCardCatalog();
CardList loaded = new CardList();
for (String line : lines) {
for (Card c : catalog) {
if (c.name.equals(line.trim())) {
loaded.add(c.copy());
break;
}
}
}
if (loaded.size() == DECK_SIZE) return loaded;
} catch (IOException ignored) {}
return null;
}
// ==================== SYNTHESIZED SOUND EFFECTS ====================
static class SoundFX {
static void playTone(final double freq, final int durationMs, final double volume) {
new Thread(() -> {
try {
float sampleRate = 22050f;
int numSamples = (int) ((durationMs / 1000.0) * sampleRate);
ByteArrayOutputStream out = new ByteArrayOutputStream(numSamples);
for (int i = 0; i < numSamples; i++) {
double angle = 2.0 * Math.PI * i * freq / sampleRate;
double envelope = 1.0 - ((double) i / numSamples);
out.write((byte) (Math.sin(angle) * 127.0 * volume * envelope));
}
AudioFormat format = new AudioFormat(sampleRate, 8, 1, true, false);
try (SourceDataLine line = AudioSystem.getSourceDataLine(format)) {
line.open(format);
line.start();
line.write(out.toByteArray(), 0, numSamples);
line.drain();
}
} catch (Exception ignored) {}
}).start();
}
static void playSummon()  { playTone(440, 90, 0.35); playTone(554, 130, 0.35); }
static void playSpell()   { playTone(660, 80, 0.35); playTone(880, 140, 0.35); }
static void playAttack()  { playTone(160, 120, 0.45); playTone(110, 150, 0.45); }
static void playDiscard() { playTone(320, 70, 0.30); playTone(640, 100, 0.30); }
static void playTurn()    { playTone(523, 100, 0.25); }
static void playError()   { playTone(140, 160, 0.35); }
static void playWin()     { playTone(523, 120, 0.4); playTone(659, 120, 0.4); playTone(784, 240, 0.4); }
}
// ==================== JAVA2D CUSTOM CARD ARTWORK ====================
static class CardArtCanvas extends JPanel {
final Card card;
CardArtCanvas(Card card) {
this.card = card;
setPreferredSize(new Dimension(112, 48));
setOpaque(false);
}
@Override
protected void paintComponent(Graphics g) {
super.paintComponent(g);
Graphics2D g2 = (Graphics2D) g.create();
g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
int w = getWidth();
int h = getHeight();
int cx = w / 2;
int cy = h / 2;
Color bg1 = card.type == CardType.CREATURE ? new Color(25, 38, 52) : new Color(58, 24, 78);
Color bg2 = card.cost >= 7 ? new Color(90, 60, 20) : new Color(15, 22, 30);
g2.setPaint(new GradientPaint(0, 0, bg1, w, h, bg2));
g2.fillRoundRect(6, 2, w - 12, h - 4, 8, 8);
g2.setColor(card.cost >= 7 ? new Color(241, 196, 15, 160) : new Color(255, 255, 255, 55));
g2.drawRoundRect(6, 2, w - 12, h - 4, 8, 8);
if (card.cost >= 7) {
g2.setColor(new Color(241, 196, 15, 45));
g2.fillOval(cx - 22, cy - 18, 44, 36);
}
if (card.type == CardType.SPELL) {
if (card.attack > 0) {
g2.setColor(new Color(231, 76, 60, 180));
g2.fillOval(cx - 12, cy - 12, 24, 24);
g2.setColor(new Color(241, 196, 15));
g2.fillOval(cx - 6, cy - 6, 12, 12);
g2.setStroke(new BasicStroke(2f));
g2.drawLine(cx - 18, cy - 13, cx + 18, cy + 13);
g2.drawLine(cx + 18, cy - 13, cx - 18, cy + 13);
} else {
g2.setColor(new Color(46, 204, 113, 70));
g2.fillOval(cx - 15, cy - 15, 30, 30);
g2.setColor(new Color(88, 214, 141));
g2.fillRoundRect(cx - 3, cy - 12, 6, 24, 3, 3);
g2.fillRoundRect(cx - 12, cy - 3, 24, 6, 3, 3);
}
} else {
switch (card.ability) {
case TAUNT: {
Path2D shield = new Path2D.Double();
shield.moveTo(cx - 13, cy - 13);
shield.lineTo(cx + 13, cy - 13);
shield.lineTo(cx + 13, cy + 2);
shield.lineTo(cx, cy + 15);
shield.lineTo(cx - 13, cy + 2);
shield.closePath();
g2.setColor(new Color(149, 165, 166));
g2.fill(shield);
g2.setColor(Color.WHITE);
g2.setStroke(new BasicStroke(2f));
g2.draw(shield);
break;
}
case RUSH: {
Polygon bolt = new Polygon();
bolt.addPoint(cx + 3, cy - 15);
bolt.addPoint(cx - 10, cy + 2);
bolt.addPoint(cx - 2, cy + 2);
bolt.addPoint(cx - 5, cy + 15);
bolt.addPoint(cx + 10, cy - 2);
bolt.addPoint(cx + 2, cy - 2);
g2.setColor(new Color(241, 196, 15));
g2.fill(bolt);
break;
}
case LIFESTEAL: {
g2.setColor(new Color(231, 76, 60));
g2.fillOval(cx - 12, cy - 10, 13, 13);
g2.fillOval(cx - 1, cy - 10, 13, 13);
Polygon tri = new Polygon();
tri.addPoint(cx - 12, cy - 2);
tri.addPoint(cx + 12, cy - 2);
tri.addPoint(cx, cy + 13);
g2.fill(tri);
break;
}
case POISON: {
g2.setColor(new Color(46, 204, 113));
g2.fillOval(cx - 10, cy - 5, 20, 18);
Polygon tip = new Polygon();
tip.addPoint(cx - 9, cy - 2);
tip.addPoint(cx + 9, cy - 2);
tip.addPoint(cx, cy - 15);
g2.fill(tip);
break;
}
default: {
g2.setStroke(new BasicStroke(2.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
g2.setColor(new Color(189, 195, 199));
g2.drawLine(cx - 13, cy - 11, cx + 13, cy + 11);
g2.drawLine(cx + 13, cy - 11, cx - 13, cy + 11);
g2.setColor(GOLD);
g2.fillOval(cx - 4, cy - 4, 8, 8);
break;
}
}
}
g2.dispose();
}
}
// ==================== PLAYER & ENGINE ====================
static class Player {
String name;
int hp = MAX_HP;
int maxMana = 0;
int mana = 0;
int tempMana = 0;
CardList deck = new CardList();
CardList hand = new CardList();
CardList board = new CardList();
CardList discard = new CardList();
Player(String name, CardList customDeck) {
this.name = name;
CardList source = (customDeck != null && customDeck.size() == DECK_SIZE) ? customDeck : buildDefaultDeck();
for (Card c : source) {
this.deck.add(c.copy());
}
Collections.shuffle(deck);
for (int i = 0; i < START_HAND; i++) drawCard();
}
int totalMana() {
return mana + tempMana;
}
void spendMana(int amount) {
// Spend temporary turn-only mana first, then regular mana
if (tempMana >= amount) {
tempMana -= amount;
} else {
int rem = amount - tempMana;
tempMana = 0;
mana -= rem;
}
}
String drawCard() {
if (deck.isEmpty()) {
hp -= 2;
return name + " is out of cards! Took 2 fatigue dmg.";
}
Card c = deck.remove(0);
if (hand.size() < MAX_HAND) {
hand.add(c);
return name + " drew a card.";
}
discard.add(c);
return name + "'s hand is full! Burned " + c.name + ".";
}
void startTurn() {
if (maxMana < MAX_MANA) maxMana++;
mana = maxMana;
tempMana = 0; // Unspent temporary mana expires at turn transition
for (Card c : board) {
c.canAttack = true;
c.summonedThisTurn = false;
}
}
boolean hasTaunt() {
for (Card c : board) {
if (c.ability == Ability.TAUNT) return true;
}
return false;
}
}
static class GameEngine {
Player p1, p2;
int activeIdx = 0;
int turnNumber = 1;
String lastLog = "Turn 1: Match started! Left-click to play, Right-click hand card to discard for +1 Temp Mana.";
String lastEvent = "START";
StringList battleHistory = new StringList();
GameEngine(String name1, CardList deck1, String name2, CardList deck2) {
p1 = new Player(name1, deck1);
p2 = new Player(name2, deck2);
p1.startTurn();
p1.drawCard();
recordLog("Match started: " + name1 + " vs " + name2 + " (40 HP, 40-Card Decks)");
recordLog("Turn 1: " + p1.name + "'s turn.");
}
void recordLog(String entry) {
lastLog = entry;
battleHistory.add(entry);
if (battleHistory.size() > 80) {
battleHistory.remove(0);
}
}
Player active() { return activeIdx == 0 ? p1 : p2; }
Player opponent() { return activeIdx == 0 ? p2 : p1; }
boolean isGameOver() { return p1.hp <= 0 || p2.hp <= 0; }
String getWinner() {
if (p1.hp <= 0 && p2.hp <= 0) return "Draw!";
return p1.hp > 0 ? p1.name : p2.name;
}
synchronized boolean executeCommand(int playerIdx, String cmd) {
if (playerIdx != activeIdx || isGameOver()) return false;
Player me = active();
Player opp = opponent();
StringList parts = StringList.fromSplit(cmd.trim(), " ");
try {
switch (parts.get(0)) {
case "play": {
int idx = Integer.parseInt(parts.get(1));
if (idx < 0 || idx >= me.hand.size()) return false;
Card c = me.hand.get(idx);
if (c.cost > me.totalMana()) {
lastLog = "Not enough Mana for " + c.name + "!";
lastEvent = "ERROR";
return false;
}
if (c.type == CardType.CREATURE) {
if (me.board.size() >= MAX_BOARD) {
lastLog = "Your board is full (Max 6)!";
lastEvent = "ERROR";
return false;
}
me.spendMana(c.cost);
me.hand.remove(idx);
c.summonedThisTurn = true;
c.canAttack = (c.ability == Ability.RUSH);
me.board.add(c);
recordLog(me.name + " summoned " + c.name + (c.ability != Ability.NONE ? " (" + c.ability + ")" : "") + ".");
lastEvent = "SUMMON";
} else {
me.spendMana(c.cost);
me.hand.remove(idx);
me.discard.add(c);
if (c.attack > 0) {
opp.hp -= c.attack;
recordLog(me.name + " cast " + c.name + " dealing " + c.attack + " dmg to " + opp.name + ".");
} else {
me.hp = Math.min(MAX_HP, me.hp + c.health);
recordLog(me.name + " cast " + c.name + " restoring " + c.health + " HP.");
}
lastEvent = "SPELL";
}
return true;
}
case "discard": {
int idx = Integer.parseInt(parts.get(1));
if (idx < 0 || idx >= me.hand.size()) return false;
Card burned = me.hand.remove(idx);
me.discard.add(burned);
me.tempMana++;
recordLog(me.name + " discarded " + burned.name + " for +1 Temp Mana (Total: " + me.totalMana() + ").");
lastEvent = "DISCARD";
return true;
}
case "attack": {
int myIdx = Integer.parseInt(parts.get(1));
int targetIdx = Integer.parseInt(parts.get(2));
if (myIdx < 0 || myIdx >= me.board.size()) return false;
Card attacker = me.board.get(myIdx);
if (!attacker.canAttack) {
lastLog = attacker.name + " cannot attack right now.";
lastEvent = "ERROR";
return false;
}
if (targetIdx == -1) {
if (attacker.summonedThisTurn && attacker.ability == Ability.RUSH) {
lastLog = attacker.name + " has Rush and can only attack creatures this turn!";
lastEvent = "ERROR";
return false;
}
if (opp.hasTaunt()) {
lastLog = "A creature with TAUNT is blocking the enemy hero!";
lastEvent = "ERROR";
return false;
}
opp.hp -= attacker.attack;
attacker.canAttack = false;
String msg = attacker.name + " hit " + opp.name + " for " + attacker.attack + " dmg";
if (attacker.ability == Ability.LIFESTEAL) {
me.hp = Math.min(MAX_HP, me.hp + attacker.attack);
msg += " (Lifesteal +" + attacker.attack + " HP)";
}
recordLog(msg + ".");
lastEvent = "ATTACK";
return true;
} else if (targetIdx >= 0 && targetIdx < opp.board.size()) {
Card defender = opp.board.get(targetIdx);
if (opp.hasTaunt() && defender.ability != Ability.TAUNT) {
lastLog = "You must attack a creature with TAUNT first!";
lastEvent = "ERROR";
return false;
}
defender.health -= attacker.attack;
attacker.health -= defender.attack;
attacker.canAttack = false;
String msg = attacker.name + " attacked " + defender.name;
if (attacker.ability == Ability.LIFESTEAL && attacker.attack > 0) {
me.hp = Math.min(MAX_HP, me.hp + attacker.attack);
msg += " (Lifesteal +" + attacker.attack + " HP)";
}
if (attacker.ability == Ability.POISON && attacker.attack > 0) {
defender.health = 0;
msg += " (Poison)";
}
if (defender.ability == Ability.POISON && defender.attack > 0) {
attacker.health = 0;
msg += " (Defender Poison)";
}
if (defender.health <= 0) {
opp.board.remove(targetIdx);
opp.discard.add(defender);
msg += " - " + defender.name + " died";
}
if (attacker.health <= 0) {
me.board.remove(myIdx);
me.discard.add(attacker);
msg += " - " + attacker.name + " died";
}
recordLog(msg + ".");
lastEvent = "ATTACK";
return true;
}
return false;
}
case "end": {
me.tempMana = 0;
activeIdx = 1 - activeIdx;
if (activeIdx == 0) turnNumber++;
Player next = active();
next.startTurn();
String drawMsg = next.drawCard();
recordLog("Turn " + turnNumber + ": " + me.name + " ended turn. " + drawMsg);
lastEvent = "TURN";
return true;
}
}
} catch (Exception ignored) {}
return false;
}
String serializeState(int viewerIdx) {
Player me = viewerIdx == 0 ? p1 : p2;
Player opp = viewerIdx == 0 ? p2 : p1;
StringBuilder sb = new StringBuilder();
sb.append(activeIdx == viewerIdx).append("#");
sb.append(isGameOver()).append("#");
sb.append(getWinner()).append("#");
sb.append(lastLog.replace("#", "/")).append("#");
sb.append(lastEvent).append("#");
sb.append(me.name).append(",").append(me.hp).append(",").append(me.mana).append(",").append(me.maxMana).append(",").append(me.deck.size()).append(",").append(me.tempMana).append("#");
sb.append(opp.name).append(",").append(opp.hp).append(",").append(opp.mana).append(",").append(opp.maxMana).append(",").append(opp.deck.size()).append(",").append(opp.hand.size()).append(",").append(opp.tempMana).append("#");
sb.append(encodeList(me.hand)).append("#");
sb.append(encodeList(me.board)).append("#");
sb.append(encodeList(opp.board)).append("#");
sb.append(encodeHistory());
sb.append("#").append(encodeList(me.discard));
sb.append("#").append(encodeList(opp.discard));
return sb.toString();
}
String encodeHistory() {
if (battleHistory.isEmpty()) return "NONE";
StringBuilder sb = new StringBuilder();
for (int i = 0; i < battleHistory.size(); i++) {
if (i > 0) sb.append("~");
sb.append(battleHistory.get(i).replace("#", "/").replace("~", "-"));
}
return sb.toString();
}
static String encodeList(CardList list) {
if (list.isEmpty()) return "NONE";
StringBuilder sb = new StringBuilder();
for (int i = 0; i < list.size(); i++) {
if (i > 0) sb.append("~");
sb.append(list.get(i).serialize());
}
return sb.toString();
}
}
// ==================== GUI STATE & SCREEN ROUTER ====================
enum Mode { VS_COM, LOCAL_2P, ONLINE_HOST, ONLINE_CLIENT, STORY }
private Mode currentMode;
private Difficulty comDifficulty = Difficulty.NORMAL;
private GameEngine engine;
private int selectedAttackerIdx = -1;
private boolean gameOverShown = false;
private boolean isProcessingInput = false;
private String savedP1Name = "Player 1";
private String savedP2Name = "Player 2";
private CardList savedP1Deck;
private CardList savedP2Deck;
private final AccountClient accountClient = new AccountClient();
private AccountClient.Profile accountProfile;
private JLabel accountStatusLabel;
private JLabel accountProgressLabel;
private ServerSocket serverSocket;
private Socket clientSocket;
private PrintWriter netOut;
private BufferedReader netIn;
private int storyChapter = 1;
private int storyUnlockedChapter = 1;
// Root CardLayout to switch cleanly between Main Home Page and Battle Arena
private CardLayout rootLayout = new CardLayout();
private JPanel rootContainer = new JPanel(rootLayout);
// Battle Arena UI Components
private JLabel statusBanner = new JLabel("Welcome to ChronoClash!", SwingConstants.CENTER);
private JPanel oppStatsPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 18, 5));
private JPanel oppBoardPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 6));
private JPanel myBoardPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 6));
private JPanel myHandPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 6));
private JPanel myStatsPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 18, 5));
private JTextArea battleLogArea = new JTextArea();
private JButton endTurnBtn = new JButton("END TURN");
private JButton attackHeroBtn = new JButton("ATTACK ENEMY PLAYER");
private JButton quitMatchBtn = new JButton("QUIT MATCH");
// Theme Colors
private final Color BG_DARK = new Color(20, 24, 34);
private final Color BOARD_BG = new Color(32, 38, 52);
private final Color CARD_CREATURE = new Color(46, 66, 86);
private final Color CARD_SPELL = new Color(96, 46, 118);
private final static Color GOLD = new Color(241, 196, 15);
public ChronoClash() {
int localAccountPort = accountClient.embeddedLocalServerPort();
if (localAccountPort != -1) {
try {
AccountServer.ensureLocalServer(localAccountPort);
} catch (IOException e) {
JOptionPane.showMessageDialog(null,
"Could not start the local account service: " + e.getMessage()
    + "\nCheck that the configured account port is available.",
"Account Service Error", JOptionPane.ERROR_MESSAGE);
throw new IllegalStateException("Could not start the local account service.", e);
}
}
ToolTipManager.sharedInstance().setInitialDelay(250);
ToolTipManager.sharedInstance().setDismissDelay(15000);
UIManager.put("ToolTip.background", new Color(18, 22, 32));
UIManager.put("ToolTip.foreground", Color.WHITE);
UIManager.put("ToolTip.border", BorderFactory.createLineBorder(GOLD, 2));
CardList loaded = loadDeckFromFile();
savedP1Deck = (loaded != null) ? loaded : buildDefaultDeck();
savedP2Deck = buildDefaultDeck();
setTitle("ChronoClash TCG - Expanded Edition");
setSize(1280, 840);
setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
setLocationRelativeTo(null);
rootContainer.add(buildHomeScreen(), "HOME");
rootContainer.add(buildBattleScreen(), "BATTLE");
add(rootContainer);
setVisible(true);
goToHomePage();
authenticateUser();
}
// ==================== MAIN HOME PAGE ====================
private JPanel buildHomeScreen() {
JPanel home = new JPanel(new BorderLayout());
home.setBackground(BG_DARK);
home.setBorder(new EmptyBorder(30, 40, 30, 40));
// Title Header
JPanel titleBox = new JPanel(new GridLayout(4, 1, 0, 8));
titleBox.setOpaque(false);
JLabel titleLbl = new JLabel("CHRONOCLASH TCG", SwingConstants.CENTER);
titleLbl.setFont(new Font("SansSerif", Font.BOLD, 44));
titleLbl.setForeground(GOLD);
JLabel subLbl = new JLabel("40-Card Decks  |  40 Hero HP  |  6 Battlefield Slots  |  Burn Cards for Temp Mana", SwingConstants.CENTER);
subLbl.setFont(new Font("SansSerif", Font.BOLD, 15));
subLbl.setForeground(new Color(174, 214, 241));
JLabel tipLbl = new JLabel("TIP: Left-click a green card to play. Right-click any card in hand to discard it for +1 Temporary Mana this turn!", SwingConstants.CENTER);
tipLbl.setFont(new Font("SansSerif", Font.ITALIC, 13));
tipLbl.setForeground(Color.LIGHT_GRAY);
titleBox.add(titleLbl);
titleBox.add(subLbl);
titleBox.add(tipLbl);
JPanel accountPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 0));
accountPanel.setOpaque(false);
accountStatusLabel = new JLabel("Not signed in");
accountStatusLabel.setForeground(Color.WHITE);
accountProgressLabel = new JLabel("");
accountProgressLabel.setForeground(new Color(174, 214, 241));
JButton signOutButton = makeHomeButton("SIGN OUT", new Color(100, 105, 115));
signOutButton.addActionListener(e -> {
accountClient.logout();
accountProfile = null;
authenticateUser();
});
accountPanel.add(accountStatusLabel);
accountPanel.add(accountProgressLabel);
accountPanel.add(signOutButton);
titleBox.add(accountPanel);
home.add(titleBox, BorderLayout.NORTH);
// Center Mode Selection Grid
JPanel centerWrap = new JPanel(new GridBagLayout());
centerWrap.setOpaque(false);
JPanel btnStack = new JPanel(new GridLayout(6, 1, 0, 10));
btnStack.setOpaque(false);
btnStack.setPreferredSize(new Dimension(420, 390));
JButton vsComBtn = makeHomeButton("PLAY VS COM (AI)", new Color(39, 174, 96));
vsComBtn.addActionListener(e -> launchVsCom());
JButton storyBtn = makeHomeButton("STORY MODE - FRACTURED TIMELINE", new Color(230, 126, 34));
storyBtn.addActionListener(e -> launchStory());
JButton local2pBtn = makeHomeButton("LOCAL 2-PLAYER (PASS & PLAY)", new Color(41, 128, 185));
local2pBtn.addActionListener(e -> launchLocal2P());
JButton hostBtn = makeHomeButton("ONLINE MULTIPLAYER - HOST GAME", new Color(142, 68, 173));
hostBtn.addActionListener(e -> launchOnlineHost());
JButton joinBtn = makeHomeButton("ONLINE MULTIPLAYER - JOIN GAME", new Color(211, 84, 0));
joinBtn.addActionListener(e -> launchOnlineJoin());
JButton deckBtn = makeHomeButton("CUSTOM DECK BUILDER (40 CARDS)", new Color(52, 73, 94));
deckBtn.addActionListener(e -> {
savedP1Deck = openDeckBuilderDialog(savedP1Name, savedP1Deck, true);
});
btnStack.add(vsComBtn);
btnStack.add(storyBtn);
btnStack.add(local2pBtn);
btnStack.add(hostBtn);
btnStack.add(joinBtn);
btnStack.add(deckBtn);
centerWrap.add(btnStack);
home.add(centerWrap, BorderLayout.CENTER);
// Footer Quick Rules
JLabel footer = new JLabel("Keywords: [TAUNT] Must be attacked first   |   [RUSH] Attacks creatures immediately   |   [LIFESTEAL] Heals hero   |   [POISON] Instant lethal to creatures", SwingConstants.CENTER);
footer.setForeground(Color.GRAY);
footer.setFont(new Font("SansSerif", Font.PLAIN, 12));
home.add(footer, BorderLayout.SOUTH);
return home;
}
private void authenticateUser() {
while (!accountClient.isSignedIn()) {
JTextField usernameField = new JTextField(18);
JPasswordField passwordField = new JPasswordField(18);
JPanel fields = new JPanel(new GridLayout(2, 2, 8, 8));
fields.add(new JLabel("Username"));
fields.add(usernameField);
fields.add(new JLabel("Password (10+ characters)"));
fields.add(passwordField);
Object[] options = {"Sign In", "Create Account", "Exit"};
int choice = JOptionPane.showOptionDialog(this, fields, "ChronoClash Account",
JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, options, options[0]);
if (choice == 2 || choice == JOptionPane.CLOSED_OPTION) {
System.exit(0);
return;
}
if (choice != 0 && choice != 1) continue;
char[] password = passwordField.getPassword();
try {
if (choice == 1) accountClient.register(usernameField.getText().trim(), password);
else accountClient.login(usernameField.getText().trim(), password);
accountProfile = accountClient.loadProfile();
CardList accountDeck = cardListFromNames(accountProfile.deck);
if (accountProfile.username == null || accountProfile.username.isEmpty()) {
throw new IllegalStateException("The account service returned an invalid username.");
}
savedP1Name = accountProfile.username;
savedP1Deck = accountDeck;
updateAccountDisplay();
} catch (Exception e) {
accountClient.logout();
JOptionPane.showMessageDialog(this, e.getMessage(), "Account Sign-In Failed", JOptionPane.ERROR_MESSAGE);
} finally {
java.util.Arrays.fill(password, '\0');
}
}
}
private void updateAccountDisplay() {
if (accountProfile == null) return;
accountStatusLabel.setText("SIGNED IN: " + accountProfile.username);
accountProgressLabel.setText("Wins: " + accountProfile.wins + " | Losses: " + accountProfile.losses);
}
private static CardList cardListFromNames(java.util.List<String> names) {
if (names == null || names.size() != DECK_SIZE) {
throw new IllegalStateException("The saved account deck is invalid; expected exactly 40 cards.");
}
CardList catalog = getCardCatalog();
CardList deck = new CardList();
IntList counts = new IntList();
counts.fillZeros(catalog.size());
for (String name : names) {
boolean found = false;
for (int i = 0; i < catalog.size(); i++) {
if (catalog.get(i).name.equals(name)) {
int count = counts.getInt(i) + 1;
if (count > MAX_COPIES) {
throw new IllegalStateException("The saved account deck has more than 4 copies of " + name + ".");
}
counts.setInt(i, count);
deck.add(catalog.get(i).copy());
found = true;
break;
}
}
if (!found) throw new IllegalStateException("The saved account deck contains an unknown card: " + name);
}
return deck;
}
private boolean saveAccountDeck(CardList deck, boolean showSuccess) {
if (deck == null || deck.size() != DECK_SIZE) return false;
java.util.List<String> names = new ArrayList<>();
for (Card card : deck) names.add(card.name);
try {
accountClient.saveDeck(names);
} catch (Exception e) {
JOptionPane.showMessageDialog(this, "Could not save your account deck: " + e.getMessage(),
"Account Save Failed", JOptionPane.ERROR_MESSAGE);
return false;
}
try {
accountProfile = accountClient.loadProfile();
updateAccountDisplay();
} catch (Exception e) {
JOptionPane.showMessageDialog(this, "Deck saved, but account progress could not be refreshed: " + e.getMessage(),
"Account Refresh Failed", JOptionPane.ERROR_MESSAGE);
}
if (showSuccess) JOptionPane.showMessageDialog(this, "Deck saved to your account.", "Deck Saved", JOptionPane.INFORMATION_MESSAGE);
return true;
}
private JButton makeHomeButton(String text, Color bg) {
JButton b = new JButton(text);
b.setFont(new Font("SansSerif", Font.BOLD, 16));
b.setBackground(bg);
b.setForeground(Color.WHITE);
b.setFocusPainted(false);
b.setBorder(BorderFactory.createLineBorder(GOLD, 1));
b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
return b;
}
private void styleActionButton(JButton button, Color background, int fontSize) {
button.setUI(new javax.swing.plaf.basic.BasicButtonUI());
button.setOpaque(true);
button.setContentAreaFilled(true);
button.setBackground(background);
button.setForeground(Color.WHITE);
button.setFont(new Font("SansSerif", Font.BOLD, fontSize));
button.setFocusPainted(false);
button.setBorder(BorderFactory.createCompoundBorder(
BorderFactory.createLineBorder(new Color(220, 225, 235)),
new EmptyBorder(8, 12, 8, 12)));
}
private void goToHomePage() {
closeNetwork();
gameOverShown = false;
selectedAttackerIdx = -1;
isProcessingInput = false;
rootLayout.show(rootContainer, "HOME");
}
// ==================== BATTLE ARENA UI ====================
private JPanel buildBattleScreen() {
JPanel battleRoot = new JPanel(new BorderLayout());
battleRoot.setBackground(BG_DARK);
statusBanner.setFont(new Font("SansSerif", Font.BOLD, 14));
statusBanner.setForeground(GOLD);
statusBanner.setOpaque(true);
statusBanner.setBackground(new Color(15, 18, 25));
statusBanner.setBorder(new EmptyBorder(9, 10, 9, 10));
battleRoot.add(statusBanner, BorderLayout.NORTH);
// Main Left/Center Battlefield
JPanel centerArena = new JPanel(new BorderLayout(0, 6));
centerArena.setBackground(BG_DARK);
centerArena.setBorder(new EmptyBorder(6, 12, 6, 8));
oppStatsPanel.setBackground(new Color(45, 25, 30));
oppStatsPanel.setBorder(BorderFactory.createLineBorder(new Color(150, 50, 50), 1));
centerArena.add(oppStatsPanel, BorderLayout.NORTH);
JPanel boardsGrid = new JPanel(new GridLayout(3, 1, 0, 6));
boardsGrid.setBackground(BG_DARK);
oppBoardPanel.setBackground(BOARD_BG);
oppBoardPanel.setBorder(BorderFactory.createTitledBorder(
BorderFactory.createLineBorder(Color.GRAY), "OPPONENT'S BATTLEFIELD (Max 6 Creatures | Hover to Inspect)",
TitledBorder.LEFT, TitledBorder.TOP, new Font("SansSerif", Font.BOLD, 11), Color.LIGHT_GRAY));
myBoardPanel.setBackground(BOARD_BG);
myBoardPanel.setBorder(BorderFactory.createTitledBorder(
BorderFactory.createLineBorder(Color.GRAY), "YOUR BATTLEFIELD (Max 6 Creatures | Click upright unit, then target)",
TitledBorder.LEFT, TitledBorder.TOP, new Font("SansSerif", Font.BOLD, 11), Color.LIGHT_GRAY));
myHandPanel.setBackground(new Color(28, 34, 46));
myHandPanel.setBorder(BorderFactory.createTitledBorder(
BorderFactory.createLineBorder(GOLD), "YOUR HAND (Left-Click: Play | Right-Click: Discard for +1 Temp Mana)",
TitledBorder.LEFT, TitledBorder.TOP, new Font("SansSerif", Font.BOLD, 11), GOLD));
boardsGrid.add(oppBoardPanel);
boardsGrid.add(myBoardPanel);
boardsGrid.add(myHandPanel);
centerArena.add(boardsGrid, BorderLayout.CENTER);
battleRoot.add(centerArena, BorderLayout.CENTER);
// Right Sidebar: Live Battle Log
JPanel logPanel = new JPanel(new BorderLayout());
logPanel.setPreferredSize(new Dimension(265, 0));
logPanel.setBackground(new Color(16, 20, 28));
logPanel.setBorder(BorderFactory.createCompoundBorder(
new EmptyBorder(6, 0, 6, 12),
BorderFactory.createTitledBorder(
BorderFactory.createLineBorder(new Color(90, 105, 130)), "BATTLE LOG",
TitledBorder.LEFT, TitledBorder.TOP, new Font("SansSerif", Font.BOLD, 11), GOLD)
));
battleLogArea.setEditable(false);
battleLogArea.setLineWrap(true);
battleLogArea.setWrapStyleWord(true);
battleLogArea.setBackground(new Color(16, 20, 28));
battleLogArea.setForeground(new Color(220, 225, 235));
battleLogArea.setFont(new Font("Monospaced", Font.PLAIN, 11));
battleLogArea.setBorder(new EmptyBorder(6, 6, 6, 6));
JScrollPane logScroll = new JScrollPane(battleLogArea);
logScroll.setBorder(null);
logPanel.add(logScroll, BorderLayout.CENTER);
battleRoot.add(logPanel, BorderLayout.EAST);
// Bottom Controls
JPanel bottomBar = new JPanel(new BorderLayout());
bottomBar.setBackground(new Color(18, 22, 30));
bottomBar.setBorder(new EmptyBorder(8, 15, 8, 15));
myStatsPanel.setOpaque(false);
bottomBar.add(myStatsPanel, BorderLayout.NORTH);
JPanel actionBtns = new JPanel(new GridLayout(1, 3, 10, 0));
actionBtns.setOpaque(false);
styleActionButton(attackHeroBtn, new Color(192, 57, 43), 13);
attackHeroBtn.addActionListener(e -> {
if (!isProcessingInput && selectedAttackerIdx != -1) {
int attacker = selectedAttackerIdx;
selectedAttackerIdx = -1;
sendAction("attack " + attacker + " -1");
}
});
styleActionButton(endTurnBtn, new Color(39, 174, 96), 14);
endTurnBtn.addActionListener(e -> {
if (!isProcessingInput) {
selectedAttackerIdx = -1;
sendAction("end");
}
});
styleActionButton(quitMatchBtn, new Color(100, 105, 115), 13);
quitMatchBtn.addActionListener(e -> {
int confirm = JOptionPane.showConfirmDialog(this,
"Leave this match and return to the Home Page?",
"Return Home", JOptionPane.YES_NO_OPTION);
if (confirm == JOptionPane.YES_OPTION) {
goToHomePage();
}
});
actionBtns.add(attackHeroBtn);
actionBtns.add(endTurnBtn);
actionBtns.add(quitMatchBtn);
bottomBar.add(actionBtns, BorderLayout.SOUTH);
battleRoot.add(bottomBar, BorderLayout.SOUTH);
return battleRoot;
}
// ==================== VISUAL ANIMATION & FX ====================
private void triggerVisualFX(String eventType) {
if (eventType == null) return;
Color flashColor = null;
switch (eventType) {
case "SUMMON":
SoundFX.playSummon();
flashColor = new Color(30, 90, 50);
break;
case "SPELL":
SoundFX.playSpell();
flashColor = new Color(85, 35, 110);
break;
case "ATTACK":
SoundFX.playAttack();
flashColor = new Color(130, 30, 30);
break;
case "DISCARD":
SoundFX.playDiscard();
flashColor = new Color(25, 85, 115);
break;
case "TURN":
SoundFX.playTurn();
flashColor = new Color(30, 65, 105);
break;
case "ERROR":
SoundFX.playError();
flashColor = new Color(110, 60, 15);
break;
default:
return;
}
statusBanner.setBackground(flashColor);
javax.swing.Timer resetTimer = new javax.swing.Timer(260, e -> statusBanner.setBackground(new Color(15, 18, 25)));
resetTimer.setRepeats(false);
resetTimer.start();
}
// ==================== MODE LAUNCHERS & DECK BUILDER ====================
private void closeNetwork() {
try { if (netOut != null) netOut.close(); } catch (Exception ignored) {}
try { if (netIn != null) netIn.close(); } catch (Exception ignored) {}
try { if (clientSocket != null) clientSocket.close(); } catch (Exception ignored) {}
try { if (serverSocket != null) serverSocket.close(); } catch (Exception ignored) {}
netOut = null;
netIn = null;
clientSocket = null;
serverSocket = null;
}
private void launchVsCom() {
currentMode = Mode.VS_COM;
StringList diffOpts = new StringList();
Collections.addAll(diffOpts, "Easy", "Normal", "Hard");
int dPick = JOptionPane.showOptionDialog(this,
"Select AI Difficulty:",
"COM Difficulty",
JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null, diffOpts.toObjArray(), diffOpts.get(1));
if (dPick == -1) return;
if (dPick == 0) comDifficulty = Difficulty.EASY;
else if (dPick == 2) comDifficulty = Difficulty.HARD;
else comDifficulty = Difficulty.NORMAL;
savedP1Name = accountProfile.username;
savedP2Name = "ChronoBot (" + comDifficulty + ")";
savedP1Deck = promptDeckSelection(savedP1Name, savedP1Deck, true);
savedP2Deck = (comDifficulty == Difficulty.HARD) ? buildHardComDeck() : buildDefaultDeck();
startOfflineMatch();
}
private void launchStory() {
currentMode = Mode.STORY;
savedP1Name = accountProfile.username;
savedP1Deck = promptDeckSelection(savedP1Name, savedP1Deck, true);

String[] chapterNames = {
"1. The Fracture Keeper",
"2. Venom at the Frontier",
"3. The Echo Knight",
"4. Shadow of the Void",
"5. Omega Chronarch"
};
StringList choices = new StringList();
for (int i = 0; i < storyUnlockedChapter; i++) choices.add(chapterNames[i]);
int pick = JOptionPane.showOptionDialog(this,
"Choose a chapter (1-" + storyUnlockedChapter + " unlocked):",
"ChronoClash Story",
JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null, choices.toObjArray(), choices.get(storyUnlockedChapter - 1));
if (pick == -1) return;
storyChapter = pick + 1;
startStoryChapter();
}
private void startStoryChapter() {
switch (storyChapter) {
case 1:
comDifficulty = Difficulty.NORMAL;
savedP2Name = "The Fracture Keeper";
savedP2Deck = buildStoryDeck(0, 2, 3, 5, 7, 8, 9, 10, 15, 18);
JOptionPane.showMessageDialog(this,
"CHAPTER I\n\nThe timestream is breaking. Defeat the Fracture Keeper and recover the first Chrono Shard.",
"Story: The Fracture", JOptionPane.INFORMATION_MESSAGE);
break;
case 2:
comDifficulty = Difficulty.NORMAL;
savedP2Name = "Venom General";
savedP2Deck = buildStoryDeck(1, 4, 6, 11, 12, 16, 17, 19, 20, 21);
JOptionPane.showMessageDialog(this,
"CHAPTER II\n\nA poisoned legion guards the Frontier. Break through its venomous ranks.",
"Story: Venom Frontier", JOptionPane.INFORMATION_MESSAGE);
break;
case 3:
comDifficulty = Difficulty.HARD;
savedP2Name = "The Echo Knight";
savedP2Deck = buildStoryDeck(2, 3, 7, 8, 10, 11, 13, 15, 18, 21);
JOptionPane.showMessageDialog(this,
"CHAPTER III\n\nAn echo of every defeated rival stands behind the Echo Knight. Survive and strike back.",
"Story: Echo Knight", JOptionPane.INFORMATION_MESSAGE);
break;
case 4:
comDifficulty = Difficulty.HARD;
savedP2Name = "Void Harbinger";
savedP2Deck = buildStoryDeck(10, 13, 14, 16, 18, 19, 20, 21, 22, 23);
JOptionPane.showMessageDialog(this,
"CHAPTER IV\n\nThe Void Harbinger is warping the final Chrono Shard. Stop it before history collapses.",
"Story: Shadow of the Void", JOptionPane.INFORMATION_MESSAGE);
break;
default:
storyChapter = 5;
comDifficulty = Difficulty.HARD;
savedP2Name = "Omega Chronarch";
savedP2Deck = buildStoryDeck(18, 19, 20, 21, 22, 23, 15, 16, 13, 10);
JOptionPane.showMessageDialog(this,
"FINAL CHAPTER\n\nFace the Omega Chronarch and restore the timeline.",
"Story: Omega Chronarch", JOptionPane.WARNING_MESSAGE);
break;
}
startOfflineMatch();
}
private void launchLocal2P() {
currentMode = Mode.LOCAL_2P;
savedP1Name = accountProfile.username;
savedP1Deck = promptDeckSelection(savedP1Name, savedP1Deck, true);
String n2 = JOptionPane.showInputDialog(this, "Enter Player 2 name:", "Player 2");
if (n2 == null) return;
savedP2Name = n2.trim().isEmpty() ? "Player 2" : n2.trim();
savedP2Deck = promptDeckSelection(savedP2Name, savedP2Deck, false);
startOfflineMatch();
}
private void launchOnlineHost() {
currentMode = Mode.ONLINE_HOST;
savedP1Name = accountProfile.username;
savedP1Deck = promptDeckSelection(savedP1Name, savedP1Deck, true);
rootLayout.show(rootContainer, "BATTLE");
startHost();
}
private void launchOnlineJoin() {
currentMode = Mode.ONLINE_CLIENT;
savedP2Name = accountProfile.username;
savedP2Deck = promptDeckSelection(savedP2Name, savedP2Deck, true);
rootLayout.show(rootContainer, "BATTLE");
startClient();
}
private void startOfflineMatch() {
gameOverShown = false;
selectedAttackerIdx = -1;
isProcessingInput = false;
engine = new GameEngine(savedP1Name, savedP1Deck, savedP2Name, savedP2Deck);
rootLayout.show(rootContainer, "BATTLE");
refreshFromEngine();
}
private CardList promptDeckSelection(String playerName, CardList currentDeck, boolean saveToAccount) {
CardList fileDeck = loadDeckFromFile();
StringList choiceList = new StringList();
choiceList.add("Use Current / Starter Deck (40 Cards)");
choiceList.add("Open 40-Card Deck Builder");
if (fileDeck != null) {
choiceList.add("Load Saved Deck (" + DECK_FILE + ")");
}
int pick = JOptionPane.showOptionDialog(this,
playerName + ": Choose your 40-card deck setup:",
"Deck Selection - " + playerName,
JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null, choiceList.toObjArray(), choiceList.get(0));
if (pick == 1) {
return openDeckBuilderDialog(playerName, currentDeck, saveToAccount);
} else if (pick == 2 && fileDeck != null) {
if (saveToAccount && !saveAccountDeck(fileDeck, false)) return currentDeck;
return fileDeck;
}
return (currentDeck != null && currentDeck.size() == DECK_SIZE) ? currentDeck : buildDefaultDeck();
}
private CardList openDeckBuilderDialog(String playerName, CardList initialDeck, boolean saveToAccount) {
JDialog dialog = new JDialog(this, "Deck Builder - " + playerName + " (Select 40 Cards, Max 4 per Card)", true);
dialog.setSize(900, 640);
dialog.setLocationRelativeTo(this);
dialog.setLayout(new BorderLayout(10, 10));
dialog.getContentPane().setBackground(BG_DARK);
CardList catalog = getCardCatalog();
IntList counts = new IntList();
counts.fillZeros(catalog.size());
if (initialDeck != null && initialDeck.size() == DECK_SIZE) {
for (Card c : initialDeck) {
for (int i = 0; i < catalog.size(); i++) {
if (catalog.get(i).name.equals(c.name) && counts.getInt(i) < MAX_COPIES) {
counts.setInt(i, counts.getInt(i) + 1);
break;
}
}
}
}
JLabel headerLbl = new JLabel("", SwingConstants.CENTER);
headerLbl.setFont(new Font("SansSerif", Font.BOLD, 16));
headerLbl.setForeground(GOLD);
headerLbl.setBorder(new EmptyBorder(10, 10, 5, 10));
JButton confirmBtn = new JButton("Confirm Deck (40/40)");
styleActionButton(confirmBtn, new Color(39, 174, 96), 13);
JButton saveFileBtn = new JButton("Save to File (.txt)");
styleActionButton(saveFileBtn, new Color(41, 128, 185), 13);
JButton saveAccountBtn = new JButton("Save to Account");
styleActionButton(saveAccountBtn, new Color(39, 174, 96), 13);
saveAccountBtn.setVisible(saveToAccount);
Runnable updateHeader = () -> {
int total = counts.sum();
headerLbl.setText(playerName + "'s Deck: " + total + " / " + DECK_SIZE + " Cards (Max " + MAX_COPIES + " copies per card)");
confirmBtn.setEnabled(total == DECK_SIZE);
saveFileBtn.setEnabled(total == DECK_SIZE);
saveAccountBtn.setEnabled(total == DECK_SIZE);
};
updateHeader.run();
JPanel grid = new JPanel(new GridLayout(0, 2, 8, 8));
grid.setBackground(BG_DARK);
grid.setBorder(new EmptyBorder(10, 10, 10, 10));
LabelList countLabels = new LabelList();
for (int i = 0; i < catalog.size(); i++) {
final int cardIdx = i;
Card c = catalog.get(i);
JPanel row = new JPanel(new BorderLayout(8, 0));
row.setBackground(c.type == CardType.CREATURE ? CARD_CREATURE : CARD_SPELL);
row.setBorder(BorderFactory.createCompoundBorder(
BorderFactory.createLineBorder(c.cost >= 7 ? GOLD : Color.GRAY, 1),
new EmptyBorder(6, 10, 6, 10)));
row.setToolTipText(c.buildHoverHtml(""));
String abilTag = (c.ability != Ability.NONE) ? " (" + c.ability + ")" : "";
String stats = (c.type == CardType.CREATURE)
? String.format("(%d Mana) %s (%d/%d)%s", c.cost, c.name, c.attack, c.health, abilTag)
: String.format("(%d Mana) %s (%s)", c.cost, c.name, c.attack > 0 ? "Deal " + c.attack : "Heal " + c.health);
JLabel infoLbl = new JLabel(stats);
infoLbl.setForeground(c.cost >= 7 ? GOLD : Color.WHITE);
infoLbl.setFont(new Font("SansSerif", Font.BOLD, 12));
JPanel controls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 5, 0));
controls.setOpaque(false);
JLabel countLbl = new JLabel(counts.getInt(cardIdx) + "/" + MAX_COPIES);
countLbl.setForeground(GOLD);
countLbl.setFont(new Font("SansSerif", Font.BOLD, 13));
countLabels.add(countLbl);
JButton minusBtn = new JButton("-");
JButton plusBtn = new JButton("+");
styleActionButton(minusBtn, new Color(52, 73, 94), 14);
styleActionButton(plusBtn, new Color(52, 73, 94), 14);
minusBtn.setMargin(new Insets(2, 8, 2, 8));
plusBtn.setMargin(new Insets(2, 8, 2, 8));
minusBtn.addActionListener(e -> {
int cur = counts.getInt(cardIdx);
if (cur > 0) {
counts.setInt(cardIdx, cur - 1);
countLbl.setText((cur - 1) + "/" + MAX_COPIES);
updateHeader.run();
}
});
plusBtn.addActionListener(e -> {
int total = counts.sum();
int cur = counts.getInt(cardIdx);
if (cur < MAX_COPIES && total < DECK_SIZE) {
counts.setInt(cardIdx, cur + 1);
countLbl.setText((cur + 1) + "/" + MAX_COPIES);
updateHeader.run();
}
});
controls.add(minusBtn);
controls.add(countLbl);
controls.add(plusBtn);
row.add(infoLbl, BorderLayout.CENTER);
row.add(controls, BorderLayout.EAST);
grid.add(row);
}
JScrollPane scrollPane = new JScrollPane(grid);
scrollPane.getVerticalScrollBar().setUnitIncrement(16);
JPanel bottomBar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 10));
bottomBar.setBackground(new Color(18, 22, 30));
JButton clearBtn = new JButton("Clear All");
styleActionButton(clearBtn, new Color(100, 105, 115), 13);
clearBtn.addActionListener(e -> {
counts.fillZeros(catalog.size());
for (int i = 0; i < countLabels.size(); i++) {
countLabels.get(i).setText("0/" + MAX_COPIES);
}
updateHeader.run();
});
JButton loadBtn = new JButton("Load Saved (.txt)");
styleActionButton(loadBtn, new Color(41, 128, 185), 13);
loadBtn.addActionListener(e -> {
CardList loaded = loadDeckFromFile();
if (loaded == null) {
JOptionPane.showMessageDialog(dialog, "No saved 40-card deck found in " + DECK_FILE);
return;
}
counts.fillZeros(catalog.size());
for (Card c : loaded) {
for (int i = 0; i < catalog.size(); i++) {
if (catalog.get(i).name.equals(c.name) && counts.getInt(i) < MAX_COPIES) {
counts.setInt(i, counts.getInt(i) + 1);
break;
}
}
}
for (int i = 0; i < countLabels.size(); i++) {
countLabels.get(i).setText(counts.getInt(i) + "/" + MAX_COPIES);
}
updateHeader.run();
});
saveFileBtn.addActionListener(e -> {
CardList toSave = new CardList();
for (int i = 0; i < catalog.size(); i++) {
for (int q = 0; q < counts.getInt(i); q++) toSave.add(catalog.get(i).copy());
}
saveDeckToFile(toSave);
JOptionPane.showMessageDialog(dialog, "40-card deck saved to " + DECK_FILE + "!");
});
saveAccountBtn.addActionListener(e -> {
CardList toSave = new CardList();
for (int i = 0; i < catalog.size(); i++) {
for (int q = 0; q < counts.getInt(i); q++) toSave.add(catalog.get(i).copy());
}
saveAccountDeck(toSave, true);
});
final CardList resultDeck = new CardList();
confirmBtn.addActionListener(e -> {
for (int i = 0; i < catalog.size(); i++) {
for (int q = 0; q < counts.getInt(i); q++) resultDeck.add(catalog.get(i).copy());
}
if (saveToAccount && !saveAccountDeck(resultDeck, false)) return;
dialog.dispose();
});
bottomBar.add(clearBtn);
bottomBar.add(loadBtn);
bottomBar.add(saveFileBtn);
if (saveToAccount) bottomBar.add(saveAccountBtn);
bottomBar.add(confirmBtn);
dialog.add(headerLbl, BorderLayout.NORTH);
dialog.add(scrollPane, BorderLayout.CENTER);
dialog.add(bottomBar, BorderLayout.SOUTH);
dialog.setVisible(true);
if (resultDeck.size() == DECK_SIZE) return resultDeck;
return (initialDeck != null && initialDeck.size() == DECK_SIZE) ? initialDeck : buildDefaultDeck();
}
// ==================== ACTION DISPATCHER ====================
private void sendAction(String cmd) {
if (isProcessingInput) return;
isProcessingInput = true;
selectedAttackerIdx = -1;
try {
if (currentMode == Mode.ONLINE_CLIENT) {
if (netOut != null) netOut.println("CMD:" + cmd);
return;
}
int actingPlayer = (currentMode == Mode.LOCAL_2P) ? engine.activeIdx : 0;
boolean ok = engine.executeCommand(actingPlayer, cmd);
refreshFromEngine();
if (currentMode == Mode.ONLINE_HOST && netOut != null) {
netOut.println("STATE:" + engine.serializeState(1));
}
if (ok && !engine.isGameOver()) {
if ((currentMode == Mode.VS_COM || currentMode == Mode.STORY) && engine.activeIdx == 1) {
endTurnBtn.setEnabled(false);
javax.swing.Timer aiTimer = new javax.swing.Timer(650, e -> runComTurn());
aiTimer.setRepeats(false);
aiTimer.start();
} else if (currentMode == Mode.LOCAL_2P && cmd.equals("end")) {
JOptionPane.showMessageDialog(this,
"Pass the screen to " + engine.active().
name + "!\nClick OK when ready.",
"Turn Switch", JOptionPane.INFORMATION_MESSAGE);
refreshFromEngine();
}
}
} finally {
javax.swing.Timer unlockTimer = new javax.swing.Timer(120, e -> isProcessingInput = false);
unlockTimer.setRepeats(false);
unlockTimer.start();
}
}
// ==================== AI OPPONENT (EASY / NORMAL / HARD) ====================
private void runComTurn() {
Player com = engine.active();
Player human = engine.opponent();
Random rng = new Random();
// Hard AI may discard 1 lowest-value card if doing so lets it play an expensive powerhouse this turn
if (comDifficulty == Difficulty.HARD && com.hand.size() >= 2) {
int maxCostInHand = 0;
for (Card c : com.hand) {
if (c.type == CardType.CREATURE && com.board.size() >= MAX_BOARD) continue;
if (c.cost > maxCostInHand) maxCostInHand = c.cost;
}
if (maxCostInHand == com.totalMana() + 1) {
int lowestIdx = -1;
int lowestVal = 999;
for (int i = 0; i < com.hand.size(); i++) {
Card c = com.hand.get(i);
if (c.cost < maxCostInHand && c.cost < lowestVal) {
lowestVal = c.cost;
lowestIdx = i;
}
}
if (lowestIdx != -1) {
engine.executeCommand(1, "discard " + lowestIdx);
}
}
}
// Play cards based on difficulty
boolean played;
do {
played = false;
int chosenIdx = -1;
if (comDifficulty == Difficulty.EASY) {
IntList playable = new IntList();
for (int i = 0; i < com.hand.size(); i++) {
Card c = com.hand.get(i);
if (c.cost <= com.totalMana()) {
if (c.type == CardType.CREATURE && com.board.size() >= MAX_BOARD) continue;
playable.add(i);
}
}
if (!playable.isEmpty() && rng.nextInt(100) < 80) {
chosenIdx = playable.getInt(rng.nextInt(playable.size()));
}
} else {
int bestScore = -1;
for (int i = 0; i < com.hand.size(); i++) {
Card c = com.hand.get(i);
if (c.cost > com.totalMana()) continue;
if (c.type == CardType.CREATURE && com.board.size() >= MAX_BOARD) continue;
if (comDifficulty == Difficulty.HARD && c.type == CardType.SPELL && c.attack == 0 && com.hp >= MAX_HP - 2) {
continue;
}
int score = c.cost * 10 + c.attack + c.health;
if (comDifficulty == Difficulty.HARD && c.type == CardType.SPELL && c.attack >= human.hp) {
score += 500;
}
if (score > bestScore) {
bestScore = score;
chosenIdx = i;
}
}
}
if (chosenIdx != -1) {
engine.executeCommand(1, "play " + chosenIdx);
played = true;
}
} while (played && !engine.isGameOver());
// Attack decisions
for (int i = com.board.size() - 1; i >= 0; i--) {
if (engine.isGameOver()) break;
Card attacker = com.board.get(i);
if (!attacker.canAttack) continue;
boolean mustHitTaunt = human.hasTaunt();
boolean rushRestricted = attacker.summonedThisTurn && attacker.ability == Ability.RUSH;
if (comDifficulty == Difficulty.EASY) {
IntList validTargets = new IntList();
if (!mustHitTaunt && !rushRestricted) validTargets.add(-1);
for (int j = 0; j < human.board.size(); j++) {
if (mustHitTaunt && human.board.get(j).ability != Ability.TAUNT) continue;
validTargets.add(j);
}
if (!validTargets.isEmpty()) {
int pick = validTargets.getInt(rng.nextInt(validTargets.size()));
engine.executeCommand(1, "attack " + i + " " + pick);
}
} else if (comDifficulty == Difficulty.NORMAL) {
if (!mustHitTaunt && !rushRestricted && (human.hp <= attacker.attack || human.board.isEmpty())) {
engine.executeCommand(1, "attack " + i + " -1");
} else {
int target = -1;
for (int j = 0; j < human.board.size(); j++) {
Card candidate = human.board.get(j);
if (mustHitTaunt && candidate.ability != Ability.TAUNT) continue;
if (target == -1 || candidate.health <= attacker.attack || attacker.ability == Ability.POISON) {
target = j;
if (candidate.health <= attacker.attack || attacker.ability == Ability.POISON) break;
}
}
if (target != -1) {
engine.executeCommand(1, "attack " + i + " " + target);
}
}
} else {
int totalReadyFaceDmg = 0;
if (!mustHitTaunt) {
for (Card c : com.board) {
if (c.canAttack && !(c.summonedThisTurn && c.ability == Ability.RUSH)) {
totalReadyFaceDmg += c.attack;
}
}
}
if (!mustHitTaunt && !rushRestricted && totalReadyFaceDmg >= human.hp) {
engine.executeCommand(1, "attack " + i + " -1");
} else {
int bestTarget = -1;
int bestTradeScore = -999;
for (int j = 0; j < human.board.size(); j++) {
Card cand = human.board.get(j);
if (mustHitTaunt && cand.ability != Ability.TAUNT) continue;
boolean killsEnemy = (cand.health <= attacker.attack) || (attacker.ability == Ability.POISON && attacker.attack > 0);
boolean survives = (attacker.health > cand.attack) && !(cand.ability == Ability.POISON && cand.attack > 0);
int tradeScore = 0;
if (killsEnemy && survives) tradeScore = 100 + cand.attack * 5 + cand.cost * 3;
else if (killsEnemy && cand.cost >= attacker.cost) tradeScore = 60 + cand.attack * 4;
else if (mustHitTaunt) tradeScore = 20 + attacker.attack;
else if (cand.attack >= 5 && killsEnemy) tradeScore = 75;
if (tradeScore > bestTradeScore) {
bestTradeScore = tradeScore;
bestTarget = j;
}
}
if (bestTarget != -1 && bestTradeScore > 0) {
engine.executeCommand(1, "attack " + i + " " + bestTarget);
} else if (!mustHitTaunt && !rushRestricted) {
engine.executeCommand(1, "attack " + i + " -1");
}
}
}
}
if (!engine.isGameOver()) {
engine.executeCommand(1, "end");
}
isProcessingInput = false;
refreshFromEngine();
}
// ==================== ONLINE NETWORKING ====================
private void startHost() {
new Thread(() -> {
try {
serverSocket = new ServerSocket(5555);
String ip = InetAddress.getLocalHost().getHostAddress();
SwingUtilities.invokeLater(() -> statusBanner.setText("Hosting on IP: " + ip + " (Port 5555) - Waiting for opponent..."));
clientSocket = serverSocket.accept();
netOut = new PrintWriter(clientSocket.getOutputStream(), true);
netIn = new BufferedReader(new InputStreamReader(clientSocket.getInputStream()));
String hello = netIn.readLine();
StringList parts = StringList.fromSplitLimit(hello, "#", 2);
savedP2Name = parts.get(0);
savedP2Deck = parts.size() > 1 ? decodeList(parts.get(1)) : buildDefaultDeck();
gameOverShown = false;
engine = new GameEngine(savedP1Name, savedP1Deck, savedP2Name, savedP2Deck);
SwingUtilities.invokeLater(this::refreshFromEngine);
netOut.println("STATE:" + engine.serializeState(1));
String line;
while ((line = netIn.readLine()) != null) {
if (line.startsWith("CMD:")) {
String cmd = line.substring(4);
engine.executeCommand(1, cmd);
SwingUtilities.invokeLater(this::refreshFromEngine);
netOut.println("STATE:" + engine.serializeState(1));
} else if (line.equals("REMATCH")) {
gameOverShown = false;
selectedAttackerIdx = -1;
engine = new GameEngine(savedP1Name, savedP1Deck, savedP2Name, savedP2Deck);
SwingUtilities.invokeLater(this::refreshFromEngine);
netOut.println("STATE:" + engine.serializeState(1));
}
}
} catch (IOException e) {
SwingUtilities.invokeLater(() -> statusBanner.setText("Host session closed."));
}
}).start();
}
private void startClient() {
String ip = JOptionPane.showInputDialog(this, "Enter Host IP (use 'localhost' on same PC):", "localhost");
if (ip == null) {
goToHomePage();
return;
}
if (ip.trim().isEmpty()) ip = "localhost";
final String targetIp = ip.trim();
new Thread(() -> {
try {
clientSocket = new Socket(targetIp, 5555);
netOut = new PrintWriter(clientSocket.getOutputStream(), true);
netIn = new BufferedReader(new InputStreamReader(clientSocket.getInputStream()));
netOut.println(savedP2Name + "#" + GameEngine.encodeList(savedP2Deck));
String line;
while ((line = netIn.readLine()) != null) {
if (line.startsWith("STATE:")) {
final String stateData = line.substring(6);
SwingUtilities.invokeLater(() -> renderSerializedState(stateData, true));
}
}
} catch (IOException e) {
SwingUtilities.invokeLater(() -> {
JOptionPane.showMessageDialog(this, "Could not connect: " + e.getMessage());
goToHomePage();
});
}
}).start();
}
// ==================== VISUAL RENDERING ====================
private void refreshFromEngine() {
int viewerIdx = (currentMode == Mode.LOCAL_2P) ? engine.activeIdx : 0;
renderSerializedState(engine.serializeState(viewerIdx), true);
}
private void renderSerializedState(String data, boolean playFx) {
StringList parts = StringList.fromSplit(data, "#");
boolean isMyTurn = Boolean.parseBoolean(parts.get(0));
boolean isOver = Boolean.parseBoolean(parts.get(1));
String winner = parts.get(2);
String log = parts.get(3);
String eventType = parts.get(4);
if (!isOver) {
gameOverShown = false;
}
if (playFx) {
triggerVisualFX(eventType);
}
StringList myInfo = StringList.fromSplit(parts.get(5), ",");
StringList oppInfo = StringList.fromSplit(parts.get(6), ",");
CardList myHand = decodeList(parts.get(7));
CardList myBoard = decodeList(parts.get(8));
CardList oppBoard = decodeList(parts.get(9));
String historyRaw = parts.size() > 10 ? parts.get(10) : "NONE";
CardList myDiscard = decodeListAt(parts, 11);
CardList oppDiscard = decodeListAt(parts, 12);
if (!isMyTurn || isOver || selectedAttackerIdx < 0 || selectedAttackerIdx >= myBoard.size() || !myBoard.get(selectedAttackerIdx).canAttack) {
selectedAttackerIdx = -1;
}
statusBanner.setText(log + (isMyTurn ? "  (YOUR TURN)" : "  (OPPONENT'S TURN)"));
endTurnBtn.setEnabled(isMyTurn && !isOver);
// Update Battle Log Sidebar
if (!historyRaw.equals("NONE")) {
StringList entries = StringList.fromSplit(historyRaw, "~");
StringBuilder logSb = new StringBuilder();
for (String entry : entries) {
logSb.append("> ").append(entry).append("\n\n");
}
battleLogArea.setText(logSb.toString());
battleLogArea.setCaretPosition(battleLogArea.getDocument().getLength());
}
// Opponent Stats
int oppRegMana = Integer.parseInt(oppInfo.get(2));
int oppTempMana = oppInfo.size() > 6 ? Integer.parseInt(oppInfo.get(6)) : 0;
String oppManaTxt = (oppTempMana > 0)
? ("Mana: " + oppRegMana + "/" + oppInfo.get(3) + " (+" + oppTempMana + " Temp)")
: ("Mana: " + oppRegMana + "/" + oppInfo.get(3));
oppStatsPanel.removeAll();
oppStatsPanel.add(makeStatBadge("OPPONENT: " + oppInfo.get(0), Color.WHITE));
oppStatsPanel.add(makeStatBadge("HP: " + oppInfo.get(1) + "/" + MAX_HP, new Color(231, 76, 60)));
oppStatsPanel.add(makeStatBadge(oppManaTxt, new Color(52, 152, 219)));
oppStatsPanel.add(makeStatBadge("Hand: " + oppInfo.get(5) + " | Deck: " + oppInfo.get(4), Color.LIGHT_GRAY));
oppStatsPanel.add(makeDiscardPileButton("OPPONENT", oppDiscard));
// My Stats
int myRegMana = Integer.parseInt(myInfo.get(2));
int myTempMana = myInfo.size() > 5 ? Integer.parseInt(myInfo.get(5)) : 0;
int myTotalMana = myRegMana + myTempMana;
String myManaTxt = (myTempMana > 0)
? ("Mana: " + myRegMana + "/" + myInfo.get(3) + " (+" + myTempMana + " Temp = " + myTotalMana + ")")
: ("Mana: " + myRegMana + "/" + myInfo.get(3));
myStatsPanel.removeAll();
myStatsPanel.add(makeStatBadge("YOU: " + myInfo.get(0), GOLD));
myStatsPanel.add(makeStatBadge("HP: " + myInfo.get(1) + "/" + MAX_HP, new Color(46, 204, 113)));
myStatsPanel.add(makeStatBadge(myManaTxt, myTempMana > 0 ? new Color(130, 224, 170) : new Color(52, 152, 219)));
myStatsPanel.add(makeStatBadge("Deck: " + myInfo.get(4), Color.LIGHT_GRAY));
myStatsPanel.add(makeDiscardPileButton("YOUR", myDiscard));
// Check if opponent has Taunt
boolean oppHasTaunt = false;
for (Card c : oppBoard) {
if (c.ability == Ability.TAUNT) {
oppHasTaunt = true;
break;
}
}
// Opponent Board
oppBoardPanel.removeAll();
for (int i = 0; i < oppBoard.size(); i++) {
final int idx = i;
Card c = oppBoard.get(i);
boolean validTarget = isMyTurn && !isOver && selectedAttackerIdx != -1 && (!oppHasTaunt || c.ability == Ability.TAUNT);
String note = "";
if (selectedAttackerIdx != -1 && oppHasTaunt && c.ability != Ability.TAUNT) {
note = "Blocked by an enemy TAUNT creature!";
}
JPanel cardUI = createCardComponent(c, true, false, validTarget, false, note, () -> {
if (selectedAttackerIdx != -1) {
int attacker = selectedAttackerIdx;
selectedAttackerIdx = -1;
sendAction("attack " + attacker + " " + idx);
}
}, null);
oppBoardPanel.add(cardUI);
}
// My Board
myBoardPanel.removeAll();
for (int i = 0; i < myBoard.size(); i++) {
final int idx = i;
Card c = myBoard.get(i);
boolean isSelected = (selectedAttackerIdx == idx);
boolean canAct = isMyTurn && !isOver && c.canAttack;
String note = canAct ? (isSelected ? "SELECTED: Click an enemy target or Attack Hero." : "Left-click to select this attacker.") : "Cannot attack until your next turn.";
JPanel cardUI = createCardComponent(c, true, canAct, false, isSelected, note, () -> {
if (!isProcessingInput) {
selectedAttackerIdx = (selectedAttackerIdx == idx) ? -1 : idx;
renderSerializedState(data, false);
}
}, null);
myBoardPanel.add(cardUI);
}
// My Hand (Left-Click = Play, Right-Click = Discard for +1 Temp Mana)
myHandPanel.removeAll();
boolean boardFull = myBoard.size() >= MAX_BOARD;
for (int i = 0; i < myHand.size(); i++) {
final int idx = i;
Card c = myHand.get(i);
boolean hasMana = c.cost <= myTotalMana;
boolean hasSpace = (c.type == CardType.SPELL) || !boardFull;
boolean playable = isMyTurn && !isOver && hasMana && hasSpace;
boolean canDiscard = isMyTurn && !isOver;
String note;
if (!isMyTurn) note = "Wait for your turn.";
else if (!hasMana) note = "Not enough Mana (Needs " + c.cost + "). Right-click to discard for +1 Temp Mana.";
else if (!hasSpace) note = "Battlefield full (Max 6). Right-click to discard for +1 Temp Mana.";
else note = "Left-click to play! Right-click to discard for +1 Temp Mana.";
JPanel cardUI = createCardComponent(c, false, playable, false, false, note,
playable ? () -> {
selectedAttackerIdx = -1;
sendAction("play " + idx);
} : null,
canDiscard ? () -> {
selectedAttackerIdx = -1;
sendAction("discard " + idx);
} : null
);
myHandPanel.add(cardUI);
}
boolean canHitFace = false;
if (isMyTurn && !isOver && selectedAttackerIdx != -1 && selectedAttackerIdx < myBoard.size() && !oppHasTaunt) {
Card sel = myBoard.get(selectedAttackerIdx);
if (!(sel.summonedThisTurn && sel.ability == Ability.RUSH)) {
canHitFace = true;
}
}
attackHeroBtn.setEnabled(canHitFace);
oppStatsPanel.revalidate(); oppStatsPanel.repaint();
oppBoardPanel.revalidate(); oppBoardPanel.repaint();
myBoardPanel.revalidate();  myBoardPanel.repaint();
myHandPanel.revalidate();   myHandPanel.repaint();
myStatsPanel.revalidate();  myStatsPanel.repaint();
revalidate();
repaint();
if (isOver && !gameOverShown) {
gameOverShown = true;
SoundFX.playWin();
SwingUtilities.invokeLater(() -> handleGameOver(winner));
}
}
private JButton makeDiscardPileButton(String owner, CardList discard) {
JButton button = new JButton(owner + " DISCARD (" + discard.size() + ")");
styleActionButton(button, new Color(52, 73, 94), 11);
button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
button.addActionListener(e -> showDiscardPile(owner, discard));
return button;
}
private void showDiscardPile(String owner, CardList discard) {
JDialog dialog = new JDialog(this, owner + " DISCARD PILE (" + discard.size() + ")", true);
JPanel cards = new JPanel();
cards.setLayout(new BoxLayout(cards, BoxLayout.Y_AXIS));
cards.setBackground(BOARD_BG);
cards.setBorder(new EmptyBorder(10, 10, 10, 10));
if (discard.isEmpty()) {
JLabel emptyMessage = new JLabel("No cards in the discard pile.", SwingConstants.CENTER);
emptyMessage.setForeground(Color.WHITE);
emptyMessage.setAlignmentX(Component.CENTER_ALIGNMENT);
cards.add(emptyMessage);
} else {
for (int start = 0; start < discard.size(); start += 3) {
JPanel row = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 8));
row.setBackground(BOARD_BG);
for (int i = start; i < Math.min(start + 3, discard.size()); i++) {
row.add(createCardComponent(discard.get(i), false, false, false, false, "In the discard pile.", null, null));
}
row.setMaximumSize(new Dimension(Integer.MAX_VALUE, row.getPreferredSize().height));
row.setAlignmentX(Component.CENTER_ALIGNMENT);
cards.add(row);
}
}
JScrollPane scroll = new JScrollPane(cards);
scroll.getVerticalScrollBar().setUnitIncrement(16);
dialog.add(scroll, BorderLayout.CENTER);
JButton closeButton = new JButton("CLOSE");
closeButton.addActionListener(e -> dialog.dispose());
JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT));
footer.add(closeButton);
dialog.add(footer, BorderLayout.SOUTH);
dialog.setSize(500, 500);
dialog.setLocationRelativeTo(this);
dialog.setVisible(true);
}
private void handleGameOver(String winner) {
if (!winner.equals("Draw!")) {
String accountPlayerName = currentMode == Mode.ONLINE_CLIENT ? savedP2Name : savedP1Name;
boolean resultRecorded = true;
try {
accountClient.recordResult(winner.equals(accountPlayerName));
} catch (Exception e) {
resultRecorded = false;
JOptionPane.showMessageDialog(this, "Could not save match result: " + e.getMessage(),
"Progress Save Failed", JOptionPane.ERROR_MESSAGE);
}
if (resultRecorded) {
try {
accountProfile = accountClient.loadProfile();
updateAccountDisplay();
} catch (Exception e) {
JOptionPane.showMessageDialog(this, "Match result was recorded, but account progress could not be refreshed: " + e.getMessage(),
"Account Refresh Failed", JOptionPane.ERROR_MESSAGE);
}
}
}
if (currentMode == Mode.STORY) {
boolean won = winner.equals(savedP1Name);
if (won && storyChapter < 5 && storyUnlockedChapter <= storyChapter) {
storyUnlockedChapter = storyChapter + 1;
}
if (won && storyChapter == 5) {
StringList finalOpts = new StringList();
Collections.addAll(finalOpts, "Replay Final Chapter", "Return to Home Page", "Exit");
int choice = JOptionPane.showOptionDialog(this,
    "TIMELINE RESTORED!\n\nYou defeated the Omega Chronarch and completed the story.",
    "Story Complete", JOptionPane.DEFAULT_OPTION, JOptionPane.INFORMATION_MESSAGE,
    null, finalOpts.toObjArray(), finalOpts.get(0));
if (choice == 0) startStoryChapter();
else if (choice == 1) goToHomePage();
else System.exit(0);
return;
}
if (won) {
StringList nextOpts = new StringList();
Collections.addAll(nextOpts, "Next Chapter", "Replay This Chapter", "Return to Home Page", "Exit");
int choice = JOptionPane.showOptionDialog(this,
    "CHAPTER " + storyChapter + " COMPLETE!\n\nWinner: " + winner,
    "Victory", JOptionPane.DEFAULT_OPTION, JOptionPane.INFORMATION_MESSAGE,
    null, nextOpts.toObjArray(), nextOpts.get(0));
if (choice == 0) {
    storyChapter++;
    startStoryChapter();
} else if (choice == 1) startStoryChapter();
else if (choice == 2) goToHomePage();
else System.exit(0);
return;
}
StringList retryOpts = new StringList();
Collections.addAll(retryOpts, "Retry Chapter", "Choose Another Unlocked Chapter", "Return to Home Page", "Exit");
int choice = JOptionPane.showOptionDialog(this,
"CHAPTER " + storyChapter + " FAILED!\n\nWinner: " + winner,
"Defeat", JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE,
null, retryOpts.toObjArray(), retryOpts.get(0));
if (choice == 0) startStoryChapter();
else if (choice == 1) launchStory();
else if (choice == 2) goToHomePage();
else System.exit(0);
return;
}
StringList endOpts = new StringList();
Collections.addAll(endOpts, "Rematch", "Return to Home Page", "Exit");
int choice = JOptionPane.showOptionDialog(this,
"GAME OVER!\nWinner: " + winner + "\n\nWhat would you like to do next?",
"Match Finished",
JOptionPane.DEFAULT_OPTION, JOptionPane.INFORMATION_MESSAGE, null, endOpts.toObjArray(), endOpts.get(0));
if (choice == 0) {
if (currentMode == Mode.ONLINE_CLIENT) {
if (netOut != null) netOut.println("REMATCH");
} else if (currentMode == Mode.ONLINE_HOST) {
gameOverShown = false;
selectedAttackerIdx = -1;
engine = new GameEngine(savedP1Name, savedP1Deck, savedP2Name, savedP2Deck);
refreshFromEngine();
if (netOut != null) netOut.println("STATE:" + engine.serializeState(1));
} else {
startOfflineMatch();
}
} else if (choice == 1) {
goToHomePage();
} else {
System.exit(0);
}
}
private static CardList decodeList(String raw) {
CardList list = new CardList();
if (raw == null || raw.equals("NONE") || raw.isEmpty()) return list;
StringList items = StringList.fromSplit(raw, "~");
for (String item : items) {
list.add(Card.deserialize(item));
}
return list;
}
private static CardList decodeListAt(StringList parts, int index) {
if (index >= parts.size()) return new CardList();
return decodeList(parts.get(index));
}
private JLabel makeStatBadge(String text, Color color) {
JLabel lbl = new JLabel(text);
lbl.setFont(new Font("SansSerif", Font.BOLD, 13));
lbl.setForeground(color);
return lbl;
}
private void attachCardInteraction(Component comp, String tooltipHtml, Runnable onLeftClick, Runnable onRightClick) {
if (comp instanceof JComponent) {
((JComponent) comp).setToolTipText(tooltipHtml);
}
if (onLeftClick != null || onRightClick != null) {
comp.addMouseListener(new MouseAdapter() {
@Override
public void mouseReleased(MouseEvent e) {
if (SwingUtilities.isLeftMouseButton(e) && onLeftClick != null) {
onLeftClick.run();
} else if (SwingUtilities.isRightMouseButton(e) && onRightClick != null) {
onRightClick.run();
}
}
});
}
if (comp instanceof Container) {
for (Component child : ((Container) comp).getComponents()) {
attachCardInteraction(child, tooltipHtml, onLeftClick, onRightClick);
}
}
}
private JPanel createCardComponent(Card c, boolean rotateWhenUnready, boolean highlightGreen, boolean highlightRed, boolean selected, String extraNote, Runnable onLeftClick, Runnable onRightClick) {
JPanel p = new JPanel(new BorderLayout());
// Slightly more compact width so 6 creatures + 8 hand cards fit cleanly on screen
p.setPreferredSize(new Dimension(128, 152));
p.setBackground(c.type == CardType.CREATURE ? CARD_CREATURE : CARD_SPELL);
boolean isClickable = (onLeftClick != null || onRightClick != null);
Color borderCol = (c.cost >= 7) ? new Color(212, 172, 13) : Color.DARK_GRAY;
int thickness = 2;
if (selected) {
borderCol = GOLD;
thickness = 4;
} else if (highlightRed) {
borderCol = Color.RED;
thickness = 3;
} else if (highlightGreen) {
borderCol = new Color(46, 204, 113);
thickness = 3;
} else if (c.ability == Ability.TAUNT) {
borderCol = new Color(190, 195, 210);
thickness = 3;
}
p.setBorder(BorderFactory.createLineBorder(borderCol, thickness));
if (isClickable) {
p.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
}
// Top: Mana & Name
JPanel top = new JPanel(new BorderLayout());
top.setOpaque(false);
top.setBorder(new EmptyBorder(3, 5, 2, 5));
JLabel costLbl = new JLabel("(" + c.cost + ")");
costLbl.setForeground(new Color(100, 200, 255));
costLbl.setFont(new Font("SansSerif", Font.BOLD, 12));
JLabel nameLbl = new JLabel(c.name, SwingConstants.RIGHT);
nameLbl.setForeground(c.cost >= 7 ? GOLD : Color.WHITE);
nameLbl.setFont(new Font("SansSerif", Font.BOLD, 10));
top.add(costLbl, BorderLayout.WEST);
top.add(nameLbl, BorderLayout.CENTER);
p.add(top, BorderLayout.NORTH);
// Center: Java2D Art Canvas + Keyword/Effect Labels
JPanel midWrapper = new JPanel(new BorderLayout());
midWrapper.setOpaque(false);
CardArtCanvas artCanvas = new CardArtCanvas(c);
midWrapper.add(artCanvas, BorderLayout.NORTH);
JPanel textBox = new JPanel(new GridLayout(c.type == CardType.CREATURE ? 1 : 2, 1));
textBox.setOpaque(false);
String abilityText = (c.ability != Ability.NONE) ? "(" + c.ability + ")" : (c.type == CardType.CREATURE ? "CREATURE" : "SPELL");
JLabel abilityLbl = new JLabel(abilityText, SwingConstants.CENTER);
abilityLbl.setFont(new Font("SansSerif", Font.BOLD, 10));
if (c.ability == Ability.TAUNT) abilityLbl.setForeground(new Color(215, 220, 230));
else if (c.ability == Ability.RUSH) abilityLbl.setForeground(new Color(241, 196, 15));
else if (c.ability == Ability.LIFESTEAL) abilityLbl.setForeground(new Color(255, 105, 180));
else if (c.ability == Ability.POISON) abilityLbl.setForeground(new Color(46, 204, 113));
else abilityLbl.setForeground(Color.LIGHT_GRAY);
textBox.add(abilityLbl);
if (c.type == CardType.SPELL) {
String effectText = c.attack > 0 ? "Deal " + c.attack + " Dmg" : "Heal " + c.health + " HP";
JLabel effectLbl = new JLabel(effectText, SwingConstants.CENTER);
effectLbl.setForeground(Color.WHITE);
effectLbl.setFont(new Font("SansSerif", Font.PLAIN, 10));
textBox.add(effectLbl);
}
midWrapper.add(textBox, BorderLayout.CENTER);
p.add(midWrapper, BorderLayout.CENTER);
// Bottom: Attack & Health
if (c.type == CardType.CREATURE) {
JPanel bot = new JPanel(new BorderLayout());
bot.setOpaque(false);
bot.setBorder(new EmptyBorder(2, 6, 4, 6));
JLabel atk = new JLabel("ATK:" + c.attack);
atk.setForeground(new Color(243, 156, 18));
atk.setFont(new Font("SansSerif", Font.BOLD, 11));
JLabel hp = new JLabel("HP:" + c.health);
hp.setForeground(new Color(231, 76, 60));
hp.setFont(new Font("SansSerif", Font.BOLD, 11));
bot.add(atk, BorderLayout.WEST);
bot.add(hp, BorderLayout.EAST);
p.add(bot, BorderLayout.SOUTH);
}
String tooltipHtml = c.buildHoverHtml(extraNote);
if (rotateWhenUnready && c.type == CardType.CREATURE && !c.canAttack) {
JPanel rotated = new RotatedCardPanel(p);
rotated.setCursor(p.getCursor());
attachCardInteraction(rotated, tooltipHtml, onLeftClick, onRightClick);
return rotated;
}
attachCardInteraction(p, tooltipHtml, onLeftClick, onRightClick);
return p;
}
private static class RotatedCardPanel extends JPanel {
private final JPanel card;

RotatedCardPanel(JPanel card) {
super(null);
this.card = card;
setOpaque(false);
setPreferredSize(new Dimension(128, 152));
add(card);
}

@Override
public void doLayout() {
card.setBounds(0, 0, 128, 152);
}

@Override
protected void paintChildren(Graphics g) {
Graphics2D g2 = (Graphics2D) g.create();
double scale = Math.min(getWidth() / 152.0, getHeight() / 128.0);
g2.translate((getWidth() - 152 * scale) / 2, (getHeight() - 128 * scale) / 2);
g2.scale(scale, scale);
g2.translate(152, 0);
g2.rotate(Math.PI / 2);
super.paintChildren(g2);
g2.dispose();
}
}
public static void main(String... args) {
SwingUtilities.invokeLater(ChronoClash::new);
}
}