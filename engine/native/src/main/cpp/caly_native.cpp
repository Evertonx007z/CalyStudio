#include <jni.h>
#include <algorithm>
#include <cmath>
#include <complex>
#include <cstdint>
#include <mutex>
#include <vector>
#ifdef _WIN32
#ifndef NOMINMAX
#define NOMINMAX
#endif
#include <windows.h>
#include <shobjidl.h>
#include <string>
#endif

namespace {

constexpr double kPi = 3.14159265358979323846;

void fftRadix2(std::vector<std::complex<double>>& a, bool inverse) {
    const size_t n = a.size();
    for (size_t i = 1, j = 0; i < n; ++i) {
        size_t bit = n >> 1;
        for (; j & bit; bit >>= 1) {
            j ^= bit;
        }
        j ^= bit;
        if (i < j) {
            std::swap(a[i], a[j]);
        }
    }
    for (size_t len = 2; len <= n; len <<= 1) {
        const double ang = 2.0 * kPi / static_cast<double>(len) * (inverse ? 1.0 : -1.0);
        const std::complex<double> wlen(std::cos(ang), std::sin(ang));
        for (size_t i = 0; i < n; i += len) {
            std::complex<double> w(1.0, 0.0);
            const size_t half = len >> 1;
            for (size_t j = 0; j < half; ++j) {
                const std::complex<double> u = a[i + j];
                const std::complex<double> v = a[i + j + half] * w;
                a[i + j] = u + v;
                a[i + j + half] = u - v;
                w *= wlen;
            }
        }
    }
    if (inverse) {
        const double invN = 1.0 / static_cast<double>(n);
        for (auto& x : a) {
            x *= invN;
        }
    }
}

struct Bluestein1920 {
    static constexpr size_t N = 1920;
    static constexpr size_t M = 4096;
    std::vector<std::complex<double>> chirp;
    std::vector<std::complex<double>> bFft;
    std::vector<float> hamming;
    std::vector<float> sqrtHann512;
    std::vector<std::vector<std::pair<int, float>>> melWeights;

    Bluestein1920() : chirp(N), bFft(M, {0.0, 0.0}), hamming(N), sqrtHann512(512), melWeights(60) {
        for (size_t k = 0; k < N; ++k) {
            const double angle = -kPi * static_cast<double>(k * k) / static_cast<double>(N);
            chirp[k] = std::complex<double>(std::cos(angle), std::sin(angle));
        }
        bFft[0] = std::conj(chirp[0]);
        for (size_t k = 1; k < N; ++k) {
            const auto c = std::conj(chirp[k]);
            bFft[k] = c;
            bFft[M - k] = c;
        }
        fftRadix2(bFft, false);

        for (size_t n = 0; n < N; ++n) {
            hamming[n] = static_cast<float>(0.54 - 0.46 * std::cos(2.0 * kPi * static_cast<double>(n) / static_cast<double>(N - 1)));
        }
        for (size_t n = 0; n < 512; ++n) {
            const double h = 0.5 - 0.5 * std::cos(2.0 * kPi * static_cast<double>(n) / 512.0);
            sqrtHann512[n] = static_cast<float>(std::sqrt(std::max(0.0, h)));
        }

        const double sr = 48000.0;
        const double lowMel = 1127.0 * std::log(1.0 + 20.0 / 700.0);
        const double highMel = 1127.0 * std::log(1.0 + (sr * 0.5) / 700.0);
        const int numBins = 60;
        const int numFftBins = static_cast<int>(N / 2 + 1);
        const double fftBinWidth = sr / static_cast<double>(N);
        std::vector<double> melPts(numBins + 2);
        for (int i = 0; i < numBins + 2; ++i) {
            melPts[i] = lowMel + (highMel - lowMel) * static_cast<double>(i) / static_cast<double>(numBins + 1);
        }
        for (int m = 0; m < numBins; ++m) {
            const double leftM = melPts[m];
            const double centerM = melPts[m + 1];
            const double rightM = melPts[m + 2];
            for (int k = 0; k < numFftBins; ++k) {
                const double freq = static_cast<double>(k) * fftBinWidth;
                const double binMel = 1127.0 * std::log(1.0 + freq / 700.0);
                double w = 0.0;
                if (binMel >= leftM && binMel <= centerM && centerM > leftM) {
                    w = (binMel - leftM) / (centerM - leftM);
                } else if (binMel > centerM && binMel <= rightM && rightM > centerM) {
                    w = (rightM - binMel) / (rightM - centerM);
                }
                if (w > 1e-6) {
                    melWeights[m].emplace_back(k, static_cast<float>(w));
                }
            }
        }
    }

    void fft(const std::vector<std::complex<double>>& in, std::vector<std::complex<double>>& out, std::vector<std::complex<double>>& buf, bool inverse) const {
        std::fill(buf.begin(), buf.end(), std::complex<double>(0.0, 0.0));
        for (size_t k = 0; k < N; ++k) {
            const auto sample = inverse ? std::conj(in[k]) : in[k];
            buf[k] = sample * chirp[k];
        }
        fftRadix2(buf, false);
        for (size_t k = 0; k < M; ++k) {
            buf[k] *= bFft[k];
        }
        fftRadix2(buf, true);
        const double scale = inverse ? (1.0 / static_cast<double>(N)) : 1.0;
        for (size_t k = 0; k < N; ++k) {
            auto val = buf[k] * chirp[k];
            if (inverse) {
                val = std::conj(val) * scale;
            }
            out[k] = val;
        }
    }
};

const Bluestein1920& getDspTables() {
    static const Bluestein1920 instance;
    return instance;
}

struct Biquad {
    double b0 = 1.0, b1 = 0.0, b2 = 0.0, a1 = 0.0, a2 = 0.0;
    double z1 = 0.0, z2 = 0.0;

    void setHighPass(double fs, double freq, double q = 0.7071) {
        const double w0 = 2.0 * kPi * freq / fs;
        const double cw = std::cos(w0);
        const double alpha = std::sin(w0) / (2.0 * q);
        const double a0 = 1.0 + alpha;
        b0 = ((1.0 + cw) * 0.5) / a0;
        b1 = (-(1.0 + cw)) / a0;
        b2 = ((1.0 + cw) * 0.5) / a0;
        a1 = (-2.0 * cw) / a0;
        a2 = (1.0 - alpha) / a0;
    }

    void setPeaking(double fs, double freq, double gainDb, double q) {
        const double A = std::pow(10.0, gainDb / 40.0);
        const double w0 = 2.0 * kPi * freq / fs;
        const double cw = std::cos(w0);
        const double alpha = std::sin(w0) / (2.0 * q);
        const double a0 = 1.0 + alpha / A;
        b0 = (1.0 + alpha * A) / a0;
        b1 = (-2.0 * cw) / a0;
        b2 = (1.0 - alpha * A) / a0;
        a1 = (-2.0 * cw) / a0;
        a2 = (1.0 - alpha / A) / a0;
    }

    void setLowShelf(double fs, double freq, double gainDb) {
        const double A = std::pow(10.0, gainDb / 40.0);
        const double w0 = 2.0 * kPi * freq / fs;
        const double cw = std::cos(w0);
        const double sw = std::sin(w0);
        const double alpha = sw * 0.5 * std::sqrt(2.0);
        const double twoSqrtAAlpha = 2.0 * std::sqrt(A) * alpha;
        const double a0 = (A + 1.0) + (A - 1.0) * cw + twoSqrtAAlpha;
        b0 = (A * ((A + 1.0) - (A - 1.0) * cw + twoSqrtAAlpha)) / a0;
        b1 = (2.0 * A * ((A - 1.0) - (A + 1.0) * cw)) / a0;
        b2 = (A * ((A + 1.0) - (A - 1.0) * cw - twoSqrtAAlpha)) / a0;
        a1 = (-2.0 * ((A - 1.0) + (A + 1.0) * cw)) / a0;
        a2 = ((A + 1.0) + (A - 1.0) * cw - twoSqrtAAlpha) / a0;
    }

