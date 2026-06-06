package com.wynncraft.translator.render;

import com.wynncraft.translator.translation.TranslationManager;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.PlainTextContents.LiteralContents;

public class WynnTooltipBuilder {
   private final TranslationManager translationManager;
   private static final FontDescription DEFAULT_FONT = FontDescription.DEFAULT;

   public WynnTooltipBuilder(TranslationManager translationManager) {
      this.translationManager = translationManager;
   }

   public List<Component> buildTranslatedTooltip(WynnTooltipParser.ParsedTooltip parsed) {
      ArrayList<Component> result = new ArrayList<>();

      for (WynnTooltipParser.ParsedLine line : parsed.lines) {
         Component translatedLine = this.translateLine(line, parsed.isSkillUpgrade);
         if (translatedLine != null) {
            result.add(translatedLine);
         }
      }

      return result;
   }

   private Component translateLine(WynnTooltipParser.ParsedLine line, boolean isSkillUpgrade) {
      switch (line.type) {
         case EMPTY:
            if (line.originalTextObject != null) {
               return this.deepClone(line.originalTextObject);
            }

            return Component.empty();
         case ITEM_NAME:
            if (line.originalTextObject != null) {
               return this.deepClone(line.originalTextObject);
            }

            return this.createColoredComponent(line.originalText);
         case TIER_AND_TYPE:
            return this.translateTierAndType(line);
         case HEALTH:
            return this.translateHealth(line);
         case ATTACK_SPEED:
            return this.translateAttackSpeed(line);
         case DAMAGE:
            return this.translateDamage(line);
         case DEFENCE:
            return this.translateDefence(line);
         case IDENTIFICATION:
            return this.translateIdentification(line);
         case COMBAT_LEVEL_REQ:
            return this.translateCombatLevelReq(line);
         case CLASS_REQ:
            return this.translateClassReq(line);
         case SKILL_REQ:
            return this.translateSkillReq(line);
         case QUEST_REQ:
            return this.translateQuestReq(line);
         case POWDER_SLOTS:
            return this.translatePowderSlots(line);
         case SET_INFO:
            return this.translateSetInfo(line);
         case SHINY_STAT:
            return this.translateShinyStat(line);
         case ELEMENTAL_DEFENCES:
            return this.translateElementalDefences(line);
         case ELEMENTAL_VALUES:
            if (line.originalTextObject != null) {
               return this.deepClone(line.originalTextObject);
            }

            return this.createColoredComponent(line.originalText);
         case LORE:
            return this.translateLore(line);
         case TIER_TYPE_FRUMA:
            return this.translateTierTypeFruma(line);
         case COMBAT_LEVEL_FRUMA:
            return this.translateCombatLevelFruma(line);
         case FRUMA_STAT:
            return this.translateFrumaStat(line);
         case QUEST_FRUMA:
            return this.translateQuestFruma(line);
         case SKILL_UPGRADE_HEADER:
            return this.translateSkillUpgradeHeader(line);
         case SKILL_NOW_NEXT_VALUES:
            return this.translateSkillNowNextValues(line);
         case SKILL_POINTS:
            return this.translateSkillPoints(line);
         case SKILL_DESCRIPTION:
            return this.translateSkillDescription(line);
         case SPELL_COST_REDUCTION:
            return this.translateSpellCostReduction(line);
         case SKILL_INSTRUCTION:
            return this.translateSkillInstruction(line);
         default:
            return this.translateUnknown(line);
      }
   }

