package com.wynncraft.translator.render;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import com.wynncraft.translator.WynncraftTranslatorClient;
import com.wynncraft.translator.mixin.accessor.ContainerScreenAccessor;
import com.wynncraft.translator.translation.TranslationManager;
import com.wynncraft.translator.util.PlayerClassDetector;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AfterRender;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.BeforeInit;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentContents;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.network.chat.contents.PlainTextContents.LiteralContents;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.TooltipContext;

public class TooltipRenderer {
   private static final Pattern COLOR_PATTERN = Pattern.compile("§[0-9a-fk-orA-FK-OR]|§[xX](§[0-9a-fA-F]){6}");
   private static final Pattern PUA_PATTERN = Pattern.compile("[\ue000-\uf8ff]|[\ud800-\udbff][\udc00-\udfff]");
   private static final FontDescription DEFAULT_FONT = FontDescription.DEFAULT;
   private static final Map<String, String> GEAR_TYPE_ICONS = new HashMap<>();
   private static final Pattern GEAR_TYPE_FRUMA_PATTERN = Pattern.compile(
      "(?:NORMAL|UNIQUE|RARE|LEGENDARY|FABLED|MYTHIC|SET|CRAFTED)\\s+(HELMET|CHESTPLATE|LEGGINGS|BOOTS|RING|BRACELET|NECKLACE|BOW|WAND|SPEAR|DAGGER|RELIK|TOME|CHARM)",
      2
   );
   private static final Pattern GEAR_TYPE_CLASSIC_PATTERN = Pattern.compile(
      "(?:Normal|Unique|Rare|Legendary|Fabled|Mythic|Set|Crafted)\\s+(Helmet|Chestplate|Leggings|Boots|Ring|Bracelet|Necklace|Bow|Wand|Spear|Dagger|Relik|Tome|Charm)",
      2
   );
   private static boolean initialized = false;
   private static boolean subAltHeld = false;
   private static boolean subAltWasHeld = false;
   private static List<Component> subPinnedLines = null;
   private static boolean subPinnedForNpc = false;
   private static int subPinnedMouseX = 0;
   private static int subPinnedMouseY = 0;
   private static Slot subPinnedSlot = null;
   private static int lastRealTooltipX = -1;
   private static int lastRealTooltipY = -1;
   private static int lastRealTooltipW = 0;
   private static int lastRealTooltipH = 0;
   private static List<Component> subPromptLastLines = null;
   private static int subBadgeX = -1;
   private static int subBadgeY = -1;
   private static int subBadgeW = 0;
   private static int subBadgeH = 0;
   private static int subCachedGroupX = -1;
   private static int subCachedGroupY = -1;
   private static int subCachedAltW = 0;
   private static int subCachedBadgeW = 0;
   private static int subCachedBadgeH = 0;
   private static int subCachedLastTooltipX = Integer.MIN_VALUE;
   private static int subCachedLastTooltipY = Integer.MIN_VALUE;

   public static void init() {
      if (!initialized) {
         initialized = true;
         ScreenEvents.BEFORE_INIT
            .register(
               (BeforeInit)(client, screen, scaledWidth, scaledHeight) -> ScreenEvents.afterRender(screen)
                  .register((AfterRender)(screen1, graphics, mouseX, mouseY, tickDelta) -> {
                     handleAltCursorAndClick(client, mouseX, mouseY);
                     renderTranslatedTooltip(screen1, graphics, mouseX, mouseY);
                  })
            );
      }
   }

   private static void handleAltCursorAndClick(Minecraft client, int mouseX, int mouseY) {
      Window win = client.getWindow();
      boolean altHeld = InputConstants.isKeyDown(win, 342) || InputConstants.isKeyDown(win, 346);
      subAltHeld = altHeld;
      if (!altHeld) {
         subAltWasHeld = false;
      }
   }

   public static void captureTooltipGeometry(int x, int y, int w, int h) {
      lastRealTooltipX = x;
      lastRealTooltipY = y;
      lastRealTooltipW = w;
      lastRealTooltipH = h;
   }

   public static int[] getPinnedMousePos() {
      return subAltHeld && subPinnedLines != null ? new int[]{subPinnedMouseX, subPinnedMouseY} : null;
   }

   private static void renderTranslatedTooltip(Screen screen, GuiGraphics graphics, int mouseX, int mouseY) {
      String rawTitle = screen.getTitle() != null ? screen.getTitle().getString() : "";
      String cleanTitle = cleanText(rawTitle);
      ScreenContext ctx = ScreenContext.detectFromTitles(rawTitle, cleanTitle);
      if (ctx.isSpecialScreen()) {
         if (ctx.isAbilityTree) {
            PlayerClassDetector.setFromScreenTitle(rawTitle);
         }

         WynncraftTranslatorClient mod = WynncraftTranslatorClient.getInstance();
         if (mod.isEnabled()) {
            if (screen instanceof AbstractContainerScreen<?> containerScreen) {
               Slot hoveredSlot = ((ContainerScreenAccessor)containerScreen).getHoveredSlot();
               if (hoveredSlot != null) {
                  int totalSlots = containerScreen.getMenu().slots.size();
                  int containerSize = totalSlots - 36;
                  if (containerSize > 0 && hoveredSlot.index >= containerSize) {
                     return;
                  }
               }

            }
         }
      }
   }

