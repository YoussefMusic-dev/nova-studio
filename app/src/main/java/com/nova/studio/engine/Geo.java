package com.nova.studio.engine;

/**
 * Geometry stage: flip -> rotate(any angle) -> crop.
 * The crop rectangle is stored normalized inside the rotated bounding box, so the
 * same document renders at preview size and at full export size.
 */
public final class Geo {

    /** Rotated bounding box size {w, h} for an w x h image rotated by deg degrees. */
    public static float[] rotatedBounds(int w, int h, float deg) {
        double a = Math.toRadians(deg);
        double c = Math.abs(Math.cos(a));
        double s = Math.abs(Math.sin(a));
        return new float[]{(float) (w * c + h * s), (float) (w * s + h * c)};
    }

    /**
     * Largest centered crop with the given aspect ratio that fits inside the rotated image.
     * aspect = width / height, or <= 0 for the largest rectangle of any shape.
     * Returns {left, top, w, h} normalized inside the rotated bounding box.
     */
    public static float[] centeredMaxCrop(int w, int h, float deg, float aspect) {
        float[] b = rotatedBounds(w, h, deg);
        double rw = b[0], rh = b[1];
        double a = Math.toRadians(deg);
        double c = Math.abs(Math.cos(a));
        double s = Math.abs(Math.sin(a));
        double hw, hh;
        if (aspect > 0) {
            double ha = Math.min(w / (2.0 * (c + s / aspect)), h / (2.0 * (s + c / aspect)));
            hw = ha;
            hh = ha / aspect;
        } else if (s < 1e-6 || c < 1e-6) {
            hw = rw / 2.0;
            hh = rh / 2.0;
        } else {
            // maximize a*b subject to a*c + b*s <= w/2 and a*s + b*c <= h/2
            double hi = Math.min(w / (2.0 * c), h / (2.0 * s));
            double lo = 0.0;
            for (int i = 0; i < 200; i++) {
                double m1 = lo + (hi - lo) / 3.0;
                double m2 = hi - (hi - lo) / 3.0;
                if (area(m1, c, s, w, h) < area(m2, c, s, w, h)) lo = m1; else hi = m2;
            }
            hw = (lo + hi) / 2.0;
            hh = halfHeight(hw, c, s, w, h);
        }
        double nw = 2 * hw / rw, nh = 2 * hh / rh;
        if (nw > 1) nw = 1;
        if (nh > 1) nh = 1;
        return new float[]{(float) ((1 - nw) / 2.0), (float) ((1 - nh) / 2.0), (float) nw, (float) nh};
    }

    private static double halfHeight(double a, double c, double s, double w, double h) {
        double b1 = (w / 2.0 - a * c) / s;
        double b2 = (h / 2.0 - a * s) / c;
        return Math.max(0, Math.min(b1, b2));
    }

    private static double area(double a, double c, double s, double w, double h) {
        return a * halfHeight(a, c, s, w, h);
    }

    /** Render the document geometry into an output buffer of the requested size. */
    public static ImgBuffer render(ImgBuffer src, float deg, boolean flipH, boolean flipV,
                                   float[] cropNorm, int outW, int outH) {
        if (outW < 1) outW = 1;
        if (outH < 1) outH = 1;
        float[] b = rotatedBounds(src.width, src.height, deg);
        double rw = b[0], rh = b[1];
        double cx = cropNorm[0] * rw, cy = cropNorm[1] * rh;
        double cw = cropNorm[2] * rw, ch = cropNorm[3] * rh;
        double ang = Math.toRadians(deg);
        double c = Math.cos(ang), s = Math.sin(ang);
        double sw = src.width, sh = src.height;
        int[] out = new int[outW * outH];
        int[] sp = src.px;
        double stepX = cw / outW, stepY = ch / outH;
        for (int j = 0; j < outH; j++) {
            double v = cy + (j + 0.5) * stepY;
            double dy = v - rh / 2.0;
            int row = j * outW;
            for (int i = 0; i < outW; i++) {
                double u = cx + (i + 0.5) * stepX;
                double dx = u - rw / 2.0;
                double x = dx * c + dy * s + sw / 2.0;
                double y = -dx * s + dy * c + sh / 2.0;
                if (flipH) x = sw - x;
                if (flipV) y = sh - y;
                out[row + i] = sampleBilinear(sp, src.width, src.height, x - 0.5, y - 0.5);
            }
        }
        return new ImgBuffer(outW, outH, out);
    }

