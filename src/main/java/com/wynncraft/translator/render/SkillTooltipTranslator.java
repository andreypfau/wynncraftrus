package com.wynncraft.translator.render;

import com.wynncraft.translator.translation.AbilityTranslationData;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentContents;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.network.chat.contents.PlainTextContents.LiteralContents;

public final class SkillTooltipTranslator {
   private static final Pattern TECH_STAT_VALUE = Pattern.compile("^[^:]+:\\s*[+\\-±]?[\\d,.]+.*$", 32);
   private static final Pattern TECH_ABILITY_POINTS = Pattern.compile("Ability Points:\\s*\\d+");
   private static final Pattern TECH_REQUIRED_ARCHETYPE = Pattern.compile("Min .+ Archetype:\\s*\\d+/\\d+");

   private SkillTooltipTranslator() {
   }

   public static List<Component> translate(List<Component> originalLines, AbilityTranslationData data) {
      if (data == null) {
         return null;
      }

      if (originalLines != null && !originalLines.isEmpty()) {
         Map<String, String> replacements = data.getTextReplacements();
         List<Integer> descIndices = collectDescriptionIndices(originalLines);
         List<List<Integer>> underDescGroups = collectUnderDescriptionGroups(originalLines, descIndices);
         Set<Integer> allUnderDescIndices = new HashSet<>();

         for (List<Integer> group : underDescGroups) {
            allUnderDescIndices.addAll(group);
         }

         int currentGroup = 0;
         boolean currentGroupUsed = false;
         List<String> underDescriptions = data.underDescriptions != null ? data.underDescriptions : Collections.emptyList();
         List<Component> result = new ArrayList<>(originalLines.size());
         boolean descUsed = false;

         for (int i = 0; i < originalLines.size(); i++) {
            Component orig = originalLines.get(i);
            String clean = cleanVisible(orig);
            if (clean.isEmpty()) {
               result.add(TooltipRenderer.deepCloneMutable(orig));
            } else if (i == 0) {
               MutableComponent cloned = TooltipRenderer.deepCloneMutable(orig);
               if (data.title != null) {
                  replaceAllText(cloned, data.title);
               }

               result.add(cloned);
            } else if (clean.startsWith("Click Combo:")) {
               MutableComponent cloned = TooltipRenderer.deepCloneMutable(orig);
               if (data.clickCombo != null) {
                  patchCombo(cloned, data.clickCombo);
               }

               result.add(cloned);
            } else if (descIndices.contains(i)) {
               if (!descUsed && data.description != null) {
                  Font font = Minecraft.getInstance().font;
                  int maxWidth = 0;

                  for (int di : descIndices) {
                     int w = font.width((FormattedText)originalLines.get(di));
                     if (w > maxWidth) {
                        maxWidth = w;
                     }
                  }

                  if (maxWidth <= 0) {
                     maxWidth = 170;
                  }

                  List<String> wrapped = TooltipRenderer.wrapText(data.description, font, maxWidth);
                  if (wrapped.isEmpty()) {
                     wrapped = Collections.singletonList(data.description);
                  }

                  for (int wi = 0; wi < wrapped.size(); wi++) {
                     int srcIdx = wi < descIndices.size() ? descIndices.get(wi) : descIndices.get(0);
                     MutableComponent cloned = TooltipRenderer.deepCloneMutable(originalLines.get(srcIdx));
                     replaceAllText(cloned, wrapped.get(wi));
                     result.add(cloned);
                  }

                  descUsed = true;
               }
            } else if (!allUnderDescIndices.contains(i)) {
               MutableComponent cloned = TooltipRenderer.deepCloneMutable(orig);
               if (!replacements.isEmpty()) {
                  patchTree(cloned, replacements);
               }

               result.add(cloned);
            } else {
               int groupIdx = -1;

               for (int g = 0; g < underDescGroups.size(); g++) {
                  if (underDescGroups.get(g).contains(i)) {
                     groupIdx = g;
                     break;
                  }
               }

               if (groupIdx >= 0) {
                  if (groupIdx > currentGroup) {
                     currentGroup = groupIdx;
                     currentGroupUsed = false;
                  }

                  boolean isFirstLineOfGroup = i == underDescGroups.get(groupIdx).get(0);
                  if (isFirstLineOfGroup && !currentGroupUsed && groupIdx < underDescriptions.size()) {
                     String underDesc = underDescriptions.get(groupIdx);
                     List<Integer> group = underDescGroups.get(groupIdx);
                     Font font = Minecraft.getInstance().font;
                     int maxWidth = 0;

                     for (int gi : group) {
                        int w = font.width((FormattedText)originalLines.get(gi));
                        if (w > maxWidth) {
                           maxWidth = w;
                        }
                     }

                     if (maxWidth <= 0) {
                        maxWidth = 170;
                     }

                     List<String> wrapped = TooltipRenderer.wrapText(underDesc, font, maxWidth);
                     if (wrapped.isEmpty()) {
                        wrapped = Collections.singletonList(underDesc);
                     }

                     for (int wi = 0; wi < wrapped.size(); wi++) {
                        int srcIdx = wi < group.size() ? group.get(wi) : group.get(0);
                        MutableComponent cloned = TooltipRenderer.deepCloneMutable(originalLines.get(srcIdx));
                        replaceAllText(cloned, wrapped.get(wi));
                        result.add(cloned);
                     }

                     currentGroupUsed = true;
                  }
               }
            }
         }

         return result;
      } else {
         return null;
      }
   }

