#version 330 core

uniform sampler2D texSampler;
uniform vec2 oneTexel;
uniform vec4 color;
uniform int quality;
uniform float radius;
uniform float fill;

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

    vec3 baseLin = toLinear(color.rgb);
    vec3 brightLin = min(vec3(1.60), baseLin * 1.75 + vec3(0.07));
    vec3 shadowLin = baseLin * 0.20;

    if (centerVal > 0.0) {
        float maxEdgeSearch = max(2.0, radius * 0.24);
        float edgeDist = maxEdgeSearch;
        const int edgeSamples = 12;
        const vec2 edgeRot = vec2(0.86602540, 0.50000000); // cos/sin(2*PI/12)
        vec2 dir = vec2(1.0, 0.0);
        for (int i = 0; i < edgeSamples; i++) {
            vec2 stepTex = dir * oneTexel;
            vec2 coord = v_uv;
            for (float d = 1.0; d <= maxEdgeSearch; d += 1.0) {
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
        float edgeFactor = pow(1.0 - clamp(edgeDist / maxEdgeSearch, 0.0, 1.0), 0.65);
        vec3 bodyLin = mix(baseLin * 0.85, brightLin, edgeFactor);
        vec3 bodySrgb = toSRGB(bodyLin / (vec3(1.0) + max(bodyLin - vec3(0.85), vec3(0.0)) * 0.8));
        float bodyAlpha = clamp(fill + edgeFactor * 0.88, 0.0, 1.0);
        FragColor = vec4(bodySrgb, bodyAlpha);
        return;
    }

    float brightGlow = 0.0;
    float shadowGlow = 0.0;
    float effRadius = radius * 0.68;
    float innerEnd = max(1.0, effRadius * 0.42);
    float shadowEnd = effRadius;

    int angleSteps = 6 + quality * 2;
    int distSteps = clamp(3 + quality, 4, 16);

    float stepAngle = 6.28318530718 / float(angleSteps);
    float cs = cos(stepAngle);
    float sn = sin(stepAngle);
    vec2 dir = vec2(1.0, 0.0);

    float dists[16];
    float brightW[16];
    float shadowW[16];
    for (int d = 1; d <= distSteps; d++) {
        float dist = shadowEnd * (float(d) / float(distSteps));
        dists[d - 1] = dist;
        if (dist <= innerEnd) {
            brightW[d - 1] = exp(-pow(dist / innerEnd, 1.45) * 1.85);
            shadowW[d - 1] = 0.0;
        } else {
            brightW[d - 1] = 0.0;
            float f = clamp((dist - innerEnd) / max(0.001, shadowEnd - innerEnd), 0.0, 1.0);
            shadowW[d - 1] = exp(-f * f * 3.2) * (1.0 - f);
        }
    }

    for (int a = 0; a < angleSteps; a++) {
        vec2 dirTexel = dir * oneTexel;
        for (int d = 0; d < distSteps; d++) {
            float t = texture(texSampler, v_uv + dirTexel * dists[d]).r;
            if (t > 0.0) {
                brightGlow += brightW[d];
                shadowGlow += shadowW[d];
            }
        }
        dir = vec2(dir.x * cs - dir.y * sn, dir.x * sn + dir.y * cs);
    }

    int totalSamples = angleSteps * distSteps;
    brightGlow = clamp(brightGlow / float(totalSamples) * 13.5, 0.0, 1.0);
    shadowGlow = clamp(shadowGlow / float(totalSamples) * 9.5, 0.0, 1.0);

    if (brightGlow > 0.001 || shadowGlow > 0.001) {
        vec3 outLin = mix(shadowLin, brightLin, brightGlow);
        vec3 outSrgb = toSRGB(outLin / (vec3(1.0) + max(outLin - vec3(0.85), vec3(0.0)) * 0.8));
        outSrgb = clamp(outSrgb + (ign(gl_FragCoord.xy) - 0.5) / 255.0, 0.0, 1.0);
        float outA = clamp(max(brightGlow, shadowGlow * 0.72), 0.0, 1.0);
        FragColor = vec4(outSrgb, outA);
        return;
    }

    discard;
}
