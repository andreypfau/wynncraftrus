package com.wynncraft.translator.client;

import com.wynncraft.translator.WynncraftTranslatorClient;
import com.wynncraft.translator.config.ConfigManager;
import java.net.URI;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import org.lwjgl.glfw.GLFW;

public class TranslatorSettingsScreen extends Screen {
   private static final String AUTHOR = "Nikita Korostyliov";
   private static final String TELEGRAM = "@noname22444";
   private static final Identifier TEX_BG_PANEL = Identifier.fromNamespaceAndPath("wynncraft_translator", "textures/gui/bg_panel.png");
   private static final Identifier TEX_FLOAT_EN = Identifier.fromNamespaceAndPath("wynncraft_translator", "textures/gui/float_en.png");
   private static final Identifier TEX_FLOAT_RU = Identifier.fromNamespaceAndPath("wynncraft_translator", "textures/gui/float_ru.png");
   private static final Identifier TEX_LANG_EN = Identifier.fromNamespaceAndPath("wynncraft_translator", "textures/gui/lang_en.png");
   private static final Identifier TEX_LANG_RU = Identifier.fromNamespaceAndPath("wynncraft_translator", "textures/gui/lang_ru.png");
   private static final Identifier TEX_BTN_NORMAL = Identifier.fromNamespaceAndPath("wynncraft_translator", "textures/gui/btn_normal.png");
   private static final Identifier TEX_BTN_HOVER = Identifier.fromNamespaceAndPath("wynncraft_translator", "textures/gui/btn_hover.png");
   private static final Identifier TEX_BTN_ACCENT = Identifier.fromNamespaceAndPath("wynncraft_translator", "textures/gui/btn_accent_normal.png");
   private static final Identifier TEX_BTN_ACCENT_H = Identifier.fromNamespaceAndPath("wynncraft_translator", "textures/gui/btn_accent_hover.png");
   private static final int BG = -16119281;
   private static final int PANEL = -15658728;
   private static final int CARD = -15132380;
   private static final int CARD_HOV = -14540241;
   private static final int SIDEBAR_BG = -15921900;
   private static final int ACCENT = -16718397;
   private static final int ACCENT2 = -8691201;
   private static final int ACCENT_DIM = -16757436;
   private static final int ACCENT_GLOW = 570484163;
   private static final int TEXT = -1118482;
   private static final int TEXT_SUB = -7829334;
   private static final int TEXT_MUTED = -12303270;
   private static final int BORDER = -14342859;
   private static final int SUCCESS = -12714080;
   private static final int WARNING = -13244;
   private static final int TOGGLE_OFF = -13421756;
   private static final int TOGGLE_ON = -16718397;
   private static final int SIDEBAR_W = 150;
   private static final int PAD = 18;
   private static final int CARD_H = 46;
   private static final int CARD_GAP = 6;
   private static final int TOGGLE_W = 46;
   private static final int TOGGLE_H = 24;
   private static final int FLOAT_COUNT = 14;
   private final float[] fX = new float[14];
   private final float[] fY = new float[14];
   private final float[] fVX = new float[14];
   private final float[] fVY = new float[14];
   private final float[] fAlpha = new float[14];
   private final boolean[] fIsEN = new boolean[14];
   private final float[] fScale = new float[14];
   private final float[] fRot = new float[14];
   private final float[] fRotV = new float[14];
   private boolean floatsInited = false;
   private TranslatorSettingsScreen.Tab currentTab = TranslatorSettingsScreen.Tab.GENERAL;
   private final List<TranslatorSettingsScreen.SettingEntry> settings = new ArrayList<>();
   private int scrollY = 0;
   private int maxScroll = 0;
   private float openAnim = 0.0F;
   private float closeAnim = 0.0F;
   private boolean closing = false;
   private float pulseTimer = 0.0F;
   private long lastFrame;
   private final Map<String, Float> toggleAnim = new HashMap<>();
   private final Map<TranslatorSettingsScreen.Tab, Float> tabHoverAnim = new HashMap<>();
   private String notifText;
   private long notifTime;
   private boolean wasMousePressed = false;
   private float tabSwitchAnim = 1.0F;
   private TranslatorSettingsScreen.Tab pendingTab = null;
   private static final Identifier TEX_LOGO_TITLE = Identifier.fromNamespaceAndPath("wynncraft_translator", "textures/gui/logo_title.png");

