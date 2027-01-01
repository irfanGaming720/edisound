package com.edisound.skin.turntableair.model;

/**
 * Metadata dan informasi donasi/dukungan "Support Project" EdiSound.
 * Terdiri dari integrasi SociaBuzz tip jar dan kode QRIS (Toserba Irfan Store).
 * Kompatibel dengan Java 7 murni.
 */
public final class SupportProjectInfo {

    public static final String TITLE = "Support Project";
    public static final String SUBTITLE = "SociaBuzz & QRIS \u2022 Support EdiSound development";
    public static final String DESCRIPTION = 
        "Thank you for using EdiSound! This project, along with all its interface themes, " +
        "is independently crafted with passion. If you'd like to support ongoing development " +
        "and future updates across EdiSound, you can leave a tip via SociaBuzz or scan the QRIS " +
        "code below. Every bit of support is deeply appreciated!";

    // QRIS Metadata
    public static final String QRIS_STORE_NAME = "Toserba Irfan Store";
    public static final String QRIS_NMID = "ID1026529262572";
    public static final String QRIS_IMAGE_ASSET = "qris-support.jpg";

    // SociaBuzz Tip Jar Metadata
    public static final String SOCIABUZZ_URL = "https://sociabuzz.com/irfanae";
    public static final String SOCIABUZZ_DISPLAY_URL = "sociabuzz.com/irfanae";

    private SupportProjectInfo() {
        // Utility / Value class non-instantiable
    }
}
