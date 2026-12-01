package com.limelight.utils;

import android.opengl.GLES20;

/**
 * The lens weave for a film laid over an ordinary screen: the Galaxy S25 Ultra with the
 * SpatialGlass 3D film.
 *
 * Unlike a Leia panel, the film is only a lens -- nothing on the device weaves or tracks.
 * So the app does both: every screen pixel shows the left or right eye (per colour channel,
 * with the curves measured from Spatial Glass's own output, {@link GlassWeaveTable})
 * according to where it sits under the lens as seen from the viewer's eyes, which the glass
 * flavour's PanelDriver tracks with the front camera.
 *
 * Off ({@link #enabled} false) on every other build. The glass PanelDriver switches it on and
 * keeps the lens values and the eye position here up to date; the shaders read them through
 * {@link #GLSL} and {@link #apply}.
 *
 * Lens model (all in screen pixels, gl_FragCoord): phase = fract((q.x + q.y * slant) / pitch
 * + phase0 + tilt), with q = p + (C - p)(s - s0), s = STRETCH_GAP / eye distance, s0 =
 * STRETCH_GAP / STRETCH_REFERENCE_MM, C the screen centre. Since v20.2.8 the weave no longer
 * follows the eyes' position (held still it was steadier); the camera gives the distance
 * (stretch) and the tilt of the eye line (자동 기울기, see AUTO_SLOPE).
 */
public final class GlassLens {
    /** Eye line against the screen's x axis, degrees (glass flavour); NaN if unknown. */
    public static volatile float eyeRoll = Float.NaN;
    /**
     * 자동 기울기 (v20.2.8): 3D on this film broke within 2-3 degrees of turning the phone like
     * a wheel, or tilting the head. The phase moves AUTO_SLOPE of a period per degree of the
     * eye line, centred on AUTO_CENTER_DEG and capped at AUTO_RANGE_DEG from there (measured
     * on an S25 Ultra with the SpatialGlass film). On by default; the glass driver loads it.
     */
    public static final float AUTO_SLOPE = -0.018f;
    public static final float AUTO_CENTER_DEG = -1.9f;
    public static final float AUTO_RANGE_DEG = 8f;
    public static volatile boolean autoTilt = true;
    /**
     * Distance stretch: the stripe period seen through the film changes with the eye
     * distance. -4.86 px with the pitch exact at 344 mm was measured with a mirror on this
     * phone and film (as in DepthFlix S25 Ultra v1.4.2).
     */
    public static final float STRETCH_GAP = -4.86f;
    public static final float STRETCH_REFERENCE_MM = 344f;

    /** True on the glass build once its driver is up. */
    public static volatile boolean enabled = false;

    // Lens values, calibrated on the S25 Ultra + SpatialGlass film (2026-11-18). The glass
    // driver loads the saved ones over these.
    public static volatile float pitch = 1.51207f;   // px per lens period
    public static volatile float slant = -0.19057f;  // px shift per row (y up)
    public static volatile float phase = 0.65f;      // 0..1, good range 0.4..0.9
    public static volatile float gap = 2.0f;         // tracking strength, good range 1.5..2.5
    public static volatile float trackY = 1.0f;
    public static volatile boolean swap = false;
    public static volatile boolean tracking = true;
    // 3D is dimmer than 2D on the film (each eye gets only its share of the subpixels, with a
    // dark gap between the views) and the screen is already at full brightness, so the
    // picture is lifted instead: 1 - (1 - c)^boost, then contrast about mid grey.
    public static volatile float boost = 1.4f;
    public static volatile float contrast = 1.15f;

    /** Size of one screen pixel in mm. */
    public static volatile float pixelMm = 0.0507f;

    // The physical panel (current rotation) and where the GL view sits on it. The window can
    // start past the camera cutout, so the view's own pixels are not the panel's: the weave
    // and the centring both work in panel pixels, from these.
    public static volatile int screenW = 0;
    public static volatile int screenH = 0;
    public static volatile int viewLeft = 0;
    public static volatile int viewTop = 0;

