#version 330 core

uniform sampler2D texSampler;
uniform vec4 color;
uniform float opacity;
uniform float rimWidth;
uniform vec2 oneTexel;

in vec2 v_uv;

layout (location=0) out vec4 FragColor;

vec3 toLinear(vec3 srgb) {
    return pow(max(srgb, vec3(0.0)), vec3(2.2));
}

vec3 toSRGB(vec3 lin) {
    return pow(max(lin, vec3(0.0)), vec3(1.0 / 2.2));
}

float ign(vec2 p) {
    return fract(52.9829189 * fract(dot(p, vec2(0.06711056, 0.00583715))));
}

void main()
{
    float centerVal = texture(texSampler, v_uv).r;

    if (centerVal > 0.0) {
        if (rimWidth <= 0.0) {
            FragColor = vec4(color.rgb, opacity);
            return;
        }

        float maxEdgeSearch = max(1.0, rimWidth);
        float edgeDist = maxEdgeSearch;
        const int edgeSamples = 16;
        const vec2 edgeRot = vec2(0.92387953, 0.38268343); // cos/sin(2*PI/16)
        vec2 dir = vec2(1.0, 0.0);
        for (int i = 0; i < edgeSamples; i++) {
            vec2 stepTex = dir * oneTexel;
            vec2 coord = v_uv;
            for (float d = 1.0; d < maxEdgeSearch; d += 1.0) {
                if (d >= edgeDist) break;
                coord += stepTex;
                if (texture(texSampler, coord).r < 0.5) {
                    edgeDist = d;
                    break;
                }
            }
            if (edgeDist <= 1.0) break;
            dir = vec2(dir.x * edgeRot.x - dir.y * edgeRot.y, dir.x * edgeRot.y + dir.y * edgeRot.x);
        }

        // Physical Beer-Lambert crystal glass translucency + Schlick Fresnel rim in linear light space
        float normEdge = clamp(edgeDist / maxEdgeSearch, 0.0, 1.0);
        float rimFactor = 1.0 - normEdge;
        float fresnel = 0.06 + 0.94 * pow(rimFactor, 2.2);
        float innerGlass = smoothstep(0.0, 1.0, normEdge);

        vec3 baseLin = toLinear(color.rgb);
        // Subtle vertical depth sheen (cooler top catchlight, deeper translucent lower body)
        float vertSheen = 0.88 + 0.24 * v_uv.y;
        vec3 deepCore = baseLin * (0.48 + 0.18 * (1.0 - innerGlass)) * vertSheen;
        vec3 brightRim = min(vec3(1.6), baseLin * 1.65 + vec3(0.18));

        vec3 bodyLin = mix(deepCore, brightRim, fresnel);
        vec3 bodySrgb = toSRGB(bodyLin / (vec3(1.0) + max(bodyLin - vec3(0.85), vec3(0.0)) * 0.85));
        bodySrgb = clamp(bodySrgb + (ign(gl_FragCoord.xy) - 0.5) / 255.0, 0.0, 1.0);

        float bodyAlpha = clamp(opacity * (0.50 + 0.62 * fresnel), 0.0, 1.0);
        FragColor = vec4(bodySrgb, bodyAlpha);
        return;
    }

    discard;
}
