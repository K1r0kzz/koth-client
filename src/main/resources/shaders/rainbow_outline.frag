#version 330 core

uniform sampler2D texSampler;
uniform float time;
uniform float rainbowSpeed;
uniform float saturation;
uniform float brightness;
uniform float size;
uniform vec2 oneTexel;

in vec2 v_uv;

layout (location=0) out vec4 FragColor;

float ign(vec2 p) {
    return fract(52.9829189 * fract(dot(p, vec2(0.06711056, 0.00583715))));
}

// Perceptually smooth cosine prismatic spectrum (eliminates harsh HSV primary-color banding)
vec3 prismColor(float phase, float sat, float bri) {
    vec3 raw = 0.52 + 0.48 * cos(6.2831853 * (phase + vec3(0.00, 0.33, 0.67)));
    float luma = dot(raw, vec3(0.2126, 0.7152, 0.0722));
    vec3 col = mix(vec3(luma), raw, clamp(sat, 0.0, 1.0));
    return clamp(col * clamp(bri, 0.0, 1.25), 0.0, 1.0);
}

void main()
{
    float centerVal = texture(texSampler, v_uv).r;
    if (centerVal > 0.0) {
        FragColor = vec4(0.0);
        return;
    }

    // 8-neighbor crisp contour detection for clean diagonal & curved outlines
    float minDist = 1e9;
    const vec2 offs[8] = vec2[8](
        vec2( 1.0,  0.0), vec2(-1.0,  0.0), vec2( 0.0,  1.0), vec2( 0.0, -1.0),
        vec2( 1.0,  1.0), vec2(-1.0,  1.0), vec2( 1.0, -1.0), vec2(-1.0, -1.0)
    );
    const float offLen[8] = float[8](1.0, 1.0, 1.0, 1.0, 1.4142, 1.4142, 1.4142, 1.4142);
    for (int i = 0; i < 8; i++) {
        if (texture(texSampler, v_uv + offs[i] * oneTexel).r > 0.0) {
            minDist = min(minDist, offLen[i]);
        }
    }

    float phase = fract((gl_FragCoord.x + gl_FragCoord.y) * 0.0014 + time * rainbowSpeed);
    vec3 rainbow = prismColor(phase, saturation, brightness);

    if (minDist <= 1.5) {
        vec3 core = mix(rainbow, vec3(1.0), 0.22);
        FragColor = vec4(core, 1.0);
        return;
    }

    // Smooth 4-ring Gaussian radial optical bloom (replaces harsh 2-ring stepped halo!)
    float maxRadius = clamp(max(10.0, size * 4.5), 10.0, 22.0);
    const int angleSteps = 20;
    const vec2 dirs[20] = vec2[20](
        vec2( 1.0,         0.0       ), vec2( 0.95105652,  0.30901699), vec2( 0.80901699,  0.58778525),
        vec2( 0.58778525,  0.80901699), vec2( 0.30901699,  0.95105652), vec2( 0.0,         1.0       ),
        vec2(-0.30901699,  0.95105652), vec2(-0.58778525,  0.80901699), vec2(-0.80901699,  0.58778525),
        vec2(-0.95105652,  0.30901699), vec2(-1.0,         0.0       ), vec2(-0.95105652, -0.30901699),
        vec2(-0.80901699, -0.58778525), vec2(-0.58778525, -0.80901699), vec2(-0.30901699, -0.95105652),
        vec2( 0.0,        -1.0       ), vec2( 0.30901699, -0.95105652), vec2( 0.58778525, -0.80901699),
        vec2( 0.80901699, -0.58778525), vec2( 0.95105652, -0.30901699)
    );
    const float rings[4] = float[4](0.22, 0.44, 0.68, 0.92);
    const float weights[4] = float[4](1.65, 0.95, 0.45, 0.16);

    float accum = 0.0;
    for (int a = 0; a < angleSteps; a++) {
        vec2 dirTexel = dirs[a] * oneTexel * maxRadius;
        for (int r = 0; r < 4; r++) {
            if (texture(texSampler, v_uv + dirTexel * rings[r]).r > 0.0) {
                accum += weights[r];
            }
        }
    }

    if (accum > 0.001) {
        float glow = 1.0 - exp(-accum * 0.048);
        vec3 col = clamp(rainbow + (ign(gl_FragCoord.xy) - 0.5) / 255.0, 0.0, 1.0);
        FragColor = vec4(col, clamp(glow * 0.82, 0.0, 1.0));
        return;
    }

    FragColor = vec4(0.0);
}
