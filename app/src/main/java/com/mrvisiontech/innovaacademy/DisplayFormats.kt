package com.mrvisiontech.innovaacademy

internal fun shortDisplayId(value:String):String = if(value.length>22) value.take(12)+"…"+value.takeLast(6) else value
internal fun displayMoney(value:String):String = "₹"+(value.toBigDecimalOrNull()?.setScale(2,java.math.RoundingMode.HALF_UP)?.toPlainString() ?: value)
internal fun displayPaymentDate(value:String):String = runCatching { java.time.OffsetDateTime.parse(value).atZoneSameInstant(java.time.ZoneId.of("Asia/Kolkata")).format(java.time.format.DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a",java.util.Locale.ENGLISH))+" IST" }.getOrDefault(value)
