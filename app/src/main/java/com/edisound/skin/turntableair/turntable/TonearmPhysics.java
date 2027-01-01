package com.edisound.skin.turntableair.turntable;

/**
 * Simulasi fisika lengan jarum piringan hitam (Tonearm Tracking Physics).
 * 
 * Mengatur:
 * 1. Sudut Tracking Alur Piringan:
 *    - Posisi Parkir (Resting Angle): -6.0° (di luar lingkar piringan)
 *    - Posisi Awal Alur Luar (Outer Groove Angle): 22.0° (progres 0%, detik 00:00)
 *    - Posisi Akhir Alur Dalam (Inner Groove Angle): 33.0° (progres 100%, batas label tengah)
 * 2. Transisi Mekanis & Peredam (Spring / Damping Smoothing):
 *    - Drop-in settle time ~550ms dari posisi parkir ke alur luar.
 *    - Disc-swap lift & drop sequence ~420ms saat pergantian lagu (Next / Prev).
 *    - Tracking alur halus responsif ~150ms saat pemutaran normal maupun scrubbing maju/mundur.
 * 
 * Kompatibel dengan Java 7 murni.
 */
public class TonearmPhysics {

    public static final double PARK_ANGLE = -6.0;
    public static final double OUTER_GROOVE_ANGLE = 22.0;
    public static final double INNER_GROOVE_ANGLE = 33.0;
    public static final double GROOVE_SPAN_DEG = INNER_GROOVE_ANGLE - OUTER_GROOVE_ANGLE; // 11.0°

    public static final double DROP_IN_SETTLE_TIME_SEC = 0.55;  // 550ms
    public static final double DISC_SWAP_SETTLE_TIME_SEC = 0.42; // 420ms

    private boolean armEngaged = false;
    private boolean trackingGroove = false;
    private boolean isSwapping = false;

    private double currentAngle = PARK_ANGLE;
    private double targetAngle = PARK_ANGLE;

    private double dropInTimerSec = 0.0;
    private double discSwapTimerSec = 0.0;
    private String currentTrackId = null;

    public TonearmPhysics() {
        this.currentAngle = PARK_ANGLE;
        this.targetAngle = PARK_ANGLE;
    }

    /**
     * Menghitung target sudut tonearm secara murni berdasarkan progres waktu audio.
     */
    public static double calculateTargetAngle(double currentTime, double duration, boolean isEngaged) {
        if (!isEngaged) {
            return PARK_ANGLE;
        }
        double progress = 0.0;
        if (duration > 0.0) {
            progress = Math.min(1.0, Math.max(0.0, currentTime / duration));
        }
        return OUTER_GROOVE_ANGLE + progress * GROOVE_SPAN_DEG;
    }

    /**
     * Memperbarui simulasi posisi dan peredam sudut tonearm berdasarkan jeda waktu deltaTime.
     *
     * @param deltaTimeSec Jeda waktu antar frame (detik)
     * @param isPlaying    Status pemutaran audio
     * @param currentTime  Posisi detik pemutaran saat ini
     * @param duration     Total durasi lagu
     */
    public synchronized void update(double deltaTimeSec, boolean isPlaying, double currentTime, double duration) {
        if (deltaTimeSec <= 0.0) return;

        // 1. Tangani timer disc-swap (Next / Prev track change)
        if (isSwapping) {
            discSwapTimerSec -= deltaTimeSec;
            if (discSwapTimerSec <= 0.0) {
                isSwapping = false;
                discSwapTimerSec = 0.0;
                if (isPlaying) {
                    setArmEngaged(true);
                }
            }
        }

        // 2. Tangani status arm engaged berdasarkan isPlaying jika tidak sedang swap disc
        if (!isSwapping) {
            if (!isPlaying && armEngaged) {
                setArmEngaged(false);
            } else if (isPlaying && !armEngaged) {
                setArmEngaged(true);
            }
        }

        // 3. Tangani timer transisi drop-in menuju mode tracking alur (550ms)
        if (armEngaged) {
            if (!trackingGroove) {
                dropInTimerSec += deltaTimeSec;
                if (dropInTimerSec >= DROP_IN_SETTLE_TIME_SEC) {
                    trackingGroove = true;
                }
            }
        } else {
            trackingGroove = false;
            dropInTimerSec = 0.0;
        }

        // 4. Hitung target angle
        this.targetAngle = calculateTargetAngle(currentTime, duration, this.armEngaged);

        // 5. Interpolasi Peredam (Spring / Damping Smoothing)
        double diff = this.targetAngle - this.currentAngle;
        if (Math.abs(diff) < 0.05) {
            this.currentAngle = this.targetAngle;
        } else {
            // Waktu respons: ~80ms saat tracking alur (settle 150ms), ~180ms saat drop/lift (settle 550ms)
            double tau = trackingGroove ? 0.08 : 0.18;
            double factor = 1.0 - Math.exp(-deltaTimeSec / tau);
            this.currentAngle += diff * factor;
        }
    }

    /**
     * Memulai sekuens pertukaran piringan fisik (disc-swap) saat lagu berganti.
     */
    public synchronized void onTrackChanged(String newTrackId, boolean isPlaying) {
        if (newTrackId == null) return;
        if (this.currentTrackId != null && this.currentTrackId.equals(newTrackId)) {
            return;
        }
        this.currentTrackId = newTrackId;
        this.isSwapping = true;
        this.discSwapTimerSec = DISC_SWAP_SETTLE_TIME_SEC;
        setArmEngaged(false);
    }

    public synchronized void setArmEngaged(boolean engaged) {
        this.armEngaged = engaged;
        if (!engaged) {
            this.trackingGroove = false;
            this.dropInTimerSec = 0.0;
        }
    }

    public synchronized boolean isArmEngaged() {
        return armEngaged;
    }

    public synchronized boolean isTrackingGroove() {
        return trackingGroove;
    }

    public synchronized boolean isSwapping() {
        return isSwapping;
    }

    public synchronized double getCurrentAngle() {
        return currentAngle;
    }

    public synchronized double getTargetAngle() {
        return targetAngle;
    }

    public synchronized String getCurrentTrackId() {
        return currentTrackId;
    }

    public synchronized void reset() {
        this.armEngaged = false;
        this.trackingGroove = false;
        this.isSwapping = false;
        this.currentAngle = PARK_ANGLE;
        this.targetAngle = PARK_ANGLE;
        this.dropInTimerSec = 0.0;
        this.discSwapTimerSec = 0.0;
        this.currentTrackId = null;
    }
}
