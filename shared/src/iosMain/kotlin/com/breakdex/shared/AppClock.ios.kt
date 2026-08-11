@file:OptIn(kotlin.time.ExperimentalTime::class)

package com.breakdex.shared

import kotlin.time.Clock
import kotlinx.datetime.Instant

internal actual fun systemClock(): Instant = Clock.System.now()
