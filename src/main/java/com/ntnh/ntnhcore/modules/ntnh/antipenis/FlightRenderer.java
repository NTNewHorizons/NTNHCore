package com.ntnh.ntnhcore.modules.ntnh.antipenis;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.entity.Entity;
import net.minecraft.entity.effect.EntityLightningBolt;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.WorldEvent;

import org.lwjgl.opengl.GL11;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public class FlightRenderer {

    private static final Map<Integer, Animation> active = new HashMap<>();
    private final RenderBlocks blocks = new RenderBlocks();

    private static class Animation {

        final Flight flight;
        final int state;
        final float initialYaw;

        Animation(FlightMessage message) {
            flight = new Flight(message.shape);
            state = message.state;
            initialYaw = message.shape.alongZ ? -90 : 0;
        }
    }

    public static void register() {
        FlightRenderer renderer = new FlightRenderer();
        MinecraftForge.EVENT_BUS.register(renderer);
        FMLCommonHandler.instance()
            .bus()
            .register(renderer);
    }

    static void receive(FlightMessage message) {
        Minecraft mc = Minecraft.getMinecraft();
        mc.func_152344_a(() -> {
            World world = mc.theWorld;
            if (world == null) return;
            if (message.shape != null) {
                active.put(message.target, new Animation(message));
                return;
            }
            active.remove(message.target);
            Entity player = world.getEntityByID(message.target);
            if (player != null) {
                // A server-side vanilla bolt would also light fires and hit bystanders.
                world.addWeatherEffect(
                    new EntityLightningBolt(world, player.posX, player.boundingBox.minY, player.posZ));
            }
        });
    }

    @SubscribeEvent
    public void onUnload(WorldEvent.Unload event) {
        if (event.world.isRemote) active.clear();
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || active.isEmpty()) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld == null || mc.isGamePaused()) return;
        active.entrySet()
            .removeIf(entry -> {
                Entity player = mc.theWorld.getEntityByID(entry.getKey());
                Flight flight = entry.getValue().flight;
                if (player == null || !player.isEntityAlive() || flight.age > Flight.STRIKE + 20) return true;
                flight.tick(player.posX, player.boundingBox.minY + 1, player.posZ);
                return false;
            });
    }

    @SubscribeEvent
    public void render(RenderWorldLastEvent event) {
        if (active.isEmpty()) return;
        Minecraft mc = Minecraft.getMinecraft();
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_LIGHTING_BIT | GL11.GL_CURRENT_BIT | GL11.GL_TEXTURE_BIT);
        try {
            RenderHelper.enableStandardItemLighting();
            mc.getTextureManager()
                .bindTexture(TextureMap.locationBlocksTexture);
            for (Map.Entry<Integer, Animation> entry : active.entrySet()) {
                Entity target = mc.theWorld.getEntityByID(entry.getKey());
                if (target != null) renderFlight(entry.getValue(), target, event.partialTicks);
            }
        } finally {
            GL11.glPopAttrib();
        }
    }

    private void renderFlight(Animation animation, Entity target, float partial) {
        Flight f = animation.flight;
        double x = f.prevX + (f.x - f.prevX) * partial;
        double y = f.prevY + (f.y - f.prevY) * partial;
        double z = f.prevZ + (f.z - f.prevZ) * partial;
        double dx = target.posX - x, dy = target.boundingBox.minY + 1 - y, dz = target.posZ - z;
        float age = Math.max(0, f.age - 1 + partial);
        float yaw = (float) Math.toDegrees(Math.atan2(dx, dz));
        float pitch = (float) Math.toDegrees(Math.atan2(Math.sqrt(dx * dx + dz * dz), dy));
        float turn = Math.min(1, age / 8);
        float aim = MathHelper.clamp_float((age - 8) / (Flight.AIM - 8), 0, 1);

        GL11.glPushMatrix();
        try {
            GL11.glTranslated(x - RenderManager.renderPosX, y - RenderManager.renderPosY, z - RenderManager.renderPosZ);
            GL11.glRotatef(
                animation.initialYaw + MathHelper.wrapAngleTo180_float(yaw - animation.initialYaw) * turn,
                0,
                1,
                0);
            GL11.glRotatef(180 * turn + (pitch - 180) * aim, 1, 0, 0);
            for (int i = 0; i < Shape.WIDTH.length; i++) {
                int state = animation.state;
                GL11.glPushMatrix();
                try {
                    GL11.glTranslatef(Shape.WIDTH[i], Shape.HEIGHT[i], 0);
                    blocks.renderBlockAsItem(Block.getBlockById(state >>> 4), state & 15, 1);
                } finally {
                    GL11.glPopMatrix();
                }
            }
        } finally {
            GL11.glPopMatrix();
        }
    }
}