   private static List<Integer> collectDescriptionIndices(List<Component> lines) {
      List<Integer> out = new ArrayList<>();
      int startAfter = 0;

      for (int i = 1; i < lines.size(); i++) {
         if (cleanVisible(lines.get(i)).startsWith("Click Combo:")) {
            startAfter = i;
            break;
         }
      }

      boolean inDesc = false;

      for (int i = startAfter + 1; i < lines.size(); i++) {
         String c = cleanVisible(lines.get(i));
         if (c.isEmpty()) {
            if (inDesc) {
               break;
            }
         } else {
            if (isTechnicalLine(c)) {
               break;
            }

            out.add(i);
            inDesc = true;
         }
      }

      return out;
   }

   private static List<List<Integer>> collectUnderDescriptionGroups(List<Component> lines, List<Integer> descIndices) {
      List<List<Integer>> groups = new ArrayList<>();
      if (descIndices.isEmpty()) {
         return groups;
      }

      Set<Integer> claimed = new HashSet<>(descIndices);
      claimed.add(0);

      for (int i = 1; i < lines.size(); i++) {
         if (cleanVisible(lines.get(i)).startsWith("Click Combo:")) {
            claimed.add(i);
            break;
         }
      }

      int startAfter = descIndices.get(descIndices.size() - 1) + 1;
      List<Integer> currentGroup = null;

      for (int i = startAfter; i < lines.size(); i++) {
         String c = cleanVisible(lines.get(i));
         if (c.isEmpty()) {
            if (currentGroup != null && !currentGroup.isEmpty()) {
               groups.add(currentGroup);
               currentGroup = null;
            }
         } else if (isTechnicalLine(c)) {
            if (currentGroup != null && !currentGroup.isEmpty()) {
               groups.add(currentGroup);
               currentGroup = null;
            }
         } else if (!claimed.contains(i)) {
            if (currentGroup == null) {
               currentGroup = new ArrayList<>();
            }

            currentGroup.add(i);
         }
      }

      if (currentGroup != null && !currentGroup.isEmpty()) {
         groups.add(currentGroup);
      }

      return groups;
   }

   private static boolean isTechnicalLine(String clean) {
      if (clean.isEmpty()) {
         return false;
      } else if (TECH_ABILITY_POINTS.matcher(clean).find()) {
         return true;
      } else if (clean.startsWith("- ")) {
         return true;
      } else if (clean.startsWith("Required Ability:")) {
         return true;
      } else if (TECH_REQUIRED_ARCHETYPE.matcher(clean).find()) {
         return true;
      } else if (clean.endsWith("Archetype") && !clean.contains(":")) {
         return true;
      } else if (clean.startsWith("Blocked by")) {
         return true;
      } else if (clean.contains("Unlocking will block")) {
         return true;
      } else if (clean.contains("do not meet the requirements")) {
         return true;
      } else if (clean.contains("already unlocked this ability")) {
         return true;
      } else if (clean.contains("Click here to unlock")) {
         return true;
      } else {
         return clean.contains(":") && TECH_STAT_VALUE.matcher(clean).matches() ? true : clean.startsWith("(") && clean.endsWith(")") && clean.contains(":");
      }
   }

   private static void replaceAllText(MutableComponent root, String newText) {
      boolean[] inserted = new boolean[]{false};
      replaceAllTextRec(root, newText, inserted);
   }

