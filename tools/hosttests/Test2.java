import com.nova.studio.engine.*;

public class Test2 {
    static int fails = 0;
    static void check(String name, boolean ok, String detail) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + name + "  " + detail);
        if (!ok) fails++;
    }

    static ImgBuffer checker(int w, int h, int sq) {
        ImgBuffer b = new ImgBuffer(w, h);
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                boolean on = ((x / sq) + (y / sq)) % 2 == 0;
                int v = on ? 240 : 20;
                b.px[y * w + x] = 0xFF000000 | (v << 16) | (v << 8) | v;
            }
        return b;
    }

    static double patchStd(ImgBuffer b, int x0, int y0, int pw, int ph) {
        double s = 0, s2 = 0; int n = 0;
        for (int y = y0; y < y0 + ph; y++)
            for (int x = x0; x < x0 + pw; x++) {
                int p = b.px[y * b.width + x];
                double l = ((p >> 16) & 255) * 0.299 + ((p >> 8) & 255) * 0.587 + (p & 255) * 0.114;
                s += l; s2 += l * l; n++;
            }
        double m = s / n;
        return Math.sqrt(Math.max(0, s2 / n - m * m));
    }

    static double mean(ImgBuffer b, int shift) {
        double s = 0;
        for (int p : b.px) s += (p >> shift) & 255;
        return s / b.px.length;
    }

    public static void main(String[] args) {
        // ---- curves ----
        Curve c = new Curve();
        int[] lut = c.master.lut();
        boolean ident = true;
        for (int i = 0; i < 256; i++) if (lut[i] != i) ident = false;
        check("identity curve is a straight line", ident, "");

        c.master.add(0.5f, 0.68f);
        int[] lifted = c.master.lut();
        check("curve midpoint lift raises midtones", lifted[128] > 140 && lifted[128] < 200, "lut[128]=" + lifted[128]);
        check("curve keeps the endpoints", lifted[0] == 0 && lifted[255] == 255, lifted[0] + ".." + lifted[255]);
        boolean mono = true;
        for (int i = 1; i < 256; i++) if (lifted[i] < lifted[i - 1]) mono = false;
        check("curve stays monotonic", mono, "");

        ImgBuffer flat = new ImgBuffer(4, 4);
        for (int i = 0; i < flat.px.length; i++) flat.px[i] = 0xFF808080;
        Adjust ca = new Adjust();
        ca.copy(); // no-op, keeps API honest
        ca.curve.master.add(0.5f, 0.68f);
        ColorPipeline.apply(flat, ca);
        int v = (flat.px[0] >> 16) & 255;
        check("curve reaches the pixels", v > 140, "128 -> " + v);

        // ---- blur ----
        ImgBuffer cb = checker(320, 320, 8);
        double sharpStd = patchStd(cb, 100, 100, 60, 60);
        ImgBuffer blurred = new ImgBuffer(cb.width, cb.height, Blur.boxBlur(cb.px, cb.width, cb.height, 6, 2));
        double blurStd = patchStd(blurred, 100, 100, 60, 60);
        check("box blur removes detail", blurStd < sharpStd * 0.35, String.format("%.1f -> %.1f", sharpStd, blurStd));

        ImgBuffer uniform = new ImgBuffer(64, 64);
        for (int i = 0; i < uniform.px.length; i++) uniform.px[i] = 0xFF3366CC;
        int[] ub = Blur.boxBlur(uniform.px, 64, 64, 5, 3);
        check("blur leaves a flat colour flat", ub[0] == 0xFF3366CC, Integer.toHexString(ub[0]));

        ImgBuffer heavy = Blur.heavyBlur(cb, 0.7f);
        check("heavy blur keeps the size", heavy.width == cb.width && heavy.height == cb.height,
                heavy.width + "x" + heavy.height);
        check("heavy blur removes detail", patchStd(heavy, 100, 100, 60, 60) < sharpStd * 0.3,
                String.format("%.1f", patchStd(heavy, 100, 100, 60, 60)));

        // ---- background blur keeps the subject sharp ----
        ImgBuffer bg = checker(400, 400, 6);
        Adjust ba = new Adjust();
        ba.backgroundBlur = 0.8f;
        ba.maskCx = 0.5f; ba.maskCy = 0.5f; ba.maskRx = 0.25f; ba.maskRy = 0.25f; ba.maskFeather = 0.15f;
        ColorPipeline.apply(bg, ba);
        double centreStd = patchStd(bg, 185, 185, 30, 30);
        double cornerStd = patchStd(bg, 8, 8, 30, 30);
        check("background blur keeps the subject sharp and softens the rest",
                centreStd > cornerStd * 3, String.format("centre %.1f corner %.1f", centreStd, cornerStd));

        // ---- sharpness / clarity ----
        ImgBuffer soft = new ImgBuffer(cb.width, cb.height, Blur.boxBlur(cb.px, cb.width, cb.height, 3, 1));
        double softStd = patchStd(soft, 100, 100, 60, 60);
        Adjust sa = new Adjust();
        sa.sharpness = 0.9f;
        ColorPipeline.apply(soft, sa);
        check("sharpness brings detail back", patchStd(soft, 100, 100, 60, 60) > softStd * 1.15,
                String.format("%.1f -> %.1f", softStd, patchStd(soft, 100, 100, 60, 60)));

        ImgBuffer soft2 = new ImgBuffer(cb.width, cb.height, Blur.boxBlur(cb.px, cb.width, cb.height, 3, 1));
        Adjust cl = new Adjust();
        cl.clarity = 0.9f;
        ColorPipeline.apply(soft2, cl);
        check("clarity adds local contrast", patchStd(soft2, 100, 100, 60, 60) > softStd,
                String.format("%.1f -> %.1f", softStd, patchStd(soft2, 100, 100, 60, 60)));

        // ---- auto white balance ----
        ImgBuffer cast = new ImgBuffer(200, 200);
        for (int i = 0; i < cast.px.length; i++) {
            cast.px[i] = 0xFF000000 | (200 << 16) | (150 << 8) | 110;
        }
        float[] gains = Blur.autoWhiteBalance(cast);
        check("auto white balance pulls a warm cast back",
                gains[0] < 1f && gains[2] > 1f, String.format("r %.2f g %.2f b %.2f", gains[0], gains[1], gains[2]));
        Adjust wa = new Adjust();
        wa.wbR = gains[0]; wa.wbG = gains[1]; wa.wbB = gains[2];
        ColorPipeline.apply(cast, wa);
        double spread = Math.abs(mean(cast, 16) - mean(cast, 0));
        check("after white balance the channels line up", spread < 6, String.format("R-B spread %.1f", spread));

        // ---- perspective ----
        ImgBuffer persp = new ImgBuffer(400, 300);
        for (int y = 0; y < 300; y++)
            for (int x = 0; x < 400; x++)
                persp.px[y * 400 + x] = 0xFF000000 | ((x * 255 / 399) << 16) | ((y * 255 / 299) << 8) | 90;
        float[] neutral = {0, 0, 400, 0, 400, 300, 0, 300};
        float[] full = {0, 0, 1, 1};
        ImgBuffer same = Geo.render(persp, 0f, false, false, full, neutral, 400, 300);
        int diff = 0;
        for (int i = 0; i < same.px.length; i++) if (same.px[i] != persp.px[i]) diff++;
        check("neutral quad changes nothing", diff == 0, "differing pixels=" + diff);

        float[] inset = {40, 30, 360, 30, 360, 270, 40, 270};
        ImgBuffer fixed = Geo.render(persp, 0f, false, false, full, inset, 400, 300);
        check("inset quad maps the corner onto the corner",
                close(fixed.px[0], persp.px[30 * 400 + 40], 8),
                hex(fixed.px[0]) + " vs " + hex(persp.px[30 * 400 + 40]));
        check("inset quad keeps the centre", close(fixed.px[150 * 400 + 200], persp.px[150 * 400 + 200], 6),
                hex(fixed.px[150 * 400 + 200]));

        float[] skewed = {60, 20, 380, 45, 350, 280, 25, 260};
        ImgBuffer skewOut = Geo.render(persp, 0f, false, false, full, skewed, 400, 300);
        check("skewed quad renders without gaps",
                (skewOut.px[0] >>> 24) == 255 && (skewOut.px[150 * 400 + 200] >>> 24) == 255, "");

        // ---- auto trim ----
        ImgBuffer bordered = new ImgBuffer(300, 200);
        for (int y = 0; y < 200; y++)
            for (int x = 0; x < 300; x++) {
                boolean border = x < 20 || y < 20 || x >= 280 || y >= 180;
                bordered.px[y * 300 + x] = border ? 0xFFFFFFFF : (0xFF000000 | (x * 3 % 255) << 8);
            }
        float[] trim = Geo.autoTrim(bordered, 6);
        float expectL = 20f / 300f, expectT = 20f / 200f;
        check("auto trim finds a 20px border",
                Math.abs(trim[0] - expectL) < 0.01 && Math.abs(trim[1] - expectT) < 0.01,
                String.format("l=%.3f t=%.3f w=%.3f h=%.3f", trim[0], trim[1], trim[2], trim[3]));
        ImgBuffer noBorder = checker(120, 120, 6);
        float[] trim2 = Geo.autoTrim(noBorder, 6);
        check("auto trim leaves a full-bleed photo alone",
                trim2[2] > 0.99f && trim2[3] > 0.99f, trim2[2] + "x" + trim2[3]);

        System.out.println(fails == 0 ? "ALL NEW CHECKS PASSED" : (fails + " CHECK(S) FAILED"));
        if (fails > 0) System.exit(1);
    }

    static boolean close(int a, int b, int tol) {
        return Math.abs(((a >> 16) & 255) - ((b >> 16) & 255)) <= tol
                && Math.abs(((a >> 8) & 255) - ((b >> 8) & 255)) <= tol
                && Math.abs((a & 255) - (b & 255)) <= tol;
    }

    static String hex(int p) { return String.format("#%06X", p & 0xFFFFFF); }
}
