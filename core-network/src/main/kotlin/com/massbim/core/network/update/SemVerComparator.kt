package com.massbim.core.network.update

import java.util.Locale

public data class SemVer(
    val major: Int,
    val minor: Int,
    val patch: Int,
) : Comparable<SemVer> {
    override fun compareTo(other: SemVer): Int {
        if (major != other.major) return major.compareTo(other.major)
        if (minor != other.minor) return minor.compareTo(other.minor)
        return patch.compareTo(other.patch)
    }
}

/**
 * Pembanding versi SemVer (major.minor.patch) secara numerik.
 * Menjamin 0.10.0 > 0.9.0 dan 1.0.0 > 0.9.0 serta mengabaikan prefix 'v'.
 */
public object SemVerComparator {

    private val SEMVER_REGEX = Regex("^(\\d+)\\.(\\d+)(?:\\.(\\d+))?(?:[-+].*)?$")

    public fun normalizeVersionTag(rawVersion: String): String {
        return rawVersion
            .trim()
            .removePrefix("v")
            .removePrefix("V")
            .trim()
            .lowercase(Locale.ROOT)
    }

    public fun parse(rawVersion: String): SemVer? {
        val cleaned = normalizeVersionTag(rawVersion)
        if (cleaned.isEmpty()) return null
        val match = SEMVER_REGEX.matchEntire(cleaned) ?: return null
        val major = match.groupValues[1].toIntOrNull() ?: return null
        val minor = match.groupValues[2].toIntOrNull() ?: return null
        val patch = match.groupValues[3].takeIf { it.isNotEmpty() }?.toIntOrNull() ?: 0
        return SemVer(major = major, minor = minor, patch = patch)
    }

    public fun compare(leftVersion: String, rightVersion: String): Int {
        val left = parse(leftVersion)
        val right = parse(rightVersion)
        if (left != null && right != null) {
            return left.compareTo(right)
        }
        return normalizeVersionTag(leftVersion).compareTo(normalizeVersionTag(rightVersion))
    }

    public fun isNewerVersion(candidateVersion: String, currentVersion: String): Boolean {
        val candidate = parse(candidateVersion) ?: return false
        val current = parse(currentVersion) ?: return false
        return candidate > current
    }
}
