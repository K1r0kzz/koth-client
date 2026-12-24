#version 330

#moj_import <kothgfx:xray.glsl>


uniform sampler2D Sampler0;

in vec2 texCoord0;
in vec3 world;
in vec3 normal;
flat in int body;
flat in int material;

out vec4 fragColor;

void main() {
    if (texture(Sampler0, texCoord0).a < 0.1) {
        discard;
    }
    float away = length(world);
    ivec2 px = ivec2(gl_FragCoord.xy);
#ifdef DEPTH
    if (away - xrayDistance(SceneDepthSampler, px) > xrayTolerance(away)) {
        discard;
    }
    fragColor = vec4(float(body + 1) / 255.0, 0.0, 0.0, 1.0);
#else
    if (away > xrayLimit(px) + xrayTolerance(away)) {
        discard;
    }
    float h = xrayHeight(body, world);
    vec2 appear = xrayAppear(body, h);
    if (appear.x <= 0.0 && appear.y <= 0.01) {
        discard;
    }
    float facing = abs(dot(normalize(normal), world / max(away, 1.0e-4)));
    float layer = (material == ARMOUR ? ARMOUR_LAYER : material == FABRIC ? FABRIC_LAYER : FILM_LAYER) / max(facing, 0.22);
    vec2 scan = xrayScan(body, h);
    float hurt = XRayBodies[body * 2 + 1].x;
    layer *= appear.x * (1.0 + 0.9 * (scan.x + scan.y)) * xrayBehind(px, body);
    float bright = (material == ARMOUR ? layer : 0.0) + 0.35 * hurt * appear.x;
    float light = 0.55 * scan.x * appear.x + 0.8 * appear.y;
    fragColor = vec4(exp(-light), material == ARMOUR ? 1.0 : exp(-layer), exp(-bright), 1.0);
#endif
}
