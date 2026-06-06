package com.wynncraft.translator.render;

import com.wynncraft.translator.WynncraftTranslatorClient;
import com.wynncraft.translator.translation.TranslationManager;
import com.wynncraft.translator.util.TooltipStorage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

public class TranslatedTooltipRenderer {
   private static final int TOOLTIP_GAP = 10;
   private static final int PADDING = 4;
   private static final int BACKGROUND_COLOR = -267386864;
   private static final int BORDER_COLOR = -13726889;
   private static final Pattern COLOR_PATTERN = Pattern.compile("§[0-9a-fk-orA-FK-OR]|§[xX](§[0-9a-fA-F]){6}");
   private static final Pattern PUA_PATTERN = Pattern.compile("[\\uE000-\\uF8FF]|[\\uD800-\\uDBFF][\\uDC00-\\uDFFF]");
   private static final Map<String, String> GEAR_TYPE_ICONS = new HashMap<>();
   private static final Pattern TIER_TYPE_FRUMA_PATTERN = Pattern.compile(
      "(?:NORMAL|UNIQUE|RARE|LEGENDARY|FABLED|MYTHIC|SET|CRAFTED)\\s+(HELMET|CHESTPLATE|LEGGINGS|BOOTS|RING|BRACELET|NECKLACE|BOW|WAND|SPEAR|DAGGER|RELIK|TOME|CHARM)",
      2
   );
   private static final Pattern TIER_TYPE_CLASSIC_PATTERN = Pattern.compile(
      "(?:Normal|Unique|Rare|Legendary|Fabled|Mythic|Set|Crafted)\\s+(Helmet|Chestplate|Leggings|Boots|Ring|Bracelet|Necklace|Bow|Wand|Spear|Dagger|Relik|Tome|Charm)",
      2
   );
   private static final FontDescription DEFAULT_FONT = FontDescription.DEFAULT;

   private static Component applyUnicodeFont(Component component) {
      if (component == null) {
         return Component.empty();
      } else {
         Style defaultFontStyle = Style.EMPTY.withFont(DEFAULT_FONT);
         if (component instanceof MutableComponent mutable) {
            Style style = mutable.getStyle();
            Style newStyle = (style != null ? style : Style.EMPTY).withFont(DEFAULT_FONT);
            return mutable.setStyle(newStyle);
         } else {
            return Component.literal(component.getString()).setStyle(defaultFontStyle);
         }
      }
   }

   private static Component createUnicodeComponent(String text) {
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

               char code = text.charAt(i + 1);
               currentStyle = applyColorCode(currentStyle, code);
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
      Style resetStyle = Style.EMPTY.withFont(DEFAULT_FONT);
      Style safeStyle = style != null ? style.withFont(DEFAULT_FONT) : resetStyle;
      switch (Character.toLowerCase(code)) {
         case '0':
            return safeStyle.withColor(ChatFormatting.BLACK);
         case '1':
            return safeStyle.withColor(ChatFormatting.DARK_BLUE);
         case '2':
            return safeStyle.withColor(ChatFormatting.DARK_GREEN);
         case '3':
            return safeStyle.withColor(ChatFormatting.DARK_AQUA);
         case '4':
            return safeStyle.withColor(ChatFormatting.DARK_RED);
         case '5':
            return safeStyle.withColor(ChatFormatting.DARK_PURPLE);
         case '6':
            return safeStyle.withColor(ChatFormatting.GOLD);
         case '7':
            return safeStyle.withColor(ChatFormatting.GRAY);
         case '8':
            return safeStyle.withColor(ChatFormatting.DARK_GRAY);
         case '9':
            return safeStyle.withColor(ChatFormatting.BLUE);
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
            return safeStyle;
         case 'a':
            return safeStyle.withColor(ChatFormatting.GREEN);
         case 'b':
            return safeStyle.withColor(ChatFormatting.AQUA);
         case 'c':
            return safeStyle.withColor(ChatFormatting.RED);
         case 'd':
            return safeStyle.withColor(ChatFormatting.LIGHT_PURPLE);
         case 'e':
            return safeStyle.withColor(ChatFormatting.YELLOW);
         case 'f':
            return safeStyle.withColor(ChatFormatting.WHITE);
         case 'k':
            return safeStyle.withObfuscated(true);
         case 'l':
            return safeStyle.withBold(true);
         case 'm':
            return safeStyle.withStrikethrough(true);
         case 'n':
            return safeStyle.withUnderlined(true);
         case 'o':
            return safeStyle.withItalic(true);
         case 'r':
            return resetStyle;
      }
   }