    void setHighShelf(double fs, double freq, double gainDb) {
        const double A = std::pow(10.0, gainDb / 40.0);
        const double w0 = 2.0 * kPi * freq / fs;
        const double cw = std::cos(w0);
        const double sw = std::sin(w0);
        const double alpha = sw * 0.5 * std::sqrt(2.0);
        const double twoSqrtAAlpha = 2.0 * std::sqrt(A) * alpha;
        const double a0 = (A + 1.0) - (A - 1.0) * cw + twoSqrtAAlpha;
        b0 = (A * ((A + 1.0) + (A - 1.0) * cw + twoSqrtAAlpha)) / a0;
        b1 = (-2.0 * A * ((A - 1.0) + (A + 1.0) * cw)) / a0;
        b2 = (A * ((A + 1.0) + (A - 1.0) * cw - twoSqrtAAlpha)) / a0;
        a1 = (2.0 * ((A - 1.0) - (A + 1.0) * cw)) / a0;
        a2 = ((A + 1.0) - (A - 1.0) * cw - twoSqrtAAlpha) / a0;
    }

    inline double process(double x) {
        const double y = b0 * x + z1;
        z1 = b1 * x - a1 * y + z2;
        z2 = b2 * x - a2 * y;
        return y;
    }
};

}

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

JNIEXPORT void JNICALL
Java_com_caly_studio_engine_nativecore_CalyNativeEngine_nativeGtcrnExtractSpec(
    JNIEnv* env,
    jobject,
    jfloatArray inFrame512,
    jfloatArray outSpec514
) {
    if (inFrame512 == nullptr || outSpec514 == nullptr) return;
    if (env->GetArrayLength(inFrame512) < 512 || env->GetArrayLength(outSpec514) < 514) return;
    jfloat* inPtr = env->GetFloatArrayElements(inFrame512, nullptr);
    if (inPtr == nullptr) return;

    const auto& tables = getDspTables();
    std::vector<std::complex<double>> buf(512);
    for (int i = 0; i < 512; ++i) {
        buf[i] = std::complex<double>(static_cast<double>(inPtr[i]) * static_cast<double>(tables.sqrtHann512[i]), 0.0);
    }
    env->ReleaseFloatArrayElements(inFrame512, inPtr, JNI_ABORT);

    fftRadix2(buf, false);

    float spec[514];
    for (int k = 0; k < 257; ++k) {
        spec[k * 2] = static_cast<float>(buf[k].real());
        spec[k * 2 + 1] = static_cast<float>(buf[k].imag());
    }
    env->SetFloatArrayRegion(outSpec514, 0, 514, spec);
}

JNIEXPORT void JNICALL
Java_com_caly_studio_engine_nativecore_CalyNativeEngine_nativeGtcrnSynthesize(
    JNIEnv* env,
    jobject,
    jfloatArray enhSpec514,
    jfloatArray outFrame512
) {
    if (enhSpec514 == nullptr || outFrame512 == nullptr) return;
    if (env->GetArrayLength(enhSpec514) < 514 || env->GetArrayLength(outFrame512) < 512) return;
    jfloat* specPtr = env->GetFloatArrayElements(enhSpec514, nullptr);
    if (specPtr == nullptr) return;

    std::vector<std::complex<double>> buf(512);
    buf[0] = std::complex<double>(specPtr[0], 0.0);
    buf[256] = std::complex<double>(specPtr[256 * 2], 0.0);
    for (int k = 1; k < 256; ++k) {
        const double re = specPtr[k * 2];
        const double im = specPtr[k * 2 + 1];
        buf[k] = std::complex<double>(re, im);
        buf[512 - k] = std::complex<double>(re, -im);
    }
    env->ReleaseFloatArrayElements(enhSpec514, specPtr, JNI_ABORT);

    fftRadix2(buf, true);

    const auto& tables = getDspTables();
    float out[512];
    for (int i = 0; i < 512; ++i) {
        const float v = static_cast<float>(buf[i].real()) * tables.sqrtHann512[i];
        out[i] = std::isfinite(v) ? v : 0.0f;
    }
    env->SetFloatArrayRegion(outFrame512, 0, 512, out);
}

JNIEXPORT void JNICALL
Java_com_caly_studio_engine_nativecore_CalyNativeEngine_nativeMossComputeChunk(
    JNIEnv* env,
    jobject,
    jfloatArray chunkSamples,
    jint numFrames,
    jfloatArray outFbanks,
    jfloatArray outStftReal,
    jfloatArray outStftImag
) {
    if (chunkSamples == nullptr || outFbanks == nullptr || outStftReal == nullptr || outStftImag == nullptr) return;
    const jsize nSamples = env->GetArrayLength(chunkSamples);
    if (numFrames <= 0 || nSamples < 1920) return;

    jfloat* samples = env->GetFloatArrayElements(chunkSamples, nullptr);
    if (samples == nullptr) return;

    const auto& tables = getDspTables();
    constexpr int winLen = 1920;
    constexpr int hop = 384;
    constexpr int freqBins = 961;
    constexpr int melBins = 60;

    std::vector<float> fb(static_cast<size_t>(numFrames) * melBins, 0.0f);
    std::vector<float> stftR(static_cast<size_t>(numFrames) * freqBins, 0.0f);
    std::vector<float> stftI(static_cast<size_t>(numFrames) * freqBins, 0.0f);

    std::vector<std::complex<double>> inC(winLen);
    std::vector<std::complex<double>> outC(winLen);
    std::vector<std::complex<double>> workBuf(Bluestein1920::M);
    std::vector<double> powerSpec(freqBins);

    for (int t = 0; t < numFrames; ++t) {
        const int start = t * hop;
        for (int n = 0; n < winLen; ++n) {
            const int idx = start + n;
            const double x = (idx < nSamples) ? static_cast<double>(samples[idx]) : 0.0;
            inC[n] = std::complex<double>(x * static_cast<double>(tables.hamming[n]), 0.0);
        }
        tables.fft(inC, outC, workBuf, false);
        const size_t stftBase = static_cast<size_t>(t) * freqBins;
        for (int k = 0; k < freqBins; ++k) {
            stftR[stftBase + k] = static_cast<float>(outC[k].real());
            stftI[stftBase + k] = static_cast<float>(outC[k].imag());
        }

        double mean = 0.0;
        for (int n = 0; n < winLen; ++n) {
            const int idx = start + n;
            const double x = (idx < nSamples) ? static_cast<double>(samples[idx]) * 32768.0 : 0.0;
            mean += x;
        }
        mean /= static_cast<double>(winLen);

        double prev = 0.0;
        for (int n = 0; n < winLen; ++n) {
            const int idx = start + n;
            const double x = ((idx < nSamples) ? static_cast<double>(samples[idx]) * 32768.0 : 0.0) - mean;
            const double pre = (n == 0) ? (x - 0.97 * x) : (x - 0.97 * prev);
            prev = x;
            inC[n] = std::complex<double>(pre * static_cast<double>(tables.hamming[n]), 0.0);
        }
        tables.fft(inC, outC, workBuf, false);
        for (int k = 0; k < freqBins; ++k) {
            const double re = outC[k].real();
            const double im = outC[k].imag();
            powerSpec[k] = re * re + im * im;
        }

        const size_t fbBase = static_cast<size_t>(t) * melBins;
        for (int m = 0; m < melBins; ++m) {
            double energy = 0.0;
            for (const auto& kw : tables.melWeights[m]) {
                energy += powerSpec[kw.first] * static_cast<double>(kw.second);
            }
            fb[fbBase + m] = static_cast<float>(std::log(std::max(energy, 1.1920929e-7)));
        }
    }

    env->ReleaseFloatArrayElements(chunkSamples, samples, JNI_ABORT);

    std::vector<float> delta1(static_cast<size_t>(numFrames) * melBins, 0.0f);
    std::vector<float> delta2(static_cast<size_t>(numFrames) * melBins, 0.0f);
    auto computeDelta = [&](const std::vector<float>& src, std::vector<float>& dst) {
        for (int t = 0; t < numFrames; ++t) {
            for (int m = 0; m < melBins; ++m) {
                double acc = 0.0;
                for (int d = -2; d <= 2; ++d) {
                    const int tc = std::clamp<int>(t + d, 0, static_cast<int>(numFrames) - 1);
                    acc += static_cast<double>(d) * static_cast<double>(src[static_cast<size_t>(tc) * melBins + m]);
                }
                dst[static_cast<size_t>(t) * melBins + m] = static_cast<float>(acc / 10.0);
            }
        }
    };
    computeDelta(fb, delta1);
    computeDelta(delta1, delta2);

    std::vector<float> packed(static_cast<size_t>(numFrames) * 180);
    for (int t = 0; t < numFrames; ++t) {
        const size_t pBase = static_cast<size_t>(t) * 180;
        const size_t mBase = static_cast<size_t>(t) * melBins;
        for (int m = 0; m < melBins; ++m) {
            packed[pBase + m] = fb[mBase + m];
            packed[pBase + 60 + m] = delta1[mBase + m];
            packed[pBase + 120 + m] = delta2[mBase + m];
        }
    }

    env->SetFloatArrayRegion(outFbanks, 0, static_cast<jsize>(packed.size()), packed.data());
    env->SetFloatArrayRegion(outStftReal, 0, static_cast<jsize>(stftR.size()), stftR.data());
    env->SetFloatArrayRegion(outStftImag, 0, static_cast<jsize>(stftI.size()), stftI.data());
}

