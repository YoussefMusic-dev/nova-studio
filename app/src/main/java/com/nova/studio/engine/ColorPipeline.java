package com.nova.studio.engine;

/**
 * One fused per-pixel colour pass: filter preset + user adjustments + HSL bands + vignette.
 * Everything is derived from parameters at render time, so nothing is baked into the source.
 */
public final class ColorPipeline {

    private static final float[] BAND_CENTER = {0f, 30f, 60f, 120f, 180f, 240f, 285f, 320f};

    private ColorPipeline() {
    }

    /** Full pipeline: colour pass first, then the spatial passes it needs. */
    public static void apply(ImgBuffer buf, Adjust a) {
        if (a == null) return;
        if (a.colorActive()) colorPass(buf.px, buf.width, buf.height, a);
        if (a.spatialActive()) spatialPass(buf, a);
    }

    /** Colour only, for callers that already own the buffer dimensions. */
    public static void apply(int[] px, int w, int h, Adjust a) {
        if (a == null || !a.colorActive()) return;
        colorPass(px, w, h, a);
    }

    private static void spatialPass(ImgBuffer buf, Adjust a) {
        if (a.blur > 0.001f || a.backgroundBlur > 0.001f) {
            Blur.maskedBlur(buf, a.blur, Math.max(a.blur, a.backgroundBlur),
                    a.maskCx, a.maskCy, a.maskRx, a.maskRy, a.maskFeather);
        }
        if (a.sharpness > 0.001f) {
            Blur.unsharp(buf, a.sharpness * 1.1f, 1 + Math.round(a.sharpness * 2f));
        }
        if (a.clarity > 0.001f) {
            Blur.unsharp(buf, a.clarity * 0.55f, 4 + Math.round(a.clarity * 6f));
        }
    }

    private static void colorPass(int[] px, int w, int h, Adjust a) {
        Filters.Preset f = Filters.get(a.filterId);
        float t = clamp01(a.filterIntensity);
        float fSat = 1f + (f.sat - 1f) * t;
        float fCon = 1f + (f.contrast - 1f) * t;
        float fBri = 1f + (f.brightness - 1f) * t;
        float fTemp = f.temperature * t;
        float fFade = f.fade * t;

        float con = fCon * (1f + a.contrast);
        float sat = fSat * (1f + a.saturation);
        float bri = fBri * (float) Math.pow(2.0, a.brightness);
        float temp = clamp(fTemp + a.temperature, -1.5f, 1.5f);
        float sh = a.shadows;
        float hl = a.highlights;
        float vig = clamp01(a.vignette);
        boolean hslOn = a.hslActive();
        boolean toneOn = sh != 0 || hl != 0;
        float[] tmp = new float[3];

        float wbR = a.wbR;
        float wbG = a.wbG;
        float wbB = a.wbB;
        boolean wbOn = wbR != 1f || wbG != 1f || wbB != 1f;

        int[] lutMaster = null;
        int[] lutRed = null;
        int[] lutGreen = null;
        int[] lutBlue = null;
        boolean curvesOn = !a.curve.isIdentity();
        if (curvesOn) {
            if (!a.curve.master.isIdentity()) lutMaster = a.curve.master.lut();
            if (!a.curve.red.isIdentity()) lutRed = a.curve.red.lut();
            if (!a.curve.green.isIdentity()) lutGreen = a.curve.green.lut();
            if (!a.curve.blue.isIdentity()) lutBlue = a.curve.blue.lut();
        }

        for (int j = 0; j < h; j++) {
            float dy = ((j + 0.5f) / h) * 2f - 1f;
            int row = j * w;
            for (int i = 0; i < w; i++) {
                int idx = row + i;
                int p = px[idx];
                int alpha = p >>> 24;
                float R = (p >> 16) & 255;
                float G = (p >> 8) & 255;
                float B = p & 255;

                if (wbOn) {
                    R *= wbR;
                    G *= wbG;
                    B *= wbB;
                }
                if (fFade > 0f) {
                    float k = 1f - fFade;
                    float lift = fFade * 255f;
                    R = lift + R * k;
                    G = lift + G * k;
                    B = lift + B * k;
                }
                if (con != 1f) {
                    R = (R - 128f) * con + 128f;
                    G = (G - 128f) * con + 128f;
                    B = (B - 128f) * con + 128f;
                }
                if (bri != 1f) {
                    R *= bri;
                    G *= bri;
                    B *= bri;
                }
                if (sat != 1f) {
                    float luma = 0.2126f * R + 0.7152f * G + 0.0722f * B;
                    R = luma + (R - luma) * sat;
                    G = luma + (G - luma) * sat;
                    B = luma + (B - luma) * sat;
                }
                if (temp != 0f) {
                    R *= 1f + 0.28f * temp;
                    B *= 1f - 0.28f * temp;
                    G *= 1f + 0.04f * temp;
                }
                if (toneOn) {
                    float L = (0.2126f * R + 0.7152f * G + 0.0722f * B) / 255f;
                    if (L < 0f) L = 0f;
                    if (L > 1f) L = 1f;
                    if (sh != 0f) {
                        float amt = sh * (1f - L) * (1f - L) * 90f;
                        R += amt;
                        G += amt;
                        B += amt;
                    }
                    if (hl != 0f) {
                        float amt = hl * L * L * 90f;
                        R += amt;
                        G += amt;
                        B += amt;
                    }
                }
                if (curvesOn) {
                    int ri = clamp255(R);
                    int gi = clamp255(G);
                    int bi = clamp255(B);
                    if (lutRed != null) ri = lutRed[ri];
                    if (lutGreen != null) gi = lutGreen[gi];
                    if (lutBlue != null) bi = lutBlue[bi];
                    if (lutMaster != null) {
                        ri = lutMaster[ri];
                        gi = lutMaster[gi];
                        bi = lutMaster[bi];
                    }
                    R = ri;
                    G = gi;
                    B = bi;
                }
                if (vig > 0f) {
                    float dx = ((i + 0.5f) / w) * 2f - 1f;
                    float d = (float) Math.sqrt((dx * dx + dy * dy) * 0.5f);
                    float s = smooth(0.40f, 1.0f, d);
                    float k = 1f - vig * 0.85f * s;
                    R *= k;
                    G *= k;
                    B *= k;
                }
                if (hslOn) {
                    rgbToHsl(R, G, B, tmp);
                    float hd = tmp[0] * 360f;
                    float s0 = tmp[1];
                    float l0 = tmp[2];
                    float dh = 0f, ds = 0f, dl = 0f;
                    for (int b = 0; b < Adjust.BANDS; b++) {
                        float bw = bandWeight(hd, BAND_CENTER[b]);
                        if (bw <= 0f) continue;
                        dh += bw * a.hslHue[b];
                        ds += bw * a.hslSat[b];
                        dl += bw * a.hslLum[b];
                    }
                    hd += dh * 30f;
                    if (hd < 0f) hd += 360f;
                    if (hd >= 360f) hd -= 360f;
                    s0 = clamp01(s0 * (1f + ds));
                    l0 = clamp01(l0 + dl * 0.22f);
                    hslToRgb(hd / 360f, s0, l0, tmp);
                    R = tmp[0];
                    G = tmp[1];
                    B = tmp[2];
                }
                px[idx] = (alpha << 24) | (clamp255(R) << 16) | (clamp255(G) << 8) | clamp255(B);
            }
        }
    }

