package com.step.domain

import java.time.LocalDate

// Each past entry applies to the days before its date, back to the entry before it.
data class ProfileHistory(val current: Profile, val past: Map<LocalDate, Profile> = emptyMap()) {
    fun on(day: LocalDate): Profile = past.filterKeys { it > day }.minByOrNull { it.key }?.value ?: current
}
