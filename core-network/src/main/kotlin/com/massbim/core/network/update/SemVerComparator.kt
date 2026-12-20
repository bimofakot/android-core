package com.massbim.core.network.update

import java.util.Locale

public data class SemVer(
    val major: Int,
    val minor: Int,
    val patch: Int,
    val preRelease: String? = null,
) : Comparable<SemVer> {
    override fun compareTo(other: SemVer): Int =
        when {
            major != other.major -> major.compareTo(other.major)
            minor != other.minor -> minor.compareTo(other.minor)
            patch != other.patch -> patch.compareTo(other.patch)
            else -> comparePreRelease(other.preRelease)
        }

    private fun comparePreRelease(otherPreRelease: String?): Int {
        val thisPre = preRelease?.takeIf { it.isNotBlank() }
        val otherPre = otherPreRelease?.takeIf { it.isNotBlank() }
        if (thisPre == otherPre) return 0
        if (thisPre == null) return 1
        if (otherPre == null) return -1

        val thisParts = thisPre.split('.')
        val otherParts = otherPre.split('.')
        val commonSize = minOf(thisParts.size, otherParts.size)
        for (i in 0 until commonSize) {
            val cmp = comparePreReleasePart(thisParts[i], otherParts[i])
            if (cmp != 0) return cmp
        }
        return thisParts.size.compareTo(otherParts.size)
    }

    private fun comparePreReleasePart(
        left: String,
        right: String,
    ): Int {
        val leftNum = left.toIntOrNull()
        val rightNum = right.toIntOrNull()
        return when {
            leftNum != null && rightNum != null -> leftNum.compareTo(rightNum)
            leftNum != null -> -1
            rightNum != null -> 1
            else -> left.compareTo(right)
        }
    }
}

/**
 * Pembanding versi SemVer (major.minor.patch[-preRelease]) secara numerik.
 * Menjamin 0.10.0 > 0.9.0, 1.0.0 > 1.0.0-beta.1, serta mengabaikan prefix 'v'.
 */
public object SemVerComparator {
    private val SEMVER_REGEX = Regex("""^(\d+)\.(\d+)(?:\.(\d+))?(?:-([0-9A-Za-z.-]+))?(?:\+[0-9A-Za-z.-]+)?$""")

    public fun normalizeVersionTag(rawVersion: String): String =
        rawVersion
            .trim()
            .removePrefix("v")
            .removePrefix("V")
            .trim()
            .lowercase(Locale.ROOT)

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

    public fun compare(
        leftVersion: String,
        rightVersion: String,
    ): Int {
        val left = parse(leftVersion)
        val right = parse(rightVersion)
        if (left != null && right != null) {
            return left.compareTo(right)
        }
        return normalizeVersionTag(leftVersion).compareTo(normalizeVersionTag(rightVersion))
    }

    public fun isNewerVersion(
        candidateVersion: String,
        currentVersion: String,
    ): Boolean {
        val candidate = parse(candidateVersion) ?: return false
        val current = parse(currentVersion) ?: return false
        return candidate > current
    }
}