JNIEXPORT jfloatArray JNICALL
Java_com_caly_studio_engine_nativecore_CalyNativeEngine_nativeMossSynthesizeChunk(
    JNIEnv* env,
    jobject,
    jfloatArray stftReal,
    jfloatArray stftImag,
    jfloatArray mask,
    jint numFrames,
    jint outSampleCount
) {
    if (stftReal == nullptr || stftImag == nullptr || mask == nullptr || numFrames <= 0 || outSampleCount <= 0) {
        return env->NewFloatArray(0);
    }
    jfloat* sr = env->GetFloatArrayElements(stftReal, nullptr);
    jfloat* si = env->GetFloatArrayElements(stftImag, nullptr);
    jfloat* mk = env->GetFloatArrayElements(mask, nullptr);
    if (sr == nullptr || si == nullptr || mk == nullptr) {
        if (sr) env->ReleaseFloatArrayElements(stftReal, sr, JNI_ABORT);
        if (si) env->ReleaseFloatArrayElements(stftImag, si, JNI_ABORT);
        if (mk) env->ReleaseFloatArrayElements(mask, mk, JNI_ABORT);
        return env->NewFloatArray(0);
    }

    const auto& tables = getDspTables();
    constexpr int winLen = 1920;
    constexpr int hop = 384;
    constexpr int freqBins = 961;

    std::vector<double> outAcc(static_cast<size_t>(outSampleCount), 0.0);
    std::vector<double> winAcc(static_cast<size_t>(outSampleCount), 0.0);
    std::vector<std::complex<double>> inC(winLen);
    std::vector<std::complex<double>> outC(winLen);
    std::vector<std::complex<double>> workBuf(Bluestein1920::M);

    for (int t = 0; t < numFrames; ++t) {
        const size_t base = static_cast<size_t>(t) * freqBins;
        const double m0 = std::clamp(static_cast<double>(mk[base]), 0.0, 2.0);
        const double mN = std::clamp(static_cast<double>(mk[base + freqBins - 1]), 0.0, 2.0);
        inC[0] = std::complex<double>(static_cast<double>(sr[base]) * m0, 0.0);
        inC[freqBins - 1] = std::complex<double>(static_cast<double>(sr[base + freqBins - 1]) * mN, 0.0);
        for (int k = 1; k < freqBins - 1; ++k) {
            const double mVal = std::clamp(static_cast<double>(mk[base + k]), 0.0, 2.0);
            const double re = static_cast<double>(sr[base + k]) * mVal;
            const double im = static_cast<double>(si[base + k]) * mVal;
            inC[k] = std::complex<double>(re, im);
            inC[winLen - k] = std::complex<double>(re, -im);
        }
        tables.fft(inC, outC, workBuf, true);

        const int start = t * hop;
        for (int n = 0; n < winLen; ++n) {
            const int idx = start + n;
            if (idx >= outSampleCount) break;
            const double w = static_cast<double>(tables.hamming[n]);
            outAcc[idx] += outC[n].real() * w;
            winAcc[idx] += w * w;
        }
    }

    env->ReleaseFloatArrayElements(stftReal, sr, JNI_ABORT);
    env->ReleaseFloatArrayElements(stftImag, si, JNI_ABORT);
    env->ReleaseFloatArrayElements(mask, mk, JNI_ABORT);

    std::vector<jfloat> result(static_cast<size_t>(outSampleCount), 0.0f);
    for (int i = 0; i < outSampleCount; ++i) {
        const double denom = winAcc[i] > 1e-6 ? winAcc[i] : 1.0;
        const float v = static_cast<float>(outAcc[i] / denom);
        result[i] = std::isfinite(v) ? std::clamp(v, -1.5f, 1.5f) : 0.0f;
    }

    jfloatArray outArr = env->NewFloatArray(outSampleCount);
    if (outArr != nullptr) {
        env->SetFloatArrayRegion(outArr, 0, outSampleCount, result.data());
    }
    return outArr;
}

