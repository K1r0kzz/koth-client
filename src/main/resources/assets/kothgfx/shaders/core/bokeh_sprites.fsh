#version 330

#moj_import <kothgfx:bokeh_shape.glsl>
#moj_import <kothgfx:bokeh.glsl>


uniform sampler2D PrepSampler;
uniform sampler2D GatherSampler;

in vec2 local;
in vec3 light;
flat in float spriteCoc;
flat in vec2 spriteScreen;

out vec4 fragColor;

void main() {
    float radius = abs(spriteCoc);
    float d = bokehLensGauge(local, spriteScreen);
    vec3 edge = d / bokehFringe(BkLook.y, radius);
    float soft = BkScreen.z / radius + 0.05;
    vec3 cover = clamp((1.0 - edge) / soft + 0.5, 0.0, 1.0);
    float rim = 0.92 + 0.14 * smoothstep(0.65, 1.0, d);
    float visible = 1.0;
    if (spriteCoc > 0.0) {
        ivec2 at = ivec2(gl_FragCoord.xy);
        float here = bokehDecode(texelFetch(PrepSampler, at, 0).a);
        int reach = int(clamp(abs(here) / BkScreen.z * 0.5, 0.0, 3.0) + 0.5);
        ivec2 last = ivec2(BkGrid.xy) - 1;
        visible = 0.0;
        for (int i = 0; i < 5; i++) {
            ivec2 o = i == 0 ? ivec2(0) : i == 1 ? ivec2(reach, 0) : i == 2 ? ivec2(-reach, 0) : i == 3 ? ivec2(0, reach) : ivec2(0, -reach);
            ivec2 q = clamp(at + o, ivec2(0), last);
            float c = i == 0 ? here : bokehDecode(texelFetch(PrepSampler, q, 0).a);
            visible += smoothstep(0.2, 0.8, c / spriteCoc) * (1.0 - texelFetch(GatherSampler, q, 0).a);
        }
        visible *= 0.2;
    }
    vec3 colour = light * cover * rim * visible;
    fragColor = vec4(colour + (bokehNoise(gl_FragCoord.xy) - 0.5) / 255.0, 0.0);
}
