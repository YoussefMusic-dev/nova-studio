package com.nova.studio.engine;

/**
 * Spatial passes: box blur (used for sharpening), heavy creative blur done at reduced
 * scale then upsampled, masked background blur, and unsharp masking.
 */
public final class Blur {

    private Blur() {
    }

    public static int[] boxBlur(int[] src, int w, int h, int radius, int passes) {
        if (radius < 1 || passes < 1) return src.clone();
        int[] a = src.clone();
        int[] b = new int[w * h];
        for (int p = 0; p < passes; p++) {
            hPass(a, b, w, h, radius);
            vPass(b, a, w, h, radius);
        }
        return a;
    }

    private static void hPass(int[] src, int[] dst, int w, int h, int r) {
        int n = 2 * r + 1;
        for (int y = 0; y < h; y++) {
            int row = y * w;
            int rs = 0, gs = 0, bs = 0, as = 0;
            for (int i = -r; i <= r; i++) {
                int p = src[row + clamp(i, 0, w - 1)];
                as += (p >>> 24);
                rs += (p >> 16) & 255;
                gs += (p >> 8) & 255;
                bs += p & 255;
            }
            for (int x = 0; x < w; x++) {
                dst[row + x] = ((as / n) << 24) | ((rs / n) << 16) | ((gs / n) << 8) | (bs / n);
                int po = src[row + clamp(x + r + 1, 0, w - 1)];
                int pi = src[row + clamp(x - r, 0, w - 1)];
                as += (po >>> 24) - (pi >>> 24);
                rs += ((po >> 16) & 255) - ((pi >> 16) & 255);
                gs += ((po >> 8) & 255) - ((pi >> 8) & 255);
                bs += (po & 255) - (pi & 255);
            }
        }
    }

    private static void vPass(int[] src, int[] dst, int w, int h, int r) {
        int n = 2 * r + 1;
        for (int x = 0; x < w; x++) {
            int rs = 0, gs = 0, bs = 0, as = 0;
            for (int i = -r; i <= r; i++) {
                int p = src[clamp(i, 0, h - 1) * w + x];
                as += (p >>> 24);
                rs += (p >> 16) & 255;
                gs += (p >> 8) & 255;
                bs += p & 255;
            }
            for (int y = 0; y < h; y++) {
                dst[y * w + x] = ((as / n) << 24) | ((rs / n) << 16) | ((gs / n) << 8) | (bs / n);
                int po = src[clamp(y + r + 1, 0, h - 1) * w + x];
                int pi = src[clamp(y - r, 0, h - 1) * w + x];
                as += (po >>> 24) - (pi >>> 24);
                rs += ((po >> 16) & 255) - ((pi >> 16) & 255);
                gs += ((po >> 8) & 255) - ((pi >> 8) & 255);
                bs += (po & 255) - (pi & 255);
            }
        }
    }

    /** Downscale, blur, upscale: the cheap way to get a large, smooth blur. */
    public static ImgBuffer heavyBlur(ImgBuffer src, float amount) {
        float a = clamp01(amount);
        if (a <= 0.001f) return src.copy();
        int maxSide = 720;
        float scale = Math.min(1f, maxSide / (float) Math.max(src.width, src.height));
        int sw = Math.max(1, Math.round(src.width * scale));
        int sh = Math.max(1, Math.round(src.height * scale));
        ImgBuffer small = resample(src, sw, sh);
        int radius = Math.max(1, Math.round(a * 0.10f * Math.max(sw, sh)));
        int[] blurred = boxBlur(small.px, sw, sh, radius, 3);
        ImgBuffer bs = new ImgBuffer(sw, sh, blurred);
        return resample(bs, src.width, src.height);
    }

    public static ImgBuffer resample(ImgBuffer src, int w, int h) {
        if (w == src.width && h == src.height) return src.copy();
        ImgBuffer out = new ImgBuffer(w, h);
        double sx = (double) src.width / w;
        double sy = (double) src.height / h;
        for (int j = 0; j < h; j++) {
            double yy = (j + 0.5) * sy - 0.5;
            for (int i = 0; i < w; i++) {
                double xx = (i + 0.5) * sx - 0.5;
                out.px[j * w + i] = Geo.sampleBilinear(src.px, src.width, src.height, xx, yy);
            }
        }
        return out;
    }

