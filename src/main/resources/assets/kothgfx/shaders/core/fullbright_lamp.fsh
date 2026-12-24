#version 330

#moj_import <minecraft:fog.glsl>
#moj_import <kothgfx:fullbright.glsl>
#moj_import <kothgfx:fullbright_lamps.glsl>
#moj_import <kothgfx:fullbright_field.glsl>


uniform sampler2D AtlasSampler;

in vec3 world;
in vec3 normal;
in vec2 uv;
in vec4 tint;
flat in int lamp;

out vec4 fragColor;

void main() {
    vec4 b = LampData[lamp * 4 + 1];
    vec4 c = LampData[lamp * 4 + 2];
    int kind = int(tint.a * 255.0 + 0.5);
    vec3 n = normalize(normal);
    if (!gl_FrontFacing) {
        n = -n;
    }
    float shade = n.x * n.x * 0.6 + n.z * n.z * 0.8 + n.y * n.y * (n.y > 0.0 ? 1.0 : 0.5);
    vec3 ambient = texture(LightSampler, (c.xy * 15.0 + 0.5) / 16.0).rgb;
    vec2 lamps;
    vec3 current;
    fb_light(world + n * 0.35, lamps, current);
    vec3 around = (FbStreet.rgb * lamps.x + FbCave.rgb * lamps.y) * FbStreet.w;
    vec3 own = b.w > 0.5 ? FbCave.rgb : FbStreet.rgb;
    float glow = clamp(b.z, 0.0, 1.2);

    vec3 colour;
    if (kind == 255) {
        vec3 off = tint.rgb * (ambient * shade + around) * 0.55;
        vec3 on = mix(vec3(1.0), own, 0.3) * (0.9 + 0.1 * shade);
        colour = mix(off, on, clamp(glow, 0.0, 1.0));
    } else if (kind == 64 || kind == 128) {
        vec4 tex = texture(AtlasSampler, uv);
        if (tex.a < 0.1) {
            discard;
        }
        vec3 lit = tex.rgb * (ambient + around) * shade;
        if (kind == 128) {
            float flame = smoothstep(0.5, 0.85, max(tex.r, max(tex.g, tex.b)));
            colour = mix(lit, tex.rgb * 1.12, clamp(glow, 0.0, 1.0) * mix(0.5, 1.0, flame));
        } else {
            colour = lit + tex.rgb * own * 0.3 * glow;
        }
    } else {
        float self = uv.x;
        colour = tint.rgb * ((ambient + around) * shade + own * self * glow * 1.7);
    }
    float fog = total_fog_value(fog_spherical_distance(world), fog_cylindrical_distance(world), FogEnvironmentalStart, FogEnvironmentalEnd,
        FogRenderDistanceStart, FogRenderDistanceEnd);
    fragColor = vec4(mix(min(colour, vec3(1.0)), FogColor.rgb, fog * FogColor.a), 1.0);
}