   public TranslatorSettingsScreen() {
      super(Component.literal("Wynncraft Translator"));
      this.lastFrame = System.currentTimeMillis();
   }

   protected void init() {
      this.scrollY = 0;
      this.rebuildSettings();
      this.initFloatingIcons();
   }

   private void initFloatingIcons() {
      if (!this.floatsInited) {
         this.floatsInited = true;
         Random rng = new Random();

         for (int i = 0; i < 14; i++) {
            this.fX[i] = rng.nextFloat() * this.width;
            this.fY[i] = rng.nextFloat() * this.height;
            this.fVX[i] = (rng.nextFloat() - 0.5F) * 0.4F;
            this.fVY[i] = -(rng.nextFloat() * 0.3F + 0.1F);
            this.fAlpha[i] = rng.nextFloat() * 0.5F + 0.1F;
            this.fIsEN[i] = i % 2 == 0;
            this.fScale[i] = rng.nextFloat() * 0.6F + 0.5F;
            this.fRot[i] = rng.nextFloat() * 360.0F;
            this.fRotV[i] = (rng.nextFloat() - 0.5F) * 0.8F;
         }
      }
   }

   private void updateFloatingIcons(float dt) {
      if (this.floatsInited) {
         Random rng = new Random();
         int pW = Math.min(740, this.width - 40);
         int pH = Math.min(520, this.height - 40);
         int sx = (this.width - pW) / 2;
         int sy = (this.height - pH) / 2;

         for (int i = 0; i < 14; i++) {
            this.fX[i] = this.fX[i] + this.fVX[i] * 60.0F * dt;
            this.fY[i] = this.fY[i] + this.fVY[i] * 60.0F * dt;
            this.fRot[i] = this.fRot[i] + this.fRotV[i] * 60.0F * dt;
            boolean inPanel = this.fX[i] > sx + 10 && this.fX[i] < sx + pW - 10 && this.fY[i] > sy + 10 && this.fY[i] < sy + pH - 10;
            if (inPanel) {
               this.fAlpha[i] = this.fAlpha[i] - dt * 1.5F;
            } else {
               this.fAlpha[i] = Math.min(this.fAlpha[i] + dt * 0.3F, 0.55F);
            }

            if (this.fAlpha[i] <= 0.0F || this.fY[i] < -60.0F || this.fX[i] < -60.0F || this.fX[i] > this.width + 60 || this.fY[i] > this.height + 60) {
               int edge = (int)(rng.nextFloat() * 4.0F);
               switch (edge) {
                  case 0:
                     this.fX[i] = rng.nextFloat() * this.width;
                     this.fY[i] = this.height + 20;
                     this.fVY[i] = -(rng.nextFloat() * 0.3F + 0.1F);
                     this.fVX[i] = (rng.nextFloat() - 0.5F) * 0.3F;
                     break;
                  case 1:
                     this.fX[i] = -20.0F;
                     this.fY[i] = rng.nextFloat() * this.height;
                     this.fVX[i] = rng.nextFloat() * 0.3F + 0.05F;
                     this.fVY[i] = (rng.nextFloat() - 0.5F) * 0.2F;
                     break;
                  case 2:
                     this.fX[i] = this.width + 20;
                     this.fY[i] = rng.nextFloat() * this.height;
                     this.fVX[i] = -(rng.nextFloat() * 0.3F + 0.05F);
                     this.fVY[i] = (rng.nextFloat() - 0.5F) * 0.2F;
                     break;
                  default:
                     this.fX[i] = rng.nextFloat() * this.width;
                     this.fY[i] = -20.0F;
                     this.fVY[i] = rng.nextFloat() * 0.3F + 0.05F;
                     this.fVX[i] = (rng.nextFloat() - 0.5F) * 0.3F;
               }

               this.fAlpha[i] = 0.0F;
               this.fIsEN[i] = i % 2 == 0;
               this.fScale[i] = rng.nextFloat() * 0.6F + 0.4F;
               this.fRot[i] = rng.nextFloat() * 360.0F;
               this.fRotV[i] = (rng.nextFloat() - 0.5F) * 0.8F;
            }
         }
      }
   }

