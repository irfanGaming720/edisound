package com.edisound.skin.turntableair.turntable;

/**
 * Controller orkestrator simulasi piringan hitam dan lengan jarum (Tonearm) Turntable Air.
 * Menggabungkan perhitungan sudut putaran vinyl 33⅓ RPM dengan fisika peredam lengan jarum.
 * Kompatibel dengan Java 7 murni.
 */
public class TurntableController {

    private double platterAngleDeg = 0.0;
    private final TonearmPhysics tonearm;

    public TurntableController() {
        this.tonearm = new TonearmPhysics();
    }

    public TonearmPhysics getTonearm() {
        return tonearm;
    }

    public double getPlatterAngleDeg() {
        return platterAngleDeg;
    }

    /**
     * Memperbarui simulasi frame demi frame (cocok untuk render loop 60 FPS).
     *
     * @param deltaTimeSec Jeda waktu antar frame (detik)
     * @param isPlaying    Status pemutaran audio
     * @param currentTime  Posisi detik pemutaran lagu saat ini
     * @param duration     Total durasi lagu (detik)
     * @return Snapshot TurntableSimulationState terkini
     */
    public synchronized TurntableSimulationState update(double deltaTimeSec, boolean isPlaying,
                                                        double currentTime, double duration) {
        // 1. Update fisika tonearm
        tonearm.update(deltaTimeSec, isPlaying, currentTime, duration);

        // 2. Putar piringan hitam jika sedang berputar aktif dan jarum engaged
        boolean shouldSpin = isPlaying && tonearm.isArmEngaged();
        this.platterAngleDeg = VinylPlatterMath.stepPlatterAngle(this.platterAngleDeg, deltaTimeSec, shouldSpin);

        double progress = 0.0;
        if (duration > 0.0) {
            progress = Math.min(1.0, Math.max(0.0, currentTime / duration));
        }

        return new TurntableSimulationState(
                this.platterAngleDeg,
                tonearm.getCurrentAngle(),
                shouldSpin,
                tonearm.isArmEngaged(),
                tonearm.isTrackingGroove(),
                tonearm.isSwapping(),
                progress
        );
    }

    /**
     * Notifikasi saat track berganti (memicu sekuens angkat jarum & swap piringan).
     */
    public synchronized void onTrackChanged(String newTrackId, boolean isPlaying) {
        tonearm.onTrackChanged(newTrackId, isPlaying);
    }

    public synchronized void reset() {
        this.platterAngleDeg = 0.0;
        tonearm.reset();
    }
}