   private static Component applyUnicodeFontRecursive(Component component) {
      if (component == null) {
         return Component.empty();
      }

      MutableComponent result = Component.empty();
      String content = component.getString();
      if (!content.isEmpty()) {
         result.append(component.copy());
      }

      return result;
   }

   public static void renderTranslatedTooltip(GuiGraphics context, List<Component> originalTooltip, int originalX, int originalY, int originalWidth) {
      if (originalTooltip != null && !originalTooltip.isEmpty()) {
         WynncraftTranslatorClient instance = WynncraftTranslatorClient.getInstance();
         if (instance != null && instance.isEnabled()) {
            TranslationManager manager = instance.getTranslationManager();
            if (manager != null) {
               Minecraft client = Minecraft.getInstance();
               Font font = client.font;
               List<Component> translatedComponents = TooltipStorage.getTranslatedTooltip();
               if (translatedComponents != null && !translatedComponents.isEmpty()) {
                  boolean hasAnyTranslation = false;

                  for (int i = 0; i < Math.min(translatedComponents.size(), originalTooltip.size()); i++) {
                     String original = originalTooltip.get(i).getString();
                     String translated = translatedComponents.get(i).getString();
                     String cleanOriginal = cleanText(original);
                     if (!cleanOriginal.equals(cleanText(translated))) {
                        hasAnyTranslation = true;
                        break;
                     }
                  }

                  if (hasAnyTranslation) {
                     List<String> translatedLines = new ArrayList<>();

                     for (Component comp : translatedComponents) {
                        translatedLines.add(comp.getString());
                     }

                     int lineHeight = 11;
                     int translatedWidth = 0;

                     for (Component comp : translatedComponents) {
                        int lineWidth = font.width(comp);
                        if (lineWidth > translatedWidth) {
                           translatedWidth = lineWidth;
                        }
                     }

                     if (translatedWidth < 80) {
                        translatedWidth = 80;
                     }

                     int maxWidth = 300;
                     if (translatedWidth > 300) {
                        translatedLines = wrapLines(translatedLines, font, maxWidth);
                        translatedWidth = maxWidth;
                     }

                     int translatedHeight = translatedComponents.size() * lineHeight;
                     int translatedX = originalX + originalWidth + 10;
                     int translatedY = originalY;
                     int screenWidth = client.getWindow().getGuiScaledWidth();
                     int screenHeight = client.getWindow().getGuiScaledHeight();
                     if (translatedX + translatedWidth + 8 > screenWidth && (translatedX = originalX - translatedWidth - 8 - 10) < 0) {
                        translatedX = 5;
                     }

                     if (translatedY + translatedHeight + 8 > screenHeight) {
                        translatedY = screenHeight - translatedHeight - 8 - 5;
                     }

                     if (translatedY < 5) {
                        translatedY = 5;
                     }

                     int x1 = translatedX - 4;
                     int y1 = translatedY - 4;
                     int x2 = translatedX + translatedWidth + 4;
                     int y2 = translatedY + translatedHeight + 4;
                     context.fill(x1, y1, x2, y2, -267386864);
                     context.fill(x1 - 1, y1 - 1, x2 + 1, y1, -13726889);
                     context.fill(x1 - 1, y2, x2 + 1, y2 + 1, -13726889);
                     context.fill(x1 - 1, y1, x1, y2, -13726889);
                     context.fill(x2, y1, x2 + 1, y2, -13726889);
                     int lineY = translatedY;

                     for (Component comp : translatedComponents) {
                        if (comp != null && !comp.getString().isEmpty()) {
                           context.drawString(font, comp, translatedX, lineY, 16777215, true);
                        }

                        lineY += lineHeight;
                     }
                  }
               }
            }
         }
      }
   }

   private static String extractGearTypeFromTooltip(List<Component> tooltip) {
      for (Component line : tooltip) {
         String text = line.getString();
         String cleanText = cleanText(text);
         Matcher matcher = TIER_TYPE_FRUMA_PATTERN.matcher(cleanText);
         if (matcher.find()) {
            return matcher.group(1).toUpperCase();
         }

         matcher = TIER_TYPE_CLASSIC_PATTERN.matcher(cleanText);
         if (matcher.find()) {
            return matcher.group(1).toUpperCase();
         }
      }

      return null;
   }

