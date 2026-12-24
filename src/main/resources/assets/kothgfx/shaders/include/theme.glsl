
#moj_import <kothgfx:tint.glsl>

layout(std140) uniform KothTheme {
    vec4 ThemeTurn;
    vec4 ThemeMore;
};

vec3 prx_theme(vec3 srgb) {
    return prx_tint(srgb, ThemeTurn, ThemeMore);
}