   private static List<Component> translateLines(List<Component> originalLines, TranslationManager manager, ScreenContext ctx, String menuId, String gearIcon) {
      List<Component> result = new ArrayList<>();
      boolean hasAnyTranslation = false;
      HashSet<String> addedTranslations = new HashSet<>();
      HashSet<Integer> mergedLines = new HashSet<>();
      String mergedTranslation = null;
      if (ctx.isSpecialScreen()) {
         TooltipRenderer.MergedDescription md = buildMergedDescription(originalLines, manager, ctx, menuId);
         mergedLines = md.lineIndices;
         mergedTranslation = md.translation;
      }

      for (int i = 0; i < originalLines.size(); i++) {
         Component original = originalLines.get(i);
         String rawText = original.getString();
         String cleaned = cleanText(rawText);
         if (!cleaned.isEmpty() && !cleaned.matches("^[\\s\\-\\.\\*]+$")) {
            if (ctx.isSpecialScreen() && mergedLines.contains(i)) {
               if (mergedTranslation != null && !addedTranslations.contains("__merged_desc__")) {
                  if (!ctx.isNpcMenu) {
                     result.add(Component.empty());
                  }

                  result.add(cloneWithTranslation(original, mergedTranslation));
                  addedTranslations.add("__merged_desc__");
                  hasAnyTranslation = true;
               }
            } else if (i == 0) {
               result.add(translateFirstLine(original, cleaned, rawText, ctx, manager, menuId, gearIcon, addedTranslations));
               if (ctx.isNpcMenu && result.get(result.size() - 1) != deepCloneText(original)) {
                  hasAnyTranslation = true;
               }

               addedTranslations.add(cleaned.toLowerCase());
            } else if (isRarityTypeLine(cleaned)) {
               String translatedRarity = translateRarityType(cleaned, manager);
               if (translatedRarity != null && !addedTranslations.contains(translatedRarity.toLowerCase())) {
                  result.add(gearIcon != null ? createComponentWithIcon(translatedRarity, gearIcon) : createUnicodeComponent(translatedRarity));
                  addedTranslations.add(translatedRarity.toLowerCase());
                  hasAnyTranslation = true;
               }
            } else if (cleaned.contains("Combat Level")) {
               Component combatLine = translateCombatLevel(original, cleaned, rawText, ctx, manager, addedTranslations);
               if (combatLine != null) {
                  result.add(combatLine);
                  hasAnyTranslation = true;
               }
            } else if (ctx.isCharacterInfo) {
               Component inPlace = translateCharacterInfoInPlace(original, manager);
               String inPlaceStr = inPlace.getString();
               if (!inPlaceStr.equals(rawText)) {
                  result.add(inPlace);
                  hasAnyTranslation = true;
               } else {
                  result.add(deepCloneText(original));
               }
            } else {
               String exact = lookupTranslation(cleaned, manager, ctx, menuId);
               if (exact != null && !exact.equals(cleaned)) {
                  String tr = removeUnrenderableCharacters(exact);
                  if (ctx.isSpecialScreen() || !addedTranslations.contains(tr.toLowerCase())) {
                     result.add(cloneWithTranslation(original, tr));
                     addedTranslations.add(tr.toLowerCase());
                     hasAnyTranslation = true;
                     continue;
                  }
               }

               String partial = lookupPartialTranslation(cleaned, manager, ctx, menuId);
               if (partial != null && !partial.equals(cleaned)) {
                  String tr = removeUnrenderableCharacters(partial);
                  if (ctx.isSpecialScreen() || !addedTranslations.contains(tr.toLowerCase())) {
                     result.add(cloneWithTranslation(original, tr));
                     addedTranslations.add(tr.toLowerCase());
                     hasAnyTranslation = true;
                     continue;
                  }
               }

               if (ctx.isSpecialScreen()) {
                  result.add(deepCloneText(original));
               } else {
                  String cleanedOrig = removeUnrenderableCharacters(cleaned);
                  if (!addedTranslations.contains(cleanedOrig.toLowerCase()) && cleanedOrig.length() > 3) {
                     result.add(createUnicodeComponent(cleanedOrig));
                     addedTranslations.add(cleanedOrig.toLowerCase());
                  }
               }
            }
         } else {
            result.add((Component)(ctx.isSpecialScreen() ? deepCloneText(original) : Component.empty()));
         }
      }

      return hasAnyTranslation ? result : null;
   }

   private static TooltipRenderer.MergedDescription buildMergedDescription(List<Component> lines, TranslationManager manager, ScreenContext ctx, String menuId) {
      StringBuilder sb = new StringBuilder();
      int startIndex = -1;
      int endIndex = -1;

      for (int i = 0; i < lines.size(); i++) {
         String lineText = cleanText(lines.get(i).getString());
         if (!lineText.isEmpty() && i != 0 && (!ctx.isAbilityTree && !ctx.isCharacterInfo || i != 1) && !lineText.contains("Click Combo")) {
            if (ctx.isNpcMenu && lineText.contains("Click to Open")) {
               if (startIndex >= 0) {
                  endIndex = i - 1;
               }
               break;
            }

            if (isTechnicalLine(lineText)) {
               if (startIndex >= 0) {
                  endIndex = i - 1;
               }
               break;
            }

            if (startIndex < 0) {
               startIndex = i;
            }

            if (sb.length() > 0) {
               sb.append(" ");
            }

            sb.append(lineText);
         }
      }

      if (sb.length() != 0 && startIndex >= 0) {
         String fullDesc = sb.toString().trim();
         String tr = null;
         if (ctx.isAbilityTree) {
            tr = manager.translateSkill(fullDesc);
         } else if (ctx.isCharacterInfo) {
            tr = manager.translateCharacterInfo(fullDesc);
         } else if (ctx.isNpcMenu) {
            tr = manager.translateNpcMenuDesc(menuId, fullDesc);
            if (tr == null || tr.equals(fullDesc)) {
               String partial = manager.translateNpcMenuDescPartial(menuId, fullDesc);
               if (partial != null && !partial.equals(fullDesc)) {
                  tr = partial;
               }
            }
         }

         if (tr != null && !tr.equals(fullDesc)) {
            HashSet<Integer> idx = new HashSet<>();
            int end = endIndex >= 0 ? endIndex : lines.size() - 1;

            for (int i = startIndex; i <= end; i++) {
               String lineText = cleanText(lines.get(i).getString());
               if (!lineText.isEmpty() && !isTechnicalLine(lineText)) {
                  idx.add(i);
               }
            }

            return new TooltipRenderer.MergedDescription(idx, tr);
         } else {
            return new TooltipRenderer.MergedDescription(new HashSet<>(), null);
         }
      } else {
         return new TooltipRenderer.MergedDescription(new HashSet<>(), null);
      }
   }

