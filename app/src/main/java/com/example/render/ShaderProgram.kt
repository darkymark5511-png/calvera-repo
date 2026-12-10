package com.example.render

import android.opengl.GLES30

class ShadowShaderProgram {
    var programId: Int = 0
        private set
    var uLightVpLoc = -1
    var uModelLoc = -1
    var uUseInstancingLoc = -1

    fun compile() {
        val vs = ShaderProgram.compileShader(GLES30.GL_VERTEX_SHADER, SHADOW_VS)
        val fs = ShaderProgram.compileShader(GLES30.GL_FRAGMENT_SHADER, SHADOW_FS)
        programId = GLES30.glCreateProgram()
        GLES30.glAttachShader(programId, vs)
        GLES30.glAttachShader(programId, fs)
        GLES30.glLinkProgram(programId)
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)

        uLightVpLoc = GLES30.glGetUniformLocation(programId, "uLightVp")
        uModelLoc = GLES30.glGetUniformLocation(programId, "uModel")
        uUseInstancingLoc = GLES30.glGetUniformLocation(programId, "uUseInstancing")
    }

    companion object {
        internal const val SHADOW_VS = """#version 300 es
precision highp float;
layout(location = 0) in vec3 aPos;
layout(location = 3) in vec4 iModel0;
layout(location = 4) in vec4 iModel1;
layout(location = 5) in vec4 iModel2;
layout(location = 6) in vec4 iModel3;

uniform mat4 uLightVp;
uniform mat4 uModel;
uniform int uUseInstancing;

void main() {
    mat4 worldMat = (uUseInstancing == 1) ? mat4(iModel0, iModel1, iModel2, iModel3) : uModel;
    gl_Position = uLightVp * (worldMat * vec4(aPos, 1.0));
}
"""

        internal const val SHADOW_FS = """#version 300 es
precision highp float;
void main() {
}
"""
    }
}

class ShaderProgram {
    var programId: Int = 0
        private set

