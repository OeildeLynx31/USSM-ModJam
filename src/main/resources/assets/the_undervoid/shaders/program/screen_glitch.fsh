#version 150

uniform sampler2D DiffuseSampler;
uniform vec2 InSize;
uniform float GlitchProgress;

in vec2 texCoord;
out vec4 fragColor;

float noise(vec2 cell) {
    return fract(sin(dot(cell, vec2(127.1, 311.7))) * 43758.5453);
}

vec3 sampleScene(vec2 uv) {
    vec2 inset = 0.5 / InSize;
    return texture(DiffuseSampler, clamp(uv, inset, 1.0 - inset)).rgb;
}

void main() {
    float strength = smoothstep(0.0, 0.08, GlitchProgress)
        * (1.0 - smoothstep(0.57, 1.0, GlitchProgress));
    float frame = floor(GlitchProgress * 27.0);
    float band = floor(texCoord.y * 22.0);
    float burst = noise(vec2(band, frame));
    vec2 cell = floor(texCoord * vec2(13.0, 24.0));
    float block = noise(cell + vec2(frame * 2.0, -frame));

    float tear = step(0.72, burst) * (noise(vec2(frame, band + 23.0)) - 0.5) * 0.17;
    float blockShift = step(0.95, block) * (block - 0.97) * 1.4;
    vec2 uv = texCoord + vec2((tear + blockShift) * strength, 0.0);
    float split = (0.002 + 0.009 * burst) * strength;

    vec3 color = vec3(
        sampleScene(uv + vec2(split, 0.0)).r,
        sampleScene(uv).g,
        sampleScene(uv - vec2(split, 0.0)).b
    );
    float scanline = mod(floor(texCoord.y * InSize.y), 4.0);
    color *= 1.0 - strength * (0.08 * step(3.0, scanline) + 0.19 * step(0.96, block));
    fragColor = vec4(color, 1.0);
}
