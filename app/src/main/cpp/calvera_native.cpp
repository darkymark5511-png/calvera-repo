#include <jni.h>
#include <cmath>
#include <cstdint>
#include <algorithm>

namespace {

inline float fastAbs(float v) {
    return v < 0.0f ? -v : v;
}

inline float rayAabbDistance(
    float ox, float oy, float oz,
    float dx, float dy, float dz,
    float minX, float minY, float minZ,
    float maxX, float maxY, float maxZ,
    float maxDist
) {
    float tmin = 0.0f;
    float tmax = maxDist;

    if (fastAbs(dx) < 1e-6f) {
        if (ox < minX || ox > maxX) return -1.0f;
    } else {
        float inv = 1.0f / dx;
        float t1 = (minX - ox) * inv;
        float t2 = (maxX - ox) * inv;
        if (t1 > t2) std::swap(t1, t2);
        tmin = std::max(tmin, t1);
        tmax = std::min(tmax, t2);
        if (tmin > tmax) return -1.0f;
    }

    if (fastAbs(dy) < 1e-6f) {
        if (oy < minY || oy > maxY) return -1.0f;
    } else {
        float inv = 1.0f / dy;
        float t1 = (minY - oy) * inv;
        float t2 = (maxY - oy) * inv;
        if (t1 > t2) std::swap(t1, t2);
        tmin = std::max(tmin, t1);
        tmax = std::min(tmax, t2);
        if (tmin > tmax) return -1.0f;
    }

    if (fastAbs(dz) < 1e-6f) {
        if (oz < minZ || oz > maxZ) return -1.0f;
    } else {
        float inv = 1.0f / dz;
        float t1 = (minZ - oz) * inv;
        float t2 = (maxZ - oz) * inv;
        if (t1 > t2) std::swap(t1, t2);
        tmin = std::max(tmin, t1);
        tmax = std::min(tmax, t2);
        if (tmin > tmax) return -1.0f;
    }
    return tmin;
}

inline float hash2D(int ix, int iy, int seed) {
    uint32_t h = static_cast<uint32_t>(ix) * 374761393u +
                 static_cast<uint32_t>(iy) * 668265263u +
                 static_cast<uint32_t>(seed) * 1442695041u;
    h = (h ^ (h >> 13)) * 1274126177u;
    h = h ^ (h >> 16);
    return static_cast<float>(h & 0x00FFFFFFu) / static_cast<float>(0x01000000u);
}

inline float valueNoise2D(float x, float y, int seed) {
    int ix = static_cast<int>(std::floor(x));
    int iy = static_cast<int>(std::floor(y));
    float fx = x - static_cast<float>(ix);
    float fy = y - static_cast<float>(iy);
    float ux = fx * fx * (3.0f - 2.0f * fx);
    float uy = fy * fy * (3.0f - 2.0f * fy);
    float n00 = hash2D(ix, iy, seed);
    float n10 = hash2D(ix + 1, iy, seed);
    float n01 = hash2D(ix, iy + 1, seed);
    float n11 = hash2D(ix + 1, iy + 1, seed);
    float nx0 = n00 + (n10 - n00) * ux;
    float nx1 = n01 + (n11 - n01) * ux;
    return nx0 + (nx1 - nx0) * uy;
}

} // namespace

