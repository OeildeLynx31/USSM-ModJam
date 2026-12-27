#version 150

uniform sampler2D DiffuseSampler;
uniform vec2 OutSize;
uniform float Fade;
uniform float Clock;

in vec2 texCoord;
out vec4 fragColor;

float hash(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float noise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = hash(i);
    float b = hash(i + vec2(1.0, 0.0));
    float c = hash(i + vec2(0.0, 1.0));
    float d = hash(i + vec2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

float fbm(vec2 p) {
    float v = 0.0;
    float a = 0.5;
    for (int i = 0; i < 5; i++) {
        v += a * noise(p);
        p = p * 2.03 + vec2(1.7, 9.2);
        a *= 0.5;
    }
    return v;
}

void main() {
    float aspect = OutSize.x / OutSize.y;
    vec2 p = vec2(texCoord.x * aspect, texCoord.y) * 2.6;
    float t = Clock;

    // la fumee qui roule (un fbm deformé par un autre)
    vec2 q = vec2(fbm(p + vec2(0.0, t * 0.11)), fbm(p + vec2(5.2, 1.3) - vec2(t * 0.08, 0.0)));
    float smoke = fbm(p + q * 2.4 + vec2(t * 0.04, -t * 0.07));

    vec2 uv = clamp(texCoord + (q - 0.5) * 0.012 * Fade, vec2(0.001), vec2(0.999));
    vec3 scene = texture(DiffuseSampler, uv).rgb;
    vec3 base = texture(DiffuseSampler, texCoord).rgb;

    // gris froid et sombre, on garde un peu de contraste pour les formes
    float lum = dot(scene, vec3(0.299, 0.587, 0.114));
    lum = pow(lum, 1.15) * 0.62;
    vec3 col = vec3(lum) * vec3(0.86, 0.9, 1.0);

    // en bas de l'ecran (le sol) c'est encore plus de la fumee
    float low = 1.0 - smoothstep(0.0, 0.6, texCoord.y);
    vec3 fumee = mix(vec3(0.03, 0.03, 0.04), vec3(0.4, 0.41, 0.46), smoothstep(0.2, 0.85, smoke));
    col = mix(col, fumee, 0.2 + 0.3 * smoothstep(0.4, 0.8, smoke) + 0.25 * low);

    // les bords se dissolvent, au debut ca rentre depuis l'exterieur
    vec2 d = (texCoord - 0.5) * 2.0;
    d.y *= 0.8;
    float reach = mix(2.2, 1.0, Fade);
    float edge = smoothstep(reach - 0.55, reach + 0.2, length(d) + (smoke - 0.5) * 0.7);
    col = mix(col, vec3(0.012, 0.012, 0.018), edge * 0.9);

    fragColor = vec4(mix(base, col, smoothstep(0.0, 0.7, Fade)), 1.0);
}