   private void drawFloatingIcons(GuiGraphics ctx) {
      if (this.floatsInited) {
         int pW = Math.min(740, this.width - 40);
         int pH = Math.min(520, this.height - 40);
         int sx = (this.width - pW) / 2;
         int sy = (this.height - pH) / 2;

         for (int i = 0; i < 14; i++) {
            if (!(this.fAlpha[i] <= 0.02F)) {
               boolean deepInPanel = this.fX[i] > sx + 30 && this.fX[i] < sx + pW - 30 && this.fY[i] > sy + 30 && this.fY[i] < sy + pH - 30;
               if (!deepInPanel) {
                  int size = (int)(48.0F * this.fScale[i]);
                  int drawX = (int)this.fX[i] - size / 2;
                  int drawY = (int)this.fY[i] - size / 2;
                  int alpha = (int)(this.fAlpha[i] * 255.0F);
                  Identifier tex = this.fIsEN[i] ? TEX_FLOAT_EN : TEX_FLOAT_RU;
                  ctx.blit(RenderPipelines.GUI_TEXTURED, tex, drawX, drawY, 0.0F, 0.0F, size, size, size, size, toARGB(this.fAlpha[i]));
               }
            }
         }
      }
   }

   private void rebuildSettings() {
      this.settings.clear();
      ConfigManager.ModConfig cfg = WynncraftTranslatorClient.getInstance().getConfigManager().getConfig();
      switch (this.currentTab) {
         case GENERAL:
            this.add("Перевод включён", "Глобальное вкл/выкл всех переводов", () -> WynncraftTranslatorClient.getInstance().isEnabled(), v -> {
               WynncraftTranslatorClient.getInstance().setEnabled(v);
               cfg.enabled = v;
               this.save();
            });
            this.add("Только Wynncraft", "Активировать только на серверах Wynncraft", () -> cfg.onlyOnWynncraft, v -> {
               cfg.onlyOnWynncraft = v;
               this.save();
            });
            this.add("Режим отладки", "Режим отладки для разработчиков", () -> cfg.debugMode, v -> {
               cfg.debugMode = v;
               this.save();
            });
            break;
         case TRANSLATION:
            this.add("Чат", "Переводить сообщения в чате", () -> cfg.translateChat, v -> {
               cfg.translateChat = v;
               this.save();
            });
            this.add("Подсказки", "Переводить тултипы предметов", () -> cfg.translateTooltips, v -> {
               cfg.translateTooltips = v;
               this.save();
            });
            this.add("Интерфейс", "Переводить текст интерфейса", () -> cfg.translateUI, v -> {
               cfg.translateUI = v;
               this.save();
            });
            this.add("Квесты", "Переводить квесты и их описания", () -> cfg.translateQuests, v -> {
               cfg.translateQuests = v;
               this.save();
            });
            this.add("Диалоги", "Переводить диалоги с NPC", () -> cfg.translateDialogues, v -> {
               cfg.translateDialogues = v;
               this.save();
            });
            this.add("Трекер квестов", "Переводить трекер квестов на экране", () -> cfg.translateQuestTracker, v -> {
               cfg.translateQuestTracker = v;
               this.save();
            });
            break;
         case DISPLAY:
            this.add("Показывать оригинал", "Показывать оригинал рядом с переводом", () -> cfg.showOriginalWithTranslation, v -> {
               cfg.showOriginalWithTranslation = v;
               this.save();
            });
            this.add("Сохранять цвета", "Сохранять оригинальные цвета текста", () -> cfg.preserveColors, v -> {
               cfg.preserveColors = v;
               this.save();
            });
            break;
         case ABOUT:
      }

      int contentH = this.settings.size() * 52;
      int viewH = Math.min(500, this.height - 40) - 70;
      this.maxScroll = Math.max(0, contentH - viewH);
      this.scrollY = Math.min(this.scrollY, this.maxScroll);
   }

   private void add(String n, String d, Supplier<Boolean> g, Consumer<Boolean> s) {
      this.settings.add(new TranslatorSettingsScreen.SettingEntry(n, d, g, s));
   }

   private void save() {
      WynncraftTranslatorClient.getInstance().getConfigManager().saveConfig();
   }

