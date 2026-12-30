package net.conczin.immersive_furniture.client;

import com.google.common.collect.EvictingQueue;
import net.conczin.immersive_furniture.client.gui.FakeCamera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.core.particles.ParticleOptions;

import java.util.Collection;
import java.util.Iterator;
import java.util.Queue;

public class PreviewParticleEngine {
    private final Queue<SingleQuadParticle> particles = EvictingQueue.create(1024);

    public PreviewParticleEngine() {
    }

    public void add(Particle particle) {
        if (particle instanceof SingleQuadParticle quadParticle) {
            this.particles.add(quadParticle);
        }
    }

    public void addParticle(ParticleOptions particleData, double x, double y, double z, double xSpeed, double ySpeed, double zSpeed) {
        Particle particle = Minecraft.getInstance().particleEngine.createParticle(particleData, x, y, z, xSpeed, ySpeed, zSpeed);
        if (particle != null) {
            this.add(particle);
        }
    }

    public void tick() {
        tickParticleList(this.particles);
    }

    private void tickParticleList(Collection<? extends Particle> list) {
        if (!list.isEmpty()) {
            Iterator<? extends Particle> iterator = list.iterator();
            while (iterator.hasNext()) {
                Particle particle = iterator.next();
                particle.tick();
                if (!particle.isAlive()) {
                    iterator.remove();
                }
            }
        }
    }

    public void submitParticles(SubmitNodeCollector collector, float yaw, float pitch, float partialTicks) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null || particles.isEmpty()) {
            return;
        }

        FakeCamera camera = new FakeCamera();
        camera.setupPreview(minecraft.level, minecraft.player, yaw, pitch);

        QuadParticleRenderState renderState = new QuadParticleRenderState();
        for (SingleQuadParticle particle : particles) {
            particle.extract(renderState, camera, partialTicks);
        }
        if (!renderState.isEmpty()) {
            collector.submitQuadParticleGroup(renderState);
        }
    }
}
