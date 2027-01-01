package com.edisound.skin.turntableair.turntable;

/**
 * Snapshot state lengkap simulasi Turntable Air per frame.
 * Berisi sudut putaran piringan hitam, sudut tonearm, serta status engagement mekanis.
 * Kompatibel dengan Java 7 murni.
 */
public class TurntableSimulationState {

    private final double platterAngleDeg;
    private final double tonearmAngleDeg;
    private final boolean spinning;
    private final boolean armEngaged;
    private final boolean trackingGroove;
    private final boolean swappingDisc;
    private final double progress;

    public TurntableSimulationState(double platterAngleDeg, double tonearmAngleDeg,
                                    boolean spinning, boolean armEngaged,
                                    boolean trackingGroove, boolean swappingDisc,
                                    double progress) {
        this.platterAngleDeg = platterAngleDeg;
        this.tonearmAngleDeg = tonearmAngleDeg;
        this.spinning = spinning;
        this.armEngaged = armEngaged;
        this.trackingGroove = trackingGroove;
        this.swappingDisc = swappingDisc;
        this.progress = progress;
    }

    public double getPlatterAngleDeg() {
        return platterAngleDeg;
    }

    public double getTonearmAngleDeg() {
        return tonearmAngleDeg;
    }

    public boolean isSpinning() {
        return spinning;
    }

    public boolean isArmEngaged() {
        return armEngaged;
    }

    public boolean isTrackingGroove() {
        return trackingGroove;
    }

    public boolean isSwappingDisc() {
        return swappingDisc;
    }

    public double getProgress() {
        return progress;
    }

    @Override
    public String toString() {
        return "TurntableState{platter=" + String.format("%.1f", platterAngleDeg) +
                "°, tonearm=" + String.format("%.2f", tonearmAngleDeg) +
                "°, engaged=" + armEngaged +
                ", tracking=" + trackingGroove + "}";
    }
}