   private static Component extractIconFromFirstLine(List<Component> tooltip) {
      if (tooltip != null && !tooltip.isEmpty()) {
         Component firstLine = tooltip.get(0);
         return findIconInComponent(firstLine);
      } else {
         return null;
      }
   }

   private static Component findIconInComponent(Component component) {
      if (component == null) {
         return null;
      }

      for (Component sibling : component.getSiblings()) {
         String text = sibling.getString();

         for (char c : text.toCharArray()) {
            if (c >= '\ue000' && c <= '\uf8ff') {
               return sibling;
            }
         }

         Component found = findIconInComponent(sibling);
         if (found != null) {
            return found;
         }
      }

      String ownText = component.getString();

      for (int i = 0; i < ownText.length(); i++) {
         char c = ownText.charAt(i);
         if (c >= '\ue000' && c <= '\uf8ff') {
            MutableComponent iconOnly = Component.literal(String.valueOf(c));
            iconOnly.setStyle(component.getStyle() != null ? component.getStyle() : Style.EMPTY);
            return iconOnly;
         }
      }

      return null;
   }

   private static Component createHeaderWithOriginalIcon(String headerText, Component originalIcon) {
      MutableComponent result = Component.empty();
      result.append(originalIcon);
      result.append(" ");
      result.append(createUnicodeComponent(headerText));
      return result;
   }

   private static Component createHeaderWithIcon(String headerText, String iconChar) {
      MutableComponent result = Component.empty();
      MutableComponent iconComponent = Component.literal(iconChar);
      result.append(iconComponent);
      result.append(" ");
      result.append(headerText);
      return result;
   }