   private static boolean isTechnicalLine(String text) {
      boolean startsWithParen = text.matches("^[\\(\\)].*");
      boolean parenIsTechnical = startsWithParen && text.contains(":") && text.matches(".*:\\s*[\\d\\+\\-±%]+.*");
      return text.contains("Mana Cost")
         || text.contains("Total Damage")
         || text.contains("Range:")
         || text.contains("Area of Effect")
         || text.contains("Ability Points")
         || text.contains("Duration:")
         || text.contains("Charges:")
         || parenIsTechnical
         || !startsWithParen && text.contains(":") && text.matches(".*:\\s*[\\d\\+\\-±%]+.*");
   }

   private static Component translateFirstLine(
      Component original,
      String cleaned,
      String rawText,
      ScreenContext ctx,
      TranslationManager manager,
      String menuId,
      String gearIcon,
      HashSet<String> addedTranslations
   ) {
      if (ctx.isCharacterInfo || ctx.isAbilityTree) {
         return deepCloneText(original);
      } else if (!ctx.isNpcMenu) {
         String name = removeUnrenderableCharacters(rawText);
         return gearIcon != null ? createComponentWithIcon(name, gearIcon) : createUnicodeComponent(name);
      } else {
         String titleTr = manager.translateNpcMenuTitle(menuId, cleaned);
         return titleTr != null && !titleTr.equals(cleaned) ? cloneWithTranslation(original, titleTr) : deepCloneText(original);
      }
   }

   private static Component translateCombatLevel(
      Component original, String cleaned, String rawText, ScreenContext ctx, TranslationManager manager, HashSet<String> addedTranslations
   ) {
      String baseTr = manager.translateItem("Combat Level");
      if (baseTr == null) {
         return ctx.isSpecialScreen() ? deepCloneText(original) : null;
      }

      String levelNum = "";
      Matcher m = Pattern.compile("(\\d+)\\s*$").matcher(cleaned);
      if (!m.find()) {
         m = Pattern.compile("(\\d+)\\s*(?:§r)?$").matcher(rawText);
      }

      if (m.find()) {
         levelNum = m.group(1);
      }

      String translation = baseTr + " " + levelNum;
      if (addedTranslations.contains(translation.toLowerCase())) {
         return null;
      }

      if (ctx.isSpecialScreen()) {
         return cloneWithTranslation(original, translation);
      }

      String clean = removeUnrenderableCharacters(translation);
      return createUnicodeComponent(clean);
   }

   private static String lookupTranslation(String text, TranslationManager manager, ScreenContext ctx, String menuId) {
      if (ctx.isAbilityTree) {
         return manager.translateSkill(text);
      } else if (ctx.isCharacterInfo) {
         return manager.translateCharacterInfo(text);
      } else {
         return ctx.isNpcMenu ? manager.translateNpcMenuDesc(menuId, text) : manager.translateItem(text);
      }
   }

   private static String lookupPartialTranslation(String text, TranslationManager manager, ScreenContext ctx, String menuId) {
      if (ctx.isAbilityTree) {
         return manager.translateSkillPartial(text);
      } else if (ctx.isCharacterInfo) {
         return manager.translateCharacterInfoPartial(text);
      } else {
         return ctx.isNpcMenu ? manager.translateNpcMenuDescPartial(menuId, text) : manager.translateItemPartial(text);
      }
   }

   public static String cleanText(String text) {
      if (text == null) {
         return "";
      }

      String cleaned = COLOR_PATTERN.matcher(text).replaceAll("");
      cleaned = PUA_PATTERN.matcher(cleaned).replaceAll("");
      StringBuilder sb = new StringBuilder();

      for (int i = 0; i < cleaned.length(); i++) {
         char c = cleaned.charAt(i);
         if (c >= '\ud800' && c <= '\udbff') {
            if (i + 1 < cleaned.length()) {
               char next = cleaned.charAt(i + 1);
               if (next >= '\udc00' && next <= '\udfff') {
                  i++;
               }
            }
         } else if ((c < '\udc00' || c > '\udfff') && (c < '\ue000' || c > '\uf8ff') && !isIconCharacter(c) && (!Character.isISOControl(c) || c == ' ')) {
            sb.append(c);
         }
      }

      return sb.toString().replaceAll("\\s+", " ").trim();
   }

   static Component createUnicodeComponent(String text) {
      if (text != null && !text.isEmpty()) {
         MutableComponent result = Component.empty();
         StringBuilder currentText = new StringBuilder();
         Style currentStyle = Style.EMPTY.withFont(DEFAULT_FONT);
         int i = 0;

         while (i < text.length()) {
            char c = text.charAt(i);
            if (c == 167 && i + 1 < text.length()) {
               if (currentText.length() > 0) {
                  result.append(Component.literal(currentText.toString()).setStyle(currentStyle));
                  currentText = new StringBuilder();
               }

               currentStyle = applyColorCode(currentStyle, text.charAt(i + 1));
               i += 2;
            } else {
               currentText.append(c);
               i++;
            }
         }

         if (currentText.length() > 0) {
            result.append(Component.literal(currentText.toString()).setStyle(currentStyle));
         }

         return result;
      } else {
         return Component.empty();
      }
   }

