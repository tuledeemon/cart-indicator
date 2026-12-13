package com.skript.cartindicator;

import com.skript.cartindicator.mixin.ArrowAccessor;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.Direction.Plane;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.Gizmos.TemporaryCollection;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;

public final class CartIndicatorClient implements ClientModInitializer {
   private final ShotTracker<List<CartIndicatorClient.Prediction>> shots = new ShotTracker<>();
   private final Map<UUID, Integer> arrowSpawnTicks = new HashMap<>();
   private ClientLevel trackedLevel;
   private LocalPlayer trackedPlayer;
   private int tickNumber;
   private boolean wasDrawing;
   private List<CartIndicatorClient.Prediction> lastDrawnHits = List.of();

   public void onInitializeClient() {
      Settings.load();
      Controls.register();
      ClientTickEvents.END_CLIENT_TICK.register(this::tick);
   }

   private static boolean holdingBow(LocalPlayer player) {
      return player.getMainHandItem().getItem() instanceof BowItem || player.getOffhandItem().getItem() instanceof BowItem;
   }

   private static boolean hasPlacementItems(LocalPlayer player) {
      ItemStack offhand = player.getOffhandItem();
      boolean rails = !offhand.isEmpty() && offhand.is(ItemTags.RAILS);
      boolean cart = !offhand.isEmpty() && offhand.is(Items.TNT_MINECART);
      Inventory inventory = player.getInventory();

      for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
         ItemStack stack = inventory.getItem(slot);
         if (!stack.isEmpty()) {
            rails |= stack.is(ItemTags.RAILS);
            cart |= stack.is(Items.TNT_MINECART);
            if (rails && cart) {
               return true;
            }
         }
      }