    static float bandWeight(float hue, float center) {
        float d = Math.abs(hue - center);
        if (d > 180f) d = 360f - d;
        if (d >= 60f) return 0f;
        return 1f - d / 60f;
    }

    static void rgbToHsl(float r, float g, float b, float[] out) {
        float rr = clamp255(r) / 255f;
        float gg = clamp255(g) / 255f;
        float bb = clamp255(b) / 255f;
        float max = Math.max(rr, Math.max(gg, bb));
        float min = Math.min(rr, Math.min(gg, bb));
        float l = (max + min) / 2f;
        float h, s;
        if (max == min) {
            h = 0f;
            s = 0f;
        } else {
            float d = max - min;
            s = l > 0.5f ? d / (2f - max - min) : d / (max + min);
            if (max == rr) {
                h = (gg - bb) / d + (gg < bb ? 6f : 0f);
            } else if (max == gg) {
                h = (bb - rr) / d + 2f;
            } else {
                h = (rr - gg) / d + 4f;
            }
            h /= 6f;
        }
        out[0] = h;
        out[1] = s;
        out[2] = l;
    }

    static void hslToRgb(float h, float s, float l, float[] out) {
        float r, g, b;
        if (s == 0f) {
            r = g = b = l;
        } else {
            float q = l < 0.5f ? l * (1f + s) : l + s - l * s;
            float p = 2f * l - q;
            r = hue2rgb(p, q, h + 1f / 3f);
            g = hue2rgb(p, q, h);
            b = hue2rgb(p, q, h - 1f / 3f);
        }
        out[0] = r * 255f;
        out[1] = g * 255f;
        out[2] = b * 255f;
    }

    private static float hue2rgb(float p, float q, float t) {
        if (t < 0f) t += 1f;
        if (t > 1f) t -= 1f;
        if (t < 1f / 6f) return p + (q - p) * 6f * t;
        if (t < 1f / 2f) return q;
        if (t < 2f / 3f) return p + (q - p) * (2f / 3f - t) * 6f;
        return p;
    }

    static float smooth(float edge0, float edge1, float x) {
        float t = (x - edge0) / (edge1 - edge0);
        if (t < 0f) t = 0f;
        if (t > 1f) t = 1f;
        return t * t * (3f - 2f * t);
    }

    static int clamp255(float v) {
        int i = (int) (v + 0.5f);
        if (i < 0) return 0;
        if (i > 255) return 255;
        return i;
    }

    static float clamp01(float v) {
        if (v < 0f) return 0f;
        if (v > 1f) return 1f;
        return v;
    }

    static float clamp(float v, float lo, float hi) {
        if (v < lo) return lo;
        if (v > hi) return hi;
        return v;
    }
}
