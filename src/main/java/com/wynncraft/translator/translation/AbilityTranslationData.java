package com.wynncraft.translator.translation;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.AbstractMap.SimpleEntry;
import java.util.Map.Entry;

public class AbilityTranslationData {
   private static final Map<String, String> ENGLISH_PHRASES;
   public final String title;
   public final String clickCombo;
   public final String description;
   public final List<String> underDescriptions;
   private final Map<String, String> textReplacements;

   private AbilityTranslationData(String title, String clickCombo, String description, List<String> underDescriptions, Map<String, String> textReplacements) {
      this.title = title;
      this.clickCombo = clickCombo;
      this.description = description;
      this.underDescriptions = underDescriptions;
      this.textReplacements = textReplacements;
   }

   public static AbilityTranslationData fromJson(JsonObject obj) {
      String title = getString(obj, "title");
      String clickCombo = getString(obj, "click_combo");
      String description = getString(obj, "description");
      List<String> underDescriptions = new ArrayList<>();
      if (obj.has("under_description")) {
         JsonElement udEl = obj.get("under_description");
         if (udEl.isJsonPrimitive() && udEl.getAsJsonPrimitive().isString()) {
            underDescriptions.add(udEl.getAsString());
         } else if (udEl.isJsonArray()) {
            for (JsonElement item : udEl.getAsJsonArray()) {
               if (item.isJsonPrimitive() && item.getAsJsonPrimitive().isString()) {
                  underDescriptions.add(item.getAsString());
               }
            }
         }
      }

      List<Entry<String, String>> entries = new ArrayList<>();

      for (Entry<String, JsonElement> jsonEntry : obj.entrySet()) {
         String field = jsonEntry.getKey();
         if (!field.startsWith("_")
            && !field.equals("title")
            && !field.equals("click_combo")
            && !field.equals("description")
            && !field.equals("under_description")
            && jsonEntry.getValue().isJsonPrimitive()) {
            String russianValue = jsonEntry.getValue().getAsString();
            String englishPhrase = ENGLISH_PHRASES.get(field);
            if (englishPhrase != null) {
               entries.add(new SimpleEntry<>(englishPhrase, russianValue));
            }
         }
      }

      entries.sort((a, b) -> Integer.compare(b.getKey().length(), a.getKey().length()));
      Map<String, String> replacements = new LinkedHashMap<>();

      for (Entry<String, String> e : entries) {
         replacements.putIfAbsent(e.getKey(), e.getValue());
      }

      return new AbilityTranslationData(title, clickCombo, description, underDescriptions, replacements);
   }

   private static String getString(JsonObject obj, String key) {
      if (!obj.has(key)) {
         return null;
      }

      JsonElement el = obj.get(key);
      return el.isJsonPrimitive() && el.getAsJsonPrimitive().isString() ? el.getAsString() : null;
   }

   public Map<String, String> getTextReplacements() {
      return this.textReplacements;
   }

