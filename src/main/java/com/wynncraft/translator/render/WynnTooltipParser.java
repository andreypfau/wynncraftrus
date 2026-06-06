package com.wynncraft.translator.render;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.network.chat.Component;

public class WynnTooltipParser {
   public static final Pattern HEALTH_PATTERN = Pattern.compile("^§4❤ Health: ([+-]?\\d+)(?:§r)?$");
   public static final Pattern ATTACK_SPEED_PATTERN = Pattern.compile("^§7(.+ Attack Speed)(?:§r)?$");
   public static final Pattern DAMAGE_PATTERN = Pattern.compile("^§.([\\uE005\\uE001\\uE003\\uE004\\uE002\\uE000✤✦❉✹❋]+) (.+) Damage: (\\d+)-(\\d+)(?:§r)?$");
   public static final Pattern DEFENCE_PATTERN = Pattern.compile("^§.([\\uE001\\uE003\\uE004\\uE002\\uE000✤✦❉✹❋]+) (.+)§7 Defence: ([+-]?\\d+)(?:§r)?$");
   public static final Pattern IDENTIFICATION_STAT_PATTERN = Pattern.compile(
      "^§[ac]([+-]?\\d+)(%| tier|/[35]s)?(?:§8/([+-]?\\d+)(?:%| tier|/[35]s)?)?(?:§[24](\\*{1,3}))? ?§7 ?(.*)$"
   );
   public static final Pattern TIER_AND_TYPE_PATTERN = Pattern.compile(
      "^(§fNormal|§eUnique|§dRare|§bLegendary|§cFabled|§5Mythic|§aSet|§3Crafted) ([A-Za-z\\d _]+)(?: §8)?(?:\\[(\\d+)(?:/(\\d+) Durability)?\\])?(?:§r)?$"
   );
   public static final Pattern TIER_AND_TYPE_FRUMA_PATTERN = Pattern.compile(
      "^§?[edbcf5a3]?(NORMAL|UNIQUE|RARE|LEGENDARY|FABLED|MYTHIC|SET|CRAFTED)\\s*§?[7l]?(HELMET|CHESTPLATE|LEGGINGS|BOOTS|RING|BRACELET|NECKLACE|BOW|WAND|SPEAR|DAGGER|RELIK)(?:§r)?$",
      2
   );
   public static final Pattern FRUMA_STAT_VALUE_PATTERN = Pattern.compile("^§?[a7]?([A-Za-z][A-Za-z ]+[A-Za-z])\\s{2,}([+-]?\\d+%?)(?:§r)?$");
   public static final Pattern FRUMA_VALUE_STAT_PATTERN = Pattern.compile("^§?[ac]?([+-]\\d+%?)\\s+§?7?([A-Za-z][A-Za-z ]*[A-Za-z])(?:§r)?$");
   public static final Pattern POWDER_PATTERN = Pattern.compile("^§7\\[(\\d+)/(\\d+)\\] Powder Slots(?: \\[§(.*)§7\\])?(?:§r)?$");
   public static final Pattern MIN_LEVEL_PATTERN = Pattern.compile("^§([ca])([✖✔]) ?§7 ?Combat Lv\\. Min: (?:§f)?(\\d+)(?:§r)?$");
   public static final Pattern COMBAT_LEVEL_FRUMA_PATTERN = Pattern.compile("^[✔✓]?\\s*Combat Level\\s+(\\d+)$");
   public static final Pattern CLASS_REQ_PATTERN = Pattern.compile("^§([ca])([✖✔]) ?§7 ?Class Req: (?:§f)?(.+)/(.+)(?:§r)?$");
   public static final Pattern SKILL_REQ_PATTERN = Pattern.compile("^§([ca])([✖✔]) ?§7 ?([a-zA-Z]+) Min: (?:§f)?(\\d+)(?:§r)?$");
   public static final Pattern QUEST_REQ_PATTERN = Pattern.compile("^§([ca])([✖✔]) ?§7 ?Quest Req: (.+)(?:§r)?$");
   public static final Pattern QUEST_FRUMA_PATTERN = Pattern.compile("^[✔✓]\\s*Quest\\s+(.+?)(?:\\s*\\(Lv\\.?\\s*(\\d+)\\))?(?:§r)?$");
   public static final Pattern SET_PATTERN = Pattern.compile("§a(.+) Set §7\\((\\d)/(\\d)\\)");
   public static final Pattern ELEMENTAL_DEFENCES_PATTERN = Pattern.compile("^Elemental Defences?(.*)$", 2);
   public static final Pattern ELEMENTAL_VALUES_PATTERN = Pattern.compile("^[+-]\\d+(?:\\s+[+-]\\d+)+$");
   public static final Pattern SHINY_STAT_PATTERN = Pattern.compile("^§f⬡ §7([a-zA-Z ]+): §f(\\d+)(?:§8 \\[(\\d+)\\])?$");
   public static final Pattern SKILL_UPGRADE_HEADER_PATTERN = Pattern.compile("^Upgrade your (Intelligence|Strength|Dexterity|Defence|Agility) skill$");
   public static final Pattern SKILL_NOW_NEXT_PATTERN = Pattern.compile("^(\\d+\\.?\\d*)%\\s*>+\\s*(\\d+\\.?\\d*)%$");
   public static final Pattern SKILL_POINTS_PATTERN = Pattern.compile("^(\\d+) points?\\s+(\\d+) points?$");
   public static final Pattern SPELL_COST_REDUCTION_PATTERN = Pattern.compile("^Spell Cost Reduction: (\\d+\\.?\\d*)%$");

