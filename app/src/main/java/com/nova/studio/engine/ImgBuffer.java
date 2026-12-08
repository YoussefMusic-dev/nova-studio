package com.nova.studio.engine;

/** ARGB pixel buffer (non-premultiplied). Pure Java so the engine can be tested off-device. */
public final class ImgBuffer {
    public final int width;
    public final int height;
    public final int[] px;

    public ImgBuffer(int width, int height) {
        this.width = width;
        this.height = height;
        this.px = new int[width * height];
    }

    public ImgBuffer(int width, int height, int[] px) {
        this.width = width;
        this.height = height;
        this.px = px;
    }

    public ImgBuffer copy() {
        return new ImgBuffer(width, height, px.clone());
    }
}
