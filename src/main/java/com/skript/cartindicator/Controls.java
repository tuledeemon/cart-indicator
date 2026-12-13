package com.skript.cartindicator;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.skript.cartindicator.gui.ConfigScreen;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping.Category;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public final class Controls {
   private static KeyMapping openMenu;
   private static KeyMapping toggle;
   private static boolean menuRequested;

   public static void register() {
      Category category = Category.register(Identifier.fromNamespaceAndPath("cartindicator", "controls"));
      openMenu = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.cartindicator.settings", -1, category));
      toggle = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.cartindicator.toggle", -1, category));
      ClientCommandRegistrationCallback.EVENT
         .register(
            (ClientCommandRegistrationCallback)(dispatcher, registry) -> dispatcher.register(
               (LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)ClientCommands.literal("cartindicator").executes(ctx -> {
                     menuRequested = true;
                     return 1;
                  })).then(ClientCommands.literal("config").executes(ctx -> {
                     menuRequested = true;
                     return 1;
                  })))
                  .then(
                     ClientCommands.literal("toggle")
                        .executes(
                           ctx -> {
                              boolean saved = toggleEnabled();
                              ((FabricClientCommandSource)ctx.getSource())
                                 .sendFeedback(
                                    Component.literal(
                                       saved
                                          ? "Cart Indicator " + (Settings.get().enabled ? "enabled" : "disabled")
                                          : "Could not save Cart Indicator settings. Check the game log."
                                    )
                                 );
                              return saved ? 1 : 0;
                           }
                        )
                  )
            )
         );
   }

   private static boolean toggleEnabled() {
      IndicatorConfig next = Settings.get().copy();
      next.enabled = !next.enabled;
      return Settings.apply(next);
   }

   public static void tick(Minecraft mc) {
      while (openMenu.consumeClick()) {
         menuRequested = true;
      }

      while (toggle.consumeClick()) {
         if (!toggleEnabled() && mc.player != null) {
            mc.gui.hud.setOverlayMessage(Component.literal("Could not save Cart Indicator settings."), false);
         }
      }

      if (menuRequested) {
         menuRequested = false;
         mc.gui.setScreen(new ConfigScreen(null));
      }
   }
}