    var uVpLoc = -1
    var uMvpLoc = -1
    var uModelLoc = -1
    var uLightVpLoc = -1
    var uColorLoc = -1
    var uUseInstancingLoc = -1
    var uEmissiveLoc = -1
    var uRoughnessLoc = -1
    var uMetallicLoc = -1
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
    var uNormalTexLoc = -1
    var uArmTexLoc = -1
    var uShadowMapLoc = -1
    var uShadowEnabledLoc = -1
    var uShadowTexelSizeLoc = -1
    var uWorldCreaseStrengthLoc = -1
    var uUseTexLoc = -1
    var uUsePbrLoc = -1
    var uIsSkinLoc = -1
    var uInjuryZonesLoc = -1
    var uFlashOnLoc = -1
    var uFlashDirLoc = -1
    var uFlashLightPosLoc = -1
    var uFlashLightColLoc = -1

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
        uLightVpLoc = GLES30.glGetUniformLocation(programId, "uLightVp")
        uColorLoc = GLES30.glGetUniformLocation(programId, "uColor")
        uUseInstancingLoc = GLES30.glGetUniformLocation(programId, "uUseInstancing")
        uEmissiveLoc = GLES30.glGetUniformLocation(programId, "uEmissive")
        uRoughnessLoc = GLES30.glGetUniformLocation(programId, "uRoughness")
        uMetallicLoc = GLES30.glGetUniformLocation(programId, "uMetallic")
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
        uNormalTexLoc = GLES30.glGetUniformLocation(programId, "uNormalTex")
        uArmTexLoc = GLES30.glGetUniformLocation(programId, "uArmTex")
        uShadowMapLoc = GLES30.glGetUniformLocation(programId, "uShadowMap")
        uShadowEnabledLoc = GLES30.glGetUniformLocation(programId, "uShadowEnabled")
        uShadowTexelSizeLoc = GLES30.glGetUniformLocation(programId, "uShadowTexelSize")
        uWorldCreaseStrengthLoc = GLES30.glGetUniformLocation(programId, "uWorldCreaseStrength")
        uUseTexLoc = GLES30.glGetUniformLocation(programId, "uUseTex")
        uUsePbrLoc = GLES30.glGetUniformLocation(programId, "uUsePbr")
        uIsSkinLoc = GLES30.glGetUniformLocation(programId, "uIsSkin")
        uInjuryZonesLoc = GLES30.glGetUniformLocation(programId, "uInjuryZones")
        uFlashOnLoc = GLES30.glGetUniformLocation(programId, "uFlashOn")
        uFlashDirLoc = GLES30.glGetUniformLocation(programId, "uFlashDir")
        uFlashLightPosLoc = GLES30.glGetUniformLocation(programId, "uFlashLightPos")
        uFlashLightColLoc = GLES30.glGetUniformLocation(programId, "uFlashLightCol")
    }

    companion object {
        internal fun compileShader(type: Int, src: String): Int {
            val shader = GLES30.glCreateShader(type)
            GLES30.glShaderSource(shader, src)
            GLES30.glCompileShader(shader)
            return shader
        }

        internal const val VERTEX_SRC = """#version 300 es
precision highp float;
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
uniform mat4 uLightVp;
uniform vec4 uColor;
uniform int uUseInstancing;

out vec3 vWorldPos;
out vec3 vLocalPos;
out vec3 vNormal;
out vec2 vUv;
out vec4 vTint;
out vec4 vLightSpacePos;

void main() {
    mat4 worldMat = (uUseInstancing == 1) ? mat4(iModel0, iModel1, iModel2, iModel3) : uModel;
    vec4 wp = worldMat * vec4(aPos, 1.0);
    vWorldPos = wp.xyz;
    vLocalPos = aPos;
    vNormal = normalize(mat3(worldMat) * aNormal);
    vUv = aUv;
    vTint = (uUseInstancing == 1) ? iColor : uColor;
    vLightSpacePos = uLightVp * wp;
    gl_Position = (uUseInstancing == 1) ? (uVp * wp) : (uMvp * vec4(aPos, 1.0));
}
"""

        internal const val FRAGMENT_SRC = """#version 300 es
precision highp float;

in vec3 vWorldPos;
in vec3 vLocalPos;
in vec3 vNormal;
in vec2 vUv;
in vec4 vTint;
in vec4 vLightSpacePos;

uniform vec3 uEmissive;
uniform float uRoughness;
uniform float uMetallic;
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
uniform sampler2D uNormalTex;
uniform sampler2D uArmTex;
uniform sampler2D uShadowMap;
uniform int uShadowEnabled;
uniform float uShadowTexelSize;
uniform float uWorldCreaseStrength;
uniform int uUseTex;
uniform int uUsePbr;
uniform int uIsSkin;
uniform vec4 uInjuryZones; // x=head, y=torso, z=arm, w=leg
uniform int uFlashOn;
uniform vec3 uFlashDir;
uniform vec3 uFlashLightPos;
uniform vec3 uFlashLightCol;

out vec4 fragColor;

float hash31(vec3 p) {
    p = fract(p * 0.3183099 + 0.1);
    p *= 17.0;
    return fract(p.x * p.y * p.z * (p.x + p.y + p.z));
}

float valueNoise3(vec3 x) {
    vec3 i = floor(x);
    vec3 f = fract(x);
    f = f * f * (3.0 - 2.0 * f);
    float n000 = hash31(i);
    float n100 = hash31(i + vec3(1.0, 0.0, 0.0));
    float n010 = hash31(i + vec3(0.0, 1.0, 0.0));
    float n110 = hash31(i + vec3(1.0, 1.0, 0.0));
    float n001 = hash31(i + vec3(0.0, 0.0, 1.0));
    float n101 = hash31(i + vec3(1.0, 0.0, 1.0));
    float n011 = hash31(i + vec3(0.0, 1.0, 1.0));
    float n111 = hash31(i + vec3(1.0, 1.0, 1.0));
    return mix(
        mix(mix(n000, n100, f.x), mix(n010, n110, f.x), f.y),
        mix(mix(n001, n101, f.x), mix(n011, n111, f.x), f.y),
        f.z
    );
}

vec3 perturbNormalCotangent(vec3 N, vec3 pos, vec2 uv, vec3 mapN) {
    vec3 dp1 = dFdx(pos);
    vec3 dp2 = dFdy(pos);
    vec2 duv1 = dFdx(uv);
    vec2 duv2 = dFdy(uv);
    float det = duv1.x * duv2.y - duv1.y * duv2.x;
    if (abs(det) < 1e-6) return N;
    vec3 dp2perp = cross(dp2, N);
    vec3 dp1perp = cross(N, dp1);
    vec3 T = dp2perp * duv1.x + dp1perp * duv2.x;
    vec3 B = dp2perp * duv1.y + dp1perp * duv2.y;
    float invmax = inversesqrt(max(dot(T, T), dot(B, B)) + 1e-6);
    mat3 tbn = mat3(T * invmax, B * invmax, N);
    return normalize(tbn * mapN);
}

float evalShadowFactor(vec4 lsPos, vec3 geomN, vec3 L) {
    if (uShadowEnabled == 0 || lsPos.w <= 0.0001) return 1.0;
    vec3 proj = (lsPos.xyz / lsPos.w) * 0.5 + 0.5;
    if (proj.x <= 0.01 || proj.x >= 0.99 || proj.y <= 0.01 || proj.y >= 0.99 || proj.z >= 0.999 || proj.z <= 0.001) {
        return 1.0;
    }
    float ndl = max(dot(geomN, L), 0.0);
    float bias = max(0.0038 * (1.0 - ndl), 0.0011);
    float refDepth = proj.z - bias;
    float t = uShadowTexelSize * 0.85;
    float lit = 0.0;
    lit += (refDepth <= texture(uShadowMap, proj.xy + vec2(-t, -t)).r) ? 1.0 : 0.0;
    lit += (refDepth <= texture(uShadowMap, proj.xy + vec2( t, -t)).r) ? 1.0 : 0.0;
    lit += (refDepth <= texture(uShadowMap, proj.xy + vec2(-t,  t)).r) ? 1.0 : 0.0;
    lit += (refDepth <= texture(uShadowMap, proj.xy + vec2( t,  t)).r) ? 1.0 : 0.0;
    return mix(0.24, 1.0, lit * 0.25);
}

// Cook-Torrance GGX direct term tuned for Mali-G57
vec3 evalPbrLight(vec3 N, vec3 V, vec3 L, vec3 lightCol, vec3 albedo, vec3 F0, float rough, float metal, float wrapSkin) {
    float ndlRaw = dot(N, L);
    float ndl = max(ndlRaw, 0.0);
    float wrapDiff = (uIsSkin == 1) ? max((ndlRaw + wrapSkin) / (1.0 + wrapSkin), 0.0) : ndl;
    if (wrapDiff <= 0.0005 && ndl <= 0.0) return vec3(0.0);

    vec3 H = normalize(L + V);
    float ndh = clamp(dot(N, H), 0.0, 1.0);
    float ndv = clamp(dot(N, V), 0.001, 1.0);
    float hdv = clamp(dot(H, V), 0.0, 1.0);

    float effRough = (uIsSkin == 1) ? max(rough, 0.58) : rough;
    float a = effRough * effRough;
    float a2 = a * a;
    float denom = (ndh * ndh) * (a2 - 1.0) + 1.0;
    float NDF = a2 / (3.14159265 * denom * denom + 0.0001);

    float k = ((effRough + 1.0) * (effRough + 1.0)) * 0.125;
    float G = (ndv / (ndv * (1.0 - k) + k)) * (max(ndl, 0.001) / (max(ndl, 0.001) * (1.0 - k) + k));

    float om = 1.0 - hdv;
    float om2 = om * om;
    vec3 F = F0 + (1.0 - F0) * (om2 * om2 * om);

    vec3 spec = (NDF * G * F) / (4.0 * ndv * max(ndl, 0.001) + 0.001);
    if (uIsSkin == 1) {
        spec *= 0.24;
    }
    vec3 kD = (vec3(1.0) - F) * (1.0 - metal);
    vec3 diff = kD * albedo / 3.14159265;

    vec3 sssTint = vec3(0.0);
    if (uIsSkin == 1) {
        float backGlow = smoothstep(-0.35, 0.45, ndlRaw) * (1.0 - ndl);
        sssTint = vec3(0.68, 0.16, 0.10) * backGlow * 0.14;
    }

    return (diff * wrapDiff * 3.14159 + spec * ndl + sssTint) * lightCol;
}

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
    vec3 geomN = normalize(vNormal);
    vec3 N = geomN;

    float ao = 1.0;
    float rough = clamp(uRoughness, 0.06, 0.98);
    float metal = clamp(uMetallic, 0.0, 0.96);

    if (uUsePbr == 1) {
        vec3 nSample = texture(uNormalTex, vUv).xyz * 2.0 - 1.0;
        N = perturbNormalCotangent(geomN, vWorldPos, vUv, nSample);
        vec4 arm = texture(uArmTex, vUv);
        ao = mix(0.45, 1.0, arm.r);
        rough = clamp(arm.g, 0.06, 0.98);
        metal = clamp(max(metal, arm.b), 0.0, 0.96);
        // Multi-octave procedural micro-relief grain for tactile surface depth
        float micro = valueNoise3(vWorldPos * 7.5) * 0.65 + valueNoise3(vWorldPos * 19.0) * 0.35;
        albedo *= mix(0.90, 1.09, micro);
        rough = clamp(rough + (0.5 - micro) * 0.14, 0.06, 0.98);
        // Subtle floor-edge dust/grime patina on architectural surfaces
        float heightGrime = exp(-max(vWorldPos.y, 0.0) * 1.35) * 0.45;
        float grimeMask = clamp(arm.a * (0.65 + heightGrime), 0.0, 0.55);
        albedo = mix(albedo, albedo * vec3(0.56, 0.52, 0.48), grimeMask);
    }

    // Analytical crease & architectural junction AO active across all quality tiers
    if (uWorldCreaseStrength > 0.01 && length(uEmissive) < 0.05) {
        float floorLocalY = mod(max(vWorldPos.y + 0.01, 0.0), 3.2);
        float wallFace = 1.0 - abs(geomN.y);
        float floorSeam = mix(0.66, 1.0, smoothstep(0.0, 0.36, floorLocalY));
        float ceilSeam = mix(0.76, 1.0, smoothstep(3.15, 2.72, floorLocalY));
        float crease = mix(1.0, min(floorSeam, ceilSeam), wallFace * uWorldCreaseStrength);
        // Subtle micro-occluder near wall corners / floor junctions
        float microCav = mix(0.92, 1.0, valueNoise3(vWorldPos * 2.4));
        ao *= crease * mix(1.0, microCav, uWorldCreaseStrength * 0.65);
    }

    // Anatomical combat injury & heavy arterial gore overlay when injured
    float totalWound = uInjuryZones.x + uInjuryZones.y + uInjuryZones.z + uInjuryZones.w;
    if (totalWound > 0.01) {
        float wMask = 0.0;
        if (uInjuryZones.x > 0.01 && vLocalPos.y > 1.46) wMask = max(wMask, uInjuryZones.x);
        if (uInjuryZones.y > 0.01 && vLocalPos.y >= 0.85 && vLocalPos.y <= 1.48) wMask = max(wMask, uInjuryZones.y);
        if (uInjuryZones.z > 0.01) wMask = max(wMask, uInjuryZones.z * 0.85);
        if (uInjuryZones.w > 0.01 && vLocalPos.y < 0.90) wMask = max(wMask, uInjuryZones.w);
        if (wMask > 0.01) {
            float splat = valueNoise3(vLocalPos * 26.0 + vec3(3.1, 7.4, 1.7));
            float drip = valueNoise3(vec3(vLocalPos.x * 34.0, vLocalPos.y * 9.0, vLocalPos.z * 34.0));
            float laceration = smoothstep(0.66 - wMask * 0.48, 0.84 - wMask * 0.34, splat * 0.55 + drip * 0.55);
            float bruising = smoothstep(0.35, 0.75, splat) * wMask * 0.55;
            vec3 bruiseCol = vec3(0.24, 0.09, 0.14);
            vec3 arterialBlood = mix(vec3(0.36, 0.012, 0.012), vec3(0.14, 0.005, 0.008), drip);
            albedo = mix(albedo, bruiseCol, bruising * (1.0 - laceration));
            albedo = mix(albedo, arterialBlood, laceration);
            rough = mix(rough, 0.09, laceration);
            metal = mix(metal, 0.0, laceration);
        }
    }

    vec3 toCam = uCameraPos - vWorldPos;
    float camDist = max(length(toCam), 0.0001);
    vec3 V = toCam / camDist;

    vec3 F0 = mix(vec3(0.04), albedo, metal);

    // Directional sky/overhead fill modulated by real-time PCF depth shadow map
    vec3 L = normalize(-uLightDir);
    float shadowVis = evalShadowFactor(vLightSpacePos, geomN, L);
    vec3 directLit = evalPbrLight(N, V, L, uLightColor * shadowVis, albedo, F0, rough, metal, 0.42);

    // Ceiling fixture light 0
    vec3 pVec0 = uPointPos0 - vWorldPos;
    float pDist0 = max(length(pVec0), 0.001);
    vec3 pDir0 = pVec0 / pDist0;
    float atten0 = 1.0 / (1.0 + 0.042 * pDist0 + 0.0075 * pDist0 * pDist0);
    directLit += evalPbrLight(N, V, pDir0, uPointColor0 * atten0, albedo, F0, rough, metal, 0.38);

    // Ceiling fixture light 1
    vec3 pVec1 = uPointPos1 - vWorldPos;
    float pDist1 = max(length(pVec1), 0.001);
    vec3 pDir1 = pVec1 / pDist1;
    float atten1 = 1.0 / (1.0 + 0.042 * pDist1 + 0.0075 * pDist1 * pDist1);
    directLit += evalPbrLight(N, V, pDir1, uPointColor1 * atten1, albedo, F0, rough, metal, 0.38);

    // Dynamic flashbang / explosive detonation light
    if (dot(uFlashLightCol, uFlashLightCol) > 0.001) {
        vec3 flVec = uFlashLightPos - vWorldPos;
        float flDist = max(length(flVec), 0.001);
        vec3 flDir = flVec / flDist;
        float flAtten = 1.0 / (1.0 + 0.065 * flDist + 0.022 * flDist * flDist);
        directLit += evalPbrLight(N, V, flDir, uFlashLightCol * flAtten, albedo, F0, rough, metal, 0.35);
    }

    // M600V tactical weapon spotlight cone (#FFF6E5 warm core hotspot)
    if (uFlashOn == 1) {
        vec3 fDir = normalize(uFlashDir);
        float spotCos = dot(-V, fDir);
        float outerCone = smoothstep(0.76, 0.94, spotCos);
        float hotCore = smoothstep(0.92, 0.99, spotCos);
        float fAtten = (outerCone * 0.72 + hotCore * 1.15) / (1.0 + 0.038 * camDist + 0.009 * camDist * camDist);
        directLit += evalPbrLight(N, V, V, vec3(2.75, 2.64, 2.38) * fAtten, albedo, F0, rough, metal, 0.32);
    }

    float hemi = N.y * 0.5 + 0.5;
    vec3 ambientFill = albedo * (1.0 - metal * 0.45) * (uAmbient * mix(0.72, 1.22, hemi)) * ao;

    // Hemisphere IBL reflection lobe for realistic steel, polymer & glazed tile contrast
    vec3 R = reflect(-V, N);
    float skyBlend = clamp(R.y * 0.5 + 0.5, 0.0, 1.0);
    vec3 envCol = mix(vec3(0.08, 0.09, 0.11), vec3(0.32, 0.40, 0.54), skyBlend);
    float ndvIbl = clamp(dot(N, V), 0.0, 1.0);
    float fresnelTerm = (1.0 - ndvIbl) * (1.0 - ndvIbl);
    float skinIblScale = (uIsSkin == 1) ? 0.18 : 1.0;
    float skinRimScale = (uIsSkin == 1) ? 0.22 : 1.0;
    vec3 envSpec = envCol * mix(F0, vec3(0.92), fresnelTerm) * (1.0 - rough * 0.84) * (0.28 + metal * 0.48) * ao * skinIblScale;

    // Grazing Fresnel rim for readable tactical silhouettes
    vec3 rimFill = mix(albedo, vec3(0.88), metal * 0.65) * (fresnelTerm * mix(0.18, 0.04, rough)) * skinRimScale;

    vec3 lit = ambientFill + envSpec + rimFill + directLit + uEmissive;

    float fogArg = camDist * uFogDensity;
    float fogFactor = exp(-(fogArg * fogArg));
    lit = mix(uFogColor, lit, clamp(fogFactor, 0.0, 1.0));

    vec3 mapped = acesTonemap(lit * 1.06);
    vec3 finalRgb = vec3(
        sqrt(max(mapped.r, 0.0001) * mix(0.88, 1.02, mapped.r)),
        sqrt(max(mapped.g, 0.0001) * mix(0.88, 1.02, mapped.g)),
        sqrt(max(mapped.b, 0.0001) * mix(0.88, 1.02, mapped.b))
    );

    if (uVisionMode == 1) {
        float lum = dot(finalRgb, vec3(0.299, 0.587, 0.114));
        finalRgb = vec3(lum * 0.25, clamp(lum * 1.48 + 0.08, 0.0, 1.0), lum * 0.32);
    } else if (uVisionMode == 2) {
        float lum = dot(finalRgb, vec3(0.299, 0.587, 0.114));
        float thermalHeat = clamp(lum + length(uEmissive) + ((uIsSkin == 1) ? 0.35 : 0.0), 0.0, 1.0);
        finalRgb = mix(vec3(0.06, 0.10, 0.25), vec3(0.98, 0.52, 0.14), thermalHeat);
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
    var uBlurVecLoc = -1
    var uBlurStrengthLoc = -1
    var uMotionBlurEnabledLoc = -1
    var uDamagePulseLoc = -1
    var uFlashBlindLoc = -1
    var uReduceFlashingLoc = -1
    var uBodyCamEnabledLoc = -1
    var uTimeSecLoc = -1
    var uAspectLoc = -1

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
        uBlurVecLoc = GLES30.glGetUniformLocation(programId, "uBlurVec")
        uBlurStrengthLoc = GLES30.glGetUniformLocation(programId, "uBlurStrength")
        uMotionBlurEnabledLoc = GLES30.glGetUniformLocation(programId, "uMotionBlurEnabled")
        uDamagePulseLoc = GLES30.glGetUniformLocation(programId, "uDamagePulse")
        uFlashBlindLoc = GLES30.glGetUniformLocation(programId, "uFlashBlind")
        uReduceFlashingLoc = GLES30.glGetUniformLocation(programId, "uReduceFlashing")
        uBodyCamEnabledLoc = GLES30.glGetUniformLocation(programId, "uBodyCamEnabled")
        uTimeSecLoc = GLES30.glGetUniformLocation(programId, "uTimeSec")
        uAspectLoc = GLES30.glGetUniformLocation(programId, "uAspect")
    }

    companion object {
        private const val BLIT_VS = """#version 300 es
precision highp float;
layout(location = 0) in vec2 aPos;
layout(location = 1) in vec2 aUv;
out vec2 vUv;
void main() {
    vUv = aUv;
    gl_Position = vec4(aPos, 0.0, 1.0);
}
"""
        internal const val BLIT_FS = """#version 300 es
precision highp float;
in vec2 vUv;
uniform sampler2D uTex;
uniform vec2 uBlurVec;
uniform float uBlurStrength;
uniform int uMotionBlurEnabled;
uniform float uDamagePulse;
uniform float uFlashBlind;
uniform int uReduceFlashing;
uniform int uBodyCamEnabled;
uniform float uTimeSec;
uniform float uAspect;
out vec4 fragColor;

void main() {
    vec2 sampleUv = vUv;
    vec2 centered = vUv - vec2(0.5);
    float asp = max(uAspect, 1.0);
    vec2 aspectCentered = vec2(centered.x * asp, centered.y);
    float r2 = dot(centered, centered);
    float rAspect = length(aspectCentered);

    if (uBodyCamEnabled == 1) {
        float warp = dot(aspectCentered, aspectCentered) * 0.032;
        sampleUv = vUv + centered * warp;
        sampleUv = clamp(sampleUv, vec2(0.002), vec2(0.998));
    }

    vec3 rgb = texture(uTex, sampleUv).rgb;
    if (uBodyCamEnabled == 1) {
        vec2 chromaShift = centered * 0.0028;
        rgb.r = texture(uTex, clamp(sampleUv + chromaShift, vec2(0.002), vec2(0.998))).r;
        rgb.b = texture(uTex, clamp(sampleUv - chromaShift, vec2(0.002), vec2(0.998))).b;
    }

    if (uMotionBlurEnabled == 1 && uBlurStrength > 0.001) {
        float edgeWeight = clamp(r2 * 2.8, 0.15, 1.0);
        vec2 stepUv = (uBlurVec + centered * (-uBlurStrength * 0.45)) * clamp(uBlurStrength, 0.0, 0.025) * edgeWeight;
        vec3 acc = rgb * 0.36;
        acc += texture(uTex, clamp(sampleUv + stepUv * 0.5, vec2(0.002), vec2(0.998))).rgb * 0.24;
        acc += texture(uTex, clamp(sampleUv - stepUv * 0.5, vec2(0.002), vec2(0.998))).rgb * 0.20;
        acc += texture(uTex, clamp(sampleUv + stepUv, vec2(0.002), vec2(0.998))).rgb * 0.12;
        acc += texture(uTex, clamp(sampleUv - stepUv, vec2(0.002), vec2(0.998))).rgb * 0.08;
        rgb = acc;
    }

    if (uFlashBlind > 0.01) {
        float blind = clamp(uFlashBlind * 0.42, 0.0, 1.0);
        vec2 radStep = centered * (0.028 * blind);
        vec3 glare = texture(uTex, clamp(sampleUv - radStep * 0.5, vec2(0.002), vec2(0.998))).rgb * 0.45 +
                     texture(uTex, clamp(sampleUv - radStep, vec2(0.002), vec2(0.998))).rgb * 0.35 +
                     rgb * 0.20;
        vec3 burnColor = (uReduceFlashing == 1) ? vec3(0.24, 0.25, 0.28) : vec3(0.96, 0.97, 1.0);
        float flashMix = (uReduceFlashing == 1) ? blind * 0.55 : blind * 0.90;
        rgb = mix(mix(rgb, glare, blind * 0.65), burnColor, clamp(flashMix, 0.0, 0.92));
    }

    if (uBodyCamEnabled == 1) {
        float lum = dot(rgb, vec3(0.299, 0.587, 0.114));
        rgb = mix(vec3(lum), rgb, 0.88);
        rgb = clamp((rgb - vec3(0.45)) * 1.10 + vec3(0.45), 0.0, 1.0);
        float scan = 0.988 + 0.012 * sin(vUv.y * 540.0 + uTimeSec * 8.0);
        float lensVig = 1.0 - smoothstep(0.55, 1.25, rAspect) * 0.42;
        rgb *= scan * lensVig;
    }

    if (uDamagePulse > 0.01) {
        float vig = smoothstep(0.28, 0.78, length(centered)) * clamp(uDamagePulse, 0.0, 0.65);
        rgb = mix(rgb, vec3(0.45, 0.02, 0.02), vig);
    }
    fragColor = vec4(rgb, 1.0);
}
"""
    }
}
