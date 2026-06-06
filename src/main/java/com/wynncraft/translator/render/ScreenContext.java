package com.wynncraft.translator.render;

import java.util.Set;
import java.util.regex.Pattern;
import net.minecraft.client.gui.screens.Screen;

public final class ScreenContext {
   static final Pattern ABILITY_TREE_PATTERN = Pattern.compile("\udaff\udfea[\ue000\ue001\ue057]");
   static final Pattern ITEM_IDENTIFIER_PATTERN = Pattern.compile("\udaff\udff8\ue018");
   static final Pattern BLACKSMITH_PATTERN = Pattern.compile("\udaff\udff8\ue016");
   static final Pattern TRADE_MARKET_PATTERN = Pattern.compile("\udaff\udfe8\ue011");
   static final Pattern TRADE_MARKET_FILTERS_PATTERN = Pattern.compile("\udaff\udfe8\ue010");
   static final Pattern CHARACTER_BANK_PATTERN = Pattern.compile("\udaff\udff0\ue00f\udaff\udf68\uf001");
   static final Pattern ACCOUNT_BANK_PATTERN = Pattern.compile("\udaff\udff0\ue00f\udaff\udf68\uf000");
   static final Pattern CHARACTER_INFO_PATTERN = Pattern.compile("\udaff\udfdc\ue003");
   static final Pattern MASTERY_TOMES_PATTERN = Pattern.compile("\udaff\udfdb\ue005");
   static final Pattern SEASKIPPER_PATTERN = Pattern.compile("V\\.S\\.S\\. Seaskipper");
   static final Pattern GUILD_BANK_PATTERN = Pattern.compile(".+: Bank \\(.+\\)");
   static final Pattern STORE_PATTERN = Pattern.compile("\udaff\udff4\ue02c");
   static final Pattern STORE_PAGE_PATTERN = Pattern.compile("\udaff\udff4\ue02d");
   static final Pattern COSMETIC_PATTERN = Pattern.compile("\udaff\udff8[\ue030-\ue033]\udaff\udf80");
   static final Pattern GUILD_MANAGE_PATTERN = Pattern.compile("[a-zA-Z\\s]+: Manage");
   static final Pattern GUILD_MEMBERS_PATTERN = Pattern.compile(".+: Members");
   static final Pattern GUILD_BADGES_PATTERN = Pattern.compile(".+: Badges");
   static final Pattern GUILD_TERRITORIES_PATTERN = Pattern.compile(".+: Territories");
   static final Pattern GUILD_DIPLOMACY_PATTERN = Pattern.compile("[a-zA-Z\\s]+: Diplomacy");
   static final Pattern GUILD_LOG_PATTERN = Pattern.compile(".+'s? Log: .+");
   static final Pattern NPC_PUA_ITEM_ID_AUGMENTS = Pattern.compile("\udaff\udff8\ue019");
   static final Pattern NPC_PUA_BLACKSMITH_REPAIR = Pattern.compile("\udaff\udff8\ue017");
   static final Pattern NPC_PUA_TRADE_MARKET_BUY = Pattern.compile("\udaff\udfe8\ue015.+");
   static final Pattern NPC_PUA_TRADE_MARKET_SELL = Pattern.compile("\udaff\udfe8\ue014(.+)?");
   static final Pattern NPC_PUA_TRADE_MARKET_TRADE = Pattern.compile("\udaff\udfe8\ue013");
   static final Pattern NPC_PUA_TRADE_MARKET_ORDER = Pattern.compile("\udaff\udfe8\ue012");
   static final Pattern NPC_PUA_CONTENT_BOOK = Pattern.compile("\udaff\udfee\ue004");
   static final Pattern NPC_PUA_LOOTRUN_CHEST = Pattern.compile("\udaff\udff2\ue00a");
   static final Pattern NPC_PUA_RAID_START = Pattern.compile("\udaff\udfe1\ue00c");
   static final Pattern NPC_PUA_RAID_REWARD_CHEST = Pattern.compile("\udaff\udfea\ue00e");
   static final Pattern NPC_PUA_SCRAP_MENU = Pattern.compile("\udaff\udfe8\ue037");
   static final Pattern NPC_PUA_ASPECTS = Pattern.compile("\udaff\udfea\ue002");
   static final Pattern NPC_PUA_PARTY_FINDER = Pattern.compile("\udaff\udfe0[\ue041-\ue051]");
   static final Pattern NPC_PUA_CHAR_SELECT = Pattern.compile("\udaff\udfd5\ue01f");
   static final Pattern[] ALL_NPC_PUA_PATTERNS = new Pattern[]{
      ITEM_IDENTIFIER_PATTERN,
      NPC_PUA_ITEM_ID_AUGMENTS,
      BLACKSMITH_PATTERN,
      NPC_PUA_BLACKSMITH_REPAIR,
      TRADE_MARKET_PATTERN,
      NPC_PUA_TRADE_MARKET_BUY,
      NPC_PUA_TRADE_MARKET_SELL,
      TRADE_MARKET_FILTERS_PATTERN,
      NPC_PUA_TRADE_MARKET_TRADE,
      NPC_PUA_TRADE_MARKET_ORDER,
      NPC_PUA_CONTENT_BOOK,
      NPC_PUA_LOOTRUN_CHEST,
      NPC_PUA_RAID_START,
      NPC_PUA_RAID_REWARD_CHEST,
      NPC_PUA_SCRAP_MENU,
      NPC_PUA_ASPECTS,
      NPC_PUA_PARTY_FINDER,
      NPC_PUA_CHAR_SELECT,
      CHARACTER_BANK_PATTERN,
      ACCOUNT_BANK_PATTERN
   };
   static final Set<String> NPC_MENU_TITLES = Set.of(
      "Blacksmith",
      "Item Identifier",
      "Powder Master",
      "Trade Market",
      "Seaskipper",
      "Party Finder",
      "Bank",
      "Guild Bank",
      "Character Info",
      "Combat Information",
      "Profession Info",
      "Loot Chest",
      "Ability Tree",
      "Abilities",
      "Merchant",
      "Accessory Merchant",
      "Weapon Merchant",
      "Armour Merchant",
      "Potion Merchant",
      "Scroll Merchant",
      "Emerald Merchant",
      "Dungeon",
      "Raid",
      "Housing"
   );
   public final ScreenContext.Type type;
   public final boolean isAbilityTree;
   public final boolean isCharacterInfo;
   public final boolean isNpcMenu;
   public final String menuId;
   private static final Set<String> WYNNTILS_SCREEN_PACKAGES = Set.of("com.wynntils.screens.activities.", "com.wynntils.screens.settings.");

