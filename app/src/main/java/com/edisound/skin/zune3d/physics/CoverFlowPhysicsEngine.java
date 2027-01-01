package com.edisound.skin.zune3d.physics;

/**
 * Pure Java 7 Mathematical Cover Flow Physics and 3D Geometry Engine.
 *
 * Implements:
 * 1. 3D spatial affine projective transformations calibrated for 720x720 1:1 display:
 *    - Center album: rotateY = 0°, translateZ = +135px, scale = 1.0, zIndex = 100, opacity = 1.0
 *    - Side wings: ±145px horizontal, 0px depth, ∓66° rotation, 0.88 scale, zIndex = 90
 *    - Peripheral fan stack: +44px spacing, -18px depth per step, smooth opacity fade (5.0 -> 6.5)
 * 2. Critically-damped spring physics (stiffness = 0.20f, damping = 0.78f, ~200ms settling).
 * 3. Heavy flywheel friction coasting (0.86 decay factor).
 * 4. Strict Touch/Pointer classification:
 *    - Drag distance < 6.0px: Click/Tap (center = open/flip, side = animate to center)
 *    - Drag distance >= 6.0px: Continuous 1:1 scroll (110px per album, 0.25 boundary resistance).
 *
 * Compatible with pure Java 7 (Android API 18 / BlackBerry 10 / Dalvik runtime).
 */
public class CoverFlowPhysicsEngine {

    /** Touch movement threshold in pixels distinguishing tap/click from drag */
    public static final float CLICK_THRESHOLD_PX = 6.0f;

    /** Horizontal drag distance corresponding to one full album step */
    public static final float PIXELS_PER_ALBUM = 110.0f;

    /** Default spring stiffness */
    public static final float SPRING_STIFFNESS = 0.20f;

    /** Default spring damping */
    public static final float SPRING_DAMPING = 0.78f;

    /** Default flywheel decay per 60fps frame */
    public static final float FLYWHEEL_FRICTION = 0.86f;

    private float currentPos = 0.0f;
    private float targetPos = 0.0f;
    private float velocity = 0.0f;
    private int totalAlbums = 10;
    private boolean flinging = false;
    private boolean dragging = false;

    public CoverFlowPhysicsEngine() {
        this(10);
    }

    public CoverFlowPhysicsEngine(int totalAlbums) {
        this.totalAlbums = Math.max(1, totalAlbums);
    }

    public float getCurrentPos() {
        return currentPos;
    }

    public void setCurrentPos(float currentPos) {
        this.currentPos = currentPos;
    }

    public float getTargetPos() {
        return targetPos;
    }

    public void setTargetPos(float targetPos) {
        float maxIdx = Math.max(0, totalAlbums - 1);
        this.targetPos = Math.max(0.0f, Math.min(maxIdx, targetPos));
        this.flinging = false;
    }

    public float getVelocity() {
        return velocity;
    }

    public void setVelocity(float velocity) {
        this.velocity = velocity;
    }

    public int getTotalAlbums() {
        return totalAlbums;
    }

    public void setTotalAlbums(int totalAlbums) {
        this.totalAlbums = Math.max(1, totalAlbums);
        float maxIdx = Math.max(0, totalAlbums - 1);
        if (targetPos > maxIdx) targetPos = maxIdx;
        if (currentPos > maxIdx) currentPos = maxIdx;
    }

    public boolean isFlinging() {
        return flinging;
    }

    public void setFlinging(boolean flinging) {
        this.flinging = flinging;
    }

    public boolean isDragging() {
        return dragging;
    }

    public void setDragging(boolean dragging) {
        this.dragging = dragging;
    }

    public int getActiveCenterIndex() {
        float maxIdx = Math.max(0, totalAlbums - 1);
        return (int) Math.max(0.0f, Math.min(maxIdx, Math.round(currentPos)));
    }

    /**
     * Computes the exact 3D spatial transformation for an album item.
     *
     * @param index Candidate album index
     * @param scrollPos Camera scroll position (e.g. 2.0 or 2.35)
     * @param totalItems Total album count
     * @return Zune3DTransformResult with translateX, translateZ, rotateY, scale, zIndex, opacity
     */
    public static Zune3DTransformResult calculateZune3DCoverFlowTransform(float index, float scrollPos, int totalItems) {
        float d = index - scrollPos;
        float absD = Math.abs(d);
        float clampedD = Math.max(-1.0f, Math.min(1.0f, d));
        float absClampedD = Math.abs(clampedD);
        float outerStack = d - clampedD;
        float absOuterStack = Math.abs(outerStack);

        float rotateY = -clampedD * 66.0f;
        float translateX = clampedD * 145.0f + outerStack * 44.0f;
        float translateZ = (1.0f - absClampedD) * 135.0f - absOuterStack * 18.0f;
        float scale = 1.0f - absClampedD * 0.12f;

        // Z-Index: center cover is highest (100), decaying outward
        int zIndex = Math.max(1, Math.round(100.0f - absD * 10.0f));

        // Opacity: solid 1.0 for |d| <= 5.0, smooth fadeout from 5.0 to 6.5
        float opacity = 1.0f;
        if (absD > 5.0f) {
            float fade = (absD - 5.0f) / 1.5f;
            opacity = Math.max(0.0f, 1.0f - fade);
        }

        return new Zune3DTransformResult(
                roundTwoDecimals(translateX),
                roundTwoDecimals(translateZ),
                roundTwoDecimals(rotateY),
                roundThreeDecimals(scale),
                zIndex,
                roundThreeDecimals(opacity)
        );
    }

