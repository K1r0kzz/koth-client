#version 330 core

uniform sampler2D texSampler;
uniform int quality;
uniform float radius;
uniform float fill;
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
    if (textureLod(texSampler, v_uv, 4.0).a <= 0.0) {
        FragColor = vec4(0.0);
        return;
    }

    vec4 center = texture(texSampler, v_uv);

    if (center.a > 0.0) {
        float maxEdgeSearch = max(2.0, radius * 0.25);
        float edgeDist = maxEdgeSearch;
        const int edgeSamples = 16;
        const vec2 edgeRot = vec2(0.92387953, 0.38268343);
        vec2 dir = vec2(1.0, 0.0);
        for (int i = 0; i < edgeSamples; i++) {
            vec2 stepTex = dir * oneTexel;
            vec2 coord = v_uv;
            for (float d = 1.0; d <= maxEdgeSearch; d += 1.0) {
                if (d >= edgeDist) break;
                coord += stepTex;
                if (texture(texSampler, coord).a < 0.5) {
                    edgeDist = d;
                    break;
                }
            }
            if (edgeDist <= 1.0) break;
            dir = vec2(dir.x * edgeRot.x - dir.y * edgeRot.y, dir.x * edgeRot.y + dir.y * edgeRot.x);
        }
        float edgeFactor = smoothstep(0.0, 1.0, sqrt(max(0.0, 1.0 - edgeDist / maxEdgeSearch)));
        vec3 baseLin = toLinear(center.rgb);
        vec3 brightLin = min(vec3(1.65), baseLin * 1.80 + vec3(0.10));
        vec3 bodyLin = mix(baseLin * 0.80, brightLin, edgeFactor);
        vec3 bodySrgb = toSRGB(bodyLin / (vec3(1.0) + max(bodyLin - vec3(0.85), vec3(0.0)) * 0.8));
        float bodyAlpha = clamp(fill + edgeFactor * 0.90, 0.0, 1.0);
        FragColor = vec4(bodySrgb, bodyAlpha);
        return;
    }

    vec3 brightAccum = vec3(0.0);
    vec3 shadowAccum = vec3(0.0);
    float brightWeight = 0.0;
    float shadowWeight = 0.0;

    float effRadius = radius * 0.68;
    float innerEnd = max(1.0, effRadius * 0.42);
    float shadowEnd = effRadius;

    int angleSteps = 6 + quality * 2;
    int distSteps = clamp(3 + quality, 4, 7);

    float sampleDist[8];
    float bw[8];
    float sw[8];
    for (int d = 1; d <= distSteps; d++) {
        float dist = shadowEnd * float(d) / float(distSteps);
        sampleDist[d] = dist;
        bool inner = dist <= innerEnd;
        float bx = clamp(dist / innerEnd, 0.0, 1.0);
        bw[d] = inner ? exp(-bx * bx * 2.2) : 0.0;
        float sx = clamp((dist - innerEnd) / max(0.001, shadowEnd - innerEnd), 0.0, 1.0);
        sw[d] = inner ? 0.0 : exp(-sx * sx * 3.0) * (1.0 - sx);
    }

    float stepAngle = 6.28318530718 / float(angleSteps);
    vec2 rot = vec2(cos(stepAngle), sin(stepAngle));
    vec2 dir = vec2(1.0, 0.0);
    for (int a = 0; a < angleSteps; a++) {
        for (int d = 1; d <= distSteps; d++) {
            vec4 t = texture(texSampler, v_uv + dir * sampleDist[d] * oneTexel);
            if (t.a > 0.0) {
                vec3 tLin = toLinear(t.rgb);
                brightAccum += tLin * bw[d];
                brightWeight += bw[d];
                shadowAccum += tLin * sw[d];
                shadowWeight += sw[d];
            }
        }
        dir = vec2(dir.x * rot.x - dir.y * rot.y, dir.x * rot.y + dir.y * rot.x);
    }

    int totalSamples = angleSteps * distSteps;
    float bAlpha = clamp(brightWeight / float(totalSamples) * 14.0, 0.0, 1.0);
    float sAlpha = clamp(shadowWeight / float(totalSamples) * 14.5, 0.0, 1.0);

    if (bAlpha > 0.001 || sAlpha > 0.001) {
        vec3 brightLin = brightWeight > 0.0001 ? brightAccum / brightWeight : vec3(0.0);
        brightLin = min(vec3(1.60), brightLin * 1.72 + vec3(0.08));
        vec3 shadowLin = shadowWeight > 0.0001 ? (shadowAccum / shadowWeight) * 0.20 : vec3(0.0);

        vec3 outLin = mix(shadowLin, brightLin, bAlpha);
        vec3 outSrgb = toSRGB(outLin / (vec3(1.0) + max(outLin - vec3(0.85), vec3(0.0)) * 0.8));
        outSrgb = clamp(outSrgb + (ign(gl_FragCoord.xy) - 0.5) / 255.0, 0.0, 1.0);
        float outA = clamp(max(bAlpha, sAlpha * 0.72), 0.0, 1.0);
        FragColor = vec4(outSrgb, outA);
        return;
    }

    FragColor = vec4(0.0);
}