   public static WynnTooltipParser.ParsedTooltip parseTooltip(List<Component> tooltipLines) {
      ArrayList<WynnTooltipParser.ParsedLine> parsedLines = new ArrayList<>();
      String itemName = "";
      String tier = "";
      String itemType = "";
      boolean isGear = false;
      boolean isConsumable = false;
      boolean isSkillUpgrade = false;

      for (int i = 0; i < tooltipLines.size(); i++) {
         Component line = tooltipLines.get(i);
         String text = line.getString();
         String cleanText = stripFormatting(text);
         if (i == 0) {
            itemName = cleanText;
            parsedLines.add(new WynnTooltipParser.ParsedLine(WynnTooltipParser.LineType.ITEM_NAME, text, cleanText, "", cleanText, "", "", true, null, line));
         } else {
            WynnTooltipParser.ParsedLine parsed = parseLine(text, cleanText, line);
            parsedLines.add(parsed);
            if (parsed.type == WynnTooltipParser.LineType.TIER_AND_TYPE && parsed.matcher != null) {
               tier = parsed.matcher.group(1);
               itemType = parsed.matcher.group(2);
               isGear = true;
            }

            if (cleanText.contains("Upgrade your") && cleanText.contains("skill")) {
               isSkillUpgrade = true;
            }
         }
      }

      return new WynnTooltipParser.ParsedTooltip(parsedLines, itemName, tier, itemType, isGear, isConsumable, isSkillUpgrade);
   }