   private ScreenContext(ScreenContext.Type type, String menuId) {
      this.type = type;
      this.isAbilityTree = type == ScreenContext.Type.ABILITY_TREE;
      this.isCharacterInfo = type == ScreenContext.Type.CHARACTER_INFO;
      this.isNpcMenu = type == ScreenContext.Type.NPC_MENU;
      this.menuId = menuId;
   }

   public static ScreenContext forCharacterInfo() {
      return new ScreenContext(ScreenContext.Type.CHARACTER_INFO, null);
   }

   public static ScreenContext detect(Screen screen) {
      if (screen == null) {
         return new ScreenContext(ScreenContext.Type.INVENTORY_ITEM, null);
      }

      String screenClassName = screen.getClass().getName();

      for (String pkg : WYNNTILS_SCREEN_PACKAGES) {
         if (screenClassName.startsWith(pkg)) {
            return new ScreenContext(ScreenContext.Type.INVENTORY_ITEM, null);
         }
      }

      String rawTitle = screen.getTitle() != null ? screen.getTitle().getString() : "";
      String cleanTitle = TooltipRenderer.cleanText(rawTitle);
      return detectFromTitles(rawTitle, cleanTitle);
   }

   static ScreenContext detectFromTitles(String rawTitle, String cleanTitle) {
      if (cleanTitle.contains("Ability Tree") || cleanTitle.contains("Abilities") || ABILITY_TREE_PATTERN.matcher(rawTitle).find()) {
         return new ScreenContext(ScreenContext.Type.ABILITY_TREE, null);
      } else if (isCharacterInfoTitle(rawTitle, cleanTitle)) {
         return new ScreenContext(ScreenContext.Type.CHARACTER_INFO, null);
      } else if (isNpcMenuTitle(rawTitle, cleanTitle)) {
         String menuId = resolveMenuId(rawTitle);
         return new ScreenContext(ScreenContext.Type.NPC_MENU, menuId);
      } else {
         return new ScreenContext(ScreenContext.Type.INVENTORY_ITEM, null);
      }
   }