    /** Records where a view is on the panel. Call on the UI thread after layout. */
    public static void trackView(android.view.View v) {
        int[] at = new int[2];
        v.getLocationOnScreen(at);
        if (at[0] != viewLeft || at[1] != viewTop) {
            android.util.Log.i("GlassLens", "view at " + at[0] + "," + at[1] + " size "
                    + v.getWidth() + "x" + v.getHeight() + " on panel " + screenW + "x" + screenH);
        }
        viewLeft = at[0];
        viewTop = at[1];
    }

    /**
     * Keeps {@link #viewLeft}/{@link #viewTop} current for a GL view: on every layout and
     * every frame the window draws, so a window that settles past the camera cutout after
     * the first frame is still picked up.
     */
    public static void follow(final android.view.View v) {
        v.addOnLayoutChangeListener((view, l, t, r, b, ol, ot, or, ob) -> trackView(view));
        v.getViewTreeObserver().addOnGlobalLayoutListener(() -> trackView(v));
        v.post(() -> trackView(v));
    }

    private static String lastBox = "";

    /**
     * Viewport (x, y, w, h in view pixels, GL bottom-left origin) for a picture of the given
     * aspect, as large as fits and centred on the PHYSICAL panel, so the bars either side are
     * the same width whatever the window's offset. Falls back to the view when the panel size
     * is not known yet.
     */
    public static int[] centredBox(int viewW, int viewH, float aspect) {
        int sw = screenW > 0 ? screenW : viewW;
        int sh = screenH > 0 ? screenH : viewH;
        int left = screenW > 0 ? viewLeft : 0;
        int top = screenH > 0 ? viewTop : 0;
        int w = sw;
        int h = sh;
        if (aspect > 0f) {
            if (sw > sh * aspect) {
                h = sh;
                w = Math.round(sh * aspect);
            } else {
                w = sw;
                h = Math.round(sw / aspect);
            }
        }
        int x = (sw - w) / 2 - left;
        int yTopDown = (sh - h) / 2 - top;
        int y = viewH - (yTopDown + h);
        String box = "view " + viewW + "x" + viewH + " at " + left + "," + top + " aspect "
                + aspect + " -> box " + x + "," + y + " " + w + "x" + h;
        if (!box.equals(lastBox)) {
            lastBox = box;
            android.util.Log.i("GlassLens", box);
        }
        return new int[]{x, y, w, h};
    }

    // Latest eye position from the tracker: mm from the screen centre, x right, y up, z out.
    public static volatile boolean eyeValid = false;
    public static volatile float eyeX = 0f;
    public static volatile float eyeY = 0f;
    public static volatile float eyeZ = 400f;

    /** Distance the calibration stands for, as Spatial Glass asks: straight ahead, 400 mm. */
    public static final float REFERENCE_DISTANCE_MM = 400f;

    /**
     * Uniforms and functions to paste into a fragment shader. {@code glassWeave(l, r)} returns
     * the colour this screen pixel must show for left colour l and right colour r.
     */
    public static final String GLSL =
            "uniform float u_glPitch;\n" +
            "uniform float u_glSlant;\n" +
            "uniform float u_glPhase;\n" +
            "uniform vec2 u_glEye;\n" +
            "uniform float u_glK;\n" +
            "uniform vec2 u_glRef;\n" +
            "uniform float u_glS;\n" +      // stretch gap / eye distance
            "uniform float u_glS0;\n" +     // stretch gap / the distance the pitch is exact at
            "uniform float u_glSwap;\n" +
            "uniform vec2 u_glOrigin;\n" +   // view's bottom-left on the panel, panel pixels
            "uniform float u_glBoost;\n" +
            "uniform float u_glContrast;\n" +
            "uniform sampler2D s_glWeave;\n" +
            "vec3 glassTone(vec3 c) {\n" +
            "  c = 1.0 - pow(1.0 - clamp(c, 0.0, 1.0), vec3(u_glBoost));\n" +
            "  return clamp((c - 0.5) * u_glContrast + 0.5, 0.0, 1.0);\n" +
            "}\n" +
            "vec3 glassWeave(vec3 l, vec3 r) {\n" +
            // Lift the pictures, not the weights: the gap between the views stays as dark.
            "  l = glassTone(l);\n" +
            "  r = glassTone(r);\n" +
            "  vec2 p = gl_FragCoord.xy + u_glOrigin;\n" +
            "  vec2 q = p + (u_glEye - u_glRef) * u_glK + (u_glRef - p) * (u_glS - u_glS0);\n" +
            "  float ph = fract((q.x + q.y * u_glSlant) / u_glPitch + u_glPhase);\n" +
            "  vec3 wl = texture2D(s_glWeave, vec2(ph, 0.25)).rgb;\n" +
            "  vec3 wr = texture2D(s_glWeave, vec2(ph, 0.75)).rgb;\n" +
            "  if (u_glSwap > 0.5) { vec3 t = wl; wl = wr; wr = t; }\n" +
            "  return wl * l + wr * r;\n" +
            "}\n";