   private static WynnTooltipParser.ParsedLine parseLine(String text, String cleanText, Component originalTextObject) {
      if (cleanText.trim().isEmpty()) {
         return new WynnTooltipParser.ParsedLine(WynnTooltipParser.LineType.EMPTY, text, cleanText, "", "", "", "", true, null, originalTextObject);
      }

      Matcher matcher = HEALTH_PATTERN.matcher(text);
      if (matcher.matches()) {
         return new WynnTooltipParser.ParsedLine(
            WynnTooltipParser.LineType.HEALTH, text, cleanText, "§4❤ ", "Health", matcher.group(1), "", true, matcher, originalTextObject
         );
      }

      matcher = ATTACK_SPEED_PATTERN.matcher(text);
      if (matcher.matches()) {
         return new WynnTooltipParser.ParsedLine(
            WynnTooltipParser.LineType.ATTACK_SPEED, text, cleanText, "§7", matcher.group(1), "", "", true, matcher, originalTextObject
         );
      }

      matcher = DAMAGE_PATTERN.matcher(text);
      if (matcher.matches()) {
         String symbol = matcher.group(1);
         String damageType = matcher.group(2);
         String range = matcher.group(3) + "-" + matcher.group(4);
         return new WynnTooltipParser.ParsedLine(
            WynnTooltipParser.LineType.DAMAGE, text, cleanText, symbol + " ", damageType + " Damage", range, "", true, matcher, originalTextObject
         );
      }

      matcher = DEFENCE_PATTERN.matcher(text);
      if (matcher.matches()) {
         String symbol = matcher.group(1);
         String element = matcher.group(2);
         String value = matcher.group(3);
         return new WynnTooltipParser.ParsedLine(
            WynnTooltipParser.LineType.DEFENCE, text, cleanText, symbol + " ", element + " Defence", value, "", true, matcher, originalTextObject
         );
      }

      matcher = TIER_AND_TYPE_PATTERN.matcher(text);
      if (matcher.matches()) {
         return new WynnTooltipParser.ParsedLine(
            WynnTooltipParser.LineType.TIER_AND_TYPE, text, cleanText, "", matcher.group(1) + " " + matcher.group(2), "", "", true, matcher, originalTextObject
         );
      }

      matcher = TIER_AND_TYPE_FRUMA_PATTERN.matcher(cleanText);
      if (matcher.matches()) {
         String tierVal = matcher.group(1).toUpperCase();
         String type = matcher.group(2).toUpperCase();
         return new WynnTooltipParser.ParsedLine(
            WynnTooltipParser.LineType.TIER_TYPE_FRUMA, text, cleanText, "", tierVal + " " + type, tierVal, type, true, matcher, originalTextObject
         );
      }

      matcher = COMBAT_LEVEL_FRUMA_PATTERN.matcher(cleanText);
      if (matcher.matches()) {
         String level = matcher.group(1);
         return new WynnTooltipParser.ParsedLine(
            WynnTooltipParser.LineType.COMBAT_LEVEL_FRUMA, text, cleanText, "§a✔ §7", "Combat Level", level, "", true, matcher, originalTextObject
         );
      }

      matcher = MIN_LEVEL_PATTERN.matcher(text);
      if (matcher.matches()) {
         boolean met = matcher.group(2).equals("✔");
         return new WynnTooltipParser.ParsedLine(
            WynnTooltipParser.LineType.COMBAT_LEVEL_REQ,
            text,
            cleanText,
            met ? "§a✔ §7" : "§c✖ §7",
            "Combat Lv. Min",
            matcher.group(3),
            "",
            met,
            matcher,
            originalTextObject
         );
      }

      matcher = CLASS_REQ_PATTERN.matcher(text);
      if (matcher.matches()) {
         boolean met = matcher.group(2).equals("✔");
         String classes = matcher.group(3) + "/" + matcher.group(4);
         return new WynnTooltipParser.ParsedLine(
            WynnTooltipParser.LineType.CLASS_REQ, text, cleanText, met ? "§a✔ §7" : "§c✖ §7", "Class Req", classes, "", met, matcher, originalTextObject
         );
      }

      matcher = SKILL_REQ_PATTERN.matcher(text);
      if (matcher.matches()) {
         boolean met = matcher.group(2).equals("✔");
         String skillName = matcher.group(3);
         return new WynnTooltipParser.ParsedLine(
            WynnTooltipParser.LineType.SKILL_REQ,
            text,
            cleanText,
            met ? "§a✔ §7" : "§c✖ §7",
            skillName + " Min",
            matcher.group(4),
            "",
            met,
            matcher,
            originalTextObject
         );
      }

      matcher = QUEST_REQ_PATTERN.matcher(text);
      if (matcher.matches()) {
         boolean met = matcher.group(2).equals("✔");
         return new WynnTooltipParser.ParsedLine(
            WynnTooltipParser.LineType.QUEST_REQ,
            text,
            cleanText,
            met ? "§a✔ §7" : "§c✖ §7",
            "Quest Req",
            matcher.group(3),
            "",
            met,
            matcher,
            originalTextObject
         );
      }

      matcher = QUEST_FRUMA_PATTERN.matcher(cleanText);
      if (matcher.matches()) {
         String questName = matcher.group(1).trim();
         String level = matcher.group(2);
         Object levelSuffix = level != null ? " (Lv. " + level + ")" : "";
         return new WynnTooltipParser.ParsedLine(
            WynnTooltipParser.LineType.QUEST_FRUMA, text, cleanText, "§a✔ §7", questName, questName, (String)levelSuffix, true, matcher, originalTextObject
         );
      }

      matcher = POWDER_PATTERN.matcher(text);
      if (matcher.matches()) {
         return new WynnTooltipParser.ParsedLine(
            WynnTooltipParser.LineType.POWDER_SLOTS,
            text,
            cleanText,
            "§7",
            "Powder Slots",
            "[" + matcher.group(1) + "/" + matcher.group(2) + "]",
            "",
            true,
            matcher,
            originalTextObject
         );
      }

      matcher = SET_PATTERN.matcher(text);
      if (matcher.matches()) {
         return new WynnTooltipParser.ParsedLine(
            WynnTooltipParser.LineType.SET_INFO,
            text,
            cleanText,
            "§a",
            matcher.group(1) + " Set",
            "(" + matcher.group(2) + "/" + matcher.group(3) + ")",
            "",
            true,
            matcher,
            originalTextObject
         );
      }

      matcher = SHINY_STAT_PATTERN.matcher(text);
      if (matcher.matches()) {
         return new WynnTooltipParser.ParsedLine(
            WynnTooltipParser.LineType.SHINY_STAT, text, cleanText, "§f⬡ §7", matcher.group(1), matcher.group(2), "", true, matcher, originalTextObject
         );
      }

      matcher = IDENTIFICATION_STAT_PATTERN.matcher(text);
      if (matcher.matches()) {
         String value = matcher.group(1);
         String unit = matcher.group(2) != null ? matcher.group(2) : "";
         String statName = matcher.group(5);
         String prefix = text.startsWith("§a") ? "§a" : "§c";
         return new WynnTooltipParser.ParsedLine(
            WynnTooltipParser.LineType.IDENTIFICATION, text, cleanText, prefix, statName, value, unit, true, matcher, originalTextObject
         );
      }

      matcher = FRUMA_VALUE_STAT_PATTERN.matcher(cleanText);
      if (matcher.matches()) {
         String value = matcher.group(1);
         String statName = matcher.group(2);
         String unit = value.endsWith("%") ? "%" : "";
         String numValue = value.replace("%", "");
         String prefix = numValue.startsWith("-") ? "§c" : "§a";
         return new WynnTooltipParser.ParsedLine(
            WynnTooltipParser.LineType.FRUMA_STAT, text, cleanText, prefix, statName, numValue, unit, true, matcher, originalTextObject
         );
      }

      matcher = FRUMA_STAT_VALUE_PATTERN.matcher(cleanText);
      if (matcher.matches()) {
         String statName = matcher.group(1);
         String value = matcher.group(2);
         String unit = value.endsWith("%") ? "%" : "";
         String numValue = value.replace("%", "");
         String prefix = numValue.startsWith("-") ? "§c" : "§a";
         return new WynnTooltipParser.ParsedLine(
            WynnTooltipParser.LineType.FRUMA_STAT, text, cleanText, prefix, statName, numValue, unit, true, matcher, originalTextObject
         );
      }

      matcher = SKILL_UPGRADE_HEADER_PATTERN.matcher(cleanText);
      if (matcher.matches()) {
         String skillName = matcher.group(1);
         return new WynnTooltipParser.ParsedLine(
            WynnTooltipParser.LineType.SKILL_UPGRADE_HEADER,
            text,
            cleanText,
            "",
            "Upgrade your " + skillName + " skill",
            skillName,
            "",
            true,
            matcher,
            originalTextObject
         );
      }

      matcher = SKILL_NOW_NEXT_PATTERN.matcher(cleanText);
      if (matcher.matches()) {
         String nowValue = matcher.group(1);
         String nextValue = matcher.group(2);
         return new WynnTooltipParser.ParsedLine(
            WynnTooltipParser.LineType.SKILL_NOW_NEXT_VALUES,
            text,
            cleanText,
            "",
            nowValue + "% → " + nextValue + "%",
            nowValue,
            nextValue,
            true,
            matcher,
            originalTextObject
         );
      }

      matcher = SKILL_POINTS_PATTERN.matcher(cleanText);
      if (matcher.matches()) {
         String nowPoints = matcher.group(1);
         String nextPoints = matcher.group(2);
         return new WynnTooltipParser.ParsedLine(
            WynnTooltipParser.LineType.SKILL_POINTS,
            text,
            cleanText,
            "",
            nowPoints + " очков → " + nextPoints + " очков",
            nowPoints,
            nextPoints,
            true,
            matcher,
            originalTextObject
         );
      }

      matcher = SPELL_COST_REDUCTION_PATTERN.matcher(cleanText);
      if (matcher.matches()) {
         String value = matcher.group(1);
         return new WynnTooltipParser.ParsedLine(
            WynnTooltipParser.LineType.SPELL_COST_REDUCTION,
            text,
            cleanText,
            "§a",
            "Снижение стоимости заклинаний",
            value + "%",
            "",
            true,
            matcher,
            originalTextObject
         );
      }

      if (cleanText.contains("Left-Click to add")
         || cleanText.contains("Right-Click to remove")
         || cleanText.contains("Hold Shift")
         || cleanText.contains("inside a town")) {
         return new WynnTooltipParser.ParsedLine(
            WynnTooltipParser.LineType.SKILL_INSTRUCTION, text, cleanText, "", cleanText, "", "", true, null, originalTextObject
         );
      }

      if (!cleanText.contains("Each point in this skill")
         && !cleanText.contains("increase")
         && !cleanText.contains("reduce")
         && !cleanText.contains("damage you")
         && !cleanText.contains("mana")) {
         matcher = ELEMENTAL_DEFENCES_PATTERN.matcher(cleanText);
         if (matcher.matches()) {
            String suffix = matcher.group(1);
            return new WynnTooltipParser.ParsedLine(
               WynnTooltipParser.LineType.ELEMENTAL_DEFENCES, text, cleanText, "", "Elemental Defences", suffix.trim(), "", true, matcher, originalTextObject
            );
         } else if (!text.startsWith("§8") && !text.startsWith("§7")) {
            matcher = ELEMENTAL_VALUES_PATTERN.matcher(cleanText);
            return matcher.matches()
               ? new WynnTooltipParser.ParsedLine(
                  WynnTooltipParser.LineType.ELEMENTAL_VALUES, text, cleanText, "", cleanText, "", "", false, matcher, originalTextObject
               )
               : new WynnTooltipParser.ParsedLine(WynnTooltipParser.LineType.UNKNOWN, text, cleanText, "", cleanText, "", "", true, null, originalTextObject);
         } else {
            return new WynnTooltipParser.ParsedLine(WynnTooltipParser.LineType.LORE, text, cleanText, "", cleanText, "", "", true, null, originalTextObject);
         }
      } else {
         return new WynnTooltipParser.ParsedLine(
            WynnTooltipParser.LineType.SKILL_DESCRIPTION, text, cleanText, "", cleanText, "", "", true, null, originalTextObject
         );
      }
   }

