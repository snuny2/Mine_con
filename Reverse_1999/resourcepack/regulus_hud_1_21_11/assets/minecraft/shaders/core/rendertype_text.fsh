#version 330

// 1.21.11 기본 rendertype_text.fsh + 쿨타임 HUD에서 아직 안 걷힌 부분을 어둡게 하는 부분

#moj_import <minecraft:fog.glsl>
#moj_import <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0;

in float sphericalVertexDistance;
in float cylindricalVertexDistance;
in vec4 vertexColor;
in vec2 texCoord0;
in float hudRow;
in float hudLit;

// 쿨타임이 남은 부분의 밝기 (0 검정 ~ 1 원본)
const float HUD_DARK = 0.25;

out vec4 fragColor;

void main() {
    vec4 color = texture(Sampler0, texCoord0) * vertexColor * ColorModulator;
    if (color.a < 0.1) {
        discard;
    }
    if (hudRow > hudLit) {
        color.rgb *= HUD_DARK;
    }
    fragColor = apply_fog(color, sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
}
