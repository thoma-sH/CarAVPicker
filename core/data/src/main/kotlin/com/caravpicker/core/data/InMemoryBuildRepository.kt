package com.caravpicker.core.data

import com.caravpicker.core.domain.BassLevel
import com.caravpicker.core.domain.Build
import com.caravpicker.core.domain.BuildRepository
import com.caravpicker.core.domain.SystemGoal
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class InMemoryBuildRepository : BuildRepository {
    private val state = MutableStateFlow<Build?>(null)

    override val build: StateFlow<Build?> = state.asStateFlow()

    override fun start(goal: SystemGoal, bassLevel: BassLevel?) {
        state.value = Build(goal, bassLevel)
    }

    override fun update(transform: (Build) -> Build) {
        state.update { it?.let(transform) }
    }

    override fun clear() {
        state.value = null
    }
}
