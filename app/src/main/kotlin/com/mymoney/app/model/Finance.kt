package com.mymoney.app.model

import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

val VietnameseLocale: Locale = Locale.forLanguageTag("vi-VN")

// NumberFormat is mutable. Never share an instance across UI and background threads.
private val vndFormat = ThreadLocal.withInitial { NumberFormat.getCurrencyInstance(VietnameseLocale) }
private val dateLabelFormat = DateTimeFormatter.ofPattern("dd/MM/yyyy", VietnameseLocale)

fun Long.asVnd(): String = checkNotNull(vndFormat.get()).format(this)

fun LocalDate.asDateLabel(): String = format(dateLabelFormat)

data class FinancialCycle(val start: LocalDate) {
  val end: LocalDate get() = start.plusMonths(1).minusDays(1)
  val label: String get() = "${start.asDateLabel()} – ${end.asDateLabel()}"

  operator fun contains(date: LocalDate): Boolean = date >= start && date <= end

  fun previous(months: Long = 1): FinancialCycle = FinancialCycle(start.minusMonths(months))

  companion object {
    fun containing(date: LocalDate): FinancialCycle {
      val boundary = date.withDayOfMonth(10)
      return FinancialCycle(if (date < boundary) boundary.minusMonths(1) else boundary)
    }
  }
}

enum class TransactionType(val label: String) {
  EXPENSE("Chi tiêu"),
  INCOME("Thu nhập"),
  TRANSFER("Chuyển tiền"),
  ADJUSTMENT("Điều chỉnh"),
}
