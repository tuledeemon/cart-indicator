package com.skript.cartindicator.gui;

import com.skript.cartindicator.IndicatorConfig;
import com.skript.cartindicator.Settings;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public final class ConfigScreen extends Screen {
   private static final String[] TABS = new String[]{"General", "Behavior", "Appearance"};
   private static final int TEXT = -855310;
   private static final int MUTED = -6776675;
   private static final int ACCENT = -13577896;
   private static final int[] PALETTE = new int[]{6807551, 5963651, 16760397, 16737637, 12225791, 16745932, 16777215, 9348539};
   private static final String[] COLOR_NAMES = new String[]{"Cyan", "Green", "Amber", "Red", "Purple", "Pink", "White", "Slate"};
   private final Screen parent;
   private IndicatorConfig working;
   private int tab;
   private int panelX;
   private int panelY;
   private int panelW;
   private int panelH;
   private int sidebarW;
   private int contentX;
   private int contentY;
   private int contentW;
   private int contentH;
   private int scroll;
   private int maxScroll;
   private String error = "";
   private final List<AbstractWidget> rows = new ArrayList<>();
   private final List<AbstractWidget> chrome = new ArrayList<>();

   public ConfigScreen(Screen parent) {
      super(Component.literal("Cart Indicator Settings"));
      this.parent = parent;
      this.working = Settings.get().copy();
   }

   protected void init() {
      this.panelW = Math.min(640, this.width - 20);
      this.panelH = Math.min(430, this.height - 20);
      this.panelX = (this.width - this.panelW) / 2;
      this.panelY = (this.height - this.panelH) / 2;
      this.sidebarW = this.panelW < 470 ? 88 : 132;
      this.contentX = this.panelX + this.sidebarW + 12;
      this.contentY = this.panelY + 58;
      this.contentW = this.panelW - this.sidebarW - 26;
      this.contentH = this.panelH - 102;
      this.rebuildContent();
   }

   private void rebuildContent() {
      this.clearWidgets();
      this.rows.clear();
      this.chrome.clear();

      for (int i = 0; i < TABS.length; i++) {
         int selected = i;
         this.chrome
            .add(
               (AbstractWidget)this.addRenderableWidget(
                  new ConfigScreen.FlatButton(this.panelX + 8, this.panelY + 60 + i * 32, this.sidebarW - 16, 26, TABS[i], () -> {
                     this.tab = selected;
                     this.scroll = 0;
                     this.rebuildContent();
                  }, () -> this.tab == selected)
               )
            );
      }

      int footerY = this.panelY + this.panelH - 30;
      this.chrome.add((AbstractWidget)this.addRenderableWidget(new ConfigScreen.FlatButton(this.panelX + 12, footerY, 64, 20, "Defaults", () -> {
         this.working = new IndicatorConfig();
         this.error = "";
         this.rebuildContent();
      }, () -> false)));
      this.chrome
         .add(
            (AbstractWidget)this.addRenderableWidget(
               new ConfigScreen.FlatButton(this.panelX + this.panelW - 148, footerY, 64, 20, "Cancel", this::onClose, () -> false)
            )
         );
      this.chrome.add((AbstractWidget)this.addRenderableWidget(new ConfigScreen.FlatButton(this.panelX + this.panelW - 76, footerY, 64, 20, "Save", () -> {
         if (Settings.apply(this.working)) {
            this.onClose();
         } else {
            this.error = "Save failed. Check the game log.";
         }
      }, () -> true)));
      switch (this.tab) {
         case 0:
            this.toggle("Enable mod", "Master switch for all highlights", () -> this.working.enabled, v -> this.working.enabled = v);
            this.slider(
               "Highlight range",
               "Distance in blocks; placement reach stays normal",
               4.0,
               96.0,
               1.0,
               this.working.range,
               v -> this.working.range = (int)v,
               v -> Math.round(v) + " blocks"
            );
            this.toggle(
               "Require rails + TNT cart", "Both items must be in your inventory", () -> this.working.requireMaterials, v -> this.working.requireMaterials = v
            );
            this.toggle(
               "Existing rails only", "Off also includes blocks for a new rail", () -> this.working.existingRailsOnly, v -> this.working.existingRailsOnly = v
            );
            break;
         case 1:
            this.row(new ConfigScreen.ChoiceRow());
            this.toggle(
               "Keep until arrow lands",
               "Retain released shots while switching items",
               () -> this.working.keepUntilLanding,
               v -> this.working.keepUntilLanding = v
            );
            this.toggle(
               "Explosive hits only", "Hide hits where the arrow is not burning", () -> this.working.explosiveOnly, v -> this.working.explosiveOnly = v
            );
            break;
         case 2:
            this.slider(
               "Block fill opacity",
               "Tint across every face of the block",
               10.0,
               100.0,
               1.0,
               this.working.fillOpacity,
               v -> this.working.fillOpacity = (int)v,
               v -> Math.round(v) + "%"
            );
            this.slider(
               "Outline thickness",
               "Thin outlines keep the block visible",
               0.5,
               4.0,
               0.5,
               this.working.lineWidth,
               v -> this.working.lineWidth = (float)v,
               v -> String.format(Locale.ROOT, "%.1f", v)
            );
            this.slider(
               "Outline opacity",
               "How visible the block outline is",
               10.0,
               100.0,
               1.0,
               this.working.opacity,
               v -> this.working.opacity = (int)v,
               v -> Math.round(v) + "%"
            );
            this.row(new ConfigScreen.ColorRow("Idle preview color", () -> this.working.previewColor, v -> this.working.previewColor = v));
            this.row(new ConfigScreen.ColorRow("Explosive hit color", () -> this.working.explosiveColor, v -> this.working.explosiveColor = v));
            this.row(new ConfigScreen.ColorRow("Unlit hit color", () -> this.working.unlitColor, v -> this.working.unlitColor = v));
            this.toggle("Translucent menu", "Lighter panels over your world", () -> this.working.translucentMenu, v -> this.working.translucentMenu = v);
      }

      int totalHeight = this.rows.stream().mapToInt(w -> w.getHeight() + 6).sum();
      this.maxScroll = Math.max(0, totalHeight - 6 - this.contentH);
      this.scroll = Math.clamp((long)this.scroll, 0, this.maxScroll);
      this.positionRows();
   }

   private void row(AbstractWidget widget) {
      this.rows.add((AbstractWidget)this.addRenderableWidget(widget));
   }

   private void toggle(String label, String hint, BooleanSupplier getter, Consumer<Boolean> setter) {
      this.row(new ConfigScreen.ToggleRow(label, hint, getter, setter));
   }

   private void slider(String label, String hint, double min, double max, double step, double initial, DoubleConsumer setter, DoubleFunction<String> format) {
      this.row(new ConfigScreen.SliderRow(label, hint, min, max, step, initial, setter, format));
   }

   private void positionRows() {
      int y = this.contentY - this.scroll;

      for (AbstractWidget row : this.rows) {
         row.setX(this.contentX);
         row.setY(y);
         row.visible = y + row.getHeight() > this.contentY && y < this.contentY + this.contentH;
         row.active = row.visible;
         y += row.getHeight() + 6;
      }
   }

   private boolean inContent(double x, double y) {
      return x >= this.contentX && x < this.contentX + this.contentW && y >= this.contentY && y < this.contentY + this.contentH;
   }

   public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
      for (AbstractWidget row : this.rows) {
         row.active = row.visible && this.inContent(event.x(), event.y());
      }

      boolean result = super.mouseClicked(event, doubled);
      this.positionRows();
      return result;
   }

   public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
      if (!this.inContent(x, y)) {
         return super.mouseScrolled(x, y, horizontal, vertical);
      } else {
         this.scroll = Math.clamp((long)(this.scroll - (int)(vertical * 24.0)), 0, this.maxScroll);
         this.positionRows();
         return true;
      }
   }

   public boolean keyPressed(KeyEvent event) {
      if (event.key() != 267 && event.key() != 266) {
         boolean handled = super.keyPressed(event);
         if (this.getFocused() instanceof AbstractWidget widget && this.rows.contains(widget)) {
            if (widget.getY() < this.contentY) {
               this.scroll = this.scroll - (this.contentY - widget.getY());
            } else if (widget.getBottom() > this.contentY + this.contentH) {
               this.scroll = this.scroll + (widget.getBottom() - this.contentY - this.contentH);
            }

            this.scroll = Math.clamp((long)this.scroll, 0, this.maxScroll);
            this.positionRows();
         }

         return handled;
      } else {
         this.scroll = Math.clamp((long)(this.scroll + (event.key() == 267 ? this.contentH : -this.contentH)), 0, this.maxScroll);
         this.positionRows();
         return true;
      }
   }

   public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
      g.fill(0, 0, this.width, this.height, this.working.translucentMenu ? 1140850688 : -2013265920);
      round(g, this.panelX, this.panelY, this.panelW, this.panelH, 10, this.working.translucentMenu ? -1440998370 : -98821090);
      g.fill(this.panelX + this.sidebarW, this.panelY + 14, this.panelX + this.sidebarW + 1, this.panelY + this.panelH - 42, 872415231);
      g.text(this.font, "CART", this.panelX + 16, this.panelY + 19, -855310, false);
      g.text(this.font, "INDICATOR", this.panelX + 16, this.panelY + 31, -6776675, false);
      g.text(this.font, TABS[this.tab], this.contentX, this.panelY + 19, -855310, false);
      String subtitle = this.error.isEmpty() ? "Changes apply when you save" : this.error;
      g.text(this.font, this.font.plainSubstrByWidth(subtitle, this.contentW), this.contentX, this.panelY + 35, this.error.isEmpty() ? -6776675 : -35981, false);
      g.enableScissor(this.contentX, this.contentY, this.contentX + this.contentW, this.contentY + this.contentH);

      for (AbstractWidget row : this.rows) {
         row.extractRenderState(g, mouseX, mouseY, delta);
      }

      g.disableScissor();

      for (AbstractWidget widget : this.chrome) {
         widget.extractRenderState(g, mouseX, mouseY, delta);
      }

      if (this.maxScroll > 0) {
         int x = this.contentX + this.contentW + 5;
         g.fill(x, this.contentY, x + 2, this.contentY + this.contentH, 872415231);
         int thumb = Math.max(12, this.contentH * this.contentH / (this.contentH + this.maxScroll));
         int y = this.contentY + (this.contentH - thumb) * this.scroll / this.maxScroll;
         g.fill(x, y, x + 2, y + thumb, -1140850689);
      }
   }

   public void onClose() {
      this.minecraft.gui.setScreen(this.parent);
   }

   public boolean isPauseScreen() {
      return true;
   }

   private static void round(GuiGraphicsExtractor g, int x, int y, int w, int h, int radius, int color) {
      int r = Math.min(radius, Math.min(w, h) / 2);
      g.fill(x + r, y, x + w - r, y + h, color);
      g.fill(x, y + r, x + r, y + h - r, color);
      g.fill(x + w - r, y + r, x + w, y + h - r, color);

      for (int i = 0; i < r; i++) {
         int dy = r - 1 - i;
         int dx = (int)Math.round(Math.sqrt(r * r - dy * dy));
         g.fill(x + r - dx, y + i, x + r, y + i + 1, color);
         g.fill(x + w - r, y + i, x + w - r + dx, y + i + 1, color);
         g.fill(x + r - dx, y + h - i - 1, x + r, y + h - i, color);
         g.fill(x + w - r, y + h - i - 1, x + w - r + dx, y + h - i, color);
      }
   }

   private void card(GuiGraphicsExtractor g, AbstractWidget w) {
      int color = w.isHoveredOrFocused() ? -13092805 : (this.working.translucentMenu ? -1725158354 : -13882322);
      round(g, w.getX(), w.getY(), w.getWidth(), w.getHeight(), 7, color);
      if (w.isFocused()) {
         g.outline(w.getX(), w.getY(), w.getWidth(), w.getHeight(), -1436033025);
      }
   }

   private void label(GuiGraphicsExtractor g, String text, int x, int y, int maxWidth, int color) {
      g.text(this.font, this.font.plainSubstrByWidth(text, Math.max(0, maxWidth)), x, y, color, false);
   }

   private final class ChoiceRow extends ConfigScreen.RowButton {
      ChoiceRow() {
         Objects.requireNonNull(ConfigScreen.this);
         super("Idle preview", 62);
         this.updateLabel();
      }

      private String valueLabel() {
         return switch (ConfigScreen.this.working.idlePreview) {
            case OFF -> "Off";
            case MINIMUM -> "Minimum charge";
            case FULL -> "Full charge";
         };
      }

      private void updateLabel() {
         this.setMessage(Component.literal("Idle preview: " + this.valueLabel()));
      }

      public void onPress(InputWithModifiers input) {
         IndicatorConfig.IdlePreview[] values = IndicatorConfig.IdlePreview.values();
         ConfigScreen.this.working.idlePreview = values[(ConfigScreen.this.working.idlePreview.ordinal() + 1) % values.length];
         this.updateLabel();
      }

      protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float delta) {
         ConfigScreen.this.card(g, this);
         ConfigScreen.this.label(g, "Idle preview", this.getX() + 10, this.getY() + 9, this.width - 20, -855310);
         ConfigScreen.this.label(g, "While holding the bow without drawing", this.getX() + 10, this.getY() + 24, this.width - 20, -6776675);
         ConfigScreen.this.label(g, this.valueLabel() + "  >", this.getX() + 10, this.getY() + 44, this.width - 20, -9969665);
      }
   }

   private final class ColorRow extends ConfigScreen.RowButton {
      private final String label;
      private final IntSupplier getter;
      private final IntConsumer setter;

      ColorRow(String label, IntSupplier getter, IntConsumer setter) {
         Objects.requireNonNull(ConfigScreen.this);
         super(label, 58);
         this.label = label;
         this.getter = getter;
         this.setter = setter;
         this.updateLabel();
      }

      private int cell() {
         return Math.min(26, (this.width - 20) / ConfigScreen.PALETTE.length);
      }

      private void updateLabel() {
         this.setMessage(Component.literal(this.label + ": #" + String.format("%06X", this.getter.getAsInt())));
      }

      public void onPress(InputWithModifiers input) {
         int selected = 0;

         for (int i = 0; i < ConfigScreen.PALETTE.length; i++) {
            if (ConfigScreen.PALETTE[i] == this.getter.getAsInt()) {
               selected = (i + 1) % ConfigScreen.PALETTE.length;
            }
         }

         this.setter.accept(ConfigScreen.PALETTE[selected]);
         this.updateLabel();
      }

      public void onClick(MouseButtonEvent event, boolean doubled) {
         int index = (int)(event.x() - this.getX() - 10.0) / this.cell();
         if (event.x() >= this.getX() + 10
            && event.y() >= this.getY() + 30
            && event.y() <= this.getY() + 50
            && index >= 0
            && index < ConfigScreen.PALETTE.length) {
            this.setter.accept(ConfigScreen.PALETTE[index]);
            this.updateLabel();
         } else {
            this.onPress(event);
         }
      }

      protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float delta) {
         ConfigScreen.this.card(g, this);
         ConfigScreen.this.label(g, this.label, this.getX() + 10, this.getY() + 10, this.width - 36, -855310);
         ConfigScreen.round(g, this.getRight() - 23, this.getY() + 8, 13, 13, 3, 0xFF000000 | this.getter.getAsInt());

         for (int i = 0; i < ConfigScreen.PALETTE.length; i++) {
            int x = this.getX() + 10 + i * this.cell();
            int y = this.getY() + 32;
            int size = Math.min(16, this.cell() - 3);
            if (this.getter.getAsInt() == ConfigScreen.PALETTE[i]) {
               g.outline(x - 2, y - 2, size + 4, size + 4, -855310);
            }

            ConfigScreen.round(g, x, y, size, size, 3, 0xFF000000 | ConfigScreen.PALETTE[i]);
            if (mx >= x && mx < x + size && my >= y && my < y + size && ConfigScreen.this.inContent((double)mx, (double)my)) {
               g.setTooltipForNextFrame(Component.literal(ConfigScreen.COLOR_NAMES[i]), mx, my);
            }
         }
      }
   }

   private final class FlatButton extends AbstractButton {
      private final Runnable action;
      private final BooleanSupplier selected;

      FlatButton(int x, int y, int w, int h, String label, Runnable action, BooleanSupplier selected) {
         Objects.requireNonNull(ConfigScreen.this);
         super(x, y, w, h, Component.literal(label));
         this.action = action;
         this.selected = selected;
      }

      public void onPress(InputWithModifiers input) {
         this.action.run();
      }

      protected void updateWidgetNarration(NarrationElementOutput out) {
         this.defaultButtonNarrationText(out);
      }

      protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float delta) {
         ConfigScreen.round(
            g,
            this.getX(),
            this.getY(),
            this.width,
            this.height,
            5,
            this.selected.getAsBoolean() ? -13216446 : (this.isHoveredOrFocused() ? -12040118 : -13619149)
         );
         g.centeredText(ConfigScreen.this.font, this.getMessage(), this.getX() + this.width / 2, this.getY() + (this.height - 8) / 2, -855310);
         if (this.isFocused()) {
            g.outline(this.getX(), this.getY(), this.width, this.height, -1436033025);
         }
      }
   }

   private abstract class RowButton extends AbstractButton {
      RowButton(String label, int h) {
         Objects.requireNonNull(ConfigScreen.this);
         super(0, 0, ConfigScreen.this.contentW, h, Component.literal(label));
      }

      protected void updateWidgetNarration(NarrationElementOutput out) {
         this.defaultButtonNarrationText(out);
      }
   }

   private final class SliderRow extends AbstractSliderButton {
      private final String label;
      private final String hint;
      private final double min;
      private final double max;
      private final double step;
      private final DoubleConsumer setter;
      private final DoubleFunction<String> format;

      SliderRow(String label, String hint, double min, double max, double step, double initial, DoubleConsumer setter, DoubleFunction<String> format) {
         Objects.requireNonNull(ConfigScreen.this);
         super(0, 0, ConfigScreen.this.contentW, 68, Component.literal(label), (initial - min) / (max - min));
         this.label = label;
         this.hint = hint;
         this.min = min;
         this.max = max;
         this.step = step;
         this.setter = setter;
         this.format = format;
         this.setTooltip(Tooltip.create(Component.literal(hint)));
         this.updateMessage();
      }

      private double actual() {
         return Math.clamp(this.min + Math.round(this.value * (this.max - this.min) / this.step) * this.step, this.min, this.max);
      }

      protected void updateMessage() {
         if (this.format != null) {
            this.setMessage(Component.literal(this.label + ": " + this.format.apply(this.actual())));
         }
      }

      protected void applyValue() {
         this.setter.accept(this.actual());
      }

      public void extractWidgetRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
         ConfigScreen.this.card(g, this);
         String text = this.format.apply(this.actual());
         int valueWidth = ConfigScreen.this.font.width(text);
         ConfigScreen.this.label(g, this.label, this.getX() + 10, this.getY() + 9, this.width - valueWidth - 30, -855310);
         g.text(ConfigScreen.this.font, text, this.getRight() - 10 - valueWidth, this.getY() + 9, -9969665, false);
         ConfigScreen.this.label(g, this.hint, this.getX() + 10, this.getY() + 26, this.width - 20, -6776675);
         int x = this.getX() + 8;
         int y = this.getY() + 51;
         int track = this.width - 16;
         ConfigScreen.round(g, x, y, track, 3, 1, -12040118);
         ConfigScreen.round(g, x, y, Math.max(2, (int)(track * this.value)), 3, 1, -13577896);
         ConfigScreen.round(g, this.getX() + (int)(this.value * (this.width - 8)), y - 4, 8, 11, 4, -855310);
      }
   }

   private final class ToggleRow extends ConfigScreen.RowButton {
      private final String label;
      private final String hint;
      private final BooleanSupplier getter;
      private final Consumer<Boolean> setter;

      ToggleRow(String label, String hint, BooleanSupplier getter, Consumer<Boolean> setter) {
         Objects.requireNonNull(ConfigScreen.this);
         super(label, 54);
         this.label = label;
         this.hint = hint;
         this.getter = getter;
         this.setter = setter;
         this.setTooltip(Tooltip.create(Component.literal(hint)));
         this.updateLabel();
      }

      private void updateLabel() {
         this.setMessage(Component.literal(this.label + ": " + (this.getter.getAsBoolean() ? "On" : "Off")));
      }

      public void onPress(InputWithModifiers input) {
         this.setter.accept(!this.getter.getAsBoolean());
         this.updateLabel();
      }

      protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float delta) {
         ConfigScreen.this.card(g, this);
         ConfigScreen.this.label(g, this.label, this.getX() + 10, this.getY() + 10, this.width - 62, -855310);
         ConfigScreen.this.label(g, this.hint, this.getX() + 10, this.getY() + 34, this.width - 20, -6776675);
         int x = this.getRight() - 44;
         int y = this.getY() + 8;
         boolean on = this.getter.getAsBoolean();
         ConfigScreen.round(g, x, y, 34, 17, 8, on ? -13577896 : -12040118);
         ConfigScreen.round(g, x + (on ? 19 : 2), y + 2, 13, 13, 6, -855310);
      }
   }
}