    /**
     * Creates the weave table texture in the current GL context. Call once per context.
     *
     * @return the texture name, to hand to {@link #apply}
     */
    public static int createWeaveTexture() {
        int[] t = new int[1];
        GLES20.glGenTextures(1, t, 0);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, t[0]);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
        // Power-of-two width so the phase can wrap with GL_REPEAT.
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_REPEAT);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE);
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, GlassWeaveTable.SIZE, 2, 0,
                GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, GlassWeaveTable.texture());
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0);
        return t[0];
    }

    /**
     * Sets the weave uniforms on {@code program}, which must be current, for a screen of
     * {@code width} x {@code height} pixels, and binds the weave table to {@code unit}.
     */
    public static void apply(int program, int weaveTexture, int unit, int viewW, int viewH) {
        // Everything below is in panel pixels: the lens sits on the panel, not on the window.
        int width = screenW > 0 ? screenW : viewW;
        int height = screenH > 0 ? screenH : viewH;
        float ox = screenW > 0 ? viewLeft : 0f;
        float oy = screenH > 0 ? screenH - (viewTop + viewH) : 0f;
        GLES20.glUniform2f(GLES20.glGetUniformLocation(program, "u_glOrigin"), ox, oy);
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "u_glPitch"), pitch);
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "u_glSlant"), slant);
        float tilt = 0f;
        float roll = eyeRoll;
        if (autoTilt && tracking && eyeValid && !Float.isNaN(roll)) {
            tilt = AUTO_SLOPE * Math.max(-AUTO_RANGE_DEG, Math.min(AUTO_RANGE_DEG, roll - AUTO_CENTER_DEG));
        }
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "u_glPhase"), phase + tilt);
        float k = 0f;
        float st = 0f;
        float st0 = 0f;
        float ex = 0f;
        float ey = 0f;
        float z = eyeZ;
        if (tracking && eyeValid && z > 50f) {
            float mm = pixelMm;
            k = 0f;   // the weave stays put (v20.2.8); see the class comment
            st = STRETCH_GAP / (z / mm);
            st0 = STRETCH_GAP / (STRETCH_REFERENCE_MM / mm);
            ex = width / 2f + eyeX / mm;
            ey = height / 2f + eyeY * trackY / mm;
        }
        GLES20.glUniform2f(GLES20.glGetUniformLocation(program, "u_glEye"), ex, ey);
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "u_glK"), k);
        GLES20.glUniform2f(GLES20.glGetUniformLocation(program, "u_glRef"), width / 2f, height / 2f);
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "u_glS"), st);
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "u_glS0"), st0);
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "u_glSwap"), swap ? 1f : 0f);
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "u_glBoost"), boost);
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "u_glContrast"), contrast);
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0 + unit);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, weaveTexture);
        GLES20.glUniform1i(GLES20.glGetUniformLocation(program, "s_glWeave"), unit);
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
    }

    private GlassLens() {
    }
}