   public void render(GuiGraphics ctx, int mx, int my, float delta) {
      long now = System.currentTimeMillis();
      float dt = Math.min((float)(now - this.lastFrame) / 1000.0F, 0.05F);
      this.lastFrame = now;
      this.pulseTimer += dt * 2.0F;
      long win = Minecraft.getInstance().getWindow().handle();
      boolean mp = GLFW.glfwGetMouseButton(win, 0) == 1;
      if (mp && !this.wasMousePressed) {
         this.handleClick(mx, my);
      }

      this.wasMousePressed = mp;
      if (this.closing) {
         this.closeAnim = Math.min(1.0F, this.closeAnim + dt * 6.0F);
         if (this.closeAnim >= 1.0F) {
            Minecraft.getInstance().setScreen(null);
            return;
         }
      } else {
         this.openAnim = Math.min(1.0F, this.openAnim + dt * 6.0F);
      }

      if (this.pendingTab != null) {
         this.tabSwitchAnim = Math.min(1.0F, this.tabSwitchAnim + dt * 8.0F);
         if (this.tabSwitchAnim >= 1.0F) {
            this.currentTab = this.pendingTab;
            this.pendingTab = null;
            this.tabSwitchAnim = 0.0F;
            this.rebuildSettings();
         }
      } else if (this.tabSwitchAnim < 1.0F) {
         this.tabSwitchAnim = Math.min(1.0F, this.tabSwitchAnim + dt * 8.0F);
      }

      float anim = this.closing ? 1.0F - this.easeOutExpo(this.closeAnim) : this.easeOutExpo(this.openAnim);
      int alpha = (int)(anim * 255.0F);
      float tabAlpha = this.pendingTab != null ? this.tabSwitchAnim : 1.0F;
      int pW = Math.min(740, this.width - 40);
      int pH = Math.min(520, this.height - 40);
      int sx = (this.width - pW) / 2;
      int sy = (int)((this.height - pH) / 2 + (1.0F - anim) * 20.0F);
      ctx.fill(0, 0, this.width, this.height, -805306368 | (int)(anim * 208.0F) << 24);
      this.updateFloatingIcons(dt);
      this.drawFloatingIcons(ctx);
      ctx.blit(RenderPipelines.GUI_TEXTURED, TEX_BG_PANEL, sx, sy, 0.0F, 0.0F, pW, pH, 740, 520, toARGB(anim));
      this.fillA(ctx, sx, sy, sx + pW, sy + 1, -16718397, alpha / 3);
      this.fillA(ctx, sx, sy, sx + 1, sy + pH, -14342859, alpha);
      this.fillA(ctx, sx + pW - 1, sy, sx + pW, sy + pH, -14342859, alpha);
      this.fillA(ctx, sx, sy + pH - 1, sx + pW, sy + pH, -14342859, alpha / 2);
      this.drawLogo(ctx, sx, sy, pW, alpha);
      this.drawSidebar(ctx, sx, sy, pH, mx, my, alpha);
      int cX = sx + 150 + 1 + 18;
      int cW = pW - 150 - 1 - 36;
      int cTY = sy + 68;
      int cBY = sy + pH - 16;
      this.drawHeader(ctx, cX, sy, cW, alpha);
      int contentAlpha = (int)(alpha * tabAlpha);
      if (this.currentTab != TranslatorSettingsScreen.Tab.ABOUT) {
         int cy = cTY - this.scrollY;
         this.drawSettings(ctx, cX, cy, cW, mx, my, contentAlpha, cTY, cBY);
         if (this.maxScroll > 0) {
            this.drawScrollbar(ctx, sx + pW - 8, cTY, cBY - cTY, alpha);
         }
      } else {
         this.drawAbout(ctx, cX, cTY, cW, mx, my, contentAlpha);
      }

      this.drawNotification(ctx, sx, sy, pW, pH, now, alpha);
      this.drawLangIndicators(ctx, sx + pW - 60, sy + 8, alpha);
   }

   private void drawLangIndicators(GuiGraphics ctx, int x, int y, int alpha) {
   }

