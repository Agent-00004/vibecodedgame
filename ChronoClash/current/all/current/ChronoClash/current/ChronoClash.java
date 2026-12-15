package ChronoClash.current;

import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.prefs.Preferences;
import javax.sound.sampled.*;
import javax.swing.*;
import javax.swing.border.*;

public class ChronoClash extends JFrame {

  // ==================== EXPANDED GAME CONSTANTS ====================
  static final String VERSION = "1.3.0";
  static final int MAX_HP = 40;
  static final int MAX_MANA = 10;
  static final int MAX_BOARD = 6;
  static final int START_HAND = 4;
  static final int MAX_HAND = 8;
  static final int DECK_SIZE = 40;
  static final int MAX_COPIES = 4;
  static final int ARENA_DECK_SIZE = ((DECK_SIZE * 3 / 2 + 4) / 5) * 5;
  static final int ARENA_MAX_COPIES = 2;
  static final int ARENA_MAX_HP = ((int) Math.ceil(MAX_HP * 1.75) + 4) / 5 * 5;
  static final int MIN_ARENA_PLAYERS = 3;
  static final int MAX_ARENA_PLAYERS = 4;
  static final String DECK_FILE = "chronoclash_deck40.txt";
  private static final Preferences STORY_PREFERENCES =
      Preferences.userNodeForPackage(ChronoClash.class);

  // ==================== STRONGLY-TYPED COLLECTIONS ====================
  static class CardList extends ArrayList<Card> {
    CardList() {
      super();
    }
  }

  static class StringList extends ArrayList<String> {
    StringList() {
      super();
    }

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
    IntList() {
      super();
    }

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
    LabelList() {
      super();
    }
  }

  // ==================== MODELS ====================
  enum CardType {
    CREATURE,
    SPELL,
    UPGRADE
  }

  enum CardSet {
    CORE,
    RIFTBORN,
    CLOCKWORK,
    LAST_HOUR,
    ABYSSAL_TIDE,
    ASTRAL_FORGE
  }

  enum SpellEffect {
    DIRECT_DAMAGE,
    HEAL,
    AREA_DAMAGE,
    CREATURE_DAMAGE,
    CREATURE_HEAL,
    CREATURE_UPGRADE
  }

  enum Ability {
    NONE,
    TAUNT,
    RUSH,
    LIFESTEAL,
    POISON,
    PIERCING,
    OVERWHELM
  }

  enum Rarity {
    COMMON,
    UNCOMMON,
    RARE,
    EPIC,
    MYTHIC
  }

  enum Difficulty {
    EASY,
    NORMAL,
    HARD
  }

  static Color getRarityColor(Rarity rarity) {
    switch (rarity) {
      case UNCOMMON:
        return new Color(46, 204, 113);
      case RARE:
        return new Color(52, 152, 219);
      case EPIC:
        return new Color(187, 143, 206);
      case MYTHIC:
        return new Color(241, 196, 15);
      default:
        return new Color(210, 210, 210);
    }
  }

  static class RarityIcon implements Icon {
    private final Rarity rarity;

    RarityIcon(Rarity rarity) {
      this.rarity = rarity;
    }

    @Override
    public int getIconWidth() {
      return 18;
    }

    @Override
    public int getIconHeight() {
      return 18;
    }

    @Override
    public void paintIcon(Component component, Graphics graphics, int x, int y) {
      Graphics2D g2 = (Graphics2D) graphics.create();
      g2.translate(x, y);
      g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      g2.setColor(getRarityColor(rarity));
      switch (rarity) {
        case UNCOMMON:
          g2.fillRoundRect(3, 3, 12, 12, 3, 3);
          g2.setColor(new Color(18, 22, 30));
          g2.fillRect(6, 6, 6, 6);
          g2.fillOval(8, 8, 2, 2);
          break;
        case RARE:
          g2.fillPolygon(new int[] {9, 16, 9, 2}, new int[] {1, 9, 17, 9}, 4);
          g2.setColor(new Color(18, 22, 30));
          g2.fillPolygon(new int[] {9, 5, 9, 13}, new int[] {5, 9, 13, 9}, 4);
          break;
        case EPIC:
          g2.fillPolygon(new int[] {9, 1, 17, 14, 4}, new int[] {1, 6, 6, 17, 17}, 5);
          g2.setColor(new Color(18, 22, 30));
          g2.fillOval(7, 7, 4, 4);
          break;
        case MYTHIC:
          Polygon star = new Polygon();
          for (int i = 0; i < 10; i++) {
            double angle = -Math.PI / 2 + i * Math.PI / 5;
            int radius = i % 2 == 0 ? 8 : 4;
            star.addPoint(
                9 + (int) (Math.cos(angle) * radius), 9 + (int) (Math.sin(angle) * radius));
          }
          g2.fillPolygon(star);
          g2.setColor(new Color(18, 22, 30));
          g2.fillOval(7, 7, 4, 4);
          break;
        default:
          g2.fillOval(2, 2, 14, 14);
          g2.setColor(new Color(18, 22, 30));
          g2.fillOval(6, 6, 6, 6);
          g2.setColor(getRarityColor(rarity));
          g2.fillOval(8, 8, 2, 2);
          break;
      }
      g2.dispose();
    }
  }

  static String getAbilityDefinition(Ability ability) {
    switch (ability) {
      case TAUNT:
        return "TAUNT: Enemies must attack this creature before attacking your hero or non-Taunt"
                   + " creatures.";
      case RUSH:
        return "RUSH: Can attack enemy creatures on the exact turn it is summoned (cannot hit hero"
                   + " until next turn).";
      case LIFESTEAL:
        return "LIFESTEAL: Damage dealt by this creature restores an equal amount of HP to your"
                   + " hero.";
      case POISON:
        return "POISON: Any amount of combat damage dealt by this creature instantly destroys the"
                   + " target creature.";
      case PIERCING:
        return "PIERCING: When this creature destroys an enemy creature in combat, excess attack"
                   + " damage also hits the enemy hero.";
      case OVERWHELM:
        return "OVERWHELM: This creature can attack the enemy hero or any enemy creature, ignoring"
                   + " TAUNT.";
      default:
        return "Standard unit with no special keyword effects.";
    }
  }

  static class StoryBattle {
    final String world;
    final String title;
    final String rival;
    final String description;
    final Difficulty difficulty;
    final CardSet rewardSet;
    final int[] deckIndices;

    StoryBattle(
        String world,
        String title,
        String rival,
        String description,
        Difficulty difficulty,
        int... deckIndices) {
      this(world, title, rival, description, difficulty, null, deckIndices);
    }

    StoryBattle(
        String world,
        String title,
        String rival,
        String description,
        Difficulty difficulty,
        CardSet rewardSet,
        int... deckIndices) {
      this.world = world;
      this.title = title;
      this.rival = rival;
      this.description = description;
      this.difficulty = difficulty;
      this.rewardSet = rewardSet;
      this.deckIndices = deckIndices;
    }
  }

  private static final StoryBattle[] STORY_BATTLES = {
    new StoryBattle(
        "WORLD I  |  FRACTURE'S EDGE",
        "The Fracture Keeper",
        "The Fracture Keeper",
        "The timestream is breaking. Recover the first Chrono Shard.",
        Difficulty.NORMAL,
        0,
        2,
        3,
        5,
        7,
        8,
        9,
        10,
        15,
        18),
    new StoryBattle(
        "WORLD I  |  FRACTURE'S EDGE",
        "Riftway Ambush",
        "Riftway Stalker",
        "Riftborn hunters have sealed the ravine ahead.",
        Difficulty.NORMAL,
        30,
        34,
        35,
        37,
        39,
        43,
        45,
        46,
        48,
        53),
    new StoryBattle(
        "WORLD I  |  FRACTURE'S EDGE",
        "Shard Warden",
        "Shard Warden",
        "A colossal guardian stands between you and the next world.",
        Difficulty.HARD,
        31,
        33,
        36,
        38,
        41,
        44,
        47,
        49,
        51,
        56),
    new StoryBattle(
        "WORLD II  |  VENOM FRONTIER",
        "Venom at the Frontier",
        "Venom General",
        "A poisoned legion guards the Frontier. Break through its ranks.",
        Difficulty.NORMAL,
        1,
        4,
        6,
        11,
        12,
        16,
        17,
        19,
        20,
        21),
    new StoryBattle(
        "WORLD II  |  VENOM FRONTIER",
        "The Clockwork Siege",
        "Siege Artificer",
        "The Frontier's war machines are powered by stolen time.",
        Difficulty.HARD,
        60,
        64,
        65,
        67,
        69,
        73,
        75,
        76,
        78,
        83),
    new StoryBattle(
        "WORLD II  |  VENOM FRONTIER",
        "Broodmother's Nest",
        "Broodmother Vexa",
        "The venom source waits beneath the roots of the old world.",
        Difficulty.HARD,
        32,
        35,
        38,
        42,
        45,
        47,
        50,
        52,
        55,
        59),
    new StoryBattle(
        "WORLD III  |  THE LAST HOUR",
        "The Echo Knight",
        "The Echo Knight",
        "An echo of every defeated rival stands behind the knight.",
        Difficulty.HARD,
        2,
        3,
        7,
        8,
        10,
        11,
        13,
        15,
        18,
        21),
    new StoryBattle(
        "WORLD III  |  THE LAST HOUR",
        "Shadow of the Void",
        "Void Harbinger",
        "The Harbinger is warping the final Chrono Shard. Stop it.",
        Difficulty.HARD,
        90,
        93,
        94,
        96,
        98,
        101,
        103,
        105,
        108,
        113),
    new StoryBattle(
        "WORLD III  |  THE LAST HOUR",
        "Omega Chronarch",
        "Omega Chronarch",
        "Face the Chronarch and restore the timeline.",
        Difficulty.HARD,
        18,
        19,
        20,
        21,
        22,
        23,
        15,
        16,
        13,
        10),
    new StoryBattle(
        "WORLD IV  |  THE SUNDERED SEA",
        "The Drowned Crossing",
        "Tidebound Marauder",
        "A flooded timeline hides the passage to the sunken empire.",
        Difficulty.HARD,
        120,
        122,
        124,
        126,
        128,
        130,
        132,
        134,
        136,
        138),
    new StoryBattle(
        "WORLD IV  |  THE SUNDERED SEA",
        "The Trench Below",
        "Abyssal Oracle",
        "The Oracle commands the deep currents and guards the royal trench.",
        Difficulty.HARD,
        121,
        123,
        125,
        127,
        129,
        131,
        133,
        135,
        137,
        139),
    new StoryBattle(
        "WORLD IV  |  THE SUNDERED SEA",
        "Sovereign of the Deep",
        "Tidebound Sovereign",
        "Defeat the ruler of the drowned empire to claim the Abyssal Tide set.",
        Difficulty.HARD,
        CardSet.ABYSSAL_TIDE,
        140,
        141,
        142,
        143,
        144,
        145,
        146,
        147,
        148,
        149),
    new StoryBattle(
        "WORLD V  |  THE STARFORGE",
        "The Falling Constellation",
        "Comet Herald",
        "A constellation has broken loose and is tearing through the sky.",
        Difficulty.HARD,
        150,
        152,
        154,
        156,
        158,
        160,
        162,
        164,
        166,
        168),
    new StoryBattle(
        "WORLD V  |  THE STARFORGE",
        "Heart of the Furnace",
        "Astral Artificer",
        "Reach the starforge before its unstable core consumes the world.",
        Difficulty.HARD,
        151,
        153,
        155,
        157,
        159,
        161,
        163,
        165,
        167,
        169),
    new StoryBattle(
        "WORLD V  |  THE STARFORGE",
        "The Last Architect",
        "Starforge Architect",
        "Defeat the Architect and claim the Astral Forge set to mend the heavens.",
        Difficulty.HARD,
        CardSet.ASTRAL_FORGE,
        170,
        171,
        172,
        173,
        174,
        175,
        176,
        177,
        178,
        179)
  };

  static class Card implements Serializable {
    final String name;
    final CardType type;
    final CardSet set;
    final SpellEffect spellEffect;
    final EnumSet<Ability> abilities;
    final StringList attachedUpgrades = new StringList();
    final Rarity rarity;
    final int cost;
    int attack;
    int maxHealth;
    int health;
    boolean canAttack;
    boolean summonedThisTurn;

    Card(String name, CardType type, Ability ability, int cost, int attack, int health) {
      this(
          name,
          type,
          CardSet.CORE,
          defaultSpellEffect(type, attack),
          defaultRarity(cost),
          cost,
          attack,
          health,
          ability);
    }

    Card(
        String name,
        CardType type,
        CardSet set,
        SpellEffect spellEffect,
        Ability ability,
        int cost,
        int attack,
        int health) {
      this(name, type, set, spellEffect, defaultRarity(cost), cost, attack, health, ability);
    }

    Card(
        String name,
        CardType type,
        CardSet set,
        SpellEffect spellEffect,
        Rarity rarity,
        int cost,
        int attack,
        int health,
        Ability... abilities) {
      this(name, type, set, spellEffect, rarity, cost, attack, health, health, abilities);
    }

    Card(
        String name,
        CardType type,
        CardSet set,
        SpellEffect spellEffect,
        Rarity rarity,
        int cost,
        int attack,
        int health,
        int maxHealth,
        Ability... abilities) {
      this.name = name;
      this.type = type;
      this.set = set;
      this.spellEffect = spellEffect;
      this.abilities = EnumSet.noneOf(Ability.class);
      for (Ability ability : abilities) {
        if (ability != Ability.NONE) this.abilities.add(ability);
      }
      this.rarity = rarity;
      this.cost = cost;
      this.attack = attack;
      this.health = health;
      this.maxHealth = maxHealth;
      this.canAttack = false;
      this.summonedThisTurn = false;
    }

    private static SpellEffect defaultSpellEffect(CardType type, int attack) {
      if (type != CardType.SPELL) return SpellEffect.DIRECT_DAMAGE;
      return attack > 0 ? SpellEffect.DIRECT_DAMAGE : SpellEffect.HEAL;
    }

    private static Rarity defaultRarity(int cost) {
      if (cost <= 2) return Rarity.COMMON;
      if (cost <= 4) return Rarity.UNCOMMON;
      if (cost <= 6) return Rarity.RARE;
      if (cost <= 8) return Rarity.EPIC;
      return Rarity.MYTHIC;
    }

    private static Ability deserializeAbility(String name) {
      return "TRAMPLE".equals(name) ? Ability.PIERCING : Ability.valueOf(name);
    }

    boolean hasAbility(Ability ability) {
      return abilities.contains(ability);
    }

    Ability primaryAbility() {
      return abilities.isEmpty() ? Ability.NONE : abilities.iterator().next();
    }

    String getKeywordText() {
      if (abilities.isEmpty()) return type.name();
      StringBuilder result = new StringBuilder();
      for (Ability ability : abilities) {
        if (result.length() > 0) result.append(" + ");
        result.append(ability);
      }
      return result.toString();
    }

    Card copy() {
      Card copied =
          new Card(
          name,
          type,
          set,
          spellEffect,
          rarity,
          cost,
          attack,
          health,
          maxHealth,
          abilities.toArray(new Ability[0]));
      copied.attachedUpgrades.addAll(attachedUpgrades);
      return copied;
    }

    String serialize() {
      return name
          + ";"
          + type
          + ";"
          + getKeywordTextForSerialization()
          + ";"
          + cost
          + ";"
          + attack
          + ";"
          + health
          + ";"
          + canAttack
          + ";"
          + summonedThisTurn
          + ";"
          + set
          + ";"
          + spellEffect
          + ";"
          + rarity
          + ";"
          + maxHealth
          + ";"
          + String.join("^", attachedUpgrades);
    }

    private String getKeywordTextForSerialization() {
      if (abilities.isEmpty()) return Ability.NONE.name();
      StringBuilder result = new StringBuilder();
      for (Ability ability : abilities) {
        if (result.length() > 0) result.append("+");
        result.append(ability.name());
      }
      return result.toString();
    }

    static Card deserialize(String s) {
      StringList p = StringList.fromSplit(s, ";");
      CardType type = CardType.valueOf(p.get(1));
      int attack = Integer.parseInt(p.get(4));
      CardSet set = p.size() >= 10 ? CardSet.valueOf(p.get(8)) : CardSet.CORE;
      SpellEffect effect =
          p.size() >= 10 ? SpellEffect.valueOf(p.get(9)) : defaultSpellEffect(type, attack);
      Rarity rarity =
          p.size() >= 11 ? Rarity.valueOf(p.get(10)) : defaultRarity(Integer.parseInt(p.get(3)));
      String[] rawAbilities = p.get(2).split("\\+");
      Ability[] abilities = new Ability[rawAbilities.length];
      for (int i = 0; i < rawAbilities.length; i++) {
        abilities[i] = deserializeAbility(rawAbilities[i]);
      }
      Card c =
          new Card(
              p.get(0),
              type,
              set,
              effect,
              rarity,
              Integer.parseInt(p.get(3)),
              attack,
              Integer.parseInt(p.get(5)),
              p.size() >= 12 ? Integer.parseInt(p.get(11)) : Integer.parseInt(p.get(5)),
              abilities);
      c.canAttack = Boolean.parseBoolean(p.get(6));
      c.summonedThisTurn = Boolean.parseBoolean(p.get(7));
      if (p.size() >= 13 && !p.get(12).isEmpty()) {
        Collections.addAll(c.attachedUpgrades, p.get(12).split("\\^"));
      }
      return c;
    }

    String getSpellDescription() {
      switch (spellEffect) {
        case AREA_DAMAGE:
          return "Deals " + attack + " damage to all enemy creatures.";
        case HEAL:
          return "Restores " + health + " HP to your hero (up to " + MAX_HP + ").";
        case CREATURE_DAMAGE:
          return "Deals " + attack + " damage to a target enemy creature.";
        case CREATURE_HEAL:
          return "Restores " + health + " HP to a target friendly creature.";
        case CREATURE_UPGRADE:
          return "Gives a friendly creature +"
              + attack
              + " ATK and +"
              + health
              + " max HP, then restores that much HP.";
        default:
          return "Deals " + attack + " direct damage to the enemy hero.";
      }
    }

