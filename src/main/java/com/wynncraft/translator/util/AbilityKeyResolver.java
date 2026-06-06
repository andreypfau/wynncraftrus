package com.wynncraft.translator.util;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import net.minecraft.network.chat.Component;

public final class AbilityKeyResolver {
   private static final Pattern NON_ASCII_PATTERN = Pattern.compile("[^\\x20-\\x7E]");
   private static final Pattern WORD_SEP_PATTERN = Pattern.compile("[^a-z0-9]+");

   private AbilityKeyResolver() {
   }

   public static String resolveKey(List<Component> tooltipLines) {
      if (tooltipLines != null && !tooltipLines.isEmpty()) {
         String rawTitle = tooltipLines.get(0).getString();
         return toSnakeCase(rawTitle);
      } else {
         return null;
      }
   }

   public static String toSnakeCase(String name) {
      if (name != null && !name.isEmpty()) {
         String s = name.replaceAll("§.", "");
         s = NON_ASCII_PATTERN.matcher(s).replaceAll("");
         s = s.toLowerCase(Locale.ROOT);
         s = s.replace("'", "").replace("`", "").replace("’", "").replace("‘", "");
         s = WORD_SEP_PATTERN.matcher(s).replaceAll("_");
         s = s.replaceAll("^_+|_+$", "");
         return s.isEmpty() ? null : s;
      } else {
         return null;
      }
   }
}
