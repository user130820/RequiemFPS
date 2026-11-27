package dev.requiemfps;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.WeakHashMap;

import static dev.requiemfps.RequiemFPSClient.RequiemConfig;

/**
 * Cached, budgeted occlusion checks. Raycasts are spread across client ticks so
 * rendering a crowded scene does not cause one large burst of raycast work.
 */
public final class OcclusionCuller {
    private static final Map<Entity, CacheEntry> ENTITY_CACHE = new WeakHashMap<Entity, CacheEntry>();
    private static final Map<BlockEntity, CacheEntry> BLOCK_CACHE = new WeakHashMap<BlockEntity, CacheEntry>();
    private static final Deque<Entity> ENTITY_QUEUE = new ArrayDeque<Entity>();
    private static final Deque<BlockEntity> BLOCK_QUEUE = new ArrayDeque<BlockEntity>();

    private static World trackedWorld;
    private static long clientTick;
    private static boolean preferEntities = true;

    private OcclusionCuller() { }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(OcclusionCuller::tick);
    }

    public static boolean shouldCullEntity(Entity entity, double cameraX, double cameraY, double cameraZ) {
        if (!RequiemConfig.entityOcclusion || entity == null || entity instanceof PlayerEntity
                || entity.isRemoved() || entity.hasPassengers()) {
            return false;
        }

        double distanceSq = entity.squaredDistanceTo(cameraX, cameraY, cameraZ);
        double maxDistance = RequiemConfig.maxEntityDistance;
        if (maxDistance > 0.0 && distanceSq > maxDistance * maxDistance) {
            return true;
        }
        if (distanceSq < RequiemConfig.minOcclusionDistance * RequiemConfig.minOcclusionDistance) {
            return false;
        }

        CacheEntry entry = ENTITY_CACHE.get(entity);
        if (entry == null) {
            entry = new CacheEntry();
            ENTITY_CACHE.put(entity, entry);
            enqueueEntity(entity, entry, cameraX, cameraY, cameraZ);
            return false;
        }

        int refresh = entry.occluded ? RequiemConfig.hiddenRefreshTicks : RequiemConfig.visibleRefreshTicks;
        if (clientTick - entry.lastCheckedTick >= refresh) {
            enqueueEntity(entity, entry, cameraX, cameraY, cameraZ);
        }
        return entry.occluded;
    }

    public static boolean shouldCullBlockEntity(BlockEntity blockEntity) {
        if (!RequiemConfig.blockEntityOcclusion || blockEntity == null || blockEntity.isRemoved()) {
            return false;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null || client.player == null) return false;

        BlockPos pos = blockEntity.getPos();
        Vec3d center = new Vec3d(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
        Vec3d camera = client.gameRenderer.getCamera().getPos();
        double distanceSq = camera.squaredDistanceTo(center);

        double maxDistance = RequiemConfig.maxBlockEntityDistance;
        if (maxDistance > 0.0 && distanceSq > maxDistance * maxDistance) {
            return true;
        }
        if (distanceSq < RequiemConfig.minOcclusionDistance * RequiemConfig.minOcclusionDistance) {
            return false;
        }

        CacheEntry entry = BLOCK_CACHE.get(blockEntity);
        if (entry == null) {
            entry = new CacheEntry();
            BLOCK_CACHE.put(blockEntity, entry);
            enqueueBlockEntity(blockEntity, entry);
            return false;
        }

        int refresh = entry.occluded ? RequiemConfig.hiddenRefreshTicks : RequiemConfig.visibleRefreshTicks;
        if (clientTick - entry.lastCheckedTick >= refresh) {
            enqueueBlockEntity(blockEntity, entry);
        }
        return entry.occluded;
    }

    private static void tick(MinecraftClient client) {
        if (client.world == null || client.player == null) {
            clearCaches();
            trackedWorld = null;
            return;
        }
        if (trackedWorld != client.world) {
            clearCaches();
            trackedWorld = client.world;
        }
        clientTick++;

        Vec3d camera = client.gameRenderer.getCamera().getPos();
        int budget = RequiemConfig.checksPerTick;
        while (budget-- > 0 && (!ENTITY_QUEUE.isEmpty() || !BLOCK_QUEUE.isEmpty())) {
            boolean didEntity = false;
            if (preferEntities && !ENTITY_QUEUE.isEmpty()) {
                didEntity = processOneEntity(client.world, client.player, camera);
            } else if (!BLOCK_QUEUE.isEmpty()) {
                processOneBlockEntity(client.world, client.player, camera);
            } else if (!ENTITY_QUEUE.isEmpty()) {
                didEntity = processOneEntity(client.world, client.player, camera);
            }
            preferEntities = !preferEntities;
            if (!didEntity && ENTITY_QUEUE.isEmpty() && BLOCK_QUEUE.isEmpty()) break;
        }
    }

    private static boolean processOneEntity(World world, Entity viewer, Vec3d camera) {
        Entity entity = ENTITY_QUEUE.pollFirst();
        if (entity == null) return false;
        CacheEntry entry = ENTITY_CACHE.get(entity);
        if (entry == null) return false;
        entry.queued = false;
        if (entity.isRemoved()) {
            ENTITY_CACHE.remove(entity);
            return true;
        }
        entry.occluded = isEntityOccluded(world, entity, viewer, camera);
        entry.lastCheckedTick = clientTick;
        return true;
    }

    private static void processOneBlockEntity(World world, Entity viewer, Vec3d camera) {
        BlockEntity blockEntity = BLOCK_QUEUE.pollFirst();
        if (blockEntity == null) return;
        CacheEntry entry = BLOCK_CACHE.get(blockEntity);
        if (entry == null) return;
        entry.queued = false;
        if (blockEntity.isRemoved() || blockEntity.getWorld() != world) {
            BLOCK_CACHE.remove(blockEntity);
            return;
        }
        entry.occluded = isBlockEntityOccluded(world, blockEntity, viewer, camera);
        entry.lastCheckedTick = clientTick;
    }

    private static boolean isEntityOccluded(World world, Entity entity, Entity viewer, Vec3d camera) {
        Box box = entity.getVisibilityBoundingBox();
        double centerX = (box.minX + box.maxX) * 0.5;
        double centerZ = (box.minZ + box.maxZ) * 0.5;
        double centerY = (box.minY + box.maxY) * 0.5;

        Vec3d center = new Vec3d(centerX, centerY, centerZ);
        Vec3d top = new Vec3d(centerX, Math.max(box.minY + 0.05, box.maxY - 0.08), centerZ);
        Vec3d bottom = new Vec3d(centerX, Math.min(box.maxY - 0.05, box.minY + 0.08), centerZ);

        return blockedByOpaqueFullCube(world, camera, center, viewer, null)
                && blockedByOpaqueFullCube(world, camera, top, viewer, null)
                && blockedByOpaqueFullCube(world, camera, bottom, viewer, null);
    }

    private static boolean isBlockEntityOccluded(World world, BlockEntity blockEntity, Entity viewer, Vec3d camera) {
        BlockPos pos = blockEntity.getPos();
        Vec3d center = new Vec3d(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
        double dx = center.x - camera.x;
        double dy = center.y - camera.y;
        double dz = center.z - camera.z;
        double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (length < 1.1) return false;

        // Aim just in front of the block-entity's own block so its own collision
        // shape is never mistaken for an obstruction.
        Vec3d target = new Vec3d(
                center.x - dx / length * 0.95,
                center.y - dy / length * 0.95,
                center.z - dz / length * 0.95);
        return blockedByOpaqueFullCube(world, camera, target, viewer, pos);
    }

    private static boolean blockedByOpaqueFullCube(World world, Vec3d start, Vec3d end,
                                                     Entity viewer, BlockPos ignoredPos) {
        BlockHitResult hit = world.raycast(new RaycastContext(start, end,
                RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, viewer));
        if (hit.getType() != HitResult.Type.BLOCK) return false;
        BlockPos hitPos = hit.getBlockPos();
        if (ignoredPos != null && ignoredPos.equals(hitPos)) return false;
        BlockState state = world.getBlockState(hitPos);
        return state.isOpaqueFullCube(world, hitPos);
    }

    private static void enqueueEntity(Entity entity, CacheEntry entry,
                                      double cameraX, double cameraY, double cameraZ) {
        if (entry.queued || ENTITY_QUEUE.size() >= 4096) return;
        entry.cameraX = cameraX;
        entry.cameraY = cameraY;
        entry.cameraZ = cameraZ;
        entry.queued = true;
        ENTITY_QUEUE.addLast(entity);
    }

    private static void enqueueBlockEntity(BlockEntity blockEntity, CacheEntry entry) {
        if (entry.queued || BLOCK_QUEUE.size() >= 4096) return;
        entry.queued = true;
        BLOCK_QUEUE.addLast(blockEntity);
    }

    private static void clearCaches() {
        ENTITY_CACHE.clear();
        BLOCK_CACHE.clear();
        ENTITY_QUEUE.clear();
        BLOCK_QUEUE.clear();
    }

    private static final class CacheEntry {
        boolean occluded;
        boolean queued;
        long lastCheckedTick = Long.MIN_VALUE / 2;
        double cameraX;
        double cameraY;
        double cameraZ;
    }
}
