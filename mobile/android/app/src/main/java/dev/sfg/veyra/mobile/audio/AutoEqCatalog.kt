/*
 * Copyright (C) 2026 SFG545 / AKASHI DEV
 *
 * This file is part of Veyra Music.
 *
 * Veyra Music is free software: you can redistribute it and/or modify it under the
 * terms of the GNU Affero General Public License as published by the Free
 * Software Foundation, either version 3 of the License, or (at your option) any
 * later version.
 */

package dev.sfg.veyra.mobile.audio

/** Compensation style applied from an [AutoEqProfile]. */
enum class HeadphoneCurveStyle {
    AUTOEQ_HARMAN,
    OFFICIAL_SIGNATURE,
}

/**
 * Curated 10-band compensation profile for a headphone or IEM model.
 * Bands correspond to EQ_BANDS: [32, 64, 125, 250, 500, 1k, 2k, 4k, 8k, 16k] Hz.
 */
data class AutoEqProfile(
    val id: String,
    val brand: String,
    val displayName: String,
    val matchTokens: List<String>,
    val gains: List<Float>,
    val officialGains: List<Float>,
) {
    fun gainsFor(style: HeadphoneCurveStyle): List<Float> =
        if (style == HeadphoneCurveStyle.OFFICIAL_SIGNATURE) officialGains else gains
}