    /**
     * Updates physics simulation step over elapsed delta time dt in seconds.
     *
     * @param dt Elapsed seconds (e.g. 0.01667f for 60fps)
     * @return true if currently in motion, false if fully settled at target
     */
    public boolean updatePhysics(float dt) {
        if (dragging) {
            return true;
        }

        float maxIdx = Math.max(0, totalAlbums - 1);
        float dtClamped = Math.min(dt, 0.05f);
        float dtRatio = dtClamped / 0.01667f;

        if (flinging) {
            // 1. Heavy flywheel friction coasting
            float decay = (float) Math.pow(FLYWHEEL_FRICTION, dtRatio);
            velocity *= decay;
            currentPos += velocity * dtRatio;

            // Boundary overscroll damping
            if (currentPos < 0.0f) {
                currentPos += (0.0f - currentPos) * Math.min(1.0f, 16.0f * dtClamped);
                velocity *= 0.5f;
            } else if (currentPos > maxIdx) {
                currentPos += (maxIdx - currentPos) * Math.min(1.0f, 16.0f * dtClamped);
                velocity *= 0.5f;
            }

            // Lock onto nearest target when velocity drops below threshold
            if (Math.abs(velocity) < 0.015f) {
                flinging = false;
                velocity = 0.0f;
                targetPos = Math.max(0.0f, Math.min(maxIdx, Math.round(currentPos)));
            }
            return true;
        } else {
            // 2. Snappy critically-damped spring snap
            float target = Math.max(0.0f, Math.min(maxIdx, targetPos));
            float diff = target - currentPos;

            if (Math.abs(diff) < 0.005f && Math.abs(velocity) < 0.005f) {
                currentPos = target;
                velocity = 0.0f;
                return false; // Settled
            } else {
                float force = (diff * SPRING_STIFFNESS - velocity * 0.50f) * dtRatio;
                velocity = (velocity + force) * SPRING_DAMPING;
                currentPos += velocity * dtRatio;
                return true; // Still animating
            }
        }
    }

    /**
     * Direct pointer drag movement handler.
     *
     * @param dx Total horizontal displacement since pointer down
     * @param startPos Scroll position at start of drag
     */
    public void onDrag(float dx, float startPos) {
        float deltaIndex = -dx / PIXELS_PER_ALBUM;
        float nextPos = startPos + deltaIndex;
        float maxIdx = Math.max(0, totalAlbums - 1);

        // Boundary resistance damping (0.25x beyond bounds)
        if (nextPos < 0.0f) {
            nextPos = nextPos * 0.25f;
        } else if (nextPos > maxIdx) {
            nextPos = maxIdx + (nextPos - maxIdx) * 0.25f;
        }

        this.currentPos = nextPos;
    }

    /**
     * Determines whether a pointer gesture qualifies as a click/tap or a drag.
     * Strict threshold: distance < 6.0px and hasMoved is false.
     */
    public static boolean isClickGesture(float startX, float startY, float endX, float endY, boolean hasMoved) {
        if (hasMoved) return false;
        float distance = (float) Math.hypot(endX - startX, endY - startY);
        return distance < CLICK_THRESHOLD_PX;
    }

    /**
     * Handles tap on an album card:
     * - Center album tap: returns true indicating album action (open/flip)
     * - Side album tap: shifts targetPos to candidate and returns false
     *
     * @param clickedIndex Index of album touched
     * @return true if center album was tapped, false if side album was centered
     */
    public boolean handleCardTap(int clickedIndex) {
        int centerIdx = getActiveCenterIndex();
        if (clickedIndex == centerIdx) {
            return true;
        } else {
            setTargetPos(clickedIndex);
            return false;
        }
    }

    private static float roundTwoDecimals(float val) {
        return Math.round(val * 100.0f) / 100.0f;
    }

    private static float roundThreeDecimals(float val) {
        return Math.round(val * 1000.0f) / 1000.0f;
    }
}
