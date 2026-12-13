package com.skript.cartindicator;

import java.io.IOException;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.LoggerFactory;

public final class Settings {
   private static final SettingsStore STORE = new SettingsStore(FabricLoader.getInstance().getConfigDir().resolve("cartindicator.json"));
   private static IndicatorConfig current = new IndicatorConfig();

   public static IndicatorConfig get() {
      return current;
   }

   public static void load() {
      try {
         current = STORE.load();
      } catch (IOException var1) {
         LoggerFactory.getLogger("cartindicator").warn("Could not load settings; using defaults", var1);
         current = new IndicatorConfig();
      }
   }

   public static boolean apply(IndicatorConfig config) {
      IndicatorConfig next = config.sanitized();

      try {
         STORE.save(next);
         current = next;
         return true;
      } catch (IOException var3) {
         LoggerFactory.getLogger("cartindicator").error("Could not save settings", var3);
         return false;
      }
   }
}
