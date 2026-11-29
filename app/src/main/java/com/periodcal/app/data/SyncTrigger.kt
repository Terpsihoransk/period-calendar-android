package com.periodcal.app.data

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Локальные изменения, после которых стоит запустить синхронизацию.
 * События схлопываются: важна только сама необходимость синхронизироваться.
 */
class SyncTrigger {

    private val mutable = MutableSharedFlow<Unit>(
        extraBufferCapacity = 1,
        onBufferOverflow = kotlinx.coroutines.channels.BufferOverflow.DROP_OLDEST,
    )

    val events = mutable.asSharedFlow()

    fun notifyChange() {
        mutable.tryEmit(Unit)
    }
}
