package io.github.samolego.canta.util

internal fun SafetyRule.possiblyApplies(profile: DeviceProfile): Boolean {
    if (matches(profile)) return true
    val parts = scope.split(':')
    return when (parts[0].uppercase()) {
        "BRAND" -> {
            val brand = parts.getOrNull(1)
            brand.isNullOrBlank() || profile.brand.isBlank() || profile.brand.equals("unknown", true) ||
                profile.manufacturer.isBlank() || profile.manufacturer.equals("unknown", true) || brand.equals(profile.manufacturer, true)
        }
        "MODEL" -> profile.device.isBlank() || profile.device.equals("unknown", true)
        "ROM" -> {
            // The upstream stock fallback also covers unrecognized vendor ROMs.
            profile.rom.lowercase() in setOf("stock", "unknown", "other", "") ||
                (parts.getOrNull(1).equals(profile.rom, true) && profile.romVersion <= 0)
        }
        else -> true // Unknown scope: do not silently discard a restrictive rule.
    }
}
