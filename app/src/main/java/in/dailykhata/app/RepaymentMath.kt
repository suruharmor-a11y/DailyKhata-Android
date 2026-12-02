package com.dailykhata.app

object RepaymentMath {
    fun remaining(principalPaise: Long, paidPaise: Long): Long {
        require(principalPaise > 0L) { "मूल उधार राशि अमान्य है" }
        require(paidPaise >= 0L) { "भुगतान राशि अमान्य है" }
        require(paidPaise <= principalPaise) { "भुगतान मूल उधार से अधिक नहीं हो सकता" }
        return Math.subtractExact(principalPaise, paidPaise)
    }

    fun status(principalPaise: Long, paidPaise: Long): String = when (remaining(principalPaise, paidPaise)) {
        principalPaise -> "PENDING"
        0L -> "COMPLETED"
        else -> "PARTIAL"
    }
}
