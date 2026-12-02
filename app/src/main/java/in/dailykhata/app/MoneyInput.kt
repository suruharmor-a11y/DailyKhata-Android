package com.dailykhata.app

import java.math.RoundingMode

object MoneyInput {
    fun parsePaise(raw: String): Long? = runCatching {
        val value = raw.trim().replace(",", "").toBigDecimal()
        require(value.signum() > 0)
        value.setScale(2, RoundingMode.UNNECESSARY).movePointRight(2).longValueExact()
    }.getOrNull()
}
