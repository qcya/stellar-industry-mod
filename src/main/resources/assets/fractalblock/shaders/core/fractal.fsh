#version 150
in vec3 localPosition;
flat in vec3 cameraLocal;
uniform float GameTime;
out vec4 fragColor;

// True eighth-power Mandelbulb distance estimation. More iterations retain
// finer self-similar structure instead of replacing it with periodic ridges.
float mandelbulb(vec3 p) {
    vec3 z = p;
    float derivative = 1.0;
    float radius = 0.0;
    for (int i = 0; i < 14; i++) {
        radius = length(z);
        if (radius > 2.0) break;
        float theta = acos(clamp(z.z / max(radius, .00001), -1.0, 1.0));
        float phi = atan(z.y, z.x);
        derivative = pow(radius, 7.0) * 8.0 * derivative + 1.0;
        float zr = pow(radius, 8.0);
        theta *= 8.0;
        phi *= 8.0;
        z = zr * vec3(sin(theta)*cos(phi), sin(theta)*sin(phi), cos(theta)) + p;
    }
    return .5 * log(max(radius, .00001)) * radius / max(derivative, .00001);
}

// Move the original fractal through a bounded, nonuniform rolling flow about
// the fixed X axis. Its distance from the centre is preserved by the base flow,
// so the detailed set cannot be replaced by a smooth enclosing sphere.
vec3 rollingCoordinates(vec3 p, float time) {
    float radial = length(p.yz);
    float distanceFromCenter = length(vec2(radial, p.x));
    float angle = atan(p.x, radial);
    float azimuth = atan(p.z, p.y);
    float irregular = .12 * sin(azimuth*3.0 + distanceFromCenter*5.0 + time*.37)
                    + .07 * sin(azimuth*5.0 - distanceFromCenter*8.0 - time*.23);
    float transported = angle + time*.5 + irregular;
    float radialSample = cos(transported) * distanceFromCenter;
    float axialSample = sin(transported) * distanceFromCenter;
    float twist = azimuth + .10 * sin(distanceFromCenter*4.0 + p.x*3.0 + time*.31);
    return vec3(radialSample*cos(twist), radialSample*sin(twist), axialSample);
}

float rollingDistance(vec3 p, float time, float footprint) {
    return mandelbulb(rollingCoordinates(p, time));
}

vec4 sampleVolume(vec3 surface, float time, float footprint, out vec3 hitPoint, out bool didHit) {
    vec3 rd = normalize(surface - cameraLocal);
    vec3 p = surface * 2.8 + rd * .003;
    float glow = 0.0;
    vec3 col = vec3(0.0);
    bool hit = false;
    for (int i = 0; i < 128; i++) {
        if (any(greaterThan(abs(p), vec3(1.4)))) break;
        float d = rollingDistance(p, time, footprint);
        glow += .004 / (.02 + abs(d));
        if (d < .001) {
            hit = true;
            vec3 q = rollingCoordinates(p, time);
            float k = float(i) / 128.0;
            col = .55 + .45 * cos(time*.16 + vec3(0,2,4) + k*4.0 + q.z*3.0);
            break;
        }
        p += rd * clamp(d * .45, .0015, .08);
    }
    col += glow * .016 * (.5 + .5 * cos(time * .4 + vec3(0,2,4)));
    hitPoint = p;
    didHit = hit;
    return vec4(col, hit ? 1.0 : clamp(glow * .015, 0.0, .45));
}

void main() {
    if (!gl_FrontFacing) discard;
    float time = GameTime * 1200.0;
    vec4 total = vec4(0.0);
    vec3 dx = dFdx(localPosition), dy = dFdy(localPosition);
    float footprint = max(length(dx), length(dy)) * 2.8;
    vec3 representative = vec3(0);
    bool haveHit = false;
    for (int x = 0; x < 4; x++) for (int y = 0; y < 4; y++) {
        vec2 offset = (vec2(float(x), float(y)) + .5) / 4.0 - .5;
        vec3 hitPoint;
        bool didHit;
        total += sampleVolume(localPosition + offset.x * dx + offset.y * dy,
                              time, footprint, hitPoint, didHit);
        if (didHit && !haveHit) { representative = hitPoint; haveHit = true; }
    }
    total /= 16.0;
    if (haveHit) {
        float eps = max(.0025, footprint * .3);
        vec3 p = representative;
        vec3 normal = normalize(vec3(
            rollingDistance(p + vec3(eps,0,0), time, footprint) - rollingDistance(p - vec3(eps,0,0), time, footprint),
            rollingDistance(p + vec3(0,eps,0), time, footprint) - rollingDistance(p - vec3(0,eps,0), time, footprint),
            rollingDistance(p + vec3(0,0,eps), time, footprint) - rollingDistance(p - vec3(0,0,eps), time, footprint)));
        vec3 light = normalize(vec3(.35, .75, .55));
        vec3 view = normalize(cameraLocal * 2.8 - p);
        float diffuse = .38 + .72 * max(dot(normal, light), 0.0);
        float specular = pow(max(dot(reflect(-light, normal), view), 0.0), 24.0) * .15;
        total.rgb = total.rgb * diffuse + specular * total.a;
    }
    if (total.a < .03) discard;
    fragColor = total;
}
