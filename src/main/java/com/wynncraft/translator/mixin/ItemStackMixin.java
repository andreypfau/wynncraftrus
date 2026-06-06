package com.wynncraft.translator.mixin;

import com.wynncraft.translator.WynncraftTranslatorClient;
import com.wynncraft.translator.integration.WynntilsIntegration;
import com.wynncraft.translator.render.ScreenContext;
import com.wynncraft.translator.render.TooltipRenderer;
import com.wynncraft.translator.translation.TranslationManager;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.PlainTextContents.LiteralContents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.TooltipContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ItemStack.class, priority = 1100)
public abstract class ItemStackMixin {
   private static final FontDescription DEFAULT_FONT = FontDescription.DEFAULT;

   @Inject(method = "getTooltipLines", at = @At("RETURN"), cancellable = true)
   private void translateTooltipLines(TooltipContext context, Player player, TooltipFlag type, CallbackInfoReturnable<List<Component>> cir) {
      if (!WynntilsIntegration.isWynntilsDetected()) {
         Screen currentScreen = Minecraft.getInstance().screen;
         if (currentScreen != null) {
            ScreenContext ctx = ScreenContext.detect(currentScreen);
            if (ctx.isSpecialScreen()) {
               return;
            }
         }

         List<Component> originalLines = (List<Component>)cir.getReturnValue();
         if (originalLines != null && !originalLines.isEmpty()) {
            WynncraftTranslatorClient instance = WynncraftTranslatorClient.getInstance();
            if (instance != null && instance.isEnabled()) {
               if (instance.getConfigManager() != null && instance.getConfigManager().getConfig() != null) {
                  if (instance.getConfigManager().getConfig().translateTooltips) {
                     TranslationManager manager = instance.getTranslationManager();
                     if (manager != null) {
                        try {
                           if (!originalLines.isEmpty()) {
                              try {
                                 String rawFirst = originalLines.get(0).getString();
                                 String cleanFirst = manager.stripWynncraftSymbols(manager.stripColorCodes(rawFirst)).trim();
                                 if ("Character Info".equalsIgnoreCase(cleanFirst)) {
                                    List<Component> ciResult = new ArrayList<>(originalLines.size());
                                    boolean anyTr = false;

                                    for (Component line : originalLines) {
                                       if (line == null) {
                                          ciResult.add(Component.empty());
                                       } else {
                                          String before = line.getString();
                                          Component translated = TooltipRenderer.translateCharacterInfoInPlace(line, manager);
                                          if (!translated.getString().equals(before)) {
                                             ciResult.add(translated);
                                             anyTr = true;
                                          } else {
                                             ciResult.add(line);
                                          }
                                       }
                                    }

                                    if (anyTr) {
                                       cir.setReturnValue(ciResult);
                                       return;
                                    }
                                 }
                              } catch (Exception var17) {
                              }
                           }

                           List<Component> result = this.translateLines(originalLines, manager);
                           if (result != null) {
                              cir.setReturnValue(result);
                           }
                        } catch (Exception e) {
                           WynncraftTranslatorClient.LOGGER.error("[ItemStackMixin] Error translating tooltip", e);
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private List<Component> translateLines(List<Component> lines, TranslationManager manager) {
      List<Component> result = new ArrayList<>(lines.size());
      boolean anyTranslated = false;
      boolean isFirstLine = true;

      for (Component line : lines) {
         if (line == null) {
            result.add(Component.empty());
         } else {
            String fullString = line.getString();
            if (fullString != null && !fullString.isBlank()) {
               String clean = this.stripForLookup(fullString);
               if (clean.isEmpty()) {
                  result.add(line);
                  isFirstLine = false;
               } else {
                  String translated;
                  if (isFirstLine) {
                     translated = manager.translateItem(clean);
                     if (translated == null || translated.equals(clean)) {
                        translated = manager.translateItemPartial(clean);
                     }
                  } else {
                     translated = manager.translateItemPartial(clean);
                  }

                  if (translated != null && !translated.equals(clean)) {
                     result.add(this.buildTranslatedLine(line, translated));
                     anyTranslated = true;
                  } else {
                     result.add(line);
                  }

                  isFirstLine = false;
               }
            } else {
               result.add(line);
               isFirstLine = false;
            }
         }
      }

      return anyTranslated ? result : null;
   }

   private Component buildTranslatedLine(Component original, String translated) {
      MutableComponent result = Component.empty();
      String labelOnly = stripNumericSuffix(translated);
      boolean[] labelInserted = new boolean[]{false};
      this.rebuildWithTranslation(original, result, labelOnly, labelInserted);
      return result;
   }

   private static String stripNumericSuffix(String s) {
      if (s != null && !s.isEmpty()) {
         String stripped = s.replaceAll("^(§[0-9a-fk-orA-FK-OR])*[+\\-]?\\d+[%]?\\s+", "");
         stripped = stripped.replaceAll("^\\s*[+\\-]?\\d+[%]?\\s+", "");
         stripped = stripped.replaceAll("\\s+[+\\-]?\\d+\\s+to\\s+[+\\-]?\\d+/\\d+s?\\s*$", "");
         stripped = stripped.replaceAll("\\s+[+\\-]?\\d+\\s+to\\s+[+\\-]?\\d+[%]?\\*{0,3}\\s*$", "");
         stripped = stripped.replaceAll("\\s+[+\\-]?\\d+%\\s*\\[\\d+\\.?\\d*%\\]\\s*$", "");
         stripped = stripped.replaceAll("\\s+\\[\\d+\\.?\\d*%\\]\\s*$", "");
         stripped = stripped.replaceAll("\\s+[+\\-]?\\d+[%]?\\*{0,3}\\s*$", "");
         stripped = stripped.replaceAll("\\s+\\*{1,3}\\s*$", "");
         stripped = stripped.replaceAll("\\s+[+\\-]?\\d+/\\d+s?\\s*$", "");
         return stripped.trim();
      } else {
         return s;
      }
   }

   private void rebuildWithTranslation(Component node, MutableComponent out, String translated, boolean[] labelInserted) {
      String direct = this.getDirectString(node);
      Style style = node.getStyle() != null ? node.getStyle() : Style.EMPTY;
      if (direct != null && !direct.isEmpty()) {
         if (this.isPureIconOrSpace(direct, style)) {
            out.append(Component.literal(direct).setStyle(style));
         } else {
            if (!isPureNumericValue(direct)) {
               if (!labelInserted[0]) {
                  Style translStyle = this.buildTranslationStyle(style);
                  out.append(this.parseColorCodes(translated, translStyle));
                  labelInserted[0] = true;
               }

               for (Component child : node.getSiblings()) {
                  this.rebuildWithTranslation(child, out, translated, labelInserted);
               }

               return;
            }

            out.append(Component.literal(direct).setStyle(style));
         }
      }

      for (Component child : node.getSiblings()) {
         this.rebuildWithTranslation(child, out, translated, labelInserted);
      }
   }

   private static boolean isPureNumericValue(String s) {
      if (s != null && !s.isEmpty()) {
         String t = s.trim();
         if (t.isEmpty()) {
            return false;
         } else if (t.matches("[+\\-]?\\d+[%]?\\*{0,3}")) {
            return true;
         } else if (t.matches("[+\\-]?\\d+\\s+to\\s+[+\\-]?\\d+[%]?\\*{0,3}")) {
            return true;
         } else if (t.equals("to")) {
            return true;
         } else if (t.matches("[+\\-]?\\d+/\\d+s?")) {
            return true;
         } else if (t.matches("[+\\-]?\\d+\\s+to\\s+[+\\-]?\\d+/\\d+s?")) {
            return true;
         } else if (t.matches("\\*{1,3}")) {
            return true;
         } else {
            return t.matches("[+\\-]?\\d+%\\s*\\[\\d+\\.?\\d*%\\]") ? true : t.matches("\\[\\d+\\.?\\d*%\\]");
         }
      } else {
         return false;
      }
   }

   private void collectIconNodes(Component node, MutableComponent out, boolean[] textNodeSeen) {
      if (!textNodeSeen[0]) {
         String direct = this.getDirectString(node);
         Style style = node.getStyle() != null ? node.getStyle() : Style.EMPTY;
         if (direct != null && !direct.isEmpty()) {
            if (!this.isPureIconOrSpace(direct, style)) {
               textNodeSeen[0] = true;
               return;
            }

            out.append(Component.literal(direct).setStyle(style));
         }

         for (Component child : node.getSiblings()) {
            if (textNodeSeen[0]) {
               break;
            }

            this.collectIconNodes(child, out, textNodeSeen);
         }
      }
   }

   private Style findFirstTextStyle(Component node) {
      String direct = this.getDirectString(node);
      Style style = node.getStyle() != null ? node.getStyle() : Style.EMPTY;
      if (direct != null && !direct.isEmpty() && !this.isPureIconOrSpace(direct, style)) {
         return style;
      }

      for (Component child : node.getSiblings()) {
         Style found = this.findFirstTextStyle(child);
         if (found != Style.EMPTY && found.getColor() != null) {
            return found;
         }
      }

      return style;
   }

   private Style buildTranslationStyle(Style original) {
      Style base = Style.EMPTY.withFont(DEFAULT_FONT);
      if (original == null) {
         return base;
      }

      if (original.getColor() != null) {
         base = base.withColor(original.getColor());
      }

      if (Boolean.TRUE.equals(original.isBold())) {
         base = base.withBold(true);
      }

      if (Boolean.TRUE.equals(original.isItalic())) {
         base = base.withItalic(true);
      }

      if (Boolean.TRUE.equals(original.isUnderlined())) {
         base = base.withUnderlined(true);
      }

      if (Boolean.TRUE.equals(original.isStrikethrough())) {
         base = base.withStrikethrough(true);
      }

      return base;
   }

   private Component parseColorCodes(String text, Style baseStyle) {
      if (text != null && !text.isEmpty()) {
         MutableComponent result = Component.empty();
         StringBuilder seg = new StringBuilder();
         Style cur = baseStyle != null ? baseStyle : Style.EMPTY.withFont(DEFAULT_FONT);
         int i = 0;

         while (i < text.length()) {
            char c = text.charAt(i);
            if (c == 167 && i + 1 < text.length()) {
               if (seg.length() > 0) {
                  result.append(Component.literal(seg.toString()).setStyle(cur));
                  seg.setLength(0);
               }

               cur = this.applyColorCode(cur, text.charAt(i + 1));
               i += 2;
            } else {
               seg.append(c);
               i++;
            }
         }

         if (seg.length() > 0) {
            result.append(Component.literal(seg.toString()).setStyle(cur));
         }

         return result;
      } else {
         return Component.empty();
      }
   }

   private Style applyColorCode(Style base, char code) {
      Style s = (base != null ? base : Style.EMPTY).withFont(DEFAULT_FONT);

      return switch (Character.toLowerCase(code)) {
         case '0' -> s.withColor(0);
         case '1' -> s.withColor(170);
         case '2' -> s.withColor(43520);
         case '3' -> s.withColor(43690);
         case '4' -> s.withColor(11141120);
         case '5' -> s.withColor(11141290);
         case '6' -> s.withColor(16755200);
         case '7' -> s.withColor(11184810);
         case '8' -> s.withColor(5592405);
         case '9' -> s.withColor(5592575);
         default -> s;
         case 'a' -> s.withColor(5635925);
         case 'b' -> s.withColor(5636095);
         case 'c' -> s.withColor(16733525);
         case 'd' -> s.withColor(16733695);
         case 'e' -> s.withColor(16777045);
         case 'f' -> s.withColor(16777215);
         case 'k' -> s.withObfuscated(true);
         case 'l' -> s.withBold(true);
         case 'm' -> s.withStrikethrough(true);
         case 'n' -> s.withUnderlined(true);
         case 'o' -> s.withItalic(true);
         case 'r' -> Style.EMPTY.withFont(DEFAULT_FONT);
      };
   }

   private String getDirectString(Component text) {
      if (text == null) {
         return null;
      } else {
         return text.getContents() instanceof LiteralContents lit ? lit.text() : null;
      }
   }

   private boolean isPureIconOrSpace(String content, Style style) {
      if (style != null && style.getFont() != null && style.getFont().toString().contains("space")) {
         return true;
      }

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

   private String stripForLookup(String s) {
      if (s == null) {
         return "";
      }

      StringBuilder sb = new StringBuilder();
      int i = 0;

      while (i < s.length()) {
         char c = s.charAt(i);
         if (c == 167 && i + 1 < s.length()) {
            char next = s.charAt(i + 1);
            if ((next == 'x' || next == 'X') && i + 13 < s.length()) {
               i += 14;
            } else {
               i += 2;
            }
         } else if (Character.isHighSurrogate(c)) {
            if (i + 1 < s.length() && Character.isLowSurrogate(s.charAt(i + 1))) {
               i += 2;
            } else {
               i++;
            }
         } else if (Character.isLowSurrogate(c)) {
            i++;
         } else if (c >= '\ue000' && c <= '\uf8ff') {
            i++;
         } else {
            sb.append(c);
            i++;
         }
      }

      return sb.toString().replaceAll("\\s+", " ").trim();
   }
}