   private Component translateTierAndType(WynnTooltipParser.ParsedLine line) {
      if (line.matcher == null) {
         return this.createColoredComponent(line.originalText);
      }

      String tierWithColor = line.matcher.group(1);
      String itemType = line.matcher.group(2);
      Object rerollInfo = "";
      if (line.matcher.group(3) != null) {
         String rerolls = line.matcher.group(3);
         String durability = line.matcher.group(4);
         rerollInfo = durability != null ? " §8[" + rerolls + "/" + durability + " Durability]" : " §8[" + rerolls + "]";
      }

      String translatedType;
      if ((translatedType = this.translationManager.translateItem(itemType.toUpperCase())) == null || translatedType.equals(itemType.toUpperCase())) {
         translatedType = this.translationManager.translateItem(itemType);
      }

      if (translatedType == null) {
         translatedType = itemType;
      }

      String tierName;
      String translatedTier;
      if ((translatedTier = this.translationManager.translateItem((tierName = WynnTooltipParser.stripFormatting(tierWithColor)).toUpperCase())) == null
         || translatedTier.equals(tierName.toUpperCase())) {
         translatedTier = tierName;
      }

      String tierColor = this.extractColorCode(tierWithColor);
      return this.createColoredComponent(tierColor + translatedTier + " §7" + translatedType + (String)rerollInfo);
   }

   private Component translateHealth(WynnTooltipParser.ParsedLine line) {
      String translated = this.translationManager.translateItem("Health");
      if (translated == null) {
         translated = "Здоровье";
      }

      return this.createColoredComponent("§4❤ " + translated + ": " + line.value);
   }

   private Component translateAttackSpeed(WynnTooltipParser.ParsedLine line) {
      String translated = this.translationManager.translateItem(line.mainText);
      if (translated == null) {
         translated = line.mainText;
      }

      return this.createColoredComponent("§7" + translated);
   }

   private Component translateDamage(WynnTooltipParser.ParsedLine line) {
      if (line.matcher == null) {
         return this.createColoredComponent(line.originalText);
      }

      String originalStart = this.extractPrefix(line.originalText);
      String damageType = line.matcher.group(2);
      Object translatedType = this.translationManager.translateItem(damageType + " Damage");
      if (translatedType == null) {
         translatedType = this.translationManager.translateItem(damageType);
         String damageWord;
         translatedType = translatedType != null
            ? (String)translatedType + " " + ((damageWord = this.translationManager.translateItem("Damage")) != null ? damageWord : "Урон")
            : damageType + " Damage";
      }

      String range = line.matcher.group(3) + "-" + line.matcher.group(4);
      return this.createColoredComponent(originalStart + (String)translatedType + ": " + range);
   }

   private Component translateDefence(WynnTooltipParser.ParsedLine line) {
      if (line.matcher == null) {
         return this.createColoredComponent(line.originalText);
      }

      String originalStart = this.extractPrefix(line.originalText);
      String element = line.matcher.group(2);
      String value = line.matcher.group(3);
      String translatedElement = this.translationManager.translateItem(element);
      if (translatedElement == null) {
         translatedElement = element;
      }

      String translatedDefence;
      if ((translatedDefence = this.translationManager.translateItem("Defence")) == null) {
         translatedDefence = "Защита";
      }

      return this.createColoredComponent(originalStart + translatedElement + " §7" + translatedDefence + ": " + value);
   }

   private Component translateIdentification(WynnTooltipParser.ParsedLine line) {
      String statName = line.mainText;
      String value = line.value;
      String unit = line.suffix;
      String translatedStat = this.translationManager.translateItem(statName);
      if (translatedStat == null) {
         translatedStat = statName;
      }

      String color = "§a";
      if (value.startsWith("-")) {
         color = "§c";
      }

      return this.createColoredComponent(color + value + unit + " §7" + translatedStat);
   }

   private Component translateCombatLevelReq(WynnTooltipParser.ParsedLine line) {
      String prefix = line.requirementMet ? "§a✔ §7" : "§c✖ §7";
      String translated = this.translationManager.translateItem("Combat Lv. Min");
      if (translated == null) {
         translated = "Боевой Ур. Мин";
      }

      return this.createColoredComponent(prefix + translated + ": §f" + line.value);
   }

   private Component translateClassReq(WynnTooltipParser.ParsedLine line) {
      String prefix = line.requirementMet ? "§a✔ §7" : "§c✖ §7";
      String translated = this.translationManager.translateItem("Class Req");
      if (translated == null) {
         translated = "Класс";
      }

      String classes = line.value;
      String[] classParts = classes.split("/");
      StringBuilder translatedClasses = new StringBuilder();

      for (int i = 0; i < classParts.length; i++) {
         String translatedClass = this.translationManager.translateItem(classParts[i].trim());
         if (translatedClass == null) {
            translatedClass = classParts[i].trim();
         }

         translatedClasses.append(translatedClass);
         if (i < classParts.length - 1) {
            translatedClasses.append("/");
         }
      }

      return this.createColoredComponent(prefix + translated + ": §f" + translatedClasses);
   }

