#include <jni.h>
#include <algorithm>
#include <cmath>
#include <cstdint>
#include <vector>

extern "C" {

JNIEXPORT jstring JNICALL
Java_com_caly_studio_engine_nativecore_CalyNativeEngine_nativeVersion(
    JNIEnv* env,
    jobject
) {
    return env->NewStringUTF("CalyNative 0.1.0 (C++20)");
}

JNIEXPORT jfloatArray JNICALL
Java_com_caly_studio_engine_nativecore_CalyNativeEngine_nativeComputeWaveformPeaks(
    JNIEnv* env,
    jobject,
    jshortArray pcmSamples,
    jint bucketCount
) {
    if (pcmSamples == nullptr || bucketCount <= 0) {
        return env->NewFloatArray(0);
    }

    const jsize totalSamples = env->GetArrayLength(pcmSamples);
    if (totalSamples <= 0) {
        return env->NewFloatArray(0);
    }

    jshort* samples = env->GetShortArrayElements(pcmSamples, nullptr);
    if (samples == nullptr) {
        return env->NewFloatArray(0);
    }

    std::vector<jfloat> peaks(static_cast<size_t>(bucketCount), 0.0f);
    const double step = static_cast<double>(totalSamples) / static_cast<double>(bucketCount);
    float maxPeak = 1e-5f;

    for (int b = 0; b < bucketCount; ++b) {
        const jsize start = static_cast<jsize>(b * step);
        const jsize end = std::min(totalSamples, std::max(start + 1, static_cast<jsize>((b + 1) * step)));
        double sumSq = 0.0;
        float localPeak = 0.0f;
        for (jsize i = start; i < end; ++i) {
            const float norm = static_cast<float>(samples[i]) / 32768.0f;
            const float absVal = std::fabs(norm);
            if (absVal > localPeak) {
                localPeak = absVal;
            }
            sumSq += static_cast<double>(norm) * static_cast<double>(norm);
        }
        const double rms = std::sqrt(sumSq / static_cast<double>(std::max<jsize>(1, end - start)));
        const float blended = static_cast<float>(0.65 * localPeak + 0.35 * rms);
        peaks[static_cast<size_t>(b)] = blended;
        if (blended > maxPeak) {
            maxPeak = blended;
        }
    }

    env->ReleaseShortArrayElements(pcmSamples, samples, JNI_ABORT);

    const float invMax = 1.0f / maxPeak;
    for (float& p : peaks) {
        p = std::clamp(p * invMax, 0.04f, 1.0f);
    }

    jfloatArray out = env->NewFloatArray(bucketCount);
    if (out != nullptr) {
        env->SetFloatArrayRegion(out, 0, bucketCount, peaks.data());
    }
    return out;
}

JNIEXPORT jlongArray JNICALL
Java_com_caly_studio_engine_nativecore_CalyNativeEngine_nativeDetectBeatsMs(
    JNIEnv* env,
    jobject,
    jfloatArray peaks,
    jfloat bucketDurationMs,
    jfloat sensitivity
) {
    if (peaks == nullptr || bucketDurationMs <= 0.0f) {
        return env->NewLongArray(0);
    }
    const jsize count = env->GetArrayLength(peaks);
    if (count < 4) {
        return env->NewLongArray(0);
    }
    jfloat* data = env->GetFloatArrayElements(peaks, nullptr);
    if (data == nullptr) {
        return env->NewLongArray(0);
    }

    std::vector<jlong> beats;
    const int window = 6;
    const jlong minGapMs = 240;
    jlong lastBeatMs = -minGapMs;

    for (jsize i = 1; i < count - 1; ++i) {
        const jsize wStart = std::max<jsize>(0, i - window);
        const jsize wEnd = std::min<jsize>(count, i + window);
        float avg = 0.0f;
        for (jsize j = wStart; j < wEnd; ++j) {
            avg += data[j];
        }
        avg /= static_cast<float>(std::max<jsize>(1, wEnd - wStart));

        const float current = data[i];
        const jlong timestampMs = static_cast<jlong>(i * bucketDurationMs);
        if (current > data[i - 1] &&
            current >= data[i + 1] &&
            current > avg * sensitivity &&
            (timestampMs - lastBeatMs) >= minGapMs) {
            beats.push_back(timestampMs);
            lastBeatMs = timestampMs;
        }
    }

    env->ReleaseFloatArrayElements(peaks, data, JNI_ABORT);

    jlongArray out = env->NewLongArray(static_cast<jsize>(beats.size()));
    if (out != nullptr && !beats.empty()) {
        env->SetLongArrayRegion(out, 0, static_cast<jsize>(beats.size()), beats.data());
    }
    return out;
}

}
