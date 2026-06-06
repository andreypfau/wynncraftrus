package com.wynncraft.translator.util;

import com.wynncraft.translator.WynncraftTranslatorClient;
import com.wynncraft.translator.translation.TranslationManager;
import java.lang.Character.UnicodeScript;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentContents;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.chat.contents.PlainTextContents.LiteralContents;

public class TextTranslationHelper {
   private static final FontDescription DEFAULT_FONT = FontDescription.DEFAULT;

   public static Component translateText(Component text) {
      if (text == null) {
         return null;
      } else {
         TranslationManager manager = WynncraftTranslatorClient.getInstance().getTranslationManager();
         boolean showWithOriginal = WynncraftTranslatorClient.getInstance().getConfigManager().getConfig().showOriginalWithTranslation;
         String content = text.getString();
         if (content.isEmpty()) {
            return text;
         } else if (containsWynncraftIcons(content)) {
            return translateTextPreservingIcons(text, manager, showWithOriginal);
         } else {
            String stripped = manager.stripColorCodes(content).trim();
            String translation = manager.getTranslationOnly(stripped);
            if (translation != null) {
               return showWithOriginal ? createOriginalWithTranslation(text, stripped, translation) : rebuildTextWithTranslation(text, translation);
            } else {
               return translateTextParts(text, manager, showWithOriginal);
            }
         }
      }
   }

   private static boolean containsWynncraftIcons(String text) {
      if (text == null) {
         return false;
      }

      for (int i = 0; i < text.length(); i++) {
         char c = text.charAt(i);
         if (c >= '\ue000' && c <= '\uf8ff') {
            return true;
         }
      }

      return false;
   }

   private static Component translateTextPreservingIcons(Component text, TranslationManager manager, boolean showWithOriginal) {
      MutableComponent result = Component.empty();
      processTextPreservingIcons(text, result, manager, showWithOriginal);
      return result;
   }

   private static void processTextPreservingIcons(Component text, MutableComponent result, TranslationManager manager, boolean showWithOriginal) {
      ComponentContents contents = text.getContents();
      Style style = text.getStyle();
      if (contents instanceof LiteralContents plainContent) {
         String original = plainContent.text();
         if (isIconOnlyContent(original)) {
            result.append(Component.literal(original).setStyle(style));
         } else if (!original.isEmpty()) {
            String trimmed = original.trim();
            String translation = manager.getTranslationOnly(trimmed);
            if (translation != null) {
               Style styleWithFont = (style != null ? style : Style.EMPTY).withFont(DEFAULT_FONT);
               if (showWithOriginal) {
                  result.append(Component.literal(trimmed).setStyle(styleWithFont));
                  result.append(Component.literal(" (").withStyle(styleWithFont.withColor(11184810)));
                  result.append(Component.literal(translation).withStyle(styleWithFont.withColor(5635925).withItalic(true)));
                  result.append(Component.literal(")").withStyle(styleWithFont.withColor(11184810)));
               } else {
                  String prefix = original.startsWith(" ") ? " " : "";
                  String suffix = original.endsWith(" ") ? " " : "";
                  result.append(Component.literal(prefix + translation + suffix).setStyle(styleWithFont));
               }
            } else {
               Style styleWithFont = (style != null ? style : Style.EMPTY).withFont(DEFAULT_FONT);
               result.append(Component.literal(original).setStyle(styleWithFont));
            }
         }
      } else {
         result.append(MutableComponent.create(contents).setStyle(style));
      }

      for (Component sibling : text.getSiblings()) {
         processTextPreservingIcons(sibling, result, manager, showWithOriginal);
      }
   }

   private static boolean isIconOnlyContent(String content) {
      if (content != null && !content.isEmpty()) {
         for (int i = 0; i < content.length(); i++) {
            char c = content.charAt(i);
            if ((c < '\ue000' || c > '\uf8ff') && !Character.isHighSurrogate(c) && !Character.isLowSurrogate(c) && !Character.isWhitespace(c)) {
               return false;
            }
         }

         return true;
      } else {
         return false;
      }
   }

   private static Component rebuildTextWithTranslation(Component original, String translation) {
      return parseColorCodes(translation);
   }

   private static Component parseColorCodes(String text) {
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
      Style newStyle = Style.EMPTY.withFont(DEFAULT_FONT);
      switch (Character.toLowerCase(code)) {
         case '0':
            return newStyle.withColor(ChatFormatting.BLACK);
         case '1':
            return newStyle.withColor(ChatFormatting.DARK_BLUE);
         case '2':
            return newStyle.withColor(ChatFormatting.DARK_GREEN);
         case '3':
            return newStyle.withColor(ChatFormatting.DARK_AQUA);
         case '4':
            return newStyle.withColor(ChatFormatting.DARK_RED);
         case '5':
            return newStyle.withColor(ChatFormatting.DARK_PURPLE);
         case '6':
            return newStyle.withColor(ChatFormatting.GOLD);
         case '7':
            return newStyle.withColor(ChatFormatting.GRAY);
         case '8':
            return newStyle.withColor(ChatFormatting.DARK_GRAY);
         case '9':
            return newStyle.withColor(ChatFormatting.BLUE);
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
            return style.withFont(DEFAULT_FONT);
         case 'a':
            return newStyle.withColor(ChatFormatting.GREEN);
         case 'b':
            return newStyle.withColor(ChatFormatting.AQUA);
         case 'c':
            return newStyle.withColor(ChatFormatting.RED);
         case 'd':
            return newStyle.withColor(ChatFormatting.LIGHT_PURPLE);
         case 'e':
            return newStyle.withColor(ChatFormatting.YELLOW);
         case 'f':
            return newStyle.withColor(ChatFormatting.WHITE);
         case 'k':
            return style.withFont(DEFAULT_FONT).withObfuscated(true);
         case 'l':
            return style.withFont(DEFAULT_FONT).withBold(true);
         case 'm':
            return style.withFont(DEFAULT_FONT).withStrikethrough(true);
         case 'n':
            return style.withFont(DEFAULT_FONT).withUnderlined(true);
         case 'o':
            return style.withFont(DEFAULT_FONT).withItalic(true);
         case 'r':
            return newStyle;
      }
   }