extern "C" {

JNIEXPORT jfloat JNICALL
Java_com_example_core_NativeBridge_nativeRayBoxesClosest(
    JNIEnv* env,
    jobject /* this */,
    jfloat ox, jfloat oy, jfloat oz,
    jfloat dx, jfloat dy, jfloat dz,
    jfloat maxDist,
    jfloatArray boxesFlat,
    jint boxCount
) {
    if (boxesFlat == nullptr || boxCount <= 0 || maxDist <= 0.0f) return maxDist;
    jsize len = env->GetArrayLength(boxesFlat);
    if (len < boxCount * 6) return maxDist;

    jfloat* ptr = env->GetFloatArrayElements(boxesFlat, nullptr);
    if (ptr == nullptr) return maxDist;

    float closest = maxDist;
    for (int i = 0; i < boxCount; ++i) {
        const int base = i * 6;
        float t = rayAabbDistance(
            ox, oy, oz, dx, dy, dz,
            ptr[base], ptr[base + 1], ptr[base + 2],
            ptr[base + 3], ptr[base + 4], ptr[base + 5],
            closest
        );
        if (t >= 0.0f && t < closest) {
            closest = t;
        }
    }
    env->ReleaseFloatArrayElements(boxesFlat, ptr, JNI_ABORT);
    return closest;
}

JNIEXPORT jfloat JNICALL
Java_com_example_core_NativeBridge_nativeSphereSweepClearance(
    JNIEnv* env,
    jobject /* this */,
    jfloat ox, jfloat oy, jfloat oz,
    jfloat dx, float dy, float dz,
    jfloat maxDist,
    jfloat radius,
    jfloatArray boxesFlat,
    jint boxCount
) {
    if (maxDist <= 0.0f) return 0.0f;
    if (boxesFlat == nullptr || boxCount <= 0) return maxDist;
    jsize len = env->GetArrayLength(boxesFlat);
    if (len < boxCount * 6) return maxDist;

    jfloat* ptr = env->GetFloatArrayElements(boxesFlat, nullptr);
    if (ptr == nullptr) return maxDist;

    const float r = radius > 0.0f ? radius : 0.0f;
    float closest = maxDist;
    for (int i = 0; i < boxCount; ++i) {
        const int base = i * 6;
        float t = rayAabbDistance(
            ox, oy, oz, dx, dy, dz,
            ptr[base] - r, ptr[base + 1] - r, ptr[base + 2] - r,
            ptr[base + 3] + r, ptr[base + 4] + r, ptr[base + 5] + r,
            closest
        );
        if (t >= 0.0f && t < closest) {
            closest = t;
        }
    }
    env->ReleaseFloatArrayElements(boxesFlat, ptr, JNI_ABORT);
    return std::max(0.0f, closest - 0.02f);
}

JNIEXPORT void JNICALL
Java_com_example_core_NativeBridge_nativeFbmGrid(
    JNIEnv* env,
    jobject /* this */,
    jint width,
    jint height,
    jfloat scale,
    jint seed,
    jint octaves,
    jfloatArray outValues
) {
    if (outValues == nullptr || width <= 0 || height <= 0) return;
    jsize len = env->GetArrayLength(outValues);
    if (len < width * height) return;
    jfloat* out = env->GetFloatArrayElements(outValues, nullptr);
    if (out == nullptr) return;

    const int oct = std::clamp(octaves, 1, 6);
    const float invW = 1.0f / static_cast<float>(width);
    const float invH = 1.0f / static_cast<float>(height);

    for (int y = 0; y < height; ++y) {
        float ny = static_cast<float>(y) * invH * scale;
        for (int x = 0; x < width; ++x) {
            float nx = static_cast<float>(x) * invW * scale;
            float amp = 0.5f;
            float freq = 1.0f;
            float sum = 0.0f;
            float norm = 0.0f;
            for (int o = 0; o < oct; ++o) {
                sum += valueNoise2D(nx * freq, ny * freq, seed + o * 97) * amp;
                norm += amp;
                amp *= 0.5f;
                freq *= 2.03f;
            }
            out[y * width + x] = (norm > 0.0f) ? (sum / norm) : 0.0f;
        }
    }
    env->ReleaseFloatArrayElements(outValues, out, 0);
}

JNIEXPORT void JNICALL
Java_com_example_core_NativeBridge_nativeProcessTinnitusLowpass(
    JNIEnv* env,
    jobject /* this */,
    jshortArray pcm,
    jint count,
    jfloat strength
) {
    if (pcm == nullptr || count <= 1) return;
    jsize len = env->GetArrayLength(pcm);
    int n = std::min(static_cast<int>(len), static_cast<int>(count));
    jshort* data = env->GetShortArrayElements(pcm, nullptr);
    if (data == nullptr) return;

    float alpha = std::clamp(1.0f - strength * 0.85f, 0.08f, 1.0f);
    float prev = static_cast<float>(data[0]);
    for (int i = 1; i < n; ++i) {
        float cur = static_cast<float>(data[i]);
        prev = prev + alpha * (cur - prev);
        int clamped = std::clamp(static_cast<int>(prev), -32767, 32767);
        data[i] = static_cast<jshort>(clamped);
    }
    env->ReleaseShortArrayElements(pcm, data, 0);
}

JNIEXPORT void JNICALL
Java_com_example_core_NativeBridge_nativeNormalizeHumanVertices(
    JNIEnv* env,
    jobject /* this */,
    jfloatArray verticesFlat,
    jint vertexCount
) {
    if (verticesFlat == nullptr || vertexCount <= 0) return;
    jsize len = env->GetArrayLength(verticesFlat);
    if (len < vertexCount * 8) return;
    jfloat* v = env->GetFloatArrayElements(verticesFlat, nullptr);
    if (v == nullptr) return;

    float minX = 1e9f, minY = 1e9f, minZ = 1e9f;
    float maxX = -1e9f, maxY = -1e9f, maxZ = -1e9f;
    for (int i = 0; i < vertexCount; ++i) {
        const int b = i * 8;
        const float px = v[b];
        const float py = v[b + 1];
        const float pz = v[b + 2];
        if (px < minX) minX = px;
        if (px > maxX) maxX = px;
        if (py < minY) minY = py;
        if (py > maxY) maxY = py;
        if (pz < minZ) minZ = pz;
        if (pz > maxZ) maxZ = pz;
    }

    const float rawH = std::max(maxY - minY, 1e-4f);
    const float scale = 1.78f / rawH;
    const float cx = 0.5f * (minX + maxX);
    const float cz = 0.5f * (minZ + maxZ);

    // Detect if toes in bottom 12% of mesh protrude predominantly toward +Z (glTF forward)
    float footMinZ = 1e9f, footMaxZ = -1e9f;
    const float footThreshY = minY + rawH * 0.12f;
    for (int i = 0; i < vertexCount; ++i) {
        const int b = i * 8;
        if (v[b + 1] <= footThreshY) {
            const float pz = v[b + 2] - cz;
            if (pz < footMinZ) footMinZ = pz;
            if (pz > footMaxZ) footMaxZ = pz;
        }
    }
    const bool flipYaw180 = (footMaxZ > -footMinZ + 1e-4f);

    for (int i = 0; i < vertexCount; ++i) {
        const int b = i * 8;
        float x = (v[b] - cx) * scale;
        float y = (v[b + 1] - minY) * scale;
        float z = (v[b + 2] - cz) * scale;
        float nx = v[b + 3];
        float ny = v[b + 4];
        float nz = v[b + 5];
        if (flipYaw180) {
            x = -x;
            z = -z;
            nx = -nx;
            nz = -nz;
        }
        const float nLen = std::sqrt(nx * nx + ny * ny + nz * nz);
        if (nLen > 1e-6f) {
            const float inv = 1.0f / nLen;
            nx *= inv;
            ny *= inv;
            nz *= inv;
        } else {
            nx = 0.0f;
            ny = 1.0f;
            nz = 0.0f;
        }
        v[b] = x;
        v[b + 1] = y;
        v[b + 2] = z;
        v[b + 3] = nx;
        v[b + 4] = ny;
        v[b + 5] = nz;
    }
    env->ReleaseFloatArrayElements(verticesFlat, v, 0);
}

} // extern "C"