   private void drawLogo(GuiGraphics ctx, int sx, int sy, int pW, int alpha) {
      for (int i = 0; i < 3; i++) {
         this.fillA(ctx, sx, sy + i, sx + 150, sy + i + 1, -16718397, alpha * (3 - i) / 3);
      }

      int logoW = 140;
      int logoH = (int)(logoW * 80.0 / 280.0);
      ctx.blit(RenderPipelines.GUI_TEXTURED, TEX_LOGO_TITLE, sx + 5, sy + 4, 0.0F, 0.0F, logoW, logoH, logoW, logoH, toARGB(alpha / 255.0F));
      this.fillA(ctx, sx + 8, sy + logoH + 6, sx + 150 - 8, sy + logoH + 7, -14342859, alpha);
   }

   private void drawSidebar(GuiGraphics ctx, int sx, int sy, int sh, int mx, int my, int alpha) {
      int tabH = 38;
      int ty = sy + 62;

      for (TranslatorSettingsScreen.Tab tab : TranslatorSettingsScreen.Tab.values()) {
         boolean sel = tab == this.currentTab;
         boolean hov = mx >= sx && mx < sx + 150 && my >= ty && my < ty + tabH;
         float ha = this.tabHoverAnim.getOrDefault(tab, 0.0F);
         ha = this.lerp(ha, hov ? 1.0F : 0.0F, 0.2F);
         this.tabHoverAnim.put(tab, ha);
         if (sel) {
            this.fillA(ctx, sx, ty, sx + 150, ty + tabH, -15132380, alpha);
            this.fillA(ctx, sx, ty, sx + 3, ty + tabH, -16718397, alpha);

            for (int i = 0; i < 20; i++) {
               this.fillA(ctx, sx + 3, ty, sx + 3 + i, ty + tabH, -16718397, (int)(alpha * (1.0F - i / 20.0F) * 0.15F));
            }
         } else if (ha > 0.01F) {
            this.fillA(ctx, sx, ty, sx + 150, ty + tabH, this.lerpColor(-15921900, -15132380, ha), alpha);
         }

         int tc = sel ? -16718397 : this.lerpColor(-12303270, -7829334, ha);
         this.drawText(ctx, tab.icon, sx + 14, ty + (tabH - 8) / 2, tc, alpha);
         this.drawText(ctx, tab.label, sx + 30, ty + (tabH - 8) / 2, tc, alpha);
         ty += tabH;
      }

      int closeY = sy + sh - 44;
      boolean cHov = mx >= sx + 10 && mx < sx + 150 - 10 && my >= closeY && my < closeY + 30;
      Identifier btnTex = cHov ? TEX_BTN_HOVER : TEX_BTN_NORMAL;
      ctx.blit(RenderPipelines.GUI_TEXTURED, btnTex, sx + 10, closeY, 0.0F, 0.0F, 130, 30, 130, 30, toARGB(alpha / 255.0F));
      this.drawTextC(ctx, "Закрыть  [F8]", sx + 75, closeY + 11, cHov ? -1118482 : -7829334, alpha);
   }

   private void drawHeader(GuiGraphics ctx, int cx, int sy, int cW, int alpha) {
      for (int i = 0; i < 68; i++) {
         int a = (int)(alpha * (1.0F - i / 120.0F) * 0.4F);
         this.fillA(ctx, cx, sy + i, cx + cW, sy + i + 1, -16119281, a);
      }

      this.drawText(ctx, this.currentTab.icon + "  " + this.currentTab.label, cx + 18, sy + 18, -1118482, alpha);

      String desc = switch (this.currentTab) {
         case GENERAL -> "Основные настройки мода";
         case TRANSLATION -> "Компоненты перевода";
         case DISPLAY -> "Отображение и визуализация";
         case ABOUT -> "Информация о моде";
      };
      this.drawText(ctx, desc, cx + 18, sy + 33, -12303270, alpha);

      for (int i = 0; i < cW - 36; i++) {
         int c = this.lerpColor(-16718397, -16757436, (float)i / (cW - 36));
         this.fillA(ctx, cx + 18 + i, sy + 53, cx + 18 + i + 1, sy + 54, c, alpha / 3);
      }

      if (this.currentTab != TranslatorSettingsScreen.Tab.ABOUT) {
         int cnt = WynncraftTranslatorClient.getInstance().getTranslationManager().getTranslationCount();
         String badge = cnt + " переводов";
         int bw = this.font.width(badge) + 14;
         int bx = cx + cW - 18 - bw;
         this.fillA(ctx, bx, sy + 16, bx + bw, sy + 32, 570484163, alpha);
         this.fillA(ctx, bx, sy + 16, bx + bw, sy + 17, -16718397, alpha / 3);
         this.drawTextC(ctx, badge, bx + bw / 2, sy + 20, -16718397, alpha);
      }
   }

