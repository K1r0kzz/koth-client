layout(std140) uniform WeatherAtmosphere {
    mat4 WeatherInverse;
    vec4 WeatherScreen;
    vec4 WeatherModes;
    vec4 WeatherCamera;
    vec4 WeatherLight;
};