   private Component translateSkillReq(WynnTooltipParser.ParsedLine line) {
      String prefix = line.requirementMet ? "§a✔ §7" : "§c✖ §7";
      String skillName = line.mainText.replace(" Min", "");
      Object translated = this.translationManager.translateItem(skillName + " Min");
      if (translated == null) {
         String translatedSkill = this.translationManager.translateItem(skillName);
         if (translatedSkill == null) {
            translatedSkill = skillName;
         }

         String translatedMin;
         if ((translatedMin = this.translationManager.translateItem("Min")) == null) {
            translatedMin = "Мин";
         }

         translated = translatedMin + ". " + translatedSkill;
      }

      return this.createColoredComponent(prefix + (String)translated + ": §f" + line.value);
   }

   private Component translateQuestReq(WynnTooltipParser.ParsedLine line) {
      String prefix = line.requirementMet ? "§a✔ §7" : "§c✖ §7";
      String translatedLabel = this.translationManager.translateItem("Quest Req");
      if (translatedLabel == null) {
         translatedLabel = "Квест";
      }

      String questName = line.value;
      String translatedQuest;
      if ((translatedQuest = this.translationManager.translateItem(line.value)) == null) {
         translatedQuest = questName;
      }

      return this.createColoredComponent(prefix + translatedLabel + ": §f" + translatedQuest);
   }

   private Component translatePowderSlots(WynnTooltipParser.ParsedLine line) {
      String translated = this.translationManager.translateItem("Powder Slots");
      if (translated == null) {
         translated = "Слоты Порошков";
      }

      Object powderMarkers = "";
      if (line.matcher != null && line.matcher.group(3) != null) {
         powderMarkers = " [§" + line.matcher.group(3) + "§7]";
      }

      return this.createColoredComponent("§7" + line.value + " " + translated + (String)powderMarkers);
   }

   private Component translateSetInfo(WynnTooltipParser.ParsedLine line) {
      String translated = this.translationManager.translateItem("Set");
      if (translated == null) {
         translated = "Набор";
      }

      String setName = line.mainText.replace(" Set", "");
      return this.createColoredComponent("§a" + setName + " " + translated + " §7" + line.value);
   }

   private Component translateElementalDefences(WynnTooltipParser.ParsedLine line) {
      String translated = this.translationManager.translateItem("Elemental Defences");
      if (translated == null) {
         translated = this.translationManager.translateItem("Elemental Defenses");
      }

      if (translated == null) {
         translated = "Элементальные Защиты";
      }

      String originalText = line.originalText;
      int startOfValues = -1;

      for (String variant : new String[]{"Elemental Defences", "Elemental Defenses"}) {
         int idx = originalText.indexOf(variant);
         if (idx >= 0) {
            startOfValues = idx + variant.length();
            break;
         }
      }

      Object valuesWithIcons = "";
      if (startOfValues > 0 && startOfValues < originalText.length()) {
         valuesWithIcons = originalText.substring(startOfValues);
      }

      if (((String)valuesWithIcons).isEmpty() && !line.value.isEmpty()) {
         valuesWithIcons = " " + line.value;
      }

      return this.createColoredComponent(translated + (String)valuesWithIcons);
   }

   private Component translateShinyStat(WynnTooltipParser.ParsedLine line) {
      String translated = this.translationManager.translateItem(line.mainText);
      if (translated == null) {
         translated = line.mainText;
      }

      Object extra = "";
      if (line.matcher != null && line.matcher.group(3) != null) {
         extra = " §8[" + line.matcher.group(3) + "]";
      }

      return this.createColoredComponent("§f⬡ §7" + translated + ": §f" + line.value + (String)extra);
   }