    /** Same as render, but first undoes a perspective quad (null or neutral means none). */
    public static ImgBuffer render(ImgBuffer src, float deg, boolean flipH, boolean flipV,
                                   float[] cropNorm, float[] quad, int outW, int outH) {
        if (quad == null || Homography.isNeutral(quad, src.width, src.height, 0.5f)) {
            return render(src, deg, flipH, flipV, cropNorm, outW, outH);
        }
        if (outW < 1) outW = 1;
        if (outH < 1) outH = 1;
        double[] h = Homography.rectToQuad(src.width, src.height, quad);
        float[] b = rotatedBounds(src.width, src.height, deg);
        double rw = b[0], rh = b[1];
        double cx = cropNorm[0] * rw, cy = cropNorm[1] * rh;
        double cw = cropNorm[2] * rw, ch = cropNorm[3] * rh;
        double ang = Math.toRadians(deg);
        double c = Math.cos(ang), s = Math.sin(ang);
        double sw = src.width, sh = src.height;
        int[] out = new int[outW * outH];
        double[] uv = new double[2];
        double stepX = cw / outW, stepY = ch / outH;
        for (int j = 0; j < outH; j++) {
            double v = cy + (j + 0.5) * stepY;
            double dy = v - rh / 2.0;
            int row = j * outW;
            for (int i = 0; i < outW; i++) {
                double u = cx + (i + 0.5) * stepX;
                double dx = u - rw / 2.0;
                double x = dx * c + dy * s + sw / 2.0;
                double y = -dx * s + dy * c + sh / 2.0;
                if (flipH) x = sw - x;
                if (flipV) y = sh - y;
                if (!Homography.apply(h, x, y, uv)) {
                    out[row + i] = 0;
                    continue;
                }
                out[row + i] = sampleBilinear(src.px, src.width, src.height, uv[0] - 0.5, uv[1] - 0.5);
            }
        }
        return new ImgBuffer(outW, outH, out);
    }

    /**
     * Auto crop for uniform borders: strips rows and columns that are one flat colour
     * from each side. Returns the crop normalized in the unrotated image {l,t,w,h}.
     */
    public static float[] autoTrim(ImgBuffer b, int tolerance) {
        int w = b.width, h = b.height;
        int top = 0, bottom = h - 1, left = 0, right = w - 1;
        while (top < bottom && rowFlat(b, top, tolerance)) top++;
        while (bottom > top && rowFlat(b, bottom, tolerance)) bottom--;
        while (left < right && colFlat(b, left, tolerance)) left++;
        while (right > left && colFlat(b, right, tolerance)) right--;
        float nw = (right - left + 1f) / w;
        float nh = (bottom - top + 1f) / h;
        if (nw < 0.15f || nh < 0.15f) return new float[]{0f, 0f, 1f, 1f};
        return new float[]{left / (float) w, top / (float) h, nw, nh};
    }

    private static boolean rowFlat(ImgBuffer b, int y, int tol) {
        int base = b.px[y * b.width];
        for (int x = 1; x < b.width; x++) {
            if (!close(base, b.px[y * b.width + x], tol)) return false;
        }
        return true;
    }

    private static boolean colFlat(ImgBuffer b, int x, int tol) {
        int base = b.px[x];
        for (int y = 1; y < b.height; y++) {
            if (!close(base, b.px[y * b.width + x], tol)) return false;
        }
        return true;
    }

    private static boolean close(int p, int q, int tol) {
        return Math.abs(((p >> 16) & 255) - ((q >> 16) & 255)) <= tol
                && Math.abs(((p >> 8) & 255) - ((q >> 8) & 255)) <= tol
                && Math.abs((p & 255) - (q & 255)) <= tol;
    }

    static int sampleBilinear(int[] p, int w, int h, double x, double y) {
        if (x < -0.5 || y < -0.5 || x > w - 0.5 || y > h - 0.5) return 0;
        int x0 = (int) Math.floor(x), y0 = (int) Math.floor(y);
        double fx = x - x0, fy = y - y0;
        int x1 = x0 + 1, y1 = y0 + 1;
        if (x0 < 0) x0 = 0;
        if (y0 < 0) y0 = 0;
        if (x1 < 0) x1 = 0;
        if (y1 < 0) y1 = 0;
        if (x0 > w - 1) x0 = w - 1;
        if (y0 > h - 1) y0 = h - 1;
        if (x1 > w - 1) x1 = w - 1;
        if (y1 > h - 1) y1 = h - 1;
        int p00 = p[y0 * w + x0], p10 = p[y0 * w + x1], p01 = p[y1 * w + x0], p11 = p[y1 * w + x1];
        double w00 = (1 - fx) * (1 - fy), w10 = fx * (1 - fy), w01 = (1 - fx) * fy, w11 = fx * fy;
        int a = (int) (((p00 >>> 24) & 255) * w00 + ((p10 >>> 24) & 255) * w10
                + ((p01 >>> 24) & 255) * w01 + ((p11 >>> 24) & 255) * w11 + 0.5);
        int r = (int) (((p00 >> 16) & 255) * w00 + ((p10 >> 16) & 255) * w10
                + ((p01 >> 16) & 255) * w01 + ((p11 >> 16) & 255) * w11 + 0.5);
        int g = (int) (((p00 >> 8) & 255) * w00 + ((p10 >> 8) & 255) * w10
                + ((p01 >> 8) & 255) * w01 + ((p11 >> 8) & 255) * w11 + 0.5);
        int bl = (int) ((p00 & 255) * w00 + (p10 & 255) * w10
                + (p01 & 255) * w01 + (p11 & 255) * w11 + 0.5);
        return (a << 24) | (r << 16) | (g << 8) | bl;
    }
}
