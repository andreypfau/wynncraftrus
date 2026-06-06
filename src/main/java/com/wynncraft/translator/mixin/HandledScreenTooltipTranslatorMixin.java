package com.wynncraft.translator.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.wynncraft.translator.WynncraftTranslatorClient;
import com.wynncraft.translator.mixin.accessor.ContainerScreenAccessor;
import com.wynncraft.translator.render.ScreenContext;
import com.wynncraft.translator.render.SkillTooltipTranslator;
import com.wynncraft.translator.render.TooltipRenderer;
import com.wynncraft.translator.translation.AbilityTranslationData;
import com.wynncraft.translator.translation.TranslationManager;
import com.wynncraft.translator.util.AbilityKeyResolver;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.PlainTextContents.LiteralContents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = AbstractContainerScreen.class, priority = 900)
public abstract class HandledScreenTooltipTranslatorMixin {
   private static final FontDescription DEFAULT_FONT = FontDescription.DEFAULT;
   private static final int SPACE_ZERO_CODE_POINT = Character.toCodePoint('\udb00', '\udc00');

   @WrapOperation(
      method = "renderTooltip(Lnet/minecraft/client/gui/GuiGraphics;II)V",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/gui/GuiGraphics;setTooltipForNextFrame(Lnet/minecraft/client/gui/Font;Ljava/util/List;Ljava/util/Optional;IILnet/minecraft/resources/Identifier;)V"
      ),
      require = 0
   )
   private void translateTooltipAfterWynntils(
      GuiGraphics context,
      Font textRenderer,
      List<Component> tooltipLines,
      Optional<TooltipComponent> data,
      int x,
      int y,
      Identifier backgroundTexture,
      Operation<Void> operation
   ) {
      List<Component> translated = tryTranslate(tooltipLines);
      if (translated != null && !translated.isEmpty()) {
         int tw = 0;

         for (Component line : translated) {
            int lw = textRenderer.width(line);
            if (lw > tw) {
               tw = lw;
            }
         }

         int lineCount = translated.size();
         int tooltipW = tw + 8;
         int tooltipH = lineCount == 1 ? 17 : lineCount * 10 - 1 + 8;
         Minecraft mc = Minecraft.getInstance();
         int screenW = mc.getWindow().getGuiScaledWidth();
         int screenH = mc.getWindow().getGuiScaledHeight();
         int effectiveMouseX = x;
         int effectiveMouseY = y;
         int[] pinned = TooltipRenderer.getPinnedMousePos();
         if (pinned != null) {
            effectiveMouseX = pinned[0];
            effectiveMouseY = pinned[1];
         }

         int tooltipX = effectiveMouseX + 12;
         int tooltipY = effectiveMouseY - 12;
         if (tooltipX + tooltipW > screenW) {
            tooltipX = effectiveMouseX - 16 - tooltipW;
         }

         if (tooltipY + tooltipH + 6 > screenH) {
            tooltipY = screenH - tooltipH - 6;
         }

         TooltipRenderer.captureTooltipGeometry(tooltipX, tooltipY, tooltipW, tooltipH);
      }

      operation.call(new Object[]{context, textRenderer, translated, data, x, y, backgroundTexture});
   }

   private static List<Component> tryTranslate(List<Component> lines) {
      if (lines != null && !lines.isEmpty()) {
         WynncraftTranslatorClient instance = WynncraftTranslatorClient.getInstance();
         if (instance == null || !instance.isEnabled()) {
            return lines;
         }

         if (instance.getConfigManager() == null || instance.getConfigManager().getConfig() == null) {
            return lines;
         }

         if (!instance.getConfigManager().getConfig().translateTooltips) {
            return lines;
         }

         TranslationManager manager = instance.getTranslationManager();
         if (manager == null) {
            return lines;
         }

         Screen currentScreen = Minecraft.getInstance().screen;
         ScreenContext ctx = ScreenContext.detect(currentScreen);
         if (ctx.isSpecialScreen() && currentScreen instanceof AbstractContainerScreen<?> hs) {
            Slot hovered = ((ContainerScreenAccessor)hs).getHoveredSlot();
            if (hovered != null) {
               int total = hs.getMenu().slots.size();
               int containerSize = total - 36;
               if (containerSize > 0 && hovered.index >= containerSize) {
                  return lines;
               }
            }
         }

         if (!ctx.isCharacterInfo && !lines.isEmpty()) {
            try {
               String rawFirst = lines.get(0).getString();
               String cleanFirst = manager.stripWynncraftSymbols(manager.stripColorCodes(rawFirst)).trim();
               if ("Character Info".equalsIgnoreCase(cleanFirst)) {
                  ctx = ScreenContext.forCharacterInfo();
               }
            } catch (Exception var10) {
            }
         }

         try {
            if (ctx.isAbilityTree) {
               return translateAbilityTree(lines, manager);
            }

            String menuId = null;
            if (ctx.isNpcMenu) {
               menuId = ctx.menuId;
               if (menuId == null && currentScreen != null) {
                  String rawTitle = currentScreen.getTitle() != null ? currentScreen.getTitle().getString() : "";
                  menuId = ScreenContext.resolveMenuId(rawTitle);
               }
            }

            List<Component> result = translateLines(lines, manager, ctx, menuId);
            return result != null ? result : lines;
         } catch (Exception e) {
            WynncraftTranslatorClient.LOGGER.error("[HandledScreenTooltipTranslatorMixin] Translation error", e);
            return lines;
         }
      } else {
         return lines;
      }
   }

   private static List<Component> translateAbilityTree(List<Component> lines, TranslationManager manager) {
      if (lines.isEmpty()) {
         return lines;
      }

      String snakeKey = AbilityKeyResolver.resolveKey(lines);
      if (snakeKey == null) {
         return lines;
      }

      AbilityTranslationData data = manager.getAbilityTranslationData(snakeKey);
      if (data == null) {
         return lines;
      }

      List<Component> translated = SkillTooltipTranslator.translate(lines, data);
      return translated != null && !translated.isEmpty() ? translated : lines;
   }

   private static List<Component> translateLines(List<Component> lines, TranslationManager manager, ScreenContext ctx, String menuId) {
      if (ctx.isCharacterInfo) {
         List<Component> result = new ArrayList<>(lines.size());
         boolean anyTranslated = false;

         for (Component line : lines) {
            if (line == null) {
               result.add(Component.empty());
            } else {
               String rawText = line.getString();
               Component translated = TooltipRenderer.translateCharacterInfoInPlace(line, manager);
               if (!translated.getString().equals(rawText)) {
                  result.add(translated);
                  anyTranslated = true;
               } else {
                  result.add(line);
               }
            }
         }

         return anyTranslated ? result : null;
      } else {
         List<Component> result = new ArrayList<>(lines.size());
         boolean anyTranslated = false;
         boolean isFirstLine = true;
         Set<Integer> mergedLineIndices = new HashSet<>();
         String mergedTranslation = null;
         int mergedMaxWidth = 0;
         if (ctx.isNpcMenu && menuId != null && lines.size() > 1) {
            StringBuilder sb = new StringBuilder();
            int descStart = -1;
            Font fontR = Minecraft.getInstance().font;

            for (int i = 1; i < lines.size(); i++) {
               Component l = lines.get(i);
               if (l != null) {
                  String t = stripForLookup(l.getString());
                  if (!t.isEmpty()) {
                     if (t.equalsIgnoreCase("Click to Open") || t.startsWith("(")) {
                        break;
                     }

                     if (descStart < 0) {
                        descStart = i;
                     }

                     int lw = fontR.width(l);
                     if (lw > mergedMaxWidth) {
                        mergedMaxWidth = lw;
                     }

                     if (sb.length() > 0) {
                        sb.append(" ");
                     }

                     sb.append(t);
                  }
               }
            }

            if (sb.length() > 0 && descStart >= 0) {
               String joined = sb.toString().trim();
               String tr = manager.translateNpcMenuDesc(menuId, joined);
               if (tr == null || tr.equals(joined)) {
                  String partial = manager.translateNpcMenuDescPartial(menuId, joined);
                  if (partial != null && !partial.equals(joined)) {
                     tr = partial;
                  }
               }

               if (tr != null && !tr.equals(joined)) {
                  mergedTranslation = tr;

                  for (int i = descStart; i < lines.size(); i++) {
                     Component l = lines.get(i);
                     if (l != null) {
                        String t = stripForLookup(l.getString());
                        if (t.isEmpty() || t.equalsIgnoreCase("Click to Open") || t.startsWith("(")) {
                           break;
                        }

                        mergedLineIndices.add(i);
                     }
                  }
               }
            }
         }

         boolean mergedInserted = false;

         for (int lineIdx = 0; lineIdx < lines.size(); lineIdx++) {
            Component line = lines.get(lineIdx);
            if (line == null) {
               result.add(Component.empty());
            } else {
               String fullString = line.getString();
               if (fullString != null && !fullString.isBlank()) {
                  String clean = stripForLookup(fullString);
                  if (clean.isEmpty()) {
                     result.add(line);
                     isFirstLine = false;
                  } else if (mergedLineIndices.contains(lineIdx)) {
                     if (!mergedInserted && mergedTranslation != null) {
                        Font fontR = Minecraft.getInstance().font;
                        int wrapWidth = mergedMaxWidth > 0 ? mergedMaxWidth : 200;
                        List<String> wrappedLines = TooltipRenderer.wrapText(mergedTranslation, fontR, wrapWidth);
                        if (wrappedLines.isEmpty()) {
                           wrappedLines = List.of(mergedTranslation);
                        }

                        for (String wl : wrappedLines) {
                           result.add(buildSimpleTranslatedLine(line, wl));
                        }

                        anyTranslated = true;
                        mergedInserted = true;
                     }

                     isFirstLine = false;
                  } else {
                     String translated = lookupTranslation(clean, manager, ctx, menuId, isFirstLine);
                     if (translated != null && !translated.equals(clean)) {
                        Component translatedLine;
                        if (ctx.isNpcMenu) {
                           translatedLine = buildSimpleTranslatedLine(line, translated);
                        } else {
                           translatedLine = buildTranslatedLine(line, translated);
                        }

                        result.add(translatedLine);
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
   }

   private static String lookupTranslation(String clean, TranslationManager manager, ScreenContext ctx, String menuId, boolean isFirstLine) {
      if (ctx.isNpcMenu) {
         String tr;
         if (isFirstLine) {
            tr = manager.translateNpcMenuTitle(menuId, clean);
            if (tr == null || tr.equals(clean)) {
               tr = manager.translateNpcMenuDesc(menuId, clean);
            }
         } else {
            tr = manager.translateNpcMenuDesc(menuId, clean);
            if (tr == null || tr.equals(clean)) {
               tr = manager.translateNpcMenuDescPartial(menuId, clean);
               if (tr != null && tr.equals(clean)) {
                  tr = null;
               }
            }
         }

         return tr;
      } else if (ctx.isCharacterInfo) {
         String tr = manager.translateCharacterInfo(clean);
         if (tr == null || tr.equals(clean)) {
            tr = manager.translateCharacterInfoPartial(clean);
            if (tr != null && tr.equals(clean)) {
               tr = null;
            }
         }

         return tr;
      } else {
         String tr;
         if (isFirstLine) {
            tr = manager.translateItem(clean);
            if (tr == null || tr.equals(clean)) {
               tr = manager.translateItemPartial(clean);
               if (tr != null && tr.equals(clean)) {
                  tr = null;
               }
            }
         } else {
            tr = manager.translateItemPartial(clean);
            if (tr != null && tr.equals(clean)) {
               tr = null;
            }
         }

         if (tr == null) {
            tr = manager.translateItemTokenized(clean);
         }

         return tr;
      }
   }

   private static Component buildSimpleTranslatedLine(Component original, String translated) {
      MutableComponent result = Component.empty();
      Style firstStyle = findFirstTextStyle(original);
      Style translStyle = buildTranslationStyle(firstStyle);
      boolean[] labelInserted = new boolean[]{false};
      rebuildSimple(original, result, translated, translStyle, labelInserted);
      return result;
   }

   private static void rebuildSimple(Component node, MutableComponent out, String translated, Style translStyle, boolean[] labelInserted) {
      String direct = getDirectString(node);
      Style style = node.getStyle() != null ? node.getStyle() : Style.EMPTY;
      if (direct != null && !direct.isEmpty()) {
         if (!isPureIconOrSpace(direct, style) && !isSpaceFontNode(style) && !isOffsetFontNode(style)) {
            if (!labelInserted[0]) {
               out.append(parseColorCodes(translated, translStyle));
               labelInserted[0] = true;
               return;
            }
         } else {
            out.append(Component.literal(direct).setStyle(style));
         }
      }

      for (Component child : node.getSiblings()) {
         if (labelInserted[0]) {
            copyNonTextNodes(child, out);
         } else {
            rebuildSimple(child, out, translated, translStyle, labelInserted);
         }
      }
   }

   private static void copyNonTextNodes(Component node, MutableComponent out) {
      String direct = getDirectString(node);
      Style style = node.getStyle() != null ? node.getStyle() : Style.EMPTY;
      if (direct != null
         && !direct.isEmpty()
         && (isPureIconOrSpace(direct, style) || isSpaceFontNode(style) || isOffsetFontNode(style) || isPureNumericValue(direct))) {
         out.append(Component.literal(direct).setStyle(style));
      }

      for (Component child : node.getSiblings()) {
         copyNonTextNodes(child, out);
      }
   }

   private static Component buildTranslatedLine(Component original, String translated) {
      MutableComponent result = Component.empty();
      String labelOnly = stripNumericSuffix(translated);
      String rawSuffix = translated.length() > labelOnly.length() ? translated.substring(labelOnly.length()) : "";
      boolean hasSeparateNumericNode = !rawSuffix.isEmpty() && hasNumericNode(original);
      String numericSuffix = hasSeparateNumericNode ? "" : rawSuffix;
      Font font = Minecraft.getInstance().font;
      int originalLabelWidth = font.width(collectOriginalLabelText(original));
      int translatedLabelWidth = font.width(parseColorCodes(labelOnly, buildTranslationStyle(findFirstTextStyle(original))));
      int spaceDelta = originalLabelWidth - translatedLabelWidth;
      String originalLabelClean = stripForLookup(collectOriginalLabelText(original).getString());
      if (labelOnly.endsWith(":") && !originalLabelClean.endsWith(":")) {
         labelOnly = labelOnly.substring(0, labelOnly.length() - 1).stripTrailing();
      }

      boolean[] labelInserted = new boolean[]{false};
      rebuildWithTranslation(original, result, labelOnly, numericSuffix, spaceDelta, labelInserted);
      return result;
   }

   private static Component collectOriginalLabelText(Component node) {
      MutableComponent out = Component.empty();
      boolean[] done = new boolean[]{false};
      collectOriginalLabelTextRec(node, out, done);
      return out;
   }

   private static void collectOriginalLabelTextRec(Component node, MutableComponent out, boolean[] done) {
      if (!done[0]) {
         String direct = getDirectString(node);
         Style style = node.getStyle() != null ? node.getStyle() : Style.EMPTY;
         if (direct != null && !direct.isEmpty()) {
            if (isSpaceFontNode(style) || isOffsetFontNode(style)) {
               done[0] = true;
               return;
            }

            if (!isPureIconOrSpace(direct, style) && !isPureNumericValue(direct)) {
               out.append(Component.literal(direct).setStyle(style));
            }
         }

         for (Component child : node.getSiblings()) {
            if (done[0]) {
               break;
            }

            collectOriginalLabelTextRec(child, out, done);
         }
      }
   }

   private static boolean hasNumericNode(Component node) {
      String direct = getDirectString(node);
      Style style = node.getStyle() != null ? node.getStyle() : Style.EMPTY;
      if (direct != null && !direct.isEmpty()) {
         if (style.getFont() != null && style.getFont().toString().contains("offset")) {
            return true;
         }

         if (isPureNumericValue(direct)) {
            return true;
         }
      }

      for (Component child : node.getSiblings()) {
         if (hasNumericNode(child)) {
            return true;
         }
      }

      return false;
   }

   private static String stripNumericSuffix(String s) {
      if (s != null && !s.isEmpty()) {
         String N = "[+\\-]?\\d{1,3}(?:,\\d{3})*(?:\\.\\d+)?";
         String stripped = s.replaceAll("^(§[0-9a-fk-orA-FK-OR])*" + N + "[%]?\\s+", "");
         stripped = stripped.replaceAll("^\\s*" + N + "[%]?\\s+", "");
         stripped = stripped.replaceAll("\\s+" + N + "\\s+tier\\s*$", "");
         stripped = stripped.replaceAll("\\s+" + N + "\\s+to\\s+" + N + "/\\d+s?\\s*$", "");
         stripped = stripped.replaceAll("\\s+" + N + "\\s+to\\s+" + N + "[%]?\\*{0,3}\\s*$", "");
         stripped = stripped.replaceAll("\\s+" + N + "%\\s*\\[\\d+\\.?\\d*%\\]\\s*$", "");
         stripped = stripped.replaceAll("\\s+\\[\\d+\\.?\\d*%\\]\\s*$", "");
         stripped = stripped.replaceAll("\\s+" + N + "[%]?\\*{0,3}\\s*$", "");
         stripped = stripped.replaceAll("\\s+\\*{1,3}\\s*$", "");
         stripped = stripped.replaceAll("\\s+" + N + "/\\d+s?\\s*$", "");
         return stripped.trim();
      } else {
         return s;
      }
   }

   private static void rebuildWithTranslation(
      Component node, MutableComponent out, String translated, String numericSuffix, int spaceDelta, boolean[] labelInserted
   ) {
      String direct = getDirectString(node);
      Style style = node.getStyle() != null ? node.getStyle() : Style.EMPTY;
      if (direct != null && !direct.isEmpty()) {
         if (isSpaceFontNode(style)) {
            int adjustedOffset = decodeSpaceOffset(direct) + spaceDelta;
            if (adjustedOffset > 0) {
               String newOffsetStr = encodeSpaceOffset(adjustedOffset);
               out.append(Component.literal(newOffsetStr).setStyle(style));
            }

            for (Component child : node.getSiblings()) {
               rebuildWithTranslation(child, out, translated, numericSuffix, spaceDelta, labelInserted);
            }

            return;
         }

         if (isPureIconOrSpace(direct, style)) {
            out.append(Component.literal(direct).setStyle(style));
         } else if (isOffsetFontNode(style)) {
            out.append(Component.literal(direct).setStyle(style));
         } else {
            if (!isPureNumericValue(direct)) {
               if (!labelInserted[0]) {
                  Style translStyle = buildTranslationStyle(style);
                  out.append(parseColorCodes(translated, translStyle));
                  labelInserted[0] = true;
                  if (!numericSuffix.isEmpty()) {
                     out.append(Component.literal(numericSuffix).setStyle(style));
                  }
               }

               for (Component child : node.getSiblings()) {
                  rebuildWithTranslation(child, out, translated, numericSuffix, spaceDelta, labelInserted);
               }

               return;
            }

            out.append(Component.literal(direct).setStyle(style));
         }
      }

      for (Component child : node.getSiblings()) {
         rebuildWithTranslation(child, out, translated, numericSuffix, spaceDelta, labelInserted);
      }
   }

   private static int decodeSpaceOffset(String s) {
      if (s != null && !s.isEmpty()) {
         int total = 0;
         int i = 0;

         while (true) {
            if (i >= s.length()) {
               return total;
            }

            char hi = s.charAt(i);
            if (!Character.isHighSurrogate(hi) || i + 1 >= s.length()) {
               break;
            }

            char lo = s.charAt(i + 1);
            if (!Character.isLowSurrogate(lo)) {
               break;
            }

            int cp = Character.toCodePoint(hi, lo);
            total += cp - SPACE_ZERO_CODE_POINT;
            i += 2;
         }

         return 0;
      } else {
         return 0;
      }
   }

   private static String encodeSpaceOffset(int pixels) {
      if (pixels <= 0) {
         return "";
      }

      int cp = SPACE_ZERO_CODE_POINT + pixels;
      return new String(Character.toChars(cp));
   }

   private static boolean isSpaceFontNode(Style style) {
      if (style != null && style.getFont() != null) {
         String fontStr = style.getFont().toString();
         return fontStr.equals("minecraft:space") || fontStr.endsWith(":space");
      } else {
         return false;
      }
   }

   private static boolean isOffsetFontNode(Style style) {
      return style != null && style.getFont() != null ? style.getFont().toString().contains("offset") : false;
   }

   private static boolean isPureNumericValue(String s) {
      if (s != null && !s.isEmpty()) {
         String t = s.trim();
         if (t.isEmpty()) {
            return false;
         } else {
            String n = "[+\\-]?\\d{1,3}(?:,\\d{3})*(?:\\.\\d+)?";
            if (t.matches(n + "[%]?\\*{0,3}")) {
               return true;
            } else if (t.matches(n + "\\s+to\\s+" + n + "[%]?\\*{0,3}")) {
               return true;
            } else if (t.equals("to")) {
               return true;
            } else if (t.matches(n + "/\\d+s?")) {
               return true;
            } else if (t.matches(n + "\\s+to\\s+" + n + "/\\d+s?")) {
               return true;
            } else if (t.matches("\\*{1,3}")) {
               return true;
            } else if (t.matches(n + "%\\s*\\[\\d+\\.?\\d*%\\]")) {
               return true;
            } else {
               return t.matches("\\[\\d+\\.?\\d*%\\]") ? true : t.matches(n + "\\s+tier");
            }
         }
      } else {
         return false;
      }
   }

   private static Style findFirstTextStyle(Component node) {
      String direct = getDirectString(node);
      Style style = node.getStyle() != null ? node.getStyle() : Style.EMPTY;
      if (direct != null && !direct.isEmpty() && !isPureIconOrSpace(direct, style)) {
         return style;
      }

      for (Component child : node.getSiblings()) {
         Style found = findFirstTextStyle(child);
         if (found != Style.EMPTY && found.getColor() != null) {
            return found;
         }
      }

      return style;
   }

   private static Style buildTranslationStyle(Style original) {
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

   private static Component parseColorCodes(String text, Style baseStyle) {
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

               cur = applyColorCode(cur, text.charAt(i + 1));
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

   private static Style applyColorCode(Style base, char code) {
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

   private static String getDirectString(Component text) {
      if (text == null) {
         return null;
      } else {
         return text.getContents() instanceof LiteralContents lit ? lit.text() : null;
      }
   }

   private static boolean isPureIconOrSpace(String content, Style style) {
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

   private static String stripForLookup(String s) {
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
