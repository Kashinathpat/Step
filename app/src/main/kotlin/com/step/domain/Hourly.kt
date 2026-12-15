package com.step.domain

fun List<Int>.peakIndex(): Int? = indices.maxByOrNull { this[it] }?.takeIf { this[it] > 0 }
