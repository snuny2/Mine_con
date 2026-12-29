#version 330

// 1.21.11 기본 rendertype_text.vsh + 레굴루스 쿨타임 HUD를 오른쪽 아래로 옮기는 부분

#moj_import <minecraft:fog.glsl>
#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV2;

uniform sampler2D Sampler2;

out float sphericalVertexDistance;
out float cylindricalVertexDistance;
out vec4 vertexColor;
out vec2 texCoord0;

// 화면 끝에서 띄울 간격 (GUI 픽셀). HUD 위치는 이 값으로 조절
const float HUD_MARGIN_RIGHT = 4.0;
const float HUD_MARGIN_BOTTOM = 4.0;

// RegulusCooldownHud.java, font/regulus_hud.json과 맞춰야 하는 값
const float HUD_WIDTH = 60.0;    // 보스바 제목 전체 폭 (끝의 빈칸 2 포함)
const float HUD_HEIGHT = 18.0;   // 아이콘 높이
const float BOSSBAR_STEP = 19.0; // 보스바 한 줄 간격

void main() {
    vec3 pos = Position;
    vec4 color = Color;

    // 표시용 색: #FE01F0 = 밝게, #FE01F1 = 어둡게. 화면 UI(직교 투영)에서만 적용
    ivec3 rgb = ivec3(round(Color.rgb * 255.0));
    if (rgb.r == 254 && rgb.g == 1 && (rgb.b == 240 || rgb.b == 241) && ProjMat[2][3] == 0.0) {
        vec2 screen = ceil(2.0 / abs(vec2(ProjMat[0][0], ProjMat[1][1])) - 0.01);
        float left = floor(screen.x / 2.0) - HUD_WIDTH / 2.0;
        // 다른 보스바 아래에 있어도 같은 자리에 오도록 줄 위치를 뺌
        float top = floor((pos.y + 0.5) / BOSSBAR_STEP) * BOSSBAR_STEP;
        pos.x += screen.x - HUD_MARGIN_RIGHT - (HUD_WIDTH - 2.0) - left;
        pos.y += screen.y - HUD_MARGIN_BOTTOM - HUD_HEIGHT - top;
        color.rgb = vec3(rgb.b == 240 ? 1.0 : 0.35);
    }

    gl_Position = ProjMat * ModelViewMat * vec4(pos, 1.0);

    sphericalVertexDistance = fog_spherical_distance(pos);
    cylindricalVertexDistance = fog_cylindrical_distance(pos);
    vertexColor = color * texelFetch(Sampler2, UV2 / 16, 0);
    texCoord0 = UV0;
}
