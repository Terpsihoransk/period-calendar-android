package com.periodcal.app.drive

import com.periodcal.app.data.DayRecordEntity

/**
 * Слияние по записям: ключ — дата, побеждает более новая версия (updatedAt).
 * При равенстве побеждает удалённая версия — она уже была сохранена другой стороной.
 * Надгробия (deleted = true) тоже участвуют в слиянии, поэтому удаления не «воскресают».
 */
internal fun <T, K> mergeBy(
    local: List<T>,
    remote: List<T>,
    id: (T) -> K,
    updatedAt: (T) -> Long,
): List<T> {
    val result = LinkedHashMap<K, T>()
    local.forEach { result[id(it)] = it }
    remote.forEach { item ->
        val existing = result[id(item)]
        if (existing == null || updatedAt(item) >= updatedAt(existing)) {
            result[id(item)] = item
        }
    }
    return result.values.toList()
}

internal fun mergeRecords(
    local: List<DayRecordEntity>,
    remote: List<DayRecordEntity>,
): List<DayRecordEntity> = mergeBy(local, remote, { it.date }, { it.updatedAt })