   private Component translateTierTypeFruma(WynnTooltipParser.ParsedLine line) {
      String tier = line.value;
      String type = line.suffix;
      String translatedTier = this.translationManager.translateItem(tier);
      if (translatedTier == null || translatedTier.equals(tier)) {
         translatedTier = this.translationManager.translateItem(tier.substring(0, 1) + tier.substring(1).toLowerCase());
      }

      if (translatedTier == null) {
         translatedTier = tier;
      }

      String translatedType;
      if ((translatedType = this.translationManager.translateItem(type)) == null || translatedType.equals(type)) {
         translatedType = this.translationManager.translateItem(type.substring(0, 1) + type.substring(1).toLowerCase());
      }

      if (translatedType == null) {
         translatedType = type;
      }

      String tierColor = this.getTierColor(tier);
      return this.createColoredComponent(tierColor + translatedTier + " §7" + translatedType);
   }

   private String getTierColor(String tier) {
      switch (tier.toUpperCase()) {
         case "NORMAL":
            return "§f";
         case "UNIQUE":
            return "§e";
         case "RARE":
            return "§d";
         case "LEGENDARY":
            return "§b";
         case "FABLED":
            return "§c";
         case "MYTHIC":
            return "§5";
         case "SET":
            return "§a";
         case "CRAFTED":
            return "§3";
         default:
            return "§7";
      }
   }

   private Component translateCombatLevelFruma(WynnTooltipParser.ParsedLine line) {
      String translated = this.translationManager.translateItem("Combat Level");
      if (translated == null) {
         translated = "Боевой Уровень";
      }

      return this.createColoredComponent("§a✔ §7" + translated + " §f" + line.value);
   }

   private Component translateFrumaStat(WynnTooltipParser.ParsedLine line) {
      String statName = line.mainText;
      String value = line.value;
      String unit = line.suffix;
      String translatedStat = this.translationManager.translateItem(statName);
      if (translatedStat == null) {
         translatedStat = statName;
      }

      String color = line.prefix.isEmpty() ? "§a" : line.prefix;
      if (value.startsWith("-")) {
         color = "§c";
      }

      String cleanText;
      boolean valueFirst = (cleanText = line.cleanText.trim()).startsWith("+") || cleanText.startsWith("-");
      return valueFirst
         ? this.createColoredComponent(color + value + unit + " §7" + translatedStat)
         : this.createColoredComponent("§7" + translatedStat + " " + color + value + unit);
   }

   private Component translateQuestFruma(WynnTooltipParser.ParsedLine line) {
      String questName = line.mainText;
      String levelSuffix = line.suffix;
      String translatedLabel = this.translationManager.translateItem("Quest");
      if (translatedLabel != null) {
         translatedLabel = WynnTooltipParser.stripFormatting(translatedLabel);
      }

      if (translatedLabel == null || translatedLabel.isEmpty()) {
         translatedLabel = "Квест";
      }

      String translatedQuest;
      if ((translatedQuest = this.translationManager.translateItem(questName)) == null) {
         translatedQuest = questName;
      }

      Object translatedLevel = levelSuffix;
      Matcher lvMatcher;
      if (!levelSuffix.isEmpty() && (lvMatcher = Pattern.compile("\\(Lv\\.?\\s*(\\d+)\\)").matcher(levelSuffix)).find()) {
         String lvNum = lvMatcher.group(1);
         translatedLevel = " §7(Ур. " + lvNum + ")";
      }

      return this.createColoredComponent("§a✔ §7" + translatedLabel + ": §f" + translatedQuest + (String)translatedLevel);
   }

   private Component translateLore(WynnTooltipParser.ParsedLine line) {
      String translated = this.translationManager.translateItemPartial(line.cleanText);
      if (translated != null && !translated.equals(line.cleanText)) {
         String color = this.extractColorCode(line.originalText);
         if (color.isEmpty()) {
            color = "§7";
         }

         return this.createColoredComponent(color + translated);
      } else {
         return this.createColoredComponent(line.originalText);
      }
   }

   private Component translateUnknown(WynnTooltipParser.ParsedLine line) {
      String translated = this.translationManager.translateItemPartial(line.cleanText);
      if (translated != null && !translated.equals(line.cleanText)) {
         String prefix = this.extractPrefix(line.originalText);
         return this.createColoredComponent(prefix + translated);
      } else {
         return this.createColoredComponent(line.originalText);
      }
   }

