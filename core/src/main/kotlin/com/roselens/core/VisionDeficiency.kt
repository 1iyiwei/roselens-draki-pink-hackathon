package com.roselens.core

/**
 * Dichromacy types, each with a full-severity simulation matrix in linear RGB.
 *
 * Matrices from Machado, Oliveira & Fernandes (2009), "A Physiologically-based
 * Model for Simulation of Color Vision Deficiency", severity 1.0. Each row sums
 * to 1, so neutral grays are unchanged by simulation.
 */
enum class VisionDeficiency(val label: String, val description: String, val simulation: Mat3) {
    PROTANOPIA(
        "Protanopia",
        "Red-blind. Reds look dark and muddy, and red and green are hard to tell apart. Affects about 1 in 100 men.",
        Mat3.of(
            0.152286, 1.052583, -0.204868,
            0.114503, 0.786281, 0.099216,
            -0.003882, -0.048116, 1.051998,
        ),
    ),
    DEUTERANOPIA(
        "Deuteranopia",
        "Green-blind. Greens and reds look alike, both turning a brownish yellow. The most common type, about 1 in 100 men.",
        Mat3.of(
            0.367322, 0.860646, -0.227968,
            0.280085, 0.672501, 0.047413,
            -0.011820, 0.042940, 0.968881,
        ),
    ),
    TRITANOPIA(
        "Tritanopia",
        "Blue-yellow blind. Blues look greener and yellows look pinker. Very rare, and equal in men and women.",
        Mat3.of(
            1.255528, -0.076749, -0.178779,
            -0.078411, 0.930809, 0.147602,
            0.004733, 0.691367, 0.303900,
        ),
    ),
}
