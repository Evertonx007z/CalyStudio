#include <jni.h>
#include <algorithm>
#include <cmath>
#include <complex>
#include <cstdint>
#include <mutex>
#include <vector>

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
                    const int tc = std::clamp(t + d, 0, numFrames - 1);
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

}
