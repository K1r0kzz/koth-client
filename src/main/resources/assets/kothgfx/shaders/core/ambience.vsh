#version 330

#moj_import <minecraft:fog.glsl>
#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>
#moj_import <kothgfx:ambience.glsl>


in vec4 Center;
in vec4 Shape;
in vec4 Orient;
in vec4 Color;
in vec4 Color2;

out vec2 vLocal;
flat out vec4 vBody;
flat out vec4 vGlow;
flat out vec4 vSize;
flat out vec4 vShape;
flat out float vFade;

vec3 rotate(vec4 q, vec3 v) {
    return v + 2.0 * cross(q.xyz, cross(q.xyz, v) + q.w * v);
}

void main() {
    int corner = gl_VertexID & 3;
    vec2 c = vec2(corner >= 2 ? 1.0 : -1.0, corner == 1 || corner == 2 ? 1.0 : -1.0);
    int shape = int(Shape.x + 0.5);

    vec4 view = ModelViewMat * vec4(Center.xyz, 1.0);
    float depth = max(-view.z, 0.05);
    float pxPerBlock = ProjMat[1][1] * AmbScreen.y * 0.5 / depth;
    float body = Center.w * pxPerBlock;
    float fog = total_fog_value(fog_spherical_distance(Center.xyz), fog_cylindrical_distance(Center.xyz), FogEnvironmentalStart,
        FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd);

    float focus = shape == ORB || shape == SPARKLE ? 4.5 : 2.8;
    float defocus = AmbLook.y * (1.0 - smoothstep(1.4, focus, depth));

    vBody = Color;
    vGlow = Color2;
    vShape = vec4(Shape.y, Shape.z, Shape.w, 0.0);

    if (shape == PETAL) {
        vec2 extent = vec2(Shape.w, 1.0) * Center.w * 1.3;
        vec3 world = Center.xyz + rotate(Orient, vec3(c * extent, 0.0));
        gl_Position = ProjMat * ModelViewMat * vec4(world, 1.0);
        vLocal = c * 1.3;
        vShape.w = abs(dot(rotate(Orient, vec3(0.0, 0.0, 1.0)), normalize(Center.xyz)));
        vSize = vec4(body, body, defocus, float(shape));
        vFade = (1.0 - fog) * smoothstep(0.6, 2.2, body);
        return;
    }

    float energy = 1.0;
    if (body < AmbScreen.z) {
        energy = (body / AmbScreen.z) * (body / AmbScreen.z);
        body = AmbScreen.z;
    }
    float bokeh = max(body * 1.35, defocus * AmbScreen.y * 0.024);
    vec2 offset = c * (max(max(ambienceReach(shape, body, Shape.w), bokeh), body) + 1.5);
    view.xy += offset / pxPerBlock;
    gl_Position = ProjMat * view;
    vLocal = offset;
    vSize = vec4(body, bokeh, defocus, float(shape));
    vFade = (1.0 - fog) * energy;
}