   public static String stripFormatting(String text) {
      if (text == null) {
         return "";
      }

      StringBuilder result = new StringBuilder();
      boolean skipNext = false;

      for (int i = 0; i < text.length(); i++) {
         char c = text.charAt(i);
         if (skipNext) {
            skipNext = false;
         } else if (c == 167 || c == 167) {
            skipNext = true;
         } else if (c < '\ue000' || c > '\uf8ff') {
            if (Character.isHighSurrogate(c)) {
               if (i + 1 < text.length() && Character.isLowSurrogate(text.charAt(i + 1))) {
                  i++;
               }
            } else {
               result.append(c);
            }
         }
      }

      return result.toString().trim();
   }

   public enum LineType {
      ITEM_NAME,
      TIER_AND_TYPE,
      EMPTY,
      HEALTH,
      ATTACK_SPEED,
      DAMAGE,
      DEFENCE,
      IDENTIFICATION,
      POWDER_SLOTS,
      COMBAT_LEVEL_REQ,
      CLASS_REQ,
      SKILL_REQ,
      QUEST_REQ,
      SET_INFO,
      SHINY_STAT,
      ELEMENTAL_DEFENCES,
      ELEMENTAL_VALUES,
      LORE,
      COMBAT_LEVEL_FRUMA,
      TIER_TYPE_FRUMA,
      FRUMA_STAT,
      QUEST_FRUMA,
      SKILL_UPGRADE_HEADER,
      SKILL_NOW_NEXT,
      SKILL_NOW_NEXT_VALUES,
      SKILL_POINTS,
      SKILL_DESCRIPTION,
      SPELL_COST_REDUCTION,
      SKILL_INSTRUCTION,
      UNKNOWN;
   }

