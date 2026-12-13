package com.skript.cartindicator;

public final class Ballistics {
   private Ballistics() {
   }

   public static float power(int ticks) {
      float t = Math.max(0, ticks) / 20.0F;
      return Math.min((t * t + t * 2.0F) / 3.0F, 1.0F);
   }

   public static double margin(int arrowAge) {
      return Math.max(0.0F, Math.min(0.3F, (arrowAge - 2) / 20.0F));
   }

   public record Velocity(double x, double y, double z) {
      public Ballistics.Velocity afterTick(boolean waterAtStart, boolean waterAtEnd) {
         double drag = (waterAtStart ? 0.6F : 1.0) * (waterAtEnd ? 1.0 : 0.99F);
         return new Ballistics.Velocity(this.x * drag, this.y * drag - 0.05, this.z * drag);
      }
   }
}