   private static Component createOriginalWithTranslation(Component original, String originalText, String translation) {
      Style style = original.getStyle();
      Style styleWithFont = (style != null ? style : Style.EMPTY).withFont(DEFAULT_FONT);
      MutableComponent result = Component.literal(originalText).setStyle(styleWithFont);
      result.append(Component.literal(" (").withStyle(styleWithFont.withColor(11184810)));
      result.append(Component.literal(translation).withStyle(styleWithFont.withColor(5635925).withItalic(true)));
      result.append(Component.literal(")").withStyle(styleWithFont.withColor(11184810)));
      return result;
   }

   private static Component translateTextParts(Component text, TranslationManager manager, boolean showWithOriginal) {
      ComponentContents contents = text.getContents();
      Style style = text.getStyle();
      Style styleWithFont = (style != null ? style : Style.EMPTY).withFont(DEFAULT_FONT);
      List<Component> siblings = text.getSiblings();
      MutableComponent result;
      if (contents instanceof LiteralContents plainContent) {
         String original = plainContent.text();
         String trimmedOriginal = original.trim();
         String translation = manager.getTranslationOnly(trimmedOriginal);
         if (translation != null && showWithOriginal) {
            result = Component.literal(trimmedOriginal).setStyle(styleWithFont);
            result.append(Component.literal(" (").withStyle(styleWithFont.withColor(11184810)));
            result.append(Component.literal(translation).withStyle(styleWithFont.withColor(5635925).withItalic(true)));
            result.append(Component.literal(")").withStyle(styleWithFont.withColor(11184810)));
         } else if (translation != null) {
            String prefix = original.substring(0, original.indexOf(trimmedOriginal.charAt(0)));
            String suffix = original.substring(original.lastIndexOf(trimmedOriginal.charAt(trimmedOriginal.length() - 1)) + 1);
            result = Component.literal(prefix + translation + suffix).setStyle(styleWithFont);
         } else {
            result = Component.literal(original).setStyle(styleWithFont);
         }
      } else if (contents instanceof TranslatableContents translatableContent) {
         String key = translatableContent.getKey().trim();
         String translation = manager.getTranslationOnly(key);
         if (translation != null && showWithOriginal) {
            result = Component.literal(key).setStyle(styleWithFont);
            result.append(Component.literal(" (").withStyle(styleWithFont.withColor(11184810)));
            result.append(Component.literal(translation).withStyle(styleWithFont.withColor(5635925).withItalic(true)));
            result.append(Component.literal(")").withStyle(styleWithFont.withColor(11184810)));
         } else {
            result = translation != null ? Component.literal(translation).setStyle(styleWithFont) : MutableComponent.create(contents).setStyle(styleWithFont);
         }
      } else {
         result = MutableComponent.create(contents).setStyle(styleWithFont);
      }

      for (Component sibling : siblings) {
         result.append(translateText(sibling));
      }

      return result;
   }

   public static String extractPlainText(Component text) {
      if (text == null) {
         return "";
      }

      StringBuilder builder = new StringBuilder();
      extractPlainTextRecursive(text, builder);
      return builder.toString();
   }

   private static void extractPlainTextRecursive(Component text, StringBuilder builder) {
      ComponentContents contents = text.getContents();
      if (contents instanceof LiteralContents plainContent) {
         builder.append(plainContent.text());
      } else if (contents instanceof TranslatableContents translatableContent) {
         builder.append(translatableContent.getKey());
      }

      for (Component sibling : text.getSiblings()) {
         extractPlainTextRecursive(sibling, builder);
      }
   }

   public static MutableComponent copyWithNewContent(Component original, String newContent) {
      return Component.literal(newContent).withStyle(original.getStyle());
   }

   public static boolean containsChinese(String text) {
      if (text == null) {
         return false;
      }

      for (char c : text.toCharArray()) {
         if (UnicodeScript.of(c) == UnicodeScript.HAN) {
            return true;
         }
      }

      return false;
   }

   public static Component createBilingualText(String original, String translated, Style style) {
      Style styleWithFont = (style != null ? style : Style.EMPTY).withFont(DEFAULT_FONT);
      return Component.literal(translated)
         .setStyle(styleWithFont)
         .append(Component.literal(" (").withStyle(styleWithFont.withItalic(true).withColor(8421504)))
         .append(Component.literal(original).withStyle(styleWithFont.withItalic(true).withColor(8421504)))
         .append(Component.literal(")").withStyle(styleWithFont.withItalic(true).withColor(8421504)));
   }
}
