package com.example.render

import android.opengl.GLES30

class ShaderProgram {
    var programId: Int = 0
        private set

    var uVpLoc = -1
    var uMvpLoc = -1
    var uModelLoc = -1
    var uColorLoc = -1
    var uUseInstancingLoc = -1
    var uEmissiveLoc = -1
    var uRoughnessLoc = -1
    var uFogColorLoc = -1
    var uFogDensityLoc = -1
    var uCameraPosLoc = -1
    var uLightDirLoc = -1
    var uLightColorLoc = -1
    var uPointPos0Loc = -1
    var uPointColor0Loc = -1
    var uPointPos1Loc = -1
    var uPointColor1Loc = -1
    var uAmbientLoc = -1
    var uVisionModeLoc = -1
    var uTexLoc = -1
    var uUseTexLoc = -1

    fun compile() {
        val vs = compileShader(GLES30.GL_VERTEX_SHADER, VERTEX_SRC)
        val fs = compileShader(GLES30.GL_FRAGMENT_SHADER, FRAGMENT_SRC)
        programId = GLES30.glCreateProgram()
        GLES30.glAttachShader(programId, vs)
        GLES30.glAttachShader(programId, fs)
        GLES30.glLinkProgram(programId)
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)

        uVpLoc = GLES30.glGetUniformLocation(programId, "uVp")
        uMvpLoc = GLES30.glGetUniformLocation(programId, "uMvp")
        uModelLoc = GLES30.glGetUniformLocation(programId, "uModel")
        uColorLoc = GLES30.glGetUniformLocation(programId, "uColor")
        uUseInstancingLoc = GLES30.glGetUniformLocation(programId, "uUseInstancing")
        uEmissiveLoc = GLES30.glGetUniformLocation(programId, "uEmissive")
        uRoughnessLoc = GLES30.glGetUniformLocation(programId, "uRoughness")
        uFogColorLoc = GLES30.glGetUniformLocation(programId, "uFogColor")
        uFogDensityLoc = GLES30.glGetUniformLocation(programId, "uFogDensity")
        uCameraPosLoc = GLES30.glGetUniformLocation(programId, "uCameraPos")
        uLightDirLoc = GLES30.glGetUniformLocation(programId, "uLightDir")
        uLightColorLoc = GLES30.glGetUniformLocation(programId, "uLightColor")
        uPointPos0Loc = GLES30.glGetUniformLocation(programId, "uPointPos0")
        uPointColor0Loc = GLES30.glGetUniformLocation(programId, "uPointColor0")
        uPointPos1Loc = GLES30.glGetUniformLocation(programId, "uPointPos1")
        uPointColor1Loc = GLES30.glGetUniformLocation(programId, "uPointColor1")
        uAmbientLoc = GLES30.glGetUniformLocation(programId, "uAmbient")
        uVisionModeLoc = GLES30.glGetUniformLocation(programId, "uVisionMode")
        uTexLoc = GLES30.glGetUniformLocation(programId, "uTex")
        uUseTexLoc = GLES30.glGetUniformLocation(programId, "uUseTex")
    }

    companion object {
        internal fun compileShader(type: Int, src: String): Int {
            val shader = GLES30.glCreateShader(type)
            GLES30.glShaderSource(shader, src)
            GLES30.glCompileShader(shader)
            return shader
        }

        private const val VERTEX_SRC = """#version 300 es
layout(location = 0) in vec3 aPos;
layout(location = 1) in vec3 aNormal;
layout(location = 2) in vec2 aUv;
layout(location = 3) in vec4 iModel0;
layout(location = 4) in vec4 iModel1;
layout(location = 5) in vec4 iModel2;
layout(location = 6) in vec4 iModel3;
layout(location = 7) in vec4 iColor;

uniform mat4 uVp;
uniform mat4 uMvp;
uniform mat4 uModel;
uniform vec4 uColor;
uniform int uUseInstancing;

out vec3 vWorldPos;
out vec3 vNormal;
out vec2 vUv;
out vec4 vTint;

void main() {
    mat4 worldMat = (uUseInstancing == 1) ? mat4(iModel0, iModel1, iModel2, iModel3) : uModel;
    vec4 wp = worldMat * vec4(aPos, 1.0);
    vWorldPos = wp.xyz;
    vNormal = normalize(mat3(worldMat) * aNormal);
    vUv = aUv;
    vTint = (uUseInstancing == 1) ? iColor : uColor;
    gl_Position = (uUseInstancing == 1) ? (uVp * wp) : (uMvp * vec4(aPos, 1.0));
}
"""

        private const val FRAGMENT_SRC = """#version 300 es
precision mediump float;

in vec3 vWorldPos;
in vec3 vNormal;
in vec2 vUv;
in vec4 vTint;

uniform vec3 uEmissive;
uniform float uRoughness;
uniform vec3 uFogColor;
uniform float uFogDensity;
uniform vec3 uCameraPos;
uniform vec3 uLightDir;
uniform vec3 uLightColor;
uniform vec3 uPointPos0;
uniform vec3 uPointColor0;
uniform vec3 uPointPos1;
uniform vec3 uPointColor1;
uniform float uAmbient;
uniform int uVisionMode; // 0=normal, 1=NVG, 2=Thermal
uniform sampler2D uTex;
uniform int uUseTex;

out vec4 fragColor;

vec3 acesTonemap(vec3 x) {
    float a = 2.51;
    float b = 0.03;
    float c = 2.43;
    float d = 0.59;
    float e = 0.14;
    return clamp((x * (a * x + b)) / (x * (c * x + d) + e), 0.0, 1.0);
}

void main() {
    vec4 texCol = (uUseTex == 1) ? texture(uTex, vUv) : vec4(1.0);
    vec3 albedo = vTint.rgb * texCol.rgb;
    float alpha = vTint.a * texCol.a;
    vec3 N = normalize(vNormal);
    vec3 V = normalize(uCameraPos - vWorldPos);

    // Directional sky/overhead fill
    vec3 L = normalize(-uLightDir);
    float diff = max(dot(N, L), 0.0);
    vec3 H = normalize(L + V);
    float specPower = mix(64.0, 8.0, clamp(uRoughness, 0.0, 1.0));
    float specDir = pow(max(dot(N, H), 0.0), specPower) * (1.0 - uRoughness * 0.72) * 0.30;

    // Ceiling fixture light 0 (smooth interior attenuation + indirect bounce so ceilings never crush to black)
    vec3 pVec0 = uPointPos0 - vWorldPos;
    float pDist0 = length(pVec0);
    vec3 pDir0 = pVec0 / max(pDist0, 0.001);
    float atten0 = 1.0 / (1.0 + 0.045 * pDist0 + 0.008 * pDist0 * pDist0);
    float pDiff0 = (max(dot(N, pDir0), 0.0) * 0.80 + abs(dot(N, pDir0)) * 0.20) * atten0;
    vec3 pH0 = normalize(pDir0 + V);
    float pSpec0 = pow(max(dot(N, pH0), 0.0), specPower) * (1.0 - uRoughness * 0.72) * 0.32 * atten0;

    // Ceiling fixture light 1
    vec3 pVec1 = uPointPos1 - vWorldPos;
    float pDist1 = length(pVec1);
    vec3 pDir1 = pVec1 / max(pDist1, 0.001);
    float atten1 = 1.0 / (1.0 + 0.045 * pDist1 + 0.008 * pDist1 * pDist1);
    float pDiff1 = (max(dot(N, pDir1), 0.0) * 0.80 + abs(dot(N, pDir1)) * 0.20) * atten1;
    vec3 pH1 = normalize(pDir1 + V);
    float pSpec1 = pow(max(dot(N, pH1), 0.0), specPower) * (1.0 - uRoughness * 0.72) * 0.32 * atten1;

    float hemi = N.y * 0.5 + 0.5;
    vec3 ambientFill = albedo * (uAmbient * mix(0.86, 1.14, hemi));

    vec3 lit = ambientFill
             + albedo * (diff * uLightColor + pDiff0 * uPointColor0 + pDiff1 * uPointColor1)
             + vec3(specDir) * uLightColor
             + vec3(pSpec0) * uPointColor0
             + vec3(pSpec1) * uPointColor1
             + uEmissive;

    // Exponential fog
    float camDist = length(uCameraPos - vWorldPos);
    float fogFactor = exp(-pow(camDist * uFogDensity, 2.0));
    lit = mix(uFogColor, lit, clamp(fogFactor, 0.0, 1.0));

    // ACES Tonemapping
    vec3 finalRgb = acesTonemap(lit);

    if (uVisionMode == 1) {
        float lum = dot(finalRgb, vec3(0.299, 0.587, 0.114));
        finalRgb = vec3(lum * 0.25, clamp(lum * 1.45 + 0.08, 0.0, 1.0), lum * 0.32);
    } else if (uVisionMode == 2) {
        float lum = dot(finalRgb, vec3(0.299, 0.587, 0.114));
        finalRgb = mix(vec3(0.06, 0.10, 0.25), vec3(0.95, 0.55, 0.15), clamp(lum + length(uEmissive), 0.0, 1.0));
    }

    fragColor = vec4(finalRgb, alpha);
}
"""
    }
}

class BlitShaderProgram {
    var programId: Int = 0
        private set
    var uTexLoc = -1

    fun compile() {
        val vs = ShaderProgram.compileShader(GLES30.GL_VERTEX_SHADER, BLIT_VS)
        val fs = ShaderProgram.compileShader(GLES30.GL_FRAGMENT_SHADER, BLIT_FS)
        programId = GLES30.glCreateProgram()
        GLES30.glAttachShader(programId, vs)
        GLES30.glAttachShader(programId, fs)
        GLES30.glLinkProgram(programId)
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)
        uTexLoc = GLES30.glGetUniformLocation(programId, "uTex")
    }

    companion object {
        private const val BLIT_VS = """#version 300 es
layout(location = 0) in vec2 aPos;
layout(location = 1) in vec2 aUv;
out vec2 vUv;
void main() {
    vUv = aUv;
    gl_Position = vec4(aPos, 0.0, 1.0);
}
"""
        private const val BLIT_FS = """#version 300 es
precision mediump float;
in vec2 vUv;
uniform sampler2D uTex;
out vec4 fragColor;
void main() {
    fragColor = texture(uTex, vUv);
}
"""
    }
}
