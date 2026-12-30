// Modified from Optimal Aim by Sootysplash (Apache-2.0): ported to Fabric 1.16.5.
package me.sootysplash.optaim;

import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.options.KeyBinding;
import net.minecraft.client.render.*;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.*;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL11;

public class Client implements ClientModInitializer {
    private static final double HALF = 0.12, MAX_DIST = 6.0;
    private boolean enabled = true;

    @Override
    public void onInitializeClient() {
        KeyBinding key = KeyBindingHelper.registerKeyBinding(
                new KeyBinding("Optimal Aim", GLFW.GLFW_KEY_F9, "Optimal Aim"));
        ClientTickEvents.END_CLIENT_TICK.register(c -> {
            while (key.wasPressed()) enabled = !enabled;
        });
        WorldRenderEvents.LAST.register(this::render);
    }

    private void render(WorldRenderContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!enabled || mc.player == null || mc.world == null || mc.currentScreen != null) return;

        float delta = ctx.tickDelta();
        Vec3d eye = mc.player.getCameraPosVec(delta);
        Box best = null;
        double bestAngle = Double.MAX_VALUE;

        for (Entity e : mc.world.getEntities()) {
            if (e == mc.player || !(e instanceof LivingEntity) || !e.isAlive() || e.isInvisible()
                    || !e.isAttackable() || e.hasPassenger(mc.player) || !mc.player.canSee(e)) continue;
            Box box = e.getBoundingBox().offset(
                    MathHelper.lerp((double) delta, e.lastRenderX, e.getX()) - e.getX(),
                    MathHelper.lerp((double) delta, e.lastRenderY, e.getY()) - e.getY(),
                    MathHelper.lerp((double) delta, e.lastRenderZ, e.getZ()) - e.getZ());
            Vec3d p = closest(box, eye);
            if (eye.distanceTo(p) > MAX_DIST) continue;
            float yaw = (float) Math.toDegrees(Math.atan2(p.z - eye.z, p.x - eye.x)) - 90f;
            double angle = Math.abs(MathHelper.wrapDegrees(yaw - mc.player.yaw));
            if (angle < bestAngle) {
                bestAngle = angle;
                best = box;
            }
        }
        if (best == null) return;

        Vec3d p = closest(best, eye);
        // cube kept inside the hitbox
        Box cube = new Box(
                Math.max(p.x - HALF, best.minX), Math.max(p.y - HALF, best.minY), Math.max(p.z - HALF, best.minZ),
                Math.min(p.x + HALF, best.maxX), Math.min(p.y + HALF, best.maxY), Math.min(p.z + HALF, best.maxZ));
        Vec3d cam = ctx.camera().getPos();
        draw(ctx.matrixStack().peek().getModel(), cube.offset(-cam.x, -cam.y, -cam.z));
    }

    private static Vec3d closest(Box b, Vec3d v) {
        return new Vec3d(MathHelper.clamp(v.x, b.minX, b.maxX),
                MathHelper.clamp(v.y, b.minY, b.maxY),
                MathHelper.clamp(v.z, b.minZ, b.maxZ));
    }

    private static void draw(Matrix4f m, Box b) {
        float x = (float) b.minX, y = (float) b.minY, z = (float) b.minZ;
        float X = (float) b.maxX, Y = (float) b.maxY, Z = (float) b.maxZ;
        float[][] v = {
                {x, y, z}, {X, y, z}, {X, y, Z}, {x, y, Z},
                {x, Y, z}, {x, Y, Z}, {X, Y, Z}, {X, Y, z},
                {x, y, z}, {x, Y, z}, {X, Y, z}, {X, y, z},
                {x, y, Z}, {X, y, Z}, {X, Y, Z}, {x, Y, Z},
                {x, y, z}, {x, y, Z}, {x, Y, Z}, {x, Y, z},
                {X, y, z}, {X, Y, z}, {X, Y, Z}, {X, y, Z}
        };
        RenderSystem.disableTexture();
        RenderSystem.disableDepthTest();
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        Tessellator t = Tessellator.getInstance();
        BufferBuilder buf = t.getBuffer();
        buf.begin(GL11.GL_QUADS, VertexFormats.POSITION_COLOR);
        for (float[] c : v) buf.vertex(m, c[0], c[1], c[2]).color(175, 35, 80, 107).next();
        t.draw();
        RenderSystem.disableBlend();
        RenderSystem.enableCull();
        RenderSystem.enableDepthTest();
        RenderSystem.enableTexture();
    }
}