JNIEXPORT jshortArray JNICALL
Java_com_caly_studio_engine_nativecore_CalyNativeEngine_nativeApplyBroadcastVoiceChain(
    JNIEnv* env,
    jobject,
    jfloatArray dryPcm,
    jfloatArray wetPcm,
    jint sampleRate,
    jint presetOrdinal,
    jfloat strength
) {
    if (dryPcm == nullptr || wetPcm == nullptr || sampleRate <= 0) {
        return env->NewShortArray(0);
    }
    const jsize count = std::min(env->GetArrayLength(dryPcm), env->GetArrayLength(wetPcm));
    if (count <= 0) return env->NewShortArray(0);

    jfloat* dry = env->GetFloatArrayElements(dryPcm, nullptr);
    jfloat* wet = env->GetFloatArrayElements(wetPcm, nullptr);
    if (dry == nullptr || wet == nullptr) {
        if (dry) env->ReleaseFloatArrayElements(dryPcm, dry, JNI_ABORT);
        if (wet) env->ReleaseFloatArrayElements(wetPcm, wet, JNI_ABORT);
        return env->NewShortArray(0);
    }

    const double fs = static_cast<double>(sampleRate);
    Biquad hpf, warmth, mudCut, presence, air, deEssDetect, deEssDip;

    double compThresholdDb = -18.0;
    double compRatio = 3.0;
    double makeupGain = 1.45;
    double gateThreshold = 0.004;
    double deEssAmount = 0.35;

    switch (presetOrdinal) {
        case 1:
            hpf.setHighPass(fs, 75.0);
            warmth.setLowShelf(fs, 160.0, 1.0);
            mudCut.setPeaking(fs, 350.0, -1.0, 1.1);
            presence.setPeaking(fs, 3100.0, 1.4, 1.0);
            air.setHighShelf(fs, 9500.0, 0.8);
            compThresholdDb = -16.0;
            compRatio = 2.1;
            makeupGain = 1.22;
            gateThreshold = 0.002;
            deEssAmount = 0.25;
            break;
        case 2:
            hpf.setHighPass(fs, 100.0);
            warmth.setLowShelf(fs, 155.0, 1.8);
            mudCut.setPeaking(fs, 320.0, -2.8, 1.2);
            presence.setPeaking(fs, 3000.0, 2.5, 1.1);
            air.setHighShelf(fs, 9000.0, 0.5);
            compThresholdDb = -19.0;
            compRatio = 3.4;
            makeupGain = 1.50;
            gateThreshold = 0.009;
            deEssAmount = 0.42;
            break;
        case 3:
            hpf.setHighPass(fs, 95.0);
            warmth.setLowShelf(fs, 175.0, 2.2);
            mudCut.setPeaking(fs, 360.0, -2.0, 1.1);
            presence.setPeaking(fs, 3500.0, 3.4, 1.2);
            air.setHighShelf(fs, 10500.0, -1.2);
            compThresholdDb = -19.0;
            compRatio = 3.2;
            makeupGain = 1.48;
            gateThreshold = 0.006;
            deEssAmount = 0.40;
            break;
        default:
            hpf.setHighPass(fs, 82.0);
            warmth.setLowShelf(fs, 155.0, 2.8);
            mudCut.setPeaking(fs, 340.0, -2.2, 1.1);
            presence.setPeaking(fs, 3200.0, 3.1, 1.05);
            air.setHighShelf(fs, 9500.0, 1.5);
            compThresholdDb = -18.5;
            compRatio = 3.2;
            makeupGain = 1.52;
            gateThreshold = 0.005;
            deEssAmount = 0.38;
            break;
    }

    deEssDetect.setHighPass(fs, 5800.0, 0.9);
    deEssDip.setPeaking(fs, 7200.0, -6.0, 1.8);

    const double attackCoeff = std::exp(-1.0 / (0.006 * fs));
    const double releaseCoeff = std::exp(-1.0 / (0.095 * fs));
    const double gateRelease = std::exp(-1.0 / (0.140 * fs));
    const double mix = std::clamp(static_cast<double>(strength), 0.0, 1.0);

    double compEnv = 0.0;
    double gateEnv = 0.0;
    double sibEnv = 0.0;

    std::vector<jshort> out(static_cast<size_t>(count));
    for (jsize i = 0; i < count; ++i) {
        double x = static_cast<double>(wet[i]);
        if (!std::isfinite(x)) x = 0.0;

        x = hpf.process(x);
        x = warmth.process(x);
        x = mudCut.process(x);
        x = presence.process(x);
        x = air.process(x);

        const double sib = std::fabs(deEssDetect.process(x));
        sibEnv = (sib > sibEnv) ? (0.85 * sibEnv + 0.15 * sib) : (0.992 * sibEnv + 0.008 * sib);
        if (sibEnv > 0.045) {
            const double excess = std::clamp((sibEnv - 0.045) * 6.0, 0.0, 1.0) * deEssAmount;
            const double dipped = deEssDip.process(x);
            x = x * (1.0 - excess) + dipped * excess;
        } else {
            deEssDip.process(x);
        }

        const double absX = std::fabs(x);
        gateEnv = (absX > gateEnv) ? (0.92 * gateEnv + 0.08 * absX) : (gateRelease * gateEnv + (1.0 - gateRelease) * absX);
        if (gateEnv < gateThreshold) {
            const double g = std::clamp(gateEnv / gateThreshold, 0.0, 1.0);
            x *= (0.12 + 0.88 * g * g);
        }

        compEnv = (absX > compEnv) ? (attackCoeff * compEnv + (1.0 - attackCoeff) * absX)
                                   : (releaseCoeff * compEnv + (1.0 - releaseCoeff) * absX);
        const double envDb = 20.0 * std::log10(std::max(compEnv, 1e-6));
        double compGain = 1.0;
        if (envDb > compThresholdDb) {
            const double over = envDb - compThresholdDb;
            const double reduced = compThresholdDb + over / compRatio;
            compGain = std::pow(10.0, (reduced - envDb) / 20.0);
        }
        double mastered = x * compGain * makeupGain;

        const double dryVal = std::isfinite(dry[i]) ? static_cast<double>(dry[i]) : 0.0;
        double blended = dryVal * (1.0 - mix) + mastered * mix;

        if (std::fabs(blended) > 0.86) {
            const double sign = blended >= 0.0 ? 1.0 : -1.0;
            const double excess = std::fabs(blended) - 0.86;
            blended = sign * (0.86 + 0.125 * std::tanh(excess / 0.125));
        }
        blended = std::clamp(blended, -0.99, 0.99);
        out[i] = static_cast<jshort>(std::lrint(blended * 32767.0));
    }

    env->ReleaseFloatArrayElements(dryPcm, dry, JNI_ABORT);
    env->ReleaseFloatArrayElements(wetPcm, wet, JNI_ABORT);

    jshortArray outArr = env->NewShortArray(count);
    if (outArr != nullptr) {
        env->SetShortArrayRegion(outArr, 0, count, out.data());
    }
    return outArr;
}

static inline int reflectIndex(int i, int limit) {
    if (limit <= 1) return 0;
    while (i < 0 || i >= limit) {
        if (i < 0) i = -i;
        if (i >= limit) i = 2 * limit - 2 - i;
    }
    return i;
}

static inline float smoothRamp(float t) {
    const float c = std::clamp(t, 0.0f, 1.0f);
    return c * c * (3.0f - 2.0f * c);
}

static inline double lanczos3Weight(double x) {
    const double ax = std::fabs(x);
    if (ax < 1e-7) return 1.0;
    if (ax >= 3.0) return 0.0;
    const double pix = kPi * ax;
    return (std::sin(pix) / pix) * (std::sin(pix / 3.0) / (pix / 3.0));
}

JNIEXPORT void JNICALL
Java_com_caly_studio_engine_nativecore_CalyNativeEngine_nativeExtractRgbTileNchw(
    JNIEnv* env,
    jobject,
    jintArray argbPixels,
    jint imgW,
    jint imgH,
    jint tileX,
    jint tileY,
    jint tileW,
    jint tileH,
    jfloatArray outNchw
) {
    if (argbPixels == nullptr || outNchw == nullptr || imgW <= 0 || imgH <= 0 || tileW <= 0 || tileH <= 0) return;
    const size_t plane = static_cast<size_t>(tileW) * static_cast<size_t>(tileH);
    if (env->GetArrayLength(outNchw) < static_cast<jsize>(plane * 3)) return;

    jint* src = env->GetIntArrayElements(argbPixels, nullptr);
    if (src == nullptr) return;

    std::vector<float> buf(plane * 3);
    constexpr float inv255 = 1.0f / 255.0f;

    for (int ty = 0; ty < tileH; ++ty) {
        const int sy = reflectIndex(tileY + ty, imgH);
        const int rowOff = sy * imgW;
        const size_t outRow = static_cast<size_t>(ty) * static_cast<size_t>(tileW);
        for (int tx = 0; tx < tileW; ++tx) {
            const int sx = reflectIndex(tileX + tx, imgW);
            const uint32_t px = static_cast<uint32_t>(src[rowOff + sx]);
            const size_t idx = outRow + static_cast<size_t>(tx);
            buf[idx] = static_cast<float>((px >> 16) & 0xFFu) * inv255;
            buf[plane + idx] = static_cast<float>((px >> 8) & 0xFFu) * inv255;
            buf[plane * 2 + idx] = static_cast<float>(px & 0xFFu) * inv255;
        }
    }

    env->ReleaseIntArrayElements(argbPixels, src, JNI_ABORT);
    env->SetFloatArrayRegion(outNchw, 0, static_cast<jsize>(plane * 3), buf.data());
}

