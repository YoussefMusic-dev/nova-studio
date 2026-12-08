import com.nova.studio.engine.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

public class Test {
    static int fails = 0;

    static void check(String name, boolean ok, String detail) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + name + "  " + detail);
        if (!ok) fails++;
    }

    static ImgBuffer scene(int w, int h) {
        ImgBuffer b = new ImgBuffer(w, h);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                float u = (float) x / w, v = (float) y / h;
                int r, g, bl;
                float sun = 1f - Math.min(1f, (float) Math.sqrt(Math.pow(u - 0.72, 2) + Math.pow(v - 0.28, 2)) / 0.18f);
                if (v < 0.62f) {
                    r = (int) (60 + 150 * u + 120 * sun);
                    g = (int) (110 + 90 * u + 100 * sun);
                    bl = (int) (190 - 40 * u + 60 * sun);
                } else {
                    r = (int) (70 + 90 * u);
                    g = (int) (110 + 60 * u);
                    bl = (int) (50 + 30 * u);
                }
                if (Math.pow(u - 0.25, 2) / 0.012 + Math.pow(v - 0.45, 2) / 0.02 < 1) { r = 224; g = 172; bl = 138; }
                if (v > 0.86f) {
                    int bar = (int) (u * 8);
                    int rgb = Color.HSBtoRGB(bar * 45f / 360f, 0.85f, 0.95f);
                    r = (rgb >> 16) & 255; g = (rgb >> 8) & 255; bl = rgb & 255;
                }
                b.px[y * w + x] = (255 << 24) | (clamp(r) << 16) | (clamp(g) << 8) | clamp(bl);
            }
        }
        return b;
    }

    static int clamp(int v) { return v < 0 ? 0 : (v > 255 ? 255 : v); }

    static BufferedImage toImage(ImgBuffer b) {
        BufferedImage img = new BufferedImage(b.width, b.height, BufferedImage.TYPE_INT_ARGB);
        img.setRGB(0, 0, b.width, b.height, b.px, 0, b.width);
        return img;
    }

    static void save(String name, ImgBuffer b) throws Exception {
        ImageIO.write(toImage(b), "png", new File("/tmp/hosttest/out/" + name));
    }

    static double meanLuma(ImgBuffer b) {
        double s = 0;
        for (int p : b.px) s += luma(p);
        return s / b.px.length;
    }

    static double stdLuma(ImgBuffer b) {
        double m = meanLuma(b), s = 0;
        for (int p : b.px) { double l = luma(p); s += (l - m) * (l - m); }
        return Math.sqrt(s / b.px.length);
    }

    static double meanChannel(ImgBuffer b, int shift) {
        double s = 0;
        for (int p : b.px) s += (p >> shift) & 255;
        return s / b.px.length;
    }

    static boolean isGray(ImgBuffer b) {
        for (int p : b.px) {
            int r = (p >> 16) & 255, g = (p >> 8) & 255, bl = p & 255;
            if (Math.abs(r - g) > 2 || Math.abs(g - bl) > 2) return false;
        }
        return true;
    }

    public static void main(String[] args) throws Exception {
        ImgBuffer src = scene(640, 420);
        float[] full = {0f, 0f, 1f, 1f};

        ImgBuffer id = Geo.render(src, 0f, false, false, full, 640, 420);
        int diff = 0;
        for (int i = 0; i < src.px.length; i++) if (src.px[i] != id.px[i]) diff++;
        check("identity render is pixel exact", diff == 0, "differing pixels=" + diff);

        float[] b90 = Geo.rotatedBounds(640, 420, 90f);
        check("90deg bounds swapped", Math.abs(b90[0] - 420) < 0.01 && Math.abs(b90[1] - 640) < 0.01, "bounds=" + b90[0] + "x" + b90[1]);
        ImgBuffer r90 = Geo.render(src, 90f, false, false, full, 420, 640);
        int srcTL = src.px[0];
        int rotTR = r90.px[0 * 420 + 419];
        check("90deg corner maps to top-right", colorClose(srcTL, rotTR, 12), hex(srcTL) + " vs " + hex(rotTR));

        ImgBuffer fh = Geo.render(src, 0f, true, false, full, 640, 420);
        check("flipH mirrors", colorClose(src.px[0], fh.px[639], 12) && colorClose(src.px[639], fh.px[0], 12), hex(src.px[0]) + "/" + hex(fh.px[639]));

        float[] half = {0f, 0f, 0.5f, 1f};
        ImgBuffer cr = Geo.render(src, 0f, false, false, half, 320, 420);
        check("crop left half", cr.width == 320 && colorClose(cr.px[0], src.px[0], 8), hex(cr.px[0]));

        float[] sq = Geo.centeredMaxCrop(640, 420, 45f, 1f);
        float[] bb = Geo.rotatedBounds(640, 420, 45f);
        double cwPx = sq[2] * bb[0], chPx = sq[3] * bb[1];
        check("45deg square crop is square", Math.abs(cwPx - chPx) < 1.0, "w=" + cwPx + " h=" + chPx);
        double maxSide = Math.min(640, 420) / (Math.cos(Math.toRadians(45)) + Math.sin(Math.toRadians(45)));
        check("45deg square crop is the largest one", Math.abs(cwPx - maxSide) < 1.5, "got=" + cwPx + " expected=" + maxSide);
        ImgBuffer sqR = Geo.render(src, 45f, false, false, sq, 300, 300);
        int corners = 0;
        int[] cs = {sqR.px[0], sqR.px[299], sqR.px[299 * 300], sqR.px[299 * 300 + 299]};
        for (int c : cs) if ((c >>> 24) == 0) corners++;
        check("45deg square crop has no transparent corners", corners == 0, "transparent corners=" + corners);
        save("geo_rot45_square.png", sqR);

        float[] sq0 = Geo.centeredMaxCrop(640, 420, 0f, 1f);
        float[] b0 = Geo.rotatedBounds(640, 420, 0f);
        check("square crop at 0deg is the short side", Math.abs(sq0[2] * b0[0] - 420) < 1.0 && Math.abs(sq0[3] * b0[1] - 420) < 1.0,
                "w=" + (sq0[2] * b0[0]) + " h=" + (sq0[3] * b0[1]));
        float[] p169 = Geo.centeredMaxCrop(640, 420, 0f, 16f / 9f);
        check("16:9 crop at 0deg keeps the ratio", Math.abs((p169[2] * b0[0]) / (p169[3] * b0[1]) - 16.0 / 9.0) < 0.02,
                "w=" + (p169[2] * b0[0]) + " h=" + (p169[3] * b0[1]));
        float[] free90 = Geo.centeredMaxCrop(640, 420, 90f, -1f);
        check("free crop at 90deg is the whole rotated image", Math.abs(free90[2] - 1f) < 0.01 && Math.abs(free90[3] - 1f) < 0.01, free90[2] + "x" + free90[3]);

        ImgBuffer base = src.copy();
        Adjust a = new Adjust();
        a.brightness = 0.4f;
        ImgBuffer br = base.copy();
        ColorPipeline.apply(br, a);
        check("brightness raises luma", meanLuma(br) > meanLuma(base) + 8, String.format("%.1f -> %.1f", meanLuma(base), meanLuma(br)));
        save("adj_bright.png", br);

        a.reset(); a.contrast = 0.5f;
        ImgBuffer ct = base.copy();
        ColorPipeline.apply(ct, a);
        check("contrast raises spread", stdLuma(ct) > stdLuma(base) + 4, String.format("%.1f -> %.1f", stdLuma(base), stdLuma(ct)));
        save("adj_contrast.png", ct);

        a.reset(); a.saturation = -1f;
        ImgBuffer gr = base.copy();
        ColorPipeline.apply(gr, a);
        check("saturation -1 is grayscale", isGray(gr), "");
        save("adj_gray.png", gr);

        a.reset(); a.temperature = 0.6f;
        ImgBuffer wm = base.copy();
        ColorPipeline.apply(wm, a);
        check("warm raises red and lowers blue", meanChannel(wm, 16) > meanChannel(base, 16) + 3 && meanChannel(wm, 0) < meanChannel(base, 0) - 3,
                String.format("R %.1f->%.1f  B %.1f->%.1f", meanChannel(base, 16), meanChannel(wm, 16), meanChannel(base, 0), meanChannel(wm, 0)));
        save("adj_warm.png", wm);

        a.reset(); a.shadows = 0.8f;
        ImgBuffer darkS = solid(0x303030).copy(), brightS = solid(0xC0C0C0).copy();
        ColorPipeline.apply(darkS, a); ColorPipeline.apply(brightS, a);
        double darkLift = luma(darkS.px[0]) - luma(0xFF303030), brightLift = luma(brightS.px[0]) - luma(0xFFC0C0C0);
        check("shadows lift dark areas more than bright", darkLift > brightLift + 10,
                String.format("dark +%.1f bright +%.1f", darkLift, brightLift));
        a.reset(); a.highlights = 0.8f;
        ImgBuffer darkH = solid(0x303030).copy(), brightH = solid(0xC0C0C0).copy();
        ColorPipeline.apply(darkH, a); ColorPipeline.apply(brightH, a);
        double darkHL = luma(darkH.px[0]) - luma(0xFF303030), brightHL = luma(brightH.px[0]) - luma(0xFFC0C0C0);
        check("highlights lift bright areas more than dark", brightHL > darkHL + 10,
                String.format("dark +%.1f bright +%.1f", darkHL, brightHL));

        a.reset(); a.vignette = 0.8f;
        ImgBuffer vg = base.copy();
        ColorPipeline.apply(vg, a);
        int ci = (210 * 640) + 320;
        check("vignette darkens corners more than centre", luma(vg.px[0]) < luma(base.px[0]) - 20 && Math.abs(luma(vg.px[ci]) - luma(base.px[ci])) < 6,
                String.format("corner %.0f->%.0f centre %.0f->%.0f", luma(base.px[0]), luma(vg.px[0]), luma(base.px[ci]), luma(vg.px[ci])));
        save("adj_vignette.png", vg);

        ImgBuffer redOnly = solid(0xE02020), blueOnly = solid(0x2020E0);
        Adjust h = new Adjust();
        h.hslHue[0] = 0.8f;
        ImgBuffer red2 = redOnly.copy(), blue2 = blueOnly.copy();
        ColorPipeline.apply(red2, h);
        ColorPipeline.apply(blue2, h);
        int redDelta = Math.abs(((red2.px[0] >> 8) & 255) - ((redOnly.px[0] >> 8) & 255));
        int blueDelta = Math.abs(((blue2.px[0] >> 8) & 255) - ((blueOnly.px[0] >> 8) & 255));
        check("HSL red band moves red hue", redDelta > 40, "green channel delta=" + redDelta);
        check("HSL red band leaves blue alone", blueDelta <= 3, "green channel delta=" + blueDelta);

        h.reset(); h.hslSat[3] = -1f;
        ImgBuffer greenPatch = solid(0x20A020).copy(), green2 = solid(0x20A020);
        ColorPipeline.apply(green2, h);
        check("HSL green band desaturates greens", satOf(green2.px[0]) < satOf(greenPatch.px[0]) - 0.3,
                String.format("%.2f -> %.2f", satOf(greenPatch.px[0]), satOf(green2.px[0])));

        Adjust f = new Adjust();
        f.filterId = 4;
        ImgBuffer bw = base.copy();
        ColorPipeline.apply(bw, f);
        check("bw filter is grayscale", isGray(bw), "");
        f.filterId = 0;
        ImgBuffer none = base.copy();
        ColorPipeline.apply(none, f);
        check("filter 0 changes nothing", same(none, base), "");
        f.filterId = 1; f.filterIntensity = 0.5f;
        ImgBuffer halfB = base.copy();
        ColorPipeline.apply(halfB, f);
        Adjust fullInt = new Adjust();
        fullInt.filterId = 1;
        ImgBuffer full2 = base.copy();
        ColorPipeline.apply(full2, fullInt);
        int px = 1000;
        check("filter intensity blends between original and full",
                satOf(halfB.px[px]) > satOf(base.px[px]) && satOf(halfB.px[px]) < satOf(full2.px[px]),
                String.format("%.2f < %.2f < %.2f", satOf(base.px[px]), satOf(halfB.px[px]), satOf(full2.px[px])));

        save("scene.png", src);
        save("geo_rot30.png", Geo.render(src, 30f, false, false, Geo.centeredMaxCrop(640, 420, 30f, -1f), 640, 420));
        save("geo_rot90.png", r90);
        save("geo_flipH.png", fh);
        save("geo_crop11.png", Geo.render(src, 0f, false, false, Geo.centeredMaxCrop(640, 420, 0f, 1f), 420, 420));

        int cw = 240, chh = 158, cols = 4, rows = 3;
        BufferedImage sheet = new BufferedImage(cw * cols, chh * rows, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = sheet.createGraphics();
        g2.setColor(Color.BLACK);
        g2.fillRect(0, 0, sheet.getWidth(), sheet.getHeight());
        for (int i = 0; i < Filters.PRESETS.length; i++) {
            Adjust fa = new Adjust();
            fa.filterId = i;
            ImgBuffer fb = src.copy();
            ColorPipeline.apply(fb, fa);
            BufferedImage im = toImage(fb);
            int cx = (i % cols) * cw, cy = (i / cols) * chh;
            g2.drawImage(im.getScaledInstance(cw - 8, chh - 8, Image.SCALE_AREA_AVERAGING), cx + 4, cy + 4, null);
            g2.setColor(Color.WHITE);
            g2.drawString(Filters.PRESETS[i].id, cx + 8, cy + 20);
        }
        g2.dispose();
        ImageIO.write(sheet, "png", new File("/tmp/hosttest/out/filters.png"));

        String[] names = {"scene", "adj_bright", "adj_contrast", "adj_gray", "adj_warm", "adj_vignette"};
        BufferedImage strip = new BufferedImage(320 * 3, 210 * 2, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g3 = strip.createGraphics();
        g3.setColor(Color.BLACK);
        g3.fillRect(0, 0, strip.getWidth(), strip.getHeight());
        for (int i = 0; i < names.length; i++) {
            BufferedImage im = ImageIO.read(new File("/tmp/hosttest/out/" + names[i] + ".png"));
            g3.drawImage(im.getScaledInstance(320, 210, Image.SCALE_AREA_AVERAGING), (i % 3) * 320, (i / 3) * 210, null);
        }
        g3.dispose();
        ImageIO.write(strip, "png", new File("/tmp/hosttest/out/adjustments.png"));

        System.out.println(fails == 0 ? "ALL CHECKS PASSED" : (fails + " CHECK(S) FAILED"));
        if (fails > 0) System.exit(1);
    }

    static double liftInDark(ImgBuffer a, ImgBuffer b) {
        double s = 0; int n = 0;
        for (int i = 0; i < a.px.length; i++) if (luma(a.px[i]) < 60) { s += luma(b.px[i]) - luma(a.px[i]); n++; }
        return n == 0 ? 0 : s / n;
    }

    static double liftInBright(ImgBuffer a, ImgBuffer b) {
        double s = 0; int n = 0;
        for (int i = 0; i < a.px.length; i++) if (luma(a.px[i]) > 190) { s += luma(b.px[i]) - luma(a.px[i]); n++; }
        return n == 0 ? 0 : s / n;
    }

    static ImgBuffer solid(int rgb) {
        ImgBuffer b = new ImgBuffer(8, 8);
        for (int i = 0; i < b.px.length; i++) b.px[i] = 0xFF000000 | rgb;
        return b;
    }

    static double satOf(int p) {
        int r = (p >> 16) & 255, g = (p >> 8) & 255, b = p & 255;
        int max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b));
        return max == 0 ? 0 : (double) (max - min) / max;
    }

    static double luma(int p) { return 0.2126 * ((p >> 16) & 255) + 0.7152 * ((p >> 8) & 255) + 0.0722 * (p & 255); }

    static boolean same(ImgBuffer a, ImgBuffer b) {
        for (int i = 0; i < a.px.length; i++) if (a.px[i] != b.px[i]) return false;
        return true;
    }

    static boolean colorClose(int a, int b, int tol) {
        return Math.abs(((a >> 16) & 255) - ((b >> 16) & 255)) <= tol
                && Math.abs(((a >> 8) & 255) - ((b >> 8) & 255)) <= tol
                && Math.abs((a & 255) - (b & 255)) <= tol;
    }

    static String hex(int p) { return String.format("#%06X", p & 0xFFFFFF); }
}
