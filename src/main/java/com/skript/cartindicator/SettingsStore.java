package com.skript.cartindicator;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public final class SettingsStore {
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private final Path path;

   public SettingsStore(Path path) {
      this.path = path;
   }

   public IndicatorConfig load() throws IOException {
      if (!Files.exists(this.path)) {
         return new IndicatorConfig();
      } else {
         try {
            IndicatorConfig loaded = (IndicatorConfig)GSON.fromJson(Files.readString(this.path), IndicatorConfig.class);
            if (loaded == null) {
               throw new IOException("Settings file is empty");
            } else {
               return loaded.sanitized();
            }
         } catch (JsonParseException var2) {
            throw new IOException("Invalid settings JSON", var2);
         }
      }
   }

   public void save(IndicatorConfig config) throws IOException {
      Path parent = this.path.toAbsolutePath().getParent();
      Files.createDirectories(parent);
      Path temporary = Files.createTempFile(parent, "cartindicator-", ".tmp");

      try {
         Files.writeString(temporary, GSON.toJson(config.sanitized()));

         try {
            Files.move(temporary, this.path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
         } catch (AtomicMoveNotSupportedException var8) {
            Files.move(temporary, this.path, StandardCopyOption.REPLACE_EXISTING);
         }
      } finally {
         Files.deleteIfExists(temporary);
      }
   }
}
