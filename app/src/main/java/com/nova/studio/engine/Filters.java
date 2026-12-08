package com.nova.studio.engine;

/**
 * Filter presets. Each preset is a set of colour parameters, blended by intensity,
 * so a filter is always re-editable and never baked into pixels.
 */
public final class Filters {

    public static final class Preset {
        public final String id;
        public final String name;
        public final float sat;
        public final float contrast;
        public final float brightness;
        public final float temperature;
        public final float fade;

        Preset(String id, String name, float sat, float contrast, float brightness,
               float temperature, float fade) {
            this.id = id;
            this.name = name;
            this.sat = sat;
            this.contrast = contrast;
            this.brightness = brightness;
            this.temperature = temperature;
            this.fade = fade;
        }
    }

    public static final Preset[] PRESETS = new Preset[]{
            new Preset("none", "أصلي", 1f, 1f, 1f, 0f, 0f),
            new Preset("vivid", "حيوي", 1.38f, 1.12f, 1.02f, 0.02f, 0f),
            new Preset("warm", "دافئ", 1.10f, 1.04f, 1.02f, 0.30f, 0f),
            new Preset("cool", "بارد", 1.05f, 1.05f, 1.00f, -0.30f, 0f),
            new Preset("bw", "أبيض وأسود", 0f, 1.10f, 1.00f, 0f, 0f),
            new Preset("mono", "رمادي حاد", 0f, 1.32f, 0.98f, 0f, 0f),
            new Preset("sepia", "سيبيا", 0.28f, 1.06f, 1.00f, 0.40f, 0.04f),
            new Preset("film", "فيلم", 0.92f, 1.16f, 1.00f, 0.10f, 0.07f),
            new Preset("fade", "خافت", 0.86f, 0.84f, 1.04f, 0.06f, 0.12f),
            new Preset("vintage", "قديم", 0.70f, 0.96f, 1.02f, 0.26f, 0.10f),
            new Preset("night", "ليلي", 1.02f, 1.22f, 0.86f, -0.20f, 0f),
            new Preset("neon", "نيون", 1.65f, 1.24f, 1.02f, -0.10f, 0f),
    };

    public static Preset get(int id) {
        if (id < 0 || id >= PRESETS.length) return PRESETS[0];
        return PRESETS[id];
    }

    private Filters() {
    }
}
