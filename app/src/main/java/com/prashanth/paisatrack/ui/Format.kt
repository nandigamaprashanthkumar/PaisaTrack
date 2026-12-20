package com.prashanth.paisatrack.ui

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Indian-style currency: ₹1,23,456.78 */
fun inr(amount: Double): String {
    val neg = amount < 0
    val v = Math.abs(amount)
    val whole = v.toLong()
    val paise = Math.round((v - whole) * 100).toInt()
    val s = whole.toString()
    val sb = StringBuilder()
    val n = s.length
    for (i in 0 until n) {
        sb.append(s[i])
        val fromEnd = n - 1 - i
        if (fromEnd > 2 && (fromEnd - 2) % 2 == 0) sb.append(',')
    }
    val paiseStr = if (paise > 0) "." + paise.toString().padStart(2, '0') else ""
    return (if (neg) "-₹" else "₹") + sb.toString() + paiseStr
}

private val timeFmt = SimpleDateFormat("dd MMM, hh:mm a", Locale.ENGLISH)
fun formatTime(ts: Long): String = timeFmt.format(Date(ts))
