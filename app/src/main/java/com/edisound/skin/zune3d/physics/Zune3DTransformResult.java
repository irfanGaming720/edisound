package com.edisound.skin.zune3d.physics;

/**
 * 3D spatial transformation parameters for Cover Flow rendering on 720x720 1:1 square display.
 * Compatible with pure Java 7.
 */
public class Zune3DTransformResult {

    private final float translateX;
    private final float translateZ;
    private final float rotateY;
    private final float scale;
    private final int zIndex;
    private final float opacity;

    public Zune3DTransformResult(float translateX, float translateZ, float rotateY, float scale, int zIndex, float opacity) {
        this.translateX = translateX;
        this.translateZ = translateZ;
        this.rotateY = rotateY;
        this.scale = scale;
        this.zIndex = zIndex;
        this.opacity = opacity;
    }

    public float getTranslateX() {
        return translateX;
    }

    public float getTranslateZ() {
        return translateZ;
    }

    public float getRotateY() {
        return rotateY;
    }

    public float getScale() {
        return scale;
    }

    public int getZIndex() {
        return zIndex;
    }

    public float getOpacity() {
        return opacity;
    }

    @Override
    public String toString() {
        return "Zune3DTransformResult{" +
                "translateX=" + translateX +
                ", translateZ=" + translateZ +
                ", rotateY=" + rotateY +
                ", scale=" + scale +
                ", zIndex=" + zIndex +
                ", opacity=" + opacity +
                '}';
    }
}