   private Component translateSkillUpgradeHeader(WynnTooltipParser.ParsedLine line) {
      String skillName = line.value;
      String translatedSkill = this.translationManager.translateCharacterInfo(skillName);
      if (translatedSkill == null) {
         translatedSkill = this.translationManager.translateItem(skillName);
      }

      if (translatedSkill == null) {
         translatedSkill = skillName;
      }

      String translation = "§fУлучшить навык §a" + translatedSkill;
      return line.originalTextObject != null ? this.cloneWithTranslation(line.originalTextObject, translation) : this.createColoredComponent(translation);
   }

   private Component translateSkillNowNextValues(WynnTooltipParser.ParsedLine line) {
      if (line.originalTextObject != null) {
         return this.deepClone(line.originalTextObject);
      }

      String nowValue = line.value;
      String nextValue = line.suffix;
      return this.createColoredComponent("§7Сейчас: §f" + nowValue + "% §7→ §aДалее: §f" + nextValue + "%");
   }

   private Component translateSkillPoints(WynnTooltipParser.ParsedLine line) {
      if (line.originalTextObject != null) {
         return this.deepClone(line.originalTextObject);
      }

      String nowPoints = line.value;
      String nextPoints = line.suffix;
      return this.createColoredComponent("§f" + nowPoints + " §7очков → §a" + nextPoints + " §7очков");
   }

   private Component translateSkillDescription(WynnTooltipParser.ParsedLine line) {
      String translated = this.translationManager.translateCharacterInfo(line.cleanText);
      if (translated == null || translated.equals(line.cleanText)) {
         translated = this.translationManager.translateCharacterInfoPartial(line.cleanText);
      }

      if (translated == null || translated.equals(line.cleanText)) {
         translated = line.cleanText;
      }

      return line.originalTextObject != null
         ? this.cloneWithTranslation(line.originalTextObject, "§7" + translated)
         : this.createColoredComponent("§7" + translated);
   }

   private Component translateSpellCostReduction(WynnTooltipParser.ParsedLine line) {
      String translated = this.translationManager.translateCharacterInfo("Spell Cost Reduction");
      if (translated == null) {
         translated = "Снижение стоимости заклинаний";
      }

      String translation = "§a● §7" + translated + ": §f" + line.value;
      return line.originalTextObject != null ? this.cloneWithTranslation(line.originalTextObject, translation) : this.createColoredComponent(translation);
   }

   private Component translateSkillInstruction(WynnTooltipParser.ParsedLine line) {
      String text = line.cleanText;
      String translation = null;
      if (text.contains("Left-Click to add")) {
         translation = "§eЛКМ §7для добавления 1 очка";
      } else if (text.contains("Right-Click to remove")) {
         translation = "§eПКМ §7для удаления 1 очка";
      } else if (text.contains("Hold Shift")) {
         translation = "§eУдерживайте Shift §7для изменения на 5";
      } else if (text.contains("inside a town")) {
         translation = "§cНужно находиться в городе, чтобы удалить очки навыков";
      } else {
         translation = this.translationManager.translateCharacterInfo(text);
         if (translation == null || translation.equals(text)) {
            translation = text;
         }
      }

      return line.originalTextObject != null
         ? this.cloneWithTranslation(line.originalTextObject, translation)
         : this.createColoredComponent("§7" + translation);
   }

   private String extractColorCode(String text) {
      if (text != null && text.length() >= 2) {
         return (text.charAt(0) == 167 || text.charAt(0) == 167) && text.length() >= 2 ? text.substring(0, 2) : "";
      } else {
         return "";
      }
   }

