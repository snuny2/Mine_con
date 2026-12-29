#version 330

// 1.21.11 기본 rendertype_text.vsh + 캐릭터 쿨타임 HUD를 오른쪽 아래로 옮기는 부분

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
out float hudRow; // 아이콘 안의 세로 위치 (위 0 ~ 아래 1)
out float hudLit; // 여기까지 밝게. 나머지는 rendertype_text.fsh에서 어둡게

// 화면 끝에서 띄울 간격 (GUI 픽셀). HUD 위치는 이 값으로 조절
const float HUD_MARGIN_RIGHT = 4.0;
const float HUD_MARGIN_BOTTOM = 4.0;
// HUD 전체 크기 배율 (1.0 = 아이콘 1픽셀이 GUI 1픽셀)
const float HUD_SCALE = 1.5;

// CooldownHud.java, font/regulus_hud.json과 맞춰야 하는 값
const float HUD_WIDTH = 84.0;    // 보스바 제목 전체 폭 (끝의 빈칸 2 포함)
const float HUD_HEIGHT = 34.0;   // 아이콘 높이
const float DIGIT_TOP = 12.0;    // 아이콘 위쪽 끝에서 숫자까지
const float DIGIT_HEIGHT = 9.0;
const float BOSSBAR_STEP = 19.0; // 보스바 한 줄 간격

// 아이콘이 보스바 한 줄보다 높아서, 줄 간격으로 나눈 나머지로 어느 꼭짓점인지 구분한다.
// 나머지: 아이콘 위 0, 아래 15, 숫자 위 12, 아래 2 (높이를 바꾸면 서로 겹치지 않는지 확인)
float hudOffsetY(float y) {
    float m = mod(round(y), BOSSBAR_STEP);
    if (m == mod(HUD_HEIGHT, BOSSBAR_STEP)) return HUD_HEIGHT;
    if (m == DIGIT_TOP) return DIGIT_TOP;
    if (m == mod(DIGIT_TOP + DIGIT_HEIGHT, BOSSBAR_STEP)) return DIGIT_TOP + DIGIT_HEIGHT;
    return 0.0;
}

void main() {
    vec3 pos = Position;
    vec4 color = Color;
    hudRow = 0.0;
    hudLit = 2.0;

    // 표시용 색: #FE01xx (xx = 위에서부터 밝힐 비율, FF = 전부). 화면 UI(직교 투영)에서만 적용
    ivec3 rgb = ivec3(round(Color.rgb * 255.0));
    if (rgb.r == 254 && rgb.g == 1 && ProjMat[2][3] == 0.0) {
        vec2 screen = ceil(2.0 / abs(vec2(ProjMat[0][0], ProjMat[1][1])) - 0.01);
        float left = floor(screen.x / 2.0) - HUD_WIDTH / 2.0;
        // 다른 보스바 아래에 있어도 같은 자리에 오도록 y는 새로 계산
        pos.x = screen.x - HUD_MARGIN_RIGHT + (pos.x - left - (HUD_WIDTH - 2.0)) * HUD_SCALE;
        float offsetY = hudOffsetY(pos.y);
        pos.y = screen.y - HUD_MARGIN_BOTTOM + (offsetY - HUD_HEIGHT) * HUD_SCALE;
        color.rgb = vec3(1.0);
        if (rgb.b < 255) {
            hudRow = offsetY / HUD_HEIGHT;
            hudLit = Color.b;
        }
    }

    gl_Position = ProjMat * ModelViewMat * vec4(pos, 1.0);

    sphericalVertexDistance = fog_spherical_distance(pos);
    cylindricalVertexDistance = fog_cylindrical_distance(pos);
    vertexColor = color * texelFetch(Sampler2, UV2 / 16, 0);
    texCoord0 = UV0;
}
