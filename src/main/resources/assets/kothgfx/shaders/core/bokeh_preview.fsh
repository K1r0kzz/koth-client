#version 330

#moj_import <kothgfx:bokeh_shape.glsl>
#moj_import <kothgfx:theme.glsl>


layout(std140) uniform KothBokehPreview {
    vec4 PvTile;
    vec4 PvLook;
    vec4 PvDiscs[16];
    vec4 PvColours[16];
};

out vec4 fragColor;

void main() {
    vec2 size = PvTile.xy;
    vec2 uv = gl_FragCoord.xy / size;
    int shape = int(PvTile.z);
    vec3 colour = mix(prx_theme(vec3(0.035, 0.028, 0.07)), prx_theme(vec3(0.11, 0.075, 0.2)), uv.y);
    vec2 low = (uv - vec2(0.5, 0.18)) * vec2(1.2, 2.2);
    float glow = exp(-dot(low, low) * 2.0);
    colour += prx_theme(vec3(0.16, 0.09, 0.26)) * glow * (0.55 + 0.45 * PvTile.w);
    int count = int(PvLook.w);
    for (int i = 0; i < 16; i++) {
        if (i >= count) {
            break;
        }
        vec4 disc = PvDiscs[i];
        vec2 local = (gl_FragCoord.xy - disc.xy * size) / disc.z;
        float d = max(bokehGauge(local, shape), bokehCatsEye(local, disc.xy, size.x / size.y, PvLook.z));
        vec3 edge = d / bokehFringe(PvLook.x, disc.z);
        vec3 cover = clamp((1.0 - edge) / (1.0 / disc.z + 0.05) + 0.5, 0.0, 1.0);
        float rim = 0.92 + 0.14 * smoothstep(0.65, 1.0, d);
        colour += PvColours[i].rgb * disc.w * (0.45 + 0.75 * PvLook.y) * cover * rim;
    }
    fragColor = vec4(colour, 1.0);
}
