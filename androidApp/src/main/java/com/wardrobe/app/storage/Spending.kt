package com.wardrobe.app.storage

import com.wardrobe.shared.catalog.PriceMode
import com.wardrobe.shared.catalog.SpendingLine
import com.wardrobe.shared.catalog.SpendingSummary
import java.math.BigInteger

/** 以分累加记录，避免多个合法大额档案相加时溢出。 */
internal fun summarizeSpending(lines: List<SpendingLine>): SpendingSummary {
    var known = BigInteger.ZERO
    var deposits = BigInteger.ZERO
    var recorded = 0
    var pending = 0
    var missing = 0
    val unique = lines.distinctBy { it.id }
    for (line in unique) {
        val price = line.price
        when (price.mode) {
            PriceMode.NONE -> missing++
            PriceMode.FULL -> {
                known += BigInteger.valueOf(requireNotNull(price.full))
                recorded++
            }
            PriceMode.SPLIT -> {
                val deposit = BigInteger.valueOf(requireNotNull(price.deposit))
                val balance = price.balance
                if (balance == null) {
                    deposits += deposit
                    pending++
                } else {
                    known += deposit + BigInteger.valueOf(balance)
                    recorded++
                }
            }
        }
    }
    return SpendingSummary(unique, (known + deposits).takeIf { recorded + pending > 0 }?.asYuan(),
        known.takeIf { recorded > 0 }?.asYuan(), deposits.takeIf { pending > 0 }?.asYuan(), pending, missing)
}

/** 从人民币分格式化显示金额。 */
internal fun BigInteger.asYuan(): String {
    val (whole, cents) = divideAndRemainder(BigInteger.valueOf(100))
    return "¥$whole.${cents.toString().padStart(2, '0')}"
}