   private static Style applyColorCode(Style style, char code) {
      Style base = Style.EMPTY.withFont(DEFAULT_FONT);
      Style safe = style != null ? style.withFont(DEFAULT_FONT) : base;
      switch (Character.toLowerCase(code)) {
         case '0':
            return base.withColor(ChatFormatting.BLACK);
         case '1':
            return base.withColor(ChatFormatting.DARK_BLUE);
         case '2':
            return base.withColor(ChatFormatting.DARK_GREEN);
         case '3':
            return base.withColor(ChatFormatting.DARK_AQUA);
         case '4':
            return base.withColor(ChatFormatting.DARK_RED);
         case '5':
            return base.withColor(ChatFormatting.DARK_PURPLE);
         case '6':
            return base.withColor(ChatFormatting.GOLD);
         case '7':
            return base.withColor(ChatFormatting.GRAY);
         case '8':
            return base.withColor(ChatFormatting.DARK_GRAY);
         case '9':
            return base.withColor(ChatFormatting.BLUE);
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
            return safe;
         case 'a':
            return base.withColor(ChatFormatting.GREEN);
         case 'b':
            return base.withColor(ChatFormatting.AQUA);
         case 'c':
            return base.withColor(ChatFormatting.RED);
         case 'd':
            return base.withColor(ChatFormatting.LIGHT_PURPLE);
         case 'e':
            return base.withColor(ChatFormatting.YELLOW);
         case 'f':
            return base.withColor(ChatFormatting.WHITE);
         case 'k':
            return safe.withObfuscated(true);
         case 'l':
            return safe.withBold(true);
         case 'm':
            return safe.withStrikethrough(true);
         case 'n':
            return safe.withUnderlined(true);
         case 'o':
            return safe.withItalic(true);
         case 'r':
            return base;
      }
   }

   private static String removeUnrenderableCharacters(String text) {
      if (text != null && !text.isEmpty()) {
         StringBuilder sb = new StringBuilder();
         int i = 0;

         while (i < text.length()) {
            char c = text.charAt(i);
            if (c == 167 && i + 1 < text.length()) {
               char code = text.charAt(i + 1);
               if ((code == 'x' || code == 'X') && i + 13 < text.length()) {
                  sb.append(text, i, i + 14);
                  i += 14;
                  continue;
               }

               if (isValidColorCode(code)) {
                  sb.append(c).append(code);
                  i += 2;
                  continue;
               }
            }

            if (c >= '\ud800' && c <= '\udbff') {
               if (i + 1 < text.length()) {
                  char next = text.charAt(i + 1);
                  if (next >= '\udc00' && next <= '\udfff') {
                     i += 2;
                     continue;
                  }
               }

               i++;
            } else if (c >= '\udc00' && c <= '\udfff') {
               i++;
            } else if (c >= '\ue000' && c <= '\uf8ff') {
               i++;
            } else if (Character.isISOControl(c) && c != ' ' && c != '\n' && c != '\t') {
               i++;
            } else if (c < ' ' && c != '\n' && c != '\t') {
               i++;
            } else {
               sb.append(c);
               i++;
            }
         }

         return sb.toString().replaceAll("  +", " ").trim();
      } else {
         return text;
      }
   }

   private static boolean isValidColorCode(char code) {
      return code >= '0' && code <= '9'
         || code >= 'a' && code <= 'f'
         || code >= 'A' && code <= 'F'
         || code >= 'k' && code <= 'o'
         || code >= 'K' && code <= 'O'
         || code == 'r'
         || code == 'R';
   }

   public static List<String> wrapText(String text, Font font, int maxWidth) {
      List<String> lines = new ArrayList<>();
      if (text != null && !text.isEmpty()) {
         String[] words = text.split(" ");
         StringBuilder current = new StringBuilder();

         for (String word : words) {
            String test = current.length() == 0 ? word : current + " " + word;
            if (font.width(test) > maxWidth) {
               if (current.length() > 0) {
                  lines.add(current.toString());
                  current = new StringBuilder(word);
               } else {
                  lines.add(word);
               }
            } else {
               current = new StringBuilder(test);
            }
         }

         if (current.length() > 0) {
            lines.add(current.toString());
         }

         return lines;
      } else {
         return lines;
      }
   }

   private static List<Component> wrapLines(List<Component> components, Font font, int maxWidth) {
      List<Component> wrapped = new ArrayList<>();

      for (Component comp : components) {
         String s = comp.getString();
         if (s.isEmpty()) {
            wrapped.add(comp);
         } else if (font.width(comp) > maxWidth) {
            for (String wl : wrapText(s, font, maxWidth)) {
               wrapped.add(createUnicodeComponent(wl));
            }
         } else {
            wrapped.add(comp);
         }
      }

      return wrapped;
   }

   private static boolean isIconCharacter(char c) {
      return c == 10084
         || c == 9829
         || c == 10004
         || c == 10006
         || c == 10022
         || c == 10023
         || c == 10024
         || c == 11088
         || c == 9733
         || c == 9734
         || c == 10020
         || c == 10057
         || c == 10041
         || c == 10059
         || c == 10040
         || c == 10042
         || c == 10050
         || c == 11040
         || c == 11041
         || c == 11042
         || c == 9670
         || c == 9671
         || c == 9679
         || c == 9675
         || c == 8226
         || c == 10148
         || c == 10132
         || c == 10140
         || c == 9654
         || c == 9658
         || c >= 9984 && c <= 10175
         || c >= 9728 && c <= 9983;
   }

   private static String extractGearTypeFromTooltip(List<Component> tooltip) {
      for (Component line : tooltip) {
         String text = line.getString();
         String clean = cleanText(text);
         Matcher m = GEAR_TYPE_FRUMA_PATTERN.matcher(clean);
         if (m.find()) {
            return m.group(1).toUpperCase();
         }

         m = GEAR_TYPE_CLASSIC_PATTERN.matcher(clean);
         if (m.find()) {
            return m.group(1).toUpperCase();
         }
      }

      return null;
   }

   private static Component createComponentWithIcon(String text, String iconChar) {
      MutableComponent result = Component.empty();
      result.append(Component.literal(iconChar));
      result.append(" ");
      result.append(Component.literal(text).setStyle(Style.EMPTY.withFont(DEFAULT_FONT)));
      return result;
   }

