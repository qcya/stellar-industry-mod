#version 150
in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
out vec3 localPosition;
flat out vec3 cameraLocal;
void main() {
    localPosition = Color.rgb - vec3(0.5);
    float z = (float(UV1.x & 65535) - 32768.0) / 64.0;
    cameraLocal = vec3(UV0, z);
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
}
