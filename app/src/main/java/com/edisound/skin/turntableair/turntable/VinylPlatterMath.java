package com.edisound.skin.turntableair.turntable;

/**
 * Perhitungan fisika putaran piringan hitam (Vinyl Platter Rotation).
 * Mengatur kecepatan putar standar piringan hitam LP 33⅓ RPM (200.0 derajat/detik),
 * akumulasi sudut kontinu bebas overflow, serta preservasi posisi sudut saat pause/resume.
 * Kompatibel dengan Java 7 murni.
 */
public final class VinylPlatterMath {

    /** Kecepatan putar standar vinyl LP: 33⅓ putaran per menit */
    public static final double VINYL_RPM_33_THIRD = 33.333333333333336;

    /**
     * Kecepatan angular standar dalam derajat per detik.
     * (100 / 3) * (360 / 60) = (100 / 3) * 6 = 200.0 deg/detik.
     * Satu putaran penuh 360° ditempuh tepat dalam 1.80 detik.
     */
    public static final double ROTATION_SPEED_DEG_PER_SEC = 200.0;

    /** Akselerasi inertia spin-up & spin-down (derajat / detik^2) */
    public static final double DEFAULT_ANGULAR_ACCEL = 600.0;

    private VinylPlatterMath() {
        // Utility non-instantiable
    }

    /**
     * Mengakumulasikan sudut putaran piringan hitam secara presisi berdasarkan deltaTimeSeconds.
     *
     * @param currentAngleDeg Sudut saat ini (derajat)
     * @param deltaTimeSec    Jeda waktu frame saat ini (detik)
     * @param isSpinning      True jika motor pemutar sedang berputar aktif
     * @return Sudut baru terakumulasi dalam rentang [0.0, 360.0) tanpa lonjakan atau overflow
     */
    public static double stepPlatterAngle(double currentAngleDeg, double deltaTimeSec, boolean isSpinning) {
        if (!isSpinning || deltaTimeSec <= 0.0) {
            return normalizeAngle(currentAngleDeg);
        }
        double deltaAngle = ROTATION_SPEED_DEG_PER_SEC * deltaTimeSec;
        return normalizeAngle(currentAngleDeg + deltaAngle);
    }

    /**
     * Mengakumulasikan sudut dengan simulasi inersia mekanis motor piringan hitam.
     */
    public static double stepVelocityWithInertia(double currentVelocityDegPerSec, boolean targetSpinning,
                                                 double deltaTimeSec, double accelDegPerSec2) {
        if (deltaTimeSec <= 0.0) return currentVelocityDegPerSec;
        double targetVel = targetSpinning ? ROTATION_SPEED_DEG_PER_SEC : 0.0;
        double maxDelta = Math.abs(accelDegPerSec2 * deltaTimeSec);

        if (targetVel > currentVelocityDegPerSec) {
            return Math.min(targetVel, currentVelocityDegPerSec + maxDelta);
        } else if (targetVel < currentVelocityDegPerSec) {
            return Math.max(targetVel, currentVelocityDegPerSec - maxDelta);
        }
        return targetVel;
    }

    /**
     * Menormalkan sudut derajat ke dalam rentang standar [0.0, 360.0).
     */
    public static double normalizeAngle(double angleDeg) {
        double wrapped = angleDeg % 360.0;
        if (wrapped < 0.0) {
            wrapped += 360.0;
        }
        return wrapped;
    }
}