   private static void replaceAllTextRec(MutableComponent node, String newText, boolean[] inserted) {
      String s = getDirectString(node);
      if (s != null && !isIconOrSpacing(s)) {
         if (!inserted[0]) {
            setDirectString(node, newText);
            inserted[0] = true;
         } else {
            setDirectString(node, "");
         }
      }

      for (Component sibling : node.getSiblings()) {
         if (sibling instanceof MutableComponent mt) {
            replaceAllTextRec(mt, newText, inserted);
         }
      }
   }

   private static void patchCombo(MutableComponent root, String translatedCombo) {
      if (!patchComboSingleNode(root, translatedCombo)) {
         String[] parts = translatedCombo.split("-");
         int[] partIdx = new int[]{0};
         replaceLabel(root, "Click Combo:", "Комбинация кликов:");
         replaceComboNodes(root, parts, partIdx);
      }
   }

   private static boolean patchComboSingleNode(MutableComponent root, String translatedCombo) {
      return patchComboSingleNodeRec(root, translatedCombo);
   }

   private static boolean patchComboSingleNodeRec(MutableComponent node, String translatedCombo) {
      String s = getDirectString(node);
      if (s != null) {
         String upper = s.toUpperCase();
         if (upper.contains("CLICK COMBO:") && (upper.contains("LEFT") || upper.contains("RIGHT"))) {
            String[] parts = translatedCombo.split("-");
            String replaced = s.replace("Click Combo:", "Комбинация кликов:");
            int colonIdx = replaced.indexOf(58);
            if (colonIdx >= 0) {
               String label = replaced.substring(0, colonIdx + 1);
               String directions = " " + String.join("-", parts);
               setDirectString(node, label + directions);
               return true;
            }
         }
      }

      for (Component sib : node.getSiblings()) {
         if (sib instanceof MutableComponent mt && patchComboSingleNodeRec(mt, translatedCombo)) {
            return true;
         }
      }

      return false;
   }

   private static void replaceLabel(MutableComponent node, String engLabel, String ruLabel) {
      String s = getDirectString(node);
      if (s != null && s.contains(engLabel)) {
         setDirectString(node, s.replace(engLabel, ruLabel));
      } else {
         for (Component sib : node.getSiblings()) {
            if (sib instanceof MutableComponent mt) {
               replaceLabel(mt, engLabel, ruLabel);
            }
         }
      }
   }

   private static void replaceComboNodes(MutableComponent node, String[] parts, int[] partIdx) {
      String s = getDirectString(node);
      if (s != null) {
         String upper = s.trim().toUpperCase();
         if (upper.equals("LEFT") || upper.equals("RIGHT")) {
            if (partIdx[0] < parts.length) {
               setDirectString(node, parts[partIdx[0]++]);
            }

            return;
         }
      }

      for (Component sib : node.getSiblings()) {
         if (sib instanceof MutableComponent mt) {
            replaceComboNodes(mt, parts, partIdx);
         }
      }
   }

   private static void patchTree(MutableComponent node, Map<String, String> replacements) {
      String s = getDirectString(node);
      if (s != null && !s.isEmpty() && !isIconOrSpacing(s)) {
         String patched = applyReplacements(s, replacements);
         if (!patched.equals(s)) {
            setDirectString(node, patched);
         }
      }

      for (Component sib : node.getSiblings()) {
         if (sib instanceof MutableComponent mt) {
            patchTree(mt, replacements);
         }
      }
   }

   private static String applyReplacements(String text, Map<String, String> replacements) {
      String result = text;

      for (Entry<String, String> e : replacements.entrySet()) {
         result = result.replace(e.getKey(), e.getValue());
      }

      return result;
   }

   private static String cleanVisible(Component text) {
      return TooltipRenderer.cleanText(text.getString()).trim();
   }

   private static boolean isIconOrSpacing(String s) {
      if (s != null && !s.isEmpty()) {
         for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < '\ue000' || c > '\uf8ff') {
               if (Character.isHighSurrogate(c)) {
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

   private static String getDirectString(MutableComponent node) {
      return node.getContents() instanceof LiteralContents lit ? lit.text() : null;
   }

   private static void setDirectString(MutableComponent node, String newStr) {
      try {
         Field f = findContentField(node.getClass());
         if (f == null) {
            return;
         }

         f.setAccessible(true);
         f.set(node, PlainTextContents.create(newStr));
      } catch (Exception var3) {
      }
   }

   private static Field findContentField(Class<?> cls) {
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
}