JNIEXPORT void JNICALL
Java_com_caly_studio_engine_nativecore_CalyNativeEngine_nativeAccumulateRgbTile(
    JNIEnv* env,
    jobject,
    jfloatArray tileNchw,
    jint tileW,
    jint tileH,
    jboolean downsample2x,
    jint dstX,
    jint dstY,
    jint outW,
    jint outH,
    jint featherLeft,
    jint featherTop,
    jint featherRight,
    jint featherBottom,
    jfloatArray accumRgb,
    jfloatArray accumWeight
) {
    if (tileNchw == nullptr || accumRgb == nullptr || accumWeight == nullptr) return;
    if (tileW <= 0 || tileH <= 0 || outW <= 0 || outH <= 0) return;

    const size_t plane = static_cast<size_t>(tileW) * static_cast<size_t>(tileH);
    const size_t totalOut = static_cast<size_t>(outW) * static_cast<size_t>(outH);
    if (env->GetArrayLength(tileNchw) < static_cast<jsize>(plane * 3)) return;
    if (env->GetArrayLength(accumRgb) < static_cast<jsize>(totalOut * 3)) return;
    if (env->GetArrayLength(accumWeight) < static_cast<jsize>(totalOut)) return;

    jfloat* tile = env->GetFloatArrayElements(tileNchw, nullptr);
    jfloat* accRgb = env->GetFloatArrayElements(accumRgb, nullptr);
    jfloat* accW = env->GetFloatArrayElements(accumWeight, nullptr);
    if (tile == nullptr || accRgb == nullptr || accW == nullptr) {
        if (tile) env->ReleaseFloatArrayElements(tileNchw, tile, JNI_ABORT);
        if (accRgb) env->ReleaseFloatArrayElements(accumRgb, accRgb, JNI_ABORT);
        if (accW) env->ReleaseFloatArrayElements(accumWeight, accW, JNI_ABORT);
        return;
    }

    const bool ds = (downsample2x == JNI_TRUE) && (tileW >= 2) && (tileH >= 2);
    const int effW = ds ? (tileW / 2) : tileW;
    const int effH = ds ? (tileH / 2) : tileH;

    std::vector<float> wxTable(static_cast<size_t>(effW), 1.0f);
    for (int tx = 0; tx < effW; ++tx) {
        float wx = 1.0f;
        if (featherLeft > 0 && tx < featherLeft) {
            wx = std::min(wx, smoothRamp((static_cast<float>(tx) + 0.5f) / static_cast<float>(featherLeft)));
        }
        if (featherRight > 0 && tx >= effW - featherRight) {
            wx = std::min(wx, smoothRamp((static_cast<float>(effW - 1 - tx) + 0.5f) / static_cast<float>(featherRight)));
        }
        wxTable[static_cast<size_t>(tx)] = wx;
    }

    for (int ty = 0; ty < effH; ++ty) {
        const int oy = dstY + ty;
        if (oy < 0 || oy >= outH) continue;
        float wy = 1.0f;
        if (featherTop > 0 && ty < featherTop) {
            wy = std::min(wy, smoothRamp((static_cast<float>(ty) + 0.5f) / static_cast<float>(featherTop)));
        }
        if (featherBottom > 0 && ty >= effH - featherBottom) {
            wy = std::min(wy, smoothRamp((static_cast<float>(effH - 1 - ty) + 0.5f) / static_cast<float>(featherBottom)));
        }
        const size_t outRow = static_cast<size_t>(oy) * static_cast<size_t>(outW);

        if (!ds) {
            const size_t tileRow = static_cast<size_t>(ty) * static_cast<size_t>(tileW);
            for (int tx = 0; tx < effW; ++tx) {
                const int ox = dstX + tx;
                if (ox < 0 || ox >= outW) continue;
                const float w = std::max(1e-4f, wxTable[static_cast<size_t>(tx)] * wy);
                const size_t tIdx = tileRow + static_cast<size_t>(tx);
                float r = tile[tIdx];
                float g = tile[plane + tIdx];
                float b = tile[plane * 2 + tIdx];
                r = std::isfinite(r) ? std::clamp(r, 0.0f, 1.0f) : 0.0f;
                g = std::isfinite(g) ? std::clamp(g, 0.0f, 1.0f) : 0.0f;
                b = std::isfinite(b) ? std::clamp(b, 0.0f, 1.0f) : 0.0f;

                const size_t oIdx = outRow + static_cast<size_t>(ox);
                const size_t rgbIdx = oIdx * 3;
                accRgb[rgbIdx] += r * w;
                accRgb[rgbIdx + 1] += g * w;
                accRgb[rgbIdx + 2] += b * w;
                accW[oIdx] += w;
            }
        } else {
            const size_t row0 = static_cast<size_t>(ty * 2) * static_cast<size_t>(tileW);
            const size_t row1 = static_cast<size_t>(ty * 2 + 1) * static_cast<size_t>(tileW);
            for (int tx = 0; tx < effW; ++tx) {
                const int ox = dstX + tx;
                if (ox < 0 || ox >= outW) continue;
                const float w = std::max(1e-4f, wxTable[static_cast<size_t>(tx)] * wy);
                const size_t x0 = static_cast<size_t>(tx * 2);
                const size_t x1 = x0 + 1;
                const size_t i00 = row0 + x0;
                const size_t i01 = row0 + x1;
                const size_t i10 = row1 + x0;
                const size_t i11 = row1 + x1;
                float r = 0.25f * (tile[i00] + tile[i01] + tile[i10] + tile[i11]);
                float g = 0.25f * (tile[plane + i00] + tile[plane + i01] + tile[plane + i10] + tile[plane + i11]);
                float b = 0.25f * (tile[plane * 2 + i00] + tile[plane * 2 + i01] + tile[plane * 2 + i10] + tile[plane * 2 + i11]);
                r = std::isfinite(r) ? std::clamp(r, 0.0f, 1.0f) : 0.0f;
                g = std::isfinite(g) ? std::clamp(g, 0.0f, 1.0f) : 0.0f;
                b = std::isfinite(b) ? std::clamp(b, 0.0f, 1.0f) : 0.0f;

                const size_t oIdx = outRow + static_cast<size_t>(ox);
                const size_t rgbIdx = oIdx * 3;
                accRgb[rgbIdx] += r * w;
                accRgb[rgbIdx + 1] += g * w;
                accRgb[rgbIdx + 2] += b * w;
                accW[oIdx] += w;
            }
        }
    }

    env->ReleaseFloatArrayElements(tileNchw, tile, JNI_ABORT);
    env->ReleaseFloatArrayElements(accumRgb, accRgb, 0);
    env->ReleaseFloatArrayElements(accumWeight, accW, 0);
}