   private static String extractFormattingPrefix(String text) {
      if (text != null && !text.isEmpty()) {
         StringBuilder prefix = new StringBuilder();
         int i = 0;

         while (i < text.length()) {
            char c = text.charAt(i);
            if ((c == 167 || c == 167) && i + 1 < text.length()) {
               char code = text.charAt(i + 1);
               if ((code == 'x' || code == 'X') && i + 13 < text.length()) {
                  prefix.append(text, i, i + 14);
                  i += 14;
                  continue;
               }

               if (code >= '0' && code <= '9'
                  || code >= 'a' && code <= 'f'
                  || code >= 'A' && code <= 'F'
                  || code >= 'k' && code <= 'o'
                  || code >= 'K' && code <= 'O'
                  || code == 'r'
                  || code == 'R') {
                  prefix.append(c).append(code);
                  i += 2;
                  continue;
               }
            }

            if (Character.isHighSurrogate(c) && i + 1 < text.length() && Character.isLowSurrogate(text.charAt(i + 1))) {
               i += 2;
            } else if (c >= '\ue000' && c <= '\uf8ff') {
               i++;
            } else if (isIconCharacter(c)) {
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

   private static boolean isIconCharacter(char c) {
      return c == 10084
         || c == 9829
         || c == 10004
         || c == 10006
         || c == 10020
         || c == 10022
         || c == 10057
         || c == 10041
         || c == 10059
         || c == 10023
         || c == 10024
         || c == 11088
         || c == 9733
         || c == 9734
         || c == 10040
         || c == 10042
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

   private static List<Component> extractIconComponentsFromLine(Component originalLine) {
      if (originalLine == null) {
         return new ArrayList<>();
      }

      ArrayList<Component> iconComponents = new ArrayList<>();

      for (Component part : originalLine.toFlatList()) {
         String text = part.getString();
         if (!text.isEmpty()) {
            boolean hasIcon = false;

            for (int i = 0; i < text.length(); i++) {
               char c = text.charAt(i);
               if (c >= '\ue000' && c <= '\uf8ff') {
                  hasIcon = true;
                  break;
               }

               int codePoint;
               char low;
               if (Character.isHighSurrogate(c)
                  && i + 1 < text.length()
                  && Character.isLowSurrogate(low = text.charAt(i + 1))
                  && (codePoint = Character.toCodePoint(c, low)) >= 983040
                  && codePoint <= 1048575) {
                  hasIcon = true;
                  break;
               }

               if (isIconCharacter(c) || c == 10003 || c == 10004 || c == 9989) {
                  hasIcon = true;
                  break;
               }
            }

            if (hasIcon) {
               iconComponents.add(part);
            }
         }
      }

      return iconComponents;
   }

   private static Component createTranslatedLineWithIcons(String translatedText, Component originalLine) {
      List<Component> iconComponents = extractIconComponentsFromLine(originalLine);
      if (iconComponents.isEmpty()) {
         return createUnicodeComponent(translatedText);
      }

      MutableComponent result = Component.empty();

      for (Component icon : iconComponents) {
         result.append(icon);
         String iconText = icon.getString();
         if (!iconText.isEmpty() && !iconText.endsWith(" ")) {
            result.append(" ");
         }
      }

      String cleanTranslation = translatedText;

      for (Component icon : iconComponents) {
         String iconStr = icon.getString();
         if (cleanTranslation.startsWith(iconStr)) {
            cleanTranslation = cleanTranslation.substring(iconStr.length()).trim();
         }
      }

      if (!cleanTranslation.isEmpty()) {
         result.append(createUnicodeComponent(cleanTranslation));
      }

      return result;
   }

   private static String removeUnrenderableCharacters(String text) {
      if (text != null && !text.isEmpty()) {
         StringBuilder sb = new StringBuilder();
         int i = 0;

         while (i < text.length()) {
            char c = text.charAt(i);
            if ((c == 167 || c == 167) && i + 1 < text.length()) {
               char code = text.charAt(i + 1);
               if ((code == 'x' || code == 'X') && i + 13 < text.length()) {
                  sb.append(text, i, i + 14);
                  i += 14;
                  continue;
               }

               if (code >= '0' && code <= '9'
                  || code >= 'a' && code <= 'f'
                  || code >= 'A' && code <= 'F'
                  || code >= 'k' && code <= 'o'
                  || code >= 'K' && code <= 'O'
                  || code == 'r'
                  || code == 'R') {
                  sb.append(c).append(code);
                  i += 2;
                  continue;
               }
            }

            if (c >= '\ud800' && c <= '\udbff') {
               char next;
               if (i + 1 < text.length() && (next = text.charAt(i + 1)) >= '\udc00' && next <= '\udfff') {
                  i += 2;
               } else {
                  i++;
               }
            } else if (c >= '\udc00' && c <= '\udfff') {
               i++;
            } else if (c >= '\ue000' && c <= '\uf8ff') {
               sb.append(c);
               i++;
            } else if (Character.isISOControl(c) && c != '\n' && c != '\r' && c != '\t') {
               i++;
            } else if (isIconCharacter(c)) {
               sb.append(c);
               i++;
            } else if (c < ' ') {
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

   private static String cleanText(String text) {
      if (text == null) {
         return "";
      }

      String cleaned = COLOR_PATTERN.matcher(text).replaceAll("");
      cleaned = PUA_PATTERN.matcher(cleaned).replaceAll("");
      StringBuilder sb = new StringBuilder();

      for (int i = 0; i < cleaned.length(); i++) {
         char c = cleaned.charAt(i);
         if (c >= '\ud800' && c <= '\udbff') {
            char next;
            if (i + 1 < cleaned.length() && (next = cleaned.charAt(i + 1)) >= '\udc00' && next <= '\udfff') {
               i++;
            }
         } else if ((c < '\udc00' || c > '\udfff') && (c < '\ue000' || c > '\uf8ff') && !isIconCharacter(c) && (!Character.isISOControl(c) || c == ' ')) {
            sb.append(c);
         }
      }

      return sb.toString().replaceAll("\\s+", " ").trim();
   }

   private static String preserveFormattingWithTranslation(String originalText, String cleanedText, String translation) {
      if (originalText == null || translation == null) {
         return translation;
      }

      if (originalText.equals(cleanedText)) {
         return translation;
      }

      List<TranslatedTooltipRenderer.FormattingSegment> segments = parseFormattingSegments(originalText);
      String[] translatedWords = translation.split("\\s+");
      int translatedWordIndex = 0;
      StringBuilder result = new StringBuilder();

      for (TranslatedTooltipRenderer.FormattingSegment segment : segments) {
         if (segment.isFormatting) {
            result.append(segment.content);
         } else if (translatedWordIndex < translatedWords.length) {
            result.append(translatedWords[translatedWordIndex]);
            translatedWordIndex++;
         } else {
            result.append(segment.content);
         }
      }

      while (translatedWordIndex < translatedWords.length) {
         result.append(" ").append(translatedWords[translatedWordIndex]);
         translatedWordIndex++;
      }

      return result.toString();
   }

   private static List<TranslatedTooltipRenderer.FormattingSegment> parseFormattingSegments(String text) {
      ArrayList<TranslatedTooltipRenderer.FormattingSegment> segments = new ArrayList<>();
      StringBuilder current = new StringBuilder();
      boolean currentIsFormatting = true;
      int i = 0;

      while (i < text.length()) {
         char c = text.charAt(i);
         if ((c == 167 || c == 167) && i + 1 < text.length()) {
            if (!currentIsFormatting && current.length() > 0) {
               segments.add(new TranslatedTooltipRenderer.FormattingSegment(current.toString(), false));
               current = new StringBuilder();
            }

            currentIsFormatting = true;
            char code = text.charAt(i + 1);
            if ((code == 'x' || code == 'X') && i + 13 < text.length()) {
               current.append(text, i, i + 14);
               i += 14;
            } else {
               current.append(c).append(code);
               i += 2;
            }
         } else if (Character.isHighSurrogate(c)) {
            if (!currentIsFormatting && current.length() > 0) {
               segments.add(new TranslatedTooltipRenderer.FormattingSegment(current.toString(), false));
               current = new StringBuilder();
            }

            currentIsFormatting = true;
            current.append(c);
            if (i + 1 < text.length() && Character.isLowSurrogate(text.charAt(i + 1))) {
               current.append(text.charAt(i + 1));
               i += 2;
            } else {
               i++;
            }
         } else if (c >= '\ue000' && c <= '\uf8ff') {
            if (!currentIsFormatting && current.length() > 0) {
               segments.add(new TranslatedTooltipRenderer.FormattingSegment(current.toString(), false));
               current = new StringBuilder();
            }

            currentIsFormatting = true;
            current.append(c);
            i++;
         } else if (Character.isWhitespace(c)) {
            if (currentIsFormatting) {
               current.append(c);
            } else {
               if (current.length() > 0) {
                  segments.add(new TranslatedTooltipRenderer.FormattingSegment(current.toString(), false));
                  current = new StringBuilder();
               }

               segments.add(new TranslatedTooltipRenderer.FormattingSegment(String.valueOf(c), true));
               currentIsFormatting = true;
            }

            i++;
         } else {
            if (currentIsFormatting && current.length() > 0) {
               segments.add(new TranslatedTooltipRenderer.FormattingSegment(current.toString(), true));
               current = new StringBuilder();
            }

            currentIsFormatting = false;
            current.append(c);
            i++;
         }
      }

      if (current.length() > 0) {
         segments.add(new TranslatedTooltipRenderer.FormattingSegment(current.toString(), currentIsFormatting));
      }

      return segments;
   }

   private static List<String> wrapLines(List<String> lines, Font font, int maxWidth) {
      ArrayList<String> result = new ArrayList<>();

      for (String line : lines) {
         if (!line.isEmpty() && font.width(line) > maxWidth) {
            String[] words = line.split(" ");
            StringBuilder currentLine = new StringBuilder();

            for (String word : words) {
               String testLine = currentLine.length() == 0 ? word : currentLine + " " + word;
               if (font.width(testLine) <= maxWidth) {
                  if (currentLine.length() > 0) {
                     currentLine.append(" ");
                  }

                  currentLine.append(word);
               } else if (currentLine.length() > 0) {
                  result.add(currentLine.toString());
                  currentLine = new StringBuilder(word);
               } else {
                  result.add(word);
               }
            }

            if (currentLine.length() > 0) {
               result.add(currentLine.toString());
            }
         } else {
            result.add(line);
         }
      }

      return result;
   }

   public static int calculateTooltipWidth(List<Component> tooltip) {
      Minecraft client = Minecraft.getInstance();
      Font font = client.font;
      int maxWidth = 0;

      for (Component line : tooltip) {
         int width = font.width(line);
         if (width > maxWidth) {
            maxWidth = width;
         }
      }

      return maxWidth;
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

   private static class FormattingSegment {
      final String content;
      final boolean isFormatting;

      FormattingSegment(String content, boolean isFormatting) {
         this.content = content;
         this.isFormatting = isFormatting;
      }
   }
}
