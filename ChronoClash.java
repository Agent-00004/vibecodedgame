import javax.sound.sampled.*;
import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.util.*;

public class ChronoClash extends JFrame {

    // ==================== GAME CONSTANTS ====================
    static final int MAX_HP = 20;
    static final int MAX_MANA = 10;
    static final int MAX_BOARD = 4;
    static final int START_HAND = 3;
    static final int DECK_SIZE = 20;
    static final String DECK_FILE = "chronoclash_deck.txt";

    // ==================== STRONGLY-TYPED COLLECTIONS (NO BRACKETS NEEDED) ====================
    static class CardList extends ArrayList<Card> {
        CardList() { super(); }
    }

    static class StringList extends ArrayList<String> {
        StringList() { super(); }
        static StringList fromSplit(String str, String regex) {
            StringList list = new StringList();
            if (str != null) {
                Collections.addAll(list, str.split(regex));
            }
            return list;
        }
        static StringList fromSplitLimit(String str, String regex, int limit) {
            StringList list = new StringList();
            if (str != null) {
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
    }

    static CardList getCardCatalog() {
        CardList list = new CardList();
        list.add(new Card("Chrono Imp", CardType.CREATURE, Ability.NONE, 1, 2, 1));
        list.add(new Card("Venom Fang", CardType.CREATURE, Ability.POISON, 1, 1, 1));
        list.add(new Card("Brass Golem", CardType.CREATURE, Ability.TAUNT, 2, 1, 4));
        list.add(new Card("Rift Hound", CardType.CREATURE, Ability.RUSH, 2, 3, 2));
        list.add(new Card("Shadow Viper", CardType.CREATURE, Ability.POISON, 2, 1, 3));
        list.add(new Card("Solar Knight", CardType.CREATURE, Ability.RUSH, 3, 4, 3));
        list.add(new Card("Aegis Guard", CardType.CREATURE, Ability.TAUNT, 3, 2, 5));
        list.add(new Card("Vampire Bat", CardType.CREATURE, Ability.LIFESTEAL, 3, 3, 2));
        list.add(new Card("Storm Wyvern", CardType.CREATURE, Ability.RUSH, 4, 5, 4));
        list.add(new Card("Crystal Warden", CardType.CREATURE, Ability.TAUNT, 4, 3, 6));
        list.add(new Card("Blood Wyvern", CardType.CREATURE, Ability.LIFESTEAL, 5, 4, 5));
        list.add(new Card("Time Titan", CardType.CREATURE, Ability.TAUNT, 6, 6, 7));
        list.add(new Card("Arcane Bolt", CardType.SPELL, Ability.NONE, 2, 3, 0));
        list.add(new Card("Time Mend", CardType.SPELL, Ability.NONE, 2, 0, 4));
        list.add(new Card("Chrono Blast", CardType.SPELL, Ability.NONE, 4, 5, 0));
        list.add(new Card("Starfall", CardType.SPELL, Ability.NONE, 5, 6, 0));
        return list;
    }

    static CardList buildDefaultDeck() {
        CardList catalog = getCardCatalog();
        CardList deck = new CardList();
        IntList starterIndices = new IntList();
        Collections.addAll(starterIndices, 0, 1, 2, 3, 5, 6, 7, 11, 12, 13);
        for (int i = 0; i < starterIndices.size(); i++) {
            int idx = starterIndices.getInt(i);
            deck.add(catalog.get(idx).copy());
            deck.add(catalog.get(idx).copy());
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

        static void playSummon() { playTone(440, 90, 0.35); playTone(554, 130, 0.35); }
        static void playSpell()  { playTone(660, 80, 0.35); playTone(880, 140, 0.35); }
        static void playAttack() { playTone(160, 120, 0.45); playTone(110, 150, 0.45); }
        static void playTurn()   { playTone(523, 100, 0.25); }
        static void playError()  { playTone(140, 160, 0.35); }
        static void playWin()    { playTone(523, 120, 0.4); playTone(659, 120, 0.4); playTone(784, 240, 0.4); }
    }

    // ==================== PLAYER & ENGINE ====================
    static class Player {
        String name;
        int hp = MAX_HP;
        int maxMana = 0;
        int mana = 0;
        CardList deck = new CardList();
        CardList hand = new CardList();
        CardList board = new CardList();

        Player(String name, CardList customDeck) {
            this.name = name;
            CardList source = (customDeck != null && customDeck.size() == DECK_SIZE) ? customDeck : buildDefaultDeck();
            for (Card c : source) {
                this.deck.add(c.copy());
            }
            Collections.shuffle(deck);
            for (int i = 0; i < START_HAND; i++) drawCard();
        }

        String drawCard() {
            if (deck.isEmpty()) {
                hp -= 2;
                return name + " is out of cards! Took 2 fatigue dmg.";
            }
            Card c = deck.remove(0);
            if (hand.size() < 7) {
                hand.add(c);
                return name + " drew a card.";
            }
            return name + "'s hand is full! Burned " + c.name + ".";
        }

        void startTurn() {
            if (maxMana < MAX_MANA) maxMana++;
            mana = maxMana;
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
String lastLog = "Match started! Click a card to play or attack.";
String lastEvent = "START";
GameEngine(String name1, CardList deck1, String name2, CardList deck2) {
p1 = new Player(name1, deck1);
p2 = new Player(name2, deck2);
p1.startTurn();
p1.drawCard();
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
StringList parts = StringList.fromSplit(cmd.trim(), "\s+");
try {
switch (parts.get(0)) {
case "play": {
int idx = Integer.parseInt(parts.get(1));
if (idx < 0 || idx >= me.hand.size()) return false;
Card c = me.hand.get(idx);
if (c.cost > me.mana) {
lastLog = "Not enough Mana for " + c.name + "!";
lastEvent = "ERROR";
return false;
}
if (c.type == CardType.CREATURE) {
if (me.board.size() >= MAX_BOARD) {
lastLog = "Your board is full (Max 4)!";
lastEvent = "ERROR";
return false;
}
me.mana -= c.cost;
me.hand.remove(idx);
c.summonedThisTurn = true;
c.canAttack = (c.ability == Ability.RUSH);
me.board.add(c);
lastLog = me.name + " summoned " + c.name + (c.ability != Ability.NONE ? " (" + c.ability + ")!" : "!");
lastEvent = "SUMMON";
} else {
me.mana -= c.cost;
me.hand.remove(idx);
if (c.attack > 0) {
opp.hp -= c.attack;
lastLog = me.name + " cast " + c.name + " for " + c.attack + " damage!";
} else {
me.hp = Math.min(MAX_HP, me.hp + c.health);
lastLog = me.name + " cast " + c.name + " and healed " + c.health + " HP!";
}
lastEvent = "SPELL";
}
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
lastLog = attacker.name + " hit " + opp.name + " for " + attacker.attack + " damage!";
if (attacker.ability == Ability.LIFESTEAL) {
me.hp = Math.min(MAX_HP, me.hp + attacker.attack);
lastLog += " Lifesteal healed " + attacker.attack + " HP!";
}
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
lastLog = attacker.name + " clashed with " + defender.name + "!";
if (attacker.ability == Ability.LIFESTEAL && attacker.attack > 0) {
me.hp = Math.min(MAX_HP, me.hp + attacker.attack);
lastLog += " Lifesteal +" + attacker.attack + " HP!";
}
if (attacker.ability == Ability.POISON && attacker.attack > 0) {
defender.health = 0;
lastLog += " Poisoned " + defender.name + "!";
}
if (defender.ability == Ability.POISON && defender.attack > 0) {
attacker.health = 0;
lastLog += " Poisoned " + attacker.name + "!";
}
if (defender.health <= 0) {
opp.board.remove(targetIdx);
lastLog += " " + defender.name + " died!";
}
if (attacker.health <= 0) {
me.board.remove(myIdx);
lastLog += " " + attacker.name + " died!";
}
lastEvent = "ATTACK";
return true;
}
return false;
}
case "end": {
activeIdx = 1 - activeIdx;
Player next = active();
next.startTurn();
String drawMsg = next.drawCard();
lastLog = me.name + " ended turn. " + drawMsg;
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
sb.append(me.name).append(",").append(me.hp).append(",").append(me.mana).append(",").append(me.maxMana).append(",").append(me.deck.size()).append("#");
sb.append(opp.name).append(",").append(opp.hp).append(",").append(opp.mana).append(",").append(opp.maxMana).append(",").append(opp.deck.size()).append(",").append(opp.hand.size()).append("#");
sb.append(encodeList(me.hand)).append("#");
sb.append(encodeList(me.board)).append("#");
sb.append(encodeList(opp.board));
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
// ==================== GUI STATE & COMPONENTS ====================
enum Mode { VS_COM, LOCAL_2P, ONLINE_HOST, ONLINE_CLIENT }
private Mode currentMode;
private GameEngine engine;
private int selectedAttackerIdx = -1;
private boolean gameOverShown = false;
// Saved Match Setup for Rematches & Persistence
private String savedP1Name = "Player 1";
private String savedP2Name = "Player 2";
private CardList savedP1Deck;
private CardList savedP2Deck;
// Network I/O
private ServerSocket serverSocket;
private Socket clientSocket;
private PrintWriter netOut;
private BufferedReader netIn;
// UI Panels
private JLabel statusBanner = new JLabel("Welcome to ChronoClash!", SwingConstants.CENTER);
private JPanel oppStatsPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 20, 5));
private JPanel oppBoardPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 15, 10));
private JPanel myBoardPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 15, 10));
private JPanel myHandPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 10));
private JPanel myStatsPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 20, 5));
private JButton endTurnBtn = new JButton("END TURN");
private JButton attackHeroBtn = new JButton("ATTACK ENEMY HERO");
private JButton quitMatchBtn = new JButton("QUIT MATCH");
// Theme Colors
private final Color BG_DARK = new Color(24, 28, 38);
private final Color BOARD_BG = new Color(34, 40, 54);
private final Color CARD_CREATURE = new Color(52, 73, 94);
private final Color CARD_SPELL = new Color(108, 52, 131);
private final Color GOLD = new Color(241, 196, 15);
public ChronoClash() {
CardList loaded = loadDeckFromFile();
savedP1Deck = (loaded != null) ? loaded : buildDefaultDeck();
savedP2Deck = buildDefaultDeck();
setTitle("ChronoClash TCG");
setSize(1060, 780);
setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
setLocationRelativeTo(null);
setupUI();
setVisible(true);
SwingUtilities.invokeLater(this::showMainMenu);
}
private void setupUI() {
setLayout(new BorderLayout());
getContentPane().setBackground(BG_DARK);
statusBanner.setFont(new Font("SansSerif", Font.BOLD, 15));
statusBanner.setForeground(GOLD);
statusBanner.setOpaque(true);
statusBanner.setBackground(new Color(15, 18, 25));
statusBanner.setBorder(new EmptyBorder(10, 10, 10, 10));
add(statusBanner, BorderLayout.NORTH);
JPanel centerArena = new JPanel(new GridLayout(4, 1, 0, 6));
centerArena.setBackground(BG_DARK);
centerArena.setBorder(new EmptyBorder(8, 15, 8, 15));
oppStatsPanel.setBackground(new Color(45, 25, 30));
oppStatsPanel.setBorder(BorderFactory.createLineBorder(new Color(150, 50, 50), 1));
oppBoardPanel.setBackground(BOARD_BG);
oppBoardPanel.setBorder(BorderFactory.createTitledBorder(
BorderFactory.createLineBorder(Color.GRAY), "OPPONENT'S BATTLEFIELD",
TitledBorder.LEFT, TitledBorder.TOP, new Font("SansSerif", Font.BOLD, 11), Color.LIGHT_GRAY));
myBoardPanel.setBackground(BOARD_BG);
myBoardPanel.setBorder(BorderFactory.createTitledBorder(
BorderFactory.createLineBorder(Color.GRAY), "YOUR BATTLEFIELD",
TitledBorder.LEFT, TitledBorder.TOP, new Font("SansSerif", Font.BOLD, 11), Color.LIGHT_GRAY));
myHandPanel.setBackground(new Color(28, 34, 46));
myHandPanel.setBorder(BorderFactory.createTitledBorder(
BorderFactory.createLineBorder(GOLD), "YOUR HAND (Click to Play)",
TitledBorder.LEFT, TitledBorder.TOP, new Font("SansSerif", Font.BOLD, 11), GOLD));
centerArena.add(oppStatsPanel);
centerArena.add(oppBoardPanel);
centerArena.add(myBoardPanel);
centerArena.add(myHandPanel);
add(centerArena, BorderLayout.CENTER);
JPanel bottomBar = new JPanel(new BorderLayout());
bottomBar.setBackground(new Color(18, 22, 30));
bottomBar.setBorder(new EmptyBorder(8, 15, 8, 15));
myStatsPanel.setOpaque(false);
bottomBar.add(myStatsPanel, BorderLayout.WEST);
JPanel actionBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
actionBtns.setOpaque(false);
attackHeroBtn.setBackground(new Color(192, 57, 43));
attackHeroBtn.setForeground(Color.WHITE);
attackHeroBtn.setFont(new Font("SansSerif", Font.BOLD, 13));
attackHeroBtn.setFocusPainted(false);
attackHeroBtn.setVisible(false);
attackHeroBtn.addActionListener(e -> {
if (selectedAttackerIdx != -1) {
sendAction("attack " + selectedAttackerIdx + " -1");
selectedAttackerIdx = -1;
}
});
endTurnBtn.setBackground(new Color(39, 174, 96));
endTurnBtn.setForeground(Color.WHITE);
endTurnBtn.setFont(new Font("SansSerif", Font.BOLD, 14));
endTurnBtn.setFocusPainted(false);
endTurnBtn.addActionListener(e -> {
selectedAttackerIdx = -1;
sendAction("end");
});
quitMatchBtn.setBackground(new Color(100, 105, 115));
quitMatchBtn.setForeground(Color.WHITE);
quitMatchBtn.setFont(new Font("SansSerif", Font.BOLD, 13));
quitMatchBtn.setFocusPainted(false);
quitMatchBtn.addActionListener(e -> {
int confirm = JOptionPane.showConfirmDialog(this,
"Quit this match and return to the Main Menu?",
"Quit Match", JOptionPane.YES_NO_OPTION);
if (confirm == JOptionPane.YES_OPTION) {
closeNetwork();
showMainMenu();
}
});
actionBtns.add(attackHeroBtn);
actionBtns.add(endTurnBtn);
actionBtns.add(quitMatchBtn);
bottomBar.add(actionBtns, BorderLayout.EAST);
add(bottomBar, BorderLayout.SOUTH);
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
// ==================== MAIN MENU & DECK BUILDER ====================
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
private void showMainMenu() {
closeNetwork();
gameOverShown = false;
selectedAttackerIdx = -1;
StringList menuOpts = new StringList();
Collections.addAll(menuOpts, "1. Play vs COM (AI)", "2. Local 2-Player", "3. Online - Host Game", "4. Online - Join Game");
int choice = JOptionPane.showOptionDialog(this,
"Choose a game mode to start ChronoClash:",
"ChronoClash TCG - Main Menu",
JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, menuOpts.toObjArray(), menuOpts.get(0));
if (choice == -1) System.exit(0);
if (choice == 0) {
currentMode = Mode.VS_COM;
String name = JOptionPane.showInputDialog(this, "Enter your name:", savedP1Name);
savedP1Name = (name == null || name.trim().isEmpty()) ? "Player 1" : name.trim();
savedP2Name = "ChronoBot (COM)";
savedP1Deck = promptDeckSelection(savedP1Name, savedP1Deck);
savedP2Deck = buildDefaultDeck();
startOfflineMatch();
} else if (choice == 1) {
currentMode = Mode.LOCAL_2P;
String n1 = JOptionPane.showInputDialog(this, "Enter Player 1 name:", "Player 1");
savedP1Name = (n1 == null || n1.trim().isEmpty()) ? "Player 1" : n1.trim();
savedP1Deck = promptDeckSelection(savedP1Name, savedP1Deck);
String n2 = JOptionPane.showInputDialog(this, "Enter Player 2 name:", "Player 2");
savedP2Name = (n2 == null || n2.trim().isEmpty()) ? "Player 2" : n2.trim();
savedP2Deck = promptDeckSelection(savedP2Name, savedP2Deck);
startOfflineMatch();
} else if (choice == 2) {
currentMode = Mode.ONLINE_HOST;
String hostName = JOptionPane.showInputDialog(this, "Enter Host Name:", "Host");
savedP1Name = (hostName == null || hostName.trim().isEmpty()) ? "Host" : hostName.trim();
savedP1Deck = promptDeckSelection(savedP1Name, savedP1Deck);
startHost();
} else if (choice == 3) {
currentMode = Mode.ONLINE_CLIENT;
String guestName = JOptionPane.showInputDialog(this, "Enter Your Name:", "Guest");
savedP2Name = (guestName == null || guestName.trim().isEmpty()) ? "Guest" : guestName.trim();
savedP2Deck = promptDeckSelection(savedP2Name, savedP2Deck);
startClient();
}
}
private void startOfflineMatch() {
gameOverShown = false;
selectedAttackerIdx = -1;
engine = new GameEngine(savedP1Name, savedP1Deck, savedP2Name, savedP2Deck);
refreshFromEngine();
}
private CardList promptDeckSelection(String playerName, CardList currentDeck) {
CardList fileDeck = loadDeckFromFile();
StringList choiceList = new StringList();
choiceList.add("Use Starter Deck (20 Cards)");
choiceList.add("Open Deck Builder");
if (fileDeck != null) {
choiceList.add("Load Saved Deck (" + DECK_FILE + ")");
}
int pick = JOptionPane.showOptionDialog(this,
playerName + ": Choose your deck setup:",
"Deck Selection - " + playerName,
JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null, choiceList.toObjArray(), choiceList.get(0));
if (pick == 1) {
return openDeckBuilderDialog(playerName, currentDeck);
} else if (pick == 2 && fileDeck != null) {
return fileDeck;
}
return buildDefaultDeck();
}
private CardList openDeckBuilderDialog(String playerName, CardList initialDeck) {
JDialog dialog = new JDialog(this, "Deck Builder - " + playerName + " (Select 20 Cards)", true);
dialog.setSize(820, 580);
dialog.setLocationRelativeTo(this);
dialog.setLayout(new BorderLayout(10, 10));
dialog.getContentPane().setBackground(BG_DARK);
CardList catalog = getCardCatalog();
IntList counts = new IntList();
counts.fillZeros(catalog.size());
if (initialDeck != null && initialDeck.size() == DECK_SIZE) {
for (Card c : initialDeck) {
for (int i = 0; i < catalog.size(); i++) {
if (catalog.get(i).name.equals(c.name) && counts.getInt(i) < 2) {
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
JButton confirmBtn = new JButton("Use Deck (20/20)");
confirmBtn.setFont(new Font("SansSerif", Font.BOLD, 13));
confirmBtn.setBackground(new Color(39, 174, 96));
confirmBtn.setForeground(Color.WHITE);
JButton saveFileBtn = new JButton("Save to File (.txt)");
saveFileBtn.setFont(new Font("SansSerif", Font.BOLD, 13));
saveFileBtn.setBackground(new Color(41, 128, 185));
saveFileBtn.setForeground(Color.WHITE);
Runnable updateHeader = () -> {
int total = counts.sum();
headerLbl.setText(playerName + "'s Deck: " + total + " / " + DECK_SIZE + " Cards (Max 2 per card)");
confirmBtn.setEnabled(total == DECK_SIZE);
saveFileBtn.setEnabled(total == DECK_SIZE);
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
BorderFactory.createLineBorder(Color.GRAY, 1),
new EmptyBorder(6, 10, 6, 10)));
String abilTag = (c.ability != Ability.NONE) ? " (" + c.ability + ")" : "";
String stats = (c.type == CardType.CREATURE)
? String.format("(%d) %s (%d/%d)%s", c.cost, c.name, c.attack, c.health, abilTag)
: String.format("(%d) %s (%s)", c.cost, c.name, c.attack > 0 ? "Deal " + c.attack : "Heal " + c.health);
JLabel infoLbl = new JLabel(stats);
infoLbl.setForeground(Color.WHITE);
infoLbl.setFont(new Font("SansSerif", Font.BOLD, 12));
JPanel controls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 5, 0));
controls.setOpaque(false);
JLabel countLbl = new JLabel(counts.getInt(cardIdx) + "/2");
countLbl.setForeground(GOLD);
countLbl.setFont(new Font("SansSerif", Font.BOLD, 13));
countLabels.add(countLbl);
JButton minusBtn = new JButton("-");
JButton plusBtn = new JButton("+");
minusBtn.setMargin(new Insets(2, 8, 2, 8));
plusBtn.setMargin(new Insets(2, 8, 2, 8));
minusBtn.addActionListener(e -> {
int cur = counts.getInt(cardIdx);
if (cur > 0) {
counts.setInt(cardIdx, cur - 1);
countLbl.setText((cur - 1) + "/2");
updateHeader.run();
}
});
plusBtn.addActionListener(e -> {
int total = counts.sum();
int cur = counts.getInt(cardIdx);
if (cur < 2 && total < DECK_SIZE) {
counts.setInt(cardIdx, cur + 1);
countLbl.setText((cur + 1) + "/2");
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
JButton loadBtn = new JButton("Load Saved (.txt)");
loadBtn.addActionListener(e -> {
CardList loaded = loadDeckFromFile();
if (loaded == null) {
JOptionPane.showMessageDialog(dialog, "No saved deck found in " + DECK_FILE);
return;
}
counts.fillZeros(catalog.size());
for (Card c : loaded) {
for (int i = 0; i < catalog.size(); i++) {
if (catalog.get(i).name.equals(c.name) && counts.getInt(i) < 2) {
counts.setInt(i, counts.getInt(i) + 1);
break;
}
}
}
for (int i = 0; i < countLabels.size(); i++) {
countLabels.get(i).setText(counts.getInt(i) + "/2");
}
updateHeader.run();
});
saveFileBtn.addActionListener(e -> {
CardList toSave = new CardList();
for (int i = 0; i < catalog.size(); i++) {
for (int q = 0; q < counts.getInt(i); q++) toSave.add(catalog.get(i).copy());
}
saveDeckToFile(toSave);
JOptionPane.showMessageDialog(dialog, "Deck saved to " + DECK_FILE + "!");
});
final CardList resultDeck = new CardList();
confirmBtn.addActionListener(e -> {
for (int i = 0; i < catalog.size(); i++) {
for (int q = 0; q < counts.getInt(i); q++) resultDeck.add(catalog.get(i).copy());
}
dialog.dispose();
});
bottomBar.add(loadBtn);
bottomBar.add(saveFileBtn);
bottomBar.add(confirmBtn);
dialog.add(headerLbl, BorderLayout.NORTH);
dialog.add(scrollPane, BorderLayout.CENTER);
dialog.add(bottomBar, BorderLayout.SOUTH);
dialog.setVisible(true);
if (resultDeck.size() == DECK_SIZE) return resultDeck;
return buildDefaultDeck();
}
// ==================== ACTION DISPATCHER ====================
private void sendAction(String cmd) {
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
if (currentMode == Mode.VS_COM && engine.activeIdx == 1) {
endTurnBtn.setEnabled(false);
javax.swing.Timer aiTimer = new javax.swing.Timer(650, e -> runComTurn());
aiTimer.setRepeats(false);
aiTimer.start();
} else if (currentMode == Mode.LOCAL_2P && cmd.equals("end")) {
JOptionPane.showMessageDialog(this,
"Pass the screen to " + engine.active().name + "!\nClick OK when ready.",
"Turn Switch", JOptionPane.INFORMATION_MESSAGE);
refreshFromEngine();
}
}
}
// ==================== AI OPPONENT ====================
private void runComTurn() {
Player com = engine.active();
Player human = engine.opponent();
boolean played;
do {
played = false;
int bestIdx = -1, bestCost = -1;
for (int i = 0; i < com.hand.size(); i++) {
Card c = com.hand.get(i);
if (c.cost <= com.mana && c.cost > bestCost) {
if (c.type == CardType.CREATURE && com.board.size() >= MAX_BOARD) continue;
bestCost = c.cost;
bestIdx = i;
}
}
if (bestIdx != -1) {
engine.executeCommand(1, "play " + bestIdx);
played = true;
}
} while (played && !engine.isGameOver());
for (int i = com.board.size() - 1; i >= 0; i--) {
if (engine.isGameOver()) break;
Card attacker = com.board.get(i);
if (!attacker.canAttack) continue;
boolean mustHitTaunt = human.hasTaunt();
boolean rushRestricted = attacker.summonedThisTurn && attacker.ability == Ability.RUSH;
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
}
if (!engine.isGameOver()) {
engine.executeCommand(1, "end");
}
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
if (ip == null || ip.trim().isEmpty()) ip = "localhost";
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
SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this, "Could not connect: " + e.getMessage()));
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
statusBanner.setText(log + (isMyTurn ? "  (YOUR TURN)" : "  (OPPONENT'S TURN)"));
endTurnBtn.setEnabled(isMyTurn && !isOver);
// Opponent Stats
oppStatsPanel.removeAll();
oppStatsPanel.add(makeStatBadge("OPPONENT: " + oppInfo.get(0), Color.WHITE));
oppStatsPanel.add(makeStatBadge("HP: " + oppInfo.get(1) + "/" + MAX_HP, new Color(231, 76, 60)));
oppStatsPanel.add(makeStatBadge("Mana: " + oppInfo.get(2) + "/" + oppInfo.get(3), new Color(52, 152, 219)));
oppStatsPanel.add(makeStatBadge("Hand: " + oppInfo.get(5) + " | Deck: " + oppInfo.get(4), Color.LIGHT_GRAY));
// My Stats
myStatsPanel.removeAll();
myStatsPanel.add(makeStatBadge("YOU: " + myInfo.get(0), GOLD));
myStatsPanel.add(makeStatBadge("HP: " + myInfo.get(1) + "/" + MAX_HP, new Color(46, 204, 113)));
myStatsPanel.add(makeStatBadge("Mana: " + myInfo.get(2) + "/" + myInfo.get(3), new Color(52, 152, 219)));
myStatsPanel.add(makeStatBadge("Deck: " + myInfo.get(4), Color.LIGHT_GRAY));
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
JPanel cardUI = createCardComponent(c, false, validTarget, false);
if (validTarget) {
cardUI.addMouseListener(new MouseAdapter() {
public void mouseClicked(MouseEvent e) {
sendAction("attack " + selectedAttackerIdx + " " + idx);
selectedAttackerIdx = -1;
}
});
}
oppBoardPanel.add(cardUI);
}
// My Board
myBoardPanel.removeAll();
for (int i = 0; i < myBoard.size(); i++) {
final int idx = i;
Card c = myBoard.get(i);
boolean isSelected = (selectedAttackerIdx == idx);
boolean canAct = isMyTurn && !isOver && c.canAttack;
JPanel cardUI = createCardComponent(c, canAct, false, isSelected);
if (canAct) {
cardUI.addMouseListener(new MouseAdapter() {
public void mouseClicked(MouseEvent e) {
selectedAttackerIdx = (selectedAttackerIdx == idx) ? -1 : idx;
renderSerializedState(data, false);
}
});
}
myBoardPanel.add(cardUI);
}
// My Hand
myHandPanel.removeAll();
int currentMana = Integer.parseInt(myInfo.get(2));
for (int i = 0; i < myHand.size(); i++) {
final int idx = i;
Card c = myHand.get(i);
boolean playable = isMyTurn && !isOver && c.cost <= currentMana;
JPanel cardUI = createCardComponent(c, playable, false, false);
if (playable) {
cardUI.addMouseListener(new MouseAdapter() {
public void mouseClicked(MouseEvent e) {
selectedAttackerIdx = -1;
sendAction("play " + idx);
}
});
}
myHandPanel.add(cardUI);
}
boolean canHitFace = false;
if (isMyTurn && !isOver && selectedAttackerIdx != -1 && selectedAttackerIdx < myBoard.size() && !oppHasTaunt) {
Card sel = myBoard.get(selectedAttackerIdx);
if (!(sel.summonedThisTurn && sel.ability == Ability.RUSH)) {
canHitFace = true;
}
}
attackHeroBtn.setVisible(canHitFace);
revalidate();
repaint();
if (isOver && !gameOverShown) {
gameOverShown = true;
SoundFX.playWin();
SwingUtilities.invokeLater(() -> handleGameOver(winner));
}
}
private void handleGameOver(String winner) {
StringList endOpts = new StringList();
Collections.addAll(endOpts, "Rematch", "Return to Main Menu", "Exit");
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
showMainMenu();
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
private JLabel makeStatBadge(String text, Color color) {
JLabel lbl = new JLabel(text);
lbl.setFont(new Font("SansSerif", Font.BOLD, 14));
lbl.setForeground(color);
return lbl;
}
private JPanel createCardComponent(Card c, boolean highlightGreen, boolean highlightRed, boolean selected) {
JPanel p = new JPanel(new BorderLayout());
p.setPreferredSize(new Dimension(142, 146));
p.setBackground(c.type == CardType.CREATURE ? CARD_CREATURE : CARD_SPELL);
Color borderCol = Color.DARK_GRAY;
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
if (highlightGreen || highlightRed || selected) {
p.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
}
// Top: Mana & Name
JPanel top = new JPanel(new BorderLayout());
top.setOpaque(false);
top.setBorder(new EmptyBorder(4, 6, 2, 6));
JLabel costLbl = new JLabel("(" + c.cost + ")");
costLbl.setForeground(new Color(100, 200, 255));
costLbl.setFont(new Font("SansSerif", Font.BOLD, 13));
JLabel nameLbl = new JLabel(c.name, SwingConstants.RIGHT);
nameLbl.setForeground(Color.WHITE);
nameLbl.setFont(new Font("SansSerif", Font.BOLD, 11));
top.add(costLbl, BorderLayout.WEST);
top.add(nameLbl, BorderLayout.CENTER);
p.add(top, BorderLayout.NORTH);
// Center: Type, Ability & Status
JPanel centerBox = new JPanel(new GridLayout(3, 1));
centerBox.setOpaque(false);
JLabel typeLbl = new JLabel(c.type == CardType.CREATURE ? "CREATURE" : "SPELL", SwingConstants.CENTER);
typeLbl.setForeground(Color.LIGHT_GRAY);
typeLbl.setFont(new Font("SansSerif", Font.BOLD, 10));
String abilityText = (c.ability != Ability.NONE) ? "(" + c.ability + ")" : "";
JLabel abilityLbl = new JLabel(abilityText, SwingConstants.CENTER);
abilityLbl.setFont(new Font("SansSerif", Font.BOLD, 11));
if (c.ability == Ability.TAUNT) abilityLbl.setForeground(new Color(215, 220, 230));
else if (c.ability == Ability.RUSH) abilityLbl.setForeground(new Color(241, 196, 15));
else if (c.ability == Ability.LIFESTEAL) abilityLbl.setForeground(new Color(255, 105, 180));
else if (c.ability == Ability.POISON) abilityLbl.setForeground(new Color(46, 204, 113));
String subText;
if (c.type == CardType.CREATURE) {
subText = c.canAttack ? (c.summonedThisTurn ? "RUSH READY" : "READY") : "ZZZ";
} else if (c.attack > 0) {
subText = "Deal " + c.attack + " Dmg";
} else {
subText = "Heal " + c.health + " HP";
}
JLabel effectLbl = new JLabel(subText, SwingConstants.CENTER);
effectLbl.setForeground(c.canAttack && c.type == CardType.CREATURE ? new Color(46, 204, 113) : Color.WHITE);
effectLbl.setFont(new Font("SansSerif", Font.PLAIN, 11));
centerBox.add(typeLbl);
centerBox.add(abilityLbl);
centerBox.add(effectLbl);
p.add(centerBox, BorderLayout.CENTER);
// Bottom: Attack & Health
if (c.type == CardType.CREATURE) {
JPanel bot = new JPanel(new BorderLayout());
bot.setOpaque(false);
bot.setBorder(new EmptyBorder(2, 8, 5, 8));
JLabel atk = new JLabel("ATK: " + c.attack);
atk.setForeground(new Color(243, 156, 18));
atk.setFont(new Font("SansSerif", Font.BOLD, 12));
JLabel hp = new JLabel("HP: " + c.health);
hp.setForeground(new Color(231, 76, 60));
hp.setFont(new Font("SansSerif", Font.BOLD, 12));
bot.add(atk, BorderLayout.WEST);
bot.add(hp, BorderLayout.EAST);
p.add(bot, BorderLayout.SOUTH);
}
return p;
}
public static void main(String... args) {
SwingUtilities.invokeLater(ChronoClash::new);
}
}