    String buildHoverHtml(String extraNote) {
      StringBuilder sb =
          new StringBuilder(
              "<html><body bgcolor='#202634' text='#F4F6FA'><font color='#F4F6FA'><div"
                  + " style='width:240px; padding:4px; color:#F4F6FA; font-family:SansSerif;'>");
      sb.append("<b style='font-size:13px; color:#F1C40F;'>").append(name).append("</b> ");
      sb.append("<span style='color:#5DADE2;'>(").append(cost).append(" Mana)</span><br>");
      sb.append("<b>Set:</b> ").append(set).append("<br>");
      sb.append("<b>Rarity:</b> ").append(rarity).append("<br>");
      if (type == CardType.CREATURE) {
        sb.append("<b>Type:</b> Creature &nbsp;|&nbsp; <b>ATK:</b> ")
            .append(attack)
            .append(" &nbsp;|&nbsp; <b>HP:</b> ")
            .append(health)
            .append("<br><br>");
        for (Ability ability : abilities) {
          sb.append("<span style='color:#A9DFBF;'>")
              .append(getAbilityDefinition(ability))
              .append("</span><br>");
        }
      } else if (type == CardType.UPGRADE) {
        sb.append("<b>Type:</b> Upgrade<br><br>")
            .append("<span style='color:#A9DFBF;'>")
            .append(getSpellDescription())
            .append("</span>");
      } else {
        sb.append("<b>Type:</b> ")
            .append(
                spellEffect == SpellEffect.AREA_DAMAGE
                    ? "Area-of-Effect Spell"
                    : spellEffect == SpellEffect.CREATURE_DAMAGE
                            || spellEffect == SpellEffect.CREATURE_HEAL
                        ? "Targeted Spell"
                        : "Instant Spell")
            .append("<br><br>");
        sb.append("<span style='color:")
            .append(
                spellEffect == SpellEffect.HEAL || spellEffect == SpellEffect.CREATURE_HEAL
                    ? "#A9DFBF;"
                    : "#F5B7B1;")
            .append("'>SPELL EFFECT: ")
            .append(getSpellDescription())
            .append("</span>");
      }
      if (extraNote != null && !extraNote.isEmpty()) {
        sb.append("<br><br><b style='color:#F39C12;'>").append(extraNote).append("</b>");
      }
      sb.append("</div></font></body></html>");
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
    addCreature(
        list,
        "Chrono Leviathan",
        CardSet.CORE,
        Rarity.EPIC,
        7,
        8,
        7,
        Ability.RUSH,
        Ability.PIERCING);
    list.add(new Card("Abyssal Reaper", CardType.CREATURE, Ability.LIFESTEAL, 8, 7, 8));
    list.add(new Card("Cataclysm", CardType.SPELL, Ability.NONE, 8, 9, 0));
    list.add(new Card("Eternity Colossal", CardType.CREATURE, Ability.TAUNT, 9, 8, 12));
    list.add(new Card("Apocalypse Ray", CardType.SPELL, Ability.NONE, 9, 11, 0));
    addCreature(
        list,
        "Omega Singularity",
        CardSet.CORE,
        Rarity.MYTHIC,
        10,
        12,
        12,
        Ability.RUSH,
        Ability.OVERWHELM);

    addCreature(list, "Sandglass Scout", CardSet.CORE, Rarity.COMMON, 1, 1, 2, Ability.RUSH);
    addCreature(list, "Tidewall Defender", CardSet.CORE, Rarity.COMMON, 2, 1, 5, Ability.LIFESTEAL);
    addSpell(
        list, "Temporal Spark", CardSet.CORE, Rarity.UNCOMMON, SpellEffect.CREATURE_DAMAGE, 2, 3);
    addCreature(
        list, "Dawnfang", CardSet.CORE, Rarity.RARE, 4, 4, 3, Ability.RUSH, Ability.LIFESTEAL);
    addSpell(list, "Hour of Reckoning", CardSet.CORE, Rarity.EPIC, SpellEffect.AREA_DAMAGE, 6, 2);
    addCreature(
        list,
        "Paradox Sovereign",
        CardSet.CORE,
        Rarity.MYTHIC,
        9,
        9,
        9,
        Ability.TAUNT,
        Ability.LIFESTEAL);
    addUpgrade(list, "Sandglass Edge", CardSet.CORE, Rarity.COMMON, 1, 2, 1);
    addCreature(list, "Minute Duelist", CardSet.CORE, Rarity.COMMON, 2, 2, 2, Ability.POISON);
    addSpell(list, "Second Chance", CardSet.CORE, Rarity.COMMON, SpellEffect.CREATURE_HEAL, 2, 1);
    addUpgrade(list, "Hourkeeper's Plate", CardSet.CORE, Rarity.UNCOMMON, 2, 1, 2);
    addCreature(list, "Era Sentinel", CardSet.CORE, Rarity.UNCOMMON, 3, 2, 5, Ability.LIFESTEAL);
    addSpell(list, "Fractured Future", CardSet.CORE, Rarity.UNCOMMON, SpellEffect.DIRECT_DAMAGE, 3, 1);
    addUpgrade(list, "Paradox Engine", CardSet.CORE, Rarity.RARE, 4, 2, 3);
    addCreature(list, "Timeline Stalker", CardSet.CORE, Rarity.RARE, 4, 4, 3, Ability.PIERCING);
    addSpell(list, "Chrono Surge", CardSet.CORE, Rarity.RARE, SpellEffect.AREA_DAMAGE, 4, 1);
    addUpgrade(list, "Crown of the First Moment", CardSet.CORE, Rarity.EPIC, 6, 3, 4);

    // Riftborn Set
    list.add(
        new Card(
            "Riftling",
            CardType.CREATURE,
            CardSet.RIFTBORN,
            SpellEffect.DIRECT_DAMAGE,
            Ability.RUSH,
            2,
            2,
            2));
    list.add(
        new Card(
            "Rift Anchor",
            CardType.CREATURE,
            CardSet.RIFTBORN,
            SpellEffect.DIRECT_DAMAGE,
            Ability.TAUNT,
            3,
            2,
            5));
    list.add(
        new Card(
            "Fracture Wave",
            CardType.SPELL,
            CardSet.RIFTBORN,
            SpellEffect.AREA_DAMAGE,
            Ability.NONE,
            3,
            1,
            0));
    list.add(
        new Card(
            "Phase Mend",
            CardType.SPELL,
            CardSet.RIFTBORN,
            SpellEffect.HEAL,
            Ability.NONE,
            3,
            0,
            5));
    addCreature(list, "Breach Skulker", CardSet.RIFTBORN, Rarity.COMMON, 1, 2, 1, Ability.RUSH);
    addCreature(
        list, "Rift-Touched Hound", CardSet.RIFTBORN, Rarity.COMMON, 2, 2, 3, Ability.POISON);
    addCreature(list, "Rift Shard", CardSet.RIFTBORN, Rarity.COMMON, 2, 2, 2);
    addSpell(
        list, "Unstable Tear", CardSet.RIFTBORN, Rarity.COMMON, SpellEffect.DIRECT_DAMAGE, 2, 2);
    addCreature(
        list,
        "Voidstep Duelist",
        CardSet.RIFTBORN,
        Rarity.UNCOMMON,
        3,
        3,
        2,
        Ability.RUSH,
        Ability.POISON);
    addCreature(
        list, "Riftway Guardian", CardSet.RIFTBORN, Rarity.UNCOMMON, 3, 2, 6, Ability.LIFESTEAL);
    addSpell(
        list, "Crack the Veil", CardSet.RIFTBORN, Rarity.UNCOMMON, SpellEffect.AREA_DAMAGE, 4, 1);
    addSpell(list, "Borrowed Moment", CardSet.RIFTBORN, Rarity.UNCOMMON, SpellEffect.HEAL, 4, 6);
    addCreature(
        list,
        "Phase Stalker",
        CardSet.RIFTBORN,
        Rarity.RARE,
        4,
        4,
        3,
        Ability.RUSH,
        Ability.LIFESTEAL);
    addCreature(list, "Rift Colossus", CardSet.RIFTBORN, Rarity.RARE, 5, 4, 8, Ability.TAUNT);
    addSpell(list, "Shatter Reality", CardSet.RIFTBORN, Rarity.RARE, SpellEffect.AREA_DAMAGE, 5, 2);
    addSpell(list, "Riftbolt", CardSet.RIFTBORN, Rarity.RARE, SpellEffect.DIRECT_DAMAGE, 5, 7);
    addCreature(
        list,
        "Manyworld Chimera",
        CardSet.RIFTBORN,
        Rarity.RARE,
        5,
        5,
        4,
        Ability.POISON,
        Ability.LIFESTEAL);
    addCreature(
        list,
        "Reality Leech",
        CardSet.RIFTBORN,
        Rarity.EPIC,
        6,
        5,
        6,
        Ability.LIFESTEAL,
        Ability.POISON);
    addSpell(list, "Worldsplitter", CardSet.RIFTBORN, Rarity.EPIC, SpellEffect.AREA_DAMAGE, 7, 3);
    addCreature(
        list,
        "Rift Sovereign",
        CardSet.RIFTBORN,
        Rarity.EPIC,
        7,
        7,
        7,
        Ability.TAUNT,
        Ability.RUSH,
        Ability.PIERCING,
        Ability.OVERWHELM);
    addSpell(list, "Parallax Surge", CardSet.RIFTBORN, Rarity.EPIC, SpellEffect.HEAL, 7, 12);
    addCreature(
        list,
        "The Unmoored",
        CardSet.RIFTBORN,
        Rarity.MYTHIC,
        10,
        10,
        10,
        Ability.POISON,
        Ability.TAUNT);
    addSpell(
        list, "Endless Fracture", CardSet.RIFTBORN, Rarity.MYTHIC, SpellEffect.AREA_DAMAGE, 9, 5);
    addCreature(
        list,
        "Riftbound Colossus",
        CardSet.RIFTBORN,
        Rarity.COMMON,
        3,
        2,
        4,
        Ability.TAUNT,
        Ability.LIFESTEAL);
    addCreature(
        list,
        "Skewed Chronomancer",
        CardSet.RIFTBORN,
        Rarity.UNCOMMON,
        4,
        3,
        4,
        Ability.RUSH,
        Ability.PIERCING);
    addSpell(
        list, "Fold Space", CardSet.RIFTBORN, Rarity.UNCOMMON, SpellEffect.DIRECT_DAMAGE, 3, 4);
    addCreature(list, "Voidglass Basilisk", CardSet.RIFTBORN, Rarity.RARE, 6, 5, 5, Ability.POISON);
    addCreature(
        list,
        "Riftheart Behemoth",
        CardSet.RIFTBORN,
        Rarity.EPIC,
        8,
        8,
        9,
        Ability.TAUNT,
        Ability.LIFESTEAL,
        Ability.PIERCING);
    addSpell(
        list, "Collapse the Rift", CardSet.RIFTBORN, Rarity.MYTHIC, SpellEffect.AREA_DAMAGE, 10, 6);
    addCreature(list, "Rift Revenant", CardSet.RIFTBORN, Rarity.COMMON, 2, 1, 3, Ability.LIFESTEAL);
    addUpgrade(list, "Riftglass Blade", CardSet.RIFTBORN, Rarity.COMMON, 1, 2, 1);
    addCreature(list, "Glitch Prowler", CardSet.RIFTBORN, Rarity.COMMON, 2, 2, 2, Ability.LIFESTEAL);
    addSpell(list, "Shard Volley", CardSet.RIFTBORN, Rarity.COMMON, SpellEffect.CREATURE_DAMAGE, 2, 1);
    addUpgrade(list, "Phasewoven Mantle", CardSet.RIFTBORN, Rarity.UNCOMMON, 2, 1, 2);
    addCreature(list, "Riftwall Brute", CardSet.RIFTBORN, Rarity.UNCOMMON, 3, 2, 5, Ability.POISON);
    addSpell(
        list, "Echoing Rupture", CardSet.RIFTBORN, Rarity.UNCOMMON, SpellEffect.CREATURE_DAMAGE, 3, 1);
    addUpgrade(list, "Reality Anchor", CardSet.RIFTBORN, Rarity.RARE, 4, 2, 3);
    addCreature(list, "Fracture Adept", CardSet.RIFTBORN, Rarity.RARE, 4, 4, 3, Ability.LIFESTEAL);
    addSpell(list, "Collapse Protocol", CardSet.RIFTBORN, Rarity.RARE, SpellEffect.DIRECT_DAMAGE, 4, 1);
    addUpgrade(list, "Shard of Many Worlds", CardSet.RIFTBORN, Rarity.EPIC, 6, 3, 4);

    // Clockwork Set
    list.add(
        new Card(
            "Gearwing",
            CardType.CREATURE,
            CardSet.CLOCKWORK,
            SpellEffect.DIRECT_DAMAGE,
            Ability.LIFESTEAL,
            4,
            3,
            4));
    list.add(
        new Card(
            "Clockwork Sentinel",
            CardType.CREATURE,
            CardSet.CLOCKWORK,
            SpellEffect.DIRECT_DAMAGE,
            Ability.TAUNT,
            5,
            4,
            7));
    list.add(
        new Card(
            "Temporal Nova",
            CardType.SPELL,
            CardSet.CLOCKWORK,
            SpellEffect.AREA_DAMAGE,
            Ability.NONE,
            5,
            2,
            0));
    list.add(
        new Card(
            "Rewind", CardType.SPELL, CardSet.CLOCKWORK, SpellEffect.HEAL, Ability.NONE, 5, 0, 8));
    addCreature(list, "Copper Cogling", CardSet.CLOCKWORK, Rarity.COMMON, 1, 1, 2);
    addCreature(list, "Springheel Sentry", CardSet.CLOCKWORK, Rarity.COMMON, 2, 2, 2, Ability.RUSH);
    addSpell(list, "Geargrind", CardSet.CLOCKWORK, Rarity.COMMON, SpellEffect.DIRECT_DAMAGE, 2, 3);
    addCreature(
        list, "Brassbound Medic", CardSet.CLOCKWORK, Rarity.UNCOMMON, 3, 2, 4, Ability.LIFESTEAL);
    addCreature(
        list, "Ironclad Ticktock", CardSet.CLOCKWORK, Rarity.UNCOMMON, 3, 2, 6, Ability.TAUNT);
    addSpell(
        list, "Shrapnel Burst", CardSet.CLOCKWORK, Rarity.UNCOMMON, SpellEffect.AREA_DAMAGE, 4, 1);
    addSpell(list, "Emergency Repairs", CardSet.CLOCKWORK, Rarity.UNCOMMON, SpellEffect.HEAL, 3, 5);
    addCreature(
        list,
        "Twin-Gear Striker",
        CardSet.CLOCKWORK,
        Rarity.RARE,
        4,
        4,
        3,
        Ability.RUSH,
        Ability.LIFESTEAL);
    addCreature(
        list,
        "Automaton Enforcer",
        CardSet.CLOCKWORK,
        Rarity.RARE,
        5,
        4,
        7,
        Ability.TAUNT,
        Ability.POISON);
    addSpell(list, "Overclock", CardSet.CLOCKWORK, Rarity.RARE, SpellEffect.DIRECT_DAMAGE, 4, 6);
    addSpell(list, "Gearstorm", CardSet.CLOCKWORK, Rarity.RARE, SpellEffect.AREA_DAMAGE, 6, 2);
    addCreature(
        list,
        "Clockwork Phoenix",
        CardSet.CLOCKWORK,
        Rarity.RARE,
        6,
        6,
        4,
        Ability.RUSH,
        Ability.OVERWHELM);
    addCreature(
        list,
        "Chrono-Engine",
        CardSet.CLOCKWORK,
        Rarity.EPIC,
        6,
        5,
        8,
        Ability.TAUNT,
        Ability.LIFESTEAL);
    addSpell(list, "Perfect Reset", CardSet.CLOCKWORK, Rarity.EPIC, SpellEffect.HEAL, 6, 10);
    addCreature(
        list,
        "Titanium Juggernaut",
        CardSet.CLOCKWORK,
        Rarity.EPIC,
        7,
        7,
        8,
        Ability.TAUNT,
        Ability.RUSH,
        Ability.PIERCING);
    addSpell(
        list, "Factory Catastrophe", CardSet.CLOCKWORK, Rarity.EPIC, SpellEffect.AREA_DAMAGE, 8, 4);
    addCreature(
        list,
        "The Grand Mechanism",
        CardSet.CLOCKWORK,
        Rarity.MYTHIC,
        10,
        9,
        12,
        Ability.TAUNT,
        Ability.POISON);
    addSpell(
        list,
        "Infinite Assembly",
        CardSet.CLOCKWORK,
        Rarity.MYTHIC,
        SpellEffect.DIRECT_DAMAGE,
        9,
        12);
    addCreature(list, "Clockwork Squire", CardSet.CLOCKWORK, Rarity.COMMON, 2, 2, 3);
    addCreature(list, "Gilded Bulwark", CardSet.CLOCKWORK, Rarity.UNCOMMON, 4, 3, 6, Ability.TAUNT);
    addSpell(
        list,
        "Precision Strike",
        CardSet.CLOCKWORK,
        Rarity.UNCOMMON,
        SpellEffect.DIRECT_DAMAGE,
        3,
        4);
    addCreature(list, "Geargrinder Ogre", CardSet.CLOCKWORK, Rarity.RARE, 5, 5, 5, Ability.POISON);
    addCreature(
        list,
        "Clockwork Lifewarden",
        CardSet.CLOCKWORK,
        Rarity.RARE,
        6,
        4,
        8,
        Ability.TAUNT,
        Ability.LIFESTEAL);
    addSpell(list, "Clockstopper", CardSet.CLOCKWORK, Rarity.EPIC, SpellEffect.AREA_DAMAGE, 7, 3);
    addCreature(
        list,
        "Aetheric Colossus",
        CardSet.CLOCKWORK,
        Rarity.MYTHIC,
        9,
        9,
        10,
        Ability.RUSH,
        Ability.LIFESTEAL,
        Ability.PIERCING);
    addSpell(list, "Rebuild the Age", CardSet.CLOCKWORK, Rarity.COMMON, SpellEffect.HEAL, 2, 4);
    addUpgrade(list, "Clockwork Armature", CardSet.CLOCKWORK, Rarity.COMMON, 1, 2, 1);
    addCreature(list, "Tinbolt Runner", CardSet.CLOCKWORK, Rarity.COMMON, 2, 2, 2, Ability.LIFESTEAL);
    addSpell(list, "Scrap Barrage", CardSet.CLOCKWORK, Rarity.COMMON, SpellEffect.AREA_DAMAGE, 2, 1);
    addUpgrade(list, "Springloaded Greaves", CardSet.CLOCKWORK, Rarity.UNCOMMON, 2, 2, 1);
    addCreature(list, "Foundry Bulwark", CardSet.CLOCKWORK, Rarity.UNCOMMON, 3, 2, 5, Ability.POISON);
    addSpell(
        list, "Clockwork Renewal", CardSet.CLOCKWORK, Rarity.UNCOMMON, SpellEffect.CREATURE_HEAL, 3, 1);
    addUpgrade(list, "Aetheric Plating", CardSet.CLOCKWORK, Rarity.RARE, 4, 1, 4);
    addCreature(list, "Gearbound Champion", CardSet.CLOCKWORK, Rarity.RARE, 4, 4, 3, Ability.PIERCING);
    addSpell(
        list, "Precision Overdrive", CardSet.CLOCKWORK, Rarity.RARE, SpellEffect.CREATURE_DAMAGE, 4, 1);
    addUpgrade(list, "Grandmaster's Toolkit", CardSet.CLOCKWORK, Rarity.EPIC, 6, 4, 3);

    // Last Hour Set
    list.add(
        new Card(
            "Doomsday Bell",
            CardType.SPELL,
            CardSet.LAST_HOUR,
            SpellEffect.AREA_DAMAGE,
            Ability.NONE,
            7,
            3,
            0));
    list.add(
        new Card(
            "Hourglass Colossus",
            CardType.CREATURE,
            CardSet.LAST_HOUR,
            SpellEffect.DIRECT_DAMAGE,
            Ability.RUSH,
            7,
            7,
            6));
    list.add(
        new Card(
            "Epoch Dragon",
            CardType.CREATURE,
            CardSet.LAST_HOUR,
            SpellEffect.DIRECT_DAMAGE,
            Ability.LIFESTEAL,
            8,
            8,
            7));
    list.add(
        new Card(
            "Last Light",
            CardType.SPELL,
            CardSet.LAST_HOUR,
            SpellEffect.HEAL,
            Ability.NONE,
            8,
            0,
            12));
    addCreature(list, "Ashen Page", CardSet.LAST_HOUR, Rarity.COMMON, 1, 2, 1, Ability.RUSH);
    addCreature(list, "Duskward Squire", CardSet.LAST_HOUR, Rarity.COMMON, 2, 1, 4, Ability.TAUNT);
    addSpell(
        list, "Cinder Shot", CardSet.LAST_HOUR, Rarity.COMMON, SpellEffect.DIRECT_DAMAGE, 2, 3);
    addSpell(list, "Final Prayer", CardSet.LAST_HOUR, Rarity.UNCOMMON, SpellEffect.HEAL, 3, 5);
    addCreature(
        list, "Graveclock Knight", CardSet.LAST_HOUR, Rarity.UNCOMMON, 3, 3, 3, Ability.LIFESTEAL);
    addCreature(list, "Doomguard", CardSet.LAST_HOUR, Rarity.UNCOMMON, 4, 3, 6, Ability.TAUNT);
    addSpell(
        list, "Falling Embers", CardSet.LAST_HOUR, Rarity.UNCOMMON, SpellEffect.AREA_DAMAGE, 4, 1);
    addCreature(
        list, "Hour Reaver", CardSet.LAST_HOUR, Rarity.RARE, 4, 5, 3, Ability.RUSH, Ability.POISON);
    addCreature(
        list,
        "Twilight Martyr",
        CardSet.LAST_HOUR,
        Rarity.RARE,
        5,
        4,
        6,
        Ability.TAUNT,
        Ability.LIFESTEAL);
    addSpell(
        list, "Sunset Cataclysm", CardSet.LAST_HOUR, Rarity.RARE, SpellEffect.AREA_DAMAGE, 5, 2);
    addSpell(list, "Extinguish", CardSet.LAST_HOUR, Rarity.RARE, SpellEffect.DIRECT_DAMAGE, 5, 7);
    addCreature(list, "Grim Hourglass", CardSet.LAST_HOUR, Rarity.RARE, 6, 5, 7, Ability.TAUNT);
    addCreature(
        list,
        "Deathless Sentinel",
        CardSet.LAST_HOUR,
        Rarity.EPIC,
        6,
        6,
        6,
        Ability.LIFESTEAL,
        Ability.TAUNT);
    addSpell(list, "Nightfall", CardSet.LAST_HOUR, Rarity.EPIC, SpellEffect.CREATURE_DAMAGE, 7, 3);
    addCreature(
        list,
        "The Last Cavalier",
        CardSet.LAST_HOUR,
        Rarity.EPIC,
        7,
        8,
        6,
        Ability.RUSH,
        Ability.LIFESTEAL,
        Ability.PIERCING);
    addSpell(list, "Dawn Reborn", CardSet.LAST_HOUR, Rarity.EPIC, SpellEffect.HEAL, 7, 12);
    addCreature(
        list,
        "Endtime Leviathan",
        CardSet.LAST_HOUR,
        Rarity.MYTHIC,
        10,
        10,
        11,
        Ability.TAUNT,
        Ability.POISON);
    addSpell(
        list, "The Final Hour", CardSet.LAST_HOUR, Rarity.MYTHIC, SpellEffect.AREA_DAMAGE, 10, 6);
    addCreature(list, "Emberling", CardSet.LAST_HOUR, Rarity.COMMON, 2, 2, 2);
    addCreature(list, "Pale Rider", CardSet.LAST_HOUR, Rarity.UNCOMMON, 4, 4, 4, Ability.RUSH);
    addSpell(list, "Moment's Mercy", CardSet.LAST_HOUR, Rarity.UNCOMMON, SpellEffect.HEAL, 4, 7);
    addCreature(
        list,
        "Twilight Stalker",
        CardSet.LAST_HOUR,
        Rarity.RARE,
        5,
        5,
        5,
        Ability.POISON,
        Ability.RUSH);
    addSpell(list, "Ashen Deluge", CardSet.LAST_HOUR, Rarity.RARE, SpellEffect.AREA_DAMAGE, 6, 2);
    addCreature(
        list,
        "Eternal Watcher",
        CardSet.LAST_HOUR,
        Rarity.EPIC,
        8,
        7,
        10,
        Ability.TAUNT,
        Ability.LIFESTEAL);
    addCreature(
        list,
        "World's End Dragon",
        CardSet.LAST_HOUR,
        Rarity.MYTHIC,
        9,
        11,
        8,
        Ability.RUSH,
        Ability.POISON,
        Ability.PIERCING,
        Ability.OVERWHELM);
    addSpell(list, "Afterglow", CardSet.LAST_HOUR, Rarity.COMMON, SpellEffect.DIRECT_DAMAGE, 3, 4);
    addUpgrade(list, "Candlelit Blade", CardSet.LAST_HOUR, Rarity.COMMON, 1, 2, 1);
    addCreature(list, "Cinder Page", CardSet.LAST_HOUR, Rarity.COMMON, 2, 2, 2, Ability.RUSH);
    addSpell(list, "Ember Burst", CardSet.LAST_HOUR, Rarity.COMMON, SpellEffect.CREATURE_DAMAGE, 2, 1);
    addUpgrade(list, "Mourner's Shroud", CardSet.LAST_HOUR, Rarity.UNCOMMON, 2, 1, 2);
    addCreature(list, "Graveward Guardian", CardSet.LAST_HOUR, Rarity.UNCOMMON, 3, 2, 5, Ability.TAUNT);
    addSpell(
        list, "Borrowed Dawn", CardSet.LAST_HOUR, Rarity.UNCOMMON, SpellEffect.CREATURE_HEAL, 3, 1);
    addUpgrade(list, "Last Stand Insignia", CardSet.LAST_HOUR, Rarity.RARE, 4, 3, 2);
    addCreature(list, "Ashen Reaver", CardSet.LAST_HOUR, Rarity.RARE, 4, 4, 3, Ability.RUSH);
    addSpell(
        list, "Final Reckoning", CardSet.LAST_HOUR, Rarity.RARE, SpellEffect.CREATURE_DAMAGE, 4, 1);
    addUpgrade(list, "Hour's Final Gift", CardSet.LAST_HOUR, Rarity.EPIC, 6, 2, 5);

    // Abyssal Tide Set
    addCreature(list, "Deepcurrent Scout", CardSet.ABYSSAL_TIDE, Rarity.COMMON, 1, 1, 2, Ability.RUSH);
    addCreature(list, "Coral Bastion", CardSet.ABYSSAL_TIDE, Rarity.COMMON, 2, 1, 5, Ability.TAUNT);
    addSpell(list, "Undertow Bolt", CardSet.ABYSSAL_TIDE, Rarity.COMMON, SpellEffect.CREATURE_DAMAGE, 2, 1);
    addSpell(list, "Restore the Reef", CardSet.ABYSSAL_TIDE, Rarity.COMMON, SpellEffect.CREATURE_HEAL, 2, 1);
    addCreature(list, "Abyssal Marauder", CardSet.ABYSSAL_TIDE, Rarity.COMMON, 2, 3, 2);
    addCreature(list, "Tidecaller", CardSet.ABYSSAL_TIDE, Rarity.UNCOMMON, 3, 2, 4, Ability.LIFESTEAL);
    addSpell(list, "Crushing Wave", CardSet.ABYSSAL_TIDE, Rarity.UNCOMMON, SpellEffect.AREA_DAMAGE, 3, 1);
    addCreature(list, "Saltbound Medic", CardSet.ABYSSAL_TIDE, Rarity.UNCOMMON, 3, 2, 4, Ability.TAUNT);
    addSpell(list, "Brine Lance", CardSet.ABYSSAL_TIDE, Rarity.UNCOMMON, SpellEffect.CREATURE_DAMAGE, 3, 1);
    addCreature(list, "Leviathan Guard", CardSet.ABYSSAL_TIDE, Rarity.UNCOMMON, 4, 3, 6, Ability.TAUNT);
    addSpell(list, "Healing Current", CardSet.ABYSSAL_TIDE, Rarity.UNCOMMON, SpellEffect.CREATURE_HEAL, 3, 1);
    addCreature(list, "Drowned Corsair", CardSet.ABYSSAL_TIDE, Rarity.RARE, 4, 5, 3, Ability.RUSH);
    addSpell(list, "Maelstrom", CardSet.ABYSSAL_TIDE, Rarity.RARE, SpellEffect.DIRECT_DAMAGE, 4, 1);
    addCreature(list, "Pearl Warden", CardSet.ABYSSAL_TIDE, Rarity.RARE, 4, 3, 6, Ability.LIFESTEAL);
    addSpell(list, "Reef Reclamation", CardSet.ABYSSAL_TIDE, Rarity.RARE, SpellEffect.CREATURE_HEAL, 4, 1);
    addCreature(list, "Tidal Colossus", CardSet.ABYSSAL_TIDE, Rarity.RARE, 5, 4, 8, Ability.TAUNT);
    addSpell(list, "Abyss Ray", CardSet.ABYSSAL_TIDE, Rarity.RARE, SpellEffect.DIRECT_DAMAGE, 5, 1);
    addCreature(list, "Stormfin", CardSet.ABYSSAL_TIDE, Rarity.RARE, 5, 5, 4, Ability.RUSH);
    addCreature(list, "Deep-Sea Oracle", CardSet.ABYSSAL_TIDE, Rarity.EPIC, 6, 4, 7, Ability.LIFESTEAL);
    addSpell(list, "Tidal Burst", CardSet.ABYSSAL_TIDE, Rarity.EPIC, SpellEffect.AREA_DAMAGE, 6, 1);
    addCreature(list, "Queen of the Deep", CardSet.ABYSSAL_TIDE, Rarity.EPIC, 7, 6, 8, Ability.TAUNT, Ability.LIFESTEAL);
    addSpell(list, "Abyssal Renewal", CardSet.ABYSSAL_TIDE, Rarity.EPIC, SpellEffect.HEAL, 6, 1);
    addCreature(list, "Trench Stalker", CardSet.ABYSSAL_TIDE, Rarity.COMMON, 2, 2, 3, Ability.POISON);
    addSpell(list, "Current Splitter", CardSet.ABYSSAL_TIDE, Rarity.UNCOMMON, SpellEffect.CREATURE_DAMAGE, 4, 1);
    addCreature(list, "Sunken Titan", CardSet.ABYSSAL_TIDE, Rarity.RARE, 6, 5, 8, Ability.TAUNT);
    addSpell(list, "Ocean's Wrath", CardSet.ABYSSAL_TIDE, Rarity.RARE, SpellEffect.DIRECT_DAMAGE, 6, 1);
    addSpell(list, "Leviathan's Grace", CardSet.ABYSSAL_TIDE, Rarity.EPIC, SpellEffect.CREATURE_HEAL, 6, 1);
    addSpell(list, "World Tide", CardSet.ABYSSAL_TIDE, Rarity.EPIC, SpellEffect.AREA_DAMAGE, 7, 1);
    addCreature(
        list,
        "Abyssal Sovereign",
        CardSet.ABYSSAL_TIDE,
        Rarity.MYTHIC,
        9,
        8,
        10,
        Ability.TAUNT,
        Ability.POISON,
        Ability.OVERWHELM);
    addSpell(list, "Drowned World", CardSet.ABYSSAL_TIDE, Rarity.MYTHIC, SpellEffect.CREATURE_DAMAGE, 8, 1);
    addUpgrade(list, "Coralcutlass", CardSet.ABYSSAL_TIDE, Rarity.COMMON, 1, 2, 1);
    addCreature(list, "Brineblade Scout", CardSet.ABYSSAL_TIDE, Rarity.COMMON, 2, 2, 2, Ability.RUSH);
    addSpell(list, "Brackish Bolt", CardSet.ABYSSAL_TIDE, Rarity.COMMON, SpellEffect.AREA_DAMAGE, 2, 1);
    addUpgrade(list, "Kelpweave Armor", CardSet.ABYSSAL_TIDE, Rarity.UNCOMMON, 2, 1, 2);
    addCreature(list, "Reefback Guardian", CardSet.ABYSSAL_TIDE, Rarity.UNCOMMON, 3, 2, 5, Ability.POISON);
    addSpell(list, "Surge of Renewal", CardSet.ABYSSAL_TIDE, Rarity.UNCOMMON, SpellEffect.HEAL, 3, 1);
    addUpgrade(list, "Tideworn Emblem", CardSet.ABYSSAL_TIDE, Rarity.RARE, 4, 2, 3);
    addCreature(list, "Current Stalker", CardSet.ABYSSAL_TIDE, Rarity.RARE, 4, 4, 3, Ability.LIFESTEAL);
    addSpell(list, "Riptide Barrage", CardSet.ABYSSAL_TIDE, Rarity.RARE, SpellEffect.AREA_DAMAGE, 4, 1);
    addUpgrade(list, "Kraken's Harness", CardSet.ABYSSAL_TIDE, Rarity.EPIC, 6, 3, 4);

    // Astral Forge Set
    addCreature(list, "Stardust Initiate", CardSet.ASTRAL_FORGE, Rarity.COMMON, 1, 2, 1, Ability.RUSH);
    addSpell(list, "Comet Shard", CardSet.ASTRAL_FORGE, Rarity.COMMON, SpellEffect.CREATURE_DAMAGE, 2, 1);
    addCreature(list, "Orbiting Bulwark", CardSet.ASTRAL_FORGE, Rarity.COMMON, 2, 1, 5, Ability.TAUNT);
    addSpell(list, "Celestial Stitch", CardSet.ASTRAL_FORGE, Rarity.COMMON, SpellEffect.CREATURE_HEAL, 2, 1);
    addCreature(list, "Nova Hound", CardSet.ASTRAL_FORGE, Rarity.COMMON, 2, 3, 2, Ability.RUSH);
    addCreature(list, "Astral Smith", CardSet.ASTRAL_FORGE, Rarity.UNCOMMON, 3, 2, 4, Ability.LIFESTEAL);
    addSpell(list, "Meteor Shower", CardSet.ASTRAL_FORGE, Rarity.UNCOMMON, SpellEffect.AREA_DAMAGE, 3, 1);
    addCreature(list, "Starforged Sentinel", CardSet.ASTRAL_FORGE, Rarity.UNCOMMON, 3, 2, 5, Ability.TAUNT);
    addSpell(list, "Solar Lance", CardSet.ASTRAL_FORGE, Rarity.UNCOMMON, SpellEffect.CREATURE_DAMAGE, 3, 1);
    addCreature(list, "Nebula Stag", CardSet.ASTRAL_FORGE, Rarity.UNCOMMON, 4, 4, 4, Ability.RUSH);
    addSpell(list, "Starlight Mend", CardSet.ASTRAL_FORGE, Rarity.UNCOMMON, SpellEffect.CREATURE_HEAL, 3, 1);
    addCreature(list, "Gravity Warden", CardSet.ASTRAL_FORGE, Rarity.RARE, 4, 3, 7, Ability.TAUNT);
    addSpell(list, "Pulsar Strike", CardSet.ASTRAL_FORGE, Rarity.RARE, SpellEffect.DIRECT_DAMAGE, 4, 1);
    addCreature(list, "Comet Rider", CardSet.ASTRAL_FORGE, Rarity.RARE, 5, 5, 4, Ability.RUSH);
    addSpell(list, "Repair Constellation", CardSet.ASTRAL_FORGE, Rarity.RARE, SpellEffect.CREATURE_HEAL, 4, 1);
    addCreature(list, "Dark Matter Golem", CardSet.ASTRAL_FORGE, Rarity.RARE, 5, 3, 9, Ability.TAUNT);
    addSpell(list, "Supernova", CardSet.ASTRAL_FORGE, Rarity.RARE, SpellEffect.DIRECT_DAMAGE, 5, 1);
    addCreature(list, "Eclipse Drake", CardSet.ASTRAL_FORGE, Rarity.RARE, 5, 5, 5, Ability.LIFESTEAL);
    addCreature(list, "Astral Navigator", CardSet.ASTRAL_FORGE, Rarity.EPIC, 6, 4, 8, Ability.RUSH);
    addSpell(list, "Falling Stars", CardSet.ASTRAL_FORGE, Rarity.EPIC, SpellEffect.AREA_DAMAGE, 6, 1);
    addCreature(list, "Forgeheart Colossus", CardSet.ASTRAL_FORGE, Rarity.EPIC, 7, 6, 9, Ability.TAUNT, Ability.PIERCING);
    addSpell(list, "Galactic Renewal", CardSet.ASTRAL_FORGE, Rarity.EPIC, SpellEffect.HEAL, 6, 1);
    addCreature(list, "Void Miner", CardSet.ASTRAL_FORGE, Rarity.COMMON, 2, 2, 3, Ability.LIFESTEAL);
    addSpell(list, "Gravity Well", CardSet.ASTRAL_FORGE, Rarity.UNCOMMON, SpellEffect.CREATURE_DAMAGE, 4, 1);
    addCreature(list, "Starfire Phoenix", CardSet.ASTRAL_FORGE, Rarity.RARE, 6, 6, 5, Ability.RUSH);
    addSpell(list, "Astral Detonation", CardSet.ASTRAL_FORGE, Rarity.RARE, SpellEffect.CREATURE_DAMAGE, 6, 1);
    addSpell(list, "Heaven's Embrace", CardSet.ASTRAL_FORGE, Rarity.EPIC, SpellEffect.CREATURE_HEAL, 6, 1);
    addSpell(list, "Endless Constellation", CardSet.ASTRAL_FORGE, Rarity.EPIC, SpellEffect.AREA_DAMAGE, 7, 1);
    addCreature(
        list,
        "The Starforge",
        CardSet.ASTRAL_FORGE,
        Rarity.MYTHIC,
        9,
        9,
        9,
        Ability.TAUNT,
        Ability.LIFESTEAL,
        Ability.OVERWHELM);
    addSpell(list, "Birth of a Star", CardSet.ASTRAL_FORGE, Rarity.MYTHIC, SpellEffect.CREATURE_DAMAGE, 8, 1);
    addUpgrade(list, "Starlight Saber", CardSet.ASTRAL_FORGE, Rarity.COMMON, 1, 2, 1);
    addCreature(list, "Comet Skirmisher", CardSet.ASTRAL_FORGE, Rarity.COMMON, 2, 2, 2, Ability.POISON);
    addSpell(list, "Meteoric Flare", CardSet.ASTRAL_FORGE, Rarity.COMMON, SpellEffect.DIRECT_DAMAGE, 2, 1);
    addUpgrade(list, "Nebula Mantle", CardSet.ASTRAL_FORGE, Rarity.UNCOMMON, 2, 1, 2);
    addCreature(list, "Orbital Guardian", CardSet.ASTRAL_FORGE, Rarity.UNCOMMON, 3, 2, 5, Ability.POISON);
    addSpell(list, "Celestial Mending", CardSet.ASTRAL_FORGE, Rarity.UNCOMMON, SpellEffect.HEAL, 3, 1);
    addUpgrade(list, "Constellation Core", CardSet.ASTRAL_FORGE, Rarity.RARE, 4, 2, 3);
    addCreature(list, "Voidflame Adept", CardSet.ASTRAL_FORGE, Rarity.RARE, 4, 4, 3, Ability.PIERCING);
    addSpell(list, "Nova Pulse", CardSet.ASTRAL_FORGE, Rarity.RARE, SpellEffect.AREA_DAMAGE, 4, 1);
    addUpgrade(list, "Forged in Starlight", CardSet.ASTRAL_FORGE, Rarity.EPIC, 6, 3, 4);

    // Mana cost anchors each card's stat budget; stronger keywords trade away raw stats.
    for (int i = 0; i < list.size(); i++) {
      list.set(i, balanceCard(list.get(i)));
    }

    EnumMap<CardSet, Integer> setCounts = new EnumMap<>(CardSet.class);
    EnumMap<CardSet, Set<String>> gameplayProfiles = new EnumMap<>(CardSet.class);
    for (CardSet cardSet : CardSet.values()) {
      gameplayProfiles.put(cardSet, new HashSet<>());
    }
    Set<String> names = new HashSet<>();
    for (Card card : list) {
      if (!names.add(card.name))
        throw new IllegalStateException("Duplicate card name: " + card.name);
      String gameplayProfile =
          card.type
              + "|"
              + card.cost
              + "|"
              + card.attack
              + "|"
              + card.health
              + "|"
              + card.maxHealth
              + "|"
              + card.spellEffect
              + "|"
              + card.abilities;
      if (!gameplayProfiles.get(card.set).add(gameplayProfile)) {
        throw new IllegalStateException(
            "Duplicate gameplay profile in " + card.set + ": " + card.name);
      }
      setCounts.merge(card.set, 1, Integer::sum);
    }
    for (CardSet cardSet : CardSet.values()) {
      if (setCounts.getOrDefault(cardSet, 0) != 40) {
        throw new IllegalStateException(cardSet + " must contain exactly 40 cards.");
      }
    }
    return list;
  }

  private static Card balanceCard(Card card) {
    int attack = card.attack;
    int health = card.health;
    if (card.type == CardType.CREATURE) {
      double keywordCost = 0;
      for (Ability ability : card.abilities) {
        switch (ability) {
          case TAUNT:
            keywordCost += 1.0;
            break;
          case RUSH:
            keywordCost += 1.0;
            break;
          case LIFESTEAL:
            keywordCost += 1.5;
            break;
          case POISON:
            keywordCost += 2.0;
            break;
          case PIERCING:
            keywordCost += 1.5;
            break;
          case OVERWHELM:
            keywordCost += 2.5;
            break;
          default:
            break;
        }
      }
      int budget =
          Math.max(
              2,
              (int)
                  Math.round(card.cost * 2.0 + 1 + getRarityStatBonus(card.rarity) - keywordCost));
      int originalStats = Math.max(1, card.attack + card.health);
      attack =
          Math.max(
              1,
              Math.min(
                  budget - 1, (int) Math.round(budget * card.attack / (double) originalStats)));
      health = budget - attack;
    } else if (card.type == CardType.UPGRADE) {
      int budget = Math.max(2, card.cost + 1 + getRarityStatBonus(card.rarity));
      int originalStats = Math.max(2, card.attack + card.health);
      attack =
          Math.max(
              1,
              Math.min(
                  budget - 1, (int) Math.round(budget * card.attack / (double) originalStats)));
      health = budget - attack;
    } else {
      int rarityBonus = getRarityStatBonus(card.rarity);
      int amount;
      switch (card.spellEffect) {
        case AREA_DAMAGE:
          amount = Math.max(1, (card.cost + 1) / 2 + rarityBonus);
          attack = amount;
          health = 0;
          break;
        case HEAL:
          amount = Math.min(12, card.cost + 2 + rarityBonus);
          attack = 0;
          health = amount;
          break;
        case CREATURE_HEAL:
          amount = Math.min(12, card.cost + 2 + rarityBonus);
          attack = 0;
          health = amount;
          break;
        default:
          attack = card.cost + 1 + rarityBonus;
          health = 0;
          break;
      }
    }
    return new Card(
        card.name,
        card.type,
        card.set,
        card.spellEffect,
        card.rarity,
        card.cost,
        attack,
        health,
        card.abilities.toArray(new Ability[0]));
  }

  private static int getRarityStatBonus(Rarity rarity) {
    if (rarity == Rarity.MYTHIC) return 2;
    if (rarity == Rarity.EPIC) return 1;
    return 0;
  }

  private static void addCreature(
      CardList list,
      String name,
      CardSet set,
      Rarity rarity,
      int cost,
      int attack,
      int health,
      Ability... abilities) {
    list.add(
        new Card(
            name,
            CardType.CREATURE,
            set,
            SpellEffect.DIRECT_DAMAGE,
            rarity,
            cost,
            attack,
            health,
            abilities));
  }

  private static void addSpell(
      CardList list,
      String name,
      CardSet set,
      Rarity rarity,
      SpellEffect effect,
      int cost,
      int amount) {
    boolean heals = effect == SpellEffect.HEAL || effect == SpellEffect.CREATURE_HEAL;
    int attack = heals ? 0 : amount;
    int health = heals ? amount : 0;
    list.add(new Card(name, CardType.SPELL, set, effect, rarity, cost, attack, health));
  }

  private static void addUpgrade(
      CardList list, String name, CardSet set, Rarity rarity, int cost, int attack, int health) {
    list.add(
        new Card(
            name,
            CardType.UPGRADE,
            set,
            SpellEffect.CREATURE_UPGRADE,
            rarity,
            cost,
            attack,
            health));
  }

  static java.util.List<Integer> getSortedCardIndices(CardList catalog) {
    java.util.List<Integer> indices = new ArrayList<>();
    for (int i = 0; i < catalog.size(); i++) indices.add(i);
    indices.sort(
        Comparator.comparing((Integer index) -> catalog.get(index).rarity)
            .thenComparingInt(index -> catalog.get(index).cost)
            .thenComparing(index -> catalog.get(index).name, String.CASE_INSENSITIVE_ORDER));
    return indices;
  }

