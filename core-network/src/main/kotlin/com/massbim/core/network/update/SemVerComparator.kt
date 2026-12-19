package com.massbim.core.network.update

import java.util.Locale

public data class SemVer(
    val major: Int,
    val minor: Int,
    val patch: Int,
    val preRelease: String? = null,
) : Comparable<SemVer> {
    override fun compareTo(other: SemVer): Int {
        if (major != other.major) return major.compareTo(other.major)
        if (minor != other.minor) return minor.compareTo(other.minor)
        if (patch != other.patch) return patch.compareTo(other.patch)

        val thisPre = preRelease?.takeIf { it.isNotBlank() }
        val otherPre = other.preRelease?.takeIf { it.isNotBlank() }
        if (thisPre == otherPre) return 0
        if (thisPre == null) return 1
        if (otherPre == null) return -1

        val thisParts = thisPre.split('.')
        val otherParts = otherPre.split('.')
        val maxParts = maxOf(thisParts.size, otherParts.size)
        for (i in 0 until maxParts) {
            val left = thisParts.getOrNull(i) ?: return -1
            val right = otherParts.getOrNull(i) ?: return 1
            val leftNum = left.toIntOrNull()
            val rightNum = right.toIntOrNull()
            val cmp = when {
                leftNum != null && rightNum != null -> leftNum.compareTo(rightNum)
                leftNum != null -> -1
                rightNum != null -> 1
                else -> left.compareTo(right)
            }
            if (cmp != 0) return cmp
        }
        return 0
    }
}

/**
 * Pembanding versi SemVer (major.minor.patch[-preRelease]) secara numerik.
 * Menjamin 0.10.0 > 0.9.0, 1.0.0 > 1.0.0-beta.1, serta mengabaikan prefix 'v'.
 */
public object SemVerComparator {

    private val SEMVER_REGEX = Regex("^(\\d+)\\.(\\d+)(?:\\.(\\d+))?(?:-([0-9A-Za-z.-]+))?(?:\\+[0-9A-Za-z.-]+)?$")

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
        val preRelease = match.groupValues[4].takeIf { it.isNotEmpty() }
        return SemVer(major = major, minor = minor, patch = patch, preRelease = preRelease)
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
