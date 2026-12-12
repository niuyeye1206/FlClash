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

val Traffic.totalText: String
    get() = "${up.formatBytes}↑  ${down.formatBytes}↓"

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
): String = "代理 ${proxySpeed.speedText}  共 ${proxyTotal.totalText}\n" +
    "直连 ${directSpeed.speedText}  共 ${directTotal.totalText}"

val idleSplitTrafficText: String
    get() = splitTrafficText(
        Traffic(up = 0, down = 0),
        Traffic(up = 0, down = 0),
        Traffic(up = 0, down = 0),
        Traffic(up = 0, down = 0),
    )