JNIEXPORT jintArray JNICALL
Java_com_caly_studio_engine_nativecore_CalyNativeEngine_nativeFinalizeAccumRgbToArgb(
    JNIEnv* env,
    jobject,
    jfloatArray accumRgb,
    jfloatArray accumWeight,
    jint width,
    jint height
) {
    if (accumRgb == nullptr || accumWeight == nullptr || width <= 0 || height <= 0) {
        return env->NewIntArray(0);
    }
    const size_t total = static_cast<size_t>(width) * static_cast<size_t>(height);
    if (env->GetArrayLength(accumRgb) < static_cast<jsize>(total * 3) ||
        env->GetArrayLength(accumWeight) < static_cast<jsize>(total)) {
        return env->NewIntArray(0);
    }

    jfloat* accRgb = env->GetFloatArrayElements(accumRgb, nullptr);
    jfloat* accW = env->GetFloatArrayElements(accumWeight, nullptr);
    if (accRgb == nullptr || accW == nullptr) {
        if (accRgb) env->ReleaseFloatArrayElements(accumRgb, accRgb, JNI_ABORT);
        if (accW) env->ReleaseFloatArrayElements(accumWeight, accW, JNI_ABORT);
        return env->NewIntArray(0);
    }

    std::vector<jint> out(total);
    for (size_t i = 0; i < total; ++i) {
        const float w = accW[i] > 1e-6f ? (1.0f / accW[i]) : 1.0f;
        const size_t rgb = i * 3;
        const int r = std::clamp(static_cast<int>(std::lrint(accRgb[rgb] * w * 255.0f)), 0, 255);
        const int g = std::clamp(static_cast<int>(std::lrint(accRgb[rgb + 1] * w * 255.0f)), 0, 255);
        const int b = std::clamp(static_cast<int>(std::lrint(accRgb[rgb + 2] * w * 255.0f)), 0, 255);
        out[i] = static_cast<jint>(0xFF000000u | (static_cast<uint32_t>(r) << 16) | (static_cast<uint32_t>(g) << 8) | static_cast<uint32_t>(b));
    }

    env->ReleaseFloatArrayElements(accumRgb, accRgb, JNI_ABORT);
    env->ReleaseFloatArrayElements(accumWeight, accW, JNI_ABORT);

    jintArray arr = env->NewIntArray(static_cast<jsize>(total));
    if (arr != nullptr) {
        env->SetIntArrayRegion(arr, 0, static_cast<jsize>(total), out.data());
    }
    return arr;
}

JNIEXPORT jintArray JNICALL
Java_com_caly_studio_engine_nativecore_CalyNativeEngine_nativeResizeArgbLanczos3(
    JNIEnv* env,
    jobject,
    jintArray srcArgb,
    jint srcW,
    jint srcH,
    jint dstW,
    jint dstH
) {
    if (srcArgb == nullptr || srcW <= 0 || srcH <= 0 || dstW <= 0 || dstH <= 0) {
        return env->NewIntArray(0);
    }
    if (srcW == dstW && srcH == dstH) {
        const jsize len = static_cast<jsize>(static_cast<size_t>(srcW) * static_cast<size_t>(srcH));
        jintArray copy = env->NewIntArray(len);
        if (copy != nullptr) {
            jint* src = env->GetIntArrayElements(srcArgb, nullptr);
            if (src != nullptr) {
                env->SetIntArrayRegion(copy, 0, len, src);
                env->ReleaseIntArrayElements(srcArgb, src, JNI_ABORT);
            }
        }
        return copy;
    }

    jint* src = env->GetIntArrayElements(srcArgb, nullptr);
    if (src == nullptr) return env->NewIntArray(0);

    const double scaleX = static_cast<double>(srcW) / static_cast<double>(dstW);
    const double scaleY = static_cast<double>(srcH) / static_cast<double>(dstH);
    const double filterScaleX = std::max(1.0, scaleX);
    const double filterScaleY = std::max(1.0, scaleY);
    const double radiusX = 3.0 * filterScaleX;
    const double radiusY = 3.0 * filterScaleY;

    struct Contrib {
        int start;
        int count;
        std::vector<float> weights;
    };

    auto buildContribs = [](int sLen, int dLen, double scale, double fScale, double radius) {
        std::vector<Contrib> list(static_cast<size_t>(dLen));
        const double invFScale = 1.0 / fScale;
        for (int i = 0; i < dLen; ++i) {
            const double center = (static_cast<double>(i) + 0.5) * scale - 0.5;
            const int left = std::max(0, static_cast<int>(std::floor(center - radius)));
            const int right = std::min(sLen - 1, static_cast<int>(std::ceil(center + radius)));
            Contrib c;
            c.start = left;
            c.count = std::max(1, right - left + 1);
            c.weights.resize(static_cast<size_t>(c.count));
            double sum = 0.0;
            for (int k = 0; k < c.count; ++k) {
                const double w = lanczos3Weight((static_cast<double>(left + k) - center) * invFScale);
                c.weights[static_cast<size_t>(k)] = static_cast<float>(w);
                sum += w;
            }
            const float invSum = (std::fabs(sum) > 1e-6) ? static_cast<float>(1.0 / sum) : 1.0f;
            for (float& w : c.weights) {
                w *= invSum;
            }
            list[static_cast<size_t>(i)] = std::move(c);
        }
        return list;
    };

    const auto xContribs = buildContribs(srcW, dstW, scaleX, filterScaleX, radiusX);
    const auto yContribs = buildContribs(srcH, dstH, scaleY, filterScaleY, radiusY);

    std::vector<float> horiz(static_cast<size_t>(srcH) * static_cast<size_t>(dstW) * 4, 0.0f);
    constexpr float inv255 = 1.0f / 255.0f;

    for (int y = 0; y < srcH; ++y) {
        const size_t sRow = static_cast<size_t>(y) * static_cast<size_t>(srcW);
        const size_t hRow = static_cast<size_t>(y) * static_cast<size_t>(dstW) * 4;
        for (int dx = 0; dx < dstW; ++dx) {
            const auto& c = xContribs[static_cast<size_t>(dx)];
            float r = 0.0f, g = 0.0f, b = 0.0f, a = 0.0f;
            for (int k = 0; k < c.count; ++k) {
                const uint32_t px = static_cast<uint32_t>(src[sRow + static_cast<size_t>(c.start + k)]);
                const float alpha = static_cast<float>((px >> 24) & 0xFFu) * inv255;
                const float w = c.weights[static_cast<size_t>(k)];
                const float wa = w * alpha;
                r += static_cast<float>((px >> 16) & 0xFFu) * inv255 * wa;
                g += static_cast<float>((px >> 8) & 0xFFu) * inv255 * wa;
                b += static_cast<float>(px & 0xFFu) * inv255 * wa;
                a += wa;
            }
            const size_t hIdx = hRow + static_cast<size_t>(dx) * 4;
            horiz[hIdx] = r;
            horiz[hIdx + 1] = g;
            horiz[hIdx + 2] = b;
            horiz[hIdx + 3] = a;
        }
    }

    env->ReleaseIntArrayElements(srcArgb, src, JNI_ABORT);

    std::vector<jint> out(static_cast<size_t>(dstW) * static_cast<size_t>(dstH));
    for (int dy = 0; dy < dstH; ++dy) {
        const auto& c = yContribs[static_cast<size_t>(dy)];
        const size_t outRow = static_cast<size_t>(dy) * static_cast<size_t>(dstW);
        for (int dx = 0; dx < dstW; ++dx) {
            float r = 0.0f, g = 0.0f, b = 0.0f, a = 0.0f;
            for (int k = 0; k < c.count; ++k) {
                const size_t hIdx = (static_cast<size_t>(c.start + k) * static_cast<size_t>(dstW) + static_cast<size_t>(dx)) * 4;
                const float w = c.weights[static_cast<size_t>(k)];
                r += horiz[hIdx] * w;
                g += horiz[hIdx + 1] * w;
                b += horiz[hIdx + 2] * w;
                a += horiz[hIdx + 3] * w;
            }
            const float ca = std::clamp(a, 0.0f, 1.0f);
            float ur = 0.0f, ug = 0.0f, ub = 0.0f;
            if (ca > 1e-4f) {
                const float invA = 1.0f / ca;
                ur = std::clamp(r * invA, 0.0f, 1.0f);
                ug = std::clamp(g * invA, 0.0f, 1.0f);
                ub = std::clamp(b * invA, 0.0f, 1.0f);
            }
            const uint32_t ai = static_cast<uint32_t>(std::clamp(static_cast<int>(std::lrint(ca * 255.0f)), 0, 255));
            const uint32_t ri = static_cast<uint32_t>(std::clamp(static_cast<int>(std::lrint(ur * 255.0f)), 0, 255));
            const uint32_t gi = static_cast<uint32_t>(std::clamp(static_cast<int>(std::lrint(ug * 255.0f)), 0, 255));
            const uint32_t bi = static_cast<uint32_t>(std::clamp(static_cast<int>(std::lrint(ub * 255.0f)), 0, 255));
            out[outRow + static_cast<size_t>(dx)] = static_cast<jint>((ai << 24) | (ri << 16) | (gi << 8) | bi);
        }
    }

    jintArray outArr = env->NewIntArray(static_cast<jsize>(out.size()));
    if (outArr != nullptr) {
        env->SetIntArrayRegion(outArr, 0, static_cast<jsize>(out.size()), out.data());
    }
    return outArr;
}

