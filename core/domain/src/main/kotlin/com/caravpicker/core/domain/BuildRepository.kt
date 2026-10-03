package com.caravpicker.core.domain

import kotlinx.coroutines.flow.StateFlow

interface BuildRepository {
    val build: StateFlow<Build?>

    fun start(goal: SystemGoal, bassLevel: BassLevel?)

    fun update(transform: (Build) -> Build)

    fun clear()
}
