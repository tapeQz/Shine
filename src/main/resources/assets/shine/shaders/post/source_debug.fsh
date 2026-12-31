#version 330

uniform sampler2D SourceSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 SourceSize;
};

in vec2 texCoord;

out vec4 fragColor;

void main() {
    fragColor = texture(SourceSampler, texCoord);
}
