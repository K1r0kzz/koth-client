#version 330

#moj_import <kothgfx:xray.glsl>
#moj_import <kothgfx:theme.glsl>


in vec2 uv;

out vec4 fragColor;

void main() {
    vec2 p = uv;
    vec3 top = prx_theme(vec3(0.07, 0.055, 0.15)), bottom = prx_theme(vec3(0.17, 0.13, 0.32));
    vec3 color = mix(bottom, top, smoothstep(0.0, 1.0, p.y));
    vec2 d = (p - vec2(0.5, 0.42)) * vec2(XRayScreen.x / XRayScreen.y, 1.0);
    color += XRaySecond.rgb * 0.16 * exp(-dot(d, d) / 0.09);
    float floorLine = 0.13;
    if (p.y < floorLine) {
        float f = p.y / floorLine;
        color = mix(prx_theme(vec3(0.05, 0.04, 0.1)), prx_theme(vec3(0.12, 0.095, 0.22)), f);
        color += XRayFirst.rgb * 0.05 * exp(-pow((p.x - 0.5) * 3.0, 2.0)) * f;
    }
    color += XRayFirst.rgb * 0.08 * exp(-pow((p.y - floorLine) / 0.004, 2.0));
    float dither = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    fragColor = vec4(color + (dither - 0.5) / 255.0, 1.0);
}
