package com.skript.cartindicator;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class ShotTracker<T> {
   private static final int SPAWN_WAIT_TICKS = 40;
   private final List<ShotTracker.Pending<T>> pending = new ArrayList<>();
   private final List<ShotTracker.Active<T>> active = new ArrayList<>();
   private final Set<UUID> claimed = new HashSet<>();

   public void release(T highlights, int tick) {
      this.pending.add(new ShotTracker.Pending<>(highlights, tick));
   }

   public void update(int tick, List<ShotTracker.Arrow> arrows) {
      Set<UUID> present = new HashSet<>();
      Set<UUID> flying = new HashSet<>();

      for (ShotTracker.Arrow arrow : arrows) {
         present.add(arrow.id);
         if (!arrow.finished) {
            flying.add(arrow.id);
         }
      }

      this.active.removeIf(shotx -> !flying.contains(shotx.arrow));
      this.claimed.retainAll(present);
      Iterator<ShotTracker.Pending<T>> iterator = this.pending.iterator();

      while (iterator.hasNext()) {
         ShotTracker.Pending<T> shot = iterator.next();
         ShotTracker.Arrow match = null;

         for (ShotTracker.Arrow arrowx : arrows) {
            if (arrowx.owned
               && arrowx.observedTick >= shot.releaseTick - 1
               && !this.claimed.contains(arrowx.id)
               && (match == null || arrowx.observedTick < match.observedTick)) {
               match = arrowx;
            }
         }

         if (match != null) {
            this.claimed.add(match.id);
            if (!match.finished) {
               this.active.add(new ShotTracker.Active<>(shot.highlights, match.id));
            }

            iterator.remove();
         } else if (tick - shot.releaseTick >= 40) {
            iterator.remove();
         }
      }
   }

   public List<T> highlights() {
      List<T> result = new ArrayList<>();

      for (ShotTracker.Pending<T> shot : this.pending) {
         result.add(shot.highlights);
      }

      for (ShotTracker.Active<T> shot : this.active) {
         result.add(shot.highlights);
      }

      return List.copyOf(result);
   }

   public boolean isEmpty() {
      return this.pending.isEmpty() && this.active.isEmpty();
   }

   public void clear() {
      this.pending.clear();
      this.active.clear();
      this.claimed.clear();
   }

   private record Active<T>(T highlights, UUID arrow) {
   }

   public record Arrow(UUID id, int observedTick, boolean owned, boolean finished) {
   }

   private record Pending<T>(T highlights, int releaseTick) {
   }
}
