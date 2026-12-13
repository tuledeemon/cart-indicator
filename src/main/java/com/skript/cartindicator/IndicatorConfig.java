package com.skript.cartindicator;

public final class IndicatorConfig {
   public boolean enabled = true;
   public boolean requireMaterials = true;
   public int range = 32;
   public IndicatorConfig.IdlePreview idlePreview = IndicatorConfig.IdlePreview.MINIMUM;
   public boolean keepUntilLanding = true;
   public boolean existingRailsOnly = false;
   public boolean explosiveOnly = false;
   public float lineWidth = 1.5F;
   public int opacity = 75;
   public int fillOpacity = 35;
   public int previewColor = 6807551;
   public int explosiveColor = 5963651;
   public int unlitColor = 16760397;
   public boolean translucentMenu = false;

   public IndicatorConfig copy() {
      IndicatorConfig c = new IndicatorConfig();
      c.enabled = this.enabled;
      c.requireMaterials = this.requireMaterials;
      c.range = this.range;
      c.idlePreview = this.idlePreview;
      c.keepUntilLanding = this.keepUntilLanding;
      c.existingRailsOnly = this.existingRailsOnly;
      c.explosiveOnly = this.explosiveOnly;
      c.lineWidth = this.lineWidth;
      c.opacity = this.opacity;
      c.fillOpacity = this.fillOpacity;
      c.previewColor = this.previewColor;
      c.explosiveColor = this.explosiveColor;
      c.unlitColor = this.unlitColor;
      c.translucentMenu = this.translucentMenu;
      return c;
   }

   public IndicatorConfig sanitized() {
      IndicatorConfig c = this.copy();
      c.range = Math.clamp((long)c.range, 4, 96);
      c.lineWidth = Float.isFinite(c.lineWidth) ? Math.clamp(c.lineWidth, 0.5F, 4.0F) : 1.5F;
      c.opacity = Math.clamp((long)c.opacity, 10, 100);
      c.fillOpacity = Math.clamp((long)c.fillOpacity, 10, 100);
      if (c.idlePreview == null) {
         c.idlePreview = IndicatorConfig.IdlePreview.MINIMUM;
      }

      c.previewColor &= 16777215;
      c.explosiveColor &= 16777215;
      c.unlitColor &= 16777215;
      return c;
   }

   public static enum IdlePreview {
      OFF,
      MINIMUM,
      FULL;
   }
}