   private String extractPrefix(String text) {
      if (text != null && !text.isEmpty()) {
         StringBuilder prefix = new StringBuilder();
         int i = 0;

         while (i < text.length()) {
            char c = text.charAt(i);
            if ((c == 167 || c == 167) && i + 1 < text.length()) {
               prefix.append(c).append(text.charAt(i + 1));
               i += 2;
            } else if (c >= '\ue000' && c <= '\uf8ff') {
               prefix.append(c);
               i++;
            } else if (Character.isHighSurrogate(c) && i + 1 < text.length() && Character.isLowSurrogate(text.charAt(i + 1))) {
               prefix.append(c).append(text.charAt(i + 1));
               i += 2;
            } else if (this.isIconCharacter(c)) {
               prefix.append(c);
               i++;
            } else {
               if (c != ' ') {
                  break;
               }

               prefix.append(c);
               i++;
            }
         }

         return prefix.toString();
      } else {
         return "";
      }
   }

   private boolean isIconCharacter(char c) {
      return c == 10084
         || c == 10004
         || c == 10006
         || c == 10020
         || c == 10022
         || c == 10057
         || c == 10041
         || c == 10059
         || c == 11041
         || c == 9733
         || c == 9734
         || c == 9670
         || c == 9671
         || c == 9679
         || c == 9675
         || c >= 9984 && c <= 10175
         || c >= 9728 && c <= 9983;
   }

   private Component createColoredComponent(String text) {
      return (Component)(text != null && !text.isEmpty() ? this.parseColorCodes(text) : Component.empty());
   }

   private Component parseColorCodes(String text) {
      if (text != null && !text.isEmpty()) {
         MutableComponent result = Component.empty();
         StringBuilder currentText = new StringBuilder();
         Style currentStyle = Style.EMPTY.withFont(DEFAULT_FONT);

         for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == 167 && i + 1 < text.length()) {
               if (currentText.length() > 0) {
                  result = result.append(Component.literal(currentText.toString()).setStyle(currentStyle));
                  currentText = new StringBuilder();
               }

               char code = text.charAt(i + 1);
               i++;
               currentStyle = this.parseStyleCode(code, currentStyle);
            } else {
               currentText.append(c);
            }
         }

         if (currentText.length() > 0) {
            result = result.append(Component.literal(currentText.toString()).setStyle(currentStyle));
         }