  static CardList buildDefaultDeck() {
    CardList catalog = getCardCatalog();
    CardList deck = new CardList();
    // 10 distinct cards x 4 copies each = 40 cards
    IntList starterIndices = new IntList();
    Collections.addAll(starterIndices, 0, 2, 3, 5, 7, 8, 9, 10, 30, 33);
    for (int i = 0; i < starterIndices.size(); i++) {
      int idx = starterIndices.getInt(i);
      for (int c = 0; c < MAX_COPIES; c++) {
        deck.add(catalog.get(idx).copy());
      }
    }
    return deck;
  }

  static CardList buildSetStarterDeck(CardSet cardSet) {
    CardList deck = new CardList();
    CardList selectedCards = new CardList();
    CardList upgrades = new CardList();
    for (Card card : getCardCatalog()) {
      if (card.set != cardSet) continue;
      if (card.type == CardType.UPGRADE) {
        if (upgrades.size() < 2) upgrades.add(card);
      } else if (selectedCards.size() < 8) {
        selectedCards.add(card);
      }
    }
    selectedCards.addAll(upgrades);
    for (Card card : selectedCards) {
      for (int copy = 0; copy < MAX_COPIES; copy++) deck.add(card.copy());
    }
    if (deck.size() != DECK_SIZE) {
      throw new IllegalStateException(cardSet + " does not have enough cards for a starter deck.");
    }
    return deck;
  }

  static CardList buildComDeck(Difficulty difficulty, Random random) {
    CardSet[] sets = CardSet.values();
    CardSet chosenSet = sets[Math.floorMod(random.nextInt(), sets.length)];
    if (difficulty == Difficulty.HARD && chosenSet == CardSet.CORE) return buildHardComDeck();
    return buildBalancedRandomDeck(random, chosenSet);
  }

  static CardList buildBalancedRandomDeck(Random random) {
    return buildBalancedRandomDeck(random, getCardCatalog(), null);
  }

  static CardList buildArenaDeck(Random random) {
    return buildArenaDeck(random, getCardCatalog());
  }

  private static CardList buildArenaDeck(Random random, CardList catalog) {
    int[] curveSlots = {15, 20, 15, 10};
    Map<String, Integer> copies = new HashMap<>();
    CardList deck = new CardList();
    int nonCreatureCount = 0;
    for (int curve = 0; curve < curveSlots.length; curve++) {
      for (int slot = 0; slot < curveSlots[curve]; slot++) {
        CardList candidates = new CardList();
        for (Card card : catalog) {
          if (costCurve(card.cost) != curve
              || copies.getOrDefault(card.name, 0) >= ARENA_MAX_COPIES
              || (card.type != CardType.CREATURE && nonCreatureCount >= 20)) continue;
          candidates.add(card);
        }
        if (candidates.isEmpty()) {
          for (Card card : catalog) {
            if (copies.getOrDefault(card.name, 0) < ARENA_MAX_COPIES
                && (card.type == CardType.CREATURE || nonCreatureCount < 20)) {
              candidates.add(card);
            }
          }
        }
        if (candidates.isEmpty()) {
          throw new IllegalStateException("Could not fill a balanced 60-card arena deck.");
        }
        candidates.sort((a, b) -> Double.compare(deckCardScore(b), deckCardScore(a)));
        int shortlistSize = Math.min(16, candidates.size());
        double totalWeight = 0;
        double[] weights = new double[shortlistSize];
        for (int i = 0; i < shortlistSize; i++) {
          Card candidate = candidates.get(i);
          double weight =
              (shortlistSize - i)
                  * (candidate.type == CardType.CREATURE
                      ? (nonCreatureCount > 16 ? 1.4 : 1.0)
                      : (nonCreatureCount < 12 ? 1.5 : 1.0));
          weights[i] = weight;
          totalWeight += weight;
        }
        double roll = random.nextDouble() * totalWeight;
        int chosenIndex = 0;
        while (chosenIndex < shortlistSize - 1 && roll >= weights[chosenIndex]) {
          roll -= weights[chosenIndex++];
        }
        Card chosen = candidates.get(chosenIndex);
        deck.add(chosen.copy());
        copies.merge(chosen.name, 1, Integer::sum);
        if (chosen.type != CardType.CREATURE) nonCreatureCount++;
      }
    }
    if (deck.size() != ARENA_DECK_SIZE) {
      throw new IllegalStateException("Arena decks must contain 60 cards.");
    }
    Collections.shuffle(deck, random);
    return deck;
  }

  static boolean isValidArenaDeck(CardList deck) {
    if (deck == null || deck.size() != ARENA_DECK_SIZE) return false;
    Map<String, Card> catalogCards = new HashMap<>();
    for (Card card : getCardCatalog()) catalogCards.put(card.name, card);
    Map<String, Integer> copies = new HashMap<>();
    for (Card card : deck) {
      Card catalogCard = catalogCards.get(card.name);
      if (catalogCard == null
          || card.type != catalogCard.type
          || card.set != catalogCard.set
          || card.spellEffect != catalogCard.spellEffect
          || card.rarity != catalogCard.rarity
          || card.cost != catalogCard.cost
          || card.attack != catalogCard.attack
          || card.health != catalogCard.health
          || card.maxHealth != catalogCard.maxHealth
          || !card.abilities.equals(catalogCard.abilities)
          || !card.attachedUpgrades.isEmpty()
          || card.canAttack
          || card.summonedThisTurn) {
        return false;
      }
      if (copies.merge(card.name, 1, Integer::sum) > ARENA_MAX_COPIES) return false;
    }
    return true;
  }

  private static CardList buildBalancedRandomDeck(Random random, CardSet onlySet) {
    return buildBalancedRandomDeck(random, getCardCatalog(), onlySet);
  }

  private CardList buildUnlockedBalancedRandomDeck(Random random) {
    CardList unlockedCatalog = new CardList();
    for (Card card : getCardCatalog()) {
      if (isCardSetUnlocked(card.set)) unlockedCatalog.add(card);
    }
    return buildBalancedRandomDeck(random, unlockedCatalog, null);
  }

  private CardList buildUnlockedArenaDeck(Random random) {
    CardList unlockedCatalog = new CardList();
    for (Card card : getCardCatalog()) {
      if (isCardSetUnlocked(card.set)) unlockedCatalog.add(card);
    }
    return buildArenaDeck(random, unlockedCatalog);
  }

  private static CardList buildBalancedRandomDeck(
      Random random, CardList catalog, CardSet onlySet) {
    int[] curveSlots = {10, 14, 10, 6};
    Map<String, Integer> copies = new HashMap<>();
    CardList deck = new CardList();
    int spellCount = 0;
    int creatureCount = 0;

    for (int curve = 0; curve < curveSlots.length; curve++) {
      for (int slot = 0; slot < curveSlots[curve]; slot++) {
        CardList candidates = new CardList();
        for (Card card : catalog) {
          if ((onlySet != null && card.set != onlySet) || costCurve(card.cost) != curve) continue;
          if (copies.getOrDefault(card.name, 0) >= 3) continue;
          if (card.type != CardType.CREATURE && spellCount >= 13) continue;
          if (card.type == CardType.CREATURE && creatureCount >= 34) continue;
          candidates.add(card);
        }
        if (candidates.isEmpty()) {
          for (Card card : catalog) {
            if ((onlySet != null && card.set != onlySet) || copies.getOrDefault(card.name, 0) >= 3)
              continue;
            if (card.type != CardType.CREATURE && spellCount >= 13) continue;
            if (card.type == CardType.CREATURE && creatureCount >= 34) continue;
            candidates.add(card);
          }
        }
        if (candidates.isEmpty())
          throw new IllegalStateException("Could not fill a balanced 40-card deck.");

        candidates.sort((a, b) -> Double.compare(deckCardScore(b), deckCardScore(a)));
        int shortlistSize = Math.min(12, candidates.size());
        double totalWeight = 0;
        double[] weights = new double[shortlistSize];
        for (int i = 0; i < shortlistSize; i++) {
          Card candidate = candidates.get(i);
          double weight =
              (shortlistSize - i)
                  * (candidate.type != CardType.CREATURE
                      ? (spellCount < 9 ? 1.5 : 1.0)
                      : (spellCount > 11 ? 1.4 : 1.0));
          weights[i] = weight;
          totalWeight += weight;
        }
        double roll = random.nextDouble() * totalWeight;
        int chosenIndex = 0;
        while (chosenIndex < shortlistSize - 1 && roll >= weights[chosenIndex]) {
          roll -= weights[chosenIndex++];
        }
        Card chosen = candidates.get(chosenIndex);
        deck.add(chosen.copy());
        copies.merge(chosen.name, 1, Integer::sum);
        if (chosen.type != CardType.CREATURE) spellCount++;
        else creatureCount++;
      }
    }
    if (deck.size() != DECK_SIZE)
      throw new IllegalStateException("Balanced deck must contain 40 cards.");
    Collections.shuffle(deck, random);
    return deck;
  }

  private static int costCurve(int cost) {
    if (cost <= 2) return 0;
    if (cost <= 4) return 1;
    if (cost <= 6) return 2;
    return 3;
  }