    /** Unsharp mask: brings back detail lost in a soft photo. */
    public static void unsharp(ImgBuffer buf, float amount, int radius) {
        if (amount <= 0.001f) return;
        int[] blurred = boxBlur(buf.px, buf.width, buf.height, Math.max(1, radius), 1);
        int[] p = buf.px;
        for (int i = 0; i < p.length; i++) {
            int a = p[i] >>> 24;
            int r = (p[i] >> 16) & 255;
            int g = (p[i] >> 8) & 255;
            int b = p[i] & 255;
            int br = (blurred[i] >> 16) & 255;
            int bg = (blurred[i] >> 8) & 255;
            int bb = blurred[i] & 255;
            int nr = r + Math.round((r - br) * amount);
            int ng = g + Math.round((g - bg) * amount);
            int nb = b + Math.round((b - bb) * amount);
            p[i] = (a << 24) | (clamp255(nr) << 16) | (clamp255(ng) << 8) | clamp255(nb);
        }
    }

    /**
     * Full blur everywhere, stronger outside the subject ellipse: the offline
     * stand-in for portrait background blur. No AI, just a mask the user controls.
     */
    public static void maskedBlur(ImgBuffer buf, float inside, float outside,
                                  float cx, float cy, float rx, float ry, float feather) {
        float in = clamp01(inside);
        float out = clamp01(outside);
        if (in <= 0.001f && out <= 0.001f) return;
        ImgBuffer blurred = heavyBlur(buf, Math.max(in, out));
        int[] p = buf.px;
        int w = buf.width;
        int h = buf.height;
        float f = Math.max(0.01f, feather);
        for (int j = 0; j < h; j++) {
            float ny = (j + 0.5f) / h;
            for (int i = 0; i < w; i++) {
                float nx = (i + 0.5f) / w;
                float dx = (nx - cx) / Math.max(0.01f, rx);
                float dy = (ny - cy) / Math.max(0.01f, ry);
                float d = (float) Math.sqrt(dx * dx + dy * dy);
                float mask = ColorPipeline.smooth(1f - f, 1f + f, d);
                float t = in + (out - in) * mask;
                int src = p[j * w + i];
                int dst = blurred.px[j * w + i];
                int a = src >>> 24;
                int r = Math.round(((src >> 16) & 255) + (((dst >> 16) & 255) - ((src >> 16) & 255)) * t);
                int g = Math.round(((src >> 8) & 255) + (((dst >> 8) & 255) - ((src >> 8) & 255)) * t);
                int b = Math.round((src & 255) + ((dst & 255) - (src & 255)) * t);
                p[j * w + i] = (a << 24) | (clamp255(r) << 16) | (clamp255(g) << 8) | clamp255(b);
            }
        }
    }

    /** Gray-world white balance gains, as {r, g, b} multipliers. */
    public static float[] autoWhiteBalance(ImgBuffer buf) {
        double sr = 0, sg = 0, sb = 0;
        int n = 0;
        int step = Math.max(1, (buf.width * buf.height) / 20000);
        for (int i = 0; i < buf.px.length; i += step) {
            int p = buf.px[i];
            int r = (p >> 16) & 255;
            int g = (p >> 8) & 255;
            int b = p & 255;
            int mx = Math.max(r, Math.max(g, b));
            int mn = Math.min(r, Math.min(g, b));
            if (mx > 250 && mn > 240) continue; // ignore blown highlights
            if (mx < 12) continue;              // ignore crushed shadows
            sr += r;
            sg += g;
            sb += b;
            n++;
        }
        if (n == 0) return new float[]{1f, 1f, 1f};
        double mr = sr / n, mg = sg / n, mb = sb / n;
        double target = (mr + mg + mb) / 3.0;
        float gr = (float) (target / Math.max(1.0, mr));
        float gg = (float) (target / Math.max(1.0, mg));
        float gb = (float) (target / Math.max(1.0, mb));
        return new float[]{clamp(gr, 0.5f, 2f), clamp(gg, 0.5f, 2f), clamp(gb, 0.5f, 2f)};
    }

    static int clamp(int v, int lo, int hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    static int clamp255(int v) {
        return v < 0 ? 0 : (v > 255 ? 255 : v);
    }

    static float clamp01(float v) {
        return v < 0f ? 0f : (v > 1f ? 1f : v);
    }

    static float clamp(float v, float lo, float hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }
}
