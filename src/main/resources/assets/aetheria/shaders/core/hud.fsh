#version 150

// The game's position_tex_color throws away every texel under a tenth of opacity, which cuts a hard rim into soft
// shadows, glows and the low-life vignette. The HUD art is painted with soft edges: here nothing is thrown away.

uniform sampler2D Sampler0;

uniform vec4 ColorModulator;

in vec2 texCoord0;
in vec4 vertexColor;

out vec4 fragColor;

void main() {
    fragColor = texture(Sampler0, texCoord0) * vertexColor * ColorModulator;
}