object AutoEqCatalog {
    // Specific sub-model tokens come BEFORE generic family tokens so exact models win.
    val profiles: List<AutoEqProfile> = listOf(
        // QCY
        AutoEqProfile(
            id = "autoeq_qcy_h3",
            brand = "QCY",
            displayName = "QCY H3 / H3 Pro ANC",
            matchTokens = listOf("qcy h3", "qcy-h3", "h3 anc", "h3 pro"),
            gains = listOf(-1.5f, -2.5f, -2.0f, -0.5f, 1.0f, 1.5f, 2.5f, 2.0f, 1.0f, 1.5f),
            officialGains = listOf(1.5f, 1.0f, -0.5f, 0.0f, 0.5f, 1.0f, 2.0f, 2.5f, 2.0f, 1.5f),
        ),
        AutoEqProfile(
            id = "autoeq_qcy_ht20",
            brand = "QCY",
            displayName = "QCY HT20 / MeloBuds N20",
            matchTokens = listOf("melobuds n20", "qcy ht20", "qcy-ht20", "ht20"),
            gains = listOf(-0.5f, -1.5f, -1.5f, -0.5f, 1.0f, 1.5f, 2.0f, 1.5f, 0.5f, 1.5f),
            officialGains = listOf(2.0f, 1.5f, 0.0f, -0.5f, 0.5f, 1.5f, 2.0f, 2.0f, 1.5f, 1.5f),
        ),
        AutoEqProfile(
            id = "autoeq_qcy_melobuds",
            brand = "QCY",
            displayName = "QCY MeloBuds Pro / HT05 / HT07",
            matchTokens = listOf("melobuds pro", "melobuds", "qcy ht05", "qcy-ht05", "qcy ht07", "qcy-ht07", "qcy t13"),
            gains = listOf(0.0f, -1.5f, -2.0f, -1.0f, 1.0f, 1.5f, 2.0f, 1.5f, 0.5f, 1.5f),
            officialGains = listOf(2.0f, 1.0f, -0.5f, 0.0f, 1.0f, 1.5f, 2.0f, 2.0f, 1.0f, 1.5f),
        ),

        // Sony
        AutoEqProfile(
            id = "autoeq_wh1000xm5",
            brand = "Sony",
            displayName = "Sony WH-1000XM5",
            matchTokens = listOf("wh-1000xm5", "wh1000xm5"),
            gains = listOf(-1.5f, -3.0f, -4.0f, -2.5f, 1.0f, 2.0f, 3.5f, 2.5f, 1.5f, 2.0f),
            officialGains = listOf(1.5f, 0.5f, -1.5f, -1.0f, 1.0f, 1.5f, 2.5f, 2.0f, 1.5f, 2.0f),
        ),
        AutoEqProfile(
            id = "autoeq_wh1000xm4",
            brand = "Sony",
            displayName = "Sony WH-1000XM4",
            matchTokens = listOf("wh-1000xm4", "wh1000xm4"),
            gains = listOf(-2.0f, -4.0f, -4.5f, -2.5f, 1.5f, 2.5f, 3.5f, 2.5f, 1.5f, 2.5f),
            officialGains = listOf(1.5f, 0.0f, -2.0f, -1.0f, 1.0f, 2.0f, 2.5f, 2.0f, 1.5f, 2.0f),
        ),
        AutoEqProfile(
            id = "autoeq_wf1000xm5",
            brand = "Sony",
            displayName = "Sony WF-1000XM5",
            matchTokens = listOf("wf-1000xm5", "wf1000xm5"),
            gains = listOf(0.5f, -1.0f, -1.5f, -1.0f, 0.5f, 1.5f, 2.5f, 3.0f, 2.0f, 1.5f),
            officialGains = listOf(2.0f, 1.0f, -0.5f, 0.0f, 0.5f, 1.5f, 2.0f, 2.5f, 2.0f, 1.5f),
        ),
        AutoEqProfile(
            id = "autoeq_sony_ult",
            brand = "Sony",
            displayName = "Sony ULT WEAR",
            matchTokens = listOf("ult wear", "wh-ult900n"),
            gains = listOf(-3.5f, -4.5f, -3.5f, -1.5f, 1.0f, 2.0f, 3.0f, 2.5f, 1.5f, 2.0f),
            officialGains = listOf(3.0f, 2.0f, -1.0f, -0.5f, 0.5f, 1.5f, 2.0f, 2.0f, 1.5f, 1.5f),
        ),
        AutoEqProfile(
            id = "autoeq_sony_linkbuds_s",
            brand = "Sony",
            displayName = "Sony LinkBuds S",
            matchTokens = listOf("linkbuds s", "wf-ls900n"),
            gains = listOf(0.5f, -1.0f, -1.5f, -0.5f, 0.5f, 1.5f, 2.0f, 2.0f, 1.5f, 1.5f),
            officialGains = listOf(2.0f, 1.0f, -0.5f, 0.0f, 0.5f, 1.5f, 2.0f, 2.0f, 1.5f, 1.5f),
        ),

        // Apple
        AutoEqProfile(
            id = "autoeq_airpods_pro",
            brand = "Apple",
            displayName = "Apple AirPods Pro 1 / 2",
            matchTokens = listOf("airpods pro"),
            gains = listOf(2.0f, 1.0f, -0.5f, -1.0f, 0.5f, 1.0f, 0.5f, 1.5f, 2.0f, 2.5f),
            officialGains = listOf(2.5f, 1.5f, 0.5f, 0.0f, 0.5f, 1.0f, 1.0f, 1.5f, 2.0f, 2.0f),
        ),
        AutoEqProfile(
            id = "autoeq_airpods_max",
            brand = "Apple",
            displayName = "Apple AirPods Max",
            matchTokens = listOf("airpods max"),
            gains = listOf(1.5f, 0.5f, -0.5f, -0.5f, 0.5f, 1.5f, 3.0f, 2.0f, 1.0f, 2.0f),
            officialGains = listOf(2.0f, 1.5f, 0.5f, 0.0f, 0.5f, 1.5f, 2.0f, 1.5f, 1.5f, 2.0f),
        ),
        AutoEqProfile(
            id = "autoeq_airpods_34",
            brand = "Apple",
            displayName = "Apple AirPods 3 / 4",
            matchTokens = listOf("airpods 4", "airpods 3", "airpods"),
            gains = listOf(3.5f, 2.0f, -0.5f, -1.5f, 0.0f, 1.0f, 1.5f, 1.5f, 1.0f, 1.5f),
            officialGains = listOf(3.0f, 2.0f, 0.5f, -0.5f, 0.5f, 1.0f, 1.5f, 1.5f, 1.5f, 1.5f),
        ),
        AutoEqProfile(
            id = "autoeq_earpods",
            brand = "Apple",
            displayName = "Apple EarPods (USB-C / 3.5mm)",
            matchTokens = listOf("earpods"),
            gains = listOf(4.5f, 2.5f, 0.0f, -1.0f, 0.0f, 0.5f, 1.0f, 1.5f, 2.0f, 2.5f),
            officialGains = listOf(3.5f, 2.5f, 0.5f, 0.0f, 0.5f, 1.0f, 1.5f, 1.5f, 1.5f, 2.0f),
        ),

        // Samsung
        AutoEqProfile(
            id = "autoeq_galaxy_buds3_pro",
            brand = "Samsung",
            displayName = "Samsung Galaxy Buds3 Pro",
            matchTokens = listOf("buds3 pro", "galaxy buds3"),
            gains = listOf(0.5f, -0.5f, -1.5f, -1.0f, 0.5f, 1.5f, 1.0f, 0.0f, -1.0f, 1.0f),
            officialGains = listOf(2.0f, 1.5f, 0.0f, -0.5f, 0.5f, 1.5f, 1.5f, 1.5f, 1.0f, 1.5f),
        ),
        AutoEqProfile(
            id = "autoeq_galaxy_buds_pro",
            brand = "Samsung",
            displayName = "Samsung Galaxy Buds2 Pro / Pro",
            matchTokens = listOf("galaxy buds2 pro", "galaxy buds pro", "buds2 pro"),
            gains = listOf(1.0f, 0.0f, -1.5f, -1.0f, 0.5f, 1.5f, 1.5f, 0.5f, -1.5f, 1.0f),
            officialGains = listOf(2.0f, 1.5f, 0.0f, -0.5f, 0.5f, 1.5f, 1.5f, 1.0f, 0.5f, 1.5f),
        ),
        AutoEqProfile(
            id = "autoeq_galaxy_buds_fe",
            brand = "Samsung",
            displayName = "Samsung Galaxy Buds FE",
            matchTokens = listOf("buds fe", "galaxy buds fe"),
            gains = listOf(1.0f, -0.5f, -1.5f, -0.5f, 0.5f, 1.0f, 1.5f, 1.0f, 0.5f, 1.5f),
            officialGains = listOf(2.5f, 1.5f, 0.0f, 0.0f, 0.5f, 1.0f, 1.5f, 1.5f, 1.0f, 1.5f),
        ),

        // Nothing / CMF
        AutoEqProfile(
            id = "autoeq_nothing_ear",
            brand = "Nothing",
            displayName = "Nothing Ear / Ear (a) / Ear (2)",
            matchTokens = listOf("nothing ear", "ear (2)", "ear (a)"),
            gains = listOf(0.5f, -1.5f, -2.0f, -1.0f, 1.0f, 1.5f, 2.0f, 1.0f, -1.0f, 1.5f),
            officialGains = listOf(2.5f, 1.5f, -0.5f, -0.5f, 0.5f, 1.5f, 2.0f, 2.0f, 1.0f, 1.5f),
        ),
        AutoEqProfile(
            id = "autoeq_cmf_buds",
            brand = "Nothing",
            displayName = "CMF Buds / Buds Pro 2",
            matchTokens = listOf("cmf buds", "buds pro 2"),
            gains = listOf(-1.5f, -2.5f, -2.0f, -1.0f, 1.0f, 1.5f, 2.0f, 1.5f, 0.5f, 1.5f),
            officialGains = listOf(2.5f, 1.5f, -0.5f, 0.0f, 0.5f, 1.5f, 2.0f, 2.0f, 1.5f, 1.5f),
        ),

        // Sennheiser
        AutoEqProfile(
            id = "autoeq_momentum4",
            brand = "Sennheiser",
            displayName = "Sennheiser Momentum 4",
            matchTokens = listOf("momentum 4", "m4ae"),
            gains = listOf(-1.5f, -2.5f, -2.0f, -1.0f, 1.0f, 1.5f, 2.0f, 2.0f, 1.0f, 1.5f),
            officialGains = listOf(1.5f, 0.5f, -1.0f, -0.5f, 0.5f, 1.5f, 2.0f, 1.5f, 1.5f, 1.5f),
        ),
        AutoEqProfile(
            id = "autoeq_hd600",
            brand = "Sennheiser",
            displayName = "Sennheiser HD 600 / HD 650",
            matchTokens = listOf("hd 600", "hd600", "hd 650", "hd650"),
            gains = listOf(5.0f, 3.5f, 1.0f, -1.0f, -0.5f, 0.0f, 0.5f, 1.0f, 1.5f, 2.0f),
            officialGains = listOf(3.0f, 2.0f, 0.5f, -0.5f, 0.0f, 0.5f, 1.0f, 1.0f, 1.5f, 1.5f),
        ),
        AutoEqProfile(
            id = "autoeq_ie200",
            brand = "Sennheiser",
            displayName = "Sennheiser IE 200",
            matchTokens = listOf("ie 200", "ie200"),
            gains = listOf(2.0f, 1.0f, 0.0f, -0.5f, 0.5f, 1.0f, 1.0f, 0.5f, -1.0f, 1.0f),
            officialGains = listOf(2.5f, 1.5f, 0.5f, 0.0f, 0.5f, 1.0f, 1.5f, 1.0f, 0.5f, 1.0f),
        ),

        // Bose
        AutoEqProfile(
            id = "autoeq_bose_qc",
            brand = "Bose",
            displayName = "Bose QuietComfort / QC Ultra",
            matchTokens = listOf("bose qc", "quietcomfort", "qc ultra"),
            gains = listOf(-1.0f, -2.0f, -2.5f, -1.0f, 1.0f, 2.0f, 2.5f, 1.5f, 1.0f, 2.0f),
            officialGains = listOf(2.0f, 1.0f, -1.0f, -0.5f, 0.5f, 1.5f, 2.0f, 1.5f, 1.5f, 2.0f),
        ),

        // Soundcore
        AutoEqProfile(
            id = "autoeq_soundcore",
            brand = "Soundcore",
            displayName = "Soundcore Space Q45 / Liberty 4 / Q30",
            matchTokens = listOf("soundcore", "space q45", "liberty 4", "life q30", "life q35"),
            gains = listOf(-1.5f, -3.0f, -2.5f, -1.0f, 1.0f, 2.0f, 2.5f, 1.5f, 0.0f, 1.5f),
            officialGains = listOf(2.0f, 1.0f, -1.0f, -0.5f, 0.5f, 1.5f, 2.0f, 1.5f, 1.0f, 1.5f),
        ),

        // JBL
        AutoEqProfile(
            id = "autoeq_jbl",
            brand = "JBL",
            displayName = "JBL Tour One M2 / Tune 770NC / Live",
            matchTokens = listOf("jbl tour", "jbl tune", "jbl live", "tune 770"),
            gains = listOf(0.5f, -1.0f, -1.5f, -0.5f, 0.5f, 1.0f, 1.5f, 1.5f, 1.0f, 1.5f),
            officialGains = listOf(2.5f, 1.5f, 0.0f, 0.0f, 0.5f, 1.0f, 1.5f, 2.0f, 1.5f, 1.5f),
        ),

        // Studio / Wired
        AutoEqProfile(
            id = "autoeq_m50x",
            brand = "Audio-Technica",
            displayName = "Audio-Technica ATH-M50x / M40x",
            matchTokens = listOf("m50x", "m40x", "ath-m50"),
            gains = listOf(1.5f, -0.5f, -1.5f, -1.0f, 1.5f, 2.0f, 1.5f, 1.0f, -1.0f, 1.5f),
            officialGains = listOf(2.0f, 1.0f, -0.5f, -0.5f, 1.0f, 1.5f, 1.5f, 1.0f, 0.5f, 1.5f),
        ),
        AutoEqProfile(
            id = "autoeq_dt770",
            brand = "Beyerdynamic",
            displayName = "Beyerdynamic DT 770 / DT 990 Pro",
            matchTokens = listOf("dt 770", "dt770", "dt 990", "dt990"),
            gains = listOf(3.0f, 1.5f, -1.0f, 0.0f, 1.5f, 1.5f, 0.5f, -2.5f, -3.5f, 0.5f),
            officialGains = listOf(2.5f, 1.5f, 0.0f, 0.0f, 1.0f, 1.5f, 1.0f, -1.0f, -1.5f, 0.5f),
        ),

        // IEMs
        AutoEqProfile(
            id = "autoeq_moondrop",
            brand = "Moondrop",
            displayName = "Moondrop Chu II / Aria 2",
            matchTokens = listOf("moondrop", "chu ii", "aria"),
            gains = listOf(2.0f, 1.0f, 0.0f, -0.5f, 0.0f, 0.5f, 0.5f, -0.5f, 0.0f, 1.0f),
            officialGains = listOf(2.5f, 1.5f, 0.5f, 0.0f, 0.0f, 0.5f, 1.0f, 0.5f, 0.5f, 1.0f),
        ),
        AutoEqProfile(
            id = "autoeq_truthear",
            brand = "Truthear",
            displayName = "Truthear Zero:RED / Hexa",
            matchTokens = listOf("truthear", "hexa", "zero:red"),
            gains = listOf(1.0f, 0.5f, -0.5f, -0.5f, 0.5f, 0.5f, 0.0f, -0.5f, 0.0f, 1.0f),
            officialGains = listOf(2.0f, 1.0f, 0.0f, 0.0f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 1.0f),
        ),
        AutoEqProfile(
            id = "autoeq_kz_iem",
            brand = "KZ",
            displayName = "KZ ZS10 Pro X / ZSN Pro",
            matchTokens = listOf("kz ", "zsn", "zs10"),
            gains = listOf(0.5f, -1.0f, -1.5f, -0.5f, 1.5f, 1.5f, 0.5f, -1.5f, -2.0f, 1.0f),
            officialGains = listOf(2.0f, 1.0f, -0.5f, 0.0f, 1.0f, 1.5f, 1.0f, -0.5f, -0.5f, 1.0f),
        ),

        // Xiaomi / Huawei / Edifier / Beats
        AutoEqProfile(
            id = "autoeq_redmi_xiaomi",
            brand = "Xiaomi",
            displayName = "Xiaomi / Redmi Buds 5 Pro",
            matchTokens = listOf("redmi buds", "xiaomi buds"),
            gains = listOf(1.0f, -1.0f, -2.0f, -1.0f, 1.0f, 2.0f, 2.5f, 1.5f, 0.5f, 1.5f),
            officialGains = listOf(2.5f, 1.5f, -0.5f, 0.0f, 0.5f, 1.5f, 2.0f, 2.0f, 1.0f, 1.5f),
        ),
        AutoEqProfile(
            id = "autoeq_huawei_freebuds",
            brand = "Huawei",
            displayName = "Huawei FreeBuds Pro 3",
            matchTokens = listOf("freebuds pro", "freebuds"),
            gains = listOf(0.5f, -1.0f, -1.5f, -0.5f, 0.5f, 1.5f, 2.0f, 1.5f, 1.0f, 1.5f),
            officialGains = listOf(2.0f, 1.0f, -0.5f, 0.0f, 0.5f, 1.5f, 2.0f, 1.5f, 1.5f, 1.5f),
        ),
        AutoEqProfile(
            id = "autoeq_edifier",
            brand = "Edifier",
            displayName = "Edifier WH950NB / W820NB Plus",
            matchTokens = listOf("edifier", "wh950nb", "w820nb"),
            gains = listOf(-1.0f, -2.0f, -1.5f, -0.5f, 1.0f, 1.5f, 2.0f, 1.5f, 1.0f, 1.5f),
            officialGains = listOf(1.5f, 0.5f, -0.5f, 0.0f, 0.5f, 1.5f, 2.0f, 1.5f, 1.5f, 1.5f),
        ),
        AutoEqProfile(
            id = "autoeq_beats_studio",
            brand = "Beats",
            displayName = "Beats Studio Pro / Fit Pro",
            matchTokens = listOf("beats studio", "studio pro", "fit pro"),
            gains = listOf(-1.5f, -2.5f, -2.0f, -1.0f, 1.0f, 2.0f, 2.5f, 2.0f, 1.5f, 2.0f),
            officialGains = listOf(2.5f, 1.5f, -0.5f, -0.5f, 0.5f, 1.5f, 2.0f, 2.0f, 1.5f, 1.5f),
        ),
    )

    fun findById(id: String): AutoEqProfile? {
        if (id.isBlank()) return null
        return profiles.firstOrNull { it.id == id }
    }

    fun matchDevice(deviceName: String): AutoEqProfile? {
        val normalized = deviceName.trim().lowercase()
        if (normalized.isBlank()) return null
        return profiles.firstOrNull { profile ->
            profile.matchTokens.any { token -> normalized.contains(token) }
        }
    }
}
