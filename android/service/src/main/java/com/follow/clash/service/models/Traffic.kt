package com.follow.clash.service.models

data class Traffic(
    val up: Long,
    val down: Long,
)

private val Long.formatBytes: String
    get() {
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        var value = toDouble()
        var unit = 0
        while (value >= 1024 && unit < units.lastIndex) {
            value /= 1024
            unit++
        }
        return if (unit == 0) {
            "${value.toLong()}${units[unit]}"
        } else {
            "%.1f${units[unit]}".format(value)
        }
    }

val Traffic.speedText: String
    get() = "${up.formatBytes}/s↑  ${down.formatBytes}/s↓"

private val Long.compactBytes: String
    get() {
        val units = arrayOf("", "K", "M", "G", "T")
        var value = toDouble()
        var unit = 0
        while (value >= 1024 && unit < units.lastIndex) {
            value /= 1024
            unit++
        }
        val number = when {
            unit == 0 || value >= 10 -> "%.0f".format(value)
            else -> "%.1f".format(value).removeSuffix(".0")
        }
        return "$number${units[unit]}"
    }

private fun Traffic.compactText(total: Traffic): String =
    "↑${up.compactBytes} ↓${down.compactBytes} · " +
        "↑${total.up.compactBytes} ↓${total.down.compactBytes}"

// The core rates the two counter sets on its own ticker, so a sample can
// briefly disagree; direct traffic never goes below zero.
operator fun Traffic.minus(other: Traffic): Traffic = Traffic(
    up = (up - other.up).coerceAtLeast(0),
    down = (down - other.down).coerceAtLeast(0),
)

fun splitTrafficText(
    proxySpeed: Traffic,
    directSpeed: Traffic,
    proxyTotal: Traffic,
    directTotal: Traffic,
): String = "代理 ${proxySpeed.compactText(proxyTotal)}\n" +
    "直连 ${directSpeed.compactText(directTotal)}"

val idleSplitTrafficText: String
    get() = splitTrafficText(
        Traffic(up = 0, down = 0),
        Traffic(up = 0, down = 0),
        Traffic(up = 0, down = 0),
        Traffic(up = 0, down = 0),
    )
