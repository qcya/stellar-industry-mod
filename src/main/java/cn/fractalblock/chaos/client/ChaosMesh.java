package cn.fractalblock.chaos.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.joml.Vector2f;
import org.joml.Vector3f;

/** Reads the positions and UVs of the two shipped, triangulated Chaos OBJ meshes. */
final class ChaosMesh {
    private final List<Face> faces;

    private ChaosMesh(List<Face> faces) {
        this.faces = List.copyOf(faces);
    }

    static ChaosMesh load(ResourceManager manager, ResourceLocation location) {
        var positions = new ArrayList<Vector3f>();
        var uvs = new ArrayList<Vector2f>();
        var faces = new ArrayList<Face>();
        try (var reader = manager.openAsReader(location)) {
            String line;
            while ((line = reader.readLine()) != null) {
                String[] fields = line.strip().split("\\s+");
                switch (fields[0]) {
                    case "v" -> positions.add(new Vector3f(Float.parseFloat(fields[1]),
                        Float.parseFloat(fields[2]), Float.parseFloat(fields[3])));
                    case "vt" -> uvs.add(new Vector2f(Float.parseFloat(fields[1]), 1 - Float.parseFloat(fields[2])));
                    case "f" -> {
                        if (fields.length != 4) throw new IllegalArgumentException("Expected an OBJ triangle");
                        faces.add(new Face(vertex(fields[1], positions, uvs), vertex(fields[2], positions, uvs),
                            vertex(fields[3], positions, uvs)));
                    }
                    default -> { }
                }
            }
            if (faces.isEmpty()) throw new IllegalArgumentException("Expected OBJ faces");
        } catch (IOException exception) {
            throw new UncheckedIOException("Unable to read " + location, exception);
        } catch (IllegalArgumentException | IndexOutOfBoundsException exception) {
            throw new IllegalArgumentException("Invalid Chaos Island mesh " + location, exception);
        }
        return new ChaosMesh(faces);
    }

    private static Vertex vertex(String token, List<Vector3f> positions, List<Vector2f> uvs) {
        String[] indices = token.split("/");
        return new Vertex(positions.get(Integer.parseInt(indices[0]) - 1),
            uvs.get(Integer.parseInt(indices[1]) - 1));
    }

    void render(PoseStack.Pose pose, VertexConsumer consumer, int light, int overlay, int color) {
        for (Face face : faces) {
            face.a.emit(pose, consumer, face.normal, light, overlay, color);
            face.b.emit(pose, consumer, face.normal, light, overlay, color);
            face.c.emit(pose, consumer, face.normal, light, overlay, color);
        }
    }

    private record Vertex(Vector3f position, Vector2f uv) {
        void emit(PoseStack.Pose pose, VertexConsumer consumer, Vector3f normal, int light, int overlay, int color) {
            consumer.addVertex(pose, position).setColor(color).setUv(uv.x, uv.y).setOverlay(overlay).setLight(light)
                .setNormal(pose, normal.x, normal.y, normal.z);
        }
    }

    private record Face(Vertex a, Vertex b, Vertex c, Vector3f normal) {
        private Face(Vertex a, Vertex b, Vertex c) {
            this(a, b, c, new Vector3f(b.position).sub(a.position)
                .cross(new Vector3f(c.position).sub(a.position)).normalize());
        }
    }
}
