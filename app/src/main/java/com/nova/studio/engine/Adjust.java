package com.nova.studio.engine;

/** Non-destructive colour parameters of one layer. Stored as numbers, never as pixels. */
public final class Adjust {
    public float brightness;   // -1..1
    public float contrast;     // -1..1
    public float saturation;   // -1..1
    public float temperature;  // -1 (cold) .. 1 (warm)
    public float highlights;   // -1..1
    public float shadows;      // -1..1
    public float vignette;     // 0..1
    public int filterId;       // index into Filters.PRESETS
    public float filterIntensity = 1f;

    // white balance gains (1 = unchanged), set by the auto white balance action
    public float wbR = 1f;
    public float wbG = 1f;
    public float wbB = 1f;

    // spatial passes
    public float blur;          // 0..1 blur everywhere
    public float backgroundBlur; // 0..1 blur outside the subject ellipse
    public float sharpness;     // 0..1
    public float clarity;       // 0..1
    public float maskCx = 0.5f;
    public float maskCy = 0.45f;
    public float maskRx = 0.42f;
    public float maskRy = 0.58f;
    public float maskFeather = 0.3f;

    public final Curve curve = new Curve();

    public static final int BANDS = 8;
    public final float[] hslHue = new float[BANDS];
    public final float[] hslSat = new float[BANDS];
    public final float[] hslLum = new float[BANDS];

    public Adjust() {
    }

    public Adjust copy() {
        Adjust a = new Adjust();
        a.brightness = brightness;
        a.contrast = contrast;
        a.saturation = saturation;
        a.temperature = temperature;
        a.highlights = highlights;
        a.shadows = shadows;
        a.vignette = vignette;
        a.filterId = filterId;
        a.filterIntensity = filterIntensity;
        a.wbR = wbR;
        a.wbG = wbG;
        a.wbB = wbB;
        a.blur = blur;
        a.backgroundBlur = backgroundBlur;
        a.sharpness = sharpness;
        a.clarity = clarity;
        a.maskCx = maskCx;
        a.maskCy = maskCy;
        a.maskRx = maskRx;
        a.maskRy = maskRy;
        a.maskFeather = maskFeather;
        a.copyCurveFrom(curve);
        System.arraycopy(hslHue, 0, a.hslHue, 0, BANDS);
        System.arraycopy(hslSat, 0, a.hslSat, 0, BANDS);
        System.arraycopy(hslLum, 0, a.hslLum, 0, BANDS);
        return a;
    }

    private void copyCurveFrom(Curve from) {
        copyChannel(from.master, curve.master);
        copyChannel(from.red, curve.red);
        copyChannel(from.green, curve.green);
        copyChannel(from.blue, curve.blue);
    }

    private static void copyChannel(Curve.Channel from, Curve.Channel to) {
        to.count = from.count;
        System.arraycopy(from.xs, 0, to.xs, 0, from.count);
        System.arraycopy(from.ys, 0, to.ys, 0, from.count);
    }

    public void reset() {
        brightness = 0; contrast = 0; saturation = 0; temperature = 0;
        highlights = 0; shadows = 0; vignette = 0;
        filterId = 0; filterIntensity = 1f;
        wbR = 1f; wbG = 1f; wbB = 1f;
        blur = 0; backgroundBlur = 0; sharpness = 0; clarity = 0;
        maskCx = 0.5f; maskCy = 0.45f; maskRx = 0.42f; maskRy = 0.58f; maskFeather = 0.3f;
        curve.reset();
        for (int i = 0; i < BANDS; i++) { hslHue[i] = 0; hslSat[i] = 0; hslLum[i] = 0; }
    }

    public boolean hslActive() {
        for (int i = 0; i < BANDS; i++) {
            if (hslHue[i] != 0 || hslSat[i] != 0 || hslLum[i] != 0) return true;
        }
        return false;
    }

    public boolean colorActive() {
        return brightness != 0 || contrast != 0 || saturation != 0 || temperature != 0
                || highlights != 0 || shadows != 0 || vignette != 0
                || wbR != 1f || wbG != 1f || wbB != 1f
                || (filterId != 0 && filterIntensity > 0) || hslActive() || !curve.isIdentity();
    }

    public boolean spatialActive() {
        return blur > 0.001f || backgroundBlur > 0.001f || sharpness > 0.001f || clarity > 0.001f;
    }

    public boolean isNeutral() {
        return !colorActive() && !spatialActive();
    }
}