   private void drawSettings(GuiGraphics ctx, int x, int y, int w, int mx, int my, int alpha, int clipTop, int clipBot) {
      int cy = y;

      for (TranslatorSettingsScreen.SettingEntry s : this.settings) {
         if (cy + 46 > clipTop - 4 && cy < clipBot + 4) {
            boolean hov = mx >= x && mx < x + w && my >= cy && my < cy + 46;
            this.drawCard(ctx, x, cy, w, s, hov, alpha);
         }

         cy += 52;
      }
   }

   private void drawCard(GuiGraphics ctx, int x, int y, int w, TranslatorSettingsScreen.SettingEntry s, boolean hov, int alpha) {
      boolean on = s.getter.get();
      float ha = this.toggleAnim.getOrDefault("hov_" + s.name, 0.0F);
      ha = this.lerp(ha, hov ? 1.0F : 0.0F, 0.25F);
      this.toggleAnim.put("hov_" + s.name, ha);
      int bg = this.lerpColor(-15132380, -14540241, ha);
      this.fillA(ctx, x, y, x + w, y + 46, bg, alpha);
      float barAnim = this.toggleAnim.getOrDefault("bar_" + s.name, on ? 1.0F : 0.0F);
      barAnim = this.lerp(barAnim, on ? 1.0F : 0.0F, 0.15F);
      this.toggleAnim.put("bar_" + s.name, barAnim);
      int barH = (int)(46.0F * barAnim);
      int barY = y + (46 - barH) / 2;
      if (barAnim > 0.01F) {
         this.fillA(ctx, x, barY, x + 3, barY + barH, -16718397, alpha);
         this.fillA(ctx, x + 3, barY, x + 8, barY + barH, -16718397, (int)(alpha * 0.2F * barAnim));
      }

      this.fillA(ctx, x + 6, y + 46 - 1, x + w - 6, y + 46, -14342859, alpha / 2);
      this.drawText(ctx, s.name, x + 14, y + 10, -1118482, alpha);
      this.drawText(ctx, s.description, x + 14, y + 24, -12303270, alpha);
      int tx = x + w - 46 - 12;
      int ty = y + 11;
      this.drawToggle(ctx, tx, ty, s.name, on, alpha);
   }

   private void drawToggle(GuiGraphics ctx, int x, int y, String key, boolean on, int alpha) {
      float t = this.toggleAnim.getOrDefault(key, on ? 1.0F : 0.0F);
      t = this.lerp(t, on ? 1.0F : 0.0F, 0.2F);
      this.toggleAnim.put(key, t);
      int bg = this.lerpColor(-13421756, -16718397, t);
      this.fillA(ctx, x, y, x + 46, y + 24, bg, alpha);
      if (t > 0.01F) {
         for (int i = 1; i <= 3; i++) {
            this.fillA(ctx, x - i, y - i, x + 46 + i, y + 24 + i, -16718397, (int)(alpha * t * 0.06F));
         }
      }

      int kS = 18;
      int kX = x + 3 + (int)((46 - kS - 6) * t);
      int kY = y + 3;
      this.fillA(ctx, kX + 1, kY + 1, kX + kS + 1, kY + kS + 1, -16777216, alpha / 4);
      this.fillA(ctx, kX, kY, kX + kS, kY + kS, -1118482, alpha);
   }

   private void drawAbout(GuiGraphics ctx, int x, int y, int w, int mx, int my, int alpha) {
      int cy = y + 10;
      cy = this.drawInfoCard(
         ctx,
         x,
         cy,
         w,
         -16718397,
         new String[]{"Автор мода", "Nikita Korostyliov", "Telegram: @noname22444", "Minecraft 1.21.1  •  Fabric"},
         new int[]{-12303270, -1118482, -16718397, -12303270},
         alpha
      );
      cy += 10;
      boolean rHov = mx >= x && mx < x + w && my >= cy && my < cy + 46;
      Identifier reloadTex = rHov ? TEX_BTN_ACCENT_H : TEX_BTN_ACCENT;
      ctx.blit(RenderPipelines.GUI_TEXTURED, reloadTex, x, cy, 0.0F, 0.0F, w, 46, w, 46, toARGB(alpha / 255.0F));
      this.drawTextC(ctx, "⟳  Перезагрузить переводы", x + w / 2, cy + 19, rHov ? -16119281 : -16718397, alpha);
   }

