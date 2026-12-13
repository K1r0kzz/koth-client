#version 330 core

in vec3 v_fragPos;
in vec3 v_normal;
in vec4 v_color;
in vec2 v_uv;

layout (location=0) out vec4 FragColor;

uniform sampler2D diffuseMap;
uniform sampler2D specularMap;
uniform sampler2D normalMap;
uniform sampler2D opacityMap;

uniform bool hasDiffuseMap;
uniform bool hasSpecularMap;
uniform bool hasNormalMap;
uniform bool hasOpacityMap;

uniform vec3 materialDiffuse;
uniform vec3 materialSpecular;
uniform vec3 materialAmbient;
uniform float materialShininess;
uniform float materialOpacity;

uniform vec3 lightDir;
uniform vec3 lightColor;
uniform vec3 ambientLight;
uniform vec3 viewPos;

const float PI = 3.14159265359;
const float GAMMA = 2.2;
const float INV_GAMMA = 1.0 / GAMMA;

vec3 toLinear(vec3 srgb) {
    return pow(max(srgb, vec3(0.0)), vec3(GAMMA));
}

vec3 toSRGB(vec3 linear) {
    return pow(max(linear, vec3(0.0)), vec3(INV_GAMMA));
}

// ACES Filmic Tone Mapping curve (Narkowicz fit)
vec3 acesToneMap(vec3 x) {
    const float a = 2.51;
    const float b = 0.03;
    const float c = 2.43;
    const float d = 0.59;
    const float e = 0.14;
    return clamp((x * (a * x + b)) / (x * (c * x + d) + e), 0.0, 1.0);
}

float ign(vec2 p) {
    return fract(52.9829189 * fract(dot(p, vec2(0.06711056, 0.00583715))));
}

// Energy-conserving Cook-Torrance PBR microfacet BRDF
float distributionGGX(float ndoth, float roughness) {
    float a = roughness * roughness;
    float a2 = a * a;
    float denom = ndoth * ndoth * (a2 - 1.0) + 1.0;
    return a2 / (PI * denom * denom + 1e-5);
}

float geometrySmithGGX(float ndotv, float ndotl, float roughness) {
    float r = roughness + 1.0;
    float k = (r * r) * 0.125;
    float gv = ndotv / (ndotv * (1.0 - k) + k);
    float gl = ndotl / (ndotl * (1.0 - k) + k);
    return gv * gl;
}

vec3 fresnelSchlick(float cosTheta, vec3 F0) {
    return F0 + (1.0 - F0) * pow(clamp(1.0 - cosTheta, 0.0, 1.0), 5.0);
}

void main()
{
    vec4 diffuseColor;
    if (hasDiffuseMap) {
        diffuseColor = texture(diffuseMap, v_uv);
        diffuseColor.rgb = toLinear(diffuseColor.rgb);
    } else {
        diffuseColor = vec4(toLinear(materialDiffuse), 1.0);
    }

    diffuseColor.rgb *= toLinear(v_color.rgb);
    diffuseColor.a *= v_color.a;

    float opacity = materialOpacity;
    if (hasOpacityMap) {
        opacity *= texture(opacityMap, v_uv).r;
    }

    if (opacity * diffuseColor.a < 0.01) discard;

    vec3 N = normalize(v_normal);
    if (hasNormalMap) {
        vec3 tangentNormal = texture(normalMap, v_uv).xyz * 2.0 - 1.0;
        vec3 Q1 = dFdx(v_fragPos);
        vec3 Q2 = dFdy(v_fragPos);
        vec2 st1 = dFdx(v_uv);
        vec2 st2 = dFdy(v_uv);

        vec3 T = Q1 * st2.t - Q2 * st1.t;
        float tLen = length(T);
        if (tLen > 1e-5) {
            T /= tLen;
            vec3 B = -normalize(cross(N, T));
            mat3 TBN = mat3(T, B, N);
            N = normalize(TBN * tangentNormal);
        }
    }

    vec3 V = normalize(viewPos - v_fragPos);
    vec3 L = normalize(-lightDir);
    vec3 H = normalize(L + V);

    float ndotl = max(dot(N, L), 0.0);
    float ndotv = max(dot(N, V), 0.001);
    float ndoth = max(dot(N, H), 0.0);
    float vdoth = max(dot(V, H), 0.0);

    // Derive physically consistent roughness from Blinn-Phong shininess exponent
    float shin = max(materialShininess, 1.0);
    float roughness = clamp(sqrt(2.0 / (shin + 2.0)), 0.08, 0.94);

    vec3 specTint = toLinear(materialSpecular);
    if (hasSpecularMap) {
        specTint *= toLinear(texture(specularMap, v_uv).rgb);
    }
    vec3 F0 = mix(vec3(0.04), clamp(specTint, vec3(0.04), vec3(0.95)), 0.65);

    // Cook-Torrance specular + energy-conserving Lambertian diffuse
    float D = distributionGGX(ndoth, roughness);
    float G = geometrySmithGGX(ndotv, ndotl, roughness);
    vec3 F = fresnelSchlick(vdoth, F0);

    vec3 specular = (D * G * F) / (4.0 * ndotv * ndotl + 1e-4);
    vec3 kD = (vec3(1.0) - F);
    vec3 radiance = toLinear(lightColor) * 1.15;
    vec3 direct = (kD * diffuseColor.rgb / PI + specular) * radiance * ndotl * PI;

    // Two-tone hemisphere sky/ground IBL ambient + soft grazing Fresnel rim
    float hemi = N.y * 0.5 + 0.5;
    vec3 ambLin = toLinear(ambientLight) * toLinear(materialAmbient);
    vec3 skyAmb = ambLin * vec3(1.08, 1.12, 1.20);
    vec3 groundAmb = ambLin * vec3(0.52, 0.48, 0.46);
    vec3 ambient = mix(groundAmb, skyAmb, hemi) * diffuseColor.rgb;

    // Subtle grazing Fresnel environmental sheen
    float fresnelRim = pow(1.0 - ndotv, 4.0);
    vec3 rim = (radiance * 0.16 + skyAmb * 0.25) * fresnelRim * mix(diffuseColor.rgb, vec3(1.0), 0.45);

    vec3 hdr = clamp(ambient + direct + rim, 0.0, 12.0);
    vec3 mapped = acesToneMap(hdr);
    vec3 srgb = toSRGB(mapped);
    srgb = clamp(srgb + (ign(gl_FragCoord.xy) - 0.5) / 255.0, 0.0, 1.0);

    FragColor = vec4(srgb, opacity * diffuseColor.a);
}