   static {
      Map<String, String> m = new LinkedHashMap<>();
      m.put("mana_cost", "Mana Cost");
      m.put("total_damage", "Total Damage");
      m.put("total_damage_arrow", "Total Damage");
      m.put("total_damage_hit", "Total Damage");
      m.put("total_damage_dps", "of your DPS");
      m.put("total_damage_dps_arrow", "of your DPS, per arrow");
      m.put("total_damage_dps_hit", "of your DPS, per hit");
      m.put("total_damage_dps_shot", "of your DPS, per shot");
      m.put("total_damage_dps_ray", "of your DPS, per ray");
      m.put("total_damage_dps_wisp", "of your DPS, per Wisp");
      m.put("total_damage_dps_strike", "of your DPS, per strike");
      m.put("total_damage_dps_ice_snake", "of your DPS, for Ice Snake");
      m.put("total_damage_dps_deadly_beam", "of your DPS, Deadly Beam");
      m.put("total_damage_dps_collapse", "вашего DPS, Collapse");
      m.put("total_damage_dps_arrow_bomb_s_smite", "of your DPS, Arrow Bomb`s smite");
      m.put("damage_is_dealt_as_main_attack_damege", "Damage is dealt as Main Attack Damage");
      m.put("main_attack_damage_per_arrow", "Main Attack Damage, per arrow");
      m.put("damage", "Damage");
      m.put("fire", "Fire");
      m.put("water", "Water");
      m.put("the_distance_scales_with_your_walk_speed", "The distance scales with your Walk Speed.");
      m.put("air", "Air");
      m.put("thunder", "Thunder");
      m.put("earth", "Earth");
      m.put("neutral", "Neutral");
      m.put("range", "Range");
      m.put("range_pm", "Range");
      m.put("area_of_effect", "Area of Effect");
      m.put("area_cone", "Area of Effect");
      m.put("area_line", "Area of Effect");
      m.put("area_plain", "Area of Effect");
      m.put("circle_shaped", "Circle-Shaped");
      m.put("cone_shaped", "Cone-Shaped");
      m.put("line_shaped", "Line-Shaped");
      m.put("blocks", "Blocks");
      m.put("duration", "Duration");
      m.put("cooldown", "Cooldown");
      m.put("charges", "Charges");
      m.put("ability_points", "Ability Points");
      m.put("walk_speed", "Walk Speed");
      m.put("resistance", "Resistance");
      m.put("resistance_bonus", "Resistance Bonus");
      m.put("damage_bonus", "Damage Bonus");
      m.put("spell_damage", "Spell Damage");
      m.put("health_bonus", "Health Bonus");
      m.put("mana_regen", "Mana Regen");
      m.put("knockback", "Knockback");
      m.put("pull", "Pull");
      m.put("slowness", "Slowness");
      m.put("click_combo_label", "Click Combo");
      m.put("left", "LEFT");
      m.put("right", "RIGHT");
      m.put("of_your_dps", "of your DPS");
      m.put("per_hit", "per hit");
      m.put("per_arrow", "per arrow");
      m.put("main_attack_damage", "Main Attack Damage");
      m.put("main_attack_range", "Main Attack Range");
      m.put("main_attack", "Main Attack");
      m.put("blocked_by", "Blocked by");
      m.put("unlocking_will_block", "Unlocking will block");
      m.put("sharpshooter_archetype", "Sharpshooter Archetype");
      m.put("boltslinger_archetype", "Boltslinger Archetype");
      m.put("toxin_archetype", "Toxin Archetype");
      m.put("trapper_archetype", "Trapper Archetype");
      m.put("required_ability", "Required Ability");
      m.put("effect", "Effect");
      m.put("effects", "Effects");
      m.put("to_allies", "to Allies");
      m.put("to_self", "to Self");
      m.put("speed_bonus", "Speed Bonus");
      m.put("air_damage", "Air Damage");
      m.put("thunder_damage", "Thunder Damage");
      m.put("fire_damage", "Fire Damage");
      m.put("water_damage", "Water Damage");
      m.put("earth_damage", "Earth Damage");
      m.put("neutral_damage", "Neutral Damage");
      m.put("per_shot", "per shot");
      m.put("per_shrapnel", "per shrapnel");
      m.put("per_hit", "per hit");
      m.put("per_focus", "per focus");
      m.put("to_enemies", "to Enemies");
      m.put("vision", "Vision");
      m.put("blindness", "Blindness");
      m.put("min_boltslinger_archetype", "Min Boltslinger Archetype");
      m.put("min_sharpshooter_archetype", "Min Sharpshooter Archetype");
      m.put("min_trapper_archetype", "Min Trapper Archetype");
      m.put("focus", "Focus");
      m.put("trap", "Trap");
      m.put("for", "for");
      m.put("traps", "Traps");
      m.put("crow", "Crow");
      m.put("slowness", "Slowness");
      m.put("you_do_not_meet_the_requirements", "You do not meet the requirements");
      m.put("light_bender_archetype", "Light Bender Archetype");
      m.put("riftwalker_archetype", "Riftwalker Archetype");
      m.put("arcanist_archetype", "Arcanist Archetype");
      m.put("min_light_bender_archetype", "Min Light Bender Archetype");
      m.put("min_riftwalker_archetype", "Min Riftwalker Archetype");
      m.put("min_arcanist_archetype", "Min Arcanist Archetype");
      m.put("tornado_duration", "Tornado Duration");
      m.put("slow_duration", "Slow Duration");
      m.put("sigil_duration", "Sigil Duration");
      m.put("total_heal", "Total Heal");
      m.put("of_your_max_health", "of your max health");
      m.put("drift_range", "Drift Range");
      m.put("health", "Health");
      m.put("mana", "Mana");
      m.put("mana_bank", "Mana Bank");
      m.put("mana_regen", "Mana Regen");
      m.put("distortion", "Distortion");
      m.put("raw_damage", "Raw Damage");
      m.put("orbs", "orbs");
      m.put("for_ice_snake", "for Ice Snake");
      m.put("for_frozen_tornado", "for Frozen Tornado");
      m.put("health_regen", "Health Regen");
      m.put("of_your_max_mana", "of your max mana");
      m.put("of_max_health", "of max health");
      m.put("knockback_immunity", "Knockback Immunity");
      m.put("max", "Max");
      m.put("A", "A");
      m.put("F", "F");
      m.put("per_second", "per second");
      m.put("ultimate_meter", "Ultimate Meter");
      m.put("crystallized", "Crystallized");
      m.put("unstable", "Unstable");
      m.put("riftspawn", "Riftspawn");
      m.put("thunder_serpent", "Thunder Serpent");
      m.put("fire_serpent", "Fire Serpent");
      m.put("block", "Block");
      m.put("main_attack_damage_context", "Main Attack Damage");
      m.put("per_1s", "per 1s");
      ENGLISH_PHRASES = Collections.unmodifiableMap(m);
   }
}