         return result;
      } else {
         return Component.empty();
      }
   }

   private Style parseStyleCode(char code, Style currentStyle) {
      Style baseStyle = Style.EMPTY.withFont(DEFAULT_FONT);
      switch (Character.toLowerCase(code)) {
         case '0':
            return baseStyle.withColor(0);
         case '1':
            return baseStyle.withColor(170);
         case '2':
            return baseStyle.withColor(43520);
         case '3':
            return baseStyle.withColor(43690);
         case '4':
            return baseStyle.withColor(11141120);
         case '5':
            return baseStyle.withColor(11141290);
         case '6':
            return baseStyle.withColor(16755200);
         case '7':
            return baseStyle.withColor(11184810);
         case '8':
            return baseStyle.withColor(5592405);
         case '9':
            return baseStyle.withColor(5592575);
         case ':':
         case ';':
         case '<':
         case '=':
         case '>':
         case '?':
         case '@':
         case 'A':
         case 'B':
         case 'C':
         case 'D':
         case 'E':
         case 'F':
         case 'G':
         case 'H':
         case 'I':
         case 'J':
         case 'K':
         case 'L':
         case 'M':
         case 'N':
         case 'O':
         case 'P':
         case 'Q':
         case 'R':
         case 'S':
         case 'T':
         case 'U':
         case 'V':
         case 'W':
         case 'X':
         case 'Y':
         case 'Z':
         case '[':
         case '\\':
         case ']':
         case '^':
         case '_':
         case '`':
         case 'g':
         case 'h':
         case 'i':
         case 'j':
         case 'p':
         case 'q':
         default:
            return currentStyle.withFont(DEFAULT_FONT);
         case 'a':
            return baseStyle.withColor(5635925);
         case 'b':
            return baseStyle.withColor(5636095);
         case 'c':
            return baseStyle.withColor(16733525);
         case 'd':
            return baseStyle.withColor(16733695);
         case 'e':
            return baseStyle.withColor(16777045);
         case 'f':
            return baseStyle.withColor(16777215);
         case 'k':
            return currentStyle.withFont(DEFAULT_FONT).withObfuscated(true);
         case 'l':
            return currentStyle.withFont(DEFAULT_FONT).withBold(true);
         case 'm':
            return currentStyle.withFont(DEFAULT_FONT).withStrikethrough(true);
         case 'n':
            return currentStyle.withFont(DEFAULT_FONT).withUnderlined(true);
         case 'o':
            return currentStyle.withFont(DEFAULT_FONT).withItalic(true);
         case 'r':
            return baseStyle;
      }
   }

   private Component cloneWithTranslation(Component original, String translation) {
      return (Component)(original == null ? this.createColoredComponent(translation) : this.cloneTextStructure(original, translation, new boolean[]{false}));
   }

   private Component deepClone(Component original) {
      return original == null ? Component.empty() : this.deepCloneText(original);
   }

   private MutableComponent cloneTextStructure(Component text, String translation, boolean[] translationInserted) {
      if (text == null) {
         return Component.empty();
      }

      Style style = text.getStyle();
      String content = this.getDirectContent(text);
      if (content == null) {
         content = "";
      }

      boolean isIconOrSpacing = this.isIconOrSpacingContent(content, style);
      MutableComponent cloned;
      if (isIconOrSpacing) {
         cloned = Component.literal(content);
         if (style != null) {
            cloned.setStyle(style);
         }
      } else if (!content.isEmpty() && !translationInserted[0]) {
         cloned = (MutableComponent)this.parseColorCodes(translation);
         translationInserted[0] = true;
      } else if (!content.isEmpty()) {
         cloned = Component.empty();
      } else {
         cloned = Component.empty();
         if (style != null) {
            cloned.setStyle(style);
         }
      }

      List<Component> siblings = text.getSiblings();
      if (siblings != null && !siblings.isEmpty()) {
         for (Component sibling : siblings) {
            if (translationInserted[0]) {
               String siblingContent = this.getDirectContent(sibling);
               Style siblingStyle = sibling.getStyle();
               if (this.isIconOrSpacingContent(siblingContent, siblingStyle)) {
                  MutableComponent iconClone = Component.literal(siblingContent != null ? siblingContent : "");
                  if (siblingStyle != null) {
                     iconClone.setStyle(siblingStyle);
                  }

                  cloned.append(iconClone);
               }
            } else {
               MutableComponent clonedSibling = this.cloneTextStructure(sibling, translation, translationInserted);
               if (clonedSibling != null) {
                  cloned.append(clonedSibling);
               }
            }
         }
      }

      return cloned;
   }

   private MutableComponent deepCloneText(Component text) {
      if (text == null) {
         return Component.empty();
      }

      String content = this.getDirectContent(text);
      MutableComponent cloned = Component.literal(content != null ? content : "");
      Style style = text.getStyle();
      if (style != null) {
         cloned.setStyle(style);
      }

      List<Component> siblings = text.getSiblings();
      if (siblings != null) {
         for (Component sibling : siblings) {
            cloned.append(this.deepCloneText(sibling));
         }
      }

      return cloned;
   }

   private String getDirectContent(Component text) {
      if (text == null) {
         return "";
      } else {
         return text.getContents() instanceof LiteralContents literal ? literal.text() : "";
      }
   }

   private boolean isIconOrSpacingContent(String content, Style style) {
      if (content != null && !content.isEmpty()) {
         if (style != null && style.getFont() != null) {
            String fontStr = style.getFont().toString();
            if (fontStr.contains("wynncraft") || fontStr.contains("wynn")) {
               return true;
            }
         }

         boolean hasOnlyIconsOrSpaces = true;

         for (int i = 0; i < content.length(); i++) {
            char c = content.charAt(i);
            if (c < '\ue000' || c > '\uf8ff') {
               if (Character.isHighSurrogate(c) && i + 1 < content.length() && Character.isLowSurrogate(content.charAt(i + 1))) {
                  i++;
               } else if (!Character.isWhitespace(c)) {
                  hasOnlyIconsOrSpaces = false;
                  break;
               }
            }
         }

         return hasOnlyIconsOrSpaces;
      } else {
         return true;
      }
   }
}
