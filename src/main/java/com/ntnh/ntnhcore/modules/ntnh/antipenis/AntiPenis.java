package com.ntnh.ntnhcore.modules.ntnh.antipenis;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.projectile.EntitySnowball;
import net.minecraft.util.DamageSource;
import net.minecraft.world.ChunkPosition;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.world.BlockEvent;

import com.ntnh.ntnhcore.modules.IModule;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLServerStartingEvent;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import cpw.mods.fml.relauncher.Side;

public class AntiPenis implements IModule {

    private static final DamageSource LIGHTNING = new DamageSource("ntnhcore.lightning").setDamageBypassesArmor()
        .setDamageIsAbsolute()
        .setDamageAllowedInCreativeMode();
    private final Map<World, Tracker> worlds = new WeakHashMap<>();
    /** Removal is final at launch. Builders who leave mid-flight are struck when they next appear in a world. */
    private final Set<UUID> owed = new HashSet<>();
    private final SimpleNetworkWrapper network = NetworkRegistry.INSTANCE.newSimpleChannel("ntnhcore:ap");

    public AntiPenis() {
        // Both sides need the codec even when only the server has detection enabled.
        network.registerMessage(FlightMessage.class, FlightMessage.class, 0, Side.CLIENT);
    }

    @Override
    public String getModuleId() {
        return "antipenis";
    }

    @Override
    public void preInit(FMLPreInitializationEvent event) {}

    @Override
    public void init(FMLInitializationEvent event) {
        MinecraftForge.EVENT_BUS.register(this);
        FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @Override
    public void postInit(FMLPostInitializationEvent event) {}

    @Override
    public void serverStarting(FMLServerStartingEvent event) {}

    private static class Tracker {

        final BuildHistory history = new BuildHistory();
        final Map<UUID, Flight> flights = new HashMap<>();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onPlace(BlockEvent.PlaceEvent event) {
        if (event.world.isRemote || !(event.player instanceof EntityPlayerMP) || event.player instanceof FakePlayer)
            return;
        ChunkPosition pos = new ChunkPosition(event.x, event.y, event.z);
        int state = event instanceof BlockEvent.MultiPlaceEvent ? -1 : stateAt(event.world, pos);
        Tracker tracker = worlds.computeIfAbsent(event.world, w -> new Tracker());
        tracker.history.place(pos, event.player.getEntityId(), state, event.world.getTotalWorldTime());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onBreak(BlockEvent.BreakEvent event) {
        if (event.world.isRemote) return;
        Tracker tracker = worlds.get(event.world);
        if (tracker != null) tracker.history.remove(new ChunkPosition(event.x, event.y, event.z));
    }

    private static int stateAt(World world, ChunkPosition pos) {
        int x = pos.chunkPosX, y = pos.chunkPosY, z = pos.chunkPosZ;
        if (!world.blockExists(x, y, z)) return -1;
        Block block = world.getBlock(x, y, z);
        int meta = world.getBlockMetadata(x, y, z);
        if (!block.renderAsNormalBlock() || block.getRenderType() != 0
            || block.hasTileEntity(meta)
            || block.getBlockHardness(world, x, y, z) < 0) return -1;
        return Block.getIdFromBlock(block) << 4 | meta;
    }

    private static boolean clear(World world, ChunkPosition pos) {
        int x = pos.chunkPosX, y = pos.chunkPosY, z = pos.chunkPosZ;
        return y >= world.getHeight() || world.blockExists(x, y, z) && world.getBlock(x, y, z)
            .isReplaceable(world, x, y, z);
    }

    @SubscribeEvent
    public void onTick(TickEvent.WorldTickEvent event) {
        if (event.side != Side.SERVER || event.phase != TickEvent.Phase.END) return;
        WorldServer world = (WorldServer) event.world;
        if (!owed.isEmpty()) {
            for (Object entity : world.playerEntities) {
                EntityPlayerMP player = (EntityPlayerMP) entity;
                if (player.isEntityAlive() && owed.remove(player.getUniqueID())) strike(player);
            }
        }
        Tracker tracker = worlds.get(event.world);
        if (tracker == null) return;

        tracker.flights.entrySet()
            .removeIf(entry -> {
                EntityPlayer target = world.func_152378_a(entry.getKey());
                if (target == null) {
                    owed.add(entry.getKey());
                    return true;
                }
                return !(target instanceof EntityPlayerMP) || !target.isEntityAlive()
                    || update(world, (EntityPlayerMP) target, entry.getValue());
            });

        tracker.history.verify(pos -> stateAt(world, pos));
        for (BuildHistory.Placement last : tracker.history.ready(world.getTotalWorldTime())) {
            Entity target = world.getEntityByID(last.owner);
            if (!(target instanceof EntityPlayerMP) || !target.isEntityAlive()) continue;
            if (tracker.flights.containsKey(target.getUniqueID())) continue;
            Shape shape = tracker.history.match(last, pos -> stateAt(world, pos), pos -> clear(world, pos));
            if (shape != null) launch(world, tracker, (EntityPlayerMP) target, shape, last.state);
        }
    }

    private void launch(WorldServer world, Tracker tracker, EntityPlayerMP player, Shape shape, int state) {
        for (int i = 0; i < Shape.WIDTH.length; i++) {
            ChunkPosition pos = shape.block(i);
            if (!world.canMineBlock(player, pos.chunkPosX, pos.chunkPosY, pos.chunkPosZ)) return;
        }
        for (int i = Shape.WIDTH.length - 1; i >= 0; i--) {
            ChunkPosition pos = shape.block(i);
            tracker.history.remove(pos);
            world.setBlockToAir(pos.chunkPosX, pos.chunkPosY, pos.chunkPosZ);
        }
        Flight flight = new Flight(shape);
        tracker.flights.put(player.getUniqueID(), flight);
        send(player, new FlightMessage(player.getEntityId(), shape, state));
        world.playSoundEffect(flight.x, flight.y, flight.z, "mob.enderdragon.wings", 1, 1.5F);
    }

    private void send(EntityPlayerMP player, FlightMessage message) {
        network.sendToAllAround(
            message,
            new NetworkRegistry.TargetPoint(player.dimension, player.posX, player.posY, player.posZ, 96));
    }

    private boolean update(WorldServer world, EntityPlayerMP player, Flight flight) {
        flight.tick(player.posX, player.posY + 1, player.posZ);
        if (flight.firing()) {
            double dx = player.posX - flight.x, dy = player.posY + 1 - flight.y, dz = player.posZ - flight.z;
            double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (length < 0.01) return false;
            double scale = Math.min(0.9, 2.55 / length);
            EntitySnowball ball = new EntitySnowball(
                world,
                flight.x + dx * scale,
                flight.y + dy * scale,
                flight.z + dz * scale);
            ball.setThrowableHeading(dx, dy, dz, 1.35F, 5);
            world.spawnEntityInWorld(ball);
            if (flight.age % 3 == 0) world.playSoundAtEntity(ball, "random.bow", 0.6F, 1.6F);
        }
        if (flight.age < Flight.STRIKE) return false;

        world.func_147487_a("fireworksSpark", flight.x, flight.y, flight.z, 40, 0.7, 0.7, 0.7, 0.12);
        strike(player);
        return true;
    }

    private void strike(EntityPlayerMP player) {
        send(player, new FlightMessage(player.getEntityId(), null, 0));
        // Infinity minus infinity in 1.7.10's absorption calculation produces NaN.
        player.attackEntityFrom(LIGHTNING, Float.MAX_VALUE);
    }
}
