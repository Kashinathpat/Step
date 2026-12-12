package com.step.widget

import com.step.domain.Appearance
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

class WidgetRefresher(
    private val appearance: Flow<Appearance>,
    private val goal: Flow<Int>,
    private val scope: CoroutineScope,
    private val refresh: suspend () -> Unit,
) {
    fun start() {
        scope.launch {
            combine(appearance, goal) { a, g -> a to g }
                .distinctUntilChanged()
                .drop(1)
                .collect { runCatching { refresh() } }
        }
    }
}