   private int drawInfoCard(GuiGraphics ctx, int x, int y, int w, int accent, String[] lines, int[] colors, int alpha) {
      int h = 12 + lines.length * 16 + 4;
      this.fillA(ctx, x, y, x + w, y + h, -15132380, alpha);
      this.fillA(ctx, x, y, x + 3, y + h, accent, alpha);
      int ly = y + 10;

      for (int i = 0; i < lines.length; i++) {
         this.drawText(ctx, lines[i], x + 12, ly, colors[i], alpha);
         ly += 16;
      }

      return y + h;
   }

   private void drawScrollbar(GuiGraphics ctx, int x, int y, int h, int alpha) {
      this.fillA(ctx, x, y, x + 4, y + h, -16119281, alpha);
      int th = Math.max(20, h * h / (h + this.maxScroll));
      int ty = y + (int)((float)this.scrollY / this.maxScroll * (h - th));
      this.fillA(ctx, x, ty, x + 4, ty + th, -16718397, alpha / 2);
      this.fillA(ctx, x, ty, x + 4, ty + 1, -16718397, alpha);
      this.fillA(ctx, x, ty + th - 1, x + 4, ty + th, -16718397, alpha);
   }

   private void drawNotification(GuiGraphics ctx, int sx, int sy, int sw, int sh, long now, int alpha) {
      if (this.notifText != null) {
         long el = now - this.notifTime;
         if (el > 2500L) {
            this.notifText = null;
         } else {
            float t = 1.0F - (float)el / 2500.0F;
            float slide = this.easeOutExpo(Math.min(1.0F, (float)(2500L - el) / 200.0F < 1.0F ? (float)(2500L - el) / 200.0F : 1.0F));
            int na = (int)(t * alpha);
            int nW = this.font.width(this.notifText) + 24;
            int nX = sx + sw / 2 - nW / 2;
            int nY = sy + sh - 40 - (int)((1.0F - slide) * 20.0F);
            this.fillA(ctx, nX, nY, nX + nW, nY + 26, this.lerpColor(-15132380, -16757436, 0.3F), na);
            this.fillA(ctx, nX, nY, nX + nW, nY + 1, -16718397, na);
            this.drawTextC(ctx, this.notifText, nX + nW / 2, nY + 9, -16718397, na);
         }
      }
   }

   private void handleClick(int mx, int my) {
      int pW = Math.min(740, this.width - 40);
      int pH = Math.min(520, this.height - 40);
      int sx = (this.width - pW) / 2;
      int sy = (this.height - pH) / 2;
      int sh = pH;
      int ty = sy + 62;

      for (TranslatorSettingsScreen.Tab tab : TranslatorSettingsScreen.Tab.values()) {
         if (mx >= sx && mx < sx + 150 && my >= ty && my < ty + 38) {
            if (tab != this.currentTab && tab != this.pendingTab) {
               this.pendingTab = tab;
               this.tabSwitchAnim = 0.0F;
               this.scrollY = 0;
            }

            return;
         }

         ty += 38;
      }

      if (mx >= sx + 10 && mx < sx + 150 - 10 && my >= sy + sh - 44 && my < sy + sh - 14) {
         this.startClose();
      } else {
         int cX = sx + 150 + 1 + 18;
         int cW = pW - 150 - 1 - 36;
         int contentTop = sy + 68;
         if (this.currentTab != TranslatorSettingsScreen.Tab.ABOUT) {
            int cy = contentTop - this.scrollY;

            for (TranslatorSettingsScreen.SettingEntry s : this.settings) {
               if (my >= contentTop) {
                  int tX = cX + cW - 46 - 12;
                  int tY = cy + 11;
                  if (mx >= tX && mx < tX + 46 && my >= tY && my < tY + 24) {
                     s.setter.accept(!s.getter.get());
                     return;
                  }
               }

               cy += 52;
            }
         } else {
            int ay = contentTop - this.scrollY + 10;
            ay += 90;
            if (mx >= cX && mx < cX + cW && my >= ay && my < ay + 46) {
               WynncraftTranslatorClient.getInstance().getTranslationManager().reloadTranslations();
               this.notify("Загружено " + WynncraftTranslatorClient.getInstance().getTranslationManager().getTranslationCount() + " переводов!");
            }
         }
      }
   }