JNIEXPORT jintArray JNICALL
Java_com_caly_studio_engine_nativecore_CalyNativeEngine_nativeFinishEnhancedImage(
    JNIEnv* env,
    jobject,
    jintArray origScaledArgb,
    jintArray aiScaledArgb,
    jint width,
    jint height,
    jint presetOrdinal,
    jfloat strength
) {
    if (origScaledArgb == nullptr || aiScaledArgb == nullptr || width <= 0 || height <= 0) {
        return env->NewIntArray(0);
    }
    const size_t total = static_cast<size_t>(width) * static_cast<size_t>(height);
    if (env->GetArrayLength(origScaledArgb) < static_cast<jsize>(total) ||
        env->GetArrayLength(aiScaledArgb) < static_cast<jsize>(total)) {
        return env->NewIntArray(0);
    }

    jint* orig = env->GetIntArrayElements(origScaledArgb, nullptr);
    jint* ai = env->GetIntArrayElements(aiScaledArgb, nullptr);
    if (orig == nullptr || ai == nullptr) {
        if (orig) env->ReleaseIntArrayElements(origScaledArgb, orig, JNI_ABORT);
        if (ai) env->ReleaseIntArrayElements(aiScaledArgb, ai, JNI_ABORT);
        return env->NewIntArray(0);
    }

    const float mix = std::clamp(strength, 0.0f, 1.0f);
    float sharpenAmt = 0.08f;
    float sharpenThreshold = 0.0f;
    float contrast = 1.0f;
    float vibrance = 1.0f;
    float warmth = 0.0f;

    switch (presetOrdinal) {
        case 1:
            sharpenAmt = 0.30f;
            contrast = 1.04f;
            vibrance = 1.03f;
            break;
        case 2:
            sharpenAmt = 0.14f;
            sharpenThreshold = 0.045f;
            contrast = 1.02f;
            warmth = 0.014f;
            break;
        case 3:
            sharpenAmt = 0.34f;
            contrast = 1.06f;
            vibrance = 1.09f;
            break;
        default:
            sharpenAmt = 0.08f;
            contrast = 1.01f;
            vibrance = 1.01f;
            break;
    }

    const float effSharpen = sharpenAmt * mix;
    const float effContrast = 1.0f + (contrast - 1.0f) * mix;
    const float effVibrance = 1.0f + (vibrance - 1.0f) * mix;
    const float effWarmth = warmth * mix;

    std::vector<float> baseRgb(total * 3);
    std::vector<float> luma(total);
    std::vector<uint8_t> alphaBuf(total);
    constexpr float inv255 = 1.0f / 255.0f;

    for (size_t i = 0; i < total; ++i) {
        const uint32_t op = static_cast<uint32_t>(orig[i]);
        const uint32_t ap = static_cast<uint32_t>(ai[i]);
        alphaBuf[i] = static_cast<uint8_t>((op >> 24) & 0xFFu);

        const float or_ = static_cast<float>((op >> 16) & 0xFFu) * inv255;
        const float og = static_cast<float>((op >> 8) & 0xFFu) * inv255;
        const float ob = static_cast<float>(op & 0xFFu) * inv255;

        const float ar = static_cast<float>((ap >> 16) & 0xFFu) * inv255;
        const float ag = static_cast<float>((ap >> 8) & 0xFFu) * inv255;
        const float ab = static_cast<float>(ap & 0xFFu) * inv255;

        const float r = or_ * (1.0f - mix) + ar * mix;
        const float g = og * (1.0f - mix) + ag * mix;
        const float b = ob * (1.0f - mix) + ab * mix;

        const size_t idx = i * 3;
        baseRgb[idx] = r;
        baseRgb[idx + 1] = g;
        baseRgb[idx + 2] = b;
        luma[i] = 0.2126f * r + 0.7152f * g + 0.0722f * b;
    }

    env->ReleaseIntArrayElements(origScaledArgb, orig, JNI_ABORT);
    env->ReleaseIntArrayElements(aiScaledArgb, ai, JNI_ABORT);

    std::vector<float> blurH(total);
    std::vector<float> blurLuma(total);
    if (effSharpen > 0.001f && width >= 3 && height >= 3) {
        for (int y = 0; y < height; ++y) {
            const size_t row = static_cast<size_t>(y) * static_cast<size_t>(width);
            blurH[row] = 0.75f * luma[row] + 0.25f * luma[row + 1];
            for (int x = 1; x < width - 1; ++x) {
                blurH[row + static_cast<size_t>(x)] = 0.25f * luma[row + static_cast<size_t>(x - 1)] +
                    0.50f * luma[row + static_cast<size_t>(x)] +
                    0.25f * luma[row + static_cast<size_t>(x + 1)];
            }
            blurH[row + static_cast<size_t>(width - 1)] = 0.25f * luma[row + static_cast<size_t>(width - 2)] +
                0.75f * luma[row + static_cast<size_t>(width - 1)];
        }
        for (int y = 0; y < height; ++y) {
            const int ym = std::max(0, y - 1);
            const int yp = std::min<int>(static_cast<int>(height) - 1, y + 1);
            const size_t rM = static_cast<size_t>(ym) * static_cast<size_t>(width);
            const size_t r0 = static_cast<size_t>(y) * static_cast<size_t>(width);
            const size_t rP = static_cast<size_t>(yp) * static_cast<size_t>(width);
            for (int x = 0; x < width; ++x) {
                blurLuma[r0 + static_cast<size_t>(x)] = 0.25f * blurH[rM + static_cast<size_t>(x)] +
                    0.50f * blurH[r0 + static_cast<size_t>(x)] +
                    0.25f * blurH[rP + static_cast<size_t>(x)];
            }
        }
    }

    std::vector<jint> out(total);
    for (size_t i = 0; i < total; ++i) {
        const size_t idx = i * 3;
        float r = baseRgb[idx];
        float g = baseRgb[idx + 1];
        float b = baseRgb[idx + 2];

        if (effSharpen > 0.001f && width >= 3 && height >= 3) {
            const float diff = luma[i] - blurLuma[i];
            if (std::fabs(diff) > sharpenThreshold) {
                const float delta = diff * effSharpen;
                r += delta;
                g += delta;
                b += delta;
            }
        }

        if (std::fabs(effContrast - 1.0f) > 0.001f) {
            r = (r - 0.5f) * effContrast + 0.5f;
            g = (g - 0.5f) * effContrast + 0.5f;
            b = (b - 0.5f) * effContrast + 0.5f;
        }

        if (std::fabs(effVibrance - 1.0f) > 0.001f) {
            const float l = 0.2126f * r + 0.7152f * g + 0.0722f * b;
            r = l + (r - l) * effVibrance;
            g = l + (g - l) * effVibrance;
            b = l + (b - l) * effVibrance;
        }

        if (std::fabs(effWarmth) > 0.0005f) {
            r += effWarmth;
            b -= effWarmth * 0.8f;
        }

        const uint32_t aiVal = static_cast<uint32_t>(alphaBuf[i]);
        const uint32_t ri = static_cast<uint32_t>(std::clamp(static_cast<int>(std::lrint(r * 255.0f)), 0, 255));
        const uint32_t gi = static_cast<uint32_t>(std::clamp(static_cast<int>(std::lrint(g * 255.0f)), 0, 255));
        const uint32_t bi = static_cast<uint32_t>(std::clamp(static_cast<int>(std::lrint(b * 255.0f)), 0, 255));
        out[i] = static_cast<jint>((aiVal << 24) | (ri << 16) | (gi << 8) | bi);
    }

    jintArray outArr = env->NewIntArray(static_cast<jsize>(total));
    if (outArr != nullptr) {
        env->SetIntArrayRegion(outArr, 0, static_cast<jsize>(total), out.data());
    }
    return outArr;
}