   public static class ParsedLine {
      public final WynnTooltipParser.LineType type;
      public final String originalText;
      public final String cleanText;
      public final String prefix;
      public final String mainText;
      public final String value;
      public final String suffix;
      public final boolean requirementMet;
      public final Matcher matcher;
      public final Component originalTextObject;

      public ParsedLine(
         WynnTooltipParser.LineType type,
         String originalText,
         String cleanText,
         String prefix,
         String mainText,
         String value,
         String suffix,
         boolean requirementMet,
         Matcher matcher
      ) {
         this(type, originalText, cleanText, prefix, mainText, value, suffix, requirementMet, matcher, null);
      }

      public ParsedLine(
         WynnTooltipParser.LineType type,
         String originalText,
         String cleanText,
         String prefix,
         String mainText,
         String value,
         String suffix,
         boolean requirementMet,
         Matcher matcher,
         Component originalTextObject
      ) {
         this.type = type;
         this.originalText = originalText;
         this.cleanText = cleanText;
         this.prefix = prefix;
         this.mainText = mainText;
         this.value = value;
         this.suffix = suffix;
         this.requirementMet = requirementMet;
         this.matcher = matcher;
         this.originalTextObject = originalTextObject;
      }
   }

   public static class ParsedTooltip {
      public final List<WynnTooltipParser.ParsedLine> lines;
      public final String itemName;
      public final String tier;
      public final String itemType;
      public final boolean isGear;
      public final boolean isConsumable;
      public final boolean isSkillUpgrade;

      public ParsedTooltip(
         List<WynnTooltipParser.ParsedLine> lines, String itemName, String tier, String itemType, boolean isGear, boolean isConsumable, boolean isSkillUpgrade
      ) {
         this.lines = lines;
         this.itemName = itemName;
         this.tier = tier;
         this.itemType = itemType;
         this.isGear = isGear;
         this.isConsumable = isConsumable;
         this.isSkillUpgrade = isSkillUpgrade;
      }
   }
}
