package dev.nooktech.gametest;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import dev.nooktech.client.WireRenderer;

/**
 * What {@link WireRenderer#cord} hands its buffer for a strand: each vertex as {x, y, z, nx, ny, nz, u, v, light}, in
 * the order drawn (DrawCostTests' cordDrawn). Kept out of DrawCostTests: a class there that is a VertexConsumer had
 * the verifier load VertexConsumer as DrawCostTests was registered, and on a dedicated server - the agent's test server,
 * where the game's client classes are not there to load - the add-on failed to start (2026-12-06). This class is only
 * loaded when the test runs.
 */
final class CordDrawn {
    static List<float[]> of(WireRenderer.Strand strand) {
        Recorded drawn = new Recorded();
        WireRenderer.cord(new PoseStack().last(), drawn, strand);
        return drawn.vertices;
    }

    /** What a cord's drawing hands its buffer: each vertex's place, normal, texture's u and v, and light. */
    private static final class Recorded implements VertexConsumer {
        final List<float[]> vertices = new ArrayList<>();
        private float[] last = new float[9];

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            this.last = new float[] {x, y, z, 0, 0, 0, 0, 0, 0};
            this.vertices.add(this.last);
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            return this;
        }

        @Override
        public VertexConsumer setColor(int color) {
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            this.last[6] = u;
            this.last[7] = v;
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            this.last[8] = u | v << 16;
            return this;
        }

        @Override
        public VertexConsumer setUv3(float u, float v) {
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            this.last[3] = x;
            this.last[4] = y;
            this.last[5] = z;
            return this;
        }

        @Override
        public VertexConsumer setLineWidth(float width) {
            return this;
        }
    }

    private CordDrawn() {}
}