   private static boolean isRarityTypeLine(String text) {
      if (text != null && !text.isEmpty()) {
         String lettersOnly = text.replaceAll("[^A-Za-z]", "").toUpperCase();
         String[] rarities = new String[]{"UNIQUE", "RARE", "LEGENDARY", "FABLED", "MYTHIC", "NORMAL", "SET", "CRAFTED"};
         String[] types = new String[]{"RING", "BRACELET", "NECKLACE", "HELMET", "CHESTPLATE", "LEGGINGS", "BOOTS", "BOW", "WAND", "SPEAR", "DAGGER", "RELIK"};

         for (String rarity : rarities) {
            if (lettersOnly.contains(rarity)) {
               for (String type : types) {
                  if (lettersOnly.contains(type)) {
                     return true;
                  }
               }
            }
         }

         for (String rarity : rarities) {
            if (lettersOnly.equals(rarity)) {
               return true;
            }
         }

         for (String type : types) {
            if (lettersOnly.equals(type)) {
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   private static String translateRarityType(String text, TranslationManager manager) {
      if (text != null && !text.isEmpty()) {
         String withSpaces = text.replaceAll("[^A-Za-z\\s]", "").toUpperCase().trim().replaceAll("\\s+", " ");
         String full = manager.translateItem(withSpaces);
         if (full != null && !full.equals(withSpaces)) {
            return full;
         }

         String lettersOnly = text.replaceAll("[^A-Za-z]", "").toUpperCase();
         String[] rarities = new String[]{"UNIQUE", "RARE", "LEGENDARY", "FABLED", "MYTHIC", "NORMAL", "SET", "CRAFTED"};
         String[] types = new String[]{"RING", "BRACELET", "NECKLACE", "HELMET", "CHESTPLATE", "LEGGINGS", "BOOTS", "BOW", "WAND", "SPEAR", "DAGGER", "RELIK"};
         String foundRarity = null;
         String foundType = null;

         for (String r : rarities) {
            if (lettersOnly.contains(r)) {
               foundRarity = r;
               break;
            }
         }

         for (String t : types) {
            if (lettersOnly.contains(t)) {
               foundType = t;
               break;
            }
         }

         if (foundRarity != null && foundType != null) {
            String combo = manager.translateItem(foundRarity + " " + foundType);
            if (combo != null) {
               return combo;
            }
         }

         String[] parts = lettersOnly.split("\\s+");
         StringBuilder sb = new StringBuilder();

         for (int i = 0; i < parts.length; i++) {
            String part = parts[i].trim();
            if (!part.isEmpty()) {
               String tr = manager.translateItem(part);
               sb.append(tr != null && !tr.equals(part) ? tr : part);
               if (i < parts.length - 1) {
                  sb.append(" ");
               }
            }
         }

         return sb.length() > 0 ? sb.toString() : null;
      } else {
         return null;
      }
   }

   public static Component translateCharacterInfoInPlace(Component original, TranslationManager manager) {
      if (original == null) {
         return Component.empty();
      }

      MutableComponent cloned = deepCloneMutable(original);
      translateNodeInPlace(cloned, manager);
      return cloned;
   }

   private static boolean isPureIconString(String s) {
      if (s != null && !s.isEmpty()) {
         int i = 0;

         while (i < s.length()) {
            int cp = s.codePointAt(i);
            if (cp >= 57344 && cp <= 63743 || cp >= 983040 && cp <= 1048575) {
               i += Character.charCount(cp);
            } else if (Character.isHighSurrogate(s.charAt(i)) || Character.isLowSurrogate(s.charAt(i))) {
               i++;
            } else if (!Character.isWhitespace(cp)) {
               if (Character.isLetterOrDigit(cp)) {
                  return false;
               }

               if (cp == 38 || cp == 45 || cp == 44 || cp == 39 || cp == 46 || cp == 33 || cp == 63 || cp == 58 || cp == 59 || cp == 40 || cp == 41 || cp == 37
                  )
                {
                  return false;
               }

               i += Character.charCount(cp);
            } else {
               i += Character.charCount(cp);
            }
         }

         return true;
      } else {
         return true;
      }
   }

   private static void translateNodeInPlace(MutableComponent node, TranslationManager manager) {
      String s = getNodeDirectString(node);
      if (s != null && !s.isEmpty() && !isPureIconString(s)) {
         String translated = translateWordsInString(s, manager);
         if (!translated.equals(s)) {
            setNodeDirectString(node, translated);
         }
      }

      List<Component> siblings = node.getSiblings();
      if (!siblings.isEmpty()) {
         List<Integer> textIndices = new ArrayList<>();
         StringBuilder combined = new StringBuilder();

         for (int i = 0; i < siblings.size(); i++) {
            Component sib = siblings.get(i);
            if (sib instanceof MutableComponent) {
               String d = getNodeDirectString((MutableComponent)sib);
               if (d != null && !isPureIconString(d)) {
                  textIndices.add(i);
                  combined.append(d);
               }
            }
         }

         if (textIndices.size() > 1) {
            String combinedStr = combined.toString();
            String fullTr = translateWordsInString(combinedStr, manager);
            if (!fullTr.equals(combinedStr)) {
               int firstIdx = textIndices.get(0);
               if (siblings.get(firstIdx) instanceof MutableComponent first) {
                  setNodeDirectString(first, fullTr);

                  for (int k = 1; k < textIndices.size(); k++) {
                     int idx = textIndices.get(k);
                     if (siblings.get(idx) instanceof MutableComponent other) {
                        String sibContent = getNodeDirectString(other);
                        boolean containsLetters = sibContent != null && sibContent.chars().anyMatch(Character::isLetter);
                        boolean contentInFullTr = sibContent == null || sibContent.trim().isEmpty() || fullTr.contains(sibContent.trim());
                        if (containsLetters || contentInFullTr) {
                           setNodeDirectString(other, "");
                        }
                     }
                  }
               }

               return;
            }
         }

         for (Component sibling : siblings) {
            if (sibling instanceof MutableComponent mt) {
               translateNodeInPlace(mt, manager);
            }
         }
      }
   }

   private static String translateWordsInString(String input, TranslationManager manager) {
      if (input != null && !input.isEmpty()) {
         String trimmed = input.trim();
         String fullTr = manager.translateCharacterInfo(trimmed);
         if (fullTr != null && !fullTr.equals(trimmed)) {
            String leading = input.substring(0, input.length() - input.stripLeading().length());
            String trailing = input.substring(input.stripTrailing().length());
            return leading + fullTr + trailing;
         }

         StringBuilder result = new StringBuilder();
         int i = 0;

         while (i < input.length()) {
            char c = input.charAt(i);
            if (!Character.isLetter(c) && c != '-') {
               result.append(c);
               i++;
            } else {
               int j = i;

               while (j < input.length() && (Character.isLetter(input.charAt(j)) || input.charAt(j) == '-')) {
                  j++;
               }

               String bestTr = null;
               int bestEnd = j;

               for (int k = input.length(); k >= j; k--) {
                  String candidate = input.substring(i, k).trim();
                  if (!candidate.isEmpty() && (k >= input.length() || !Character.isLetter(input.charAt(k)))) {
                     String tr = manager.translateCharacterInfo(candidate);
                     if (tr != null && !tr.equals(candidate)) {
                        bestTr = tr;
                        bestEnd = k;
                        break;
                     }
                  }
               }

               if (bestTr == null) {
                  result.append(input, i, j);
                  i = j;
               } else {
                  String segment = input.substring(i, bestEnd);
                  String leadSpc = !segment.isEmpty() && segment.charAt(0) == ' ' ? " " : "";
                  String trailSpc = !segment.isEmpty() && segment.charAt(segment.length() - 1) == ' ' ? " " : "";
                  result.append(leadSpc).append(bestTr).append(trailSpc);
                  i = bestEnd;
               }
            }
         }

         return result.toString();
      } else {
         return input;
      }
   }

   private static boolean isSkillValueLine(String cleanedText, String originalText) {
      if (cleanedText == null || cleanedText.isEmpty()) {
         return false;
      } else if (cleanedText.equals("Now") || cleanedText.equals("Next") || cleanedText.contains("NowNext") || cleanedText.matches(".*Now\\s+Next.*")) {
         return true;
      } else if (cleanedText.matches("^\\d+\\.?\\d*%.*\\d+\\.?\\d*%$")) {
         return true;
      } else if (cleanedText.matches("^\\d+\\s*points?.*\\d+\\s*points?$")) {
         return true;
      } else {
         return cleanedText.matches("^[\\d\\.%\\s>]+$") ? true : cleanedText.matches("^[>\\s]+$") || cleanedText.contains(">>>");
      }
   }

   static Component cloneWithTranslation(Component original, String translation) {
      return cloneWithTranslation(original, translation, false);
   }

   static Component cloneWithTranslation(Component original, String translation, boolean preserveSiblings) {
      if (original == null) {
         return createUnicodeComponent(translation);
      }

      MutableComponent cloned = deepCloneMutable(original);
      boolean[] inserted = new boolean[]{false};
      replaceFirstTextNode(cloned, translation, inserted, preserveSiblings);
      if (!inserted[0]) {
         WynncraftTranslatorClient.LOGGER.warn("[cloneWithTranslation] MISS: orig='{}' translation='{}'", original.getString(), translation);
      }

      return cloned;
   }

   private static void replaceFirstTextNode(MutableComponent node, String translation, boolean[] inserted) {
      replaceFirstTextNode(node, translation, inserted, false);
   }

   private static void replaceFirstTextNode(MutableComponent node, String translation, boolean[] inserted, boolean preserveSiblings) {
      String s = getNodeDirectString(node);
      if (s != null && !isPureIconContent(s)) {
         if (!inserted[0]) {
            setNodeDirectString(node, translation);
            Style orig = node.getStyle();
            node.setStyle((orig != null ? orig : Style.EMPTY).withFont(DEFAULT_FONT));
            inserted[0] = true;
            return;
         }

         if (!preserveSiblings) {
            setNodeDirectString(node, "");
         }
      }

      for (Component sibling : node.getSiblings()) {
         if (sibling instanceof MutableComponent mt) {
            replaceFirstTextNode(mt, translation, inserted, preserveSiblings);
         }
      }
   }

   private static boolean isPureIconContent(String content) {
      if (content != null && !content.isEmpty()) {
         for (int i = 0; i < content.length(); i++) {
            char c = content.charAt(i);
            if (c < '\ue000' || c > '\uf8ff') {
               if (Character.isHighSurrogate(c) && i + 1 < content.length() && Character.isLowSurrogate(content.charAt(i + 1))) {
                  i++;
               } else if (!Character.isWhitespace(c)) {
                  return false;
               }
            }
         }

         return true;
      } else {
         return true;
      }
   }

   private static String getNodeDirectString(MutableComponent node) {
      return node.getContents() instanceof LiteralContents lit ? lit.text() : null;
   }

   private static void setNodeDirectString(MutableComponent node, String newStr) {
      try {
         Field f = findTextContentField(node.getClass());
         if (f == null) {
            return;
         }

         f.setAccessible(true);
         f.set(node, PlainTextContents.create(newStr));
      } catch (Exception var3) {
      }
   }

   private static Field findTextContentField(Class<?> cls) {
      while (cls != null) {
         for (Field f : cls.getDeclaredFields()) {
            if (f.getType() == ComponentContents.class || f.getName().equals("content")) {
               return f;
            }
         }

         cls = cls.getSuperclass();
      }

      return null;
   }

   static Component deepCloneText(Component original) {
      return original == null ? Component.empty() : deepCloneInternal(original);
   }

   static MutableComponent deepCloneMutable(Component original) {
      return original == null ? Component.empty() : deepCloneInternal(original);
   }

   private static MutableComponent deepCloneInternal(Component text) {
      if (text == null) {
         return Component.empty();
      }

      String directContent = getDirectContent(text);
      Style style = text.getStyle();
      MutableComponent cloned = directContent != null ? Component.literal(directContent) : Component.empty();
      cloned.setStyle(style != null ? style : Style.EMPTY);
      List<Component> siblings = text.getSiblings();
      if (siblings != null) {
         for (Component sibling : siblings) {
            cloned.append(deepCloneInternal(sibling));
         }
      }

      return cloned;
   }

   private static String getDirectContent(Component text) {
      if (text == null) {
         return "";
      } else {
         return text.getContents() instanceof LiteralContents lit ? lit.text() : "";
      }
   }

   private static boolean containsWynncraftUnicode(String text) {
      if (text != null && !text.isEmpty()) {
         for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= '\ue000' && c <= '\uf8ff') {
               return true;
            }

            if (Character.isHighSurrogate(c)) {
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   @Deprecated
   public static String resolveMenuId(String rawTitle) {
      return ScreenContext.resolveMenuId(rawTitle);
   }

   public static boolean handleSubscriptionPromptClick(double mouseX, double mouseY, int button) {
      return false;
   }

   private static void renderSubscriptionPrompt(GuiGraphics graphics, List<Component> originalLines, Minecraft mc, int mouseX, int mouseY) {
      renderSubscriptionPrompt(graphics, originalLines, mc, mouseX, mouseY, false);
   }

   private static void renderSubscriptionPromptPinned(
      GuiGraphics graphics,
      List<Component> originalLines,
      Minecraft mc,
      int tooltipMouseX,
      int tooltipMouseY,
      int hoverMouseX,
      int hoverMouseY,
      boolean forNpcMenu
   ) {
      renderSubscriptionPromptImpl(graphics, originalLines, mc, tooltipMouseX, tooltipMouseY, forNpcMenu);
   }

   private static void renderSubscriptionPrompt(GuiGraphics graphics, List<Component> originalLines, Minecraft mc, int mouseX, int mouseY, boolean forNpcMenu) {
      renderSubscriptionPromptImpl(graphics, originalLines, mc, mouseX, mouseY, forNpcMenu);
   }

   private static void renderSubscriptionPromptImpl(
      GuiGraphics graphics, List<Component> originalLines, Minecraft mc, int tooltipMouseX, int tooltipMouseY, boolean forNpcMenu
   ) {
      try {
         if (originalLines != null && !originalLines.isEmpty()) {
            subPromptLastLines = originalLines;
         }

         Font font = mc.font;
         int screenWidth = mc.getWindow().getGuiScaledWidth();
         int screenHeight = mc.getWindow().getGuiScaledHeight();
         int mouseX = tooltipMouseX;
         int mouseY = tooltipMouseY;
         int tooltipX;
         int tooltipY;
         int tooltipBoxWidth;
         int tooltipBoxHeight;
         if (lastRealTooltipX >= 0) {
            tooltipX = lastRealTooltipX;
            tooltipY = lastRealTooltipY;
            tooltipBoxWidth = lastRealTooltipW;
            tooltipBoxHeight = lastRealTooltipH;
         } else {
            int origWidth = 0;
            int lineCount = 0;
            if (originalLines != null) {
               for (Component line : originalLines) {
                  int w = font.width(line);
                  if (w > origWidth) {
                     origWidth = w;
                  }

                  lineCount++;
               }
            }

            tooltipBoxWidth = origWidth + 8;
            tooltipBoxHeight = lineCount * 10 + 8;
            tooltipX = mouseX + 12;
            tooltipY = mouseY - 12;
            if (tooltipX + tooltipBoxWidth > screenWidth - 4) {
               tooltipX = mouseX - 12 - tooltipBoxWidth;
            }

            if (tooltipX < 4) {
               tooltipX = 4;
            }

            if (tooltipY + tooltipBoxHeight > screenHeight - 4) {
               tooltipY = screenHeight - tooltipBoxHeight - 4;
            }

            if (tooltipY < 4) {
               tooltipY = 4;
            }
         }

         int BADGE_PAD_H = 5;
         int BADGE_PAD_V = 2;
         int ALT_PAD_H = 4;
         int BTN_GAP = 2;
         int TOOLTIP_BORDER = 4;
         if (tooltipX != subCachedLastTooltipX || tooltipY != subCachedLastTooltipY) {
            subCachedLastTooltipX = tooltipX;
            subCachedLastTooltipY = tooltipY;
            String badgeLabel0 = "❖ ПОДПИСКА";
            int badgeTextW0 = font.width(Component.literal(badgeLabel0).setStyle(Style.EMPTY.withBold(true)));
            subCachedBadgeW = badgeTextW0 + 10;
            subCachedBadgeH = 13;
            String altLabel0 = "ALT";
            int altTextW0 = font.width(Component.literal(altLabel0).setStyle(Style.EMPTY.withBold(true)));
            subCachedAltW = altTextW0 + 8;
            int groupW0 = subCachedAltW + 2 + subCachedBadgeW;
            int tooltipVisualRight0 = tooltipX + tooltipBoxWidth + 4;
            int tooltipVisualBottom0 = tooltipY + tooltipBoxHeight + 4;
            subCachedGroupX = tooltipVisualRight0 - groupW0;
            subCachedGroupY = tooltipVisualBottom0 + 1;
            subCachedGroupX = Math.max(tooltipX - 4, Math.min(subCachedGroupX, screenWidth - groupW0 - 2));
            subCachedGroupY = Math.max(2, subCachedGroupY);
         }

         String badgeLabel = "❖ ПОДПИСКА";
         String altLabel = "ALT";
         int badgeW = subCachedBadgeW;
         int badgeH = subCachedBadgeH;
         int altW = subCachedAltW;
         int altH = badgeH;
         int groupW = altW + 2 + badgeW;
         int groupX = subCachedGroupX;
         int groupY = subCachedGroupY;
         int altX = groupX;
         int altY = groupY;
         int badgeX = groupX + altW + 2;
         int badgeY = groupY;
         subBadgeX = badgeX;
         subBadgeY = badgeY;
         subBadgeW = badgeW;
         subBadgeH = badgeH;
         boolean altActive = subAltHeld;
         int altBg = altActive ? -8635667 : -13821106;
         int altBorder = altActive ? -1452545 : -8635667;
         int altTextColor = altActive ? -1 : -5796870;
         graphics.fill(altX, altY, altX + altW, altY + altH, altBg);
         graphics.fill(altX, altY, altX + altW, altY + 1, altBorder);
         graphics.fill(altX, altY + altH - 1, altX + altW, altY + altH, altBorder);
         graphics.fill(altX, altY, altX + 1, altY + altH, altBorder);
         graphics.fill(altX + altW - 1, altY, altX + altW, altY + altH, altBorder);
         graphics.drawString(
            font,
            Component.literal(altLabel).setStyle(Style.EMPTY.withColor(altTextColor).withBold(true)).getVisualOrderText(),
            altX + 4,
            altY + 2,
            altTextColor
         );
         int BADGE_BG = -10804810;
         int BADGE_BORDER = -8635667;
         graphics.fill(badgeX, badgeY, badgeX + badgeW, badgeY + badgeH, -10804810);
         graphics.fill(badgeX, badgeY, badgeX + badgeW, badgeY + 1, -8635667);
         graphics.fill(badgeX, badgeY + badgeH - 1, badgeX + badgeW, badgeY + badgeH, -8635667);
         graphics.fill(badgeX, badgeY, badgeX + 1, badgeY + badgeH, -8635667);
         graphics.fill(badgeX + badgeW - 1, badgeY, badgeX + badgeW, badgeY + badgeH, -8635667);
         graphics.drawString(
            font, Component.literal(badgeLabel).setStyle(Style.EMPTY.withColor(15324671).withBold(true)).getVisualOrderText(), badgeX + 5, badgeY + 2, -1452545
         );
         if (subAltHeld) {
            renderBadgePopup(graphics, font, groupX, badgeY, groupW, badgeH, screenWidth, screenHeight, forNpcMenu, false);
         }
      } catch (Exception e) {
         WynncraftTranslatorClient.LOGGER.warn("[SubscriptionPrompt] Render error: {}", e.getMessage());
      }
   }

   private static void renderBadgePopup(
      GuiGraphics graphics,
      Font font,
      int badgeX,
      int badgeY,
      int badgeW,
      int badgeH,
      int screenWidth,
      int screenHeight,
      boolean forNpcMenu,
      boolean showAltHint
   ) {
      String featureLine = forNpcMenu ? "Перевод NPC меню" : "Перевод Ability Tree";
      String[] lines;
      if (showAltHint) {
         lines = new String[]{"❖ WynncraftTranslator", "Зажмите ALT чтобы", "зафиксировать тултип.", "Тултип останется видимым", "пока удерживаете Alt."};
      } else {
         lines = new String[]{"❖ WynncraftTranslator", featureLine + " доступен", "только подписчикам.", "Подписка оформляется", "на нашем Discord сервере."};
      }

      int POP_PAD_H = 6;
      int POP_PAD_V = 5;
      int LINE_H = 10;
      int popW = 0;

      for (String l : lines) {
         int w = font.width(l);
         if (w > popW) {
            popW = w;
         }
      }

      popW += 12;
      int popH = lines.length * 10 + 10;
      int popX = badgeX + badgeW - popW;
      int popY = badgeY - popH - 4;
      if (popY < 2) {
         popY = badgeY + badgeH + 4;
      }

      popX = Math.max(2, Math.min(popX, screenWidth - popW - 2));
      popY = Math.max(2, popY);
      int POP_BG = -267384800;
      int POP_BORDER = -8635667;
      int POP_BORDER2 = -10804810;
      graphics.fill(popX, popY, popX + popW, popY + popH, -267384800);
      graphics.fill(popX, popY, popX + popW, popY + 1, -8635667);
      graphics.fill(popX, popY + popH - 1, popX + popW, popY + popH, -10804810);
      graphics.fill(popX, popY, popX + 1, popY + popH, -8635667);
      graphics.fill(popX + popW - 1, popY, popX + popW, popY + popH, -10804810);
      int ty = popY + 5;

      for (int i = 0; i < lines.length; i++) {
         int color;
         Style style;
         if (i == 0) {
            color = -22016;
            style = Style.EMPTY.withColor(16755200).withBold(true);
         } else if (i <= 2) {
            color = -3355444;
            style = Style.EMPTY.withColor(13421772);
         } else {
            color = -5796870;
            style = Style.EMPTY.withColor(10980346).withItalic(true);
         }

         graphics.drawString(font, Component.literal(lines[i]).setStyle(style).getVisualOrderText(), popX + 6, ty, color);
         ty += 10;
      }
   }

   private static List<MutableComponent> buildSubscriptionPromptLines(boolean forNpcMenu) {
      List<MutableComponent> lines = new ArrayList<>();
      lines.add(Component.literal("[WynncraftTranslator]").setStyle(Style.EMPTY.withColor(ChatFormatting.GOLD).withBold(true)));
      return lines;
   }

   static {
      GEAR_TYPE_ICONS.put("HELMET", "\ue000");
      GEAR_TYPE_ICONS.put("CHESTPLATE", "\ue001");
      GEAR_TYPE_ICONS.put("LEGGINGS", "\ue002");
      GEAR_TYPE_ICONS.put("BOOTS", "\ue003");
      GEAR_TYPE_ICONS.put("BOW", "\ue004");
      GEAR_TYPE_ICONS.put("DAGGER", "\ue005");
      GEAR_TYPE_ICONS.put("WAND", "\ue006");
      GEAR_TYPE_ICONS.put("RELIK", "\ue007");
      GEAR_TYPE_ICONS.put("SPEAR", "\ue008");
      GEAR_TYPE_ICONS.put("RING", "\ue014");
      GEAR_TYPE_ICONS.put("BRACELET", "\ue015");
      GEAR_TYPE_ICONS.put("NECKLACE", "\ue016");
      GEAR_TYPE_ICONS.put("MASTERY_TOME", "\ue028");
      GEAR_TYPE_ICONS.put("TOME", "\ue028");
      GEAR_TYPE_ICONS.put("CHARM", "\ue029");
   }

   @Deprecated
   private enum GuiContext {
      ABILITY_TREE,
      NPC_MENU,
      CHARACTER_INFO,
      INVENTORY_ITEM;
   }

   private static final class MergedDescription {
      final HashSet<Integer> lineIndices;
      final String translation;

      MergedDescription(HashSet<Integer> idx, String tr) {
         this.lineIndices = idx;
         this.translation = tr;
      }
   }
}
