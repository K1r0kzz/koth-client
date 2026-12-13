#version 330 core

uniform sampler2D texSampler;
uniform vec4 color;
uniform int quality;
uniform float radius;
uniform float fill;
uniform float lineWidth;
uniform float haloOpacity;
uniform float coreBoost;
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
    float centerVal = textureLod(texSampler, v_uv, 0.0).r;

    vec3 baseLin = toLinear(color.rgb);
    vec3 brightLin = min(vec3(1.65), baseLin * 1.85 + vec3(0.08));

    if (centerVal > 0.0) {
        float maxEdgeSearch = max(2.0, radius * 0.28);
        float edgeDist = maxEdgeSearch;
        const int edgeSamples = 16;
        const vec2 edgeRot = vec2(0.92387953, 0.38268343); // cos/sin(2*PI/16)
        vec2 dir = vec2(1.0, 0.0);
        for (int i = 0; i < edgeSamples; i++) {
            vec2 stepTex = dir * oneTexel;
            vec2 coord = v_uv;
            for (float d = 1.0; d <= maxEdgeSearch; d += 1.0) {
                if (d >= edgeDist) break;
                coord += stepTex;
                if (textureLod(texSampler, coord, 0.0).r < 0.5) {
                    edgeDist = d;
                    break;
                }
            }
            if (edgeDist <= 1.0) break;
            dir = vec2(dir.x * edgeRot.x - dir.y * edgeRot.y, dir.x * edgeRot.y + dir.y * edgeRot.x);
        }
        float edgeFactor = 1.0 - clamp(edgeDist / maxEdgeSearch, 0.0, 1.0);
        // Physical Schlick-style Fresnel rim inside silhouette
        float fresnelRim = smoothstep(0.0, 1.0, pow(edgeFactor, 0.62));
        vec3 bodyLin = mix(baseLin * 0.78, brightLin, fresnelRim);
        vec3 bodySrgb = toSRGB(bodyLin / (vec3(1.0) + max(bodyLin - vec3(0.85), vec3(0.0)) * 0.8));
        float bodyAlpha = clamp(fill + fresnelRim * 0.92, 0.0, 1.0);
        FragColor = vec4(bodySrgb, bodyAlpha);
        return;
    }

    float minDist = 1e9;
    float maxSearch = max(1.0, radius);

    // Coarse mip early-out skips empty background pixels at near-zero GPU cost
    float coarseLod = ceil(log2(maxSearch));
    vec2 off = maxSearch * 0.5 * oneTexel;
    float coarse = textureLod(texSampler, v_uv + vec2(-off.x, -off.y), coarseLod).r
                 + textureLod(texSampler, v_uv + vec2( off.x, -off.y), coarseLod).r
                 + textureLod(texSampler, v_uv + vec2(-off.x,  off.y), coarseLod).r
                 + textureLod(texSampler, v_uv + vec2( off.x,  off.y), coarseLod).r;
    if (coarse <= 0.0) { FragColor = vec4(0.0); return; }

    // Dense 24-angle short-range probe (d=1..4 texels) for razor-clean crisp inner contour
    const int SHORT_ANGLES = 24;
    const float SHORT_MAX = 4.0;
    const vec2 shortRot = vec2(0.96592583, 0.25881905);
    vec2 sDir = vec2(1.0, 0.0);
    for (int a = 0; a < SHORT_ANGLES; a++) {
        vec2 stepTex = sDir * oneTexel;
        vec2 coord = v_uv;
        for (float d = 1.0; d <= SHORT_MAX; d += 1.0) {
            if (d >= minDist) break;
            coord += stepTex;
            if (textureLod(texSampler, coord, 0.0).r > 0.0) {
                minDist = d;
                break;
            }
        }
        if (minDist <= 1.0) break;
        sDir = vec2(sDir.x * shortRot.x - sDir.y * shortRot.y, sDir.x * shortRot.y + sDir.y * shortRot.x);
    }

    int angleSteps = 6 + quality * 2;
    int distSteps = 3 + quality;
    float stepLen = maxSearch / float(distSteps);
    vec2 stepTex = stepLen * oneTexel;
    float stepAngle = 6.28318530718 / float(angleSteps);
    vec2 rot = vec2(cos(stepAngle), sin(stepAngle));
    vec2 dir = vec2(1.0, 0.0);

    for (int a = 0; a < angleSteps; a++) {
        vec2 stepVec = dir * stepTex;
        vec2 coord = v_uv;
        float dist = 0.0;
        for (int d = 1; d <= distSteps; d++) {
            coord += stepVec;
            dist += stepLen;
            if (dist >= minDist) break;
            if (textureLod(texSampler, coord, 0.0).r > 0.0) {
                minDist = min(minDist, dist);
                break;
            }
        }
        dir = vec2(dir.x * rot.x - dir.y * rot.y, dir.x * rot.y + dir.y * rot.x);
    }

    if (minDist >= 1e8) {
        FragColor = vec4(0.0);
        return;
    }

    float line = smoothstep(lineWidth + 1.05, max(0.0, lineWidth - 0.15), minDist);
    float normDist = clamp(minDist / max(1.0, radius), 0.0, 1.0);
    // Physically-smooth dual-lobe optical scattering bloom with smooth zero-derivative outer cutoff
    float outerCut = smoothstep(1.0, 0.72, normDist);
    float haloTight = exp(-normDist * 5.6) * 0.65;
    float haloWide = exp(-normDist * 2.25) * 0.56 * outerCut;
    float halo = (haloTight + haloWide) * haloOpacity;
    float combinedAlpha = clamp(max(line, halo), 0.0, 1.0);

    vec3 coreLin = mix(brightLin, vec3(1.15), clamp(coreBoost * line + 0.18 * line, 0.0, 1.0));
    vec3 haloLin = mix(baseLin, brightLin, clamp(haloTight * 0.80, 0.0, 1.0));
    vec3 finalLin = mix(haloLin, coreLin, line);
    vec3 finalSrgb = toSRGB(finalLin / (vec3(1.0) + max(finalLin - vec3(0.85), vec3(0.0)) * 0.85));
    finalSrgb = clamp(finalSrgb + (ign(gl_FragCoord.xy) - 0.5) / 255.0, 0.0, 1.0);

    FragColor = vec4(finalSrgb, combinedAlpha);
}