  private static double deckCardScore(Card card) {
    double score = 6.0 - card.cost * 0.18;
    if (card.type == CardType.CREATURE) {
      score += (card.attack + card.health) / (double) Math.max(2, card.cost + 1);
      if (card.hasAbility(Ability.TAUNT)) score += 1.6;
      if (card.hasAbility(Ability.RUSH)) score += 1.2;
      if (card.hasAbility(Ability.LIFESTEAL)) score += 1.0;
      if (card.hasAbility(Ability.POISON)) score += 1.3;
      if (card.hasAbility(Ability.PIERCING)) score += 1.2;
      if (card.hasAbility(Ability.OVERWHELM)) score += 2.0;
    } else if (card.type == CardType.UPGRADE) {
      score += (card.attack + card.health) / 3.0 + 1.0;
    } else if (card.spellEffect == SpellEffect.AREA_DAMAGE) {
      score += 2.2;
    } else if (card.spellEffect == SpellEffect.DIRECT_DAMAGE) {
      score += 1.8;
    } else {
      score += Math.min(2.0, card.health / 5.0);
    }
    if (card.rarity == Rarity.MYTHIC) score += 0.5;
    else if (card.rarity == Rarity.EPIC) score += 0.3;
    return score;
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
    } catch (IOException ignored) {
    }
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
    } catch (IOException ignored) {
    }
    return null;
  }

  // ==================== SYNTHESIZED SOUND EFFECTS ====================
  static class SoundFX {
    static void playTone(final double freq, final int durationMs, final double volume) {
      new Thread(
              () -> {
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
                } catch (Exception ignored) {
                }
              })
          .start();
    }

    static void playSummon() {
      playTone(440, 90, 0.35);
      playTone(554, 130, 0.35);
    }

    static void playSpell() {
      playTone(660, 80, 0.35);
      playTone(880, 140, 0.35);
    }

    static void playAttack() {
      playTone(160, 120, 0.45);
      playTone(110, 150, 0.45);
    }

    static void playDiscard() {
      playTone(320, 70, 0.30);
      playTone(640, 100, 0.30);
    }

    static void playTurn() {
      playTone(523, 100, 0.25);
    }

    static void playError() {
      playTone(140, 160, 0.35);
    }

    static void playWin() {
      playTone(523, 120, 0.4);
      playTone(659, 120, 0.4);
      playTone(784, 240, 0.4);
    }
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
      Color bg1 =
          card.type == CardType.CREATURE
              ? new Color(25, 38, 52)
              : card.type == CardType.UPGRADE ? new Color(26, 64, 54) : new Color(58, 24, 78);
      Color bg2 = card.cost >= 7 ? new Color(90, 60, 20) : new Color(15, 22, 30);
      g2.setPaint(new GradientPaint(0, 0, bg1, w, h, bg2));
      g2.fillRoundRect(6, 2, w - 12, h - 4, 8, 8);
      g2.setColor(card.cost >= 7 ? new Color(241, 196, 15, 160) : new Color(255, 255, 255, 55));
      g2.drawRoundRect(6, 2, w - 12, h - 4, 8, 8);
      if (card.cost >= 7) {
        g2.setColor(new Color(241, 196, 15, 45));
        g2.fillOval(cx - 22, cy - 18, 44, 36);
      }
      if (card.type == CardType.UPGRADE) {
        g2.setColor(new Color(46, 204, 113, 55));
        g2.fillOval(cx - 17, cy - 17, 34, 34);
        g2.setColor(new Color(241, 196, 15));
        g2.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.drawLine(cx - 11, cy + 10, cx + 8, cy - 9);
        g2.drawLine(cx - 14, cy + 8, cx - 7, cy + 15);
        g2.drawLine(cx + 5, cy - 12, cx + 12, cy - 5);
        g2.setStroke(new BasicStroke(2f));
        g2.drawOval(cx - 17, cy - 17, 34, 34);
      } else if (card.type == CardType.SPELL) {
        if (card.spellEffect == SpellEffect.AREA_DAMAGE) {
          g2.setColor(new Color(231, 76, 60, 110));
          g2.fillOval(cx - 16, cy - 16, 32, 32);
          g2.setColor(new Color(241, 196, 15, 210));
          g2.setStroke(new BasicStroke(2f));
          g2.drawOval(cx - 19, cy - 19, 38, 38);
          g2.drawOval(cx - 9, cy - 9, 18, 18);
        } else if (card.spellEffect == SpellEffect.DIRECT_DAMAGE) {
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
        switch (card.primaryAbility()) {
          case TAUNT:
            {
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
          case RUSH:
            {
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
          case LIFESTEAL:
            {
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
          case PIERCING:
            {
              g2.setColor(new Color(255, 145, 70));
              g2.fillOval(cx - 10, cy - 8, 15, 15);
              g2.fillOval(cx + 2, cy - 1, 7, 7);
              g2.setStroke(new BasicStroke(2.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
              g2.drawLine(cx - 15, cy + 10, cx - 5, cy + 10);
              g2.drawLine(cx - 12, cy + 14, cx + 1, cy + 14);
              break;
            }
          case OVERWHELM:
            {
              g2.setColor(new Color(187, 143, 206));
              g2.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
              g2.drawLine(cx - 13, cy + 10, cx + 11, cy - 10);
              g2.drawLine(cx + 2, cy - 10, cx + 11, cy - 10);
              g2.drawLine(cx + 11, cy - 10, cx + 11, cy - 1);
              g2.drawLine(cx - 13, cy - 10, cx + 11, cy + 10);
              break;
            }
          case POISON:
            {
              g2.setColor(new Color(46, 204, 113));
              g2.fillOval(cx - 10, cy - 5, 20, 18);
              Polygon tip = new Polygon();
              tip.addPoint(cx - 9, cy - 2);
              tip.addPoint(cx + 9, cy - 2);
              tip.addPoint(cx, cy - 15);
              g2.fill(tip);
              break;
            }
          default:
            {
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
    int hp;
    final int maxHp;
    int maxMana = 0;
    int mana = 0;
    int tempMana = 0;
    boolean mulliganUsed = false;
    CardList deck = new CardList();
    CardList fullDeck = new CardList();
    CardList hand = new CardList();
    CardList board = new CardList();
    CardList discard = new CardList();

    Player(String name, CardList customDeck) {
      this(name, customDeck, MAX_HP, DECK_SIZE);
    }

    Player(String name, CardList customDeck, int maxHp, int expectedDeckSize) {
      this.name = name;
      this.hp = maxHp;
      this.maxHp = maxHp;
      CardList source =
          customDeck != null && customDeck.size() == expectedDeckSize
              ? customDeck
              : expectedDeckSize == ARENA_DECK_SIZE
                  ? buildArenaDeck(new Random())
                  : buildDefaultDeck();
      for (Card c : source) {
        Card copy = c.copy();
        this.deck.add(copy);
        this.fullDeck.add(copy.copy());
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

    void mulligan(IntList selectedIndices) {
      if (mulliganUsed) return;
      mulliganUsed = true;
      boolean[] selected = new boolean[hand.size()];
      for (int i = 0; i < selectedIndices.size(); i++) {
        int idx = selectedIndices.getInt(i);
        if (idx >= 0 && idx < selected.length) selected[idx] = true;
      }
      CardList returnedCards = new CardList();
      for (int i = hand.size() - 1; i >= 0; i--) {
        if (selected[i]) returnedCards.add(hand.remove(i));
      }
      for (int i = 0; i < returnedCards.size(); i++) drawCard();
      deck.addAll(returnedCards);
      Collections.shuffle(deck);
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
        if (c.hasAbility(Ability.TAUNT)) return true;
      }
      return false;
    }
  }

  static class ArenaPlayerView {
    int playerIndex;
    String name;
    int hp;
    int mana;
    int maxMana;
    int deckSize;
    int handSize;
    int tempMana;
    int maxHp;
    boolean alive;
    CardList board = new CardList();
    CardList discard = new CardList();
    CardList fullDeck = new CardList();

    static ArenaPlayerView deserialize(String raw) {
      StringList fields = StringList.fromSplit(raw, ",");
      ArenaPlayerView view = new ArenaPlayerView();
      view.name =
          new String(Base64.getUrlDecoder().decode(fields.get(0)), StandardCharsets.UTF_8);
      view.hp = Integer.parseInt(fields.get(1));
      view.mana = Integer.parseInt(fields.get(2));
      view.maxMana = Integer.parseInt(fields.get(3));
      view.deckSize = Integer.parseInt(fields.get(4));
      view.handSize = Integer.parseInt(fields.get(5));
      view.tempMana = Integer.parseInt(fields.get(6));
      view.maxHp = Integer.parseInt(fields.get(7));
      view.playerIndex = Integer.parseInt(fields.get(8));
      view.alive = Boolean.parseBoolean(fields.get(9));
      return view;
    }
  }

  static class ArenaConnection {
    final Socket socket;
    final BufferedReader input;
    final PrintWriter output;
    final int playerIndex;

    ArenaConnection(Socket socket, BufferedReader input, PrintWriter output, int playerIndex) {
      this.socket = socket;
      this.input = input;
      this.output = output;
      this.playerIndex = playerIndex;
    }
  }

  static class GameEngine {
    Player p1, p2;
    final java.util.List<Player> players = new ArrayList<>();
    final boolean arena;
    int activeIdx = 0;
    int startingIdx;
    int turnNumber = 1;
    String lastLog =
        "Turn 1: Match started! Left-click to play, Right-click hand card to discard for +1 Temp"
            + " Mana.";
    String lastEvent = "START";
    StringList battleHistory = new StringList();

    GameEngine(String name1, CardList deck1, String name2, CardList deck2) {
      this(Arrays.asList(name1, name2), Arrays.asList(deck1, deck2), false);
    }

    GameEngine(StringList names, java.util.List<CardList> decks) {
      this(names, decks, true);
    }

    private GameEngine(
        java.util.List<String> names, java.util.List<CardList> decks, boolean arena) {
      if (names.size() < 2 || names.size() > MAX_ARENA_PLAYERS || names.size() != decks.size()) {
        throw new IllegalArgumentException("A match requires two to four players with one deck each.");
      }
      this.arena = arena;
      int maxHp = arena ? ARENA_MAX_HP : MAX_HP;
      int deckSize = arena ? ARENA_DECK_SIZE : DECK_SIZE;
      for (int i = 0; i < names.size(); i++) {
        players.add(new Player(names.get(i), decks.get(i), maxHp, deckSize));
      }
      p1 = players.get(0);
      p2 = players.get(1);
      activeIdx = new Random().nextInt(players.size());
      startingIdx = activeIdx;
      Player starter = active();
      starter.startTurn();
      starter.drawCard();
      recordLog(
          "Match started: "
              + String.join(" vs ", names)
              + " ("
              + maxHp
              + " HP, "
              + deckSize
              + "-Card Decks)");
      recordLog("Turn 1: " + starter.name + "'s turn.");
    }

    void recordLog(String entry) {
      lastLog = entry;
      battleHistory.add(entry);
      if (battleHistory.size() > 80) {
        battleHistory.remove(0);
      }
    }

    Player active() {
      return players.get(activeIdx);
    }

    Player opponent() {
      for (int offset = 1; offset < players.size(); offset++) {
        Player candidate = players.get((activeIdx + offset) % players.size());
        if (candidate.hp > 0) return candidate;
      }
      return players.get((activeIdx + 1) % players.size());
    }

    boolean isGameOver() {
      int survivors = 0;
      for (Player player : players) {
        if (player.hp > 0) survivors++;
      }
      return survivors <= 1;
    }

    String getWinner() {
      for (Player player : players) {
        if (player.hp > 0) return player.name;
      }
      return "Draw!";
    }

    synchronized boolean executeCommand(int playerIdx, String cmd) {
      if (arena) return executeArenaCommand(playerIdx, cmd);
      if (playerIdx != activeIdx || isGameOver()) return false;
      Player me = active();
      Player opp = opponent();
      StringList parts = StringList.fromSplit(cmd.trim(), " ");
      try {
        switch (parts.get(0)) {
          case "play":
            {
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
                c.canAttack = c.hasAbility(Ability.RUSH);
                me.board.add(c);
                recordLog(
                    me.name
                        + " summoned "
                        + c.name
                        + (!c.abilities.isEmpty() ? " (" + c.getKeywordText() + ")" : "")
                        + ".");
                lastEvent = "SUMMON";
              } else {
                int targetIdx = -1;
                Card targetCreature = null;
                if (c.spellEffect == SpellEffect.CREATURE_DAMAGE
                    || c.spellEffect == SpellEffect.CREATURE_HEAL
                    || c.spellEffect == SpellEffect.CREATURE_UPGRADE) {
                  if (parts.size() < 3) {
                    lastLog = c.name + " requires a creature target!";
                    lastEvent = "ERROR";
                    return false;
                  }
                  targetIdx = Integer.parseInt(parts.get(2));
                  CardList targetBoard =
                      c.spellEffect == SpellEffect.CREATURE_DAMAGE ? opp.board : me.board;
                  if (targetIdx < 0 || targetIdx >= targetBoard.size()) {
                    lastLog = "That creature is no longer a valid target!";
                    lastEvent = "ERROR";
                    return false;
                  }
                  targetCreature = targetBoard.get(targetIdx);
                  if (c.spellEffect == SpellEffect.CREATURE_HEAL
                      && targetCreature.health >= targetCreature.maxHealth) {
                    lastLog = targetCreature.name + " is already at full health!";
                    lastEvent = "ERROR";
                    return false;
                  }
                }
                me.spendMana(c.cost);
                me.hand.remove(idx);
                me.discard.add(c);
                if (c.spellEffect == SpellEffect.AREA_DAMAGE) {
                  int defeated = 0;
                  for (int target = opp.board.size() - 1; target >= 0; target--) {
                    Card creature = opp.board.get(target);
                    creature.health -= c.attack;
                    if (creature.health <= 0) {
                      opp.board.remove(target);
                      opp.discard.add(creature);
                      defeated++;
                    }
                  }
                  recordLog(
                      me.name
                          + " cast "
                          + c.name
                          + ", dealing "
                          + c.attack
                          + " damage to all enemy creatures"
                          + (defeated > 0 ? " (" + defeated + " destroyed)" : "")
                          + ".");
                } else if (c.spellEffect == SpellEffect.DIRECT_DAMAGE) {
                  opp.hp -= c.attack;
                  recordLog(
                      me.name
                          + " cast "
                          + c.name
                          + " dealing "
                          + c.attack
                          + " dmg to "
                          + opp.name
                          + ".");
                } else if (c.spellEffect == SpellEffect.CREATURE_DAMAGE) {
                  targetCreature.health -= c.attack;
                  boolean defeated = targetCreature.health <= 0;
                  if (defeated) {
                    opp.board.remove(targetIdx);
                    opp.discard.add(targetCreature);
                  }
                  recordLog(
                      me.name
                          + " cast "
                          + c.name
                          + " dealing "
                          + c.attack
                          + " damage to "
                          + targetCreature.name
                          + (defeated ? " and destroyed it." : "."));
                } else if (c.spellEffect == SpellEffect.CREATURE_HEAL) {
                  int healed = Math.min(c.health, targetCreature.maxHealth - targetCreature.health);
                  targetCreature.health += healed;
                  recordLog(
                      me.name
                          + " cast "
                          + c.name
                          + " restoring "
                          + healed
                          + " HP to "
                          + targetCreature.name
                          + ".");
                } else if (c.spellEffect == SpellEffect.CREATURE_UPGRADE) {
                  targetCreature.attack += c.attack;
                  targetCreature.maxHealth += c.health;
                  targetCreature.health += c.health;
                  targetCreature.attachedUpgrades.add(c.name);
                  recordLog(
                      me.name
                          + " equipped "
                          + c.name
                          + " to "
                          + targetCreature.name
                          + " (+" + c.attack + " ATK, +" + c.health + " HP).");
                } else {
                  me.hp = Math.min(MAX_HP, me.hp + c.health);
                  recordLog(me.name + " cast " + c.name + " restoring " + c.health + " HP.");
                }
                lastEvent = "SPELL";
              }
              return true;
            }
          case "discard":
            {
              int idx = Integer.parseInt(parts.get(1));
              if (idx < 0 || idx >= me.hand.size()) return false;
              Card burned = me.hand.remove(idx);
              me.discard.add(burned);
              me.tempMana++;
              recordLog(
                  me.name
                      + " discarded "
                      + burned.name
                      + " for +1 Temp Mana (Total: "
                      + me.totalMana()
                      + ").");
              lastEvent = "DISCARD";
              return true;
            }
          case "attack":
            {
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
                if (attacker.summonedThisTurn && attacker.hasAbility(Ability.RUSH)) {
                  lastLog = attacker.name + " has Rush and can only attack creatures this turn!";
                  lastEvent = "ERROR";
                  return false;
                }
                if (opp.hasTaunt() && !attacker.hasAbility(Ability.OVERWHELM)) {
                  lastLog = "A creature with TAUNT is blocking the enemy hero!";
                  lastEvent = "ERROR";
                  return false;
                }
                opp.hp -= attacker.attack;
                attacker.canAttack = false;
                String msg =
                    attacker.name + " hit " + opp.name + " for " + attacker.attack + " dmg";
                if (attacker.hasAbility(Ability.LIFESTEAL)) {
                  me.hp = Math.min(MAX_HP, me.hp + attacker.attack);
                  msg += " (Lifesteal +" + attacker.attack + " HP)";
                }
                recordLog(msg + ".");
                lastEvent = "ATTACK";
                return true;
              } else if (targetIdx >= 0 && targetIdx < opp.board.size()) {
                Card defender = opp.board.get(targetIdx);
                if (opp.hasTaunt()
                    && !attacker.hasAbility(Ability.OVERWHELM)
                    && !defender.hasAbility(Ability.TAUNT)) {
                  lastLog = "You must attack a creature with TAUNT first!";
                  lastEvent = "ERROR";
                  return false;
                }
                int excessDamage = Math.max(0, attacker.attack - defender.health);
                defender.health -= attacker.attack;
                attacker.health -= defender.attack;
                attacker.canAttack = false;
                String msg = attacker.name + " attacked " + defender.name;
                if (attacker.hasAbility(Ability.LIFESTEAL) && attacker.attack > 0) {
                  me.hp = Math.min(MAX_HP, me.hp + attacker.attack);
                  msg += " (Lifesteal +" + attacker.attack + " HP)";
                }
                if (attacker.hasAbility(Ability.POISON) && attacker.attack > 0) {
                  defender.health = 0;
                  msg += " (Poison)";
                }
                if (defender.hasAbility(Ability.POISON) && defender.attack > 0) {
                  attacker.health = 0;
                  msg += " (Defender Poison)";
                }
                if (attacker.hasAbility(Ability.PIERCING)
                    && defender.health <= 0
                    && excessDamage > 0) {
                  opp.hp -= excessDamage;
                  msg += " (Piercing: " + excessDamage + " damage to " + opp.name + ")";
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
          case "end":
            {
              me.tempMana = 0;
              activeIdx = 1 - activeIdx;
              if (activeIdx == startingIdx) turnNumber++;
              Player next = active();
              next.startTurn();
              String drawMsg = next.drawCard();
              recordLog("Turn " + turnNumber + ": " + me.name + " ended turn. " + drawMsg);
              lastEvent = "TURN";
              return true;
            }
        }
      } catch (Exception ignored) {
      }
      return false;
    }

    private boolean executeArenaCommand(int playerIdx, String cmd) {
      if (playerIdx != activeIdx
          || playerIdx < 0
          || playerIdx >= players.size()
          || isGameOver()
          || players.get(playerIdx).hp <= 0) return false;
      Player me = players.get(playerIdx);
      StringList parts = StringList.fromSplit(cmd.trim(), " ");
      if (parts.isEmpty()) return false;
      try {
        switch (parts.get(0)) {
          case "play":
            {
              if (parts.size() < 2) return false;
              int handIndex = Integer.parseInt(parts.get(1));
              if (handIndex < 0 || handIndex >= me.hand.size()) return false;
              Card card = me.hand.get(handIndex);
              if (card.cost > me.totalMana()) {
                lastLog = "Not enough Mana for " + card.name + "!";
                lastEvent = "ERROR";
                return false;
              }
              if (card.type == CardType.CREATURE) {
                if (me.board.size() >= MAX_BOARD) {
                  lastLog = "Your board is full (Max 6)!";
                  lastEvent = "ERROR";
                  return false;
                }
                me.spendMana(card.cost);
                me.hand.remove(handIndex);
                card.summonedThisTurn = true;
                card.canAttack = card.hasAbility(Ability.RUSH);
                me.board.add(card);
                recordLog(me.name + " summoned " + card.name + ".");
                lastEvent = "SUMMON";
                return true;
              }

              Player targetPlayer = null;
              Card targetCreature = null;
              int targetCreatureIndex = -1;
              if (card.spellEffect == SpellEffect.DIRECT_DAMAGE) {
                if (parts.size() < 3) return invalidArenaTarget(card.name);
                targetPlayer = arenaOpponentAt(Integer.parseInt(parts.get(2)), me);
                if (targetPlayer == null) return invalidArenaTarget(card.name);
              } else if (card.spellEffect == SpellEffect.CREATURE_DAMAGE) {
                if (parts.size() < 4) return invalidArenaTarget(card.name);
                targetPlayer = arenaOpponentAt(Integer.parseInt(parts.get(2)), me);
                targetCreatureIndex = Integer.parseInt(parts.get(3));
                if (targetPlayer == null
                    || targetCreatureIndex < 0
                    || targetCreatureIndex >= targetPlayer.board.size()) {
                  return invalidArenaTarget(card.name);
                }
                targetCreature = targetPlayer.board.get(targetCreatureIndex);
              } else if (card.spellEffect == SpellEffect.CREATURE_HEAL
                  || card.spellEffect == SpellEffect.CREATURE_UPGRADE) {
                if (parts.size() < 3) return invalidArenaTarget(card.name);
                targetCreatureIndex = Integer.parseInt(parts.get(2));
                if (targetCreatureIndex < 0 || targetCreatureIndex >= me.board.size()) {
                  return invalidArenaTarget(card.name);
                }
                targetCreature = me.board.get(targetCreatureIndex);
                if (card.spellEffect == SpellEffect.CREATURE_HEAL
                    && targetCreature.health >= targetCreature.maxHealth) {
                  lastLog = targetCreature.name + " is already at full health!";
                  lastEvent = "ERROR";
                  return false;
                }
              }

              me.spendMana(card.cost);
              me.hand.remove(handIndex);
              me.discard.add(card);
              if (card.spellEffect == SpellEffect.AREA_DAMAGE) {
                int defeated = 0;
                for (Player opponent : players) {
                  if (opponent == me || opponent.hp <= 0) continue;
                  for (int i = opponent.board.size() - 1; i >= 0; i--) {
                    Card creature = opponent.board.get(i);
                    creature.health -= card.attack;
                    if (creature.health <= 0) {
                      opponent.board.remove(i);
                      opponent.discard.add(creature);
                      defeated++;
                    }
                  }
                }
                recordLog(
                    me.name
                        + " cast "
                        + card.name
                        + ", dealing "
                        + card.attack
                        + " damage to all opponents' creatures"
                        + (defeated > 0 ? " (" + defeated + " destroyed)" : "")
                        + ".");
              } else if (card.spellEffect == SpellEffect.DIRECT_DAMAGE) {
                targetPlayer.hp -= card.attack;
                recordLog(
                    me.name
                        + " cast "
                        + card.name
                        + " dealing "
                        + card.attack
                        + " damage to "
                        + targetPlayer.name
                        + ".");
              } else if (card.spellEffect == SpellEffect.CREATURE_DAMAGE) {
                targetCreature.health -= card.attack;
                boolean defeated = targetCreature.health <= 0;
                if (defeated) {
                  targetPlayer.board.remove(targetCreatureIndex);
                  targetPlayer.discard.add(targetCreature);
                }
                recordLog(
                    me.name
                        + " cast "
                        + card.name
                        + " dealing "
                        + card.attack
                        + " damage to "
                        + targetCreature.name
                        + (defeated ? " and destroyed it." : "."));
              } else if (card.spellEffect == SpellEffect.CREATURE_HEAL) {
                int healed = Math.min(card.health, targetCreature.maxHealth - targetCreature.health);
                targetCreature.health += healed;
                recordLog(
                    me.name
                        + " cast "
                        + card.name
                        + " restoring "
                        + healed
                        + " HP to "
                        + targetCreature.name
                        + ".");
              } else if (card.spellEffect == SpellEffect.CREATURE_UPGRADE) {
                targetCreature.attack += card.attack;
                targetCreature.maxHealth += card.health;
                targetCreature.health += card.health;
                targetCreature.attachedUpgrades.add(card.name);
                recordLog(
                    me.name
                        + " equipped "
                        + card.name
                        + " to "
                        + targetCreature.name
                        + " (+"
                        + card.attack
                        + " ATK, +"
                        + card.health
                        + " HP).");
              } else {
                me.hp = Math.min(me.maxHp, me.hp + card.health);
                recordLog(me.name + " cast " + card.name + " restoring " + card.health + " HP.");
              }
              lastEvent = "SPELL";
              return true;
            }
          case "attack":
            {
              if (parts.size() < 4) return false;
              int attackerIndex = Integer.parseInt(parts.get(1));
              int targetPlayerIndex = Integer.parseInt(parts.get(2));
              int targetIndex = Integer.parseInt(parts.get(3));
              if (attackerIndex < 0 || attackerIndex >= me.board.size()) return false;
              Player targetPlayer = arenaOpponentAt(targetPlayerIndex, me);
              if (targetPlayer == null) return invalidArenaTarget("Attack");
              Card attacker = me.board.get(attackerIndex);
              if (!attacker.canAttack) {
                lastLog = attacker.name + " cannot attack right now.";
                lastEvent = "ERROR";
                return false;
              }
              if (targetIndex == -1) {
                if (attacker.summonedThisTurn && attacker.hasAbility(Ability.RUSH)) {
                  lastLog = attacker.name + " has Rush and can only attack creatures this turn!";
                  lastEvent = "ERROR";
                  return false;
                }
                if (targetPlayer.hasTaunt() && !attacker.hasAbility(Ability.OVERWHELM)) {
                  lastLog = targetPlayer.name + " has a creature with TAUNT!";
                  lastEvent = "ERROR";
                  return false;
                }
                targetPlayer.hp -= attacker.attack;
                attacker.canAttack = false;
                String msg =
                    attacker.name
                        + " hit "
                        + targetPlayer.name
                        + " for "
                        + attacker.attack
                        + " damage";
                if (attacker.hasAbility(Ability.LIFESTEAL)) {
                  me.hp = Math.min(me.maxHp, me.hp + attacker.attack);
                  msg += " (Lifesteal +" + attacker.attack + " HP)";
                }
                recordLog(msg + ".");
                lastEvent = "ATTACK";
                return true;
              }
              if (targetIndex < 0 || targetIndex >= targetPlayer.board.size()) return false;
              Card defender = targetPlayer.board.get(targetIndex);
              if (targetPlayer.hasTaunt()
                  && !attacker.hasAbility(Ability.OVERWHELM)
                  && !defender.hasAbility(Ability.TAUNT)) {
                lastLog = "You must attack a creature with TAUNT first!";
                lastEvent = "ERROR";
                return false;
              }
              int excessDamage = Math.max(0, attacker.attack - defender.health);
              defender.health -= attacker.attack;
              attacker.health -= defender.attack;
              attacker.canAttack = false;
              String msg = attacker.name + " attacked " + defender.name;
              if (attacker.hasAbility(Ability.LIFESTEAL) && attacker.attack > 0) {
                me.hp = Math.min(me.maxHp, me.hp + attacker.attack);
                msg += " (Lifesteal +" + attacker.attack + " HP)";
              }
              if (attacker.hasAbility(Ability.POISON) && attacker.attack > 0) {
                defender.health = 0;
                msg += " (Poison)";
              }
              if (defender.hasAbility(Ability.POISON) && defender.attack > 0) {
                attacker.health = 0;
                msg += " (Defender Poison)";
              }
              if (attacker.hasAbility(Ability.PIERCING)
                  && defender.health <= 0
                  && excessDamage > 0) {
                targetPlayer.hp -= excessDamage;
                msg += " (Piercing: " + excessDamage + " damage to " + targetPlayer.name + ")";
              }
              if (defender.health <= 0) {
                targetPlayer.board.remove(targetIndex);
                targetPlayer.discard.add(defender);
                msg += " - " + defender.name + " died";
              }
              if (attacker.health <= 0) {
                me.board.remove(attackerIndex);
                me.discard.add(attacker);
                msg += " - " + attacker.name + " died";
              }
              recordLog(msg + ".");
              lastEvent = "ATTACK";
              return true;
            }
          case "discard":
            {
              if (parts.size() < 2) return false;
              int index = Integer.parseInt(parts.get(1));
              if (index < 0 || index >= me.hand.size()) return false;
              Card discarded = me.hand.remove(index);
              me.discard.add(discarded);
              me.tempMana++;
              recordLog(me.name + " discarded " + discarded.name + " for +1 Temp Mana.");
              lastEvent = "DISCARD";
              return true;
            }
          case "end":
            {
              me.tempMana = 0;
              int previousIndex = activeIdx;
              activeIdx = nextLivingPlayerIndex(activeIdx);
              if (activeIdx <= previousIndex) turnNumber++;
              Player next = active();
              next.startTurn();
              String drawMsg = next.drawCard();
              recordLog("Turn " + turnNumber + ": " + me.name + " ended turn. " + drawMsg);
              lastEvent = "TURN";
              return true;
            }
          default:
            return false;
        }
      } catch (NumberFormatException e) {
        lastLog = "Invalid arena action.";
        lastEvent = "ERROR";
        return false;
      }
    }

    private boolean invalidArenaTarget(String cardName) {
      lastLog = cardName + " requires a valid living opponent or creature target!";
      lastEvent = "ERROR";
      return false;
    }

    private Player arenaOpponentAt(int index, Player caster) {
      if (index < 0 || index >= players.size()) return null;
      Player target = players.get(index);
      return target != caster && target.hp > 0 ? target : null;
    }

    private int nextLivingPlayerIndex(int fromIndex) {
      for (int offset = 1; offset <= players.size(); offset++) {
        int candidate = (fromIndex + offset) % players.size();
        if (players.get(candidate).hp > 0) return candidate;
      }
      return fromIndex;
    }

    String serializeState(int viewerIdx) {
      if (arena) return serializeArenaState(viewerIdx);
      Player me = viewerIdx == 0 ? p1 : p2;
      Player opp = viewerIdx == 0 ? p2 : p1;
      StringBuilder sb = new StringBuilder();
      sb.append(activeIdx == viewerIdx).append("#");
      sb.append(isGameOver()).append("#");
      sb.append(getWinner()).append("#");
      sb.append(lastLog.replace("#", "/")).append("#");
      sb.append(lastEvent).append("#");
      sb.append(me.name)
          .append(",")
          .append(me.hp)
          .append(",")
          .append(me.mana)
          .append(",")
          .append(me.maxMana)
          .append(",")
          .append(me.deck.size())
          .append(",")
          .append(me.tempMana)
          .append("#");
      sb.append(opp.name)
          .append(",")
          .append(opp.hp)
          .append(",")
          .append(opp.mana)
          .append(",")
          .append(opp.maxMana)
          .append(",")
          .append(opp.deck.size())
          .append(",")
          .append(opp.hand.size())
          .append(",")
          .append(opp.tempMana)
          .append("#");
      sb.append(encodeList(me.hand)).append("#");
      sb.append(encodeList(me.board)).append("#");
      sb.append(encodeList(opp.board)).append("#");
      sb.append(encodeHistory());
      sb.append("#").append(encodeList(me.discard));
      sb.append("#").append(encodeList(opp.discard));
      sb.append("#").append(encodeList(me.fullDeck));
      sb.append("#").append(encodeList(opp.fullDeck));
      return sb.toString();
    }

    private String serializeArenaState(int viewerIdx) {
      Player me = players.get(viewerIdx);
      java.util.List<Player> opponents = new ArrayList<>();
      for (int i = 0; i < players.size(); i++) {
        if (i != viewerIdx) opponents.add(players.get(i));
      }
      StringBuilder sb = new StringBuilder();
      sb.append(activeIdx == viewerIdx).append("#");
      sb.append(isGameOver()).append("#");
      sb.append(
              Base64.getUrlEncoder()
                  .withoutPadding()
                  .encodeToString(getWinner().getBytes(StandardCharsets.UTF_8)))
          .append("#");
      sb.append(lastLog.replace("#", "/")).append("#");
      sb.append(lastEvent).append("#");
      sb.append(serializeArenaPlayer(me, viewerIdx)).append("#");
      sb.append("NONE").append("#");
      sb.append(encodeList(me.hand)).append("#");
      sb.append(encodeList(me.board)).append("#");
      for (int i = 0; i < opponents.size(); i++) {
        if (i > 0) sb.append("!");
        sb.append(serializeArenaPlayer(opponents.get(i), players.indexOf(opponents.get(i))));
      }
      sb.append("#");
      for (int i = 0; i < opponents.size(); i++) {
        if (i > 0) sb.append("!");
        sb.append(encodeList(opponents.get(i).board));
      }
      sb.append("#").append(encodeHistory());
      sb.append("#").append(encodeList(me.discard)).append("#");
      for (int i = 0; i < opponents.size(); i++) {
        if (i > 0) sb.append("!");
        sb.append(encodeList(opponents.get(i).discard));
      }
      sb.append("#").append(encodeList(me.fullDeck)).append("#");
      for (int i = 0; i < opponents.size(); i++) {
        if (i > 0) sb.append("!");
        sb.append(encodeList(opponents.get(i).fullDeck));
      }
      sb.append("#ARENA#").append(viewerIdx).append("#").append(activeIdx);
      return sb.toString();
    }

    private String serializeArenaPlayer(Player player, int playerIndex) {
      return Base64.getUrlEncoder()
              .withoutPadding()
              .encodeToString(player.name.getBytes(StandardCharsets.UTF_8))
          + ","
          + player.hp
          + ","
          + player.mana
          + ","
          + player.maxMana
          + ","
          + player.deck.size()
          + ","
          + player.hand.size()
          + ","
          + player.tempMana
          + ","
          + player.maxHp
          + ","
          + playerIndex
          + ","
          + (player.hp > 0);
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
  enum Mode {
    VS_COM,
    ARENA_COM,
    LOCAL_2P,
    ONLINE_HOST,
    ONLINE_CLIENT,
    ARENA_ONLINE_HOST,
    ARENA_ONLINE_CLIENT,
    STORY
  }

  private Mode currentMode;
  private Difficulty comDifficulty = Difficulty.NORMAL;
  private GameEngine engine;
  private int selectedAttackerIdx = -1;
  private boolean gameOverShown = false;
  private boolean isProcessingInput = false;
  private boolean mulliganPending = false;
  private boolean mulliganWaiting = false;
  private int mulliganPlayerIdx = 0;
  private IntList selectedMulliganIndices = new IntList();
  private String pendingMulliganStateData;
  private java.util.concurrent.CountDownLatch onlineHostMulliganLatch;
  private final java.util.List<ArenaConnection> arenaConnections =
      Collections.synchronizedList(new ArrayList<>());
  private volatile boolean arenaLobbyStartRequested;
  private volatile boolean arenaLobbyCancelled;
  private volatile boolean arenaClientConnectionExpected;
  private JDialog arenaLobbyDialog;
  private JLabel arenaLobbyStatusLabel;
  private JButton arenaLobbyStartButton;
  private boolean arenaMatch;
  private java.util.List<ArenaPlayerView> arenaOpponents = new ArrayList<>();
  private CardList visibleArenaMyBoard = new CardList();
  private String savedP1Name = "Player 1";
  private String savedP2Name = "Player 2";
  private CardList savedP1Deck;
  private CardList savedP2Deck;
  private StringList savedArenaNames = new StringList();
  private java.util.List<CardList> savedArenaDecks = new ArrayList<>();
  private CardList visibleMyFullDeck = new CardList();
  private CardList visibleOppFullDeck = new CardList();
  private String visibleMyDeckOwner = "YOU";
  private String visibleOppDeckOwner = "OPPONENT";
  private JDialog deckListsDialog;
  private final AccountClient accountClient = new AccountClient();
  private AccountClient.Profile accountProfile;
  private JLabel accountStatusLabel;
  private JLabel accountProgressLabel;
  private JDialog keywordReferenceDialog;
  private ServerSocket serverSocket;
  private Socket clientSocket;
  private PrintWriter netOut;
  private BufferedReader netIn;
  private int storyChapter = 1;
  private int storyUnlockedChapter =
      Math.min(
          STORY_BATTLES.length + 1,
          Math.max(1, STORY_PREFERENCES.getInt("storyUnlockedChapter", 1)));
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
  private JButton viewDecksBtn = new JButton("VIEW DECKS");
  private JPanel actionControlsPanel = new JPanel(new CardLayout());
  private JPanel mulliganControls = new JPanel(new GridLayout(1, 2, 10, 0));
  private JPanel mulliganWaitingControls = new JPanel(new BorderLayout());
  private JLabel mulliganWaitingLabel =
      new JLabel("Waiting for the other player...", SwingConstants.CENTER);
  private JButton redrawSelectedBtn = new JButton("REDRAW SELECTED");
  private JButton keepOpeningHandBtn = new JButton("KEEP HAND");
  // Theme Colors
  private final Color BG_DARK = new Color(20, 24, 34);
  private final Color BOARD_BG = new Color(32, 38, 52);
  private final Color CARD_CREATURE = new Color(46, 66, 86);
  private final Color CARD_SPELL = new Color(96, 46, 118);
  private final Color CARD_UPGRADE = new Color(39, 104, 91);
  private static final Color GOLD = new Color(241, 196, 15);

  private boolean isCardSetUnlocked(CardSet cardSet) {
    if (cardSet == CardSet.ABYSSAL_TIDE) return storyUnlockedChapter > 12;
    if (cardSet == CardSet.ASTRAL_FORGE) return storyUnlockedChapter > 15;
    return true;
  }

  private boolean containsLockedCardSet(CardList deck) {
    if (deck == null) return false;
    for (Card card : deck) {
      if (!isCardSetUnlocked(card.set)) return true;
    }
    return false;
  }

  private CardList currentOrStarterDeck(CardList deck) {
    if (deck != null && deck.size() == DECK_SIZE && !containsLockedCardSet(deck)) return deck;
    if (containsLockedCardSet(deck)) {
      JOptionPane.showMessageDialog(
          this,
          "This deck contains a locked card set. Defeat its Story Mode boss before using those cards.",
          "Locked Card Set",
          JOptionPane.INFORMATION_MESSAGE);
    }
    return buildDefaultDeck();
  }

  private void saveStoryProgress() {
    try {
      accountClient.saveStoryProgress(storyUnlockedChapter);
    } catch (Exception e) {
      JOptionPane.showMessageDialog(
          this,
          "Story progress could not be saved to your account: " + e.getMessage(),
          "Account Progress Save Failed",
          JOptionPane.ERROR_MESSAGE);
      return;
    }
    STORY_PREFERENCES.remove("storyUnlockedChapter");
    flushStoryPreferences();
    try {
      accountProfile = accountClient.loadProfile();
      storyUnlockedChapter =
          Math.max(storyUnlockedChapter, accountProfile.storyUnlockedChapter);
      updateAccountDisplay();
    } catch (Exception e) {
      JOptionPane.showMessageDialog(
          this,
          "Story progress was saved to your account, but the account profile could not be refreshed: "
              + e.getMessage(),
          "Account Refresh Failed",
          JOptionPane.ERROR_MESSAGE);
    }
  }

  private void syncStoryProgressWithAccount() {
    int savedLocalProgress =
        Math.max(1, STORY_PREFERENCES.getInt("storyUnlockedChapter", 1));
    storyUnlockedChapter =
        Math.max(savedLocalProgress, accountProfile.storyUnlockedChapter);
    boolean accountProgressSaved = true;
    if (storyUnlockedChapter > accountProfile.storyUnlockedChapter) {
      try {
        accountClient.saveStoryProgress(storyUnlockedChapter);
        accountProfile = accountClient.loadProfile();
      } catch (Exception e) {
        accountProgressSaved = false;
        JOptionPane.showMessageDialog(
            this,
            "Could not sync this device's story progress to your account: " + e.getMessage(),
            "Account Progress Sync Failed",
            JOptionPane.ERROR_MESSAGE);
      }
    }
    if (accountProgressSaved) {
      STORY_PREFERENCES.remove("storyUnlockedChapter");
      flushStoryPreferences();
    }
  }

  private void flushStoryPreferences() {
    try {
      STORY_PREFERENCES.flush();
    } catch (java.util.prefs.BackingStoreException e) {
      JOptionPane.showMessageDialog(
          this,
          "Local story progress could not be updated: " + e.getMessage(),
          "Progress Update Failed",
          JOptionPane.ERROR_MESSAGE);
    }
  }

  public ChronoClash() {
    int localAccountPort = accountClient.embeddedLocalServerPort();
    if (localAccountPort != -1) {
      try {
        AccountServer.ensureLocalServer(localAccountPort);
      } catch (IOException e) {
        JOptionPane.showMessageDialog(
            null,
            "Could not start the local account service: "
                + e.getMessage()
                + "\nCheck that the configured account port is available.",
            "Account Service Error",
            JOptionPane.ERROR_MESSAGE);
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
    JLabel loreLbl =
        new JLabel(
            "<html><div style='text-align:center;'>Across fractured worlds, time's last guardians"
                + " clash over the shards of history.<br>Every battle reshapes the timeline. Choose"
                + " your path—and decide what survives.</div></html>",
            SwingConstants.CENTER);
    loreLbl.setFont(new Font("SansSerif", Font.ITALIC, 14));
    loreLbl.setForeground(new Color(220, 220, 225));
    titleBox.add(titleLbl);
    titleBox.add(loreLbl);
    JPanel accountPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 0));
    accountPanel.setOpaque(false);
    accountStatusLabel = new JLabel("Not signed in");
    accountStatusLabel.setForeground(Color.WHITE);
    accountProgressLabel = new JLabel("");
    accountProgressLabel.setForeground(new Color(174, 214, 241));
    JButton signOutButton = makeHomeButton("SIGN OUT", new Color(100, 105, 115));
    signOutButton.addActionListener(
        e -> {
          accountClient.logout();
          accountProfile = null;
          authenticateUser();
        });
    accountPanel.add(accountStatusLabel);
    accountPanel.add(accountProgressLabel);
    accountPanel.add(signOutButton);
    titleBox.add(accountPanel);
    JPanel homeInfoPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 0));
    homeInfoPanel.setOpaque(false);
    JLabel versionLabel = new JLabel("Version " + VERSION);
    versionLabel.setForeground(Color.LIGHT_GRAY);
    JButton catalogButton = makeHomeButton("CARD CATALOG", new Color(41, 128, 185));
    catalogButton.setFont(new Font("SansSerif", Font.BOLD, 12));
    catalogButton.addActionListener(e -> showCardCatalog());
    JButton keywordGuideButton = makeHomeButton("KEYWORD GUIDE", new Color(52, 73, 94));
    keywordGuideButton.setFont(new Font("SansSerif", Font.BOLD, 12));
    keywordGuideButton.addActionListener(e -> showKeywordReference());
    homeInfoPanel.add(versionLabel);
    homeInfoPanel.add(catalogButton);
    homeInfoPanel.add(keywordGuideButton);
    titleBox.add(homeInfoPanel);
    home.add(titleBox, BorderLayout.NORTH);
    // Center Mode Selection Grid
    JPanel centerWrap = new JPanel(new GridBagLayout());
    centerWrap.setOpaque(false);
    JPanel btnStack = new JPanel(new GridLayout(9, 1, 0, 8));
    btnStack.setOpaque(false);
    btnStack.setPreferredSize(new Dimension(460, 470));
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
    JButton arenaComBtn = makeHomeButton("ARENA MODE (VS 2-3 CPUs)", new Color(39, 130, 96));
    arenaComBtn.addActionListener(e -> launchArenaVsCom());
    JButton arenaHostBtn = makeHomeButton("ONLINE ARENA - HOST", new Color(142, 68, 173));
    arenaHostBtn.addActionListener(e -> launchArenaOnlineHost());
    JButton arenaJoinBtn = makeHomeButton("ONLINE ARENA - JOIN", new Color(211, 84, 0));
    arenaJoinBtn.addActionListener(e -> launchArenaOnlineJoin());
    JButton deckBtn = makeHomeButton("CUSTOM DECK BUILDER (40 CARDS)", new Color(52, 73, 94));
    deckBtn.addActionListener(
        e -> {
          savedP1Deck = openDeckBuilderDialog(savedP1Name, savedP1Deck, true);
        });
    btnStack.add(vsComBtn);
    btnStack.add(storyBtn);
    btnStack.add(local2pBtn);
    btnStack.add(hostBtn);
    btnStack.add(joinBtn);
    btnStack.add(arenaComBtn);
    btnStack.add(arenaHostBtn);
    btnStack.add(arenaJoinBtn);
    btnStack.add(deckBtn);
    centerWrap.add(btnStack);
    home.add(centerWrap, BorderLayout.CENTER);
    return home;
  }

  private void showCardCatalog() {
    JDialog dialog = new JDialog(this, "ChronoClash Card Catalog", true);
    dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
    dialog.setSize(1000, 680);
    dialog.setLocationRelativeTo(this);
    dialog.getContentPane().setBackground(BG_DARK);
    dialog.setLayout(new BorderLayout(10, 10));

    JPanel filters = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 10));
    filters.setBackground(BG_DARK);
    JLabel searchLabel = new JLabel("Search cards or keywords:");
    searchLabel.setForeground(Color.WHITE);
    JTextField searchField = new JTextField(24);
    JComboBox<String> setFilter = new JComboBox<>();
    setFilter.addItem("All Sets");
    for (CardSet cardSet : CardSet.values()) {
      setFilter.addItem(
          cardSet.toString().replace('_', ' ')
              + (isCardSetUnlocked(cardSet) ? "" : " (LOCKED)"));
    }
    JLabel resultCount = new JLabel();
    resultCount.setForeground(new Color(174, 214, 241));
    JLabel setLabel = new JLabel("Set:");
    setLabel.setForeground(Color.WHITE);
    filters.add(searchLabel);
    filters.add(searchField);
    filters.add(setLabel);
    filters.add(setFilter);
    filters.add(resultCount);
    dialog.add(filters, BorderLayout.NORTH);

    DefaultListModel<Card> cardModel = new DefaultListModel<>();
    JList<Card> cardList = new JList<>(cardModel);
    cardList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
    cardList.setBackground(BOARD_BG);
    cardList.setCellRenderer(
        new DefaultListCellRenderer() {
          @Override
          public Component getListCellRendererComponent(
              JList<?> list, Object value, int index, boolean selected, boolean cellHasFocus) {
            JLabel label =
                (JLabel)
                    super.getListCellRendererComponent(list, value, index, selected, cellHasFocus);
            Card card = (Card) value;
            String statLine =
                card.type == CardType.CREATURE
                    ? "ATK/HP "
                        + card.attack
                        + "/"
                        + card.health
                        + (card.abilities.isEmpty() ? "" : " | " + card.getKeywordText())
                    : card.type == CardType.UPGRADE
                        ? card.getSpellDescription()
                    : card.spellEffect == SpellEffect.AREA_DAMAGE
                        ? "AOE " + card.attack + " dmg"
                        : card.getSpellDescription();
            label.setText(
                card.cost
                    + " mana  |  "
                    + card.name
                    + "  |  "
                    + statLine
                    + "  |  "
                    + card.set.toString().replace('_', ' '));
            label.setBorder(new EmptyBorder(7, 9, 7, 9));
            label.setOpaque(true);
            if (!selected) {
              label.setBackground(
                  card.type == CardType.CREATURE
                      ? CARD_CREATURE
                      : card.type == CardType.UPGRADE ? CARD_UPGRADE : CARD_SPELL);
              label.setForeground(Color.WHITE);
            }
            return label;
          }
        });
    JScrollPane listScroll = new JScrollPane(cardList);
    listScroll.getVerticalScrollBar().setUnitIncrement(16);

    JPanel detailContent = new JPanel();
    detailContent.setLayout(new BoxLayout(detailContent, BoxLayout.Y_AXIS));
    detailContent.setBackground(BOARD_BG);
    JLabel detailPrompt =
        new JLabel("Click a card row to view its card and details.", SwingConstants.CENTER);
    detailPrompt.setForeground(Color.WHITE);
    detailPrompt.setAlignmentX(Component.CENTER_ALIGNMENT);
    detailContent.add(Box.createVerticalGlue());
    detailContent.add(detailPrompt);
    detailContent.add(Box.createVerticalGlue());
    JScrollPane detailScroll = new JScrollPane(detailContent);
    detailScroll.getVerticalScrollBar().setUnitIncrement(16);
    JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, listScroll, detailScroll);
    splitPane.setResizeWeight(0.58);
    splitPane.setBorder(null);
    dialog.add(splitPane, BorderLayout.CENTER);

    Runnable showSelectedCard =
        () -> {
          Card selected = cardList.getSelectedValue();
          if (selected == null) return;
          detailContent.removeAll();
          detailContent.setLayout(new BoxLayout(detailContent, BoxLayout.Y_AXIS));

          JPanel preview = new JPanel(new FlowLayout(FlowLayout.CENTER));
          preview.setOpaque(false);
          preview.setBorder(new EmptyBorder(14, 0, 10, 0));
          preview.add(
              createCardComponent(
                  selected, false, false, false, false, "Card catalog preview.", null, null));
          detailContent.add(preview);

          String description =
              selected.name
                  + "\n"
                  + selected.cost
                  + " mana  |  "
                  + selected.rarity
                  + "  |  "
                  + selected.set
                  + "\n\n";
          if (selected.type == CardType.CREATURE) {
            description +=
                "CREATURE  |  ATK " + selected.attack + "  |  HP " + selected.health + "\n\n";
            if (selected.abilities.isEmpty()) {
              description += "No special keyword.";
            } else {
              for (Ability ability : selected.abilities) {
                description += getAbilityDefinition(ability) + "\n\n";
              }
            }
          } else if (selected.type == CardType.UPGRADE) {
            description += "UPGRADE  |  " + selected.getSpellDescription();
          } else {
            description +=
                (selected.spellEffect == SpellEffect.AREA_DAMAGE
                        ? "AREA SPELL"
                        : selected.spellEffect == SpellEffect.CREATURE_DAMAGE
                                || selected.spellEffect == SpellEffect.CREATURE_HEAL
                            ? "TARGETED SPELL"
                            : "SPELL")
                    + "\n\n"
                    + selected.getSpellDescription();
          }
          JTextArea descriptionArea = new JTextArea(description);
          descriptionArea.setEditable(false);
          descriptionArea.setLineWrap(true);
          descriptionArea.setWrapStyleWord(true);
          descriptionArea.setFont(new Font("SansSerif", Font.PLAIN, 14));
          descriptionArea.setForeground(Color.WHITE);
          descriptionArea.setBackground(BOARD_BG);
          descriptionArea.setBorder(new EmptyBorder(10, 16, 16, 16));
          descriptionArea.setAlignmentX(Component.CENTER_ALIGNMENT);
          detailContent.add(descriptionArea);
          detailContent.revalidate();
          detailContent.repaint();
        };
    cardList.addMouseListener(
        new MouseAdapter() {
          @Override
          public void mouseClicked(MouseEvent event) {
            int index = cardList.locationToIndex(event.getPoint());
            if (index >= 0 && cardList.getCellBounds(index, index).contains(event.getPoint())) {
              cardList.setSelectedIndex(index);
              showSelectedCard.run();
            }
          }
        });

    java.util.List<Card> catalog = new ArrayList<>(getCardCatalog());
    catalog.sort(
        Comparator.comparing((Card card) -> card.set)
            .thenComparingInt(card -> card.cost)
            .thenComparing(card -> card.name, String.CASE_INSENSITIVE_ORDER));
    Runnable refreshCards =
        () -> {
          String query = searchField.getText().trim().toLowerCase(Locale.ROOT);
          String selectedSet = (String) setFilter.getSelectedItem();
          cardModel.clear();
          cardList.clearSelection();
          detailContent.removeAll();
          JLabel prompt = new JLabel("", SwingConstants.CENTER);
          prompt.setForeground(Color.WHITE);
          prompt.setAlignmentX(Component.CENTER_ALIGNMENT);
          detailContent.add(Box.createVerticalGlue());
          detailContent.add(prompt);
          detailContent.add(Box.createVerticalGlue());
          for (Card card : catalog) {
            if (!isCardSetUnlocked(card.set)) continue;
            if (selectedSet != null
                && !selectedSet.equals("All Sets")
                && !selectedSet.startsWith(card.set.toString().replace('_', ' '))) {
              continue;
            }
            StringBuilder searchable =
                new StringBuilder(card.name)
                    .append(' ')
                    .append(card.set)
                    .append(' ')
                    .append(card.type)
                    .append(' ')
                    .append(card.cost)
                    .append(' ')
                    .append(card.attack)
                    .append(' ')
                    .append(card.health)
                    .append(' ')
                    .append(card.rarity)
                    .append(' ')
                    .append(card.getKeywordText())
                    .append(' ')
                    .append(card.getSpellDescription());
            for (Ability ability : card.abilities) {
              searchable.append(' ').append(getAbilityDefinition(ability));
            }
            if (searchable.toString().toLowerCase(Locale.ROOT).contains(query)) {
              cardModel.addElement(card);
            }
          }
          resultCount.setText(cardModel.size() + " cards");
          prompt.setText(
              cardModel.isEmpty()
                  ? "Search again or change sets to find a card."
                  : "Click a card row to view its card and details.");
          detailContent.revalidate();
          detailContent.repaint();
        };
    searchField
        .getDocument()
        .addDocumentListener(
            new javax.swing.event.DocumentListener() {
              @Override
              public void insertUpdate(javax.swing.event.DocumentEvent event) {
                refreshCards.run();
              }

              @Override
              public void removeUpdate(javax.swing.event.DocumentEvent event) {
                refreshCards.run();
              }

              @Override
              public void changedUpdate(javax.swing.event.DocumentEvent event) {
                refreshCards.run();
              }
            });
    setFilter.addActionListener(e -> refreshCards.run());

    JButton closeButton = new JButton("CLOSE");
    styleActionButton(closeButton, new Color(52, 73, 94), 12);
    closeButton.addActionListener(e -> dialog.dispose());
    JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT));
    footer.setBackground(BG_DARK);
    footer.add(closeButton);
    dialog.add(footer, BorderLayout.SOUTH);

    refreshCards.run();
    dialog.setVisible(true);
  }

  private void showKeywordReference() {
    if (keywordReferenceDialog == null) {
      keywordReferenceDialog = new JDialog(this, "ChronoClash Keyword Guide", false);
      keywordReferenceDialog.setDefaultCloseOperation(WindowConstants.HIDE_ON_CLOSE);
      keywordReferenceDialog.setSize(520, 390);
      keywordReferenceDialog.setLocationRelativeTo(this);
      keywordReferenceDialog.getContentPane().setBackground(BG_DARK);
      JPanel entries = new JPanel();
      entries.setLayout(new BoxLayout(entries, BoxLayout.Y_AXIS));
      entries.setBackground(BG_DARK);
      entries.setBorder(new EmptyBorder(16, 20, 16, 20));
      addKeywordEntry(entries, "TAUNT", getAbilityDefinition(Ability.TAUNT));
      addKeywordEntry(entries, "RUSH", getAbilityDefinition(Ability.RUSH));
      addKeywordEntry(entries, "LIFESTEAL", getAbilityDefinition(Ability.LIFESTEAL));
      addKeywordEntry(entries, "POISON", getAbilityDefinition(Ability.POISON));
      addKeywordEntry(entries, "PIERCING", getAbilityDefinition(Ability.PIERCING));
      addKeywordEntry(entries, "OVERWHELM", getAbilityDefinition(Ability.OVERWHELM));
      addKeywordEntry(entries, "AOE", "Deals the listed damage to all enemy creatures.");
      JScrollPane scroll = new JScrollPane(entries);
      scroll.setBorder(null);
      scroll.getVerticalScrollBar().setUnitIncrement(14);
      keywordReferenceDialog.add(scroll, BorderLayout.CENTER);
      JButton closeButton = new JButton("CLOSE");
      styleActionButton(closeButton, new Color(52, 73, 94), 12);
      closeButton.addActionListener(e -> keywordReferenceDialog.setVisible(false));
      JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT));
      footer.setBackground(BG_DARK);
      footer.add(closeButton);
      keywordReferenceDialog.add(footer, BorderLayout.SOUTH);
    }
    keywordReferenceDialog.setVisible(true);
    keywordReferenceDialog.toFront();
  }

  private void addKeywordEntry(JPanel entries, String keyword, String definition) {
    JLabel name = new JLabel(keyword);
    name.setForeground(GOLD);
    name.setFont(new Font("SansSerif", Font.BOLD, 15));
    name.setAlignmentX(Component.LEFT_ALIGNMENT);
    JLabel description =
        new JLabel(
            "<html><div style='width:440px; color:#FFFFFF;'>" + definition + "</div></html>");
    description.setFont(new Font("SansSerif", Font.PLAIN, 13));
    description.setBorder(new EmptyBorder(3, 0, 12, 0));
    description.setAlignmentX(Component.LEFT_ALIGNMENT);
    entries.add(name);
    entries.add(description);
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
      int choice =
          JOptionPane.showOptionDialog(
              this,
              fields,
              "ChronoClash Account",
              JOptionPane.DEFAULT_OPTION,
              JOptionPane.PLAIN_MESSAGE,
              null,
              options,
              options[0]);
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
        syncStoryProgressWithAccount();
        updateAccountDisplay();
      } catch (Exception e) {
        accountClient.logout();
        JOptionPane.showMessageDialog(
            this, e.getMessage(), "Account Sign-In Failed", JOptionPane.ERROR_MESSAGE);
      } finally {
        java.util.Arrays.fill(password, '\0');
      }
    }
  }

  private void updateAccountDisplay() {
    if (accountProfile == null) return;
    accountStatusLabel.setText("SIGNED IN: " + accountProfile.username);
    accountProgressLabel.setText(
        "Wins: " + accountProfile.wins + " | Losses: " + accountProfile.losses);
  }

  private static CardList cardListFromNames(java.util.List<String> names) {
    if (names == null || names.size() != DECK_SIZE) {
      throw new IllegalStateException(
          "The saved account deck is invalid; expected exactly 40 cards.");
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
            throw new IllegalStateException(
                "The saved account deck has more than 4 copies of " + name + ".");
          }
          counts.setInt(i, count);
          deck.add(catalog.get(i).copy());
          found = true;
          break;
        }
      }
      if (!found)
        throw new IllegalStateException("The saved account deck contains an unknown card: " + name);
    }
    return deck;
  }

  private boolean saveAccountDeck(CardList deck, boolean showSuccess) {
    if (deck == null || deck.size() != DECK_SIZE) return false;
    if (containsLockedCardSet(deck)) {
      JOptionPane.showMessageDialog(
          this,
          "This deck contains a locked card set. Defeat its Story Mode boss before saving it.",
          "Locked Card Set",
          JOptionPane.WARNING_MESSAGE);
      return false;
    }
    java.util.List<String> names = new ArrayList<>();
    for (Card card : deck) names.add(card.name);
    try {
      accountClient.saveDeck(names);
    } catch (Exception e) {
      JOptionPane.showMessageDialog(
          this,
          "Could not save your account deck: " + e.getMessage(),
          "Account Save Failed",
          JOptionPane.ERROR_MESSAGE);
      return false;
    }
    try {
      accountProfile = accountClient.loadProfile();
      updateAccountDisplay();
    } catch (Exception e) {
      JOptionPane.showMessageDialog(
          this,
          "Deck saved, but account progress could not be refreshed: " + e.getMessage(),
          "Account Refresh Failed",
          JOptionPane.ERROR_MESSAGE);
    }
    if (showSuccess)
      JOptionPane.showMessageDialog(
          this, "Deck saved to your account.", "Deck Saved", JOptionPane.INFORMATION_MESSAGE);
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
    button.setBorder(
        BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(new Color(220, 225, 235)),
            new EmptyBorder(8, 12, 8, 12)));
  }

  private void goToHomePage() {
    arenaMatch = false;
    arenaClientConnectionExpected = false;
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
    oppBoardPanel.setBorder(
        BorderFactory.createTitledBorder(
            BorderFactory.createLineBorder(Color.GRAY),
            "OPPONENT'S BATTLEFIELD (Max 6 Creatures | Hover to Inspect)",
            TitledBorder.LEFT,
            TitledBorder.TOP,
            new Font("SansSerif", Font.BOLD, 11),
            Color.LIGHT_GRAY));
    myBoardPanel.setBackground(BOARD_BG);
    myBoardPanel.setBorder(
        BorderFactory.createTitledBorder(
            BorderFactory.createLineBorder(Color.GRAY),
            "YOUR BATTLEFIELD (Max 6 Creatures | Click upright unit, then target)",
            TitledBorder.LEFT,
            TitledBorder.TOP,
            new Font("SansSerif", Font.BOLD, 11),
            Color.LIGHT_GRAY));
    myHandPanel.setBackground(new Color(28, 34, 46));
    myHandPanel.setBorder(
        BorderFactory.createTitledBorder(
            BorderFactory.createLineBorder(GOLD),
            "YOUR HAND (Left-Click: Play | Right-Click: Discard for +1 Temp Mana)",
            TitledBorder.LEFT,
            TitledBorder.TOP,
            new Font("SansSerif", Font.BOLD, 11),
            GOLD));
    boardsGrid.add(oppBoardPanel);
    boardsGrid.add(myBoardPanel);
    boardsGrid.add(myHandPanel);
    centerArena.add(boardsGrid, BorderLayout.CENTER);
    battleRoot.add(centerArena, BorderLayout.CENTER);
    // Right Sidebar: Live Battle Log
    JPanel logPanel = new JPanel(new BorderLayout());
    logPanel.setPreferredSize(new Dimension(265, 0));
    logPanel.setBackground(new Color(16, 20, 28));
    logPanel.setBorder(
        BorderFactory.createCompoundBorder(
            new EmptyBorder(6, 0, 6, 12),
            BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(new Color(90, 105, 130)),
                "BATTLE LOG",
                TitledBorder.LEFT,
                TitledBorder.TOP,
                new Font("SansSerif", Font.BOLD, 11),
                GOLD)));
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
    JButton battleKeywordGuideButton = new JButton("KEYWORD GUIDE");
    styleActionButton(battleKeywordGuideButton, new Color(52, 73, 94), 11);
    battleKeywordGuideButton.addActionListener(e -> showKeywordReference());
    logPanel.add(battleKeywordGuideButton, BorderLayout.SOUTH);
    battleRoot.add(logPanel, BorderLayout.EAST);
    // Bottom Controls
    JPanel bottomBar = new JPanel(new BorderLayout());
    bottomBar.setBackground(new Color(18, 22, 30));
    bottomBar.setBorder(new EmptyBorder(8, 15, 8, 15));
    myStatsPanel.setOpaque(false);
    bottomBar.add(myStatsPanel, BorderLayout.NORTH);
    JPanel actionBtns = new JPanel(new GridLayout(1, 4, 10, 0));
    actionBtns.setOpaque(false);
    styleActionButton(attackHeroBtn, new Color(192, 57, 43), 13);
    attackHeroBtn.addActionListener(
        e -> {
          if (!isProcessingInput && selectedAttackerIdx != -1) {
            int attacker = selectedAttackerIdx;
            if (arenaMatch) {
              int target = promptArenaAttackOpponent(attacker);
              if (target < 0) return;
              selectedAttackerIdx = -1;
              sendAction("attack " + attacker + " " + target + " -1");
            } else {
              selectedAttackerIdx = -1;
              sendAction("attack " + attacker + " -1");
            }
          }
        });
    styleActionButton(endTurnBtn, new Color(39, 174, 96), 14);
    endTurnBtn.addActionListener(
        e -> {
          if (!isProcessingInput) {
            selectedAttackerIdx = -1;
            sendAction("end");
          }
        });
    styleActionButton(quitMatchBtn, new Color(100, 105, 115), 13);
    quitMatchBtn.addActionListener(
        e -> {
          int confirm =
              JOptionPane.showConfirmDialog(
                  this,
                  "Leave this match and return to the Home Page?",
                  "Return Home",
                  JOptionPane.YES_NO_OPTION);
          if (confirm == JOptionPane.YES_OPTION) {
            goToHomePage();
          }
        });
    actionBtns.add(attackHeroBtn);
    actionBtns.add(endTurnBtn);
    styleActionButton(viewDecksBtn, new Color(52, 73, 94), 13);
    viewDecksBtn.addActionListener(e -> showDeckLists());
    actionBtns.add(viewDecksBtn);
    actionBtns.add(quitMatchBtn);
    styleActionButton(redrawSelectedBtn, new Color(52, 73, 94), 13);
    redrawSelectedBtn.addActionListener(e -> completeCurrentMulligan(true));
    styleActionButton(keepOpeningHandBtn, new Color(39, 174, 96), 13);
    keepOpeningHandBtn.addActionListener(e -> completeCurrentMulligan(false));
    mulliganControls.setOpaque(false);
    mulliganControls.add(redrawSelectedBtn);
    mulliganControls.add(keepOpeningHandBtn);
    mulliganWaitingControls.setOpaque(false);
    mulliganWaitingLabel.setForeground(Color.LIGHT_GRAY);
    mulliganWaitingLabel.setFont(new Font("SansSerif", Font.BOLD, 13));
    mulliganWaitingControls.add(mulliganWaitingLabel, BorderLayout.CENTER);
    actionControlsPanel.add(actionBtns, "ACTIONS");
    actionControlsPanel.add(mulliganControls, "MULLIGAN");
    actionControlsPanel.add(mulliganWaitingControls, "WAITING");
    bottomBar.add(actionControlsPanel, BorderLayout.SOUTH);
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
    javax.swing.Timer resetTimer =
        new javax.swing.Timer(260, e -> statusBanner.setBackground(new Color(15, 18, 25)));
    resetTimer.setRepeats(false);
    resetTimer.start();
  }

  // ==================== MODE LAUNCHERS & DECK BUILDER ====================
  private void closeNetwork() {
    synchronized (arenaConnections) {
      for (ArenaConnection connection : arenaConnections) {
        try {
          connection.socket.close();
        } catch (IOException ignored) {
        }
      }
      arenaConnections.clear();
    }
    arenaPlayerNames.clear();
    arenaPlayerDecks.clear();
    try {
      if (netOut != null) netOut.close();
    } catch (Exception ignored) {
    }
    try {
      if (netIn != null) netIn.close();
    } catch (Exception ignored) {
    }
    try {
      if (clientSocket != null) clientSocket.close();
    } catch (Exception ignored) {
    }
    try {
      if (serverSocket != null) serverSocket.close();
    } catch (Exception ignored) {
    }
    netOut = null;
    netIn = null;
    clientSocket = null;
    serverSocket = null;
  }

  private void launchVsCom() {
    currentMode = Mode.VS_COM;
    StringList diffOpts = new StringList();
    Collections.addAll(diffOpts, "Easy", "Normal", "Hard");
    int dPick =
        JOptionPane.showOptionDialog(
            this,
            "Select AI Difficulty:",
            "COM Difficulty",
            JOptionPane.DEFAULT_OPTION,
            JOptionPane.QUESTION_MESSAGE,
            null,
            diffOpts.toObjArray(),
            diffOpts.get(1));
    if (dPick == -1) return;
    if (dPick == 0) comDifficulty = Difficulty.EASY;
    else if (dPick == 2) comDifficulty = Difficulty.HARD;
    else comDifficulty = Difficulty.NORMAL;
    savedP1Name = accountProfile.username;
    savedP2Name = "ChronoBot (" + comDifficulty + ")";
    savedP1Deck = promptDeckSelection(savedP1Name, savedP1Deck, true);
    savedP2Deck = buildComDeck(comDifficulty, new Random());
    startOfflineMatch();
  }

  private void launchArenaVsCom() {
    StringList opponentOptions = new StringList();
    Collections.addAll(opponentOptions, "2 CPUs (3 players)", "3 CPUs (4 players)");
    int opponentChoice =
        JOptionPane.showOptionDialog(
            this,
            "Choose how many CPU opponents to face:",
            "Arena Match Size",
            JOptionPane.DEFAULT_OPTION,
            JOptionPane.QUESTION_MESSAGE,
            null,
            opponentOptions.toObjArray(),
            opponentOptions.get(0));
    if (opponentChoice < 0) return;

    StringList diffOptions = new StringList();
    Collections.addAll(diffOptions, "Easy", "Normal", "Hard");
    int difficultyChoice =
        JOptionPane.showOptionDialog(
            this,
            "Select CPU difficulty:",
            "Arena CPU Difficulty",
            JOptionPane.DEFAULT_OPTION,
            JOptionPane.QUESTION_MESSAGE,
            null,
            diffOptions.toObjArray(),
            diffOptions.get(1));
    if (difficultyChoice < 0) return;
    comDifficulty =
        difficultyChoice == 0
            ? Difficulty.EASY
            : difficultyChoice == 2 ? Difficulty.HARD : Difficulty.NORMAL;

    currentMode = Mode.ARENA_COM;
    savedP1Name = accountProfile.username;
    savedP1Deck = openArenaDeckBuilderDialog(savedP1Name, null);
    StringList names = new StringList();
    java.util.List<CardList> decks = new ArrayList<>();
    names.add(savedP1Name);
    decks.add(savedP1Deck);
    int opponentCount = opponentChoice == 0 ? 2 : 3;
    for (int i = 1; i <= opponentCount; i++) {
      names.add("ChronoBot " + i + " (" + comDifficulty + ")");
      decks.add(buildUnlockedArenaDeck(new Random()));
    }
    savedArenaNames = new StringList();
    savedArenaNames.addAll(names);
    savedArenaDecks = new ArrayList<>(decks);
    engine = new GameEngine(names, decks);
    startArenaMatch();
  }

  private void startArenaMatch() {
    arenaMatch = true;
    gameOverShown = false;
    selectedAttackerIdx = -1;
    isProcessingInput = false;
    mulliganPending = false;
    mulliganWaiting = false;
    selectedMulliganIndices.clear();
    rootLayout.show(rootContainer, "BATTLE");
    refreshFromEngine();
    startComTurnIfNeeded();
  }

  private void launchStory() {
    currentMode = Mode.STORY;
    savedP1Name = accountProfile.username;
    savedP1Deck = promptDeckSelection(savedP1Name, savedP1Deck, true);
    showStoryMap();
  }

  private void showStoryMap() {
    JDialog mapDialog = new JDialog(this, "ChronoClash - Story Map", true);
    mapDialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
    mapDialog.setSize(1120, 760);
    mapDialog.setLocationRelativeTo(this);
    mapDialog.getContentPane().setBackground(BG_DARK);
    mapDialog.setLayout(new BorderLayout(12, 12));

    JLabel title = new JLabel("THE FRACTURED TIMELINE  |  STORY MAP", SwingConstants.CENTER);
    title.setForeground(GOLD);
    title.setFont(new Font("SansSerif", Font.BOLD, 22));
    title.setBorder(new EmptyBorder(16, 10, 4, 10));
    mapDialog.add(title, BorderLayout.NORTH);

    int battleCountPerWorld = 3;
    int worldCount = (STORY_BATTLES.length + battleCountPerWorld - 1) / battleCountPerWorld;
    JPanel worlds = new JPanel(new GridLayout(0, 3, 14, 14));
    worlds.setOpaque(false);
    worlds.setBorder(new EmptyBorder(8, 18, 8, 18));
    for (int worldIndex = 0; worldIndex < worldCount; worldIndex++) {
      JPanel worldPanel = new JPanel();
      worldPanel.setLayout(new BoxLayout(worldPanel, BoxLayout.Y_AXIS));
      worldPanel.setBackground(BOARD_BG);
      worldPanel.setBorder(
          BorderFactory.createCompoundBorder(
              BorderFactory.createLineBorder(new Color(65, 78, 102), 1),
              new EmptyBorder(14, 12, 12, 12)));

      int firstBattle = worldIndex * battleCountPerWorld;
      JLabel worldTitle = new JLabel(STORY_BATTLES[firstBattle].world, SwingConstants.CENTER);
      worldTitle.setAlignmentX(Component.CENTER_ALIGNMENT);
      worldTitle.setForeground(new Color(174, 214, 241));
      worldTitle.setFont(new Font("SansSerif", Font.BOLD, 15));
      worldPanel.add(worldTitle);
      worldPanel.add(Box.createVerticalStrut(18));

      int lastBattle = Math.min(firstBattle + battleCountPerWorld, STORY_BATTLES.length);
      for (int battleIndex = firstBattle; battleIndex < lastBattle; battleIndex++) {
        final int selectedBattleIndex = battleIndex;
        StoryBattle battle = STORY_BATTLES[battleIndex];
        String state =
            battleIndex + 1 < storyUnlockedChapter
                ? "CLEARED"
                : battleIndex + 1 == storyUnlockedChapter ? "AVAILABLE" : "LOCKED";
        JButton node =
            new JButton(String.format("%s  |  %02d. %s", state, battleIndex + 1, battle.title));
        node.setAlignmentX(Component.CENTER_ALIGNMENT);
        node.setMaximumSize(new Dimension(Integer.MAX_VALUE, 58));
        node.setPreferredSize(new Dimension(270, 58));
        node.setToolTipText(battle.description);
        node.setEnabled(battleIndex + 1 <= storyUnlockedChapter);
        styleActionButton(
            node,
            battleIndex + 1 == storyUnlockedChapter
                ? new Color(39, 174, 96)
                : new Color(52, 73, 94),
            11);
        node.addActionListener(
            e -> {
              storyChapter = selectedBattleIndex + 1;
              mapDialog.dispose();
              startStoryChapter();
            });
        worldPanel.add(node);
        if (battleIndex < lastBattle - 1) {
          JLabel path = new JLabel("|", SwingConstants.CENTER);
          path.setAlignmentX(Component.CENTER_ALIGNMENT);
          path.setForeground(GOLD);
          path.setFont(new Font("SansSerif", Font.BOLD, 18));
          worldPanel.add(path);
        }
      }
      StoryBattle worldBoss = STORY_BATTLES[lastBattle - 1];
      if (worldBoss.rewardSet != null) {
        JLabel reward =
            new JLabel(
                "Reward: "
                    + worldBoss.rewardSet.toString().replace('_', ' ')
                    + (isCardSetUnlocked(worldBoss.rewardSet) ? " - UNLOCKED" : " - BEAT THE BOSS"),
                SwingConstants.CENTER);
        reward.setAlignmentX(Component.CENTER_ALIGNMENT);
        reward.setForeground(isCardSetUnlocked(worldBoss.rewardSet) ? new Color(88, 214, 141) : GOLD);
        reward.setFont(new Font("SansSerif", Font.BOLD, 11));
        worldPanel.add(Box.createVerticalStrut(8));
        worldPanel.add(reward);
      }
      worlds.add(worldPanel);
    }
    JScrollPane worldScroll = new JScrollPane(worlds);
    worldScroll.setBorder(null);
    worldScroll.getVerticalScrollBar().setUnitIncrement(16);
    mapDialog.add(worldScroll, BorderLayout.CENTER);

    JPanel footer = new JPanel(new BorderLayout());
    footer.setBackground(BG_DARK);
    JLabel progress = new JLabel("Win each battle to open the next path.", SwingConstants.CENTER);
    progress.setForeground(Color.LIGHT_GRAY);
    progress.setBorder(new EmptyBorder(0, 0, 8, 0));
    footer.add(progress, BorderLayout.CENTER);
    JButton closeButton = new JButton("CLOSE MAP");
    styleActionButton(closeButton, new Color(52, 73, 94), 12);
    closeButton.addActionListener(e -> mapDialog.dispose());
    JPanel closeWrap = new JPanel(new FlowLayout(FlowLayout.CENTER));
    closeWrap.setBackground(BG_DARK);
    closeWrap.add(closeButton);
    footer.add(closeWrap, BorderLayout.SOUTH);
    mapDialog.add(footer, BorderLayout.SOUTH);
    mapDialog.setVisible(true);
  }

  private void startStoryChapter() {
    StoryBattle battle = STORY_BATTLES[storyChapter - 1];
    comDifficulty = battle.difficulty;
    savedP2Name = battle.rival;
    savedP2Deck = buildStoryDeck(battle.deckIndices);
    JOptionPane.showMessageDialog(
        this,
        "CHAPTER " + storyChapter + "  |  " + battle.title + "\n\n" + battle.description,
        "Story: " + battle.world,
        JOptionPane.INFORMATION_MESSAGE);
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

  private void launchArenaOnlineHost() {
    currentMode = Mode.ARENA_ONLINE_HOST;
    savedP1Name = accountProfile.username;
    savedP1Deck = openArenaDeckBuilderDialog(savedP1Name, null);
    if (!isValidArenaDeck(savedP1Deck)) return;
    closeNetwork();
    arenaConnections.clear();
    arenaLobbyStartRequested = false;
    arenaLobbyCancelled = false;

    arenaLobbyDialog = new JDialog(this, "Online Arena Lobby", true);
    arenaLobbyDialog.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
    arenaLobbyDialog.setSize(420, 190);
    arenaLobbyDialog.setLocationRelativeTo(this);
    arenaLobbyDialog.getContentPane().setBackground(BG_DARK);
    arenaLobbyDialog.setLayout(new BorderLayout(8, 8));
    arenaLobbyStatusLabel =
        new JLabel("Starting host... Waiting for 2-3 players.", SwingConstants.CENTER);
    arenaLobbyStatusLabel.setForeground(Color.WHITE);
    arenaLobbyDialog.add(arenaLobbyStatusLabel, BorderLayout.CENTER);
    JPanel controls = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 8));
    controls.setOpaque(false);
    arenaLobbyStartButton = new JButton("START ARENA (3 PLAYERS)");
    arenaLobbyStartButton.setEnabled(false);
    styleActionButton(arenaLobbyStartButton, new Color(39, 174, 96), 13);
    arenaLobbyStartButton.addActionListener(
        e -> {
          arenaLobbyStartRequested = true;
          arenaLobbyDialog.dispose();
        });
    JButton cancelButton = new JButton("CANCEL");
    styleActionButton(cancelButton, new Color(100, 105, 115), 13);
    cancelButton.addActionListener(
        e -> {
          arenaLobbyCancelled = true;
          closeNetwork();
          arenaLobbyDialog.dispose();
        });
    controls.add(arenaLobbyStartButton);
    controls.add(cancelButton);
    arenaLobbyDialog.add(controls, BorderLayout.SOUTH);
    arenaLobbyDialog.addWindowListener(
        new WindowAdapter() {
          @Override
          public void windowClosing(WindowEvent event) {
            arenaLobbyCancelled = true;
            closeNetwork();
            arenaLobbyDialog.dispose();
          }
        });
    new Thread(this::runArenaHostLobby, "chronoclash-arena-host").start();
    arenaLobbyDialog.setVisible(true);
    if (arenaLobbyCancelled) goToHomePage();
  }

  private void launchArenaOnlineJoin() {
    currentMode = Mode.ARENA_ONLINE_CLIENT;
    arenaMatch = false;
    gameOverShown = false;
    savedP2Name = accountProfile.username;
    savedP2Deck = openArenaDeckBuilderDialog(savedP2Name, null);
    if (!isValidArenaDeck(savedP2Deck)) return;
    String ip =
        JOptionPane.showInputDialog(
            this, "Enter Arena Host IP (use 'localhost' on same PC):", "localhost");
    if (ip == null) return;
    String targetIp = ip.trim().isEmpty() ? "localhost" : ip.trim();
    arenaClientConnectionExpected = true;
    oppStatsPanel.removeAll();
    oppBoardPanel.removeAll();
    myBoardPanel.removeAll();
    myHandPanel.removeAll();
    myStatsPanel.removeAll();
    endTurnBtn.setEnabled(false);
    attackHeroBtn.setEnabled(false);
    viewDecksBtn.setEnabled(false);
    rootLayout.show(rootContainer, "BATTLE");
    statusBanner.setText("Connecting to Arena Host...");
    new Thread(() -> connectArenaClient(targetIp), "chronoclash-arena-client").start();
  }

  private void runArenaHostLobby() {
    try (ServerSocket listener = new ServerSocket(5555)) {
      serverSocket = listener;
      listener.setSoTimeout(500);
      SwingUtilities.invokeLater(
          () ->
              arenaLobbyStatusLabel.setText(
                  "Hosting on port 5555. Waiting for 2-3 players to join."));
      while (!arenaLobbyStartRequested && !arenaLobbyCancelled) {
        if (arenaConnections.size() >= MAX_ARENA_PLAYERS - 1) {
          Thread.sleep(100);
          continue;
        }
        try {
          Socket socket = listener.accept();
          try {
            acceptArenaPlayer(socket);
          } catch (IOException e) {
            socket.close();
          }
        } catch (SocketTimeoutException ignored) {
        }
      }
      if (arenaLobbyCancelled || !arenaLobbyStartRequested) return;

      StringList names = new StringList();
      java.util.List<CardList> decks = new ArrayList<>();
      names.add(savedP1Name);
      decks.add(savedP1Deck);
      synchronized (arenaConnections) {
        for (ArenaConnection connection : arenaConnections) {
          names.add(arenaPlayerNames.get(connection.playerIndex));
          decks.add(arenaPlayerDecks.get(connection.playerIndex));
        }
      }
      if (names.size() < MIN_ARENA_PLAYERS) {
        throw new IOException("An Arena game requires at least 3 players.");
      }
      savedArenaNames = new StringList();
      savedArenaNames.addAll(names);
      savedArenaDecks = new ArrayList<>(decks);
      engine = new GameEngine(names, decks);
      try {
        SwingUtilities.invokeAndWait(this::startArenaMatch);
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        throw new IOException("Interrupted while starting the Arena match.", e);
      } catch (java.lang.reflect.InvocationTargetException e) {
        throw new IOException("Could not start the Arena match.", e.getCause());
      }
      synchronized (arenaConnections) {
        for (ArenaConnection connection : arenaConnections) {
          connection.output.println("START:" + engine.serializeState(connection.playerIndex));
        }
      }
      for (ArenaConnection connection : arenaConnections) {
        new Thread(
                () -> readArenaPlayerCommands(connection),
                "chronoclash-arena-player-" + connection.playerIndex)
            .start();
      }
      if (engine.activeIdx != 0) {
        SwingUtilities.invokeLater(
            () -> statusBanner.setText(engine.active().name + " is taking the first turn."));
      }
    } catch (IOException e) {
      if (!arenaLobbyCancelled) {
        SwingUtilities.invokeLater(
            () -> {
              if (arenaLobbyStatusLabel != null && arenaLobbyDialog.isDisplayable()) {
                arenaLobbyStatusLabel.setText("Could not host Arena: " + e.getMessage());
              } else {
                JOptionPane.showMessageDialog(
                    this,
                    "Could not start the Arena match: " + e.getMessage(),
                    "Arena Host",
                    JOptionPane.ERROR_MESSAGE);
                goToHomePage();
              }
            });
      }
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }

  private final Map<Integer, String> arenaPlayerNames = new HashMap<>();
  private final Map<Integer, CardList> arenaPlayerDecks = new HashMap<>();

  private void acceptArenaPlayer(Socket socket) throws IOException {
    socket.setSoTimeout(5000);
    BufferedReader input = new BufferedReader(new InputStreamReader(socket.getInputStream()));
    PrintWriter output = new PrintWriter(socket.getOutputStream(), true);
    String hello;
    try {
      hello = input.readLine();
    } catch (IOException e) {
      socket.close();
      return;
    }
    StringList parts = StringList.fromSplitLimit(hello, "#", 3);
    if (parts.size() != 3 || !"JOIN".equals(parts.get(0))) {
      output.println("ERROR:Invalid Arena join request.");
      socket.close();
      return;
    }
    CardList deck;
    try {
      deck = decodeList(parts.get(2));
    } catch (RuntimeException e) {
      output.println("ERROR:Invalid Arena deck.");
      socket.close();
      return;
    }
    if (!isValidArenaDeck(deck)) {
      output.println("ERROR:Arena decks must contain 60 cards with at most 2 copies each.");
      socket.close();
      return;
    }
    socket.setSoTimeout(0);
    int playerIndex = arenaConnections.size() + 1;
    String name = parts.get(1).replaceAll("[\\p{Cntrl}#!]", "").trim();
    if (name.isEmpty()) name = "Arena Player " + (playerIndex + 1);
    ArenaConnection connection = new ArenaConnection(socket, input, output, playerIndex);
    synchronized (arenaConnections) {
      arenaConnections.add(connection);
      arenaPlayerNames.put(playerIndex, name);
      arenaPlayerDecks.put(playerIndex, deck);
      output.println("JOINED:" + playerIndex);
      for (ArenaConnection joined : arenaConnections) {
        joined.output.println("WAITING:" + arenaConnections.size());
      }
    }
    int joinedCount = arenaConnections.size() + 1;
    SwingUtilities.invokeLater(
        () -> {
          arenaLobbyStatusLabel.setText(
              joinedCount + " players joined. Start with 3 or 4 players when ready.");
          arenaLobbyStartButton.setText("START ARENA (" + joinedCount + " PLAYERS)");
          arenaLobbyStartButton.setEnabled(joinedCount >= MIN_ARENA_PLAYERS);
        });
  }

  private void readArenaPlayerCommands(ArenaConnection connection) {
    try {
      String line;
      while ((line = connection.input.readLine()) != null) {
        if (!line.startsWith("CMD:")) continue;
        synchronized (engine) {
          engine.executeCommand(connection.playerIndex, line.substring(4));
        }
        SwingUtilities.invokeLater(this::refreshFromEngine);
        broadcastArenaStates();
      }
    } catch (IOException ignored) {
    }
    try {
      connection.socket.close();
    } catch (IOException ignored) {
    }
    if (currentMode == Mode.ARENA_ONLINE_HOST && arenaMatch && engine != null) {
      synchronized (engine) {
        if (!engine.isGameOver()) {
          Player player = engine.players.get(connection.playerIndex);
          if (player.hp > 0) {
            player.hp = 0;
            engine.recordLog(player.name + " disconnected and was eliminated.");
            if (engine.activeIdx == connection.playerIndex && !engine.isGameOver()) {
              engine.activeIdx = engine.nextLivingPlayerIndex(connection.playerIndex);
              engine.turnNumber++;
              Player next = engine.active();
              next.startTurn();
              next.drawCard();
              engine.recordLog(next.name + " takes the next turn.");
            }
          }
        }
      }
      SwingUtilities.invokeLater(this::refreshFromEngine);
      broadcastArenaStates();
    }
  }

  private void broadcastArenaStates() {
    if (engine == null) return;
    java.util.List<ArenaConnection> connections;
    synchronized (arenaConnections) {
      connections = new ArrayList<>(arenaConnections);
    }
    for (ArenaConnection connection : connections) {
      if (connection.socket.isClosed()) continue;
      String stateData;
      synchronized (engine) {
        stateData = engine.serializeState(connection.playerIndex);
      }
      connection.output.println("STATE:" + stateData);
    }
  }

  private void connectArenaClient(String targetIp) {
    boolean finalStateReceived = false;
    try {
      clientSocket = new Socket();
      clientSocket.connect(new InetSocketAddress(targetIp, 5555), 5000);
      netOut = new PrintWriter(clientSocket.getOutputStream(), true);
      netIn = new BufferedReader(new InputStreamReader(clientSocket.getInputStream()));
      String safeName = savedP2Name.replaceAll("[\\p{Cntrl}#!]", "").trim();
      if (!safeName.isEmpty()) savedP2Name = safeName;
      netOut.println("JOIN#" + safeName + "#" + GameEngine.encodeList(savedP2Deck));
      String line;
      while ((line = netIn.readLine()) != null) {
        if (line.startsWith("JOINED:")) {
          String seat = line.substring(7);
          SwingUtilities.invokeLater(
              () -> statusBanner.setText("Joined Arena as Player " + (Integer.parseInt(seat) + 1)
                  + ". Waiting for the host to start."));
        } else if (line.startsWith("WAITING:")) {
          String joined = line.substring(8);
          SwingUtilities.invokeLater(
              () -> statusBanner.setText("Arena lobby: " + (Integer.parseInt(joined) + 1) + " players joined."));
        } else if (line.startsWith("START:") || line.startsWith("STATE:")) {
          String stateData = line.substring(line.indexOf(':') + 1);
          StringList stateParts = StringList.fromSplit(stateData, "#");
          finalStateReceived =
              stateParts.size() > 1 && Boolean.parseBoolean(stateParts.get(1));
          SwingUtilities.invokeLater(() -> renderSerializedState(stateData, true));
        } else if (line.startsWith("ERROR:")) {
          throw new IOException(line.substring(6));
        }
      }
      if (!finalStateReceived) {
        SwingUtilities.invokeLater(
            () -> {
              if (arenaClientConnectionExpected && !gameOverShown) {
                JOptionPane.showMessageDialog(
                    this,
                    "The Arena host disconnected.",
                    "Arena Connection",
                    JOptionPane.WARNING_MESSAGE);
                goToHomePage();
              }
            });
      }
    } catch (IOException e) {
      SwingUtilities.invokeLater(
          () -> {
            JOptionPane.showMessageDialog(
                this, "Arena connection failed: " + e.getMessage(), "Arena Connection", JOptionPane.ERROR_MESSAGE);
            goToHomePage();
          });
    }
  }

  private void startOfflineMatch() {
    gameOverShown = false;
    selectedAttackerIdx = -1;
    isProcessingInput = false;
    engine = new GameEngine(savedP1Name, savedP1Deck, savedP2Name, savedP2Deck);
    mulliganPending = true;
    mulliganWaiting = false;
    mulliganPlayerIdx = 0;
    selectedMulliganIndices.clear();
    rootLayout.show(rootContainer, "BATTLE");
    refreshFromEngine();
  }

  private void completeCurrentMulligan(boolean redrawSelected) {
    if (!mulliganPending) return;
    IntList choices = new IntList();
    if (redrawSelected) choices.addAll(selectedMulliganIndices);
    if (currentMode == Mode.ONLINE_CLIENT) {
      if (netOut == null) {
        statusBanner.setText("Connection unavailable; cannot submit the opening hand.");
        return;
      }
      netOut.println("MULLIGAN_DONE:" + encodeMulliganIndices(choices));
      mulliganPending = false;
      mulliganWaiting = true;
      selectedMulliganIndices.clear();
      mulliganWaitingLabel.setText("Waiting for the host to start the match...");
      renderSerializedState(pendingMulliganStateData, false);
      return;
    }
    if (currentMode == Mode.ONLINE_HOST) {
      engine.p1.mulligan(choices);
      mulliganPending = false;
      mulliganWaiting = true;
      selectedMulliganIndices.clear();
      mulliganWaitingLabel.setText("Waiting for the opponent to choose an opening hand...");
      refreshFromEngine();
      if (onlineHostMulliganLatch == null) {
        statusBanner.setText("Could not submit the opening hand selection.");
        return;
      }
      onlineHostMulliganLatch.countDown();
      return;
    }
    Player choosingPlayer = mulliganPlayerIdx == 0 ? engine.p1 : engine.p2;
    choosingPlayer.mulligan(choices);
    selectedMulliganIndices.clear();
    if (currentMode == Mode.LOCAL_2P && mulliganPlayerIdx == 0) {
      JOptionPane.showMessageDialog(
          this,
          "Pass the screen to " + engine.p2.name + " for their opening hand.",
          "Opening Hand",
          JOptionPane.INFORMATION_MESSAGE);
      mulliganPlayerIdx = 1;
      refreshFromEngine();
      return;
    }
    mulliganPending = false;
    refreshFromEngine();
    startComTurnIfNeeded();
  }

  private void toggleMulliganSelection(int cardIdx) {
    if (!mulliganPending) return;
    if (selectedMulliganIndices.contains(cardIdx)) {
      selectedMulliganIndices.remove(Integer.valueOf(cardIdx));
    } else {
      selectedMulliganIndices.add(cardIdx);
    }
    if (currentMode == Mode.ONLINE_CLIENT) {
      renderSerializedState(pendingMulliganStateData, false);
    } else {
      refreshFromEngine();
    }
  }

  private void startComTurnIfNeeded() {
    if ((currentMode == Mode.VS_COM || currentMode == Mode.STORY) && engine.activeIdx == 1) {
      javax.swing.Timer aiTimer = new javax.swing.Timer(650, e -> runComTurn());
      aiTimer.setRepeats(false);
      aiTimer.start();
    } else if (currentMode == Mode.ARENA_COM && engine.activeIdx != 0) {
      javax.swing.Timer aiTimer = new javax.swing.Timer(650, e -> runArenaComTurn());
      aiTimer.setRepeats(false);
      aiTimer.start();
    }
  }

  private CardList promptDeckSelection(
      String playerName, CardList currentDeck, boolean saveToAccount) {
    CardList fileDeck = loadDeckFromFile();
    StringList choiceList = new StringList();
    choiceList.add("Use Current / Starter Deck (40 Cards)");
    choiceList.add("Open 40-Card Deck Builder");
    if (fileDeck != null) {
      choiceList.add("Load Saved Deck (" + DECK_FILE + ")");
    }
    int pick =
        JOptionPane.showOptionDialog(
            this,
            playerName + ": Choose your 40-card deck setup:",
            "Deck Selection - " + playerName,
            JOptionPane.DEFAULT_OPTION,
            JOptionPane.QUESTION_MESSAGE,
            null,
            choiceList.toObjArray(),
            choiceList.get(0));
    if (pick == 1) {
      return openDeckBuilderDialog(playerName, currentDeck, saveToAccount);
    } else if (pick == 2 && fileDeck != null) {
      if (containsLockedCardSet(fileDeck)) {
        JOptionPane.showMessageDialog(
            this,
            "The saved deck contains a locked card set. Defeat its Story Mode boss before using it.",
            "Locked Card Set",
            JOptionPane.WARNING_MESSAGE);
        return currentOrStarterDeck(currentDeck);
      }
      if (saveToAccount && !saveAccountDeck(fileDeck, false))
        return currentOrStarterDeck(currentDeck);
      return fileDeck;
    }
    return currentOrStarterDeck(currentDeck);
  }

  private CardList openDeckBuilderDialog(
      String playerName, CardList initialDeck, boolean saveToAccount) {
    return openDeckBuilderDialog(
        playerName, initialDeck, saveToAccount, DECK_SIZE, MAX_COPIES, false);
  }

  private CardList openArenaDeckBuilderDialog(String playerName, CardList initialDeck) {
    return openDeckBuilderDialog(
        playerName, initialDeck, false, ARENA_DECK_SIZE, ARENA_MAX_COPIES, true);
  }

  private CardList openDeckBuilderDialog(
      String playerName,
      CardList initialDeck,
      boolean saveToAccount,
      int requiredDeckSize,
      int maxCopies,
      boolean arenaDeck) {
    JDialog dialog =
        new JDialog(
            this,
            "Deck Builder - "
                + playerName
                + " (Select "
                + requiredDeckSize
                + " Cards, Max "
                + maxCopies
                + " per Card)",
            true);
    dialog.setSize(1120, 720);
    dialog.setLocationRelativeTo(this);
    dialog.setLayout(new BorderLayout(10, 10));
    dialog.getContentPane().setBackground(BG_DARK);
    CardList catalog = getCardCatalog();
    boolean initialDeckHadLockedCards = containsLockedCardSet(initialDeck);
    IntList counts = new IntList();
    counts.fillZeros(catalog.size());
    if (initialDeck != null) {
      for (Card c : initialDeck) {
        if (!isCardSetUnlocked(c.set)) continue;
        for (int i = 0; i < catalog.size(); i++) {
          if (catalog.get(i).name.equals(c.name) && counts.getInt(i) < maxCopies) {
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
    JButton confirmBtn = new JButton("Confirm Deck (0/" + requiredDeckSize + ")");
    styleActionButton(confirmBtn, new Color(39, 174, 96), 13);
    JButton saveFileBtn = new JButton("Save to File (.txt)");
    styleActionButton(saveFileBtn, new Color(41, 128, 185), 13);
    saveFileBtn.setVisible(!arenaDeck);
    JButton saveAccountBtn = new JButton("Save to Account");
    styleActionButton(saveAccountBtn, new Color(39, 174, 96), 13);
    saveAccountBtn.setVisible(saveToAccount);
    LabelList countLabels = new LabelList();
    for (int i = 0; i < catalog.size(); i++) countLabels.add(null);
    java.util.List<Integer> sortedCardIndices = getSortedCardIndices(catalog);
    JTextArea deckListArea = new JTextArea();
    deckListArea.setEditable(false);
    deckListArea.setFocusable(false);
    deckListArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
    deckListArea.setForeground(Color.WHITE);
    deckListArea.setBackground(new Color(25, 30, 42));
    deckListArea.setBorder(new EmptyBorder(8, 8, 8, 8));
    JButton saveSlotButton = new JButton("Save to Slot");
    Runnable updateHeader =
        () -> {
          int total = counts.sum();
          headerLbl.setText(
              playerName
                  + "'s Deck: "
                  + total
                  + " / "
                  + requiredDeckSize
                  + " Cards (Max "
                  + maxCopies
                  + " copies per card)");
          confirmBtn.setText("Confirm Deck (" + total + "/" + requiredDeckSize + ")");
          confirmBtn.setEnabled(total == requiredDeckSize);
          saveFileBtn.setEnabled(!arenaDeck && total == requiredDeckSize);
          saveAccountBtn.setEnabled(!arenaDeck && total == requiredDeckSize);
          saveSlotButton.setEnabled(saveToAccount && total == requiredDeckSize);
          StringBuilder deckSummary = new StringBuilder();
          for (int index : sortedCardIndices) {
            int copies = counts.getInt(index);
            if (copies > 0) {
              Card card = catalog.get(index);
              deckSummary.append(String.format("%dx  %s (%d)%n", copies, card.name, card.cost));
            }
          }
          if (deckSummary.length() == 0) deckSummary.append("No cards selected yet.");
          deckListArea.setText(deckSummary.toString());
          deckListArea.setCaretPosition(0);
        };
    java.util.function.Consumer<CardList> loadDeckIntoBuilder =
        deck -> {
          counts.fillZeros(catalog.size());
          boolean lockedCardsFound = false;
          for (Card card : deck) {
            if (!isCardSetUnlocked(card.set)) {
              lockedCardsFound = true;
              continue;
            }
            for (int i = 0; i < catalog.size(); i++) {
              if (catalog.get(i).name.equals(card.name) && counts.getInt(i) < maxCopies) {
                counts.setInt(i, counts.getInt(i) + 1);
                break;
              }
            }
          }
          for (int i = 0; i < countLabels.size(); i++) {
            if (countLabels.get(i) != null) {
              countLabels.get(i).setText(counts.getInt(i) + "/" + maxCopies);
            }
          }
          updateHeader.run();
          if (lockedCardsFound) {
            JOptionPane.showMessageDialog(
                dialog,
                "Locked-set cards were excluded. Defeat their Story Mode boss to add them.",
                "Locked Card Set",
                JOptionPane.INFORMATION_MESSAGE);
          }
        };
    JTabbedPane setTabs = new JTabbedPane();
    setTabs.setBackground(BG_DARK);
    setTabs.setForeground(Color.WHITE);
    setTabs.setFont(new Font("SansSerif", Font.BOLD, 13));
    setTabs.setOpaque(true);
    java.util.List<JButton> tabButtons = new ArrayList<>();
    for (CardSet cardSet : CardSet.values()) {
      boolean setUnlocked = isCardSetUnlocked(cardSet);
      JPanel setPanel = new JPanel(new BorderLayout(6, 6));
      setPanel.setBackground(BG_DARK);
      JButton starterDeckButton =
          new JButton("Use " + cardSet.toString().replace('_', ' ') + " Starter Deck");
      styleActionButton(starterDeckButton, new Color(52, 73, 94), 12);
      starterDeckButton.setEnabled(setUnlocked);
      starterDeckButton.addActionListener(
          e -> loadDeckIntoBuilder.accept(buildSetStarterDeck(cardSet)));
      setPanel.add(starterDeckButton, BorderLayout.NORTH);
      JPanel setGrid = new JPanel(new GridLayout(0, 1, 8, 8));
      setGrid.setBackground(BG_DARK);
      setGrid.setBorder(new EmptyBorder(8, 8, 8, 8));
      if (!setUnlocked) {
        int bossChapter = cardSet == CardSet.ABYSSAL_TIDE ? 12 : 15;
        JLabel lockedLabel =
            new JLabel(
                "Locked - defeat "
                    + STORY_BATTLES[bossChapter - 1].title
                    + " in Story Mode.",
                SwingConstants.CENTER);
        lockedLabel.setForeground(GOLD);
        setGrid.add(lockedLabel);
      }
      for (int i : sortedCardIndices) {
        if (!setUnlocked || catalog.get(i).set != cardSet) continue;
        final int cardIdx = i;
        Card c = catalog.get(i);
        JPanel row = new JPanel(new BorderLayout(8, 0));
        row.setBackground(
            c.type == CardType.CREATURE
                ? CARD_CREATURE
                : c.type == CardType.UPGRADE ? CARD_UPGRADE : CARD_SPELL);
        row.setBorder(
            BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(getRarityColor(c.rarity), 1),
                new EmptyBorder(6, 10, 6, 10)));
        row.setToolTipText(c.buildHoverHtml(""));
        String abilTag = !c.abilities.isEmpty() ? " (" + c.getKeywordText() + ")" : "";
        String stats =
            (c.type == CardType.CREATURE)
                ? String.format(
                    "(%d Mana) %s (%d/%d)%s", c.cost, c.name, c.attack, c.health, abilTag)
                : String.format(
                    "(%d Mana) %s (%s)",
                    c.cost,
                    c.name,
                    c.type == CardType.UPGRADE
                        ? c.getSpellDescription()
                        : c.spellEffect == SpellEffect.AREA_DAMAGE
                        ? "AOE - " + c.attack + " Damage"
                        : c.getSpellDescription());
        JLabel infoLbl = new JLabel(stats);
        infoLbl.setForeground(Color.WHITE);
        infoLbl.setFont(new Font("SansSerif", Font.BOLD, 12));
        infoLbl.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        infoLbl.setToolTipText("Click to inspect this card; use + to add it to your deck.");
        infoLbl.addMouseListener(
            new MouseAdapter() {
              @Override
              public void mouseClicked(MouseEvent event) {
                if (SwingUtilities.isLeftMouseButton(event)) showCardSpecifications(c, dialog);
              }
            });
        JLabel rarityBadge = new JLabel(new RarityIcon(c.rarity));
        rarityBadge.setToolTipText(c.rarity.toString());
        rarityBadge.getAccessibleContext().setAccessibleName(c.rarity.toString() + " rarity");
        rarityBadge.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        rarityBadge.addMouseListener(
            new MouseAdapter() {
              @Override
              public void mouseClicked(MouseEvent event) {
                if (SwingUtilities.isLeftMouseButton(event)) showCardSpecifications(c, dialog);
              }
            });
        JPanel controls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 5, 0));
        controls.setOpaque(false);
        JLabel countLbl = new JLabel(counts.getInt(cardIdx) + "/" + maxCopies);
        countLbl.setForeground(GOLD);
        countLbl.setFont(new Font("SansSerif", Font.BOLD, 13));
        countLabels.set(cardIdx, countLbl);
        JButton minusBtn = new JButton("-");
        JButton plusBtn = new JButton("+");
        styleActionButton(minusBtn, new Color(52, 73, 94), 14);
        styleActionButton(plusBtn, new Color(52, 73, 94), 14);
        minusBtn.setMargin(new Insets(2, 8, 2, 8));
        plusBtn.setMargin(new Insets(2, 8, 2, 8));
        minusBtn.addActionListener(
            e -> {
              int cur = counts.getInt(cardIdx);
              if (cur > 0) {
                counts.setInt(cardIdx, cur - 1);
                countLbl.setText((cur - 1) + "/" + maxCopies);
                updateHeader.run();
              }
            });
        plusBtn.addActionListener(
            e -> {
              int total = counts.sum();
              int cur = counts.getInt(cardIdx);
              if (cur < maxCopies && total < requiredDeckSize) {
                counts.setInt(cardIdx, cur + 1);
                countLbl.setText((cur + 1) + "/" + maxCopies);
                updateHeader.run();
              }
            });
        controls.add(minusBtn);
        controls.add(countLbl);
        controls.add(plusBtn);
        row.add(infoLbl, BorderLayout.CENTER);
        row.add(controls, BorderLayout.EAST);
        row.add(rarityBadge, BorderLayout.WEST);
        setGrid.add(row);
      }
      JScrollPane setScrollPane = new JScrollPane(setGrid);
      setScrollPane.getVerticalScrollBar().setUnitIncrement(16);
      setPanel.add(setScrollPane, BorderLayout.CENTER);
      String tabTitle =
          cardSet.toString().replace('_', ' ') + (setUnlocked ? "" : " (LOCKED)");
      setTabs.addTab(tabTitle, setPanel);
      int tabIndex = setTabs.getTabCount() - 1;
      JButton tabButton = new JButton(tabTitle);
      tabButton.setUI(new javax.swing.plaf.basic.BasicButtonUI());
      tabButton.setFocusPainted(false);
      tabButton.setBorderPainted(false);
      tabButton.setContentAreaFilled(true);
      tabButton.setOpaque(true);
      tabButton.setMargin(new Insets(8, 14, 8, 14));
      tabButton.addActionListener(e -> setTabs.setSelectedIndex(tabIndex));
      tabButtons.add(tabButton);
      setTabs.setTabComponentAt(tabIndex, tabButton);
    }
    Runnable updateSetTabStyles =
        () -> {
          int selected = setTabs.getSelectedIndex();
          for (int i = 0; i < tabButtons.size(); i++) {
            JButton tabLabel = tabButtons.get(i);
            if (i == selected) {
              tabLabel.setBackground(GOLD);
              tabLabel.setForeground(new Color(25, 30, 42));
              tabLabel.setBorder(
                  BorderFactory.createMatteBorder(0, 0, 3, 0, new Color(255, 230, 120)));
            } else {
              tabLabel.setBackground(new Color(38, 46, 62));
              tabLabel.setForeground(new Color(230, 235, 245));
              tabLabel.setBorder(
                  BorderFactory.createMatteBorder(0, 0, 1, 0, new Color(100, 115, 140)));
            }
          }
        };
    setTabs.addChangeListener(e -> updateSetTabStyles.run());
    updateSetTabStyles.run();
    JPanel deckPanel = new JPanel(new BorderLayout(6, 6));
    deckPanel.setBackground(BG_DARK);
    deckPanel.setBorder(
        BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(new Color(90, 100, 120)), new EmptyBorder(8, 8, 8, 8)));
    JLabel deckPanelTitle = new JLabel("CURRENT DECK LIST", SwingConstants.CENTER);
    deckPanelTitle.setForeground(GOLD);
    deckPanelTitle.setFont(new Font("SansSerif", Font.BOLD, 14));
    JPanel deckPanelHeader = new JPanel(new BorderLayout(0, 6));
    deckPanelHeader.setOpaque(false);
    deckPanelHeader.add(deckPanelTitle, BorderLayout.NORTH);
    JButton viewDeckCardsButton = new JButton("VIEW DECK");
    styleActionButton(viewDeckCardsButton, new Color(41, 128, 185), 11);
    viewDeckCardsButton.addActionListener(
        e ->
            showCardGallery(
                "CURRENT DECK",
                "No cards in this deck.",
                "In your deck.",
                buildDeckFromCounts(catalog, counts)));
    deckPanelHeader.add(viewDeckCardsButton, BorderLayout.SOUTH);
    deckPanel.add(deckPanelHeader, BorderLayout.NORTH);
    JScrollPane deckListScroll = new JScrollPane(deckListArea);
    deckListScroll.setPreferredSize(new Dimension(260, 400));
    deckPanel.add(deckListScroll, BorderLayout.CENTER);
    JComboBox<String> deckSlotSelector = new JComboBox<>();
    JButton loadSlotButton = new JButton("Load Slot");
    styleActionButton(saveSlotButton, new Color(39, 174, 96), 12);
    styleActionButton(loadSlotButton, new Color(41, 128, 185), 12);
    saveSlotButton.setEnabled(saveToAccount && counts.sum() == requiredDeckSize);
    loadSlotButton.setEnabled(saveToAccount);
    deckSlotSelector.setEnabled(saveToAccount);
    Runnable refreshSlotNames =
        () -> {
          int selected = deckSlotSelector.getSelectedIndex();
          deckSlotSelector.removeAllItems();
          for (int i = 0; i < AccountClient.DECK_SLOT_COUNT; i++) {
            boolean saved =
                accountProfile != null && accountProfile.deckSlots.get(i).size() == DECK_SIZE;
            deckSlotSelector.addItem("Slot " + (i + 1) + (saved ? " (saved)" : " (empty)"));
          }
          if (selected >= 0 && selected < deckSlotSelector.getItemCount())
            deckSlotSelector.setSelectedIndex(selected);
        };
    refreshSlotNames.run();
    JPanel slotControls = new JPanel(new GridLayout(0, 1, 4, 4));
    slotControls.setOpaque(false);
    slotControls.add(deckSlotSelector);
    slotControls.add(saveSlotButton);
    slotControls.add(loadSlotButton);
    slotControls.setVisible(saveToAccount);
    deckPanel.add(slotControls, BorderLayout.SOUTH);
    saveSlotButton.addActionListener(
        e -> {
          int selectedSlot = deckSlotSelector.getSelectedIndex();
          if (selectedSlot < 0) return;
          CardList deck = new CardList();
          for (int i = 0; i < catalog.size(); i++) {
            for (int copy = 0; copy < counts.getInt(i); copy++) deck.add(catalog.get(i).copy());
          }
          java.util.List<String> names = new ArrayList<>();
          for (Card card : deck) names.add(card.name);
          try {
            accountClient.saveDeckSlot(selectedSlot + 1, names);
            accountProfile = accountClient.loadProfile();
            refreshSlotNames.run();
            deckSlotSelector.setSelectedIndex(selectedSlot);
            JOptionPane.showMessageDialog(
                dialog,
                "Deck saved to Slot " + (selectedSlot + 1) + ".",
                "Deck Slot Saved",
                JOptionPane.INFORMATION_MESSAGE);
          } catch (Exception ex) {
            JOptionPane.showMessageDialog(
                dialog,
                "Could not save deck slot: " + ex.getMessage(),
                "Deck Slot Save Failed",
                JOptionPane.ERROR_MESSAGE);
          }
        });
    loadSlotButton.addActionListener(
        e -> {
          int selectedSlot = deckSlotSelector.getSelectedIndex();
          if (accountProfile == null || selectedSlot < 0) return;
          java.util.List<String> names = accountProfile.deckSlots.get(selectedSlot);
          if (names.isEmpty()) {
            JOptionPane.showMessageDialog(
                dialog,
                "Slot " + (selectedSlot + 1) + " is empty.",
                "Empty Deck Slot",
                JOptionPane.INFORMATION_MESSAGE);
            return;
          }
          try {
            loadDeckIntoBuilder.accept(cardListFromNames(names));
          } catch (Exception ex) {
            JOptionPane.showMessageDialog(
                dialog,
                "Could not load deck slot: " + ex.getMessage(),
                "Deck Slot Load Failed",
                JOptionPane.ERROR_MESSAGE);
          }
        });
    JSplitPane builderSplit = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, setTabs, deckPanel);
    builderSplit.setResizeWeight(0.75);
    builderSplit.setDividerLocation(820);
    builderSplit.setBorder(null);
    builderSplit.setBackground(BG_DARK);
    updateHeader.run();
    JPanel bottomBar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 10));
    bottomBar.setBackground(new Color(18, 22, 30));
    JButton clearBtn = new JButton("Clear All");
    styleActionButton(clearBtn, new Color(100, 105, 115), 13);
    clearBtn.addActionListener(
        e -> {
          counts.fillZeros(catalog.size());
          for (int i = 0; i < countLabels.size(); i++) {
            if (countLabels.get(i) != null) countLabels.get(i).setText("0/" + maxCopies);
          }
          updateHeader.run();
        });
    JButton randomDeckButton = new JButton("Generate Balanced Random Deck");
    styleActionButton(randomDeckButton, new Color(142, 68, 173), 13);
    randomDeckButton.setToolTipText(
        "Builds a varied deck with a balanced mana curve, creatures, spells, and keywords.");
    randomDeckButton.addActionListener(
        e ->
            loadDeckIntoBuilder.accept(
                arenaDeck
                    ? buildUnlockedArenaDeck(new Random())
                    : buildUnlockedBalancedRandomDeck(new Random())));
    JButton loadBtn = new JButton("Load Saved (.txt)");
    styleActionButton(loadBtn, new Color(41, 128, 185), 13);
    loadBtn.setVisible(!arenaDeck);
    loadBtn.addActionListener(
        e -> {
          CardList loaded = loadDeckFromFile();
          if (loaded == null) {
            JOptionPane.showMessageDialog(dialog, "No saved 40-card deck found in " + DECK_FILE);
            return;
          }
          loadDeckIntoBuilder.accept(loaded);
        });
    saveFileBtn.addActionListener(
        e -> {
          CardList toSave = new CardList();
          for (int i = 0; i < catalog.size(); i++) {
            for (int q = 0; q < counts.getInt(i); q++) toSave.add(catalog.get(i).copy());
          }
          saveDeckToFile(toSave);
          JOptionPane.showMessageDialog(dialog, "40-card deck saved to " + DECK_FILE + "!");
        });
    saveAccountBtn.addActionListener(
        e -> {
          CardList toSave = new CardList();
          for (int i = 0; i < catalog.size(); i++) {
            for (int q = 0; q < counts.getInt(i); q++) toSave.add(catalog.get(i).copy());
          }
          saveAccountDeck(toSave, true);
        });
    final CardList resultDeck = new CardList();
    confirmBtn.addActionListener(
        e -> {
          for (int i = 0; i < catalog.size(); i++) {
            for (int q = 0; q < counts.getInt(i); q++) resultDeck.add(catalog.get(i).copy());
          }
          if (saveToAccount && !saveAccountDeck(resultDeck, false)) return;
          dialog.dispose();
        });
    bottomBar.add(clearBtn);
    bottomBar.add(randomDeckButton);
    bottomBar.add(loadBtn);
    bottomBar.add(saveFileBtn);
    if (saveToAccount) bottomBar.add(saveAccountBtn);
    bottomBar.add(confirmBtn);
    dialog.add(headerLbl, BorderLayout.NORTH);
    dialog.add(builderSplit, BorderLayout.CENTER);
    dialog.add(bottomBar, BorderLayout.SOUTH);
    if (initialDeckHadLockedCards) {
      JOptionPane.showMessageDialog(
          this,
          "Locked-set cards were excluded from the starting deck. Defeat their Story Mode boss to add them.",
          "Locked Card Set",
          JOptionPane.INFORMATION_MESSAGE);
    }
    dialog.setVisible(true);
    if (resultDeck.size() == requiredDeckSize) return resultDeck;
    if (arenaDeck) {
      return initialDeck != null && isValidArenaDeck(initialDeck)
          ? initialDeck
          : buildUnlockedArenaDeck(new Random());
    }
    return currentOrStarterDeck(initialDeck);
  }

  // ==================== ACTION DISPATCHER ====================
  private void sendAction(String cmd) {
    if (isProcessingInput) return;
    isProcessingInput = true;
    selectedAttackerIdx = -1;
    try {
      if (currentMode == Mode.ONLINE_CLIENT || currentMode == Mode.ARENA_ONLINE_CLIENT) {
        if (netOut != null) netOut.println("CMD:" + cmd);
        return;
      }
      int actingPlayer = (currentMode == Mode.LOCAL_2P) ? engine.activeIdx : 0;
      boolean ok;
      synchronized (engine) {
        ok = engine.executeCommand(actingPlayer, cmd);
      }
      refreshFromEngine();
      if (currentMode == Mode.ONLINE_HOST && netOut != null) {
        netOut.println("STATE:" + engine.serializeState(1));
      } else if (currentMode == Mode.ARENA_ONLINE_HOST) {
        broadcastArenaStates();
      }
      if (ok && !engine.isGameOver()) {
        if ((currentMode == Mode.VS_COM || currentMode == Mode.STORY) && engine.activeIdx == 1) {
          endTurnBtn.setEnabled(false);
          javax.swing.Timer aiTimer = new javax.swing.Timer(650, e -> runComTurn());
          aiTimer.setRepeats(false);
          aiTimer.start();
        } else if (currentMode == Mode.ARENA_COM && engine.activeIdx != 0) {
          endTurnBtn.setEnabled(false);
          javax.swing.Timer aiTimer = new javax.swing.Timer(650, e -> runArenaComTurn());
          aiTimer.setRepeats(false);
          aiTimer.start();
        } else if (currentMode == Mode.LOCAL_2P && cmd.equals("end")) {
          JOptionPane.showMessageDialog(
              this,
              "Pass the screen to " + engine.active().name + "!\nClick OK when ready.",
              "Turn Switch",
              JOptionPane.INFORMATION_MESSAGE);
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
    // Hard AI may discard 1 lowest-value card if doing so lets it play an expensive powerhouse this
    // turn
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
            if (!comHasValidSpellTarget(c, com, human)) continue;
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
          if (!comHasValidSpellTarget(c, com, human)) continue;
          if (comDifficulty == Difficulty.HARD
              && c.type == CardType.SPELL
              && c.spellEffect == SpellEffect.HEAL
              && com.hp >= MAX_HP - 2) {
            continue;
          }
          int score = c.cost * 10 + c.attack + c.health;
          if (c.spellEffect == SpellEffect.AREA_DAMAGE) {
            score += Math.min(human.board.size(), c.attack * 2) * 8;
          }
          if (comDifficulty == Difficulty.HARD
              && c.type == CardType.SPELL
              && c.attack >= human.hp) {
            score += 500;
          }
          if (score > bestScore) {
            bestScore = score;
            chosenIdx = i;
          }
        }
      }
      if (chosenIdx != -1) {
        Card chosenCard = com.hand.get(chosenIdx);
        if (chosenCard.spellEffect == SpellEffect.CREATURE_DAMAGE
            || chosenCard.spellEffect == SpellEffect.CREATURE_HEAL
            || chosenCard.spellEffect == SpellEffect.CREATURE_UPGRADE) {
          int targetIdx = chooseComSpellTarget(chosenCard, com, human);
          played =
              targetIdx >= 0
                  && engine.executeCommand(1, "play " + chosenIdx + " " + targetIdx);
        } else {
          played = engine.executeCommand(1, "play " + chosenIdx);
        }
      }
    } while (played && !engine.isGameOver());
    // Attack decisions
    for (int i = com.board.size() - 1; i >= 0; i--) {
      if (engine.isGameOver()) break;
      Card attacker = com.board.get(i);
      if (!attacker.canAttack) continue;
      boolean mustHitTaunt =
          human.hasTaunt() && !attacker.hasAbility(Ability.OVERWHELM);
      boolean rushRestricted = attacker.summonedThisTurn && attacker.hasAbility(Ability.RUSH);
      if (comDifficulty == Difficulty.EASY) {
        IntList validTargets = new IntList();
        if (!mustHitTaunt && !rushRestricted) validTargets.add(-1);
        for (int j = 0; j < human.board.size(); j++) {
          if (mustHitTaunt && !human.board.get(j).hasAbility(Ability.TAUNT)) continue;
          validTargets.add(j);
        }
        if (!validTargets.isEmpty()) {
          int pick = validTargets.getInt(rng.nextInt(validTargets.size()));
          engine.executeCommand(1, "attack " + i + " " + pick);
        }
      } else if (comDifficulty == Difficulty.NORMAL) {
        if (!mustHitTaunt
            && !rushRestricted
            && (human.hp <= attacker.attack || human.board.isEmpty())) {
          engine.executeCommand(1, "attack " + i + " -1");
        } else {
          int target = -1;
          for (int j = 0; j < human.board.size(); j++) {
            Card candidate = human.board.get(j);
            if (mustHitTaunt && !candidate.hasAbility(Ability.TAUNT)) continue;
            if (target == -1
                || candidate.health <= attacker.attack
                || attacker.hasAbility(Ability.POISON)) {
              target = j;
              if (candidate.health <= attacker.attack || attacker.hasAbility(Ability.POISON)) break;
            }
          }
          if (target != -1) {
            engine.executeCommand(1, "attack " + i + " " + target);
          }
        }
      } else {
        int totalReadyFaceDmg = 0;
        for (Card c : com.board) {
          if (c.canAttack
              && !(c.summonedThisTurn && c.hasAbility(Ability.RUSH))
              && (!human.hasTaunt() || c.hasAbility(Ability.OVERWHELM))) {
            totalReadyFaceDmg += c.attack;
          }
        }
        if (!mustHitTaunt && !rushRestricted && totalReadyFaceDmg >= human.hp) {
          engine.executeCommand(1, "attack " + i + " -1");
        } else {
          int bestTarget = -1;
          int bestTradeScore = -999;
          for (int j = 0; j < human.board.size(); j++) {
            Card cand = human.board.get(j);
            if (mustHitTaunt && !cand.hasAbility(Ability.TAUNT)) continue;
            boolean killsEnemy =
                (cand.health <= attacker.attack)
                    || (attacker.hasAbility(Ability.POISON) && attacker.attack > 0);
            boolean survives =
                (attacker.health > cand.attack)
                    && !(cand.hasAbility(Ability.POISON) && cand.attack > 0);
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

  private void runArenaComTurn() {
    if (engine == null || engine.isGameOver() || currentMode != Mode.ARENA_COM) return;
    Player com = engine.active();
    int playerIndex = engine.activeIdx;
    Random random = new Random();
    boolean played;
    do {
      played = false;
      int chosenIndex = -1;
      int chosenScore = Integer.MIN_VALUE;
      String chosenCommand = null;
      for (int i = 0; i < com.hand.size(); i++) {
        Card card = com.hand.get(i);
        if (card.cost > com.totalMana()
            || (card.type == CardType.CREATURE && com.board.size() >= MAX_BOARD)) continue;
        String command = arenaCpuPlayCommand(playerIndex, i, card, com);
        if (command == null) continue;
        int score = card.cost * 10 + card.attack + card.health;
        if (card.spellEffect == SpellEffect.AREA_DAMAGE) score += 12;
        if (card.type == CardType.UPGRADE) score += 8;
        if (score > chosenScore) {
          chosenIndex = i;
          chosenScore = score;
          chosenCommand = command;
        }
      }
      if (chosenIndex >= 0) {
        played = engine.executeCommand(playerIndex, chosenCommand);
      }
    } while (played && !engine.isGameOver());

    for (int i = com.board.size() - 1; i >= 0 && !engine.isGameOver(); i--) {
      Card attacker = com.board.get(i);
      if (!attacker.canAttack) continue;
      int bestOpponent = -1;
      int bestTarget = -2;
      int bestScore = Integer.MIN_VALUE;
      for (int opponentIndex = 0; opponentIndex < engine.players.size(); opponentIndex++) {
        Player opponent = engine.players.get(opponentIndex);
        if (opponent == com || opponent.hp <= 0) continue;
        boolean mustHitTaunt =
            opponent.hasTaunt() && !attacker.hasAbility(Ability.OVERWHELM);
        boolean rushRestricted =
            attacker.summonedThisTurn && attacker.hasAbility(Ability.RUSH);
        if (!mustHitTaunt && !rushRestricted) {
          int faceScore =
              opponent.hp <= attacker.attack
                  ? 1000
                  : opponent.board.isEmpty() ? 20 : 0;
          if (faceScore > bestScore) {
            bestOpponent = opponentIndex;
            bestTarget = -1;
            bestScore = faceScore;
          }
        }
        for (int j = 0; j < opponent.board.size(); j++) {
          Card target = opponent.board.get(j);
          if (mustHitTaunt && !target.hasAbility(Ability.TAUNT)) continue;
          boolean killsTarget =
              target.health <= attacker.attack
                  || (attacker.hasAbility(Ability.POISON) && attacker.attack > 0);
          boolean survives =
              attacker.health > target.attack
                  && !(target.hasAbility(Ability.POISON) && target.attack > 0);
          int score = killsTarget ? 100 + target.cost * 4 + target.attack : 1;
          if (killsTarget && survives) score += 100;
          if (mustHitTaunt) score += 40;
          if (score > bestScore) {
            bestOpponent = opponentIndex;
            bestTarget = j;
            bestScore = score;
          }
        }
      }
      if (bestOpponent >= 0 && bestScore > 0) {
        engine.executeCommand(
            playerIndex, "attack " + i + " " + bestOpponent + " " + bestTarget);
      }
    }
    if (!engine.isGameOver()) engine.executeCommand(playerIndex, "end");
    refreshFromEngine();
    startComTurnIfNeeded();
  }

  private String arenaCpuPlayCommand(int playerIndex, int handIndex, Card card, Player caster) {
    if (card.type == CardType.CREATURE
        || card.spellEffect == SpellEffect.AREA_DAMAGE
        || card.spellEffect == SpellEffect.HEAL) {
      return "play " + handIndex;
    }
    if (card.spellEffect == SpellEffect.DIRECT_DAMAGE) {
      int target = -1;
      int lowestHealth = Integer.MAX_VALUE;
      for (int i = 0; i < engine.players.size(); i++) {
        Player opponent = engine.players.get(i);
        if (opponent != caster && opponent.hp > 0 && opponent.hp < lowestHealth) {
          target = i;
          lowestHealth = opponent.hp;
        }
      }
      return target < 0 ? null : "play " + handIndex + " " + target;
    }
    if (card.spellEffect == SpellEffect.CREATURE_DAMAGE) {
      int targetPlayer = -1;
      int targetCreature = -1;
      int lowestHealth = Integer.MAX_VALUE;
      for (int i = 0; i < engine.players.size(); i++) {
        Player opponent = engine.players.get(i);
        if (opponent == caster || opponent.hp <= 0) continue;
        for (int j = 0; j < opponent.board.size(); j++) {
          Card creature = opponent.board.get(j);
          if (creature.health < lowestHealth) {
            targetPlayer = i;
            targetCreature = j;
            lowestHealth = creature.health;
          }
        }
      }
      return targetPlayer < 0
          ? null
          : "play " + handIndex + " " + targetPlayer + " " + targetCreature;
    }
    if (card.spellEffect == SpellEffect.CREATURE_HEAL) {
      for (int i = 0; i < caster.board.size(); i++) {
        if (caster.board.get(i).health < caster.board.get(i).maxHealth) {
          return "play " + handIndex + " " + i;
        }
      }
      return null;
    }
    if (card.spellEffect == SpellEffect.CREATURE_UPGRADE) {
      if (caster.board.isEmpty()) return null;
      int bestTarget = 0;
      for (int i = 1; i < caster.board.size(); i++) {
        Card current = caster.board.get(i);
        Card best = caster.board.get(bestTarget);
        if (current.attack + current.maxHealth > best.attack + best.maxHealth) bestTarget = i;
      }
      return "play " + handIndex + " " + bestTarget;
    }
    return null;
  }

  private boolean comHasValidSpellTarget(Card card, Player caster, Player opponent) {
    if (card.spellEffect == SpellEffect.CREATURE_DAMAGE) return !opponent.board.isEmpty();
    if (card.spellEffect == SpellEffect.CREATURE_UPGRADE) return !caster.board.isEmpty();
    if (card.spellEffect == SpellEffect.CREATURE_HEAL) {
      for (Card creature : caster.board) {
        if (creature.health < creature.maxHealth) return true;
      }
      return false;
    }
    return true;
  }

  private int chooseComSpellTarget(Card spell, Player caster, Player opponent) {
    CardList targets =
        spell.spellEffect == SpellEffect.CREATURE_DAMAGE ? opponent.board : caster.board;
    int bestIndex = -1;
    int bestScore = Integer.MIN_VALUE;
    for (int i = 0; i < targets.size(); i++) {
      Card target = targets.get(i);
      int score;
      if (spell.spellEffect == SpellEffect.CREATURE_DAMAGE) {
        score = (target.health <= spell.attack ? 100 : 0) + target.attack * 4 - target.health;
      } else if (spell.spellEffect == SpellEffect.CREATURE_UPGRADE) {
        score = target.attack * 4 + target.maxHealth + target.cost * 2;
      } else {
        if (target.health >= target.maxHealth) continue;
        score = (target.maxHealth - target.health) * 4 + target.attack;
      }
      if (score > bestScore) {
        bestScore = score;
        bestIndex = i;
      }
    }
    return bestIndex;
  }

  // ==================== ONLINE NETWORKING ====================
  private void startHost() {
    new Thread(
            () -> {
              try {
                serverSocket = new ServerSocket(5555);
                String ip = InetAddress.getLocalHost().getHostAddress();
                SwingUtilities.invokeLater(
                    () ->
                        statusBanner.setText(
                            "Hosting on IP: " + ip + " (Port 5555) - Waiting for opponent..."));
                clientSocket = serverSocket.accept();
                netOut = new PrintWriter(clientSocket.getOutputStream(), true);
                netIn = new BufferedReader(new InputStreamReader(clientSocket.getInputStream()));
                String hello = netIn.readLine();
                StringList parts = StringList.fromSplitLimit(hello, "#", 2);
                savedP2Name = parts.get(0);
                savedP2Deck = parts.size() > 1 ? decodeList(parts.get(1)) : buildDefaultDeck();
                gameOverShown = false;
                engine = new GameEngine(savedP1Name, savedP1Deck, savedP2Name, savedP2Deck);
                performOnlineMulligans();
                SwingUtilities.invokeLater(
                    () -> {
                      mulliganPending = false;
                      mulliganWaiting = false;
                      pendingMulliganStateData = null;
                      selectedMulliganIndices.clear();
                      refreshFromEngine();
                    });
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
                    performOnlineMulligans();
                    SwingUtilities.invokeLater(
                        () -> {
                          mulliganPending = false;
                          mulliganWaiting = false;
                          pendingMulliganStateData = null;
                          selectedMulliganIndices.clear();
                          refreshFromEngine();
                        });
                    netOut.println("STATE:" + engine.serializeState(1));
                  }
                }
              } catch (IOException e) {
                SwingUtilities.invokeLater(() -> statusBanner.setText("Host session closed."));
              }
            })
        .start();
  }

  private void performOnlineMulligans() throws IOException {
    java.util.concurrent.CountDownLatch selectionLatch = new java.util.concurrent.CountDownLatch(1);
    try {
      SwingUtilities.invokeAndWait(
          () -> {
            mulliganPending = true;
            mulliganWaiting = false;
            mulliganPlayerIdx = 0;
            selectedMulliganIndices.clear();
            onlineHostMulliganLatch = selectionLatch;
            rootLayout.show(rootContainer, "BATTLE");
            refreshFromEngine();
          });
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IOException("Interrupted while opening the host's mulligan screen.", e);
    } catch (java.lang.reflect.InvocationTargetException e) {
      throw new IOException("Could not open the host's mulligan screen.", e.getCause());
    }
    try {
      selectionLatch.await();
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IOException("Interrupted while waiting for the host's mulligan choice.", e);
    }
    onlineHostMulliganLatch = null;
    netOut.println("MULLIGAN:" + engine.serializeState(1));
    String response = netIn.readLine();
    if (response == null || !response.startsWith("MULLIGAN_DONE:")) {
      throw new IOException("Opponent disconnected before choosing an opening hand.");
    }
    engine.p2.mulligan(decodeMulliganIndices(response.substring(14)));
  }

  private void startClient() {
    String ip =
        JOptionPane.showInputDialog(
            this, "Enter Host IP (use 'localhost' on same PC):", "localhost");
    if (ip == null) {
      goToHomePage();
      return;
    }
    if (ip.trim().isEmpty()) ip = "localhost";
    final String targetIp = ip.trim();
    new Thread(
            () -> {
              try {
                clientSocket = new Socket(targetIp, 5555);
                netOut = new PrintWriter(clientSocket.getOutputStream(), true);
                netIn = new BufferedReader(new InputStreamReader(clientSocket.getInputStream()));
                netOut.println(savedP2Name + "#" + GameEngine.encodeList(savedP2Deck));
                String line;
                while ((line = netIn.readLine()) != null) {
                  if (line.startsWith("MULLIGAN:")) {
                    final String stateData = line.substring(9);
                    StringList stateParts = StringList.fromSplit(stateData, "#");
                    if (stateParts.size() <= 7)
                      throw new IOException("Received an invalid opening hand.");
                    SwingUtilities.invokeLater(
                        () -> {
                          mulliganPending = true;
                          mulliganWaiting = false;
                          mulliganPlayerIdx = 1;
                          selectedMulliganIndices.clear();
                          pendingMulliganStateData = stateData;
                          renderSerializedState(stateData, false);
                        });
                  } else if (line.startsWith("STATE:")) {
                    final String stateData = line.substring(6);
                    SwingUtilities.invokeLater(
                        () -> {
                          mulliganPending = false;
                          mulliganWaiting = false;
                          pendingMulliganStateData = null;
                          selectedMulliganIndices.clear();
                          renderSerializedState(stateData, true);
                        });
                  }
                }
              } catch (IOException e) {
                SwingUtilities.invokeLater(
                    () -> {
                      JOptionPane.showMessageDialog(this, "Could not connect: " + e.getMessage());
                      goToHomePage();
                    });
              }
            })
        .start();
  }

  // ==================== VISUAL RENDERING ====================
  private void refreshFromEngine() {
    int viewerIdx =
        (currentMode == Mode.LOCAL_2P)
            ? (mulliganPending ? mulliganPlayerIdx : engine.activeIdx)
            : 0;
    String stateData;
    synchronized (engine) {
      stateData = engine.serializeState(viewerIdx);
    }
    renderSerializedState(stateData, true);
  }

  private void renderSerializedState(String data, boolean playFx) {
    StringList parts = StringList.fromSplit(data, "#");
    if (parts.size() > 16 && "ARENA".equals(parts.get(16))) {
      renderArenaSerializedState(parts, playFx);
      return;
    }
    arenaMatch = false;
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
    visibleMyFullDeck = decodeListAt(parts, 13);
    visibleOppFullDeck = decodeListAt(parts, 14);
    visibleMyDeckOwner = myInfo.get(0);
    visibleOppDeckOwner = oppInfo.get(0);
    boolean gameplayEnabled = !mulliganPending && !mulliganWaiting;
    viewDecksBtn.setEnabled(
        gameplayEnabled && !visibleMyFullDeck.isEmpty() && !visibleOppFullDeck.isEmpty());
    if (!isMyTurn
        || isOver
        || selectedAttackerIdx < 0
        || selectedAttackerIdx >= myBoard.size()
        || !myBoard.get(selectedAttackerIdx).canAttack) {
      selectedAttackerIdx = -1;
    }
    if (mulliganPending) {
      statusBanner.setText(
          "OPENING HAND: "
              + myInfo.get(0)
              + " - Click any cards to select them, then redraw or keep your hand.");
    } else if (mulliganWaiting) {
      statusBanner.setText("OPENING HAND: Waiting for the other player to finish.");
    } else {
      statusBanner.setText(log + (isMyTurn ? "  (YOUR TURN)" : "  (OPPONENT'S TURN)"));
    }
    endTurnBtn.setEnabled(gameplayEnabled && isMyTurn && !isOver);
    CardLayout actionLayout = (CardLayout) actionControlsPanel.getLayout();
    actionLayout.show(
        actionControlsPanel,
        mulliganPending ? "MULLIGAN" : mulliganWaiting ? "WAITING" : "ACTIONS");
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
    String oppManaTxt =
        (oppTempMana > 0)
            ? ("Mana: " + oppRegMana + "/" + oppInfo.get(3) + " (+" + oppTempMana + " Temp)")
            : ("Mana: " + oppRegMana + "/" + oppInfo.get(3));
    oppStatsPanel.removeAll();
    oppStatsPanel.add(makeStatBadge("OPPONENT: " + oppInfo.get(0), Color.WHITE));
    oppStatsPanel.add(
        makeStatBadge("HP: " + oppInfo.get(1) + "/" + MAX_HP, new Color(231, 76, 60)));
    oppStatsPanel.add(makeStatBadge(oppManaTxt, new Color(52, 152, 219)));
    oppStatsPanel.add(
        makeStatBadge("Hand: " + oppInfo.get(5) + " | Deck: " + oppInfo.get(4), Color.LIGHT_GRAY));
    oppStatsPanel.add(makeDiscardPileButton("OPPONENT", oppDiscard));
    // My Stats
    int myRegMana = Integer.parseInt(myInfo.get(2));
    int myTempMana = myInfo.size() > 5 ? Integer.parseInt(myInfo.get(5)) : 0;
    int myTotalMana = myRegMana + myTempMana;
    String myManaTxt =
        (myTempMana > 0)
            ? ("Mana: "
                + myRegMana
                + "/"
                + myInfo.get(3)
                + " (+"
                + myTempMana
                + " Temp = "
                + myTotalMana
                + ")")
            : ("Mana: " + myRegMana + "/" + myInfo.get(3));
    myStatsPanel.removeAll();
    myStatsPanel.add(makeStatBadge("YOU: " + myInfo.get(0), GOLD));
    myStatsPanel.add(makeStatBadge("HP: " + myInfo.get(1) + "/" + MAX_HP, new Color(46, 204, 113)));
    myStatsPanel.add(
        makeStatBadge(
            myManaTxt, myTempMana > 0 ? new Color(130, 224, 170) : new Color(52, 152, 219)));
    myStatsPanel.add(makeStatBadge("Deck: " + myInfo.get(4), Color.LIGHT_GRAY));
    myStatsPanel.add(makeDiscardPileButton("YOUR", myDiscard));
    // Check if opponent has Taunt
    boolean oppHasTaunt = false;
    for (Card c : oppBoard) {
      if (c.hasAbility(Ability.TAUNT)) {
        oppHasTaunt = true;
        break;
      }
    }
    // Opponent Board
    oppBoardPanel.removeAll();
    for (int i = 0; i < oppBoard.size(); i++) {
      final int idx = i;
      Card c = oppBoard.get(i);
      boolean selectedCanOverwhelm =
          selectedAttackerIdx >= 0
              && selectedAttackerIdx < myBoard.size()
              && myBoard.get(selectedAttackerIdx).hasAbility(Ability.OVERWHELM);
      boolean validTarget =
          isMyTurn
              && !isOver
              && selectedAttackerIdx != -1
              && (!oppHasTaunt || c.hasAbility(Ability.TAUNT) || selectedCanOverwhelm);
      validTarget = validTarget && gameplayEnabled;
      String note = "";
      if (selectedAttackerIdx != -1
          && oppHasTaunt
          && !c.hasAbility(Ability.TAUNT)
          && !selectedCanOverwhelm) {
        note = "Blocked by an enemy TAUNT creature!";
      }
      JPanel cardUI =
          createBoardCardComponent(
              c,
              true,
              false,
              validTarget,
              false,
              note,
              () -> {
                if (selectedAttackerIdx != -1) {
                  int attacker = selectedAttackerIdx;
                  selectedAttackerIdx = -1;
                  sendAction("attack " + attacker + " " + idx);
                }
              },
              null);
      oppBoardPanel.add(cardUI);
    }
    // My Board
    myBoardPanel.removeAll();
    for (int i = 0; i < myBoard.size(); i++) {
      final int idx = i;
      Card c = myBoard.get(i);
      boolean isSelected = (selectedAttackerIdx == idx);
      boolean canAct = isMyTurn && !isOver && c.canAttack;
      canAct = canAct && gameplayEnabled;
      String note =
          canAct
              ? (isSelected
                  ? c.hasAbility(Ability.OVERWHELM)
                      ? "OVERWHELM: Ignore TAUNT and attack any enemy creature or hero."
                      : "SELECTED: Click an enemy target or Attack Hero."
                  : "Left-click to select this attacker.")
              : "Cannot attack until your next turn.";
      JPanel cardUI =
          createBoardCardComponent(
              c,
              true,
              canAct,
              false,
              isSelected,
              note,
              () -> {
                if (gameplayEnabled && !isProcessingInput) {
                  selectedAttackerIdx = (selectedAttackerIdx == idx) ? -1 : idx;
                  renderSerializedState(data, false);
                }
              },
              null);
      myBoardPanel.add(cardUI);
    }
    // My Hand and opening-hand mulligan selection
    myHandPanel.removeAll();
    myHandPanel.setBorder(
        BorderFactory.createTitledBorder(
            BorderFactory.createLineBorder(GOLD),
            mulliganPending
                ? "OPENING HAND (Click cards to select for redraw)"
                : "YOUR HAND (Left-Click: Play | Right-Click: Discard for +1 Temp Mana)",
            TitledBorder.LEFT,
            TitledBorder.TOP,
            new Font("SansSerif", Font.BOLD, 11),
            GOLD));
    boolean boardFull = myBoard.size() >= MAX_BOARD;
    for (int i = 0; i < myHand.size(); i++) {
      final int idx = i;
      Card c = myHand.get(i);
      if (mulliganPending) {
        boolean selected = selectedMulliganIndices.contains(idx);
        String note =
            selected
                ? "SELECTED FOR REDRAW. Click to keep this card."
                : "Click to select this card for redraw.";
        myHandPanel.add(
            createCardComponent(
                c, false, false, false, selected, note, () -> toggleMulliganSelection(idx), null));
        continue;
      }
      boolean hasMana = c.cost <= myTotalMana;
      boolean hasSpace = c.type != CardType.CREATURE || !boardFull;
      boolean playable = gameplayEnabled && isMyTurn && !isOver && hasMana && hasSpace;
      boolean canDiscard = gameplayEnabled && isMyTurn && !isOver;
      String note;
      if (!isMyTurn) note = "Wait for your turn.";
      else if (!hasMana)
        note = "Not enough Mana (Needs " + c.cost + "). Right-click to discard for +1 Temp Mana.";
      else if (!hasSpace)
        note = "Battlefield full (Max 6). Right-click to discard for +1 Temp Mana.";
      else if (c.spellEffect == SpellEffect.CREATURE_DAMAGE
          || c.spellEffect == SpellEffect.CREATURE_HEAL
          || c.spellEffect == SpellEffect.CREATURE_UPGRADE)
        note = "Left-click to choose a creature target. Right-click to discard for +1 Temp Mana.";
      else note = "Left-click to play! Right-click to discard for +1 Temp Mana.";
      JPanel cardUI =
          createCardComponent(
              c,
              false,
              playable,
              false,
              false,
              note,
              playable
                  ? () -> {
                    selectedAttackerIdx = -1;
                    if (c.spellEffect == SpellEffect.CREATURE_DAMAGE
                        || c.spellEffect == SpellEffect.CREATURE_HEAL
                        || c.spellEffect == SpellEffect.CREATURE_UPGRADE) {
                      int targetIdx = promptCreatureSpellTarget(c, myBoard, oppBoard);
                      if (targetIdx >= 0) sendAction("play " + idx + " " + targetIdx);
                    } else {
                      sendAction("play " + idx);
                    }
                  }
                  : null,
              canDiscard
                  ? () -> {
                    selectedAttackerIdx = -1;
                    sendAction("discard " + idx);
                  }
                  : null);
      myHandPanel.add(cardUI);
    }
    boolean canHitFace = false;
    if (isMyTurn
        && !isOver
        && selectedAttackerIdx != -1
        && selectedAttackerIdx < myBoard.size()) {
      Card sel = myBoard.get(selectedAttackerIdx);
      if ((!oppHasTaunt || sel.hasAbility(Ability.OVERWHELM))
          && !(sel.summonedThisTurn && sel.hasAbility(Ability.RUSH))) {
        canHitFace = true;
      }
    }
    attackHeroBtn.setEnabled(gameplayEnabled && canHitFace);
    oppStatsPanel.revalidate();
    oppStatsPanel.repaint();
    oppBoardPanel.revalidate();
    oppBoardPanel.repaint();
    myBoardPanel.revalidate();
    myBoardPanel.repaint();
    myHandPanel.revalidate();
    myHandPanel.repaint();
    myStatsPanel.revalidate();
    myStatsPanel.repaint();
    revalidate();
    repaint();
    if (isOver && !gameOverShown) {
      gameOverShown = true;
      SoundFX.playWin();
      SwingUtilities.invokeLater(() -> handleGameOver(winner));
    }
  }

  private void renderArenaSerializedState(StringList parts, boolean playFx) {
    arenaMatch = true;
    boolean isMyTurn = Boolean.parseBoolean(parts.get(0));
    boolean isOver = Boolean.parseBoolean(parts.get(1));
    String winner =
        new String(Base64.getUrlDecoder().decode(parts.get(2)), StandardCharsets.UTF_8);
    String log = parts.get(3);
    if (playFx) triggerVisualFX(parts.get(4));
    if (!isOver) gameOverShown = false;

    ArenaPlayerView me = ArenaPlayerView.deserialize(parts.get(5));
    CardList myHand = decodeList(parts.get(7));
    CardList myBoard = decodeList(parts.get(8));
    visibleArenaMyBoard = myBoard;
    StringList opponentInfo = StringList.fromSplit(parts.get(9), "!");
    StringList opponentBoardData = StringList.fromSplit(parts.get(10), "!");
    StringList opponentDiscardData = StringList.fromSplit(parts.get(13), "!");
    StringList opponentDeckData = StringList.fromSplit(parts.get(15), "!");
    arenaOpponents = new ArrayList<>();
    for (int i = 0; i < opponentInfo.size(); i++) {
      ArenaPlayerView opponent = ArenaPlayerView.deserialize(opponentInfo.get(i));
      if (i < opponentBoardData.size()) opponent.board = decodeList(opponentBoardData.get(i));
      if (i < opponentDiscardData.size()) opponent.discard = decodeList(opponentDiscardData.get(i));
      if (i < opponentDeckData.size()) opponent.fullDeck = decodeList(opponentDeckData.get(i));
      arenaOpponents.add(opponent);
    }

    String historyRaw = parts.get(11);
    CardList myDiscard = decodeListAt(parts, 12);
    visibleMyFullDeck = decodeListAt(parts, 14);
    visibleOppFullDeck =
        arenaOpponents.isEmpty() ? new CardList() : arenaOpponents.get(0).fullDeck;
    visibleMyDeckOwner = me.name;
    visibleOppDeckOwner =
        arenaOpponents.isEmpty() ? "OPPONENT" : arenaOpponents.get(0).name;
    viewDecksBtn.setEnabled(
        !mulliganPending
            && !mulliganWaiting
            && !visibleMyFullDeck.isEmpty()
            && !visibleOppFullDeck.isEmpty());

    if (!isMyTurn
        || isOver
        || selectedAttackerIdx < 0
        || selectedAttackerIdx >= myBoard.size()
        || !myBoard.get(selectedAttackerIdx).canAttack) {
      selectedAttackerIdx = -1;
    }
    int activeIndex = Integer.parseInt(parts.get(18));
    String activeName = me.playerIndex == activeIndex ? me.name : "";
    for (ArenaPlayerView opponent : arenaOpponents) {
      if (opponent.playerIndex == activeIndex) activeName = opponent.name;
    }
    statusBanner.setText(
        log
            + (isOver
                ? "  (WINNER: " + winner + ")"
                : isMyTurn ? "  (YOUR TURN)" : "  (" + activeName + "'S TURN)"));
    endTurnBtn.setEnabled(!isOver && isMyTurn && !mulliganPending && !mulliganWaiting);
    ((CardLayout) actionControlsPanel.getLayout())
        .show(actionControlsPanel, mulliganPending ? "MULLIGAN" : "ACTIONS");

    if (!historyRaw.equals("NONE")) {
      StringList entries = StringList.fromSplit(historyRaw, "~");
      StringBuilder logText = new StringBuilder();
      for (String entry : entries) logText.append("> ").append(entry).append("\n\n");
      battleLogArea.setText(logText.toString());
      battleLogArea.setCaretPosition(battleLogArea.getDocument().getLength());
    }

    oppStatsPanel.removeAll();
    for (ArenaPlayerView opponent : arenaOpponents) {
      String stateText = opponent.alive ? "" : " ELIMINATED";
      oppStatsPanel.add(
          makeStatBadge(opponent.name + stateText, opponent.alive ? Color.WHITE : Color.GRAY));
      oppStatsPanel.add(
          makeStatBadge(
              "HP: " + opponent.hp + "/" + opponent.maxHp,
              opponent.alive ? new Color(231, 76, 60) : Color.GRAY));
      if (opponent.alive) {
        String mana =
            opponent.tempMana > 0
                ? "Mana: " + opponent.mana + "/" + opponent.maxMana + " (+" + opponent.tempMana + ")"
                : "Mana: " + opponent.mana + "/" + opponent.maxMana;
        oppStatsPanel.add(makeStatBadge(mana, new Color(52, 152, 219)));
      }
    }

    myStatsPanel.removeAll();
    String myMana =
        me.tempMana > 0
            ? "Mana: " + me.mana + "/" + me.maxMana + " (+" + me.tempMana + " Temp)"
            : "Mana: " + me.mana + "/" + me.maxMana;
    myStatsPanel.add(makeStatBadge("YOU: " + me.name, GOLD));
    myStatsPanel.add(
        makeStatBadge("HP: " + me.hp + "/" + me.maxHp, new Color(46, 204, 113)));
    myStatsPanel.add(
        makeStatBadge(myMana, me.tempMana > 0 ? new Color(130, 224, 170) : new Color(52, 152, 219)));
    myStatsPanel.add(makeStatBadge("Deck: " + me.deckSize, Color.LIGHT_GRAY));
    myStatsPanel.add(makeDiscardPileButton("YOUR", myDiscard));

    oppBoardPanel.removeAll();
    oppBoardPanel.setLayout(new BoxLayout(oppBoardPanel, BoxLayout.Y_AXIS));
    for (ArenaPlayerView opponent : arenaOpponents) {
      JPanel opponentArea = new JPanel(new BorderLayout(3, 3));
      opponentArea.setBackground(BOARD_BG);
      opponentArea.setBorder(
          BorderFactory.createTitledBorder(
              BorderFactory.createLineBorder(
                  opponent.alive ? new Color(150, 50, 50) : Color.GRAY),
              opponent.name
                  + (opponent.alive
                      ? "  |  " + opponent.hp + "/" + opponent.maxHp + " HP"
                      : "  |  ELIMINATED"),
              TitledBorder.LEFT,
              TitledBorder.TOP,
              new Font("SansSerif", Font.BOLD, 10),
              Color.LIGHT_GRAY));
      JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 7, 3));
      row.setBackground(BOARD_BG);
      boolean opponentHasTaunt = opponent.alive && opponent.board.stream()
          .anyMatch(card -> card.hasAbility(Ability.TAUNT));
      for (int i = 0; i < opponent.board.size(); i++) {
        final int creatureIndex = i;
        Card creature = opponent.board.get(i);
        boolean selectedCanOverwhelm =
            selectedAttackerIdx >= 0
                && selectedAttackerIdx < myBoard.size()
                && myBoard.get(selectedAttackerIdx).hasAbility(Ability.OVERWHELM);
        boolean validTarget =
            isMyTurn
                && !isOver
                && opponent.alive
                && selectedAttackerIdx >= 0
                && (!opponentHasTaunt
                    || creature.hasAbility(Ability.TAUNT)
                    || selectedCanOverwhelm);
        row.add(
            createBoardCardComponent(
                creature,
                true,
                false,
                validTarget,
                false,
                "",
                () -> {
                  if (selectedAttackerIdx >= 0) {
                    int attackerIndex = selectedAttackerIdx;
                    selectedAttackerIdx = -1;
                    sendAction(
                        "attack "
                            + attackerIndex
                            + " "
                            + opponent.playerIndex
                            + " "
                            + creatureIndex);
                  }
                },
                null));
      }
      if (opponent.board.isEmpty()) {
        JLabel emptyBoard = new JLabel("No creatures");
        emptyBoard.setForeground(Color.GRAY);
        row.add(emptyBoard);
      }
      opponentArea.add(row, BorderLayout.CENTER);
      oppBoardPanel.add(opponentArea);
    }

    myBoardPanel.removeAll();
    for (int i = 0; i < myBoard.size(); i++) {
      final int creatureIndex = i;
      Card creature = myBoard.get(i);
      boolean selected = selectedAttackerIdx == i;
      boolean canAttack =
          isMyTurn && !isOver && !mulliganPending && !mulliganWaiting && creature.canAttack;
      myBoardPanel.add(
          createBoardCardComponent(
              creature,
              true,
              canAttack,
              false,
              selected,
              canAttack
                  ? selected
                      ? "Choose an opponent's creature or player to attack."
                      : "Select this creature to attack."
                  : "Cannot attack until your next turn.",
              () -> {
                if (!isProcessingInput && isMyTurn && creature.canAttack) {
                  selectedAttackerIdx = selectedAttackerIdx == creatureIndex ? -1 : creatureIndex;
                  renderSerializedState(String.join("#", parts), false);
                }
              },
              null));
    }

    myHandPanel.removeAll();
    myHandPanel.setBorder(
        BorderFactory.createTitledBorder(
            BorderFactory.createLineBorder(GOLD),
            "ARENA HAND  |  Left-Click: Play  |  Right-Click: Discard",
            TitledBorder.LEFT,
            TitledBorder.TOP,
            new Font("SansSerif", Font.BOLD, 11),
            GOLD));
    boolean boardFull = myBoard.size() >= MAX_BOARD;
    for (int i = 0; i < myHand.size(); i++) {
      final int handIndex = i;
      Card card = myHand.get(i);
      boolean hasMana = card.cost <= me.mana + me.tempMana;
      boolean playable = isMyTurn && !isOver && hasMana && (card.type != CardType.CREATURE || !boardFull);
      boolean canDiscard = isMyTurn && !isOver;
      myHandPanel.add(
          createCardComponent(
              card,
              false,
              playable,
              false,
              false,
              playable
                  ? "Left-click to play. Right-click to discard for +1 Temp Mana."
                  : "Wait for your turn or enough Mana.",
              playable
                  ? () -> {
                    if (card.spellEffect == SpellEffect.DIRECT_DAMAGE) {
                      int target = promptArenaOpponent();
                      if (target >= 0) sendAction("play " + handIndex + " " + target);
                    } else if (card.spellEffect == SpellEffect.CREATURE_DAMAGE) {
                      int[] target = promptArenaCreatureTarget(card);
                      if (target != null) {
                        sendAction(
                            "play "
                                + handIndex
                                + " "
                                + target[0]
                                + " "
                                + target[1]);
                      }
                    } else if (card.spellEffect == SpellEffect.CREATURE_HEAL
                        || card.spellEffect == SpellEffect.CREATURE_UPGRADE) {
                      int target = promptCreatureSpellTarget(card, myBoard, new CardList());
                      if (target >= 0) sendAction("play " + handIndex + " " + target);
                    } else {
                      sendAction("play " + handIndex);
                    }
                  }
                  : null,
              canDiscard ? () -> sendAction("discard " + handIndex) : null));
    }

    boolean canHitPlayer = false;
    if (isMyTurn && !isOver && selectedAttackerIdx >= 0 && selectedAttackerIdx < myBoard.size()) {
      Card attacker = myBoard.get(selectedAttackerIdx);
      if (!attacker.summonedThisTurn || !attacker.hasAbility(Ability.RUSH)) {
        for (ArenaPlayerView opponent : arenaOpponents) {
          if (opponent.alive
              && (!opponent.board.stream().anyMatch(card -> card.hasAbility(Ability.TAUNT))
                  || attacker.hasAbility(Ability.OVERWHELM))) {
            canHitPlayer = true;
            break;
          }
        }
      }
    }
    attackHeroBtn.setEnabled(isMyTurn && !isOver && canHitPlayer);
    viewDecksBtn.setEnabled(
        !visibleMyFullDeck.isEmpty() && !visibleOppFullDeck.isEmpty() && !mulliganPending);
    oppStatsPanel.revalidate();
    oppStatsPanel.repaint();
    oppBoardPanel.revalidate();
    oppBoardPanel.repaint();
    myBoardPanel.revalidate();
    myBoardPanel.repaint();
    myHandPanel.revalidate();
    myHandPanel.repaint();
    myStatsPanel.revalidate();
    myStatsPanel.repaint();
    revalidate();
    repaint();
    if (isOver && !gameOverShown) {
      gameOverShown = true;
      SoundFX.playWin();
      SwingUtilities.invokeLater(() -> handleGameOver(winner));
    }
  }

  private int promptArenaOpponent() {
    StringList options = new StringList();
    IntList playerIndices = new IntList();
    for (ArenaPlayerView opponent : arenaOpponents) {
      if (!opponent.alive) continue;
      options.add(opponent.name + " (" + opponent.hp + "/" + opponent.maxHp + " HP)");
      playerIndices.add(opponent.playerIndex);
    }
    if (options.isEmpty()) return -1;
    Object selected =
        JOptionPane.showInputDialog(
            this,
            "Choose a living opponent:",
            "Choose Target",
            JOptionPane.QUESTION_MESSAGE,
            null,
            options.toObjArray(),
            options.get(0));
    return selected == null ? -1 : playerIndices.getInt(options.indexOf(selected.toString()));
  }

  private int promptArenaAttackOpponent(int attackerIndex) {
    if (attackerIndex < 0 || attackerIndex >= visibleArenaMyBoard.size()) {
      return -1;
    }
    Card attacker = visibleArenaMyBoard.get(attackerIndex);
    StringList options = new StringList();
    IntList playerIndices = new IntList();
    for (ArenaPlayerView opponent : arenaOpponents) {
      if (!opponent.alive
          || (opponent.board.stream().anyMatch(card -> card.hasAbility(Ability.TAUNT))
              && !attacker.hasAbility(Ability.OVERWHELM))) {
        continue;
      }
      options.add(opponent.name + " (" + opponent.hp + "/" + opponent.maxHp + " HP)");
      playerIndices.add(opponent.playerIndex);
    }
    if (options.isEmpty()) return -1;
    Object selected =
        JOptionPane.showInputDialog(
            this,
            "Choose a living opponent:",
            "Choose Target",
            JOptionPane.QUESTION_MESSAGE,
            null,
            options.toObjArray(),
            options.get(0));
    return selected == null ? -1 : playerIndices.getInt(options.indexOf(selected.toString()));
  }

  private int[] promptArenaCreatureTarget(Card spell) {
    StringList options = new StringList();
    java.util.List<int[]> targets = new ArrayList<>();
    for (ArenaPlayerView opponent : arenaOpponents) {
      if (!opponent.alive) continue;
      for (int i = 0; i < opponent.board.size(); i++) {
        Card creature = opponent.board.get(i);
        options.add(
            opponent.name
                + " - "
                + creature.name
                + " ("
                + creature.attack
                + " ATK, "
                + creature.health
                + "/"
                + creature.maxHealth
                + " HP)");
        targets.add(new int[] {opponent.playerIndex, i});
      }
    }
    if (options.isEmpty()) {
      JOptionPane.showMessageDialog(
          this,
          "There are no living opponents' creatures to target.",
          spell.name,
          JOptionPane.INFORMATION_MESSAGE);
      return null;
    }
    Object selected =
        JOptionPane.showInputDialog(
            this,
            "Choose an opponent's creature:",
            spell.name,
            JOptionPane.QUESTION_MESSAGE,
            null,
            options.toObjArray(),
            options.get(0));
    return selected == null ? null : targets.get(options.indexOf(selected.toString()));
  }

  private int promptCreatureSpellTarget(Card spell, CardList myBoard, CardList oppBoard) {
    boolean healing = spell.spellEffect == SpellEffect.CREATURE_HEAL;
    boolean upgrading = spell.spellEffect == SpellEffect.CREATURE_UPGRADE;
    CardList targets = healing || upgrading ? myBoard : oppBoard;
    IntList targetIndices = new IntList();
    StringList options = new StringList();
    for (int i = 0; i < targets.size(); i++) {
      Card target = targets.get(i);
      if (healing && target.health >= target.maxHealth) continue;
      targetIndices.add(i);
      options.add(target.name + " (" + target.attack + " ATK, " + target.health + "/" + target.maxHealth + " HP)");
    }
    if (options.isEmpty()) {
      JOptionPane.showMessageDialog(
          this,
          upgrading
              ? "There are no friendly creatures to upgrade."
              : healing
                  ? "There are no damaged friendly creatures to heal."
                  : "There are no enemy creatures to damage.",
          "No Valid Target",
          JOptionPane.INFORMATION_MESSAGE);
      return -1;
    }
    Object selected =
        JOptionPane.showInputDialog(
            this,
            upgrading
                ? "Choose a friendly creature to upgrade:"
                : healing
                    ? "Choose a friendly creature to heal:"
                    : "Choose an enemy creature to damage:",
            spell.name,
            JOptionPane.QUESTION_MESSAGE,
            null,
            options.toObjArray(),
            options.get(0));
    if (selected == null) return -1;
    return targetIndices.getInt(options.indexOf(selected.toString()));
  }

  private JButton makeDiscardPileButton(String owner, CardList discard) {
    JButton button = new JButton(owner + " DISCARD (" + discard.size() + ")");
    styleActionButton(button, new Color(52, 73, 94), 11);
    button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    button.addActionListener(e -> showDiscardPile(owner, discard));
    return button;
  }

  private void showDiscardPile(String owner, CardList discard) {
    showCardGallery(
        owner + " DISCARD PILE",
        "No cards in the discard pile.",
        "In the discard pile.",
        discard);
  }

  private void showCardGallery(
      String title, String emptyMessage, String cardNote, CardList cardList) {
    JDialog dialog =
        new JDialog(this, title + " (" + cardList.size() + " cards)", true);
    JPanel cards = new JPanel();
    cards.setLayout(new BoxLayout(cards, BoxLayout.Y_AXIS));
    cards.setBackground(BOARD_BG);
    cards.setBorder(new EmptyBorder(10, 10, 10, 10));
    if (cardList.isEmpty()) {
      JLabel emptyLabel = new JLabel(emptyMessage, SwingConstants.CENTER);
      emptyLabel.setForeground(Color.WHITE);
      emptyLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
      cards.add(emptyLabel);
    } else {
      for (int start = 0; start < cardList.size(); start += 3) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 8));
        row.setBackground(BOARD_BG);
        for (int i = start; i < Math.min(start + 3, cardList.size()); i++) {
          row.add(
              createCardComponent(
                  cardList.get(i), false, false, false, false, cardNote, null, null));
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

  private static CardList buildDeckFromCounts(CardList catalog, IntList counts) {
    CardList deck = new CardList();
    for (int i = 0; i < catalog.size(); i++) {
      for (int copy = 0; copy < counts.getInt(i); copy++) {
        deck.add(catalog.get(i).copy());
      }
    }
    return deck;
  }

  private void showCardSpecifications(Card card, Component parent) {
    JPanel details = new JPanel(new BorderLayout(12, 8));
    details.setBackground(BOARD_BG);
    details.setBorder(new EmptyBorder(10, 10, 10, 10));
    JPanel cardPreview = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
    cardPreview.setOpaque(false);
    cardPreview.add(
        createCardComponent(card, false, false, false, false, "Card details.", null, null));
    details.add(cardPreview, BorderLayout.WEST);
    StringBuilder specifications =
        new StringBuilder(card.name)
            .append("\n")
            .append(card.cost)
            .append(" mana  |  ")
            .append(card.rarity)
            .append("  |  ")
            .append(card.set)
            .append("\n\n");
    if (card.type == CardType.CREATURE) {
      specifications
          .append("CREATURE  |  ATK ")
          .append(card.attack)
          .append("  |  HP ")
          .append(card.health)
          .append("\n\n");
      if (card.abilities.isEmpty()) {
        specifications.append("No special keyword.");
      } else {
        for (Ability ability : card.abilities) {
          specifications.append(getAbilityDefinition(ability)).append("\n\n");
        }
      }
    } else if (card.type == CardType.UPGRADE) {
      specifications.append("UPGRADE\n\n").append(card.getSpellDescription());
    } else {
      specifications
          .append(
              card.spellEffect == SpellEffect.AREA_DAMAGE
                  ? "AREA SPELL"
                  : card.spellEffect == SpellEffect.CREATURE_DAMAGE
                          || card.spellEffect == SpellEffect.CREATURE_HEAL
                      ? "TARGETED SPELL"
                      : "SPELL")
          .append("\n\n")
          .append(card.getSpellDescription());
    }
    JTextArea description = new JTextArea(specifications.toString());
    description.setEditable(false);
    description.setLineWrap(false);
    description.setFont(new Font("SansSerif", Font.PLAIN, 14));
    description.setForeground(Color.WHITE);
    description.setBackground(BOARD_BG);
    description.setBorder(new EmptyBorder(8, 8, 8, 8));
    int lineCount = specifications.toString().split("\n", -1).length;
    int longestLine = 0;
    for (String line : specifications.toString().split("\n", -1)) {
      longestLine = Math.max(longestLine, line.length());
    }
    int textWidth = Math.max(500, Math.min(820, longestLine * 8 + 24));
    int dialogHeight = Math.max(300, Math.min(440, lineCount * 26 + 120));
    details.setPreferredSize(new Dimension(textWidth + 170, dialogHeight));
    JScrollPane descriptionScroll = new JScrollPane(description);
    descriptionScroll.setHorizontalScrollBarPolicy(
        ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);
    descriptionScroll.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED);
    details.add(descriptionScroll, BorderLayout.CENTER);
    JOptionPane.showMessageDialog(
        parent, details, "Card Specifications", JOptionPane.PLAIN_MESSAGE);
  }

  private void showDeckLists() {
    if (visibleMyFullDeck.isEmpty() || visibleOppFullDeck.isEmpty()) {
      JOptionPane.showMessageDialog(
          this,
          "Deck lists are not available for this match.",
          "Deck Lists Unavailable",
          JOptionPane.INFORMATION_MESSAGE);
      return;
    }
    if (deckListsDialog == null || !deckListsDialog.isDisplayable()) {
      deckListsDialog = new JDialog(this, "Match Deck Lists", false);
      deckListsDialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
    } else {
      deckListsDialog.getContentPane().removeAll();
    }
    JTabbedPane deckTabs = new JTabbedPane();
    deckTabs.addTab("Your Deck", buildDeckListView(visibleMyDeckOwner, visibleMyFullDeck));
    deckTabs.addTab("Opponent's Deck", buildDeckListView(visibleOppDeckOwner, visibleOppFullDeck));
    deckListsDialog.add(deckTabs, BorderLayout.CENTER);
    deckListsDialog.setSize(720, 600);
    deckListsDialog.setLocationRelativeTo(this);
    deckListsDialog.setVisible(true);
  }

  private JScrollPane buildDeckListView(String owner, CardList deck) {
    JPanel cards = new JPanel();
    cards.setLayout(new BoxLayout(cards, BoxLayout.Y_AXIS));
    cards.setBackground(BOARD_BG);
    cards.setBorder(new EmptyBorder(10, 10, 10, 10));
    if (deck.isEmpty()) {
      JLabel emptyMessage = new JLabel("No cards in this deck.", SwingConstants.CENTER);
      emptyMessage.setForeground(Color.WHITE);
      emptyMessage.setAlignmentX(Component.CENTER_ALIGNMENT);
      cards.add(emptyMessage);
    } else {
      for (int start = 0; start < deck.size(); start += 3) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 8));
        row.setBackground(BOARD_BG);
        for (int i = start; i < Math.min(start + 3, deck.size()); i++) {
          row.add(
              createCardComponent(
                  deck.get(i), false, false, false, false, "In " + owner + "'s deck.", null, null));
        }
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, row.getPreferredSize().height));
        row.setAlignmentX(Component.CENTER_ALIGNMENT);
        cards.add(row);
      }
    }
    cards.setBorder(
        BorderFactory.createTitledBorder(
            BorderFactory.createLineBorder(GOLD),
            owner + " DECK (" + deck.size() + " cards)",
            TitledBorder.LEFT,
            TitledBorder.TOP,
            new Font("SansSerif", Font.BOLD, 12),
            GOLD));
    JScrollPane scroll = new JScrollPane(cards);
    scroll.getVerticalScrollBar().setUnitIncrement(16);
    return scroll;
  }

  private void handleGameOver(String winner) {
    if (!winner.equals("Draw!")) {
      String accountPlayerName =
          currentMode == Mode.ONLINE_CLIENT || currentMode == Mode.ARENA_ONLINE_CLIENT
              ? savedP2Name
              : savedP1Name;
      boolean resultRecorded = true;
      try {
        accountClient.recordResult(winner.equals(accountPlayerName));
      } catch (Exception e) {
        resultRecorded = false;
        JOptionPane.showMessageDialog(
            this,
            "Could not save match result: " + e.getMessage(),
            "Progress Save Failed",
            JOptionPane.ERROR_MESSAGE);
      }
      if (resultRecorded) {
        try {
          accountProfile = accountClient.loadProfile();
          updateAccountDisplay();
        } catch (Exception e) {
          JOptionPane.showMessageDialog(
              this,
              "Match result was recorded, but account progress could not be refreshed: "
                  + e.getMessage(),
              "Account Refresh Failed",
              JOptionPane.ERROR_MESSAGE);
        }
      }
    }
    if (currentMode == Mode.STORY) {
      boolean won = winner.equals(savedP1Name);
      String rewardMessage = "";
      if (won) {
        StoryBattle completedBattle = STORY_BATTLES[storyChapter - 1];
        boolean rewardWasUnlocked =
            completedBattle.rewardSet == null || isCardSetUnlocked(completedBattle.rewardSet);
        storyUnlockedChapter = Math.max(storyUnlockedChapter, storyChapter + 1);
        saveStoryProgress();
        if (!rewardWasUnlocked) {
          rewardMessage =
              "\n\nCARD SET UNLOCKED: "
                  + completedBattle.rewardSet.toString().replace('_', ' ');
        }
      }
      if (won && storyChapter == STORY_BATTLES.length) {
        StringList finalOpts = new StringList();
        Collections.addAll(finalOpts, "Replay Final Chapter", "Return to Home Page", "Exit");
        int choice =
            JOptionPane.showOptionDialog(
                this,
                "TIMELINE RESTORED!\n\nYou defeated "
                    + STORY_BATTLES[storyChapter - 1].rival
                    + " and completed all five worlds."
                    + rewardMessage,
                "Story Complete",
                JOptionPane.DEFAULT_OPTION,
                JOptionPane.INFORMATION_MESSAGE,
                null,
                finalOpts.toObjArray(),
                finalOpts.get(0));
        if (choice == 0) startStoryChapter();
        else if (choice == 1) goToHomePage();
        else System.exit(0);
        return;
      }
      if (won) {
        StringList nextOpts = new StringList();
        Collections.addAll(
            nextOpts, "Next Chapter", "Replay This Chapter", "Return to Home Page", "Exit");
        int choice =
            JOptionPane.showOptionDialog(
                this,
                "CHAPTER " + storyChapter + " COMPLETE!\n\nWinner: " + winner + rewardMessage,
                "Victory",
                JOptionPane.DEFAULT_OPTION,
                JOptionPane.INFORMATION_MESSAGE,
                null,
                nextOpts.toObjArray(),
                nextOpts.get(0));
        if (choice == 0) {
          storyChapter++;
          startStoryChapter();
        } else if (choice == 1) startStoryChapter();
        else if (choice == 2) goToHomePage();
        else System.exit(0);
        return;
      }
      StringList retryOpts = new StringList();
      Collections.addAll(
          retryOpts,
          "Retry Chapter",
          "Choose Another Unlocked Chapter",
          "Return to Home Page",
          "Exit");
      int choice =
          JOptionPane.showOptionDialog(
              this,
              "CHAPTER " + storyChapter + " FAILED!\n\nWinner: " + winner,
              "Defeat",
              JOptionPane.DEFAULT_OPTION,
              JOptionPane.WARNING_MESSAGE,
              null,
              retryOpts.toObjArray(),
              retryOpts.get(0));
      if (choice == 0) startStoryChapter();
      else if (choice == 1) launchStory();
      else if (choice == 2) goToHomePage();
      else System.exit(0);
      return;
    }
    StringList endOpts = new StringList();
    boolean canRematch =
        currentMode != Mode.ARENA_ONLINE_HOST && currentMode != Mode.ARENA_ONLINE_CLIENT;
    if (canRematch) endOpts.add("Rematch");
    endOpts.add("Return to Home Page");
    endOpts.add("Exit");
    int choice =
        JOptionPane.showOptionDialog(
            this,
            "GAME OVER!\nWinner: " + winner + "\n\nWhat would you like to do next?",
            "Match Finished",
            JOptionPane.DEFAULT_OPTION,
            JOptionPane.INFORMATION_MESSAGE,
            null,
            endOpts.toObjArray(),
            endOpts.get(0));
    if (choice == 0) {
      if (currentMode == Mode.ONLINE_CLIENT) {
        if (netOut != null) netOut.println("REMATCH");
      } else if (currentMode == Mode.ONLINE_HOST) {
        gameOverShown = false;
        selectedAttackerIdx = -1;
        engine = new GameEngine(savedP1Name, savedP1Deck, savedP2Name, savedP2Deck);
        refreshFromEngine();
        if (netOut != null) netOut.println("STATE:" + engine.serializeState(1));
      } else if (currentMode == Mode.ARENA_COM) {
        engine = new GameEngine(savedArenaNames, savedArenaDecks);
        startArenaMatch();
      } else {
        startOfflineMatch();
      }
    } else if (choice == (canRematch ? 1 : 0)) {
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

  private static String encodeMulliganIndices(IntList indices) {
    StringBuilder result = new StringBuilder();
    for (int i = 0; i < indices.size(); i++) {
      if (i > 0) result.append(",");
      result.append(indices.getInt(i));
    }
    return result.toString();
  }

  private static IntList decodeMulliganIndices(String raw) throws IOException {
    IntList indices = new IntList();
    if (raw.isEmpty()) return indices;
    try {
      for (String index : raw.split(",")) indices.add(Integer.parseInt(index));
    } catch (NumberFormatException e) {
      throw new IOException("Received an invalid mulligan selection.", e);
    }
    return indices;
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

  private void attachCardInteraction(
      Component comp, String tooltipHtml, Runnable onLeftClick, Runnable onRightClick) {
    if (comp instanceof JComponent) {
      JComponent component = (JComponent) comp;
      if (component.getToolTipText() == null) component.setToolTipText(tooltipHtml);
    }
    if (onLeftClick != null || onRightClick != null) {
      comp.addMouseListener(
          new MouseAdapter() {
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

  private JPanel createBoardCardComponent(
      Card c,
      boolean rotateWhenUnready,
      boolean highlightGreen,
      boolean highlightRed,
      boolean selected,
      String extraNote,
      Runnable onLeftClick,
      Runnable onRightClick) {
    JPanel stack = new JPanel();
    stack.setOpaque(false);
    stack.setLayout(new BoxLayout(stack, BoxLayout.Y_AXIS));
    stack.add(
        createCardComponent(
            c,
            rotateWhenUnready,
            highlightGreen,
            highlightRed,
            selected,
            extraNote,
            onLeftClick,
            onRightClick));
    for (String upgradeName : c.attachedUpgrades) {
      JLabel upgradeBadge = new JLabel("+ " + upgradeName, SwingConstants.CENTER);
      upgradeBadge.setOpaque(true);
      upgradeBadge.setBackground(CARD_UPGRADE);
      upgradeBadge.setForeground(new Color(210, 255, 225));
      upgradeBadge.setFont(new Font("SansSerif", Font.BOLD, 9));
      upgradeBadge.setBorder(new EmptyBorder(2, 4, 2, 4));
      upgradeBadge.setToolTipText(upgradeName);
      upgradeBadge.setAlignmentX(Component.CENTER_ALIGNMENT);
      stack.add(upgradeBadge);
    }
    return stack;
  }

  private JPanel createCardComponent(
      Card c,
      boolean rotateWhenUnready,
      boolean highlightGreen,
      boolean highlightRed,
      boolean selected,
      String extraNote,
      Runnable onLeftClick,
      Runnable onRightClick) {
    JPanel p = new JPanel(new BorderLayout());
    // Slightly more compact width so 6 creatures + 8 hand cards fit cleanly on screen
    p.setPreferredSize(new Dimension(128, 152));
    p.setBackground(
        c.type == CardType.CREATURE
            ? CARD_CREATURE
            : c.type == CardType.UPGRADE ? CARD_UPGRADE : CARD_SPELL);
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
    } else if (c.hasAbility(Ability.TAUNT)) {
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
    JPanel textBox = new JPanel(new GridLayout(c.type == CardType.CREATURE ? 2 : 3, 1));
    textBox.setOpaque(false);
    String abilityText =
        c.type == CardType.CREATURE
            ? c.getKeywordText()
            : c.type == CardType.UPGRADE
                ? "UPGRADE"
                : c.spellEffect == SpellEffect.AREA_DAMAGE
                ? "AOE"
                : c.spellEffect == SpellEffect.CREATURE_DAMAGE
                        || c.spellEffect == SpellEffect.CREATURE_HEAL
                    ? "TARGET"
                    : "SPELL";
    JLabel abilityLbl = new JLabel(abilityText, SwingConstants.CENTER);
    abilityLbl.setFont(new Font("SansSerif", Font.BOLD, 10));
    if (c.hasAbility(Ability.TAUNT)) abilityLbl.setForeground(new Color(215, 220, 230));
    else if (c.hasAbility(Ability.RUSH)) abilityLbl.setForeground(new Color(241, 196, 15));
    else if (c.hasAbility(Ability.LIFESTEAL)) abilityLbl.setForeground(new Color(255, 105, 180));
    else if (c.hasAbility(Ability.POISON)) abilityLbl.setForeground(new Color(46, 204, 113));
    else if (c.hasAbility(Ability.PIERCING)) abilityLbl.setForeground(new Color(255, 145, 70));
    else if (c.hasAbility(Ability.OVERWHELM))
      abilityLbl.setForeground(new Color(187, 143, 206));
    else if (c.type == CardType.UPGRADE)
      abilityLbl.setForeground(new Color(88, 214, 141));
    else if (c.spellEffect == SpellEffect.AREA_DAMAGE)
      abilityLbl.setForeground(new Color(241, 196, 15));
    else abilityLbl.setForeground(Color.LIGHT_GRAY);
    textBox.add(abilityLbl);
    if (c.type != CardType.CREATURE) {
      String effectText;
      if (c.type == CardType.UPGRADE)
        effectText = "+" + c.attack + " ATK / +" + c.health + " HP";
      else if (c.spellEffect == SpellEffect.AREA_DAMAGE) effectText = c.attack + " DAMAGE";
      else if (c.spellEffect == SpellEffect.HEAL
          || c.spellEffect == SpellEffect.CREATURE_HEAL) effectText = "Heal " + c.health + " HP";
      else effectText = "Deal " + c.attack + " Dmg";
      JLabel effectLbl = new JLabel(effectText, SwingConstants.CENTER);
      effectLbl.setForeground(Color.WHITE);
      effectLbl.setFont(new Font("SansSerif", Font.PLAIN, 10));
      textBox.add(effectLbl);
    }
    JLabel rarityLbl = new JLabel(new RarityIcon(c.rarity), SwingConstants.CENTER);
    rarityLbl.setToolTipText(c.rarity.toString());
    rarityLbl.getAccessibleContext().setAccessibleName(c.rarity.toString() + " rarity");
    textBox.add(rarityLbl);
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