#ifdef _WIN32
static std::wstring jstringToWString(JNIEnv* env, jstring jstr) {
    if (jstr == nullptr) return L"";
    const jchar* chars = env->GetStringChars(jstr, nullptr);
    const jsize len = env->GetStringLength(jstr);
    std::wstring out;
    if (chars != nullptr && len > 0) {
        out.assign(reinterpret_cast<const wchar_t*>(chars), static_cast<size_t>(len));
    }
    if (chars != nullptr) {
        env->ReleaseStringChars(jstr, chars);
    }
    return out;
}

static jstring wstringToJString(JNIEnv* env, const std::wstring& ws) {
    return env->NewString(reinterpret_cast<const jchar*>(ws.data()), static_cast<jsize>(ws.size()));
}

JNIEXPORT jobjectArray JNICALL
Java_com_caly_studio_engine_nativecore_CalyNativeEngine_nativeWinOpenFiles(
    JNIEnv* env,
    jclass,
    jstring titleStr,
    jstring filterLabelStr,
    jstring filterSpecStr,
    jboolean multiSelect
) {
    const std::wstring title = jstringToWString(env, titleStr);
    const std::wstring filterLabel = jstringToWString(env, filterLabelStr);
    const std::wstring filterSpec = jstringToWString(env, filterSpecStr);

    const HRESULT hrInit = CoInitializeEx(nullptr, COINIT_APARTMENTTHREADED | COINIT_DISABLE_OLE1DDE);
    const bool didInit = SUCCEEDED(hrInit);

    std::vector<std::wstring> results;
    IFileOpenDialog* dialog = nullptr;
    HRESULT hr = CoCreateInstance(CLSID_FileOpenDialog, nullptr, CLSCTX_ALL, IID_PPV_ARGS(&dialog));
    if (SUCCEEDED(hr) && dialog != nullptr) {
        DWORD opts = 0;
        if (SUCCEEDED(dialog->GetOptions(&opts))) {
            opts |= FOS_FORCEFILESYSTEM | FOS_FILEMUSTEXIST | FOS_PATHMUSTEXIST;
            if (multiSelect == JNI_TRUE) {
                opts |= FOS_ALLOWMULTISELECT;
            }
            dialog->SetOptions(opts);
        }
        if (!title.empty()) {
            dialog->SetTitle(title.c_str());
        }
        if (!filterLabel.empty() && !filterSpec.empty()) {
            COMDLG_FILTERSPEC specs[2] = {
                { filterLabel.c_str(), filterSpec.c_str() },
                { L"Todos os arquivos (*.*)", L"*.*" }
            };
            dialog->SetFileTypes(2, specs);
            dialog->SetFileTypeIndex(1);
        }

        HWND owner = GetActiveWindow();
        if (SUCCEEDED(dialog->Show(owner))) {
            IShellItemArray* items = nullptr;
            if (SUCCEEDED(dialog->GetResults(&items)) && items != nullptr) {
                DWORD count = 0;
                if (SUCCEEDED(items->GetCount(&count))) {
                    for (DWORD i = 0; i < count; ++i) {
                        IShellItem* item = nullptr;
                        if (SUCCEEDED(items->GetItemAt(i, &item)) && item != nullptr) {
                            PWSTR path = nullptr;
                            if (SUCCEEDED(item->GetDisplayName(SIGDN_FILESYSPATH, &path)) && path != nullptr) {
                                results.emplace_back(path);
                                CoTaskMemFree(path);
                            }
                            item->Release();
                        }
                    }
                }
                items->Release();
            }
        }
        dialog->Release();
    }

    if (didInit) {
        CoUninitialize();
    }

    jclass stringClass = env->FindClass("java/lang/String");
    jobjectArray arr = env->NewObjectArray(static_cast<jsize>(results.size()), stringClass, nullptr);
    for (size_t i = 0; i < results.size(); ++i) {
        jstring s = wstringToJString(env, results[i]);
        env->SetObjectArrayElement(arr, static_cast<jsize>(i), s);
        env->DeleteLocalRef(s);
    }
    return arr;
}

JNIEXPORT jstring JNICALL
Java_com_caly_studio_engine_nativecore_CalyNativeEngine_nativeWinSaveFile(
    JNIEnv* env,
    jclass,
    jstring titleStr,
    jstring defaultDirStr,
    jstring defaultFileNameStr,
    jstring filterLabelStr,
    jstring filterSpecStr,
    jstring defaultExtStr
) {
    const std::wstring title = jstringToWString(env, titleStr);
    const std::wstring defaultDir = jstringToWString(env, defaultDirStr);
    const std::wstring defaultName = jstringToWString(env, defaultFileNameStr);
    const std::wstring filterLabel = jstringToWString(env, filterLabelStr);
    const std::wstring filterSpec = jstringToWString(env, filterSpecStr);
    const std::wstring defaultExt = jstringToWString(env, defaultExtStr);

    const HRESULT hrInit = CoInitializeEx(nullptr, COINIT_APARTMENTTHREADED | COINIT_DISABLE_OLE1DDE);
    const bool didInit = SUCCEEDED(hrInit);

    std::wstring savedPath;
    IFileSaveDialog* dialog = nullptr;
    HRESULT hr = CoCreateInstance(CLSID_FileSaveDialog, nullptr, CLSCTX_ALL, IID_PPV_ARGS(&dialog));
    if (SUCCEEDED(hr) && dialog != nullptr) {
        DWORD opts = 0;
        if (SUCCEEDED(dialog->GetOptions(&opts))) {
            opts |= FOS_FORCEFILESYSTEM | FOS_OVERWRITEPROMPT | FOS_PATHMUSTEXIST;
            dialog->SetOptions(opts);
        }
        if (!title.empty()) {
            dialog->SetTitle(title.c_str());
        }
        if (!defaultName.empty()) {
            dialog->SetFileName(defaultName.c_str());
        }
        if (!defaultExt.empty()) {
            dialog->SetDefaultExtension(defaultExt.c_str());
        }
        if (!defaultDir.empty()) {
            IShellItem* folder = nullptr;
            if (SUCCEEDED(SHCreateItemFromParsingName(defaultDir.c_str(), nullptr, IID_PPV_ARGS(&folder))) && folder != nullptr) {
                dialog->SetFolder(folder);
                folder->Release();
            }
        }
        if (!filterLabel.empty() && !filterSpec.empty()) {
            COMDLG_FILTERSPEC specs[2] = {
                { filterLabel.c_str(), filterSpec.c_str() },
                { L"Todos os arquivos (*.*)", L"*.*" }
            };
            dialog->SetFileTypes(2, specs);
            dialog->SetFileTypeIndex(1);
        }

        HWND owner = GetActiveWindow();
        if (SUCCEEDED(dialog->Show(owner))) {
            IShellItem* item = nullptr;
            if (SUCCEEDED(dialog->GetResult(&item)) && item != nullptr) {
                PWSTR path = nullptr;
                if (SUCCEEDED(item->GetDisplayName(SIGDN_FILESYSPATH, &path)) && path != nullptr) {
                    savedPath.assign(path);
                    CoTaskMemFree(path);
                }
                item->Release();
            }
        }
        dialog->Release();
    }

    if (didInit) {
        CoUninitialize();
    }

    if (savedPath.empty()) return nullptr;
    return wstringToJString(env, savedPath);
}
#endif

}
