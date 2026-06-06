package com.wynncraft.translator.util;

public class FuzzyTextMatcher {
   public static final double DEFAULT_SIMILARITY_THRESHOLD = 0.72;
   public static final double MIN_SIMILARITY_THRESHOLD = 0.65;
   public static final double MAX_SIMILARITY_THRESHOLD = 0.95;
   public static final int MIN_FUZZY_LENGTH = 10;

   public static double calculateSimilarity(String s1, String s2) {
      if (s1 == null || s2 == null) {
         return 0.0;
      }

      if (s1.equals(s2)) {
         return 1.0;
      }

      if (!s1.isEmpty() && !s2.isEmpty()) {
         String norm1 = normalizeForComparison(s1);
         String norm2 = normalizeForComparison(s2);
         if (norm1.equals(norm2)) {
            return 1.0;
         }

         int distance = levenshteinDistance(norm1, norm2);
         int maxLength = Math.max(norm1.length(), norm2.length());
         return maxLength == 0 ? 1.0 : 1.0 - (double)distance / maxLength;
      } else {
         return 0.0;
      }
   }

   public static double calculateWordSimilarity(String s1, String s2) {
      if (s1 != null && s2 != null) {
         if (s1.equals(s2)) {
            return 1.0;
         }

         String norm1 = normalizeForComparison(s1);
         String norm2 = normalizeForComparison(s2);
         if (norm1.equals(norm2)) {
            return 1.0;
         }

         String[] words1 = norm1.split("\\s+");
         String[] words2 = norm2.split("\\s+");
         int matches = 0;
         boolean[] used = new boolean[words2.length];

         for (String w1 : words1) {
            if (!w1.isEmpty()) {
               for (int i = 0; i < words2.length; i++) {
                  if (!used[i] && w1.equalsIgnoreCase(words2[i])) {
                     matches++;
                     used[i] = true;
                     break;
                  }
               }
            }
         }

         int totalWords = words1.length + words2.length - matches;
         return totalWords == 0 ? 1.0 : (double)matches / totalWords;
      } else {
         return 0.0;
      }
   }

   public static double calculateCombinedSimilarity(String s1, String s2) {
      if (s1 == null || s2 == null) {
         return 0.0;
      }

      if (s1.equals(s2)) {
         return 1.0;
      }

      double charSim = calculateSimilarity(s1, s2);
      double wordSim = calculateWordSimilarity(s1, s2);
      int avgLength = (s1.length() + s2.length()) / 2;
      double charWeight = avgLength < 50 ? 0.7 : 0.4;
      double wordWeight = 1.0 - charWeight;
      return charSim * charWeight + wordSim * wordWeight;
   }

   public static boolean isSimilar(String s1, String s2) {
      return isSimilar(s1, s2, 0.72);
   }

   public static boolean isSimilar(String s1, String s2, double threshold) {
      if (s1 == null || s2 == null) {
         return false;
      } else if (s1.equals(s2)) {
         return true;
      } else {
         String norm1 = normalizeForComparison(s1);
         String norm2 = normalizeForComparison(s2);
         if (norm1.equals(norm2)) {
            return true;
         } else if (norm1.length() >= 10 && norm2.length() >= 10) {
            double similarity = calculateCombinedSimilarity(s1, s2);
            return similarity >= threshold;
         } else {
            return norm1.equalsIgnoreCase(norm2);
         }
      }
   }

   public static FuzzyTextMatcher.MatchResult findBestMatch(String target, Iterable<String> candidates, double threshold) {
      if (target != null && candidates != null) {
         String normalizedTarget = normalizeForComparison(target);
         String bestMatch = null;
         double bestSimilarity = 0.0;

         for (String candidate : candidates) {
            if (candidate != null) {
               if (target.equals(candidate)) {
                  return new FuzzyTextMatcher.MatchResult(candidate, 1.0);
               }

               String normalizedCandidate = normalizeForComparison(candidate);
               if (normalizedTarget.equals(normalizedCandidate)) {
                  return new FuzzyTextMatcher.MatchResult(candidate, 1.0);
               }

               if (normalizedCandidate.length() >= 10) {
                  double similarity = calculateCombinedSimilarity(target, candidate);
                  if (similarity > bestSimilarity && similarity >= threshold) {
                     bestSimilarity = similarity;
                     bestMatch = candidate;
                  }
               }
            }
         }

         return bestMatch != null ? new FuzzyTextMatcher.MatchResult(bestMatch, bestSimilarity) : null;
      } else {
         return null;
      }
   }

   public static String normalizeForComparison(String text) {
      if (text == null) {
         return "";
      }

      String normalized = text.toLowerCase();
      normalized = normalized.replace('’', '\'');
      normalized = normalized.replace('‘', '\'');
      normalized = normalized.replace('ʼ', '\'');
      normalized = normalized.replace('′', '\'');
      normalized = normalized.replace('`', '\'');
      normalized = normalized.replace('“', '"');
      normalized = normalized.replace('”', '"');
      normalized = normalized.replace('—', '-');
      normalized = normalized.replace('–', '-');
      normalized = normalized.replaceAll("§[0-9a-fklmnor]", "");
      normalized = normalized.replaceAll("\\s+", "");
      return normalized.replaceAll("[.!?]+$", "");
   }

   private static int levenshteinDistance(String s1, String s2) {
      if (s1 != null && s2 != null) {
         int len1 = s1.length();
         int len2 = s2.length();
         if (len1 == 0) {
            return len2;
         }

         if (len2 == 0) {
            return len1;
         }

         int[] prevRow = new int[len2 + 1];
         int[] currRow = new int[len2 + 1];
         int j = 0;

         while (j <= len2) {
            prevRow[j] = j++;
         }

         for (int i = 1; i <= len1; i++) {
            currRow[0] = i;

            for (int jx = 1; jx <= len2; jx++) {
               int cost = s1.charAt(i - 1) == s2.charAt(jx - 1) ? 0 : 1;
               currRow[jx] = Math.min(Math.min(currRow[jx - 1] + 1, prevRow[jx] + 1), prevRow[jx - 1] + cost);
            }

            int[] temp = prevRow;
            prevRow = currRow;
            currRow = temp;
         }

         return prevRow[len2];
      } else {
         return Integer.MAX_VALUE;
      }
   }

   public static class MatchResult {
      private final String matchedText;
      private final double similarity;

      public MatchResult(String matchedText, double similarity) {
         this.matchedText = matchedText;
         this.similarity = similarity;
      }

      public String getMatchedText() {
         return this.matchedText;
      }

      public double getSimilarity() {
         return this.similarity;
      }

      @Override
      public String toString() {
         return String.format("MatchResult{text='%s', similarity=%.2f%%}", this.matchedText, this.similarity * 100.0);
      }
   }
}