   private void notify(String text) {
      this.notifText = text;
      this.notifTime = System.currentTimeMillis();
   }

   private void startClose() {
      this.closing = true;
   }

   public boolean mouseScrolled(double mx, double my, double ha, double va) {
      if (this.maxScroll > 0) {
         this.scrollY = this.clamp((int)(this.scrollY - va * 22.0), 0, this.maxScroll);
         return true;
      } else {
         return super.mouseScrolled(mx, my, ha, va);
      }
   }

   private void fillA(GuiGraphics ctx, int x1, int y1, int x2, int y2, int color, int alpha) {
      if (alpha > 0 && x1 < x2 && y1 < y2) {
         int a = this.clamp(alpha, 0, 255);
         int origA = color >> 24 & 0xFF;
         int fA = origA == 0 ? a : origA * a / 255;
         ctx.fill(x1, y1, x2, y2, fA << 24 | color & 16777215);
      }
   }

   private void drawTextC(GuiGraphics ctx, String t, int cx, int y, int color, int alpha) {
      if (alpha > 0) {
         ctx.drawCenteredString(this.font, t, cx, y, this.applyAlpha(color, alpha));
      }
   }

   private void drawText(GuiGraphics ctx, String t, int x, int y, int color, int alpha) {
      if (alpha > 0) {
         ctx.drawString(this.font, t, x, y, this.applyAlpha(color, alpha));
      }
   }

   private int applyAlpha(int color, int alpha) {
      int origA = color >> 24 & 0xFF;
      int a = origA == 0 ? this.clamp(alpha, 0, 255) : origA * this.clamp(alpha, 0, 255) / 255;
      return a << 24 | color & 16777215;
   }

   private int lerpColor(int c1, int c2, float t) {
      int r = this.lerp(c1 >> 16 & 0xFF, c2 >> 16 & 0xFF, t);
      int g = this.lerp(c1 >> 8 & 0xFF, c2 >> 8 & 0xFF, t);
      int b = this.lerp(c1 & 0xFF, c2 & 0xFF, t);
      int a = this.lerp(c1 >> 24 & 0xFF, c2 >> 24 & 0xFF, t);
      return a << 24 | r << 16 | g << 8 | b;
   }

   private int lerp(int a, int b, float t) {
      return (int)(a + (b - a) * t);
   }

   private float lerp(float a, float b, float t) {
      return a + (b - a) * t;
   }

   private int withAlpha(int c, int a) {
      return this.clamp(a, 0, 255) << 24 | c & 16777215;
   }

   private int clamp(int v, int lo, int hi) {
      return Math.max(lo, Math.min(hi, v));
   }

   private float easeOutExpo(float t) {
      return t >= 1.0F ? 1.0F : 1.0F - (float)Math.pow(2.0, -10.0F * t);
   }

   public void renderBackground(GuiGraphics ctx, int mx, int my, float pt) {
   }

   public boolean isPauseScreen() {
      return false;
   }

   public boolean shouldCloseOnEsc() {
      return true;
   }

   public void onClose() {
      this.startClose();
   }

   private static int toARGB(float alpha) {
      int a = Math.max(0, Math.min(255, (int)(alpha * 255.0F)));
      return a << 24 | a << 16 | a << 8 | a;
   }

   private static class SettingEntry {
      final String name;
      final String description;
      final Supplier<Boolean> getter;
      final Consumer<Boolean> setter;

      SettingEntry(String n, String d, Supplier<Boolean> g, Consumer<Boolean> s) {
         this.name = n;
         this.description = d;
         this.getter = g;
         this.setter = s;
      }
   }

   private enum Tab {
      GENERAL("Общее", "⚙"),
      TRANSLATION("Перевод", "⌨"),
      DISPLAY("Отображение", "◈"),
      ABOUT("О моде", "ℹ");

      final String label;
      final String icon;

      Tab(String l, String i) {
         this.label = l;
         this.icon = i;
      }
   }
}