      return rails && cart;
   }

   private void tick(Minecraft mc) {
      Controls.tick(mc);
      IndicatorConfig config = Settings.get();
      LocalPlayer player = mc.player;
      ClientLevel level = mc.level;
      if (level != this.trackedLevel || player != this.trackedPlayer) {
         this.shots.clear();
         this.arrowSpawnTicks.clear();
         this.wasDrawing = false;
         this.lastDrawnHits = List.of();
         this.trackedLevel = level;
         this.trackedPlayer = player;
         this.tickNumber = 0;
      }

      if (config.enabled && player != null && level != null && !player.isSpectator() && player.isAlive()) {
         if (!config.keepUntilLanding) {
            this.shots.clear();
         }

         this.tickNumber++;
         boolean drawing = player.isUsingItem() && player.getUseItem().getItem() instanceof BowItem;
         if (config.keepUntilLanding && this.wasDrawing && !drawing && !this.lastDrawnHits.isEmpty()) {
            this.shots.release(this.lastDrawnHits, this.tickNumber);
         }

         this.shots.update(this.tickNumber, this.observeArrows(level, player));
         this.wasDrawing = drawing;
         this.lastDrawnHits = List.of();
         List<CartIndicatorClient.Prediction> preview = List.of();
         if (holdingBow(player)
            && (!config.requireMaterials || hasPlacementItems(player))
            && (!player.isUsingItem() || drawing)
            && (drawing || this.shots.isEmpty())) {
            preview = currentPrediction(level, player, drawing, config);
            if (drawing) {
               this.lastDrawnHits = List.copyOf(preview);
            }
         }

         if (mc.gui.screen() == null && !mc.gui.hud.isHidden()) {
            TemporaryCollection ignored = mc.collectPerTickGizmos();

            try {
               for (List<CartIndicatorClient.Prediction> frozen : this.shots.highlights()) {
                  renderHighlights(frozen, true, config);
               }

               renderHighlights(preview, drawing, config);
            } catch (Throwable var11) {
               if (ignored != null) {
                  try {
                     ignored.close();
                  } catch (Throwable var10) {
                     var11.addSuppressed(var10);
                  }
               }

               throw var11;
            }

            if (ignored != null) {
               ignored.close();
            }
         }
      } else {
         this.shots.clear();
         this.wasDrawing = false;
         this.lastDrawnHits = List.of();
      }
   }

   private List<ShotTracker.Arrow> observeArrows(ClientLevel level, LocalPlayer player) {
      List<ShotTracker.Arrow> observations = new ArrayList<>();
      Set<UUID> present = new HashSet<>();

      for (Entity entity : level.entitiesForRendering()) {
         if (entity instanceof AbstractArrow arrow) {
            UUID id = arrow.getUUID();
            present.add(id);
            int spawnTick = this.arrowSpawnTicks.computeIfAbsent(id, ignored -> this.tickNumber);
            Entity owner = arrow.getOwner();
            boolean owned = owner != null && owner.getUUID().equals(player.getUUID());
            boolean finished = arrow.isRemoved() || !arrow.isAlive() || ((ArrowAccessor)arrow).cartindicator$isInGround();
            observations.add(new ShotTracker.Arrow(id, spawnTick, owned, finished));
         }
      }

      this.arrowSpawnTicks.keySet().retainAll(present);
      return observations;
   }

   private static List<CartIndicatorClient.Prediction> currentPrediction(ClientLevel level, LocalPlayer player, boolean drawing, IndicatorConfig config) {
      if (!drawing && config.idlePreview == IndicatorConfig.IdlePreview.OFF) {
         return List.of();
      } else {
         ItemStack bow = drawing
            ? player.getUseItem()
            : (player.getMainHandItem().getItem() instanceof BowItem ? player.getMainHandItem() : player.getOffhandItem());
         if (player.getProjectile(bow).isEmpty() && !player.hasInfiniteMaterials()) {
            return List.of();
         } else {
            int charge = drawing ? player.getTicksUsingItem() : (config.idlePreview == IndicatorConfig.IdlePreview.FULL ? 20 : 3);
            float power = Ballistics.power(charge);
            boolean flame = bow.getEnchantments()
               .entrySet()
               .stream()
               .anyMatch(entry -> ((Holder)entry.getKey()).is(Enchantments.FLAME) && entry.getIntValue() > 0);
            return power < 0.1F ? List.of() : predict(level, player, power, flame, config);
         }
      }
   }

   private static void renderHighlights(List<CartIndicatorClient.Prediction> hits, boolean charged, IndicatorConfig config) {
      for (CartIndicatorClient.Prediction hit : hits) {
         if (!config.explosiveOnly || hit.burning) {
            int color = !charged ? config.previewColor : (hit.burning ? config.explosiveColor : config.unlitColor);
            int alpha = Math.round(config.opacity * 255.0F / 100.0F);
            int fillAlpha = Math.round(config.fillOpacity * 255.0F / 100.0F);
            Gizmos.cuboid(
               new AABB(hit.candidate.support).inflate(0.003),
               GizmoStyle.strokeAndFill(color & 16777215 | alpha << 24, config.lineWidth, color & 16777215 | fillAlpha << 24)
            );
         }
      }
   }

   private static List<CartIndicatorClient.Candidate> findCandidates(
      ClientLevel level, LocalPlayer player, Vec3 start, Vec3 end, Map<BlockPos, CartIndicatorClient.Candidate> cache, IndicatorConfig config
   ) {
      List<CartIndicatorClient.Candidate> result = new ArrayList<>();
      Vec3 eye = player.getEyePosition();
      AABB scan = new AABB(start, end).inflate(1.0, 2.0, 1.0);
      if (scan.distanceToSqr(eye) > config.range * config.range) {
         return result;
      } else {
         double half = EntityTypes.TNT_MINECART.getWidth() / 2.0;
         double height = EntityTypes.TNT_MINECART.getHeight();

         for (BlockPos mutable : BlockPos.betweenClosed(
            BlockPos.containing(scan.minX, scan.minY, scan.minZ), BlockPos.containing(scan.maxX, scan.maxY, scan.maxZ)
         )) {
            BlockPos railPos = mutable.immutable();
            if (cache.containsKey(railPos)) {
               CartIndicatorClient.Candidate cached = cache.get(railPos);
               if (cached != null) {
                  result.add(cached);
               }
            } else {
               cache.put(railPos, null);
               if (!(eye.distanceToSqr(Vec3.atBottomCenterOf(railPos)) > (config.range + 0.1) * (config.range + 0.1))
                  && level.hasChunkAt(railPos)
                  && level.getWorldBorder().isWithinBounds(railPos)) {
                  BlockState state = level.getBlockState(railPos);
                  boolean existingRail = BaseRailBlock.isRail(state);
                  if ((!config.existingRailsOnly || existingRail)
                     && (existingRail || state.isAir() && Blocks.RAIL.defaultBlockState().canSurvive(level, railPos))) {
                     BlockPos support = railPos.below();
                     Vec3 target = Vec3.atBottomCenterOf(railPos).add(0.0, existingRail ? 0.1 : 0.001, 0.0);
                     if (!(eye.distanceToSqr(target) > config.range * config.range)) {
                        BlockHitResult sight = level.clip(new ClipContext(eye, target, Block.OUTLINE, Fluid.NONE, player));
                        if (sight.getType() == Type.MISS || sight.getBlockPos().equals(railPos) || sight.getBlockPos().equals(support)) {
                           double lift = 0.0;
                           if (existingRail && state.getBlock() instanceof BaseRailBlock rail && ((RailShape)state.getValue(rail.getShapeProperty())).isSlope()
                              )
                            {
                              lift = 0.5;
                           }

                           if (existingRail || !hasRaisedRail(level, railPos)) {
                              double x = railPos.getX() + 0.5;
                              double y = railPos.getY() + 0.0625 + lift;
                              double z = railPos.getZ() + 0.5;
                              AABB cart = new AABB(x - half, y, z - half, x + half, y + height, z + half);
                              if (level.noCollision(player, cart) && level.getEntities(player, cart, entity -> entity instanceof AbstractMinecart).isEmpty()) {
                                 CartIndicatorClient.Candidate candidate = new CartIndicatorClient.Candidate(support, cart);
                                 cache.put(railPos, candidate);
                                 result.add(candidate);
                              }
                           }
                        }
                     }
                  }
               }
            }
         }

         return result;
      }
   }

   private static boolean hasRaisedRail(ClientLevel level, BlockPos pos) {
      for (Direction direction : Plane.HORIZONTAL) {
         if (BaseRailBlock.isRail(level.getBlockState(pos.relative(direction).above()))) {
            return true;
         }
      }

      return false;
   }

   private static List<CartIndicatorClient.Prediction> predict(ClientLevel level, LocalPlayer player, float power, boolean flame, IndicatorConfig config) {
      List<CartIndicatorClient.Prediction> hits = new ArrayList<>();
      Map<BlockPos, CartIndicatorClient.Candidate> candidateCache = new HashMap<>();
      Set<BlockPos> found = new HashSet<>();
      Vec3 position = player.getEyePosition().add(0.0, -0.1F, 0.0);
      Vec3 movement = player.getKnownMovement();
      Vec3 velocity = player.getLookAngle().normalize().scale(power * 3.0F).add(movement.x, player.onGround() ? 0.0 : movement.y, movement.z);
      boolean burning = flame;

      for (int age = 0; age < 160 && level.hasChunkAt(BlockPos.containing(position)) && !(position.y < level.getMinY()); age++) {
         boolean waterAtStart = isWater(level, position);
         burning = burning && !waterAtStart && !level.isRainingAt(BlockPos.containing(position));
         Vec3 end = position.add(velocity);
         BlockHitResult blockHit = level.clipIncludingBorder(new ClipContext(position, end, Block.COLLIDER, Fluid.NONE, player));
         boolean stopped = blockHit.getType() != Type.MISS;
         if (stopped) {
            end = blockHit.getLocation();
         }

         double margin = Ballistics.margin(age);
         double nearest = position.distanceToSqr(end);

         for (Entity entity : level.getEntities(
            player,
            new AABB(position, end).inflate(1.0),
            entityx -> entityx.isPickable() && !entityx.isSpectator() && !entityx.isPassengerOfSameVehicle(player)
         )) {
            AABB box = entity.getBoundingBox().inflate(margin);
            Vec3 hit = box.contains(position) ? position : (Vec3)box.clip(position, end).orElse(null);
            if (hit != null && position.distanceToSqr(hit) < nearest) {
               nearest = position.distanceToSqr(hit);
               end = hit;
               stopped = true;
            }
         }

         for (CartIndicatorClient.Candidate candidate : findCandidates(level, player, position, end, candidateCache, config)) {
            if (!found.contains(candidate.support)) {
               AABB box = candidate.cart.inflate(margin);
               Vec3 impact = box.contains(position) ? position : (Vec3)box.clip(position, end).orElse(null);
               if (impact != null) {
                  boolean stillBurning = burning && drySegment(level, position, impact);
                  hits.add(new CartIndicatorClient.Prediction(candidate, stillBurning));
                  found.add(candidate.support);
               }
            }
         }

         if (stopped) {
            break;
         }

         burning = burning && drySegment(level, position, end);
         Ballistics.Velocity next = new Ballistics.Velocity(velocity.x, velocity.y, velocity.z).afterTick(waterAtStart, isWater(level, end));
         velocity = new Vec3(next.x(), next.y(), next.z());
         position = end;
      }

      return hits;
   }

   private static boolean isWater(ClientLevel level, Vec3 position) {
      BlockPos pos = BlockPos.containing(position);
      FluidState fluid = level.getFluidState(pos);
      return fluid.is(FluidTags.WATER) && position.y < pos.getY() + fluid.getHeight(level, pos);
   }

   private static boolean drySegment(ClientLevel level, Vec3 start, Vec3 end) {
      int steps = Math.max(1, (int)Math.ceil(start.distanceTo(end) * 8.0));

      for (int i = 0; i <= steps; i++) {
         Vec3 point = start.lerp(end, (double)i / steps);
         if (isWater(level, point) || level.isRainingAt(BlockPos.containing(point))) {
            return false;
         }
      }

      return true;
   }

   private record Candidate(BlockPos support, AABB cart) {
   }

   private record Prediction(CartIndicatorClient.Candidate candidate, boolean burning) {
   }
}