   static boolean isCharacterInfoTitle(String rawTitle, String cleanTitle) {
      return cleanTitle.contains("Character Info")
         || cleanTitle.contains("Skill Points")
         || cleanTitle.contains("настройки очков")
         || cleanTitle.contains("Mastery Tomes")
         || cleanTitle.equals("Combat Information")
         || cleanTitle.equals("Profession Info")
         || cleanTitle.contains("Store")
         || cleanTitle.contains("Wardrobe")
         || cleanTitle.contains("Cosmetics")
         || MASTERY_TOMES_PATTERN.matcher(rawTitle).find()
         || STORE_PATTERN.matcher(rawTitle).find()
         || STORE_PAGE_PATTERN.matcher(rawTitle).find()
         || COSMETIC_PATTERN.matcher(rawTitle).find()
         || GUILD_MANAGE_PATTERN.matcher(rawTitle).find()
         || GUILD_MEMBERS_PATTERN.matcher(rawTitle).find()
         || GUILD_BADGES_PATTERN.matcher(rawTitle).find()
         || GUILD_TERRITORIES_PATTERN.matcher(rawTitle).find()
         || GUILD_DIPLOMACY_PATTERN.matcher(rawTitle).find()
         || GUILD_LOG_PATTERN.matcher(rawTitle).find()
         || CHARACTER_INFO_PATTERN.matcher(rawTitle).find();
   }

   public static boolean isNpcMenuTitle(String rawTitle, String cleanTitle) {
      if (rawTitle != null && !rawTitle.isEmpty()) {
         if (MASTERY_TOMES_PATTERN.matcher(rawTitle).find()) {
            return false;
         }

         if (STORE_PATTERN.matcher(rawTitle).find()) {
            return false;
         }

         if (STORE_PAGE_PATTERN.matcher(rawTitle).find()) {
            return false;
         }

         if (COSMETIC_PATTERN.matcher(rawTitle).find()) {
            return false;
         }

         if (GUILD_MANAGE_PATTERN.matcher(rawTitle).find()) {
            return false;
         }

         if (GUILD_MEMBERS_PATTERN.matcher(rawTitle).find()) {
            return false;
         }

         if (GUILD_BADGES_PATTERN.matcher(rawTitle).find()) {
            return false;
         }

         if (GUILD_TERRITORIES_PATTERN.matcher(rawTitle).find()) {
            return false;
         }

         if (GUILD_DIPLOMACY_PATTERN.matcher(rawTitle).find()) {
            return false;
         }

         if (GUILD_LOG_PATTERN.matcher(rawTitle).find()) {
            return false;
         }

         for (Pattern p : ALL_NPC_PUA_PATTERNS) {
            if (p.matcher(rawTitle).find()) {
               return true;
            }
         }

         if (SEASKIPPER_PATTERN.matcher(rawTitle).find()) {
            return true;
         }

         if (GUILD_BANK_PATTERN.matcher(rawTitle).find()) {
            return true;
         }

         for (String t : NPC_MENU_TITLES) {
            if (cleanTitle.contains(t)) {
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   public static String resolveMenuId(String rawTitle) {
      if (rawTitle == null || rawTitle.isEmpty()) {
         return null;
      }

      if (ITEM_IDENTIFIER_PATTERN.matcher(rawTitle).find() || NPC_PUA_ITEM_ID_AUGMENTS.matcher(rawTitle).find()) {
         return "Item Identifier";
      }

      if (BLACKSMITH_PATTERN.matcher(rawTitle).find() || NPC_PUA_BLACKSMITH_REPAIR.matcher(rawTitle).find()) {
         return "Blacksmith";
      }

      if (!TRADE_MARKET_PATTERN.matcher(rawTitle).find()
         && !TRADE_MARKET_FILTERS_PATTERN.matcher(rawTitle).find()
         && !NPC_PUA_TRADE_MARKET_BUY.matcher(rawTitle).find()
         && !NPC_PUA_TRADE_MARKET_SELL.matcher(rawTitle).find()
         && !NPC_PUA_TRADE_MARKET_TRADE.matcher(rawTitle).find()
         && !NPC_PUA_TRADE_MARKET_ORDER.matcher(rawTitle).find()) {
         if (!CHARACTER_BANK_PATTERN.matcher(rawTitle).find() && !ACCOUNT_BANK_PATTERN.matcher(rawTitle).find()) {
            if (SEASKIPPER_PATTERN.matcher(rawTitle).find()) {
               return "Seaskipper";
            }

            if (GUILD_BANK_PATTERN.matcher(rawTitle).find()) {
               return "Guild Bank";
            }

            if (NPC_PUA_PARTY_FINDER.matcher(rawTitle).find()) {
               return "Party Finder";
            }

            String cleanTitle = TooltipRenderer.cleanText(rawTitle);

            for (String t : NPC_MENU_TITLES) {
               if (cleanTitle.contains(t)) {
                  return t;
               }
            }

            return null;
         } else {
            return "Bank";
         }
      } else {
         return "Trade Market";
      }
   }

   public boolean isSpecialScreen() {
      return this.isAbilityTree || this.isCharacterInfo || this.isNpcMenu;
   }

   public enum Type {
      ABILITY_TREE,
      NPC_MENU,
      CHARACTER_INFO,
      INVENTORY_ITEM;
   }
}
